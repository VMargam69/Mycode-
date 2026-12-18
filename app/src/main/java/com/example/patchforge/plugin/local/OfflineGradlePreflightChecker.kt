package com.example.patchforge.plugin.local

import android.app.ActivityManager
import android.content.Context
import android.os.StatFs
import java.io.File

data class OfflineGradlePreflightReport(
    val canAttemptLocalGradle: Boolean,
    val freeStorageMb: Long,
    val availableRamMb: Long,
    val hasJdk21: Boolean,
    val hasArm64Aapt2: Boolean,
    val hasNdk: Boolean,
    val warnings: List<String>
)

/**
 * Stage 23 pure-Kotlin device pre-flight evaluator and `--offline` Gradle command builder.
 * Gives users honest storage/RAM/toolchain checks and injects `-Pandroid.aapt2FromMavenOverride`
 * automatically so on-device ARM64 Gradle builds never crash trying to run x86_64 aapt2.
 */
object OfflineGradlePreflightChecker {

    const val MIN_FREE_STORAGE_MB = 1200L
    const val MIN_AVAILABLE_RAM_MB = 1500L

    fun evaluatePreflight(
        freeStorageMb: Long,
        availableRamMb: Long,
        hasJdk21: Boolean,
        hasArm64Aapt2: Boolean,
        hasNdk: Boolean,
        projectNeedsNdk: Boolean
    ): OfflineGradlePreflightReport {
        val warnings = ArrayList<String>()

        if (freeStorageMb < MIN_FREE_STORAGE_MB) {
            warnings.add(
                "Low free storage (${freeStorageMb} MB available; at least ${MIN_FREE_STORAGE_MB} MB recommended for Gradle cache and build outputs). Use GitHub Cloud Build instead."
            )
        }
        if (availableRamMb < MIN_AVAILABLE_RAM_MB) {
            warnings.add(
                "Low available RAM (${availableRamMb} MB free; at least ${MIN_AVAILABLE_RAM_MB} MB recommended for Kotlin/AGP Gradle builds). Close background apps or use GitHub Cloud Build."
            )
        }
        if (!hasJdk21) {
            warnings.add(
                "OpenJDK 21 ARM64 is missing. Install Temurin JDK 21 in Toolchain Manager for AGP 9.x, Jetpack Compose, Room/KSP, and Android SDK 36."
            )
        }
        if (!hasArm64Aapt2) {
            warnings.add(
                "ARM64 aapt2 binary is missing. Install Android SDK ARM64 (lzhiyong/android-sdk-tools) so Gradle can compile resources natively."
            )
        }
        if (projectNeedsNdk && !hasNdk) {
            warnings.add(
                "This project contains C++/NDK sources, but Android NDK r30 ARM64 is not installed yet (~157 MB lightweight musl build)."
            )
        }

        val canAttempt = freeStorageMb >= MIN_FREE_STORAGE_MB &&
            availableRamMb >= MIN_AVAILABLE_RAM_MB &&
            hasJdk21 &&
            hasArm64Aapt2 &&
            (!projectNeedsNdk || hasNdk)

        return OfflineGradlePreflightReport(
            canAttemptLocalGradle = canAttempt,
            freeStorageMb = freeStorageMb,
            availableRamMb = availableRamMb,
            hasJdk21 = hasJdk21,
            hasArm64Aapt2 = hasArm64Aapt2,
            hasNdk = hasNdk,
            warnings = warnings
        )
    }

    fun inspectDevice(
        context: Context,
        filesDir: File,
        hasJdk21: Boolean,
        hasArm64Aapt2: Boolean,
        hasNdk: Boolean,
        projectNeedsNdk: Boolean
    ): OfflineGradlePreflightReport {
        val freeStorageMb = runCatching {
            val stat = StatFs(filesDir.absolutePath)
            stat.availableBytes / (1024L * 1024L)
        }.getOrDefault(0L)

        val availableRamMb = runCatching {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val memInfo = ActivityManager.MemoryInfo()
            am?.getMemoryInfo(memInfo)
            memInfo.availMem / (1024L * 1024L)
        }.getOrDefault(0L)

        return evaluatePreflight(
            freeStorageMb = freeStorageMb,
            availableRamMb = availableRamMb,
            hasJdk21 = hasJdk21,
            hasArm64Aapt2 = hasArm64Aapt2,
            hasNdk = hasNdk,
            projectNeedsNdk = projectNeedsNdk
        )
    }

    fun projectContainsNdkSources(projectDir: File?): Boolean {
        if (projectDir == null || !projectDir.exists() || !projectDir.isDirectory) return false
        val cppDir = File(projectDir, "app/src/main/cpp")
        if (cppDir.exists() && cppDir.isDirectory && cppDir.listFiles()?.isNotEmpty() == true) {
            return true
        }
        return File(projectDir, "app/src/main/cpp/CMakeLists.txt").exists() ||
            File(projectDir, "CMakeLists.txt").exists()
    }

    fun probeExecAllowed(binFile: File?): Boolean {
        if (binFile == null || !binFile.exists() || !binFile.isFile) return false
        return runCatching {
            binFile.setExecutable(true, true)
            binFile.canExecute()
        }.getOrDefault(false)
    }

    fun buildOfflineGradleArgs(
        task: String,
        aapt2Path: String?,
        useOfflineFlag: Boolean,
        ndkDirPath: String?
    ): List<String> {
        val args = ArrayList<String>()
        if (task.isNotBlank()) args.add(task.trim())
        args.add("--no-daemon")
        args.add("--stacktrace")
        if (useOfflineFlag) {
            args.add("--offline")
        }
        if (!aapt2Path.isNullOrBlank()) {
            args.add("-Pandroid.aapt2FromMavenOverride=${aapt2Path.trim()}")
        }
        if (!ndkDirPath.isNullOrBlank()) {
            args.add("-Pandroid.ndkPath=${ndkDirPath.trim()}")
        }
        return args
    }
}
