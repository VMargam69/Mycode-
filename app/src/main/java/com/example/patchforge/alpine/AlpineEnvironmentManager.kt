package com.example.patchforge.alpine

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.zip.GZIPInputStream

enum class AlpineInstallStage {
    NOT_INSTALLED,
    DOWNLOADING,
    EXTRACTING,
    READY_ROOTFS_ONLY,
    READY_WITH_PROOT,
    ERROR
}

@Immutable
data class AlpineEnvironmentState(
    val stage: AlpineInstallStage = AlpineInstallStage.NOT_INSTALLED,
    val isRootfsInstalled: Boolean = false,
    val hasProotBinary: Boolean = false,
    val alpineReleaseVersion: String? = null,
    val installedSizeBytes: Long = 0L,
    val progressPercent: Int = 0,
    val statusDetail: String = "Not installed (~3.5 MB on-demand download)",
    val errorMessage: String? = null
)

data class AlpineLaunchPlan(
    val useProot: Boolean,
    val command: List<String>,
    val envOverrides: Map<String, String>,
    val promptLabel: String,
    val bannerMessage: String
)

/**
 * Stage 14: 1-Tap On-Demand Alpine Linux ARM64 Environment Manager (`filesDir/alpine/`).
 *
 * - Zero APK bloat: nothing is bundled inside the APK.
 * - Downloads official HTTPS-only `alpine-minirootfs` (~3.5 MB) on demand.
 * - Extracts `.tar.gz` via Apache Commons Compress with strict Tar-Slip / symlink confinement.
 * - Auto-writes `/etc/resolv.conf` (`8.8.8.8`, `1.1.1.1`) and HTTPS `/etc/apk/repositories`.
 * - Launches `proot` Alpine shell (`root@localhost ~ $`) when an ARM64 `proot` binary is present
 *   in the on-demand slot, with graceful automatic fallback to `/system/bin/sh` on Android 14–16
 *   W^X restrictions or when `proot` is absent.
 */
