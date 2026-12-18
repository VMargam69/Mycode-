package com.example.patchforge.plugin.toolchain

import com.example.patchforge.workspace.ZipWorkspaceManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.security.DigestInputStream
import java.security.MessageDigest
import java.util.zip.GZIPInputStream
import java.util.zip.ZipInputStream

enum class ToolchainSlot(
    val id: String,
    val title: String,
    val description: String,
    val defaultDownloadUrl: String,
    val requiredMarkers: List<String>
) {
    LINUX_SANDBOX(
        id = "linux-sandbox",
        title = "Linux Sandbox (Alpine ARM64 + Proot)",
        description = "Minimal Alpine ARM64 rootfs + proot runner config for isolated builds.",
        defaultDownloadUrl = "https://dl-cdn.alpinelinux.org/alpine/latest-stable/releases/aarch64/alpine-minirootfs-3.21.3-aarch64.tar.gz",
        requiredMarkers = listOf("bin/proot", "etc/alpine-release")
    ),
    OPENJDK_17(
        id = "openjdk-17",
        title = "OpenJDK 17 ARM64 + Gradle Runtime",
        description = "ARM64 JDK 17 runtime required to execute legacy Gradle daemons on-device.",
        defaultDownloadUrl = "https://api.adoptium.net/v3/binary/latest/17/ga/linux/aarch64/jdk/hotspot/normal/eclipse",
        requiredMarkers = listOf("bin/java")
    ),
    OPENJDK_21(
        id = "openjdk-21",
        title = "OpenJDK 21 ARM64 (AGP 9 / Compose / SDK 36)",
        description = "ARM64 Temurin JDK 21 runtime required for AGP 9.x, Jetpack Compose, Room/KSP, and Android SDK 36.",
        defaultDownloadUrl = "https://api.adoptium.net/v3/binary/latest/21/ga/linux/aarch64/jdk/hotspot/normal/eclipse",
        requiredMarkers = listOf("bin/java")
    ),
    ANDROID_SDK_ARM64(
        id = "android-sdk-arm64",
        title = "Android SDK ARM64 (aapt2, aidl, API 36)",
        description = "ARM64 build-tools (aapt2/aidl/zipalign) + platforms/android-36/android.jar (lzhiyong/android-sdk-tools compatible).",
        defaultDownloadUrl = "https://github.com/lzhiyong/android-sdk-tools/releases/latest/download/android-sdk-tools-static-aarch64.zip",
        requiredMarkers = listOf("build-tools/aapt2", "platforms/android-36/android.jar")
    ),
    ANDROID_NDK_ARM64(
        id = "android-ndk-arm64",
        title = "Android NDK r30 ARM64 (Lightweight 157 MB musl)",
        description = "Drop-in ARM64 C++17/20 NDK r30 via HomuHomu833/android-ndk-custom (~157 MB static musl, 43% lighter than termux-ndk).",
        defaultDownloadUrl = "https://github.com/HomuHomu833/android-ndk-custom/releases/download/r30/android-ndk-r30-aarch64-linux-musl.tar.xz",
        requiredMarkers = listOf("ndk-build|toolchains/llvm/prebuilt")
    ),
    ALPINE_ROOTFS_OPTIONAL(
        id = "alpine-rootfs-optional",
        title = "Alpine Linux Rootfs (Optional)",
        description = "On-demand lightweight Alpine ARM64 rootfs (~3.4 MB) for Terminal users. Never bundled in APK.",
        defaultDownloadUrl = "https://dl-cdn.alpinelinux.org/alpine/latest-stable/releases/aarch64/alpine-minirootfs-3.21.3-aarch64.tar.gz",
        requiredMarkers = listOf("etc/alpine-release")
    ),
    BUNDLETOOL_JAR(
        id = "bundletool-jar",
        title = "Android Bundletool (.aab Builder)",
        description = "On-demand bundletool-all.jar (~28 MB) required for Direct Gradle-less Play Store .aab packaging. Never bundled in APK.",
        defaultDownloadUrl = "https://github.com/google/bundletool/releases/latest/download/bundletool-all.jar",
        requiredMarkers = listOf("bundletool-all.jar")
    )
}

