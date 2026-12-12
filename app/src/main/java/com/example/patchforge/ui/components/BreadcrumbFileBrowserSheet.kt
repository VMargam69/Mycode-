package com.example.patchforge.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.NoteAdd
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.patchforge.workspace.BreadcrumbFileBrowserLogic
import com.example.patchforge.workspace.BrowserFileEntry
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
import java.io.File
import java.util.Locale

/**
 * Interactive Breadcrumb File Browser Sheet confined strictly inside the active workspace directory.
 * Features horizontal clickable breadcrumbs (`/ > workspace > app > src`), live search, `+` New File/Folder,
 * hidden-file toggle, and a zero-permission `Select document (SAF)` shortcut at root.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BreadcrumbFileBrowserSheet(
    workspaceName: String,
    workspaceRootPath: String?,
    onOpenFile: (String) -> Unit,
    onCreateFile: (String) -> Unit,
    onCreateFolder: (String) -> Unit,
    onSelectSafDocument: () -> Unit,
    onOpenGuide: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var currentRelDir by remember(workspaceRootPath) { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    var showHidden by remember { mutableStateOf(true) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var createMenuOpen by remember { mutableStateOf(false) }
    var overflowMenuOpen by remember { mutableStateOf(false) }
    var createDialogMode by remember { mutableStateOf<String?>(null) } // "file" or "folder"
    var newNameInput by remember { mutableStateOf("") }

    val breadcrumbScroll = rememberScrollState()
    val segments = remember(workspaceName, currentRelDir) {
        BreadcrumbFileBrowserLogic.buildSegments(workspaceName.ifBlank { "workspace" }, currentRelDir)
    }

    LaunchedEffect(segments.size) {
        breadcrumbScroll.animateScrollTo(breadcrumbScroll.maxValue)
    }

    val entriesResult = remember(workspaceRootPath, currentRelDir, showHidden, searchQuery, refreshTick) {
        val rootPath = workspaceRootPath
        if (rootPath.isNullOrBlank()) {
            Result.success(emptyList<BrowserFileEntry>())
        } else {
            BreadcrumbFileBrowserLogic.listEntries(
                workspaceRoot = File(rootPath),
                relativeDir = currentRelDir,
                showHidden = showHidden,
                query = searchQuery
            )
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SlateSurface,
        contentColor = TextPrimary,
        modifier = Modifier.testTag("breadcrumb_file_browser_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 440.dp, max = 640.dp)
                .padding(horizontal = 14.dp)
                .padding(bottom = 14.dp)
        ) {
            // Top bar: Title + New (+) + Overflow (⋮)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Rounded.FolderOpen, null, tint = BadgeCpp, modifier = Modifier.size(20.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "File Browser",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Text(
                        text = "Confined to workspace • Tap any breadcrumb to jump up",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box {
                    IconButton(
                        onClick = { createMenuOpen = true },
                        modifier = Modifier.testTag("breadcrumb_add_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Create file or folder", tint = EmeraldAccent)
                    }
                    DropdownMenu(
                        expanded = createMenuOpen,
                        onDismissRequest = { createMenuOpen = false },
                        containerColor = SlateSurfaceContainer
                    ) {
                        DropdownMenuItem(
                            text = { Text("New File Here", color = TextPrimary, fontSize = 13.sp) },
                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.NoteAdd, null, tint = ElectricIndigo, modifier = Modifier.size(18.dp)) },
                            onClick = {
                                createMenuOpen = false
                                newNameInput = ""
                                createDialogMode = "file"
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("New Folder Here", color = TextPrimary, fontSize = 13.sp) },
                            leadingIcon = { Icon(Icons.Rounded.CreateNewFolder, null, tint = AmberAccent, modifier = Modifier.size(18.dp)) },
                            onClick = {
                                createMenuOpen = false
                                newNameInput = ""
                                createDialogMode = "folder"
                            }
                        )
                    }
                }

                Box {
                    IconButton(
                        onClick = { overflowMenuOpen = true },
                        modifier = Modifier.testTag("breadcrumb_more_button")
                    ) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "Browser options", tint = TextSecondary)
                    }
                    DropdownMenu(
                        expanded = overflowMenuOpen,
                        onDismissRequest = { overflowMenuOpen = false },
                        containerColor = SlateSurfaceContainer
                    ) {
                        DropdownMenuItem(
                            text = { Text("Refresh", color = TextPrimary, fontSize = 13.sp) },
                            leadingIcon = { Icon(Icons.Rounded.Refresh, null, tint = BadgeCpp, modifier = Modifier.size(18.dp)) },
                            onClick = {
                                overflowMenuOpen = false
                                refreshTick++
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (showHidden) "Hide Dotfiles (.gitignore)" else "Show Hidden Files",
                                    color = TextPrimary,
                                    fontSize = 13.sp
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    if (showHidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    null,
                                    tint = ElectricIndigo,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            onClick = {
                                overflowMenuOpen = false
                                showHidden = !showHidden
                            }
                        )
                        HorizontalDivider(color = HairlineBorder)
                        DropdownMenuItem(
                            text = { Text("? File Browser Guide", color = TextPrimary, fontSize = 13.sp) },
                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.HelpOutline, null, tint = BadgeCpp, modifier = Modifier.size(18.dp)) },
                            onClick = {
                                overflowMenuOpen = false
                                onOpenGuide()
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Search bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Filter files in current folder…", fontSize = 13.sp, color = TextMuted) },
                leadingIcon = { Icon(Icons.Rounded.Search, null, tint = TextSecondary, modifier = Modifier.size(18.dp)) },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ElectricIndigo,
                    unfocusedBorderColor = HairlineBorder,
                    focusedContainerColor = ObsidianBg,
                    unfocusedContainerColor = ObsidianBg,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("breadcrumb_search_input")
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Horizontal Scrollable Breadcrumb Strip
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = ObsidianBg,
                border = BorderStroke(1.dp, HairlineBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(breadcrumbScroll)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    segments.forEachIndexed { idx, seg ->
                        val isLast = idx == segments.lastIndex
                        if (idx > 0) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = TextMuted,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (isLast) ElectricIndigo.copy(alpha = 0.22f) else SlateSurface,
                            modifier = Modifier
                                .clickable { currentRelDir = seg.relativeDir }
                                .testTag("breadcrumb_seg_${seg.label}")
                        ) {
                            Text(
                                text = if (idx == 0) "/ ${seg.label}" else seg.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isLast) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isLast) TextPrimary else TextSecondary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            // Quick SAF shortcut when at workspace root
            if (currentRelDir.isEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = ElectricIndigo.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, ElectricIndigo.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onDismiss()
                            onSelectSafDocument()
                        }
                        .testTag("breadcrumb_saf_shortcut")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.FolderOpen, null, tint = ElectricIndigo, modifier = Modifier.size(17.dp))
                        Text(
                            text = "Select document (SAF) — Import external file into workspace",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            val entries = entriesResult.getOrElse { emptyList() }
            if (entriesResult.isFailure) {
                Text(
                    text = entriesResult.exceptionOrNull()?.message ?: "Unable to read folder.",
                    color = AmberAccent,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(8.dp)
                )
            } else if (entries.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (searchQuery.isBlank()) "Empty folder" else "No files matching '$searchQuery'",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                    contentPadding = PaddingValues(bottom = 8.dp)
                ) {
                    items(entries, key = { it.relativePath }) { entry ->
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = ObsidianBg,
                            border = BorderStroke(1.dp, HairlineBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (entry.isDirectory) {
                                        currentRelDir = entry.relativePath
                                        searchQuery = ""
                                    } else {
                                        onDismiss()
                                        onOpenFile(entry.relativePath)
                                    }
                                }
                                .testTag("browser_entry_${entry.name}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (entry.isDirectory) {
                                    Icon(
                                        imageVector = Icons.Rounded.Folder,
                                        contentDescription = "Folder",
                                        tint = AmberAccent,
                                        modifier = Modifier.size(19.dp)
                                    )
                                } else {
                                    CompactFileTypeIcon(
                                        fileName = entry.name,
                                        language = entry.language,
                                        boxSize = 19.dp
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (entry.isDirectory) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (entry.isHidden) TextSecondary else TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (entry.isDirectory) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = TextMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else {
                                    Text(
                                        text = formatFileSizeShort(entry.sizeBytes),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    createDialogMode?.let { mode ->
        val isFile = mode == "file"
        AlertDialog(
            onDismissRequest = { createDialogMode = null },
            containerColor = SlateSurfaceContainer,
            title = {
                Text(
                    text = if (isFile) "New File" else "New Folder",
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            },
            text = {
                OutlinedTextField(
                    value = newNameInput,
                    onValueChange = { newNameInput = it },
                    singleLine = true,
                    label = { Text(if (isFile) "Filename (e.g. Utils.kt)" else "Folder name") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleaned = newNameInput.trim().trim('/')
                        if (cleaned.isNotEmpty() && !cleaned.contains("..")) {
                            val rel = if (currentRelDir.isEmpty()) cleaned else "$currentRelDir/$cleaned"
                            if (isFile) onCreateFile(rel) else onCreateFolder(rel)
                            refreshTick++
                            createDialogMode = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricIndigo)
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { createDialogMode = null }) { Text("Cancel") }
            }
        )
    }
}

private fun formatFileSizeShort(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> "${bytes / 1024L} KB"
    else -> "$bytes B"
}
