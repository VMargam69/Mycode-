package com.example.patchforge.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Workspaces
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.patchforge.composepreview.SmartPreviewTarget
import com.example.patchforge.github.sync.GitHubSyncStatus
import com.example.patchforge.guide.GuideLanguage
import com.example.patchforge.ui.i18n.IdeStrKey
import com.example.patchforge.ui.i18n.IdeUiStrings
import com.example.patchforge.workspace.CodeLanguage
import com.example.patchforge.workspace.OpenEditorTab
import com.example.ui.theme.BadgeCpp
import com.example.ui.theme.BadgeGradle
import com.example.ui.theme.BadgeKotlin
import com.example.ui.theme.BadgeWeb
import com.example.ui.theme.BadgeXml

fun languageBadgeColor(language: CodeLanguage): Color = when (language) {
    CodeLanguage.KOTLIN, CodeLanguage.JAVA -> BadgeKotlin
    CodeLanguage.CPP, CodeLanguage.CMAKE -> BadgeCpp
    CodeLanguage.XML, CodeLanguage.HTML -> BadgeXml
    CodeLanguage.GRADLE, CodeLanguage.TOML -> BadgeGradle
    CodeLanguage.JS, CodeLanguage.CSS, CodeLanguage.JSON -> BadgeWeb
    CodeLanguage.PLAIN -> Color(0xFF94A3B8)
}

/**
 * Stage 6 Clean Minimal Deep Obsidian Header & Open Tab Strip:
 * - Left: Drawer toggle + Active Filename (bold) + compact relative breadcrumb + Online/Offline status dot.
 * - Right: `⚡ AI` primary pill, `🔍` Quick Open / Command Palette, `✏️` File Actions Bottom Sheet, `⋮` Overflow Menu.
 */
