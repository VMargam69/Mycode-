package com.example.patchforge.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.patchforge.github.ci.CiWorkflowPreset
import com.example.patchforge.github.live.GitHubAccountProfile
import com.example.patchforge.github.live.GitHubRepoItem
import com.example.patchforge.github.sync.GitHubConflictResolution
import com.example.patchforge.github.sync.GitHubPushPhase
import com.example.patchforge.github.sync.GitHubSyncFileChange
import com.example.patchforge.github.sync.GitHubSyncStatus
import com.example.patchforge.github.sync.GitHubSyncUiState
import com.example.patchforge.guide.GuideLanguage
import com.example.patchforge.ui.i18n.IdeStrKey
import com.example.patchforge.ui.i18n.IdeUiStrings
import com.example.ui.theme.JetBrainsMonoFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val EmeraldSyncAccent = Color(0xFF22C55E)
private val AmberSyncAccent = Color(0xFFF59E0B)

/**
 * Stage 18 AI Studio-Style Full-Screen GitHub Sync Panel:
 * - Material 3 `Scaffold` + sticky `bottomBar` with `navigationBarsPadding().imePadding()`
 * - Section 1: GitHub Account pill with quick Switch/Manage Account dropdown
 * - Section 2: Connected Repository row (`owner/repo • branch`, Disconnect & Open on GitHub)
 * - Section 3: Calm Sync Status card (`IN_SYNC`, `AHEAD_READY_TO_PUSH`, `BEHIND_REMOTE_NEWER`, `DIVERGED_CONFLICT`) + Last synced timestamp
 * - Section 4: Collapsible Commit message + Expandable `N changed files` list (tap row -> Visual Red/Green Diff)
 * - Safe Disconnect confirmation dialog, Connect Existing Repo picker, and Create New Private Repo dialog
 */
