package com.example.patchforge.storage

import androidx.compose.runtime.Immutable
import com.example.patchforge.github.live.GitHubLiveContentsClient
import com.example.patchforge.github.live.GitHubLiveJson
import com.example.patchforge.github.live.GitHubLiveJson.bool
import com.example.patchforge.github.live.GitHubLiveJson.escape
import com.example.patchforge.github.live.GitHubLiveJson.long
import com.example.patchforge.github.live.GitHubLiveJson.str
import com.example.patchforge.plugin.local.ElfAlignmentChecker
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.UUID

enum class BuildArtifactSource(val labelEn: String, val labelOdia: String) {
    LOCAL_DIRECT("Direct Offline", "ସିଧା ଅଫଲାଇନ୍"),
    LOCAL_GRADLE("Local Gradle", "ଲୋକାଲ୍ Gradle"),
    GITHUB_RELEASE("GitHub Release", "GitHub ରିଲିଜ୍"),
    GITHUB_ACTION("GitHub Action", "GitHub ଆକ୍ସନ୍")
}

@Immutable
data class OfflineBuildArtifact(
    val id: String,
    val projectName: String,
    val fileName: String,
    val format: String,
    val filePath: String,
    val sizeBytes: Long,
    val createdAtMs: Long,
    val source: BuildArtifactSource,
    val is16KbAligned: Boolean?,
    val sha256Short: String
)

data class VaultReleaseDownloadResult(
    val success: Boolean,
    val artifact: OfflineBuildArtifact? = null,
    val releaseTag: String = "",
    val errorMessage: String? = null
)

/**
 * Stage 23 Offline APK & AAB Builds Vault.
 *
 * Security & Integrity Invariants:
 * - Strictly confined inside `filesDir/builds_vault/` with canonical-path traversal guards.
 * - Atomic JSON index writes (`.tmp` -> rename) in `vault_index.json`.
 * - Verifies ZIP/APK magic header (`PK\x03\x04`) and 16 KB ELF alignment before registering downloaded APKs.
 */
