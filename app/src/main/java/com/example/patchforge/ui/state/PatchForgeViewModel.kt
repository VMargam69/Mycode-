package com.example.patchforge.ui.state

import android.app.Application
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Process
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.patchforge.autopilot.AuditSeverity
import com.example.patchforge.autopilot.AutopilotOrchestrator
import com.example.patchforge.autopilot.AutopilotPipelineType
import com.example.patchforge.autopilot.AutopilotRunState
import com.example.patchforge.autopilot.AutopilotStepStatus
import com.example.patchforge.autopilot.guided.GradleBuildErrorExtractor
import com.example.patchforge.autopilot.guided.GuidedTestApkStateMachine
import com.example.patchforge.autopilot.guided.GuidedWizardStep
import com.example.patchforge.composepreview.ComposeWireframeParser
import com.example.patchforge.composepreview.SmartPreviewRouter
import com.example.patchforge.composepreview.SmartPreviewTarget
import com.example.patchforge.editor.CursorDirection
import com.example.patchforge.editor.EditorCommand
import com.example.patchforge.editor.LARGE_FILE_FAST_MODE_LINE_THRESHOLD
import com.example.patchforge.editor.NewLineMode
import com.example.patchforge.editor.SmartColorFormatter
import com.example.patchforge.editor.TabManagerLogic
import com.example.patchforge.engine.CorrectivePromptBuilder
import com.example.patchforge.engine.HashlineEngine
import com.example.patchforge.engine.PatchEngine
import com.example.patchforge.engine.SmartPatchPlanner
import com.example.patchforge.parser.CodeLanguageDetector
import com.example.patchforge.extplugins.ExternalGrammarLoader
import com.example.patchforge.extplugins.ExternalGrammarSpec
import com.example.patchforge.extplugins.ExternalPluginInstaller
import com.example.patchforge.extplugins.ExternalPluginRegistryClient
import com.example.patchforge.extplugins.ExternalPluginType
import com.example.patchforge.extplugins.ExternalSnippetItem
import com.example.patchforge.extplugins.ExternalSnippetLoader
import com.example.patchforge.extplugins.ExternalThemeLoader
import com.example.patchforge.extplugins.ExternalThemeTokens
import com.example.patchforge.extplugins.InstalledExternalPlugin
import com.example.patchforge.extplugins.RegistryPluginEntry
import com.example.patchforge.github.DefaultBuildMode
import com.example.patchforge.github.GitHubCiManager
import com.example.patchforge.github.GitHubRepoImporter
import com.example.patchforge.github.ProjectGitHubConfig
import com.example.patchforge.github.ci.CiWorkflowPreset
import com.example.patchforge.github.ci.GitHubWorkflowPresetEngine
import com.example.patchforge.github.ci.PlayStoreAutoSignManager
import com.example.patchforge.github.live.GitHubAuthManager
import com.example.patchforge.github.live.GitHubAuthMethod
import com.example.patchforge.github.live.GitHubCommitResult
import com.example.patchforge.github.live.GitHubContentEntry
import com.example.patchforge.github.live.GitHubDestructiveMode
import com.example.patchforge.github.live.GitHubDeviceFlowSession
import com.example.patchforge.github.live.GitHubDevicePollResult
import com.example.patchforge.github.live.GitHubGistManager
import com.example.patchforge.github.live.GitHubLiveCache
import com.example.patchforge.github.live.GitHubLiveContentsClient
import com.example.patchforge.github.live.GitHubRepoItem
import com.example.patchforge.github.live.GitHubWorkspaceTab
import com.example.patchforge.github.live.PendingRemoteCommitPrompt
import com.example.patchforge.github.live.PendingRemoteConflictPrompt
import com.example.patchforge.github.live.RemoteTabOrigin
import com.example.patchforge.github.sync.GitHubAtomicPushResult
import com.example.patchforge.github.sync.GitHubAtomicSyncClient
import com.example.patchforge.github.sync.GitHubConflictResolution
import com.example.patchforge.github.sync.GitHubPullResult
import com.example.patchforge.github.sync.GitHubPushPhase
import com.example.patchforge.github.sync.GitHubSyncBinding
import com.example.patchforge.github.sync.GitHubSyncBindingStore
import com.example.patchforge.github.sync.GitHubSyncChangeType
import com.example.patchforge.github.sync.GitHubSyncDiffEngine
import com.example.patchforge.github.sync.GitHubSyncDiffPreviewState
import com.example.patchforge.github.sync.GitHubSyncFileChange
import com.example.patchforge.github.sync.GitHubSyncStatus
import com.example.patchforge.github.sync.GitHubSyncUiState
import com.example.patchforge.github.sync.PlayStoreAutoSignUiState
import com.example.patchforge.guide.BeginnerMilestone
import com.example.patchforge.guide.ContextualBannerId
import com.example.patchforge.guide.ErrorDiagnosticsFormatter
import com.example.patchforge.guide.ErrorSourceType
import com.example.patchforge.guide.GuideLanguage
import com.example.patchforge.guide.GuideScreenId
import com.example.patchforge.history.AtomicUndoManager
import com.example.patchforge.icons.AppIconGenerator
import com.example.patchforge.icons.AppIconTransformConfig
import com.example.patchforge.install.ApkInstallLaunchResult
import com.example.patchforge.install.ApkInstallerHelper
import com.example.patchforge.logcat.LogcatEntry
import com.example.patchforge.logcat.LogcatParser
import com.example.patchforge.lsp.LspClientManager
import com.example.patchforge.lsp.LspServerConfig
import com.example.patchforge.network.NetworkStatusMonitor
import com.example.patchforge.search.IdeCommandId
import com.example.patchforge.search.ProjectSearchEngine
import com.example.patchforge.search.ProjectSearchOptions
import com.example.patchforge.search.ProjectSearchResult
import com.example.patchforge.security.AppLockCrypto
import com.example.patchforge.security.AppLockStore
import com.example.patchforge.security.AppLockTimeout
import com.example.patchforge.settings.IdeSettingsBackupManager
import com.example.patchforge.settings.IdeSettingsImportResult
import com.example.patchforge.settings.IdeSettingsSnapshot
import com.example.patchforge.session.SessionTabSnapshot
import com.example.patchforge.session.WorkspaceSessionSnapshot
import com.example.patchforge.session.WorkspaceSessionStore
import com.example.patchforge.plugin.local.OfflineGradlePreflightChecker
import com.example.patchforge.storage.BuildArtifactSource
import com.example.patchforge.storage.ExternalOpenIntentRouter
import com.example.patchforge.storage.ExternalOpenKind
import com.example.patchforge.github.ci.PlayStoreAabComplianceChecker
import com.example.patchforge.plugins.BuiltInCodeFormatter
import com.example.patchforge.plugins.BuiltInProPluginId
import com.example.patchforge.plugins.LocalhostPreviewServer
import com.example.patchforge.plugins.ProSnippetItem
import com.example.patchforge.storage.OfflineBuildsVaultManager
import com.example.patchforge.storage.SafLinkedFolderBinding
import com.example.patchforge.storage.SafLinkedFolderBindingStore
import com.example.patchforge.storage.SafLinkedFolderManager
import com.example.patchforge.storage.SafLinkedFolderUiState
import com.example.patchforge.theme.CodeForgeThemePresets
import com.example.patchforge.ui.i18n.IdeStrKey
import com.example.patchforge.ui.i18n.IdeUiStrings
import com.example.patchforge.smarteditor.DetectedColorChip
import com.example.patchforge.smarteditor.EditorSmartExtrasEngine
import com.example.patchforge.smarteditor.EmmetExpander
import com.example.patchforge.smarteditor.QuickSymbolBarConfigStore
import com.example.patchforge.smarteditor.QuickSymbolPreset
import com.example.patchforge.smarteditor.TagAutoRenameEngine
import com.example.patchforge.ui.components.DrawerRailTab
import com.example.patchforge.ui.components.IdeAlertItem
import com.example.patchforge.webpreview.WorkspaceWebAssetResolver
import com.example.patchforge.workflows.InstalledWorkflowPack
import com.example.patchforge.workflows.WorkflowPackManager
import com.example.patchforge.parser.AiResponseParser
import com.example.patchforge.parser.ChunkEvaluation
import com.example.patchforge.parser.ChunkMatchStatus
import com.example.patchforge.parser.OverlapWarning
import com.example.patchforge.parser.PatchChunk
import com.example.patchforge.perfaudit.ComposeMetricsAndBenchmarkParser
import com.example.patchforge.perfaudit.OfflinePerformanceAuditEngine
import com.example.patchforge.perfaudit.PerfAuditMarkdownFormatter
import com.example.patchforge.perfaudit.PerfSeverity
import com.example.patchforge.perfaudit.PerformanceAuditUiState
import com.example.patchforge.plugin.directbuild.DirectBuildEligibilityAnalyzer
import com.example.patchforge.plugin.directbuild.DirectBuildRequest
import com.example.patchforge.plugin.directbuild.DirectBuildTarget
import com.example.patchforge.plugin.directbuild.DirectBuildToolchainPaths
import com.example.patchforge.plugin.directbuild.DirectLightweightBuildPipeline
import com.example.patchforge.plugin.BuildPluginResult
import com.example.patchforge.plugin.BuildType
import com.example.patchforge.plugin.github.GitHubActionsBuildPlugin
import com.example.patchforge.plugin.github.GitHubActionsConfig
import com.example.patchforge.plugin.github.SecureTokenStore
import com.example.patchforge.plugin.local.BuildForegroundService
import com.example.patchforge.plugin.local.BuildHistoryEntry
import com.example.patchforge.plugin.local.BuildHistoryStore
import com.example.patchforge.plugin.local.BuildSessionBus
import com.example.patchforge.plugin.local.LocalSigningCredentials
import com.example.patchforge.alpine.AlpineEnvironmentManager
import com.example.patchforge.alpine.AlpineInstallStage
import com.example.patchforge.plugin.toolchain.ToolchainManager
import com.example.patchforge.plugin.toolchain.ToolchainSlot
import com.example.patchforge.preview.XmlLayoutPreviewParser
import com.example.patchforge.release.BuildFeaturesConfig
import com.example.patchforge.release.BuildFeaturesGradleEditor
import com.example.patchforge.release.GradleReleaseHelper
import com.example.patchforge.release.LocalPreferencesStore
import com.example.patchforge.remote.RemoteFileEntry
import com.example.patchforge.remote.RemoteProtocol
import com.example.patchforge.remote.RemoteServerClient
import com.example.patchforge.remote.RemoteServerFileOrigin
import com.example.patchforge.remote.RemoteServerProfile
import com.example.patchforge.remote.RemoteServerProfileStore
import com.example.patchforge.remote.RemoteServerValidation
import com.example.patchforge.splash.SplashConfig
import com.example.patchforge.splash.SplashConfigInjector
import com.example.patchforge.splash.SplashLogoSource
import com.example.patchforge.svg.SvgBitmapRenderer
import com.example.patchforge.svg.SvgToVectorConverter
import com.example.patchforge.store.FeatureCodeSnippet
import com.example.patchforge.store.FeatureDependency
import com.example.patchforge.store.FeaturePermission
import com.example.patchforge.store.FeatureStoreCatalog
import com.example.patchforge.terminal.TerminalCommandHistory
import com.example.patchforge.terminal.TerminalSessionManager
import com.example.patchforge.wizard.ProjectWizardGenerator
import com.example.patchforge.wizard.ProjectWizardSpec
import com.example.patchforge.workspace.CodeLanguage
import com.example.patchforge.workspace.EditorTabKind
import com.example.patchforge.workspace.FileTreeFlattener
import com.example.patchforge.workspace.OpenEditorTab
import com.example.patchforge.workspace.ProjectCardMeta
import com.example.patchforge.workspace.ProjectHubHelper
import com.example.patchforge.workspace.ProjectHubStore
import com.example.patchforge.workspace.RecentFileEntry
import com.example.patchforge.workspace.RecentFilesManager
import com.example.patchforge.workspace.RecentProjectEntry
import com.example.patchforge.workspace.WorkspaceProject
import com.example.patchforge.workspace.ZipWorkspaceManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

@OptIn(FlowPreview::class)
class PatchForgeViewModel(application: Application) : AndroidViewModel(application) {

    private val workspacesRoot: File = File(application.filesDir, "workspaces")
    private val undoCacheRoot: File = File(application.filesDir, "undo_cache")
    private val sessionStore = WorkspaceSessionStore(File(application.filesDir, "session"))
    private val toolchainManager = ToolchainManager(File(application.filesDir, "toolchains"))
    private val workflowPackManager = WorkflowPackManager(File(application.filesDir, "workflow_packs"))
    private val externalPluginInstaller = ExternalPluginInstaller(File(application.filesDir, "plugins"))
    private val externalRegistryCacheFile = File(application.filesDir, "plugins/.registry_cache.json")
    private val artifactsRoot: File = File(application.filesDir, "artifacts")
    private val buildHistoryStore = BuildHistoryStore(File(application.filesDir, "build_history"))
    private val buildsVaultManager = OfflineBuildsVaultManager(File(application.filesDir, "builds_vault"))
    private val syncBindingStore = GitHubSyncBindingStore(File(application.filesDir, "sync_bindings"))
    private val safLinkedFolderStore = SafLinkedFolderBindingStore(File(application.filesDir, "saf_links"))
    private val safLinkedFolderManager = SafLinkedFolderManager(application, safLinkedFolderStore)
    private val projectHubStore = ProjectHubStore(application.filesDir)
    private var pendingExternalOpenIntent: Intent? = null
    private var lastHandledExternalIntentKey: String? = null
    private val networkMonitor = NetworkStatusMonitor(application)
    private val prefsStore = LocalPreferencesStore(application)
    private val githubTokenStore = SecureTokenStore(application)
    private val alpineManager = AlpineEnvironmentManager(
        alpineBaseDir = File(application.filesDir, "alpine"),
        extraProotSearchDirs = listOf(toolchainManager.slotDir(ToolchainSlot.LINUX_SANDBOX))
    )
    private val remoteServerProfileStore = RemoteServerProfileStore(githubTokenStore)
    private val remoteServerClient = RemoteServerClient()
    private val appLockStore = AppLockStore(application)
    private val undoManager = AtomicUndoManager(maxSnapshots = 25, cacheRootDir = null)
    private val initialAppIds = HashMap<String, String?>()
    private var initialAppLockHydrated: Boolean = false
    private var hasUnlockedThisSession: Boolean = false
    private var backgroundedAtEpochMs: Long? = null

    private val _uiState = MutableStateFlow(
        PatchForgeUiState(
            isUsingNativeEngine = PatchEngine.isNativeCppEngineActive,
            isOnline = networkMonitor.isOnline.value
        )
    )
    val uiState: StateFlow<PatchForgeUiState> = _uiState.asStateFlow()

    private val _editorCommands = MutableSharedFlow<EditorCommand>(extraBufferCapacity = 16)
    val editorCommands: SharedFlow<EditorCommand> = _editorCommands.asSharedFlow()

    // 200ms debounced evaluation trigger so fast typing never blocks Main thread
    private val chunkEvalRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    private val smartExtrasRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    private val lspClientManager = LspClientManager { diags ->
        val errCount = diags.count { it.isError }
        if (diags.isNotEmpty()) {
            val first = diags.first()
            recordAlert(
                title = "LSP: ${diags.size} diagnostic(s) ($errCount err)",
                detail = "Ln ${first.line}:${first.character} — ${first.message}",
                targetSheet = ActiveModalSheet.LSP_SETTINGS
            )
        }
    }
    private val toolchainProgressMap = LinkedHashMap<ToolchainSlot, Int>()
    private val githubLiveCache = GitHubLiveCache()
    private var deviceFlowJob: Job? = null
    private var cloudBuildJob: Job? = null
    private var directBuildJob: Job? = null
    private var githubPushSuccessHoldJob: Job? = null
    private val directBuildPipeline = DirectLightweightBuildPipeline()
    private var projectSearchJob: Job? = null
    private var autosaveJob: Job? = null
    private var draftBufferJob: Job? = null
    private var sessionPersistJob: Job? = null
    private var autosaveLabelJob: Job? = null
    @Volatile
    private var isSessionRestoredOrInitialized: Boolean = false
    private var logcatJob: Job? = null
    @Volatile
    private var logcatProcess: java.lang.Process? = null
    private var logcatLineCounter: Long = 0L
    private var alertIdCounter: Long = 0L
    private var versionCounter: Long = 1L
    private var lastRecordedResultRef: BuildPluginResult? = null
    private val terminalCommandHistory = TerminalCommandHistory()
    private val terminalSessionManager = TerminalSessionManager { updatedSession ->
        _uiState.update { s ->
            s.copy(terminalSessions = s.terminalSessions + (updatedSession.sessionId to updatedSession))
        }
    }

    init {
        viewModelScope.launch {
            networkMonitor.isOnline.collect { online ->
                _uiState.update { it.copy(isOnline = online) }
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            val alpine = alpineManager.inspectState()
            val remoteProfiles = runCatching { remoteServerProfileStore.loadProfiles() }.getOrDefault(emptyList())
            _uiState.update { s ->
                s.copy(
                    alpineState = alpine,
                    remoteServerState = s.remoteServerState.copy(profiles = remoteProfiles)
                )
            }
        }
        viewModelScope.launch {
            prefsStore.keystoreMetadataFlow.collect { meta ->
                _uiState.update { it.copy(keystoreMetadata = meta) }
                refreshReleaseInfo()
            }
        }
        viewModelScope.launch {
            prefsStore.bilingualOdiaFlow.collect { enabled ->
                _uiState.update { it.copy(bilingualOdiaEnabled = enabled) }
            }
        }
        viewModelScope.launch {
            prefsStore.guideLanguageFlow.collect { lang ->
                _uiState.update { it.copy(guideLanguage = lang) }
            }
        }
        viewModelScope.launch {
            prefsStore.completedMilestonesFlow.collect { milestones ->
                _uiState.update { it.copy(completedMilestones = milestones) }
            }
        }
        viewModelScope.launch {
            prefsStore.showStepByStepTipsFlow.collect { enabled ->
                _uiState.update { it.copy(showStepByStepTips = enabled) }
            }
        }
        viewModelScope.launch {
            prefsStore.dismissedGuideBannersFlow.collect { dismissed ->
                _uiState.update { it.copy(dismissedGuideBanners = dismissed) }
            }
        }
        viewModelScope.launch {
            githubTokenStore.configFlow.collect { cfg ->
                _uiState.update { it.copy(githubConfig = cfg) }
            }
        }
        viewModelScope.launch {
            githubTokenStore.liveAuthPrefsFlow.collect { livePrefs ->
                _uiState.update { s ->
                    s.copy(githubLiveState = s.githubLiveState.copy(prefs = livePrefs))
                }
            }
        }
        viewModelScope.launch {
            appLockStore.configFlow.collect { lockCfg ->
                val shouldLockColdStart = !initialAppLockHydrated && lockCfg.isEnabled && !hasUnlockedThisSession
                initialAppLockHydrated = true
                _uiState.update { s ->
                    s.copy(
                        appLockConfig = lockCfg,
                        isAppLocked = if (!lockCfg.isEnabled) false else if (shouldLockColdStart) true else s.isAppLocked
                    )
                }
            }
        }
        viewModelScope.launch {
            BuildSessionBus.state.collect { consoleState ->
                _uiState.update { it.copy(buildConsole = consoleState) }
                syncGuidedTestApkFromConsole(consoleState)
                val res = consoleState.lastResult
                if (!consoleState.isRunning && res != null && res !== lastRecordedResultRef) {
                    lastRecordedResultRef = res
                    recordBuildResultIntoHistory(consoleState.activePluginName, res)
                    recordAlert(
                        title = if (res.success) "Build Succeeded" else "Build Failed",
                        detail = res.summaryMessage,
                        targetSheet = ActiveModalSheet.PRO_BUILD_DASHBOARD
                    )
                    handleAutopilotBuildCompletion(res)
                }
            }
        }
        viewModelScope.launch {
            chunkEvalRequests
                .debounce(200L)
                .collectLatest {
                    evaluateAllChunksSuspend()
                }
        }

        viewModelScope.launch {
            prefsStore.externalPluginRegistryUrlFlow.collect { savedUrl ->
                val effectiveUrl = savedUrl ?: ExternalPluginRegistryClient.DEFAULT_REGISTRY_URL
                _uiState.update { s ->
                    s.copy(externalPluginStoreState = s.externalPluginStoreState.copy(registryUrl = effectiveUrl))
                }
            }
        }
        viewModelScope.launch {
            prefsStore.activeExternalThemeIdFlow.collect { themeId ->
                _uiState.update { s ->
                    s.copy(externalPluginStoreState = s.externalPluginStoreState.copy(activeThemePluginId = themeId))
                }
                refreshInstalledExternalPlugins()
            }
        }
        viewModelScope.launch {
            prefsStore.recentFilesJsonFlow.collect { rawJson ->
                val pruned = withContext(Dispatchers.IO) {
                    val parsed = RecentFilesManager.parseFromJson(rawJson)
                    val projectRoots = linkedMapOf<String, File>()
                    workspacesRoot.listFiles()?.filter { it.isDirectory }?.forEach { dir ->
                        projectRoots[dir.name] = dir
                    }
                    _uiState.value.projects.forEach { proj ->
                        projectRoots[proj.id] = File(proj.rootPath)
                    }
                    RecentFilesManager.pruneMissing(parsed, projectRoots)
                }
                _uiState.update { it.copy(persistedRecentFiles = pruned) }
            }
        }
        viewModelScope.launch {
            prefsStore.terminalHistoryJsonFlow.collect { rawJson ->
                terminalCommandHistory.loadFromJson(rawJson)
                _uiState.update { it.copy(terminalCommandHistory = terminalCommandHistory.entries()) }
            }
        }
        viewModelScope.launch {
            prefsStore.quickSymbolConfigJsonFlow.collect { rawJson ->
                val cfg = QuickSymbolBarConfigStore.fromJson(rawJson)
                _uiState.update { it.copy(quickSymbolConfig = cfg) }
            }
        }
        viewModelScope.launch {
            prefsStore.rainbowBracketsEnabledFlow.collect { enabled ->
                _uiState.update { it.copy(rainbowBracketsEnabled = enabled) }
                scheduleSmartExtrasRefresh()
            }
        }
        viewModelScope.launch {
            prefsStore.enabledBuiltInProPluginsFlow.collect { enabledSet ->
                _uiState.update { it.copy(enabledBuiltInProPlugins = enabledSet) }
            }
        }
        viewModelScope.launch {
            prefsStore.pinnedToolsFlow.collect { ids ->
                _uiState.update { it.copy(pinnedToolIds = ids) }
            }
        }
        viewModelScope.launch {
            prefsStore.recentToolsFlow.collect { ids ->
                _uiState.update { it.copy(recentToolIds = ids) }
            }
        }
        viewModelScope.launch {
            prefsStore.pinnedGitHubReposFlow.collect { repos ->
                _uiState.update { it.copy(pinnedGitHubRepos = repos) }
            }
        }
        viewModelScope.launch {
            prefsStore.lspConfigJsonFlow.collect { rawJson ->
                val cfg = LspServerConfig.fromJson(rawJson)
                lspClientManager.updateConfig(cfg)
            }
        }
        viewModelScope.launch {
            lspClientManager.state.collect { lspUi ->
                _uiState.update { it.copy(lspState = lspUi) }
            }
        }
        viewModelScope.launch {
            smartExtrasRequests
                .debounce(250L)
                .collectLatest {
                    recomputeSmartExtrasNow()
                }
        }

        viewModelScope.launch {
            prefsStore.ideSettingsJsonFlow.collect { rawJson ->
                if (!rawJson.isNullOrBlank()) {
                    val parsed = IdeSettingsBackupManager.importFromJson(rawJson)
                    if (parsed is IdeSettingsImportResult.Success) {
                        val snap = parsed.snapshot
                        _uiState.update { s ->
                            s.copy(
                                ideSettings = snap,
                                wordWrapEnabled = snap.wordWrap,
                                rainbowBracketsEnabled = snap.rainbowBrackets,
                                guideLanguage = snap.guideLanguage,
                                showStepByStepTips = snap.showStepByStepTips
                            )
                        }
                        scheduleSmartExtrasRefresh()
                    }
                }
            }
        }
        viewModelScope.launch {
            prefsStore.recentProjectsJsonFlow.collect { rawJson ->
                val pruned = withContext(Dispatchers.IO) {
                    val parsed = RecentFilesManager.parseProjectsFromJson(rawJson)
                    val existingIds = workspacesRoot.listFiles()
                        ?.filter { it.isDirectory && !it.name.startsWith(".") }
                        ?.map { it.name }
                        ?.toSet()
                        .orEmpty()
                    RecentFilesManager.pruneMissingProjects(parsed, existingIds)
                }
                _uiState.update { it.copy(persistedRecentProjects = pruned) }
            }
        }

        refreshToolchains()
        refreshWorkflowPacks()
        refreshInstalledExternalPlugins()
        initializeWorkspaces()
    }

    override fun onCleared() {
        super.onCleared()
        deviceFlowJob?.cancel()
        stopLogcatStream()
        terminalSessionManager.closeAllSessions()
        lspClientManager.shutdownAndRelease()
        localhostPreviewServer.stop()
        networkMonitor.stop()
    }

    private fun initializeWorkspaces() {
        viewModelScope.launch {
            val starterDir = withContext(Dispatchers.IO) {
                ZipWorkspaceManager.ensureStarterWorkspace(workspacesRoot)
            }
            val savedSettingsJson = withContext(Dispatchers.IO) {
                prefsStore.ideSettingsJsonFlow.firstOrNull()
            }
            val effectiveSettings = savedSettingsJson
                ?.takeIf { it.isNotBlank() }
                ?.let { IdeSettingsBackupManager.importFromJson(it) }
                ?.let { (it as? IdeSettingsImportResult.Success)?.snapshot }
                ?: IdeSettingsSnapshot.DEFAULT

            val allProjects = scanWorkspaces()
            val snapshot = if (effectiveSettings.restoreLastSessionOnStartup) {
                withContext(Dispatchers.IO) { sessionStore.loadSnapshot() }
            } else {
                null
            }
            val restoredProject = snapshot?.let { snap ->
                allProjects.firstOrNull { it.rootPath == snap.activeProjectRootPath }
            }
            if (restoredProject != null) {
                loadProjectInternal(restoredProject, openDefaultFile = false)
                restoreSessionIntoCurrentProject(restoredProject, snapshot)
                isSessionRestoredOrInitialized = true
                scheduleSessionPersist(immediate = false)
            } else {
                val target = allProjects.firstOrNull { it.rootPath == starterDir.absolutePath }
                    ?: allProjects.firstOrNull()
                if (target != null) {
                    loadProjectInternal(target, openDefaultFile = true)
                } else {
                    _uiState.update { it.copy(isLoading = false) }
                }
                isSessionRestoredOrInitialized = true
                scheduleSessionPersist(immediate = false)
            }
            refreshProjectHubCards(allProjects)
            val queued = pendingExternalOpenIntent
            if (queued != null) {
                pendingExternalOpenIntent = null
                processExternalOpenIntentInternal(queued)
            }
        }
    }

    private suspend fun scanWorkspaces(): List<WorkspaceProject> = withContext(Dispatchers.IO) {
        workspacesRoot.mkdirs()
        val dirs = workspacesRoot.listFiles()
            ?.filter { it.isDirectory && !it.name.startsWith(".") }
            ?.sortedBy { it.name.lowercase() }
            ?: emptyList()

        val displayNames = projectHubStore.loadDisplayNames()
        dirs.map { dir ->
            val paths = ZipWorkspaceManager.listAllRelativeFilePaths(dir)
            val gradlePath = GradleReleaseHelper.findAppGradlePath(paths)
            val appId = gradlePath?.let { gp ->
                runCatching {
                    val content = ZipWorkspaceManager.readFileUtf8(dir, gp)
                    GradleReleaseHelper.parse(gp, content).applicationId
                }.getOrNull()
            }
            if (!initialAppIds.containsKey(dir.name)) {
                initialAppIds[dir.name] = appId
            }
            WorkspaceProject(
                id = dir.name,
                name = displayNames[dir.name]?.takeIf { it.isNotBlank() } ?: dir.name.replace('_', ' '),
                rootPath = dir.absolutePath,
                initialApplicationId = initialAppIds[dir.name],
                fileCount = paths.size
            )
        }
    }

    fun loadProject(project: WorkspaceProject, openDefaultFile: Boolean = false) {
        viewModelScope.launch {
            flushDirtyTabsBeforeSwitchOrExit(saveIfAutosaveEnabled = _uiState.value.ideSettings.autosaveEnabled)
            loadProjectInternal(project, openDefaultFile)
            scheduleSessionPersist(immediate = true)
        }
    }

    private suspend fun loadProjectInternal(project: WorkspaceProject, openDefaultFile: Boolean = false) {
        _uiState.update { it.copy(isLoading = true) }
        val root = File(project.rootPath)
        val (tree, allPaths, projects) = withContext(Dispatchers.IO) {
            undoManager.bindWorkspaceCacheDir(File(undoCacheRoot, project.id))
            val t = ZipWorkspaceManager.scanFileTree(root)
            val p = ZipWorkspaceManager.listAllRelativeFilePaths(root)
            val list = scanWorkspaces()
            Triple(t, p, list)
        }

        val defaultExpanded = LinkedHashSet<String>()
        for (path in allPaths.take(40)) {
            var slash = path.indexOf('/')
            while (slash > 0) {
                defaultExpanded.add(path.substring(0, slash))
                slash = path.indexOf('/', slash + 1)
            }
        }
        val flat = withContext(Dispatchers.Default) {
            FileTreeFlattener.flatten(tree, defaultExpanded)
        }

        val (projGhCfg, history) = withContext(Dispatchers.IO) {
            GitHubCiManager.loadProjectConfig(root) to buildHistoryStore.loadHistory(project.id)
        }

        _uiState.update {
            it.copy(
                isLoading = false,
                activeProject = project.copy(fileCount = allPaths.size),
                projects = projects,
                fileTree = tree,
                flatFileNodes = flat,
                allRelativeFilePaths = allPaths,
                expandedFolders = defaultExpanded,
                openTabs = emptyList(),
                activeTabPath = null,
                chunks = emptyList(),
                evaluations = emptyMap(),
                overlapWarnings = emptyList(),
                canUndo = false,
                canRedo = false,
                undoCount = 0,
                redoCount = 0,
                projectGitHubConfig = projGhCfg,
                buildHistory = history,
                recentFilePaths = emptyList(),
                projectSearchQuery = "",
                projectReplaceQuery = "",
                projectSearchResult = ProjectSearchResult()
            )
        }
        recordOpenedProjectInRecents(project.copy(fileCount = allPaths.size))

        refreshReleaseInfo()
        refreshDirectBuildEligibility()
        loadGitHubSyncBindingForActiveProject()
        loadSafLinkedFolderBindingForActiveProject()
        refreshProjectHubCards(projects)
        _uiState.update { it.copy(performanceAuditState = PerformanceAuditUiState()) }

        if (openDefaultFile) {
            val preferred = allPaths.firstOrNull { it.endsWith("MainActivity.kt") }
                ?: allPaths.firstOrNull { it.endsWith(".kt") || it.endsWith(".cpp") || it.endsWith(".java") }
                ?: allPaths.firstOrNull()
            if (preferred != null) {
                openFile(preferred)
            }
        }
    }

    private suspend fun restoreSessionIntoCurrentProject(
        project: WorkspaceProject,
        snapshot: WorkspaceSessionSnapshot
    ) {
        val root = File(project.rootPath)
        val restoredTabs = withContext(Dispatchers.IO) {
            val list = mutableListOf<OpenEditorTab>()
            val activeDraftKeys = HashSet<String>()
            for (tabSnap in snapshot.openTabs) {
                when {
                    tabSnap.isWelcomeTab -> {
                        list.add(
                            OpenEditorTab(
                                relativePath = tabSnap.relativePath,
                                fileName = tabSnap.fileName.ifBlank { "Welcome" },
                                language = CodeLanguage.PLAIN,
                                content = "",
                                savedContent = "",
                                tabKind = EditorTabKind.WELCOME,
                                isPinned = tabSnap.isPinned
                            )
                        )
                    }
                    tabSnap.isTerminalTab -> {
                        // Terminal sessions cannot survive process death; skip stale process handles cleanly.
                    }
                    else -> {
                        val targetFile = File(root, tabSnap.relativePath)
                        if (!targetFile.exists() || !targetFile.isFile) continue
                        val diskText = runCatching {
                            ZipWorkspaceManager.readFileUtf8(root, tabSnap.relativePath)
                        }.getOrNull() ?: continue
                        val draftText = if (tabSnap.isDirty && tabSnap.draftKey != null) {
                            sessionStore.readDraft(tabSnap.draftKey)?.also {
                                activeDraftKeys.add(tabSnap.draftKey)
                            }
                        } else {
                            null
                        }
                        val effectiveContent = draftText ?: diskText
                        val fileName = tabSnap.fileName.ifBlank { tabSnap.relativePath.substringAfterLast('/') }
                        val resolvedLanguage = if (tabSnap.isLanguageOverridden && tabSnap.manualGrammarModeId == null) {
                            CodeLanguage.fromFileName(fileName)
                        } else {
                            CodeLanguageDetector.detect(code = effectiveContent, filePath = fileName)
                        }
                        list.add(
                            OpenEditorTab(
                                relativePath = tabSnap.relativePath,
                                fileName = fileName,
                                language = resolvedLanguage,
                                content = effectiveContent,
                                savedContent = diskText,
                                versionToken = nextVersionToken(),
                                isPinned = tabSnap.isPinned,
                                isReadOnly = tabSnap.isReadOnly,
                                tabKind = EditorTabKind.CODE,
                                manualGrammarModeId = tabSnap.manualGrammarModeId,
                                isLanguageOverridden = tabSnap.isLanguageOverridden,
                                cursorLine = tabSnap.cursorLine.coerceAtLeast(1),
                                cursorColumn = tabSnap.cursorColumn.coerceAtLeast(1)
                            )
                        )
                    }
                }
            }
            sessionStore.pruneUnusedDrafts(activeDraftKeys)
            list
        }

        if (restoredTabs.isEmpty()) {
            val allPaths = _uiState.value.allRelativeFilePaths
            val preferred = allPaths.firstOrNull { it.endsWith("MainActivity.kt") }
                ?: allPaths.firstOrNull { it.endsWith(".kt") || it.endsWith(".cpp") || it.endsWith(".java") }
                ?: allPaths.firstOrNull()
            if (preferred != null) {
                openFile(preferred)
            } else {
                openWelcomeTab()
            }
            return
        }

        val currentExpanded = if (snapshot.expandedFolderPaths.isNotEmpty()) {
            snapshot.expandedFolderPaths
        } else {
            _uiState.value.expandedFolders
        }
        val flat = withContext(Dispatchers.Default) {
            FileTreeFlattener.flatten(_uiState.value.fileTree, currentExpanded)
        }
        val targetActivePath = snapshot.activeTabPath
            ?.takeIf { candidate -> restoredTabs.any { it.relativePath == candidate } }
            ?: restoredTabs.lastOrNull()?.relativePath
        val activeTab = restoredTabs.firstOrNull { it.relativePath == targetActivePath }
        val activeLineCount = activeTab?.let { max(1, it.content.count { ch -> ch == '\n' } + 1) } ?: 1

        _uiState.update { state ->
            state.copy(
                openTabs = restoredTabs,
                activeTabPath = targetActivePath,
                expandedFolders = currentExpanded,
                flatFileNodes = flat,
                cursorLine = activeTab?.cursorLine ?: 1,
                cursorColumn = activeTab?.cursorColumn ?: 1,
                totalLines = activeLineCount,
                largeFileFastMode = activeLineCount > LARGE_FILE_FAST_MODE_LINE_THRESHOLD
            )
        }
        if (activeTab != null && activeTab.tabKind == EditorTabKind.CODE) {
            delay(80L)
            _editorCommands.tryEmit(EditorCommand.RestoreCursor(activeTab.cursorLine, activeTab.cursorColumn))
        }
    }

    fun importProjectFromZip(uri: Uri, displayName: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, statusBannerMessage = "Importing ZIP workspace…") }
            val baseName = displayName.substringBeforeLast('.').replace(Regex("[^A-Za-z0-9_-]"), "_")
                .ifBlank { "project_${System.currentTimeMillis() % 10000}" }
            val destDir = File(workspacesRoot, "${baseName}_${System.currentTimeMillis() % 10000}")
            val result = runCatching {
                ZipWorkspaceManager.importZipFromUri(getApplication(), uri, destDir)
            }
            result.onSuccess { count ->
                val allProjects = scanWorkspaces()
                val imported = allProjects.firstOrNull { it.rootPath == destDir.absolutePath }
                if (imported != null) {
                    loadProject(imported, openDefaultFile = true)
                    showMessage("Imported $count files into ${imported.name}")
                }
            }.onFailure { err ->
                destDir.deleteRecursively()
                _uiState.update { it.copy(isLoading = false) }
                showMessage("ZIP Import blocked: ${err.message ?: "Unknown error"}")
            }
        }
    }

    fun importProjectFromFolder(treeUri: Uri, displayName: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, statusBannerMessage = "Importing folder workspace…") }
            val baseName = displayName.replace(Regex("[^A-Za-z0-9_-]"), "_")
                .ifBlank { "folder_${System.currentTimeMillis() % 10000}" }
            val destDir = File(workspacesRoot, "${baseName}_${System.currentTimeMillis() % 10000}")
            val result = runCatching {
                ZipWorkspaceManager.importFolderFromTreeUri(getApplication(), treeUri, destDir)
            }
            result.onSuccess { count ->
                val allProjects = scanWorkspaces()
                val imported = allProjects.firstOrNull { it.rootPath == destDir.absolutePath }
                if (imported != null) {
                    loadProject(imported, openDefaultFile = true)
                    showMessage("Imported $count files from folder")
                }
            }.onFailure { err ->
                destDir.deleteRecursively()
                _uiState.update { it.copy(isLoading = false) }
                showMessage("Folder import failed: ${err.message ?: "Unknown error"}")
            }
        }
    }

    fun exportActiveProjectToZip(destUri: Uri) {
        val project = _uiState.value.activeProject ?: return
        viewModelScope.launch {
            saveAllDirtyTabsInternal()
            val result = runCatching {
                ZipWorkspaceManager.exportZipToUri(getApplication(), File(project.rootPath), destUri)
            }
            result.onSuccess { count ->
                showMessage("Exported $count files to ZIP cleanly")
            }.onFailure { err ->
                showMessage("Export failed: ${err.message ?: "Unknown error"}")
            }
        }
    }

    fun toggleFolderExpanded(relativePath: String) {
        viewModelScope.launch {
            val current = _uiState.value
            val next = current.expandedFolders.toMutableSet()
            if (!next.add(relativePath)) next.remove(relativePath)
            val flat = withContext(Dispatchers.Default) {
                FileTreeFlattener.flatten(current.fileTree, next)
            }
            _uiState.update { it.copy(expandedFolders = next, flatFileNodes = flat) }
            scheduleSessionPersist(immediate = false)
        }
    }

    fun collapseAllFolders() {
        viewModelScope.launch {
            val current = _uiState.value
            val emptySet = emptySet<String>()
            val flat = withContext(Dispatchers.Default) {
                FileTreeFlattener.flatten(current.fileTree, emptySet)
            }
            _uiState.update { it.copy(expandedFolders = emptySet, flatFileNodes = flat) }
            scheduleSessionPersist(immediate = false)
        }
    }

    fun openFile(relativePath: String, jumpToLineAfterOpen: Int? = null) {
        val currentState = _uiState.value
        val prevActivePath = currentState.activeTabPath
        if (prevActivePath != null && prevActivePath != relativePath) {
            flushOutgoingTabOnSwitch(prevActivePath)
        }
        val existing = currentState.openTabs.firstOrNull { it.relativePath == relativePath }
        if (existing != null) {
            val lineCount = max(1, existing.content.count { it == '\n' } + 1)
            _uiState.update {
                it.copy(
                    activeTabPath = relativePath,
                    cursorLine = existing.cursorLine,
                    cursorColumn = existing.cursorColumn,
                    totalLines = lineCount,
                    largeFileFastMode = lineCount > LARGE_FILE_FAST_MODE_LINE_THRESHOLD,
                    recentFilePaths = pushRecentFile(it.recentFilePaths, relativePath)
                )
            }
            scheduleSessionPersist(immediate = false)
            if (jumpToLineAfterOpen != null) {
                viewModelScope.launch {
                    delay(60L)
                    jumpToLine(jumpToLineAfterOpen)
                }
            }
            return
        }
        val project = currentState.activeProject ?: return
        viewModelScope.launch {
            val content = withContext(Dispatchers.IO) {
                runCatching { ZipWorkspaceManager.readFileUtf8(File(project.rootPath), relativePath) }
                    .getOrNull()
            } ?: return@launch
            val fileName = relativePath.substringAfterLast('/')
            val lineCount = max(1, content.count { it == '\n' } + 1)
            val tab = OpenEditorTab(
                relativePath = relativePath,
                fileName = fileName,
                language = CodeLanguageDetector.detect(code = content, filePath = fileName),
                content = content,
                savedContent = content,
                versionToken = nextVersionToken()
            )
            _uiState.update { state ->
                state.copy(
                    openTabs = state.openTabs + tab,
                    activeTabPath = relativePath,
                    cursorLine = 1,
                    cursorColumn = 1,
                    totalLines = lineCount,
                    largeFileFastMode = lineCount > LARGE_FILE_FAST_MODE_LINE_THRESHOLD,
                    recentFilePaths = pushRecentFile(state.recentFilePaths, relativePath)
                )
            }
            recordPersistedRecentFile(project, relativePath)
            scheduleSessionPersist(immediate = false)
            if (jumpToLineAfterOpen != null) {
                delay(120L)
                jumpToLine(jumpToLineAfterOpen)
            }
        }
    }

    fun openErrorLocation(rawFilePath: String, line1Based: Int) {
        val allPaths = _uiState.value.allRelativeFilePaths
        val clean = rawFilePath.replace('\\', '/').trimStart('/')
        val resolved = allPaths.firstOrNull { it.equals(clean, ignoreCase = true) }
            ?: allPaths.firstOrNull { it.endsWith("/$clean", ignoreCase = true) }
            ?: allPaths.firstOrNull { it.substringAfterLast('/').equals(clean.substringAfterLast('/'), ignoreCase = true) }

        if (resolved == null) {
            showMessage("File not found in workspace: $clean")
            return
        }
        dismissSheet()
        openFile(resolved, jumpToLineAfterOpen = line1Based)
        showMessage("Jumped to ${resolved.substringAfterLast('/')}:$line1Based")
    }

    fun selectTab(relativePath: String) {
        val currentState = _uiState.value
        val prevActivePath = currentState.activeTabPath
        if (prevActivePath != null && prevActivePath != relativePath) {
            flushOutgoingTabOnSwitch(prevActivePath)
        }
        val tab = currentState.openTabs.firstOrNull { it.relativePath == relativePath } ?: return
        val lines = max(1, tab.content.count { ch -> ch == '\n' } + 1)
        _uiState.update {
            it.copy(
                activeTabPath = relativePath,
                cursorLine = tab.cursorLine,
                cursorColumn = tab.cursorColumn,
                totalLines = lines,
                largeFileFastMode = lines > LARGE_FILE_FAST_MODE_LINE_THRESHOLD,
                recentFilePaths = pushRecentFile(it.recentFilePaths, relativePath)
            )
        }
        scheduleSessionPersist(immediate = false)
    }

    fun closeTab(relativePath: String) {
        val currentState = _uiState.value
        val closingTab = currentState.openTabs.firstOrNull { it.relativePath == relativePath }
        val termId = closingTab?.terminalSessionId
        if (termId != null) {
            terminalSessionManager.closeSession(termId)
        }
        val projectRoot = currentState.activeProject?.rootPath
        if (projectRoot != null && closingTab?.tabKind == EditorTabKind.CODE) {
            viewModelScope.launch(Dispatchers.IO) {
                sessionStore.deleteDraftForTab(projectRoot, relativePath)
            }
        }
        _uiState.update { state ->
            val remaining = state.openTabs.filterNot { it.relativePath == relativePath }
            val nextActive = if (state.activeTabPath == relativePath) {
                remaining.lastOrNull()?.relativePath
            } else {
                state.activeTabPath
            }
            val nextTab = remaining.firstOrNull { it.relativePath == nextActive }
            val updatedSessions = if (termId != null) state.terminalSessions - termId else state.terminalSessions
            state.copy(
                openTabs = remaining,
                activeTabPath = nextActive,
                cursorLine = nextTab?.cursorLine ?: 1,
                cursorColumn = nextTab?.cursorColumn ?: 1,
                terminalSessions = updatedSessions
            )
        }
        scheduleSessionPersist(immediate = true)
    }

    fun onEditorContentEdited(newContent: String) {
        val stateBefore = _uiState.value
        val activePath = stateBefore.activeTabPath ?: return
        _uiState.update { state ->
            val updatedTabs = state.openTabs.map { tab ->
                if (tab.relativePath == activePath) tab.copy(content = newContent) else tab
            }
            state.copy(
                openTabs = updatedTabs,
                lastAutoSavedLabel = null
            )
        }
        if (stateBefore.chunks.isNotEmpty()) {
            scheduleDebouncedChunkEvaluation()
        }
        scheduleSmartExtrasRefresh()
        val projectRoot = stateBefore.activeProject?.rootPath?.let { File(it) }
        if (projectRoot != null) {
            lspClientManager.notifyDocumentChanged(File(projectRoot, activePath), newContent)
            scheduleDraftBufferWrite(projectRoot.absolutePath, activePath, newContent)
        }
        scheduleAutosaveIfEnabled(activePath)
    }

    private fun scheduleDraftBufferWrite(projectRootPath: String, relativePath: String, content: String) {
        val tab = _uiState.value.openTabs.firstOrNull { it.relativePath == relativePath } ?: return
        if (tab.tabKind != EditorTabKind.CODE || tab.remoteOrigin != null || tab.remoteServerOrigin != null) return
        draftBufferJob?.cancel()
        draftBufferJob = viewModelScope.launch(Dispatchers.IO) {
            delay(350L)
            val latestTab = _uiState.value.openTabs.firstOrNull { it.relativePath == relativePath }
            if (latestTab != null && latestTab.isDirty) {
                sessionStore.writeDraft(projectRootPath, relativePath, latestTab.content)
            } else {
                sessionStore.deleteDraftForTab(projectRootPath, relativePath)
            }
            persistSessionSnapshotNow()
        }
    }

    private fun scheduleAutosaveIfEnabled(targetPath: String) {
        autosaveJob?.cancel()
        val settings = _uiState.value.ideSettings
        if (!settings.autosaveEnabled) return
        val tab = _uiState.value.openTabs.firstOrNull { it.relativePath == targetPath } ?: return
        if (tab.tabKind != EditorTabKind.CODE || tab.isReadOnly || tab.remoteOrigin != null || tab.remoteServerOrigin != null) {
            return
        }
        autosaveJob = viewModelScope.launch {
            delay(settings.autosaveDelayMs)
            saveTabByPathInternal(
                relativePath = targetPath,
                silent = true,
                allowFormatOnSave = false
            )
        }
    }

    private fun flushOutgoingTabOnSwitch(outgoingPath: String) {
        val state = _uiState.value
        val tab = state.openTabs.firstOrNull { it.relativePath == outgoingPath } ?: return
        if (!tab.isDirty || tab.tabKind != EditorTabKind.CODE || tab.isReadOnly ||
            tab.remoteOrigin != null || tab.remoteServerOrigin != null
        ) {
            return
        }
        val projectRoot = state.activeProject?.rootPath ?: return
        viewModelScope.launch {
            if (_uiState.value.ideSettings.autosaveEnabled) {
                saveTabByPathInternal(outgoingPath, silent = true, allowFormatOnSave = true)
            } else {
                withContext(Dispatchers.IO) {
                    sessionStore.writeDraft(projectRoot, outgoingPath, tab.content)
                }
                persistSessionSnapshotNow()
            }
        }
    }

    fun onCursorChanged(line1Based: Int, col1Based: Int, totalLines: Int) {
        val safeLine = line1Based.coerceAtLeast(1)
        val safeCol = col1Based.coerceAtLeast(1)
        _uiState.update { state ->
            val autoFast = if (totalLines > LARGE_FILE_FAST_MODE_LINE_THRESHOLD) true else state.largeFileFastMode
            val activePath = state.activeTabPath
            val activeTab = state.openTabs.firstOrNull { it.relativePath == activePath }
            val updatedTabs = if (activeTab != null &&
                (activeTab.cursorLine != safeLine || activeTab.cursorColumn != safeCol)
            ) {
                state.openTabs.map { t ->
                    if (t.relativePath == activePath) {
                        t.copy(cursorLine = safeLine, cursorColumn = safeCol)
                    } else t
                }
            } else {
                state.openTabs
            }
            state.copy(
                openTabs = updatedTabs,
                cursorLine = safeLine,
                cursorColumn = safeCol,
                totalLines = totalLines,
                largeFileFastMode = autoFast
            )
        }
        scheduleSmartExtrasRefresh()
        scheduleSessionPersist(immediate = false)
    }

    fun toggleLargeFileFastMode() {
        _uiState.update { it.copy(largeFileFastMode = !it.largeFileFastMode) }
        scheduleSmartExtrasRefresh()
    }

    fun toggleWordWrap() {
        val next = !_uiState.value.wordWrapEnabled
        val updatedSettings = _uiState.value.ideSettings.copy(wordWrap = next)
        _uiState.update { it.copy(wordWrapEnabled = next, ideSettings = updatedSettings) }
        persistIdeSettingsSnapshot(updatedSettings)
    }

    fun saveActiveFile(silent: Boolean = false) {
        val tab = _uiState.value.activeTab ?: return
        if (!tab.isDirty) return
        if (tab.remoteOrigin != null) {
            handleSaveRemoteGitHubTab(tab)
            return
        }
        if (tab.remoteServerOrigin != null) {
            handleSaveRemoteServerTab(tab)
            return
        }
        viewModelScope.launch {
            saveTabByPathInternal(
                relativePath = tab.relativePath,
                silent = silent,
                allowFormatOnSave = true
            )
        }
    }

    fun saveTabByPath(relativePath: String, silent: Boolean = true) {
        viewModelScope.launch {
            saveTabByPathInternal(
                relativePath = relativePath,
                silent = silent,
                allowFormatOnSave = !silent
            )
        }
    }

    private suspend fun saveTabByPathInternal(
        relativePath: String,
        silent: Boolean,
        allowFormatOnSave: Boolean
    ): Boolean {
        val stateBefore = _uiState.value
        val tab = stateBefore.openTabs.firstOrNull { it.relativePath == relativePath } ?: return false
        if (!tab.isDirty || tab.tabKind != EditorTabKind.CODE) return false
        if (tab.remoteOrigin != null || tab.remoteServerOrigin != null) return false
        if (tab.isReadOnly) {
            if (!silent) {
                showMessage("File is Read-Only — disable Read-Only in File Actions to save.")
            }
            return false
        }
        val project = stateBefore.activeProject ?: return false
        val snapshotContent = tab.content
        val shouldFormat = allowFormatOnSave && stateBefore.ideSettings.formatOnSave
        val contentToSave = if (shouldFormat) {
            runCatching { SmartColorFormatter.formatCodeIndentation(snapshotContent, tab.language) }
                .getOrDefault(snapshotContent)
        } else {
            snapshotContent
        }
        val didFormat = contentToSave != snapshotContent
        val root = File(project.rootPath)
        withContext(Dispatchers.IO) {
            undoManager.applyBatch(
                label = if (didFormat) "Format & Save ${tab.fileName}" else "Edit ${tab.fileName}",
                mutations = mapOf(tab.relativePath to contentToSave),
                readFileOrNull = { p ->
                    runCatching { ZipWorkspaceManager.readFileUtf8(root, p) }.getOrNull()
                },
                writeFileAtomic = { p, c ->
                    ZipWorkspaceManager.writeFileAtomic(root, p, c)
                }
            )
            sessionStore.deleteDraftForTab(project.rootPath, tab.relativePath)
        }
        val savedBadge = IdeUiStrings.text(IdeStrKey.AUTOSAVE_BADGE_SAVED, _uiState.value.guideLanguage)
        _uiState.update { state ->
            state.copy(
                openTabs = state.openTabs.map { t ->
                    if (t.relativePath == tab.relativePath) {
                        if (t.content == snapshotContent) {
                            t.copy(
                                content = contentToSave,
                                savedContent = contentToSave,
                                versionToken = if (didFormat) nextVersionToken() else t.versionToken
                            )
                        } else {
                            // User typed new edits while IO save was running: preserve new edits & keep dirty
                            t.copy(savedContent = contentToSave)
                        }
                    } else t
                },
                canUndo = undoManager.canUndo,
                canRedo = undoManager.canRedo,
                undoCount = undoManager.undoCount,
                redoCount = undoManager.redoCount,
                lastAutoSavedLabel = savedBadge
            )
        }
        showAutoSaveBadgeBriefly()
        refreshReleaseInfo()
        if (_uiState.value.chunks.isNotEmpty()) {
            evaluateAllChunks()
        }
        scheduleSessionPersist(immediate = false)
        scheduleSafIncrementalMirrorPaths(listOf(tab.relativePath))
        if (!silent) {
            showMessage(if (didFormat) "Formatted & saved ${tab.fileName}" else "Saved ${tab.fileName}")
        }
        return true
    }

    private fun showAutoSaveBadgeBriefly() {
        autosaveLabelJob?.cancel()
        autosaveLabelJob = viewModelScope.launch {
            delay(4500L)
            _uiState.update { it.copy(lastAutoSavedLabel = null) }
        }
    }

    private suspend fun saveAllDirtyTabsInternal() {
        val state = _uiState.value
        val project = state.activeProject ?: return
        // Strictly isolate remote GitHub virtual tabs from local workspace disk files
        val dirty = state.openTabs.filter {
            it.isDirty && it.tabKind == EditorTabKind.CODE && !it.isReadOnly &&
                !it.isRemoteGitHubTab && !it.isRemoteServerTab
        }
        if (dirty.isEmpty()) return
        val root = File(project.rootPath)
        val snapshotMap = dirty.associate { it.relativePath to it.content }
        withContext(Dispatchers.IO) {
            for (tab in dirty) {
                ZipWorkspaceManager.writeFileAtomic(root, tab.relativePath, tab.content)
                sessionStore.deleteDraftForTab(project.rootPath, tab.relativePath)
            }
        }
        _uiState.update { s ->
            s.copy(
                openTabs = s.openTabs.map { tab ->
                    val written = snapshotMap[tab.relativePath]
                    if (written != null) {
                        tab.copy(savedContent = written)
                    } else tab
                },
                lastAutoSavedLabel = IdeUiStrings.text(IdeStrKey.AUTOSAVE_BADGE_SAVED, s.guideLanguage)
            )
        }
        showAutoSaveBadgeBriefly()
        scheduleSafIncrementalMirrorPaths(snapshotMap.keys)
    }

    fun createNewFile(relativePath: String) {
        val project = _uiState.value.activeProject ?: return
        val clean = relativePath.trim().trimStart('/')
        if (clean.isBlank()) return
        viewModelScope.launch {
            val root = File(project.rootPath)
            val ok = withContext(Dispatchers.IO) {
                runCatching { ZipWorkspaceManager.createFile(root, clean, "") }.getOrDefault(false)
            }
            if (ok) {
                refreshFileTree()
                openFile(clean)
                scheduleSafIncrementalMirrorPaths(listOf(clean))
                showMessage("Created $clean")
            } else {
                showMessage("Could not create file: $clean")
            }
        }
    }

    fun createNewFolder(relativePath: String) {
        val project = _uiState.value.activeProject ?: return
        val clean = relativePath.trim().trimStart('/')
        if (clean.isBlank()) return
        viewModelScope.launch {
            val root = File(project.rootPath)
            val ok = withContext(Dispatchers.IO) {
                runCatching { ZipWorkspaceManager.createFolder(root, clean) }.getOrDefault(false)
            }
            if (ok) {
                refreshFileTree()
                showMessage("Created folder $clean")
            } else {
                showMessage("Could not create folder: $clean")
            }
        }
    }

    fun renameWorkspaceEntry(oldRelativePath: String, newName: String) {
        val project = _uiState.value.activeProject ?: return
        val cleanNewName = newName.trim().replace('/', '_')
        if (cleanNewName.isBlank()) return
        val parent = oldRelativePath.substringBeforeLast('/', "")
        val newRel = if (parent.isEmpty()) cleanNewName else "$parent/$cleanNewName"
        viewModelScope.launch {
            val root = File(project.rootPath)
            val ok = withContext(Dispatchers.IO) {
                runCatching { ZipWorkspaceManager.renamePath(root, oldRelativePath, newRel) }.getOrDefault(false)
            }
            if (ok) {
                _uiState.update { state ->
                    val updatedTabs = state.openTabs.map { t ->
                        if (t.relativePath == oldRelativePath) {
                            t.copy(
                                relativePath = newRel,
                                fileName = cleanNewName,
                                language = CodeLanguage.fromFileName(cleanNewName)
                            )
                        } else t
                    }
                    state.copy(
                        openTabs = updatedTabs,
                        activeTabPath = if (state.activeTabPath == oldRelativePath) newRel else state.activeTabPath
                    )
                }
                refreshFileTree()
                scheduleSessionPersist(immediate = false)
                scheduleSafRenameOrReplace(oldRelativePath, newRel)
                showMessage("Renamed to $cleanNewName")
            } else {
                showMessage("Rename failed")
            }
        }
    }

    fun deleteWorkspaceEntry(relativePath: String) {
        val project = _uiState.value.activeProject ?: return
        viewModelScope.launch {
            val root = File(project.rootPath)
            val ok = withContext(Dispatchers.IO) {
                sessionStore.deleteDraftForTab(root.absolutePath, relativePath)
                runCatching { ZipWorkspaceManager.deletePath(root, relativePath) }.getOrDefault(false)
            }
            if (ok) {
                _uiState.update { state ->
                    val remaining = state.openTabs.filterNot {
                        it.relativePath == relativePath || it.relativePath.startsWith("$relativePath/")
                    }
                    val nextActive = if (state.activeTabPath != null &&
                        remaining.none { it.relativePath == state.activeTabPath }
                    ) {
                        remaining.lastOrNull()?.relativePath
                    } else {
                        state.activeTabPath
                    }
                    state.copy(openTabs = remaining, activeTabPath = nextActive)
                }
                refreshFileTree()
                scheduleSessionPersist(immediate = true)
                scheduleSafDeleteEntry(relativePath)
                showMessage("Deleted $relativePath")
            }
        }
    }

    private suspend fun refreshFileTree() {
        val project = _uiState.value.activeProject ?: return
        val root = File(project.rootPath)
        val expanded = _uiState.value.expandedFolders
        val (tree, paths, flat) = withContext(Dispatchers.IO) {
            val t = ZipWorkspaceManager.scanFileTree(root)
            val p = ZipWorkspaceManager.listAllRelativeFilePaths(root)
            val f = FileTreeFlattener.flatten(t, expanded)
            Triple(t, p, f)
        }
        _uiState.update {
            it.copy(
                fileTree = tree,
                flatFileNodes = flat,
                allRelativeFilePaths = paths,
                activeProject = it.activeProject?.copy(fileCount = paths.size)
            )
        }
    }

    // === Editor Commands ===

    fun insertSymbol(symbol: String) {
        if (_uiState.value.activeTab?.isReadOnly == true) {
            showMessage("File is Read-Only — disable Read-Only in File Actions to edit.")
            return
        }
        _editorCommands.tryEmit(EditorCommand.InsertSymbol(symbol))
    }

    fun moveCursor(direction: CursorDirection, extendSelection: Boolean) {
        _editorCommands.tryEmit(EditorCommand.MoveCursor(direction, extendSelection))
    }

    fun clearEditorSelection() {
        _editorCommands.tryEmit(EditorCommand.ClearSelection)
    }

    fun hideSoftKeyboard() {
        _editorCommands.tryEmit(EditorCommand.HideKeyboard)
    }

    fun jumpToLine(line1Based: Int) {
        _editorCommands.tryEmit(EditorCommand.JumpToLine(line1Based))
    }

    fun selectLineRange(fromLine1Based: Int, toLine1Based: Int) {
        _editorCommands.tryEmit(EditorCommand.SelectLineRange(fromLine1Based, toLine1Based))
    }

    fun selectAndCopyRange(fromLine1Based: Int, toLine1Based: Int, onExtracted: (String) -> Unit) {
        _editorCommands.tryEmit(EditorCommand.SelectAndCopyRange(fromLine1Based, toLine1Based, onExtracted))
    }

    // === Modal Sheets ===

    fun openSheet(sheet: ActiveModalSheet) {
        _uiState.update { it.copy(activeSheet = sheet) }
        when (sheet) {
            ActiveModalSheet.RELEASE_HELPER -> refreshReleaseInfo()
            ActiveModalSheet.PRO_BUILD_DASHBOARD -> {
                refreshToolchains()
                refreshDirectBuildEligibility()
            }
            ActiveModalSheet.AI_PATCHER -> if (_uiState.value.chunks.isNotEmpty()) evaluateAllChunks()
            ActiveModalSheet.PLUGIN_MANAGER -> refreshToolchains()
            ActiveModalSheet.LOGCAT_VIEWER -> startLogcatStream()
            ActiveModalSheet.SVG_STUDIO -> preloadSvgStudioFromActiveTabIfSvg()
            ActiveModalSheet.SPLASH_STUDIO -> preloadSplashAppIconPreview()
            ActiveModalSheet.BUILD_FEATURES -> refreshBuildFeaturesFromGradle()
            ActiveModalSheet.GITHUB_LIVE_WORKSPACE -> refreshGitHubLiveWorkspaceOnOpen()
            ActiveModalSheet.PLUGIN_STORE -> {
                refreshInstalledExternalPlugins()
                if (_uiState.value.externalPluginStoreState.explorePlugins.isEmpty()) {
                    refreshExternalPluginRegistry()
                }
            }
            else -> Unit
        }
    }

    fun openCommandPalette(commandMode: Boolean = false) {
        _uiState.update {
            it.copy(
                commandPaletteInitialCommandMode = commandMode,
                activeSheet = ActiveModalSheet.COMMAND_PALETTE
            )
        }
    }

    fun dismissSheet() {
        _uiState.update { it.copy(activeSheet = ActiveModalSheet.NONE, versionBumpPreview = null) }
    }

    fun dismissStatusBanner() {
        _uiState.update { it.copy(statusBannerMessage = null) }
    }

    fun showMessage(msg: String) {
        _uiState.update { it.copy(statusBannerMessage = msg) }
    }

    // === Global Atomic Multi-File Undo / Redo (Disk-Backed) ===

    fun performAtomicUndo() {
        val project = _uiState.value.activeProject ?: return
        if (!undoManager.canUndo) return
        viewModelScope.launch {
            val root = File(project.rootPath)
            val touchedPaths = withContext(Dispatchers.IO) {
                undoManager.undo(
                    writeFileAtomic = { p, c -> ZipWorkspaceManager.writeFileAtomic(root, p, c) },
                    deleteFile = { p -> ZipWorkspaceManager.deletePath(root, p) }
                )
            }
            reloadOpenTabs(touchedPaths)
            refreshFileTree()
            refreshReleaseInfo()
            if (_uiState.value.chunks.isNotEmpty()) evaluateAllChunks()
            _uiState.update {
                it.copy(
                    canUndo = undoManager.canUndo,
                    canRedo = undoManager.canRedo,
                    undoCount = undoManager.undoCount,
                    redoCount = undoManager.redoCount
                )
            }
            showMessage("Atomic Undo restored ${touchedPaths.size} file(s)")
        }
    }

    fun performAtomicRedo() {
        val project = _uiState.value.activeProject ?: return
        if (!undoManager.canRedo) return
        viewModelScope.launch {
            val root = File(project.rootPath)
            val touchedPaths = withContext(Dispatchers.IO) {
                undoManager.redo(
                    writeFileAtomic = { p, c -> ZipWorkspaceManager.writeFileAtomic(root, p, c) },
                    deleteFile = { p -> ZipWorkspaceManager.deletePath(root, p) }
                )
            }
            reloadOpenTabs(touchedPaths)
            refreshFileTree()
            refreshReleaseInfo()
            if (_uiState.value.chunks.isNotEmpty()) evaluateAllChunks()
            _uiState.update {
                it.copy(
                    canUndo = undoManager.canUndo,
                    canRedo = undoManager.canRedo,
                    undoCount = undoManager.undoCount,
                    redoCount = undoManager.redoCount
                )
            }
            showMessage("Atomic Redo re-applied ${touchedPaths.size} file(s)")
        }
    }

    private suspend fun reloadOpenTabs(paths: Set<String>) {
        if (paths.isEmpty()) return
        val project = _uiState.value.activeProject ?: return
        val root = File(project.rootPath)
        val reloadedContents = withContext(Dispatchers.IO) {
            paths.associateWith { p ->
                runCatching { ZipWorkspaceManager.readFileUtf8(root, p) }.getOrNull()
            }
        }
        _uiState.update { state ->
            val updatedTabs = state.openTabs.mapNotNull { tab ->
                if (tab.relativePath in paths) {
                    val fresh = reloadedContents[tab.relativePath]
                    if (fresh != null) {
                        tab.copy(
                            content = fresh,
                            savedContent = fresh,
                            versionToken = nextVersionToken()
                        )
                    } else {
                        null
                    }
                } else tab
            }
            val nextActive = if (state.activeTabPath != null && updatedTabs.any { it.relativePath == state.activeTabPath }) {
                state.activeTabPath
            } else {
                updatedTabs.lastOrNull()?.relativePath
            }
            state.copy(openTabs = updatedTabs, activeTabPath = nextActive)
        }
    }

    // === Stage 2: Multi-File AI Patcher (with 200ms Debounced Diagnostics) ===

    fun updateRawAiInput(text: String) {
        _uiState.update { it.copy(rawAiInput = text) }
    }

    fun toggleFlexibleIndent(enabled: Boolean) {
        _uiState.update { it.copy(flexibleIndentEnabled = enabled) }
        evaluateAllChunks()
    }

    fun toggleBilingualOdia(enabled: Boolean) {
        viewModelScope.launch { prefsStore.setBilingualOdia(enabled) }
    }

    fun setStrictAllOrNothingEnabled(enabled: Boolean) {
        _uiState.update { it.copy(strictAllOrNothingEnabled = enabled) }
    }

    fun parseAiResponse(rawText: String = _uiState.value.rawAiInput) {
        viewModelScope.launch {
            saveAllDirtyTabsInternal()
            val state = _uiState.value
            val parsed = withContext(Dispatchers.Default) {
                AiResponseParser.parse(
                    rawResponse = rawText,
                    workspaceFilePaths = state.allRelativeFilePaths,
                    activeFilePath = state.activeTabPath
                )
            }
            _uiState.update {
                it.copy(
                    rawAiInput = rawText,
                    chunks = parsed,
                    selectedChunkId = parsed.firstOrNull()?.id,
                    selectedCandidateIndexByChunk = emptyMap()
                )
            }
            if (parsed.isEmpty()) {
                showMessage("No patch chunks detected. Paste Markdown code pairs or unified diff.")
            } else {
                evaluateAllChunks()
                showMessage("Extracted ${parsed.size} patch chunk(s)")
            }
        }
    }

    fun selectChunk(chunkId: String) {
        _uiState.update { it.copy(selectedChunkId = chunkId) }
    }

    fun assignChunkTargetFile(chunkId: String, targetPath: String) {
        _uiState.update { state ->
            state.copy(
                chunks = state.chunks.map { c ->
                    if (c.id == chunkId) {
                        c.copy(
                            targetFilePath = targetPath,
                            ambiguousCandidates = emptyList(),
                            activeOccurrenceIndex = 0,
                            userConfirmedOccurrence = false,
                            language = CodeLanguageDetector.detect(
                                code = c.findCode.ifBlank { c.replaceCode },
                                filePath = targetPath
                            )
                        )
                    } else c
                }
            )
        }
        evaluateAllChunks()
    }

    fun clearAiPatcher() {
        _uiState.update {
            it.copy(
                rawAiInput = "",
                chunks = emptyList(),
                selectedChunkId = null,
                evaluations = emptyMap(),
                overlapWarnings = emptyList(),
                selectedCandidateIndexByChunk = emptyMap()
            )
        }
    }

    suspend fun readFileContentForPreview(relativePath: String): String? {
        val state = _uiState.value
        state.openTabs.firstOrNull { it.relativePath == relativePath }?.let { return it.content }
        val project = state.activeProject ?: return null
        return withContext(Dispatchers.IO) {
            runCatching { ZipWorkspaceManager.readFileUtf8(File(project.rootPath), relativePath) }.getOrNull()
        }
    }

    fun updateChunkCode(chunkId: String, newFind: String, newReplace: String) {
        _uiState.update { state ->
            state.copy(
                chunks = state.chunks.map { c ->
                    if (c.id == chunkId) {
                        val findChanged = c.findCode != newFind
                        c.copy(
                            findCode = newFind,
                            replaceCode = newReplace,
                            userConfirmedOccurrence = if (findChanged) false else c.userConfirmedOccurrence,
                            activeOccurrenceIndex = if (findChanged) 0 else c.activeOccurrenceIndex
                        )
                    } else c
                }
            )
        }
        // 200ms debounced background re-evaluation for smooth typing
        scheduleDebouncedChunkEvaluation()
    }

    fun deleteChunk(chunkId: String) {
        _uiState.update { state ->
            val remaining = state.chunks.filterNot { it.id == chunkId }
                .mapIndexed { idx, c -> c.copy(index = idx + 1) }
            val nextSel = if (state.selectedChunkId == chunkId) {
                remaining.firstOrNull()?.id
            } else {
                state.selectedChunkId
            }
            state.copy(chunks = remaining, selectedChunkId = nextSel)
        }
        evaluateAllChunks()
    }

    fun stepChunkOccurrence(chunkId: String, delta: Int) {
        val eval = _uiState.value.evaluations[chunkId] ?: return
        if (eval.occurrences.isEmpty()) return
        _uiState.update { state ->
            state.copy(
                chunks = state.chunks.map { c ->
                    if (c.id == chunkId) {
                        val size = eval.occurrences.size
                        val nextIdx = ((c.activeOccurrenceIndex + delta) % size + size) % size
                        c.copy(activeOccurrenceIndex = nextIdx, userConfirmedOccurrence = true)
                    } else c
                }
            )
        }
        evaluateAllChunks()
    }

    fun confirmChunkOccurrence(chunkId: String) {
        _uiState.update { state ->
            state.copy(
                chunks = state.chunks.map { c ->
                    if (c.id == chunkId) c.copy(userConfirmedOccurrence = true) else c
                }
            )
        }
        evaluateAllChunks()
    }

    fun buildCorrectiveFixPrompt(chunkId: String, onReady: (String) -> Unit) {
        val state = _uiState.value
        val chunk = state.chunks.firstOrNull { it.id == chunkId } ?: return
        val eval = state.evaluations[chunkId]
        val project = state.activeProject
        val target = chunk.targetFilePath
        viewModelScope.launch {
            val fileContent = if (project != null && target != null) {
                withContext(Dispatchers.IO) {
                    state.openTabs.firstOrNull { it.relativePath == target }?.content
                        ?: runCatching { ZipWorkspaceManager.readFileUtf8(File(project.rootPath), target) }.getOrNull()
                }
            } else null
            val prompt = withContext(Dispatchers.Default) {
                CorrectivePromptBuilder.build(chunk, eval, fileContent)
            }
            onReady(prompt)
        }
    }

    fun selectFuzzyCandidate(chunkId: String, candidateIndex: Int) {
        _uiState.update { state ->
            val map = state.selectedCandidateIndexByChunk.toMutableMap()
            map[chunkId] = candidateIndex
            state.copy(selectedCandidateIndexByChunk = map)
        }
        evaluateAllChunks()
    }

    private fun scheduleDebouncedChunkEvaluation() {
        chunkEvalRequests.tryEmit(Unit)
    }

    fun evaluateAllChunks() {
        viewModelScope.launch { evaluateAllChunksSuspend() }
    }

    private suspend fun evaluateAllChunksSuspend() {
        val state = _uiState.value
        val project = state.activeProject ?: return
        if (state.chunks.isEmpty()) {
            _uiState.update { it.copy(evaluations = emptyMap(), overlapWarnings = emptyList()) }
            return
        }

        val root = File(project.rootPath)
        val (evals, overlaps) = withContext(Dispatchers.Default) {
            val fileCache = HashMap<String, String?>()
            fun loadContent(relPath: String): String? {
                if (fileCache.containsKey(relPath)) return fileCache[relPath]
                val open = state.openTabs.firstOrNull { it.relativePath == relPath }
                val txt = open?.content ?: runCatching {
                    ZipWorkspaceManager.readFileUtf8(root, relPath)
                }.getOrNull()
                fileCache[relPath] = txt
                return txt
            }

            val map = LinkedHashMap<String, ChunkEvaluation>(state.chunks.size)
            for (chunk in state.chunks) {
                val target = chunk.targetFilePath
                val content = if (target != null) loadContent(target) else null
                val candIdx = state.selectedCandidateIndexByChunk[chunk.id] ?: 0
                map[chunk.id] = SmartPatchPlanner.evaluateChunk(
                    chunk = chunk,
                    fileContent = content,
                    flexibleIndentEnabled = state.flexibleIndentEnabled,
                    selectedCandidateIndex = candIdx
                )
            }

            map to detectOverlaps(state.chunks, map)
        }

        _uiState.update { it.copy(evaluations = evals, overlapWarnings = overlaps) }
    }

    private fun detectOverlaps(
        chunks: List<PatchChunk>,
        evals: Map<String, ChunkEvaluation>
    ): List<OverlapWarning> {
        val warnings = ArrayList<OverlapWarning>()
        val byFile = chunks.groupBy { it.targetFilePath }
        for ((filePath, fileChunks) in byFile) {
            if (filePath == null || fileChunks.size < 2) continue
            for (i in fileChunks.indices) {
                val c1 = fileChunks[i]
                val e1 = evals[c1.id] ?: continue
                val occ1 = e1.occurrences.getOrNull(c1.activeOccurrenceIndex) ?: e1.occurrences.firstOrNull() ?: continue
                for (j in i + 1 until fileChunks.size) {
                    val c2 = fileChunks[j]
                    val e2 = evals[c2.id] ?: continue
                    val occ2 = e2.occurrences.getOrNull(c2.activeOccurrenceIndex) ?: e2.occurrences.firstOrNull() ?: continue
                    if (occ1.startOffset < occ2.startOffset + occ2.length &&
                        occ2.startOffset < occ1.startOffset + occ1.length
                    ) {
                        warnings.add(
                            OverlapWarning(
                                filePath = filePath,
                                firstChunkIndex = c1.index,
                                secondChunkIndex = c2.index,
                                lineStart = min(occ1.startLine, occ2.startLine),
                                lineEnd = max(occ1.endLine, occ2.endLine)
                            )
                        )
                    }
                }
            }
        }
        return warnings
    }

    fun autoSortChunks() {
        val state = _uiState.value
        val sorted = state.chunks.sortedWith(
            compareBy<PatchChunk> { it.targetFilePath ?: "zzz" }
                .thenBy { state.evaluations[it.id]?.primaryLine ?: Int.MAX_VALUE }
        ).mapIndexed { idx, chunk -> chunk.copy(index = idx + 1) }

        _uiState.update { it.copy(chunks = sorted) }
        showMessage("Auto-sorted ${sorted.size} chunk(s) by file & line order")
    }

    fun diagnosticFixLine(chunkId: String, findLineIndex: Int, replacementFileLine: String) {
        val chunk = _uiState.value.chunks.firstOrNull { it.id == chunkId } ?: return
        val lines = PatchEngine.normalize(chunk.findCode).split('\n').toMutableList()
        if (findLineIndex in lines.indices) {
            lines[findLineIndex] = replacementFileLine
            updateChunkCodeImmediate(chunkId, lines.joinToString("\n"), chunk.replaceCode)
        }
    }

    fun diagnosticInsertLine(chunkId: String, insertAtIndex: Int, fileLine: String) {
        val chunk = _uiState.value.chunks.firstOrNull { it.id == chunkId } ?: return
        val lines = PatchEngine.normalize(chunk.findCode).split('\n').toMutableList()
        lines.add(insertAtIndex.coerceIn(0, lines.size), fileLine)
        updateChunkCodeImmediate(chunkId, lines.joinToString("\n"), chunk.replaceCode)
    }

    fun diagnosticDeleteLine(chunkId: String, deleteAtIndex: Int) {
        val chunk = _uiState.value.chunks.firstOrNull { it.id == chunkId } ?: return
        val lines = PatchEngine.normalize(chunk.findCode).split('\n').toMutableList()
        if (lines.size > 1 && deleteAtIndex in lines.indices) {
            lines.removeAt(deleteAtIndex)
            updateChunkCodeImmediate(chunkId, lines.joinToString("\n"), chunk.replaceCode)
        }
    }

    private fun updateChunkCodeImmediate(chunkId: String, newFind: String, newReplace: String) {
        _uiState.update { state ->
            state.copy(
                chunks = state.chunks.map { c ->
                    if (c.id == chunkId) {
                        val findChanged = c.findCode != newFind
                        c.copy(
                            findCode = newFind,
                            replaceCode = newReplace,
                            userConfirmedOccurrence = if (findChanged) false else c.userConfirmedOccurrence,
                            activeOccurrenceIndex = if (findChanged) 0 else c.activeOccurrenceIndex
                        )
                    } else c
                }
            )
        }
        evaluateAllChunks()
    }

    fun diagnosticExpandContext(chunkId: String, extraLines: Int = 3) {
        val state = _uiState.value
        val project = state.activeProject ?: return
        val chunk = state.chunks.firstOrNull { it.id == chunkId } ?: return
        val target = chunk.targetFilePath ?: return
        val eval = state.evaluations[chunkId] ?: return
        val anchorStart: Int
        val anchorEnd: Int
        val bestFuzzy = eval.bestFuzzy
        if (bestFuzzy != null) {
            anchorStart = bestFuzzy.startLine
            anchorEnd = bestFuzzy.endLine
        } else if (eval.occurrences.isNotEmpty()) {
            val occ = eval.occurrences.getOrNull(chunk.activeOccurrenceIndex) ?: eval.occurrences.first()
            anchorStart = occ.startLine
            anchorEnd = occ.endLine
        } else {
            return
        }

        viewModelScope.launch {
            val content = withContext(Dispatchers.IO) {
                state.openTabs.firstOrNull { it.relativePath == target }?.content
                    ?: runCatching { ZipWorkspaceManager.readFileUtf8(File(project.rootPath), target) }.getOrNull()
            } ?: return@launch
            val fileLines = PatchEngine.normalize(content).split('\n')
            val newStart = max(0, anchorStart - 1 - extraLines)
            val newEnd = min(fileLines.lastIndex, anchorEnd - 1 + extraLines)
            val expandedFind = fileLines.subList(newStart, newEnd + 1).joinToString("\n")
            val topPad = if (newStart < anchorStart - 1) {
                fileLines.subList(newStart, anchorStart - 1).joinToString("\n") + "\n"
            } else ""
            val botPad = if (newEnd > anchorEnd - 1) {
                "\n" + fileLines.subList(anchorEnd, newEnd + 1).joinToString("\n")
            } else ""
            updateChunkCodeImmediate(chunkId, expandedFind, topPad + PatchEngine.normalize(chunk.replaceCode) + botPad)
            showMessage("Expanded context by ±$extraLines lines")
        }
    }

    fun autoFixChunk(chunkId: String) {
        val state = _uiState.value
        val project = state.activeProject ?: return
        val chunk = state.chunks.firstOrNull { it.id == chunkId } ?: return
        val target = chunk.targetFilePath ?: return
        val cand = state.evaluations[chunkId]?.bestFuzzy ?: return

        viewModelScope.launch {
            val content = withContext(Dispatchers.IO) {
                state.openTabs.firstOrNull { it.relativePath == target }?.content
                    ?: runCatching { ZipWorkspaceManager.readFileUtf8(File(project.rootPath), target) }.getOrNull()
            } ?: return@launch

            val fixRes = withContext(Dispatchers.Default) {
                PatchEngine.autoFixFindBlock(content, cand.startLine, cand.endLine)
            }
            val fileLines = PatchEngine.normalize(content).split('\n')
            val addedTop = max(0, cand.startLine - fixRes.healedStartLine)
            val addedBot = max(0, fixRes.healedEndLine - cand.endLine)
            val topPrefix = if (addedTop > 0) {
                fileLines.subList(fixRes.healedStartLine - 1, cand.startLine - 1).joinToString("\n") + "\n"
            } else ""
            val botSuffix = if (addedBot > 0) {
                "\n" + fileLines.subList(cand.endLine, fixRes.healedEndLine).joinToString("\n")
            } else ""
            val alignedReplace = PatchEngine.applyProportionalIndent(
                matchedFileBlock = fixRes.fixedFindBlock,
                originalFindBlock = chunk.findCode,
                replaceBlock = topPrefix + chunk.replaceCode + botSuffix
            )
            updateChunkCodeImmediate(chunkId, fixRes.fixedFindBlock, alignedReplace)
            showMessage("Auto-fixed chunk #${chunk.index} (L:${fixRes.healedStartLine}-${fixRes.healedEndLine})")
        }
    }

    fun autoFixAllChunks() {
        val state = _uiState.value
        val fuzzyIds = state.chunks.mapNotNull { c ->
            val e = state.evaluations[c.id]
            if (e?.status == ChunkMatchStatus.FUZZY && e.bestFuzzy != null) c.id else null
        }
        if (fuzzyIds.isEmpty()) {
            showMessage("No fuzzy chunks need auto-fix")
            return
        }
        viewModelScope.launch { fuzzyIds.forEach { autoFixChunk(it) } }
    }

    fun applySingleChunk(chunkId: String) {
        val state = _uiState.value
        val project = state.activeProject ?: return
        val chunk = state.chunks.firstOrNull { it.id == chunkId } ?: return
        if (chunk.malformedWarning != null) {
            showMessage("Cannot apply malformed chunk #${chunk.index}: ${chunk.malformedWarning}")
            return
        }
        val target = chunk.targetFilePath ?: return
        val eval = state.evaluations[chunkId] ?: return

        if (chunk.isNewFile) {
            val safePath = AiResponseParser.validateAndNormalizeNewFilePath(target)
            if (safePath == null) {
                showMessage("Unsafe new file path rejected: '$target'")
                return
            }
            viewModelScope.launch {
                saveAllDirtyTabsInternal()
                val root = File(project.rootPath)
                val normalizedNew = PatchEngine.normalize(chunk.replaceCode)
                val existedBefore = withContext(Dispatchers.IO) {
                    val exists = runCatching { ZipWorkspaceManager.readFileUtf8(root, safePath) }.isSuccess
                    undoManager.applyBatch(
                        label = "Create New File (${safePath.substringAfterLast('/')})",
                        mutations = mapOf(safePath to normalizedNew),
                        readFileOrNull = { p -> runCatching { ZipWorkspaceManager.readFileUtf8(root, p) }.getOrNull() },
                        writeFileAtomic = { p, c -> ZipWorkspaceManager.writeFileAtomic(root, p, c) }
                    )
                    exists
                }
                if (!existedBefore) refreshFileTree()
                reloadOpenTabs(setOf(safePath))
                if (_uiState.value.openTabs.none { it.relativePath == safePath }) openFile(safePath)
                _uiState.update {
                    it.copy(
                        canUndo = undoManager.canUndo,
                        canRedo = undoManager.canRedo,
                        undoCount = undoManager.undoCount,
                        redoCount = undoManager.redoCount
                    )
                }
                refreshReleaseInfo()
                evaluateAllChunks()
                scheduleSafIncrementalMirrorPaths(listOf(safePath))
                showMessage("Created ${safePath.substringAfterLast('/')} (${normalizedNew.length} chars)")
            }
            return
        }

        if (chunk.hashlineOps.isNotEmpty()) {
            viewModelScope.launch {
                saveAllDirtyTabsInternal()
                val root = File(project.rootPath)
                val hashResult = withContext(Dispatchers.IO) {
                    val content = ZipWorkspaceManager.readFileUtf8(root, target)
                    val res = HashlineEngine.applyOps(content, chunk.hashlineOps)
                    if (res.success && res.updatedContent != null) {
                        undoManager.applyBatch(
                            label = "Hashline #${chunk.index} (${target.substringAfterLast('/')})",
                            mutations = mapOf(target to res.updatedContent),
                            readFileOrNull = { p -> runCatching { ZipWorkspaceManager.readFileUtf8(root, p) }.getOrNull() },
                            writeFileAtomic = { p, c -> ZipWorkspaceManager.writeFileAtomic(root, p, c) }
                        )
                    }
                    res
                }
                if (!hashResult.success) {
                    showMessage(hashResult.errorMessage ?: "Stale Hashline reference")
                    return@launch
                }
                reloadOpenTabs(setOf(target))
                if (_uiState.value.openTabs.none { it.relativePath == target }) openFile(target)
                _uiState.update {
                    it.copy(
                        canUndo = undoManager.canUndo,
                        canRedo = undoManager.canRedo,
                        undoCount = undoManager.undoCount,
                        redoCount = undoManager.redoCount
                    )
                }
                refreshReleaseInfo()
                evaluateAllChunks()
                scheduleSafIncrementalMirrorPaths(listOf(target))
                showMessage("Applied Hashline #${chunk.index} to ${target.substringAfterLast('/')}")
            }
            return
        }

        if (eval.status == ChunkMatchStatus.AMBIGUOUS_MATCH && !chunk.userConfirmedOccurrence) {
            showMessage("Chunk #${chunk.index} matched ${eval.occurrences.size}x — tap Confirm Match or step ◀/▶ first")
            return
        }
        val occ = eval.occurrences.getOrNull(chunk.activeOccurrenceIndex) ?: eval.occurrences.firstOrNull()
        if (occ == null) {
            showMessage("Chunk #${chunk.index} has no exact/flexible match yet")
            return
        }

        viewModelScope.launch {
            saveAllDirtyTabsInternal()
            val root = File(project.rootPath)
            val updated = withContext(Dispatchers.IO) {
                val content = ZipWorkspaceManager.readFileUtf8(root, target)
                val patched = PatchEngine.applyReplacement(content, occ, chunk.findCode, chunk.replaceCode)
                undoManager.applyBatch(
                    label = "Patch #${chunk.index} (${target.substringAfterLast('/')})",
                    mutations = mapOf(target to patched),
                    readFileOrNull = { p -> runCatching { ZipWorkspaceManager.readFileUtf8(root, p) }.getOrNull() },
                    writeFileAtomic = { p, c -> ZipWorkspaceManager.writeFileAtomic(root, p, c) }
                )
                patched
            }
            reloadOpenTabs(setOf(target))
            if (_uiState.value.openTabs.none { it.relativePath == target }) openFile(target)
            _uiState.update {
                it.copy(
                    canUndo = undoManager.canUndo,
                    canRedo = undoManager.canRedo,
                    undoCount = undoManager.undoCount,
                    redoCount = undoManager.redoCount
                )
            }
            refreshReleaseInfo()
            evaluateAllChunks()
            scheduleSafIncrementalMirrorPaths(listOf(target))
            showMessage("Applied Chunk #${chunk.index} to ${target.substringAfterLast('/')} (${updated.length} chars)")
        }
    }

    fun applyReplaceAllForChunk(chunkId: String) {
        val state = _uiState.value
        val project = state.activeProject ?: return
        val chunk = state.chunks.firstOrNull { it.id == chunkId } ?: return
        val target = chunk.targetFilePath ?: return
        val eval = state.evaluations[chunkId] ?: return
        if (eval.occurrences.isEmpty()) {
            showMessage("Chunk #${chunk.index} has no matches to replace")
            return
        }

        viewModelScope.launch {
            saveAllDirtyTabsInternal()
            val root = File(project.rootPath)
            val replacedCount = withContext(Dispatchers.IO) {
                var working = ZipWorkspaceManager.readFileUtf8(root, target)
                val occs = PatchEngine.findOccurrences(working, chunk.findCode, state.flexibleIndentEnabled)
                if (occs.isEmpty()) return@withContext 0
                // Apply bottom-to-top so character offsets stay valid across all occurrences
                for (occ in occs.sortedByDescending { it.startOffset }) {
                    working = PatchEngine.applyReplacement(working, occ, chunk.findCode, chunk.replaceCode)
                }
                undoManager.applyBatch(
                    label = "Replace All (${occs.size}x) in ${target.substringAfterLast('/')}",
                    mutations = mapOf(target to working),
                    readFileOrNull = { p -> runCatching { ZipWorkspaceManager.readFileUtf8(root, p) }.getOrNull() },
                    writeFileAtomic = { p, c -> ZipWorkspaceManager.writeFileAtomic(root, p, c) }
                )
                occs.size
            }
            if (replacedCount > 0) {
                reloadOpenTabs(setOf(target))
                if (_uiState.value.openTabs.none { it.relativePath == target }) openFile(target)
                _uiState.update {
                    it.copy(
                        canUndo = undoManager.canUndo,
                        canRedo = undoManager.canRedo,
                        undoCount = undoManager.undoCount,
                        redoCount = undoManager.redoCount
                    )
                }
                refreshReleaseInfo()
                evaluateAllChunks()
                scheduleSafIncrementalMirrorPaths(listOf(target))
                showMessage("Replaced all $replacedCount occurrence(s) in ${target.substringAfterLast('/')}")
            }
        }
    }

    fun applyAllChunksAtomically() {
        val state = _uiState.value
        val project = state.activeProject ?: return
        if (state.overlapWarnings.isNotEmpty()) {
            showMessage("Resolve overlapping chunks before Apply All (${state.overlapWarnings.size} conflict)")
            return
        }

        viewModelScope.launch {
            saveAllDirtyTabsInternal()
            val root = File(project.rootPath)
            val plan = withContext(Dispatchers.IO) {
                val computed = SmartPatchPlanner.planAtomicApply(
                    chunks = state.chunks,
                    readFileOrNull = { relPath ->
                        runCatching { ZipWorkspaceManager.readFileUtf8(root, relPath) }.getOrNull()
                    },
                    flexibleIndentEnabled = state.flexibleIndentEnabled,
                    strictAllOrNothing = state.strictAllOrNothingEnabled
                )
                if (!computed.abortedByStrictGate && computed.mutations.isNotEmpty()) {
                    undoManager.applyBatch(
                        label = "Apply ${computed.appliedCount} AI Patch Chunk(s)",
                        mutations = computed.mutations,
                        readFileOrNull = { p -> runCatching { ZipWorkspaceManager.readFileUtf8(root, p) }.getOrNull() },
                        writeFileAtomic = { p, c -> ZipWorkspaceManager.writeFileAtomic(root, p, c) }
                    )
                }
                computed
            }

            if (plan.abortedByStrictGate) {
                showMessage(plan.failureMessage ?: "Strict Dry-Run aborted (0 files modified)")
            } else if (plan.appliedCount == 0) {
                showMessage(plan.failureMessage ?: "No ready chunks to apply")
            } else {
                if (plan.createdFiles.isNotEmpty()) refreshFileTree()
                reloadOpenTabs(plan.mutations.keys)
                refreshReleaseInfo()
                evaluateAllChunks()
                _uiState.update {
                    it.copy(
                        canUndo = undoManager.canUndo,
                        canRedo = undoManager.canRedo,
                        undoCount = undoManager.undoCount,
                        redoCount = undoManager.redoCount
                    )
                }
                val newNote = if (plan.createdFiles.isNotEmpty()) {
                    " (+${plan.createdFiles.size} new)"
                } else ""
                scheduleSafIncrementalMirrorPaths(plan.mutations.keys)
                showMessage("Atomically applied ${plan.appliedCount} chunk(s) across ${plan.mutations.size} file(s)$newNote")
            }
        }
    }

    // === Stage 3: Play Store Release Helper ===

    fun refreshReleaseInfo() {
        val state = _uiState.value
        val project = state.activeProject ?: return
        viewModelScope.launch {
            val root = File(project.rootPath)
            val gradlePath = GradleReleaseHelper.findAppGradlePath(state.allRelativeFilePaths)
            if (gradlePath == null) {
                _uiState.update { it.copy(releaseInfo = null, releaseGuardrails = emptyList()) }
                return@launch
            }
            val content = withContext(Dispatchers.IO) {
                state.openTabs.firstOrNull { it.relativePath == gradlePath }?.content
                    ?: runCatching { ZipWorkspaceManager.readFileUtf8(root, gradlePath) }.getOrNull()
            } ?: return@launch

            val info = GradleReleaseHelper.parse(gradlePath, content)
            val checks = GradleReleaseHelper.evaluateGuardrails(
                info = info,
                initialApplicationId = project.initialApplicationId,
                hasLocalKeystoreConfigured = state.keystoreMetadata != null
            )
            _uiState.update { it.copy(releaseInfo = info, releaseGuardrails = checks) }
        }
    }

    fun previewVersionBump(newVersionCode: Int, newVersionName: String) {
        val state = _uiState.value
        val project = state.activeProject ?: return
        val info = state.releaseInfo ?: return
        viewModelScope.launch {
            val root = File(project.rootPath)
            val content = withContext(Dispatchers.IO) {
                state.openTabs.firstOrNull { it.relativePath == info.gradleFilePath }?.content
                    ?: runCatching { ZipWorkspaceManager.readFileUtf8(root, info.gradleFilePath) }.getOrNull()
            } ?: return@launch
            val preview = GradleReleaseHelper.buildVersionBumpPreview(
                gradleFilePath = info.gradleFilePath,
                content = content,
                newVersionCode = newVersionCode,
                newVersionName = newVersionName.trim()
            )
            if (preview == null) {
                showMessage("Could not locate versionCode/versionName in ${info.gradleFilePath}")
            } else {
                _uiState.update { it.copy(versionBumpPreview = preview) }
            }
        }
    }

    fun confirmVersionBump() {
        val state = _uiState.value
        val project = state.activeProject ?: return
        val preview = state.versionBumpPreview ?: return
        viewModelScope.launch {
            val root = File(project.rootPath)
            withContext(Dispatchers.IO) {
                undoManager.applyBatch(
                    label = "Bump version to ${preview.newVersionName} (${preview.newVersionCode})",
                    mutations = mapOf(preview.gradleFilePath to preview.updatedContent),
                    readFileOrNull = { p -> runCatching { ZipWorkspaceManager.readFileUtf8(root, p) }.getOrNull() },
                    writeFileAtomic = { p, c -> ZipWorkspaceManager.writeFileAtomic(root, p, c) }
                )
            }
            reloadOpenTabs(setOf(preview.gradleFilePath))
            _uiState.update {
                it.copy(
                    versionBumpPreview = null,
                    canUndo = undoManager.canUndo,
                    canRedo = undoManager.canRedo,
                    undoCount = undoManager.undoCount,
                    redoCount = undoManager.redoCount
                )
            }
            refreshReleaseInfo()
            showMessage("Bumped versionCode -> ${preview.newVersionCode}, versionName -> ${preview.newVersionName}")
        }
    }

    fun cancelVersionBumpPreview() {
        _uiState.update { it.copy(versionBumpPreview = null) }
    }

    fun importLocalKeystore(uri: Uri, displayName: String, alias: String) {
        viewModelScope.launch {
            val res = runCatching { prefsStore.importKeystore(uri, displayName, alias) }
            res.onSuccess { meta ->
                showMessage("Stored keystore '${meta.fileName}' securely in app-private storage")
            }.onFailure { err ->
                showMessage("Keystore import failed: ${err.message ?: "Unknown error"}")
            }
        }
    }

    fun updateKeystoreAlias(alias: String) {
        viewModelScope.launch {
            prefsStore.updateKeystoreAlias(alias)
            showMessage("Updated keystore alias")
        }
    }

    fun removeLocalKeystore() {
        viewModelScope.launch {
            prefsStore.clearKeystore()
            showMessage("Removed local keystore metadata")
        }
    }

    // === Stage 4: ARM64 Toolchain Manager, Local Offline Build & GitHub Actions Fallback ===

    fun refreshToolchains() {
        viewModelScope.launch {
            val list = withContext(Dispatchers.IO) {
                toolchainManager.inspectAll(toolchainProgressMap.toMap())
            }
            _uiState.update { it.copy(toolchainStatuses = list) }
        }
    }

    fun downloadToolchainOnline(slot: ToolchainSlot, url: String = slot.defaultDownloadUrl, expectedSha256: String? = null) {
        viewModelScope.launch {
            toolchainProgressMap[slot] = 1
            refreshToolchains()
            val result = runCatching {
                toolchainManager.downloadAndInstallOnline(
                    slot = slot,
                    downloadUrl = url.ifBlank { slot.defaultDownloadUrl },
                    expectedSha256 = expectedSha256?.ifBlank { null }
                ) { pct, _ ->
                    toolchainProgressMap[slot] = pct
                    refreshToolchains()
                }
            }
            toolchainProgressMap.remove(slot)
            refreshToolchains()
            result.onSuccess {
                showMessage("Installed ${slot.title}")
            }.onFailure { err ->
                showMessage("Install failed (${slot.id}): ${err.message ?: "Network error"}")
            }
        }
    }

    fun importToolchainFromArchive(slot: ToolchainSlot, uri: Uri, displayName: String) {
        viewModelScope.launch {
            toolchainProgressMap[slot] = 50
            refreshToolchains()
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val stream = getApplication<Application>().contentResolver.openInputStream(uri)
                        ?: throw IllegalStateException("Could not open archive stream")
                    stream.use { s ->
                        toolchainManager.importArchiveStream(slot, displayName, s)
                    }
                }
            }
            toolchainProgressMap.remove(slot)
            refreshToolchains()
            result.onSuccess { count ->
                showMessage("Imported $count item(s) into ${slot.id}")
            }.onFailure { err ->
                showMessage("Import failed: ${err.message ?: "Unsupported archive"}")
            }
        }
    }

    fun verifyToolchain(slot: ToolchainSlot) {
        viewModelScope.launch {
            val report = withContext(Dispatchers.IO) { toolchainManager.verifySlot(slot) }
            refreshToolchains()
            showMessage(report.summary)
        }
    }

    fun deleteToolchain(slot: ToolchainSlot) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { toolchainManager.deleteSlot(slot) }
            refreshToolchains()
            showMessage("Deleted toolchain ${slot.id}")
        }
    }

    fun setSelectedBuildType(buildType: BuildType) {
        _uiState.update { it.copy(selectedBuildType = buildType) }
    }

    fun setLocalOfflineMode(enabled: Boolean) {
        _uiState.update { it.copy(localBuildOfflineMode = enabled) }
    }

    fun startLocalOfflineBuild(storePassword: String?, keyPassword: String?) {
        val state = _uiState.value
        val project = state.activeProject ?: run {
            showMessage("No active project to build")
            return
        }
        viewModelScope.launch {
            saveAllDirtyTabsInternal()
            val creds = LocalSigningCredentials(
                keystorePath = state.keystoreMetadata?.internalPath,
                keyAlias = state.keystoreMetadata?.keyAlias,
                storePassword = storePassword?.takeIf { it.isNotBlank() },
                keyPassword = keyPassword?.takeIf { it.isNotBlank() }
            )
            BuildForegroundService.startLocalBuild(
                context = getApplication(),
                projectDir = File(project.rootPath),
                buildType = state.selectedBuildType,
                offlineMode = state.localBuildOfflineMode,
                signingCredentials = creds
            )
            openSheet(ActiveModalSheet.BUILD_CONSOLE)
        }
    }

    // === Stage 17: Ultra-Lightweight Direct Gradle-less Offline APK & Play Store .aab Builder ===

    fun refreshDirectBuildEligibility() {
        val project = _uiState.value.activeProject ?: run {
            _uiState.update { it.copy(directBuildEligibility = null) }
            return
        }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                DirectBuildEligibilityAnalyzer.analyze(File(project.rootPath))
            }
            _uiState.update { it.copy(directBuildEligibility = result) }
        }
    }

    fun startDirectLightweightBuild(
        target: DirectBuildTarget,
        storePassword: String? = null,
        keyPassword: String? = null
    ) {
        val state = _uiState.value
        val project = state.activeProject ?: run {
            showMessage("No active project to build")
            return
        }
        directBuildJob?.cancel()
        val mappedBuildType = when (target) {
            DirectBuildTarget.DIRECT_DEBUG_APK -> BuildType.DEBUG_APK
            DirectBuildTarget.DIRECT_RELEASE_APK -> BuildType.RELEASE_APK
            DirectBuildTarget.DIRECT_PLAY_AAB -> BuildType.RELEASE_AAB
        }
        _uiState.update { it.copy(selectedBuildType = mappedBuildType) }

        BuildSessionBus.startSession(
            pluginName = "Direct Offline Builder (${target.labelEn})",
            initialStage = "Preparing Direct Gradle-less pipeline..."
        ) {
            directBuildJob?.cancel()
            directBuildPipeline.cancelActiveProcess()
            BuildSessionBus.appendLog("WARNING: Direct lightweight offline build cancelled by user.")
            BuildSessionBus.finishSession(
                BuildPluginResult(success = false, summaryMessage = "Direct build cancelled")
            )
        }
        openSheet(ActiveModalSheet.BUILD_CONSOLE)

        directBuildJob = viewModelScope.launch {
            saveAllDirtyTabsInternal()
            val projectDir = File(project.rootPath)
            val eligibility = withContext(Dispatchers.IO) {
                DirectBuildEligibilityAnalyzer.analyze(projectDir)
            }
            _uiState.update { it.copy(directBuildEligibility = eligibility) }

            val javaHome = toolchainManager.resolveJavaHome()
            val javaBin = javaHome?.let { File(it, "bin/java").absolutePath } ?: ""
            val javacBin = toolchainManager.resolveJavacPath().orEmpty()
            val jarsignerBin = toolchainManager.resolveJarsignerPath().orEmpty()
            val aapt2Bin = toolchainManager.resolveAapt2Path().orEmpty()
            val d8Bin = toolchainManager.resolveD8Path().orEmpty()
            val r8Jar = toolchainManager.resolveR8JarPath()
            val zipalignBin = toolchainManager.resolveZipalignPath().orEmpty()
            val apksignerBin = toolchainManager.resolveApksignerPath().orEmpty()
            val androidJar = toolchainManager.resolveAndroidJarPath(eligibility.detectedTargetSdk).orEmpty()
            val bundletoolJar = toolchainManager.resolveBundletoolJarPath()
            val kotlincBin = toolchainManager.resolveKotlincPath()

            val moduleRoot = DirectBuildEligibilityAnalyzer.resolveAndroidModuleRoot(projectDir)
            val localJars = File(moduleRoot, "libs")
                .takeIf { it.exists() && it.isDirectory }
                ?.listFiles()
                ?.filter { it.isFile && it.extension.equals("jar", ignoreCase = true) }
                ?.sortedBy { it.name }
                ?.map { it.absolutePath }
                ?: emptyList()

            val keystoreMeta = _uiState.value.keystoreMetadata
            val request = DirectBuildRequest(
                projectDir = projectDir,
                target = target,
                toolchain = DirectBuildToolchainPaths(
                    javaBin = javaBin,
                    javacBin = javacBin,
                    jarsignerBin = jarsignerBin,
                    kotlincBin = kotlincBin,
                    aapt2Bin = aapt2Bin,
                    d8Bin = d8Bin,
                    r8Jar = r8Jar,
                    zipalignBin = zipalignBin,
                    apksignerBin = apksignerBin,
                    androidJar = androidJar,
                    bundletoolJar = bundletoolJar
                ),
                minSdk = _uiState.value.releaseInfo?.minSdk ?: eligibility.detectedMinSdk,
                targetSdk = _uiState.value.releaseInfo?.targetSdk ?: eligibility.detectedTargetSdk,
                keystorePath = keystoreMeta?.internalPath,
                keyAlias = keystoreMeta?.keyAlias,
                storePassword = storePassword?.takeIf { it.isNotBlank() },
                keyPassword = keyPassword?.takeIf { it.isNotBlank() },
                hasKotlinSources = eligibility.hasKotlinSources,
                hasJavaSources = eligibility.hasJavaSources,
                localJarPaths = localJars
            )

            val secrets = listOfNotNull(
                storePassword?.takeIf { it.isNotBlank() },
                keyPassword?.takeIf { it.isNotBlank() }
            )
            val result = directBuildPipeline.execute(
                request = request,
                onStepProgress = { current, total, label ->
                    BuildSessionBus.updateStepProgress(current, total, label)
                },
                onLog = { line ->
                    BuildSessionBus.appendLog(line, project.rootPath, secrets)
                }
            )
            BuildSessionBus.finishSession(result)
        }
    }

    fun saveGitHubConfig(repo: String, branch: String, workflowFile: String, pat: String?) {
        viewModelScope.launch {
            githubTokenStore.saveConfig(repo, branch, workflowFile, pat)
            showMessage("Saved GitHub Actions configuration (PAT encrypted)")
        }
    }

    fun clearGitHubToken() {
        viewModelScope.launch {
            githubTokenStore.clearToken()
            showMessage("Cleared stored GitHub PAT")
        }
    }

    fun startGitHubCloudBuild() {
        val state = _uiState.value
        val project = state.activeProject ?: return
        cloudBuildJob?.cancel()

        val plugin = GitHubActionsBuildPlugin(
            configProvider = { _uiState.value.githubConfig },
            tokenProvider = { githubTokenStore.readDecryptedToken() },
            artifactsOutputDir = artifactsRoot
        )
        BuildSessionBus.startSession(
            pluginName = plugin.name,
            initialStage = "Dispatching GitHub Actions workflow…"
        ) {
            cloudBuildJob?.cancel()
            BuildSessionBus.appendLog("WARNING: GitHub cloud build cancelled by user.")
            BuildSessionBus.finishSession(
                BuildPluginResult(success = false, summaryMessage = "Cloud build cancelled")
            )
        }
        openSheet(ActiveModalSheet.BUILD_CONSOLE)

        cloudBuildJob = viewModelScope.launch {
            val result = plugin.executeBuild(
                projectDir = File(project.rootPath),
                buildType = state.selectedBuildType,
                onLog = { line ->
                    BuildSessionBus.appendLog(line, project.rootPath)
                    if (line.startsWith("> Task ")) {
                        BuildSessionBus.updateStage(line.removePrefix("> Task ").trim())
                    }
                }
            )
            BuildSessionBus.finishSession(result)
        }
    }

    fun cancelActiveBuild() {
        val console = BuildSessionBus.state.value
        val activeRepo = console.activeGitHubRepo
        val activeRunId = console.activeGitHubRunId
        BuildSessionBus.requestCancel()

        if (!activeRepo.isNullOrBlank() && activeRunId != null && activeRepo.contains("/")) {
            viewModelScope.launch {
                val token = githubTokenStore.readDecryptedToken()
                if (!token.isNullOrBlank()) {
                    val (owner, repo) = activeRepo.split("/", limit = 2)
                    val cancelRes = withContext(Dispatchers.IO) {
                        GitHubCiManager.cancelWorkflowRun(owner, repo, activeRunId, token)
                    }
                    BuildSessionBus.appendLog("> Task :github:cancelRun — ${cancelRes.message}")
                    showMessage(cancelRes.message)
                }
            }
        }
    }

    fun clearBuildLogs() {
        BuildSessionBus.clearLogs()
    }

    fun exportBuildArtifactToUri(artifactPath: String, destUri: Uri) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val src = File(artifactPath)
                    require(src.exists() && src.isFile) { "Build artifact no longer exists" }
                    val out = getApplication<Application>().contentResolver.openOutputStream(destUri, "wt")
                        ?: throw IllegalStateException("Could not open export destination")
                    out.use { dst ->
                        FileInputStream(src).use { input -> input.copyTo(dst) }
                    }
                    src.name
                }
            }
            res.onSuccess { name -> showMessage("Exported $name successfully") }
                .onFailure { err -> showMessage("Artifact export failed: ${err.message ?: "Error"}") }
        }
    }

    // === Stage 5: Hybrid Online + Offline Pro Studio Actions ===

    private fun recordBuildResultIntoHistory(pluginName: String, result: BuildPluginResult) {
        val state = _uiState.value
        val project = state.activeProject ?: return
        val mode = when {
            pluginName.contains("GitHub", ignoreCase = true) -> "GitHub"
            pluginName.contains("Direct", ignoreCase = true) -> "Direct Offline"
            else -> "Local Offline"
        }
        val bt = state.selectedBuildType
        val entry = BuildHistoryEntry(
            id = System.currentTimeMillis(),
            workspaceId = project.id,
            timestampMs = System.currentTimeMillis(),
            mode = mode,
            variant = if (bt == BuildType.DEBUG_APK) "debug" else "release",
            format = if (bt == BuildType.RELEASE_AAB) "aab" else "apk",
            success = result.success,
            summary = result.summaryMessage,
            artifactPath = result.outputArtifactPath,
            artifactSizeBytes = result.outputArtifactSizeBytes,
            elf16KbAligned = result.elf16KbAligned
        )
        viewModelScope.launch {
            val (updated, vaultList) = withContext(Dispatchers.IO) {
                val hist = buildHistoryStore.recordBuild(entry)
                val outPath = result.outputArtifactPath
                if (result.success && !outPath.isNullOrBlank()) {
                    val outFile = File(outPath)
                    if (outFile.exists() && outFile.isFile) {
                        val vaultSource = when (mode) {
                            "GitHub" -> BuildArtifactSource.GITHUB_ACTION
                            "Direct Offline" -> BuildArtifactSource.LOCAL_DIRECT
                            else -> BuildArtifactSource.LOCAL_GRADLE
                        }
                        runCatching {
                            buildsVaultManager.registerArtifact(
                                sourceFile = outFile,
                                projectName = project.name,
                                source = vaultSource,
                                is16KbAligned = result.elf16KbAligned
                            )
                        }
                    }
                }
                hist to buildsVaultManager.listArtifacts()
            }
            _uiState.update { it.copy(buildHistory = updated, vaultArtifacts = vaultList) }
        }
    }

    fun importProjectFromGitHub(rawUrlOrSlug: String, branch: String?) {
        if (!_uiState.value.isOnline) {
            showMessage("Offline mode: connect to the internet to import from GitHub.")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, statusBannerMessage = "Downloading GitHub repository…") }
            val pat = withContext(Dispatchers.IO) { githubTokenStore.readDecryptedToken() }
            val result = runCatching {
                GitHubRepoImporter.importRepository(
                    rawRepoInput = rawUrlOrSlug,
                    branchOverride = branch,
                    token = pat,
                    workspacesRoot = workspacesRoot
                )
            }
            result.onSuccess { imported ->
                // Save default per-project GitHub binding so 1-Tap CI works right away
                withContext(Dispatchers.IO) {
                    val cfg = ProjectGitHubConfig(
                        repoFullName = imported.repoFullName,
                        branch = imported.branch ?: "main"
                    )
                    GitHubCiManager.saveProjectConfig(imported.workspaceDir, cfg)
                }
                val allProjects = scanWorkspaces()
                val target = allProjects.firstOrNull { it.rootPath == imported.workspaceDir.absolutePath }
                if (target != null) {
                    loadProject(target, openDefaultFile = true)
                    showMessage("Imported ${imported.extractedFileCount} files from ${imported.repoFullName}")
                } else {
                    _uiState.update { it.copy(isLoading = false) }
                }
            }.onFailure { err ->
                _uiState.update { it.copy(isLoading = false) }
                showMessage("GitHub import failed: ${err.message ?: "Network error"}")
            }
        }
    }

    fun updateProjectGitHubConfig(config: ProjectGitHubConfig) {
        val project = _uiState.value.activeProject ?: return
        _uiState.update { it.copy(projectGitHubConfig = config) }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                GitHubCiManager.saveProjectConfig(File(project.rootPath), config)
            }
        }
    }

    fun startAutoGitHubCiBuild() {
        val state = _uiState.value
        val project = state.activeProject ?: return
        if (!state.isOnline) {
            showMessage("Offline mode: switch to Local Offline ARM64 build or connect to the internet.")
            return
        }

        val effectiveRepo = state.projectGitHubConfig.repoFullName
            .ifBlank { state.githubConfig.repoFullName }
        val effectiveBranch = state.projectGitHubConfig.branch
            .ifBlank { state.githubConfig.branch }
            .ifBlank { "main" }

        if (!effectiveRepo.contains("/")) {
            showMessage("Set your GitHub repository (owner/repo) and PAT in Toolchains & PAT Setup first.")
            openSheet(ActiveModalSheet.PLUGIN_MANAGER)
            return
        }

        val projCfg = state.projectGitHubConfig.copy(
            repoFullName = effectiveRepo,
            branch = effectiveBranch
        )
        updateProjectGitHubConfig(projCfg)
        cloudBuildJob?.cancel()

        val plugin = GitHubActionsBuildPlugin(
            configProvider = {
                GitHubActionsConfig(
                    repoFullName = projCfg.repoFullName,
                    branch = projCfg.branch,
                    workflowFile = projCfg.workflowFileName,
                    hasTokenSaved = _uiState.value.githubConfig.hasTokenSaved
                )
            },
            tokenProvider = { githubTokenStore.readDecryptedToken() },
            artifactsOutputDir = artifactsRoot
        )

        BuildSessionBus.startSession(
            pluginName = "GitHub Auto-CI",
            initialStage = "Syncing workflow & files to GitHub…"
        ) {
            cloudBuildJob?.cancel()
            BuildSessionBus.appendLog("WARNING: GitHub Auto-CI cancelled by user.")
            BuildSessionBus.finishSession(
                BuildPluginResult(success = false, summaryMessage = "GitHub Auto-CI cancelled")
            )
        }
        openSheet(ActiveModalSheet.PRO_BUILD_DASHBOARD)

        cloudBuildJob = viewModelScope.launch {
            saveAllDirtyTabsInternal()
            val token = withContext(Dispatchers.IO) { githubTokenStore.readDecryptedToken() }
            if (token.isNullOrBlank()) {
                BuildSessionBus.appendLog("e: GitHub PAT is not configured. Save your encrypted PAT in Toolchains & PAT Setup.")
                BuildSessionBus.finishSession(
                    BuildPluginResult(success = false, summaryMessage = "Missing GitHub PAT")
                )
                return@launch
            }

            BuildSessionBus.updateStepProgress(1, 8, "Syncing workspace & workflow YAML")
            val synced = GitHubCiManager.syncWorkspaceAndWorkflowToGitHub(
                workspaceDir = File(project.rootPath),
                config = projCfg,
                token = token,
                onLog = { line -> BuildSessionBus.appendLog(line, project.rootPath, listOf(token)) }
            )
            if (!synced) {
                BuildSessionBus.finishSession(
                    BuildPluginResult(success = false, summaryMessage = "GitHub repository sync failed")
                )
                return@launch
            }

            BuildSessionBus.updateStepProgress(2, 8, "Dispatching patchforge-android-build.yml")
            val result = plugin.executeBuild(
                projectDir = File(project.rootPath),
                buildType = state.selectedBuildType,
                onLog = { line -> BuildSessionBus.appendLog(line, project.rootPath, listOf(token)) }
            )
            BuildSessionBus.finishSession(result)
        }
    }

    fun checkLatestOpenSourceToolchainReleases() {
        if (!_uiState.value.isOnline) {
            showMessage("Offline mode: connect to check latest GitHub ARM64 toolchain releases.")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingToolchainReleases = true) }
            val pat = withContext(Dispatchers.IO) { githubTokenStore.readDecryptedToken() }
            val releases = toolchainManager.fetchLatestOpenSourceReleases(pat)
            _uiState.update {
                it.copy(
                    isCheckingToolchainReleases = false,
                    resolvedToolchainReleases = releases
                )
            }
            if (releases.isEmpty()) {
                showMessage("Could not fetch latest releases (GitHub rate-limit or network error)")
            } else {
                showMessage("Resolved ${releases.size} latest ARM64 toolchain release(s) from GitHub")
            }
        }
    }

    fun createProjectFromWizard(spec: ProjectWizardSpec) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    ProjectWizardGenerator.generateProject(spec, workspacesRoot)
                }
            }
            result.onSuccess { generated ->
                dismissSheet()
                val allProjects = scanWorkspaces()
                val created = allProjects.firstOrNull { it.rootPath == generated.workspaceDir.absolutePath }
                if (created != null) {
                    loadProject(created, openDefaultFile = false)
                    openFile(generated.mainActivityRelativePath)
                    showMessage("Created '${spec.appName}' (${generated.createdFiles.size} files)")
                } else {
                    _uiState.update { it.copy(isLoading = false) }
                }
            }.onFailure { err ->
                _uiState.update { it.copy(isLoading = false) }
                showMessage("Wizard error: ${err.message ?: "Invalid configuration"}")
            }
        }
    }

    fun loadIconSourceBitmap(uri: Uri, displayName: String) {
        viewModelScope.launch {
            val bmp = decodeLocalImageOrSvgBitmap(uri, displayName)
            if (bmp != null) {
                _uiState.update {
                    it.copy(
                        selectedIconBitmap = bmp,
                        selectedIconFileName = displayName
                    )
                }
            } else {
                showMessage("Could not decode selected local image/SVG")
            }
        }
    }

    fun generateProjectAdaptiveIcons(config: AppIconTransformConfig) {
        val state = _uiState.value
        val project = state.activeProject ?: return
        val bmp = state.selectedIconBitmap ?: run {
            showMessage("Upload or pick a local image first")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isGeneratingIcons = true) }
            val root = File(project.rootPath)
            val res = runCatching {
                val report = AppIconGenerator.generateAdaptiveIcons(
                    sourceBitmap = bmp,
                    workspaceDir = root,
                    config = config
                )
                if (report.xmlTextMutations.isNotEmpty()) {
                    withContext(Dispatchers.IO) {
                        undoManager.applyBatch(
                            label = "Generate Adaptive Icons",
                            mutations = report.xmlTextMutations,
                            readFileOrNull = { p -> runCatching { ZipWorkspaceManager.readFileUtf8(root, p) }.getOrNull() },
                            writeFileAtomic = { p, c -> ZipWorkspaceManager.writeFileAtomic(root, p, c) }
                        )
                    }
                }
                report
            }
            _uiState.update {
                it.copy(
                    isGeneratingIcons = false,
                    canUndo = undoManager.canUndo,
                    canRedo = undoManager.canRedo,
                    undoCount = undoManager.undoCount,
                    redoCount = undoManager.redoCount
                )
            }
            res.onSuccess { report ->
                reloadOpenTabs(report.xmlTextMutations.keys)
                refreshFileTree()
                dismissSheet()
                showMessage("Generated ${report.generatedRelativePaths.size} icon assets (${report.densityCount} densities)")
            }.onFailure { err ->
                showMessage("Icon generation failed: ${err.message ?: "Error"}")
            }
        }
    }

    fun refreshMavenLatestVersions() {
        if (!_uiState.value.isOnline) {
            showMessage("Offline mode: using bundled Feature Store dependency versions.")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshingMavenVersions = true) }
            val versions = FeatureStoreCatalog.fetchLatestMavenVersions()
            _uiState.update {
                it.copy(
                    isRefreshingMavenVersions = false,
                    resolvedMavenVersions = versions
                )
            }
            if (versions.isEmpty()) {
                showMessage("Maven Central unavailable — keeping offline bundled versions")
            } else {
                showMessage("Updated ${versions.size} dependency version(s) from Maven Central")
            }
        }
    }

    fun injectStoreDependency(dep: FeatureDependency) {
        val state = _uiState.value
        val project = state.activeProject ?: return
        val gradlePath = GradleReleaseHelper.findAppGradlePath(state.allRelativeFilePaths)
        if (gradlePath == null) {
            showMessage("No app/build.gradle.kts found in workspace")
            return
        }
        viewModelScope.launch {
            saveAllDirtyTabsInternal()
            val root = File(project.rootPath)
            val resolvedVer = state.resolvedMavenVersions[dep.id]
            val changed = withContext(Dispatchers.IO) {
                val original = ZipWorkspaceManager.readFileUtf8(root, gradlePath)
                val updated = FeatureStoreCatalog.injectDependencyIntoGradle(original, dep, resolvedVer)
                if (updated == original) {
                    false
                } else {
                    undoManager.applyBatch(
                        label = "Inject ${dep.title}",
                        mutations = mapOf(gradlePath to updated),
                        readFileOrNull = { p -> runCatching { ZipWorkspaceManager.readFileUtf8(root, p) }.getOrNull() },
                        writeFileAtomic = { p, c -> ZipWorkspaceManager.writeFileAtomic(root, p, c) }
                    )
                    true
                }
            }
            if (!changed) {
                showMessage("${dep.title} is already present in $gradlePath")
            } else {
                reloadOpenTabs(setOf(gradlePath))
                _uiState.update {
                    it.copy(
                        canUndo = undoManager.canUndo,
                        canRedo = undoManager.canRedo,
                        undoCount = undoManager.undoCount,
                        redoCount = undoManager.redoCount
                    )
                }
                showMessage("Injected ${dep.title} into $gradlePath (1-tap Undo ready)")
            }
        }
    }

    fun injectStorePermission(permission: FeaturePermission) {
        val state = _uiState.value
        val project = state.activeProject ?: return
        val manifestPath = state.allRelativeFilePaths.firstOrNull {
            it.endsWith("app/src/main/AndroidManifest.xml", ignoreCase = true)
        } ?: state.allRelativeFilePaths.firstOrNull {
            it.endsWith("AndroidManifest.xml", ignoreCase = true)
        }
        if (manifestPath == null) {
            showMessage("No AndroidManifest.xml found in workspace")
            return
        }
        viewModelScope.launch {
            saveAllDirtyTabsInternal()
            val root = File(project.rootPath)
            val changed = withContext(Dispatchers.IO) {
                val original = ZipWorkspaceManager.readFileUtf8(root, manifestPath)
                val updated = FeatureStoreCatalog.injectPermissionIntoManifest(original, permission)
                if (updated == original) {
                    false
                } else {
                    undoManager.applyBatch(
                        label = "Add permission ${permission.title}",
                        mutations = mapOf(manifestPath to updated),
                        readFileOrNull = { p -> runCatching { ZipWorkspaceManager.readFileUtf8(root, p) }.getOrNull() },
                        writeFileAtomic = { p, c -> ZipWorkspaceManager.writeFileAtomic(root, p, c) }
                    )
                    true
                }
            }
            if (!changed) {
                showMessage("${permission.androidPermission} is already declared")
            } else {
                reloadOpenTabs(setOf(manifestPath))
                _uiState.update {
                    it.copy(
                        canUndo = undoManager.canUndo,
                        canRedo = undoManager.canRedo,
                        undoCount = undoManager.undoCount,
                        redoCount = undoManager.redoCount
                    )
                }
                showMessage("Added ${permission.title} to AndroidManifest.xml (1-tap Undo ready)")
            }
        }
    }

    fun insertStoreSnippet(snippet: FeatureCodeSnippet) {
        dismissSheet()
        insertSymbol("\n" + snippet.code + "\n")
        showMessage("Inserted snippet: ${snippet.title}")
    }

    fun openXmlLayoutPreview() {
        val state = _uiState.value
        val project = state.activeProject ?: return
        val activeTab = state.activeTab ?: return
        viewModelScope.launch {
            val parsed = withContext(Dispatchers.Default) {
                val resources = XmlLayoutPreviewParser.loadProjectResources(File(project.rootPath))
                XmlLayoutPreviewParser.parse(activeTab.content, resources)
            }
            _uiState.update {
                it.copy(
                    xmlPreviewResult = parsed,
                    activeSheet = ActiveModalSheet.XML_LAYOUT_PREVIEW
                )
            }
        }
    }

    // === Stage 6: 5-Tab Rail, Project Search, File Actions, Command Palette, APK Install & Logcat ===

    fun selectDrawerRailTab(tab: DrawerRailTab) {
        _uiState.update { it.copy(selectedDrawerRailTab = tab) }
    }

    fun recordAlert(title: String, detail: String, targetSheet: ActiveModalSheet? = null) {
        val stamp = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        alertIdCounter += 1L
        val item = IdeAlertItem(
            id = alertIdCounter,
            title = title,
            detail = detail,
            timestampLabel = stamp,
            targetSheet = targetSheet
        )
        _uiState.update { state ->
            state.copy(alerts = (listOf(item) + state.alerts).take(40))
        }
    }

    fun clearAlerts() {
        _uiState.update { it.copy(alerts = emptyList()) }
    }

    fun updateProjectSearchQuery(query: String) {
        _uiState.update { it.copy(projectSearchQuery = query) }
    }

    fun updateProjectReplaceQuery(replace: String) {
        _uiState.update { it.copy(projectReplaceQuery = replace) }
    }

    fun updateProjectSearchOptions(options: ProjectSearchOptions) {
        _uiState.update { it.copy(projectSearchOptions = options) }
    }

    fun runProjectSearch() {
        val state = _uiState.value
        val project = state.activeProject ?: return
        val query = state.projectSearchQuery
        if (query.isEmpty()) {
            _uiState.update { it.copy(projectSearchResult = ProjectSearchResult(), isProjectSearching = false) }
            return
        }
        val options = state.projectSearchOptions
        val overrides = state.openTabs.associate { it.relativePath to it.content }
        projectSearchJob?.cancel()
        projectSearchJob = viewModelScope.launch {
            _uiState.update { it.copy(isProjectSearching = true) }
            val result = withContext(Dispatchers.Default) {
                ProjectSearchEngine.searchWorkspace(
                    workspaceRoot = File(project.rootPath),
                    query = query,
                    options = options,
                    openTabContentOverrides = overrides
                )
            }
            _uiState.update {
                it.copy(
                    projectSearchResult = result,
                    isProjectSearching = false
                )
            }
        }
    }

    fun replaceAllAcrossProject() {
        val state = _uiState.value
        val project = state.activeProject ?: return
        val query = state.projectSearchQuery
        if (query.isEmpty()) return
        val replacement = state.projectReplaceQuery
        val options = state.projectSearchOptions
        val overrides = state.openTabs.associate { it.relativePath to it.content }

        viewModelScope.launch {
            _uiState.update { it.copy(isProjectSearching = true) }
            saveAllDirtyTabsInternal()
            val root = File(project.rootPath)
            val mutations = withContext(Dispatchers.Default) {
                ProjectSearchEngine.buildReplaceAllMutations(
                    workspaceRoot = root,
                    query = query,
                    replacement = replacement,
                    options = options,
                    openTabContentOverrides = overrides
                )
            }
            if (mutations.isEmpty()) {
                _uiState.update { it.copy(isProjectSearching = false) }
                showMessage("No matching occurrences to replace.")
                return@launch
            }
            withContext(Dispatchers.IO) {
                undoManager.applyBatch(
                    label = "Replace All '$query' -> '$replacement' (${mutations.size} files)",
                    mutations = mutations,
                    readFileOrNull = { p -> runCatching { ZipWorkspaceManager.readFileUtf8(root, p) }.getOrNull() },
                    writeFileAtomic = { p, c -> ZipWorkspaceManager.writeFileAtomic(root, p, c) }
                )
            }
            reloadOpenTabs(mutations.keys)
            refreshReleaseInfo()
            _uiState.update {
                it.copy(
                    canUndo = undoManager.canUndo,
                    canRedo = undoManager.canRedo,
                    undoCount = undoManager.undoCount,
                    redoCount = undoManager.redoCount,
                    isProjectSearching = false
                )
            }
            val msg = "Replaced across ${mutations.size} file(s) — 1-tap Atomic Undo ready"
            showMessage(msg)
            recordAlert("Project Replace All", msg)
            runProjectSearch()
        }
    }

    fun toggleActiveTabReadOnly() {
        val activePath = _uiState.value.activeTabPath ?: return
        _uiState.update { state ->
            state.copy(openTabs = TabManagerLogic.toggleReadOnly(state.openTabs, activePath))
        }
        scheduleSessionPersist(immediate = false)
        val nowReadOnly = _uiState.value.activeTab?.isReadOnly == true
        showMessage(if (nowReadOnly) "Read-Only mode enabled" else "Editing unlocked")
    }

    fun toggleActiveTabPin() {
        val activePath = _uiState.value.activeTabPath ?: return
        _uiState.update { state ->
            state.copy(openTabs = TabManagerLogic.togglePin(state.openTabs, activePath))
        }
        scheduleSessionPersist(immediate = false)
        val nowPinned = _uiState.value.activeTab?.isPinned == true
        showMessage(if (nowPinned) "Tab pinned (protected from bulk close)" else "Tab unpinned")
    }

    fun closeOtherTabs() {
        val activePath = _uiState.value.activeTabPath ?: return
        _uiState.update { state ->
            val remaining = TabManagerLogic.closeOthers(state.openTabs, activePath)
            state.copy(openTabs = remaining)
        }
        scheduleSessionPersist(immediate = true)
        showMessage("Closed other unpinned tabs")
    }

    fun closeLeftTabs() {
        val activePath = _uiState.value.activeTabPath ?: return
        _uiState.update { state ->
            val remaining = TabManagerLogic.closeLeft(state.openTabs, activePath)
            state.copy(openTabs = remaining)
        }
        scheduleSessionPersist(immediate = true)
        showMessage("Closed unpinned tabs to the left")
    }

    fun closeRightTabs() {
        val activePath = _uiState.value.activeTabPath ?: return
        _uiState.update { state ->
            val remaining = TabManagerLogic.closeRight(state.openTabs, activePath)
            state.copy(openTabs = remaining)
        }
        scheduleSessionPersist(immediate = true)
        showMessage("Closed unpinned tabs to the right")
    }

    fun overrideActiveTabLanguage(language: CodeLanguage) {
        val activePath = _uiState.value.activeTabPath ?: return
        _uiState.update { state ->
            state.copy(
                openTabs = state.openTabs.map { tab ->
                    if (tab.relativePath == activePath) {
                        tab.copy(
                            language = language,
                            manualGrammarModeId = null,
                            isLanguageOverridden = true
                        )
                    } else tab
                }
            )
        }
        scheduleSessionPersist(immediate = false)
        showMessage("Language mode switched to ${language.displayName}")
    }

    fun selectExternalGrammarMode(spec: ExternalGrammarSpec) {
        val activePath = _uiState.value.activeTabPath ?: return
        _uiState.update { state ->
            state.copy(
                openTabs = state.openTabs.map { tab ->
                    if (tab.relativePath == activePath) {
                        tab.copy(
                            manualGrammarModeId = spec.id,
                            isLanguageOverridden = true
                        )
                    } else tab
                }
            )
        }
        scheduleSessionPersist(immediate = false)
        showMessage("Language mode switched to ${spec.displayName} (Plugin)")
    }

    fun resetActiveTabLanguageToAuto() {
        val activePath = _uiState.value.activeTabPath ?: return
        _uiState.update { state ->
            state.copy(
                openTabs = state.openTabs.map { tab ->
                    if (tab.relativePath == activePath) {
                        tab.copy(
                            language = CodeLanguage.fromFileName(tab.fileName),
                            manualGrammarModeId = null,
                            isLanguageOverridden = false
                        )
                    } else tab
                }
            )
        }
        scheduleSessionPersist(immediate = false)
        showMessage("Language mode reset to Auto-Detect")
    }

    fun convertActiveFileNewLineMode(targetMode: NewLineMode) {
        val tab = _uiState.value.activeTab ?: return
        if (tab.isReadOnly) {
            showMessage("Disable Read-Only mode before converting line endings.")
            return
        }
        val converted = SmartColorFormatter.convertNewLineMode(tab.content, targetMode)
        if (converted == tab.content) {
            showMessage("File already uses ${targetMode.label}")
            return
        }
        applyActiveTabTransform(tab, converted, "Converted line endings to ${targetMode.label}")
    }

    fun formatActiveFileCode() {
        val tab = _uiState.value.activeTab ?: return
        if (tab.isReadOnly) {
            showMessage("Disable Read-Only mode before formatting.")
            return
        }
        val formatted = SmartColorFormatter.formatCodeIndentation(tab.content, tab.language)
        if (formatted == tab.content) {
            showMessage("${tab.fileName} is already cleanly formatted")
            return
        }
        applyActiveTabTransform(tab, formatted, "Formatted ${tab.fileName} (1-tap Undo ready)")
    }

    private fun applyActiveTabTransform(tab: OpenEditorTab, updatedContent: String, toastMessage: String) {
        val project = _uiState.value.activeProject ?: return
        viewModelScope.launch {
            val root = File(project.rootPath)
            withContext(Dispatchers.IO) {
                undoManager.applyBatch(
                    label = toastMessage,
                    mutations = mapOf(tab.relativePath to updatedContent),
                    readFileOrNull = { p -> runCatching { ZipWorkspaceManager.readFileUtf8(root, p) }.getOrNull() },
                    writeFileAtomic = { p, c -> ZipWorkspaceManager.writeFileAtomic(root, p, c) }
                )
            }
            val newLines = max(1, updatedContent.count { it == '\n' } + 1)
            _uiState.update { state ->
                state.copy(
                    openTabs = state.openTabs.map { t ->
                        if (t.relativePath == tab.relativePath) {
                            t.copy(
                                content = updatedContent,
                                savedContent = updatedContent,
                                versionToken = nextVersionToken()
                            )
                        } else t
                    },
                    totalLines = newLines,
                    canUndo = undoManager.canUndo,
                    canRedo = undoManager.canRedo,
                    undoCount = undoManager.undoCount,
                    redoCount = undoManager.redoCount
                )
            }
            showMessage(toastMessage)
        }
    }

    fun renameActiveTab(newFileName: String) {
        val activePath = _uiState.value.activeTabPath ?: return
        renameWorkspaceEntry(activePath, newFileName)
    }

    fun executePaletteCommand(commandId: IdeCommandId) {
        when (commandId) {
            IdeCommandId.BUILD_RELEASE_AAB -> {
                setSelectedBuildType(BuildType.RELEASE_AAB)
                openSheet(ActiveModalSheet.PRO_BUILD_DASHBOARD)
            }
            IdeCommandId.BUILD_DEBUG_APK -> {
                setSelectedBuildType(BuildType.DEBUG_APK)
                openSheet(ActiveModalSheet.PRO_BUILD_DASHBOARD)
            }
            IdeCommandId.OPEN_AI_PATCHER -> openSheet(ActiveModalSheet.AI_PATCHER)
            IdeCommandId.OPEN_XML_PREVIEW -> openXmlLayoutPreview()
            IdeCommandId.OPEN_RELEASE_HELPER -> openSheet(ActiveModalSheet.RELEASE_HELPER)
            IdeCommandId.OPEN_ICON_GENERATOR -> openSheet(ActiveModalSheet.APP_ICON_GENERATOR)
            IdeCommandId.OPEN_FEATURE_STORE -> openSheet(ActiveModalSheet.FEATURE_STORE)
            IdeCommandId.OPEN_PROJECT_WIZARD -> openSheet(ActiveModalSheet.PROJECT_WIZARD)
            IdeCommandId.OPEN_PRO_BUILD_DASHBOARD -> openSheet(ActiveModalSheet.PRO_BUILD_DASHBOARD)
            IdeCommandId.OPEN_PLUGIN_MANAGER -> openSheet(ActiveModalSheet.PLUGIN_MANAGER)
            IdeCommandId.OPEN_RUNNING_PROCESSES -> openSheet(ActiveModalSheet.RUNNING_PROCESSES)
            IdeCommandId.OPEN_LOGCAT -> openSheet(ActiveModalSheet.LOGCAT_VIEWER)
            IdeCommandId.OPEN_FILE_ACTIONS -> openSheet(ActiveModalSheet.FILE_ACTIONS)
            IdeCommandId.OPEN_SELECTION_TOOLS -> openSheet(ActiveModalSheet.SELECTION_TOOLS)
            IdeCommandId.SAVE_ACTIVE_FILE -> {
                dismissSheet()
                saveActiveFile()
            }
            IdeCommandId.OPEN_AUTOPILOT_HUB -> openSheet(ActiveModalSheet.AUTOPILOT_HUB)
            IdeCommandId.OPEN_WORKFLOW_PACKS -> openSheet(ActiveModalSheet.WORKFLOW_PACKS)
            IdeCommandId.OPEN_STEP_BY_STEP_GUIDE -> {
                dismissSheet()
                openGuide(GuideScreenId.EDITOR)
            }
            IdeCommandId.OPEN_SVG_STUDIO -> openSheet(ActiveModalSheet.SVG_STUDIO)
            IdeCommandId.OPEN_SPLASH_STUDIO -> openSheet(ActiveModalSheet.SPLASH_STUDIO)
            IdeCommandId.OPEN_BUILD_FEATURES -> openSheet(ActiveModalSheet.BUILD_FEATURES)
            IdeCommandId.GITHUB_OPEN_WORKSPACE -> openGitHubLiveWorkspace(GitHubWorkspaceTab.REPOS)
            IdeCommandId.GITHUB_OPEN_REPOSITORY -> openGitHubLiveWorkspace(GitHubWorkspaceTab.REPOS)
            IdeCommandId.GITHUB_OPEN_GIST -> openGitHubLiveWorkspace(GitHubWorkspaceTab.GISTS)
            IdeCommandId.GITHUB_DELETE_GIST -> openGitHubLiveWorkspace(
                tab = GitHubWorkspaceTab.GISTS,
                destructiveMode = GitHubDestructiveMode.DELETE_GIST
            )
            IdeCommandId.GITHUB_DELETE_GIST_FILE -> openGitHubLiveWorkspace(
                tab = GitHubWorkspaceTab.GISTS,
                destructiveMode = GitHubDestructiveMode.DELETE_GIST_FILE
            )
            IdeCommandId.GITHUB_ACCOUNT -> openGitHubLiveWorkspace(GitHubWorkspaceTab.ACCOUNT)
            IdeCommandId.GITHUB_CLEAR_CACHE -> {
                dismissSheet()
                clearGitHubLiveCache()
            }
            IdeCommandId.OPEN_PLUGIN_STORE -> openSheet(ActiveModalSheet.PLUGIN_STORE)
            IdeCommandId.OPEN_WELCOME_TAB -> {
                dismissSheet()
                openWelcomeTab()
            }
            IdeCommandId.OPEN_TERMINAL -> {
                dismissSheet()
                openOrCreateTerminalTab(forceNew = false)
            }
            IdeCommandId.NEW_TERMINAL -> {
                dismissSheet()
                openOrCreateTerminalTab(forceNew = true)
            }
            IdeCommandId.OPEN_BREADCRUMB_BROWSER -> openSheet(ActiveModalSheet.BREADCRUMB_FILE_BROWSER)
            IdeCommandId.CHANGE_LANGUAGE_MODE -> openSheet(ActiveModalSheet.LANGUAGE_MODE_PICKER)
            IdeCommandId.PREVIEW_HTML -> openHtmlLivePreview()
            IdeCommandId.PREVIEW_MARKDOWN -> openMarkdownPreview()
            IdeCommandId.EXPAND_EMMET -> {
                dismissSheet()
                expandEmmetAtCursor()
            }
            IdeCommandId.RENAME_TAG -> {
                dismissSheet()
                requestRenameTagAtCursor()
            }
            IdeCommandId.CUSTOMIZE_QUICK_BAR -> openSheet(ActiveModalSheet.QUICK_SYMBOL_CUSTOMIZER)
            IdeCommandId.LSP_SETTINGS -> openSheet(ActiveModalSheet.LSP_SETTINGS)
            IdeCommandId.OPEN_REMOTE_SERVER -> openRemoteServerSheet()
            IdeCommandId.SETUP_ALPINE_LINUX -> {
                dismissSheet()
                openOrCreateTerminalTab(forceNew = false)
                setupAlpineLinux()
            }
            IdeCommandId.FORMAT_WITH_PLUGIN -> {
                dismissSheet()
                formatActiveFileWithAcodePlugin()
            }
            IdeCommandId.PREVIEW_COMPOSE_WIREFRAME -> openComposeWireframePreview()
            IdeCommandId.OPEN_GUIDED_TEST_APK -> openGuidedTestApkWizard()
            IdeCommandId.OPEN_TOOLS_HUB -> openSheet(ActiveModalSheet.TOOLS_HUB)
            IdeCommandId.OPEN_THEME_STUDIO -> openSheet(ActiveModalSheet.THEME_STUDIO)
            IdeCommandId.OPEN_SETTINGS_HUB -> openSheet(ActiveModalSheet.SETTINGS_HUB)
            IdeCommandId.GITHUB_SYNC_PANEL -> openGitHubSyncPanel()
            IdeCommandId.GITHUB_PUSH_CHANGES -> openGitHubSyncPanel()
            IdeCommandId.GITHUB_CHECK_SYNC_STATUS -> openGitHubSyncPanel(autoCheck = true)
            IdeCommandId.PERFORMANCE_AUDIT -> openPerformanceAudit(initialTab = 0)
            IdeCommandId.RUN_OFFLINE_PERF_SCAN -> openPerformanceAudit(initialTab = 0, forceRescan = true)
            IdeCommandId.COMPOSE_STABILITY_AUDIT -> openPerformanceAudit(initialTab = 1)
            IdeCommandId.OPEN_PROJECT_SEARCH,
            IdeCommandId.EXPORT_PROJECT_ZIP,
            IdeCommandId.IMPORT_PLUGIN_ZIP,
            IdeCommandId.BACKUP_SETTINGS_JSON,
            IdeCommandId.RESTORE_SETTINGS_JSON -> dismissSheet()
        }
    }

    fun installBuiltApk(artifactPath: String) {
        val result = ApkInstallerHelper.installApk(getApplication(), File(artifactPath))
        when (result) {
            ApkInstallLaunchResult.InstallerOpened -> {
                markMilestoneCompleted(BeginnerMilestone.TEST_APK)
                showMessage("Opened Android Package Installer for ${File(artifactPath).name}")
                recordAlert("APK Installer Launched", File(artifactPath).name, ActiveModalSheet.PRO_BUILD_DASHBOARD)
            }
            ApkInstallLaunchResult.NeedsUnknownSourcesPermission -> {
                showMessage("Grant 'Install unknown apps' for PatchForge IDE, then tap Install & Run again.")
            }
            is ApkInstallLaunchResult.Error -> {
                showMessage(result.message)
                recordAlert("APK Install Notice", result.message, ActiveModalSheet.PRO_BUILD_DASHBOARD)
            }
        }
    }

    fun startLogcatStream() {
        if (logcatJob?.isActive == true) return
        logcatJob = viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isLogcatStreaming = true) }
            try {
                val pid = Process.myPid()
                val proc = ProcessBuilder("logcat", "-v", "threadtime", "--pid=$pid")
                    .redirectErrorStream(true)
                    .start()
                logcatProcess = proc
                val ring = ArrayDeque<LogcatEntry>(3000)
                BufferedReader(InputStreamReader(proc.inputStream)).use { reader ->
                    var pendingBatch = ArrayList<LogcatEntry>(32)
                    var lastFlushMs = System.currentTimeMillis()
                    while (true) {
                        val line = reader.readLine() ?: break
                        if (_uiState.value.isLogcatPaused) continue
                        logcatLineCounter += 1L
                        val entry = LogcatParser.parseLine(logcatLineCounter, line)
                        pendingBatch.add(entry)
                        val now = System.currentTimeMillis()
                        if (pendingBatch.size >= 20 || now - lastFlushMs >= 200L) {
                            for (e in pendingBatch) {
                                if (ring.size >= 3000) ring.removeFirst()
                                ring.addLast(e)
                            }
                            pendingBatch = ArrayList(32)
                            lastFlushMs = now
                            val snapshot = ring.toList()
                            _uiState.update { it.copy(logcatEntries = snapshot) }
                        }
                    }
                    if (pendingBatch.isNotEmpty()) {
                        for (e in pendingBatch) {
                            if (ring.size >= 3000) ring.removeFirst()
                            ring.addLast(e)
                        }
                        val snapshot = ring.toList()
                        _uiState.update { it.copy(logcatEntries = snapshot) }
                    }
                }
            } catch (_: Throwable) {
                // Process destroyed or logcat unavailable in unit-test sandbox
            } finally {
                logcatProcess?.destroy()
                logcatProcess = null
                _uiState.update { it.copy(isLogcatStreaming = false) }
            }
        }
    }

    fun stopLogcatStream() {
        logcatProcess?.destroy()
        logcatProcess = null
        logcatJob?.cancel()
        logcatJob = null
        _uiState.update { it.copy(isLogcatStreaming = false) }
    }

    fun toggleLogcatPaused() {
        _uiState.update { it.copy(isLogcatPaused = !it.isLogcatPaused) }
    }

    fun clearLogcatEntries() {
        _uiState.update { it.copy(logcatEntries = emptyList()) }
    }

    // === Stage 7: Bilingual Step-by-Step Guide, Error Helper, 1-Click Autopilot & Workflow Packs ===

    fun openGuide(screenId: GuideScreenId) {
        _uiState.update { it.copy(activeGuideScreen = screenId) }
    }

    fun dismissGuide() {
        _uiState.update { it.copy(activeGuideScreen = null) }
    }

    fun setGuideLanguage(language: GuideLanguage) {
        _uiState.update { it.copy(guideLanguage = language) }
        viewModelScope.launch {
            prefsStore.setGuideLanguage(language)
        }
    }

    fun markMilestoneCompleted(milestone: BeginnerMilestone) {
        viewModelScope.launch {
            prefsStore.markMilestoneCompleted(milestone)
        }
    }

    fun buildScrubbedGeminiErrorBundle(
        sourceType: ErrorSourceType,
        rawLines: List<String>
    ): String {
        val state = _uiState.value
        val mode = "${state.projectGitHubConfig.defaultBuildMode.label} (${state.selectedBuildType.label})"
        return ErrorDiagnosticsFormatter.formatForGemini(
            sourceType = sourceType,
            projectName = state.activeProject?.name ?: "PatchForge Workspace",
            activeFilePath = state.activeTabPath,
            activeLine = state.cursorLine,
            buildMode = mode,
            targetSdk = state.releaseInfo?.targetSdk ?: state.projectGitHubConfig.targetSdk,
            rawErrorLines = rawLines
        )
    }

    fun runAutopilotPlayStoreAudit() {
        val state = _uiState.value
        val project = state.activeProject ?: run {
            showMessage("No active workspace to audit")
            return
        }
        val initialSteps = AutopilotOrchestrator.buildInitialSteps(AutopilotPipelineType.IMPORT_AND_AUDIT)
        _uiState.update {
            it.copy(
                autopilotState = AutopilotRunState(
                    activePipeline = AutopilotPipelineType.IMPORT_AND_AUDIT,
                    steps = initialSteps.mapIndexed { idx, s ->
                        if (idx == 0) s.copy(status = AutopilotStepStatus.RUNNING) else s
                    },
                    isRunning = true
                )
            )
        }

        viewModelScope.launch {
            saveAllDirtyTabsInternal()
            val root = File(project.rootPath)
            val report = withContext(Dispatchers.IO) {
                val paths = ZipWorkspaceManager.listAllRelativeFilePaths(root)
                AutopilotOrchestrator.runSixPointPlayStoreAudit(
                    workspaceRoot = root,
                    allRelativePaths = paths,
                    hasLocalKeystoreConfigured = state.keystoreMetadata != null,
                    initialApplicationId = project.initialApplicationId
                )
            }
            markMilestoneCompleted(BeginnerMilestone.IMPORT_PROJECT)
            val finishedSteps = initialSteps.mapIndexed { idx, step ->
                when (idx) {
                    0 -> step.copy(status = AutopilotStepStatus.DONE, detail = project.name)
                    1 -> step.copy(status = AutopilotStepStatus.DONE, detail = report.gradleFilePath ?: "Scanned")
                    2 -> step.copy(
                        status = if (report.failCount == 0) AutopilotStepStatus.DONE else AutopilotStepStatus.WARNING,
                        detail = "${report.passCount} Pass, ${report.warnCount} Warn, ${report.failCount} Fail"
                    )
                    else -> step.copy(
                        status = if (report.isPlayStoreReady) AutopilotStepStatus.DONE else AutopilotStepStatus.WARNING,
                        detail = if (report.isPlayStoreReady) "Play Store Ready" else "Fix red checks before release"
                    )
                }
            }
            val summary = if (report.isPlayStoreReady) {
                "6-Point Play Store Audit PASSED (${report.passCount}/6 green)"
            } else {
                "Audit found ${report.failCount} blocker(s) and ${report.warnCount} warning(s)."
            }
            _uiState.update {
                it.copy(
                    autopilotState = AutopilotRunState(
                        activePipeline = AutopilotPipelineType.IMPORT_AND_AUDIT,
                        steps = finishedSteps,
                        isRunning = false,
                        summaryMessage = summary,
                        auditReport = report
                    )
                )
            }
            recordAlert("Play Store 6-Point Audit", summary, ActiveModalSheet.AUTOPILOT_HUB)
        }
    }

    fun runAutopilotImportGitHubAndAudit(repoUrl: String, branch: String?) {
        importProjectFromGitHub(repoUrl, branch)
        markMilestoneCompleted(BeginnerMilestone.IMPORT_PROJECT)
        viewModelScope.launch {
            delay(1800L)
            runAutopilotPlayStoreAudit()
        }
    }

    fun runAutopilotImportZipAndAudit(uri: Uri, displayName: String) {
        importProjectFromZip(uri, displayName)
        markMilestoneCompleted(BeginnerMilestone.IMPORT_PROJECT)
        viewModelScope.launch {
            delay(900L)
            runAutopilotPlayStoreAudit()
        }
    }

    fun runAutopilotOneClickAiPatch(rawText: String, autoHeal: Boolean, applyImmediately: Boolean) {
        val steps = AutopilotOrchestrator.buildInitialSteps(AutopilotPipelineType.AI_PATCH)
        _uiState.update {
            it.copy(
                rawAiInput = rawText,
                autopilotState = AutopilotRunState(
                    activePipeline = AutopilotPipelineType.AI_PATCH,
                    steps = steps.mapIndexed { i, s -> if (i == 0) s.copy(status = AutopilotStepStatus.RUNNING) else s },
                    isRunning = true
                )
            )
        }
        viewModelScope.launch {
            parseAiResponse(rawText)
            delay(280L)
            val parsedCount = _uiState.value.chunks.size
            if (parsedCount == 0) {
                _uiState.update {
                    it.copy(
                        autopilotState = AutopilotRunState(
                            activePipeline = AutopilotPipelineType.AI_PATCH,
                            steps = steps.mapIndexed { i, s ->
                                if (i == 0) s.copy(status = AutopilotStepStatus.FAILED, detail = "No code chunks found") else s
                            },
                            isRunning = false,
                            errorSummary = "Could not detect Find/Replace or Diff chunks in pasted AI text."
                        )
                    )
                }
                return@launch
            }
            if (autoHeal) {
                autoFixAllChunks()
                delay(280L)
            }
            val currentChunks = _uiState.value.chunks
            val distinctFiles = currentChunks.mapNotNull { it.targetFilePath }.distinct().size
            if (applyImmediately) {
                applyAllChunksAtomically()
                markMilestoneCompleted(BeginnerMilestone.AI_PATCH)
            }
            val doneSteps = steps.mapIndexed { i, s ->
                when (i) {
                    0 -> s.copy(status = AutopilotStepStatus.DONE, detail = "$parsedCount chunk(s) parsed")
                    1 -> s.copy(status = AutopilotStepStatus.DONE, detail = if (autoHeal) "Auto-heal executed" else "Manual review")
                    2 -> s.copy(status = AutopilotStepStatus.DONE, detail = "$distinctFiles target file(s)")
                    else -> s.copy(
                        status = if (applyImmediately) AutopilotStepStatus.DONE else AutopilotStepStatus.WARNING,
                        detail = if (applyImmediately) "Applied with 1-tap Atomic Undo" else "Staged for manual review"
                    )
                }
            }
            _uiState.update {
                it.copy(
                    autopilotState = AutopilotRunState(
                        activePipeline = AutopilotPipelineType.AI_PATCH,
                        steps = doneSteps,
                        isRunning = false,
                        summaryMessage = "$distinctFiles file(s), $parsedCount chunk(s) ${if (applyImmediately) "applied atomically!" else "ready in AI Patcher."}"
                    )
                )
            }
        }
    }

    fun runAutopilotTestApk(builderOverride: DefaultBuildMode?) {
        val state = _uiState.value
        val decision = AutopilotOrchestrator.selectBestBuilder(
            isLocalArm64ToolchainReady = state.isLocalArm64ToolchainReady,
            isOnline = state.isOnline,
            hasGitHubConfigured = state.githubConfig.hasTokenSaved,
            manualOverride = builderOverride
        )
        val steps = AutopilotOrchestrator.buildInitialSteps(AutopilotPipelineType.TEST_APK)
        if (!decision.canProceed) {
            _uiState.update {
                it.copy(
                    autopilotState = AutopilotRunState(
                        activePipeline = AutopilotPipelineType.TEST_APK,
                        steps = steps.mapIndexed { i, s ->
                            if (i == 0) s.copy(status = AutopilotStepStatus.FAILED, detail = decision.reason) else s
                        },
                        isRunning = false,
                        errorSummary = decision.reason
                    )
                )
            }
            showMessage(decision.reason)
            return
        }

        setSelectedBuildType(BuildType.DEBUG_APK)
        updateProjectGitHubConfig(
            state.projectGitHubConfig.copy(
                defaultBuildMode = decision.selectedMode,
                format = "apk",
                variant = "debug"
            )
        )
        _uiState.update {
            it.copy(
                autopilotState = AutopilotRunState(
                    activePipeline = AutopilotPipelineType.TEST_APK,
                    steps = steps.mapIndexed { i, s ->
                        when (i) {
                            0 -> s.copy(status = AutopilotStepStatus.DONE, detail = decision.reason)
                            1 -> s.copy(status = AutopilotStepStatus.RUNNING, detail = "Compiling app-debug.apk…")
                            else -> s
                        }
                    },
                    isRunning = true,
                    summaryMessage = decision.reason
                )
            )
        }
        applySelectedWorkflowPackIfAnyThenBuild(decision.selectedMode)
    }

    fun runAutopilotPlayStoreAab(builderOverride: DefaultBuildMode?, autoBumpVersion: Boolean) {
        val state = _uiState.value
        val project = state.activeProject ?: return
        val steps = AutopilotOrchestrator.buildInitialSteps(AutopilotPipelineType.PLAY_STORE_AAB)
        _uiState.update {
            it.copy(
                autopilotState = AutopilotRunState(
                    activePipeline = AutopilotPipelineType.PLAY_STORE_AAB,
                    steps = steps.mapIndexed { i, s ->
                        if (i == 0) s.copy(status = AutopilotStepStatus.RUNNING) else s
                    },
                    isRunning = true
                )
            )
        }

        viewModelScope.launch {
            saveAllDirtyTabsInternal()
            val root = File(project.rootPath)
            val report = withContext(Dispatchers.IO) {
                val paths = ZipWorkspaceManager.listAllRelativeFilePaths(root)
                AutopilotOrchestrator.runSixPointPlayStoreAudit(
                    workspaceRoot = root,
                    allRelativePaths = paths,
                    hasLocalKeystoreConfigured = state.keystoreMetadata != null,
                    initialApplicationId = project.initialApplicationId
                )
            }

            if (report.failCount > 0) {
                val failedReasons = report.items.filter { it.severity == AuditSeverity.FAIL }
                    .joinToString("\n") { "${it.title}: ${it.detail}" }
                _uiState.update {
                    it.copy(
                        autopilotState = AutopilotRunState(
                            activePipeline = AutopilotPipelineType.PLAY_STORE_AAB,
                            steps = steps.mapIndexed { i, s ->
                                if (i == 0) s.copy(status = AutopilotStepStatus.FAILED, detail = "${report.failCount} audit blocker(s)") else s
                            },
                            isRunning = false,
                            auditReport = report,
                            errorSummary = "Play Store Pre-Flight Audit blocked release:\n$failedReasons"
                        )
                    )
                }
                return@launch
            }

            if (autoBumpVersion && report.currentVersionCode != null) {
                val nextCode = report.currentVersionCode + 1
                val nextName = GradleReleaseHelper.suggestNextVersionName(report.currentVersionName)
                previewVersionBump(nextCode, nextName)
                _uiState.update {
                    it.copy(
                        autopilotState = AutopilotRunState(
                            activePipeline = AutopilotPipelineType.PLAY_STORE_AAB,
                            steps = steps.mapIndexed { i, s ->
                                when (i) {
                                    0 -> s.copy(status = AutopilotStepStatus.DONE, detail = "6-Point Audit Passed")
                                    1 -> s.copy(
                                        status = AutopilotStepStatus.WARNING,
                                        detail = "Ready to bump versionCode ${report.currentVersionCode} -> $nextCode ($nextName)"
                                    )
                                    else -> s
                                }
                            },
                            isRunning = false,
                            auditReport = report,
                            awaitingReleaseBumpConfirm = true,
                            summaryMessage = "Tap Confirm below to bump versionCode + 1 and build signed .aab."
                        )
                    )
                }
            } else {
                confirmAutopilotReleaseBumpAndBuild(builderOverride, performBump = false)
            }
        }
    }

    fun confirmAutopilotReleaseBumpAndBuild(
        builderOverride: DefaultBuildMode?,
        performBump: Boolean = true
    ) {
        if (performBump && _uiState.value.versionBumpPreview != null) {
            confirmVersionBump()
        }
        val state = _uiState.value
        val decision = AutopilotOrchestrator.selectBestBuilder(
            isLocalArm64ToolchainReady = state.isLocalArm64ToolchainReady,
            isOnline = state.isOnline,
            hasGitHubConfigured = state.githubConfig.hasTokenSaved,
            manualOverride = builderOverride
        )
        val steps = AutopilotOrchestrator.buildInitialSteps(AutopilotPipelineType.PLAY_STORE_AAB)
        if (!decision.canProceed) {
            _uiState.update {
                it.copy(
                    autopilotState = it.autopilotState.copy(
                        isRunning = false,
                        awaitingReleaseBumpConfirm = false,
                        errorSummary = decision.reason
                    )
                )
            }
            showMessage(decision.reason)
            return
        }

        setSelectedBuildType(BuildType.RELEASE_AAB)
        updateProjectGitHubConfig(
            state.projectGitHubConfig.copy(
                defaultBuildMode = decision.selectedMode,
                format = "aab",
                variant = "release"
            )
        )
        _uiState.update {
            it.copy(
                autopilotState = it.autopilotState.copy(
                    activePipeline = AutopilotPipelineType.PLAY_STORE_AAB,
                    steps = steps.mapIndexed { i, s ->
                        when (i) {
                            0 -> s.copy(status = AutopilotStepStatus.DONE, detail = "6-Point Audit Passed")
                            1 -> s.copy(status = AutopilotStepStatus.DONE, detail = if (performBump) "Bumped versionCode + 1" else "Kept existing version")
                            2 -> s.copy(status = AutopilotStepStatus.RUNNING, detail = decision.reason)
                            else -> s
                        }
                    },
                    isRunning = true,
                    awaitingReleaseBumpConfirm = false,
                    errorSummary = null
                )
            )
        }
        applySelectedWorkflowPackIfAnyThenBuild(decision.selectedMode)
    }

    private fun applySelectedWorkflowPackIfAnyThenBuild(mode: DefaultBuildMode) {
        val selectedPackId = _uiState.value.selectedWorkflowPackId
        val pack = _uiState.value.installedWorkflowPacks.firstOrNull { it.manifest.id == selectedPackId && it.enabled }
        viewModelScope.launch {
            if (pack != null && mode == DefaultBuildMode.GITHUB) {
                applyWorkflowPackToActiveProjectSuspend(pack)
            }
            if (mode == DefaultBuildMode.LOCAL) {
                startLocalOfflineBuild(null, null)
            } else {
                startAutoGitHubCiBuild()
            }
        }
    }

    private fun handleAutopilotBuildCompletion(result: BuildPluginResult) {
        val artifactPath = result.outputArtifactPath
        if (result.success && artifactPath != null) {
            if (ApkInstallerHelper.isApkPath(artifactPath)) {
                markMilestoneCompleted(BeginnerMilestone.TEST_APK)
            } else if (artifactPath.lowercase().endsWith(".aab")) {
                markMilestoneCompleted(BeginnerMilestone.PLAY_STORE_AAB)
            }
        }

        val currentAutopilot = _uiState.value.autopilotState
        val pipeline = currentAutopilot.activePipeline ?: return
        if (pipeline != AutopilotPipelineType.TEST_APK && pipeline != AutopilotPipelineType.PLAY_STORE_AAB) return

        viewModelScope.launch {
            val elfReport = if (result.success && artifactPath != null && File(artifactPath).exists()) {
                withContext(Dispatchers.IO) {
                    AutopilotOrchestrator.verifyArtifact16KbAlignment(File(artifactPath))
                }
            } else null

            val updatedSteps = currentAutopilot.steps.mapIndexed { idx, step ->
                when (pipeline) {
                    AutopilotPipelineType.TEST_APK -> when (idx) {
                        0 -> step.copy(status = AutopilotStepStatus.DONE)
                        1 -> step.copy(
                            status = if (result.success) AutopilotStepStatus.DONE else AutopilotStepStatus.FAILED,
                            detail = result.summaryMessage
                        )
                        2 -> step.copy(
                            status = if (result.success && artifactPath != null) AutopilotStepStatus.DONE else AutopilotStepStatus.FAILED,
                            detail = artifactPath?.substringAfterLast('/') ?: "No artifact"
                        )
                        else -> step.copy(
                            status = if (result.success && ApkInstallerHelper.isApkPath(artifactPath)) AutopilotStepStatus.DONE else AutopilotStepStatus.PENDING,
                            detail = if (result.success && ApkInstallerHelper.isApkPath(artifactPath)) "Launching Installer…" else ""
                        )
                    }
                    AutopilotPipelineType.PLAY_STORE_AAB -> when (idx) {
                        0, 1 -> step.copy(status = AutopilotStepStatus.DONE)
                        2 -> step.copy(
                            status = if (result.success) AutopilotStepStatus.DONE else AutopilotStepStatus.FAILED,
                            detail = result.summaryMessage
                        )
                        else -> {
                            val elfOk = elfReport?.isCompliant16Kb ?: true
                            step.copy(
                                status = if (result.success && elfOk) AutopilotStepStatus.DONE else AutopilotStepStatus.WARNING,
                                detail = if (elfReport != null) {
                                    "16 KB ELF: ${if (elfOk) "PASS" else "FAIL"} (${elfReport.checkedLibraries.size} .so checked)"
                                } else result.summaryMessage
                            )
                        }
                    }
                }
            }

            _uiState.update {
                it.copy(
                    autopilotState = currentAutopilot.copy(
                        steps = updatedSteps,
                        isRunning = false,
                        elfReport = elfReport,
                        readyArtifactPath = if (result.success) artifactPath else null,
                        summaryMessage = if (result.success) result.summaryMessage else null,
                        errorSummary = if (!result.success) result.summaryMessage else null
                    )
                )
            }

            if (pipeline == AutopilotPipelineType.TEST_APK && result.success &&
                artifactPath != null && ApkInstallerHelper.isApkPath(artifactPath)
            ) {
                installBuiltApk(artifactPath)
            }
        }
    }

    // === Custom Workflow Pack ZIP Loader ===

    fun refreshWorkflowPacks() {
        viewModelScope.launch {
            val packs = withContext(Dispatchers.IO) { workflowPackManager.listInstalledPacks() }
            _uiState.update { state ->
                val stillValid = state.selectedWorkflowPackId?.takeIf { id ->
                    packs.any { it.manifest.id == id && it.enabled }
                }
                state.copy(
                    installedWorkflowPacks = packs,
                    selectedWorkflowPackId = stillValid
                )
            }
        }
    }

    fun selectWorkflowPack(packId: String?) {
        _uiState.update { it.copy(selectedWorkflowPackId = packId) }
    }

    fun importWorkflowPackFromCdn(rawUrl: String, expectedSha256: String?) {
        if (!_uiState.value.isOnline) {
            showMessage("Device is offline — connect to download from GitHub CDN, or import a Local ZIP.")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isImportingWorkflowPack = true, workflowPackDownloadProgress = 0) }
            val result = workflowPackManager.importFromCdnUrl(
                rawUrl = rawUrl,
                expectedSha256 = expectedSha256,
                onProgressPercent = { pct ->
                    _uiState.update { it.copy(workflowPackDownloadProgress = pct) }
                }
            )
            _uiState.update { it.copy(isImportingWorkflowPack = false, workflowPackDownloadProgress = 0) }
            result.onSuccess { pack ->
                refreshWorkflowPacks()
                showMessage("Installed Workflow Pack: ${pack.manifest.name} v${pack.manifest.version}")
                recordAlert("Workflow Pack Installed", "${pack.manifest.name} (${pack.manifest.buildFormat.label})", ActiveModalSheet.WORKFLOW_PACKS)
            }.onFailure { err ->
                showMessage("Workflow Pack rejected: ${err.message ?: "Validation failed"}")
            }
        }
    }

    fun importWorkflowPackFromLocalZip(uri: Uri, displayName: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isImportingWorkflowPack = true, workflowPackDownloadProgress = 40) }
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val stream = getApplication<Application>().contentResolver.openInputStream(uri)
                        ?: throw IllegalStateException("Could not open selected ZIP file")
                    stream.use { input ->
                        workflowPackManager.importFromZipStream(input, displayName).getOrThrow()
                    }
                }
            }
            _uiState.update { it.copy(isImportingWorkflowPack = false, workflowPackDownloadProgress = 0) }
            result.onSuccess { pack ->
                refreshWorkflowPacks()
                showMessage("Installed Local Workflow Pack: ${pack.manifest.name} v${pack.manifest.version}")
                recordAlert("Local Workflow Pack Installed", pack.manifest.name, ActiveModalSheet.WORKFLOW_PACKS)
            }.onFailure { err ->
                showMessage("Local Workflow Pack rejected: ${err.message ?: "Invalid archive"}")
            }
        }
    }

    fun toggleWorkflowPackEnabled(packId: String, enabled: Boolean) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                workflowPackManager.setPackEnabled(packId, enabled)
            }
            refreshWorkflowPacks()
        }
    }

    fun deleteWorkflowPack(packId: String) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                workflowPackManager.deletePack(packId)
            }
            refreshWorkflowPacks()
            showMessage("Deleted workflow pack $packId")
        }
    }

    fun applyWorkflowPackToActiveProject(pack: InstalledWorkflowPack) {
        viewModelScope.launch {
            val appliedPath = applyWorkflowPackToActiveProjectSuspend(pack)
            if (appliedPath != null) {
                showMessage("Applied ${pack.manifest.name} -> $appliedPath (1-tap Undo ready)")
                recordAlert("Workflow Applied", "$appliedPath (${pack.manifest.name})", ActiveModalSheet.PRO_BUILD_DASHBOARD)
            } else {
                showMessage("Could not apply workflow pack — verify an active project is open.")
            }
        }
    }

    private suspend fun applyWorkflowPackToActiveProjectSuspend(pack: InstalledWorkflowPack): String? {
        val project = _uiState.value.activeProject ?: return null
        val mutation = withContext(Dispatchers.IO) {
            workflowPackManager.buildApplyWorkflowMutation(pack)
        } ?: return null
        val (relPath, yaml) = mutation
        val root = File(project.rootPath)
        withContext(Dispatchers.IO) {
            undoManager.applyBatch(
                label = "Apply Workflow Pack ${pack.manifest.name}",
                mutations = mapOf(relPath to yaml),
                readFileOrNull = { p -> runCatching { ZipWorkspaceManager.readFileUtf8(root, p) }.getOrNull() },
                writeFileAtomic = { p, c -> ZipWorkspaceManager.writeFileAtomic(root, p, c) }
            )
        }
        reloadOpenTabs(setOf(relPath))
        refreshFileTree()
        _uiState.update {
            it.copy(
                canUndo = undoManager.canUndo,
                canRedo = undoManager.canRedo,
                undoCount = undoManager.undoCount,
                redoCount = undoManager.redoCount
            )
        }
        return relPath
    }

    // === Stage 8: SVG Studio, Direct-File Icon, Splash Studio & App/Build Features ===

    private suspend fun decodeLocalImageOrSvgBitmap(uri: Uri, displayName: String): android.graphics.Bitmap? =
        withContext(Dispatchers.IO) {
            runCatching {
                val resolver = getApplication<Application>().contentResolver
                val mime = resolver.getType(uri).orEmpty()
                val isSvg = displayName.endsWith(".svg", ignoreCase = true) ||
                    mime.contains("svg", ignoreCase = true)
                if (isSvg) {
                    val xml = resolver.openInputStream(uri)?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }
                        ?: return@runCatching null
                    val doc = SvgToVectorConverter.parseSvg(xml).getOrNull() ?: return@runCatching null
                    SvgBitmapRenderer.renderToBitmap(doc, 512)
                } else {
                    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                }
            }.getOrNull()
        }

    private fun preloadSvgStudioFromActiveTabIfSvg() {
        val tab = _uiState.value.activeTab ?: return
        if (tab.relativePath.endsWith(".svg", ignoreCase = true)) {
            _uiState.update {
                it.copy(
                    svgStudioXml = tab.content,
                    svgStudioFileName = tab.fileName
                )
            }
        }
    }

    fun loadWorkspaceSvgIntoStudio(relativePath: String) {
        val project = _uiState.value.activeProject ?: return
        viewModelScope.launch {
            val content = withContext(Dispatchers.IO) {
                runCatching { ZipWorkspaceManager.readFileUtf8(File(project.rootPath), relativePath) }.getOrNull()
            }
            if (content != null) {
                _uiState.update {
                    it.copy(
                        svgStudioXml = content,
                        svgStudioFileName = relativePath.substringAfterLast('/')
                    )
                }
            } else {
                showMessage("Could not read $relativePath")
            }
        }
    }

    fun loadLocalSvgIntoStudio(uri: Uri, displayName: String) {
        viewModelScope.launch {
            val xml = withContext(Dispatchers.IO) {
                runCatching {
                    getApplication<Application>().contentResolver.openInputStream(uri)
                        ?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }
                }.getOrNull()
            }
            if (!xml.isNullOrBlank()) {
                _uiState.update {
                    it.copy(
                        svgStudioXml = xml,
                        svgStudioFileName = displayName
                    )
                }
            } else {
                showMessage("Could not read selected .svg file")
            }
        }
    }

    fun saveVectorDrawableFromSvgStudio(sanitizedName: String, vectorXml: String) {
        val project = _uiState.value.activeProject ?: return
        val safeName = SvgToVectorConverter.sanitizeDrawableResourceName(sanitizedName)
        val relPath = "app/src/main/res/drawable/$safeName.xml"
        viewModelScope.launch {
            val root = File(project.rootPath)
            withContext(Dispatchers.IO) {
                undoManager.applyBatch(
                    label = "SVG -> Vector ($safeName.xml)",
                    mutations = mapOf(relPath to vectorXml),
                    readFileOrNull = { p -> runCatching { ZipWorkspaceManager.readFileUtf8(root, p) }.getOrNull() },
                    writeFileAtomic = { p, c -> ZipWorkspaceManager.writeFileAtomic(root, p, c) }
                )
            }
            reloadOpenTabs(setOf(relPath))
            refreshFileTree()
            _uiState.update {
                it.copy(
                    canUndo = undoManager.canUndo,
                    canRedo = undoManager.canRedo,
                    undoCount = undoManager.undoCount,
                    redoCount = undoManager.redoCount
                )
            }
            dismissSheet()
            openFile(relPath)
            showMessage("Saved Android Vector Drawable -> $relPath (1-tap Undo ready)")
            recordAlert("Vector Drawable Exported", relPath, null)
        }
    }

    private fun preloadSplashAppIconPreview() {
        val project = _uiState.value.activeProject ?: return
        viewModelScope.launch {
            val bmp = withContext(Dispatchers.IO) {
                val root = File(project.rootPath)
                val candidates = listOf(
                    "app/src/main/res/drawable/ic_launcher_foreground.png",
                    "app/src/main/res/mipmap-xxxhdpi/ic_launcher.png",
                    "app/src/main/res/mipmap-xxhdpi/ic_launcher.png",
                    "app/src/main/res/mipmap-xhdpi/ic_launcher.png",
                    "app/src/main/res/mipmap-xxxhdpi/ic_launcher.webp"
                )
                candidates.firstNotNullOfOrNull { rel ->
                    val f = File(root, rel)
                    if (f.isFile) runCatching { BitmapFactory.decodeFile(f.absolutePath) }.getOrNull() else null
                }
            }
            _uiState.update { it.copy(splashAppIconPreviewBitmap = bmp ?: it.selectedIconBitmap) }
        }
    }

    fun loadSplashCustomLogo(uri: Uri, displayName: String) {
        viewModelScope.launch {
            val bmp = decodeLocalImageOrSvgBitmap(uri, displayName)
            if (bmp != null) {
                _uiState.update {
                    it.copy(
                        splashCustomLogoBitmap = bmp,
                        splashCustomLogoFileName = displayName
                    )
                }
            } else {
                showMessage("Could not decode splash logo file")
            }
        }
    }

    fun applySplashScreen(config: SplashConfig) {
        val state = _uiState.value
        val project = state.activeProject ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isApplyingSplash = true) }
            saveAllDirtyTabsInternal()
            val root = File(project.rootPath)
            val allPaths = withContext(Dispatchers.IO) { ZipWorkspaceManager.listAllRelativeFilePaths(root) }

            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val mutations = LinkedHashMap<String, String>()
                    var iconRef = "@mipmap/ic_launcher"

                    // Optional custom local splash logo PNG
                    if (config.logoSource == SplashLogoSource.LOCAL_FILE && state.splashCustomLogoBitmap != null) {
                        val logoTarget = ZipWorkspaceManager.validateZipEntryDestination(
                            root,
                            "app/src/main/res/drawable/ic_splash_logo.png"
                        )
                        logoTarget.parentFile?.mkdirs()
                        FileOutputStream(logoTarget).use { fos ->
                            state.splashCustomLogoBitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, fos)
                        }
                        iconRef = "@drawable/ic_splash_logo"
                    }

                    // Light & Dark Themes XML
                    val lightThemePath = "app/src/main/res/values/themes.xml"
                    val darkThemePath = "app/src/main/res/values-night/themes.xml"
                    val existingLight = runCatching { ZipWorkspaceManager.readFileUtf8(root, lightThemePath) }.getOrNull()
                    val existingDark = runCatching { ZipWorkspaceManager.readFileUtf8(root, darkThemePath) }.getOrNull()
                    val postTheme = SplashConfigInjector.detectPostSplashThemeName(existingLight)

                    mutations[lightThemePath] = SplashConfigInjector.buildLightThemesXml(existingLight, config, postTheme, iconRef)
                    mutations[darkThemePath] = SplashConfigInjector.buildDarkThemesXml(existingDark, config, postTheme, iconRef)

                    if (config.useLightGradient) {
                        mutations["app/src/main/res/drawable/bg_splash_light_gradient.xml"] =
                            SplashConfigInjector.buildLightGradientDrawableXml(config)
                    }

                    // Safe AndroidManifest.xml launcher activity theme update
                    val manifestPath = allPaths.firstOrNull { it.equals("app/src/main/AndroidManifest.xml", ignoreCase = true) }
                        ?: allPaths.firstOrNull { it.endsWith("AndroidManifest.xml", ignoreCase = true) }
                    if (manifestPath != null) {
                        val origManifest = ZipWorkspaceManager.readFileUtf8(root, manifestPath)
                        val updatedManifest = SplashConfigInjector.updateManifestLauncherTheme(origManifest)
                        if (updatedManifest != origManifest) mutations[manifestPath] = updatedManifest
                    }

                    // Opt-in idempotent Gradle dependency injection
                    if (config.addGradleDependency) {
                        val gradlePath = GradleReleaseHelper.findAppGradlePath(allPaths)
                        if (gradlePath != null) {
                            val origGradle = ZipWorkspaceManager.readFileUtf8(root, gradlePath)
                            val updatedGradle = SplashConfigInjector.injectSplashDependencyIntoGradle(
                                gradleContent = origGradle,
                                isKotlinDsl = gradlePath.endsWith(".kts", ignoreCase = true)
                            )
                            if (updatedGradle != origGradle) mutations[gradlePath] = updatedGradle
                        }
                    }

                    // Opt-in idempotent MainActivity installSplashScreen() injection
                    if (config.injectInstallSplashScreen) {
                        val mainActPath = allPaths.firstOrNull {
                            it.endsWith("/MainActivity.kt", ignoreCase = true) || it.equals("MainActivity.kt", ignoreCase = true)
                        }
                        if (mainActPath != null) {
                            val origAct = ZipWorkspaceManager.readFileUtf8(root, mainActPath)
                            val updatedAct = SplashConfigInjector.injectInstallSplashScreenIntoMainActivity(origAct, config)
                            if (updatedAct != origAct) mutations[mainActPath] = updatedAct
                        }
                    }

                    undoManager.applyBatch(
                        label = "Apply Android 12+ Splash Studio",
                        mutations = mutations,
                        readFileOrNull = { p -> runCatching { ZipWorkspaceManager.readFileUtf8(root, p) }.getOrNull() },
                        writeFileAtomic = { p, c -> ZipWorkspaceManager.writeFileAtomic(root, p, c) }
                    )
                    mutations.keys.toSet()
                }
            }

            _uiState.update {
                it.copy(
                    isApplyingSplash = false,
                    canUndo = undoManager.canUndo,
                    canRedo = undoManager.canRedo,
                    undoCount = undoManager.undoCount,
                    redoCount = undoManager.redoCount
                )
            }
            result.onSuccess { touched ->
                reloadOpenTabs(touched)
                refreshFileTree()
                dismissSheet()
                showMessage("Splash Studio applied (${touched.size} file(s) updated with 1-tap Undo)")
                recordAlert("Splash Screen Configured", "${touched.size} file(s) updated", null)
            }.onFailure { err ->
                showMessage("Splash setup failed: ${err.message ?: "Error"}")
            }
        }
    }

    private fun refreshBuildFeaturesFromGradle() {
        val state = _uiState.value
        val project = state.activeProject ?: return
        viewModelScope.launch {
            val root = File(project.rootPath)
            val parsed = withContext(Dispatchers.IO) {
                val paths = ZipWorkspaceManager.listAllRelativeFilePaths(root)
                val gradlePath = GradleReleaseHelper.findAppGradlePath(paths)
                if (gradlePath == null) {
                    null to BuildFeaturesConfig(javaCiVersion = state.projectGitHubConfig.javaVersion)
                } else {
                    val content = runCatching { ZipWorkspaceManager.readFileUtf8(root, gradlePath) }.getOrDefault("")
                    gradlePath to BuildFeaturesGradleEditor.parse(content, state.projectGitHubConfig.javaVersion)
                }
            }
            _uiState.update {
                it.copy(
                    buildFeaturesGradlePath = parsed.first,
                    buildFeaturesConfig = parsed.second
                )
            }
        }
    }

    fun saveBuildFeatures(config: BuildFeaturesConfig) {
        val state = _uiState.value
        val project = state.activeProject ?: return
        val gradlePath = state.buildFeaturesGradlePath ?: run {
            showMessage("No app/build.gradle(.kts) found in workspace")
            return
        }
        viewModelScope.launch {
            saveAllDirtyTabsInternal()
            val root = File(project.rootPath)
            val result = withContext(Dispatchers.IO) {
                val original = ZipWorkspaceManager.readFileUtf8(root, gradlePath)
                BuildFeaturesGradleEditor.applyUpdates(
                    gradleContent = original,
                    config = config,
                    isKotlinDsl = gradlePath.endsWith(".kts", ignoreCase = true)
                ).map { updated ->
                    if (updated != original) {
                        undoManager.applyBatch(
                            label = "Update Build Features",
                            mutations = mapOf(gradlePath to updated),
                            readFileOrNull = { p -> runCatching { ZipWorkspaceManager.readFileUtf8(root, p) }.getOrNull() },
                            writeFileAtomic = { p, c -> ZipWorkspaceManager.writeFileAtomic(root, p, c) }
                        )
                    }
                    updated != original
                }
            }

            result.onSuccess { changed ->
                val updatedGh = state.projectGitHubConfig.copy(javaVersion = config.javaCiVersion)
                updateProjectGitHubConfig(updatedGh)
                if (changed) {
                    reloadOpenTabs(setOf(gradlePath))
                }
                _uiState.update {
                    it.copy(
                        buildFeaturesConfig = config,
                        canUndo = undoManager.canUndo,
                        canRedo = undoManager.canRedo,
                        undoCount = undoManager.undoCount,
                        redoCount = undoManager.redoCount
                    )
                }
                refreshReleaseInfo()
                dismissSheet()
                showMessage("Saved App & Build Features (Java ${config.javaCiVersion}, 1-tap Undo ready)")
            }.onFailure { err ->
                showMessage(err.message ?: "Invalid Gradle build feature values")
            }
        }
    }

    // === Stage 9: GitHub Live Workspace Plugin (OAuth Device Flow, Direct Repo/Branch Edit & Gists) ===

    fun openGitHubLiveWorkspace(
        tab: GitHubWorkspaceTab = GitHubWorkspaceTab.REPOS,
        destructiveMode: GitHubDestructiveMode = GitHubDestructiveMode.NONE
    ) {
        val prefs = _uiState.value.githubLiveState.prefs
        if (!prefs.livePluginEnabled && tab != GitHubWorkspaceTab.ACCOUNT) {
            _uiState.update { s ->
                s.copy(
                    activeSheet = ActiveModalSheet.GITHUB_LIVE_WORKSPACE,
                    githubLiveState = s.githubLiveState.copy(
                        activeTab = GitHubWorkspaceTab.ACCOUNT,
                        destructivePickerMode = GitHubDestructiveMode.NONE,
                        statusError = "GitHub Live Workspace Plugin is turned off. Re-enable it below."
                    )
                )
            }
            return
        }
        val targetTab = if (!prefs.account.isAuthenticated) GitHubWorkspaceTab.ACCOUNT else tab
        _uiState.update { s ->
            s.copy(
                activeSheet = ActiveModalSheet.GITHUB_LIVE_WORKSPACE,
                githubLiveState = s.githubLiveState.copy(
                    activeTab = targetTab,
                    destructivePickerMode = destructiveMode,
                    statusError = null
                )
            )
        }
        if (prefs.account.isAuthenticated) {
            when (targetTab) {
                GitHubWorkspaceTab.REPOS -> loadGitHubRepositories(forceRefresh = false)
                GitHubWorkspaceTab.GISTS -> loadGitHubGists(forceRefresh = false)
                GitHubWorkspaceTab.ACCOUNT -> Unit
            }
        }
    }

    private fun refreshGitHubLiveWorkspaceOnOpen() {
        val live = _uiState.value.githubLiveState
        if (!live.prefs.account.isAuthenticated) {
            _uiState.update { s ->
                s.copy(githubLiveState = s.githubLiveState.copy(activeTab = GitHubWorkspaceTab.ACCOUNT))
            }
            return
        }
        when (live.activeTab) {
            GitHubWorkspaceTab.REPOS -> if (live.repositories.isEmpty()) loadGitHubRepositories(forceRefresh = false)
            GitHubWorkspaceTab.GISTS -> if (live.gists.isEmpty()) loadGitHubGists(forceRefresh = false)
            GitHubWorkspaceTab.ACCOUNT -> Unit
        }
    }

    fun selectGitHubWorkspaceTab(tab: GitHubWorkspaceTab) {
        _uiState.update { s ->
            s.copy(
                githubLiveState = s.githubLiveState.copy(
                    activeTab = tab,
                    destructivePickerMode = GitHubDestructiveMode.NONE,
                    statusError = null
                )
            )
        }
        val live = _uiState.value.githubLiveState
        if (!live.prefs.account.isAuthenticated) return
        when (tab) {
            GitHubWorkspaceTab.REPOS -> if (live.repositories.isEmpty()) loadGitHubRepositories(forceRefresh = false)
            GitHubWorkspaceTab.GISTS -> if (live.gists.isEmpty()) loadGitHubGists(forceRefresh = false)
            GitHubWorkspaceTab.ACCOUNT -> Unit
        }
    }

    fun refreshCurrentGitHubWorkspaceTab() {
        val live = _uiState.value.githubLiveState
        when (live.activeTab) {
            GitHubWorkspaceTab.REPOS -> {
                val repo = live.selectedRepo
                if (repo != null && live.selectedBranch.isNotBlank()) {
                    loadGitHubDirectory(live.currentDirPath, forceRefresh = true)
                } else {
                    loadGitHubRepositories(forceRefresh = true)
                }
            }
            GitHubWorkspaceTab.GISTS -> loadGitHubGists(forceRefresh = true)
            GitHubWorkspaceTab.ACCOUNT -> reconnectGitHubAccount()
        }
    }

    fun startGitHubDeviceFlow(clientId: String) {
        val cleanClientId = clientId.trim()
        if (cleanClientId.isEmpty()) {
            setGitHubLiveError("Enter your GitHub OAuth App Client ID first.")
            return
        }
        if (!_uiState.value.isOnline) {
            setGitHubLiveError("Currently offline. Connect to the internet to start GitHub Device Flow.")
            return
        }
        deviceFlowJob?.cancel()
        deviceFlowJob = viewModelScope.launch {
            _uiState.update { s ->
                s.copy(githubLiveState = s.githubLiveState.copy(isBusy = true, statusError = null))
            }
            withContext(Dispatchers.IO) {
                githubTokenStore.saveOAuthClientId(cleanClientId)
            }
            val codeResult = withContext(Dispatchers.IO) {
                GitHubAuthManager.requestDeviceCode(cleanClientId)
            }
            val codeResp = codeResult.getOrElse { err ->
                _uiState.update { s ->
                    s.copy(
                        githubLiveState = s.githubLiveState.copy(
                            isBusy = false,
                            deviceFlowSession = null,
                            statusError = err.message ?: "Could not start Device Flow."
                        )
                    )
                }
                return@launch
            }

            var remainingSec = codeResp.expiresInSeconds
            var pollIntervalSec = codeResp.intervalSeconds.coerceAtLeast(5)
            var secUntilNextPoll = pollIntervalSec

            _uiState.update { s ->
                s.copy(
                    githubLiveState = s.githubLiveState.copy(
                        isBusy = false,
                        statusError = null,
                        deviceFlowSession = GitHubDeviceFlowSession(
                            userCode = codeResp.userCode,
                            verificationUri = codeResp.verificationUri,
                            remainingSeconds = remainingSec,
                            statusMessage = "Waiting for authorization…",
                            isPolling = true
                        )
                    )
                )
            }

            while (remainingSec > 0) {
                delay(1000L)
                remainingSec -= 1
                secUntilNextPoll -= 1

                _uiState.update { s ->
                    val current = s.githubLiveState.deviceFlowSession ?: return@update s
                    s.copy(
                        githubLiveState = s.githubLiveState.copy(
                            deviceFlowSession = current.copy(remainingSeconds = remainingSec)
                        )
                    )
                }

                if (secUntilNextPoll > 0) continue

                val pollResult = withContext(Dispatchers.IO) {
                    GitHubAuthManager.pollDeviceAccessTokenOnce(
                        clientId = cleanClientId,
                        deviceCode = codeResp.deviceCode,
                        currentIntervalSeconds = pollIntervalSec
                    )
                }

                when (pollResult) {
                    is GitHubDevicePollResult.Pending -> {
                        pollIntervalSec = pollResult.nextIntervalSeconds
                        secUntilNextPoll = pollIntervalSec
                    }
                    is GitHubDevicePollResult.SlowDown -> {
                        pollIntervalSec = pollResult.nextIntervalSeconds
                        secUntilNextPoll = pollIntervalSec
                        _uiState.update { s ->
                            val cur = s.githubLiveState.deviceFlowSession ?: return@update s
                            s.copy(
                                githubLiveState = s.githubLiveState.copy(
                                    deviceFlowSession = cur.copy(
                                        statusMessage = "Waiting for authorization (polling every ${pollIntervalSec}s)…"
                                    )
                                )
                            )
                        }
                    }
                    is GitHubDevicePollResult.OfflineOrNetworkError -> {
                        secUntilNextPoll = pollIntervalSec
                        _uiState.update { s ->
                            val cur = s.githubLiveState.deviceFlowSession ?: return@update s
                            s.copy(
                                githubLiveState = s.githubLiveState.copy(
                                    deviceFlowSession = cur.copy(statusMessage = pollResult.message)
                                )
                            )
                        }
                    }
                    GitHubDevicePollResult.Expired -> {
                        _uiState.update { s ->
                            s.copy(
                                githubLiveState = s.githubLiveState.copy(
                                    deviceFlowSession = null,
                                    statusError = "Device code expired. Tap 'Sign in with GitHub' to get a fresh code."
                                )
                            )
                        }
                        return@launch
                    }
                    GitHubDevicePollResult.AccessDenied -> {
                        _uiState.update { s ->
                            s.copy(
                                githubLiveState = s.githubLiveState.copy(
                                    deviceFlowSession = null,
                                    statusError = "GitHub authorization was canceled in the browser."
                                )
                            )
                        }
                        return@launch
                    }
                    is GitHubDevicePollResult.Error -> {
                        _uiState.update { s ->
                            s.copy(
                                githubLiveState = s.githubLiveState.copy(
                                    deviceFlowSession = null,
                                    statusError = pollResult.message
                                )
                            )
                        }
                        return@launch
                    }
                    is GitHubDevicePollResult.Authorized -> {
                        val userRes = withContext(Dispatchers.IO) {
                            GitHubAuthManager.validateTokenWithHealthCheck(
                                token = pollResult.accessToken,
                                authMethod = GitHubAuthMethod.DEVICE_FLOW
                            )
                        }
                        userRes.onSuccess { profile ->
                            withContext(Dispatchers.IO) {
                                githubTokenStore.saveAuthenticatedAccount(pollResult.accessToken, profile)
                            }
                            githubLiveCache.clearAll()
                            _uiState.update { s ->
                                s.copy(
                                    githubLiveState = s.githubLiveState.copy(
                                        deviceFlowSession = null,
                                        activeTab = GitHubWorkspaceTab.REPOS,
                                        statusError = null
                                    )
                                )
                            }
                            showMessage("Signed in to GitHub as @${profile.username}")
                            loadGitHubRepositories(forceRefresh = true)
                        }.onFailure { err ->
                            _uiState.update { s ->
                                s.copy(
                                    githubLiveState = s.githubLiveState.copy(
                                        deviceFlowSession = null,
                                        statusError = err.message ?: "Could not fetch GitHub profile."
                                    )
                                )
                            }
                        }
                        return@launch
                    }
                }
            }

            _uiState.update { s ->
                s.copy(
                    githubLiveState = s.githubLiveState.copy(
                        deviceFlowSession = null,
                        statusError = "Device code expired. Start sign-in again to request a new code."
                    )
                )
            }
        }
    }

    fun cancelGitHubDeviceFlow() {
        deviceFlowJob?.cancel()
        deviceFlowJob = null
        _uiState.update { s ->
            s.copy(githubLiveState = s.githubLiveState.copy(deviceFlowSession = null, isBusy = false))
        }
    }

    fun signInGitHubWithPat(pat: String) {
        val cleanPat = pat.trim()
        if (cleanPat.isEmpty()) {
            setGitHubLiveError("Paste a valid GitHub Personal Access Token first.")
            return
        }
        viewModelScope.launch {
            _uiState.update { s ->
                s.copy(githubLiveState = s.githubLiveState.copy(isBusy = true, statusError = null))
            }
            val result = withContext(Dispatchers.IO) {
                GitHubAuthManager.validateTokenWithHealthCheck(cleanPat, GitHubAuthMethod.PAT)
            }
            result.onSuccess { profile ->
                withContext(Dispatchers.IO) {
                    githubTokenStore.saveAuthenticatedAccount(cleanPat, profile)
                }
                githubLiveCache.clearAll()
                _uiState.update { s ->
                    s.copy(
                        githubLiveState = s.githubLiveState.copy(
                            isBusy = false,
                            deviceFlowSession = null,
                            activeTab = GitHubWorkspaceTab.REPOS,
                            statusError = null
                        )
                    )
                }
                showMessage("Signed in to GitHub as @${profile.username} (encrypted)")
                loadGitHubRepositories(forceRefresh = true)
            }.onFailure { err ->
                _uiState.update { s ->
                    s.copy(
                        githubLiveState = s.githubLiveState.copy(
                            isBusy = false,
                            statusError = err.message ?: "PAT validation failed."
                        )
                    )
                }
            }
        }
    }

    fun reconnectGitHubAccount() {
        viewModelScope.launch {
            val token = withContext(Dispatchers.IO) { githubTokenStore.readDecryptedToken() }
            if (token.isNullOrBlank()) {
                setGitHubLiveError("No saved GitHub token found. Sign in below.")
                return@launch
            }
            _uiState.update { s ->
                s.copy(githubLiveState = s.githubLiveState.copy(isBusy = true, statusError = null))
            }
            val method = _uiState.value.githubLiveState.prefs.account.authMethod
                .takeIf { it != GitHubAuthMethod.NONE } ?: GitHubAuthMethod.PAT
            val res = withContext(Dispatchers.IO) {
                GitHubAuthManager.validateTokenWithHealthCheck(token, method)
            }
            res.onSuccess { profile ->
                withContext(Dispatchers.IO) {
                    githubTokenStore.saveAuthenticatedAccount(token, profile)
                }
                _uiState.update { s ->
                    s.copy(githubLiveState = s.githubLiveState.copy(isBusy = false, statusError = null))
                }
                showMessage("Reconnected to GitHub as @${profile.username}")
            }.onFailure { err ->
                // NEVER wipe saved session on offline / network errors
                val preserved = GitHubAuthManager.shouldPreserveSavedSessionOnError(err)
                _uiState.update { s ->
                    s.copy(
                        githubLiveState = s.githubLiveState.copy(
                            isBusy = false,
                            statusError = if (preserved) {
                                err.message ?: "Offline — saved GitHub session preserved."
                            } else {
                                err.message ?: "GitHub token expired or revoked. Please sign in again."
                            }
                        )
                    )
                }
            }
        }
    }

    fun signOutGitHubAccount() {
        cancelGitHubDeviceFlow()
        viewModelScope.launch {
            withContext(Dispatchers.IO) { githubTokenStore.signOutAccount() }
            githubLiveCache.clearAll()
            _uiState.update { s ->
                s.copy(
                    githubLiveState = s.githubLiveState.copy(
                        activeTab = GitHubWorkspaceTab.ACCOUNT,
                        isBusy = false,
                        statusError = null,
                        repositories = emptyList(),
                        selectedRepo = null,
                        branches = emptyList(),
                        selectedBranch = "",
                        currentDirPath = "",
                        directoryEntries = emptyList(),
                        gists = emptyList(),
                        destructivePickerMode = GitHubDestructiveMode.NONE
                    )
                )
            }
            showMessage("Signed out of GitHub and cleared encrypted token")
        }
    }

    fun clearGitHubLiveCache() {
        githubLiveCache.clearAll()
        _uiState.update { s ->
            s.copy(
                githubLiveState = s.githubLiveState.copy(
                    repositories = emptyList(),
                    branches = emptyList(),
                    directoryEntries = emptyList(),
                    gists = emptyList(),
                    statusError = null
                )
            )
        }
        showMessage("Cleared GitHub Live Workspace cache")
        if (_uiState.value.activeSheet == ActiveModalSheet.GITHUB_LIVE_WORKSPACE &&
            _uiState.value.githubLiveState.prefs.account.isAuthenticated
        ) {
            refreshCurrentGitHubWorkspaceTab()
        }
    }

    fun setGitHubAskForCommitMessage(ask: Boolean) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { githubTokenStore.saveAskForCommitMessage(ask) }
        }
    }

    fun setGitHubLivePluginEnabled(enabled: Boolean) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { githubTokenStore.saveLivePluginEnabled(enabled) }
        }
        showMessage(
            if (enabled) "GitHub Live Workspace Plugin enabled"
            else "GitHub Live Workspace Plugin disabled"
        )
    }

    fun updateGitHubRepoSearch(query: String) {
        _uiState.update { s ->
            s.copy(githubLiveState = s.githubLiveState.copy(repoSearchQuery = query))
        }
    }

    fun loadGitHubRepositories(forceRefresh: Boolean = false) {
        if (!forceRefresh) {
            githubLiveCache.repositories?.let { cached ->
                _uiState.update { s ->
                    s.copy(githubLiveState = s.githubLiveState.copy(repositories = cached, isBusy = false, statusError = null))
                }
                return
            }
        }
        viewModelScope.launch {
            val token = withContext(Dispatchers.IO) { githubTokenStore.readDecryptedToken() }
            if (token.isNullOrBlank()) {
                setGitHubLiveError("Sign in to GitHub first to browse repositories.")
                return@launch
            }
            _uiState.update { s ->
                s.copy(githubLiveState = s.githubLiveState.copy(isBusy = true, statusError = null))
            }
            val res = withContext(Dispatchers.IO) {
                GitHubLiveContentsClient.listUserRepositories(token)
            }
            res.onSuccess { repos ->
                githubLiveCache.repositories = repos
                _uiState.update { s ->
                    s.copy(
                        githubLiveState = s.githubLiveState.copy(
                            isBusy = false,
                            repositories = repos,
                            statusError = null
                        )
                    )
                }
            }.onFailure { err ->
                setGitHubLiveError(err.message ?: "Failed to load repositories.")
            }
        }
    }

    fun selectGitHubRepository(repo: GitHubRepoItem) {
        _uiState.update { s ->
            s.copy(
                githubLiveState = s.githubLiveState.copy(
                    selectedRepo = repo,
                    selectedBranch = repo.defaultBranch,
                    currentDirPath = "",
                    branches = emptyList(),
                    directoryEntries = emptyList(),
                    isBusy = true,
                    statusError = null
                )
            )
        }
        viewModelScope.launch {
            val token = withContext(Dispatchers.IO) { githubTokenStore.readDecryptedToken() }
            if (token.isNullOrBlank()) {
                setGitHubLiveError("Sign in to GitHub first.")
                return@launch
            }
            val cachedBranches = githubLiveCache.getBranches(repo.fullName)
            val branches = if (cachedBranches != null) {
                cachedBranches
            } else {
                val brRes = withContext(Dispatchers.IO) {
                    GitHubLiveContentsClient.listBranches(repo.owner, repo.name, repo.defaultBranch, token)
                }
                brRes.getOrElse { err ->
                    setGitHubLiveError(err.message ?: "Failed to load branches.")
                    return@launch
                }.also { githubLiveCache.putBranches(repo.fullName, it) }
            }
            val activeBranch = branches.firstOrNull { it.name == repo.defaultBranch }?.name
                ?: branches.firstOrNull()?.name
                ?: repo.defaultBranch

            _uiState.update { s ->
                s.copy(
                    githubLiveState = s.githubLiveState.copy(
                        branches = branches,
                        selectedBranch = activeBranch
                    )
                )
            }
            loadGitHubDirectory(path = "", forceRefresh = false)
        }
    }

    fun backToGitHubRepositories() {
        _uiState.update { s ->
            s.copy(
                githubLiveState = s.githubLiveState.copy(
                    selectedRepo = null,
                    branches = emptyList(),
                    selectedBranch = "",
                    currentDirPath = "",
                    directoryEntries = emptyList(),
                    statusError = null
                )
            )
        }
    }

    fun selectGitHubBranch(branchName: String) {
        _uiState.update { s ->
            s.copy(
                githubLiveState = s.githubLiveState.copy(
                    selectedBranch = branchName,
                    currentDirPath = "",
                    statusError = null
                )
            )
        }
        loadGitHubDirectory(path = "", forceRefresh = false)
    }

    fun createGitHubBranch(newBranchName: String, baseBranchName: String) {
        val live = _uiState.value.githubLiveState
        val repo = live.selectedRepo ?: return
        val baseSha = live.branches.firstOrNull { it.name == baseBranchName }?.commitSha
            ?: live.branches.firstOrNull()?.commitSha
            ?: run {
                setGitHubLiveError("Could not find base branch commit SHA.")
                return
            }
        viewModelScope.launch {
            val token = withContext(Dispatchers.IO) { githubTokenStore.readDecryptedToken() } ?: return@launch
            _uiState.update { s -> s.copy(githubLiveState = s.githubLiveState.copy(isBusy = true, statusError = null)) }
            val res = withContext(Dispatchers.IO) {
                GitHubLiveContentsClient.createBranch(
                    owner = repo.owner,
                    repo = repo.name,
                    newBranchName = newBranchName,
                    baseBranchSha = baseSha,
                    token = token
                )
            }
            res.onSuccess { created ->
                val updated = listOf(created) + _uiState.value.githubLiveState.branches.filterNot { it.name == created.name }
                githubLiveCache.putBranches(repo.fullName, updated)
                _uiState.update { s ->
                    s.copy(
                        githubLiveState = s.githubLiveState.copy(
                            isBusy = false,
                            branches = updated,
                            selectedBranch = created.name,
                            currentDirPath = "",
                            statusError = null
                        )
                    )
                }
                showMessage("Created branch '${created.name}' from $baseBranchName")
                loadGitHubDirectory(path = "", forceRefresh = true)
            }.onFailure { err ->
                setGitHubLiveError(err.message ?: "Failed to create branch.")
            }
        }
    }

    fun loadGitHubDirectory(path: String, forceRefresh: Boolean = false) {
        val live = _uiState.value.githubLiveState
        val repo = live.selectedRepo ?: return
        val branch = live.selectedBranch.ifBlank { repo.defaultBranch }
        val cleanPath = path.trim().trim('/')

        if (!forceRefresh) {
            githubLiveCache.getDirectory(repo.owner, repo.name, branch, cleanPath)?.let { cached ->
                _uiState.update { s ->
                    s.copy(
                        githubLiveState = s.githubLiveState.copy(
                            currentDirPath = cleanPath,
                            directoryEntries = cached,
                            isBusy = false,
                            statusError = null
                        )
                    )
                }
                return
            }
        }

        viewModelScope.launch {
            val token = withContext(Dispatchers.IO) { githubTokenStore.readDecryptedToken() }
            if (token.isNullOrBlank()) {
                setGitHubLiveError("Sign in to GitHub first.")
                return@launch
            }
            _uiState.update { s ->
                s.copy(githubLiveState = s.githubLiveState.copy(isBusy = true, currentDirPath = cleanPath, statusError = null))
            }
            val res = withContext(Dispatchers.IO) {
                GitHubLiveContentsClient.listDirectoryContents(repo.owner, repo.name, cleanPath, branch, token)
            }
            res.onSuccess { entries ->
                githubLiveCache.putDirectory(repo.owner, repo.name, branch, cleanPath, entries)
                _uiState.update { s ->
                    s.copy(
                        githubLiveState = s.githubLiveState.copy(
                            isBusy = false,
                            currentDirPath = cleanPath,
                            directoryEntries = entries,
                            statusError = null
                        )
                    )
                }
            }.onFailure { err ->
                setGitHubLiveError(err.message ?: "Failed to load directory.")
            }
        }
    }

    fun openRemoteGitHubFile(entry: GitHubContentEntry) {
        val live = _uiState.value.githubLiveState
        val repo = live.selectedRepo ?: return
        val branch = live.selectedBranch.ifBlank { repo.defaultBranch }
        viewModelScope.launch {
            val token = withContext(Dispatchers.IO) { githubTokenStore.readDecryptedToken() } ?: return@launch
            _uiState.update { s -> s.copy(githubLiveState = s.githubLiveState.copy(isBusy = true, statusError = null)) }
            val res = withContext(Dispatchers.IO) {
                GitHubLiveContentsClient.fetchFileContent(repo.owner, repo.name, entry.path, branch, token)
            }
            res.onSuccess { fileContent ->
                val origin = RemoteTabOrigin.GitHubRepoFile(
                    owner = fileContent.owner,
                    repo = fileContent.repo,
                    branch = fileContent.branch,
                    path = fileContent.path,
                    sha = fileContent.sha
                )
                openVirtualRemoteTab(
                    origin = origin,
                    fileName = fileContent.path.substringAfterLast('/'),
                    content = fileContent.contentText
                )
                _uiState.update { s ->
                    s.copy(
                        activeSheet = ActiveModalSheet.NONE,
                        githubLiveState = s.githubLiveState.copy(isBusy = false, statusError = null)
                    )
                }
                showMessage("Opened ${fileContent.path} (${origin.badgeLabel})")
            }.onFailure { err ->
                setGitHubLiveError(err.message ?: "Could not open remote file.")
            }
        }
    }

    fun createRemoteGitHubFile(fileName: String, initialContent: String) {
        val live = _uiState.value.githubLiveState
        val repo = live.selectedRepo ?: return
        val branch = live.selectedBranch.ifBlank { repo.defaultBranch }
        val cleanName = fileName.trim().trim('/')
        if (cleanName.isEmpty()) return
        val targetPath = if (live.currentDirPath.isBlank()) cleanName else "${live.currentDirPath}/$cleanName"

        viewModelScope.launch {
            val token = withContext(Dispatchers.IO) { githubTokenStore.readDecryptedToken() } ?: return@launch
            _uiState.update { s -> s.copy(githubLiveState = s.githubLiveState.copy(isBusy = true, statusError = null)) }
            val res = withContext(Dispatchers.IO) {
                GitHubLiveContentsClient.commitFileContent(
                    owner = repo.owner,
                    repo = repo.name,
                    path = targetPath,
                    branch = branch,
                    contentText = initialContent,
                    existingSha = null,
                    commitMessage = "Create $targetPath via PatchForge IDE",
                    token = token
                )
            }
            when (res) {
                is GitHubCommitResult.Success -> {
                    githubLiveCache.invalidateDirectory(repo.owner, repo.name, branch, live.currentDirPath)
                    showMessage("Created $targetPath on $branch")
                    loadGitHubDirectory(live.currentDirPath, forceRefresh = true)
                }
                is GitHubCommitResult.Conflict -> setGitHubLiveError(res.message)
                is GitHubCommitResult.Error -> setGitHubLiveError(res.message)
            }
        }
    }

    fun createRemoteGitHubFolder(folderName: String) {
        val cleanFolder = folderName.trim().trim('/')
        if (cleanFolder.isEmpty()) return
        createRemoteGitHubFile("$cleanFolder/.gitkeep", "")
    }

    fun uploadBinaryFileToGitHub(uri: Uri, fileName: String) {
        val live = _uiState.value.githubLiveState
        val repo = live.selectedRepo ?: return
        val branch = live.selectedBranch.ifBlank { repo.defaultBranch }
        val cleanName = fileName.trim().ifBlank { "upload.bin" }
        val targetPath = if (live.currentDirPath.isBlank()) cleanName else "${live.currentDirPath}/$cleanName"
        val existingSha = live.directoryEntries.firstOrNull { !it.isDirectory && it.path == targetPath }?.sha

        viewModelScope.launch {
            val token = withContext(Dispatchers.IO) { githubTokenStore.readDecryptedToken() } ?: return@launch
            _uiState.update { s -> s.copy(githubLiveState = s.githubLiveState.copy(isBusy = true, statusError = null)) }
            val bytes = withContext(Dispatchers.IO) {
                runCatching {
                    getApplication<Application>().contentResolver.openInputStream(uri)?.use { it.readBytes() }
                }.getOrNull()
            }
            if (bytes == null) {
                setGitHubLiveError("Could not read selected local file.")
                return@launch
            }
            if (bytes.size > 20 * 1024 * 1024) {
                setGitHubLiveError("Binary file exceeds 20 MB GitHub Contents API limit.")
                return@launch
            }
            val res = withContext(Dispatchers.IO) {
                GitHubLiveContentsClient.uploadBinaryFile(
                    owner = repo.owner,
                    repo = repo.name,
                    path = targetPath,
                    branch = branch,
                    bytes = bytes,
                    existingSha = existingSha,
                    commitMessage = "Upload $cleanName via PatchForge IDE",
                    token = token
                )
            }
            when (res) {
                is GitHubCommitResult.Success -> {
                    githubLiveCache.invalidateDirectory(repo.owner, repo.name, branch, live.currentDirPath)
                    showMessage("Uploaded $cleanName (${bytes.size / 1024} KB) to $branch")
                    loadGitHubDirectory(live.currentDirPath, forceRefresh = true)
                }
                is GitHubCommitResult.Conflict -> setGitHubLiveError(res.message)
                is GitHubCommitResult.Error -> setGitHubLiveError(res.message)
            }
        }
    }

    fun deleteRemoteGitHubFile(entry: GitHubContentEntry) {
        val live = _uiState.value.githubLiveState
        val repo = live.selectedRepo ?: return
        val branch = live.selectedBranch.ifBlank { repo.defaultBranch }
        viewModelScope.launch {
            val token = withContext(Dispatchers.IO) { githubTokenStore.readDecryptedToken() } ?: return@launch
            _uiState.update { s -> s.copy(githubLiveState = s.githubLiveState.copy(isBusy = true, statusError = null)) }
            val res = withContext(Dispatchers.IO) {
                GitHubLiveContentsClient.deleteRemoteFile(
                    owner = repo.owner,
                    repo = repo.name,
                    path = entry.path,
                    branch = branch,
                    sha = entry.sha,
                    commitMessage = "Delete ${entry.name} via PatchForge IDE",
                    token = token
                )
            }
            res.onSuccess { msg ->
                githubLiveCache.invalidateDirectory(repo.owner, repo.name, branch, live.currentDirPath)
                showMessage(msg)
                loadGitHubDirectory(live.currentDirPath, forceRefresh = true)
            }.onFailure { err ->
                setGitHubLiveError(err.message ?: "Failed to delete remote file.")
            }
        }
    }

    fun loadGitHubGists(forceRefresh: Boolean = false) {
        if (!forceRefresh) {
            githubLiveCache.gists?.let { cached ->
                _uiState.update { s ->
                    s.copy(githubLiveState = s.githubLiveState.copy(gists = cached, isBusy = false, statusError = null))
                }
                return
            }
        }
        viewModelScope.launch {
            val token = withContext(Dispatchers.IO) { githubTokenStore.readDecryptedToken() }
            if (token.isNullOrBlank()) {
                setGitHubLiveError("Sign in to GitHub first to manage Gists.")
                return@launch
            }
            _uiState.update { s -> s.copy(githubLiveState = s.githubLiveState.copy(isBusy = true, statusError = null)) }
            val res = withContext(Dispatchers.IO) { GitHubGistManager.listGists(token) }
            res.onSuccess { list ->
                githubLiveCache.gists = list
                _uiState.update { s ->
                    s.copy(githubLiveState = s.githubLiveState.copy(isBusy = false, gists = list, statusError = null))
                }
            }.onFailure { err ->
                setGitHubLiveError(err.message ?: "Failed to load Gists.")
            }
        }
    }

    fun openGitHubGistFile(gistId: String, fileName: String) {
        viewModelScope.launch {
            val token = withContext(Dispatchers.IO) { githubTokenStore.readDecryptedToken() } ?: return@launch
            _uiState.update { s -> s.copy(githubLiveState = s.githubLiveState.copy(isBusy = true, statusError = null)) }
            val res = withContext(Dispatchers.IO) { GitHubGistManager.fetchGist(gistId, token) }
            res.onSuccess { gist ->
                val targetFile = gist.files.firstOrNull { it.fileName == fileName }
                if (targetFile == null) {
                    setGitHubLiveError("File '$fileName' not found in Gist.")
                    return@onSuccess
                }
                val origin = RemoteTabOrigin.GitHubGistFileRef(
                    gistId = gist.id,
                    gistDescription = gist.description,
                    fileName = targetFile.fileName
                )
                openVirtualRemoteTab(origin, targetFile.fileName, targetFile.content)
                _uiState.update { s ->
                    s.copy(
                        activeSheet = ActiveModalSheet.NONE,
                        githubLiveState = s.githubLiveState.copy(isBusy = false, statusError = null)
                    )
                }
                showMessage("Opened Gist file ${targetFile.fileName}")
            }.onFailure { err ->
                setGitHubLiveError(err.message ?: "Could not open Gist.")
            }
        }
    }

    fun createGitHubGist(description: String, isPublic: Boolean, fileName: String, content: String) {
        viewModelScope.launch {
            val token = withContext(Dispatchers.IO) { githubTokenStore.readDecryptedToken() } ?: return@launch
            _uiState.update { s -> s.copy(githubLiveState = s.githubLiveState.copy(isBusy = true, statusError = null)) }
            val res = withContext(Dispatchers.IO) {
                GitHubGistManager.createGist(description, isPublic, fileName, content, token)
            }
            res.onSuccess { created ->
                githubLiveCache.gists = null
                showMessage("Created ${if (created.isPublic) "Public" else "Secret"} Gist (${created.id.take(8)})")
                loadGitHubGists(forceRefresh = true)
            }.onFailure { err ->
                setGitHubLiveError(err.message ?: "Failed to create Gist.")
            }
        }
    }

    fun addFileToGitHubGist(gistId: String, fileName: String, content: String) {
        viewModelScope.launch {
            val token = withContext(Dispatchers.IO) { githubTokenStore.readDecryptedToken() } ?: return@launch
            _uiState.update { s -> s.copy(githubLiveState = s.githubLiveState.copy(isBusy = true, statusError = null)) }
            val res = withContext(Dispatchers.IO) {
                GitHubGistManager.updateOrAddGistFile(gistId, fileName, content, null, token)
            }
            res.onSuccess {
                githubLiveCache.gists = null
                showMessage("Added '$fileName' to Gist")
                loadGitHubGists(forceRefresh = true)
            }.onFailure { err ->
                setGitHubLiveError(err.message ?: "Failed to add file to Gist.")
            }
        }
    }

    fun deleteGitHubGist(gistId: String) {
        viewModelScope.launch {
            val token = withContext(Dispatchers.IO) { githubTokenStore.readDecryptedToken() } ?: return@launch
            _uiState.update { s -> s.copy(githubLiveState = s.githubLiveState.copy(isBusy = true, statusError = null)) }
            val res = withContext(Dispatchers.IO) {
                GitHubGistManager.deleteGist(gistId = gistId, confirmedGistId = gistId, token = token)
            }
            res.onSuccess { msg ->
                githubLiveCache.gists = null
                showMessage(msg)
                loadGitHubGists(forceRefresh = true)
            }.onFailure { err ->
                setGitHubLiveError(err.message ?: "Failed to delete Gist.")
            }
        }
    }

    fun deleteGitHubGistFile(gistId: String, fileName: String) {
        viewModelScope.launch {
            val token = withContext(Dispatchers.IO) { githubTokenStore.readDecryptedToken() } ?: return@launch
            _uiState.update { s -> s.copy(githubLiveState = s.githubLiveState.copy(isBusy = true, statusError = null)) }
            val res = withContext(Dispatchers.IO) {
                GitHubGistManager.deleteGistFile(
                    gistId = gistId,
                    fileName = fileName,
                    confirmedFileName = fileName,
                    token = token
                )
            }
            res.onSuccess {
                githubLiveCache.gists = null
                showMessage("Deleted '$fileName' from Gist")
                loadGitHubGists(forceRefresh = true)
            }.onFailure { err ->
                setGitHubLiveError(err.message ?: "Failed to delete Gist file.")
            }
        }
    }

    private fun openVirtualRemoteTab(
        origin: RemoteTabOrigin,
        fileName: String,
        content: String
    ) {
        val tabKey = when (origin) {
            is RemoteTabOrigin.GitHubRepoFile -> origin.virtualTabKey
            is RemoteTabOrigin.GitHubGistFileRef -> origin.virtualTabKey
        }
        val lang = CodeLanguage.fromFileName(fileName)
        val newTab = OpenEditorTab(
            relativePath = tabKey,
            fileName = fileName,
            language = lang,
            content = content,
            savedContent = content,
            versionToken = nextVersionToken(),
            remoteOrigin = origin
        )
        _uiState.update { s ->
            val exists = s.openTabs.any { it.relativePath == tabKey }
            val updatedTabs = if (exists) {
                s.openTabs.map { if (it.relativePath == tabKey) newTab.copy(isPinned = it.isPinned) else it }
            } else {
                s.openTabs + newTab
            }
            val lines = content.count { it == '\n' } + 1
            s.copy(
                openTabs = updatedTabs,
                activeTabPath = tabKey,
                totalLines = lines,
                cursorLine = 1,
                cursorColumn = 1,
                largeFileFastMode = lines > LARGE_FILE_FAST_MODE_LINE_THRESHOLD
            )
        }
    }

    private fun handleSaveRemoteGitHubTab(tab: OpenEditorTab) {
        when (val origin = tab.remoteOrigin) {
            is RemoteTabOrigin.GitHubRepoFile -> {
                val ask = _uiState.value.githubLiveState.prefs.askForCommitMessage
                if (ask) {
                    _uiState.update {
                        it.copy(
                            pendingRemoteCommitPrompt = PendingRemoteCommitPrompt(
                                tabPath = tab.relativePath,
                                fileName = tab.fileName,
                                suggestedMessage = "Update ${tab.fileName} via PatchForge IDE"
                            )
                        )
                    }
                } else {
                    commitRemoteRepoTab(tab, customMessage = null)
                }
            }
            is RemoteTabOrigin.GitHubGistFileRef -> {
                saveRemoteGistTab(tab, origin)
            }
            null -> Unit
        }
    }

    fun confirmRemoteCommitMessage(message: String) {
        val prompt = _uiState.value.pendingRemoteCommitPrompt ?: return
        _uiState.update { it.copy(pendingRemoteCommitPrompt = null) }
        val tab = _uiState.value.openTabs.firstOrNull { it.relativePath == prompt.tabPath } ?: return
        commitRemoteRepoTab(tab, customMessage = message)
    }

    fun dismissRemoteCommitPrompt() {
        _uiState.update { it.copy(pendingRemoteCommitPrompt = null) }
    }

    private fun commitRemoteRepoTab(tab: OpenEditorTab, customMessage: String?) {
        val origin = tab.remoteOrigin as? RemoteTabOrigin.GitHubRepoFile ?: return
        val ask = _uiState.value.githubLiveState.prefs.askForCommitMessage
        val commitMsg = GitHubLiveContentsClient.buildCommitMessage(tab.fileName, customMessage, ask)

        viewModelScope.launch {
            val token = withContext(Dispatchers.IO) { githubTokenStore.readDecryptedToken() }
            if (token.isNullOrBlank()) {
                showMessage("Sign in to GitHub to commit remote changes.")
                return@launch
            }
            showMessage("Committing ${tab.fileName} to ${origin.owner}/${origin.repo}@${origin.branch}…")
            val result = withContext(Dispatchers.IO) {
                GitHubLiveContentsClient.commitFileContent(
                    owner = origin.owner,
                    repo = origin.repo,
                    path = origin.path,
                    branch = origin.branch,
                    contentText = tab.content,
                    existingSha = origin.sha,
                    commitMessage = commitMsg,
                    token = token
                )
            }
            when (result) {
                is GitHubCommitResult.Success -> {
                    val updatedOrigin = origin.copy(sha = result.newFileSha.ifBlank { origin.sha })
                    _uiState.update { s ->
                        s.copy(
                            openTabs = s.openTabs.map { t ->
                                if (t.relativePath == tab.relativePath) {
                                    t.copy(savedContent = tab.content, remoteOrigin = updatedOrigin)
                                } else t
                            }
                        )
                    }
                    showMessage("Committed ${tab.fileName} to ${origin.branch} (${result.commitSha.take(7)})")
                }
                is GitHubCommitResult.Conflict -> {
                    _uiState.update {
                        it.copy(
                            pendingRemoteConflictPrompt = PendingRemoteConflictPrompt(
                                tabPath = tab.relativePath,
                                fileName = tab.fileName,
                                owner = origin.owner,
                                repo = origin.repo,
                                branch = origin.branch,
                                path = origin.path,
                                message = result.message
                            )
                        )
                    }
                }
                is GitHubCommitResult.Error -> {
                    showMessage(result.message)
                }
            }
        }
    }

    fun reloadConflictingRemoteFile() {
        val conflict = _uiState.value.pendingRemoteConflictPrompt ?: return
        _uiState.update { it.copy(pendingRemoteConflictPrompt = null) }
        viewModelScope.launch {
            val token = withContext(Dispatchers.IO) { githubTokenStore.readDecryptedToken() } ?: return@launch
            val res = withContext(Dispatchers.IO) {
                GitHubLiveContentsClient.fetchFileContent(
                    conflict.owner, conflict.repo, conflict.path, conflict.branch, token
                )
            }
            res.onSuccess { latest ->
                val updatedOrigin = RemoteTabOrigin.GitHubRepoFile(
                    owner = latest.owner,
                    repo = latest.repo,
                    branch = latest.branch,
                    path = latest.path,
                    sha = latest.sha
                )
                _uiState.update { s ->
                    s.copy(
                        openTabs = s.openTabs.map { t ->
                            if (t.relativePath == conflict.tabPath) {
                                t.copy(
                                    content = latest.contentText,
                                    savedContent = latest.contentText,
                                    versionToken = nextVersionToken(),
                                    remoteOrigin = updatedOrigin
                                )
                            } else t
                        }
                    )
                }
                showMessage("Reloaded latest ${conflict.fileName} from GitHub")
            }.onFailure { err ->
                showMessage(err.message ?: "Failed to reload latest file from GitHub")
            }
        }
    }

    fun retryConflictingRemoteCommitWithLatestSha() {
        val conflict = _uiState.value.pendingRemoteConflictPrompt ?: return
        _uiState.update { it.copy(pendingRemoteConflictPrompt = null) }
        val tab = _uiState.value.openTabs.firstOrNull { it.relativePath == conflict.tabPath } ?: return
        viewModelScope.launch {
            val token = withContext(Dispatchers.IO) { githubTokenStore.readDecryptedToken() } ?: return@launch
            val latestRes = withContext(Dispatchers.IO) {
                GitHubLiveContentsClient.fetchFileContent(
                    conflict.owner, conflict.repo, conflict.path, conflict.branch, token
                )
            }
            latestRes.onSuccess { latest ->
                val refreshedOrigin = RemoteTabOrigin.GitHubRepoFile(
                    owner = latest.owner,
                    repo = latest.repo,
                    branch = latest.branch,
                    path = latest.path,
                    sha = latest.sha
                )
                val refreshedTab = tab.copy(remoteOrigin = refreshedOrigin)
                _uiState.update { s ->
                    s.copy(openTabs = s.openTabs.map { if (it.relativePath == tab.relativePath) refreshedTab else it })
                }
                commitRemoteRepoTab(refreshedTab, customMessage = "Update ${tab.fileName} (resolved conflict) via PatchForge IDE")
            }.onFailure { err ->
                showMessage(err.message ?: "Could not fetch latest SHA to retry commit.")
            }
        }
    }

    fun dismissRemoteConflictPrompt() {
        _uiState.update { it.copy(pendingRemoteConflictPrompt = null) }
    }

    private fun saveRemoteGistTab(tab: OpenEditorTab, origin: RemoteTabOrigin.GitHubGistFileRef) {
        viewModelScope.launch {
            val token = withContext(Dispatchers.IO) { githubTokenStore.readDecryptedToken() }
            if (token.isNullOrBlank()) {
                showMessage("Sign in to GitHub to save Gist changes.")
                return@launch
            }
            showMessage("Saving Gist file ${tab.fileName}…")
            val res = withContext(Dispatchers.IO) {
                GitHubGistManager.updateOrAddGistFile(
                    gistId = origin.gistId,
                    fileName = origin.fileName,
                    content = tab.content,
                    description = null,
                    token = token
                )
            }
            res.onSuccess {
                githubLiveCache.gists = null
                _uiState.update { s ->
                    s.copy(
                        openTabs = s.openTabs.map { t ->
                            if (t.relativePath == tab.relativePath) t.copy(savedContent = tab.content) else t
                        }
                    )
                }
                showMessage("Saved Gist file ${tab.fileName}")
            }.onFailure { err ->
                showMessage(err.message ?: "Failed to save Gist file")
            }
        }
    }

    private fun setGitHubLiveError(message: String) {
        _uiState.update { s ->
            s.copy(githubLiveState = s.githubLiveState.copy(isBusy = false, statusError = message))
        }
    }

    // === Stage 10: Acode-Style External Plugin Store & Sandboxed Runtime ===

    fun refreshInstalledExternalPlugins() {
        viewModelScope.launch {
            val activeThemeId = _uiState.value.externalPluginStoreState.activeThemePluginId
            val loaded = withContext(Dispatchers.IO) {
                val installed = externalPluginInstaller.listInstalledPlugins()
                var resolvedTheme: ExternalThemeTokens? = null
                val allSnippets = mutableListOf<ExternalSnippetItem>()
                val grammarsByExt = LinkedHashMap<String, ExternalGrammarSpec>()
                val grammarsByFilename = LinkedHashMap<String, ExternalGrammarSpec>()
                val allGrammars = mutableListOf<ExternalGrammarSpec>()

                for (plugin in installed) {
                    if (!plugin.enabled) continue
                    when (plugin.pluginType) {
                        ExternalPluginType.THEME -> {
                            if (plugin.id == activeThemeId) {
                                val raw = externalPluginInstaller.readPluginFileUtf8(plugin, plugin.manifest.entry)
                                if (raw != null) {
                                    resolvedTheme = ExternalThemeLoader.parseThemeJson(
                                        pluginId = plugin.id,
                                        fallbackName = plugin.manifest.name,
                                        rawJson = raw
                                    ).getOrNull()
                                }
                            }
                        }
                        ExternalPluginType.SNIPPETS -> {
                            val raw = externalPluginInstaller.readPluginFileUtf8(plugin, plugin.manifest.entry)
                            if (raw != null) {
                                ExternalSnippetLoader.parseSnippetsJson(
                                    pluginId = plugin.id,
                                    pluginName = plugin.manifest.name,
                                    rawJson = raw
                                ).getOrNull()?.let { allSnippets.addAll(it) }
                            }
                        }
                        ExternalPluginType.GRAMMAR, ExternalPluginType.GRAMMAR_PACK -> {
                            val specs = ExternalGrammarLoader.loadGrammarsFromPlugin(plugin) { rel ->
                                externalPluginInstaller.readPluginFileUtf8(plugin, rel)
                            }
                            for (spec in specs) {
                                allGrammars.add(spec)
                                spec.fileExtensions.forEach { ext -> grammarsByExt[ext.lowercase()] = spec }
                                spec.exactFilenames.forEach { fn ->
                                    grammarsByFilename[fn] = spec
                                    grammarsByFilename[fn.lowercase()] = spec
                                }
                            }
                        }
                        else -> Unit
                    }
                }
                Triple(installed, resolvedTheme, Triple(allSnippets, grammarsByExt, grammarsByFilename to allGrammars))
            }

            val (installed, themeTokens, rest) = loaded
            val (snippets, grammarsByExt, fnAndAll) = rest
            val (grammarsByFilename, allGrammars) = fnAndAll
            _uiState.update { s ->
                val effectiveThemeId = if (themeTokens != null) s.externalPluginStoreState.activeThemePluginId else null
                s.copy(
                    externalPluginStoreState = s.externalPluginStoreState.copy(
                        installedPlugins = installed,
                        activeThemePluginId = effectiveThemeId,
                        activeThemeTokens = themeTokens,
                        externalSnippets = snippets,
                        externalGrammarsByExt = grammarsByExt,
                        externalGrammarsByFilename = grammarsByFilename,
                        allExternalGrammars = allGrammars
                    )
                )
            }
        }
    }

    fun refreshExternalPluginRegistry() {
        val currentUrl = _uiState.value.externalPluginStoreState.registryUrl
        viewModelScope.launch {
            _uiState.update { s ->
                s.copy(
                    externalPluginStoreState = s.externalPluginStoreState.copy(
                        isRefreshingRegistry = true,
                        statusError = null
                    )
                )
            }
            val result = ExternalPluginRegistryClient.fetchCatalog(
                registryUrl = currentUrl,
                cacheFile = externalRegistryCacheFile
            )
            result.onSuccess { fetch ->
                _uiState.update { s ->
                    s.copy(
                        externalPluginStoreState = s.externalPluginStoreState.copy(
                            isRefreshingRegistry = false,
                            explorePlugins = fetch.catalog.plugins,
                            isUsingCachedRegistry = fetch.fromCache,
                            statusError = fetch.noticeMessage
                        )
                    )
                }
            }.onFailure { err ->
                _uiState.update { s ->
                    s.copy(
                        externalPluginStoreState = s.externalPluginStoreState.copy(
                            isRefreshingRegistry = false,
                            statusError = err.message ?: "Could not load external plugin registry."
                        )
                    )
                }
            }
        }
    }

    fun updateExternalPluginRegistryUrl(rawUrl: String) {
        val cleaned = rawUrl.trim().ifBlank { ExternalPluginRegistryClient.DEFAULT_REGISTRY_URL }
        val validationErr = ExternalPluginRegistryClient.validateTrustedHttpsUrl(cleaned)
        if (validationErr != null) {
            _uiState.update { s ->
                s.copy(externalPluginStoreState = s.externalPluginStoreState.copy(statusError = validationErr))
            }
            showMessage(validationErr)
            return
        }
        viewModelScope.launch {
            prefsStore.setExternalPluginRegistryUrl(cleaned)
            _uiState.update { s ->
                s.copy(
                    externalPluginStoreState = s.externalPluginStoreState.copy(
                        registryUrl = cleaned,
                        statusError = null
                    )
                )
            }
            refreshExternalPluginRegistry()
        }
    }

    fun installExternalPluginFromRegistry(entry: RegistryPluginEntry) {
        viewModelScope.launch {
            _uiState.update { s ->
                s.copy(
                    externalPluginStoreState = s.externalPluginStoreState.copy(
                        installingPluginId = entry.id,
                        installProgressPercent = 5,
                        statusError = null
                    )
                )
            }
            val res = externalPluginInstaller.installFromHttpsUrl(
                downloadUrl = entry.downloadUrl,
                expectedSha256 = entry.sha256,
                onProgressPercent = { pct ->
                    _uiState.update { s ->
                        s.copy(
                            externalPluginStoreState = s.externalPluginStoreState.copy(
                                installProgressPercent = pct
                            )
                        )
                    }
                }
            )
            res.onSuccess { installed ->
                _uiState.update { s ->
                    s.copy(
                        externalPluginStoreState = s.externalPluginStoreState.copy(
                            installingPluginId = null,
                            installProgressPercent = 0,
                            statusError = null
                        )
                    )
                }
                refreshInstalledExternalPlugins()
                showMessage("Installed plugin: ${installed.manifest.name} v${installed.manifest.version}")
                recordAlert("External Plugin Installed", installed.manifest.name, ActiveModalSheet.PLUGIN_STORE)
            }.onFailure { err ->
                val msg = err.message ?: "Failed to install ${entry.name}"
                _uiState.update { s ->
                    s.copy(
                        externalPluginStoreState = s.externalPluginStoreState.copy(
                            installingPluginId = null,
                            installProgressPercent = 0,
                            statusError = msg
                        )
                    )
                }
                showMessage(msg)
            }
        }
    }

    fun importExternalPluginZip(uri: Uri, displayName: String) {
        viewModelScope.launch {
            _uiState.update { s ->
                s.copy(
                    externalPluginStoreState = s.externalPluginStoreState.copy(
                        installingPluginId = "__local__",
                        statusError = null
                    )
                )
            }
            val res = withContext(Dispatchers.IO) {
                val stream = getApplication<Application>().contentResolver.openInputStream(uri)
                    ?: return@withContext Result.failure<InstalledExternalPlugin>(
                        IllegalStateException("Could not open selected ZIP file.")
                    )
                stream.use {
                    externalPluginInstaller.installFromZipStream(it, sourceLabel = "local:$displayName")
                }
            }
            res.onSuccess { installed ->
                _uiState.update { s ->
                    s.copy(
                        externalPluginStoreState = s.externalPluginStoreState.copy(
                            installingPluginId = null,
                            statusError = null
                        )
                    )
                }
                refreshInstalledExternalPlugins()
                showMessage("Imported offline plugin: ${installed.manifest.name} v${installed.manifest.version}")
                recordAlert("Offline Plugin Imported", installed.manifest.name, ActiveModalSheet.PLUGIN_STORE)
            }.onFailure { err ->
                val msg = err.message ?: "Plugin ZIP import failed."
                _uiState.update { s ->
                    s.copy(
                        externalPluginStoreState = s.externalPluginStoreState.copy(
                            installingPluginId = null,
                            statusError = msg
                        )
                    )
                }
                showMessage(msg)
            }
        }
    }

    fun toggleExternalPluginEnabled(pluginId: String, enabled: Boolean) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                externalPluginInstaller.setPluginEnabled(pluginId, enabled)
            }
            if (!enabled && _uiState.value.externalPluginStoreState.activeThemePluginId == pluginId) {
                prefsStore.setActiveExternalThemeId(null)
            }
            refreshInstalledExternalPlugins()
        }
    }

    fun uninstallExternalPlugin(pluginId: String) {
        viewModelScope.launch {
            val wasActiveTheme = _uiState.value.externalPluginStoreState.activeThemePluginId == pluginId
            withContext(Dispatchers.IO) {
                externalPluginInstaller.uninstallPlugin(pluginId)
            }
            if (wasActiveTheme) {
                prefsStore.setActiveExternalThemeId(null)
            }
            if (_uiState.value.externalPluginStoreState.activeWebToolPlugin?.id == pluginId) {
                dismissExternalWebToolPlugin()
            }
            refreshInstalledExternalPlugins()
            showMessage("Uninstalled plugin '$pluginId'")
        }
    }

    fun applyExternalThemePlugin(pluginId: String) {
        viewModelScope.launch {
            val plugin = _uiState.value.externalPluginStoreState.installedPlugins
                .firstOrNull { it.id == pluginId && it.pluginType == ExternalPluginType.THEME && it.enabled }
            if (plugin == null) {
                showMessage("Enable the theme plugin first.")
                return@launch
            }
            val parsed = withContext(Dispatchers.IO) {
                val raw = externalPluginInstaller.readPluginFileUtf8(plugin, plugin.manifest.entry)
                    ?: return@withContext Result.failure<ExternalThemeTokens>(IllegalStateException("Missing ${plugin.manifest.entry}"))
                ExternalThemeLoader.parseThemeJson(plugin.id, plugin.manifest.name, raw)
            }
            parsed.onSuccess { tokens ->
                prefsStore.setActiveExternalThemeId(plugin.id)
                _uiState.update { s ->
                    s.copy(
                        externalPluginStoreState = s.externalPluginStoreState.copy(
                            activeThemePluginId = plugin.id,
                            activeThemeTokens = tokens
                        )
                    )
                }
                showMessage("Applied editor theme: ${tokens.themeName}")
            }.onFailure { err ->
                showMessage(err.message ?: "Failed to parse theme.json")
            }
        }
    }

    fun resetToDefaultDeepObsidianTheme() {
        viewModelScope.launch {
            prefsStore.setActiveExternalThemeId(null)
            _uiState.update { s ->
                s.copy(
                    externalPluginStoreState = s.externalPluginStoreState.copy(
                        activeThemePluginId = null,
                        activeThemeTokens = null
                    )
                )
            }
            showMessage("Reset editor theme to Deep Obsidian Default")
        }
    }

    fun launchExternalWebToolPlugin(pluginId: String, autoRunFormatter: Boolean = false) {
        val plugin = _uiState.value.externalPluginStoreState.installedPlugins
            .firstOrNull {
                it.id == pluginId &&
                    (it.pluginType == ExternalPluginType.WEB_TOOL || it.pluginType == ExternalPluginType.ACODE_COMPAT) &&
                    it.enabled
            }
        if (plugin == null) {
            showMessage("Plugin '$pluginId' is not enabled.")
            return
        }
        _uiState.update { s ->
            s.copy(
                activeSheet = ActiveModalSheet.NONE,
                autoRunAcodeFormatter = autoRunFormatter,
                externalPluginStoreState = s.externalPluginStoreState.copy(activeWebToolPlugin = plugin)
            )
        }
    }

    fun dismissExternalWebToolPlugin() {
        _uiState.update { s ->
            s.copy(
                autoRunAcodeFormatter = false,
                externalPluginStoreState = s.externalPluginStoreState.copy(activeWebToolPlugin = null)
            )
        }
    }

    fun applyExternalWorkflowPlugin(plugin: InstalledExternalPlugin) {
        val project = _uiState.value.activeProject
        if (project == null) {
            showMessage("Open a local project before applying a workflow plugin.")
            return
        }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                val yaml = externalPluginInstaller.readPluginFileUtf8(plugin, plugin.manifest.entry)
                    ?: return@withContext Result.failure<String>(IllegalStateException("Missing ${plugin.manifest.entry}"))
                val targetRel = ".github/workflows/${plugin.id.replace('.', '_')}.yml"
                val root = File(project.rootPath)
                undoManager.applyBatch(
                    label = "Apply Workflow Plugin ${plugin.manifest.name}",
                    mutations = mapOf(targetRel to yaml),
                    readFileOrNull = { p -> runCatching { ZipWorkspaceManager.readFileUtf8(root, p) }.getOrNull() },
                    writeFileAtomic = { p, c -> ZipWorkspaceManager.writeFileAtomic(root, p, c) }
                )
                Result.success(targetRel)
            }
            res.onSuccess { targetRel ->
                refreshFileTree()
                _uiState.update { s ->
                    s.copy(
                        canUndo = undoManager.canUndo,
                        canRedo = undoManager.canRedo,
                        undoCount = undoManager.undoCount,
                        redoCount = undoManager.redoCount
                    )
                }
                showMessage("Applied workflow plugin to $targetRel (Atomic Undo ready)")
            }.onFailure { err ->
                showMessage(err.message ?: "Failed to apply workflow plugin.")
            }
        }
    }

    fun insertExternalPluginSnippet(snippet: ExternalSnippetItem) {
        val activeTab = _uiState.value.activeTab
        if (activeTab == null) {
            showMessage("Open a file in Sora Editor to insert a snippet.")
            return
        }
        if (activeTab.isReadOnly) {
            showMessage("Active tab is Read-Only.")
            return
        }
        val project = _uiState.value.activeProject
        val updatedContent = if (activeTab.content.isEmpty()) snippet.body else activeTab.content + "\n" + snippet.body
        if (project != null && activeTab.remoteOrigin == null) {
            viewModelScope.launch {
                val root = File(project.rootPath)
                withContext(Dispatchers.IO) {
                    undoManager.applyBatch(
                        label = "Insert Snippet: ${snippet.title}",
                        mutations = mapOf(activeTab.relativePath to updatedContent),
                        readFileOrNull = { p -> runCatching { ZipWorkspaceManager.readFileUtf8(root, p) }.getOrNull() },
                        writeFileAtomic = { p, c -> ZipWorkspaceManager.writeFileAtomic(root, p, c) }
                    )
                }
                _uiState.update { s ->
                    s.copy(
                        openTabs = s.openTabs.map { t ->
                            if (t.relativePath == activeTab.relativePath) {
                                t.copy(
                                    content = updatedContent,
                                    savedContent = updatedContent,
                                    versionToken = nextVersionToken()
                                )
                            } else t
                        },
                        canUndo = undoManager.canUndo,
                        canRedo = undoManager.canRedo,
                        undoCount = undoManager.undoCount,
                        redoCount = undoManager.redoCount
                    )
                }
                showMessage("Inserted snippet '${snippet.title}' (Atomic Undo ready)")
            }
        } else {
            insertSymbol("\n" + snippet.body)
            showMessage("Inserted snippet '${snippet.title}'")
        }
    }

    /**
     * Called by sandboxed `web_tool` plugins via `window.PatchForge.replaceActiveFileContent(newText)`
     * when `editor.write` permission is granted. Preserves Odia/Indic UTF-8 NFC + ZWJ/ZWNJ bytes
     * and records an Atomic Undo snapshot for local workspace files.
     */
    fun replaceActiveTabContentFromPluginBridge(newText: String): Boolean {
        val state = _uiState.value
        val activeTab = state.activeTab ?: return false
        if (activeTab.isReadOnly) return false
        val project = state.activeProject

        if (project != null && activeTab.remoteOrigin == null) {
            viewModelScope.launch {
                val root = File(project.rootPath)
                withContext(Dispatchers.IO) {
                    undoManager.applyBatch(
                        label = "Plugin Edit ${activeTab.fileName}",
                        mutations = mapOf(activeTab.relativePath to newText),
                        readFileOrNull = { p -> runCatching { ZipWorkspaceManager.readFileUtf8(root, p) }.getOrNull() },
                        writeFileAtomic = { p, c -> ZipWorkspaceManager.writeFileAtomic(root, p, c) }
                    )
                }
                _uiState.update { s ->
                    s.copy(
                        openTabs = s.openTabs.map { t ->
                            if (t.relativePath == activeTab.relativePath) {
                                t.copy(
                                    content = newText,
                                    savedContent = newText,
                                    versionToken = nextVersionToken()
                                )
                            } else t
                        },
                        canUndo = undoManager.canUndo,
                        canRedo = undoManager.canRedo,
                        undoCount = undoManager.undoCount,
                        redoCount = undoManager.redoCount
                    )
                }
            }
        } else {
            _uiState.update { s ->
                s.copy(
                    openTabs = s.openTabs.map { t ->
                        if (t.relativePath == activeTab.relativePath) {
                            t.copy(content = newText, versionToken = nextVersionToken())
                        } else t
                    }
                )
            }
        }
        return true
    }

    fun exportSamplePluginZipToUri(destUri: Uri, isThemeSample: Boolean) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = if (isThemeSample) {
                        externalPluginInstaller.buildSampleDraculaThemePluginZipBytes()
                    } else {
                        externalPluginInstaller.buildSampleJsonFormatterPluginZipBytes()
                    }
                    getApplication<Application>().contentResolver.openOutputStream(destUri)?.use { out ->
                        out.write(bytes)
                        out.flush()
                    } ?: error("Could not open destination file for sample plugin ZIP.")
                }
            }
            res.onSuccess {
                showMessage("Exported sample plugin ZIP — tap '+' in Plugin Store to import offline!")
            }.onFailure { err ->
                showMessage(err.message ?: "Failed to export sample plugin ZIP.")
            }
        }
    }

    fun exportAdditionalLanguageModesPackZipToUri(destUri: Uri) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = externalPluginInstaller.buildAdditionalLanguageModesPackZipBytes()
                    getApplication<Application>().contentResolver.openOutputStream(destUri)?.use { out ->
                        out.write(bytes)
                        out.flush()
                    } ?: error("Could not open destination file for Language Modes Pack ZIP.")
                }
            }
            res.onSuccess {
                showMessage("Exported 25+ Language Modes Pack ZIP — tap '+' in Plugin Store to import offline!")
            }.onFailure { err ->
                showMessage(err.message ?: "Failed to export Language Modes Pack ZIP.")
            }
        }
    }

    fun exportSampleAcodePluginZipToUri(destUri: Uri) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = externalPluginInstaller.buildSampleAcodeFormatterPluginZipBytes()
                    getApplication<Application>().contentResolver.openOutputStream(destUri)?.use { out ->
                        out.write(bytes)
                        out.flush()
                    } ?: error("Could not open destination file for Acode sample plugin ZIP.")
                }
            }
            res.onSuccess {
                showMessage("Exported Sample Acode-Format Plugin ZIP — tap '+' in Plugin Store to import offline!")
            }.onFailure { err ->
                showMessage(err.message ?: "Failed to export Acode sample plugin ZIP.")
            }
        }
    }

    // === Stage 11: Welcome Tab, Persisted Recent Files, Breadcrumb Browser SAF & Interactive Terminal ===

    private fun recordPersistedRecentFile(project: WorkspaceProject, relativePath: String) {
        viewModelScope.launch {
            val updated = RecentFilesManager.recordOpened(
                existing = _uiState.value.persistedRecentFiles,
                entry = RecentFileEntry(
                    projectId = project.id,
                    projectName = project.name,
                    relativePath = relativePath,
                    fileName = relativePath.substringAfterLast('/'),
                    openedAtEpochMs = System.currentTimeMillis()
                )
            )
            _uiState.update { it.copy(persistedRecentFiles = updated) }
            prefsStore.setRecentFilesJson(RecentFilesManager.serializeToJson(updated))
        }
    }

    fun openWelcomeTab() {
        val welcomeKey = "__patchforge_welcome__"
        val existing = _uiState.value.openTabs.firstOrNull { it.relativePath == welcomeKey }
        if (existing != null) {
            _uiState.update { it.copy(activeTabPath = welcomeKey) }
            return
        }
        val tab = OpenEditorTab(
            relativePath = welcomeKey,
            fileName = "Welcome",
            language = CodeLanguage.PLAIN,
            content = "",
            savedContent = "",
            tabKind = EditorTabKind.WELCOME
        )
        _uiState.update { state ->
            state.copy(
                openTabs = listOf(tab) + state.openTabs,
                activeTabPath = welcomeKey
            )
        }
        scheduleSessionPersist(immediate = false)
    }

    fun openRecentFileEntry(entry: RecentFileEntry) {
        val current = _uiState.value.activeProject
        if (current != null && current.id == entry.projectId) {
            openFile(entry.relativePath)
            return
        }
        val targetProject = _uiState.value.projects.firstOrNull { it.id == entry.projectId }
        if (targetProject == null) {
            showMessage("Workspace '${entry.projectName}' is no longer available.")
            return
        }
        viewModelScope.launch {
            flushDirtyTabsBeforeSwitchOrExit(saveIfAutosaveEnabled = _uiState.value.ideSettings.autosaveEnabled)
            loadProjectInternal(targetProject, openDefaultFile = false)
            openFile(entry.relativePath)
            scheduleSessionPersist(immediate = true)
        }
    }

    fun openOrCreateTerminalTab(forceNew: Boolean = false) {
        if (!forceNew) {
            val existing = _uiState.value.openTabs.firstOrNull { it.isTerminalTab }
            if (existing != null) {
                _uiState.update { it.copy(activeTabPath = existing.relativePath) }
                return
            }
        }
        val workDir = _uiState.value.activeProject?.rootPath?.let { File(it) } ?: workspacesRoot
        val extraBins = toolchainManager.collectExecutableBinDirs()
        val session = terminalSessionManager.createSession(
            workingDir = workDir,
            extraBinDirs = extraBins
        )
        val tabKey = "__terminal_${session.sessionId}__"
        val tab = OpenEditorTab(
            relativePath = tabKey,
            fileName = session.title,
            language = CodeLanguage.PLAIN,
            content = "",
            savedContent = "",
            tabKind = EditorTabKind.TERMINAL,
            terminalSessionId = session.sessionId
        )
        _uiState.update { state ->
            state.copy(
                openTabs = state.openTabs + tab,
                activeTabPath = tabKey,
                terminalSessions = state.terminalSessions + (session.sessionId to session)
            )
        }
    }

    fun sendTerminalCommand(sessionId: String, command: String) {
        val trimmed = command.trim()
        if (trimmed.isEmpty()) return
        val updatedHistory = terminalCommandHistory.record(trimmed)
        _uiState.update { it.copy(terminalCommandHistory = updatedHistory) }
        viewModelScope.launch {
            prefsStore.setTerminalHistoryJson(terminalCommandHistory.serializeToJson())
        }
        terminalSessionManager.sendCommand(sessionId, trimmed)
    }

    fun sendTerminalRawInput(sessionId: String, raw: String) {
        terminalSessionManager.sendRawInput(sessionId, raw)
    }

    fun terminalHistoryPrevious(currentDraft: String): String? =
        terminalCommandHistory.previous(currentDraft)

    fun terminalHistoryNext(): String? =
        terminalCommandHistory.next()

    fun interruptTerminalSession(sessionId: String) {
        terminalSessionManager.interruptSession(sessionId)
    }

    fun restartTerminalSession(sessionId: String) {
        terminalSessionManager.restartSession(sessionId)
    }

    fun clearTerminalSession(sessionId: String) {
        terminalSessionManager.clearOutput(sessionId)
    }

    fun extractTerminalLogsForGemini(sessionId: String): List<String> =
        terminalSessionManager.extractRecentLogs(sessionId)

    fun importSingleSafDocumentIntoWorkspace(uri: Uri, displayName: String) {
        val project = _uiState.value.activeProject ?: return
        val safeName = displayName.trim().replace('/', '_').replace('\\', '_').ifBlank { "imported_file.txt" }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = getApplication<Application>().contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: error("Could not read selected SAF document.")
                    val text = String(bytes, StandardCharsets.UTF_8)
                    val root = File(project.rootPath)
                    ZipWorkspaceManager.writeFileAtomic(root, safeName, text)
                    safeName
                }
            }
            result.onSuccess { relPath ->
                refreshFileTree()
                dismissSheet()
                openFile(relPath)
                showMessage("Imported $relPath into workspace")
            }.onFailure { err ->
                showMessage(err.message ?: "Failed to import SAF document.")
            }
        }
    }

    // ── Stage 12: Account & Hardware-Safe App Lock ────────────────────────────────────────

    fun openAccountAndSecuritySheet() {
        openGitHubLiveWorkspace(GitHubWorkspaceTab.ACCOUNT)
    }

    fun saveAppLockPin(rawPin: String) {
        val validated = AppLockCrypto.validatePinFormat(rawPin)
        if (validated.isFailure) {
            showMessage(validated.exceptionOrNull()?.message ?: "PIN must be 4 to 6 numeric digits.")
            return
        }
        val enableBio = _uiState.value.appLockConfig.useBiometricOrDeviceLock
        viewModelScope.launch {
            val saveRes = withContext(Dispatchers.Default) {
                appLockStore.savePinAndEnable(validated.getOrThrow(), enableBiometric = enableBio)
            }
            saveRes.onSuccess {
                hasUnlockedThisSession = true
                _uiState.update { it.copy(appLockError = null) }
                showMessage("App Lock PIN saved (PBKDF2 encrypted) & enabled")
            }.onFailure { err ->
                showMessage(err.message ?: "Failed to save App Lock PIN.")
            }
        }
    }

    fun setAppLockEnabled(enabled: Boolean) {
        val currentCfg = _uiState.value.appLockConfig
        if (enabled && !currentCfg.hasPinSet) {
            showMessage("Set a 4–6 digit PIN first to enable App Lock.")
            return
        }
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                appLockStore.setEnabled(enabled)
            }
            if (!enabled) {
                _uiState.update { it.copy(isAppLocked = false, appLockError = null) }
                showMessage("App Lock turned OFF")
            } else {
                hasUnlockedThisSession = true
                showMessage("App Lock turned ON")
            }
        }
    }

    fun setAppLockBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                appLockStore.setUseBiometricOrDeviceLock(enabled)
            }
            showMessage(if (enabled) "Biometric / Device Unlock enabled" else "Biometric / Device Unlock disabled")
        }
    }

    fun setAppLockTimeout(timeout: AppLockTimeout) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                appLockStore.setTimeout(timeout)
            }
            showMessage("Auto-lock timeout: ${timeout.labelEn}")
        }
    }

    fun lockAppNow() {
        val cfg = _uiState.value.appLockConfig
        if (!cfg.isEnabled || !cfg.hasPinSet) {
            showMessage("Enable App Lock and set a PIN first.")
            return
        }
        hasUnlockedThisSession = false
        _uiState.update {
            it.copy(
                activeSheet = ActiveModalSheet.NONE,
                isAppLocked = true,
                appLockError = null
            )
        }
    }

    fun submitAppLockPin(enteredPin: String) {
        val cfg = _uiState.value.appLockConfig
        val nowMs = System.currentTimeMillis()
        val lockedRemaining = AppLockCrypto.remainingLockoutSeconds(cfg.lockoutUntilEpochMs, nowMs)
        if (lockedRemaining > 0) {
            _uiState.update {
                it.copy(
                    appLockError = "ଦୟାକରି ${lockedRemaining}s ଅପେକ୍ଷା କରନ୍ତୁ • Wait ${lockedRemaining}s"
                )
            }
            return
        }
        viewModelScope.launch {
            val isMatch = withContext(Dispatchers.Default) {
                appLockStore.verifyStoredPin(enteredPin)
            }
            if (isMatch) {
                withContext(Dispatchers.IO) { appLockStore.resetFailedAttempts() }
                hasUnlockedThisSession = true
                backgroundedAtEpochMs = null
                _uiState.update { it.copy(isAppLocked = false, appLockError = null) }
            } else {
                val eval = AppLockCrypto.recordFailedAttempt(cfg.failedAttempts, nowMs)
                withContext(Dispatchers.IO) {
                    appLockStore.recordFailedAttemptsState(eval.nextFailedAttempts, eval.nextLockoutUntilEpochMs)
                }
                val triesLeft = (AppLockCrypto.MAX_FAILED_ATTEMPTS - eval.nextFailedAttempts).coerceAtLeast(0)
                val msg = if (eval.isLockedOut) {
                    "ଅଧିକ ଭୁଲ୍ ଚେଷ୍ଟା — ${eval.remainingLockoutSeconds}s ପାଇଁ ଲକ୍ ହେଲା • Locked for ${eval.remainingLockoutSeconds}s"
                } else {
                    "ଭୁଲ୍ PIN • Wrong PIN ($triesLeft tries left)"
                }
                _uiState.update { it.copy(appLockError = msg) }
            }
        }
    }

    fun onAppBiometricUnlockSuccess() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { appLockStore.resetFailedAttempts() }
            hasUnlockedThisSession = true
            backgroundedAtEpochMs = null
            _uiState.update { it.copy(isAppLocked = false, appLockError = null) }
        }
    }

    fun onAppBiometricError(message: String) {
        _uiState.update { it.copy(appLockError = message) }
    }

    fun resetAppLockPinAndSignOut() {
        cancelGitHubDeviceFlow()
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                githubTokenStore.signOutAccount()
                appLockStore.clearAllLockSettings()
            }
            githubLiveCache.clearAll()
            hasUnlockedThisSession = true
            backgroundedAtEpochMs = null
            _uiState.update { s ->
                s.copy(
                    isAppLocked = false,
                    appLockError = null,
                    githubLiveState = s.githubLiveState.copy(
                        activeTab = GitHubWorkspaceTab.ACCOUNT,
                        isBusy = false,
                        statusError = null,
                        repositories = emptyList(),
                        selectedRepo = null,
                        branches = emptyList(),
                        selectedBranch = "",
                        currentDirPath = "",
                        directoryEntries = emptyList(),
                        gists = emptyList(),
                        destructivePickerMode = GitHubDestructiveMode.NONE
                    )
                )
            }
            showMessage("App PIN cleared & GitHub signed out safely.")
        }
    }

    fun onAppBackgrounded(isStop: Boolean) {
        if (isStop) {
            onAppEnteredBackground()
        }
        autosaveJob?.cancel()
        draftBufferJob?.cancel()
        sessionPersistJob?.cancel()
        viewModelScope.launch {
            flushDirtyTabsBeforeSwitchOrExit(saveIfAutosaveEnabled = _uiState.value.ideSettings.autosaveEnabled)
            withContext(Dispatchers.IO) {
                persistSessionSnapshotNow()
            }
        }
    }

    fun onAppResumed() {
        onAppResumedFromBackground()
        viewModelScope.launch {
            pullSafUpdatesOnResume()
            refreshCleanOpenTabsFromDisk()
        }
    }

    fun onAppEnteredBackground() {
        if (_uiState.value.appLockConfig.isEnabled && !_uiState.value.isAppLocked) {
            backgroundedAtEpochMs = System.currentTimeMillis()
        }
    }

    fun onAppResumedFromBackground() {
        val cfg = _uiState.value.appLockConfig
        val bgAt = backgroundedAtEpochMs
        backgroundedAtEpochMs = null
        if (bgAt != null) {
            val shouldLock = AppLockCrypto.shouldAutoLockOnResume(
                lastBackgroundEpochMs = bgAt,
                nowEpochMs = System.currentTimeMillis(),
                config = cfg
            )
            if (shouldLock) {
                hasUnlockedThisSession = false
                _uiState.update { it.copy(isAppLocked = true, appLockError = null) }
            }
        }
    }

    private suspend fun flushDirtyTabsBeforeSwitchOrExit(saveIfAutosaveEnabled: Boolean) {
        val state = _uiState.value
        val project = state.activeProject ?: return
        val localDirtyTabs = state.openTabs.filter {
            it.isDirty && it.tabKind == EditorTabKind.CODE && !it.isReadOnly &&
                it.remoteOrigin == null && it.remoteServerOrigin == null
        }
        if (localDirtyTabs.isEmpty()) return
        if (saveIfAutosaveEnabled) {
            saveAllDirtyTabsInternal()
        } else {
            withContext(Dispatchers.IO) {
                for (tab in localDirtyTabs) {
                    sessionStore.writeDraft(project.rootPath, tab.relativePath, tab.content)
                }
            }
        }
    }

    private fun scheduleSessionPersist(immediate: Boolean) {
        if (!isSessionRestoredOrInitialized) return
        sessionPersistJob?.cancel()
        sessionPersistJob = viewModelScope.launch(Dispatchers.IO) {
            if (!immediate) {
                delay(400L)
            }
            persistSessionSnapshotNow()
        }
    }

    private fun persistSessionSnapshotNow() {
        if (!isSessionRestoredOrInitialized) return
        val state = _uiState.value
        val project = state.activeProject ?: return
        val activeDraftKeys = HashSet<String>()
        val tabSnapshots = state.openTabs.mapNotNull { tab ->
            if (tab.remoteOrigin != null || tab.remoteServerOrigin != null) {
                return@mapNotNull null
            }
            val draftKey = if (tab.isDirty && tab.tabKind == EditorTabKind.CODE) {
                sessionStore.computeDraftKey(project.rootPath, tab.relativePath).also {
                    activeDraftKeys.add(it)
                }
            } else {
                null
            }
            SessionTabSnapshot(
                relativePath = tab.relativePath,
                fileName = tab.fileName,
                cursorLine = tab.cursorLine.coerceAtLeast(1),
                cursorColumn = tab.cursorColumn.coerceAtLeast(1),
                isDirty = tab.isDirty,
                isPinned = tab.isPinned,
                isReadOnly = tab.isReadOnly,
                isWelcomeTab = tab.isWelcomeTab,
                isTerminalTab = tab.isTerminalTab,
                manualGrammarModeId = tab.manualGrammarModeId,
                isLanguageOverridden = tab.isLanguageOverridden,
                draftKey = draftKey
            )
        }
        val activePath = state.activeTabPath?.takeIf { ap ->
            tabSnapshots.any { it.relativePath == ap }
        } ?: tabSnapshots.lastOrNull()?.relativePath

        val snapshot = WorkspaceSessionSnapshot(
            schemaVersion = WorkspaceSessionSnapshot.CURRENT_SCHEMA_VERSION,
            activeProjectRootPath = project.rootPath,
            activeTabPath = activePath,
            openTabs = tabSnapshots,
            expandedFolderPaths = state.expandedFolders,
            savedAtMs = System.currentTimeMillis()
        )
        runCatching {
            sessionStore.saveSnapshot(snapshot)
            sessionStore.pruneUnusedDrafts(activeDraftKeys)
        }
    }

    private suspend fun refreshCleanOpenTabsFromDisk() {
        val state = _uiState.value
        val project = state.activeProject ?: return
        val root = File(project.rootPath)
        val cleanLocalCodeTabs = state.openTabs.filter {
            !it.isDirty && it.tabKind == EditorTabKind.CODE &&
                it.remoteOrigin == null && it.remoteServerOrigin == null
        }
        if (cleanLocalCodeTabs.isEmpty()) {
            refreshFileTree()
            return
        }
        val diskUpdates = withContext(Dispatchers.IO) {
            val map = HashMap<String, String>()
            for (tab in cleanLocalCodeTabs) {
                val file = File(root, tab.relativePath)
                if (file.exists() && file.isFile) {
                    val fresh = runCatching { ZipWorkspaceManager.readFileUtf8(root, tab.relativePath) }.getOrNull()
                    if (fresh != null && fresh != tab.savedContent) {
                        map[tab.relativePath] = fresh
                    }
                }
            }
            map
        }
        if (diskUpdates.isNotEmpty()) {
            _uiState.update { s ->
                s.copy(
                    openTabs = s.openTabs.map { tab ->
                        val updated = diskUpdates[tab.relativePath]
                        if (updated != null && !tab.isDirty) {
                            tab.copy(
                                content = updated,
                                savedContent = updated,
                                versionToken = nextVersionToken()
                            )
                        } else tab
                    }
                )
            }
        }
        refreshFileTree()
    }

    // ============================================================================================
    // Stage 12: HTML/JS & Markdown Previews, Smart Editor Extras, Custom Quick Bar & LSP Client
    // ============================================================================================

    fun openHtmlLivePreview() {
        val tab = _uiState.value.activeTab
        if (tab == null || !WorkspaceWebAssetResolver.isHtmlPath(tab.relativePath)) {
            showMessage("Open an .html or .htm file first to use HTML Live Preview.")
            return
        }
        openSheet(ActiveModalSheet.WEB_LIVE_PREVIEW)
    }

    fun openMarkdownPreview() {
        val tab = _uiState.value.activeTab
        if (tab == null || !WorkspaceWebAssetResolver.isMarkdownPath(tab.relativePath)) {
            showMessage("Open a .md or .markdown file first to use Markdown Preview.")
            return
        }
        openSheet(ActiveModalSheet.MARKDOWN_PREVIEW)
    }

    fun toggleRainbowBrackets() {
        val next = !_uiState.value.rainbowBracketsEnabled
        _uiState.update { it.copy(rainbowBracketsEnabled = next) }
        viewModelScope.launch { prefsStore.setRainbowBracketsEnabled(next) }
        scheduleSmartExtrasRefresh()
    }

    private fun scheduleSmartExtrasRefresh() {
        smartExtrasRequests.tryEmit(Unit)
    }

    private suspend fun recomputeSmartExtrasNow() {
        val state = _uiState.value
        val tab = state.activeTab
        if (tab == null || tab.tabKind != EditorTabKind.CODE) {
            _uiState.update {
                it.copy(
                    rainbowBracketAnalysis = com.example.patchforge.smarteditor.RainbowBracketAnalysis(),
                    detectedColorChips = emptyList()
                )
            }
            return
        }
        val content = tab.content
        val fastMode = state.largeFileFastMode
        val rainbowOn = state.rainbowBracketsEnabled
        val cursorOffset = computeCursorOffset(content, state.cursorLine, state.cursorColumn)

        val (rainbow, chips) = withContext(Dispatchers.Default) {
            val rb = if (rainbowOn) {
                EditorSmartExtrasEngine.analyzeRainbowBrackets(content, cursorOffset, fastMode)
            } else {
                com.example.patchforge.smarteditor.RainbowBracketAnalysis()
            }
            val colors = EditorSmartExtrasEngine.extractColorChips(content, fastMode)
            rb to colors
        }
        _uiState.update {
            it.copy(
                rainbowBracketAnalysis = rainbow,
                detectedColorChips = chips
            )
        }
    }

    fun openColorChipPicker(chip: DetectedColorChip) {
        _uiState.update { it.copy(pendingColorChipEdit = chip) }
    }

    fun dismissColorChipPicker() {
        _uiState.update { it.copy(pendingColorChipEdit = null) }
    }

    fun applyColorChipReplacement(chip: DetectedColorChip, r: Int, g: Int, b: Int) {
        val tab = _uiState.value.activeTab ?: return
        if (tab.isReadOnly) {
            showMessage("Tab is Read-Only. Disable Read-Only lock to replace colors.")
            dismissColorChipPicker()
            return
        }
        val updated = EditorSmartExtrasEngine.replaceColorChip(tab.content, chip, r, g, b)
        dismissColorChipPicker()
        if (updated == tab.content) return
        applyAtomicSingleTabMutation(tab, updated, "Replace color ${chip.token}")
    }

    fun expandEmmetAtCursor() {
        val tab = _uiState.value.activeTab
        if (tab == null || tab.tabKind != EditorTabKind.CODE) {
            showMessage("Open an HTML, XML, JSX, or TSX file to expand Emmet.")
            return
        }
        if (tab.isReadOnly) {
            showMessage("Tab is Read-Only. Unlock it to expand Emmet.")
            return
        }
        if (!EmmetExpander.isSupportedFile(tab.relativePath)) {
            showMessage("Emmet works in .html, .htm, .xml, .jsx, and .tsx files.")
            return
        }
        val offset = computeCursorOffset(tab.content, _uiState.value.cursorLine, _uiState.value.cursorColumn)
        val result = EmmetExpander.expandAtCursor(tab.content, offset, tab.relativePath)
        if (result == null) {
            showMessage("Place cursor right after an Emmet expression (e.g. !, div.card, ul>li*3).")
            return
        }
        applyAtomicSingleTabMutation(tab, result.updatedContent, "Emmet: ${result.abbreviation}")
    }

    fun requestRenameTagAtCursor() {
        val tab = _uiState.value.activeTab
        if (tab == null || tab.tabKind != EditorTabKind.CODE) {
            showMessage("Open an HTML or XML file to rename paired tags.")
            return
        }
        if (tab.isReadOnly) {
            showMessage("Tab is Read-Only. Unlock it to rename tags.")
            return
        }
        val offset = computeCursorOffset(tab.content, _uiState.value.cursorLine, _uiState.value.cursorColumn)
        val match = TagAutoRenameEngine.findPairedTagAtCursor(tab.content, offset)
        if (match == null) {
            showMessage("Place cursor on an opening/closing paired tag (void & self-closing tags skipped).")
            return
        }
        _uiState.update { it.copy(pendingTagRenameOldName = match.tagName) }
    }

    fun dismissTagRenameDialog() {
        _uiState.update { it.copy(pendingTagRenameOldName = null) }
    }

    fun confirmRenamePairedTag(newTagName: String) {
        val tab = _uiState.value.activeTab ?: return
        val offset = computeCursorOffset(tab.content, _uiState.value.cursorLine, _uiState.value.cursorColumn)
        val result = TagAutoRenameEngine.renamePairedTag(tab.content, offset, newTagName)
        dismissTagRenameDialog()
        if (result == null) {
            showMessage("Invalid tag name or no paired tag found at cursor.")
            return
        }
        if (result.updatedContent == tab.content) return
        applyAtomicSingleTabMutation(
            tab,
            result.updatedContent,
            "Rename tag <${result.oldTagName}> -> <${result.newTagName}>"
        )
    }

    private fun applyAtomicSingleTabMutation(tab: OpenEditorTab, newContent: String, undoLabel: String) {
        val project = _uiState.value.activeProject
        val newToken = nextVersionToken()
        if (project != null && tab.remoteOrigin == null) {
            val root = File(project.rootPath)
            viewModelScope.launch {
                withContext(Dispatchers.IO) {
                    undoManager.applyBatch(
                        label = undoLabel,
                        mutations = mapOf(tab.relativePath to newContent),
                        readFileOrNull = { p ->
                            runCatching { ZipWorkspaceManager.readFileUtf8(root, p) }.getOrNull()
                        },
                        writeFileAtomic = { p, c ->
                            ZipWorkspaceManager.writeFileAtomic(root, p, c)
                        }
                    )
                }
                _uiState.update { state ->
                    val updatedTabs = state.openTabs.map { t ->
                        if (t.relativePath == tab.relativePath) {
                            t.copy(content = newContent, savedContent = newContent, versionToken = newToken)
                        } else t
                    }
                    state.copy(
                        openTabs = updatedTabs,
                        canUndo = undoManager.canUndo,
                        canRedo = undoManager.canRedo,
                        undoCount = undoManager.undoCount,
                        redoCount = undoManager.redoCount
                    )
                }
                scheduleSmartExtrasRefresh()
                showMessage("$undoLabel (1-Tap Undo ready)")
            }
        } else {
            _uiState.update { state ->
                val updatedTabs = state.openTabs.map { t ->
                    if (t.relativePath == tab.relativePath) {
                        t.copy(content = newContent, versionToken = newToken)
                    } else t
                }
                state.copy(openTabs = updatedTabs)
            }
            scheduleSmartExtrasRefresh()
            showMessage(undoLabel)
        }
    }

    private fun computeCursorOffset(content: String, line1Based: Int, col1Based: Int): Int {
        if (content.isEmpty()) return 0
        var line = 1
        var idx = 0
        val targetLine = line1Based.coerceAtLeast(1)
        while (idx < content.length && line < targetLine) {
            if (content[idx] == '\n') line++
            idx++
        }
        val targetCol = (col1Based - 1).coerceAtLeast(0)
        var col = 0
        while (idx < content.length && content[idx] != '\n' && col < targetCol) {
            idx++
            col++
        }
        return idx.coerceIn(0, content.length)
    }

    // Customizable Quick Symbol Bar actions
    fun addQuickSymbolKey(pageIndex: Int, label: String, insertText: String) {
        val updated = QuickSymbolBarConfigStore.addCustomKey(_uiState.value.quickSymbolConfig, pageIndex, label, insertText)
        persistQuickSymbolConfig(updated)
    }

    fun removeQuickSymbolKey(pageIndex: Int, keyId: String) {
        val updated = QuickSymbolBarConfigStore.removeKey(_uiState.value.quickSymbolConfig, pageIndex, keyId)
        persistQuickSymbolConfig(updated)
    }

    fun moveQuickSymbolKey(pageIndex: Int, index: Int, delta: Int) {
        val updated = QuickSymbolBarConfigStore.moveKey(_uiState.value.quickSymbolConfig, pageIndex, index, delta)
        persistQuickSymbolConfig(updated)
    }

    fun applyQuickSymbolPreset(preset: QuickSymbolPreset) {
        val updated = QuickSymbolBarConfigStore.applyPreset(preset)
        persistQuickSymbolConfig(updated)
        showMessage("Applied Quick Bar preset: ${preset.displayName}")
    }

    fun resetQuickSymbolBarDefaults() {
        val updated = QuickSymbolBarConfigStore.resetToDefaults()
        persistQuickSymbolConfig(updated)
        showMessage("Quick Symbol Bar reset to defaults.")
    }

    private fun persistQuickSymbolConfig(config: com.example.patchforge.smarteditor.QuickSymbolBarConfig) {
        _uiState.update { it.copy(quickSymbolConfig = config) }
        viewModelScope.launch {
            prefsStore.setQuickSymbolConfigJson(QuickSymbolBarConfigStore.toJson(config))
        }
    }

    // Opt-In LSP Client actions
    fun updateLspConfig(config: LspServerConfig) {
        lspClientManager.updateConfig(config)
        viewModelScope.launch {
            prefsStore.setLspConfigJson(LspServerConfig.toJson(config))
        }
    }

    fun connectLspServer() {
        val root = _uiState.value.activeProject?.rootPath?.let { File(it) }
        lspClientManager.connect(root)
    }

    fun disconnectLspServer() {
        lspClientManager.disconnect()
        showMessage("Disconnected from LSP server.")
    }

    fun requestLspHoverAtCursor() {
        val tab = _uiState.value.activeTab ?: return
        val root = _uiState.value.activeProject?.rootPath?.let { File(it) } ?: return
        val file = File(root, tab.relativePath)
        lspClientManager.notifyDocumentOpened(file, _uiState.value.lspState.config.languageId, tab.content)
        lspClientManager.requestHover(file, _uiState.value.cursorLine, _uiState.value.cursorColumn)
    }

    fun requestLspCompletionsAtCursor() {
        val tab = _uiState.value.activeTab ?: return
        val root = _uiState.value.activeProject?.rootPath?.let { File(it) } ?: return
        val file = File(root, tab.relativePath)
        lspClientManager.notifyDocumentOpened(file, _uiState.value.lspState.config.languageId, tab.content)
        lspClientManager.requestCompletion(file, _uiState.value.cursorLine, _uiState.value.cursorColumn)
    }

    // === Stage 14: On-Demand Alpine Linux, Native FTP/FTPS/SFTP Client & Acode Formatter ===

    fun setupAlpineLinux() {
        val currentStage = _uiState.value.alpineState.stage
        if (currentStage == AlpineInstallStage.DOWNLOADING || currentStage == AlpineInstallStage.EXTRACTING) return
        _uiState.update {
            it.copy(
                alpineState = it.alpineState.copy(
                    stage = AlpineInstallStage.DOWNLOADING,
                    progressPercent = 2,
                    statusDetail = "Downloading official ARM64 alpine-minirootfs (~3.5 MB)...",
                    errorMessage = null
                )
            )
        }
        viewModelScope.launch {
            val res = alpineManager.setupAlpineFromHttps { stage, pct, detail ->
                _uiState.update { s ->
                    s.copy(
                        alpineState = s.alpineState.copy(
                            stage = stage,
                            progressPercent = pct,
                            statusDetail = detail
                        )
                    )
                }
            }
            res.onSuccess { updated ->
                _uiState.update { it.copy(alpineState = updated) }
                showMessage(updated.statusDetail)
            }.onFailure { err ->
                val inspected = withContext(Dispatchers.IO) { alpineManager.inspectState() }
                val clean = err.message ?: "Alpine Linux setup failed."
                _uiState.update {
                    it.copy(
                        alpineState = inspected.copy(
                            stage = AlpineInstallStage.ERROR,
                            errorMessage = clean
                        )
                    )
                }
                showMessage(clean)
            }
        }
    }

    fun openAlpineShellTab() {
        val workDir = _uiState.value.activeProject?.rootPath?.let { File(it) } ?: workspacesRoot
        val extraBins = toolchainManager.collectExecutableBinDirs()
        val plan = alpineManager.buildShellLaunchPlan(workDir)
        val session = terminalSessionManager.createSession(
            workingDir = workDir,
            extraBinDirs = extraBins,
            alpineLaunchPlan = plan
        )
        val tabKey = "__terminal_${session.sessionId}__"
        val tab = OpenEditorTab(
            relativePath = tabKey,
            fileName = if (plan.useProot) "Alpine Shell" else session.title,
            language = CodeLanguage.PLAIN,
            content = "",
            savedContent = "",
            tabKind = EditorTabKind.TERMINAL,
            terminalSessionId = session.sessionId
        )
        _uiState.update { state ->
            state.copy(
                openTabs = state.openTabs + tab,
                activeTabPath = tabKey,
                terminalSessions = state.terminalSessions + (session.sessionId to session)
            )
        }
    }

    fun uninstallAlpineLinux() {
        viewModelScope.launch {
            val updated = withContext(Dispatchers.IO) {
                alpineManager.uninstallAlpine()
                alpineManager.inspectState()
            }
            _uiState.update { it.copy(alpineState = updated) }
            showMessage("Alpine Linux environment uninstalled cleanly.")
        }
    }

    fun openRemoteServerSheet() {
        openSheet(ActiveModalSheet.REMOTE_SERVER)
        viewModelScope.launch {
            val profiles = runCatching { remoteServerProfileStore.loadProfiles() }.getOrDefault(emptyList())
            _uiState.update { s ->
                s.copy(remoteServerState = s.remoteServerState.copy(profiles = profiles, errorMessage = null))
            }
        }
    }

    fun saveRemoteServerProfile(
        existingId: String?,
        name: String,
        protocol: RemoteProtocol,
        host: String,
        port: Int,
        username: String,
        remoteRootPath: String,
        usePrivateKey: Boolean,
        password: String?,
        privateKeyPem: String?,
        passphrase: String?
    ) {
        viewModelScope.launch {
            val existingIds = _uiState.value.remoteServerState.profiles.map { it.id }.toSet()
            val id = existingId ?: RemoteServerValidation.generateSafeProfileId(name, existingIds)
            val profile = RemoteServerProfile(
                id = id,
                name = name,
                protocol = protocol,
                host = host,
                port = port,
                username = username,
                remoteRootPath = remoteRootPath,
                usePrivateKey = usePrivateKey
            )
            val updated = remoteServerProfileStore.saveProfile(profile, password, privateKeyPem, passphrase)
            _uiState.update { s ->
                s.copy(
                    remoteServerState = s.remoteServerState.copy(
                        profiles = updated,
                        statusMessage = "Saved '${profile.name}' (AES-256-GCM credentials).",
                        errorMessage = null
                    )
                )
            }
        }
    }

    fun deleteRemoteServerProfile(profileId: String) {
        viewModelScope.launch {
            val updated = remoteServerProfileStore.deleteProfile(profileId)
            _uiState.update { s ->
                val wasActive = s.remoteServerState.activeProfileId == profileId
                s.copy(
                    remoteServerState = s.remoteServerState.copy(
                        profiles = updated,
                        activeProfileId = if (wasActive) null else s.remoteServerState.activeProfileId,
                        entries = if (wasActive) emptyList() else s.remoteServerState.entries,
                        statusMessage = "Server profile removed and credentials wiped.",
                        errorMessage = null
                    )
                )
            }
        }
    }

    fun connectRemoteServerProfile(profileId: String) {
        val profile = _uiState.value.remoteServerState.profiles.firstOrNull { it.id == profileId } ?: return
        _uiState.update { s ->
            s.copy(
                remoteServerState = s.remoteServerState.copy(
                    activeProfileId = profile.id,
                    currentRemotePath = profile.remoteRootPath,
                    entries = emptyList(),
                    isLoading = true,
                    errorMessage = null,
                    statusMessage = "Connecting to ${profile.protocol.label}://${profile.host}:${profile.port}..."
                )
            )
        }
        browseRemoteServerDirectory(profile.remoteRootPath)
    }

    fun disconnectRemoteServer() {
        _uiState.update { s ->
            s.copy(
                remoteServerState = s.remoteServerState.copy(
                    activeProfileId = null,
                    entries = emptyList(),
                    isLoading = false,
                    statusMessage = null,
                    errorMessage = null
                )
            )
        }
    }

    fun browseRemoteServerDirectory(remotePath: String) {
        val profile = _uiState.value.remoteServerState.activeProfile ?: return
        val norm = RemoteServerValidation.normalizeRemotePath(remotePath)
        _uiState.update { s ->
            s.copy(remoteServerState = s.remoteServerState.copy(isLoading = true, errorMessage = null))
        }
        viewModelScope.launch {
            val creds = remoteServerProfileStore.readCredentials(profile)
            val res = remoteServerClient.listDirectory(profile, creds, norm)
            res.onSuccess { list ->
                _uiState.update { s ->
                    s.copy(
                        remoteServerState = s.remoteServerState.copy(
                            currentRemotePath = norm,
                            entries = list,
                            isLoading = false,
                            statusMessage = "Loaded ${list.size} item(s) in $norm",
                            errorMessage = null
                        )
                    )
                }
            }.onFailure { err ->
                _uiState.update { s ->
                    s.copy(
                        remoteServerState = s.remoteServerState.copy(
                            isLoading = false,
                            errorMessage = err.message ?: "Failed to list $norm"
                        )
                    )
                }
            }
        }
    }

    fun openRemoteServerFile(entry: RemoteFileEntry) {
        val profile = _uiState.value.remoteServerState.activeProfile ?: return
        _uiState.update { s ->
            s.copy(remoteServerState = s.remoteServerState.copy(isLoading = true, errorMessage = null))
        }
        viewModelScope.launch {
            val creds = remoteServerProfileStore.readCredentials(profile)
            val res = remoteServerClient.readTextFileUtf8(profile, creds, entry.fullPath)
            res.onSuccess { text ->
                val origin = RemoteServerFileOrigin(
                    profileId = profile.id,
                    profileName = profile.name,
                    protocol = profile.protocol,
                    host = profile.host,
                    remotePath = entry.fullPath
                )
                val tabKey = origin.syntheticTabKey
                val lang = CodeLanguage.fromFileName(entry.name)
                val newTab = OpenEditorTab(
                    relativePath = tabKey,
                    fileName = entry.name,
                    language = lang,
                    content = text,
                    savedContent = text,
                    versionToken = nextVersionToken(),
                    remoteServerOrigin = origin
                )
                _uiState.update { s ->
                    val filtered = s.openTabs.filterNot { it.relativePath == tabKey }
                    s.copy(
                        openTabs = filtered + newTab,
                        activeTabPath = tabKey,
                        activeSheet = ActiveModalSheet.NONE,
                        remoteServerState = s.remoteServerState.copy(isLoading = false, errorMessage = null)
                    )
                }
                showMessage("Opened ${origin.tabBadgeLabel}")
            }.onFailure { err ->
                _uiState.update { s ->
                    s.copy(
                        remoteServerState = s.remoteServerState.copy(
                            isLoading = false,
                            errorMessage = err.message ?: "Could not open ${entry.name}"
                        )
                    )
                }
            }
        }
    }

    private fun handleSaveRemoteServerTab(tab: OpenEditorTab) {
        val origin = tab.remoteServerOrigin ?: return
        val profile = _uiState.value.remoteServerState.profiles.firstOrNull { it.id == origin.profileId }
        if (profile == null) {
            showMessage("Server profile '${origin.profileName}' not found.")
            return
        }
        _uiState.update { s ->
            s.copy(remoteServerState = s.remoteServerState.copy(isSavingRemoteFile = true))
        }
        viewModelScope.launch {
            val creds = remoteServerProfileStore.readCredentials(profile)
            val res = remoteServerClient.writeTextFileUtf8(profile, creds, origin.remotePath, tab.content)
            res.onSuccess {
                _uiState.update { s ->
                    s.copy(
                        openTabs = s.openTabs.map { t ->
                            if (t.relativePath == tab.relativePath) t.copy(savedContent = tab.content) else t
                        },
                        remoteServerState = s.remoteServerState.copy(isSavingRemoteFile = false)
                    )
                }
                showMessage("Saved ${origin.tabBadgeLabel}")
            }.onFailure { err ->
                _uiState.update { s ->
                    s.copy(remoteServerState = s.remoteServerState.copy(isSavingRemoteFile = false))
                }
                showMessage("Remote save failed: ${err.message}")
            }
        }
    }

    fun createRemoteServerFile(fileName: String) {
        val profile = _uiState.value.remoteServerState.activeProfile ?: return
        val cleanName = fileName.trim().replace('/', '_').replace('\\', '_')
        if (cleanName.isEmpty()) return
        val targetPath = RemoteServerValidation.resolveChildPath(_uiState.value.remoteServerState.currentRemotePath, cleanName)
        viewModelScope.launch {
            val creds = remoteServerProfileStore.readCredentials(profile)
            val res = remoteServerClient.writeTextFileUtf8(profile, creds, targetPath, "")
            res.onSuccess {
                openRemoteServerFile(RemoteFileEntry(name = cleanName, fullPath = targetPath, isDirectory = false))
            }.onFailure { err ->
                _uiState.update { s ->
                    s.copy(remoteServerState = s.remoteServerState.copy(errorMessage = err.message))
                }
            }
        }
    }

    fun createRemoteServerFolder(folderName: String) {
        val profile = _uiState.value.remoteServerState.activeProfile ?: return
        val currentDir = _uiState.value.remoteServerState.currentRemotePath
        viewModelScope.launch {
            val creds = remoteServerProfileStore.readCredentials(profile)
            val res = remoteServerClient.createDirectory(profile, creds, currentDir, folderName)
            res.onSuccess {
                browseRemoteServerDirectory(currentDir)
            }.onFailure { err ->
                _uiState.update { s ->
                    s.copy(remoteServerState = s.remoteServerState.copy(errorMessage = err.message))
                }
            }
        }
    }

    fun uploadLocalFileToRemoteServer(relPath: String) {
        val profile = _uiState.value.remoteServerState.activeProfile ?: return
        val project = _uiState.value.activeProject ?: return
        val localFile = File(project.rootPath, relPath)
        val currentDir = _uiState.value.remoteServerState.currentRemotePath
        _uiState.update { s ->
            s.copy(remoteServerState = s.remoteServerState.copy(isLoading = true, errorMessage = null))
        }
        viewModelScope.launch {
            val creds = remoteServerProfileStore.readCredentials(profile)
            val res = remoteServerClient.uploadLocalFile(profile, creds, currentDir, localFile)
            res.onSuccess { uploadedPath ->
                showMessage("Uploaded to $uploadedPath")
                browseRemoteServerDirectory(currentDir)
            }.onFailure { err ->
                _uiState.update { s ->
                    s.copy(
                        remoteServerState = s.remoteServerState.copy(
                            isLoading = false,
                            errorMessage = err.message ?: "Upload failed"
                        )
                    )
                }
            }
        }
    }

    fun deleteRemoteServerEntry(entry: RemoteFileEntry) {
        val profile = _uiState.value.remoteServerState.activeProfile ?: return
        val currentDir = _uiState.value.remoteServerState.currentRemotePath
        viewModelScope.launch {
            val creds = remoteServerProfileStore.readCredentials(profile)
            val res = remoteServerClient.deleteEntry(profile, creds, entry)
            res.onSuccess {
                showMessage("Deleted ${entry.name}")
                browseRemoteServerDirectory(currentDir)
            }.onFailure { err ->
                _uiState.update { s ->
                    s.copy(remoteServerState = s.remoteServerState.copy(errorMessage = err.message))
                }
            }
        }
    }

    fun formatActiveFileWithAcodePlugin() {
        val acodePlugin = _uiState.value.externalPluginStoreState.installedPlugins
            .firstOrNull { it.enabled && it.pluginType == ExternalPluginType.ACODE_COMPAT }
        if (acodePlugin == null) {
            openSheet(ActiveModalSheet.PLUGIN_STORE)
            showMessage("Install or enable an Acode Compat plugin (try ⋮ > Export Sample Acode-Format Plugin ZIP).")
            return
        }
        launchExternalWebToolPlugin(acodePlugin.id, autoRunFormatter = true)
    }

    // ============================================================================================
    // Stage 15: Guided 4-Step 1-Click Test APK Wizard, Contextual Tips & Compose Wireframe Preview
    // ============================================================================================

    fun setShowStepByStepTips(enabled: Boolean) {
        _uiState.update { it.copy(showStepByStepTips = enabled) }
        viewModelScope.launch { prefsStore.setShowStepByStepTips(enabled) }
    }

    fun dismissContextualGuideBanner(id: ContextualBannerId) {
        _uiState.update { it.copy(dismissedGuideBanners = it.dismissedGuideBanners + id.storageKey) }
        viewModelScope.launch { prefsStore.dismissGuideBanner(id.storageKey) }
    }

    fun resetDismissedGuideBanners() {
        _uiState.update { it.copy(dismissedGuideBanners = emptySet(), showStepByStepTips = true) }
        viewModelScope.launch { prefsStore.resetDismissedGuideBanners() }
        showMessage("Restored all step-by-step guide tips")
    }

    fun openSmartPreviewForActiveTab() {
        when (_uiState.value.activeSmartPreviewTarget) {
            SmartPreviewTarget.XML_LAYOUT -> openXmlLayoutPreview()
            SmartPreviewTarget.HTML_WEB -> openHtmlLivePreview()
            SmartPreviewTarget.MARKDOWN -> openMarkdownPreview()
            SmartPreviewTarget.COMPOSE_WIREFRAME -> openComposeWireframePreview()
            SmartPreviewTarget.UNSUPPORTED ->
                showMessage("Open an XML layout, HTML, Markdown, or @Composable Kotlin file to preview.")
        }
    }

    fun openComposeWireframePreview(preferredComposableName: String? = null) {
        val tab = _uiState.value.activeTab
        if (tab == null || !SmartPreviewRouter.isComposableKotlinFile(tab.relativePath, tab.content)) {
            showMessage("Open a Kotlin file containing @Composable to preview its static wireframe.")
            return
        }
        val parsed = ComposeWireframeParser.parse(
            kotlinSource = tab.content,
            preferredComposableName = preferredComposableName
        )
        _uiState.update {
            it.copy(
                composeWireframeResult = parsed,
                activeSheet = ActiveModalSheet.COMPOSE_WIREFRAME_PREVIEW
            )
        }
    }

    fun openGuidedTestApkWizard() {
        val state = _uiState.value
        val hasAuth = state.githubConfig.hasTokenSaved || state.githubLiveState.prefs.account.isAuthenticated
        val username = state.githubLiveState.prefs.account.username.takeIf { it.isNotBlank() }
        val boundRepo = state.projectGitHubConfig.repoFullName.ifBlank { state.githubConfig.repoFullName }
        val isBound = boundRepo.contains("/")
        val suggestedSlug = GuidedTestApkStateMachine.suggestPrivateRepoSlug(state.activeProject?.name)
        val lastApk = state.buildConsole.lastResult?.takeIf {
            it.success && ApkInstallerHelper.isApkPath(it.outputArtifactPath)
        }
        val hasFailure = state.buildConsole.lastResult != null &&
            state.buildConsole.lastResult.success.not() &&
            !state.buildConsole.isRunning
        val initialStep = GuidedTestApkStateMachine.resolveInitialStep(
            hasGitHubAuth = hasAuth,
            isRepoBound = isBound,
            isBuildRunning = state.buildConsole.isRunning,
            hasBuildFailure = hasFailure,
            readyApkPath = lastApk?.outputArtifactPath
        )
        val (stages, progress) = GuidedTestApkStateMachine.mapBuildConsoleToStages(state.buildConsole)
        _uiState.update { s ->
            s.copy(
                guidedTestApkState = s.guidedTestApkState.copy(
                    currentStep = initialStep,
                    suggestedRepoName = suggestedSlug,
                    githubUsername = username,
                    isBoundToRepo = isBound,
                    boundRepoFullName = boundRepo,
                    boundBranch = state.projectGitHubConfig.branch.ifBlank { "main" },
                    stages = stages,
                    progressFraction = progress,
                    readyApkPath = lastApk?.outputArtifactPath,
                    readyApkSizeBytes = lastApk?.outputArtifactSizeBytes ?: 0L,
                    isRunning = state.buildConsole.isRunning,
                    isCancelling = state.buildConsole.isCancelling,
                    statusHint = null
                ),
                activeSheet = ActiveModalSheet.GUIDED_TEST_APK_WIZARD
            )
        }
    }

    fun selectGuidedWizardStep(step: GuidedWizardStep) {
        _uiState.update { s ->
            s.copy(guidedTestApkState = s.guidedTestApkState.copy(currentStep = step))
        }
    }

    fun connectGitHubPatFromGuidedWizard(rawPat: String) {
        val cleanPat = rawPat.trim()
        if (cleanPat.length < 10) {
            _uiState.update { s ->
                s.copy(guidedTestApkState = s.guidedTestApkState.copy(statusHint = "Paste a valid GitHub PAT (ghp_... or github_pat_...)."))
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { s ->
                s.copy(guidedTestApkState = s.guidedTestApkState.copy(isConnectingPat = true, statusHint = null))
            }
            val result = withContext(Dispatchers.IO) {
                GitHubAuthManager.validateTokenWithHealthCheck(cleanPat, GitHubAuthMethod.PAT)
            }
            result.onSuccess { profile ->
                withContext(Dispatchers.IO) {
                    githubTokenStore.saveAuthenticatedAccount(cleanPat, profile)
                }
                _uiState.update { s ->
                    s.copy(
                        guidedTestApkState = s.guidedTestApkState.copy(
                            isConnectingPat = false,
                            githubUsername = profile.username,
                            currentStep = GuidedWizardStep.STEP_2_REPO_BINDING,
                            statusHint = "Signed in as @${profile.username} (AES-256 encrypted)"
                        )
                    )
                }
                showMessage("Signed in to GitHub as @${profile.username}")
            }.onFailure { err ->
                _uiState.update { s ->
                    s.copy(
                        guidedTestApkState = s.guidedTestApkState.copy(
                            isConnectingPat = false,
                            statusHint = "GitHub PAT check failed: ${err.message ?: "Invalid token"}"
                        )
                    )
                }
            }
        }
    }

    fun confirmGuidedRepoAndStartBuild(repoNameOrSlug: String, branchInput: String) {
        val state = _uiState.value
        val project = state.activeProject ?: return
        if (!state.isOnline) {
            showMessage("Connect to the internet to run Cloud APK Builds.")
            return
        }
        val cleanInput = repoNameOrSlug.trim().ifBlank {
            GuidedTestApkStateMachine.suggestPrivateRepoSlug(project.name)
        }
        val cleanBranch = branchInput.trim().ifBlank { "main" }

        viewModelScope.launch {
            val token = withContext(Dispatchers.IO) { githubTokenStore.readDecryptedToken() }
            if (token.isNullOrBlank()) {
                _uiState.update { s ->
                    s.copy(
                        guidedTestApkState = s.guidedTestApkState.copy(
                            currentStep = GuidedWizardStep.STEP_1_GITHUB_LOGIN,
                            statusHint = "Sign in to GitHub first to create/sync your private repo."
                        )
                    )
                }
                return@launch
            }

            val resolvedFullRepo = if (cleanInput.contains("/")) {
                cleanInput
            } else {
                val knownUser = state.guidedTestApkState.githubUsername
                    ?: state.githubLiveState.prefs.account.username.takeIf { it.isNotBlank() }
                    ?: withContext(Dispatchers.IO) {
                        GitHubAuthManager.validateTokenWithHealthCheck(token, GitHubAuthMethod.PAT)
                            .getOrNull()?.username
                    }
                if (knownUser.isNullOrBlank()) {
                    _uiState.update { s ->
                        s.copy(
                            guidedTestApkState = s.guidedTestApkState.copy(
                                statusHint = "Enter full 'owner/repo' or reconnect your GitHub token."
                            )
                        )
                    }
                    return@launch
                }
                "$knownUser/$cleanInput"
            }

            val updatedCfg = state.projectGitHubConfig.copy(
                repoFullName = resolvedFullRepo,
                branch = cleanBranch,
                autoCreatePrivateRepo = true,
                defaultBuildMode = DefaultBuildMode.GITHUB,
                variant = "debug",
                format = "apk",
                targetSdk = state.projectGitHubConfig.targetSdk.coerceAtLeast(36),
                compileSdk = state.projectGitHubConfig.compileSdk.coerceAtLeast(36)
            )
            setSelectedBuildType(BuildType.DEBUG_APK)
            updateProjectGitHubConfig(updatedCfg)
            _uiState.update { s ->
                s.copy(
                    guidedTestApkState = s.guidedTestApkState.copy(
                        currentStep = GuidedWizardStep.STEP_3_LIVE_BUILD,
                        isBoundToRepo = true,
                        boundRepoFullName = resolvedFullRepo,
                        boundBranch = cleanBranch,
                        extractedFailure = null,
                        readyApkPath = null,
                        statusHint = "Syncing code + PNG icons & starting GitHub Actions…"
                    )
                )
            }
            launchGuidedCloudApkBuildInternal(project, updatedCfg, token)
        }
    }

    private fun launchGuidedCloudApkBuildInternal(
        project: WorkspaceProject,
        projCfg: ProjectGitHubConfig,
        token: String
    ) {
        cloudBuildJob?.cancel()
        val plugin = GitHubActionsBuildPlugin(
            configProvider = {
                GitHubActionsConfig(
                    repoFullName = projCfg.repoFullName,
                    branch = projCfg.branch,
                    workflowFile = projCfg.workflowFileName,
                    hasTokenSaved = true
                )
            },
            tokenProvider = { githubTokenStore.readDecryptedToken() },
            artifactsOutputDir = artifactsRoot
        )

        BuildSessionBus.startSession(
            pluginName = "Guided 1-Click Test APK",
            initialStage = "Syncing source, PNG icons & workflow to GitHub…"
        ) {
            cloudBuildJob?.cancel()
            BuildSessionBus.appendLog("WARNING: Guided Test APK build cancelled by user.")
            BuildSessionBus.finishSession(
                BuildPluginResult(success = false, summaryMessage = "Guided Test APK build cancelled")
            )
        }

        cloudBuildJob = viewModelScope.launch {
            saveAllDirtyTabsInternal()
            BuildSessionBus.updateStepProgress(1, 8, "Syncing Source & Icons to ${projCfg.repoFullName}")
            val synced = GitHubCiManager.syncWorkspaceAndWorkflowToGitHub(
                workspaceDir = File(project.rootPath),
                config = projCfg,
                token = token,
                onLog = { line -> BuildSessionBus.appendLog(line, project.rootPath, listOf(token)) }
            )
            if (!synced) {
                BuildSessionBus.finishSession(
                    BuildPluginResult(success = false, summaryMessage = "GitHub repository sync failed")
                )
                return@launch
            }
            BuildSessionBus.updateStepProgress(2, 8, "Dispatching patchforge-android-build.yml")
            val result = plugin.executeBuild(
                projectDir = File(project.rootPath),
                buildType = BuildType.DEBUG_APK,
                onLog = { line -> BuildSessionBus.appendLog(line, project.rootPath, listOf(token)) }
            )
            BuildSessionBus.finishSession(result)
        }
    }

    private fun syncGuidedTestApkFromConsole(consoleState: com.example.patchforge.plugin.local.BuildConsoleState) {
        val current = _uiState.value
        val (stages, progress) = GuidedTestApkStateMachine.mapBuildConsoleToStages(consoleState)
        val runUrl = if (!consoleState.activeGitHubRepo.isNullOrBlank() && consoleState.activeGitHubRunId != null) {
            GitHubCiManager.buildActionsRunWebUrl(consoleState.activeGitHubRepo, consoleState.activeGitHubRunId)
        } else current.guidedTestApkState.actionsRunUrl

        val res = consoleState.lastResult
        val isSuccessApk = !consoleState.isRunning && res != null && res.success &&
            ApkInstallerHelper.isApkPath(res.outputArtifactPath)
        val isFailed = !consoleState.isRunning && res != null && !res.success

        val failure = if (isFailed) {
            val rawLines = consoleState.logs.map { it.text }
                .ifEmpty { listOf(res.summaryMessage) }
            GradleBuildErrorExtractor.extract(
                rawLogLines = rawLines,
                projectName = current.activeProject?.name ?: "CodeForge Workspace",
                activeFilePath = current.activeTabPath,
                activeLine = current.cursorLine,
                buildMode = "Guided 1-Click Test APK (GitHub Actions)",
                targetSdk = current.releaseInfo?.targetSdk ?: current.projectGitHubConfig.targetSdk
            )
        } else if (consoleState.isRunning) {
            null
        } else {
            current.guidedTestApkState.extractedFailure
        }

        val nextStep = when {
            isSuccessApk && current.guidedTestApkState.currentStep == GuidedWizardStep.STEP_3_LIVE_BUILD ->
                GuidedWizardStep.STEP_4_INSTALL_RUN
            else -> current.guidedTestApkState.currentStep
        }

        _uiState.update { s ->
            s.copy(
                guidedTestApkState = s.guidedTestApkState.copy(
                    currentStep = nextStep,
                    stages = stages,
                    liveJobStepLabel = consoleState.currentStage,
                    progressFraction = progress,
                    actionsRunUrl = runUrl,
                    readyApkPath = if (isSuccessApk) res.outputArtifactPath else s.guidedTestApkState.readyApkPath,
                    readyApkSizeBytes = if (isSuccessApk) res.outputArtifactSizeBytes else s.guidedTestApkState.readyApkSizeBytes,
                    extractedFailure = failure,
                    isRunning = consoleState.isRunning,
                    isCancelling = consoleState.isCancelling
                )
            )
        }
    }

    // ── Stage 16: Theme Studio, Categorized Settings, Zero-Secret Backup, Folder & Recent Actions ──

    private fun persistIdeSettingsSnapshot(snapshot: IdeSettingsSnapshot) {
        viewModelScope.launch {
            prefsStore.setIdeSettingsJson(IdeSettingsBackupManager.exportToJson(snapshot))
        }
    }

    fun updateIdeSettings(updated: IdeSettingsSnapshot) {
        val sanitized = IdeSettingsBackupManager.sanitize(updated).first
        _uiState.update { s ->
            s.copy(
                ideSettings = sanitized,
                wordWrapEnabled = sanitized.wordWrap,
                rainbowBracketsEnabled = sanitized.rainbowBrackets,
                guideLanguage = sanitized.guideLanguage,
                showStepByStepTips = sanitized.showStepByStepTips
            )
        }
        viewModelScope.launch {
            prefsStore.setIdeSettingsJson(IdeSettingsBackupManager.exportToJson(sanitized))
            prefsStore.setGuideLanguage(sanitized.guideLanguage)
            prefsStore.setShowStepByStepTips(sanitized.showStepByStepTips)
            prefsStore.setRainbowBracketsEnabled(sanitized.rainbowBrackets)
        }
        scheduleSmartExtrasRefresh()
    }

    fun setAppThemePreset(themeId: String) {
        val preset = CodeForgeThemePresets.findById(themeId)
        updateIdeSettings(_uiState.value.ideSettings.copy(appThemeId = preset.id))
        showMessage("App theme: ${preset.displayName}")
    }

    fun setEditorThemePreset(themeId: String) {
        val preset = CodeForgeThemePresets.findById(themeId)
        updateIdeSettings(_uiState.value.ideSettings.copy(editorThemeId = preset.id))
        viewModelScope.launch {
            prefsStore.setActiveExternalThemeId(null)
        }
        showMessage("Editor theme: ${preset.displayName}")
    }

    fun setTerminalThemePreset(themeId: String) {
        val preset = CodeForgeThemePresets.findById(themeId)
        updateIdeSettings(_uiState.value.ideSettings.copy(terminalThemeId = preset.id))
        showMessage("Terminal theme: ${preset.displayName}")
    }

    fun syncAllThemesToPreset(themeId: String) {
        val preset = CodeForgeThemePresets.findById(themeId)
        updateIdeSettings(
            _uiState.value.ideSettings.copy(
                appThemeId = preset.id,
                editorThemeId = preset.id,
                terminalThemeId = preset.id
            )
        )
        viewModelScope.launch {
            prefsStore.setActiveExternalThemeId(null)
        }
        showMessage("Synced App, Editor & Terminal to ${preset.displayName}")
    }

    fun exportSettingsJsonToUri(destUri: Uri) {
        val snapshot = _uiState.value.ideSettings
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val json = IdeSettingsBackupManager.exportToJson(snapshot)
                    getApplication<Application>().contentResolver.openOutputStream(destUri)?.use { out ->
                        out.write(json.toByteArray(StandardCharsets.UTF_8))
                        out.flush()
                    } ?: error("Could not open destination file for settings backup.")
                }
            }
            result.onSuccess {
                showMessage("Backed up settings.json (0 secrets included)")
            }.onFailure { err ->
                showMessage(err.message ?: "Settings backup failed.")
            }
        }
    }

    fun importSettingsJsonFromUri(sourceUri: Uri) {
        viewModelScope.launch {
            val rawRes = withContext(Dispatchers.IO) {
                runCatching {
                    getApplication<Application>().contentResolver.openInputStream(sourceUri)?.use { input ->
                        input.readBytes().toString(StandardCharsets.UTF_8)
                    } ?: error("Could not read selected settings.json file.")
                }
            }
            rawRes.onSuccess { rawJson ->
                val importRes = applyEditedSettingsJson(rawJson)
                if (importRes is IdeSettingsImportResult.Error) {
                    showMessage(importRes.messageEn)
                }
            }.onFailure { err ->
                showMessage(err.message ?: "Failed to read settings.json.")
            }
        }
    }

    fun applyEditedSettingsJson(rawJson: String): IdeSettingsImportResult {
        val parsed = IdeSettingsBackupManager.importFromJson(rawJson)
        if (parsed is IdeSettingsImportResult.Success) {
            updateIdeSettings(parsed.snapshot)
            val warnSuffix = if (parsed.warnings.isNotEmpty()) {
                " (${parsed.warnings.size} fallback applied)"
            } else ""
            showMessage("Settings restored & applied$warnSuffix")
        }
        return parsed
    }

    fun restoreDefaultIdeSettings() {
        val defaults = IdeSettingsSnapshot()
        updateIdeSettings(defaults)
        viewModelScope.launch {
            prefsStore.setActiveExternalThemeId(null)
        }
        showMessage("Restored CodeForge IDE default settings (Deep Obsidian)")
    }

    fun openFolderInTerminal(folderRelativePath: String) {
        val projectRoot = _uiState.value.activeProject?.rootPath?.let { File(it) } ?: workspacesRoot
        val cleanRel = folderRelativePath.trim().trim('/')
        val candidate = if (cleanRel.isEmpty()) projectRoot else File(projectRoot, cleanRel)
        val canonicalRoot = runCatching { projectRoot.canonicalFile }.getOrDefault(projectRoot)
        val canonicalDir = runCatching { candidate.canonicalFile }.getOrDefault(projectRoot)
        val safeDir = if (canonicalDir.exists() && canonicalDir.isDirectory &&
            (canonicalDir.path == canonicalRoot.path || canonicalDir.path.startsWith(canonicalRoot.path + File.separator))
        ) canonicalDir else projectRoot

        val extraBins = toolchainManager.collectExecutableBinDirs()
        val session = terminalSessionManager.createSession(
            workingDir = safeDir,
            extraBinDirs = extraBins
        )
        val tabKey = "__terminal_${session.sessionId}__"
        val folderLabel = safeDir.name.ifBlank { "Terminal" }
        val tab = OpenEditorTab(
            relativePath = tabKey,
            fileName = "sh: $folderLabel",
            language = CodeLanguage.PLAIN,
            content = "",
            savedContent = "",
            tabKind = EditorTabKind.TERMINAL,
            terminalSessionId = session.sessionId
        )
        _uiState.update { state ->
            state.copy(
                openTabs = state.openTabs + tab,
                activeTabPath = tabKey,
                terminalSessions = state.terminalSessions + (session.sessionId to session)
            )
        }
        showMessage("Opened Terminal in ${if (cleanRel.isEmpty()) "/" else cleanRel}")
    }

    fun importSingleSafDocumentIntoFolder(folderRelativePath: String, uri: Uri, displayName: String) {
        val project = _uiState.value.activeProject ?: return
        val safeName = displayName.trim().replace('/', '_').replace('\\', '_').ifBlank { "imported_file.txt" }
        val cleanFolder = folderRelativePath.trim().trim('/')
        val targetRelPath = if (cleanFolder.isEmpty()) safeName else "$cleanFolder/$safeName"
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = getApplication<Application>().contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: error("Could not read selected file.")
                    val root = File(project.rootPath)
                    val dest = File(root, targetRelPath)
                    val canonicalRoot = root.canonicalFile
                    val canonicalDest = dest.canonicalFile
                    require(canonicalDest.path.startsWith(canonicalRoot.path + File.separator)) {
                        "Blocked path outside workspace."
                    }
                    canonicalDest.parentFile?.mkdirs()
                    canonicalDest.writeBytes(bytes)
                    targetRelPath
                }
            }
            result.onSuccess { relPath ->
                refreshFileTree()
                openFile(relPath)
                showMessage("Inserted $relPath")
            }.onFailure { err ->
                showMessage(err.message ?: "Failed to insert file into folder.")
            }
        }
    }

    private fun recordOpenedProjectInRecents(project: WorkspaceProject) {
        val updated = RecentFilesManager.recordProjectOpened(
            existing = _uiState.value.persistedRecentProjects,
            entry = RecentProjectEntry(
                projectId = project.id,
                projectName = project.name,
                rootPath = project.rootPath,
                openedAtEpochMs = System.currentTimeMillis()
            )
        )
        _uiState.update { it.copy(persistedRecentProjects = updated) }
        viewModelScope.launch {
            prefsStore.setRecentProjectsJson(RecentFilesManager.serializeProjectsToJson(updated))
        }
    }

    fun openRecentProjectEntry(entry: RecentProjectEntry) {
        val match = _uiState.value.projects.firstOrNull { it.id == entry.projectId }
        if (match != null) {
            loadProject(match, openDefaultFile = true)
            return
        }
        val dir = File(entry.rootPath)
        if (dir.exists() && dir.isDirectory) {
            val project = WorkspaceProject(
                id = entry.projectId,
                name = entry.projectName,
                rootPath = dir.absolutePath,
                initialApplicationId = initialAppIds[entry.projectId],
                fileCount = 0
            )
            loadProject(project, openDefaultFile = true)
        } else {
            removeRecentProjectEntry(entry)
            showMessage("Project '${entry.projectName}' was removed from disk.")
        }
    }

    fun removeRecentFileEntry(entry: RecentFileEntry) {
        val updated = RecentFilesManager.removeRecentFile(
            existing = _uiState.value.persistedRecentFiles,
            projectId = entry.projectId,
            relativePath = entry.relativePath
        )
        _uiState.update { it.copy(persistedRecentFiles = updated) }
        viewModelScope.launch {
            prefsStore.setRecentFilesJson(RecentFilesManager.serializeToJson(updated))
        }
    }

    fun clearAllRecentFiles() {
        val empty = RecentFilesManager.clearRecentFiles()
        _uiState.update { it.copy(persistedRecentFiles = empty) }
        viewModelScope.launch {
            prefsStore.setRecentFilesJson(RecentFilesManager.serializeToJson(empty))
        }
        showMessage("Cleared recent files")
    }

    fun removeRecentProjectEntry(entry: RecentProjectEntry) {
        val updated = RecentFilesManager.removeRecentProject(_uiState.value.persistedRecentProjects, entry.projectId)
        _uiState.update { it.copy(persistedRecentProjects = updated) }
        viewModelScope.launch {
            prefsStore.setRecentProjectsJson(RecentFilesManager.serializeProjectsToJson(updated))
        }
    }

    fun clearAllRecentProjects() {
        val empty = RecentFilesManager.clearRecentProjects()
        _uiState.update { it.copy(persistedRecentProjects = empty) }
        viewModelScope.launch {
            prefsStore.setRecentProjectsJson(RecentFilesManager.serializeProjectsToJson(empty))
        }
        showMessage("Cleared recent projects")
    }

    fun getActiveFileLastModifiedMs(): Long {
        val tab = _uiState.value.activeTab ?: return 0L
        if (tab.remoteOrigin != null || tab.remoteServerOrigin != null) return 0L
        val rootPath = _uiState.value.activeProject?.rootPath ?: return 0L
        val file = File(rootPath, tab.relativePath)
        return if (file.exists()) file.lastModified() else 0L
    }

    fun resolveActiveLocalFile(): File? {
        val tab = _uiState.value.activeTab ?: return null
        if (tab.tabKind != EditorTabKind.CODE || tab.remoteOrigin != null || tab.remoteServerOrigin != null) return null
        val rootPath = _uiState.value.activeProject?.rootPath ?: return null
        val file = File(rootPath, tab.relativePath)
        return if (file.exists() && file.isFile) file else null
    }

    // === Stage 18: AI Studio-Style GitHub Sync Panel, Visual Diff & Atomic Multi-File Push ===

    private fun loadGitHubSyncBindingForActiveProject() {
        val project = _uiState.value.activeProject ?: run {
            _uiState.update { it.copy(githubSyncState = GitHubSyncUiState()) }
            return
        }
        val filesDir = getApplication<Application>().filesDir
        viewModelScope.launch {
            val (saved, installedPresets, hasKeystore) = withContext(Dispatchers.IO) {
                Triple(
                    syncBindingStore.load(project.id),
                    GitHubWorkflowPresetEngine.detectInstalledPresets(File(project.rootPath)),
                    PlayStoreAutoSignManager.signingKeyFile(filesDir, project.id).let { it.exists() && it.length() > 0L }
                )
            }
            _uiState.update { state ->
                state.copy(
                    githubSyncState = GitHubSyncUiState(
                        binding = saved,
                        status = if (saved?.isConnected == true) GitHubSyncStatus.IN_SYNC else GitHubSyncStatus.DISCONNECTED,
                        installedCiPresets = installedPresets,
                        autoSignState = PlayStoreAutoSignUiState(hasKeystoreReady = hasKeystore)
                    )
                )
            }
        }
    }

    fun openGitHubSyncPanel(autoCheck: Boolean = true) {
        val project = _uiState.value.activeProject
        val filesDir = getApplication<Application>().filesDir
        _uiState.update { it.copy(activeSheet = ActiveModalSheet.GITHUB_SYNC) }
        viewModelScope.launch {
            if (project != null) {
                val (saved, installedPresets, hasKeystore) = withContext(Dispatchers.IO) {
                    Triple(
                        syncBindingStore.load(project.id),
                        GitHubWorkflowPresetEngine.detectInstalledPresets(File(project.rootPath)),
                        PlayStoreAutoSignManager.signingKeyFile(filesDir, project.id).let { it.exists() && it.length() > 0L }
                    )
                }
                _uiState.update { state ->
                    val current = state.githubSyncState
                    val resolvedBinding = current.binding?.takeIf { it.workspaceId == project.id } ?: saved
                    state.copy(
                        githubSyncState = current.copy(
                            binding = resolvedBinding,
                            status = if (resolvedBinding?.isConnected == true) {
                                if (current.status == GitHubSyncStatus.DISCONNECTED) GitHubSyncStatus.IN_SYNC else current.status
                            } else {
                                GitHubSyncStatus.DISCONNECTED
                            },
                            errorMessage = null,
                            installedCiPresets = installedPresets,
                            autoSignState = current.autoSignState.copy(hasKeystoreReady = hasKeystore)
                        )
                    )
                }
            }
            val s = _uiState.value
            if (autoCheck && s.isOnline && s.githubLiveState.prefs.account.isAuthenticated && s.githubSyncState.binding?.isConnected == true) {
                checkGitHubSyncStatus()
            }
        }
    }

    fun connectGitHubSyncRepo(owner: String, repo: String, branch: String) {
        val project = _uiState.value.activeProject ?: run {
            showMessage("Open a workspace before connecting a GitHub repository.")
            return
        }
        val cleanBranch = branch.trim().ifBlank { "main" }
        val newBinding = GitHubSyncBinding(
            workspaceId = project.id,
            owner = owner.trim(),
            repo = repo.trim(),
            branch = cleanBranch
        )
        viewModelScope.launch {
            withContext(Dispatchers.IO) { syncBindingStore.save(newBinding) }
            _uiState.update { state ->
                state.copy(
                    githubSyncState = GitHubSyncUiState(
                        binding = newBinding,
                        status = GitHubSyncStatus.CHECKING
                    )
                )
            }
            showMessage("Connected ${newBinding.fullName} ($cleanBranch)")
            refreshProjectHubCards()
            if (_uiState.value.isOnline) {
                checkGitHubSyncStatus()
            }
        }
    }

    fun createAndConnectPrivateSyncRepo(repoName: String) {
        val project = _uiState.value.activeProject ?: return
        if (!_uiState.value.isOnline) {
            showMessage("Connect to the internet to create a GitHub repository.")
            return
        }
        viewModelScope.launch {
            val token = withContext(Dispatchers.IO) { githubTokenStore.readDecryptedToken() }
            if (token.isNullOrBlank()) {
                showMessage("Sign in to GitHub first.")
                return@launch
            }
            _uiState.update {
                it.copy(
                    githubSyncState = it.githubSyncState.copy(
                        status = GitHubSyncStatus.CHECKING,
                        progressLabel = "Creating private repository '$repoName'...",
                        progressFraction = 0.35f,
                        errorMessage = null
                    )
                )
            }
            val createRes = withContext(Dispatchers.IO) {
                GitHubAtomicSyncClient.createPrivateRepository(token, repoName)
            }
            createRes.onSuccess { repoItem ->
                val binding = GitHubSyncBinding(
                    workspaceId = project.id,
                    owner = repoItem.owner,
                    repo = repoItem.name,
                    branch = repoItem.defaultBranch.ifBlank { "main" }
                )
                withContext(Dispatchers.IO) { syncBindingStore.save(binding) }
                _uiState.update {
                    it.copy(
                        githubSyncState = GitHubSyncUiState(
                            binding = binding,
                            status = GitHubSyncStatus.CHECKING
                        )
                    )
                }
                showMessage("Created private repo ${repoItem.fullName}")
                refreshProjectHubCards()
                checkGitHubSyncStatus()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        githubSyncState = it.githubSyncState.copy(
                            status = GitHubSyncStatus.ERROR,
                            progressLabel = "",
                            progressFraction = 0f,
                            errorMessage = err.message ?: "Failed to create repository."
                        )
                    )
                }
            }
        }
    }

    fun disconnectGitHubSyncRepo() {
        val project = _uiState.value.activeProject ?: return
        githubPushSuccessHoldJob?.cancel()
        githubPushSuccessHoldJob = null
        viewModelScope.launch {
            withContext(Dispatchers.IO) { syncBindingStore.delete(project.id) }
            _uiState.update { it.copy(githubSyncState = GitHubSyncUiState(status = GitHubSyncStatus.DISCONNECTED)) }
            showMessage("Disconnected GitHub repository from this workspace (GitHub repo untouched)")
            refreshProjectHubCards()
        }
    }

    fun checkGitHubSyncStatus() {
        val state = _uiState.value
        val project = state.activeProject ?: return
        val binding = state.githubSyncState.binding?.takeIf { it.isConnected } ?: return
        if (!state.isOnline) {
            _uiState.update {
                it.copy(
                    githubSyncState = it.githubSyncState.copy(
                        errorMessage = "Offline — connect to the internet to check GitHub sync status."
                    )
                )
            }
            return
        }
        githubPushSuccessHoldJob?.cancel()
        githubPushSuccessHoldJob = null
        viewModelScope.launch {
            saveAllDirtyTabsInternal()
            val token = withContext(Dispatchers.IO) { githubTokenStore.readDecryptedToken() }
            if (token.isNullOrBlank()) {
                _uiState.update {
                    it.copy(
                        githubSyncState = it.githubSyncState.copy(
                            status = GitHubSyncStatus.ERROR,
                            pushPhase = GitHubPushPhase.IDLE,
                            pushStepDetail = "",
                            errorMessage = "GitHub token missing — sign in to your GitHub account."
                        )
                    )
                }
                return@launch
            }
            _uiState.update {
                it.copy(
                    githubSyncState = it.githubSyncState.copy(
                        status = GitHubSyncStatus.CHECKING,
                        pushPhase = GitHubPushPhase.IDLE,
                        pushStepDetail = "",
                        progressLabel = "Fetching remote branch state (${binding.branch})...",
                        progressFraction = 0.15f,
                        errorMessage = null
                    )
                )
            }
            val result = withContext(Dispatchers.IO) {
                GitHubAtomicSyncClient.checkSyncStatus(
                    token = token,
                    binding = binding,
                    workspaceDir = File(project.rootPath),
                    onProgress = { label, fraction ->
                        _uiState.update { s ->
                            s.copy(
                                githubSyncState = s.githubSyncState.copy(
                                    progressLabel = label,
                                    progressFraction = fraction
                                )
                            )
                        }
                    }
                )
            }
            val refreshedBinding = if (result.status == GitHubSyncStatus.IN_SYNC && result.remoteHeadCommitSha.isNotBlank()) {
                binding.copy(
                    lastSyncedCommitSha = result.remoteHeadCommitSha,
                    lastSyncedTreeSha = result.remoteBaseTreeSha,
                    lastSyncedTimestampMs = if (binding.lastSyncedTimestampMs > 0L) binding.lastSyncedTimestampMs else System.currentTimeMillis(),
                    lastSyncedFileShas = result.remoteFileShas
                ).also { b -> withContext(Dispatchers.IO) { syncBindingStore.save(b) } }
            } else {
                binding
            }
            _uiState.update { s ->
                s.copy(
                    githubSyncState = s.githubSyncState.copy(
                        binding = refreshedBinding,
                        status = result.status,
                        changes = result.changes,
                        skippedOversizedFiles = result.skippedOversizedFiles,
                        remoteHeadCommitSha = result.remoteHeadCommitSha,
                        remoteBaseTreeSha = result.remoteBaseTreeSha,
                        progressLabel = "",
                        progressFraction = 0f,
                        pushPhase = GitHubPushPhase.IDLE,
                        pushStepDetail = "",
                        errorMessage = result.errorMessage
                    )
                )
            }
        }
    }

    fun updateGitHubSyncCommitMessage(message: String) {
        _uiState.update { s ->
            s.copy(githubSyncState = s.githubSyncState.copy(commitMessage = message))
        }
    }

    fun toggleGitHubSyncFileSelected(relativePath: String) {
        _uiState.update { s ->
            val updated = s.githubSyncState.changes.map { ch ->
                if (ch.relativePath == relativePath) ch.copy(selected = !ch.selected) else ch
            }
            s.copy(githubSyncState = s.githubSyncState.copy(changes = updated))
        }
    }

    fun openGitHubSyncFileDiff(change: GitHubSyncFileChange) {
        val state = _uiState.value
        val project = state.activeProject ?: return
        val binding = state.githubSyncState.binding?.takeIf { it.isConnected } ?: return
        _uiState.update { s ->
            s.copy(
                githubSyncState = s.githubSyncState.copy(
                    activeDiffPreview = GitHubSyncDiffPreviewState(
                        fileChange = change,
                        isLoading = true,
                        lastSyncedTimestampMs = binding.lastSyncedTimestampMs
                    )
                )
            )
        }
        viewModelScope.launch {
            val preview = withContext(Dispatchers.IO) {
                if (change.isBinary) {
                    return@withContext GitHubSyncDiffPreviewState(
                        fileChange = change,
                        isLoading = false,
                        diffResult = GitHubSyncDiffEngine.computeDiff(null, null, isBinary = true),
                        lastSyncedTimestampMs = binding.lastSyncedTimestampMs
                    )
                }
                val localText = if (change.changeType == GitHubSyncChangeType.DELETED) {
                    null
                } else {
                    val f = File(project.rootPath, change.relativePath)
                    if (f.exists() && f.isFile) runCatching { f.readText(StandardCharsets.UTF_8) }.getOrNull() else null
                }
                val remoteText = if (change.changeType == GitHubSyncChangeType.ADDED || change.remoteSha.isNullOrBlank()) {
                    null
                } else {
                    val token = githubTokenStore.readDecryptedToken()
                    if (token.isNullOrBlank()) {
                        return@withContext GitHubSyncDiffPreviewState(
                            fileChange = change,
                            isLoading = false,
                            errorMessage = "GitHub token unavailable to load remote version.",
                            lastSyncedTimestampMs = binding.lastSyncedTimestampMs
                        )
                    }
                    val fetched = GitHubAtomicSyncClient.fetchBlobText(
                        token = token,
                        owner = binding.owner,
                        repo = binding.repo,
                        blobSha = change.remoteSha
                    )
                    fetched.getOrElse { err ->
                        return@withContext GitHubSyncDiffPreviewState(
                            fileChange = change,
                            isLoading = false,
                            errorMessage = err.message ?: "Could not load remote file for diff.",
                            lastSyncedTimestampMs = binding.lastSyncedTimestampMs
                        )
                    }
                }
                GitHubSyncDiffPreviewState(
                    fileChange = change,
                    isLoading = false,
                    diffResult = GitHubSyncDiffEngine.computeDiff(remoteText, localText, isBinary = false),
                    lastSyncedTimestampMs = binding.lastSyncedTimestampMs
                )
            }
            _uiState.update { s ->
                s.copy(githubSyncState = s.githubSyncState.copy(activeDiffPreview = preview))
            }
        }
    }

    fun dismissGitHubSyncFileDiff() {
        _uiState.update { s ->
            s.copy(githubSyncState = s.githubSyncState.copy(activeDiffPreview = null))
        }
    }

    fun dismissGitHubPushSuccess() {
        githubPushSuccessHoldJob?.cancel()
        githubPushSuccessHoldJob = null
        _uiState.update { s ->
            val current = s.githubSyncState
            if (current.pushPhase == GitHubPushPhase.SUCCESSFULLY_PUSHED) {
                val targetStatus = if (current.changes.isEmpty()) {
                    GitHubSyncStatus.IN_SYNC
                } else {
                    GitHubSyncStatus.AHEAD_READY_TO_PUSH
                }
                s.copy(
                    githubSyncState = current.copy(
                        status = targetStatus,
                        pushPhase = GitHubPushPhase.IDLE,
                        pushStepDetail = "",
                        progressLabel = "",
                        progressFraction = 0f
                    )
                )
            } else {
                s
            }
        }
    }

    fun pushGitHubSyncChangesAtomically() {
        val state = _uiState.value
        val project = state.activeProject ?: return
        val binding = state.githubSyncState.binding?.takeIf { it.isConnected } ?: return
        val selected = state.githubSyncState.changes.filter { it.selected }
        if (selected.isEmpty()) {
            showMessage("Select at least one changed file to push.")
            return
        }
        githubPushSuccessHoldJob?.cancel()
        githubPushSuccessHoldJob = null
        viewModelScope.launch {
            saveAllDirtyTabsInternal()
            val token = withContext(Dispatchers.IO) { githubTokenStore.readDecryptedToken() }
            if (token.isNullOrBlank()) {
                showMessage("Sign in to GitHub before pushing.")
                return@launch
            }
            _uiState.update { s ->
                s.copy(
                    githubSyncState = s.githubSyncState.copy(
                        status = GitHubSyncStatus.PUSHING,
                        pushPhase = GitHubPushPhase.FETCHING_REMOTE_FILES,
                        pushStepDetail = "${binding.fullName}@${binding.branch}",
                        progressLabel = "Fetching remote files...",
                        progressFraction = 0.12f,
                        errorMessage = null
                    )
                )
            }
            val result = withContext(Dispatchers.IO) {
                GitHubAtomicSyncClient.pushChangesAtomically(
                    token = token,
                    binding = binding,
                    workspaceDir = File(project.rootPath),
                    selectedChanges = selected,
                    commitMessage = _uiState.value.githubSyncState.commitMessage,
                    onProgress = { label, fraction ->
                        _uiState.update { s ->
                            s.copy(
                                githubSyncState = s.githubSyncState.copy(
                                    progressLabel = label,
                                    progressFraction = fraction
                                )
                            )
                        }
                    },
                    onStageChanged = { phase, detail, fraction ->
                        _uiState.update { s ->
                            s.copy(
                                githubSyncState = s.githubSyncState.copy(
                                    pushPhase = phase,
                                    pushStepDetail = detail,
                                    progressFraction = fraction
                                )
                            )
                        }
                    }
                )
            }
            when (result) {
                is GitHubAtomicPushResult.Success -> {
                    withContext(Dispatchers.IO) { syncBindingStore.save(result.updatedBinding) }
                    val remainingUnselected = _uiState.value.githubSyncState.changes.filterNot { it.selected }
                    val settledStatus = if (remainingUnselected.isEmpty()) {
                        GitHubSyncStatus.IN_SYNC
                    } else {
                        GitHubSyncStatus.AHEAD_READY_TO_PUSH
                    }
                    _uiState.update { s ->
                        s.copy(
                            githubSyncState = s.githubSyncState.copy(
                                binding = result.updatedBinding,
                                status = settledStatus,
                                pushPhase = GitHubPushPhase.SUCCESSFULLY_PUSHED,
                                pushStepDetail = result.newCommitSha.take(7),
                                changes = remainingUnselected,
                                commitMessage = "",
                                progressLabel = "",
                                progressFraction = 1f,
                                errorMessage = null,
                                lastPushCommitSha = result.newCommitSha,
                                lastPushCommitUrl = result.commitUrl
                            )
                        )
                    }
                    showMessage("Pushed ${result.pushedCount} file(s) in 1 atomic commit (${result.newCommitSha.take(7)})")
                    githubPushSuccessHoldJob = viewModelScope.launch {
                        delay(1500L)
                        dismissGitHubPushSuccess()
                    }
                }
                is GitHubAtomicPushResult.Conflict -> {
                    _uiState.update { s ->
                        s.copy(
                            githubSyncState = s.githubSyncState.copy(
                                status = GitHubSyncStatus.DIVERGED_CONFLICT,
                                pushPhase = GitHubPushPhase.IDLE,
                                pushStepDetail = "",
                                progressLabel = "",
                                progressFraction = 0f,
                                errorMessage = result.message
                            )
                        )
                    }
                }
                is GitHubAtomicPushResult.Error -> {
                    _uiState.update { s ->
                        s.copy(
                            githubSyncState = s.githubSyncState.copy(
                                status = GitHubSyncStatus.AHEAD_READY_TO_PUSH,
                                pushPhase = GitHubPushPhase.IDLE,
                                pushStepDetail = "",
                                progressLabel = "",
                                progressFraction = 0f,
                                errorMessage = result.message
                            )
                        )
                    }
                }
            }
        }
    }

    fun pullGitHubSyncLatestChanges() {
        val state = _uiState.value
        val project = state.activeProject ?: return
        val binding = state.githubSyncState.binding?.takeIf { it.isConnected } ?: return
        viewModelScope.launch {
            saveAllDirtyTabsInternal()
            val token = withContext(Dispatchers.IO) { githubTokenStore.readDecryptedToken() }
            if (token.isNullOrBlank()) {
                showMessage("Sign in to GitHub before pulling.")
                return@launch
            }
            _uiState.update { s ->
                s.copy(
                    githubSyncState = s.githubSyncState.copy(
                        status = GitHubSyncStatus.PULLING,
                        progressLabel = "Pulling latest changes from GitHub...",
                        progressFraction = 0.08f,
                        errorMessage = null
                    )
                )
            }
            val result = withContext(Dispatchers.IO) {
                GitHubAtomicSyncClient.pullLatestChanges(
                    token = token,
                    binding = binding,
                    workspaceDir = File(project.rootPath),
                    onProgress = { label, fraction ->
                        _uiState.update { s ->
                            s.copy(
                                githubSyncState = s.githubSyncState.copy(
                                    progressLabel = label,
                                    progressFraction = fraction
                                )
                            )
                        }
                    }
                )
            }
            when (result) {
                is GitHubPullResult.Success -> {
                    withContext(Dispatchers.IO) { syncBindingStore.save(result.updatedBinding) }
                    val touched = (result.updatedPaths + result.deletedPaths).toSet()
                    if (touched.isNotEmpty()) {
                        reloadOpenTabs(touched)
                        refreshFileTree()
                        refreshReleaseInfo()
                    }
                    _uiState.update { s ->
                        s.copy(
                            githubSyncState = s.githubSyncState.copy(
                                binding = result.updatedBinding,
                                status = GitHubSyncStatus.IN_SYNC,
                                changes = emptyList(),
                                progressLabel = "",
                                progressFraction = 0f,
                                errorMessage = null
                            )
                        )
                    }
                    showMessage("Pulled ${result.updatedPaths.size} updated, ${result.deletedPaths.size} deleted file(s)")
                }
                is GitHubPullResult.SecurityRejected -> {
                    _uiState.update { s ->
                        s.copy(
                            githubSyncState = s.githubSyncState.copy(
                                status = GitHubSyncStatus.ERROR,
                                progressLabel = "",
                                progressFraction = 0f,
                                errorMessage = result.message
                            )
                        )
                    }
                }
                is GitHubPullResult.Error -> {
                    _uiState.update { s ->
                        s.copy(
                            githubSyncState = s.githubSyncState.copy(
                                status = GitHubSyncStatus.ERROR,
                                progressLabel = "",
                                progressFraction = 0f,
                                errorMessage = result.message
                            )
                        )
                    }
                }
            }
        }
    }

    // ────────────────────────────────────────────────────────────────────────────────────────────
    // Stage 19: Automated Performance Diagnostic & Compose Stability Auditor
    // ────────────────────────────────────────────────────────────────────────────────────────────

    fun openPerformanceAudit(initialTab: Int = 0, forceRescan: Boolean = false) {
        _uiState.update { s ->
            s.copy(
                activeSheet = ActiveModalSheet.PERFORMANCE_AUDIT,
                performanceAuditState = s.performanceAuditState.copy(
                    activeTabIndex = initialTab,
                    errorMessage = null
                )
            )
        }
        if (forceRescan || _uiState.value.performanceAuditState.report == null) {
            runOfflinePerformanceAudit()
        }
    }

    fun selectPerformanceAuditTab(tabIndex: Int) {
        _uiState.update { s ->
            s.copy(performanceAuditState = s.performanceAuditState.copy(activeTabIndex = tabIndex.coerceIn(0, 1)))
        }
    }

    fun selectPerformanceSeverityFilter(severity: PerfSeverity?) {
        _uiState.update { s ->
            s.copy(performanceAuditState = s.performanceAuditState.copy(selectedSeverityFilter = severity))
        }
    }

    fun runOfflinePerformanceAudit() {
        val project = _uiState.value.activeProject ?: return
        viewModelScope.launch {
            _uiState.update { s ->
                s.copy(
                    performanceAuditState = s.performanceAuditState.copy(
                        isScanning = true,
                        errorMessage = null
                    )
                )
            }
            val prevReport = _uiState.value.performanceAuditState.report
            val rootDir = File(project.rootPath)
            val result = withContext(Dispatchers.Default) {
                val existingMetrics = prevReport?.compilerMetrics
                    ?: ComposeMetricsAndBenchmarkParser.scanWorkspaceMetrics(rootDir).compilerMetrics
                val prevBenchmarks = prevReport?.benchmarks.orEmpty()
                val existingBench = prevBenchmarks.ifEmpty {
                    ComposeMetricsAndBenchmarkParser.scanWorkspaceMetrics(rootDir).benchmarks
                }
                OfflinePerformanceAuditEngine.scanWorkspace(
                    workspaceDir = rootDir,
                    existingCompilerMetrics = existingMetrics,
                    existingBenchmarks = existingBench
                )
            }
            _uiState.update { s ->
                s.copy(
                    performanceAuditState = s.performanceAuditState.copy(
                        isScanning = false,
                        report = result,
                        errorMessage = null
                    )
                )
            }
        }
    }

    fun jumpToPerformanceFinding(relativePath: String, lineNumber: Int) {
        dismissSheet()
        openFile(relativePath, jumpToLineAfterOpen = lineNumber.coerceAtLeast(1))
    }

    fun buildPerformanceAuditMarkdownForGemini(): String {
        val state = _uiState.value
        val projectName = state.activeProject?.name ?: "CodeForge Project"
        val report = state.performanceAuditState.report ?: return "No performance audit report generated yet."
        return PerfAuditMarkdownFormatter.formatMarkdown(
            projectName = projectName,
            report = report,
            extraSecretsToScrub = emptyList()
        )
    }

    fun scanWorkspacePerformanceMetrics() {
        val project = _uiState.value.activeProject ?: return
        viewModelScope.launch {
            val scanRes = withContext(Dispatchers.IO) {
                ComposeMetricsAndBenchmarkParser.scanWorkspaceMetrics(File(project.rootPath))
            }
            _uiState.update { s ->
                val curReport = s.performanceAuditState.report
                val updatedReport = curReport?.copy(
                    compilerMetrics = scanRes.compilerMetrics ?: curReport.compilerMetrics,
                    benchmarks = scanRes.benchmarks.ifEmpty { curReport.benchmarks }
                )
                s.copy(
                    performanceAuditState = s.performanceAuditState.copy(
                        report = updatedReport,
                        metricsSourceInfo = scanRes.sourceInfo,
                        errorMessage = null
                    )
                )
            }
            showMessage(scanRes.sourceInfo)
        }
    }

    fun importPerformanceMetricsFromUri(uri: Uri, displayName: String) {
        viewModelScope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching {
                    getApplication<Application>().contentResolver.openInputStream(uri)?.use { stream ->
                        stream.bufferedReader(StandardCharsets.UTF_8).readText()
                    }
                }.getOrNull()
            }
            if (text.isNullOrBlank()) {
                _uiState.update { s ->
                    s.copy(
                        performanceAuditState = s.performanceAuditState.copy(
                            errorMessage = "Could not read '$displayName' or file was empty."
                        )
                    )
                }
                return@launch
            }
            val curReport = _uiState.value.performanceAuditState.report
            val parsed = withContext(Dispatchers.Default) {
                ComposeMetricsAndBenchmarkParser.parseImportedText(
                    fileName = displayName,
                    content = text,
                    existingCompilerMetrics = curReport?.compilerMetrics,
                    existingBenchmarks = curReport?.benchmarks.orEmpty()
                )
            }
            _uiState.update { s ->
                val baseReport = s.performanceAuditState.report ?: OfflinePerformanceAuditEngine.scanWorkspace(
                    File(s.activeProject?.rootPath ?: "")
                )
                s.copy(
                    performanceAuditState = s.performanceAuditState.copy(
                        report = baseReport.copy(
                            compilerMetrics = parsed.compilerMetrics ?: baseReport.compilerMetrics,
                            benchmarks = parsed.benchmarks.ifEmpty { baseReport.benchmarks }
                        ),
                        metricsSourceInfo = parsed.sourceInfo,
                        errorMessage = null
                    )
                )
            }
            showMessage("Imported metrics from $displayName")
        }
    }

    fun generateCloudPerformanceWorkflow() {
        val project = _uiState.value.activeProject ?: return
        viewModelScope.launch {
            val relWorkflowPath = ".github/workflows/perf-audit.yml"
            val javaVer = _uiState.value.projectGitHubConfig.javaVersion
            val yaml = ComposeMetricsAndBenchmarkParser.generateCloudPerfWorkflowYaml(javaVer)
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    ZipWorkspaceManager.writeFileAtomic(File(project.rootPath), relWorkflowPath, yaml)
                    true
                }.getOrDefault(false)
            }
            if (saved) {
                refreshFileTree()
                _uiState.update { s ->
                    s.copy(
                        performanceAuditState = s.performanceAuditState.copy(
                            generatedWorkflowPath = relWorkflowPath,
                            errorMessage = null
                        )
                    )
                }
                showMessage("Generated $relWorkflowPath (push via GitHub Sync to run in Actions)")
            } else {
                _uiState.update { s ->
                    s.copy(
                        performanceAuditState = s.performanceAuditState.copy(
                            errorMessage = "Failed to write $relWorkflowPath"
                        )
                    )
                }
            }
        }
    }

    // ============================================================================================
    // Stage 21.3: Play-Protect-Clean SAF Linked Folder Sync (Documents/CodeForge)
    // ============================================================================================

    private fun loadSafLinkedFolderBindingForActiveProject() {
        val project = _uiState.value.activeProject
        if (project == null) {
            _uiState.update { it.copy(safLinkedFolderState = SafLinkedFolderUiState()) }
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val loaded = safLinkedFolderStore.loadBinding(project.id)
            _uiState.update {
                it.copy(
                    safLinkedFolderState = SafLinkedFolderUiState(binding = loaded)
                )
            }
        }
    }

    fun linkSafFolderForActiveProject(treeUri: Uri, displayNameHint: String? = null) {
        val project = _uiState.value.activeProject ?: return
        viewModelScope.launch {
            safLinkedFolderManager.takePersistablePermission(treeUri)
            val resolvedName = withContext(Dispatchers.IO) {
                safLinkedFolderManager.resolveDisplayName(treeUri)
                    .ifBlank { displayNameHint.orEmpty().ifBlank { "Documents/CodeForge" } }
            }
            val initialBinding = SafLinkedFolderBinding(
                projectId = project.id,
                treeUriString = treeUri.toString(),
                displayName = resolvedName,
                autoMirrorOnSave = true,
                lastSyncedAtMs = 0L,
                lastSyncedFileCount = 0
            )
            withContext(Dispatchers.IO) {
                safLinkedFolderStore.saveBinding(initialBinding)
            }
            _uiState.update {
                it.copy(
                    safLinkedFolderState = SafLinkedFolderUiState(
                        binding = initialBinding,
                        isSyncing = true,
                        statusMessage = null,
                        errorMessage = null
                    )
                )
            }
            runFullSafSyncInternal(project, initialBinding)
            refreshProjectHubCards()
        }
    }

    fun toggleSafAutoMirror(enabled: Boolean) {
        val existing = _uiState.value.safLinkedFolderState.binding ?: return
        val updated = existing.copy(autoMirrorOnSave = enabled)
        viewModelScope.launch(Dispatchers.IO) {
            safLinkedFolderStore.saveBinding(updated)
        }
        _uiState.update {
            it.copy(
                safLinkedFolderState = it.safLinkedFolderState.copy(
                    binding = updated,
                    statusMessage = if (enabled) "Auto-Mirror enabled" else "Auto-Mirror paused",
                    errorMessage = null
                )
            )
        }
    }

    fun syncSafLinkedFolderNow() {
        val state = _uiState.value
        val project = state.activeProject ?: return
        val binding = state.safLinkedFolderState.binding ?: return
        if (state.safLinkedFolderState.isSyncing) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    safLinkedFolderState = it.safLinkedFolderState.copy(
                        isSyncing = true,
                        errorMessage = null
                    )
                )
            }
            runFullSafSyncInternal(project, binding)
        }
    }

    fun unlinkSafFolderForActiveProject() {
        val project = _uiState.value.activeProject ?: return
        val existing = _uiState.value.safLinkedFolderState.binding ?: return
        viewModelScope.launch(Dispatchers.IO) {
            safLinkedFolderStore.deleteBinding(project.id)
            safLinkedFolderManager.releasePersistablePermissionIfUnused(
                treeUriString = existing.treeUriString,
                excludingProjectId = project.id
            )
        }
        _uiState.update {
            it.copy(
                safLinkedFolderState = SafLinkedFolderUiState(
                    binding = null,
                    isSyncing = false,
                    statusMessage = null,
                    errorMessage = null
                )
            )
        }
        showMessage("Unlinked phone folder (files on phone are untouched)")
        refreshProjectHubCards()
    }

    private suspend fun runFullSafSyncInternal(
        project: WorkspaceProject,
        binding: SafLinkedFolderBinding
    ) {
        val dirtyPaths = _uiState.value.dirtyTabPaths
        val summary = safLinkedFolderManager.syncProjectBidirectional(
            projectDir = File(project.rootPath),
            projectDisplayName = project.name,
            binding = binding,
            dirtyTabPaths = dirtyPaths,
            pullOnlyFromSaf = false
        )
        if (summary.errorMessage != null) {
            _uiState.update {
                it.copy(
                    safLinkedFolderState = SafLinkedFolderUiState(
                        binding = binding,
                        isSyncing = false,
                        statusMessage = null,
                        errorMessage = summary.errorMessage
                    )
                )
            }
            showMessage(summary.errorMessage)
            return
        }

        val updatedBinding = binding.copy(
            lastSyncedAtMs = summary.syncedAtMs,
            lastSyncedFileCount = summary.totalSyncedFileCount
        )
        withContext(Dispatchers.IO) {
            safLinkedFolderStore.saveBinding(updatedBinding)
        }
        if (summary.pulledCount > 0) {
            refreshCleanOpenTabsFromDisk()
        }
        val statusMsg = "Synced: ${summary.pushedCount} pushed, ${summary.pulledCount} pulled"
        _uiState.update {
            it.copy(
                safLinkedFolderState = SafLinkedFolderUiState(
                    binding = updatedBinding,
                    isSyncing = false,
                    statusMessage = statusMsg,
                    errorMessage = null
                )
            )
        }
        showMessage("SAF Sync: $statusMsg")
    }

    private suspend fun pullSafUpdatesOnResume() {
        val state = _uiState.value
        val project = state.activeProject ?: return
        val binding = state.safLinkedFolderState.binding ?: return
        val summary = safLinkedFolderManager.syncProjectBidirectional(
            projectDir = File(project.rootPath),
            projectDisplayName = project.name,
            binding = binding,
            dirtyTabPaths = state.dirtyTabPaths,
            pullOnlyFromSaf = true
        )
        if (summary.errorMessage == null && summary.pulledCount > 0) {
            val updatedBinding = binding.copy(
                lastSyncedAtMs = summary.syncedAtMs,
                lastSyncedFileCount = summary.totalSyncedFileCount
            )
            withContext(Dispatchers.IO) {
                safLinkedFolderStore.saveBinding(updatedBinding)
            }
            _uiState.update { s ->
                if (s.activeProject?.id == project.id) {
                    s.copy(
                        safLinkedFolderState = s.safLinkedFolderState.copy(
                            binding = updatedBinding,
                            statusMessage = "Pulled ${summary.pulledCount} external change(s)"
                        )
                    )
                } else s
            }
        }
    }

    private fun scheduleSafIncrementalMirrorPaths(relativePaths: Collection<String>) {
        if (relativePaths.isEmpty()) return
        val state = _uiState.value
        val project = state.activeProject ?: return
        val binding = state.safLinkedFolderState.binding ?: return
        if (!binding.autoMirrorOnSave) return
        val uniquePaths = relativePaths.distinct()
        viewModelScope.launch(Dispatchers.IO) {
            val projectDir = File(project.rootPath)
            var mirroredAny = false
            for (path in uniquePaths) {
                val ok = safLinkedFolderManager.mirrorSingleFileToSaf(
                    projectDir = projectDir,
                    projectDisplayName = project.name,
                    binding = binding,
                    relativePath = path
                )
                if (ok) mirroredAny = true
            }
            if (mirroredAny) {
                val updated = binding.copy(lastSyncedAtMs = System.currentTimeMillis())
                safLinkedFolderStore.saveBinding(updated)
                _uiState.update { s ->
                    if (s.activeProject?.id == project.id && s.safLinkedFolderState.binding != null) {
                        s.copy(
                            safLinkedFolderState = s.safLinkedFolderState.copy(
                                binding = updated
                            )
                        )
                    } else s
                }
            }
        }
    }

    private fun scheduleSafRenameOrReplace(oldRelativePath: String, newRelativePath: String) {
        val state = _uiState.value
        val project = state.activeProject ?: return
        val binding = state.safLinkedFolderState.binding ?: return
        if (!binding.autoMirrorOnSave) return
        viewModelScope.launch(Dispatchers.IO) {
            safLinkedFolderManager.deleteSingleEntryFromSaf(project.name, binding, oldRelativePath)
            safLinkedFolderManager.mirrorSingleFileToSaf(
                projectDir = File(project.rootPath),
                projectDisplayName = project.name,
                binding = binding,
                relativePath = newRelativePath
            )
        }
    }

    private fun scheduleSafDeleteEntry(relativePath: String) {
        val state = _uiState.value
        val project = state.activeProject ?: return
        val binding = state.safLinkedFolderState.binding ?: return
        if (!binding.autoMirrorOnSave) return
        viewModelScope.launch(Dispatchers.IO) {
            safLinkedFolderManager.deleteSingleEntryFromSaf(project.name, binding, relativePath)
        }
    }

    // ============================================================================================
    // Stage 21.4: Home Page Multi-Project Hub & External Open with / Share Intent Handling
    // ============================================================================================

    fun refreshProjectHubCards(knownProjects: List<WorkspaceProject>? = null) {
        viewModelScope.launch {
            val baseProjects = knownProjects ?: scanWorkspaces()
            val activeId = _uiState.value.activeProject?.id
            val cards = withContext(Dispatchers.IO) {
                val pinned = projectHubStore.loadPinnedIds()
                val safIds = safLinkedFolderStore.listAllBindings().mapTo(HashSet()) { it.projectId }
                val rawCards = baseProjects.map { proj ->
                    val rootDir = File(proj.rootPath)
                    val isGhLinked = syncBindingStore.load(proj.id)?.isConnected == true
                    ProjectCardMeta(
                        project = proj,
                        fileCount = proj.fileCount,
                        lastModifiedMs = ProjectHubHelper.computeProjectLastModifiedMs(rootDir),
                        projectTypeBadge = ProjectHubHelper.detectProjectTypeBadge(rootDir),
                        isPinned = proj.id in pinned,
                        isGitHubLinked = isGhLinked,
                        isSafLinked = proj.id in safIds
                    )
                }
                ProjectHubHelper.filterAndSortProjects(rawCards, query = "", activeProjectId = activeId)
            }
            _uiState.update { state ->
                val updatedActive = state.activeProject?.let { act ->
                    baseProjects.firstOrNull { it.id == act.id } ?: act
                }
                state.copy(
                    projects = baseProjects,
                    activeProject = updatedActive,
                    projectHubCards = cards
                )
            }
        }
    }

    fun togglePinProject(projectId: String) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                projectHubStore.togglePinned(projectId)
            }
            refreshProjectHubCards(_uiState.value.projects.takeIf { it.isNotEmpty() })
        }
    }

    fun renameWorkspaceProject(projectId: String, rawNewName: String) {
        val sanitized = ProjectHubHelper.sanitizeProjectRename(rawNewName)
        if (sanitized == null) {
            showMessage(IdeUiStrings.text(IdeStrKey.PROJECT_RENAME_INVALID, _uiState.value.guideLanguage))
            return
        }
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                projectHubStore.saveDisplayName(projectId, sanitized)
            }
            val updatedRecents = _uiState.value.persistedRecentProjects.map { entry ->
                if (entry.projectId == projectId) entry.copy(projectName = sanitized) else entry
            }
            _uiState.update { state ->
                val updatedList = state.projects.map { proj ->
                    if (proj.id == projectId) proj.copy(name = sanitized) else proj
                }
                val updatedActive = if (state.activeProject?.id == projectId) {
                    state.activeProject.copy(name = sanitized)
                } else {
                    state.activeProject
                }
                state.copy(
                    projects = updatedList,
                    activeProject = updatedActive,
                    persistedRecentProjects = updatedRecents
                )
            }
            prefsStore.setRecentProjectsJson(RecentFilesManager.serializeProjectsToJson(updatedRecents))
            refreshProjectHubCards()
            showMessage("Renamed project to '$sanitized'")
        }
    }

    fun deleteWorkspaceProject(projectId: String) {
        viewModelScope.launch {
            val target = _uiState.value.projects.firstOrNull { it.id == projectId }
                ?: scanWorkspaces().firstOrNull { it.id == projectId }
                ?: return@launch
            val wasActive = _uiState.value.activeProject?.id == projectId

            val deletedOk = withContext(Dispatchers.IO) {
                val canonicalWorkspaces = runCatching { workspacesRoot.canonicalFile }.getOrNull()
                    ?: return@withContext false
                val canonicalTarget = runCatching { File(target.rootPath).canonicalFile }.getOrNull()
                    ?: return@withContext false
                val wsPrefix = canonicalWorkspaces.path.let { p ->
                    if (p.endsWith(File.separator)) p else p + File.separator
                }
                // Strictly confine deletion inside filesDir/workspaces/ (never touches Documents/CodeForge SAF mirror!)
                if (!canonicalTarget.path.startsWith(wsPrefix)) {
                    return@withContext false
                }
                val existingSaf = safLinkedFolderStore.loadBinding(projectId)
                safLinkedFolderStore.deleteBinding(projectId)
                if (existingSaf != null) {
                    safLinkedFolderManager.releasePersistablePermissionIfUnused(
                        treeUriString = existingSaf.treeUriString,
                        excludingProjectId = projectId
                    )
                }
                syncBindingStore.delete(projectId)
                projectHubStore.removeProjectMetadata(projectId)
                runCatching { File(undoCacheRoot, projectId).deleteRecursively() }
                runCatching { canonicalTarget.deleteRecursively() }.getOrDefault(false)
            }

            if (!deletedOk) {
                showMessage("Could not delete project '${target.name}'.")
                return@launch
            }

            val updatedRecentProjects = RecentFilesManager.removeRecentProject(
                _uiState.value.persistedRecentProjects,
                projectId
            )
            val updatedRecentFiles = _uiState.value.persistedRecentFiles.filterNot { it.projectId == projectId }
            _uiState.update {
                it.copy(
                    persistedRecentProjects = updatedRecentProjects,
                    persistedRecentFiles = updatedRecentFiles
                )
            }
            prefsStore.setRecentProjectsJson(RecentFilesManager.serializeProjectsToJson(updatedRecentProjects))
            prefsStore.setRecentFilesJson(RecentFilesManager.serializeToJson(updatedRecentFiles))

            val remaining = scanWorkspaces()
            if (wasActive) {
                val nextProject = remaining.firstOrNull()
                if (nextProject != null) {
                    loadProjectInternal(nextProject, openDefaultFile = false)
                    openWelcomeTab()
                } else {
                    _uiState.update {
                        it.copy(
                            activeProject = null,
                            projects = emptyList(),
                            projectHubCards = emptyList(),
                            fileTree = emptyList(),
                            flatFileNodes = emptyList(),
                            allRelativeFilePaths = emptyList(),
                            openTabs = emptyList(),
                            activeTabPath = null,
                            safLinkedFolderState = SafLinkedFolderUiState(),
                            githubSyncState = GitHubSyncUiState()
                        )
                    }
                    openWelcomeTab()
                }
                scheduleSessionPersist(immediate = true)
            } else {
                refreshProjectHubCards(remaining)
            }
            showMessage("Deleted '${target.name}' (SAF phone folder mirror kept safe)")
        }
    }

    fun exportProjectToZipById(projectId: String, destUri: Uri) {
        viewModelScope.launch {
            val state = _uiState.value
            val target = state.projects.firstOrNull { it.id == projectId }
                ?: scanWorkspaces().firstOrNull { it.id == projectId }
                ?: return@launch
            if (state.activeProject?.id == projectId) {
                saveAllDirtyTabsInternal()
            }
            val result = runCatching {
                ZipWorkspaceManager.exportZipToUri(getApplication(), File(target.rootPath), destUri)
            }
            result.onSuccess { count ->
                showMessage("Exported '${target.name}' ($count files) to ZIP")
            }.onFailure { err ->
                showMessage("Export failed: ${err.message ?: "Unknown error"}")
            }
        }
    }

    fun handleExternalOpenIntent(intent: Intent) {
        val uri = ExternalOpenIntentRouter.extractIncomingUri(intent) ?: return
        val intentKey = "${intent.action}|$uri|${intent.type.orEmpty()}"
        if (intentKey == lastHandledExternalIntentKey) return
        lastHandledExternalIntentKey = intentKey

        if (!isSessionRestoredOrInitialized) {
            pendingExternalOpenIntent = intent
            return
        }
        viewModelScope.launch {
            processExternalOpenIntentInternal(intent)
        }
    }

    private suspend fun processExternalOpenIntentInternal(intent: Intent) {
        val uri = ExternalOpenIntentRouter.extractIncomingUri(intent) ?: return
        val app = getApplication<Application>()
        val rawDisplayName = withContext(Dispatchers.IO) {
            runCatching {
                app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) c.getString(0) else null
                }
            }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')
        }
        val mimeType = intent.type ?: runCatching { app.contentResolver.getType(uri) }.getOrNull()
        val headerBytes = withContext(Dispatchers.IO) {
            runCatching {
                app.contentResolver.openInputStream(uri)?.use { input ->
                    val buf = ByteArray(1024)
                    val read = input.read(buf)
                    if (read > 0) buf.copyOf(read) else ByteArray(0)
                } ?: ByteArray(0)
            }.getOrDefault(ByteArray(0))
        }

        val kind = ExternalOpenIntentRouter.classifyIncomingFile(rawDisplayName, mimeType, headerBytes)
        val lang = _uiState.value.guideLanguage
        when (kind) {
            ExternalOpenKind.ZIP_ARCHIVE -> {
                val safeZipName = ExternalOpenIntentRouter.sanitizeIncomingFileName(
                    rawDisplayName,
                    fallbackName = "imported_project.zip"
                )
                showMessage(IdeUiStrings.text(IdeStrKey.OPEN_WITH_IMPORTING_ZIP, lang))
                importProjectFromZip(uri, safeZipName)
            }
            ExternalOpenKind.TEXT_OR_CODE_FILE -> {
                val contentBytes = withContext(Dispatchers.IO) {
                    runCatching {
                        app.contentResolver.openInputStream(uri)?.use { input ->
                            val out = java.io.ByteArrayOutputStream()
                            val buf = ByteArray(16_384)
                            var total = 0L
                            var r = input.read(buf)
                            while (r != -1) {
                                total += r
                                if (total > ExternalOpenIntentRouter.MAX_OPEN_TEXT_FILE_BYTES) {
                                    return@use null
                                }
                                out.write(buf, 0, r)
                                r = input.read(buf)
                            }
                            out.toByteArray()
                        }
                    }.getOrNull()
                }
                if (contentBytes == null) {
                    showMessage(IdeUiStrings.text(IdeStrKey.OPEN_WITH_TOO_LARGE, lang))
                    return
                }
                val text = String(contentBytes, StandardCharsets.UTF_8)
                var targetProject = _uiState.value.activeProject
                if (targetProject == null) {
                    val quickDir = File(workspacesRoot, "Quick_Open")
                    withContext(Dispatchers.IO) { quickDir.mkdirs() }
                    val refreshed = scanWorkspaces()
                    targetProject = refreshed.firstOrNull { it.rootPath == quickDir.absolutePath }
                        ?: WorkspaceProject(
                            id = quickDir.name,
                            name = "Quick Open",
                            rootPath = quickDir.absolutePath,
                            initialApplicationId = null,
                            fileCount = 0
                        )
                    loadProjectInternal(targetProject, openDefaultFile = false)
                }
                val rootDir = File(targetProject.rootPath)
                val safeName = withContext(Dispatchers.IO) {
                    ExternalOpenIntentRouter.resolveNonCollidingFileName(
                        rootDir,
                        ExternalOpenIntentRouter.sanitizeIncomingFileName(rawDisplayName, "opened_file.txt")
                    )
                }
                withContext(Dispatchers.IO) {
                    val destFile = File(rootDir, safeName)
                    destFile.parentFile?.mkdirs()
                    destFile.writeText(text, StandardCharsets.UTF_8)
                }
                val updatedTree = withContext(Dispatchers.IO) { ZipWorkspaceManager.scanFileTree(rootDir) }
                val updatedPaths = withContext(Dispatchers.IO) { ZipWorkspaceManager.listAllRelativeFilePaths(rootDir) }
                val flat = withContext(Dispatchers.Default) {
                    FileTreeFlattener.flatten(updatedTree, _uiState.value.expandedFolders)
                }
                _uiState.update {
                    it.copy(
                        fileTree = updatedTree,
                        allRelativeFilePaths = updatedPaths,
                        flatFileNodes = flat
                    )
                }
                scheduleSafIncrementalMirrorPaths(listOf(safeName))
                openFile(safeName)
                refreshProjectHubCards()
                showMessage("Opened '$safeName' from external app")
            }
            ExternalOpenKind.UNSUPPORTED_BINARY -> {
                showMessage(IdeUiStrings.text(IdeStrKey.OPEN_WITH_UNSUPPORTED, lang))
            }
        }
    }

    // === Stage 22: 1-Tap GitHub CI Presets & Play Store Auto-Sign Suite ===

    fun applyCiWorkflowPreset(preset: CiWorkflowPreset) {
        val state = _uiState.value
        val project = state.activeProject ?: run {
            showMessage("Open a workspace before adding a GitHub Actions workflow.")
            return
        }
        val branch = state.githubSyncState.binding?.branch?.ifBlank { "main" } ?: "main"
        val rootDir = File(project.rootPath)
        viewModelScope.launch {
            val writeResult = withContext(Dispatchers.IO) {
                runCatching {
                    val meta = GitHubWorkflowPresetEngine.inspectWorkspace(
                        workspaceDir = rootDir,
                        projectDisplayName = project.name,
                        branchName = branch
                    )
                    GitHubWorkflowPresetEngine.writePresetToWorkspace(rootDir, preset, meta)
                    GitHubWorkflowPresetEngine.detectInstalledPresets(rootDir)
                }
            }
            writeResult.onSuccess { updatedPresets ->
                val updatedTree = withContext(Dispatchers.IO) { ZipWorkspaceManager.scanFileTree(rootDir) }
                val updatedPaths = withContext(Dispatchers.IO) { ZipWorkspaceManager.listAllRelativeFilePaths(rootDir) }
                val flat = withContext(Dispatchers.Default) {
                    FileTreeFlattener.flatten(updatedTree, _uiState.value.expandedFolders)
                }
                _uiState.update { cur ->
                    cur.copy(
                        fileTree = updatedTree,
                        allRelativeFilePaths = updatedPaths,
                        flatFileNodes = flat,
                        githubSyncState = cur.githubSyncState.copy(
                            installedCiPresets = updatedPresets
                        )
                    )
                }
                showMessage("Added ${preset.filePath} — ready to push to GitHub.")
                if (_uiState.value.isOnline && _uiState.value.githubSyncState.binding?.isConnected == true) {
                    checkGitHubSyncStatus()
                }
            }.onFailure { err ->
                showMessage("Could not write workflow: ${err.message ?: "unknown error"}")
            }
        }
    }

    fun generatePlayStoreUploadKeystore(
        alias: String,
        storePass: String,
        keyPass: String,
        commonName: String
    ) {
        val project = _uiState.value.activeProject ?: return
        val filesDir = getApplication<Application>().filesDir
        viewModelScope.launch {
            _uiState.update { cur ->
                cur.copy(
                    githubSyncState = cur.githubSyncState.copy(
                        autoSignState = cur.githubSyncState.autoSignState.copy(
                            isGeneratingKeystore = true,
                            statusMessage = null,
                            errorMessage = null
                        )
                    )
                )
            }
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = PlayStoreAutoSignManager.generateUploadKeystorePkcs12(
                        alias = alias,
                        storePassword = storePass,
                        keyPassword = keyPass,
                        commonName = commonName,
                        orgName = project.name
                    )
                    PlayStoreAutoSignManager.savePrivateKeystore(filesDir, project.id, bytes)
                    bytes.size
                }
            }
            result.onSuccess { sizeBytes ->
                _uiState.update { cur ->
                    cur.copy(
                        githubSyncState = cur.githubSyncState.copy(
                            autoSignState = cur.githubSyncState.autoSignState.copy(
                                isGeneratingKeystore = false,
                                hasKeystoreReady = true,
                                keystoreDisplayLabel = "Private PKCS#12 ready (${sizeBytes / 1024} KB, alias: ${alias.trim().ifBlank { "upload" }})",
                                statusMessage = "Upload keystore generated securely in private app storage.",
                                errorMessage = null
                            )
                        )
                    )
                }
            }.onFailure { err ->
                _uiState.update { cur ->
                    cur.copy(
                        githubSyncState = cur.githubSyncState.copy(
                            autoSignState = cur.githubSyncState.autoSignState.copy(
                                isGeneratingKeystore = false,
                                errorMessage = err.message ?: "Failed to generate keystore."
                            )
                        )
                    )
                }
            }
        }
    }

    fun importPlayStoreKeystore(uri: Uri, displayName: String) {
        val project = _uiState.value.activeProject ?: return
        val app = getApplication<Application>()
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = app.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: error("Could not read selected keystore file.")
                    require(bytes.isNotEmpty() && bytes.size <= 512 * 1024) {
                        "Invalid keystore size (expected 1 byte to 512 KB)."
                    }
                    PlayStoreAutoSignManager.savePrivateKeystore(app.filesDir, project.id, bytes)
                    bytes.size
                }
            }
            result.onSuccess { sizeBytes ->
                _uiState.update { cur ->
                    cur.copy(
                        githubSyncState = cur.githubSyncState.copy(
                            autoSignState = cur.githubSyncState.autoSignState.copy(
                                hasKeystoreReady = true,
                                keystoreDisplayLabel = "Imported: $displayName (${sizeBytes / 1024} KB)",
                                statusMessage = "Keystore imported to private app storage (not added to Git).",
                                errorMessage = null
                            )
                        )
                    )
                }
            }.onFailure { err ->
                _uiState.update { cur ->
                    cur.copy(
                        githubSyncState = cur.githubSyncState.copy(
                            autoSignState = cur.githubSyncState.autoSignState.copy(
                                errorMessage = err.message ?: "Could not import keystore."
                            )
                        )
                    )
                }
            }
        }
    }

    fun exportPlayStoreKeystoreBackup(destUri: Uri) {
        val project = _uiState.value.activeProject ?: return
        val app = getApplication<Application>()
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val src = PlayStoreAutoSignManager.signingKeyFile(app.filesDir, project.id)
                    require(src.exists() && src.length() > 0L) {
                        "Generate or import a keystore first."
                    }
                    val bytes = src.readBytes()
                    app.contentResolver.openOutputStream(destUri)?.use { out ->
                        out.write(bytes)
                        out.flush()
                    } ?: error("Could not open backup destination.")
                }
            }
            result.onSuccess {
                showMessage("Saved keystore backup (.p12) safely via Files.")
            }.onFailure { err ->
                showMessage("Backup failed: ${err.message ?: "unknown error"}")
            }
        }
    }

    fun uploadPlayStoreSecretsToGitHub(
        alias: String,
        storePass: String,
        keyPass: String,
        serviceAccountJson: String
    ) {
        val state = _uiState.value
        val project = state.activeProject ?: return
        val binding = state.githubSyncState.binding?.takeIf { it.isConnected } ?: run {
            showMessage("Connect a GitHub repository first.")
            return
        }
        val app = getApplication<Application>()
        viewModelScope.launch {
            _uiState.update { cur ->
                cur.copy(
                    githubSyncState = cur.githubSyncState.copy(
                        autoSignState = cur.githubSyncState.autoSignState.copy(
                            isUploadingSecrets = true,
                            uploadResults = emptyList(),
                            permissionDenied = false,
                            statusMessage = null,
                            errorMessage = null
                        )
                    )
                )
            }
            val token = withContext(Dispatchers.IO) { githubTokenStore.readDecryptedToken() }
            if (token.isNullOrBlank()) {
                _uiState.update { cur ->
                    cur.copy(
                        githubSyncState = cur.githubSyncState.copy(
                            autoSignState = cur.githubSyncState.autoSignState.copy(
                                isUploadingSecrets = false,
                                errorMessage = "GitHub sign-in token is missing. Please sign in first."
                            )
                        )
                    )
                }
                return@launch
            }
            val summary = withContext(Dispatchers.IO) {
                val keyFile = PlayStoreAutoSignManager.signingKeyFile(app.filesDir, project.id)
                if (!keyFile.exists() || keyFile.length() == 0L) {
                    return@withContext com.example.patchforge.github.ci.SecretsUploadSummary(
                        results = emptyList(),
                        globalError = "Generate or import a keystore first."
                    )
                }
                val keystoreBase64 = java.util.Base64.getEncoder().encodeToString(keyFile.readBytes())
                val secrets = LinkedHashMap<String, String>()
                secrets[PlayStoreAutoSignManager.SECRET_KEYSTORE_BASE64] = keystoreBase64
                secrets[PlayStoreAutoSignManager.SECRET_KEY_ALIAS] = alias.trim().ifBlank { "upload" }
                secrets[PlayStoreAutoSignManager.SECRET_STORE_PASSWORD] = storePass
                secrets[PlayStoreAutoSignManager.SECRET_KEY_PASSWORD] = keyPass
                if (serviceAccountJson.isNotBlank()) {
                    secrets[PlayStoreAutoSignManager.SECRET_PLAY_SERVICE_ACCOUNT] = serviceAccountJson.trim()
                }
                PlayStoreAutoSignManager.uploadRepositorySecrets(
                    owner = binding.owner,
                    repo = binding.repo,
                    token = token,
                    secrets = secrets
                )
            }
            _uiState.update { cur ->
                val lang = cur.guideLanguage
                cur.copy(
                    githubSyncState = cur.githubSyncState.copy(
                        autoSignState = cur.githubSyncState.autoSignState.copy(
                            isUploadingSecrets = false,
                            uploadResults = summary.results,
                            permissionDenied = summary.permissionDenied,
                            statusMessage = if (summary.allSucceeded) {
                                IdeUiStrings.text(IdeStrKey.AUTOSIGN_UPLOAD_SUCCESS, lang)
                            } else null,
                            errorMessage = summary.globalError ?: if (!summary.allSucceeded) {
                                "Some secrets failed to upload. Check permissions below."
                            } else null
                        )
                    )
                )
            }
        }
    }

    // === Stage 23: Offline Toolchain Upgrade & APK/AAB Builds Vault ===

    fun openOfflineBuildsVault() {
        _uiState.update {
            it.copy(
                activeSheet = ActiveModalSheet.OFFLINE_BUILDS_VAULT,
                vaultErrorMessage = null
            )
        }
        refreshOfflineBuildsVault()
    }

    fun refreshOfflineBuildsVault() {
        viewModelScope.launch {
            val items = withContext(Dispatchers.IO) { buildsVaultManager.listArtifacts() }
            _uiState.update { it.copy(vaultArtifacts = items) }
        }
    }

    fun refreshOfflinePreflightCheck() {
        val state = _uiState.value
        val projectDir = state.activeProject?.rootPath?.let { File(it) }
        val app = getApplication<Application>()
        viewModelScope.launch {
            val report = withContext(Dispatchers.IO) {
                OfflineGradlePreflightChecker.inspectDevice(
                    context = app,
                    filesDir = app.filesDir,
                    hasJdk21 = toolchainManager.inspectSlot(ToolchainSlot.OPENJDK_21).isInstalled,
                    hasArm64Aapt2 = toolchainManager.resolveAapt2Path() != null,
                    hasNdk = toolchainManager.resolveNdkHome() != null,
                    projectNeedsNdk = OfflineGradlePreflightChecker.projectContainsNdkSources(projectDir)
                )
            }
            _uiState.update { it.copy(offlinePreflightReport = report) }
        }
    }

    fun downloadLatestReleaseApkToVault() {
        val state = _uiState.value
        val project = state.activeProject ?: return
        val binding = state.githubSyncState.binding?.takeIf { it.isConnected }
        val ownerRepo = if (binding != null) {
            binding.owner to binding.repo
        } else {
            val slug = state.projectGitHubConfig.repoFullName.trim()
            if (slug.contains('/')) {
                slug.substringBefore('/').trim() to slug.substringAfter('/').trim()
            } else {
                "" to ""
            }
        }
        if (ownerRepo.first.isBlank() || ownerRepo.second.isBlank()) {
            _uiState.update { it.copy(vaultErrorMessage = "Connect a GitHub repository first.") }
            return
        }
        if (!state.isOnline) {
            _uiState.update { it.copy(vaultErrorMessage = "Offline — connect to the internet to download from GitHub Releases.") }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isVaultDownloadingRelease = true,
                    vaultDownloadProgress = 0.05f,
                    vaultDownloadLabel = "Checking latest GitHub release...",
                    vaultErrorMessage = null
                )
            }
            val token = withContext(Dispatchers.IO) { githubTokenStore.readDecryptedToken() }
            val result = withContext(Dispatchers.IO) {
                buildsVaultManager.downloadLatestReleaseApkToVault(
                    owner = ownerRepo.first,
                    repo = ownerRepo.second,
                    token = token,
                    projectName = project.name,
                    onProgress = { frac, label ->
                        _uiState.update { cur ->
                            cur.copy(
                                vaultDownloadProgress = frac,
                                vaultDownloadLabel = label
                            )
                        }
                    }
                )
            }
            val updatedList = withContext(Dispatchers.IO) { buildsVaultManager.listArtifacts() }
            _uiState.update { cur ->
                cur.copy(
                    vaultArtifacts = updatedList,
                    isVaultDownloadingRelease = false,
                    vaultDownloadProgress = if (result.success) 1f else 0f,
                    vaultDownloadLabel = "",
                    vaultErrorMessage = if (result.success) null else result.errorMessage
                )
            }
            if (result.success && result.artifact != null) {
                showMessage("Saved ${result.artifact.fileName} (${result.releaseTag}) to Offline Vault.")
            }
        }
    }

    fun deleteVaultArtifact(artifactId: String) {
        viewModelScope.launch {
            val (deleted, remaining) = withContext(Dispatchers.IO) {
                val ok = buildsVaultManager.deleteArtifact(artifactId)
                ok to buildsVaultManager.listArtifacts()
            }
            _uiState.update { it.copy(vaultArtifacts = remaining) }
            if (deleted) {
                showMessage("Deleted saved build from Offline Vault.")
            }
        }
    }

    // === Stage 24: Play Store 5-Point AAB Compliance Checker & Guide ===

    fun openPlayStoreGuide(artifactFile: File? = null) {
        val targetPath = artifactFile?.takeIf { it.exists() && it.isFile }?.absolutePath
        val label = artifactFile?.name ?: _uiState.value.activeProject?.name ?: "Project"
        _uiState.update {
            it.copy(
                activeSheet = ActiveModalSheet.PLAY_STORE_GUIDE,
                playStoreComplianceTargetLabel = label,
                playStoreComplianceArtifactPath = targetPath,
                isCheckingPlayStoreCompliance = true
            )
        }
        runPlayStoreComplianceCheck(artifactFile)
    }

    fun recheckPlayStoreCompliance() {
        val artifact = _uiState.value.playStoreComplianceArtifactPath?.let { File(it) }?.takeIf { it.exists() }
        _uiState.update { it.copy(isCheckingPlayStoreCompliance = true) }
        runPlayStoreComplianceCheck(artifact)
    }

    private fun runPlayStoreComplianceCheck(artifactFile: File?) {
        val state = _uiState.value
        val projectDir = state.activeProject?.rootPath?.let { File(it) }
        val hasKeystore = state.keystoreMetadata != null || state.githubSyncState.autoSignState.hasKeystoreReady
        viewModelScope.launch {
            val report = withContext(Dispatchers.IO) {
                PlayStoreAabComplianceChecker.inspect(
                    projectDir = projectDir,
                    artifactFile = artifactFile,
                    hasKeystoreConfigured = hasKeystore
                )
            }
            _uiState.update {
                it.copy(
                    playStoreComplianceReport = report,
                    playStoreComplianceTargetLabel = report.targetLabel,
                    isCheckingPlayStoreCompliance = false
                )
            }
        }
    }

    // === Stage 25: 7 Built-In Default Pro Plugins ===

    private val localhostPreviewServer = LocalhostPreviewServer()

    fun toggleBuiltInProPlugin(pluginId: BuiltInProPluginId, enabled: Boolean) {
        val nextSet = _uiState.value.enabledBuiltInProPlugins.toMutableSet().apply {
            if (enabled) add(pluginId) else remove(pluginId)
        }
        _uiState.update { it.copy(enabledBuiltInProPlugins = nextSet) }
        if (pluginId == BuiltInProPluginId.LOCALHOST_SERVER && !enabled) {
            stopLocalhostServer()
        }
        viewModelScope.launch {
            prefsStore.setBuiltInProPluginEnabled(pluginId, enabled)
        }
    }

    fun formatActiveFileWithBuiltInFormatter() {
        val active = _uiState.value.activeTab ?: run {
            showMessage("Open a code file first to format.")
            return
        }
        if (active.isReadOnly) {
            showMessage("This file is read-only.")
            return
        }
        val indentSize = _uiState.value.ideSettings.tabSize.coerceIn(2, 8)
        val formatted = BuiltInCodeFormatter.format(active.content, active.fileName, indentSize)
        if (formatted == active.content) {
            showMessage("Code is already cleanly formatted.")
            return
        }
        onEditorContentEdited(formatted)
        _uiState.update { st ->
            st.copy(
                openTabs = st.openTabs.map { tab ->
                    if (tab.relativePath == active.relativePath) {
                        tab.copy(content = formatted, versionToken = nextVersionToken())
                    } else tab
                }
            )
        }
        showMessage("Formatted ${active.fileName}")
    }

    fun insertProSnippet(snippet: ProSnippetItem) {
        val active = _uiState.value.activeTab
        if (active == null || active.tabKind != EditorTabKind.CODE) {
            showMessage("Open a code file to insert snippet.")
            return
        }
        dismissSheet()
        _editorCommands.tryEmit(EditorCommand.InsertSymbol(snippet.code))
        showMessage("Inserted ${snippet.title}")
    }

    fun startLocalhostServer() {
        val project = _uiState.value.activeProject ?: run {
            _uiState.update { it.copy(localhostServerError = "Open a workspace project first.") }
            return
        }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val port = localhostPreviewServer.start(File(project.rootPath), preferredPort = 8080)
                    "http://127.0.0.1:$port"
                }
            }
            result.onSuccess { url ->
                _uiState.update {
                    it.copy(
                        isLocalhostServerRunning = true,
                        localhostServerUrl = url,
                        localhostServerError = null
                    )
                }
                showMessage("Localhost server started at $url")
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLocalhostServerRunning = false,
                        localhostServerUrl = null,
                        localhostServerError = err.message ?: "Could not start server"
                    )
                }
            }
        }
    }

    fun stopLocalhostServer() {
        localhostPreviewServer.stop()
        _uiState.update {
            it.copy(
                isLocalhostServerRunning = false,
                localhostServerUrl = null,
                localhostServerError = null
            )
        }
    }

    // ---- Stage 26: Tools Hub Pro & GitHub Manager Pro ----

    fun togglePinnedTool(toolId: String) {
        viewModelScope.launch {
            prefsStore.togglePinnedTool(toolId)
        }
    }

    fun recordRecentTool(toolId: String) {
        viewModelScope.launch {
            prefsStore.recordRecentTool(toolId)
        }
    }

    fun togglePinnedGitHubRepo(repoFullName: String) {
        viewModelScope.launch {
            prefsStore.togglePinnedGitHubRepo(repoFullName)
        }
    }

    fun setGitHubConflictResolution(relativePath: String, resolution: GitHubConflictResolution) {
        _uiState.update { s ->
            val updatedResolutions = s.githubSyncState.conflictResolutions.toMutableMap().apply {
                put(relativePath, resolution)
            }
            val updatedChanges = s.githubSyncState.changes.map { ch ->
                if (ch.relativePath == relativePath) ch.copy(conflictResolution = resolution) else ch
            }
            s.copy(
                githubSyncState = s.githubSyncState.copy(
                    conflictResolutions = updatedResolutions,
                    changes = updatedChanges
                )
            )
        }
        showMessage(
            when (resolution) {
                GitHubConflictResolution.KEEP_LOCAL -> "Conflict choice: Keep Local for $relativePath"
                GitHubConflictResolution.USE_REMOTE -> "Conflict choice: Use Remote for $relativePath"
            }
        )
    }

    fun deleteGitHubBranch(branchName: String, confirmedBranchName: String) {
        val live = _uiState.value.githubLiveState
        val repo = live.selectedRepo ?: return
        viewModelScope.launch {
            val token = withContext(Dispatchers.IO) { githubTokenStore.readDecryptedToken() } ?: return@launch
            _uiState.update { s -> s.copy(githubLiveState = s.githubLiveState.copy(isBusy = true, statusError = null)) }
            val res = withContext(Dispatchers.IO) {
                GitHubLiveContentsClient.deleteBranch(
                    owner = repo.owner,
                    repo = repo.name,
                    branchName = branchName,
                    defaultBranch = repo.defaultBranch,
                    confirmedBranchName = confirmedBranchName,
                    token = token
                )
            }
            res.onSuccess { msg ->
                val remaining = _uiState.value.githubLiveState.branches.filterNot { it.name == branchName }
                githubLiveCache.putBranches(repo.fullName, remaining)
                val nextBranch = if (_uiState.value.githubLiveState.selectedBranch == branchName) {
                    repo.defaultBranch.ifBlank { remaining.firstOrNull()?.name.orEmpty() }
                } else {
                    _uiState.value.githubLiveState.selectedBranch
                }
                _uiState.update { s ->
                    s.copy(
                        githubLiveState = s.githubLiveState.copy(
                            isBusy = false,
                            branches = remaining,
                            selectedBranch = nextBranch,
                            currentDirPath = "",
                            statusError = null
                        )
                    )
                }
                showMessage(msg)
                loadGitHubDirectory(path = "", forceRefresh = true)
            }.onFailure { err ->
                setGitHubLiveError(err.message ?: "Failed to delete branch '$branchName'.")
            }
        }
    }

    fun quickCommitActiveFileToGitHub() {
        val live = _uiState.value.githubLiveState
        val repo = live.selectedRepo ?: run {
            showMessage("Select a GitHub repository first.")
            return
        }
        val branch = live.selectedBranch.ifBlank { repo.defaultBranch }
        val activeTab = _uiState.value.activeTab?.takeIf { it.tabKind == EditorTabKind.CODE } ?: run {
            showMessage("Open a code file in the editor to quick-commit.")
            return
        }
        val targetPath = activeTab.relativePath.trimStart('/')
        if (targetPath.isBlank()) {
            showMessage("Active file has no valid path.")
            return
        }
        viewModelScope.launch {
            val token = withContext(Dispatchers.IO) { githubTokenStore.readDecryptedToken() } ?: run {
                setGitHubLiveError("Sign in to GitHub first to quick-commit.")
                return@launch
            }
            _uiState.update { s -> s.copy(githubLiveState = s.githubLiveState.copy(isBusy = true, statusError = null)) }
            val result = withContext(Dispatchers.IO) {
                GitHubLiveContentsClient.quickCommitActiveFile(
                    owner = repo.owner,
                    repo = repo.name,
                    branch = branch,
                    path = targetPath,
                    contentText = activeTab.content,
                    commitMessage = "Quick commit ${activeTab.fileName} via CodeForge IDE",
                    token = token
                )
            }
            when (result) {
                is GitHubCommitResult.Success -> {
                    _uiState.update { s -> s.copy(githubLiveState = s.githubLiveState.copy(isBusy = false, statusError = null)) }
                    showMessage("Committed ${activeTab.fileName} to ${repo.fullName}@$branch (${result.commitSha.take(7)})")
                    loadGitHubDirectory(path = live.currentDirPath, forceRefresh = true)
                }
                is GitHubCommitResult.Conflict -> {
                    setGitHubLiveError(result.message)
                }
                is GitHubCommitResult.Error -> {
                    setGitHubLiveError(result.message)
                }
            }
        }
    }

    private fun pushRecentFile(current: List<String>, path: String): List<String> {
        return (listOf(path) + current.filterNot { it == path }).take(20)
    }

    private fun nextVersionToken(): Long {
        versionCounter += 1L
        return versionCounter
    }
}