@Composable
fun IdeTopBarAndTabs(
    projectName: String,
    isOnline: Boolean,
    isActiveTabLayoutXml: Boolean,
    openTabs: List<OpenEditorTab>,
    activeTabPath: String?,
    activeChunkCount: Int,
    isBuildRunning: Boolean,
    onOpenDrawer: () -> Unit,
    onSaveActive: () -> Unit,
    onOpenAiPatcher: () -> Unit,
    onOpenCommandPalette: (commandMode: Boolean) -> Unit,
    onOpenFileActions: () -> Unit,
    onOpenXmlPreview: () -> Unit,
    activeSmartPreviewTarget: SmartPreviewTarget = if (isActiveTabLayoutXml) SmartPreviewTarget.XML_LAYOUT else SmartPreviewTarget.UNSUPPORTED,
    onOpenSmartPreview: () -> Unit = onOpenXmlPreview,
    onOpenProBuildDashboard: () -> Unit,
    onOpenProjectWizard: () -> Unit,
    onOpenIconGenerator: () -> Unit,
    onOpenFeatureStore: () -> Unit,
    onOpenReleaseHelper: () -> Unit,
    onOpenLogcat: () -> Unit,
    onOpenRunningProcesses: () -> Unit,
    onExportZip: () -> Unit,
    onImportZip: () -> Unit,
    onImportFolder: () -> Unit,
    onOpenSelectionTools: () -> Unit,
    onOpenPlugins: () -> Unit,
    onOpenBuildConsole: () -> Unit,
    onOpenAutopilot: () -> Unit,
    onOpenWorkflowPacks: () -> Unit,
    onOpenGitHubLiveWorkspace: () -> Unit = {},
    onOpenRemoteServer: () -> Unit = {},
    onOpenPluginStore: () -> Unit = {},
    onOpenWelcomeTab: () -> Unit = {},
    onOpenTerminalTab: () -> Unit = {},
    onOpenBreadcrumbBrowser: () -> Unit = {},
    onOpenToolsHub: () -> Unit = {},
    onOpenThemeStudio: () -> Unit = {},
    onOpenSettingsHub: () -> Unit = {},
    githubSyncStatus: GitHubSyncStatus = GitHubSyncStatus.DISCONNECTED,
    githubSyncPendingCount: Int = 0,
    onOpenGitHubSync: () -> Unit = {},
    onOpenDirectOfflineBuild: () -> Unit = onOpenProBuildDashboard,
    onOpenOfflineBuildsVault: () -> Unit = {},
    onOpenPerformanceAudit: () -> Unit = {},
    onOpenGuide: () -> Unit = {},
    onCreateNewFilePrompt: () -> Unit,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    lastAutoSavedLabel: String? = null,
    isSafLinked: Boolean = false,
    onOpenSafLinkedFolder: () -> Unit = {},
    useMaterialFileIcons: Boolean = true,
    guideLanguage: GuideLanguage = GuideLanguage.BILINGUAL,
    modifier: Modifier = Modifier
) {
    var overflowExpanded by remember { mutableStateOf(false) }
    var showImportPickerDialog by remember { mutableStateOf(false) }
    val activeTab = openTabs.firstOrNull { it.relativePath == activeTabPath }
    val remoteBadge = activeTab?.remoteOrigin?.displayBadge()
        ?: activeTab?.remoteServerOrigin?.tabBadgeLabel
    val breadcrumb = remoteBadge ?: (activeTab?.relativePath?.substringBeforeLast('/', projectName) ?: projectName)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .statusBarsPadding()
    ) {
        // Ultra-Compact Pro IDE Header (46dp) tailored for 360dp-411dp portrait phones
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            IconButton(
                onClick = onOpenDrawer,
                modifier = Modifier
                    .size(36.dp)
                    .testTag("open_drawer_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Menu,
                    contentDescription = stringResource(R.string.cd_open_drawer),
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }

            // Active Filename + Compact Relative Breadcrumb + Online/Offline Dot
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onOpenDrawer)
                    .padding(horizontal = 3.dp)
                    .testTag("project_badge")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(
                                if (isOnline) MaterialTheme.colorScheme.secondary
                                else MaterialTheme.colorScheme.tertiary
                            )
                            .testTag("network_status_pill")
                    )
                    Text(
                        text = activeTab?.fileName ?: projectName,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (activeTab?.isDirty == true) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.tertiary)
                        )
                    }
                    if (activeTab?.isReadOnly == true) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Read-Only Mode",
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
                val netLabel = IdeUiStrings.text(
                    if (isOnline) IdeStrKey.ONLINE else IdeStrKey.OFFLINE,
                    guideLanguage
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "$breadcrumb • $netLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (remoteBadge != null) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (!lastAutoSavedLabel.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.testTag("top_bar_autosaved_badge")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = lastAutoSavedLabel,
                                tint = Color(0xFF10B981),
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = lastAutoSavedLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF10B981),
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Smart Contextual Preview shortcut (XML Layout / HTML / Markdown / @Composable Wireframe)
            if (activeSmartPreviewTarget != SmartPreviewTarget.UNSUPPORTED) {
                val previewDesc = when (activeSmartPreviewTarget) {
                    SmartPreviewTarget.XML_LAYOUT -> "Preview XML Layout"
                    SmartPreviewTarget.HTML_WEB -> "Preview HTML Live"
                    SmartPreviewTarget.MARKDOWN -> "Preview Markdown"
                    SmartPreviewTarget.COMPOSE_WIREFRAME -> "Preview Compose Wireframe"
                    SmartPreviewTarget.UNSUPPORTED -> "Preview"
                }
                IconButton(
                    onClick = onOpenSmartPreview,
                    modifier = Modifier
                        .size(34.dp)
                        .testTag("top_bar_preview_xml_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Visibility,
                        contentDescription = previewDesc,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // AI Primary Compact Pill
            Surface(
                onClick = onOpenAiPatcher,
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
                modifier = Modifier
                    .height(30.dp)
                    .testTag("ai_patcher_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Bolt,
                        contentDescription = stringResource(R.string.cd_ai_patcher),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (activeChunkCount > 0) "AI ($activeChunkCount)" else "AI",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Stage 18.1: 1-Tap GitHub Sync & Push shortcut with live sync status badge/dot
            val syncEmerald = Color(0xFF10B981)
            val syncAmber = Color(0xFFF59E0B)
            val syncIconTint = when (githubSyncStatus) {
                GitHubSyncStatus.IN_SYNC -> syncEmerald
                GitHubSyncStatus.AHEAD_READY_TO_PUSH,
                GitHubSyncStatus.PUSHING,
                GitHubSyncStatus.PULLING,
                GitHubSyncStatus.CHECKING -> MaterialTheme.colorScheme.primary
                GitHubSyncStatus.BEHIND_REMOTE_NEWER,
                GitHubSyncStatus.DIVERGED_CONFLICT -> syncAmber
                GitHubSyncStatus.ERROR -> MaterialTheme.colorScheme.error
                GitHubSyncStatus.DISCONNECTED -> MaterialTheme.colorScheme.onSurface
            }
            Box(
                modifier = Modifier.size(36.dp),
                contentAlignment = Alignment.Center
            ) {
                IconButton(
                    onClick = onOpenGitHubSync,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("top_bar_github_sync_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloudUpload,
                        contentDescription = IdeUiStrings.text(IdeStrKey.MENU_GITHUB_SYNC_PUSH, guideLanguage),
                        tint = syncIconTint,
                        modifier = Modifier.size(19.dp)
                    )
                }
                when (githubSyncStatus) {
                    GitHubSyncStatus.AHEAD_READY_TO_PUSH -> {
                        if (githubSyncPendingCount > 0) {
                            Surface(
                                color = syncEmerald,
                                shape = RoundedCornerShape(7.dp),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 2.dp, end = 1.dp)
                                    .testTag("top_bar_github_sync_badge_count")
                            ) {
                                Text(
                                    text = if (githubSyncPendingCount > 9) "9+" else githubSyncPendingCount.toString(),
                                    color = Color(0xFF042F1E),
                                    fontSize = 8.sp,
                                    lineHeight = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 3.dp, vertical = 0.5.dp)
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 5.dp, end = 4.dp)
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(syncEmerald)
                                    .testTag("top_bar_github_sync_dot")
                            )
                        }
                    }
                    GitHubSyncStatus.IN_SYNC -> {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 5.dp, end = 4.dp)
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(syncEmerald)
                                .testTag("top_bar_github_sync_dot")
                        )
                    }
                    GitHubSyncStatus.BEHIND_REMOTE_NEWER,
                    GitHubSyncStatus.DIVERGED_CONFLICT -> {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 5.dp, end = 4.dp)
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(syncAmber)
                                .testTag("top_bar_github_sync_dot")
                        )
                    }
                    GitHubSyncStatus.PUSHING,
                    GitHubSyncStatus.PULLING,
                    GitHubSyncStatus.CHECKING -> {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 5.dp, end = 4.dp)
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                    GitHubSyncStatus.ERROR -> {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 5.dp, end = 4.dp)
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.error)
                        )
                    }
                    GitHubSyncStatus.DISCONNECTED -> Unit
                }
            }

            // Quick Open / Command Palette
            IconButton(
                onClick = { onOpenCommandPalette(false) },
                modifier = Modifier
                    .size(34.dp)
                    .testTag("top_bar_command_palette_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Quick Open & Command Palette",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(18.dp)
                )
            }

            // File & Tab Power Bottom Sheet
            IconButton(
                onClick = onOpenFileActions,
                modifier = Modifier
                    .size(34.dp)
                    .testTag("top_bar_file_actions_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "File & Tab Actions",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(17.dp)
                )
            }

            // Complete Scrollable Overflow Menu (safe height above Android 14-16 Gesture Bar)
            Box {
                IconButton(
                    onClick = { overflowExpanded = true },
                    modifier = Modifier
                        .size(34.dp)
                        .testTag("top_bar_more_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = stringResource(R.string.cd_more_options),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(19.dp)
                    )
                }
                DropdownMenu(
                    expanded = overflowExpanded,
                    onDismissRequest = { overflowExpanded = false },
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .widthIn(min = 240.dp, max = 280.dp)
                        .heightIn(max = 520.dp)
                        .testTag("top_bar_overflow_menu")
                ) {
                    // ── Item #1 (Top): Play-Protect-Clean Phone Folder Sync (SAF) ──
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
                                tint = if (isSafLinked) Color(0xFF10B981) else MaterialTheme.colorScheme.primary
                            )
                        },
                        onClick = {
                            overflowExpanded = false
                            onOpenSafLinkedFolder()
                        },
                        modifier = Modifier.testTag("overflow_item_saf_linked_folder")
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // ── Group 1: Core Hubs & Appearance ──
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = IdeUiStrings.text(IdeStrKey.MENU_TOOLS_HUB, guideLanguage),
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = { Icon(Icons.Default.Apps, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                        onClick = {
                            overflowExpanded = false
                            onOpenToolsHub()
                        },
                        modifier = Modifier.testTag("overflow_item_tools_hub")
                    )
                    DropdownMenuItem(
                        text = { Text(IdeUiStrings.text(IdeStrKey.MENU_THEME_STUDIO, guideLanguage), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Icons.Default.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary) },
                        onClick = {
                            overflowExpanded = false
                            onOpenThemeStudio()
                        },
                        modifier = Modifier.testTag("overflow_item_theme_studio")
                    )
                    DropdownMenuItem(
                        text = { Text(IdeUiStrings.text(IdeStrKey.MENU_SETTINGS_HUB, guideLanguage), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null, tint = MaterialTheme.colorScheme.secondary) },
                        onClick = {
                            overflowExpanded = false
                            onOpenSettingsHub()
                        },
                        modifier = Modifier.testTag("overflow_item_settings_hub")
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // ── Group 2: Autopilot, Cloud, Remote & Workspace ──
                    DropdownMenuItem(
                        text = { Text(IdeUiStrings.text(IdeStrKey.MENU_AUTOPILOT_HUB, guideLanguage), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Icons.Default.RocketLaunch, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                        onClick = {
                            overflowExpanded = false
                            onOpenAutopilot()
                        },
                        modifier = Modifier.testTag("overflow_item_autopilot")
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = IdeUiStrings.text(IdeStrKey.MENU_GITHUB_SYNC_PUSH, guideLanguage),
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = { Icon(Icons.Rounded.CloudUpload, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                        onClick = {
                            overflowExpanded = false
                            onOpenGitHubSync()
                        },
                        modifier = Modifier.testTag("overflow_item_github_sync")
                    )
                    DropdownMenuItem(
                        text = { Text(IdeUiStrings.text(IdeStrKey.MENU_PLUGIN_STORE, guideLanguage), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Icons.Default.Extension, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary) },
                        onClick = {
                            overflowExpanded = false
                            onOpenPluginStore()
                        },
                        modifier = Modifier.testTag("overflow_item_plugin_store")
                    )
                    DropdownMenuItem(
                        text = { Text(IdeUiStrings.text(IdeStrKey.MENU_GITHUB_LIVE, guideLanguage), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Icons.Default.Cloud, contentDescription = null, tint = MaterialTheme.colorScheme.secondary) },
                        onClick = {
                            overflowExpanded = false
                            onOpenGitHubLiveWorkspace()
                        },
                        modifier = Modifier.testTag("overflow_item_github_live")
                    )
                    DropdownMenuItem(
                        text = { Text(IdeUiStrings.text(IdeStrKey.MENU_REMOTE_SFTP, guideLanguage), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Icons.Default.Dns, contentDescription = null, tint = MaterialTheme.colorScheme.secondary) },
                        onClick = {
                            overflowExpanded = false
                            onOpenRemoteServer()
                        },
                        modifier = Modifier.testTag("overflow_item_remote_sftp")
                    )
                    DropdownMenuItem(
                        text = { Text(IdeUiStrings.text(IdeStrKey.MENU_TERMINAL, guideLanguage), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Icons.Default.Terminal, contentDescription = null, tint = MaterialTheme.colorScheme.secondary) },
                        onClick = {
                            overflowExpanded = false
                            onOpenTerminalTab()
                        },
                        modifier = Modifier.testTag("overflow_item_terminal")
                    )
                    DropdownMenuItem(
                        text = { Text(IdeUiStrings.text(IdeStrKey.MENU_WELCOME_HOME, guideLanguage), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Icons.Default.Home, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                        onClick = {
                            overflowExpanded = false
                            onOpenWelcomeTab()
                        },
                        modifier = Modifier.testTag("overflow_item_welcome_home")
                    )
                    DropdownMenuItem(
                        text = { Text(IdeUiStrings.text(IdeStrKey.MENU_FILE_BROWSER, guideLanguage), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Icons.Default.FolderOpen, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                        onClick = {
                            overflowExpanded = false
                            onOpenBreadcrumbBrowser()
                        },
                        modifier = Modifier.testTag("overflow_item_file_browser")
                    )
                    DropdownMenuItem(
                        text = { Text(IdeUiStrings.text(IdeStrKey.MENU_WORKFLOW_PACKS, guideLanguage), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Icons.Default.Workspaces, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary) },
                        onClick = {
                            overflowExpanded = false
                            onOpenWorkflowPacks()
                        },
                        modifier = Modifier.testTag("overflow_item_workflow_packs")
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // ── Group 3: File Operations ──
                    DropdownMenuItem(
                        text = { Text(IdeUiStrings.text(IdeStrKey.MENU_NEW_FILE, guideLanguage), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.NoteAdd, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                        onClick = {
                            overflowExpanded = false
                            onCreateNewFilePrompt()
                        },
                        modifier = Modifier.testTag("overflow_item_new_file")
                    )
                    DropdownMenuItem(
                        text = { Text(IdeUiStrings.text(IdeStrKey.SAVE, guideLanguage), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Icons.Default.Save, contentDescription = null, tint = MaterialTheme.colorScheme.secondary) },
                        onClick = {
                            overflowExpanded = false
                            onSaveActive()
                        },
                        modifier = Modifier.testTag("overflow_item_save")
                    )
                    DropdownMenuItem(
                        text = { Text(IdeUiStrings.text(IdeStrKey.MENU_EXPORT_ZIP, guideLanguage), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Icons.Default.Archive, contentDescription = null, tint = MaterialTheme.colorScheme.secondary) },
                        onClick = {
                            overflowExpanded = false
                            onExportZip()
                        },
                        modifier = Modifier.testTag("overflow_item_export_zip")
                    )
                    DropdownMenuItem(
                        text = { Text(IdeUiStrings.text(IdeStrKey.MENU_OPEN_RECENT, guideLanguage), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                        onClick = {
                            overflowExpanded = false
                            onOpenCommandPalette(false)
                        },
                        modifier = Modifier.testTag("overflow_item_open_recent")
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // ── Group 4: Build, Debug & Release ──
                    DropdownMenuItem(
                        text = { Text(IdeUiStrings.text(IdeStrKey.MENU_PRO_BUILD_DASHBOARD, guideLanguage), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Icons.Default.Build, contentDescription = null, tint = MaterialTheme.colorScheme.secondary) },
                        onClick = {
                            overflowExpanded = false
                            onOpenProBuildDashboard()
                        },
                        modifier = Modifier.testTag("overflow_item_pro_build_dashboard")
                    )
                    DropdownMenuItem(
                        text = { Text(IdeUiStrings.text(IdeStrKey.MENU_DIRECT_OFFLINE_BUILD, guideLanguage), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Icons.Default.Bolt, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                        onClick = {
                            overflowExpanded = false
                            onOpenDirectOfflineBuild()
                        },
                        modifier = Modifier.testTag("overflow_item_direct_offline_build")
                    )
                    DropdownMenuItem(
                        text = { Text(IdeUiStrings.text(IdeStrKey.MENU_OFFLINE_BUILDS_VAULT, guideLanguage), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Icons.Default.Inventory2, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                        onClick = {
                            overflowExpanded = false
                            onOpenOfflineBuildsVault()
                        },
                        modifier = Modifier.testTag("overflow_item_offline_builds_vault")
                    )
                    DropdownMenuItem(
                        text = { Text(IdeUiStrings.text(IdeStrKey.MENU_LIVE_LOGCAT, guideLanguage), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Icons.Default.BugReport, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary) },
                        onClick = {
                            overflowExpanded = false
                            onOpenLogcat()
                        },
                        modifier = Modifier.testTag("overflow_item_live_logcat")
                    )
                    DropdownMenuItem(
                        text = { Text(IdeUiStrings.text(IdeStrKey.MENU_PERFORMANCE_AUDIT, guideLanguage), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Icons.Default.Speed, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                        onClick = {
                            overflowExpanded = false
                            onOpenPerformanceAudit()
                        },
                        modifier = Modifier.testTag("overflow_item_performance_audit")
                    )
                    DropdownMenuItem(
                        text = { Text(IdeUiStrings.text(IdeStrKey.MENU_RUNNING_PROCESSES, guideLanguage), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Icons.Default.Memory, contentDescription = null, tint = MaterialTheme.colorScheme.secondary) },
                        onClick = {
                            overflowExpanded = false
                            onOpenRunningProcesses()
                        },
                        modifier = Modifier.testTag("overflow_item_running_processes")
                    )
                    DropdownMenuItem(
                        text = { Text(IdeUiStrings.text(IdeStrKey.MENU_RELEASE_HELPER, guideLanguage), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Icons.Default.Publish, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                        onClick = {
                            overflowExpanded = false
                            onOpenReleaseHelper()
                        },
                        modifier = Modifier.testTag("overflow_item_release_helper")
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // ── Group 5: Generators, Utilities & Import ──
                    DropdownMenuItem(
                        text = { Text(IdeUiStrings.text(IdeStrKey.MENU_PROJECT_WIZARD, guideLanguage), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Icons.Default.CreateNewFolder, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                        onClick = {
                            overflowExpanded = false
                            onOpenProjectWizard()
                        },
                        modifier = Modifier.testTag("overflow_item_project_wizard")
                    )
                    DropdownMenuItem(
                        text = { Text(IdeUiStrings.text(IdeStrKey.MENU_APP_ICON_GEN, guideLanguage), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary) },
                        onClick = {
                            overflowExpanded = false
                            onOpenIconGenerator()
                        },
                        modifier = Modifier.testTag("overflow_item_icon_generator")
                    )
                    DropdownMenuItem(
                        text = { Text(IdeUiStrings.text(IdeStrKey.MENU_FEATURE_STORE, guideLanguage), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Icons.Default.Storefront, contentDescription = null, tint = MaterialTheme.colorScheme.secondary) },
                        onClick = {
                            overflowExpanded = false
                            onOpenFeatureStore()
                        },
                        modifier = Modifier.testTag("overflow_item_feature_store")
                    )
                    DropdownMenuItem(
                        text = { Text(IdeUiStrings.text(IdeStrKey.MENU_PLUGINS, guideLanguage), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Icons.Default.Extension, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                        onClick = {
                            overflowExpanded = false
                            onOpenPlugins()
                        },
                        modifier = Modifier.testTag("overflow_item_build_plugins")
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = IdeUiStrings.text(
                                    if (isBuildRunning) IdeStrKey.MENU_BUILD_CONSOLE_LIVE else IdeStrKey.MENU_BUILD_CONSOLE,
                                    guideLanguage
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = { Icon(Icons.Default.Terminal, contentDescription = null, tint = MaterialTheme.colorScheme.secondary) },
                        onClick = {
                            overflowExpanded = false
                            onOpenBuildConsole()
                        },
                        modifier = Modifier.testTag("overflow_item_build_console")
                    )
                    DropdownMenuItem(
                        text = { Text(IdeUiStrings.text(IdeStrKey.MENU_SELECTION_TOOLS, guideLanguage), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Icons.Default.ContentCut, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary) },
                        onClick = {
                            overflowExpanded = false
                            onOpenSelectionTools()
                        },
                        modifier = Modifier.testTag("overflow_item_selection_tools")
                    )
                    DropdownMenuItem(
                        text = { Text(IdeUiStrings.text(IdeStrKey.MENU_IMPORT_PROJECT, guideLanguage), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Icons.Default.FolderZip, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                        onClick = {
                            overflowExpanded = false
                            showImportPickerDialog = true
                        },
                        modifier = Modifier.testTag("overflow_item_import_project")
                    )
                    Spacer(Modifier.height(10.dp))
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Flush Compact IDE Multi-Tab Strip (with file-type icon, active bottom bar, dirty `*`, and close `×`)
        if (openTabs.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (tab in openTabs) {
                    val isSelected = tab.relativePath == activeTabPath
                    Box(
                        modifier = Modifier
                            .height(34.dp)
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.surfaceContainerHigh
                                else MaterialTheme.colorScheme.surfaceContainerLow
                            )
                            .clickable { onSelectTab(tab.relativePath) }
                            .testTag("editor_tab_${tab.fileName}")
                    ) {
                        Row(
                            modifier = Modifier
                                .height(34.dp)
                                .padding(start = 10.dp, end = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (tab.isPinned) {
                                Icon(
                                    imageVector = Icons.Default.PushPin,
                                    contentDescription = "Pinned tab",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(11.dp)
                                )
                            } else if (tab.isTerminalTab) {
                                Icon(
                                    imageVector = Icons.Default.Terminal,
                                    contentDescription = "Interactive Terminal tab",
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(13.dp)
                                )
                            } else if (tab.isWelcomeTab) {
                                Icon(
                                    imageVector = Icons.Default.Home,
                                    contentDescription = "Welcome tab",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(13.dp)
                                )
                            } else if (tab.isRemoteGitHubTab) {
                                Icon(
                                    imageVector = Icons.Default.Cloud,
                                    contentDescription = "Remote GitHub tab",
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(13.dp)
                                )
                            } else {
                                CompactFileTypeIcon(
                                    fileName = tab.fileName,
                                    language = tab.language,
                                    boxSize = 15.dp,
                                    useMaterialFileIcons = useMaterialFileIcons
                                )
                            }
                            Text(
                                text = tab.fileName,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSelected) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                            if (tab.isDirty) {
                                Text(
                                    text = "*",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                            }
                            if (!tab.isPinned) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .clickable { onCloseTab(tab.relativePath) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = stringResource(R.string.cd_close_tab),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            } else {
                                Spacer(Modifier.width(4.dp))
                            }
                        }
                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .matchParentSize()
                            ) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .fillMaxWidth()
                                        .height(2.dp)
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(20.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }

    if (showImportPickerDialog) {
        AlertDialog(
            onDismissRequest = { showImportPickerDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = {
                Text(
                    text = IdeUiStrings.text(IdeStrKey.IMPORT_PROJECT_DIALOG_TITLE, guideLanguage),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = IdeUiStrings.text(IdeStrKey.IMPORT_PROJECT_DIALOG_SUB, guideLanguage),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FilledTonalButton(
                        onClick = {
                            showImportPickerDialog = false
                            onImportZip()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("overflow_import_zip_choice")
                    ) {
                        Icon(Icons.Default.FolderZip, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(IdeUiStrings.text(IdeStrKey.MENU_IMPORT_ZIP, guideLanguage), maxLines = 1)
                    }
                    FilledTonalButton(
                        onClick = {
                            showImportPickerDialog = false
                            onImportFolder()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("overflow_import_folder_choice")
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(IdeUiStrings.text(IdeStrKey.MENU_IMPORT_FOLDER, guideLanguage), maxLines = 1)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showImportPickerDialog = false }) {
                    Text(IdeUiStrings.text(IdeStrKey.CANCEL, guideLanguage))
                }
            }
        )
    }
}
