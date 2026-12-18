package com.example.patchforge.plugin.local

import com.example.patchforge.plugin.BuildPlugin
import com.example.patchforge.plugin.BuildPluginRegistry
import com.example.patchforge.plugin.BuildPluginResult
import com.example.patchforge.plugin.BuildType
import com.example.patchforge.plugin.toolchain.ToolchainManager
import com.example.patchforge.plugin.toolchain.ToolchainSlot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import kotlin.coroutines.coroutineContext

data class LocalSigningCredentials(
    val keystorePath: String? = null,
    val keyAlias: String? = null,
    val storePassword: String? = null,
    val keyPassword: String? = null
)

/**
 * Local Offline ARM64 `.aab` / `.apk` Build Plugin.
 * Runs Gradle + NDK via [BuildCommandBuilder], redacts all secrets from logs, locates
 * output artifacts, and verifies 16 KB ELF alignment via [ElfAlignmentChecker].
 */
class LocalOfflineBuildPlugin(
    private val toolchainManager: ToolchainManager,
    private val gradleUserHome: File,
    private val offlineModeProvider: () -> Boolean,
    private val signingCredentialsProvider: () -> LocalSigningCredentials
) : BuildPlugin {

    override val id: String = BuildPluginRegistry.LOCAL_OFFLINE_ID
    override val name: String = "Local Offline AAB Builder (Proot Alpine + ARM64 NDK/SDK)"
    override val description: String =
        "Compiles full Gradle + Kotlin + C++17 NDK projects 100% on-device using modular ARM64 toolchains."
    override val badge: String = "STAGE 4 • OFFLINE"

    override val isInstalled: Boolean
        get() {
            val jdkOk = toolchainManager.inspectSlot(ToolchainSlot.OPENJDK_21).isInstalled ||
                toolchainManager.inspectSlot(ToolchainSlot.OPENJDK_17).isInstalled
            val sdkOk = toolchainManager.inspectSlot(ToolchainSlot.ANDROID_SDK_ARM64).isInstalled
            return jdkOk && sdkOk
        }

    @Volatile
    private var activeProcess: Process? = null

    fun cancelActiveProcess() {
        activeProcess?.destroyForcibly()
        activeProcess = null
    }

    override suspend fun executeBuild(
        projectDir: File,
        buildType: BuildType,
        onLog: (String) -> Unit
    ): BuildPluginResult = withContext(Dispatchers.IO) {
        val signing = signingCredentialsProvider()
        val config = LocalBuildConfig(
            projectDir = projectDir,
            buildType = buildType,
            offlineMode = offlineModeProvider(),
            aapt2Path = toolchainManager.resolveAapt2Path(),
            androidHome = toolchainManager.resolveAndroidHome(),
            androidNdkHome = toolchainManager.resolveNdkHome(),
            javaHome = toolchainManager.resolveJavaHome(),
            gradleUserHome = gradleUserHome.apply { mkdirs() }.absolutePath,
            prootBinaryPath = toolchainManager.resolveProotBinary(),
            linuxRootfsPath = toolchainManager.resolveLinuxRootfs(),
            keystorePath = signing.keystorePath,
            keyAlias = signing.keyAlias,
            storePassword = signing.storePassword,
            keyPassword = signing.keyPassword
        )

        val spec = BuildCommandBuilder.build(config)
        fun emitSafe(line: String) {
            onLog(BuildCommandBuilder.redactSecrets(line, spec.secretsToRedact))
        }

        emitSafe("▶ Starting Local Offline Build (${buildType.label} — ${spec.gradleTask})")
        spec.preflightWarnings.forEach { emitSafe("WARNING: $it") }

        if (!isInstalled) {
            val missing = ToolchainSlot.entries
                .filter { !toolchainManager.inspectSlot(it).isInstalled }
                .joinToString(", ") { it.id }
            val msg = "Required ARM64 toolchains not installed yet: $missing. Install online or import local .tar.xz/.zip in Plugin Manager."
            emitSafe("e: $msg")
            return@withContext BuildPluginResult(success = false, summaryMessage = msg)
        }

        emitSafe("> Command: ${spec.command.joinToString(" ")}")

        val pb = ProcessBuilder(spec.command)
            .directory(projectDir)
            .redirectErrorStream(true)
        pb.environment().putAll(spec.environment)

        val process = try {
            pb.start()
        } catch (e: Exception) {
            val errMsg = "Failed to launch local build toolchain: ${e.message}"
            emitSafe("e: $errMsg")
            return@withContext BuildPluginResult(success = false, summaryMessage = errMsg)
        }
        activeProcess = process

        try {
            BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                var line = reader.readLine()
                while (line != null && coroutineContext.isActive) {
                    emitSafe(line)
                    line = reader.readLine()
                }
            }
            val exitCode = process.waitFor()
            if (exitCode != 0) {
                val failMsg = "Gradle exited with code $exitCode"
                emitSafe("BUILD FAILED — $failMsg")
                return@withContext BuildPluginResult(success = false, summaryMessage = failMsg)
            }

            val artifact = BuildCommandBuilder.locateOutputArtifact(projectDir, buildType)
            if (artifact == null) {
                val warnMsg = "BUILD SUCCESSFUL, but expected output artifact was not located under app/build/outputs/."
                emitSafe("WARNING: $warnMsg")
                return@withContext BuildPluginResult(success = true, summaryMessage = warnMsg)
            }

            val elfReport = ElfAlignmentChecker.inspectArchive(artifact)
            val aligned = elfReport.isCompliant16Kb
            if (elfReport.checkedLibraries.isNotEmpty()) {
                val statusLabel = if (aligned) "PASS" else "FAIL (${elfReport.unalignedLibraries.joinToString()})"
                emitSafe("16 KB ELF alignment: $statusLabel (${elfReport.checkedLibraries.size} native libs inspected)")
            }
            emitSafe("SUCCESS: Built ${artifact.name} (${ToolchainManager.formatBytes(artifact.length())})")
            BuildPluginResult(
                success = true,
                outputArtifactPath = artifact.absolutePath,
                outputArtifactSizeBytes = artifact.length(),
                elf16KbAligned = aligned,
                summaryMessage = "Built ${artifact.name} (${ToolchainManager.formatBytes(artifact.length())})"
            )
        } finally {
            activeProcess = null
            runCatching { process.destroy() }
        }
    }
}
