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
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Extension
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.patchforge.extplugins.ExternalPluginType
import com.example.patchforge.extplugins.InstalledExternalPlugin
import com.example.patchforge.guide.BeginnerMilestone
import com.example.patchforge.guide.ContextualBannerId
import com.example.patchforge.guide.GuideLanguage
import com.example.patchforge.workspace.CodeLanguage
import com.example.patchforge.workspace.RecentFileEntry
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.BadgeCpp
import com.example.ui.theme.ElectricIndigo
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceContainer
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * VS Code / Acode-style Welcome Start Tab in Deep Obsidian Material 3.
 * Displayed when no code/terminal tabs are active or reopened anytime via `> Welcome`.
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
    modifier: Modifier = Modifier
) {
    var showAboutDialog by remember { mutableStateOf(false) }
    var showThemePickerDialog by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(SlateSurface.copy(alpha = 0.45f), ObsidianBg)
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
                    color = ElectricIndigo.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, ElectricIndigo.copy(alpha = 0.45f)),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Code,
                            contentDescription = null,
                            tint = ElectricIndigo,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "CodeForge IDE",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Text(
                        text = "Workspace: $activeProjectName • ${if (isNativeCppEngineActive) "C++17 Native" else "JVM"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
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
                    icon = Icons.AutoMirrored.Rounded.NoteAdd,
                    iconTint = ElectricIndigo,
                    title = "New File",
                    subtitle = "Create a file in the active workspace",
                    tag = "welcome_new_file",
                    onClick = onNewFile
                )
                HorizontalDivider(color = HairlineBorder)
                WelcomeActionRow(
                    icon = Icons.Rounded.FolderOpen,
                    iconTint = BadgeCpp,
                    title = "Open File",
                    subtitle = "Browse workspace with interactive breadcrumbs or SAF",
                    tag = "welcome_open_file",
                    onClick = onOpenFileBrowser
                )
                HorizontalDivider(color = HairlineBorder)
                WelcomeActionRow(
                    icon = Icons.Rounded.Bolt,
                    iconTint = AmberAccent,
                    title = "Open Folder / Import Project",
                    subtitle = "Import ZIP, GitHub repo, or scaffold new app",
                    tag = "welcome_import_project",
                    onClick = onImportProjectFolderOrZip
                )
                HorizontalDivider(color = HairlineBorder)
                WelcomeActionRow(
                    icon = Icons.Rounded.Terminal,
                    iconTint = EmeraldAccent,
                    title = "Terminal",
                    subtitle = "Launch interactive shell tab with installed toolchains",
                    tag = "welcome_open_terminal",
                    onClick = onOpenTerminal
                )
                HorizontalDivider(color = HairlineBorder)
                WelcomeActionRow(
                    icon = Icons.Rounded.Search,
                    iconTint = ElectricIndigo,
                    title = "Open Command Palette",
                    subtitle = "Jump to files, IDE commands, or external plugins",
                    tag = "welcome_command_palette",
                    onClick = onOpenCommandPalette
                )
            }

            // Recent Files (Persisted MRU up to 15)
            WelcomeSectionCard(title = "RECENT FILES (${recentFiles.size})") {
                if (recentFiles.isEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.History, null, tint = TextMuted, modifier = Modifier.size(16.dp))
                        Text(
                            text = "Files you open appear here for instant 1-tap access.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                    }
                } else {
                    recentFiles.take(15).forEachIndexed { idx, entry ->
                        if (idx > 0) HorizontalDivider(color = HairlineBorder)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenRecentFile(entry) }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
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
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${entry.projectName} • ${entry.relativePath}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Section 2: CONFIGURE
            WelcomeSectionCard(title = "CONFIGURE") {
                WelcomeActionRow(
                    icon = Icons.Rounded.Settings,
                    iconTint = BadgeCpp,
                    title = "Settings",
                    subtitle = "App & Build Features, Package ID, Java CI & R8",
                    tag = "welcome_settings",
                    onClick = onOpenSettings
                )
                HorizontalDivider(color = HairlineBorder)
                WelcomeActionRow(
                    icon = Icons.Rounded.Palette,
                    iconTint = AmberAccent,
                    title = "Change Theme",
                    subtitle = "Active: ${activeThemeName ?: "Deep Obsidian Default"}",
                    tag = "welcome_change_theme",
                    onClick = { showThemePickerDialog = true }
                )
                HorizontalDivider(color = HairlineBorder)
                WelcomeActionRow(
                    icon = Icons.Rounded.Extension,
                    iconTint = EmeraldAccent,
                    title = "Explore Plugins",
                    subtitle = "Install Themes, Web Tools, Snippets & Language Packs",
                    tag = "welcome_explore_plugins",
                    onClick = onOpenPluginStore
                )
                HorizontalDivider(color = HairlineBorder)
                WelcomeActionRow(
                    icon = Icons.Rounded.Security,
                    iconTint = if (isAppLockEnabled) EmeraldAccent else ElectricIndigo,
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

            // Section 3: LEARN
            WelcomeSectionCard(title = "LEARN") {
                WelcomeActionRow(
                    icon = Icons.AutoMirrored.Rounded.HelpOutline,
                    iconTint = BadgeCpp,
                    title = "Help (ଓଡ଼ିଆ / English Guide)",
                    subtitle = "Step-by-step interactive walkthroughs for every screen",
                    tag = "welcome_help_guide",
                    onClick = onOpenHelpGuide
                )
                HorizontalDivider(color = HairlineBorder)
                WelcomeActionRow(
                    icon = Icons.Rounded.Info,
                    iconTint = ElectricIndigo,
                    title = "About CodeForge IDE",
                    subtitle = "Version, C++17 native engine & 16 KB alignment status",
                    tag = "welcome_about",
                    onClick = { showAboutDialog = true }
                )
            }

            // Preserve Stage 7 Beginner Walkthrough Progress Card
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

    if (showThemePickerDialog) {
        val enabledThemes = installedThemePlugins.filter { it.enabled && it.pluginType == ExternalPluginType.THEME }
        AlertDialog(
            onDismissRequest = { showThemePickerDialog = false },
            containerColor = SlateSurfaceContainer,
            title = { Text("Select Editor Theme", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = ObsidianBg,
                        border = BorderStroke(
                            1.dp,
                            if (activeThemeName == null) ElectricIndigo else HairlineBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onResetDefaultTheme()
                                showThemePickerDialog = false
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Palette, null, tint = ElectricIndigo, modifier = Modifier.size(18.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Deep Obsidian Default", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                Text("Built-in dark IDE palette", color = TextSecondary, fontSize = 11.sp)
                            }
                        }
                    }

                    if (enabledThemes.isEmpty()) {
                        Text(
                            text = "No external theme plugins installed yet. Install themes from Explore Plugins or export the Sample Theme ZIP.",
                            color = TextSecondary,
                            fontSize = 12.sp
                        )
                    } else {
                        enabledThemes.forEach { theme ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = ObsidianBg,
                                border = BorderStroke(1.dp, HairlineBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onApplyThemePlugin(theme.id)
                                        showThemePickerDialog = false
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(theme.manifest.icon.ifBlank { "🎨" }, fontSize = 16.sp)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(theme.manifest.name, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                        Text("v${theme.manifest.version} • ${theme.manifest.author}", color = TextSecondary, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showThemePickerDialog = false
                    onOpenPluginStore()
                }) { Text("Plugin Store") }
            },
            dismissButton = {
                TextButton(onClick = { showThemePickerDialog = false }) { Text("Close") }
            }
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            containerColor = SlateSurfaceContainer,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Tune, null, tint = ElectricIndigo)
                    Text("About CodeForge IDE", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Version: 1.0.0 (Stage 12 Pro Hybrid)", color = TextPrimary, fontSize = 13.sp)
                    Text(
                        text = "Diff/Patch Engine: ${if (isNativeCppEngineActive) "C++17 NDK Native (libpatchforge_engine.so)" else "JVM Fallback"}",
                        color = EmeraldAccent,
                        fontSize = 12.sp
                    )
                    Text("ELF Page Alignment: 16 KB (0x4000) Android 15+ Ready", color = BadgeCpp, fontSize = 12.sp)
                    Text("Editor Core: Sora Editor 0.24.4 + Odia UTF-8 NFC/ZWJ/ZWNJ", color = TextSecondary, fontSize = 12.sp)
                    Text("Stage 12: HTML/JS & Markdown Preview, Emmet, Rainbow Brackets, Custom Quick Bar & LSP", color = TextSecondary, fontSize = 12.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) { Text("OK") }
            }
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
            color = TextMuted,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = SlateSurface,
            border = BorderStroke(1.dp, HairlineBorder),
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
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
