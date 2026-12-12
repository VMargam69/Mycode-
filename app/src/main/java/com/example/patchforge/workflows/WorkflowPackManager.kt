package com.example.patchforge.workflows

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.zip.ZipInputStream

/**
 * Security-hardened Custom Build Workflow & Plugin Pack Loader.
 * - Supports HTTPS-only GitHub/jsDelivr CDN URLs (with redirect host re-validation) and Offline Local SAF ZIPs.
 * - Enforces 25 MB max archive size, optional SHA-256 verification, strict canonical Zip-Slip confinement,
 *   and `manifest.json` schema validation.
 * - Stores installed packs under `packsRootDir/<packId>/` (`filesDir/workflow_packs/<packId>/`).
 */
class WorkflowPackManager(private val packsRootDir: File) {

    companion object {
        const val MAX_ARCHIVE_BYTES: Long = 25L * 1024L * 1024L // 25 MB max archive size
        private const val MAX_EXTRACTED_BYTES: Long = 50L * 1024L * 1024L
        private const val MAX_ZIP_ENTRIES: Int = 500
        private const val META_FILE_NAME = ".patchforge-pack-meta.json"
        private const val MANIFEST_FILE_NAME = "manifest.json"

        val ALLOWED_CDN_HOSTS: Set<String> = setOf(
            "cdn.jsdelivr.net",
            "raw.githubusercontent.com",
            "github.com",
            "codeload.github.com",
            "objects.githubusercontent.com",
            "release-assets.githubusercontent.com"
        )

        /**
         * Validates a Custom Workflow Pack CDN URL.
         * Returns `null` if valid, or a clear user-facing rejection reason.
         */
        fun validateCdnUrl(rawUrl: String): String? {
            val trimmed = rawUrl.trim()
            if (trimmed.isEmpty()) return "Please enter an HTTPS workflow pack URL."
            val uri = runCatching { URI(trimmed) }.getOrNull()
                ?: return "Invalid URL format."

            val scheme = uri.scheme?.lowercase()
            if (scheme != "https") {
                return "Only HTTPS URLs are allowed for Workflow Packs (rejected '${scheme ?: "none"}://')."
            }
            if (!uri.userInfo.isNullOrEmpty()) {
                return "URLs containing embedded credentials are not allowed."
            }
            val host = uri.host?.lowercase()?.trimEnd('.')
                ?: return "URL is missing a valid hostname."

            if (host == "localhost" || host == "127.0.0.1" || host == "::1" ||
                host.startsWith("10.") || host.startsWith("192.168.") || host.startsWith("169.254.") ||
                Regex("""^172\.(1[6-9]|2\d|3[0-1])\.""").containsMatchIn(host)
            ) {
                return "Private or local network hosts are blocked for security."
            }

            if (host !in ALLOWED_CDN_HOSTS) {
                return "Host '$host' is not in the trusted GitHub CDN allowlist (${ALLOWED_CDN_HOSTS.take(4).joinToString(", ")})."
            }
            return null
        }

        private fun normalizeSha256(raw: String?): String? {
            val cleaned = raw?.trim()?.lowercase()?.replace(Regex("""\s+"""), "")
            return if (cleaned.isNullOrEmpty()) null else cleaned
        }

        private fun bytesToHex(bytes: ByteArray): String {
            val sb = StringBuilder(bytes.size * 2)
            for (b in bytes) {
                sb.append("%02x".format(b.toInt() and 0xFF))
            }
            return sb.toString()
        }
    }

