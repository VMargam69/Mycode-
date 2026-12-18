package com.example.patchforge.ui.state

import android.graphics.Bitmap
import com.example.patchforge.alpine.AlpineEnvironmentState
import com.example.patchforge.autopilot.AutopilotRunState
import com.example.patchforge.autopilot.guided.GuidedTestApkState
import com.example.patchforge.composepreview.ComposeWireframeParseResult
import com.example.patchforge.composepreview.SmartPreviewRouter
import com.example.patchforge.composepreview.SmartPreviewTarget
import com.example.patchforge.extplugins.ExternalPluginStoreState
import com.example.patchforge.github.ProjectGitHubConfig
import com.example.patchforge.github.live.GitHubLiveWorkspaceState
import com.example.patchforge.github.live.PendingRemoteCommitPrompt
import com.example.patchforge.github.live.PendingRemoteConflictPrompt
import com.example.patchforge.github.ci.PlayStoreComplianceReport
import com.example.patchforge.github.sync.GitHubSyncUiState
import com.example.patchforge.remote.RemoteServerUiState
import com.example.patchforge.guide.BeginnerMilestone
import com.example.patchforge.guide.GuideLanguage
import com.example.patchforge.guide.GuideScreenId
import com.example.patchforge.plugins.BuiltInProPluginId
import com.example.patchforge.plugins.BuiltInProPlugins
import com.example.patchforge.logcat.LogcatEntry
import com.example.patchforge.parser.ChunkEvaluation
import com.example.patchforge.parser.OverlapWarning
import com.example.patchforge.parser.PatchChunk
import com.example.patchforge.perfaudit.PerformanceAuditUiState
import com.example.patchforge.plugin.BuildPlugin
import com.example.patchforge.plugin.BuildPluginRegistry
import com.example.patchforge.plugin.BuildType
import com.example.patchforge.plugin.directbuild.DirectBuildEligibilityResult
import com.example.patchforge.plugin.github.GitHubActionsConfig
import com.example.patchforge.plugin.local.BuildConsoleState
import com.example.patchforge.plugin.local.BuildHistoryEntry
import com.example.patchforge.plugin.toolchain.ResolvedToolchainRelease
import com.example.patchforge.plugin.toolchain.ToolchainSlot
import com.example.patchforge.plugin.toolchain.ToolchainStatus
import com.example.patchforge.preview.XmlLayoutPreviewParser
import com.example.patchforge.preview.XmlPreviewParseResult
import com.example.patchforge.release.BuildFeaturesConfig
import com.example.patchforge.release.GradleReleaseInfo
import com.example.patchforge.release.KeystoreMetadata
import com.example.patchforge.release.ReleaseGuardrailCheck
import com.example.patchforge.release.VersionBumpPreview
import com.example.patchforge.search.ProjectSearchOptions
import com.example.patchforge.search.ProjectSearchResult
import com.example.patchforge.settings.IdeSettingsSnapshot
import com.example.patchforge.storage.SafLinkedFolderUiState
import com.example.patchforge.lsp.LspClientUiState
import com.example.patchforge.security.AppLockConfig
import com.example.patchforge.smarteditor.DetectedColorChip
import com.example.patchforge.smarteditor.QuickSymbolBarConfig
import com.example.patchforge.smarteditor.RainbowBracketAnalysis
import com.example.patchforge.terminal.TerminalSessionUiState
import com.example.patchforge.ui.components.DrawerRailTab
import com.example.patchforge.ui.components.IdeAlertItem
import com.example.patchforge.webpreview.WorkspaceWebAssetResolver
import com.example.patchforge.workflows.InstalledWorkflowPack
import com.example.patchforge.workspace.FileTreeNode
import com.example.patchforge.workspace.FlatFileNode
import com.example.patchforge.workspace.OpenEditorTab
import com.example.patchforge.workspace.ProjectCardMeta
import com.example.patchforge.plugin.local.OfflineGradlePreflightReport
import com.example.patchforge.storage.OfflineBuildArtifact
import com.example.patchforge.workspace.RecentFileEntry
import com.example.patchforge.workspace.RecentProjectEntry
import com.example.patchforge.workspace.WorkspaceProject

