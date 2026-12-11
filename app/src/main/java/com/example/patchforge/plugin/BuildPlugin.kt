package com.example.patchforge.plugin

import java.io.File

enum class BuildType {
    DEBUG_APK,
    RELEASE_AAB
}

data class BuildPluginResult(
    val success: Boolean,
    val outputArtifactPath: String? = null,
    val summaryMessage: String
)

/**
 * Stage 4 extensibility contract for pluggable offline and cloud Android build runners.
 */
interface BuildPlugin {
    val id: String
    val name: String
    val description: String
    val badge: String
    val isInstalled: Boolean

    suspend fun executeBuild(
        projectDir: File,
        buildType: BuildType,
        onLog: (String) -> Unit
    ): BuildPluginResult
}

/**
 * Registry holding the two Phase 1 scaffold slots prepared for Stage 4 installation.
 */
object BuildPluginRegistry {

    val registeredPlugins: List<BuildPlugin> = listOf(
        LocalOfflineAabBuilderSlot(),
        GitHubActionsCloudBuilderSlot()
    )
}

private class LocalOfflineAabBuilderSlot : BuildPlugin {
    override val id: String = "local_offline_aab_builder"
    override val name: String = "Local Offline AAB Builder (Proot Alpine + ARM64 NDK/SDK)"
    override val description: String =
        "Compiles full Gradle + Kotlin + C++17 NDK bundles 100% on-device using an isolated ARM64 toolchain."
    override val badge: String = "STAGE 4 • OFFLINE"
    override val isInstalled: Boolean = false

    override suspend fun executeBuild(
        projectDir: File,
        buildType: BuildType,
        onLog: (String) -> Unit
    ): BuildPluginResult {
        onLog("Plugin '$name' is ready for Stage 4 installation.")
        return BuildPluginResult(
            success = false,
            summaryMessage = "Ready for Stage 4 Installation"
        )
    }
}

private class GitHubActionsCloudBuilderSlot : BuildPlugin {
    override val id: String = "github_actions_cloud_builder"
    override val name: String = "GitHub Actions Cloud Builder (Fallback)"
    override val description: String =
        "Optional remote workflow trigger for signed APK/AAB builds when local compilation is not installed."
    override val badge: String = "STAGE 4 • FALLBACK"
    override val isInstalled: Boolean = false

    override suspend fun executeBuild(
        projectDir: File,
        buildType: BuildType,
        onLog: (String) -> Unit
    ): BuildPluginResult {
        onLog("Plugin '$name' is ready for Stage 4 installation.")
        return BuildPluginResult(
            success = false,
            summaryMessage = "Ready for Stage 4 Installation"
        )
    }
}
