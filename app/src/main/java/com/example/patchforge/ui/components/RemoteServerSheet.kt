package com.example.patchforge.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.automirrored.rounded.NoteAdd
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.patchforge.remote.RemoteFileEntry
import com.example.patchforge.remote.RemoteProtocol
import com.example.patchforge.remote.RemoteServerProfile
import com.example.patchforge.remote.RemoteServerUiState
import com.example.patchforge.remote.RemoteServerValidation
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.BadgeCpp
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.ElectricIndigo
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceContainer
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale

/**
 * Native FTP / FTPS / SFTP Remote Server Manager & Directory Browser in Deep Obsidian Material 3.
 * - Passwords, SSH private keys, and passphrases are saved exclusively in hardware-backed AES-256-GCM SecureTokenStore.
 * - Opens remote text/code files directly inside Sora Editor with 1-tap direct server save.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemoteServerSheet(
    state: RemoteServerUiState,
    localWorkspaceFiles: List<String>,
    onSaveProfile: (
        existingId: String?,
        name: String,
        protocol: RemoteProtocol,
        host: String,
        port: Int,
        username: String,
        remoteRootPath: String,
        usePrivateKey: Boolean,
        password: String?,
        privateKeyPem: String?,
        passphrase: String?
    ) -> Unit,
    onDeleteProfile: (String) -> Unit,
    onConnectProfile: (String) -> Unit,
    onDisconnect: () -> Unit,
    onBrowseDirectory: (String) -> Unit,
    onOpenRemoteFile: (RemoteFileEntry) -> Unit,
    onCreateRemoteFile: (String) -> Unit,
    onCreateRemoteFolder: (String) -> Unit,
    onUploadLocalFile: (String) -> Unit,
    onDeleteRemoteEntry: (RemoteFileEntry) -> Unit,
    onCopyErrorForGemini: (String) -> Unit,
    onOpenHelpGuide: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showAddProfileDialog by remember { mutableStateOf(false) }
    var editingProfile by remember { mutableStateOf<RemoteServerProfile?>(null) }
    var showNewFileDialog by remember { mutableStateOf(false) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var showUploadPickerDialog by remember { mutableStateOf(false) }
    var pendingDeleteEntry by remember { mutableStateOf<RemoteFileEntry?>(null) }
    var pendingDeleteProfile by remember { mutableStateOf<RemoteServerProfile?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SlateSurface,
        contentColor = TextPrimary,
        modifier = Modifier.testTag("remote_server_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 460.dp, max = 670.dp)
                .padding(horizontal = 14.dp)
                .padding(bottom = 14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (state.activeProfile != null) {
                    IconButton(
                        onClick = onDisconnect,
                        modifier = Modifier.testTag("remote_server_back_profiles_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to saved servers",
                            tint = TextSecondary
                        )
                    }
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Dns,
                        contentDescription = null,
                        tint = BadgeCpp,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.activeProfile?.let { "${it.name} (${it.protocol.label})" }
                            ?: "Remote FTP / FTPS / SFTP",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = state.activeProfile?.let { "${it.username}@${it.host}:${it.port}" }
                            ?: "Edit server files directly in Sora Editor • AES-256-GCM credentials",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (state.activeProfile == null) {
                    IconButton(
                        onClick = {
                            editingProfile = null
                            showAddProfileDialog = true
                        },
                        modifier = Modifier.testTag("remote_server_add_profile_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Add server profile",
                            tint = EmeraldAccent
                        )
                    }
                } else {
                    IconButton(
                        onClick = { onBrowseDirectory(state.currentRemotePath) },
                        modifier = Modifier.testTag("remote_server_refresh_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh remote folder",
                            tint = BadgeCpp
                        )
                    }
                }

                IconButton(
                    onClick = onOpenHelpGuide,
                    modifier = Modifier.testTag("remote_server_help_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                        contentDescription = "Remote FTP/SFTP step-by-step guide",
                        tint = BadgeCpp
                    )
                }
            }

            if (state.isLoading || state.isSavingRemoteFile) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    color = ElectricIndigo,
                    trackColor = ObsidianBg
                )
            }

            state.errorMessage?.let { err ->
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = CrimsonError.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, CrimsonError.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = err,
                            style = MaterialTheme.typography.labelSmall,
                            color = CrimsonError,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { onCopyErrorForGemini(err) },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text("Copy", fontSize = 11.sp, color = AmberAccent)
                        }
                    }
                }
            }

            state.statusMessage?.let { status ->
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = EmeraldAccent.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, EmeraldAccent.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = status,
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldAccent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            val active = state.activeProfile
            if (active == null) {
                // Saved Server Profiles List
                if (state.profiles.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ObsidianBg,
                        border = BorderStroke(1.dp, HairlineBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = EmeraldAccent,
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                text = "No Remote Servers Saved",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = TextPrimary
                            )
                            Text(
                                text = "Add an SFTP (SSH), FTPS (TLS), or FTP profile to browse server folders, edit files directly in Sora Editor, and save straight back to your server.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Button(
                                onClick = {
                                    editingProfile = null
                                    showAddProfileDialog = true
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricIndigo),
                                modifier = Modifier.testTag("remote_server_empty_add_btn")
                            ) {
                                Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Add Server Profile", fontSize = 13.sp)
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(state.profiles, key = { it.id }) { profile ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ObsidianBg,
                                border = BorderStroke(1.dp, HairlineBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onConnectProfile(profile.id) }
                                    .testTag("remote_profile_card_${profile.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = when (profile.protocol) {
                                            RemoteProtocol.SFTP -> EmeraldAccent.copy(alpha = 0.16f)
                                            RemoteProtocol.FTPS -> BadgeCpp.copy(alpha = 0.16f)
                                            RemoteProtocol.FTP -> AmberAccent.copy(alpha = 0.16f)
                                        }
                                    ) {
                                        Text(
                                            text = profile.protocol.label,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = when (profile.protocol) {
                                                RemoteProtocol.SFTP -> EmeraldAccent
                                                RemoteProtocol.FTPS -> BadgeCpp
                                                RemoteProtocol.FTP -> AmberAccent
                                            },
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = profile.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${profile.username}@${profile.host}:${profile.port}${profile.remoteRootPath}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary,
                                            fontFamily = FontFamily.Monospace,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (profile.usePrivateKey) {
                                                if (profile.hasSavedSecret) "SSH Key (AES-256 encrypted)" else "SSH Key missing"
                                            } else {
                                                if (profile.hasSavedSecret) "Password (AES-256 encrypted)" else "No password saved"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 10.sp,
                                            color = if (profile.hasSavedSecret) EmeraldAccent else AmberAccent
                                        )
                                    }
                                    TextButton(
                                        onClick = {
                                            editingProfile = profile
                                            showAddProfileDialog = true
                                        },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text("Edit", fontSize = 11.sp, color = BadgeCpp)
                                    }
                                    IconButton(
                                        onClick = { pendingDeleteProfile = profile },
                                        modifier = Modifier.testTag("remote_profile_delete_${profile.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Delete server profile",
                                            tint = CrimsonError,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Connected Remote Directory Browser
                // Breadcrumbs bar
                val pathSegments = remember(state.currentRemotePath) {
                    val norm = RemoteServerValidation.normalizeRemotePath(state.currentRemotePath)
                    if (norm == "/") emptyList() else norm.trimStart('/').split('/')
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = state.currentRemotePath == "/",
                        onClick = { onBrowseDirectory("/") },
                        label = { Text("/", fontSize = 11.sp, fontFamily = FontFamily.Monospace) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricIndigo.copy(alpha = 0.25f),
                            selectedLabelColor = TextPrimary
                        )
                    )
                    var accum = ""
                    pathSegments.forEachIndexed { idx, seg ->
                        accum = "$accum/$seg"
                        val target = accum
                        FilterChip(
                            selected = idx == pathSegments.lastIndex,
                            onClick = { onBrowseDirectory(target) },
                            label = { Text(seg, fontSize = 11.sp, fontFamily = FontFamily.Monospace) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricIndigo.copy(alpha = 0.25f),
                                selectedLabelColor = TextPrimary
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Remote Folder Action Bar: New File, New Folder, Upload Local File
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = { showNewFileDialog = true },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("remote_new_file_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.NoteAdd, null, tint = EmeraldAccent, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("New File", fontSize = 11.sp, color = TextPrimary)
                    }
                    OutlinedButton(
                        onClick = { showNewFolderDialog = true },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("remote_new_folder_btn")
                    ) {
                        Icon(Icons.Rounded.CreateNewFolder, null, tint = AmberAccent, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("New Folder", fontSize = 11.sp, color = TextPrimary)
                    }
                    OutlinedButton(
                        onClick = { showUploadPickerDialog = true },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("remote_upload_local_btn")
                    ) {
                        Icon(Icons.Rounded.CloudUpload, null, tint = BadgeCpp, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Upload Local", fontSize = 11.sp, color = TextPrimary)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = HairlineBorder)
                Spacer(modifier = Modifier.height(6.dp))

                // Directory Listing
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (state.currentRemotePath != "/") {
                        item(key = "__parent__") {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = ObsidianBg,
                                border = BorderStroke(1.dp, HairlineBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onBrowseDirectory(RemoteServerValidation.parentRemotePath(state.currentRemotePath))
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Rounded.Folder, null, tint = AmberAccent, modifier = Modifier.size(18.dp))
                                    Text(".. (Parent Directory)", fontSize = 12.sp, color = TextSecondary, fontFamily = FontFamily.Monospace)
                                }
                            }
                        }
                    }

                    if (state.entries.isEmpty() && !state.isLoading) {
                        item(key = "__empty__") {
                            Text(
                                text = "This remote directory is empty.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted,
                                modifier = Modifier.padding(vertical = 16.dp, horizontal = 8.dp)
                            )
                        }
                    } else {
                        items(state.entries, key = { it.fullPath }) { entry ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = ObsidianBg,
                                border = BorderStroke(1.dp, HairlineBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (entry.isDirectory) {
                                            onBrowseDirectory(entry.fullPath)
                                        } else {
                                            onOpenRemoteFile(entry)
                                        }
                                    }
                                    .testTag("remote_entry_${entry.name}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (entry.isDirectory) Icons.Rounded.Folder else Icons.AutoMirrored.Rounded.InsertDriveFile,
                                        contentDescription = null,
                                        tint = if (entry.isDirectory) AmberAccent else BadgeCpp,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = entry.name,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            color = TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (!entry.isDirectory) {
                                            Text(
                                                text = formatRemoteSize(entry.sizeBytes),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontSize = 10.sp,
                                                color = TextMuted
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { pendingDeleteEntry = entry },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Delete ${entry.name}",
                                            tint = CrimsonError.copy(alpha = 0.85f),
                                            modifier = Modifier.size(17.dp)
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

    if (showAddProfileDialog) {
        RemoteProfileEditorDialog(
            initial = editingProfile,
            onSave = { name, proto, host, port, user, root, useKey, pwd, pem, pass ->
                onSaveProfile(editingProfile?.id, name, proto, host, port, user, root, useKey, pwd, pem, pass)
                showAddProfileDialog = false
            },
            onDismiss = { showAddProfileDialog = false }
        )
    }

    if (showNewFileDialog) {
        SimpleRemoteNameDialog(
            title = "Create Remote File",
            label = "File name (e.g. index.html)",
            confirmLabel = "Create & Open",
            onConfirm = {
                onCreateRemoteFile(it)
                showNewFileDialog = false
            },
            onDismiss = { showNewFileDialog = false }
        )
    }

    if (showNewFolderDialog) {
        SimpleRemoteNameDialog(
            title = "Create Remote Folder",
            label = "Folder name",
            confirmLabel = "Create Folder",
            onConfirm = {
                onCreateRemoteFolder(it)
                showNewFolderDialog = false
            },
            onDismiss = { showNewFolderDialog = false }
        )
    }

    if (showUploadPickerDialog) {
        AlertDialog(
            onDismissRequest = { showUploadPickerDialog = false },
            containerColor = SlateSurfaceContainer,
            title = { Text("Upload Workspace File", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = {
                if (localWorkspaceFiles.isEmpty()) {
                    Text("No files in local workspace yet.", color = TextSecondary, fontSize = 13.sp)
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 300.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(localWorkspaceFiles.take(120), key = { it }) { relPath ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = ObsidianBg,
                                border = BorderStroke(1.dp, HairlineBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onUploadLocalFile(relPath)
                                        showUploadPickerDialog = false
                                    }
                            ) {
                                Text(
                                    text = relPath,
                                    fontSize = 12.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = TextPrimary,
                                    modifier = Modifier.padding(10.dp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showUploadPickerDialog = false }) { Text("Close") }
            }
        )
    }

    pendingDeleteEntry?.let { entry ->
        AlertDialog(
            onDismissRequest = { pendingDeleteEntry = null },
            containerColor = SlateSurfaceContainer,
            title = { Text("Delete Remote ${if (entry.isDirectory) "Folder" else "File"}?", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Text(
                    text = "Permanently delete '${entry.fullPath}' on the remote server? This cannot be undone.",
                    color = TextSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteRemoteEntry(entry)
                        pendingDeleteEntry = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonError)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteEntry = null }) { Text("Cancel") }
            }
        )
    }

    pendingDeleteProfile?.let { profile ->
        AlertDialog(
            onDismissRequest = { pendingDeleteProfile = null },
            containerColor = SlateSurfaceContainer,
            title = { Text("Remove Server Profile?", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Text(
                    text = "Delete '${profile.name}' and wipe its encrypted credentials from Android Keystore?",
                    color = TextSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteProfile(profile.id)
                        pendingDeleteProfile = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonError)
                ) { Text("Remove") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteProfile = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun RemoteProfileEditorDialog(
    initial: RemoteServerProfile?,
    onSave: (
        name: String,
        protocol: RemoteProtocol,
        host: String,
        port: Int,
        username: String,
        remoteRootPath: String,
        usePrivateKey: Boolean,
        password: String?,
        privateKeyPem: String?,
        passphrase: String?
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var protocol by remember { mutableStateOf(initial?.protocol ?: RemoteProtocol.SFTP) }
    var host by remember { mutableStateOf(initial?.host ?: "") }
    var portText by remember { mutableStateOf((initial?.port ?: protocol.defaultPort).toString()) }
    var username by remember { mutableStateOf(initial?.username ?: "") }
    var rootPath by remember { mutableStateOf(initial?.remoteRootPath ?: "/") }
    var usePrivateKey by remember { mutableStateOf(initial?.usePrivateKey ?: false) }
    var password by remember { mutableStateOf("") }
    var privateKeyPem by remember { mutableStateOf("") }
    var passphrase by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = ElectricIndigo,
        unfocusedBorderColor = HairlineBorder,
        focusedContainerColor = ObsidianBg,
        unfocusedContainerColor = ObsidianBg,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SlateSurfaceContainer,
        title = {
            Text(
                text = if (initial == null) "Add Remote Server" else "Edit Remote Server",
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RemoteProtocol.entries.forEach { p ->
                        FilterChip(
                            selected = protocol == p,
                            onClick = {
                                protocol = p
                                if (portText == "21" || portText == "22" || portText.isBlank()) {
                                    portText = p.defaultPort.toString()
                                }
                                if (p != RemoteProtocol.SFTP) usePrivateKey = false
                            },
                            label = { Text(p.label, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricIndigo.copy(alpha = 0.28f),
                                selectedLabelColor = TextPrimary
                            )
                        )
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Display Name", fontSize = 12.sp) },
                    placeholder = { Text("Production VPS", fontSize = 12.sp) },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth().testTag("remote_form_name")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = host,
                        onValueChange = { host = it },
                        label = { Text("Host / IP", fontSize = 12.sp) },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.weight(1f).testTag("remote_form_host")
                    )
                    OutlinedTextField(
                        value = portText,
                        onValueChange = { portText = it.filter { ch -> ch.isDigit() }.take(5) },
                        label = { Text("Port", fontSize = 12.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = fieldColors,
                        modifier = Modifier.width(84.dp).testTag("remote_form_port")
                    )
                }

                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Username", fontSize = 12.sp) },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth().testTag("remote_form_username")
                )

                if (protocol == RemoteProtocol.SFTP) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = !usePrivateKey,
                            onClick = { usePrivateKey = false },
                            label = { Text("Password", fontSize = 11.sp) }
                        )
                        FilterChip(
                            selected = usePrivateKey,
                            onClick = { usePrivateKey = true },
                            leadingIcon = { Icon(Icons.Rounded.VpnKey, null, modifier = Modifier.size(14.dp)) },
                            label = { Text("SSH Key (PEM)", fontSize = 11.sp) }
                        )
                    }
                }

                if (protocol == RemoteProtocol.SFTP && usePrivateKey) {
                    OutlinedTextField(
                        value = privateKeyPem,
                        onValueChange = { privateKeyPem = it },
                        label = {
                            Text(
                                if (initial?.hasSavedSecret == true) "SSH Private Key (leave blank to keep)" else "SSH Private Key (PEM)",
                                fontSize = 11.sp
                            )
                        },
                        maxLines = 4,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth().testTag("remote_form_ssh_key")
                    )
                    OutlinedTextField(
                        value = passphrase,
                        onValueChange = { passphrase = it },
                        label = { Text("Key Passphrase (optional)", fontSize = 11.sp) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = {
                            Text(
                                if (initial?.hasSavedSecret == true) "Password (leave blank to keep)" else "Password",
                                fontSize = 12.sp
                            )
                        },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth().testTag("remote_form_password")
                    )
                }

                OutlinedTextField(
                    value = rootPath,
                    onValueChange = { rootPath = it },
                    label = { Text("Initial Remote Path", fontSize = 12.sp) },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Credentials are encrypted via hardware-backed AES-256-GCM (Android Keystore) and never written in plaintext.",
                    fontSize = 10.sp,
                    color = EmeraldAccent
                )

                validationError?.let {
                    Text(it, color = CrimsonError, fontSize = 11.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val port = portText.toIntOrNull() ?: -1
                    val err = RemoteServerValidation.validateProfileInput(
                        name = name,
                        host = host,
                        port = port,
                        username = username,
                        remoteRootPath = rootPath
                    )
                    if (err != null) {
                        validationError = err
                    } else {
                        onSave(
                            name.trim(),
                            protocol,
                            host.trim(),
                            port,
                            username.trim(),
                            RemoteServerValidation.normalizeRemotePath(rootPath),
                            usePrivateKey,
                            password.takeIf { it.isNotEmpty() },
                            privateKeyPem.takeIf { it.isNotBlank() },
                            passphrase.takeIf { it.isNotEmpty() }
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricIndigo),
                modifier = Modifier.testTag("remote_form_save_btn")
            ) {
                Text("Save Profile", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun SimpleRemoteNameDialog(
    title: String,
    label: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var input by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SlateSurfaceContainer,
        title = { Text(title, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                label = { Text(label, fontSize = 12.sp) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    val clean = input.trim()
                    if (clean.isNotEmpty()) onConfirm(clean)
                },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricIndigo)
            ) { Text(confirmLabel) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private fun formatRemoteSize(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
    return String.format(Locale.US, "%.2f MB", kb / 1024.0)
}