@Composable
fun GitHubSyncSheet(
    syncState: GitHubSyncUiState,
    account: GitHubAccountProfile,
    availableRepos: List<GitHubRepoItem>,
    workspaceDefaultName: String,
    isOnline: Boolean,
    guideLanguage: GuideLanguage,
    onDismiss: () -> Unit,
    onOpenGuide: () -> Unit,
    onOpenAccountManager: () -> Unit,
    onRefreshRepos: () -> Unit,
    onConnectExistingRepo: (owner: String, repo: String, branch: String) -> Unit,
    onCreateAndConnectPrivateRepo: (repoName: String) -> Unit,
    onDisconnectRepo: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onCheckSyncStatus: () -> Unit,
    onCommitMessageChanged: (String) -> Unit,
    onToggleFileSelected: (relativePath: String) -> Unit,
    onOpenFileDiff: (GitHubSyncFileChange) -> Unit,
    onDismissFileDiff: () -> Unit,
    onPushChanges: () -> Unit,
    onPullLatest: () -> Unit,
    onDismissPushSuccess: () -> Unit = {},
    onApplyCiPreset: (CiWorkflowPreset) -> Unit = {},
    onOpenAutoSign: () -> Unit = {},
    onSelectConflictResolution: (relativePath: String, resolution: GitHubConflictResolution) -> Unit = { _, _ -> }
) {
    val handleDismissSheet: () -> Unit = {
        if (syncState.pushPhase == GitHubPushPhase.SUCCESSFULLY_PUSHED) {
            onDismissPushSuccess()
        }
        onDismiss()
    }

    BackHandler(onBack = {
        if (syncState.activeDiffPreview != null) {
            onDismissFileDiff()
        } else {
            handleDismissSheet()
        }
    })

    var showAccountMenu by remember { mutableStateOf(false) }
    var showInSyncInfoTooltip by remember { mutableStateOf(false) }
    var showDisconnectDialog by remember { mutableStateOf(false) }
    var showConnectRepoDialog by remember { mutableStateOf(false) }
    var showCreateRepoDialog by remember { mutableStateOf(false) }
    var pendingOverwritePreset by remember { mutableStateOf<CiWorkflowPreset?>(null) }
    var includePlayAutoUpload by remember(syncState.installedCiPresets) {
        mutableStateOf(CiWorkflowPreset.PLAYSTORE_AUTO_UPLOAD in syncState.installedCiPresets)
    }

    var commitSectionExpanded by remember { mutableStateOf(true) }
    var filesSectionExpanded by remember { mutableStateOf(true) }

    val binding = syncState.binding
    val isConnected = binding?.isConnected == true
    val isBusy = syncState.status == GitHubSyncStatus.CHECKING ||
        syncState.status == GitHubSyncStatus.PUSHING ||
        syncState.status == GitHubSyncStatus.PULLING

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .testTag("github_sync_sheet"),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    tonalElevation = 2.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Sync,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = IdeUiStrings.text(IdeStrKey.GH_SYNC_TITLE, guideLanguage),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = IdeUiStrings.text(IdeStrKey.GH_SYNC_SUBTITLE, guideLanguage),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                GuideHelpIconButton(
                                    onClick = onOpenGuide,
                                    testTag = "github_sync_guide_button"
                                )
                                IconButton(
                                    onClick = handleDismissSheet,
                                    modifier = Modifier.testTag("github_sync_close_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = IdeUiStrings.text(IdeStrKey.CLOSE, guideLanguage),
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                        if (isBusy) {
                            val topProgress by animateFloatAsState(
                                targetValue = syncState.progressFraction.coerceIn(0.08f, 1f),
                                animationSpec = spring(),
                                label = "github_sync_top_progress"
                            )
                            LinearProgressIndicator(
                                progress = { topProgress },
                                modifier = Modifier.fillMaxWidth(),
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            },
            bottomBar = {
                if (account.isAuthenticated && isConnected) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        tonalElevation = 4.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .imePadding()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (isBusy && syncState.progressLabel.isNotBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = syncState.progressLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            when {
                                syncState.pushPhase == GitHubPushPhase.SUCCESSFULLY_PUSHED -> {
                                    FilledTonalButton(
                                        onClick = onDismissPushSuccess,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("github_sync_done_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = EmeraldSyncAccent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = IdeUiStrings.text(IdeStrKey.CLOSE, guideLanguage),
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                }
                                syncState.status == GitHubSyncStatus.AHEAD_READY_TO_PUSH -> {
                                    Button(
                                        onClick = onPushChanges,
                                        enabled = isOnline && !isBusy && syncState.selectedChangeCount > 0,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("github_sync_push_button")
                                    ) {
                                        Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "${IdeUiStrings.text(IdeStrKey.GH_SYNC_BTN_PUSH, guideLanguage)} (${syncState.selectedChangeCount})",
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                }
                                syncState.status == GitHubSyncStatus.BEHIND_REMOTE_NEWER ||
                                    syncState.status == GitHubSyncStatus.DIVERGED_CONFLICT -> {
                                    Button(
                                        onClick = onPullLatest,
                                        enabled = isOnline && !isBusy,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("github_sync_pull_button")
                                    ) {
                                        Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = IdeUiStrings.text(IdeStrKey.GH_SYNC_BTN_PULL, guideLanguage),
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                }
                                else -> {
                                    FilledTonalButton(
                                        onClick = onCheckSyncStatus,
                                        enabled = isOnline && !isBusy,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("github_sync_check_button")
                                    ) {
                                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = IdeUiStrings.text(IdeStrKey.GH_SYNC_BTN_CHECK, guideLanguage),
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // ── Section 1: GitHub Account Pill ──
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = IdeUiStrings.text(IdeStrKey.GH_SYNC_ACCOUNT_SECTION, guideLanguage),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (account.isAuthenticated) {
                        Box {
                            Surface(
                                onClick = { showAccountMenu = true },
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = RoundedCornerShape(24.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.testTag("github_sync_account_pill")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = account.username.take(1).uppercase(Locale.US),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                    Text(
                                        text = "@${account.username}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = showAccountMenu,
                                onDismissRequest = { showAccountMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Text(IdeUiStrings.text(IdeStrKey.GH_SYNC_SWITCH_ACCOUNT, guideLanguage))
                                    },
                                    onClick = {
                                        showAccountMenu = false
                                        onOpenAccountManager()
                                    }
                                )
                            }
                        }
                    } else {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = IdeUiStrings.subtitle(IdeStrKey.GH_SYNC_STATUS_DISCONNECTED, guideLanguage),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(
                                    onClick = onOpenAccountManager,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("github_sync_sign_in_button")
                                ) {
                                    Text(IdeUiStrings.text(IdeStrKey.GH_SYNC_SIGN_IN_BTN, guideLanguage))
                                }
                            }
                        }
                    }
                }

                // ── Section 2: Repository Row ──
                if (account.isAuthenticated) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = IdeUiStrings.text(IdeStrKey.GH_SYNC_REPO_SECTION, guideLanguage),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (binding != null && binding.isConnected) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("github_sync_connected_repo_row")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = binding.fullName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.AccountTree,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Text(
                                                    text = binding.branch,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontFamily = JetBrainsMonoFamily,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = { showDisconnectDialog = true },
                                            modifier = Modifier.testTag("github_sync_disconnect_icon")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.LinkOff,
                                                contentDescription = IdeUiStrings.text(IdeStrKey.GH_SYNC_DISCONNECT_CONFIRM, guideLanguage),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        IconButton(
                                            onClick = { onOpenUrl(binding.branchHtmlUrl) },
                                            modifier = Modifier.testTag("github_sync_open_web_icon")
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                                contentDescription = IdeUiStrings.text(IdeStrKey.GH_SYNC_OPEN_GITHUB, guideLanguage),
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        onRefreshRepos()
                                        showConnectRepoDialog = true
                                    },
                                    enabled = isOnline,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("github_sync_connect_existing_button")
                                ) {
                                    Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(IdeUiStrings.text(IdeStrKey.GH_SYNC_CONNECT_EXISTING, guideLanguage))
                                }
                                OutlinedButton(
                                    onClick = { showCreateRepoDialog = true },
                                    enabled = isOnline,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("github_sync_create_private_button")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(IdeUiStrings.text(IdeStrKey.GH_SYNC_CREATE_PRIVATE, guideLanguage))
                                }
                            }
                        }
                    }
                }

                // ── Section 3: Live Loading / Animated Push Stages / Sync Status Card ──
                if (account.isAuthenticated && binding != null && binding.isConnected) {
                    val isChecking = syncState.status == GitHubSyncStatus.CHECKING
                    val isPushingOrComplete = syncState.status == GitHubSyncStatus.PUSHING ||
                        syncState.pushPhase == GitHubPushPhase.SUCCESSFULLY_PUSHED

                    if (isChecking) {
                        LoadingFileDifferencesCard(
                            progressLabel = syncState.progressLabel,
                            progressFraction = syncState.progressFraction,
                            guideLanguage = guideLanguage
                        )
                    } else if (isPushingOrComplete) {
                        PushStagesProgressCard(
                            syncState = syncState,
                            guideLanguage = guideLanguage,
                            onOpenCommitUrl = onOpenUrl
                        )
                    } else {
                        val lastSyncedLabel = remember(binding.lastSyncedTimestampMs, guideLanguage) {
                            if (binding.lastSyncedTimestampMs > 0L) {
                                val fmt = SimpleDateFormat("MMM d, yyyy 'at' h:mm a", Locale.US)
                                    .format(Date(binding.lastSyncedTimestampMs))
                                "Last synced $fmt"
                            } else {
                                IdeUiStrings.text(IdeStrKey.GH_SYNC_LAST_SYNCED_NEVER, guideLanguage)
                            }
                        }

                        SyncStatusBannerCard(
                            status = syncState.status,
                            guideLanguage = guideLanguage,
                            showInSyncTooltip = showInSyncInfoTooltip,
                            onToggleInSyncTooltip = { showInSyncInfoTooltip = !showInSyncInfoTooltip }
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = lastSyncedLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (syncState.lastPushCommitSha.isNotBlank() && syncState.lastPushCommitUrl.isNotBlank()) {
                                TextButton(
                                    onClick = { onOpenUrl(syncState.lastPushCommitUrl) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "Commit ${syncState.lastPushCommitSha.take(7)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMonoFamily
                                    )
                                }
                            }
                        }

                        if (!syncState.errorMessage.isNullOrBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = syncState.errorMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        if (syncState.skippedOversizedFiles.isNotEmpty()) {
                            Surface(
                                color = AmberSyncAccent.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, AmberSyncAccent.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Skipped ${syncState.skippedOversizedFiles.size} file(s) larger than 10 MB: ${syncState.skippedOversizedFiles.take(3).joinToString(", ")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        // ── Stage 22: Compact CI & Play Store Auto-Build Card ──
                        CiPresetsAndAutoSignCard(
                            installedPresets = syncState.installedCiPresets,
                            hasKeystoreReady = syncState.autoSignState.hasKeystoreReady,
                            includePlayAutoUpload = includePlayAutoUpload,
                            guideLanguage = guideLanguage,
                            onTogglePlayAutoUpload = { includePlayAutoUpload = it },
                            onPresetRequested = { preset ->
                                if (preset in syncState.installedCiPresets) {
                                    pendingOverwritePreset = preset
                                } else {
                                    onApplyCiPreset(preset)
                                }
                            },
                            onOpenAutoSign = onOpenAutoSign
                        )

                        // ── Section 4: Collapsible Commit Message & Expandable Changed Files ──
                        if (syncState.hasLocalChanges) {
                            // Collapsible Commit Message
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { commitSectionExpanded = !commitSectionExpanded }
                                            .padding(horizontal = 12.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = IdeUiStrings.text(IdeStrKey.GH_SYNC_COMMIT_MESSAGE, guideLanguage),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Icon(
                                            imageVector = if (commitSectionExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (commitSectionExpanded) {
                                        OutlinedTextField(
                                            value = syncState.commitMessage,
                                            onValueChange = onCommitMessageChanged,
                                            placeholder = {
                                                Text(
                                                    text = IdeUiStrings.text(IdeStrKey.GH_SYNC_COMMIT_PLACEHOLDER, guideLanguage),
                                                    style = MaterialTheme.typography.bodySmall
                                                )
                                            },
                                            minLines = 2,
                                            maxLines = 4,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
                                                .testTag("github_sync_commit_message_input")
                                        )
                                    }
                                }
                            }

                            // Expandable N changed files
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { filesSectionExpanded = !filesSectionExpanded }
                                            .padding(horizontal = 12.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${syncState.changes.size} ${IdeUiStrings.text(IdeStrKey.GH_SYNC_CHANGED_FILES, guideLanguage)}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Icon(
                                            imageVector = if (filesSectionExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (filesSectionExpanded) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                        syncState.changes.forEachIndexed { idx, change ->
                                            ChangedFileSyncRow(
                                                change = change,
                                                guideLanguage = guideLanguage,
                                                onToggleSelected = { onToggleFileSelected(change.relativePath) },
                                                onInspectDiff = { onOpenFileDiff(change) }
                                            )
                                            if (idx < syncState.changes.lastIndex) {
                                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(24.dp))
            }
        }

        // Visual Red/Green Diff Overlay
        syncState.activeDiffPreview?.let { diffPreview ->
            val relPath = diffPreview.fileChange.relativePath
            GitHubSyncDiffDialog(
                preview = diffPreview,
                guideLanguage = guideLanguage,
                onDismiss = onDismissFileDiff,
                conflictResolution = syncState.resolutionFor(relPath),
                onSelectResolution = { res -> onSelectConflictResolution(relPath, res) }
            )
        }
    }

    // ── Safe Disconnect Confirmation Dialog ──
    if (showDisconnectDialog && binding != null) {
        AlertDialog(
            onDismissRequest = { showDisconnectDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.LinkOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = {
                Text(
                    text = IdeUiStrings.text(IdeStrKey.GH_SYNC_DISCONNECT_TITLE, guideLanguage),
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                Text(
                    text = "Are you sure you want to disconnect ${binding.fullName} from this workspace? This will not delete the repository on GitHub. You can reconnect or switch accounts anytime.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDisconnectDialog = false
                        onDisconnectRepo()
                    },
                    modifier = Modifier.testTag("github_sync_disconnect_confirm_button")
                ) {
                    Text(IdeUiStrings.text(IdeStrKey.GH_SYNC_DISCONNECT_CONFIRM, guideLanguage))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDisconnectDialog = false }) {
                    Text(IdeUiStrings.text(IdeStrKey.CANCEL, guideLanguage))
                }
            }
        )
    }

    // ── Connect Existing Repository Picker Dialog ──
    if (showConnectRepoDialog) {
        ConnectExistingRepoDialog(
            repositories = availableRepos,
            guideLanguage = guideLanguage,
            onDismiss = { showConnectRepoDialog = false },
            onRefreshRepos = onRefreshRepos,
            onSelectRepo = { owner, repo, branch ->
                showConnectRepoDialog = false
                onConnectExistingRepo(owner, repo, branch)
            }
        )
    }

    // ── Create New Private Repository Dialog ──
    if (showCreateRepoDialog) {
        var newRepoName by remember {
            mutableStateOf(
                workspaceDefaultName
                    .lowercase(Locale.US)
                    .replace(Regex("[^a-z0-9._-]+"), "-")
                    .trim('-')
                    .ifBlank { "codeforge-android-app" }
            )
        }
        AlertDialog(
            onDismissRequest = { showCreateRepoDialog = false },
            title = { Text(IdeUiStrings.text(IdeStrKey.GH_SYNC_CREATE_PRIVATE, guideLanguage)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newRepoName,
                        onValueChange = { newRepoName = it },
                        label = { Text("Repository name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("github_sync_new_repo_input")
                    )
                    Text(
                        text = "Creates a private repository with an initial main branch and connects this workspace.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clean = newRepoName.trim()
                        if (clean.isNotBlank()) {
                            showCreateRepoDialog = false
                            onCreateAndConnectPrivateRepo(clean)
                        }
                    },
                    enabled = newRepoName.isNotBlank(),
                    modifier = Modifier.testTag("github_sync_create_private_confirm")
                ) {
                    Text(IdeUiStrings.text(IdeStrKey.GH_SYNC_CREATE_CONFIRM, guideLanguage))
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateRepoDialog = false }) {
                    Text(IdeUiStrings.text(IdeStrKey.CANCEL, guideLanguage))
                }
            }
        )
    }

    // ── Stage 22: Overwrite Existing Workflow Confirmation Dialog ──
    pendingOverwritePreset?.let { targetPreset ->
        AlertDialog(
            onDismissRequest = { pendingOverwritePreset = null },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Warning,
                    contentDescription = null,
                    tint = AmberSyncAccent
                )
            },
            title = {
                Text(
                    text = IdeUiStrings.text(IdeStrKey.CI_OVERWRITE_TITLE, guideLanguage),
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = targetPreset.filePath,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFamily,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = IdeUiStrings.text(IdeStrKey.CI_OVERWRITE_BODY, guideLanguage),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingOverwritePreset = null
                        onApplyCiPreset(targetPreset)
                    },
                    modifier = Modifier.testTag("github_sync_ci_overwrite_confirm")
                ) {
                    Text(IdeUiStrings.text(IdeStrKey.CI_OVERWRITE_CONFIRM, guideLanguage))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingOverwritePreset = null }) {
                    Text(IdeUiStrings.text(IdeStrKey.CANCEL, guideLanguage))
                }
            }
        )
    }
}

@Composable
private fun CiPresetsAndAutoSignCard(
    installedPresets: Set<CiWorkflowPreset>,
    hasKeystoreReady: Boolean,
    includePlayAutoUpload: Boolean,
    guideLanguage: GuideLanguage,
    onTogglePlayAutoUpload: (Boolean) -> Unit,
    onPresetRequested: (CiWorkflowPreset) -> Unit,
    onOpenAutoSign: () -> Unit
) {
    val autoApkInstalled = CiWorkflowPreset.AUTO_APK_RELEASE in installedPresets
    val targetPlayPreset = if (includePlayAutoUpload) {
        CiWorkflowPreset.PLAYSTORE_AUTO_UPLOAD
    } else {
        CiWorkflowPreset.PLAYSTORE_SIGNED_AAB
    }
    val playPresetInstalled = targetPlayPreset in installedPresets

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("github_sync_ci_presets_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Build,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = IdeUiStrings.text(IdeStrKey.CI_PRESETS_CARD_TITLE, guideLanguage),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = IdeUiStrings.text(IdeStrKey.CI_PRESETS_CARD_SUB, guideLanguage),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 1-Tap Auto APK + GitHub Release preset button
            FilledTonalButton(
                onClick = { onPresetRequested(CiWorkflowPreset.AUTO_APK_RELEASE) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("github_sync_ci_auto_apk_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Android,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = IdeUiStrings.text(IdeStrKey.CI_BTN_AUTO_APK, guideLanguage),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (autoApkInstalled) {
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = IdeUiStrings.text(IdeStrKey.CI_PRESET_CONFIGURED, guideLanguage),
                        tint = EmeraldSyncAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = IdeUiStrings.text(IdeStrKey.CI_PRESET_CONFIGURED, guideLanguage),
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldSyncAccent
                    )
                }
            }

            // Toggle for Play Console Internal Track Auto-Upload
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onTogglePlayAutoUpload(!includePlayAutoUpload) }
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = IdeUiStrings.text(IdeStrKey.CI_BTN_AUTO_UPLOAD_TOGGLE, guideLanguage),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                )
                Switch(
                    checked = includePlayAutoUpload,
                    onCheckedChange = onTogglePlayAutoUpload,
                    modifier = Modifier.testTag("github_sync_ci_auto_upload_switch")
                )
            }

            // 1-Tap Play Store AAB / Auto-Upload preset button
            FilledTonalButton(
                onClick = { onPresetRequested(targetPlayPreset) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("github_sync_ci_playstore_aab_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.CloudUpload,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = IdeUiStrings.text(IdeStrKey.CI_BTN_PLAYSTORE_AAB, guideLanguage),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (playPresetInstalled) {
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = IdeUiStrings.text(IdeStrKey.CI_PRESET_CONFIGURED, guideLanguage),
                        tint = EmeraldSyncAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = IdeUiStrings.text(IdeStrKey.CI_PRESET_CONFIGURED, guideLanguage),
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldSyncAccent
                    )
                }
            }

            // 1-Click Play Store Auto-Sign Setup Button
            OutlinedButton(
                onClick = onOpenAutoSign,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("github_sync_ci_autosign_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Key,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = IdeUiStrings.text(IdeStrKey.CI_BTN_AUTO_SIGN, guideLanguage),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (hasKeystoreReady) {
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = IdeUiStrings.text(IdeStrKey.AUTOSIGN_KEYSTORE_READY, guideLanguage),
                        tint = EmeraldSyncAccent,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SyncStatusBannerCard(
    status: GitHubSyncStatus,
    guideLanguage: GuideLanguage,
    showInSyncTooltip: Boolean,
    onToggleInSyncTooltip: () -> Unit
) {
    when (status) {
        GitHubSyncStatus.IN_SYNC -> {
            Surface(
                color = EmeraldSyncAccent.copy(alpha = 0.12f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, EmeraldSyncAccent.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("github_sync_status_in_sync")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = EmeraldSyncAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = IdeUiStrings.text(IdeStrKey.GH_SYNC_STATUS_IN_SYNC, guideLanguage),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(
                            onClick = onToggleInSyncTooltip,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = "Sync info",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    if (showInSyncTooltip) {
                        Text(
                            text = IdeUiStrings.subtitle(IdeStrKey.GH_SYNC_STATUS_IN_SYNC_HINT, guideLanguage),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        GitHubSyncStatus.AHEAD_READY_TO_PUSH -> {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("github_sync_status_ahead")
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloudUpload,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = IdeUiStrings.subtitle(IdeStrKey.GH_SYNC_STATUS_AHEAD, guideLanguage),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
        GitHubSyncStatus.BEHIND_REMOTE_NEWER,
        GitHubSyncStatus.DIVERGED_CONFLICT -> {
            val key = if (status == GitHubSyncStatus.DIVERGED_CONFLICT) {
                IdeStrKey.GH_SYNC_STATUS_DIVERGED
            } else {
                IdeStrKey.GH_SYNC_STATUS_BEHIND
            }
            Surface(
                color = AmberSyncAccent.copy(alpha = 0.14f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, AmberSyncAccent.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("github_sync_status_behind_or_diverged")
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Warning,
                        contentDescription = null,
                        tint = AmberSyncAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = IdeUiStrings.subtitle(key, guideLanguage),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
        else -> Unit
    }
}

@Composable
private fun LoadingFileDifferencesCard(
    progressLabel: String,
    progressFraction: Float,
    guideLanguage: GuideLanguage
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progressFraction.coerceIn(0.08f, 1f),
        animationSpec = spring(),
        label = "loading_differences_progress"
    )
    ElevatedCard(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("github_sync_loading_differences_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CircularProgressIndicator(
                strokeWidth = 3.dp,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(34.dp)
            )
            Text(
                text = IdeUiStrings.text(IdeStrKey.GH_SYNC_LOADING_DIFFERENCES, guideLanguage),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = progressLabel.ifBlank {
                    IdeUiStrings.subtitle(IdeStrKey.GH_SYNC_LOADING_DIFFERENCES, guideLanguage)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun PushStagesProgressCard(
    syncState: GitHubSyncUiState,
    guideLanguage: GuideLanguage,
    onOpenCommitUrl: (String) -> Unit
) {
    val isSuccess = syncState.pushPhase == GitHubPushPhase.SUCCESSFULLY_PUSHED
    val animatedProgress by animateFloatAsState(
        targetValue = if (isSuccess) 1f else syncState.progressFraction.coerceIn(0.08f, 1f),
        animationSpec = spring(),
        label = "push_stages_progress"
    )
    val stages = remember(guideLanguage) {
        listOf(
            GitHubPushPhase.FETCHING_REMOTE_FILES to IdeUiStrings.text(IdeStrKey.GH_SYNC_STAGE_FETCHING_REMOTE, guideLanguage),
            GitHubPushPhase.PREPARING_FILES_FOR_COMMIT to IdeUiStrings.text(IdeStrKey.GH_SYNC_STAGE_PREPARING_COMMIT, guideLanguage),
            GitHubPushPhase.UPLOADING_CHANGES to IdeUiStrings.text(IdeStrKey.GH_SYNC_STAGE_UPLOADING, guideLanguage),
            GitHubPushPhase.SUCCESSFULLY_PUSHED to IdeUiStrings.text(IdeStrKey.GH_SYNC_STAGE_PUSHED_MERGED, guideLanguage)
        )
    }
    val currentOrder = when (syncState.pushPhase) {
        GitHubPushPhase.IDLE -> 0
        GitHubPushPhase.FETCHING_REMOTE_FILES -> 1
        GitHubPushPhase.PREPARING_FILES_FOR_COMMIT -> 2
        GitHubPushPhase.UPLOADING_CHANGES -> 3
        GitHubPushPhase.SUCCESSFULLY_PUSHED -> 4
    }

    Surface(
        color = if (isSuccess) {
            EmeraldSyncAccent.copy(alpha = 0.08f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (isSuccess) {
                EmeraldSyncAccent.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("github_sync_push_stages_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            AnimatedContent(
                targetState = isSuccess,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "push_stage_header_transition"
            ) { completed ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        color = if (completed) {
                            EmeraldSyncAccent.copy(alpha = 0.16f)
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        },
                        shape = CircleShape,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (completed) Icons.Rounded.CheckCircle else Icons.Rounded.CloudUpload,
                                contentDescription = null,
                                tint = if (completed) EmeraldSyncAccent else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (completed) {
                                IdeUiStrings.text(IdeStrKey.GH_SYNC_STAGE_PUSHED_MERGED, guideLanguage)
                            } else {
                                IdeUiStrings.text(IdeStrKey.GH_SYNC_PUSHING_HEADER, guideLanguage)
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (completed && syncState.lastPushCommitSha.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, EmeraldSyncAccent.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable(enabled = syncState.lastPushCommitUrl.isNotBlank()) {
                                    if (syncState.lastPushCommitUrl.isNotBlank()) {
                                        onOpenCommitUrl(syncState.lastPushCommitUrl)
                                    }
                                }
                                .testTag("github_sync_commit_sha_chip")
                        ) {
                            Text(
                                text = syncState.lastPushCommitSha.take(7),
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                color = EmeraldSyncAccent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                stages.forEachIndexed { idx, (phase, label) ->
                    val stepOrder = idx + 1
                    val isCompleted = isSuccess || stepOrder < currentOrder
                    val isActive = !isSuccess && stepOrder == currentOrder

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        when {
                            isCompleted -> {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = EmeraldSyncAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            isActive -> {
                                CircularProgressIndicator(
                                    strokeWidth = 2.2.dp,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            else -> {
                                Icon(
                                    imageVector = Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                            color = when {
                                isActive -> MaterialTheme.colorScheme.primary
                                isCompleted -> MaterialTheme.colorScheme.onSurface
                                else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                            },
                            modifier = Modifier.weight(1f)
                        )
                        if (isActive && syncState.pushStepDetail.isNotBlank() && phase != GitHubPushPhase.SUCCESSFULLY_PUSHED) {
                            Text(
                                text = syncState.pushStepDetail,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFamily,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = if (isSuccess) EmeraldSyncAccent else MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun ChangedFileSyncRow(
    change: GitHubSyncFileChange,
    guideLanguage: GuideLanguage,
    onToggleSelected: () -> Unit,
    onInspectDiff: () -> Unit
) {
    val compactPath = remember(change.relativePath) {
        if (change.relativePath.length > 36) {
            "..." + change.relativePath.takeLast(33)
        } else {
            change.relativePath
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onInspectDiff)
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag("github_sync_file_row_${change.relativePath}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Checkbox(
            checked = change.selected,
            onCheckedChange = { onToggleSelected() }
        )
        Text(
            text = compactPath,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = JetBrainsMonoFamily,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        SyncChangeBadge(changeType = change.changeType, guideLanguage = guideLanguage)
    }
}

@Composable
private fun ConnectExistingRepoDialog(
    repositories: List<GitHubRepoItem>,
    guideLanguage: GuideLanguage,
    onDismiss: () -> Unit,
    onRefreshRepos: () -> Unit,
    onSelectRepo: (owner: String, repo: String, branch: String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var customBranch by remember { mutableStateOf("") }
    val filtered = remember(repositories, query) {
        val q = query.trim().lowercase(Locale.US)
        if (q.isEmpty()) repositories
        else repositories.filter { it.fullName.lowercase(Locale.US).contains(q) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = IdeUiStrings.text(IdeStrKey.GH_SYNC_CONNECT_EXISTING, guideLanguage),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onRefreshRepos) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh")
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Filter repositories...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = customBranch,
                    onValueChange = { customBranch = it },
                    placeholder = { Text("Branch override (optional, default branch used)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (filtered.isEmpty()) {
                    Text(
                        text = "No repositories loaded yet. Tap refresh or check your GitHub connection.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filtered, key = { it.fullName }) { repo ->
                            Surface(
                                onClick = {
                                    val chosenBranch = customBranch.trim().ifBlank { repo.defaultBranch.ifBlank { "main" } }
                                    onSelectRepo(repo.owner, repo.name, chosenBranch)
                                },
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (repo.isPrivate) Icons.Rounded.Lock else Icons.Rounded.Public,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = repo.fullName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "branch: ${repo.defaultBranch}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(IdeUiStrings.text(IdeStrKey.CLOSE, guideLanguage))
            }
        }
    )
}
