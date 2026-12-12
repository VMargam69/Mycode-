package com.example.patchforge.plugin

import java.io.File

enum class BuildType(val label: String, val gradleTask: String) {
    DEBUG_APK("Debug APK", ":app:assembleDebug"),
    RELEASE_APK("Release APK", ":app:assembleRelease"),
    RELEASE_AAB("Release AAB", ":app:bundleRelease")
}

data class BuildPluginResult(
    val success: Boolean,
    val outputArtifactPath: String? = null,
    val outputArtifactSizeBytes: Long = 0L,
    val elf16KbAligned: Boolean? = null,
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
 * Static plugin metadata descriptors used before runtime plugin instances are bound.
 */
object BuildPluginRegistry {

    const val LOCAL_OFFLINE_ID = "local_offline_aab_builder"
    const val GITHUB_ACTIONS_ID = "github_actions_cloud_builder"
    const val GITHUB_LIVE_WORKSPACE_ID = "github_live_workspace"

    val registeredPlugins: List<BuildPlugin> = listOf(
        PlaceholderBuildPlugin(
            id = LOCAL_OFFLINE_ID,
            name = "Local Offline AAB Builder (Proot Alpine + ARM64 NDK/SDK)",
            description = "Compiles full Gradle + Kotlin + C++17 NDK bundles 100% on-device using modular ARM64 toolchains.",
            badge = "STAGE 4 • OFFLINE"
        ),
        PlaceholderBuildPlugin(
            id = GITHUB_ACTIONS_ID,
            name = "GitHub Actions Cloud Builder (Fallback)",
            description = "Triggers remote GitHub Actions workflows via PAT and downloads finished .aab/.apk artifacts.",
            badge = "STAGE 4 • CLOUD"
        ),
        PlaceholderBuildPlugin(
            id = GITHUB_LIVE_WORKSPACE_ID,
            name = "GitHub Live Workspace Plugin (Direct Edit & Gists)",
            description = "Sign in with OAuth Device Flow or PAT to browse repositories, branches, and Gists directly inside Sora Editor.",
            badge = "STAGE 9 • BUILT-IN"
        )
    )
}

private class PlaceholderBuildPlugin(
    override val id: String,
    override val name: String,
    override val description: String,
    override val badge: String
) : BuildPlugin {
    override val isInstalled: Boolean = false

    override suspend fun executeBuild(
        projectDir: File,
        buildType: BuildType,
        onLog: (String) -> Unit
    ): BuildPluginResult {
        onLog("Configure '$name' in Plugin Manager to run builds.")
        return BuildPluginResult(success = false, summaryMessage = "Plugin not configured")
    }
}