class OfflineBuildsVaultManager(
    val vaultDir: File
) {
    private val indexFile = File(vaultDir, "vault_index.json")

    init {
        vaultDir.mkdirs()
    }

    @Synchronized
    fun registerArtifact(
        sourceFile: File,
        projectName: String,
        source: BuildArtifactSource,
        is16KbAligned: Boolean? = null,
        preferredFileName: String? = null
    ): OfflineBuildArtifact {
        require(sourceFile.exists() && sourceFile.isFile) {
            "Artifact file does not exist: ${sourceFile.name}"
        }
        vaultDir.mkdirs()
        val safeName = sanitizeArtifactFileName(preferredFileName ?: sourceFile.name)
        val ext = safeName.substringAfterLast('.', "").lowercase()
        val format = if (ext == "aab") "aab" else "apk"
        val id = "${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}"
        val storedFileName = resolveUniqueVaultFileName(safeName)
        val destFile = confinedVaultFile(storedFileName)

        if (sourceFile.canonicalFile != destFile.canonicalFile) {
            sourceFile.copyTo(destFile, overwrite = true)
        }

        val shaShort = computeSha256Short(destFile)
        val resolvedAlign = is16KbAligned ?: runCatching {
            val report = ElfAlignmentChecker.inspectArchive(destFile)
            if (report.checkedLibraries.isEmpty()) true else report.isCompliant16Kb
        }.getOrNull()

        val entry = OfflineBuildArtifact(
            id = id,
            projectName = projectName.trim().ifBlank { "CodeForge Project" },
            fileName = destFile.name,
            format = format,
            filePath = destFile.absolutePath,
            sizeBytes = destFile.length(),
            createdAtMs = System.currentTimeMillis(),
            source = source,
            is16KbAligned = resolvedAlign,
            sha256Short = shaShort
        )

        val current = readIndexInternal().filterNot { it.filePath == entry.filePath }.toMutableList()
        current.add(0, entry)
        writeIndexAtomic(current)
        return entry
    }

    @Synchronized
    fun listArtifacts(): List<OfflineBuildArtifact> {
        val all = readIndexInternal()
        val live = all.filter { entry ->
            val f = File(entry.filePath)
            f.exists() && f.isFile && isInsideVault(f)
        }.sortedByDescending { it.createdAtMs }
        if (live.size != all.size) {
            writeIndexAtomic(live)
        }
        return live
    }

    @Synchronized
    fun deleteArtifact(id: String): Boolean {
        val current = readIndexInternal()
        val target = current.firstOrNull { it.id == id } ?: return false
        val file = File(target.filePath)
        val deleted = if (file.exists() && isInsideVault(file)) {
            file.delete()
        } else {
            true
        }
        val remaining = current.filterNot { it.id == id }
        writeIndexAtomic(remaining)
        return deleted
    }

    fun totalStorageBytes(): Long = listArtifacts().sumOf { it.sizeBytes }

    fun downloadLatestReleaseApkToVault(
        owner: String,
        repo: String,
        token: String?,
        projectName: String,
        onProgress: (Float, String) -> Unit = { _, _ -> },
        apiExecutor: GitHubLiveContentsClient.ApiExecutor = ::defaultGitHubGet,
        binaryDownloader: (downloadUrl: String, token: String?, destFile: File, onProgress: (Float) -> Unit) -> Unit = ::defaultStreamDownload
    ): VaultReleaseDownloadResult {
        val cleanOwner = owner.trim()
        val cleanRepo = repo.trim()
        if (cleanOwner.isBlank() || cleanRepo.isBlank()) {
            return VaultReleaseDownloadResult(
                success = false,
                errorMessage = "Connect a GitHub repository first."
            )
        }

        onProgress(0.08f, "Checking latest release on $cleanOwner/$cleanRepo...")
        val releaseUrl = "https://api.github.com/repos/$cleanOwner/$cleanRepo/releases/latest"
        val (code, body) = runCatching {
            apiExecutor("GET", releaseUrl, token.orEmpty(), null)
        }.getOrElse { err ->
            return VaultReleaseDownloadResult(
                success = false,
                errorMessage = "Network error checking releases: ${err.message ?: "unknown error"}"
            )
        }

        if (code == 404) {
            return VaultReleaseDownloadResult(
                success = false,
                errorMessage = "No published GitHub Release found for $cleanOwner/$cleanRepo yet."
            )
        }
        if (code !in 200..299) {
            return VaultReleaseDownloadResult(
                success = false,
                errorMessage = "GitHub Releases API returned HTTP $code."
            )
        }

        val selected = selectBestApkAsset(body)
            ?: return VaultReleaseDownloadResult(
                success = false,
                errorMessage = "Latest release has no downloadable .apk asset."
            )

        val (tagName, assetName, downloadUrl, apiAssetUrl) = selected
        val chosenUrl = if (!token.isNullOrBlank() && apiAssetUrl.startsWith("https://")) {
            apiAssetUrl
        } else {
            downloadUrl
        }
        if (!chosenUrl.startsWith("https://")) {
            return VaultReleaseDownloadResult(
                success = false,
                errorMessage = "Release asset download URL is invalid."
            )
        }

        vaultDir.mkdirs()
        val tmpFile = File(vaultDir, ".dl_${UUID.randomUUID().toString().take(8)}.apk.tmp")
        return try {
            onProgress(0.18f, "Downloading $assetName ($tagName)...")
            binaryDownloader(chosenUrl, token, tmpFile) { frac ->
                onProgress(0.18f + (frac.coerceIn(0f, 1f) * 0.72f), "Downloading $assetName...")
            }

            if (!hasZipMagicHeader(tmpFile)) {
                return VaultReleaseDownloadResult(
                    success = false,
                    errorMessage = "Downloaded file is not a valid APK/ZIP archive."
                )
            }

            onProgress(0.94f, "Verifying 16 KB alignment & saving to vault...")
            val elfReport = runCatching { ElfAlignmentChecker.inspectArchive(tmpFile) }.getOrNull()
            val aligned = elfReport?.let { if (it.checkedLibraries.isEmpty()) true else it.isCompliant16Kb }

            val stored = registerArtifact(
                sourceFile = tmpFile,
                projectName = projectName,
                source = BuildArtifactSource.GITHUB_RELEASE,
                is16KbAligned = aligned,
                preferredFileName = sanitizeArtifactFileName(assetName)
            )
            onProgress(1f, "Saved ${stored.fileName} to Offline Vault.")
            VaultReleaseDownloadResult(
                success = true,
                artifact = stored,
                releaseTag = tagName
            )
        } catch (e: Exception) {
            VaultReleaseDownloadResult(
                success = false,
                errorMessage = "Download failed: ${e.message ?: "unknown error"}"
            )
        } finally {
            if (tmpFile.exists()) tmpFile.delete()
        }
    }

    private fun isInsideVault(file: File): Boolean {
        val rootPath = vaultDir.canonicalFile.path
        val prefix = if (rootPath.endsWith(File.separator)) rootPath else rootPath + File.separator
        return file.canonicalFile.path.startsWith(prefix)
    }

    private fun confinedVaultFile(fileName: String): File {
        val safe = sanitizeArtifactFileName(fileName)
        val candidate = File(vaultDir, safe)
        require(isInsideVault(candidate)) {
            "Refusing to access path outside builds_vault."
        }
        return candidate
    }

    private fun resolveUniqueVaultFileName(baseName: String): String {
        val safe = sanitizeArtifactFileName(baseName)
        if (!File(vaultDir, safe).exists()) return safe
        val dot = safe.lastIndexOf('.')
        val stem = if (dot > 0) safe.substring(0, dot) else safe
        val ext = if (dot > 0) safe.substring(dot) else ""
        var counter = 2
        while (counter < 1000) {
            val candidate = "${stem}_$counter$ext"
            if (!File(vaultDir, candidate).exists()) return candidate
            counter++
        }
        return "${stem}_${System.currentTimeMillis()}$ext"
    }

    private fun readIndexInternal(): List<OfflineBuildArtifact> {
        if (!indexFile.exists() || !indexFile.isFile) return emptyList()
        val text = runCatching { indexFile.readText(StandardCharsets.UTF_8) }.getOrNull() ?: return emptyList()
        return parseIndexJson(text)
    }

    private fun writeIndexAtomic(items: List<OfflineBuildArtifact>) {
        vaultDir.mkdirs()
        val tmp = File(vaultDir, "vault_index.json.tmp")
        tmp.writeText(toIndexJson(items), StandardCharsets.UTF_8)
        if (!tmp.renameTo(indexFile)) {
            indexFile.writeText(toIndexJson(items), StandardCharsets.UTF_8)
            tmp.delete()
        }
    }

    data class SelectedReleaseAsset(
        val tagName: String,
        val assetName: String,
        val browserDownloadUrl: String,
        val apiAssetUrl: String
    )

    companion object {
        fun sanitizeArtifactFileName(rawName: String): String {
            val stripped = rawName
                .replace('\\', '/')
                .substringAfterLast('/')
                .replace("..", "_")
                .replace(Regex("""[^A-Za-z0-9._-]"""), "_")
                .trim('_', '.')
            val base = stripped.ifBlank { "app-build.apk" }
            val lower = base.lowercase()
            return if (lower.endsWith(".apk") || lower.endsWith(".aab")) {
                base.take(100)
            } else {
                "${base.take(96)}.apk"
            }
        }

        fun hasZipMagicHeader(file: File): Boolean {
            if (!file.exists() || file.length() < 4L) return false
            val header = ByteArray(4)
            FileInputStream(file).use { fis ->
                if (fis.read(header) < 4) return false
            }
            return header[0] == 0x50.toByte() &&
                header[1] == 0x4B.toByte() &&
                header[2] == 0x03.toByte() &&
                header[3] == 0x04.toByte()
        }

        fun computeSha256Short(file: File): String {
            val md = MessageDigest.getInstance("SHA-256")
            val buf = ByteArray(16_384)
            BufferedInputStream(FileInputStream(file)).use { bis ->
                var read = bis.read(buf)
                while (read != -1) {
                    md.update(buf, 0, read)
                    read = bis.read(buf)
                }
            }
            val digest = md.digest()
            return digest.take(6).joinToString("") { "%02x".format(it) }
        }

        /**
         * Parses GitHub Releases JSON and picks the best `.apk` asset:
         * prefers `previewRelease` / `release` APKs over `debug` APKs.
         */
        fun selectBestApkAsset(releaseJson: String): SelectedReleaseAsset? {
            val root = GitHubLiveJson.parseObject(releaseJson) ?: return null
            val tag = root.str("tag_name", "latest")
            @Suppress("UNCHECKED_CAST")
            val rawAssets = root["assets"] as? List<Map<String, Any?>> ?: return null
            val candidates = rawAssets.mapNotNull { asset ->
                val name = asset.str("name")
                val browserUrl = asset.str("browser_download_url")
                val apiUrl = asset.str("url")
                if (name.lowercase().endsWith(".apk") && browserUrl.isNotBlank()) {
                    SelectedReleaseAsset(tag, name, browserUrl, apiUrl)
                } else {
                    null
                }
            }
            if (candidates.isEmpty()) return null
            return candidates.maxByOrNull { asset ->
                val lower = asset.assetName.lowercase()
                when {
                    lower.contains("previewrelease") -> 4
                    lower.contains("release") && !lower.contains("unsigned") -> 3
                    lower.contains("release") -> 2
                    lower.contains("debug") -> 1
                    else -> 2
                }
            }
        }

        fun toIndexJson(items: List<OfflineBuildArtifact>): String = buildString {
            append("{\"artifacts\":[")
            items.forEachIndexed { idx, item ->
                if (idx > 0) append(',')
                append('{')
                append("\"id\":\"").append(escape(item.id)).append("\",")
                append("\"projectName\":\"").append(escape(item.projectName)).append("\",")
                append("\"fileName\":\"").append(escape(item.fileName)).append("\",")
                append("\"format\":\"").append(escape(item.format)).append("\",")
                append("\"filePath\":\"").append(escape(item.filePath)).append("\",")
                append("\"sizeBytes\":").append(item.sizeBytes).append(',')
                append("\"createdAtMs\":").append(item.createdAtMs).append(',')
                append("\"source\":\"").append(escape(item.source.name)).append("\",")
                if (item.is16KbAligned != null) {
                    append("\"is16KbAligned\":").append(item.is16KbAligned).append(',')
                }
                append("\"sha256Short\":\"").append(escape(item.sha256Short)).append("\"")
                append('}')
            }
            append("]}")
        }

        fun parseIndexJson(json: String): List<OfflineBuildArtifact> {
            val root = GitHubLiveJson.parseObject(json) ?: return emptyList()
            @Suppress("UNCHECKED_CAST")
            val rawList = root["artifacts"] as? List<Map<String, Any?>> ?: return emptyList()
            return rawList.mapNotNull { obj ->
                val id = obj.str("id")
                val fileName = obj.str("fileName")
                val filePath = obj.str("filePath")
                if (id.isBlank() || fileName.isBlank() || filePath.isBlank()) return@mapNotNull null
                val srcName = obj.str("source")
                val source = BuildArtifactSource.entries.firstOrNull { it.name == srcName }
                    ?: BuildArtifactSource.LOCAL_DIRECT
                val aligned = if (obj.containsKey("is16KbAligned")) obj.bool("is16KbAligned") else null
                OfflineBuildArtifact(
                    id = id,
                    projectName = obj.str("projectName", "CodeForge Project"),
                    fileName = fileName,
                    format = obj.str("format", "apk"),
                    filePath = filePath,
                    sizeBytes = obj.long("sizeBytes", 0L),
                    createdAtMs = obj.long("createdAtMs", 0L),
                    source = source,
                    is16KbAligned = aligned,
                    sha256Short = obj.str("sha256Short")
                )
            }
        }

        private fun defaultGitHubGet(
            method: String,
            url: String,
            token: String,
            body: String?
        ): Pair<Int, String> {
            val headers = LinkedHashMap<String, String>()
            headers["Accept"] = "application/vnd.github+json"
            headers["X-GitHub-Api-Version"] = "2022-11-28"
            if (token.isNotBlank()) {
                headers["Authorization"] = "Bearer ${token.trim()}"
            }
            return GitHubLiveJson.executeHttp(method, url, headers, body)
        }

        private fun defaultStreamDownload(
            downloadUrl: String,
            token: String?,
            destFile: File,
            onProgress: (Float) -> Unit
        ) {
            val conn = (URL(downloadUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = true
                connectTimeout = 15_000
                readTimeout = 60_000
                setRequestProperty("User-Agent", "CodeForge-IDE/1.0")
                if (downloadUrl.contains("api.github.com")) {
                    setRequestProperty("Accept", "application/octet-stream")
                }
                if (!token.isNullOrBlank()) {
                    setRequestProperty("Authorization", "Bearer ${token.trim()}")
                }
            }
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    error("HTTP $code downloading release APK")
                }
                val total = conn.contentLengthLong
                var downloaded = 0L
                val buf = ByteArray(16_384)
                BufferedInputStream(conn.inputStream).use { input ->
                    FileOutputStream(destFile).use { output ->
                        var read = input.read(buf)
                        while (read != -1) {
                            output.write(buf, 0, read)
                            downloaded += read
                            if (total > 0L) {
                                onProgress((downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                            }
                            read = input.read(buf)
                        }
                        output.flush()
                    }
                }
            } finally {
                conn.disconnect()
            }
        }
    }
}
