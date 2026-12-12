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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.R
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
    onOpenGuide: () -> Unit,
    onCreateNewFilePrompt: () -> Unit,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var overflowExpanded by remember { mutableStateOf(false) }
    val activeTab = openTabs.firstOrNull { it.relativePath == activeTabPath }
    val breadcrumb = activeTab?.relativePath?.substringBeforeLast('/', projectName) ?: projectName

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .statusBarsPadding()
    ) {
        // Clean Minimal IDE Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onOpenDrawer,
                modifier = Modifier.testTag("open_drawer_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Menu,
                    contentDescription = stringResource(R.string.cd_open_drawer),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }

            // Active Filename + Relative Breadcrumb + Online/Offline Dot
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onOpenDrawer)
                    .padding(horizontal = 4.dp)
                    .testTag("project_badge")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(
                                if (isOnline) MaterialTheme.colorScheme.secondary
                                else MaterialTheme.colorScheme.tertiary
                            )
                            .testTag("network_status_pill")
                    )
                    Text(
                        text = activeTab?.fileName ?: projectName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (activeTab?.isDirty == true) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.tertiary)
                        )
                    }
                    if (activeTab?.isReadOnly == true) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Read-Only Mode",
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
                Text(
                    text = if (isOnline) "$breadcrumb • Online" else "$breadcrumb • Offline",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(4.dp))

            // Contextual XML Preview shortcut when editing res/layout/*.xml
            if (isActiveTabLayoutXml) {
                IconButton(
                    onClick = onOpenXmlPreview,
                    modifier = Modifier.testTag("top_bar_preview_xml_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Visibility,
                        contentDescription = "Preview XML Layout",
                        tint = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            // ⚡ AI Primary Pill
            Surface(
                onClick = onOpenAiPatcher,
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
                modifier = Modifier
                    .height(34.dp)
                    .testTag("ai_patcher_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Bolt,
                        contentDescription = stringResource(R.string.cd_ai_patcher),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (activeChunkCount > 0) "AI ($activeChunkCount)" else "AI",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // 🔍 Quick Open / Command Palette
            IconButton(
                onClick = { onOpenCommandPalette(false) },
                modifier = Modifier.testTag("top_bar_command_palette_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Quick Open & Command Palette",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }

            // ✏️ File & Tab Power Bottom Sheet
            IconButton(
                onClick = onOpenFileActions,
                modifier = Modifier.testTag("top_bar_file_actions_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "File & Tab Actions",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }

            // ? Bilingual Step-by-Step Guide
            GuideHelpIconButton(
                onClick = onOpenGuide,
                testTag = "top_bar_guide_button"
            )

            // ⋮ Overflow Menu
            Box {
                IconButton(
                    onClick = { overflowExpanded = true },
                    modifier = Modifier.testTag("top_bar_more_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = stringResource(R.string.cd_more_options),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                DropdownMenu(
                    expanded = overflowExpanded,
                    onDismissRequest = { overflowExpanded = false },
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    DropdownMenuItem(
                        text = { Text("⚡ 1-Click Autopilot Hub") },
                        leadingIcon = { Icon(Icons.Default.Bolt, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                        onClick = {
                            overflowExpanded = false
                            onOpenAutopilot()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Custom Workflow Packs") },
                        leadingIcon = { Icon(Icons.Default.Extension, contentDescription = null, tint = MaterialTheme.colorScheme.secondary) },
                        onClick = {
                            overflowExpanded = false
                            onOpenWorkflowPacks()
                        }
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("New file") },
                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.NoteAdd, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                        onClick = {
                            overflowExpanded = false
                            onCreateNewFilePrompt()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Save") },
                        leadingIcon = { Icon(Icons.Default.Save, contentDescription = null, tint = MaterialTheme.colorScheme.secondary) },
                        onClick = {
                            overflowExpanded = false
                            onSaveActive()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Save as / Export ZIP") },
                        leadingIcon = { Icon(Icons.Default.Archive, contentDescription = null, tint = MaterialTheme.colorScheme.secondary) },
                        onClick = {
                            overflowExpanded = false
                            onExportZip()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Open recent / Find file") },
                        leadingIcon = { Icon(Icons.Default.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                        onClick = {
                            overflowExpanded = false
                            onOpenCommandPalette(false)
                        }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    DropdownMenuItem(
                        text = { Text("Pro Build Dashboard") },
                        leadingIcon = { Icon(Icons.Default.Build, contentDescription = null, tint = MaterialTheme.colorScheme.secondary) },
                        onClick = {
                            overflowExpanded = false
                            onOpenProBuildDashboard()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Live Logcat") },
                        leadingIcon = { Icon(Icons.Default.BugReport, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                        onClick = {
                            overflowExpanded = false
                            onOpenLogcat()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Running processes") },
                        leadingIcon = { Icon(Icons.Default.Memory, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                        onClick = {
                            overflowExpanded = false
                            onOpenRunningProcesses()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Release helper") },
                        leadingIcon = { Icon(Icons.Default.RocketLaunch, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary) },
                        onClick = {
                            overflowExpanded = false
                            onOpenReleaseHelper()
                        }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    DropdownMenuItem(
                        text = { Text("New Project Wizard") },
                        leadingIcon = { Icon(Icons.Default.AddBox, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                        onClick = {
                            overflowExpanded = false
                            onOpenProjectWizard()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("App Icon Generator") },
                        leadingIcon = { Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary) },
                        onClick = {
                            overflowExpanded = false
                            onOpenIconGenerator()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Feature & Snippet Store") },
                        leadingIcon = { Icon(Icons.Default.Storefront, contentDescription = null, tint = MaterialTheme.colorScheme.secondary) },
                        onClick = {
                            overflowExpanded = false
                            onOpenFeatureStore()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_plugins)) },
                        leadingIcon = { Icon(Icons.Default.Extension, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                        onClick = {
                            overflowExpanded = false
                            onOpenPlugins()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(if (isBuildRunning) "Build Console (Live)" else "Build Console") },
                        leadingIcon = { Icon(Icons.Default.Terminal, contentDescription = null, tint = MaterialTheme.colorScheme.secondary) },
                        onClick = {
                            overflowExpanded = false
                            onOpenBuildConsole()
                        }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_selection_tools)) },
                        leadingIcon = { Icon(Icons.Default.ContentCut, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary) },
                        onClick = {
                            overflowExpanded = false
                            onOpenSelectionTools()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_import_zip)) },
                        leadingIcon = { Icon(Icons.Default.FolderZip, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                        onClick = {
                            overflowExpanded = false
                            onImportZip()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_import_folder)) },
                        leadingIcon = { Icon(Icons.Default.FolderOpen, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                        onClick = {
                            overflowExpanded = false
                            onImportFolder()
                        }
                    )
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Open Multi-Tab Strip (with Pin badge, Read-Only lock, dirty `*`, and close `×`)
        if (openTabs.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (tab in openTabs) {
                    val isSelected = tab.relativePath == activeTabPath
                    val badgeColor = languageBadgeColor(tab.language)
                    Surface(
                        onClick = { onSelectTab(tab.relativePath) },
                        color = if (isSelected) MaterialTheme.colorScheme.surfaceContainerHigh
                        else MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)
                            else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .height(34.dp)
                            .testTag("editor_tab_${tab.fileName}")
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 8.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (tab.isPinned) {
                                Icon(
                                    imageVector = Icons.Default.PushPin,
                                    contentDescription = "Pinned tab",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                            Text(
                                text = tab.language.badge,
                                style = MaterialTheme.typography.labelSmall,
                                color = badgeColor
                            )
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
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                            }
                            if (!tab.isPinned) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .clickable { onCloseTab(tab.relativePath) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = stringResource(R.string.cd_close_tab),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            } else {
                                Spacer(Modifier.width(4.dp))
                            }
                        }
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}
