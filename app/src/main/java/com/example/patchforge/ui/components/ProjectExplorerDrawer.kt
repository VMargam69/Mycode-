package com.example.patchforge.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FindReplace
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.UnfoldLess
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.patchforge.guide.GuideLanguage
import com.example.patchforge.search.ProjectSearchOptions
import com.example.patchforge.search.ProjectSearchResult
import com.example.patchforge.ui.i18n.IdeStrKey
import com.example.patchforge.ui.i18n.IdeUiStrings
import com.example.patchforge.ui.state.ActiveModalSheet
import com.example.patchforge.workspace.FlatFileNode
import com.example.patchforge.workspace.WorkspaceProject
import com.example.ui.theme.JetBrainsMonoFamily
import java.util.Locale
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

enum class DrawerRailTab(val label: String, val icon: ImageVector) {
    FILES("Files", Icons.Default.Folder),
    SEARCH("Search", Icons.Default.Search),
    AI_PATCH("AI Patch", Icons.Default.Bolt),
    PLUGINS_BUILD("Tools", Icons.Default.Extension),
    ALERTS("Alerts", Icons.Default.Notifications)
}

@Immutable
data class IdeAlertItem(
    val id: Long,
    val title: String,
    val detail: String,
    val timestampLabel: String,
    val targetSheet: ActiveModalSheet? = null
)

/**
 * Compact Pro IDE 5-Tab Vertical Left Activity Rail + Ultra-Clean Explorer Drawer:
 * - Slim `46.dp` left rail with active indicator pill + bottom pinned Help (`?`) & Build Features shortcuts.
 * - Single-row `44.dp` uppercase project header (`📁 PROJECT-NAME ▾` switcher + `⋮` actions menu)
 *   freeing ~60% more vertical screen height for the file tree.
 * - Crisp `36.dp` file tree rows with vertical indent guide lines, smart left-aligned file-type glyphs,
 *   zero right-side badge/`⋮` clutter, and haptic long-press context menu.
 */
