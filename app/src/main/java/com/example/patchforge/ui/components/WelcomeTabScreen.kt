package com.example.patchforge.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.NoteAdd
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.patchforge.extplugins.InstalledExternalPlugin
import com.example.patchforge.guide.BeginnerMilestone
import com.example.patchforge.guide.ContextualBannerId
import com.example.patchforge.guide.GuideLanguage
import com.example.patchforge.ui.i18n.IdeStrKey
import com.example.patchforge.ui.i18n.IdeUiStrings
import com.example.patchforge.workspace.CodeLanguage
import com.example.patchforge.workspace.RecentFileEntry
import com.example.patchforge.workspace.RecentProjectEntry

/**
 * Stage 16 Dynamic-Themed Welcome Home Screen (`MaterialTheme.colorScheme` compliant across all 7 themes).
 * Features:
 * - Get Started quick actions + Tools Hub launcher
 * - Enhanced Open Recent (Recent Projects cap 10 + Recent Files cap 15) with individual `×` remove, `Clear All`, & `Browse Files`
 * - Configure (Settings Hub, 3-Tab Theme Studio, Explore Plugins, GitHub Account & App Lock)
 * - Learn (37 Bilingual Odia/English Guides & About CodeForge IDE)
 */
@Composable
fun WelcomeTabScreen(
    activeProjectName: String,
    isNativeCppEngineActive: Boolean,
    recentFiles: List<RecentFileEntry>,
    activeThemeName: String?,
    installedThemePlugins: List<InstalledExternalPlugin>,
    completedMilestones: Set<BeginnerMilestone>,
    guideLanguage: GuideLanguage,
    onNewFile: () -> Unit,
    onOpenFileBrowser: () -> Unit,
    onImportProjectFolderOrZip: () -> Unit,
    onOpenTerminal: () -> Unit,
    onOpenRecentFile: (RecentFileEntry) -> Unit,
    onOpenCommandPalette: () -> Unit,
    onOpenSettings: () -> Unit,
    onApplyThemePlugin: (String) -> Unit,
    onResetDefaultTheme: () -> Unit,
    onOpenPluginStore: () -> Unit,
    onOpenHelpGuide: () -> Unit,
    onOpenAutopilot: () -> Unit,
    onSelectMilestone: (BeginnerMilestone) -> Unit,
    accountUsername: String = "",
    isAppLockEnabled: Boolean = false,
    onOpenAccountAndSecurity: () -> Unit = {},
    showStepByStepTips: Boolean = true,
    dismissedGuideBanners: Set<String> = emptySet(),
    onDismissGuideBanner: (ContextualBannerId) -> Unit = {},
    recentProjects: List<RecentProjectEntry> = emptyList(),
    onOpenRecentProject: (RecentProjectEntry) -> Unit = {},
    onRemoveRecentFile: (RecentFileEntry) -> Unit = {},
    onClearAllRecentFiles: () -> Unit = {},
    onRemoveRecentProject: (RecentProjectEntry) -> Unit = {},
    onClearAllRecentProjects: () -> Unit = {},
    onOpenToolsHub: () -> Unit = onOpenAutopilot,
    onOpenThemeStudio: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showAboutDialog by remember { mutableStateOf(false) }
    var recentTabIndex by remember { mutableIntStateOf(0) } // 0 = Files, 1 = Projects

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                        MaterialTheme.colorScheme.background
                    )
                )
            )
            .testTag("welcome_tab_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Minimal Brand Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Code,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "CodeForge IDE",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Workspace: $activeProjectName • ${if (isNativeCppEngineActive) "C++17 Native" else "JVM"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            ContextualNextStepBanner(
                bannerId = ContextualBannerId.WELCOME_HOME,
                guideLanguage = guideLanguage,
                showTipsEnabled = showStepByStepTips,
                dismissedBannerKeys = dismissedGuideBanners,
                onDismissBanner = onDismissGuideBanner,
                onOpenFullGuide = onOpenHelpGuide
            )

            // Section 1: GET STARTED
            WelcomeSectionCard(title = "GET STARTED") {
                WelcomeActionRow(
                    icon = Icons.Rounded.Apps,
                    iconTint = MaterialTheme.colorScheme.primary,
                    title = IdeUiStrings.text(IdeStrKey.WELCOME_TOOLS_HUB, guideLanguage),
                    subtitle = IdeUiStrings.text(IdeStrKey.TOOLS_HUB_SUBTITLE, guideLanguage),
                    tag = "welcome_tools_hub",
                    onClick = onOpenToolsHub
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                WelcomeActionRow(
                    icon = Icons.AutoMirrored.Rounded.NoteAdd,
                    iconTint = MaterialTheme.colorScheme.primary,
                    title = IdeUiStrings.text(IdeStrKey.WELCOME_NEW_FILE, guideLanguage),
                    subtitle = "Create a file in the active workspace",
                    tag = "welcome_new_file",
                    onClick = onNewFile
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                WelcomeActionRow(
                    icon = Icons.Rounded.FolderOpen,
                    iconTint = MaterialTheme.colorScheme.secondary,
                    title = IdeUiStrings.text(IdeStrKey.BROWSE_FILES, guideLanguage),
                    subtitle = "Browse workspace with interactive breadcrumbs or SAF",
                    tag = "welcome_open_file",
                    onClick = onOpenFileBrowser
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                WelcomeActionRow(
                    icon = Icons.Rounded.Bolt,
                    iconTint = MaterialTheme.colorScheme.tertiary,
                    title = "Open Folder / Import Project",
                    subtitle = "Import ZIP, GitHub repo, or scaffold new app",
                    tag = "welcome_import_project",
                    onClick = onImportProjectFolderOrZip
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                WelcomeActionRow(
                    icon = Icons.Rounded.Terminal,
                    iconTint = MaterialTheme.colorScheme.secondary,
                    title = IdeUiStrings.text(IdeStrKey.WELCOME_OPEN_TERMINAL, guideLanguage),
                    subtitle = "Launch interactive shell tab or 1-tap Alpine Linux",
                    tag = "welcome_open_terminal",
                    onClick = onOpenTerminal
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                WelcomeActionRow(
                    icon = Icons.Rounded.Search,
                    iconTint = MaterialTheme.colorScheme.primary,
                    title = "Open Command Palette",
                    subtitle = "Jump to files, IDE commands, or external plugins",
                    tag = "welcome_command_palette",
                    onClick = onOpenCommandPalette
                )
            }

            // Section 2: OPEN RECENT (Recent Files cap 15 + Recent Projects cap 10 with × remove, Clear All & Browse Files)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "OPEN RECENT",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(
                            onClick = onOpenFileBrowser,
                            modifier = Modifier.testTag("welcome_recent_browse_files")
                        ) {
                            Text(IdeUiStrings.text(IdeStrKey.BROWSE_FILES, guideLanguage), style = MaterialTheme.typography.labelSmall)
                        }
                        val hasItems = if (recentTabIndex == 0) recentFiles.isNotEmpty() else recentProjects.isNotEmpty()
                        if (hasItems) {
                            TextButton(
                                onClick = {
                                    if (recentTabIndex == 0) onClearAllRecentFiles()
                                    else onClearAllRecentProjects()
                                },
                                modifier = Modifier.testTag("welcome_recent_clear_all")
                            ) {
                                Text(IdeUiStrings.text(IdeStrKey.CLEAR_ALL, guideLanguage), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = recentTabIndex == 0,
                        onClick = { recentTabIndex = 0 },
                        label = { Text("${IdeUiStrings.text(IdeStrKey.WELCOME_RECENT_FILES, guideLanguage)} (${recentFiles.size})") },
                        modifier = Modifier.testTag("welcome_recent_tab_files")
                    )
                    FilterChip(
                        selected = recentTabIndex == 1,
                        onClick = { recentTabIndex = 1 },
                        label = { Text("${IdeUiStrings.text(IdeStrKey.WELCOME_RECENT_PROJECTS, guideLanguage)} (${recentProjects.size})") },
                        modifier = Modifier.testTag("welcome_recent_tab_projects")
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (recentTabIndex == 0) {
                            if (recentFiles.isEmpty()) {
                                EmptyRecentRow(IdeUiStrings.text(IdeStrKey.WELCOME_NO_RECENT_FILES, guideLanguage))
                            } else {
                                recentFiles.take(15).forEachIndexed { idx, entry ->
                                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onOpenRecentFile(entry) }
                                            .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
                                            .testTag("welcome_recent_${entry.fileName}"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        CompactFileTypeIcon(
                                            fileName = entry.fileName,
                                            language = CodeLanguage.fromFileName(entry.fileName),
                                            boxSize = 18.dp
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = entry.fileName,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${entry.projectName} • ${entry.relativePath}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(
                                            onClick = { onRemoveRecentFile(entry) },
                                            modifier = Modifier
                                                .size(34.dp)
                                                .testTag("welcome_remove_recent_file_${entry.fileName}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Remove ${entry.fileName} from recent",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            if (recentProjects.isEmpty()) {
                                EmptyRecentRow(IdeUiStrings.text(IdeStrKey.WELCOME_NO_RECENT_PROJECTS, guideLanguage))
                            } else {
                                recentProjects.take(10).forEachIndexed { idx, proj ->
                                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onOpenRecentProject(proj) }
                                            .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
                                            .testTag("welcome_recent_project_${proj.projectId}"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Folder,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = proj.projectName,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = proj.rootPath.ifBlank { proj.projectId },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(
                                            onClick = { onRemoveRecentProject(proj) },
                                            modifier = Modifier
                                                .size(34.dp)
                                                .testTag("welcome_remove_recent_project_${proj.projectId}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Remove ${proj.projectName} from recent",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Section 3: CONFIGURE
            WelcomeSectionCard(title = "CONFIGURE") {
                WelcomeActionRow(
                    icon = Icons.Rounded.Settings,
                    iconTint = MaterialTheme.colorScheme.primary,
                    title = IdeUiStrings.text(IdeStrKey.WELCOME_SETTINGS, guideLanguage),
                    subtitle = IdeUiStrings.text(IdeStrKey.SETTINGS_SUBTITLE, guideLanguage),
                    tag = "welcome_settings",
                    onClick = onOpenSettings
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                WelcomeActionRow(
                    icon = Icons.Rounded.Palette,
                    iconTint = MaterialTheme.colorScheme.tertiary,
                    title = IdeUiStrings.text(IdeStrKey.WELCOME_THEME_STUDIO, guideLanguage),
                    subtitle = "${IdeUiStrings.text(IdeStrKey.ACTIVE, guideLanguage)}: ${activeThemeName ?: "Deep Obsidian"} • 7 curated palettes",
                    tag = "welcome_change_theme",
                    onClick = onOpenThemeStudio
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                WelcomeActionRow(
                    icon = Icons.Rounded.Extension,
                    iconTint = MaterialTheme.colorScheme.secondary,
                    title = "Explore Plugins (${installedThemePlugins.size} installed)",
                    subtitle = "Install Themes, Web Tools, Snippets & Acode Compat Plugins",
                    tag = "welcome_explore_plugins",
                    onClick = onOpenPluginStore
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                WelcomeActionRow(
                    icon = Icons.Rounded.Security,
                    iconTint = if (isAppLockEnabled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                    title = if (guideLanguage == GuideLanguage.ENGLISH) {
                        "GitHub Account & App Lock"
                    } else {
                        "GitHub ଆକାଉଣ୍ଟ୍ ଓ ଆପ୍ ଲକ୍ • Account & Security"
                    },
                    subtitle = buildString {
                        append(if (accountUsername.isNotBlank()) "@$accountUsername" else "Sign in with Quick Token (15s) or Device Code")
                        append(" • ")
                        append(if (isAppLockEnabled) "App Lock ON" else "App Lock OFF")
                    },
                    tag = "welcome_account_security",
                    onClick = onOpenAccountAndSecurity
                )
            }

            // Section 4: LEARN
            WelcomeSectionCard(title = "LEARN") {
                WelcomeActionRow(
                    icon = Icons.AutoMirrored.Rounded.HelpOutline,
                    iconTint = MaterialTheme.colorScheme.secondary,
                    title = "Help (ଓଡ଼ିଆ / English Guide)",
                    subtitle = "37 step-by-step interactive walkthroughs for every screen",
                    tag = "welcome_help_guide",
                    onClick = onOpenHelpGuide
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                WelcomeActionRow(
                    icon = Icons.Rounded.Info,
                    iconTint = MaterialTheme.colorScheme.primary,
                    title = "About CodeForge IDE",
                    subtitle = "Version, C++17 native engine & 16 KB alignment status",
                    tag = "welcome_about",
                    onClick = { showAboutDialog = true }
                )
            }

            BeginnerWalkthroughCard(
                completedMilestones = completedMilestones,
                guideLanguage = guideLanguage,
                onSelectMilestone = onSelectMilestone,
                onOpenAutopilot = onOpenAutopilot,
                onOpenGuide = onOpenHelpGuide
            )

            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Tune, null, tint = MaterialTheme.colorScheme.primary)
                    Text("About CodeForge IDE", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Version: 1.0.0 (Stage 16 Pro Hybrid)", color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp)
                    Text(
                        text = "Diff/Patch Engine: ${if (isNativeCppEngineActive) "C++17 NDK Native (libpatchforge_engine.so)" else "JVM Fallback"}",
                        color = MaterialTheme.colorScheme.secondary,
                        fontSize = 12.sp
                    )
                    Text("ELF Page Alignment: 16 KB (0x4000) Android 15+ Ready", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)
                    Text("Editor Core: Sora Editor 0.24.4 + Odia UTF-8 NFC/ZWJ/ZWNJ", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    Text("Stage 16: Top Home Rail, Clean Search, 5-Category Tools Hub, 3-Tab Theme Studio & Categorized Settings", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) { Text("OK") }
            }
        )
    }
}

@Composable
private fun EmptyRecentRow(message: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(Icons.Rounded.History, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun WelcomeSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                content()
            }
        }
    }
}

@Composable
private fun WelcomeActionRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    tag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
