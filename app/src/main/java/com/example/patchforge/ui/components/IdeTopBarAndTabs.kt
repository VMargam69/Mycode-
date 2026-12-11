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
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Save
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

@Composable
fun IdeTopBarAndTabs(
    projectName: String,
    isNativeEngine: Boolean,
    isOnline: Boolean,
    isActiveTabLayoutXml: Boolean,
    openTabs: List<OpenEditorTab>,
    activeTabPath: String?,
    canUndo: Boolean,
    canRedo: Boolean,
    activeChunkCount: Int,
    onOpenDrawer: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSaveActive: () -> Unit,
    onOpenAiPatcher: () -> Unit,
    onOpenXmlPreview: () -> Unit,
    onOpenProBuildDashboard: () -> Unit,
    onOpenProjectWizard: () -> Unit,
    onOpenIconGenerator: () -> Unit,
    onOpenFeatureStore: () -> Unit,
    onOpenReleaseHelper: () -> Unit,
    onExportZip: () -> Unit,
    onImportZip: () -> Unit,
    onImportFolder: () -> Unit,
    onOpenSelectionTools: () -> Unit,
    onOpenPlugins: () -> Unit,
    onOpenBuildConsole: () -> Unit,
    isBuildRunning: Boolean,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var overflowExpanded by remember { mutableStateOf(false) }
    val activeTab = openTabs.firstOrNull { it.relativePath == activeTabPath }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .statusBarsPadding()
    ) {
        // Primary IDE Toolbar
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

            // Active Project Badge
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onOpenDrawer)
                    .testTag("project_badge")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(
                                if (isNativeEngine) MaterialTheme.colorScheme.secondary
                                else MaterialTheme.colorScheme.primary
                            )
                    )
                        Text(
                        text = projectName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
            }

            Spacer(modifier = Modifier.width(4.dp))

            // Hybrid Online/Offline Status Pill
            Surface(
                color = if (isOnline) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                else MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(
                    1.dp,
                    if (isOnline) MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)
                    else MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)
                ),
                modifier = Modifier.testTag("network_status_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(
                                if (isOnline) MaterialTheme.colorScheme.secondary
                                else MaterialTheme.colorScheme.tertiary
                            )
                    )
                    Text(
                        text = if (isOnline) "Online" else "Offline",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isOnline) MaterialTheme.colorScheme.secondary
                        else MaterialTheme.colorScheme.tertiary
                    )
                }
            }

            Spacer(modifier = Modifier.width(2.dp))

            // Atomic Undo
            IconButton(
                onClick = onUndo,
                enabled = canUndo,
                modifier = Modifier.testTag("atomic_undo_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Undo,
                    contentDescription = stringResource(R.string.cd_undo),
                    tint = if (canUndo) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                )
            }

            // Atomic Redo
            IconButton(
                onClick = onRedo,
                enabled = canRedo,
                modifier = Modifier.testTag("atomic_redo_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Redo,
                    contentDescription = stringResource(R.string.cd_redo),
                    tint = if (canRedo) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                )
            }

            // Save button when active tab is dirty
            if (activeTab?.isDirty == true) {
                IconButton(
                    onClick = onSaveActive,
                    modifier = Modifier.testTag("save_file_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Save,
                        contentDescription = "Save File",
                        tint = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            // Contextual Built-In XML Live Preview button when editing res/layout/*.xml
            if (isActiveTabLayoutXml) {
                Surface(
                    onClick = onOpenXmlPreview,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .height(36.dp)
                        .testTag("top_bar_preview_xml_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Visibility,
                            contentDescription = "Preview XML Layout",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Preview",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
                Spacer(modifier = Modifier.width(4.dp))
            }

            // AI Patcher primary action pill
            Surface(
                onClick = onOpenAiPatcher,
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                modifier = Modifier
                    .height(36.dp)
                    .testTag("ai_patcher_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoFixHigh,
                        contentDescription = stringResource(R.string.cd_ai_patcher),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (activeChunkCount > 0) "Patch ($activeChunkCount)" else "Patch",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Release Helper
            IconButton(
                onClick = onOpenReleaseHelper,
                modifier = Modifier.testTag("release_helper_button")
            ) {
                Icon(
                    imageVector = Icons.Default.RocketLaunch,
                    contentDescription = stringResource(R.string.cd_release_helper),
                    tint = MaterialTheme.colorScheme.tertiary
                )
            }

            // Overflow menu (Export ZIP, Import ZIP/Folder, Selection & Split Tools, Plugin Manager)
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
                        text = { Text(stringResource(R.string.action_export_zip)) },
                        leadingIcon = {
                            Icon(Icons.Default.Archive, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        },
                        onClick = {
                            overflowExpanded = false
                            onExportZip()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_import_zip)) },
                        leadingIcon = {
                            Icon(Icons.Default.FolderZip, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        },
                        onClick = {
                            overflowExpanded = false
                            onImportZip()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_import_folder)) },
                        leadingIcon = {
                            Icon(Icons.Default.FolderOpen, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        },
                        onClick = {
                            overflowExpanded = false
                            onImportFolder()
                        }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    DropdownMenuItem(
                        text = { Text("Pro Build Dashboard") },
                        leadingIcon = {
                            Icon(Icons.Default.Build, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        },
                        onClick = {
                            overflowExpanded = false
                            onOpenProBuildDashboard()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("New Project Wizard") },
                        leadingIcon = {
                            Icon(Icons.Default.AddBox, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        },
                        onClick = {
                            overflowExpanded = false
                            onOpenProjectWizard()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("App Icon Generator") },
                        leadingIcon = {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                        },
                        onClick = {
                            overflowExpanded = false
                            onOpenIconGenerator()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Feature & Snippet Store") },
                        leadingIcon = {
                            Icon(Icons.Default.Storefront, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        },
                        onClick = {
                            overflowExpanded = false
                            onOpenFeatureStore()
                        }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_selection_tools)) },
                        leadingIcon = {
                            Icon(Icons.Default.ContentCut, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                        },
                        onClick = {
                            overflowExpanded = false
                            onOpenSelectionTools()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_plugins)) },
                        leadingIcon = {
                            Icon(Icons.Default.Extension, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        },
                        onClick = {
                            overflowExpanded = false
                            onOpenPlugins()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(if (isBuildRunning) "Build Console (Live)" else "Build Console") },
                        leadingIcon = {
                            Icon(Icons.Default.Terminal, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        },
                        onClick = {
                            overflowExpanded = false
                            onOpenBuildConsole()
                        }
                    )
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Open Multi-Tab Bar (horizontal scrollable tabs with dirty `*` dot and close `×`)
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
                            color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                            else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .height(36.dp)
                            .testTag("editor_tab_${tab.fileName}")
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 8.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = tab.language.badge,
                                style = MaterialTheme.typography.labelSmall,
                                color = badgeColor
                            )
                            Text(
                                text = tab.fileName,
                                style = MaterialTheme.typography.bodyMedium,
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
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .clickable { onCloseTab(tab.relativePath) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = stringResource(R.string.cd_close_tab),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}