enum class ActiveModalSheet {
    NONE,
    AI_PATCHER,
    SELECTION_TOOLS,
    RELEASE_HELPER,
    PLUGIN_MANAGER,
    BUILD_CONSOLE,
    PRO_BUILD_DASHBOARD,
    PROJECT_WIZARD,
    APP_ICON_GENERATOR,
    FEATURE_STORE,
    XML_LAYOUT_PREVIEW,
    COMMAND_PALETTE,
    FILE_ACTIONS,
    RUNNING_PROCESSES,
    LOGCAT_VIEWER,
    AUTOPILOT_HUB,
    WORKFLOW_PACKS,
    SVG_STUDIO,
    SPLASH_STUDIO,
    BUILD_FEATURES,
    GITHUB_LIVE_WORKSPACE,
    PLUGIN_STORE,
    BREADCRUMB_FILE_BROWSER,
    LANGUAGE_MODE_PICKER,
    WEB_LIVE_PREVIEW,
    MARKDOWN_PREVIEW,
    QUICK_SYMBOL_CUSTOMIZER,
    LSP_SETTINGS,
    REMOTE_SERVER,
    GUIDED_TEST_APK_WIZARD,
    COMPOSE_WIREFRAME_PREVIEW,
    TOOLS_HUB,
    THEME_STUDIO,
    SETTINGS_HUB,
    GITHUB_SYNC,
    PERFORMANCE_AUDIT,
    OFFLINE_BUILDS_VAULT,
    PLAY_STORE_GUIDE,
    SNIPPETS_PRO,
    CODEMAP_OUTLINE,
    LOCALHOST_SERVER,
    PYTHON_RUNNER
}

