package com.example.patchforge.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.patchforge.editor.SoraEditorHost
import com.example.patchforge.plugin.toolchain.ToolchainSlot
import com.example.patchforge.search.IdeCommandId
import com.example.patchforge.ui.components.AiPatcherSheet
import com.example.patchforge.ui.components.AppIconGeneratorSheet
import com.example.patchforge.ui.components.BuildConsoleSheet
import com.example.patchforge.ui.components.CommandPaletteSheet
import com.example.patchforge.ui.components.DrawerRailTab
import com.example.patchforge.ui.components.FeatureStoreSheet
import com.example.patchforge.ui.components.FileActionsSheet
import com.example.patchforge.ui.components.IdeTopBarAndTabs
import com.example.patchforge.ui.components.LogcatViewerSheet
import com.example.patchforge.ui.components.PluginManagerSheet
import com.example.patchforge.ui.components.ProBuildDashboardSheet
import com.example.patchforge.ui.components.ProjectExplorerDrawer
import com.example.patchforge.ui.components.ProjectWizardSheet
import com.example.patchforge.ui.components.QuickSymbolBar
import com.example.patchforge.ui.components.ReleaseHelperSheet
import com.example.patchforge.ui.components.RunningProcessesSheet
import com.example.patchforge.ui.components.SelectionUtilitySheet
import com.example.patchforge.ui.components.XmlLayoutPreviewSheet
import com.example.patchforge.ui.state.ActiveModalSheet
import com.example.patchforge.ui.state.PatchForgeViewModel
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
    var showQuickCreateFileDialog by remember { mutableStateOf(false) }
    var quickCreateFilePath by remember { mutableStateOf("") }

    // Auto-dismiss status banner after 3.5 seconds
    LaunchedEffect(state.statusBannerMessage) {
        if (state.statusBannerMessage != null) {
            delay(3500L)
            viewModel.dismissStatusBanner()
        }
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
        }
    }

    val importFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri: Uri? ->
        if (treeUri != null) {
            val name = treeUri.lastPathSegment?.substringAfterLast(':')?.substringAfterLast('/')
                ?: "imported_folder"
            viewModel.importProjectFromFolder(treeUri, name)
        }
    }

    val exportZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { destUri: Uri? ->
        if (destUri != null) {
            viewModel.exportActiveProjectToZip(destUri)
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

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = drawerState.isOpen, // Avoid horizontal swipe conflict with code editor scrolling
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
                },
                onOpenProjectWizard = {
                    scope.launch { drawerState.close() }
                    viewModel.openSheet(ActiveModalSheet.PROJECT_WIZARD)
                },
                onToggleFolder = viewModel::toggleFolderExpanded,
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
                onClearAlerts = viewModel::clearAlerts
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
                onCreateNewFilePrompt = {
                    quickCreateFilePath = ""
                    showQuickCreateFileDialog = true
                },
                onSelectTab = viewModel::selectTab,
                onCloseTab = viewModel::closeTab
            )

            // Main Editor Canvas + Floating Status Toast
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val activeTab = state.activeTab
                when {
                    state.isLoading -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    activeTab != null -> {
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
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    else -> {
                        EmptyEditorWorkspaceState(
                            onOpenExplorer = { scope.launch { drawerState.open() } },
                            onImportZip = {
                                importZipLauncher.launch(arrayOf("application/zip", "*/*"))
                            }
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

            // Stage 6 2-Row Swipeable Mobile Coding Bar (with imePadding & navigationBarsPadding)
            QuickSymbolBar(
                cursorLine = state.cursorLine,
                cursorColumn = state.cursorColumn,
                totalLines = state.totalLines,
                engineLabel = if (state.isUsingNativeEngine) "⚡ C++17" else "JVM",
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
                onOpenSelectionTools = { viewModel.openSheet(ActiveModalSheet.SELECTION_TOOLS) }
            )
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
            AiPatcherSheet(
                rawInput = state.rawAiInput,
                chunks = state.chunks,
                selectedChunk = state.selectedChunk,
                evaluations = state.evaluations,
                overlapWarnings = state.overlapWarnings,
                flexibleIndentEnabled = state.flexibleIndentEnabled,
                bilingualOdiaEnabled = state.bilingualOdiaEnabled,
                isNativeCppEngineActive = state.isUsingNativeEngine,
                allWorkspacePaths = state.allRelativeFilePaths,
                onDismiss = viewModel::dismissSheet,
                onRawInputChanged = viewModel::updateRawAiInput,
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
                onApplyAllChunks = viewModel::applyAllChunksAtomically,
                onSelectFuzzyCandidate = viewModel::selectFuzzyCandidate,
                onDiagnosticFixLine = viewModel::diagnosticFixLine,
                onDiagnosticInsertLine = viewModel::diagnosticInsertLine,
                onDiagnosticDeleteLine = viewModel::diagnosticDeleteLine,
                onDiagnosticExpandContext = { chunkId -> viewModel.diagnosticExpandContext(chunkId, 2) },
                onAutoFixChunk = viewModel::autoFixChunk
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
                onCopyLineRange = { from, to, label ->
                    viewModel.selectAndCopyRange(from, to) { slice ->
                        clipboardManager.setText(AnnotatedString(slice))
                        viewModel.showMessage("Copied $label (${slice.length} chars)")
                    }
                }
            )
        }
        ActiveModalSheet.RELEASE_HELPER -> {
            ReleaseHelperSheet(
                releaseInfo = state.releaseInfo,
                guardrails = state.releaseGuardrails,
                bumpPreview = state.versionBumpPreview,
                keystoreMetadata = state.keystoreMetadata,
                onDismiss = viewModel::dismissSheet,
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
                onStartGitHubBuild = viewModel::startGitHubCloudBuild
            )
        }
        ActiveModalSheet.BUILD_CONSOLE -> {
            BuildConsoleSheet(
                consoleState = state.buildConsole,
                onDismiss = viewModel::dismissSheet,
                onCancelBuild = viewModel::cancelActiveBuild,
                onClearLogs = viewModel::clearBuildLogs,
                onJumpToError = viewModel::openErrorLocation,
                onInstallApk = viewModel::installBuiltApk,
                onExportArtifact = { artifactPath, suggestedName ->
                    pendingArtifactExportPath = artifactPath
                    exportArtifactLauncher.launch(suggestedName)
                }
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
                onDismiss = viewModel::dismissSheet,
                onUpdateProjectGitHubConfig = viewModel::updateProjectGitHubConfig,
                onSelectBuildType = viewModel::setSelectedBuildType,
                onRunLocalBuild = { launchLocalBuildWithNotificationCheck(null, null) },
                onRunAutoGitHubCiBuild = viewModel::startAutoGitHubCiBuild,
                onStopBuild = viewModel::cancelActiveBuild,
                onShowLogs = { viewModel.openSheet(ActiveModalSheet.BUILD_CONSOLE) },
                onOpenPluginStudio = { viewModel.openSheet(ActiveModalSheet.PLUGIN_MANAGER) },
                onInstallApk = viewModel::installBuiltApk,
                onExportArtifact = { artifactPath, suggestedName ->
                    pendingArtifactExportPath = artifactPath
                    exportArtifactLauncher.launch(suggestedName)
                }
            )
        }
        ActiveModalSheet.PROJECT_WIZARD -> {
            ProjectWizardSheet(
                onDismiss = viewModel::dismissSheet,
                onCreateProject = viewModel::createProjectFromWizard
            )
        }
        ActiveModalSheet.APP_ICON_GENERATOR -> {
            AppIconGeneratorSheet(
                selectedBitmap = state.selectedIconBitmap,
                selectedFileName = state.selectedIconFileName,
                isGenerating = state.isGeneratingIcons,
                onDismiss = viewModel::dismissSheet,
                onPickImage = {
                    pickIconImageLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onGenerateIcons = viewModel::generateProjectAdaptiveIcons
            )
        }
        ActiveModalSheet.FEATURE_STORE -> {
            FeatureStoreSheet(
                isOnline = state.isOnline,
                resolvedMavenVersions = state.resolvedMavenVersions,
                isRefreshingVersions = state.isRefreshingMavenVersions,
                onDismiss = viewModel::dismissSheet,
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
                onDismiss = viewModel::dismissSheet
            )
        }
        ActiveModalSheet.COMMAND_PALETTE -> {
            CommandPaletteSheet(
                allWorkspacePaths = state.allRelativeFilePaths,
                recentPaths = state.recentFilePaths,
                initialCommandMode = state.commandPaletteInitialCommandMode,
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
                        else -> viewModel.executePaletteCommand(cmdId)
                    }
                }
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
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, tab.fileName)
                            putExtra(Intent.EXTRA_TEXT, tab.content)
                        }
                        context.startActivity(Intent.createChooser(sendIntent, "Share ${tab.fileName}"))
                    }
                }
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
                onStopLogcat = viewModel::stopLogcatStream
            )
        }
        ActiveModalSheet.LOGCAT_VIEWER -> {
            LogcatViewerSheet(
                entries = state.logcatEntries,
                isStreaming = state.isLogcatStreaming,
                isPaused = state.isLogcatPaused,
                onDismiss = viewModel::dismissSheet,
                onTogglePause = viewModel::toggleLogcatPaused,
                onClear = viewModel::clearLogcatEntries,
                onCopyLogs = { text ->
                    clipboardManager.setText(AnnotatedString(text))
                    viewModel.showMessage("Copied filtered Logcat output")
                },
                onJumpToStacktrace = { fileName, line ->
                    viewModel.openErrorLocation(fileName, line)
                }
            )
        }
        ActiveModalSheet.NONE -> Unit
    }
}

@Composable
private fun EmptyEditorWorkspaceState(
    onOpenExplorer: () -> Unit,
    onImportZip: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.Code,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(56.dp)
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = "PatchForge IDE",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Open a file from the Project Explorer or import an Android Gradle ZIP project.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = onOpenExplorer,
                modifier = Modifier.testTag("empty_open_explorer_button")
            ) {
                Text("Project Explorer")
            }
            Button(
                onClick = onImportZip,
                modifier = Modifier.testTag("empty_import_zip_button")
            ) {
                Icon(Icons.Default.FolderZip, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(6.dp))
                Text("Import ZIP")
            }
        }
    }
}

private fun queryDisplayName(context: Context, uri: Uri): String? {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()
}
