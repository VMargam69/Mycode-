package com.example.patchforge.ui

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.patchforge.editor.SoraEditorHost
import com.example.patchforge.ui.components.AiPatcherSheet
import com.example.patchforge.ui.components.IdeTopBarAndTabs
import com.example.patchforge.ui.components.PluginManagerSheet
import com.example.patchforge.ui.components.ProjectExplorerDrawer
import com.example.patchforge.ui.components.QuickSymbolBar
import com.example.patchforge.ui.components.ReleaseHelperSheet
import com.example.patchforge.ui.components.SelectionUtilitySheet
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

    // Auto-dismiss status banner after 3.5 seconds
    LaunchedEffect(state.statusBannerMessage) {
        if (state.statusBannerMessage != null) {
            delay(3500L)
            viewModel.dismissStatusBanner()
        }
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

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = drawerState.isOpen, // Avoid horizontal swipe conflict with code editor scrolling
        drawerContent = {
            ProjectExplorerDrawer(
                activeProject = state.activeProject,
                projects = state.projects,
                fileTree = state.fileTree,
                expandedFolders = state.expandedFolders,
                activeTabPath = state.activeTabPath,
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
                onToggleFolder = viewModel::toggleFolderExpanded,
                onOpenFile = { path ->
                    viewModel.openFile(path)
                    scope.launch { drawerState.close() }
                },
                onCreateFile = viewModel::createNewFile,
                onCreateFolder = viewModel::createNewFolder,
                onRenameEntry = viewModel::renameWorkspaceEntry,
                onDeleteEntry = viewModel::deleteWorkspaceEntry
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
                isNativeEngine = state.isUsingNativeEngine,
                openTabs = state.openTabs,
                activeTabPath = state.activeTabPath,
                canUndo = state.canUndo,
                canRedo = state.canRedo,
                activeChunkCount = state.chunks.size,
                onOpenDrawer = { scope.launch { drawerState.open() } },
                onUndo = viewModel::performAtomicUndo,
                onRedo = viewModel::performAtomicRedo,
                onSaveActive = viewModel::saveActiveFile,
                onOpenAiPatcher = { viewModel.openSheet(ActiveModalSheet.AI_PATCHER) },
                onOpenReleaseHelper = { viewModel.openSheet(ActiveModalSheet.RELEASE_HELPER) },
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

            // Bottom Mobile Quick Symbol Bar (with imePadding & navigationBarsPadding)
            QuickSymbolBar(
                cursorLine = state.cursorLine,
                cursorColumn = state.cursorColumn,
                totalLines = state.totalLines,
                engineLabel = if (state.isUsingNativeEngine) "C++17 NDK" else "JVM Core",
                onInsertSymbol = viewModel::insertSymbol,
                onOpenSelectionTools = { viewModel.openSheet(ActiveModalSheet.SELECTION_TOOLS) }
            )
        }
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
                plugins = state.plugins,
                onDismiss = viewModel::dismissSheet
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