data class ToolchainStatus(
    val slot: ToolchainSlot,
    val isInstalled: Boolean,
    val installDir: File,
    val sizeBytes: Long,
    val missingMarkers: List<String>,
    val progressPercent: Int? = null
)

data class ToolchainVerificationReport(
    val slot: ToolchainSlot,
    val isValid: Boolean,
    val summary: String,
    val missingMarkers: List<String>
)

data class ResolvedToolchainRelease(
    val slot: ToolchainSlot,
    val tagName: String,
    val assetName: String,
    val downloadUrl: String,
    val sizeBytes: Long
)

/**
 * Manages the 4 modular ARM64 build toolchains inside `filesDir/toolchains/`.
 * Supports resumable HTTP download + optional SHA-256 check, AND 100% offline local archive
 * import (`.zip`, `.tar.gz`, `.tgz`, `.tar.xz`) with strict Zip-Slip / Tar-Slip confinement.
 */
class ToolchainManager(
    val toolchainsRoot: File
) {
    init {
        toolchainsRoot.mkdirs()
    }

    fun slotDir(slot: ToolchainSlot): File = File(toolchainsRoot, slot.id)

    fun inspectSlot(slot: ToolchainSlot, progressPercent: Int? = null): ToolchainStatus {
        val dir = slotDir(slot)
        if (!dir.exists() || !dir.isDirectory) {
            return ToolchainStatus(
                slot = slot,
                isInstalled = false,
                installDir = dir,
                sizeBytes = 0L,
                missingMarkers = slot.requiredMarkers,
                progressPercent = progressPercent
            )
        }
        val missing = slot.requiredMarkers.filter { marker ->
            marker.split('|').none { alt -> findMarkerFile(dir, alt.trim()) != null }
        }
        val size = computeDirSize(dir)
        val hasAnyContent = size > 0L
        return ToolchainStatus(
            slot = slot,
            isInstalled = hasAnyContent && missing.isEmpty(),
            installDir = dir,
            sizeBytes = size,
            missingMarkers = missing,
            progressPercent = progressPercent
        )
    }

    fun inspectAll(activeProgress: Map<ToolchainSlot, Int> = emptyMap()): List<ToolchainStatus> {
        return ToolchainSlot.entries.map { slot ->
            inspectSlot(slot, activeProgress[slot])
        }
    }

    fun verifySlot(slot: ToolchainSlot): ToolchainVerificationReport {
        val status = inspectSlot(slot)
        return if (status.isInstalled) {
            ToolchainVerificationReport(
                slot = slot,
                isValid = true,
                summary = "${slot.title} verified (${formatBytes(status.sizeBytes)})",
                missingMarkers = emptyList()
            )
        } else {
            val missingTxt = status.missingMarkers.joinToString(", ")
            ToolchainVerificationReport(
                slot = slot,
                isValid = false,
                summary = "Missing required files: $missingTxt",
                missingMarkers = status.missingMarkers
            )
        }
    }

    fun deleteSlot(slot: ToolchainSlot): Boolean {
        val dir = slotDir(slot)
        if (!dir.exists()) return true
        return dir.deleteRecursively()
    }

    fun resolveJavaHome(): String? {
        val jdk21Bin = findMarkerFile(slotDir(ToolchainSlot.OPENJDK_21), "bin/java")
        if (jdk21Bin != null) return jdk21Bin.parentFile?.parentFile?.absolutePath
        val jdk17Bin = findMarkerFile(slotDir(ToolchainSlot.OPENJDK_17), "bin/java") ?: return null
        return jdk17Bin.parentFile?.parentFile?.absolutePath
    }

    fun resolveJava21Home(): String? {
        val jdk21Bin = findMarkerFile(slotDir(ToolchainSlot.OPENJDK_21), "bin/java") ?: return null
        return jdk21Bin.parentFile?.parentFile?.absolutePath
    }

    fun resolveAndroidHome(): String? {
        val dir = slotDir(ToolchainSlot.ANDROID_SDK_ARM64)
        return if (dir.exists() && dir.listFiles()?.isNotEmpty() == true) dir.absolutePath else null
    }

    fun resolveAapt2Path(): String? {
        val dir = slotDir(ToolchainSlot.ANDROID_SDK_ARM64)
        return findMarkerFile(dir, "build-tools/aapt2")?.absolutePath
            ?: findFileByName(dir, "aapt2")?.absolutePath
    }

    fun resolveBundletoolJarPath(): String? {
        val dir = slotDir(ToolchainSlot.BUNDLETOOL_JAR)
        val direct = findMarkerFile(dir, "bundletool-all.jar")
        if (direct != null) return direct.absolutePath
        return dir.listFiles()?.firstOrNull {
            it.isFile && it.extension.equals("jar", ignoreCase = true) && it.length() > 0L
        }?.absolutePath
    }

    fun resolveAndroidJarPath(preferredApi: Int = 36): String? {
        val dir = slotDir(ToolchainSlot.ANDROID_SDK_ARM64)
        return findMarkerFile(dir, "platforms/android-$preferredApi/android.jar")?.absolutePath
            ?: findFileByName(dir, "android.jar")?.absolutePath
    }

    fun resolveD8Path(): String? {
        val dir = slotDir(ToolchainSlot.ANDROID_SDK_ARM64)
        return findFileByName(dir, "d8")?.absolutePath
    }

    fun resolveR8JarPath(): String? {
        val dir = slotDir(ToolchainSlot.ANDROID_SDK_ARM64)
        return findFileByName(dir, "r8.jar")?.absolutePath
            ?: findFileByName(dir, "d8.jar")?.absolutePath
    }

    fun resolveZipalignPath(): String? {
        val dir = slotDir(ToolchainSlot.ANDROID_SDK_ARM64)
        return findFileByName(dir, "zipalign")?.absolutePath
    }

    fun resolveApksignerPath(): String? {
        val dir = slotDir(ToolchainSlot.ANDROID_SDK_ARM64)
        return findFileByName(dir, "apksigner")?.absolutePath
    }

    fun resolveJavacPath(): String? {
        val javaHome = resolveJavaHome() ?: return null
        return File(javaHome, "bin/javac").takeIf { it.exists() }?.absolutePath
    }

    fun resolveJarsignerPath(): String? {
        val javaHome = resolveJavaHome() ?: return null
        return File(javaHome, "bin/jarsigner").takeIf { it.exists() }?.absolutePath
    }

    fun resolveKotlincPath(): String? {
        val sdkDir = slotDir(ToolchainSlot.ANDROID_SDK_ARM64)
        val jdk21Dir = slotDir(ToolchainSlot.OPENJDK_21)
        val jdk17Dir = slotDir(ToolchainSlot.OPENJDK_17)
        return findFileByName(sdkDir, "kotlinc")?.absolutePath
            ?: findFileByName(jdk21Dir, "kotlinc")?.absolutePath
            ?: findFileByName(jdk17Dir, "kotlinc")?.absolutePath
    }

    fun resolveNdkHome(): String? {
        val dir = slotDir(ToolchainSlot.ANDROID_NDK_ARM64)
        findMarkerFile(dir, "ndk-build")?.let { return it.parentFile?.absolutePath }
        findMarkerFile(dir, "toolchains/llvm/prebuilt")?.let {
            return it.parentFile?.parentFile?.parentFile?.absolutePath
        }
        return null
    }

    fun resolveProotBinary(): String? {
        val dir = slotDir(ToolchainSlot.LINUX_SANDBOX)
        return findMarkerFile(dir, "bin/proot")?.absolutePath
    }

    fun resolveLinuxRootfs(): String? {
        val dir = slotDir(ToolchainSlot.LINUX_SANDBOX)
        if (dir.exists() && findMarkerFile(dir, "etc/alpine-release") != null) {
            return dir.absolutePath
        }
        val optDir = slotDir(ToolchainSlot.ALPINE_ROOTFS_OPTIONAL)
        return if (optDir.exists() && findMarkerFile(optDir, "etc/alpine-release") != null) {
            optDir.absolutePath
        } else null
    }

    /**
     * Collects existing executable `bin/` directories from installed local toolchains
     * (OpenJDK, Android SDK build-tools, NDK/CMake, Alpine rootfs) for the Interactive Terminal's `PATH`.
     */
    fun collectExecutableBinDirs(): List<String> {
        val dirs = LinkedHashSet<String>()
        resolveJavaHome()?.let { javaHome ->
            File(javaHome, "bin").takeIf { it.isDirectory }?.let { dirs.add(it.absolutePath) }
        }
        resolveAapt2Path()?.let { aapt2 ->
            File(aapt2).parentFile?.takeIf { it.isDirectory }?.let { dirs.add(it.absolutePath) }
        }
        resolveNdkHome()?.let { ndkHome ->
            File(ndkHome).takeIf { it.isDirectory }?.let { dirs.add(it.absolutePath) }
            File(ndkHome, "cmake/bin").takeIf { it.isDirectory }?.let { dirs.add(it.absolutePath) }
        }
        resolveProotBinary()?.let { proot ->
            File(proot).parentFile?.takeIf { it.isDirectory }?.let { dirs.add(it.absolutePath) }
        }
        resolveLinuxRootfs()?.let { rootfs ->
            File(rootfs, "bin").takeIf { it.isDirectory }?.let { dirs.add(it.absolutePath) }
            File(rootfs, "usr/bin").takeIf { it.isDirectory }?.let { dirs.add(it.absolutePath) }
        }
        return dirs.toList()
    }

    /**
     * Validates archive filename extension before import/extraction.
     */
    fun validateArchiveName(fileName: String): ArchiveFormat? {
        val lower = fileName.lowercase()
        return when {
            lower.endsWith(".jar") -> ArchiveFormat.JAR
            lower.endsWith(".zip") -> ArchiveFormat.ZIP
            lower.endsWith(".tar.gz") || lower.endsWith(".tgz") -> ArchiveFormat.TAR_GZ
            lower.endsWith(".tar.xz") || lower.endsWith(".txz") -> ArchiveFormat.TAR_XZ
            else -> null
        }
    }

    /**
     * Imports a local toolchain archive stream (`.jar`, `.zip`, `.tar.gz`, `.tgz`, `.tar.xz`) into [slot]
     * with optional SHA-256 digest verification and strict Zip-Slip / Tar-Slip confinement.
     */
    fun importArchiveStream(
        slot: ToolchainSlot,
        fileName: String,
        inputStream: InputStream,
        expectedSha256: String? = null
    ): Int {
        val format = validateArchiveName(fileName)
            ?: throw IllegalArgumentException("Unsupported toolchain archive format: $fileName (expected .jar, .zip, .tar.gz, or .tar.xz)")

        if (format == ArchiveFormat.JAR && slot != ToolchainSlot.BUNDLETOOL_JAR) {
            throw IllegalArgumentException(".jar import is only supported for the bundletool-jar slot")
        }

        val targetDir = slotDir(slot).apply { mkdirs() }
        val digest = MessageDigest.getInstance("SHA-256")
        val digestStream = DigestInputStream(BufferedInputStream(inputStream), digest)

        val extractedCount = when (format) {
            ArchiveFormat.JAR -> copyJarConfined(digestStream, targetDir, maxBytes = MAX_BUNDLETOOL_JAR_BYTES)
            ArchiveFormat.ZIP -> extractZipConfined(digestStream, targetDir)
            ArchiveFormat.TAR_GZ -> extractTarStreamConfined(GZIPInputStream(digestStream), targetDir)
            ArchiveFormat.TAR_XZ -> extractTarStreamConfined(XZCompressorInputStream(digestStream), targetDir)
        }

        if (!expectedSha256.isNullOrBlank()) {
            val actualHex = digest.digest().joinToString("") { "%02x".format(it) }
            if (!actualHex.equals(expectedSha256.trim(), ignoreCase = true)) {
                targetDir.deleteRecursively()
                throw SecurityException("SHA-256 verification failed: expected $expectedSha256, got $actualHex")
            }
        }
        return extractedCount
    }

    /**
     * Online one-tap resumable HTTP downloader with live progress callback, optional SHA-256 check,
     * and streaming extraction into `filesDir/toolchains/<slot>/`.
     */
    suspend fun downloadAndInstallOnline(
        slot: ToolchainSlot,
        downloadUrl: String = slot.defaultDownloadUrl,
        expectedSha256: String? = null,
        onProgress: (percent: Int, message: String) -> Unit
    ): ToolchainStatus = withContext(Dispatchers.IO) {
        val parsed = URL(downloadUrl)
        if (slot == ToolchainSlot.BUNDLETOOL_JAR) {
            require(parsed.protocol == "https") {
                "Only HTTPS download URLs are permitted for bundletool.jar"
            }
        } else {
            require(parsed.protocol == "https" || parsed.protocol == "http") {
                "Only HTTPS/HTTP download URLs are permitted"
            }
        }

        val downloadsDir = File(toolchainsRoot, ".downloads").apply { mkdirs() }
        val defaultExt = if (slot == ToolchainSlot.BUNDLETOOL_JAR) "jar" else "tar.gz"
        val inferredName = parsed.path.substringAfterLast('/').ifBlank { "${slot.id}.$defaultExt" }
        val safeName = if (validateArchiveName(inferredName) != null) inferredName else "${slot.id}.$defaultExt"
        val partFile = File(downloadsDir, "$safeName.part")

        var downloadedBytes = if (partFile.exists()) partFile.length() else 0L
        val conn = (parsed.openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "PatchForge-IDE/1.0")
            if (downloadedBytes > 0L) {
                setRequestProperty("Range", "bytes=$downloadedBytes-")
            }
        }

        try {
            val code = conn.responseCode
            val resumeAccepted = code == HttpURLConnection.HTTP_PARTIAL
            if (code != HttpURLConnection.HTTP_OK && !resumeAccepted) {
                throw IllegalStateException("Download failed with HTTP $code")
            }
            if (!resumeAccepted) {
                downloadedBytes = 0L
            }
            val contentLen = conn.contentLengthLong
            val totalExpected = if (contentLen > 0L) downloadedBytes + contentLen else -1L

            onProgress(1, "Downloading ${slot.title}…")
            conn.inputStream.use { input ->
                FileOutputStream(partFile, resumeAccepted).use { output ->
                    val buf = ByteArray(16_384)
                    var lastPct = -1
                    var read = input.read(buf)
                    while (read != -1) {
                        output.write(buf, 0, read)
                        downloadedBytes += read
                        val pct = if (totalExpected > 0L) {
                            ((downloadedBytes * 85L) / totalExpected).toInt().coerceIn(1, 85)
                        } else 40
                        if (pct != lastPct) {
                            lastPct = pct
                            onProgress(pct, "Downloading ${formatBytes(downloadedBytes)}…")
                        }
                        read = input.read(buf)
                    }
                }
            }
        } finally {
            conn.disconnect()
        }

        onProgress(90, "Extracting ${slot.title}…")
        FileInputStream(partFile).use { fis ->
            importArchiveStream(slot, safeName, fis, expectedSha256)
        }
        partFile.delete()
        onProgress(100, "${slot.title} installed")
        inspectSlot(slot)
    }

    private fun copyJarConfined(input: InputStream, targetDir: File, maxBytes: Long): Int {
        val dest = File(targetDir, "bundletool-all.jar")
        val buf = ByteArray(16_384)
        var total = 0L
        FileOutputStream(dest).use { fos ->
            var read = input.read(buf)
            while (read != -1) {
                total += read
                if (total > maxBytes) {
                    fos.close()
                    dest.delete()
                    throw SecurityException("bundletool.jar exceeds maximum allowed size (${formatBytes(maxBytes)})")
                }
                fos.write(buf, 0, read)
                read = input.read(buf)
            }
        }
        if (total == 0L) {
            dest.delete()
            throw IllegalArgumentException("Empty .jar file cannot be installed")
        }
        return 1
    }

    private fun extractZipConfined(input: InputStream, targetDir: File): Int {
        var count = 0
        val buf = ByteArray(8192)
        ZipInputStream(input).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val dest = ZipWorkspaceManager.validateZipEntryDestination(targetDir, entry.name)
                if (entry.isDirectory) {
                    dest.mkdirs()
                } else {
                    dest.parentFile?.mkdirs()
                    FileOutputStream(dest).use { fos ->
                        var read = zis.read(buf)
                        while (read != -1) {
                            fos.write(buf, 0, read)
                            read = zis.read(buf)
                        }
                    }
                    if (isExecutablePath(entry.name)) dest.setExecutable(true, true)
                    count++
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return count
    }

    /**
     * Genuine Apache Commons Compress TAR streaming extractor supporting PAX/GNU long names,
     * `.tar.gz`, and `.tar.xz` (via Tukaani XZ) with strict Tar-Slip canonical path validation.
     */
    private fun extractTarStreamConfined(input: InputStream, targetDir: File): Int {
        var count = 0
        val buf = ByteArray(16_384)
        TarArchiveInputStream(BufferedInputStream(input)).use { tis ->
            var entry = tis.nextEntry
            while (entry != null) {
                val rawName = entry.name.orEmpty().trim()
                if (rawName.isNotBlank() && !entry.isPaxHeader && !entry.isGlobalPaxHeader) {
                    val dest = ZipWorkspaceManager.validateZipEntryDestination(targetDir, rawName)
                    if (entry.isDirectory) {
                        dest.mkdirs()
                    } else if (entry.isFile) {
                        dest.parentFile?.mkdirs()
                        FileOutputStream(dest).use { fos ->
                            var read = tis.read(buf)
                            while (read != -1) {
                                fos.write(buf, 0, read)
                                read = tis.read(buf)
                            }
                        }
                        if (isExecutablePath(rawName) || (entry.mode and 0b001_000_000) != 0) {
                            dest.setExecutable(true, true)
                        }
                        count++
                    }
                }
                entry = tis.nextEntry
            }
        }
        return count
    }

    /**
     * Queries GitHub Releases API (when online) for the latest ARM64 open-source toolchain releases
     * (`HomuHomu833/android-ndk-custom` and `lzhiyong/android-sdk-tools`).
     */
    suspend fun fetchLatestOpenSourceReleases(githubToken: String? = null): Map<ToolchainSlot, ResolvedToolchainRelease> =
        withContext(Dispatchers.IO) {
            val results = LinkedHashMap<ToolchainSlot, ResolvedToolchainRelease>()
            fetchLatestGitHubReleaseAsset(
                slot = ToolchainSlot.ANDROID_NDK_ARM64,
                repoFullName = "HomuHomu833/android-ndk-custom",
                assetMatcher = { name ->
                    val lower = name.lowercase()
                    (lower.contains("aarch64") || lower.contains("arm64")) &&
                        (lower.endsWith(".tar.xz") || lower.endsWith(".tar.gz") || lower.endsWith(".zip"))
                },
                githubToken = githubToken
            )?.let { results[ToolchainSlot.ANDROID_NDK_ARM64] = it }

            fetchLatestGitHubReleaseAsset(
                slot = ToolchainSlot.ANDROID_SDK_ARM64,
                repoFullName = "lzhiyong/android-sdk-tools",
                assetMatcher = { name ->
                    val lower = name.lowercase()
                    (lower.contains("aarch64") || lower.contains("arm64")) &&
                        (lower.endsWith(".zip") || lower.endsWith(".tar.xz") || lower.endsWith(".tar.gz"))
                },
                githubToken = githubToken
            )?.let { results[ToolchainSlot.ANDROID_SDK_ARM64] = it }

            fetchLatestGitHubReleaseAsset(
                slot = ToolchainSlot.BUNDLETOOL_JAR,
                repoFullName = "google/bundletool",
                assetMatcher = { name ->
                    val lower = name.lowercase()
                    lower.contains("bundletool") && lower.endsWith(".jar")
                },
                githubToken = githubToken
            )?.let { results[ToolchainSlot.BUNDLETOOL_JAR] = it }

            results
        }

    private fun fetchLatestGitHubReleaseAsset(
        slot: ToolchainSlot,
        repoFullName: String,
        assetMatcher: (String) -> Boolean,
        githubToken: String?
    ): ResolvedToolchainRelease? {
        val url = URL("https://api.github.com/repos/$repoFullName/releases/latest")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12_000
            readTimeout = 15_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("User-Agent", "PatchForge-IDE/1.0")
            if (!githubToken.isNullOrBlank()) {
                setRequestProperty("Authorization", "Bearer ${githubToken.trim()}")
            }
        }
        return try {
            if (conn.responseCode !in 200..299) return null
            val body = conn.inputStream.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
            val json = JSONObject(body)
            val tag = json.optString("tag_name", "latest")
            val assets = json.optJSONArray("assets") ?: return null
            for (i in 0 until assets.length()) {
                val asset = assets.getJSONObject(i)
                val name = asset.optString("name", "")
                val dlUrl = asset.optString("browser_download_url", "")
                val size = asset.optLong("size", 0L)
                if (name.isNotBlank() && dlUrl.startsWith("https://") && assetMatcher(name)) {
                    return ResolvedToolchainRelease(
                        slot = slot,
                        tagName = tag,
                        assetName = name,
                        downloadUrl = dlUrl,
                        sizeBytes = size
                    )
                }
            }
            null
        } catch (_: Exception) {
            null
        } finally {
            conn.disconnect()
        }
    }

    private fun isExecutablePath(path: String): Boolean {
        return path.contains("/bin/") || path.endsWith("aapt2") || path.endsWith("aidl") ||
            path.endsWith("zipalign") || path.endsWith("proot") || path.endsWith("ndk-build") ||
            path.endsWith("cmake") || path.endsWith("ninja")
    }

    private fun findMarkerFile(dir: File, markerRelPath: String): File? {
        val direct = File(dir, markerRelPath)
        if (direct.exists()) return direct
        // Also check one nested level (common when archives contain a top-level folder like jdk-17.0.12/)
        val subDirs = dir.listFiles()?.filter { it.isDirectory } ?: return null
        for (sub in subDirs) {
            val nested = File(sub, markerRelPath)
            if (nested.exists()) return nested
        }
        // Special check for versioned build-tools/<ver>/aapt2
        if (markerRelPath == "build-tools/aapt2") {
            return findFileByName(dir, "aapt2")
        }
        return null
    }

    private fun findFileByName(dir: File, name: String, maxDepth: Int = 4): File? {
        if (!dir.exists() || maxDepth < 0) return null
        val children = dir.listFiles() ?: return null
        for (c in children) {
            if (!c.isDirectory && c.name == name) return c
        }
        for (c in children) {
            if (c.isDirectory) {
                findFileByName(c, name, maxDepth - 1)?.let { return it }
            }
        }
        return null
    }

    private fun computeDirSize(dir: File): Long {
        if (!dir.exists()) return 0L
        var total = 0L
        dir.walkTopDown().forEach { f ->
            if (f.isFile) total += f.length()
        }
        return total
    }

    enum class ArchiveFormat { JAR, ZIP, TAR_GZ, TAR_XZ }

    companion object {
        const val MAX_BUNDLETOOL_JAR_BYTES: Long = 128L * 1024L * 1024L

        fun formatBytes(bytes: Long): String {
            return when {
                bytes >= 1_073_741_824L -> "%.2f GB".format(bytes / 1_073_741_824.0)
                bytes >= 1_048_576L -> "%.1f MB".format(bytes / 1_048_576.0)
                bytes >= 1024L -> "%.1f KB".format(bytes / 1024.0)
                else -> "$bytes B"
            }
        }
    }
}