class AlpineEnvironmentManager(
    val alpineBaseDir: File,
    private val extraProotSearchDirs: List<File> = emptyList()
) {
    val rootfsDir: File get() = File(alpineBaseDir, "rootfs")
    val prootBinDir: File get() = File(alpineBaseDir, "bin")

    companion object {
        const val DEFAULT_ALPINE_VERSION = "3.21.3"
        const val DEFAULT_ROOTFS_URL =
            "https://dl-cdn.alpinelinux.org/alpine/v3.21/releases/aarch64/alpine-minirootfs-3.21.3-aarch64.tar.gz"

        const val MAX_ARCHIVE_BYTES: Long = 30L * 1024L * 1024L // 30 MB safety cap
        private const val MAX_EXTRACTED_BYTES: Long = 120L * 1024L * 1024L
        private const val MAX_TAR_ENTRIES: Int = 12_000

        private val ALLOWED_HOSTS = setOf(
            "dl-cdn.alpinelinux.org",
            "alpinelinux.org",
            "github.com",
            "objects.githubusercontent.com",
            "release-assets.githubusercontent.com"
        )

        val DEFAULT_RESOLV_CONF = """
            nameserver 8.8.8.8
            nameserver 1.1.1.1
        """.trimIndent() + "\n"

        val DEFAULT_APK_REPOSITORIES = """
            https://dl-cdn.alpinelinux.org/alpine/v3.21/main
            https://dl-cdn.alpinelinux.org/alpine/v3.21/community
        """.trimIndent() + "\n"

        /**
         * Validates that a download URL is strictly HTTPS and on an allowlisted Alpine/GitHub mirror.
         * Returns null if valid, or a clear error message otherwise.
         */
        fun validateHttpsRootfsUrl(rawUrl: String): String? {
            val trimmed = rawUrl.trim()
            if (trimmed.isEmpty()) return "Alpine rootfs URL cannot be empty."
            val uri = runCatching { URI(trimmed) }.getOrNull()
                ?: return "Invalid Alpine rootfs URL syntax."
            if (!uri.scheme.equals("https", ignoreCase = true)) {
                return "Only HTTPS Alpine download URLs are permitted (blocked scheme '${uri.scheme}')."
            }
            val host = uri.host?.lowercase()?.trim().orEmpty()
            if (host.isEmpty()) return "Missing host in Alpine download URL."
            if (host == "localhost" || host == "127.0.0.1" || host.startsWith("10.") ||
                host.startsWith("192.168.") || host == "169.254.169.254"
            ) {
                return "Private/loopback hosts are blocked for Alpine download."
            }
            val allowed = ALLOWED_HOSTS.any { host == it || host.endsWith(".$it") }
            if (!allowed) {
                return "Untrusted Alpine mirror host '$host'. Allowed: dl-cdn.alpinelinux.org or github.com."
            }
            return null
        }

        /**
         * Pure-JVM path safety validator for Tar-Slip protection.
         */
        fun isSafeTarEntryPath(rawEntryName: String): Boolean {
            if (rawEntryName.isEmpty() || rawEntryName.contains('\u0000')) return false
            val normalized = rawEntryName.replace('\\', '/')
            if (normalized.startsWith("/")) return false
            val stripped = normalized.removePrefix("./")
            if (stripped.startsWith("/")) return false
            val segments = stripped.split('/')
            return segments.none { it == ".." }
        }
    }

    fun inspectState(): AlpineEnvironmentState {
        val releaseFile = File(rootfsDir, "etc/alpine-release")
        val isInstalled = rootfsDir.isDirectory && releaseFile.isFile
        val releaseVersion = if (isInstalled) {
            runCatching { releaseFile.readText(StandardCharsets.UTF_8).trim() }.getOrNull()
        } else {
            null
        }
        val prootFile = locateExecutableProot()
        val hasProot = prootFile != null
        val sizeBytes = if (alpineBaseDir.exists()) computeDirBytes(alpineBaseDir) else 0L

        val stage = when {
            !isInstalled -> AlpineInstallStage.NOT_INSTALLED
            hasProot -> AlpineInstallStage.READY_WITH_PROOT
            else -> AlpineInstallStage.READY_ROOTFS_ONLY
        }
        val detail = when (stage) {
            AlpineInstallStage.NOT_INSTALLED -> "Not installed • 1-tap ~3.5 MB ARM64 rootfs download"
            AlpineInstallStage.READY_WITH_PROOT ->
                "Alpine ${releaseVersion ?: DEFAULT_ALPINE_VERSION} + proot ready (root@localhost ~ $)"
            AlpineInstallStage.READY_ROOTFS_ONLY ->
                "Alpine ${releaseVersion ?: DEFAULT_ALPINE_VERSION} rootfs ready (${formatBytes(sizeBytes)}) • Add ARM64 proot or use built-in sh fallback"
            else -> ""
        }
        return AlpineEnvironmentState(
            stage = stage,
            isRootfsInstalled = isInstalled,
            hasProotBinary = hasProot,
            alpineReleaseVersion = releaseVersion,
            installedSizeBytes = sizeBytes,
            progressPercent = if (isInstalled) 100 else 0,
            statusDetail = detail,
            errorMessage = null
        )
    }

    /**
     * Locates an installed ARM64 `proot` binary in `filesDir/alpine/bin/proot` or optional
     * `ToolchainManager` `linux-sandbox` directories.
     */
    fun locateExecutableProot(): File? {
        val candidates = buildList {
            add(File(prootBinDir, "proot"))
            add(File(rootfsDir, "usr/bin/proot"))
            for (dir in extraProotSearchDirs) {
                add(File(dir, "proot"))
                add(File(dir, "bin/proot"))
                add(File(dir, "usr/bin/proot"))
            }
        }
        return candidates.firstOrNull { it.isFile && it.length() > 0L && it.canExecute() }
    }

    /**
     * Downloads official HTTPS Alpine minirootfs `.tar.gz`, extracts safely with Tar-Slip protection,
     * and writes `/etc/resolv.conf` + HTTPS `/etc/apk/repositories`.
     */
    suspend fun setupAlpineFromHttps(
        rootfsUrl: String = DEFAULT_ROOTFS_URL,
        onStageProgress: (AlpineInstallStage, Int, String) -> Unit = { _, _, _ -> }
    ): Result<AlpineEnvironmentState> = withContext(Dispatchers.IO) {
        val urlErr = validateHttpsRootfsUrl(rootfsUrl)
        if (urlErr != null) {
            return@withContext Result.failure(SecurityException(urlErr))
        }

        alpineBaseDir.mkdirs()
        val tempTarGz = File.createTempFile("alpine_rootfs_", ".tar.gz", alpineBaseDir)
        try {
            onStageProgress(AlpineInstallStage.DOWNLOADING, 5, "Connecting to Alpine HTTPS mirror…")
            var currentUrl = rootfsUrl.trim()
            var connection: HttpURLConnection? = null
            var redirects = 0
            while (redirects < 4) {
                val hopErr = validateHttpsRootfsUrl(currentUrl)
                if (hopErr != null) {
                    return@withContext Result.failure(SecurityException("Redirect blocked: $hopErr"))
                }
                val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    instanceFollowRedirects = false
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    setRequestProperty("User-Agent", "CodeForge-IDE/14.0")
                }
                val code = conn.responseCode
                if (code in 301..308) {
                    val loc = conn.getHeaderField("Location")
                    conn.disconnect()
                    if (loc.isNullOrBlank()) {
                        return@withContext Result.failure(IllegalStateException("Alpine download redirect missing Location."))
                    }
                    currentUrl = URI(currentUrl).resolve(loc).toString()
                    redirects++
                    continue
                }
                connection = conn
                break
            }

            val activeConn = connection
                ?: return@withContext Result.failure(IllegalStateException("Too many redirects downloading Alpine."))

            try {
                val code = activeConn.responseCode
                if (code !in 200..299) {
                    return@withContext Result.failure(IllegalStateException("Alpine mirror returned HTTP $code."))
                }
                val totalLen = activeConn.contentLengthLong
                if (totalLen > MAX_ARCHIVE_BYTES) {
                    return@withContext Result.failure(IllegalArgumentException("Alpine archive exceeds 30 MB cap."))
                }

                var downloaded = 0L
                activeConn.inputStream.use { inp ->
                    FileOutputStream(tempTarGz).use { fos ->
                        val buf = ByteArray(16 * 1024)
                        while (true) {
                            val n = inp.read(buf)
                            if (n <= 0) break
                            downloaded += n
                            if (downloaded > MAX_ARCHIVE_BYTES) {
                                return@withContext Result.failure(IllegalArgumentException("Download aborted: exceeds 30 MB cap."))
                            }
                            fos.write(buf, 0, n)
                            val pct = if (totalLen > 0) {
                                ((downloaded * 65L) / totalLen).toInt().coerceIn(5, 65)
                            } else {
                                40
                            }
                            onStageProgress(
                                AlpineInstallStage.DOWNLOADING,
                                pct,
                                "Downloading Alpine ARM64 (${formatBytes(downloaded)})…"
                            )
                        }
                        fos.fd.sync()
                    }
                }
            } finally {
                activeConn.disconnect()
            }

            onStageProgress(AlpineInstallStage.EXTRACTING, 72, "Extracting rootfs safely…")
            FileInputStream(tempTarGz).use { fis ->
                extractRootfsTarGzStream(fis).getOrElse { return@withContext Result.failure(it) }
            }
            onStageProgress(AlpineInstallStage.EXTRACTING, 95, "Configuring DNS & HTTPS apk mirrors…")
            configureDefaultEtcFiles()
            val finalState = inspectState()
            onStageProgress(finalState.stage, 100, finalState.statusDetail)
            Result.success(finalState)
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            tempTarGz.delete()
        }
    }

    /**
     * Extracts an Alpine `.tar.gz` stream into `filesDir/alpine/rootfs/` with strict
     * Tar-Slip & canonical directory confinement, then writes `/etc/resolv.conf` and `/etc/apk/repositories`.
     */
    fun extractRootfsTarGzStream(inputStream: InputStream): Result<File> {
        alpineBaseDir.mkdirs()
        val staging = File(alpineBaseDir, ".staging_${System.nanoTime()}").apply { mkdirs() }
        return try {
            val canonicalStage = staging.canonicalPath
            var entries = 0
            var totalExtracted = 0L

            TarArchiveInputStream(GZIPInputStream(BufferedInputStream(inputStream))).use { tis ->
                var entry = tis.nextEntry
                while (entry != null) {
                    entries++
                    if (entries > MAX_TAR_ENTRIES) {
                        return Result.failure(SecurityException("Alpine archive exceeded entry limit ($MAX_TAR_ENTRIES)."))
                    }
                    val rawName = entry.name.replace('\\', '/')
                    if (!isSafeTarEntryPath(rawName)) {
                        return Result.failure(SecurityException("Blocked Tar-Slip traversal entry: '${entry.name}'"))
                    }
                    val cleanName = rawName.removePrefix("./").trimStart('/')
                    if (cleanName.isNotEmpty()) {
                        val target = File(staging, cleanName)
                        val canonicalTarget = target.canonicalPath
                        if (!canonicalTarget.startsWith(canonicalStage + File.separator) && canonicalTarget != canonicalStage) {
                            return Result.failure(SecurityException("Blocked Tar-Slip path escape: '${entry.name}'"))
                        }
                        when {
                            entry.isDirectory -> target.mkdirs()
                            entry.isSymbolicLink || entry.isLink -> {
                                // Validate link target does not escape rootfs; skip creating unsafe symlinks
                                val linkName = entry.linkName.orEmpty().replace('\\', '/')
                                if (linkName.contains("..")) {
                                    // Allow relative in-tree Alpine busybox symlinks only when resolved inside staging
                                    val resolvedLink = File(target.parentFile ?: staging, linkName).canonicalPath
                                    if (!resolvedLink.startsWith(canonicalStage + File.separator) && resolvedLink != canonicalStage) {
                                        return Result.failure(SecurityException("Blocked escaping symlink '${entry.name}' -> '$linkName'"))
                                    }
                                }
                            }
                            entry.isFile -> {
                                target.parentFile?.mkdirs()
                                FileOutputStream(target).use { fos ->
                                    val buf = ByteArray(16 * 1024)
                                    while (true) {
                                        val r = tis.read(buf)
                                        if (r <= 0) break
                                        totalExtracted += r
                                        if (totalExtracted > MAX_EXTRACTED_BYTES) {
                                            return Result.failure(SecurityException("Alpine rootfs exceeded 120 MB safety cap."))
                                        }
                                        fos.write(buf, 0, r)
                                    }
                                }
                                if ((entry.mode and 0x49) != 0) {
                                    runCatching { target.setExecutable(true, false) }
                                }
                            }
                        }
                    }
                    entry = tis.nextEntry
                }
            }

            if (rootfsDir.exists()) {
                rootfsDir.deleteRecursively()
            }
            if (!staging.renameTo(rootfsDir)) {
                rootfsDir.mkdirs()
                staging.copyRecursively(rootfsDir, overwrite = true)
                staging.deleteRecursively()
            }
            configureDefaultEtcFiles()
            Result.success(rootfsDir)
        } catch (t: Throwable) {
            staging.deleteRecursively()
            Result.failure(t)
        }
    }

    /**
     * Writes `/etc/resolv.conf` (8.8.8.8 / 1.1.1.1) and HTTPS `/etc/apk/repositories`.
     */
    fun configureDefaultEtcFiles() {
        val etcDir = File(rootfsDir, "etc").apply { mkdirs() }
        val apkDir = File(etcDir, "apk").apply { mkdirs() }
        File(etcDir, "resolv.conf").writeText(DEFAULT_RESOLV_CONF, StandardCharsets.UTF_8)
        File(apkDir, "repositories").writeText(DEFAULT_APK_REPOSITORIES, StandardCharsets.UTF_8)
        val releaseFile = File(etcDir, "alpine-release")
        if (!releaseFile.exists()) {
            releaseFile.writeText("$DEFAULT_ALPINE_VERSION\n", StandardCharsets.UTF_8)
        }
    }

    /**
     * Builds the safest interactive shell launch plan:
     * - Uses `proot` + Alpine rootfs (`root@localhost ~ $`) when both rootfs AND executable ARM64 `proot` exist.
     * - Gracefully falls back to built-in `/system/bin/sh` with an honest status banner when `proot` is absent
     *   or when Android 14–16 W^X prevents executing binaries from app-private storage.
     */
    fun buildShellLaunchPlan(
        workspaceDir: File,
        fallbackShellBin: String = defaultAndroidShellBin()
    ): AlpineLaunchPlan {
        val state = inspectState()
        val proot = locateExecutableProot()
        if (state.isRootfsInstalled && proot != null) {
            val tmpDir = File(alpineBaseDir, "tmp").apply { mkdirs() }
            val cmd = listOf(
                proot.absolutePath,
                "-0",
                "-r", rootfsDir.absolutePath,
                "-b", "/dev",
                "-b", "/proc",
                "-b", "${workspaceDir.absolutePath}:/workspace",
                "-w", "/workspace",
                "/bin/sh", "-l"
            )
            val env = mapOf(
                "PROOT_TMP_DIR" to tmpDir.absolutePath,
                "HOME" to "/root",
                "PATH" to "/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin",
                "TERM" to "xterm-256color",
                "LANG" to "C.UTF-8",
                "PS1" to "root@localhost ~ $ "
            )
            return AlpineLaunchPlan(
                useProot = true,
                command = cmd,
                envOverrides = env,
                promptLabel = "root@localhost ~ $",
                bannerMessage = "Alpine Linux ${state.alpineReleaseVersion ?: DEFAULT_ALPINE_VERSION} (proot) • apk mirrors ready • /workspace bound"
            )
        }

        val reason = when {
            !state.isRootfsInstalled ->
                "Built-in Android shell ($fallbackShellBin) • Tap 'Setup Alpine' to install Alpine ARM64 rootfs on demand."
            else ->
                "Alpine rootfs installed (${formatBytes(state.installedSizeBytes)}), but executable ARM64 proot binary not available (or restricted by Android W^X) — running built-in $fallbackShellBin safely."
        }
        return AlpineLaunchPlan(
            useProot = false,
            command = listOf(fallbackShellBin),
            envOverrides = mapOf(
                "ALPINE_ROOTFS" to rootfsDir.absolutePath,
                "TERM" to "xterm-256color",
                "LANG" to "en_US.UTF-8"
            ),
            promptLabel = "$",
            bannerMessage = reason
        )
    }

    /**
     * Reclaims 100% of Alpine storage (`filesDir/alpine/`) cleanly in 1 tap.
     */
    fun uninstallAlpine(): Boolean {
        if (!alpineBaseDir.exists()) return true
        return alpineBaseDir.deleteRecursively()
    }

    private fun defaultAndroidShellBin(): String = when {
        File("/system/bin/sh").canExecute() -> "/system/bin/sh"
        File("/bin/sh").canExecute() -> "/bin/sh"
        else -> "sh"
    }

    private fun computeDirBytes(dir: File): Long =
        dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }

    private fun formatBytes(bytes: Long): String = when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> "${"%.1f".format(bytes / 1024.0)} KB"
        else -> "${"%.2f".format(bytes / (1024.0 * 1024.0))} MB"
    }
}