@Composable
fun ProjectExplorerDrawer(
    selectedRailTab: DrawerRailTab,
    activeProject: WorkspaceProject?,
    projects: List<WorkspaceProject>,
    flatFileNodes: List<FlatFileNode>,
    dirtyPaths: Set<String>,
    activeTabPath: String?,
    isOnline: Boolean,
    // Search panel state
    searchQuery: String,
    replaceQuery: String,
    searchOptions: ProjectSearchOptions,
    searchResult: ProjectSearchResult,
    isSearching: Boolean,
    // AI summary & Alerts
    activeChunkCount: Int,
    alerts: List<IdeAlertItem>,
    // Callbacks
    onSelectRailTab: (DrawerRailTab) -> Unit,
    onSelectProject: (WorkspaceProject) -> Unit,
    onImportZip: () -> Unit,
    onImportFolder: () -> Unit,
    onImportFromGitHub: (repoUrlOrSlug: String, branch: String?) -> Unit,
    onOpenProjectWizard: () -> Unit,
    onToggleFolder: (String) -> Unit,
    onCollapseAllFolders: () -> Unit = {},
    onOpenFile: (String) -> Unit,
    onOpenFileAtLine: (String, Int) -> Unit,
    onCreateFile: (String) -> Unit,
    onCreateFolder: (String) -> Unit,
    onRenameEntry: (oldPath: String, newName: String) -> Unit,
    onDeleteEntry: (String) -> Unit,
    onUpdateSearchQuery: (String) -> Unit,
    onUpdateReplaceQuery: (String) -> Unit,
    onUpdateSearchOptions: (ProjectSearchOptions) -> Unit,
    onRunProjectSearch: () -> Unit,
    onReplaceAllAcrossFiles: () -> Unit,
    onOpenSheetFromDrawer: (ActiveModalSheet) -> Unit,
    onClearAlerts: () -> Unit,
    onOpenGitHubImportGuide: () -> Unit = {},
    onOpenEditorGuide: () -> Unit = {},
    accountUsername: String = "",
    isAppLockEnabled: Boolean = false,
    onOpenAccountAndSecurity: () -> Unit = {},
    onOpenHomeTab: () -> Unit = {},
    onCloseDrawer: () -> Unit = {},
    onOpenFolderInTerminal: (folderRelativePath: String) -> Unit = {},
    onInsertExternalFileIntoFolder: (folderRelativePath: String) -> Unit = {},
    onTreeHorizontalScrolledChanged: (Boolean) -> Unit = {},
    isSafLinked: Boolean = false,
    onOpenSafLinkedFolder: () -> Unit = {},
    useMaterialFileIcons: Boolean = true,
    guideLanguage: GuideLanguage = GuideLanguage.BILINGUAL
) {
    var showCreateFileDialog by remember { mutableStateOf(false) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var showGitHubImportDialog by remember { mutableStateOf(false) }
    var githubRepoInput by remember { mutableStateOf("") }
    var githubBranchInput by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<FlatFileNode?>(null) }
    var deleteTarget by remember { mutableStateOf<FlatFileNode?>(null) }
    var newEntryInput by remember { mutableStateOf("") }

    ModalDrawerSheet(
        drawerContainerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .width(326.dp)
            .fillMaxHeight()
    ) {
        Row(
            modifier = Modifier
                .fillMaxHeight()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Slim 46dp Vertical Activity Rail (top 5 tabs + bottom pinned utility icons)
            Column(
                modifier = Modifier
                    .width(46.dp)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Stage 16: Top-pinned Home shortcut directly above Files (opens Welcome Home without closing tabs)
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                            .clickable(onClick = onOpenHomeTab)
                            .testTag("drawer_rail_home_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Home,
                            contentDescription = IdeUiStrings.text(IdeStrKey.RAIL_HOME, guideLanguage),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 1.dp)
                    )

                    DrawerRailTab.entries.forEach { tab ->
                        val selected = selectedRailTab == tab
                        val showBadge = (tab == DrawerRailTab.ALERTS && alerts.isNotEmpty()) ||
                            (tab == DrawerRailTab.AI_PATCH && activeChunkCount > 0)
                        val railDesc = when (tab) {
                            DrawerRailTab.FILES -> IdeUiStrings.text(IdeStrKey.RAIL_FILES, guideLanguage)
                            DrawerRailTab.SEARCH -> IdeUiStrings.text(IdeStrKey.RAIL_SEARCH, guideLanguage)
                            DrawerRailTab.AI_PATCH -> IdeUiStrings.text(IdeStrKey.RAIL_AI_PATCH, guideLanguage)
                            DrawerRailTab.PLUGINS_BUILD -> IdeUiStrings.text(IdeStrKey.RAIL_TOOLS, guideLanguage)
                            DrawerRailTab.ALERTS -> IdeUiStrings.text(IdeStrKey.RAIL_ALERTS, guideLanguage)
                        }
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainerLow
                                )
                                .clickable {
                                    if (tab == DrawerRailTab.PLUGINS_BUILD) {
                                        onOpenSheetFromDrawer(ActiveModalSheet.TOOLS_HUB)
                                    } else {
                                        onSelectRailTab(tab)
                                    }
                                }
                                .testTag("drawer_rail_${tab.name}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = railDesc,
                                tint = if (selected) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp)
                            )
                            if (showBadge) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(5.dp)
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (tab == DrawerRailTab.ALERTS) MaterialTheme.colorScheme.error
                                            else MaterialTheme.colorScheme.secondary
                                        )
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                )

                // Bottom-pinned quick Help & Settings Hub icons (compact IDE style)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onOpenEditorGuide)
                            .testTag("drawer_rail_help_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                            contentDescription = "Step-by-step Guide",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onOpenSheetFromDrawer(ActiveModalSheet.SETTINGS_HUB) }
                            .testTag("drawer_rail_settings_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Settings Hub",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    // Acode-style Account & Security Profile Avatar button
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(
                                if (accountUsername.isNotBlank()) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerHigh
                            )
                            .clickable(onClick = onOpenAccountAndSecurity)
                            .testTag("drawer_rail_account_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (accountUsername.isNotBlank()) {
                            Text(
                                text = accountUsername.take(2).uppercase(Locale.US),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.AccountCircle,
                                contentDescription = "Account & App Security",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        if (accountUsername.isNotBlank() || isAppLockEnabled) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(3.dp)
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (accountUsername.isNotBlank()) MaterialTheme.colorScheme.secondary
                                        else MaterialTheme.colorScheme.tertiary
                                    )
                            )
                        }
                    }
                }
            }

            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Active Rail Content Panel
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                when (selectedRailTab) {
                    DrawerRailTab.FILES -> CompactFilesExplorerPanel(
                        activeProject = activeProject,
                        projects = projects,
                        flatFileNodes = flatFileNodes,
                        dirtyPaths = dirtyPaths,
                        activeTabPath = activeTabPath,
                        isOnline = isOnline,
                        onSelectProject = onSelectProject,
                        onImportZip = onImportZip,
                        onImportFolder = onImportFolder,
                        onOpenGitHubImport = { showGitHubImportDialog = true },
                        onOpenGitHubLiveWorkspace = { onOpenSheetFromDrawer(ActiveModalSheet.GITHUB_LIVE_WORKSPACE) },
                        onOpenProjectWizard = onOpenProjectWizard,
                        onToggleFolder = onToggleFolder,
                        onCollapseAllFolders = onCollapseAllFolders,
                        onOpenFile = onOpenFile,
                        onRequestNewFile = { prefix ->
                            newEntryInput = if (prefix.isBlank()) "app/src/main/java/NewFile.kt" else "$prefix/NewFile.kt"
                            showCreateFileDialog = true
                        },
                        onRequestNewFolder = { prefix ->
                            newEntryInput = if (prefix.isBlank()) "app/src/main/java/newpkg" else "$prefix/newpkg"
                            showCreateFolderDialog = true
                        },
                        onRequestRename = { node ->
                            newEntryInput = node.name
                            renameTarget = node
                        },
                        onRequestDelete = { node -> deleteTarget = node },
                        onOpenFolderInTerminal = onOpenFolderInTerminal,
                        onInsertExternalFileIntoFolder = onInsertExternalFileIntoFolder,
                        onTreeHorizontalScrolledChanged = onTreeHorizontalScrolledChanged,
                        isSafLinked = isSafLinked,
                        onOpenSafLinkedFolder = onOpenSafLinkedFolder,
                        useMaterialFileIcons = useMaterialFileIcons,
                        guideLanguage = guideLanguage
                    )

                    DrawerRailTab.SEARCH -> ProjectSearchPanel(
                        query = searchQuery,
                        replaceText = replaceQuery,
                        options = searchOptions,
                        result = searchResult,
                        isSearching = isSearching,
                        onQueryChanged = onUpdateSearchQuery,
                        onReplaceChanged = onUpdateReplaceQuery,
                        onOptionsChanged = onUpdateSearchOptions,
                        onRunSearch = onRunProjectSearch,
                        onReplaceAll = onReplaceAllAcrossFiles,
                        onJumpToMatch = onOpenFileAtLine,
                        onCloseDrawer = onCloseDrawer,
                        guideLanguage = guideLanguage
                    )

                    DrawerRailTab.AI_PATCH -> AiPatchRailPanel(
                        activeChunkCount = activeChunkCount,
                        onLaunchAiPatcher = { onOpenSheetFromDrawer(ActiveModalSheet.AI_PATCHER) }
                    )

                    DrawerRailTab.PLUGINS_BUILD -> PluginsBuildRailPanel(
                        onOpenSheet = onOpenSheetFromDrawer
                    )

                    DrawerRailTab.ALERTS -> AlertsRailPanel(
                        alerts = alerts,
                        onClearAll = onClearAlerts,
                        onOpenAlertSheet = onOpenSheetFromDrawer
                    )
                }
            }
        }
    }

    if (showGitHubImportDialog) {
        AlertDialog(
            onDismissRequest = { showGitHubImportDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Import from GitHub URL")
                    GuideHelpIconButton(
                        onClick = {
                            showGitHubImportDialog = false
                            onOpenGitHubImportGuide()
                        },
                        testTag = "github_import_guide_button"
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!isOnline) {
                        Text(
                            text = "Currently offline. Connect to the internet to clone a GitHub repository.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                    OutlinedTextField(
                        value = githubRepoInput,
                        onValueChange = { githubRepoInput = it },
                        label = { Text("Repository URL or owner/repo") },
                        placeholder = { Text("https://github.com/owner/repo") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("github_import_url_input")
                    )
                    OutlinedTextField(
                        value = githubBranchInput,
                        onValueChange = { githubBranchInput = it },
                        label = { Text("Branch (optional)") },
                        placeholder = { Text("main") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("github_import_branch_input")
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = isOnline && githubRepoInput.isNotBlank(),
                    onClick = {
                        onImportFromGitHub(
                            githubRepoInput.trim(),
                            githubBranchInput.trim().ifBlank { null }
                        )
                        showGitHubImportDialog = false
                    },
                    modifier = Modifier.testTag("github_import_confirm_button")
                ) { Text("Import") }
            },
            dismissButton = {
                TextButton(onClick = { showGitHubImportDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showCreateFileDialog) {
        AlertDialog(
            onDismissRequest = { showCreateFileDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Create New File") },
            text = {
                OutlinedTextField(
                    value = newEntryInput,
                    onValueChange = { newEntryInput = it },
                    label = { Text("Relative path") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onCreateFile(newEntryInput)
                        showCreateFileDialog = false
                    }
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateFileDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showCreateFolderDialog) {
        AlertDialog(
            onDismissRequest = { showCreateFolderDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Create New Folder") },
            text = {
                OutlinedTextField(
                    value = newEntryInput,
                    onValueChange = { newEntryInput = it },
                    label = { Text("Folder relative path") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onCreateFolder(newEntryInput)
                        showCreateFolderDialog = false
                    }
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateFolderDialog = false }) { Text("Cancel") }
            }
        )
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Rename ${target.name}") },
            text = {
                OutlinedTextField(
                    value = newEntryInput,
                    onValueChange = { newEntryInput = it },
                    label = { Text("New name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRenameEntry(target.relativePath, newEntryInput)
                        renameTarget = null
                    }
                ) { Text("Rename") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
            }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Delete ${if (target.isDirectory) "Folder" else "File"}?") },
            text = { Text("Permanently remove '${target.relativePath}' from the workspace?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteEntry(target.relativePath)
                        deleteTarget = null
                    }
                ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun CompactFilesExplorerPanel(
    activeProject: WorkspaceProject?,
    projects: List<WorkspaceProject>,
    flatFileNodes: List<FlatFileNode>,
    dirtyPaths: Set<String>,
    activeTabPath: String?,
    isOnline: Boolean,
    onSelectProject: (WorkspaceProject) -> Unit,
    onImportZip: () -> Unit,
    onImportFolder: () -> Unit,
    onOpenGitHubImport: () -> Unit,
    onOpenGitHubLiveWorkspace: () -> Unit,
    onOpenProjectWizard: () -> Unit,
    onToggleFolder: (String) -> Unit,
    onCollapseAllFolders: () -> Unit,
    onOpenFile: (String) -> Unit,
    onRequestNewFile: (folderPrefix: String) -> Unit,
    onRequestNewFolder: (folderPrefix: String) -> Unit,
    onRequestRename: (FlatFileNode) -> Unit,
    onRequestDelete: (FlatFileNode) -> Unit,
    onOpenFolderInTerminal: (folderPrefix: String) -> Unit,
    onInsertExternalFileIntoFolder: (folderPrefix: String) -> Unit,
    onTreeHorizontalScrolledChanged: (Boolean) -> Unit = {},
    isSafLinked: Boolean = false,
    onOpenSafLinkedFolder: () -> Unit = {},
    useMaterialFileIcons: Boolean = true,
    guideLanguage: GuideLanguage = GuideLanguage.BILINGUAL
) {
    var projectDropdownOpen by remember { mutableStateOf(false) }
    var actionsMenuOpen by remember { mutableStateOf(false) }
    val treeHorizontalScrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(treeHorizontalScrollState) {
        snapshotFlow { treeHorizontalScrollState.value > 0 }
            .distinctUntilChanged()
            .collect { scrolled ->
                onTreeHorizontalScrolledChanged(scrolled)
            }
    }
    LaunchedEffect(activeProject?.id) {
        if (treeHorizontalScrollState.value > 0) {
            treeHorizontalScrollState.scrollTo(0)
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            onTreeHorizontalScrolledChanged(false)
        }
    }

    val handleCollapseAllFolders: () -> Unit = {
        onCollapseAllFolders()
        if (treeHorizontalScrollState.value > 0) {
            coroutineScope.launch { treeHorizontalScrollState.animateScrollTo(0) }
        }
    }

    Column(modifier = Modifier.fillMaxHeight()) {
        // Ultra-Compact Single-Row Project Header: [📁 PROJECT-NAME ▾]  [⋮]
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .padding(start = 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { projectDropdownOpen = true }
                        .padding(vertical = 6.dp, horizontal = 4.dp)
                        .testTag("drawer_project_switcher"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Folder,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = (activeProject?.name ?: stringResource(R.string.drawer_explorer_title))
                            .uppercase(Locale.US),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.4.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = "Switch project",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }

                DropdownMenu(
                    expanded = projectDropdownOpen,
                    onDismissRequest = { projectDropdownOpen = false },
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    projects.forEach { proj ->
                        val isActive = proj.id == activeProject?.id
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(
                                        text = proj.name,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isActive) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${proj.fileCount} files",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (isActive) Icons.Default.Check else Icons.Outlined.Folder,
                                    contentDescription = null,
                                    tint = if (isActive) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            onClick = {
                                projectDropdownOpen = false
                                onSelectProject(proj)
                            }
                        )
                    }
                    if (projects.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    DropdownMenuItem(
                        text = { Text("Import ZIP") },
                        leadingIcon = { Icon(Icons.Default.FolderZip, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp)) },
                        onClick = {
                            projectDropdownOpen = false
                            onImportZip()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Import Folder") },
                        leadingIcon = { Icon(Icons.Default.FolderOpen, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(17.dp)) },
                        onClick = {
                            projectDropdownOpen = false
                            onImportFolder()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(if (isOnline) "Import from GitHub" else "Import from GitHub (Offline)") },
                        leadingIcon = { Icon(Icons.Default.CloudDownload, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(17.dp)) },
                        onClick = {
                            projectDropdownOpen = false
                            onOpenGitHubImport()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("New App Wizard") },
                        leadingIcon = { Icon(Icons.Default.AddBox, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(17.dp)) },
                        onClick = {
                            projectDropdownOpen = false
                            onOpenProjectWizard()
                        }
                    )
                }
            }

            // Header Overflow Menu (⋮) for New File, New Folder, Collapse All, Import & Wizard
            Box {
                IconButton(
                    onClick = { actionsMenuOpen = true },
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("drawer_header_more_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Explorer actions",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                DropdownMenu(
                    expanded = actionsMenuOpen,
                    onDismissRequest = { actionsMenuOpen = false },
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(
                                    text = IdeUiStrings.text(IdeStrKey.MENU_PHONE_FOLDER_SYNC, guideLanguage),
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (isSafLinked) {
                                    Text(
                                        text = IdeUiStrings.text(IdeStrKey.SAF_SYNC_BADGE_LINKED, guideLanguage),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF10B981),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.FolderCopy,
                                contentDescription = null,
                                tint = if (isSafLinked) Color(0xFF10B981) else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(17.dp)
                            )
                        },
                        modifier = Modifier.testTag("drawer_saf_linked_folder_button"),
                        onClick = {
                            actionsMenuOpen = false
                            onOpenSafLinkedFolder()
                        }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    DropdownMenuItem(
                        text = { Text("New File") },
                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.NoteAdd, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp)) },
                        modifier = Modifier.testTag("drawer_new_file_button"),
                        onClick = {
                            actionsMenuOpen = false
                            onRequestNewFile("")
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("New Folder") },
                        leadingIcon = { Icon(Icons.Default.CreateNewFolder, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(17.dp)) },
                        modifier = Modifier.testTag("drawer_new_folder_button"),
                        onClick = {
                            actionsMenuOpen = false
                            onRequestNewFolder("")
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Collapse All Folders") },
                        leadingIcon = { Icon(Icons.Default.UnfoldLess, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(17.dp)) },
                        modifier = Modifier.testTag("drawer_collapse_all_button"),
                        onClick = {
                            actionsMenuOpen = false
                            handleCollapseAllFolders()
                        }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    DropdownMenuItem(
                        text = { Text("Import ZIP") },
                        leadingIcon = { Icon(Icons.Default.FolderZip, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp)) },
                        modifier = Modifier.testTag("drawer_import_zip_button"),
                        onClick = {
                            actionsMenuOpen = false
                            onImportZip()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Import Folder") },
                        leadingIcon = { Icon(Icons.Default.FolderOpen, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(17.dp)) },
                        modifier = Modifier.testTag("drawer_import_folder_button"),
                        onClick = {
                            actionsMenuOpen = false
                            onImportFolder()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(if (isOnline) "Import from GitHub" else "Import from GitHub (Offline)") },
                        leadingIcon = { Icon(Icons.Default.CloudDownload, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(17.dp)) },
                        modifier = Modifier.testTag("drawer_import_github_button"),
                        onClick = {
                            actionsMenuOpen = false
                            onOpenGitHubImport()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("GitHub Live Workspace") },
                        leadingIcon = { Icon(Icons.Default.Cloud, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp)) },
                        modifier = Modifier.testTag("drawer_open_github_live_button"),
                        onClick = {
                            actionsMenuOpen = false
                            onOpenGitHubLiveWorkspace()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("New App Wizard") },
                        leadingIcon = { Icon(Icons.Default.AddBox, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(17.dp)) },
                        modifier = Modifier.testTag("drawer_new_project_button"),
                        onClick = {
                            actionsMenuOpen = false
                            onOpenProjectWizard()
                        }
                    )
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Full-Height 2D Scrollable Compact File Tree (Vertical LazyColumn + Horizontal Scroll)
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val contentWidthDp = remember(flatFileNodes, maxWidth) {
                computeFileTreeContentWidthDp(
                    nodes = flatFileNodes,
                    viewportWidthDp = maxWidth
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .horizontalScroll(treeHorizontalScrollState)
            ) {
                LazyColumn(
                    modifier = Modifier
                        .width(contentWidthDp)
                        .fillMaxHeight()
                        .padding(vertical = 2.dp)
                        .testTag("file_tree_lazy_column")
                ) {
                    items(
                        items = flatFileNodes,
                        key = { it.relativePath },
                        contentType = { if (it.isDirectory) "dir" else "file" }
                    ) { node ->
                        CompactFileTreeRow(
                            node = node,
                            rowWidthDp = contentWidthDp,
                            isSelected = node.relativePath == activeTabPath,
                            isDirty = node.relativePath in dirtyPaths,
                            onClick = {
                                if (node.isDirectory) onToggleFolder(node.relativePath)
                                else onOpenFile(node.relativePath)
                            },
                            onRequestNewFileInFolder = { onRequestNewFile(node.relativePath) },
                            onRequestNewFolderInFolder = { onRequestNewFolder(node.relativePath) },
                            onOpenFolderInTerminal = { onOpenFolderInTerminal(node.relativePath) },
                            onInsertExternalFileInFolder = { onInsertExternalFileIntoFolder(node.relativePath) },
                            onCollapseAllFolders = handleCollapseAllFolders,
                            onRequestRename = { onRequestRename(node) },
                            onRequestDelete = { onRequestDelete(node) },
                            useMaterialFileIcons = useMaterialFileIcons,
                            guideLanguage = guideLanguage
                        )
                    }
                }
            }
        }

        // Subtle 1-line Compact Status Footer
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
        Text(
            text = "${activeProject?.fileCount ?: 0} files • Long-press item for options",
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 5.dp)
        )
    }
}

internal fun computeFileTreeContentWidthDp(
    nodes: List<FlatFileNode>,
    viewportWidthDp: Dp,
    leftPaddingDp: Dp = 12.dp,
    indentStepDp: Dp = 16.dp,
    iconAndSpacingDp: Dp = 56.dp,
    approxCharWidthDp: Float = 8.5f,
    rightBreathingPaddingDp: Dp = 28.dp,
    maxContentWidthDp: Dp = 1400.dp
): Dp {
    if (nodes.isEmpty()) return viewportWidthDp
    var maxRowWidthDp = viewportWidthDp
    for (node in nodes) {
        val rowWidthDp = leftPaddingDp +
            (indentStepDp * node.depth) +
            iconAndSpacingDp +
            (node.name.length * approxCharWidthDp).dp +
            rightBreathingPaddingDp
        if (rowWidthDp > maxRowWidthDp) {
            maxRowWidthDp = rowWidthDp
        }
    }
    return maxOf(viewportWidthDp, maxRowWidthDp.coerceAtMost(maxContentWidthDp))
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CompactFileTreeRow(
    node: FlatFileNode,
    rowWidthDp: Dp,
    isSelected: Boolean,
    isDirty: Boolean,
    onClick: () -> Unit,
    onRequestNewFileInFolder: () -> Unit,
    onRequestNewFolderInFolder: () -> Unit,
    onOpenFolderInTerminal: () -> Unit,
    onInsertExternalFileInFolder: () -> Unit,
    onCollapseAllFolders: () -> Unit,
    onRequestRename: () -> Unit,
    onRequestDelete: () -> Unit,
    useMaterialFileIcons: Boolean = true,
    guideLanguage: GuideLanguage = GuideLanguage.BILINGUAL
) {
    var contextMenuOpen by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val guideColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
    val baseStartDp = 12.dp
    val stepIndentDp = 16.dp
    val indentDp = stepIndentDp * node.depth

    Box {
        Row(
            modifier = Modifier
                .width(rowWidthDp)
                .height(36.dp)
                .background(
                    if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    else MaterialTheme.colorScheme.surface
                )
                .drawBehind {
                    if (node.depth > 0) {
                        val basePx = baseStartDp.toPx()
                        val stepPx = stepIndentDp.toPx()
                        val strokePx = 1.dp.toPx()
                        for (level in 0 until node.depth) {
                            val x = basePx + (level * stepPx) + 8.dp.toPx()
                            drawLine(
                                color = guideColor,
                                start = Offset(x, 0f),
                                end = Offset(x, size.height),
                                strokeWidth = strokePx
                            )
                        }
                    }
                }
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        contextMenuOpen = true
                    }
                )
                .padding(start = baseStartDp + indentDp, end = 10.dp)
                .testTag("tree_node_${node.name}"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (node.isDirectory) {
                Icon(
                    imageVector = if (node.isExpanded) Icons.Outlined.Folder else Icons.Default.Folder,
                    contentDescription = null,
                    tint = if (node.isExpanded) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f),
                    modifier = Modifier.size(17.dp)
                )
            } else {
                CompactFileTypeIcon(
                    fileName = node.name,
                    language = node.language,
                    boxSize = 18.dp,
                    useMaterialFileIcons = useMaterialFileIcons
                )
            }

            Spacer(Modifier.width(9.dp))

            Text(
                text = node.name,
                style = MaterialTheme.typography.bodyMedium,
                fontSize = 13.5.sp,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (isSelected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Visible,
                modifier = Modifier.weight(1f, fill = false)
            )

            if (isDirty) {
                Box(
                    modifier = Modifier
                        .padding(start = 6.dp)
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.tertiary)
                )
            }
        }

        DropdownMenu(
            expanded = contextMenuOpen,
            onDismissRequest = { contextMenuOpen = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            if (node.isDirectory) {
                DropdownMenuItem(
                    text = { Text(IdeUiStrings.text(IdeStrKey.FOLDER_OPEN_TERMINAL, guideLanguage), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = { Icon(Icons.Default.Terminal, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(17.dp)) },
                    modifier = Modifier.testTag("folder_action_open_terminal"),
                    onClick = {
                        contextMenuOpen = false
                        onOpenFolderInTerminal()
                    }
                )
                DropdownMenuItem(
                    text = { Text(IdeUiStrings.text(IdeStrKey.MENU_NEW_FILE, guideLanguage), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.NoteAdd, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp)) },
                    onClick = {
                        contextMenuOpen = false
                        onRequestNewFileInFolder()
                    }
                )
                DropdownMenuItem(
                    text = { Text(IdeUiStrings.text(IdeStrKey.FOLDER_INSERT_FILE, guideLanguage), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = { Icon(Icons.Default.FileUpload, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(17.dp)) },
                    modifier = Modifier.testTag("folder_action_insert_file"),
                    onClick = {
                        contextMenuOpen = false
                        onInsertExternalFileInFolder()
                    }
                )
                DropdownMenuItem(
                    text = { Text("New Subfolder", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = { Icon(Icons.Default.CreateNewFolder, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(17.dp)) },
                    onClick = {
                        contextMenuOpen = false
                        onRequestNewFolderInFolder()
                    }
                )
                DropdownMenuItem(
                    text = { Text(IdeUiStrings.text(IdeStrKey.FOLDER_COLLAPSE_ALL, guideLanguage), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = { Icon(Icons.Default.UnfoldLess, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(17.dp)) },
                    modifier = Modifier.testTag("folder_action_collapse_all"),
                    onClick = {
                        contextMenuOpen = false
                        onCollapseAllFolders()
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
            DropdownMenuItem(
                text = { Text("Rename") },
                leadingIcon = { Icon(Icons.Default.DriveFileRenameOutline, contentDescription = null, modifier = Modifier.size(17.dp)) },
                onClick = {
                    contextMenuOpen = false
                    onRequestRename()
                }
            )
            DropdownMenuItem(
                text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                leadingIcon = {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(17.dp)
                    )
                },
                onClick = {
                    contextMenuOpen = false
                    onRequestDelete()
                }
            )
        }
    }
}

@Composable
private fun ProjectSearchPanel(
    query: String,
    replaceText: String,
    options: ProjectSearchOptions,
    result: ProjectSearchResult,
    isSearching: Boolean,
    onQueryChanged: (String) -> Unit,
    onReplaceChanged: (String) -> Unit,
    onOptionsChanged: (ProjectSearchOptions) -> Unit,
    onRunSearch: () -> Unit,
    onReplaceAll: () -> Unit,
    onJumpToMatch: (String, Int) -> Unit,
    onCloseDrawer: () -> Unit = {},
    guideLanguage: GuideLanguage = GuideLanguage.BILINGUAL
) {
    var replaceExpanded by remember { mutableStateOf(false) }
    var globsExpanded by remember { mutableStateOf(false) }
    var showReplaceAllConfirm by remember { mutableStateOf(false) }
    val collapsedGroups = remember { mutableStateMapOf<String, Boolean>() }

    Column(
        modifier = Modifier
            .fillMaxHeight()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        // Clean Header: Search in files + match badge + × close
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = IdeUiStrings.text(IdeStrKey.SEARCH_IN_FILES_TITLE, guideLanguage),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (result.totalMatches > 0) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = "${result.totalMatches}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                }
            }
            IconButton(
                onClick = onCloseDrawer,
                modifier = Modifier
                    .size(30.dp)
                    .testTag("search_panel_close_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = IdeUiStrings.text(IdeStrKey.CLOSE, guideLanguage),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        // Single clean Search input with clear (×)
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChanged,
            placeholder = {
                Text(
                    text = IdeUiStrings.text(IdeStrKey.SEARCH_PLACEHOLDER, guideLanguage),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            singleLine = true,
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(
                        onClick = { onQueryChanged("") },
                        modifier = Modifier
                            .size(28.dp)
                            .testTag("project_search_clear_button")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Clear search", modifier = Modifier.size(15.dp))
                    }
                }
            },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("project_search_query_input")
        )

        // Compact 4-Chip Strip: aA (Case), a-z (Whole Word), .* (Regex), IDX (Indexed Fast Search) + Go
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CompactSearchToggleChip(
                label = "aA",
                selected = options.caseSensitive,
                tag = "search_opt_case",
                onClick = { onOptionsChanged(options.copy(caseSensitive = !options.caseSensitive)) }
            )
            CompactSearchToggleChip(
                label = "a-z",
                selected = options.wholeWord,
                tag = "search_opt_word",
                onClick = { onOptionsChanged(options.copy(wholeWord = !options.wholeWord)) }
            )
            CompactSearchToggleChip(
                label = ".*",
                selected = options.useRegex,
                tag = "search_opt_regex",
                onClick = { onOptionsChanged(options.copy(useRegex = !options.useRegex)) }
            )
            CompactSearchToggleChip(
                label = "IDX",
                selected = options.indexedFastSearch,
                tag = "search_opt_idx",
                onClick = { onOptionsChanged(options.copy(indexedFastSearch = !options.indexedFastSearch)) }
            )
            Spacer(Modifier.weight(1f))
            Surface(
                onClick = { if (query.isNotEmpty() && !isSearching) onRunSearch() },
                color = if (query.isNotEmpty() && !isSearching) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.testTag("project_search_run_button")
            ) {
                Text(
                    text = if (isSearching) "…" else "Go",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (query.isNotEmpty() && !isSearching) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        // Collapsible Row 1: ▸ Replace (collapsed by default)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .clickable { replaceExpanded = !replaceExpanded }
                .padding(vertical = 3.dp, horizontal = 2.dp)
                .testTag("search_toggle_replace_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = if (replaceExpanded) Icons.Default.ExpandMore else Icons.Default.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = IdeUiStrings.text(IdeStrKey.REPLACE, guideLanguage),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (replaceExpanded) {
            OutlinedTextField(
                value = replaceText,
                onValueChange = onReplaceChanged,
                placeholder = {
                    Text(
                        text = IdeUiStrings.text(IdeStrKey.REPLACE_PLACEHOLDER, guideLanguage),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("project_search_replace_input")
            )
            FilledTonalButton(
                onClick = { showReplaceAllConfirm = true },
                enabled = query.isNotEmpty() && result.totalMatches > 0 && !isSearching,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("project_search_replace_all_button")
            ) {
                Text(
                    text = "${IdeUiStrings.text(IdeStrKey.REPLACE_ALL, guideLanguage)} (${result.totalMatches})",
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Collapsible Row 2: ▸ Exclude / Include (collapsed by default)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .clickable { globsExpanded = !globsExpanded }
                .padding(vertical = 3.dp, horizontal = 2.dp)
                .testTag("search_toggle_globs_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = if (globsExpanded) Icons.Default.ExpandMore else Icons.Default.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = IdeUiStrings.text(IdeStrKey.INCLUDE_EXCLUDE_HEADER, guideLanguage),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (globsExpanded) {
            OutlinedTextField(
                value = options.excludeGlob,
                onValueChange = { onOptionsChanged(options.copy(excludeGlob = it)) },
                placeholder = {
                    Text(
                        text = IdeUiStrings.text(IdeStrKey.EXCLUDE_PLACEHOLDER, guideLanguage),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("project_search_exclude_input")
            )
            OutlinedTextField(
                value = options.includeGlob,
                onValueChange = { onOptionsChanged(options.copy(includeGlob = it)) },
                placeholder = {
                    Text(
                        text = IdeUiStrings.text(IdeStrKey.INCLUDE_PLACEHOLDER, guideLanguage),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("project_search_include_input")
            )
        }

        // Calm inline regex error card
        result.errorMessage?.let { err ->
            Surface(
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = err,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }
        }

        Text(
            text = "${result.totalMatches} match(es) in ${result.groups.size} file(s) • ${result.filesSearched} scanned${if (result.indexedModeUsed) " (IDX)" else ""}",
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            items(result.groups, key = { it.relativePath }) { group ->
                val isCollapsed = collapsedGroups[group.relativePath] == true
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(7.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { collapsedGroups[group.relativePath] = !isCollapsed },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (isCollapsed) Icons.Default.ChevronRight else Icons.Default.ExpandMore,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = group.fileName,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = "${group.matches.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                        if (!isCollapsed) {
                            Spacer(Modifier.height(3.dp))
                            group.matches.take(25).forEach { m ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onJumpToMatch(m.relativePath, m.line1Based) }
                                        .padding(vertical = 2.dp, horizontal = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "L${m.line1Based}",
                                        fontFamily = JetBrainsMonoFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.tertiary
                                    )
                                    Text(
                                        text = m.lineSnippet,
                                        fontFamily = JetBrainsMonoFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showReplaceAllConfirm) {
        AlertDialog(
            onDismissRequest = { showReplaceAllConfirm = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(IdeUiStrings.text(IdeStrKey.REPLACE_ALL_CONFIRM_TITLE, guideLanguage)) },
            text = {
                Text("Replace ${result.totalMatches} match(es) of \"$query\" with \"$replaceText\" across ${result.groups.size} file(s)? A full 1-tap Atomic Undo snapshot will be saved.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showReplaceAllConfirm = false
                        onReplaceAll()
                    }
                ) { Text(IdeUiStrings.text(IdeStrKey.REPLACE_ALL, guideLanguage)) }
            },
            dismissButton = {
                TextButton(onClick = { showReplaceAllConfirm = false }) { Text(IdeUiStrings.text(IdeStrKey.CANCEL, guideLanguage)) }
            }
        )
    }
}

@Composable
private fun CompactSearchToggleChip(
    label: String,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(7.dp),
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier.testTag(tag)
    ) {
        Text(
            text = label,
            fontFamily = JetBrainsMonoFamily,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun AiPatchRailPanel(
    activeChunkCount: Int,
    onLaunchAiPatcher: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "C++17 AI PATCHER",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.4.sp,
            color = MaterialTheme.colorScheme.onSurface
        )
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = if (activeChunkCount > 0) "$activeChunkCount chunk(s) staged" else "Ready to parse AI diffs",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = "6-layer auto-parser, Odia/English mismatch diagnostics, flexible indentation, and disk-backed Atomic Undo.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Button(
            onClick = onLaunchAiPatcher,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("drawer_launch_ai_patcher_button")
        ) {
            Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Open AI Patcher")
        }
    }
}

@Composable
private fun PluginsBuildRailPanel(
    onOpenSheet: (ActiveModalSheet) -> Unit
) {
    val itemsList = listOf(
        Triple("External Plugin Store", "Zero-bloat Themes, Web Tools, Snippets & Grammars", ActiveModalSheet.PLUGIN_STORE to Icons.Default.Extension),
        Triple("GitHub Live Workspace", "Direct Repo/Branch Edit, OAuth Device Flow & Gists", ActiveModalSheet.GITHUB_LIVE_WORKSPACE to Icons.Default.Cloud),
        Triple("1-Click Autopilot Hub", "Import & Audit, AI Patch, Test APK & Play .aab", ActiveModalSheet.AUTOPILOT_HUB to Icons.Default.Bolt),
        Triple("Pro Build Dashboard", "GitHub Auto-CI, Local ARM64 & APK Install", ActiveModalSheet.PRO_BUILD_DASHBOARD to Icons.Default.Build),
        Triple("Custom Workflow Packs", "GitHub CDN & Local ZIP CI workflows", ActiveModalSheet.WORKFLOW_PACKS to Icons.Default.Extension),
        Triple("Toolchains & GitHub PAT", "Manage .tar.xz NDK/SDK/JDK & PAT", ActiveModalSheet.PLUGIN_MANAGER to Icons.Default.Extension),
        Triple("Feature & Snippet Store", "Inject Room, Retrofit, Permissions & Code", ActiveModalSheet.FEATURE_STORE to Icons.Default.Storefront),
        Triple("App Icon Generator", "Local PNG/JPG/WebP/SVG → 5 mipmap densities", ActiveModalSheet.APP_ICON_GENERATOR to Icons.Default.AutoAwesome),
        Triple("SVG Studio", "Inspect .svg tags & convert 1-click → Vector", ActiveModalSheet.SVG_STUDIO to Icons.Default.Draw),
        Triple("Splash Studio", "Android 12+ Launch Screen + safe setup", ActiveModalSheet.SPLASH_STUDIO to Icons.Default.AutoAwesome),
        Triple("App & Build Features", "Package ID, Java CI, ViewBinding, MultiDex & R8", ActiveModalSheet.BUILD_FEATURES to Icons.Default.Tune),
        Triple("Release Helper", "Bump versionCode & Play Store guardrails", ActiveModalSheet.RELEASE_HELPER to Icons.Default.RocketLaunch),
        Triple("Running Processes", "JVM/Native heap KPIs & active workers", ActiveModalSheet.RUNNING_PROCESSES to Icons.Default.Memory),
        Triple("Live Logcat Viewer", "App log stream & stacktrace jump", ActiveModalSheet.LOGCAT_VIEWER to Icons.Default.BugReport)
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxHeight()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        item {
            Text(
                text = "PLUGINS & BUILD HUB",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.4.sp,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
            )
        }
        items(itemsList) { (title, subtitle, pair) ->
            val (sheet, icon) = pair
            Surface(
                onClick = { onOpenSheet(sheet) },
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(9.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rail_tool_${sheet.name}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(subtitle, style = MaterialTheme.typography.labelSmall, fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun AlertsRailPanel(
    alerts: List<IdeAlertItem>,
    onClearAll: () -> Unit,
    onOpenAlertSheet: (ActiveModalSheet) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "ALERTS (${alerts.size})",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.4.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (alerts.isNotEmpty()) {
                TextButton(
                    onClick = onClearAll,
                    modifier = Modifier.testTag("alerts_clear_all_button")
                ) {
                    Text("Clear All", style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        if (alerts.isEmpty()) {
            Text(
                text = "All clear. Build notices, patch summaries, and diagnostics appear here.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                items(alerts, key = { it.id }) { item ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(9.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = item.targetSheet != null) {
                                item.targetSheet?.let(onOpenAlertSheet)
                            }
                    ) {
                        Column(
                            modifier = Modifier.padding(9.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = item.timestampLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = item.detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}
