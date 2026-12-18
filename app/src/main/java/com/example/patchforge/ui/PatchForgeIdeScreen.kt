package com.example.patchforge.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.patchforge.editor.SoraEditorHost
import com.example.patchforge.engine.HashlineEngine
import com.example.patchforge.extplugins.ExternalGrammarLoader
import com.example.patchforge.extplugins.ExternalPluginType
import com.example.patchforge.guide.BeginnerMilestone
import com.example.patchforge.guide.ErrorSourceType
import com.example.patchforge.guide.GuideScreenId
import com.example.patchforge.lsp.LspConnectionState
import com.example.patchforge.plugin.local.LogSeverity
import com.example.patchforge.plugin.toolchain.ToolchainSlot
import com.example.patchforge.plugins.BuiltInProPluginId
import com.example.patchforge.plugins.CodeSymbolExtractor
import com.example.patchforge.plugins.InlineErrorLensAnalyzer
import com.example.patchforge.search.IdeCommandId
import com.example.patchforge.smarteditor.EditorSmartExtrasEngine
import com.example.patchforge.theme.CodeForgeThemePresets
import com.example.patchforge.ui.components.AiPatcherFullScreen
import com.example.patchforge.ui.components.AppIconGeneratorSheet
import com.example.patchforge.ui.components.AppLockOverlayScreen
import com.example.patchforge.ui.components.AutopilotHubSheet
import com.example.patchforge.ui.components.BreadcrumbFileBrowserSheet
import com.example.patchforge.ui.components.BuildConsoleSheet
import com.example.patchforge.ui.components.BuildFeaturesSheet
import com.example.patchforge.ui.components.CodeMapOutlineSheet
import com.example.patchforge.ui.components.CommandPaletteSheet
import com.example.patchforge.ui.components.ComposeWireframePreviewSheet
import com.example.patchforge.ui.components.DrawerRailTab
import com.example.patchforge.ui.components.FeatureStoreSheet
import com.example.patchforge.ui.components.FileActionsSheet
import com.example.patchforge.ui.components.GitHubWorkspaceSheet
import com.example.patchforge.ui.components.GuideOverlaySheet
import com.example.patchforge.ui.components.GuidedTestApkWizardSheet
import com.example.patchforge.ui.components.IdeTopBarAndTabs
import com.example.patchforge.ui.components.InlineErrorLensPill
import com.example.patchforge.ui.components.LanguageModePickerSheet
import com.example.patchforge.ui.components.LocalhostServerSheet
import com.example.patchforge.ui.components.LogcatViewerSheet
import com.example.patchforge.ui.components.LspSettingsSheet
import com.example.patchforge.ui.components.MarkdownPreviewSheet
import com.example.patchforge.ui.components.OfflineBuildsVaultSheet
import com.example.patchforge.ui.components.PerformanceAuditSheet
import com.example.patchforge.ui.components.PlayStoreAutoSignDialog
import com.example.patchforge.ui.components.PlayStoreGuideSheet
import com.example.patchforge.ui.components.PluginManagerSheet
import com.example.patchforge.ui.components.PluginStoreSheet
import com.example.patchforge.ui.components.PluginWebToolSheet
import com.example.patchforge.ui.components.ProBuildDashboardSheet
import com.example.patchforge.ui.components.ProjectExplorerDrawer
import com.example.patchforge.ui.components.ProjectWizardSheet
import com.example.patchforge.ui.components.PythonRunnerSheet
import com.example.patchforge.ui.components.QuickSymbolBar
import com.example.patchforge.ui.components.QuickSymbolCustomizerSheet
import com.example.patchforge.ui.components.ReleaseHelperSheet
import com.example.patchforge.ui.components.RemoteServerSheet
import com.example.patchforge.ui.components.RunPythonPill
import com.example.patchforge.ui.components.RunningProcessesSheet
import com.example.patchforge.ui.components.SafLinkedFolderDialog
import com.example.patchforge.ui.components.SelectionUtilitySheet
import com.example.patchforge.ui.components.SettingsHubSheet
import com.example.patchforge.ui.components.SnippetsProSheet
import com.example.patchforge.ui.components.SplashStudioSheet
import com.example.patchforge.ui.components.StickyBreadcrumbsBar
import com.example.patchforge.ui.components.SvgStudioSheet
import com.example.patchforge.ui.components.TerminalTabView
import com.example.patchforge.ui.components.ThemeStudioSheet
import com.example.patchforge.ui.components.GitHubSyncSheet
import com.example.patchforge.ui.components.ToolsHubActionId
import com.example.patchforge.ui.components.ToolsHubSheet
import com.example.patchforge.ui.components.WebLivePreviewSheet
import com.example.patchforge.ui.components.WelcomeTabScreen
import com.example.patchforge.ui.components.WorkflowPackSheet
import com.example.patchforge.ui.components.XmlLayoutPreviewSheet
import com.example.patchforge.ui.i18n.IdeStrKey
import com.example.patchforge.ui.i18n.IdeUiStrings
import com.example.patchforge.ui.state.ActiveModalSheet
import com.example.patchforge.ui.state.PatchForgeViewModel
import com.example.patchforge.workspace.CodeLanguage
import com.example.patchforge.workspace.EditorTabKind
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Slider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.graphics.Color
import java.io.File
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun PatchForgeIdeScreen(
    viewModel: PatchForgeViewModel
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current

    var pendingKeystoreAlias by remember { mutableStateOf("upload") }
    var pendingToolchainSlot by remember { mutableStateOf<ToolchainSlot?>(null) }
    var pendingArtifactExportPath by remember { mutableStateOf<String?>(null) }
    var pendingLocalBuildPasswords by remember { mutableStateOf<Pair<String?, String?>?>(null) }
    var pendingSamplePluginExportType by remember { mutableStateOf("web_tool") }
    var pendingInsertFolderRelPath by remember { mutableStateOf("") }
    var showQuickCreateFileDialog by remember { mutableStateOf(false) }
    var quickCreateFilePath by remember { mutableStateOf("") }
    var pendingCloseTerminalTabPath by remember { mutableStateOf<String?>(null) }
    var showExitConfirmDialog by remember { mutableStateOf(false) }
    var showSafLinkedFolderDialog by remember { mutableStateOf(false) }

    BackHandler(
        enabled = state.ideSettings.confirmBeforeExit &&
            state.activeSheet == ActiveModalSheet.NONE &&
            !drawerState.isOpen &&
            state.activeGuideScreen == null &&
            !state.isAppLocked &&
            pendingCloseTerminalTabPath == null &&
            !showExitConfirmDialog
    ) {
        showExitConfirmDialog = true
    }

    fun copyScrubbedErrorToGemini(sourceType: ErrorSourceType, rawLines: List<String>) {
        val bundle = viewModel.buildScrubbedGeminiErrorBundle(sourceType, rawLines)
        clipboardManager.setText(AnnotatedString(bundle))
        viewModel.showMessage("Copied secret-scrubbed Error Bundle — paste directly into Gemini!")
    }

    // Auto-dismiss status banner after 3.5 seconds
    LaunchedEffect(state.statusBannerMessage) {
        if (state.statusBannerMessage != null) {
            delay(3500L)
            viewModel.dismissStatusBanner()
        }
    }

    // Stage 12: Lifecycle Auto-Lock Observer (ON_STOP -> record background timestamp, ON_START -> check timeout)
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> viewModel.onAppBackgrounded(isStop = false)
                Lifecycle.Event.ON_STOP -> viewModel.onAppBackgrounded(isStop = true)
                Lifecycle.Event.ON_RESUME -> viewModel.onAppResumed()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Android 13+ POST_NOTIFICATIONS permission launcher for Foreground Build notifications
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val creds = pendingLocalBuildPasswords
        pendingLocalBuildPasswords = null
        if (!granted) {
            viewModel.showMessage("Notification permission denied — build progress stays visible in Build Console.")
        }
        if (creds != null) {
            viewModel.startLocalOfflineBuild(creds.first, creds.second)
        }
    }

    fun launchLocalBuildWithNotificationCheck(storePassword: String?, keyPassword: String?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                pendingLocalBuildPasswords = storePassword to keyPassword
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        viewModel.startLocalOfflineBuild(storePassword, keyPassword)
    }

    // SAF ActivityResultLaunchers (Zero broad storage permissions required)
    val importZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val name = queryDisplayName(context, uri) ?: "imported_project.zip"
            viewModel.importProjectFromZip(uri, name)
            viewModel.markMilestoneCompleted(BeginnerMilestone.IMPORT_PROJECT)
        }
    }

    val importAutopilotZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val name = queryDisplayName(context, uri) ?: "imported_project.zip"
            viewModel.runAutopilotImportZipAndAudit(uri, name)
        }
    }

    val importWorkflowPackZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val name = queryDisplayName(context, uri) ?: "workflow_pack.zip"
            viewModel.importWorkflowPackFromLocalZip(uri, name)
        }
    }

    val importFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri: Uri? ->
        if (treeUri != null) {
            val name = treeUri.lastPathSegment?.substringAfterLast(':')?.substringAfterLast('/')
                ?: "imported_folder"
            viewModel.importProjectFromFolder(treeUri, name)
            viewModel.markMilestoneCompleted(BeginnerMilestone.IMPORT_PROJECT)
        }
    }

    var pendingExportProjectId by remember { mutableStateOf<String?>(null) }
    val exportZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { destUri: Uri? ->
        val targetProjectId = pendingExportProjectId
        pendingExportProjectId = null
        if (destUri != null) {
            if (targetProjectId != null) {
                viewModel.exportProjectToZipById(targetProjectId, destUri)
            } else {
                viewModel.exportActiveProjectToZip(destUri)
            }
        }
    }

    val importKeystoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val name = queryDisplayName(context, uri) ?: "release.jks"
            viewModel.importLocalKeystore(uri, name, pendingKeystoreAlias)
        }
    }

    val importToolchainLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        val slot = pendingToolchainSlot
        pendingToolchainSlot = null
        if (uri != null && slot != null) {
            val name = queryDisplayName(context, uri) ?: "${slot.id}.tar.xz"
            viewModel.importToolchainFromArchive(slot, uri, name)
        }
    }

    val exportArtifactLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { destUri: Uri? ->
        val path = pendingArtifactExportPath
        pendingArtifactExportPath = null
        if (destUri != null && path != null) {
            viewModel.exportBuildArtifactToUri(path, destUri)
        }
    }

    // Zero-permission Android Photo Picker for App Icon Generator (Play Policy compliant)
    val pickIconImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val name = queryDisplayName(context, uri) ?: "icon_source.png"
            viewModel.loadIconSourceBitmap(uri, name)
        }
    }

    // Stage 8 SAF Direct Local File Pickers (PNG/JPG/WebP/SVG for App Icon, SVG Studio & Splash Studio)
    val uploadDirectIconFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val name = queryDisplayName(context, uri) ?: "local_icon.png"
            viewModel.loadIconSourceBitmap(uri, name)
        }
    }

    val importLocalSvgLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val name = queryDisplayName(context, uri) ?: "vector.svg"
            viewModel.loadLocalSvgIntoStudio(uri, name)
        }
    }

    val uploadSplashLogoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val name = queryDisplayName(context, uri) ?: "splash_logo.png"
            viewModel.loadSplashCustomLogo(uri, name)
        }
    }

    val uploadGitHubBinaryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val name = queryDisplayName(context, uri) ?: "upload.bin"
            viewModel.uploadBinaryFileToGitHub(uri, name)
        }
    }

    // Stage 10: External Plugin local .zip import & sample .zip export (zero storage permissions)
    val importExternalPluginZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val name = queryDisplayName(context, uri) ?: "external_plugin.zip"
            viewModel.importExternalPluginZip(uri, name)
        }
    }

    val exportSamplePluginZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { destUri: Uri? ->
        if (destUri != null) {
            when (pendingSamplePluginExportType) {
                "grammar_pack" -> viewModel.exportAdditionalLanguageModesPackZipToUri(destUri)
                "acode_compat" -> viewModel.exportSampleAcodePluginZipToUri(destUri)
                "theme" -> viewModel.exportSamplePluginZipToUri(destUri, isThemeSample = true)
                else -> viewModel.exportSamplePluginZipToUri(destUri, isThemeSample = false)
            }
        }
    }

    // Stage 11: Breadcrumb File Browser root `Select document (SAF)` single-file import
    val importSingleSafDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val name = queryDisplayName(context, uri) ?: "imported_document.txt"
            viewModel.importSingleSafDocumentIntoWorkspace(uri, name)
        }
    }

    // Stage 16: Folder Quick Action `Insert File (Import from Phone)` via zero-permission SAF
    val insertIntoFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        val folderPath = pendingInsertFolderRelPath
        pendingInsertFolderRelPath = ""
        if (uri != null) {
            val name = queryDisplayName(context, uri) ?: "imported_file.txt"
            viewModel.importSingleSafDocumentIntoFolder(folderPath, uri, name)
        }
    }

    // Stage 16: Zero-Secret `settings.json` SAF Backup & Restore
    val backupSettingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { destUri: Uri? ->
        if (destUri != null) {
            viewModel.exportSettingsJsonToUri(destUri)
        }
    }

    val restoreSettingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { sourceUri: Uri? ->
        if (sourceUri != null) {
            viewModel.importSettingsJsonFromUri(sourceUri)
        }
    }

    // Stage 19: Import Compose Compiler metrics or benchmark log via zero-permission SAF
    val importPerfMetricsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { sourceUri: Uri? ->
        if (sourceUri != null) {
            val name = queryDisplayName(context, sourceUri) ?: "metrics.txt"
            viewModel.importPerformanceMetricsFromUri(sourceUri, name)
        }
    }

    // Stage 21.3: Play-Protect-Clean SAF Linked Folder picker (Documents/CodeForge)
    val linkSafFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri: Uri? ->
        if (treeUri != null) {
            val hint = treeUri.lastPathSegment?.substringAfterLast(':')?.trim('/')
                ?.takeIf { it.isNotBlank() }
            viewModel.linkSafFolderForActiveProject(treeUri, hint)
        }
    }

    // Stage 22: Play Store Auto-Sign SAF launchers (zero new permissions)
    var playServiceAccountJsonText by remember { mutableStateOf("") }
    val importPlayKeystoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { sourceUri: Uri? ->
        if (sourceUri != null) {
            val name = queryDisplayName(context, sourceUri) ?: "upload-keystore.p12"
            viewModel.importPlayStoreKeystore(sourceUri, name)
        }
    }
    val importPlayServiceAccountLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { sourceUri: Uri? ->
        if (sourceUri != null) {
            runCatching {
                context.contentResolver.openInputStream(sourceUri)?.use { input ->
                    val bytes = input.readBytes()
                    require(bytes.size <= 64 * 1024) { "Service Account JSON exceeds 64 KB limit." }
                    String(bytes, java.nio.charset.StandardCharsets.UTF_8)
                }.orEmpty()
            }.onSuccess { text ->
                playServiceAccountJsonText = text
                viewModel.showMessage("Loaded Play Service Account JSON.")
            }.onFailure { err ->
                viewModel.showMessage("Could not read JSON: ${err.message ?: "unknown error"}")
            }
        }
    }
    val exportPlayKeystoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/x-pkcs12")
    ) { destUri: Uri? ->
        if (destUri != null) {
            viewModel.exportPlayStoreKeystoreBackup(destUri)
        }
    }

    var isFileTreeHorizontallyScrolled by remember { mutableStateOf(false) }
    LaunchedEffect(drawerState.isOpen, state.selectedDrawerRailTab) {
        if (!drawerState.isOpen || state.selectedDrawerRailTab != DrawerRailTab.FILES) {
            isFileTreeHorizontallyScrolled = false
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = drawerState.isOpen && !state.isAppLocked &&
            !(isFileTreeHorizontallyScrolled && state.selectedDrawerRailTab == DrawerRailTab.FILES),
        drawerContent = {
            ProjectExplorerDrawer(
                selectedRailTab = state.selectedDrawerRailTab,
                activeProject = state.activeProject,
                projects = state.projects,
                flatFileNodes = state.flatFileNodes,
                dirtyPaths = state.dirtyTabPaths,
                activeTabPath = state.activeTabPath,
                isOnline = state.isOnline,
                searchQuery = state.projectSearchQuery,
                replaceQuery = state.projectReplaceQuery,
                searchOptions = state.projectSearchOptions,
                searchResult = state.projectSearchResult,
                isSearching = state.isProjectSearching,
                activeChunkCount = state.chunks.size,
                alerts = state.alerts,
                onSelectRailTab = viewModel::selectDrawerRailTab,
                onSelectProject = { proj ->
                    viewModel.loadProject(proj, openDefaultFile = true)
                    scope.launch { drawerState.close() }
                },
                onImportZip = {
                    scope.launch { drawerState.close() }
                    importZipLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed", "*/*"))
                },
                onImportFolder = {
                    scope.launch { drawerState.close() }
                    importFolderLauncher.launch(null)
                },
                onImportFromGitHub = { repoUrl, branch ->
                    scope.launch { drawerState.close() }
                    viewModel.importProjectFromGitHub(repoUrl, branch)
                    viewModel.markMilestoneCompleted(BeginnerMilestone.IMPORT_PROJECT)
                },
                onOpenProjectWizard = {
                    scope.launch { drawerState.close() }
                    viewModel.openSheet(ActiveModalSheet.PROJECT_WIZARD)
                },
                onToggleFolder = viewModel::toggleFolderExpanded,
                onCollapseAllFolders = viewModel::collapseAllFolders,
                onOpenFile = { path ->
                    viewModel.openFile(path)
                    scope.launch { drawerState.close() }
                },
                onOpenFileAtLine = { path, line ->
                    viewModel.openFile(path, jumpToLineAfterOpen = line)
                    scope.launch { drawerState.close() }
                },
                onCreateFile = viewModel::createNewFile,
                onCreateFolder = viewModel::createNewFolder,
                onRenameEntry = viewModel::renameWorkspaceEntry,
                onDeleteEntry = viewModel::deleteWorkspaceEntry,
                onUpdateSearchQuery = viewModel::updateProjectSearchQuery,
                onUpdateReplaceQuery = viewModel::updateProjectReplaceQuery,
                onUpdateSearchOptions = viewModel::updateProjectSearchOptions,
                onRunProjectSearch = viewModel::runProjectSearch,
                onReplaceAllAcrossFiles = viewModel::replaceAllAcrossProject,
                onOpenSheetFromDrawer = { sheet ->
                    scope.launch { drawerState.close() }
                    viewModel.openSheet(sheet)
                },
                onClearAlerts = viewModel::clearAlerts,
                onOpenGitHubImportGuide = {
                    scope.launch { drawerState.close() }
                    viewModel.openGuide(GuideScreenId.GITHUB_IMPORT)
                },
                onOpenEditorGuide = {
                    scope.launch { drawerState.close() }
                    viewModel.openGuide(GuideScreenId.EDITOR)
                },
                accountUsername = state.githubLiveState.prefs.account.username,
                isAppLockEnabled = state.appLockConfig.isEnabled,
                onOpenAccountAndSecurity = {
                    scope.launch { drawerState.close() }
                    viewModel.openAccountAndSecuritySheet()
                },
                onOpenHomeTab = {
                    scope.launch { drawerState.close() }
                    viewModel.openWelcomeTab()
                },
                onCloseDrawer = { scope.launch { drawerState.close() } },
                onOpenFolderInTerminal = { folderRel ->
                    scope.launch { drawerState.close() }
                    viewModel.openFolderInTerminal(folderRel)
                },
                onInsertExternalFileIntoFolder = { folderRel ->
                    scope.launch { drawerState.close() }
                    pendingInsertFolderRelPath = folderRel
                    insertIntoFolderLauncher.launch(arrayOf("*/*"))
                },
                onTreeHorizontalScrolledChanged = { scrolled ->
                    isFileTreeHorizontallyScrolled = scrolled
                },
                isSafLinked = state.safLinkedFolderState.binding != null,
                onOpenSafLinkedFolder = {
                    scope.launch { drawerState.close() }
                    showSafLinkedFolderDialog = true
                },
                guideLanguage = state.guideLanguage,
                useMaterialFileIcons = BuiltInProPluginId.MATERIAL_FILE_ICONS in state.enabledBuiltInProPlugins
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            IdeTopBarAndTabs(
                projectName = state.activeProject?.name ?: "PatchForge IDE",
                isOnline = state.isOnline,
                isActiveTabLayoutXml = state.isActiveTabLayoutXml,
                openTabs = state.openTabs,
                activeTabPath = state.activeTabPath,
                activeChunkCount = state.chunks.size,
                isBuildRunning = state.buildConsole.isRunning,
                onOpenDrawer = { scope.launch { drawerState.open() } },
                onSaveActive = viewModel::saveActiveFile,
                onOpenAiPatcher = { viewModel.openSheet(ActiveModalSheet.AI_PATCHER) },
                onOpenCommandPalette = { cmdMode -> viewModel.openCommandPalette(cmdMode) },
                onOpenFileActions = { viewModel.openSheet(ActiveModalSheet.FILE_ACTIONS) },
                onOpenXmlPreview = viewModel::openXmlLayoutPreview,
                activeSmartPreviewTarget = state.activeSmartPreviewTarget,
                onOpenSmartPreview = viewModel::openSmartPreviewForActiveTab,
                onOpenProBuildDashboard = { viewModel.openSheet(ActiveModalSheet.PRO_BUILD_DASHBOARD) },
                onOpenProjectWizard = { viewModel.openSheet(ActiveModalSheet.PROJECT_WIZARD) },
                onOpenIconGenerator = { viewModel.openSheet(ActiveModalSheet.APP_ICON_GENERATOR) },
                onOpenFeatureStore = { viewModel.openSheet(ActiveModalSheet.FEATURE_STORE) },
                onOpenReleaseHelper = { viewModel.openSheet(ActiveModalSheet.RELEASE_HELPER) },
                onOpenLogcat = { viewModel.openSheet(ActiveModalSheet.LOGCAT_VIEWER) },
                onOpenRunningProcesses = { viewModel.openSheet(ActiveModalSheet.RUNNING_PROCESSES) },
                onExportZip = {
                    val base = state.activeProject?.id ?: "patchforge_project"
                    exportZipLauncher.launch("${base}_patched.zip")
                },
                onImportZip = {
                    importZipLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed", "*/*"))
                },
                onImportFolder = { importFolderLauncher.launch(null) },
                onOpenSelectionTools = { viewModel.openSheet(ActiveModalSheet.SELECTION_TOOLS) },
                onOpenPlugins = { viewModel.openSheet(ActiveModalSheet.PLUGIN_MANAGER) },
                onOpenBuildConsole = { viewModel.openSheet(ActiveModalSheet.BUILD_CONSOLE) },
                onOpenAutopilot = { viewModel.openSheet(ActiveModalSheet.AUTOPILOT_HUB) },
                onOpenWorkflowPacks = { viewModel.openSheet(ActiveModalSheet.WORKFLOW_PACKS) },
                onOpenGitHubLiveWorkspace = { viewModel.openGitHubLiveWorkspace() },
                onOpenRemoteServer = viewModel::openRemoteServerSheet,
                onOpenPluginStore = { viewModel.openSheet(ActiveModalSheet.PLUGIN_STORE) },
                onOpenWelcomeTab = viewModel::openWelcomeTab,
                onOpenTerminalTab = { viewModel.openOrCreateTerminalTab(forceNew = false) },
                onOpenBreadcrumbBrowser = { viewModel.openSheet(ActiveModalSheet.BREADCRUMB_FILE_BROWSER) },
                onOpenToolsHub = { viewModel.openSheet(ActiveModalSheet.TOOLS_HUB) },
                onOpenThemeStudio = { viewModel.openSheet(ActiveModalSheet.THEME_STUDIO) },
                onOpenSettingsHub = { viewModel.openSheet(ActiveModalSheet.SETTINGS_HUB) },
                githubSyncStatus = state.githubSyncState.status,
                githubSyncPendingCount = state.githubSyncState.changes.size,
                onOpenGitHubSync = { viewModel.openGitHubSyncPanel() },
                onOpenDirectOfflineBuild = { viewModel.openSheet(ActiveModalSheet.PRO_BUILD_DASHBOARD) },
                onOpenOfflineBuildsVault = viewModel::openOfflineBuildsVault,
                onOpenPerformanceAudit = { viewModel.openPerformanceAudit() },
                onOpenGuide = { viewModel.openGuide(GuideScreenId.EDITOR) },
                onCreateNewFilePrompt = {
                    quickCreateFilePath = ""
                    showQuickCreateFileDialog = true
                },
                onSelectTab = viewModel::selectTab,
                onCloseTab = { tabPath ->
                    val target = state.openTabs.firstOrNull { it.relativePath == tabPath }
                    if (target != null && target.isTerminalTab && state.ideSettings.confirmTerminalClose) {
                        pendingCloseTerminalTabPath = tabPath
                    } else {
                        viewModel.closeTab(tabPath)
                    }
                },
                lastAutoSavedLabel = state.lastAutoSavedLabel,
                isSafLinked = state.safLinkedFolderState.binding != null,
                onOpenSafLinkedFolder = { showSafLinkedFolderDialog = true },
                guideLanguage = state.guideLanguage,
                useMaterialFileIcons = BuiltInProPluginId.MATERIAL_FILE_ICONS in state.enabledBuiltInProPlugins
            )

            // Resolve active external grammar once for both SoraEditorHost & QuickSymbolBar pill
            val activeTab = state.activeTab
            val activeExternalGrammar = if (activeTab != null && activeTab.tabKind == EditorTabKind.CODE) {
                val shouldCheckExternal = !activeTab.isLanguageOverridden || activeTab.manualGrammarModeId != null
                if (shouldCheckExternal) {
                    ExternalGrammarLoader.resolveGrammarForFile(
                        fileName = activeTab.fileName,
                        manualModeId = activeTab.manualGrammarModeId,
                        allGrammars = state.externalPluginStoreState.allExternalGrammars,
                        byFilename = state.externalPluginStoreState.externalGrammarsByFilename,
                        byExt = state.externalPluginStoreState.externalGrammarsByExt
                    )
                } else null
            } else null

            // Main Editor / Welcome / Interactive Terminal Canvas + Floating Status Toast
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when {
                    state.isLoading -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    activeTab != null && activeTab.tabKind == EditorTabKind.TERMINAL -> {
                        val session = activeTab.terminalSessionId?.let { state.terminalSessions[it] }
                        if (session != null) {
                            TerminalTabView(
                                session = session,
                                onSendCommand = { cmd -> viewModel.sendTerminalCommand(session.sessionId, cmd) },
                                onSendRawInput = { raw -> viewModel.sendTerminalRawInput(session.sessionId, raw) },
                                onHistoryPrevious = viewModel::terminalHistoryPrevious,
                                onHistoryNext = viewModel::terminalHistoryNext,
                                onInterrupt = { viewModel.interruptTerminalSession(session.sessionId) },
                                onRestart = { viewModel.restartTerminalSession(session.sessionId) },
                                onClear = { viewModel.clearTerminalSession(session.sessionId) },
                                onCopyLogsForGemini = {
                                    val tail = viewModel.extractTerminalLogsForGemini(session.sessionId)
                                        .ifEmpty { listOf("Terminal session ${session.title} (no output)") }
                                    copyScrubbedErrorToGemini(ErrorSourceType.BUILD, tail)
                                },
                                onNewTerminalTab = { viewModel.openOrCreateTerminalTab(forceNew = true) },
                                onOpenHelpGuide = { viewModel.openGuide(GuideScreenId.ALPINE_LINUX_TERMINAL) },
                                alpineState = state.alpineState,
                                onSetupAlpineLinux = viewModel::setupAlpineLinux,
                                onLaunchAlpineShell = viewModel::openAlpineShellTab,
                                onUninstallAlpineLinux = viewModel::uninstallAlpineLinux,
                                terminalThemeId = state.ideSettings.terminalThemeId,
                                terminalFontSizeSp = state.ideSettings.terminalFontSizeSp,
                                cursorStyle = state.ideSettings.terminalCursorStyle,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    activeTab != null && activeTab.tabKind == EditorTabKind.CODE -> {
                        val breadcrumbsEnabled = BuiltInProPluginId.STICKY_BREADCRUMBS in state.enabledBuiltInProPlugins
                        val errorLensEnabled = BuiltInProPluginId.INLINE_ERROR_LENS in state.enabledBuiltInProPlugins
                        val breadcrumbs = remember(activeTab.relativePath, activeTab.content, activeTab.cursorLine, breadcrumbsEnabled) {
                            if (breadcrumbsEnabled) {
                                CodeSymbolExtractor.computeBreadcrumbs(activeTab.content, activeTab.fileName, activeTab.cursorLine)
                            } else emptyList()
                        }
                        val errorLensDiagnostics = remember(activeTab.relativePath, activeTab.content, errorLensEnabled) {
                            if (errorLensEnabled) {
                                InlineErrorLensAnalyzer.analyze(activeTab.content, activeTab.fileName)
                            } else emptyList()
                        }
                        Column(modifier = Modifier.fillMaxSize()) {
                            if (breadcrumbsEnabled) {
                                StickyBreadcrumbsBar(
                                    fileName = activeTab.fileName,
                                    breadcrumbs = breadcrumbs,
                                    onJumpToLine = viewModel::jumpToLine,
                                    onOpenCodeMap = { viewModel.openSheet(ActiveModalSheet.CODEMAP_OUTLINE) }
                                )
                            }
                            if (errorLensEnabled && errorLensDiagnostics.isNotEmpty()) {
                                InlineErrorLensPill(
                                    diagnostics = errorLensDiagnostics,
                                    onJumpToLine = viewModel::jumpToLine
                                )
                            }
                            if (BuiltInProPluginId.PYTHON_PRO_RUNNER in state.enabledBuiltInProPlugins &&
                                activeTab.fileName.endsWith(".py", ignoreCase = true)
                            ) {
                                RunPythonPill(
                                    label = IdeUiStrings.text(IdeStrKey.PRO_PYTHON_PILL_LABEL, state.guideLanguage),
                                    fileName = activeTab.fileName,
                                    onRunClick = { viewModel.openSheet(ActiveModalSheet.PYTHON_RUNNER) }
                                )
                            }
                            SoraEditorHost(
                                filePath = activeTab.relativePath,
                                language = activeTab.language,
                                content = activeTab.content,
                                contentVersionToken = activeTab.versionToken,
                                largeFileFastMode = state.largeFileFastMode,
                                wordWrapEnabled = state.wordWrapEnabled,
                                isReadOnly = activeTab.isReadOnly,
                                commands = viewModel.editorCommands,
                                onContentChanged = viewModel::onEditorContentEdited,
                                onCursorChanged = viewModel::onCursorChanged,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                externalTheme = state.externalPluginStoreState.activeThemeTokens,
                                externalGrammar = activeExternalGrammar,
                                editorThemeId = state.ideSettings.editorThemeId,
                                editorFontSizeSp = state.ideSettings.fontSizeSp,
                                tabSize = state.ideSettings.tabSize,
                                showSpaces = state.ideSettings.showSpaces,
                                showIndentGuides = state.ideSettings.showIndentGuides,
                                initialCursorLine = activeTab.cursorLine,
                                initialCursorColumn = activeTab.cursorColumn
                            )
                        }
                    }
                    else -> {
                        // VS Code / Acode-style Welcome Start Screen (when no tabs open OR Welcome tab active)
                        val installedThemes = state.externalPluginStoreState.installedPlugins
                            .filter { it.enabled && it.pluginType == ExternalPluginType.THEME }
                        val activePresetName = state.externalPluginStoreState.activeThemeTokens?.themeName
                            ?: CodeForgeThemePresets.findById(state.ideSettings.appThemeId).displayName
                        WelcomeTabScreen(
                            activeProjectName = state.activeProject?.name ?: "CodeForge Workspace",
                            isNativeCppEngineActive = state.isUsingNativeEngine,
                            recentFiles = state.persistedRecentFiles,
                            activeThemeName = activePresetName,
                            installedThemePlugins = installedThemes,
                            completedMilestones = state.completedMilestones,
                            guideLanguage = state.guideLanguage,
                            onNewFile = {
                                quickCreateFilePath = ""
                                showQuickCreateFileDialog = true
                            },
                            onOpenFileBrowser = { viewModel.openSheet(ActiveModalSheet.BREADCRUMB_FILE_BROWSER) },
                            onImportProjectFolderOrZip = {
                                importZipLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed", "*/*"))
                            },
                            onOpenTerminal = { viewModel.openOrCreateTerminalTab(forceNew = false) },
                            onOpenRecentFile = viewModel::openRecentFileEntry,
                            onOpenCommandPalette = { viewModel.openCommandPalette(true) },
                            onOpenSettings = { viewModel.openSheet(ActiveModalSheet.SETTINGS_HUB) },
                            onApplyThemePlugin = viewModel::applyExternalThemePlugin,
                            onResetDefaultTheme = { viewModel.syncAllThemesToPreset(CodeForgeThemePresets.DEFAULT_THEME_ID) },
                            onOpenPluginStore = { viewModel.openSheet(ActiveModalSheet.PLUGIN_STORE) },
                            onOpenHelpGuide = { viewModel.openGuide(GuideScreenId.WELCOME_AND_BROWSER) },
                            onOpenAutopilot = { viewModel.openSheet(ActiveModalSheet.AUTOPILOT_HUB) },
                            onSelectMilestone = { milestone ->
                                when (milestone) {
                                    BeginnerMilestone.IMPORT_PROJECT -> viewModel.openSheet(ActiveModalSheet.AUTOPILOT_HUB)
                                    BeginnerMilestone.AI_PATCH -> viewModel.openSheet(ActiveModalSheet.AI_PATCHER)
                                    BeginnerMilestone.TEST_APK -> viewModel.openSheet(ActiveModalSheet.GUIDED_TEST_APK_WIZARD)
                                    BeginnerMilestone.PLAY_STORE_AAB -> viewModel.openSheet(ActiveModalSheet.AUTOPILOT_HUB)
                                }
                            },
                            accountUsername = state.githubLiveState.prefs.account.username,
                            isAppLockEnabled = state.appLockConfig.isEnabled,
                            onOpenAccountAndSecurity = viewModel::openAccountAndSecuritySheet,
                            showStepByStepTips = state.showStepByStepTips,
                            dismissedGuideBanners = state.dismissedGuideBanners,
                            onDismissGuideBanner = viewModel::dismissContextualGuideBanner,
                            recentProjects = state.persistedRecentProjects,
                            onOpenRecentProject = viewModel::openRecentProjectEntry,
                            onRemoveRecentFile = viewModel::removeRecentFileEntry,
                            onClearAllRecentFiles = viewModel::clearAllRecentFiles,
                            onRemoveRecentProject = viewModel::removeRecentProjectEntry,
                            onClearAllRecentProjects = viewModel::clearAllRecentProjects,
                            onOpenThemeStudio = { viewModel.openSheet(ActiveModalSheet.THEME_STUDIO) },
                            onOpenToolsHub = { viewModel.openSheet(ActiveModalSheet.TOOLS_HUB) },
                            projectHubCards = state.projectHubCards,
                            activeProjectId = state.activeProject?.id,
                            onNewProjectWizard = { viewModel.openSheet(ActiveModalSheet.PROJECT_WIZARD) },
                            onImportFolderTree = { importFolderLauncher.launch(null) },
                            onOpenWorkspaceProject = { project ->
                                viewModel.loadProject(project, openDefaultFile = true)
                            },
                            onTogglePinProject = viewModel::togglePinProject,
                            onRenameWorkspaceProject = viewModel::renameWorkspaceProject,
                            onExportProjectZip = { project ->
                                pendingExportProjectId = project.id
                                val safeBase = project.name
                                    .replace(Regex("[^A-Za-z0-9_-]"), "_")
                                    .trim('_')
                                    .ifBlank { "project" }
                                exportZipLauncher.launch("${safeBase}_export.zip")
                            },
                            onDeleteWorkspaceProject = viewModel::deleteWorkspaceProject,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                // Floating Status Banner
                androidx.compose.animation.AnimatedVisibility(
                    visible = state.statusBannerMessage != null,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    state.statusBannerMessage?.let { msg ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            shape = RoundedCornerShape(10.dp),
                            tonalElevation = 6.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                TextButton(onClick = viewModel::dismissStatusBanner) {
                                    Text("OK", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }

            // Stage 6 2-Row Swipeable Mobile Coding Bar (hidden while Interactive Terminal is active so Terminal Extra-Keys Bar owns bottom space)
            if (activeTab?.tabKind != EditorTabKind.TERMINAL) {
                val langPillLabel = if (activeTab != null && activeTab.tabKind == EditorTabKind.CODE) {
                    activeExternalGrammar?.displayName ?: activeTab.language.displayName
                } else ""
                val lspPillLabel = when {
                    state.lspState.connectionState == LspConnectionState.CONNECTED -> "LSP: ON"
                    state.lspState.connectionState == LspConnectionState.CONNECTING -> "LSP…"
                    state.lspState.config.enabled -> "LSP"
                    else -> ""
                }
                QuickSymbolBar(
                    cursorLine = state.cursorLine,
                    cursorColumn = state.cursorColumn,
                    totalLines = state.totalLines,
                    engineLabel = if (state.isUsingNativeEngine) "C++17" else "JVM",
                    largeFileFastMode = state.largeFileFastMode,
                    wordWrapEnabled = state.wordWrapEnabled,
                    canUndo = state.canUndo,
                    canRedo = state.canRedo,
                    isBuildRunning = state.buildConsole.isRunning,
                    hasBuildLogs = state.buildConsole.logs.isNotEmpty(),
                    isActiveTabLayoutXml = state.isActiveTabLayoutXml,
                    onInsertSymbol = viewModel::insertSymbol,
                    onMoveCursor = viewModel::moveCursor,
                    onClearSelection = viewModel::clearEditorSelection,
                    onHideKeyboard = viewModel::hideSoftKeyboard,
                    onUndo = viewModel::performAtomicUndo,
                    onRedo = viewModel::performAtomicRedo,
                    onSaveActive = viewModel::saveActiveFile,
                    onOpenSearch = {
                        viewModel.selectDrawerRailTab(DrawerRailTab.SEARCH)
                        scope.launch { drawerState.open() }
                    },
                    onToggleFastMode = viewModel::toggleLargeFileFastMode,
                    onToggleWordWrap = viewModel::toggleWordWrap,
                    onOpenXmlPreview = viewModel::openXmlLayoutPreview,
                    onOpenProBuildDashboard = { viewModel.openSheet(ActiveModalSheet.PRO_BUILD_DASHBOARD) },
                    onOpenBuildConsole = { viewModel.openSheet(ActiveModalSheet.BUILD_CONSOLE) },
                    onOpenSelectionTools = { viewModel.openSheet(ActiveModalSheet.SELECTION_TOOLS) },
                    activeLanguageModeLabel = langPillLabel,
                    isLanguageModeOverridden = activeTab?.isLanguageOverridden == true,
                    onOpenLanguageModePicker = { viewModel.openSheet(ActiveModalSheet.LANGUAGE_MODE_PICKER) },
                    isActiveTabHtml = state.isActiveTabHtml,
                    isActiveTabMarkdown = state.isActiveTabMarkdown,
                    onOpenHtmlPreview = viewModel::openHtmlLivePreview,
                    onOpenMarkdownPreview = viewModel::openMarkdownPreview,
                    quickSymbolConfig = state.quickSymbolConfig,
                    onOpenCustomizeQuickBar = { viewModel.openSheet(ActiveModalSheet.QUICK_SYMBOL_CUSTOMIZER) },
                    onExpandEmmet = viewModel::expandEmmetAtCursor,
                    rainbowBracketsEnabled = state.rainbowBracketsEnabled,
                    rainbowBracketAnalysis = state.rainbowBracketAnalysis,
                    onToggleRainbowBrackets = viewModel::toggleRainbowBrackets,
                    detectedColorChips = state.detectedColorChips,
                    onColorChipClicked = viewModel::openColorChipPicker,
                    lspStatusLabel = lspPillLabel,
                    isLspConnected = state.lspState.connectionState == LspConnectionState.CONNECTED,
                    onOpenLspSettings = { viewModel.openSheet(ActiveModalSheet.LSP_SETTINGS) }
                )
            }
        }
    }

    // Quick Create File Dialog (accessible from Overflow Menu)
    if (showQuickCreateFileDialog) {
        AlertDialog(
            onDismissRequest = { showQuickCreateFileDialog = false },
            title = { Text("Create New File") },
            text = {
                OutlinedTextField(
                    value = quickCreateFilePath,
                    onValueChange = { quickCreateFilePath = it },
                    label = { Text("Relative path (e.g. app/src/main/java/Helper.kt)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleaned = quickCreateFilePath.trim()
                        if (cleaned.isNotEmpty()) {
                            viewModel.createNewFile(cleaned)
                            showQuickCreateFileDialog = false
                        }
                    }
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showQuickCreateFileDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Active Modal Bottom Sheets
    when (state.activeSheet) {
        ActiveModalSheet.AI_PATCHER -> {
            val activePatchTargetPath = state.selectedChunk?.targetFilePath ?: state.activeTabPath
            var patchPreviewContent by remember(activePatchTargetPath) {
                mutableStateOf(state.openTabs.firstOrNull { it.relativePath == activePatchTargetPath }?.content)
            }
            LaunchedEffect(activePatchTargetPath, state.openTabs) {
                patchPreviewContent = if (activePatchTargetPath != null) {
                    viewModel.readFileContentForPreview(activePatchTargetPath)
                } else {
                    null
                }
            }
            AiPatcherFullScreen(
                rawInput = state.rawAiInput,
                chunks = state.chunks,
                selectedChunk = state.selectedChunk,
                evaluations = state.evaluations,
                overlapWarnings = state.overlapWarnings,
                flexibleIndentEnabled = state.flexibleIndentEnabled,
                bilingualOdiaEnabled = state.bilingualOdiaEnabled,
                isNativeCppEngineActive = state.isUsingNativeEngine,
                canUndo = state.canUndo,
                canRedo = state.canRedo,
                activeWorkspaceFilePath = state.activeTabPath,
                selectedTargetFileContent = patchPreviewContent,
                allWorkspacePaths = state.allRelativeFilePaths,
                guideLanguage = state.guideLanguage,
                onDismiss = viewModel::dismissSheet,
                onUndo = viewModel::performAtomicUndo,
                onRedo = viewModel::performAtomicRedo,
                onOpenGuide = { viewModel.openGuide(GuideScreenId.AI_PATCHER) },
                onCopyErrorForGemini = { detail ->
                    copyScrubbedErrorToGemini(ErrorSourceType.AI_PATCH, detail.lines())
                },
                onRawInputChanged = viewModel::updateRawAiInput,
                onClearAll = viewModel::clearAiPatcher,
                onParseAiResponse = viewModel::parseAiResponse,
                onToggleFlexibleIndent = viewModel::toggleFlexibleIndent,
                onToggleBilingualOdia = viewModel::toggleBilingualOdia,
                onSelectChunk = viewModel::selectChunk,
                onAssignChunkTarget = viewModel::assignChunkTargetFile,
                onUpdateChunkCode = viewModel::updateChunkCode,
                onDeleteChunk = viewModel::deleteChunk,
                onStepOccurrence = viewModel::stepChunkOccurrence,
                onAutoSort = viewModel::autoSortChunks,
                onFixAllChunks = viewModel::autoFixAllChunks,
                onApplySingleChunk = viewModel::applySingleChunk,
                onApplyReplaceAllForChunk = viewModel::applyReplaceAllForChunk,
                onApplyAllChunks = {
                    viewModel.applyAllChunksAtomically()
                    viewModel.markMilestoneCompleted(BeginnerMilestone.AI_PATCH)
                },
                onSelectFuzzyCandidate = viewModel::selectFuzzyCandidate,
                onDiagnosticFixLine = viewModel::diagnosticFixLine,
                onDiagnosticInsertLine = viewModel::diagnosticInsertLine,
                onDiagnosticDeleteLine = viewModel::diagnosticDeleteLine,
                onDiagnosticExpandContext = { chunkId -> viewModel.diagnosticExpandContext(chunkId, 3) },
                onAutoFixChunk = viewModel::autoFixChunk,
                strictAllOrNothingEnabled = state.strictAllOrNothingEnabled,
                onToggleStrictAllOrNothing = viewModel::setStrictAllOrNothingEnabled,
                onConfirmOccurrence = viewModel::confirmChunkOccurrence,
                onCopyAiFixPrompt = { chunkId ->
                    viewModel.buildCorrectiveFixPrompt(chunkId) { prompt ->
                        clipboardManager.setText(AnnotatedString(prompt))
                        viewModel.showMessage("Copied AI Fix Prompt (${prompt.length} chars)")
                    }
                },
                showStepByStepTips = state.showStepByStepTips,
                dismissedGuideBanners = state.dismissedGuideBanners,
                onDismissGuideBanner = viewModel::dismissContextualGuideBanner
            )
        }
        ActiveModalSheet.SELECTION_TOOLS -> {
            SelectionUtilitySheet(
                fileName = state.activeTab?.fileName ?: "No file",
                totalLines = state.totalLines,
                currentLine = state.cursorLine,
                onDismiss = viewModel::dismissSheet,
                onJumpToLine = viewModel::jumpToLine,
                onSelectLineRange = viewModel::selectLineRange,
                onCopyLineRange = { from, to, label, useHashline ->
                    viewModel.selectAndCopyRange(from, to) { slice ->
                        val formatted = if (useHashline) {
                            HashlineEngine.formatWithHashlines(slice, startLine1Based = from)
                        } else {
                            slice
                        }
                        clipboardManager.setText(AnnotatedString(formatted))
                        val suffix = if (useHashline) " (Hashline)" else ""
                        viewModel.showMessage("Copied $label$suffix (${formatted.length} chars)")
                    }
                },
                onOpenGuide = { viewModel.openGuide(GuideScreenId.SELECTION_TOOLS) }
            )
        }
        ActiveModalSheet.RELEASE_HELPER -> {
            ReleaseHelperSheet(
                releaseInfo = state.releaseInfo,
                guardrails = state.releaseGuardrails,
                bumpPreview = state.versionBumpPreview,
                keystoreMetadata = state.keystoreMetadata,
                onDismiss = viewModel::dismissSheet,
                onOpenGuide = { viewModel.openGuide(GuideScreenId.RELEASE_HELPER) },
                onRequestBumpPreview = viewModel::previewVersionBump,
                onConfirmBump = viewModel::confirmVersionBump,
                onCancelBump = viewModel::cancelVersionBumpPreview,
                onPickKeystore = { alias ->
                    pendingKeystoreAlias = alias
                    importKeystoreLauncher.launch(arrayOf("*/*"))
                },
                onUpdateKeystoreAlias = viewModel::updateKeystoreAlias,
                onRemoveKeystore = viewModel::removeLocalKeystore
            )
        }
        ActiveModalSheet.PLUGIN_MANAGER -> {
            PluginManagerSheet(
                isOnline = state.isOnline,
                toolchainStatuses = state.toolchainStatuses,
                resolvedReleases = state.resolvedToolchainReleases,
                isCheckingReleases = state.isCheckingToolchainReleases,
                selectedBuildType = state.selectedBuildType,
                localOfflineMode = state.localBuildOfflineMode,
                hasKeystoreConfigured = state.keystoreMetadata != null,
                githubConfig = state.githubConfig,
                isBuildRunning = state.buildConsole.isRunning,
                onDismiss = viewModel::dismissSheet,
                onOpenBuildConsole = { viewModel.openSheet(ActiveModalSheet.BUILD_CONSOLE) },
                onSelectBuildType = viewModel::setSelectedBuildType,
                onToggleOfflineMode = viewModel::setLocalOfflineMode,
                onCheckLatestReleases = viewModel::checkLatestOpenSourceToolchainReleases,
                onDownloadToolchainOnline = { slot, url -> viewModel.downloadToolchainOnline(slot, url) },
                onImportToolchainOffline = { slot ->
                    pendingToolchainSlot = slot
                    importToolchainLauncher.launch(arrayOf("*/*"))
                },
                onVerifyToolchain = viewModel::verifyToolchain,
                onDeleteToolchain = viewModel::deleteToolchain,
                onStartLocalBuild = { storePw, keyPw ->
                    launchLocalBuildWithNotificationCheck(storePw, keyPw)
                },
                onSaveGitHubConfig = viewModel::saveGitHubConfig,
                onClearGitHubToken = viewModel::clearGitHubToken,
                onStartGitHubBuild = viewModel::startGitHubCloudBuild,
                isGitHubLivePluginEnabled = state.githubLiveState.prefs.livePluginEnabled,
                onToggleGitHubLivePlugin = viewModel::setGitHubLivePluginEnabled,
                onOpenGitHubLiveWorkspace = { viewModel.openGitHubLiveWorkspace() },
                onOpenGuide = { viewModel.openGuide(GuideScreenId.PLUGIN_MANAGER) }
            )
        }
        ActiveModalSheet.BUILD_CONSOLE -> {
            BuildConsoleSheet(
                consoleState = state.buildConsole,
                guideLanguage = state.guideLanguage,
                onDismiss = viewModel::dismissSheet,
                onCancelBuild = viewModel::cancelActiveBuild,
                onClearLogs = viewModel::clearBuildLogs,
                onJumpToError = viewModel::openErrorLocation,
                onInstallApk = viewModel::installBuiltApk,
                onExportArtifact = { artifactPath, suggestedName ->
                    pendingArtifactExportPath = artifactPath
                    exportArtifactLauncher.launch(suggestedName)
                },
                onCopyErrorForGemini = {
                    val errLines = state.buildConsole.logs
                        .filter { it.severity == LogSeverity.ERROR || it.severity == LogSeverity.WARN }
                        .takeLast(35)
                        .map { it.text }
                        .ifEmpty { listOf(state.buildConsole.lastResult?.summaryMessage ?: "Build failed") }
                    copyScrubbedErrorToGemini(ErrorSourceType.BUILD, errLines)
                },
                onOpenGuide = { viewModel.openGuide(GuideScreenId.BUILD_CONSOLE) }
            )
        }
        ActiveModalSheet.PRO_BUILD_DASHBOARD -> {
            ProBuildDashboardSheet(
                workspaceName = state.activeProject?.name ?: "PatchForge Workspace",
                isOnline = state.isOnline,
                projectGitHubConfig = state.projectGitHubConfig,
                selectedBuildType = state.selectedBuildType,
                releaseInfo = state.releaseInfo,
                consoleState = state.buildConsole,
                buildHistory = state.buildHistory,
                guideLanguage = state.guideLanguage,
                installedWorkflowPacks = state.installedWorkflowPacks,
                selectedWorkflowPackId = state.selectedWorkflowPackId,
                onDismiss = viewModel::dismissSheet,
                onOpenGuide = { viewModel.openGuide(GuideScreenId.PRO_BUILD_DASHBOARD) },
                onSelectWorkflowPack = viewModel::selectWorkflowPack,
                onOpenWorkflowPacks = { viewModel.openSheet(ActiveModalSheet.WORKFLOW_PACKS) },
                onCopyErrorForGemini = {
                    val errLines = state.buildConsole.logs
                        .filter { it.severity == LogSeverity.ERROR }
                        .takeLast(30)
                        .map { it.text }
                        .ifEmpty { listOf(state.buildConsole.lastResult?.summaryMessage ?: "Build failed") }
                    copyScrubbedErrorToGemini(ErrorSourceType.BUILD, errLines)
                },
                onUpdateProjectGitHubConfig = viewModel::updateProjectGitHubConfig,
                onSelectBuildType = viewModel::setSelectedBuildType,
                onRunLocalBuild = { launchLocalBuildWithNotificationCheck(null, null) },
                onRunAutoGitHubCiBuild = viewModel::startAutoGitHubCiBuild,
                onStopBuild = viewModel::cancelActiveBuild,
                onShowLogs = { viewModel.openSheet(ActiveModalSheet.BUILD_CONSOLE) },
                onOpenPluginStudio = { viewModel.openSheet(ActiveModalSheet.PLUGIN_MANAGER) },
                onOpenBuildFeatures = { viewModel.openSheet(ActiveModalSheet.BUILD_FEATURES) },
                onOpenGitHubActionsUrl = { url ->
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    }.onFailure {
                        viewModel.showMessage("Could not open browser for $url")
                    }
                },
                onInstallApk = viewModel::installBuiltApk,
                onExportArtifact = { artifactPath, suggestedName ->
                    pendingArtifactExportPath = artifactPath
                    exportArtifactLauncher.launch(suggestedName)
                },
                showStepByStepTips = state.showStepByStepTips,
                dismissedGuideBanners = state.dismissedGuideBanners,
                onDismissGuideBanner = viewModel::dismissContextualGuideBanner,
                directBuildEligibility = state.directBuildEligibility,
                isJdk17Ready = state.isJdk17Ready,
                isAndroidSdkReady = state.isAndroidSdkReady,
                isBundletoolReady = state.isBundletoolReady,
                hasKeystoreConfigured = state.keystoreMetadata != null,
                onOpenDirectBuildGuide = { viewModel.openGuide(GuideScreenId.DIRECT_OFFLINE_BUILD) },
                onRunDirectBuild = { target, storePass, keyPass ->
                    viewModel.startDirectLightweightBuild(target, storePass, keyPass)
                },
                vaultArtifactCount = state.vaultArtifacts.size,
                isJdk21Ready = state.isJdk21Ready,
                offlinePreflightReport = state.offlinePreflightReport,
                onOpenOfflineBuildsVault = viewModel::openOfflineBuildsVault,
                onOpenPlayStoreGuide = { viewModel.openPlayStoreGuide() }
            )
            LaunchedEffect(state.activeProject?.id, state.toolchainStatuses) {
                viewModel.refreshOfflinePreflightCheck()
            }
        }
        ActiveModalSheet.PROJECT_WIZARD -> {
            ProjectWizardSheet(
                onDismiss = viewModel::dismissSheet,
                onCreateProject = { spec ->
                    viewModel.createProjectFromWizard(spec)
                    viewModel.markMilestoneCompleted(BeginnerMilestone.IMPORT_PROJECT)
                },
                onOpenGuide = { viewModel.openGuide(GuideScreenId.PROJECT_WIZARD) }
            )
        }
        ActiveModalSheet.APP_ICON_GENERATOR -> {
            AppIconGeneratorSheet(
                appDisplayName = state.activeProject?.name ?: "My App",
                selectedBitmap = state.selectedIconBitmap,
                selectedFileName = state.selectedIconFileName,
                isGenerating = state.isGeneratingIcons,
                onDismiss = viewModel::dismissSheet,
                onPickImageGallery = {
                    pickIconImageLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onUploadDirectLocalFile = {
                    uploadDirectIconFileLauncher.launch(
                        arrayOf("image/png", "image/jpeg", "image/webp", "image/svg+xml")
                    )
                },
                onGenerateIcons = viewModel::generateProjectAdaptiveIcons,
                onOpenGuide = { viewModel.openGuide(GuideScreenId.APP_ICON_GENERATOR) }
            )
        }
        ActiveModalSheet.FEATURE_STORE -> {
            FeatureStoreSheet(
                isOnline = state.isOnline,
                resolvedMavenVersions = state.resolvedMavenVersions,
                isRefreshingVersions = state.isRefreshingMavenVersions,
                onDismiss = viewModel::dismissSheet,
                onOpenGuide = { viewModel.openGuide(GuideScreenId.FEATURE_STORE) },
                onRefreshLatestVersions = viewModel::refreshMavenLatestVersions,
                onInjectDependency = viewModel::injectStoreDependency,
                onInjectPermission = viewModel::injectStorePermission,
                onInsertSnippet = viewModel::insertStoreSnippet
            )
        }
        ActiveModalSheet.XML_LAYOUT_PREVIEW -> {
            XmlLayoutPreviewSheet(
                fileName = state.activeTab?.fileName ?: "layout.xml",
                parseResult = state.xmlPreviewResult,
                onDismiss = viewModel::dismissSheet,
                onOpenGuide = { viewModel.openGuide(GuideScreenId.XML_PREVIEW) }
            )
        }
        ActiveModalSheet.COMMAND_PALETTE -> {
            CommandPaletteSheet(
                allWorkspacePaths = state.allRelativeFilePaths,
                recentPaths = state.recentFilePaths,
                initialCommandMode = state.commandPaletteInitialCommandMode,
                enabledWebToolPlugins = state.externalPluginStoreState.installedPlugins,
                onDismiss = viewModel::dismissSheet,
                onOpenFile = { path ->
                    viewModel.dismissSheet()
                    viewModel.openFile(path)
                },
                onRunCommand = { cmdId ->
                    when (cmdId) {
                        IdeCommandId.OPEN_PROJECT_SEARCH -> {
                            viewModel.dismissSheet()
                            viewModel.selectDrawerRailTab(DrawerRailTab.SEARCH)
                            scope.launch { drawerState.open() }
                        }
                        IdeCommandId.EXPORT_PROJECT_ZIP -> {
                            viewModel.dismissSheet()
                            val base = state.activeProject?.id ?: "patchforge_project"
                            exportZipLauncher.launch("${base}_patched.zip")
                        }
                        IdeCommandId.IMPORT_PLUGIN_ZIP -> {
                            viewModel.dismissSheet()
                            importExternalPluginZipLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed", "*/*"))
                        }
                        IdeCommandId.BACKUP_SETTINGS_JSON -> {
                            viewModel.dismissSheet()
                            backupSettingsLauncher.launch("codeforge_settings.json")
                        }
                        IdeCommandId.RESTORE_SETTINGS_JSON -> {
                            viewModel.dismissSheet()
                            restoreSettingsLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        }
                        else -> viewModel.executePaletteCommand(cmdId)
                    }
                },
                onLaunchWebToolPlugin = { id -> viewModel.launchExternalWebToolPlugin(id) },
                onOpenGuide = { viewModel.openGuide(GuideScreenId.COMMAND_PALETTE) }
            )
        }
        ActiveModalSheet.FILE_ACTIONS -> {
            FileActionsSheet(
                activeTab = state.activeTab,
                wordWrapEnabled = state.wordWrapEnabled,
                totalOpenTabs = state.openTabs.size,
                onDismiss = viewModel::dismissSheet,
                onToggleReadOnly = viewModel::toggleActiveTabReadOnly,
                onToggleWordWrap = viewModel::toggleWordWrap,
                onTogglePinTab = viewModel::toggleActiveTabPin,
                onCloseOtherTabs = viewModel::closeOtherTabs,
                onCloseLeftTabs = viewModel::closeLeftTabs,
                onCloseRightTabs = viewModel::closeRightTabs,
                onFormatCode = viewModel::formatActiveFileCode,
                onOverrideLanguage = viewModel::overrideActiveTabLanguage,
                onConvertNewLineMode = viewModel::convertActiveFileNewLineMode,
                onOpenGotoLine = { viewModel.openSheet(ActiveModalSheet.SELECTION_TOOLS) },
                onInsertSmartColor = { formattedColor ->
                    viewModel.dismissSheet()
                    viewModel.insertSymbol(formattedColor)
                    viewModel.showMessage("Inserted $formattedColor")
                },
                onRenameActiveFile = viewModel::renameActiveTab,
                onShareActiveFile = {
                    val tab = state.activeTab
                    if (tab != null) {
                        val localFile = viewModel.resolveActiveLocalFile()
                        val sharedViaProvider = if (localFile != null) {
                            runCatching {
                                val uri = FileProvider.getUriForFile(
                                    context,
                                    "${context.packageName}.fileprovider",
                                    localFile
                                )
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, tab.fileName)
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Share ${tab.fileName}"))
                                true
                            }.getOrDefault(false)
                        } else false
                        if (!sharedViaProvider) {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, tab.fileName)
                                putExtra(Intent.EXTRA_TEXT, tab.content)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Share ${tab.fileName}"))
                        }
                    }
                },
                onOpenInSvgStudio = { viewModel.openSheet(ActiveModalSheet.SVG_STUDIO) },
                externalSnippets = state.externalPluginStoreState.externalSnippets,
                onInsertExternalSnippet = viewModel::insertExternalPluginSnippet,
                activeLanguageDisplayName = state.activeTab?.let { t ->
                    val ext = if (!t.isLanguageOverridden || t.manualGrammarModeId != null) {
                        ExternalGrammarLoader.resolveGrammarForFile(
                            fileName = t.fileName,
                            manualModeId = t.manualGrammarModeId,
                            allGrammars = state.externalPluginStoreState.allExternalGrammars,
                            byFilename = state.externalPluginStoreState.externalGrammarsByFilename,
                            byExt = state.externalPluginStoreState.externalGrammarsByExt
                        )
                    } else null
                    ext?.displayName ?: t.language.displayName
                },
                onOpenLanguageModePicker = { viewModel.openSheet(ActiveModalSheet.LANGUAGE_MODE_PICKER) },
                onOpenHtmlPreview = viewModel::openHtmlLivePreview,
                onOpenMarkdownPreview = viewModel::openMarkdownPreview,
                onRenamePairedTag = viewModel::requestRenameTagAtCursor,
                onOpenQuickBarCustomizer = { viewModel.openSheet(ActiveModalSheet.QUICK_SYMBOL_CUSTOMIZER) },
                onOpenLspSettings = { viewModel.openSheet(ActiveModalSheet.LSP_SETTINGS) },
                lastModifiedEpochMs = viewModel.getActiveFileLastModifiedMs(),
                onOpenGuide = { viewModel.openGuide(GuideScreenId.FILE_ACTIONS) },
                guideLanguage = state.guideLanguage
            )
        }
        ActiveModalSheet.RUNNING_PROCESSES -> {
            RunningProcessesSheet(
                isNativeCppEngineActive = state.isUsingNativeEngine,
                isBuildRunning = state.buildConsole.isRunning,
                activeBuildStage = state.buildConsole.currentStage,
                activePluginName = state.buildConsole.activePluginName,
                isLogcatStreaming = state.isLogcatStreaming,
                isSearching = state.isProjectSearching,
                onDismiss = viewModel::dismissSheet,
                onStopBuild = viewModel::cancelActiveBuild,
                onStopLogcat = viewModel::stopLogcatStream,
                onOpenGuide = { viewModel.openGuide(GuideScreenId.RUNNING_PROCESSES) }
            )
        }
        ActiveModalSheet.LOGCAT_VIEWER -> {
            LogcatViewerSheet(
                entries = state.logcatEntries,
                isStreaming = state.isLogcatStreaming,
                isPaused = state.isLogcatPaused,
                guideLanguage = state.guideLanguage,
                onDismiss = viewModel::dismissSheet,
                onOpenGuide = { viewModel.openGuide(GuideScreenId.LOGCAT_VIEWER) },
                onTogglePause = viewModel::toggleLogcatPaused,
                onClear = viewModel::clearLogcatEntries,
                onCopyLogs = { text ->
                    clipboardManager.setText(AnnotatedString(text))
                    viewModel.showMessage("Copied filtered Logcat output")
                },
                onCopyErrorForGemini = { errLines ->
                    copyScrubbedErrorToGemini(ErrorSourceType.LOGCAT_CRASH, errLines)
                },
                onJumpToStacktrace = { fileName, line ->
                    viewModel.openErrorLocation(fileName, line)
                }
            )
        }
        ActiveModalSheet.AUTOPILOT_HUB -> {
            AutopilotHubSheet(
                workspaceName = state.activeProject?.name ?: "PatchForge Workspace",
                isOnline = state.isOnline,
                isLocalToolchainReady = state.isLocalArm64ToolchainReady,
                hasGitHubPat = state.githubConfig.hasTokenSaved,
                runState = state.autopilotState,
                installedWorkflowPacks = state.installedWorkflowPacks,
                selectedWorkflowPackId = state.selectedWorkflowPackId,
                onDismiss = viewModel::dismissSheet,
                onOpenGuide = { viewModel.openGuide(GuideScreenId.AUTOPILOT_HUB) },
                onSelectWorkflowPack = viewModel::selectWorkflowPack,
                onOpenWorkflowPacksSheet = { viewModel.openSheet(ActiveModalSheet.WORKFLOW_PACKS) },
                onRunAuditCurrentWorkspace = viewModel::runAutopilotPlayStoreAudit,
                onImportGitHubAndAudit = viewModel::runAutopilotImportGitHubAndAudit,
                onImportZipAndAudit = {
                    importAutopilotZipLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed", "*/*"))
                },
                onRunOneClickAiPatch = viewModel::runAutopilotOneClickAiPatch,
                onOpenFullAiPatcher = { viewModel.openSheet(ActiveModalSheet.AI_PATCHER) },
                onRunOneClickTestApk = viewModel::runAutopilotTestApk,
                onRunOneClickPlayStoreAab = viewModel::runAutopilotPlayStoreAab,
                onConfirmReleaseBumpAndBuild = { override ->
                    viewModel.confirmAutopilotReleaseBumpAndBuild(override)
                },
                onInstallApk = viewModel::installBuiltApk,
                onExportArtifact = { artifactPath, suggestedName ->
                    pendingArtifactExportPath = artifactPath
                    exportArtifactLauncher.launch(suggestedName)
                },
                onCopyErrorForGemini = { err ->
                    copyScrubbedErrorToGemini(ErrorSourceType.BUILD, err.lines())
                },
                guideLanguage = state.guideLanguage,
                showStepByStepTips = state.showStepByStepTips,
                dismissedGuideBanners = state.dismissedGuideBanners,
                onDismissGuideBanner = viewModel::dismissContextualGuideBanner,
                onOpenGuidedTestApkWizard = viewModel::openGuidedTestApkWizard
            )
        }
        ActiveModalSheet.WORKFLOW_PACKS -> {
            WorkflowPackSheet(
                isOnline = state.isOnline,
                installedPacks = state.installedWorkflowPacks,
                isImporting = state.isImportingWorkflowPack,
                downloadProgressPercent = state.workflowPackDownloadProgress,
                onDismiss = viewModel::dismissSheet,
                onOpenGuide = { viewModel.openGuide(GuideScreenId.WORKFLOW_PACKS) },
                onImportFromCdnUrl = viewModel::importWorkflowPackFromCdn,
                onImportLocalZip = {
                    importWorkflowPackZipLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed", "*/*"))
                },
                onTogglePackEnabled = viewModel::toggleWorkflowPackEnabled,
                onApplyPackToProject = viewModel::applyWorkflowPackToActiveProject,
                onDeletePack = viewModel::deleteWorkflowPack
            )
        }
        ActiveModalSheet.SVG_STUDIO -> {
            SvgStudioSheet(
                initialSvgXml = state.svgStudioXml,
                initialFileName = state.svgStudioFileName,
                workspaceSvgPaths = state.allRelativeFilePaths.filter { it.endsWith(".svg", ignoreCase = true) },
                onDismiss = viewModel::dismissSheet,
                onOpenGuide = { viewModel.openGuide(GuideScreenId.SVG_STUDIO) },
                onImportLocalSvg = { importLocalSvgLauncher.launch(arrayOf("image/svg+xml", "text/xml", "*/*")) },
                onLoadWorkspaceSvg = viewModel::loadWorkspaceSvgIntoStudio,
                onSaveVectorDrawable = viewModel::saveVectorDrawableFromSvgStudio
            )
        }
        ActiveModalSheet.SPLASH_STUDIO -> {
            SplashStudioSheet(
                appIconBitmap = state.splashAppIconPreviewBitmap,
                customLogoBitmap = state.splashCustomLogoBitmap,
                customLogoFileName = state.splashCustomLogoFileName,
                isApplying = state.isApplyingSplash,
                onDismiss = viewModel::dismissSheet,
                onOpenGuide = { viewModel.openGuide(GuideScreenId.SPLASH_STUDIO) },
                onUploadLocalLogoFile = {
                    uploadSplashLogoLauncher.launch(arrayOf("image/png", "image/jpeg", "image/webp", "image/svg+xml"))
                },
                onApplySplashScreen = viewModel::applySplashScreen
            )
        }
        ActiveModalSheet.BUILD_FEATURES -> {
            BuildFeaturesSheet(
                gradleFilePath = state.buildFeaturesGradlePath,
                initialConfig = state.buildFeaturesConfig,
                onDismiss = viewModel::dismissSheet,
                onOpenGuide = { viewModel.openGuide(GuideScreenId.BUILD_FEATURES) },
                onSaveFeatures = viewModel::saveBuildFeatures
            )
        }
        ActiveModalSheet.GITHUB_LIVE_WORKSPACE,
        ActiveModalSheet.PLUGIN_STORE -> {
            GitHubAndPluginSheetsHost(
                state = state,
                viewModel = viewModel,
                onUploadGitHubBinary = { uploadGitHubBinaryLauncher.launch(arrayOf("*/*")) },
                onImportExternalPluginZip = {
                    importExternalPluginZipLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed", "*/*"))
                },
                onExportSamplePluginZip = { exportType, fileName ->
                    pendingSamplePluginExportType = exportType
                    exportSamplePluginZipLauncher.launch(fileName)
                }
            )
        }
        ActiveModalSheet.BREADCRUMB_FILE_BROWSER -> {
            BreadcrumbFileBrowserSheet(
                workspaceName = state.activeProject?.name ?: "PatchForge Workspace",
                workspaceRootPath = state.activeProject?.rootPath,
                onOpenFile = { relPath ->
                    viewModel.dismissSheet()
                    viewModel.openFile(relPath)
                },
                onCreateFile = viewModel::createNewFile,
                onCreateFolder = viewModel::createNewFolder,
                onSelectSafDocument = {
                    importSingleSafDocLauncher.launch(arrayOf("*/*"))
                },
                onOpenGuide = { viewModel.openGuide(GuideScreenId.WELCOME_AND_BROWSER) },
                onDismiss = viewModel::dismissSheet
            )
        }
        ActiveModalSheet.LANGUAGE_MODE_PICKER -> {
            val codeTab = state.activeTab?.takeIf { it.tabKind == EditorTabKind.CODE }
            val resolvedExt = codeTab?.let { t ->
                if (!t.isLanguageOverridden || t.manualGrammarModeId != null) {
                    ExternalGrammarLoader.resolveGrammarForFile(
                        fileName = t.fileName,
                        manualModeId = t.manualGrammarModeId,
                        allGrammars = state.externalPluginStoreState.allExternalGrammars,
                        byFilename = state.externalPluginStoreState.externalGrammarsByFilename,
                        byExt = state.externalPluginStoreState.externalGrammarsByExt
                    )
                } else null
            }
            LanguageModePickerSheet(
                activeFileName = codeTab?.fileName ?: "No code file open",
                activeBuiltInLanguage = codeTab?.language ?: CodeLanguage.PLAIN,
                activeExternalGrammar = resolvedExt,
                isManualOverride = codeTab?.isLanguageOverridden == true,
                externalGrammars = state.externalPluginStoreState.allExternalGrammars,
                onSelectAutoDetect = viewModel::resetActiveTabLanguageToAuto,
                onSelectBuiltIn = viewModel::overrideActiveTabLanguage,
                onSelectExternal = viewModel::selectExternalGrammarMode,
                onOpenPluginStore = { viewModel.openSheet(ActiveModalSheet.PLUGIN_STORE) },
                onOpenHelpGuide = { viewModel.openGuide(GuideScreenId.LANGUAGE_MODES_PACK) },
                onDismiss = viewModel::dismissSheet
            )
        }
        ActiveModalSheet.WEB_LIVE_PREVIEW -> {
            val rootPath = state.activeProject?.rootPath
            val tab = state.activeTab
            if (rootPath != null && tab != null) {
                WebLivePreviewSheet(
                    projectRootDir = File(rootPath),
                    activeRelativePath = tab.relativePath,
                    activeFileContent = tab.content,
                    onCopyConsoleLogs = { logs ->
                        clipboardManager.setText(AnnotatedString(logs))
                        viewModel.showMessage("Copied JS Console output")
                    },
                    onOpenGuide = { viewModel.openGuide(GuideScreenId.WEB_AND_MARKDOWN_PREVIEW) },
                    onDismiss = viewModel::dismissSheet
                )
            }
        }
        ActiveModalSheet.MARKDOWN_PREVIEW -> {
            val tab = state.activeTab
            if (tab != null) {
                MarkdownPreviewSheet(
                    fileName = tab.fileName,
                    markdownContent = tab.content,
                    onOpenGuide = { viewModel.openGuide(GuideScreenId.WEB_AND_MARKDOWN_PREVIEW) },
                    onDismiss = viewModel::dismissSheet
                )
            }
        }
        ActiveModalSheet.QUICK_SYMBOL_CUSTOMIZER -> {
            QuickSymbolCustomizerSheet(
                config = state.quickSymbolConfig,
                onAddKey = viewModel::addQuickSymbolKey,
                onRemoveKey = viewModel::removeQuickSymbolKey,
                onMoveKey = viewModel::moveQuickSymbolKey,
                onApplyPreset = viewModel::applyQuickSymbolPreset,
                onResetDefaults = viewModel::resetQuickSymbolBarDefaults,
                onOpenGuide = { viewModel.openGuide(GuideScreenId.EDITOR_SMART_EXTRAS) },
                onDismiss = viewModel::dismissSheet
            )
        }
        ActiveModalSheet.LSP_SETTINGS -> {
            LspSettingsSheet(
                uiState = state.lspState,
                onUpdateConfig = viewModel::updateLspConfig,
                onConnect = viewModel::connectLspServer,
                onDisconnect = viewModel::disconnectLspServer,
                onRequestHover = viewModel::requestLspHoverAtCursor,
                onRequestCompletions = viewModel::requestLspCompletionsAtCursor,
                onInsertCompletion = { text ->
                    viewModel.insertSymbol(text)
                    viewModel.showMessage("Inserted completion: $text")
                },
                onOpenGuide = { viewModel.openGuide(GuideScreenId.LSP_CLIENT) },
                onDismiss = viewModel::dismissSheet
            )
        }
        ActiveModalSheet.REMOTE_SERVER -> {
            RemoteServerSheet(
                state = state.remoteServerState,
                localWorkspaceFiles = state.allRelativeFilePaths,
                onSaveProfile = viewModel::saveRemoteServerProfile,
                onDeleteProfile = viewModel::deleteRemoteServerProfile,
                onConnectProfile = viewModel::connectRemoteServerProfile,
                onDisconnect = viewModel::disconnectRemoteServer,
                onBrowseDirectory = viewModel::browseRemoteServerDirectory,
                onOpenRemoteFile = viewModel::openRemoteServerFile,
                onCreateRemoteFile = viewModel::createRemoteServerFile,
                onCreateRemoteFolder = viewModel::createRemoteServerFolder,
                onUploadLocalFile = viewModel::uploadLocalFileToRemoteServer,
                onDeleteRemoteEntry = viewModel::deleteRemoteServerEntry,
                onCopyErrorForGemini = { err ->
                    copyScrubbedErrorToGemini(ErrorSourceType.BUILD, listOf(err))
                },
                onOpenHelpGuide = { viewModel.openGuide(GuideScreenId.REMOTE_FTP_SFTP) },
                onDismiss = viewModel::dismissSheet
            )
        }
        ActiveModalSheet.GUIDED_TEST_APK_WIZARD -> {
            GuidedTestApkWizardSheet(
                state = state.guidedTestApkState,
                isOnline = state.isOnline,
                guideLanguage = state.guideLanguage,
                onSelectStep = viewModel::selectGuidedWizardStep,
                onStartDeviceFlowLogin = {
                    viewModel.openGitHubLiveWorkspace()
                    viewModel.showMessage("Sign in with GitHub Device Flow, then return to 1-Click Test APK.")
                },
                onConnectGitHubPat = viewModel::connectGitHubPatFromGuidedWizard,
                onConfirmRepoAndStartBuild = viewModel::confirmGuidedRepoAndStartBuild,
                onCancelBuild = viewModel::cancelActiveBuild,
                onRetryBuild = {
                    val repo = state.guidedTestApkState.boundRepoFullName
                        .ifBlank { state.guidedTestApkState.suggestedRepoName }
                    val branch = state.guidedTestApkState.boundBranch.ifBlank { "main" }
                    viewModel.confirmGuidedRepoAndStartBuild(repo, branch)
                },
                onExportApk = { apkPath ->
                    pendingArtifactExportPath = apkPath
                    exportArtifactLauncher.launch(File(apkPath).name)
                },
                onInstallFeedback = viewModel::showMessage,
                onOpenGuide = { viewModel.openGuide(GuideScreenId.GUIDED_TEST_APK_WIZARD) },
                onDismiss = viewModel::dismissSheet
            )
        }
        ActiveModalSheet.COMPOSE_WIREFRAME_PREVIEW -> {
            ComposeWireframePreviewSheet(
                fileName = state.activeTab?.fileName ?: "Screen.kt",
                parseResult = state.composeWireframeResult,
                guideLanguage = state.guideLanguage,
                onSelectComposable = { fnName -> viewModel.openComposeWireframePreview(fnName) },
                onLaunchOneClickTestApk = viewModel::openGuidedTestApkWizard,
                onOpenGuide = { viewModel.openGuide(GuideScreenId.COMPOSE_WIREFRAME_PREVIEW) },
                onDismiss = viewModel::dismissSheet
            )
        }
        ActiveModalSheet.TOOLS_HUB,
        ActiveModalSheet.THEME_STUDIO,
        ActiveModalSheet.SETTINGS_HUB,
        ActiveModalSheet.GITHUB_SYNC,
        ActiveModalSheet.PERFORMANCE_AUDIT,
        ActiveModalSheet.OFFLINE_BUILDS_VAULT,
        ActiveModalSheet.PLAY_STORE_GUIDE,
        ActiveModalSheet.SNIPPETS_PRO,
        ActiveModalSheet.CODEMAP_OUTLINE,
        ActiveModalSheet.LOCALHOST_SERVER,
        ActiveModalSheet.PYTHON_RUNNER -> {
            Stage16ModalSheetsHost(
                state = state,
                viewModel = viewModel,
                onLaunchBackupSettings = { backupSettingsLauncher.launch("codeforge_settings.json") },
                onLaunchRestoreSettings = { restoreSettingsLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                onLaunchImportPerfMetrics = { importPerfMetricsLauncher.launch(arrayOf("text/plain", "text/xml", "application/xml", "*/*")) },
                onCopyToClipboard = { text -> clipboardManager.setText(AnnotatedString(text)) },
                playServiceAccountJsonText = playServiceAccountJsonText,
                onPlayServiceAccountJsonChanged = { playServiceAccountJsonText = it },
                onLaunchImportPlayKeystore = { importPlayKeystoreLauncher.launch(arrayOf("*/*")) },
                onLaunchImportPlayServiceAccount = { importPlayServiceAccountLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                onLaunchExportPlayKeystoreBackup = {
                    val safeProj = (state.activeProject?.name ?: "codeforge")
                        .replace(Regex("[^A-Za-z0-9_-]"), "_")
                        .ifBlank { "codeforge" }
                    exportPlayKeystoreBackupLauncher.launch("${safeProj}-upload-keystore.p12")
                },
                onExportVaultArtifact = { artifactPath, suggestedName ->
                    pendingArtifactExportPath = artifactPath
                    exportArtifactLauncher.launch(suggestedName)
                }
            )
        }
        ActiveModalSheet.NONE -> Unit
    }

    IdeAuxiliaryOverlaysHost(
        state = state,
        viewModel = viewModel,
        onCopyToClipboard = { text -> clipboardManager.setText(AnnotatedString(text)) },
        pendingCloseTerminalTabPath = pendingCloseTerminalTabPath,
        onDismissCloseTerminalConfirm = { pendingCloseTerminalTabPath = null },
        onConfirmCloseTerminal = { path ->
            pendingCloseTerminalTabPath = null
            viewModel.closeTab(path)
        },
        showExitConfirmDialog = showExitConfirmDialog,
        onDismissExitConfirm = { showExitConfirmDialog = false },
        onConfirmExitApp = {
            showExitConfirmDialog = false
            (context as? Activity)?.finish()
        },
        showSafLinkedFolderDialog = showSafLinkedFolderDialog,
        onLaunchSafFolderPicker = { linkSafFolderLauncher.launch(null) },
        onDismissSafLinkedFolderDialog = { showSafLinkedFolderDialog = false }
    )
    }
}

@Composable
private fun Stage16ModalSheetsHost(
    state: com.example.patchforge.ui.state.PatchForgeUiState,
    viewModel: PatchForgeViewModel,
    onLaunchBackupSettings: () -> Unit,
    onLaunchRestoreSettings: () -> Unit,
    onLaunchImportPerfMetrics: () -> Unit,
    onCopyToClipboard: (String) -> Unit,
    playServiceAccountJsonText: String,
    onPlayServiceAccountJsonChanged: (String) -> Unit,
    onLaunchImportPlayKeystore: () -> Unit,
    onLaunchImportPlayServiceAccount: () -> Unit,
    onLaunchExportPlayKeystoreBackup: () -> Unit,
    onExportVaultArtifact: (artifactPath: String, suggestedName: String) -> Unit
) {
    when (state.activeSheet) {
        ActiveModalSheet.TOOLS_HUB -> {
            ToolsHubSheet(
                guideLanguage = state.guideLanguage,
                onDismiss = viewModel::dismissSheet,
                pinnedToolIds = state.pinnedToolIds,
                recentToolIds = state.recentToolIds,
                onTogglePinTool = { actionId -> viewModel.togglePinnedTool(actionId.name) },
                onSelectAction = { actionId ->
                    viewModel.recordRecentTool(actionId.name)
                    when (actionId) {
                        ToolsHubActionId.AI_PATCHER -> viewModel.openSheet(ActiveModalSheet.AI_PATCHER)
                        ToolsHubActionId.COMMAND_PALETTE -> viewModel.openCommandPalette(true)
                        ToolsHubActionId.SPLIT_SELECT_PARTS -> viewModel.openSheet(ActiveModalSheet.SELECTION_TOOLS)
                        ToolsHubActionId.QUICK_SYMBOL_CUSTOMIZER -> viewModel.openSheet(ActiveModalSheet.QUICK_SYMBOL_CUSTOMIZER)
                        ToolsHubActionId.FORMAT_CODE_PRO -> {
                            viewModel.dismissSheet()
                            viewModel.formatActiveFileWithBuiltInFormatter()
                        }
                        ToolsHubActionId.SNIPPETS_PRO -> viewModel.openSheet(ActiveModalSheet.SNIPPETS_PRO)
                        ToolsHubActionId.CODEMAP_OUTLINE -> viewModel.openSheet(ActiveModalSheet.CODEMAP_OUTLINE)
                        ToolsHubActionId.PYTHON_PRO_RUNNER -> viewModel.openSheet(ActiveModalSheet.PYTHON_RUNNER)
                        ToolsHubActionId.LSP_SETTINGS -> viewModel.openSheet(ActiveModalSheet.LSP_SETTINGS)
                        ToolsHubActionId.GUIDED_TEST_APK -> viewModel.openGuidedTestApkWizard()
                        ToolsHubActionId.AUTOPILOT_HUB -> viewModel.openSheet(ActiveModalSheet.AUTOPILOT_HUB)
                        ToolsHubActionId.PRO_BUILD_DASHBOARD -> viewModel.openSheet(ActiveModalSheet.PRO_BUILD_DASHBOARD)
                        ToolsHubActionId.DIRECT_OFFLINE_BUILD -> viewModel.openSheet(ActiveModalSheet.PRO_BUILD_DASHBOARD)
                        ToolsHubActionId.OFFLINE_BUILDS_VAULT -> viewModel.openOfflineBuildsVault()
                        ToolsHubActionId.BUILD_CONSOLE -> viewModel.openSheet(ActiveModalSheet.BUILD_CONSOLE)
                        ToolsHubActionId.BUILD_PLUGINS -> viewModel.openSheet(ActiveModalSheet.PLUGIN_MANAGER)
                        ToolsHubActionId.NEW_PROJECT_WIZARD -> viewModel.openSheet(ActiveModalSheet.PROJECT_WIZARD)
                        ToolsHubActionId.LIVE_LOGCAT -> viewModel.openSheet(ActiveModalSheet.LOGCAT_VIEWER)
                        ToolsHubActionId.PERFORMANCE_AUDIT -> viewModel.openPerformanceAudit()
                        ToolsHubActionId.RELEASE_HELPER -> viewModel.openSheet(ActiveModalSheet.RELEASE_HELPER)
                        ToolsHubActionId.PLAY_STORE_GUIDE -> viewModel.openPlayStoreGuide()
                        ToolsHubActionId.BUILD_FEATURES -> viewModel.openSheet(ActiveModalSheet.BUILD_FEATURES)
                        ToolsHubActionId.SMART_PREVIEW -> {
                            viewModel.dismissSheet()
                            viewModel.openSmartPreviewForActiveTab()
                        }
                        ToolsHubActionId.LOCALHOST_SERVER -> viewModel.openSheet(ActiveModalSheet.LOCALHOST_SERVER)
                        ToolsHubActionId.SVG_STUDIO -> viewModel.openSheet(ActiveModalSheet.SVG_STUDIO)
                        ToolsHubActionId.APP_ICON_GENERATOR -> viewModel.openSheet(ActiveModalSheet.APP_ICON_GENERATOR)
                        ToolsHubActionId.SPLASH_STUDIO -> viewModel.openSheet(ActiveModalSheet.SPLASH_STUDIO)
                        ToolsHubActionId.GITHUB_SYNC_PUSH -> viewModel.openGitHubSyncPanel()
                        ToolsHubActionId.GITHUB_LIVE_WORKSPACE -> viewModel.openGitHubLiveWorkspace()
                        ToolsHubActionId.GITHUB_MANAGER_PRO -> viewModel.openGitHubLiveWorkspace()
                        ToolsHubActionId.REMOTE_FTP_SFTP -> viewModel.openRemoteServerSheet()
                        ToolsHubActionId.PLUGIN_STORE -> viewModel.openSheet(ActiveModalSheet.PLUGIN_STORE)
                        ToolsHubActionId.WORKFLOW_PACKS -> viewModel.openSheet(ActiveModalSheet.WORKFLOW_PACKS)
                        ToolsHubActionId.FEATURE_STORE -> viewModel.openSheet(ActiveModalSheet.FEATURE_STORE)
                        ToolsHubActionId.TERMINAL_ALPINE -> {
                            viewModel.dismissSheet()
                            viewModel.openOrCreateTerminalTab(forceNew = false)
                        }
                        ToolsHubActionId.FILE_BROWSER -> viewModel.openSheet(ActiveModalSheet.BREADCRUMB_FILE_BROWSER)
                        ToolsHubActionId.RUNNING_PROCESSES -> viewModel.openSheet(ActiveModalSheet.RUNNING_PROCESSES)
                        ToolsHubActionId.APP_LOCK_SECURITY -> viewModel.openAccountAndSecuritySheet()
                        ToolsHubActionId.THEME_STUDIO -> viewModel.openSheet(ActiveModalSheet.THEME_STUDIO)
                        ToolsHubActionId.SETTINGS_HUB -> viewModel.openSheet(ActiveModalSheet.SETTINGS_HUB)
                        ToolsHubActionId.STEP_BY_STEP_GUIDES -> {
                            viewModel.dismissSheet()
                            viewModel.openGuide(GuideScreenId.TOOLS_HUB_AND_SEARCH)
                        }
                    }
                },
                onOpenGuide = { viewModel.openGuide(GuideScreenId.TOOLS_HUB_AND_SEARCH) }
            )
        }
        ActiveModalSheet.THEME_STUDIO -> {
            ThemeStudioSheet(
                appThemeId = state.ideSettings.appThemeId,
                editorThemeId = state.ideSettings.editorThemeId,
                terminalThemeId = state.ideSettings.terminalThemeId,
                terminalCursorStyle = state.ideSettings.terminalCursorStyle,
                guideLanguage = state.guideLanguage,
                onSelectAppTheme = viewModel::setAppThemePreset,
                onSelectEditorTheme = viewModel::setEditorThemePreset,
                onSelectTerminalTheme = viewModel::setTerminalThemePreset,
                onSyncAllThemes = viewModel::syncAllThemesToPreset,
                onOpenGuide = { viewModel.openGuide(GuideScreenId.THEME_STUDIO_AND_SETTINGS) },
                onDismiss = viewModel::dismissSheet
            )
        }
        ActiveModalSheet.SETTINGS_HUB -> {
            SettingsHubSheet(
                settings = state.ideSettings,
                onUpdateSettings = viewModel::updateIdeSettings,
                onOpenThemeStudio = { viewModel.openSheet(ActiveModalSheet.THEME_STUDIO) },
                onResetDismissedGuideBanners = viewModel::resetDismissedGuideBanners,
                onBackupSettingsViaSaf = onLaunchBackupSettings,
                onRestoreSettingsViaSaf = onLaunchRestoreSettings,
                onApplyEditedJson = viewModel::applyEditedSettingsJson,
                onRestoreDefaults = viewModel::restoreDefaultIdeSettings,
                onOpenGuide = { viewModel.openGuide(GuideScreenId.THEME_STUDIO_AND_SETTINGS) },
                onDismiss = viewModel::dismissSheet
            )
        }
        ActiveModalSheet.GITHUB_SYNC -> {
            val hostContext = LocalContext.current
            var showPlayStoreAutoSignDialog by remember { mutableStateOf(false) }
            GitHubSyncSheet(
                syncState = state.githubSyncState,
                account = state.githubLiveState.prefs.account,
                availableRepos = state.githubLiveState.repositories,
                workspaceDefaultName = state.activeProject?.name ?: "codeforge-android-app",
                isOnline = state.isOnline,
                guideLanguage = state.guideLanguage,
                onDismiss = viewModel::dismissSheet,
                onOpenGuide = { viewModel.openGuide(GuideScreenId.GITHUB_SYNC_AND_PUSH) },
                onOpenAccountManager = {
                    viewModel.openGitHubLiveWorkspace(com.example.patchforge.github.live.GitHubWorkspaceTab.ACCOUNT)
                },
                onRefreshRepos = { viewModel.loadGitHubRepositories(forceRefresh = true) },
                onConnectExistingRepo = viewModel::connectGitHubSyncRepo,
                onCreateAndConnectPrivateRepo = viewModel::createAndConnectPrivateSyncRepo,
                onDisconnectRepo = viewModel::disconnectGitHubSyncRepo,
                onOpenUrl = { url ->
                    runCatching {
                        hostContext.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    }.onFailure {
                        viewModel.showMessage("Could not open browser for $url")
                    }
                },
                onCheckSyncStatus = viewModel::checkGitHubSyncStatus,
                onCommitMessageChanged = viewModel::updateGitHubSyncCommitMessage,
                onToggleFileSelected = viewModel::toggleGitHubSyncFileSelected,
                onOpenFileDiff = viewModel::openGitHubSyncFileDiff,
                onDismissFileDiff = viewModel::dismissGitHubSyncFileDiff,
                onPushChanges = viewModel::pushGitHubSyncChangesAtomically,
                onPullLatest = viewModel::pullGitHubSyncLatestChanges,
                onDismissPushSuccess = viewModel::dismissGitHubPushSuccess,
                onApplyCiPreset = viewModel::applyCiWorkflowPreset,
                onOpenAutoSign = { showPlayStoreAutoSignDialog = true },
                onSelectConflictResolution = viewModel::setGitHubConflictResolution
            )
            val syncBinding = state.githubSyncState.binding
            if (showPlayStoreAutoSignDialog && syncBinding != null && syncBinding.isConnected) {
                PlayStoreAutoSignDialog(
                    repoOwner = syncBinding.owner,
                    repoName = syncBinding.repo,
                    defaultCommonName = state.githubLiveState.prefs.account.username
                        .ifBlank { state.activeProject?.name.orEmpty() },
                    autoSignState = state.githubSyncState.autoSignState,
                    guideLanguage = state.guideLanguage,
                    onGenerateKeystore = viewModel::generatePlayStoreUploadKeystore,
                    onPickImportKeystore = onLaunchImportPlayKeystore,
                    onPickServiceAccountJson = onLaunchImportPlayServiceAccount,
                    serviceAccountJsonText = playServiceAccountJsonText,
                    onServiceAccountJsonChanged = onPlayServiceAccountJsonChanged,
                    onSaveKeystoreBackup = onLaunchExportPlayKeystoreBackup,
                    onUploadSecrets = viewModel::uploadPlayStoreSecretsToGitHub,
                    onCopySecretValue = { secretName, value ->
                        onCopyToClipboard(value)
                        viewModel.showMessage("Copied $secretName to clipboard")
                    },
                    onOpenGitHubSecretsPage = { url ->
                        runCatching {
                            hostContext.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        }.onFailure {
                            viewModel.showMessage("Could not open browser for $url")
                        }
                    },
                    onOpenPlayStoreGuide = {
                        showPlayStoreAutoSignDialog = false
                        viewModel.openPlayStoreGuide()
                    },
                    onDismiss = { showPlayStoreAutoSignDialog = false }
                )
            }
        }
        ActiveModalSheet.PERFORMANCE_AUDIT -> {
            PerformanceAuditSheet(
                uiState = state.performanceAuditState,
                guideLanguage = state.guideLanguage,
                onSelectTab = viewModel::selectPerformanceAuditTab,
                onSelectSeverityFilter = viewModel::selectPerformanceSeverityFilter,
                onRescanOffline = viewModel::runOfflinePerformanceAudit,
                onJumpToLine = viewModel::jumpToPerformanceFinding,
                onCopyAuditForGemini = {
                    val md = viewModel.buildPerformanceAuditMarkdownForGemini()
                    onCopyToClipboard(md)
                    viewModel.showMessage("Copied Performance Audit Report for Gemini")
                },
                onScanWorkspaceMetrics = viewModel::scanWorkspacePerformanceMetrics,
                onImportMetricsFile = onLaunchImportPerfMetrics,
                onGenerateCloudPerfWorkflow = viewModel::generateCloudPerformanceWorkflow,
                onOpenGuide = { viewModel.openGuide(GuideScreenId.PERFORMANCE_AUDIT) },
                onDismiss = viewModel::dismissSheet
            )
        }
        ActiveModalSheet.OFFLINE_BUILDS_VAULT -> {
            val hostContext = LocalContext.current
            val connectedRepo = state.githubSyncState.binding?.takeIf { it.isConnected }?.fullName
                ?: state.projectGitHubConfig.repoFullName.takeIf { it.contains('/') }
            OfflineBuildsVaultSheet(
                artifacts = state.vaultArtifacts,
                connectedRepoFullName = connectedRepo,
                isOnline = state.isOnline,
                isDownloadingRelease = state.isVaultDownloadingRelease,
                downloadProgress = state.vaultDownloadProgress,
                downloadLabel = state.vaultDownloadLabel,
                errorMessage = state.vaultErrorMessage,
                guideLanguage = state.guideLanguage,
                onDownloadLatestReleaseApk = viewModel::downloadLatestReleaseApkToVault,
                onInstallArtifact = { artifact -> viewModel.installBuiltApk(artifact.filePath) },
                onSaveArtifactToPhone = { artifact -> onExportVaultArtifact(artifact.filePath, artifact.fileName) },
                onShareArtifact = { artifact ->
                    runCatching {
                        val file = File(artifact.filePath)
                        val uri = FileProvider.getUriForFile(
                            hostContext,
                            "${hostContext.packageName}.fileprovider",
                            file
                        )
                        val mime = if (artifact.format.equals("apk", ignoreCase = true)) {
                            "application/vnd.android.package-archive"
                        } else {
                            "application/octet-stream"
                        }
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = mime
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        hostContext.startActivity(Intent.createChooser(shareIntent, "Share ${artifact.fileName}"))
                    }.onFailure {
                        viewModel.showMessage("Could not share ${artifact.fileName}")
                    }
                },
                onDeleteArtifact = viewModel::deleteVaultArtifact,
                onOpenPlayStoreGuide = { viewModel.openPlayStoreGuide() },
                onCheckArtifactCompliance = { artifact ->
                    viewModel.openPlayStoreGuide(File(artifact.filePath))
                },
                onDismiss = viewModel::dismissSheet
            )
        }
        ActiveModalSheet.PLAY_STORE_GUIDE -> {
            PlayStoreGuideSheet(
                report = state.playStoreComplianceReport,
                targetLabel = state.playStoreComplianceTargetLabel,
                isChecking = state.isCheckingPlayStoreCompliance,
                guideLanguage = state.guideLanguage,
                onRecheck = viewModel::recheckPlayStoreCompliance,
                onDismiss = viewModel::dismissSheet
            )
        }
        ActiveModalSheet.SNIPPETS_PRO -> {
            SnippetsProSheet(
                guideLanguage = state.guideLanguage,
                onInsertSnippet = { snippet ->
                    viewModel.insertProSnippet(snippet)
                    viewModel.dismissSheet()
                },
                onDismiss = viewModel::dismissSheet
            )
        }
        ActiveModalSheet.CODEMAP_OUTLINE -> {
            val activeCodeTab = state.activeTab?.takeIf { it.tabKind == EditorTabKind.CODE }
            val outlineSymbols = remember(activeCodeTab?.relativePath, activeCodeTab?.content) {
                if (activeCodeTab != null) {
                    CodeSymbolExtractor.extractSymbols(activeCodeTab.content, activeCodeTab.fileName)
                } else emptyList()
            }
            CodeMapOutlineSheet(
                fileName = activeCodeTab?.fileName ?: "No file open",
                symbols = outlineSymbols,
                guideLanguage = state.guideLanguage,
                onJumpToLine = { line ->
                    viewModel.dismissSheet()
                    viewModel.jumpToLine(line)
                },
                onDismiss = viewModel::dismissSheet
            )
        }
        ActiveModalSheet.LOCALHOST_SERVER -> {
            val hostContext = LocalContext.current
            LocalhostServerSheet(
                isRunning = state.isLocalhostServerRunning,
                serverUrl = state.localhostServerUrl,
                workspaceName = state.activeProject?.name ?: "CodeForge Workspace",
                errorMessage = state.localhostServerError,
                guideLanguage = state.guideLanguage,
                onStartServer = viewModel::startLocalhostServer,
                onStopServer = viewModel::stopLocalhostServer,
                onCopyUrl = { url ->
                    onCopyToClipboard(url)
                    viewModel.showMessage("Copied $url")
                },
                onOpenInBrowser = { url ->
                    runCatching {
                        hostContext.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    }.onFailure {
                        viewModel.showMessage("Could not open browser for $url")
                    }
                },
                onDismiss = viewModel::dismissSheet
            )
        }
        ActiveModalSheet.PYTHON_RUNNER -> {
            val activePyTab = state.activeTab?.takeIf {
                it.tabKind == EditorTabKind.CODE && it.fileName.endsWith(".py", ignoreCase = true)
            }
            PythonRunnerSheet(
                activeFileName = activePyTab?.fileName,
                activePythonCode = activePyTab?.content,
                guideLanguage = state.guideLanguage,
                onCopyOutput = { text ->
                    onCopyToClipboard(text)
                    viewModel.showMessage("Copied Python output")
                },
                onDismiss = viewModel::dismissSheet
            )
        }
        else -> Unit
    }
}

@Composable
private fun IdeAuxiliaryOverlaysHost(
    state: com.example.patchforge.ui.state.PatchForgeUiState,
    viewModel: PatchForgeViewModel,
    onCopyToClipboard: (String) -> Unit,
    pendingCloseTerminalTabPath: String?,
    onDismissCloseTerminalConfirm: () -> Unit,
    onConfirmCloseTerminal: (String) -> Unit,
    showExitConfirmDialog: Boolean,
    onDismissExitConfirm: () -> Unit,
    onConfirmExitApp: () -> Unit,
    showSafLinkedFolderDialog: Boolean,
    onLaunchSafFolderPicker: () -> Unit,
    onDismissSafLinkedFolderDialog: () -> Unit
) {
    val lang = state.guideLanguage

    if (showSafLinkedFolderDialog) {
        SafLinkedFolderDialog(
            projectName = state.activeProject?.name ?: "CodeForge Workspace",
            uiState = state.safLinkedFolderState,
            guideLanguage = lang,
            onLinkOrChangeFolder = onLaunchSafFolderPicker,
            onToggleAutoMirror = viewModel::toggleSafAutoMirror,
            onSyncNow = viewModel::syncSafLinkedFolderNow,
            onUnlink = viewModel::unlinkSafFolderForActiveProject,
            onDismiss = onDismissSafLinkedFolderDialog
        )
    }

    // Stage 16.1 Fix 6: Confirm Before Closing Running Shell Dialog
    pendingCloseTerminalTabPath?.let { targetPath ->
        AlertDialog(
            onDismissRequest = onDismissCloseTerminalConfirm,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(IdeUiStrings.text(IdeStrKey.CONFIRM_CLOSE_TERMINAL_TITLE, lang)) },
            text = { Text(IdeUiStrings.text(IdeStrKey.CONFIRM_CLOSE_TERMINAL_BODY, lang)) },
            confirmButton = {
                TextButton(
                    onClick = { onConfirmCloseTerminal(targetPath) },
                    modifier = Modifier.testTag("confirm_close_terminal_button")
                ) {
                    Text(
                        text = IdeUiStrings.text(IdeStrKey.CONFIRM_CLOSE_TERMINAL_ACTION, lang),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissCloseTerminalConfirm) {
                    Text(IdeUiStrings.text(IdeStrKey.CANCEL, lang))
                }
            }
        )
    }

    // Stage 16.1 Fix 6: Confirm Before Exit App Dialog (System Back Press)
    if (showExitConfirmDialog) {
        val dirtyCount = state.dirtyTabPaths.size
        val bodyText = if (dirtyCount > 0) {
            IdeUiStrings.exitAppUnsavedBody(dirtyCount, lang)
        } else {
            IdeUiStrings.text(IdeStrKey.CONFIRM_EXIT_APP_BODY_CLEAN, lang)
        }
        AlertDialog(
            onDismissRequest = onDismissExitConfirm,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(IdeUiStrings.text(IdeStrKey.CONFIRM_EXIT_APP_TITLE, lang)) },
            text = { Text(bodyText) },
            confirmButton = {
                TextButton(
                    onClick = onConfirmExitApp,
                    modifier = Modifier.testTag("confirm_exit_app_button")
                ) {
                    Text(
                        text = IdeUiStrings.text(IdeStrKey.CONFIRM_EXIT_APP_ACTION, lang),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissExitConfirm) {
                    Text(IdeUiStrings.text(IdeStrKey.CANCEL, lang))
                }
            }
        )
    }
    // Stage 12: Inline Color Chip Quick Picker Dialog (Atomic Undo replacement)
    state.pendingColorChipEdit?.let { chip ->
        val initR = ((chip.argb shr 16) and 0xFF).toFloat()
        val initG = ((chip.argb shr 8) and 0xFF).toFloat()
        val initB = (chip.argb and 0xFF).toFloat()
        var rVal by remember(chip) { mutableFloatStateOf(initR) }
        var gVal by remember(chip) { mutableFloatStateOf(initG) }
        var bVal by remember(chip) { mutableFloatStateOf(initB) }
        val previewHex = EditorSmartExtrasEngine.formatReplacement(
            chip.format,
            rVal.toInt(),
            gVal.toInt(),
            bVal.toInt()
        )
        AlertDialog(
            onDismissRequest = viewModel::dismissColorChipPicker,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Edit Color Token") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .background(
                                    Color(rVal.toInt(), gVal.toInt(), bVal.toInt()),
                                    RoundedCornerShape(8.dp)
                                )
                        )
                        Column {
                            Text("Old: ${chip.token}", style = MaterialTheme.typography.labelSmall)
                            Text("New: $previewHex", style = MaterialTheme.typography.titleSmall)
                        }
                    }
                    Text("R: ${rVal.toInt()}", style = MaterialTheme.typography.labelSmall)
                    Slider(value = rVal, onValueChange = { rVal = it }, valueRange = 0f..255f)
                    Text("G: ${gVal.toInt()}", style = MaterialTheme.typography.labelSmall)
                    Slider(value = gVal, onValueChange = { gVal = it }, valueRange = 0f..255f)
                    Text("B: ${bVal.toInt()}", style = MaterialTheme.typography.labelSmall)
                    Slider(value = bVal, onValueChange = { bVal = it }, valueRange = 0f..255f)
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.applyColorChipReplacement(chip, rVal.toInt(), gVal.toInt(), bVal.toInt()) },
                    modifier = Modifier.testTag("confirm_color_chip_replace")
                ) { Text("Replace") }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissColorChipPicker) { Text("Cancel") }
            }
        )
    }

    // Stage 12: Paired XML/HTML Tag Auto-Rename Dialog
    state.pendingTagRenameOldName?.let { oldTag ->
        var newTagInput by remember(oldTag) { mutableStateOf(oldTag) }
        AlertDialog(
            onDismissRequest = viewModel::dismissTagRenameDialog,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Rename Paired Tag <$oldTag>") },
            text = {
                OutlinedTextField(
                    value = newTagInput,
                    onValueChange = { newTagInput = it },
                    label = { Text("New tag name (updates opening & closing)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rename_paired_tag_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.confirmRenamePairedTag(newTagInput) },
                    enabled = newTagInput.isNotBlank(),
                    modifier = Modifier.testTag("confirm_rename_paired_tag_button")
                ) { Text("Rename Both") }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissTagRenameDialog) { Text("Cancel") }
            }
        )
    }

    // Stage 10 + 14: Sandboxed Web Tool & Acode Compat External Plugin Runner
    state.externalPluginStoreState.activeWebToolPlugin?.let { webPlugin ->
        PluginWebToolSheet(
            plugin = webPlugin,
            autoRunFormatter = state.autoRunAcodeFormatter,
            readActiveFileName = { viewModel.uiState.value.activeTab?.fileName.orEmpty() },
            readActiveFileContent = { viewModel.uiState.value.activeTab?.content.orEmpty() },
            writeActiveFileContent = { newText -> viewModel.replaceActiveTabContentFromPluginBridge(newText) },
            onShowToast = { msg -> viewModel.showMessage(msg) },
            onCopyToClipboard = onCopyToClipboard,
            onDismiss = viewModel::dismissExternalWebToolPlugin
        )
    }

    // Stage 9: Remote GitHub Commit Message Prompt Dialog
    state.pendingRemoteCommitPrompt?.let { prompt ->
        var commitMsgInput by remember(prompt.tabPath) { mutableStateOf(prompt.suggestedMessage) }
        AlertDialog(
            onDismissRequest = viewModel::dismissRemoteCommitPrompt,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Commit ${prompt.fileName} to GitHub") },
            text = {
                OutlinedTextField(
                    value = commitMsgInput,
                    onValueChange = { commitMsgInput = it },
                    label = { Text("Commit message") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("remote_commit_message_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.confirmRemoteCommitMessage(commitMsgInput) },
                    modifier = Modifier.testTag("remote_commit_confirm_button")
                ) { Text("Commit") }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissRemoteCommitPrompt) { Text("Cancel") }
            }
        )
    }

    // Stage 9: Remote GitHub 409 Conflict Recovery Dialog (Never silently overwrite)
    state.pendingRemoteConflictPrompt?.let { conflict ->
        AlertDialog(
            onDismissRequest = viewModel::dismissRemoteConflictPrompt,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("GitHub Conflict (409)") },
            text = {
                Text(
                    "${conflict.message}\n\nReload the latest version from ${conflict.owner}/${conflict.repo}@${conflict.branch}, or retry saving your edits using the latest remote SHA."
                )
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(
                        onClick = viewModel::reloadConflictingRemoteFile,
                        modifier = Modifier.testTag("remote_conflict_reload_button")
                    ) { Text("Reload Latest") }
                    Button(
                        onClick = viewModel::retryConflictingRemoteCommitWithLatestSha,
                        modifier = Modifier.testTag("remote_conflict_retry_button")
                    ) { Text("Retry Save") }
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissRemoteConflictPrompt) { Text("Cancel") }
            }
        )
    }

    // Stage 12: Optional Hardware-Safe App Lock Overlay (covers entire IDE until unlocked)
    if (state.isAppLocked) {
        AppLockOverlayScreen(
            config = state.appLockConfig,
            guideLanguage = state.guideLanguage,
            errorMessage = state.appLockError,
            onSubmitPin = viewModel::submitAppLockPin,
            onBiometricUnlockSuccess = viewModel::onAppBiometricUnlockSuccess,
            onBiometricError = viewModel::onAppBiometricError,
            onResetPinAndSignOut = viewModel::resetAppLockPinAndSignOut,
            onOpenSecurityGuide = { viewModel.openGuide(GuideScreenId.APP_LOCK_AND_SECURITY) }
        )
    }

    // Contextual Bilingual Step-by-Step Guide Overlay (can open above any active sheet or lock screen)
    state.activeGuideScreen?.let { guideScreenId ->
        GuideOverlaySheet(
            screenId = guideScreenId,
            guideLanguage = state.guideLanguage,
            onSelectLanguage = viewModel::setGuideLanguage,
            onDismiss = viewModel::dismissGuide,
            onSelectScreen = viewModel::openGuide,
            showStepByStepTips = state.showStepByStepTips,
            dismissedBannerCount = state.dismissedGuideBanners.size,
            onToggleShowStepByStepTips = viewModel::setShowStepByStepTips,
            onResetDismissedTips = viewModel::resetDismissedGuideBanners
        )
    }
}

@Composable
private fun GitHubAndPluginSheetsHost(
    state: com.example.patchforge.ui.state.PatchForgeUiState,
    viewModel: PatchForgeViewModel,
    onUploadGitHubBinary: () -> Unit,
    onImportExternalPluginZip: () -> Unit,
    onExportSamplePluginZip: (exportType: String, fileName: String) -> Unit
) {
    when (state.activeSheet) {
        ActiveModalSheet.GITHUB_LIVE_WORKSPACE -> {
            GitHubWorkspaceSheet(
                state = state.githubLiveState,
                isOnline = state.isOnline,
                guideLanguage = state.guideLanguage,
                appLockConfig = state.appLockConfig,
                onDismiss = viewModel::dismissSheet,
                onSelectTab = viewModel::selectGitHubWorkspaceTab,
                onOpenGuide = { viewModel.openGuide(GuideScreenId.GITHUB_LIVE_WORKSPACE) },
                onOpenSecurityGuide = { viewModel.openGuide(GuideScreenId.APP_LOCK_AND_SECURITY) },
                onRefreshCurrent = viewModel::refreshCurrentGitHubWorkspaceTab,
                onStartDeviceFlow = viewModel::startGitHubDeviceFlow,
                onCancelDeviceFlow = viewModel::cancelGitHubDeviceFlow,
                onSignInWithPat = viewModel::signInGitHubWithPat,
                onReconnect = viewModel::reconnectGitHubAccount,
                onSignOut = viewModel::signOutGitHubAccount,
                onClearCache = viewModel::clearGitHubLiveCache,
                onToggleAskCommitMessage = viewModel::setGitHubAskForCommitMessage,
                onToggleLivePluginEnabled = viewModel::setGitHubLivePluginEnabled,
                onShowMessage = viewModel::showMessage,
                onSaveAppPin = viewModel::saveAppLockPin,
                onToggleAppLockEnabled = viewModel::setAppLockEnabled,
                onToggleAppLockBiometric = viewModel::setAppLockBiometricEnabled,
                onSelectAppLockTimeout = viewModel::setAppLockTimeout,
                onLockAppNow = viewModel::lockAppNow,
                onRepoSearchChanged = viewModel::updateGitHubRepoSearch,
                onSelectRepo = viewModel::selectGitHubRepository,
                onBackToRepoList = viewModel::backToGitHubRepositories,
                onSelectBranch = viewModel::selectGitHubBranch,
                onCreateBranch = viewModel::createGitHubBranch,
                onNavigateDir = { dir -> viewModel.loadGitHubDirectory(dir, forceRefresh = false) },
                onOpenRemoteFile = viewModel::openRemoteGitHubFile,
                onCreateRemoteFile = viewModel::createRemoteGitHubFile,
                onCreateRemoteFolder = viewModel::createRemoteGitHubFolder,
                onRequestUploadBinaryFile = onUploadGitHubBinary,
                onDeleteRemoteFile = viewModel::deleteRemoteGitHubFile,
                onOpenGistFile = viewModel::openGitHubGistFile,
                onCreateGist = viewModel::createGitHubGist,
                onAddFileToGist = viewModel::addFileToGitHubGist,
                onDeleteGist = viewModel::deleteGitHubGist,
                onDeleteGistFile = viewModel::deleteGitHubGistFile,
                showStepByStepTips = state.showStepByStepTips,
                dismissedGuideBanners = state.dismissedGuideBanners,
                onDismissGuideBanner = viewModel::dismissContextualGuideBanner,
                onOpenSyncPanel = { viewModel.openGitHubSyncPanel() },
                pinnedRepoNames = state.pinnedGitHubRepos,
                onTogglePinRepo = viewModel::togglePinnedGitHubRepo,
                onDeleteBranch = viewModel::deleteGitHubBranch,
                onQuickCommitActiveFile = viewModel::quickCommitActiveFileToGitHub
            )
        }
        ActiveModalSheet.PLUGIN_STORE -> {
            PluginStoreSheet(
                state = state.externalPluginStoreState,
                onRefreshRegistry = viewModel::refreshExternalPluginRegistry,
                onUpdateRegistryUrl = viewModel::updateExternalPluginRegistryUrl,
                onInstallFromRegistry = viewModel::installExternalPluginFromRegistry,
                onImportLocalZip = onImportExternalPluginZip,
                onExportSampleJsonFormatterZip = {
                    onExportSamplePluginZip("web_tool", "sample-json-formatter.zip")
                },
                onExportSampleDraculaThemeZip = {
                    onExportSamplePluginZip("theme", "sample-dracula-theme.zip")
                },
                onExportAdditionalLanguageModesZip = {
                    onExportSamplePluginZip("grammar_pack", "additional-language-modes.zip")
                },
                onExportSampleAcodePluginZip = {
                    onExportSamplePluginZip("acode_compat", "sample-acode-formatter.zip")
                },
                onTogglePluginEnabled = viewModel::toggleExternalPluginEnabled,
                onUninstallPlugin = viewModel::uninstallExternalPlugin,
                onApplyThemePlugin = viewModel::applyExternalThemePlugin,
                onResetDefaultTheme = viewModel::resetToDefaultDeepObsidianTheme,
                onLaunchWebToolPlugin = { id -> viewModel.launchExternalWebToolPlugin(id) },
                onApplyWorkflowPlugin = viewModel::applyExternalWorkflowPlugin,
                onInsertSnippet = viewModel::insertExternalPluginSnippet,
                onOpenHelpGuide = { viewModel.openGuide(GuideScreenId.EXTERNAL_PLUGIN_STORE) },
                onDismiss = viewModel::dismissSheet,
                guideLanguage = state.guideLanguage,
                showStepByStepTips = state.showStepByStepTips,
                dismissedGuideBanners = state.dismissedGuideBanners,
                onDismissGuideBanner = viewModel::dismissContextualGuideBanner,
                enabledBuiltInPlugins = state.enabledBuiltInProPlugins,
                onToggleBuiltInPlugin = viewModel::toggleBuiltInProPlugin,
                onRunBuiltInPlugin = { id ->
                    when (id) {
                        BuiltInProPluginId.CODE_FORMATTER_PRO -> {
                            viewModel.dismissSheet()
                            viewModel.formatActiveFileWithBuiltInFormatter()
                        }
                        BuiltInProPluginId.SNIPPETS_PRO -> viewModel.openSheet(ActiveModalSheet.SNIPPETS_PRO)
                        BuiltInProPluginId.CODEMAP_OUTLINE -> viewModel.openSheet(ActiveModalSheet.CODEMAP_OUTLINE)
                        BuiltInProPluginId.LOCALHOST_SERVER -> viewModel.openSheet(ActiveModalSheet.LOCALHOST_SERVER)
                        BuiltInProPluginId.PYTHON_PRO_RUNNER -> viewModel.openSheet(ActiveModalSheet.PYTHON_RUNNER)
                        BuiltInProPluginId.GITHUB_MANAGER_PRO -> viewModel.openGitHubLiveWorkspace()
                        else -> Unit
                    }
                }
            )
        }
        else -> Unit
    }
}

private fun queryDisplayName(context: Context, uri: Uri): String? {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()
}