data class PatchForgeUiState(
    val isLoading: Boolean = true,
    val isOnline: Boolean = false,
    val activeProject: WorkspaceProject? = null,
    val projects: List<WorkspaceProject> = emptyList(),
    val fileTree: List<FileTreeNode> = emptyList(),
    val flatFileNodes: List<FlatFileNode> = emptyList(),
    val allRelativeFilePaths: List<String> = emptyList(),
    val expandedFolders: Set<String> = emptySet(),
    val openTabs: List<OpenEditorTab> = emptyList(),
    val activeTabPath: String? = null,
    val cursorLine: Int = 1,
    val cursorColumn: Int = 1,
    val totalLines: Int = 1,
    val largeFileFastMode: Boolean = false,
    val wordWrapEnabled: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val undoCount: Int = 0,
    val redoCount: Int = 0,
    val activeSheet: ActiveModalSheet = ActiveModalSheet.NONE,
    val statusBannerMessage: String? = null,
    val isUsingNativeEngine: Boolean = false,

    // Stage 2: AI Patcher State
    val rawAiInput: String = "",
    val chunks: List<PatchChunk> = emptyList(),
    val selectedChunkId: String? = null,
    val evaluations: Map<String, ChunkEvaluation> = emptyMap(),
    val overlapWarnings: List<OverlapWarning> = emptyList(),
    val flexibleIndentEnabled: Boolean = true,
    val bilingualOdiaEnabled: Boolean = true,
    val strictAllOrNothingEnabled: Boolean = true,
    val selectedCandidateIndexByChunk: Map<String, Int> = emptyMap(),

    // Stage 3: Release Helper & Plugins
    val releaseInfo: GradleReleaseInfo? = null,
    val releaseGuardrails: List<ReleaseGuardrailCheck> = emptyList(),
    val versionBumpPreview: VersionBumpPreview? = null,
    val keystoreMetadata: KeystoreMetadata? = null,
    val plugins: List<BuildPlugin> = BuildPluginRegistry.registeredPlugins,

    // Stage 4: Local Offline Toolchain + Build Console + GitHub Fallback
    val toolchainStatuses: List<ToolchainStatus> = emptyList(),
    val selectedBuildType: BuildType = BuildType.DEBUG_APK,
    val localBuildOfflineMode: Boolean = false,
    val githubConfig: GitHubActionsConfig = GitHubActionsConfig(),
    val buildConsole: BuildConsoleState = BuildConsoleState(),

    // Stage 5: Hybrid Pro Studio (GitHub Auto-CI, History, Releases, Store, Icons, XML Preview)
    val projectGitHubConfig: ProjectGitHubConfig = ProjectGitHubConfig(),
    val buildHistory: List<BuildHistoryEntry> = emptyList(),
    val resolvedToolchainReleases: Map<ToolchainSlot, ResolvedToolchainRelease> = emptyMap(),
    val isCheckingToolchainReleases: Boolean = false,
    val resolvedMavenVersions: Map<String, String> = emptyMap(),
    val isRefreshingMavenVersions: Boolean = false,
    val selectedIconBitmap: Bitmap? = null,
    val selectedIconFileName: String? = null,
    val isGeneratingIcons: Boolean = false,
    val xmlPreviewResult: XmlPreviewParseResult = XmlPreviewParseResult(),

    // Stage 6: Deep Obsidian Pro UI/UX, Project Search, Command Palette, Alerts & Live Logcat
    val selectedDrawerRailTab: DrawerRailTab = DrawerRailTab.FILES,
    val commandPaletteInitialCommandMode: Boolean = false,
    val recentFilePaths: List<String> = emptyList(),
    val projectSearchQuery: String = "",
    val projectReplaceQuery: String = "",
    val projectSearchOptions: ProjectSearchOptions = ProjectSearchOptions(),
    val projectSearchResult: ProjectSearchResult = ProjectSearchResult(),
    val isProjectSearching: Boolean = false,
    val alerts: List<IdeAlertItem> = emptyList(),
    val logcatEntries: List<LogcatEntry> = emptyList(),
    val isLogcatStreaming: Boolean = false,
    val isLogcatPaused: Boolean = false,

    // Stage 7: 1-Click Autopilot, Bilingual Guide, Beginner Milestones & Custom Workflow Packs
    val guideLanguage: GuideLanguage = GuideLanguage.BILINGUAL,
    val activeGuideScreen: GuideScreenId? = null,
    val completedMilestones: Set<BeginnerMilestone> = emptySet(),
    val autopilotState: AutopilotRunState = AutopilotRunState(),
    val installedWorkflowPacks: List<InstalledWorkflowPack> = emptyList(),
    val selectedWorkflowPackId: String? = null,
    val isImportingWorkflowPack: Boolean = false,
    val workflowPackDownloadProgress: Int = 0,

    // Stage 8: SVG Studio, Splash Studio & App/Build Features
    val svgStudioXml: String? = null,
    val svgStudioFileName: String? = null,
    val splashAppIconPreviewBitmap: Bitmap? = null,
    val splashCustomLogoBitmap: Bitmap? = null,
    val splashCustomLogoFileName: String? = null,
    val isApplyingSplash: Boolean = false,
    val buildFeaturesConfig: BuildFeaturesConfig = BuildFeaturesConfig(),
    val buildFeaturesGradlePath: String? = null,

    // Stage 9: GitHub Live Workspace Plugin (OAuth Device Flow, Direct Repo/Branch Edit & Gists)
    val githubLiveState: GitHubLiveWorkspaceState = GitHubLiveWorkspaceState(),
    val pendingRemoteCommitPrompt: PendingRemoteCommitPrompt? = null,
    val pendingRemoteConflictPrompt: PendingRemoteConflictPrompt? = null,

    // Stage 10: Acode-Style External Plugin Store & Sandboxed Plugin Runtime (Zero APK Bloat)
    val externalPluginStoreState: ExternalPluginStoreState = ExternalPluginStoreState(),

    // Stage 11: Welcome Tab Recent Files, Interactive Terminal Sessions & Language Mode Picker
    val persistedRecentFiles: List<RecentFileEntry> = emptyList(),
    val terminalSessions: Map<String, TerminalSessionUiState> = emptyMap(),
    val terminalCommandHistory: List<String> = emptyList(),

    // Stage 12: Pro GitHub Login, Optional App Lock, Smart Editor Extras, Custom Quick Bar & LSP
    val appLockConfig: AppLockConfig = AppLockConfig(),
    val isAppLocked: Boolean = false,
    val appLockError: String? = null,
    val quickSymbolConfig: QuickSymbolBarConfig = QuickSymbolBarConfig(),
    val rainbowBracketsEnabled: Boolean = true,
    val rainbowBracketAnalysis: RainbowBracketAnalysis = RainbowBracketAnalysis(),
    val detectedColorChips: List<DetectedColorChip> = emptyList(),
    val pendingColorChipEdit: DetectedColorChip? = null,
    val pendingTagRenameOldName: String? = null,
    val lspState: LspClientUiState = LspClientUiState(),

    // Stage 14: On-Demand Alpine Linux, Native FTP/FTPS/SFTP Client & Acode Compat Formatter
    val alpineState: AlpineEnvironmentState = AlpineEnvironmentState(),
    val remoteServerState: RemoteServerUiState = RemoteServerUiState(),
    val autoRunAcodeFormatter: Boolean = false,

    // Stage 15: Guided 4-Step 1-Click Test APK Wizard, Contextual Guide Strips & Compose Wireframe Preview
    val guidedTestApkState: GuidedTestApkState = GuidedTestApkState(),
    val showStepByStepTips: Boolean = true,
    val dismissedGuideBanners: Set<String> = emptySet(),
    val composeWireframeResult: ComposeWireframeParseResult = ComposeWireframeParseResult(),

    // Stage 16: Theme Studio, Categorized Settings Hub & Recent Projects
    val ideSettings: IdeSettingsSnapshot = IdeSettingsSnapshot.DEFAULT,
    val persistedRecentProjects: List<RecentProjectEntry> = emptyList(),

    // Stage 17: Ultra-Lightweight Direct Gradle-less Offline APK & Play Store .aab Builder
    val directBuildEligibility: DirectBuildEligibilityResult? = null,

    // Stage 18: AI Studio-Style GitHub Sync Panel, Visual Diff & 1-Click Atomic Push
    val githubSyncState: GitHubSyncUiState = GitHubSyncUiState(),

    // Stage 19: Automated Performance Diagnostic & Compose Stability Auditor
    val performanceAuditState: PerformanceAuditUiState = PerformanceAuditUiState(),

    // Stage 21: Pro Multi-Tab Auto-Save & Session Persistence
    val lastAutoSavedLabel: String? = null,

    // Stage 21.3: Play-Protect-Clean SAF Linked Folder Sync
    val safLinkedFolderState: SafLinkedFolderUiState = SafLinkedFolderUiState(),

    // Stage 21.4: Home Page Multi-Project Hub
    val projectHubCards: List<ProjectCardMeta> = emptyList(),

    // Stage 23: Offline Toolchain Upgrade & APK/AAB Builds Vault
    val vaultArtifacts: List<OfflineBuildArtifact> = emptyList(),
    val isVaultDownloadingRelease: Boolean = false,
    val vaultDownloadProgress: Float = 0f,
    val vaultDownloadLabel: String = "",
    val vaultErrorMessage: String? = null,
    val offlinePreflightReport: OfflineGradlePreflightReport? = null,

    // Stage 24: Play Store 5-Point AAB Compliance Checker & Bilingual Publishing Guide
    val playStoreComplianceReport: PlayStoreComplianceReport? = null,
    val playStoreComplianceTargetLabel: String? = null,
    val playStoreComplianceArtifactPath: String? = null,
    val isCheckingPlayStoreCompliance: Boolean = false,

    // Stage 25: 7 Built-In Default Pro Plugins
    val enabledBuiltInProPlugins: Set<BuiltInProPluginId> = BuiltInProPlugins.defaultEnabledIds,
    val isLocalhostServerRunning: Boolean = false,
    val localhostServerUrl: String? = null,
    val localhostServerError: String? = null,

    // Stage 26: Tools Hub Pro & GitHub Manager Pro
    val pinnedToolIds: List<String> = emptyList(),
    val recentToolIds: List<String> = emptyList(),
    val pinnedGitHubRepos: Set<String> = emptySet()
) {
    val activeTab: OpenEditorTab?
        get() = openTabs.firstOrNull { it.relativePath == activeTabPath }

    val selectedChunk: PatchChunk?
        get() = chunks.firstOrNull { it.id == selectedChunkId } ?: chunks.firstOrNull()

    val isActiveTabLayoutXml: Boolean
        get() = XmlLayoutPreviewParser.isLayoutXmlPath(activeTabPath)

    val isActiveTabHtml: Boolean
        get() = WorkspaceWebAssetResolver.isHtmlPath(activeTabPath)

    val isActiveTabMarkdown: Boolean
        get() = WorkspaceWebAssetResolver.isMarkdownPath(activeTabPath)

    val activeSmartPreviewTarget: SmartPreviewTarget
        get() = SmartPreviewRouter.resolveTarget(activeTabPath, activeTab?.content)

    val dirtyTabPaths: Set<String>
        get() = openTabs.filter { it.isDirty }.mapTo(LinkedHashSet()) { it.relativePath }

    val isJdk17Ready: Boolean
        get() = toolchainStatuses.any { it.slot == ToolchainSlot.OPENJDK_17 && it.isInstalled }

    val isJdk21Ready: Boolean
        get() = toolchainStatuses.any { it.slot == ToolchainSlot.OPENJDK_21 && it.isInstalled }

    val isAndroidSdkReady: Boolean
        get() = toolchainStatuses.any { it.slot == ToolchainSlot.ANDROID_SDK_ARM64 && it.isInstalled }

    val isBundletoolReady: Boolean
        get() = toolchainStatuses.any { it.slot == ToolchainSlot.BUNDLETOOL_JAR && it.isInstalled }

    val isNdkArm64Ready: Boolean
        get() = toolchainStatuses.any { it.slot == ToolchainSlot.ANDROID_NDK_ARM64 && it.isInstalled }

    val isLocalArm64ToolchainReady: Boolean
        get() = (isJdk21Ready || isJdk17Ready) && isAndroidSdkReady
}