    /**
     * Downloads a Workflow Pack `.zip` from an allowlisted HTTPS GitHub CDN URL and installs it.
     */
    suspend fun importFromCdnUrl(
        rawUrl: String,
        expectedSha256: String? = null,
        onProgressPercent: (Int) -> Unit = {}
    ): Result<InstalledWorkflowPack> = withContext(Dispatchers.IO) {
        val urlError = validateCdnUrl(rawUrl)
        if (urlError != null) {
            return@withContext Result.failure(IllegalArgumentException(urlError))
        }

        packsRootDir.mkdirs()
        val tempZip = File.createTempFile("pf_wf_cdn_", ".zip", packsRootDir)
        try {
            var currentUrl = rawUrl.trim()
            var connection: HttpURLConnection? = null
            var redirects = 0
            while (redirects < 4) {
                val hopError = validateCdnUrl(currentUrl)
                if (hopError != null) {
                    return@withContext Result.failure(IllegalArgumentException("Redirect blocked: $hopError"))
                }
                val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    instanceFollowRedirects = false
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    setRequestProperty("User-Agent", "PatchForge-IDE/7.0")
                    setRequestProperty("Accept", "application/zip, application/octet-stream, */*")
                }
                val code = conn.responseCode
                if (code in 301..308) {
                    val location = conn.getHeaderField("Location")
                    conn.disconnect()
                    if (location.isNullOrBlank()) {
                        return@withContext Result.failure(IllegalStateException("CDN redirect missing Location header"))
                    }
                    currentUrl = URI(currentUrl).resolve(location).toString()
                    redirects++
                    continue
                }
                connection = conn
                break
            }

            val activeConn = connection
                ?: return@withContext Result.failure(IllegalStateException("Too many redirects while downloading pack"))

            try {
                val status = activeConn.responseCode
                if (status !in 200..299) {
                    return@withContext Result.failure(
                        IllegalStateException("CDN download failed (HTTP $status)")
                    )
                }
                val contentLength = activeConn.contentLengthLong
                if (contentLength > MAX_ARCHIVE_BYTES) {
                    return@withContext Result.failure(
                        IllegalArgumentException("Workflow Pack exceeds 25 MB safety limit.")
                    )
                }

                val digest = MessageDigest.getInstance("SHA-256")
                var totalRead = 0L
                activeConn.inputStream.use { input ->
                    FileOutputStream(tempZip).use { fos ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val n = input.read(buffer)
                            if (n <= 0) break
                            totalRead += n
                            if (totalRead > MAX_ARCHIVE_BYTES) {
                                return@withContext Result.failure(
                                    IllegalArgumentException("Download aborted: archive exceeds 25 MB safety limit.")
                                )
                            }
                            digest.update(buffer, 0, n)
                            fos.write(buffer, 0, n)
                            if (contentLength > 0) {
                                onProgressPercent(((totalRead * 100L) / contentLength).toInt().coerceIn(0, 100))
                            }
                        }
                        fos.fd.sync()
                    }
                }
                onProgressPercent(100)

                val actualSha256 = bytesToHex(digest.digest())
                val expected = normalizeSha256(expectedSha256)
                if (expected != null && actualSha256 != expected) {
                    return@withContext Result.failure(
                        SecurityException("SHA-256 checksum mismatch! Expected $expected, got $actualSha256.")
                    )
                }

                installValidatedZipFile(
                    zipFile = tempZip,
                    sourceLabel = currentUrl,
                    sha256Hex = actualSha256
                )
            } finally {
                activeConn.disconnect()
            }
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            tempZip.delete()
        }
    }

    /**
     * Imports a Workflow Pack `.zip` from an offline local stream (SAF picker or JVM test stream)
     * with identical 25 MB limit, optional SHA-256 verification, Zip-Slip confinement, and schema validation.
     */
    fun importFromZipStream(
        inputStream: InputStream,
        sourceLabel: String,
        expectedSha256: String? = null
    ): Result<InstalledWorkflowPack> {
        packsRootDir.mkdirs()
        val tempZip = File.createTempFile("pf_wf_local_", ".zip", packsRootDir)
        return try {
            val digest = MessageDigest.getInstance("SHA-256")
            var totalRead = 0L
            FileOutputStream(tempZip).use { fos ->
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val n = inputStream.read(buffer)
                    if (n <= 0) break
                    totalRead += n
                    if (totalRead > MAX_ARCHIVE_BYTES) {
                        return Result.failure(
                            IllegalArgumentException("Workflow Pack exceeds 25 MB safety limit.")
                        )
                    }
                    digest.update(buffer, 0, n)
                    fos.write(buffer, 0, n)
                }
                fos.fd.sync()
            }

            val actualSha256 = bytesToHex(digest.digest())
            val expected = normalizeSha256(expectedSha256)
            if (expected != null && actualSha256 != expected) {
                return Result.failure(
                    SecurityException("SHA-256 checksum mismatch! Expected $expected, got $actualSha256.")
                )
            }

            installValidatedZipFile(
                zipFile = tempZip,
                sourceLabel = sourceLabel,
                sha256Hex = actualSha256
            )
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            tempZip.delete()
        }
    }

    private fun installValidatedZipFile(
        zipFile: File,
        sourceLabel: String,
        sha256Hex: String
    ): Result<InstalledWorkflowPack> {
        val stagingDir = File(packsRootDir, ".staging_${System.nanoTime()}").apply { mkdirs() }
        try {
            val canonicalStage = stagingDir.canonicalPath
            var entryCount = 0
            var totalExtracted = 0L

            ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    entryCount++
                    if (entryCount > MAX_ZIP_ENTRIES) {
                        return Result.failure(SecurityException("Archive contains too many entries (limit $MAX_ZIP_ENTRIES)."))
                    }
                    val rawName = entry.name.replace('\\', '/')
                    if (rawName.contains('\u0000') || rawName.startsWith("/") || rawName.contains("..")) {
                        return Result.failure(SecurityException("Blocked Zip-Slip path traversal entry: ${entry.name}"))
                    }
                    val target = File(stagingDir, rawName)
                    val canonicalTarget = target.canonicalPath
                    if (!canonicalTarget.startsWith(canonicalStage + File.separator) && canonicalTarget != canonicalStage) {
                        return Result.failure(SecurityException("Blocked Zip-Slip path escape: ${entry.name}"))
                    }

                    if (entry.isDirectory) {
                        target.mkdirs()
                    } else {
                        target.parentFile?.mkdirs()
                        FileOutputStream(target).use { out ->
                            val buf = ByteArray(16 * 1024)
                            while (true) {
                                val read = zis.read(buf)
                                if (read <= 0) break
                                totalExtracted += read
                                if (totalExtracted > MAX_EXTRACTED_BYTES) {
                                    return Result.failure(SecurityException("Extracted pack exceeds 50 MB safety limit."))
                                }
                                out.write(buf, 0, read)
                            }
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }

            // Locate manifest.json (either at root or inside a single top-level wrapper folder)
            val contentRoot = resolvePackContentRoot(stagingDir)
                ?: return Result.failure(IllegalArgumentException("Archive is missing a valid manifest.json"))

            val manifestFile = File(contentRoot, MANIFEST_FILE_NAME)
            val manifestResult = WorkflowPackManifest.parseAndValidate(
                manifestFile.readText(StandardCharsets.UTF_8)
            )
            val manifest = manifestResult.getOrElse { return Result.failure(it) }

            // Verify workflowPath exists strictly inside contentRoot
            val canonicalContent = contentRoot.canonicalPath
            val workflowFile = File(contentRoot, manifest.workflowPath)
            if (!workflowFile.canonicalPath.startsWith(canonicalContent + File.separator) ||
                !workflowFile.exists() || !workflowFile.isFile
            ) {
                return Result.failure(
                    IllegalArgumentException("manifest.json workflowPath '${manifest.workflowPath}' was not found inside the ZIP.")
                )
            }

            // Move into final directory packsRootDir/<packId>/
            val finalDir = File(packsRootDir, manifest.id)
            if (finalDir.exists()) {
                finalDir.deleteRecursively()
            }
            finalDir.mkdirs()
            copyDirectoryConfined(contentRoot, finalDir)

            val installedAt = System.currentTimeMillis()
            writeMetaFile(
                packDir = finalDir,
                enabled = true,
                sourceLabel = sourceLabel,
                sha256Hex = sha256Hex,
                installedAtEpochMs = installedAt
            )

            val installed = readInstalledPack(finalDir)
                ?: return Result.failure(IllegalStateException("Failed to verify installed Workflow Pack"))
            return Result.success(installed)
        } finally {
            stagingDir.deleteRecursively()
        }
    }

    fun listInstalledPacks(): List<InstalledWorkflowPack> {
        if (!packsRootDir.exists()) return emptyList()
        val dirs = packsRootDir.listFiles()
            ?.filter { it.isDirectory && !it.name.startsWith(".") }
            ?.sortedBy { it.name.lowercase() }
            ?: return emptyList()
        return dirs.mapNotNull { readInstalledPack(it) }
    }

    fun setPackEnabled(packId: String, enabled: Boolean): Boolean {
        val dir = safePackDir(packId) ?: return false
        val existing = readInstalledPack(dir) ?: return false
        writeMetaFile(
            packDir = dir,
            enabled = enabled,
            sourceLabel = existing.sourceLabel,
            sha256Hex = existing.sha256Hex,
            installedAtEpochMs = existing.installedAtEpochMs
        )
        return true
    }

    fun deletePack(packId: String): Boolean {
        val dir = safePackDir(packId) ?: return false
        return dir.deleteRecursively()
    }

    fun readWorkflowYaml(pack: InstalledWorkflowPack): String? {
        val packDir = File(pack.installDirPath)
        val wfFile = File(packDir, pack.manifest.workflowPath)
        val canonicalRoot = runCatching { packDir.canonicalPath }.getOrNull() ?: return null
        val canonicalWf = runCatching { wfFile.canonicalPath }.getOrNull() ?: return null
        if (!canonicalWf.startsWith(canonicalRoot + File.separator) || !wfFile.isFile) return null
        return runCatching { wfFile.readText(StandardCharsets.UTF_8) }.getOrNull()
    }

    /**
     * Produces the exact `.github/workflows/<safeFileName>.yml -> yamlContent` mutation pair
     * so callers can inject the workflow atomically via `AtomicUndoManager.applyBatch(...)`.
     */
    fun buildApplyWorkflowMutation(pack: InstalledWorkflowPack): Pair<String, String>? {
        val yaml = readWorkflowYaml(pack) ?: return null
        val rawName = pack.manifest.workflowPath.substringAfterLast('/')
        val safeName = rawName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            .let { if (it.endsWith(".yml", true) || it.endsWith(".yaml", true)) it else "$it.yml" }
        return ".github/workflows/$safeName" to yaml
    }

    private fun safePackDir(packId: String): File? {
        if (!Regex("""^[A-Za-z0-9._-]{1,64}$""").matches(packId)) return null
        val dir = File(packsRootDir, packId)
        val canonicalRoot = packsRootDir.canonicalPath
        if (!dir.canonicalPath.startsWith(canonicalRoot + File.separator)) return null
        return if (dir.exists() && dir.isDirectory) dir else null
    }

    private fun resolvePackContentRoot(stagingDir: File): File? {
        val rootManifest = File(stagingDir, MANIFEST_FILE_NAME)
        if (rootManifest.exists() && rootManifest.isFile) return stagingDir
        val children = stagingDir.listFiles()?.filter { !it.name.startsWith("__MACOSX") } ?: return null
        if (children.size == 1 && children.first().isDirectory) {
            val nested = children.first()
            if (File(nested, MANIFEST_FILE_NAME).isFile) return nested
        }
        return null
    }

    private fun copyDirectoryConfined(srcDir: File, dstDir: File) {
        val canonicalDst = dstDir.canonicalPath
        srcDir.walkTopDown().forEach { src ->
            if (src == srcDir) return@forEach
            val rel = src.relativeTo(srcDir).path.replace('\\', '/')
            val target = File(dstDir, rel)
            if (!target.canonicalPath.startsWith(canonicalDst + File.separator)) return@forEach
            if (src.isDirectory) {
                target.mkdirs()
            } else {
                target.parentFile?.mkdirs()
                src.copyTo(target, overwrite = true)
            }
        }
    }

    private fun writeMetaFile(
        packDir: File,
        enabled: Boolean,
        sourceLabel: String,
        sha256Hex: String,
        installedAtEpochMs: Long
    ) {
        val json = buildString {
            appendLine("{")
            appendLine("  \"enabled\": $enabled,")
            appendLine("  \"sourceLabel\": \"${WorkflowPackManifest.escapeJson(sourceLabel)}\",")
            appendLine("  \"sha256Hex\": \"${WorkflowPackManifest.escapeJson(sha256Hex)}\",")
            appendLine("  \"installedAtEpochMs\": $installedAtEpochMs")
            append("}")
        }
        File(packDir, META_FILE_NAME).writeText(json, StandardCharsets.UTF_8)
    }

    private fun readInstalledPack(packDir: File): InstalledWorkflowPack? {
        val manifestFile = File(packDir, MANIFEST_FILE_NAME)
        if (!manifestFile.isFile) return null
        val manifest = WorkflowPackManifest.parseAndValidate(
            runCatching { manifestFile.readText(StandardCharsets.UTF_8) }.getOrNull() ?: return null
        ).getOrNull() ?: return null

        val metaText = runCatching { File(packDir, META_FILE_NAME).readText(StandardCharsets.UTF_8) }.getOrDefault("{}")
        val enabled = WorkflowPackManifest.extractJsonBoolean(metaText, "enabled", true)
        val sourceLabel = WorkflowPackManifest.extractJsonString(metaText, "sourceLabel").orEmpty()
        val sha256Hex = WorkflowPackManifest.extractJsonString(metaText, "sha256Hex").orEmpty()
        val installedAt = WorkflowPackManifest.extractJsonLong(metaText, "installedAtEpochMs", packDir.lastModified())

        val files = packDir.walkTopDown()
            .filter { it.isFile && it.name != META_FILE_NAME }
            .map { it.relativeTo(packDir).path.replace('\\', '/') }
            .sorted()
            .toList()

        return InstalledWorkflowPack(
            manifest = manifest,
            installDirPath = packDir.absolutePath,
            enabled = enabled,
            sourceLabel = sourceLabel,
            sha256Hex = sha256Hex,
            installedAtEpochMs = installedAt,
            relativeFiles = files
        )
    }
}
