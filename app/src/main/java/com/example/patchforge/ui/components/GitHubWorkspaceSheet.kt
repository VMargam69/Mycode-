package com.example.patchforge.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.patchforge.github.live.GitHubContentEntry
import com.example.patchforge.github.live.GitHubDestructiveMode
import com.example.patchforge.github.live.GitHubGistItem
import com.example.patchforge.github.live.GitHubLiveContentsClient
import com.example.patchforge.github.live.GitHubLiveWorkspaceState
import com.example.patchforge.github.live.GitHubRepoItem
import com.example.patchforge.github.live.GitHubWorkspaceTab
import com.example.patchforge.guide.ContextualBannerId
import com.example.patchforge.guide.GuideLanguage
import com.example.patchforge.security.AppLockConfig
import com.example.patchforge.security.AppLockTimeout
import com.example.patchforge.ui.i18n.IdeStrKey
import com.example.patchforge.ui.i18n.IdeUiStrings
import com.example.patchforge.workspace.CodeLanguage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GitHubWorkspaceSheet(
    state: GitHubLiveWorkspaceState,
    isOnline: Boolean,
    guideLanguage: GuideLanguage = GuideLanguage.BILINGUAL,
    appLockConfig: AppLockConfig = AppLockConfig(),
    onDismiss: () -> Unit,
    onSelectTab: (GitHubWorkspaceTab) -> Unit,
    onOpenGuide: () -> Unit,
    onOpenSecurityGuide: () -> Unit = onOpenGuide,
    onRefreshCurrent: () -> Unit,
    // Auth & Account
    onStartDeviceFlow: (clientId: String) -> Unit,
    onCancelDeviceFlow: () -> Unit,
    onSignInWithPat: (pat: String) -> Unit,
    onReconnect: () -> Unit,
    onSignOut: () -> Unit,
    onClearCache: () -> Unit,
    onToggleAskCommitMessage: (Boolean) -> Unit,
    onToggleLivePluginEnabled: (Boolean) -> Unit,
    onShowMessage: (String) -> Unit,
    // App Lock & Security
    onSaveAppPin: (String) -> Unit = {},
    onToggleAppLockEnabled: (Boolean) -> Unit = {},
    onToggleAppLockBiometric: (Boolean) -> Unit = {},
    onSelectAppLockTimeout: (AppLockTimeout) -> Unit = {},
    onLockAppNow: () -> Unit = {},
    // Repos & Remote Files
    onRepoSearchChanged: (String) -> Unit,
    onSelectRepo: (GitHubRepoItem) -> Unit,
    onBackToRepoList: () -> Unit,
    onSelectBranch: (String) -> Unit,
    onCreateBranch: (newBranchName: String, baseBranchName: String) -> Unit,
    onNavigateDir: (String) -> Unit,
    onOpenRemoteFile: (GitHubContentEntry) -> Unit,
    onCreateRemoteFile: (fileName: String, initialContent: String) -> Unit,
    onCreateRemoteFolder: (folderName: String) -> Unit,
    onRequestUploadBinaryFile: () -> Unit,
    onDeleteRemoteFile: (GitHubContentEntry) -> Unit,
    // Gists
    onOpenGistFile: (gistId: String, fileName: String) -> Unit,
    onCreateGist: (description: String, isPublic: Boolean, fileName: String, content: String) -> Unit,
    onAddFileToGist: (gistId: String, fileName: String, content: String) -> Unit,
    onDeleteGist: (gistId: String) -> Unit,
    onDeleteGistFile: (gistId: String, fileName: String) -> Unit,
    showStepByStepTips: Boolean = true,
    dismissedGuideBanners: Set<String> = emptySet(),
    onDismissGuideBanner: (ContextualBannerId) -> Unit = {},
    onOpenSyncPanel: () -> Unit = {},
    pinnedRepoNames: Set<String> = emptySet(),
    onTogglePinRepo: (String) -> Unit = {},
    onDeleteBranch: (branchName: String, confirmedBranchName: String) -> Unit = { _, _ -> },
    onQuickCommitActiveFile: () -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var showNewBranchDialog by remember { mutableStateOf(false) }
    var newBranchNameInput by remember { mutableStateOf("") }
    var confirmDeleteBranchName by remember { mutableStateOf<String?>(null) }

    var showNewRemoteFileDialog by remember { mutableStateOf(false) }
    var newRemoteFileName by remember { mutableStateOf("") }
    var newRemoteFileContent by remember { mutableStateOf("") }

    var showNewRemoteFolderDialog by remember { mutableStateOf(false) }
    var newRemoteFolderName by remember { mutableStateOf("") }

    var pendingDeleteRemoteFile by remember { mutableStateOf<GitHubContentEntry?>(null) }

    var showCreateGistDialog by remember { mutableStateOf(false) }
    var gistDescInput by remember { mutableStateOf("") }
    var gistPublicInput by remember { mutableStateOf(false) }
    var gistFileNameInput by remember { mutableStateOf("snippet.kt") }
    var gistFileContentInput by remember { mutableStateOf("") }

    var addFileTargetGist by remember { mutableStateOf<GitHubGistItem?>(null) }
    var addGistFileName by remember { mutableStateOf("") }
    var addGistFileContent by remember { mutableStateOf("") }

    var confirmDeleteGist by remember { mutableStateOf<GitHubGistItem?>(null) }
    var confirmDeleteGistFile by remember { mutableStateOf<Pair<GitHubGistItem, String>?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 14.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Cloud, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text(
                            text = "GitHub Live Workspace",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (state.prefs.account.isAuthenticated) {
                                "@${state.prefs.account.username} • Direct Repo & Gist Editing"
                            } else {
                                "Sign in to edit GitHub repos, branches & gists live"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilledTonalButton(
                        onClick = onOpenSyncPanel,
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("github_live_open_sync_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudUpload,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Sync", style = MaterialTheme.typography.labelSmall)
                    }
                    if (state.prefs.account.isAuthenticated) {
                        IconButton(
                            onClick = onRefreshCurrent,
                            enabled = isOnline && !state.isBusy,
                            modifier = Modifier.testTag("github_live_refresh_button")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                    GuideHelpIconButton(
                        onClick = onOpenGuide,
                        testTag = "github_live_guide_button"
                    )
                }
            }

            ContextualNextStepBanner(
                bannerId = ContextualBannerId.GITHUB_LIVE_WORKSPACE,
                guideLanguage = guideLanguage,
                showTipsEnabled = showStepByStepTips,
                dismissedBannerKeys = dismissedGuideBanners,
                onDismissBanner = onDismissGuideBanner,
                onOpenFullGuide = onOpenGuide
            )

            if (state.isBusy) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary
                )
            }

            state.statusError?.let { err ->
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            // 3 Tabs: Repositories | Gists | Account
            val selectedTabIdx = GitHubWorkspaceTab.entries.indexOf(state.activeTab).coerceAtLeast(0)
            SecondaryTabRow(
                selectedTabIndex = selectedTabIdx,
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                GitHubWorkspaceTab.entries.forEach { tab ->
                    Tab(
                        selected = state.activeTab == tab,
                        onClick = { onSelectTab(tab) },
                        text = { Text(tab.label, maxLines = 1) },
                        modifier = Modifier.testTag("github_live_tab_${tab.name}")
                    )
                }
            }

            // Scrollable Tab Content
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 320.dp, max = 560.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (state.activeTab) {
                    GitHubWorkspaceTab.REPOS -> {
                        if (!state.prefs.account.isAuthenticated) {
                            GitHubSignInPanel(
                                prefs = state.prefs,
                                isOnline = isOnline,
                                isBusy = state.isBusy,
                                deviceSession = state.deviceFlowSession,
                                guideLanguage = guideLanguage,
                                onStartDeviceFlow = onStartDeviceFlow,
                                onCancelDeviceFlow = onCancelDeviceFlow,
                                onSignInWithPat = onSignInWithPat,
                                onCopiedAndOpenedNotice = onShowMessage
                            )
                        } else if (state.selectedRepo == null) {
                            RepositoriesListSection(
                                query = state.repoSearchQuery,
                                repositories = state.repositories,
                                pinnedRepoNames = pinnedRepoNames,
                                guideLanguage = guideLanguage,
                                onTogglePinRepo = onTogglePinRepo,
                                onQueryChange = onRepoSearchChanged,
                                onSelectRepo = onSelectRepo
                            )
                        } else {
                            RemoteRepoBrowserSection(
                                repo = state.selectedRepo,
                                branches = state.branches,
                                selectedBranch = state.selectedBranch,
                                currentDirPath = state.currentDirPath,
                                entries = state.directoryEntries,
                                isOnline = isOnline,
                                guideLanguage = guideLanguage,
                                onBackToRepos = onBackToRepoList,
                                onSelectBranch = onSelectBranch,
                                onRequestNewBranch = {
                                    newBranchNameInput = ""
                                    showNewBranchDialog = true
                                },
                                onRequestDeleteBranch = { branchName ->
                                    confirmDeleteBranchName = branchName
                                },
                                onQuickCommit = onQuickCommitActiveFile,
                                onNavigateDir = onNavigateDir,
                                onOpenFile = onOpenRemoteFile,
                                onRequestNewFile = {
                                    newRemoteFileName = ""
                                    newRemoteFileContent = ""
                                    showNewRemoteFileDialog = true
                                },
                                onRequestNewFolder = {
                                    newRemoteFolderName = ""
                                    showNewRemoteFolderDialog = true
                                },
                                onRequestUploadBinary = onRequestUploadBinaryFile,
                                onRequestDeleteFile = { entry -> pendingDeleteRemoteFile = entry }
                            )
                        }
                    }

                    GitHubWorkspaceTab.GISTS -> {
                        if (!state.prefs.account.isAuthenticated) {
                            GitHubSignInPanel(
                                prefs = state.prefs,
                                isOnline = isOnline,
                                isBusy = state.isBusy,
                                deviceSession = state.deviceFlowSession,
                                guideLanguage = guideLanguage,
                                onStartDeviceFlow = onStartDeviceFlow,
                                onCancelDeviceFlow = onCancelDeviceFlow,
                                onSignInWithPat = onSignInWithPat,
                                onCopiedAndOpenedNotice = onShowMessage
                            )
                        } else {
                            GistsManagerSection(
                                gists = state.gists,
                                destructiveMode = state.destructivePickerMode,
                                isOnline = isOnline,
                                onRequestCreateGist = {
                                    gistDescInput = ""
                                    gistPublicInput = false
                                    gistFileNameInput = "snippet.kt"
                                    gistFileContentInput = ""
                                    showCreateGistDialog = true
                                },
                                onOpenGistFile = onOpenGistFile,
                                onRequestAddFile = { gist ->
                                    addFileTargetGist = gist
                                    addGistFileName = ""
                                    addGistFileContent = ""
                                },
                                onRequestDeleteGist = { gist -> confirmDeleteGist = gist },
                                onRequestDeleteGistFile = { gist, fileName ->
                                    confirmDeleteGistFile = gist to fileName
                                }
                            )
                        }
                    }

                    GitHubWorkspaceTab.ACCOUNT -> {
                        GitHubAccountPanel(
                            prefs = state.prefs,
                            isOnline = isOnline,
                            isBusy = state.isBusy,
                            deviceSession = state.deviceFlowSession,
                            guideLanguage = guideLanguage,
                            appLockConfig = appLockConfig,
                            onStartDeviceFlow = onStartDeviceFlow,
                            onCancelDeviceFlow = onCancelDeviceFlow,
                            onSignInWithPat = onSignInWithPat,
                            onReconnect = onReconnect,
                            onSignOut = onSignOut,
                            onClearCache = onClearCache,
                            onToggleAskCommitMessage = onToggleAskCommitMessage,
                            onToggleLivePluginEnabled = onToggleLivePluginEnabled,
                            onCopiedAndOpenedNotice = onShowMessage,
                            onSaveAppPin = onSaveAppPin,
                            onToggleAppLockEnabled = onToggleAppLockEnabled,
                            onToggleAppLockBiometric = onToggleAppLockBiometric,
                            onSelectAppLockTimeout = onSelectAppLockTimeout,
                            onLockAppNow = onLockAppNow,
                            onOpenSecurityGuide = onOpenSecurityGuide
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    // Dialog: New Branch
    if (showNewBranchDialog && state.selectedRepo != null) {
        AlertDialog(
            onDismissRequest = { showNewBranchDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Create New Branch") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Branching from '${state.selectedBranch}' in ${state.selectedRepo.fullName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = newBranchNameInput,
                        onValueChange = { newBranchNameInput = it },
                        label = { Text("New branch name") },
                        placeholder = { Text("feature/my-update") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = newBranchNameInput.isNotBlank(),
                    onClick = {
                        onCreateBranch(newBranchNameInput.trim(), state.selectedBranch)
                        showNewBranchDialog = false
                    }
                ) { Text("Create Branch") }
            },
            dismissButton = {
                TextButton(onClick = { showNewBranchDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Dialog: Create Remote File
    if (showNewRemoteFileDialog) {
        AlertDialog(
            onDismissRequest = { showNewRemoteFileDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Create File on GitHub") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newRemoteFileName,
                        onValueChange = { newRemoteFileName = it },
                        label = { Text("Filename (in /${state.currentDirPath})") },
                        placeholder = { Text("Notes.kt") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newRemoteFileContent,
                        onValueChange = { newRemoteFileContent = it },
                        label = { Text("Initial content (optional)") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = newRemoteFileName.isNotBlank(),
                    onClick = {
                        onCreateRemoteFile(newRemoteFileName.trim(), newRemoteFileContent)
                        showNewRemoteFileDialog = false
                    }
                ) { Text("Commit File") }
            },
            dismissButton = {
                TextButton(onClick = { showNewRemoteFileDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Dialog: Create Remote Folder (.gitkeep)
    if (showNewRemoteFolderDialog) {
        AlertDialog(
            onDismissRequest = { showNewRemoteFolderDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Create Folder on GitHub") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "GitHub stores folders via an initial .gitkeep file inside the new folder.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = newRemoteFolderName,
                        onValueChange = { newRemoteFolderName = it },
                        label = { Text("Folder name") },
                        placeholder = { Text("docs") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = newRemoteFolderName.isNotBlank(),
                    onClick = {
                        onCreateRemoteFolder(newRemoteFolderName.trim())
                        showNewRemoteFolderDialog = false
                    }
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showNewRemoteFolderDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Confirmation Dialog: Delete Remote Repo File
    pendingDeleteRemoteFile?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteRemoteFile = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Delete Remote File?") },
            text = {
                Text(
                    "Permanently delete '${target.path}' on branch '${state.selectedBranch}'? This creates a delete commit on GitHub."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteRemoteFile(target)
                        pendingDeleteRemoteFile = null
                    }
                ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteRemoteFile = null }) { Text("Cancel") }
            }
        )
    }

    // Dialog: Create New Gist
    if (showCreateGistDialog) {
        AlertDialog(
            onDismissRequest = { showCreateGistDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Create New Gist") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = gistDescInput,
                        onValueChange = { gistDescInput = it },
                        label = { Text("Description") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = gistFileNameInput,
                        onValueChange = { gistFileNameInput = it },
                        label = { Text("Filename") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = gistFileContentInput,
                        onValueChange = { gistFileContentInput = it },
                        label = { Text("Content") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (gistPublicInput) "Public Gist" else "Secret Gist", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = gistPublicInput, onCheckedChange = { gistPublicInput = it })
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = gistFileNameInput.isNotBlank(),
                    onClick = {
                        onCreateGist(gistDescInput, gistPublicInput, gistFileNameInput, gistFileContentInput)
                        showCreateGistDialog = false
                    }
                ) { Text("Create Gist") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateGistDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Dialog: Add File to Existing Gist
    addFileTargetGist?.let { gist ->
        AlertDialog(
            onDismissRequest = { addFileTargetGist = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Add File to Gist") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = addGistFileName,
                        onValueChange = { addGistFileName = it },
                        label = { Text("New filename") },
                        placeholder = { Text("helper.kt") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = addGistFileContent,
                        onValueChange = { addGistFileContent = it },
                        label = { Text("Content") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = addGistFileName.isNotBlank(),
                    onClick = {
                        onAddFileToGist(gist.id, addGistFileName.trim(), addGistFileContent)
                        addFileTargetGist = null
                    }
                ) { Text("Add File") }
            },
            dismissButton = {
                TextButton(onClick = { addFileTargetGist = null }) { Text("Cancel") }
            }
        )
    }

    // Mandatory Confirmation Dialog: Permanently Delete Gist
    confirmDeleteGist?.let { gist ->
        AlertDialog(
            onDismissRequest = { confirmDeleteGist = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Permanently Delete Gist?") },
            text = {
                Text(
                    "Delete gist '${gist.description.ifBlank { gist.id }}' (${gist.files.size} file(s)) permanently from GitHub? This cannot be undone."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteGist(gist.id)
                        confirmDeleteGist = null
                    }
                ) { Text("Delete Gist", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteGist = null }) { Text("Cancel") }
            }
        )
    }

    // Mandatory Confirmation Dialog: Permanently Delete Single Gist File
    confirmDeleteGistFile?.let { (gist, fileName) ->
        AlertDialog(
            onDismissRequest = { confirmDeleteGistFile = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Delete Gist File?") },
            text = {
                Text(
                    "Permanently delete file '$fileName' from gist '${gist.description.ifBlank { gist.id.take(8) }}'?"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteGistFile(gist.id, fileName)
                        confirmDeleteGistFile = null
                    }
                ) { Text("Delete File", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteGistFile = null }) { Text("Cancel") }
            }
        )
    }

    // Mandatory Confirmation Dialog: Permanently Delete Non-Default Git Branch
    confirmDeleteBranchName?.let { branchName ->
        val defaultBranch = state.selectedRepo?.defaultBranch.orEmpty()
        val isDefault = branchName == defaultBranch
        AlertDialog(
            onDismissRequest = { confirmDeleteBranchName = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(IdeUiStrings.text(IdeStrKey.PRO_GHMGR_DELETE_BRANCH, guideLanguage)) },
            text = {
                Text(
                    if (isDefault) {
                        IdeUiStrings.text(IdeStrKey.PRO_GHMGR_DEFAULT_BRANCH_PROTECTED, guideLanguage)
                    } else {
                        "${IdeUiStrings.text(IdeStrKey.PRO_GHMGR_DELETE_BRANCH_CONFIRM, guideLanguage)}\n\n$branchName"
                    }
                )
            },
            confirmButton = {
                if (!isDefault) {
                    TextButton(
                        onClick = {
                            onDeleteBranch(branchName, branchName)
                            confirmDeleteBranchName = null
                        },
                        modifier = Modifier.testTag("github_confirm_delete_branch_btn")
                    ) { Text(IdeUiStrings.text(IdeStrKey.PRO_GHMGR_DELETE_BRANCH, guideLanguage), color = MaterialTheme.colorScheme.error) }
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteBranchName = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun RepositoriesListSection(
    query: String,
    repositories: List<GitHubRepoItem>,
    pinnedRepoNames: Set<String> = emptySet(),
    guideLanguage: GuideLanguage = GuideLanguage.BILINGUAL,
    onTogglePinRepo: (String) -> Unit = {},
    onQueryChange: (String) -> Unit,
    onSelectRepo: (GitHubRepoItem) -> Unit
) {
    val pinnedRepos = remember(repositories, pinnedRepoNames, query) {
        val clean = query.trim().lowercase()
        repositories.filter { repo ->
            repo.fullName in pinnedRepoNames &&
                (clean.isEmpty() || repo.fullName.lowercase().contains(clean))
        }
    }
    val grouped = remember(repositories, query) {
        GitHubLiveContentsClient.groupRepositoriesByOwner(repositories, query)
    }

    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text("Search owner or repository…") },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("github_repo_search_input")
    )

    if (pinnedRepos.isNotEmpty()) {
        Text(
            text = "${IdeUiStrings.text(IdeStrKey.PRO_GHMGR_PINNED_REPOS, guideLanguage)} (${pinnedRepos.size})",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.padding(top = 4.dp)
        )
        pinnedRepos.forEach { repo ->
            RepoListRowCard(
                repo = repo,
                isPinned = true,
                onTogglePin = { onTogglePinRepo(repo.fullName) },
                onClick = { onSelectRepo(repo) }
            )
        }
    }

    if (grouped.isEmpty()) {
        Text(
            text = if (repositories.isEmpty()) "No repositories loaded yet. Tap Refresh above." else "No repositories match '$query'.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 12.dp)
        )
    } else {
        grouped.forEach { (owner, repos) ->
            Text(
                text = "$owner (${repos.size})",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 4.dp)
            )
            repos.forEach { repo ->
                RepoListRowCard(
                    repo = repo,
                    isPinned = repo.fullName in pinnedRepoNames,
                    onTogglePin = { onTogglePinRepo(repo.fullName) },
                    onClick = { onSelectRepo(repo) }
                )
            }
        }
    }
}

@Composable
private fun RepoListRowCard(
    repo: GitHubRepoItem,
    isPinned: Boolean,
    onTogglePin: () -> Unit,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            1.dp,
            if (isPinned) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("github_repo_${repo.name}")
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (repo.isPrivate) Icons.Default.Lock else Icons.Default.Public,
                contentDescription = null,
                tint = if (repo.isPrivate) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(17.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = repo.name,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (repo.description.isNotBlank()) {
                    Text(
                        text = repo.description,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(6.dp)
            ) {
                Text(
                    text = repo.defaultBranch,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
            IconButton(
                onClick = onTogglePin,
                modifier = Modifier.testTag("github_repo_pin_${repo.name}")
            ) {
                Icon(
                    imageVector = Icons.Default.PushPin,
                    contentDescription = if (isPinned) "Unpin repository" else "Pin repository",
                    tint = if (isPinned) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.size(17.dp)
                )
            }
        }
    }
}

@Composable
private fun RemoteRepoBrowserSection(
    repo: GitHubRepoItem,
    branches: List<com.example.patchforge.github.live.GitHubBranchItem>,
    selectedBranch: String,
    currentDirPath: String,
    entries: List<GitHubContentEntry>,
    isOnline: Boolean,
    guideLanguage: GuideLanguage = GuideLanguage.BILINGUAL,
    onBackToRepos: () -> Unit,
    onSelectBranch: (String) -> Unit,
    onRequestNewBranch: () -> Unit,
    onRequestDeleteBranch: (String) -> Unit = {},
    onQuickCommit: () -> Unit = {},
    onNavigateDir: (String) -> Unit,
    onOpenFile: (GitHubContentEntry) -> Unit,
    onRequestNewFile: () -> Unit,
    onRequestNewFolder: () -> Unit,
    onRequestUploadBinary: () -> Unit,
    onRequestDeleteFile: (GitHubContentEntry) -> Unit
) {
    // Repo Bar + Back
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        IconButton(
            onClick = onBackToRepos,
            modifier = Modifier
                .size(36.dp)
                .testTag("github_back_to_repos_button")
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to repositories")
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = repo.fullName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "/$currentDirPath",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        TextButton(
            enabled = isOnline,
            onClick = onRequestNewBranch,
            modifier = Modifier.testTag("github_new_branch_button")
        ) {
            Icon(Icons.Default.AccountTree, contentDescription = null, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text("New branch", style = MaterialTheme.typography.labelSmall)
        }
    }

    // Branch Selector Strip (default_branch listed first) + Quick Commit & Delete non-default branch
    if (branches.isNotEmpty()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            branches.forEach { branch ->
                FilterChip(
                    selected = branch.name == selectedBranch,
                    onClick = { onSelectBranch(branch.name) },
                    label = {
                        Text(
                            text = if (branch.name == repo.defaultBranch) "${branch.name} (default)" else branch.name,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                )
            }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilledTonalButton(
            enabled = isOnline,
            onClick = onQuickCommit,
            modifier = Modifier
                .weight(1f)
                .testTag("github_quick_commit_active_btn")
        ) {
            Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
            Text(IdeUiStrings.text(IdeStrKey.PRO_GHMGR_QUICK_COMMIT, guideLanguage), style = MaterialTheme.typography.labelSmall)
        }
        if (selectedBranch.isNotBlank() && selectedBranch != repo.defaultBranch) {
            TextButton(
                enabled = isOnline,
                onClick = { onRequestDeleteBranch(selectedBranch) },
                modifier = Modifier.testTag("github_delete_branch_btn")
            ) {
                Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(3.dp))
                Text(
                    IdeUiStrings.text(IdeStrKey.PRO_GHMGR_DELETE_BRANCH, guideLanguage),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }

    // Remote File Actions Bar (+ File, + Folder, Upload Binary)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        FilledTonalButton(
            enabled = isOnline,
            onClick = onRequestNewFile,
            modifier = Modifier
                .weight(1f)
                .testTag("github_remote_new_file_button")
        ) {
            Icon(Icons.AutoMirrored.Filled.NoteAdd, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
            Text("File", style = MaterialTheme.typography.labelSmall)
        }
        FilledTonalButton(
            enabled = isOnline,
            onClick = onRequestNewFolder,
            modifier = Modifier
                .weight(1f)
                .testTag("github_remote_new_folder_button")
        ) {
            Icon(Icons.Default.CreateNewFolder, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
            Text("Folder", style = MaterialTheme.typography.labelSmall)
        }
        FilledTonalButton(
            enabled = isOnline,
            onClick = onRequestUploadBinary,
            modifier = Modifier
                .weight(1f)
                .testTag("github_remote_upload_binary_button")
        ) {
            Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
            Text("Upload", style = MaterialTheme.typography.labelSmall)
        }
    }

    // Parent directory shortcut (`..`)
    if (currentDirPath.isNotEmpty()) {
        val parentPath = currentDirPath.substringBeforeLast('/', "")
        Surface(
            onClick = { onNavigateDir(parentPath) },
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp))
                Text(".. (Parent folder)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
        }
    }

    // Directory entries
    entries.forEach { entry ->
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        if (entry.isDirectory) onNavigateDir(entry.path) else onOpenFile(entry)
                    }
                    .padding(start = 10.dp, end = 4.dp, top = 7.dp, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (entry.isDirectory) {
                    Icon(Icons.Default.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp))
                } else {
                    CompactFileTypeIcon(
                        fileName = entry.name,
                        language = CodeLanguage.fromFileName(entry.name),
                        boxSize = 17.dp
                    )
                }
                Text(
                    text = entry.name,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (!entry.isDirectory) {
                    IconButton(
                        enabled = isOnline,
                        onClick = { onRequestDeleteFile(entry) },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete ${entry.name}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GistsManagerSection(
    gists: List<GitHubGistItem>,
    destructiveMode: GitHubDestructiveMode,
    isOnline: Boolean,
    onRequestCreateGist: () -> Unit,
    onOpenGistFile: (gistId: String, fileName: String) -> Unit,
    onRequestAddFile: (GitHubGistItem) -> Unit,
    onRequestDeleteGist: (GitHubGistItem) -> Unit,
    onRequestDeleteGistFile: (GitHubGistItem, String) -> Unit
) {
    val expandedGists = remember { mutableStateMapOf<String, Boolean>() }

    if (destructiveMode != GitHubDestructiveMode.NONE) {
        Surface(
            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.65f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = if (destructiveMode == GitHubDestructiveMode.DELETE_GIST) {
                    "Delete Gist mode: open any gist's ⋮ menu and tap 'Delete gist' to confirm permanent removal."
                } else {
                    "Delete Gist File mode: expand a gist and tap a file's delete icon (or ⋮ menu) to confirm removal."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(10.dp)
            )
        }
    }

    Button(
        enabled = isOnline,
        onClick = onRequestCreateGist,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("github_create_gist_button")
    ) {
        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text("Create New Gist")
    }

    if (gists.isEmpty()) {
        Text(
            text = "No gists loaded yet. Create a new gist or tap Refresh above.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 10.dp)
        )
    } else {
        gists.forEach { gist ->
            val isExpanded = expandedGists[gist.id] == true || destructiveMode == GitHubDestructiveMode.DELETE_GIST_FILE
            var overflowOpen by remember { mutableStateOf(false) }

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { expandedGists[gist.id] = !isExpanded },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = gist.description.ifBlank { gist.files.firstOrNull()?.fileName ?: "Gist ${gist.id.take(8)}" },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${if (gist.isPublic) "Public" else "Secret"} • ${gist.files.size} file(s)",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (gist.isPublic) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { overflowOpen = true },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Default.MoreVert, contentDescription = "Gist options", modifier = Modifier.size(16.dp))
                            }
                            DropdownMenu(
                                expanded = overflowOpen,
                                onDismissRequest = { overflowOpen = false },
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Add File to Gist") },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.NoteAdd, contentDescription = null) },
                                    onClick = {
                                        overflowOpen = false
                                        onRequestAddFile(gist)
                                    }
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                DropdownMenuItem(
                                    text = { Text("Delete gist", color = MaterialTheme.colorScheme.error) },
                                    leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                    onClick = {
                                        overflowOpen = false
                                        onRequestDeleteGist(gist)
                                    }
                                )
                            }
                        }
                    }

                    if (isExpanded) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        gist.files.forEach { gf ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenGistFile(gist.id, gf.fileName) }
                                    .padding(vertical = 4.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CompactFileTypeIcon(
                                    fileName = gf.fileName,
                                    language = CodeLanguage.fromFileName(gf.fileName),
                                    boxSize = 16.dp
                                )
                                Text(
                                    text = gf.fileName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    enabled = isOnline,
                                    onClick = { onRequestDeleteGistFile(gist, gf.fileName) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "Delete gist file ${gf.fileName}",
                                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                                        modifier = Modifier.size(14.dp)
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
