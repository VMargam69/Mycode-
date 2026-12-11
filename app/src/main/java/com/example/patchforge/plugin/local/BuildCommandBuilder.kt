package com.example.patchforge.plugin.local

import com.example.patchforge.plugin.BuildType
import java.io.File

data class LocalBuildConfig(
    val projectDir: File,
    val buildType: BuildType,
    val offlineMode: Boolean = false,
    val aapt2Path: String? = null,
    val androidHome: String? = null,
    val androidNdkHome: String? = null,
    val javaHome: String? = null,
    val gradleUserHome: String? = null,
    val prootBinaryPath: String? = null,
    val linuxRootfsPath: String? = null,
    val keystorePath: String? = null,
    val keyAlias: String? = null,
    val storePassword: String? = null,
    val keyPassword: String? = null
)

data class BuiltCommandSpec(
    val command: List<String>,
    val environment: Map<String, String>,
    val gradleTask: String,
    val secretsToRedact: List<String>,
    val preflightWarnings: List<String>
)

/**
 * Deterministic Gradle/NDK command and environment builder for local ARM64 builds.
 * Injects `-Pandroid.aapt2FromMavenOverride`, `--offline`, toolchain env vars, and
 * keystore signing env vars while guaranteeing passwords NEVER appear in CLI arguments or logs.
 */
object BuildCommandBuilder {

    private val ENV_SECRET_REGEX = Regex(
        """(?i)\b(STORE_PASSWORD|KEY_PASSWORD|GITHUB_TOKEN|PAT|AUTHORIZATION)\s*([=:])\s*([^\s'"]+)"""
    )
    private val BEARER_TOKEN_REGEX = Regex("""(?i)(Bearer\s+)([A-Za-z0-9._\-]+)""")
    private val GH_TOKEN_REGEX = Regex("""\b(ghp_[A-Za-z0-9]{20,}|github_pat_[A-Za-z0-9_]{20,})\b""")

    fun build(config: LocalBuildConfig): BuiltCommandSpec {
        val warnings = ArrayList<String>()
        val gradleTask = config.buildType.gradleTask

        val gradleArgs = ArrayList<String>()
        val gradlewFile = File(config.projectDir, "gradlew")
        val gradleExecutable = if (gradlewFile.exists()) "./gradlew" else "gradle"

        if (!config.prootBinaryPath.isNullOrBlank() && !config.linuxRootfsPath.isNullOrBlank()) {
            gradleArgs.add(config.prootBinaryPath)
            gradleArgs.add("-0")
            gradleArgs.add("-r")
            gradleArgs.add(config.linuxRootfsPath)
            gradleArgs.add("-b")
            gradleArgs.add(config.projectDir.absolutePath)
            gradleArgs.add("-w")
            gradleArgs.add(config.projectDir.absolutePath)
            gradleArgs.add("/bin/sh")
            gradleArgs.add(gradleExecutable)
        } else {
            gradleArgs.add(gradleExecutable)
        }

        gradleArgs.add(gradleTask)
        gradleArgs.add("--console=plain")
        gradleArgs.add("--no-daemon")

        if (!config.aapt2Path.isNullOrBlank()) {
            gradleArgs.add("-Pandroid.aapt2FromMavenOverride=${config.aapt2Path}")
        } else {
            warnings.add("ARM64 aapt2 binary not detected; Gradle may fail on ARM64 without aapt2 override.")
        }

        if (config.offlineMode) {
            gradleArgs.add("--offline")
            val gradleCacheDir = config.gradleUserHome?.let { File(it, "caches/modules-2") }
            if (gradleCacheDir == null || !gradleCacheDir.exists()) {
                warnings.add("Offline mode enabled: ensure Maven dependencies were cached online at least once.")
            }
        }

        val env = LinkedHashMap<String, String>()
        config.androidHome?.takeIf { it.isNotBlank() }?.let { env["ANDROID_HOME"] = it }
        config.androidNdkHome?.takeIf { it.isNotBlank() }?.let { env["ANDROID_NDK_HOME"] = it }
        config.javaHome?.takeIf { it.isNotBlank() }?.let { env["JAVA_HOME"] = it }
        config.gradleUserHome?.takeIf { it.isNotBlank() }?.let { env["GRADLE_USER_HOME"] = it }

        val secrets = ArrayList<String>()
        // Signing secrets injected strictly via environment variables, never CLI flags
        config.keystorePath?.takeIf { it.isNotBlank() }?.let { env["KEYSTORE_PATH"] = it }
        config.keyAlias?.takeIf { it.isNotBlank() }?.let { env["KEY_ALIAS"] = it }
        config.storePassword?.takeIf { it.isNotBlank() }?.let { pw ->
            env["STORE_PASSWORD"] = pw
            secrets.add(pw)
        }
        config.keyPassword?.takeIf { it.isNotBlank() }?.let { pw ->
            env["KEY_PASSWORD"] = pw
            secrets.add(pw)
        }

        return BuiltCommandSpec(
            command = gradleArgs,
            environment = env,
            gradleTask = gradleTask,
            secretsToRedact = secrets,
            preflightWarnings = warnings
        )
    }

    /**
     * Scrubs any known secret values and common credential patterns from a build log line
     * before displaying or storing it in the console ring buffer.
     */
    fun redactSecrets(logLine: String, secrets: List<String>): String {
        var sanitized = logLine
        for (secret in secrets) {
            if (secret.length >= 2 && sanitized.contains(secret)) {
                sanitized = sanitized.replace(secret, "***REDACTED***")
            }
        }
        sanitized = BEARER_TOKEN_REGEX.replace(sanitized) { m ->
            "${m.groupValues[1]}***REDACTED***"
        }
        sanitized = GH_TOKEN_REGEX.replace(sanitized, "***REDACTED_TOKEN***")
        sanitized = ENV_SECRET_REGEX.replace(sanitized) { m ->
            "${m.groupValues[1]}${m.groupValues[2]}***REDACTED***"
        }
        return sanitized
    }

    /**
     * Locates the expected built `.aab` or `.apk` output artifact under `app/build/outputs/`.
     */
    fun locateOutputArtifact(projectDir: File, buildType: BuildType): File? {
        val candidates = when (buildType) {
            BuildType.RELEASE_AAB -> listOf(
                File(projectDir, "app/build/outputs/bundle/release/app-release.aab")
            )
            BuildType.RELEASE_APK -> listOf(
                File(projectDir, "app/build/outputs/apk/release/app-release.apk"),
                File(projectDir, "app/build/outputs/apk/release/app-release-unsigned.apk")
            )
            BuildType.DEBUG_APK -> listOf(
                File(projectDir, "app/build/outputs/apk/debug/app-debug.apk")
            )
        }
        return candidates.firstOrNull { it.exists() && it.isFile }
    }
}
