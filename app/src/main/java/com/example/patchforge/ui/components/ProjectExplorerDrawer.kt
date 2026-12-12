package com.example.patchforge.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.FindReplace
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.patchforge.search.ProjectSearchOptions
import com.example.patchforge.search.ProjectSearchResult
import com.example.patchforge.ui.state.ActiveModalSheet
import com.example.patchforge.workspace.FlatFileNode
import com.example.patchforge.workspace.WorkspaceProject
import com.example.ui.theme.JetBrainsMonoFamily

enum class DrawerRailTab(val label: String, val icon: ImageVector) {
    FILES("Files", Icons.Default.Folder),
    SEARCH("Search", Icons.Default.Search),
    AI_PATCH("AI Patch", Icons.Default.Bolt),
    PLUGINS_BUILD("Build", Icons.Default.Extension),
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
 * Stage 6 5-Tab Vertical Left Activity Rail + Contextual Panel Drawer:
 * 1. Files (Project Explorer + color-coded badges + dirty indicators + Import/GitHub/Wizard)
 * 2. Search (Project-Wide Search & Replace with aA / a-z / .* / globs + Atomic Replace All)
 * 3. AI Patch (Quick C++17 chunk status summary + 1-tap launch)
 * 4. Plugins & Build (Pro Build Dashboard, Toolchains & PAT, Feature Store, Icon Gen, Release, Processes, Logcat)
 * 5. Alerts (Actionable in-app Notification Center with Clear All & tap-to-navigate)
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
    onOpenGitHubImportGuide: () -> Unit = {}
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
            .width(344.dp)
            .fillMaxHeight()
    ) {
        Row(
            modifier = Modifier
                .fillMaxHeight()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Left Vertical 5-Tab Activity Rail
            Column(
                modifier = Modifier
                    .width(54.dp)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DrawerRailTab.entries.forEach { tab ->
                    val selected = selectedRailTab == tab
                    val showBadge = (tab == DrawerRailTab.ALERTS && alerts.isNotEmpty()) ||
                        (tab == DrawerRailTab.AI_PATCH && activeChunkCount > 0)
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (selected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerLow
                            )
                            .clickable { onSelectRailTab(tab) }
                            .testTag("drawer_rail_${tab.name}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(21.dp)
                        )
                        if (showBadge) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .size(7.dp)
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

            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Active Rail Content Panel
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                when (selectedRailTab) {
                    DrawerRailTab.FILES -> FilesExplorerPanel(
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
                        onOpenProjectWizard = onOpenProjectWizard,
                        onToggleFolder = onToggleFolder,
                        onOpenFile = onOpenFile,
                        onRequestNewFile = {
                            newEntryInput = "app/src/main/java/NewFile.kt"
                            showCreateFileDialog = true
                        },
                        onRequestNewFolder = {
                            newEntryInput = "app/src/main/java/newpkg"
                            showCreateFolderDialog = true
                        },
                        onRequestRename = { node ->
                            newEntryInput = node.name
                            renameTarget = node
                        },
                        onRequestDelete = { node -> deleteTarget = node }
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
                        onJumpToMatch = onOpenFileAtLine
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
private fun FilesExplorerPanel(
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
    onOpenProjectWizard: () -> Unit,
    onToggleFolder: (String) -> Unit,
    onOpenFile: (String) -> Unit,
    onRequestNewFile: () -> Unit,
    onRequestNewFolder: () -> Unit,
    onRequestRename: (FlatFileNode) -> Unit,
    onRequestDelete: (FlatFileNode) -> Unit
) {
    Column(modifier = Modifier.fillMaxHeight()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.drawer_explorer_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${activeProject?.name ?: "No Project"} • ${activeProject?.fileCount ?: 0} files",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row {
                IconButton(
                    onClick = onRequestNewFile,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("drawer_new_file_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.NoteAdd,
                        contentDescription = stringResource(R.string.cd_create_file),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onRequestNewFolder,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("drawer_new_folder_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.CreateNewFolder,
                        contentDescription = stringResource(R.string.cd_create_folder),
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Import ZIP / Folder Buttons
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilledTonalButton(
                onClick = onImportZip,
                modifier = Modifier
                    .weight(1f)
                    .testTag("drawer_import_zip_button"),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.primary
                )
            ) {
                Icon(Icons.Default.FolderZip, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("ZIP", style = MaterialTheme.typography.labelMedium)
            }
            FilledTonalButton(
                onClick = onImportFolder,
                modifier = Modifier
                    .weight(1f)
                    .testTag("drawer_import_folder_button"),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface
                )
            ) {
                Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Folder", style = MaterialTheme.typography.labelMedium)
            }
        }

        // GitHub URL & New App Wizard Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilledTonalButton(
                onClick = onOpenGitHubImport,
                modifier = Modifier
                    .weight(1f)
                    .testTag("drawer_import_github_button"),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = if (isOnline) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = if (isOnline) MaterialTheme.colorScheme.secondary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            ) {
                Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("GitHub", style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
            FilledTonalButton(
                onClick = onOpenProjectWizard,
                modifier = Modifier
                    .weight(1f)
                    .testTag("drawer_new_project_button"),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.tertiary
                )
            ) {
                Icon(Icons.Default.AddBox, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("New App", style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
        }

        // Workspace Switcher Pills
        if (projects.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                projects.take(3).forEach { proj ->
                    val active = proj.id == activeProject?.id
                    Surface(
                        onClick = { onSelectProject(proj) },
                        shape = RoundedCornerShape(8.dp),
                        color = if (active) MaterialTheme.colorScheme.secondaryContainer
                        else MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(
                            1.dp,
                            if (active) MaterialTheme.colorScheme.secondary
                            else MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        Text(
                            text = proj.name.take(12),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) MaterialTheme.colorScheme.secondary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(top = 4.dp))

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(vertical = 4.dp)
        ) {
            items(
                items = flatFileNodes,
                key = { it.relativePath },
                contentType = { if (it.isDirectory) "dir" else "file" }
            ) { node ->
                FileTreeRow(
                    node = node,
                    isSelected = node.relativePath == activeTabPath,
                    isDirty = node.relativePath in dirtyPaths,
                    onClick = {
                        if (node.isDirectory) onToggleFolder(node.relativePath)
                        else onOpenFile(node.relativePath)
                    },
                    onRequestRename = { onRequestRename(node) },
                    onRequestDelete = { onRequestDelete(node) }
                )
            }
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
    onJumpToMatch: (String, Int) -> Unit
) {
    var showReplaceAndGlobs by remember { mutableStateOf(false) }
    val collapsedGroups = remember { mutableStateMapOf<String, Boolean>() }

    Column(
        modifier = Modifier
            .fillMaxHeight()
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Search in Files",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            TextButton(
                onClick = { showReplaceAndGlobs = !showReplaceAndGlobs },
                modifier = Modifier.testTag("search_toggle_replace_button")
            ) {
                Icon(Icons.Default.FindReplace, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (showReplaceAndGlobs) "Hide Options" else "Replace / Globs", style = MaterialTheme.typography.labelSmall)
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = onQueryChanged,
            placeholder = { Text("Search workspace…") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("project_search_query_input")
        )

        // Toggle chips: aA (Case), a-z (Whole Word), .* (Regex)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = options.caseSensitive,
                onClick = { onOptionsChanged(options.copy(caseSensitive = !options.caseSensitive)) },
                label = { Text("aA", style = MaterialTheme.typography.labelSmall) },
                modifier = Modifier.testTag("search_opt_case")
            )
            FilterChip(
                selected = options.wholeWord,
                onClick = { onOptionsChanged(options.copy(wholeWord = !options.wholeWord)) },
                label = { Text("a-z", style = MaterialTheme.typography.labelSmall) },
                modifier = Modifier.testTag("search_opt_word")
            )
            FilterChip(
                selected = options.useRegex,
                onClick = { onOptionsChanged(options.copy(useRegex = !options.useRegex)) },
                label = { Text(".*", style = MaterialTheme.typography.labelSmall) },
                modifier = Modifier.testTag("search_opt_regex")
            )
            Spacer(Modifier.weight(1f))
            Button(
                onClick = onRunSearch,
                enabled = query.isNotEmpty() && !isSearching,
                modifier = Modifier.testTag("project_search_run_button")
            ) {
                Text(if (isSearching) "…" else "Go", style = MaterialTheme.typography.labelSmall)
            }
        }

        if (showReplaceAndGlobs) {
            OutlinedTextField(
                value = replaceText,
                onValueChange = onReplaceChanged,
                label = { Text("Replace with") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("project_search_replace_input")
            )
            OutlinedTextField(
                value = options.includeGlob,
                onValueChange = { onOptionsChanged(options.copy(includeGlob = it)) },
                label = { Text("Include files (e.g. *.kt, *.cpp)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = options.excludeGlob,
                onValueChange = { onOptionsChanged(options.copy(excludeGlob = it)) },
                label = { Text("Exclude files (e.g. *Test.kt)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            FilledTonalButton(
                onClick = onReplaceAll,
                enabled = query.isNotEmpty() && result.totalMatches > 0 && !isSearching,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("project_search_replace_all_button")
            ) {
                Text("Replace All Across Files (Atomic Undo)", style = MaterialTheme.typography.labelSmall)
            }
        }

        result.errorMessage?.let { err ->
            Text(text = err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }

        Text(
            text = "${result.totalMatches} match(es) in ${result.groups.size} file(s) (scanned ${result.filesSearched})",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(result.groups, key = { it.relativePath }) { group ->
                val isCollapsed = collapsedGroups[group.relativePath] == true
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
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
                                modifier = Modifier.size(16.dp),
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
                            Text(
                                text = "${group.matches.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        if (!isCollapsed) {
                            Spacer(Modifier.height(4.dp))
                            group.matches.take(25).forEach { m ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onJumpToMatch(m.relativePath, m.line1Based) }
                                        .padding(vertical = 3.dp, horizontal = 4.dp),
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
}

@Composable
private fun AiPatchRailPanel(
    activeChunkCount: Int,
    onLaunchAiPatcher: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "C++17 Multi-File AI Patcher",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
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
        Triple("⚡ 1-Click Autopilot Hub", "Import & Audit, AI Patch, Test APK & Play .aab", ActiveModalSheet.AUTOPILOT_HUB to Icons.Default.Bolt),
        Triple("Pro Build Dashboard", "GitHub Auto-CI, Local ARM64 & APK Install", ActiveModalSheet.PRO_BUILD_DASHBOARD to Icons.Default.Build),
        Triple("Custom Workflow Packs", "GitHub CDN & Local ZIP CI workflows", ActiveModalSheet.WORKFLOW_PACKS to Icons.Default.Extension),
        Triple("Toolchains & GitHub PAT", "Manage .tar.xz NDK/SDK/JDK & PAT", ActiveModalSheet.PLUGIN_MANAGER to Icons.Default.Extension),
        Triple("Feature & Snippet Store", "Inject Room, Retrofit, Permissions & Code", ActiveModalSheet.FEATURE_STORE to Icons.Default.Storefront),
        Triple("App Icon Generator", "Local PNG/JPG/WebP/SVG → 5 mipmap densities", ActiveModalSheet.APP_ICON_GENERATOR to Icons.Default.AutoAwesome),
        Triple("🎨 SVG Studio", "Inspect .svg tags & convert 1-click → Vector", ActiveModalSheet.SVG_STUDIO to Icons.Default.Draw),
        Triple("✨ Splash Studio", "Android 12+ Launch Screen + safe setup", ActiveModalSheet.SPLASH_STUDIO to Icons.Default.AutoAwesome),
        Triple("⚙️ App & Build Features", "Package ID, Java CI, ViewBinding, MultiDex & R8", ActiveModalSheet.BUILD_FEATURES to Icons.Default.Tune),
        Triple("Release Helper", "Bump versionCode & Play Store guardrails", ActiveModalSheet.RELEASE_HELPER to Icons.Default.RocketLaunch),
        Triple("Running Processes", "JVM/Native heap KPIs & active workers", ActiveModalSheet.RUNNING_PROCESSES to Icons.Default.Memory),
        Triple("Live Logcat Viewer", "App log stream & stacktrace jump", ActiveModalSheet.LOGCAT_VIEWER to Icons.Default.BugReport)
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxHeight()
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Text(
                text = "Plugins & Build Hub",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
            )
        }
        items(itemsList) { (title, subtitle, pair) ->
            val (sheet, icon) = pair
            Surface(
                onClick = { onOpenSheet(sheet) },
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rail_tool_${sheet.name}")
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(19.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                        Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Alerts (${alerts.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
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
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(8.dp)
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(alerts, key = { it.id }) { item ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = item.targetSheet != null) {
                                item.targetSheet?.let(onOpenAlertSheet)
                            }
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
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

@Composable
private fun FileTreeRow(
    node: FlatFileNode,
    isSelected: Boolean,
    isDirty: Boolean,
    onClick: () -> Unit,
    onRequestRename: () -> Unit,
    onRequestDelete: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    val indentDp = (node.depth * 12).dp

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
            .background(
                if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                else MaterialTheme.colorScheme.surface
            )
            .clickable(onClick = onClick)
            .padding(start = 8.dp + indentDp, end = 2.dp)
            .testTag("tree_node_${node.name}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (node.isDirectory) {
            Icon(
                imageVector = if (node.isExpanded) Icons.Default.ExpandMore else Icons.Default.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(3.dp))
            Icon(
                imageVector = if (node.isExpanded) Icons.Default.FolderOpen else Icons.Default.Folder,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
        } else {
            Spacer(Modifier.width(18.dp))
            Icon(
                imageVector = Icons.Default.Description,
                contentDescription = null,
                tint = languageBadgeColor(node.language),
                modifier = Modifier.size(15.dp)
            )
        }

        Spacer(Modifier.width(6.dp))

        Text(
            text = node.name,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        if (isDirty) {
            Box(
                modifier = Modifier
                    .padding(end = 4.dp)
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.tertiary)
            )
        }

        if (!node.isDirectory) {
            Surface(
                color = languageBadgeColor(node.language).copy(alpha = 0.16f),
                shape = RoundedCornerShape(4.dp)
            ) {
                Text(
                    text = node.language.badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = languageBadgeColor(node.language),
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
        }

        Box {
            IconButton(
                onClick = { menuOpen = true },
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "File options",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp)
                )
            }
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                DropdownMenuItem(
                    text = { Text("Rename") },
                    leadingIcon = { Icon(Icons.Default.DriveFileRenameOutline, contentDescription = null) },
                    onClick = {
                        menuOpen = false
                        onRequestRename()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                    leadingIcon = {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                    },
                    onClick = {
                        menuOpen = false
                        onRequestDelete()
                    }
                )
            }
        }
    }
}
