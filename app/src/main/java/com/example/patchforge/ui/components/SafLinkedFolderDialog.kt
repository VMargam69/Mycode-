package com.example.patchforge.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.patchforge.guide.GuideLanguage
import com.example.patchforge.storage.SafLinkedFolderUiState
import com.example.patchforge.ui.i18n.IdeStrKey
import com.example.patchforge.ui.i18n.IdeUiStrings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SafLinkedFolderDialog(
    projectName: String,
    uiState: SafLinkedFolderUiState,
    guideLanguage: GuideLanguage,
    onLinkOrChangeFolder: () -> Unit,
    onToggleAutoMirror: (Boolean) -> Unit,
    onSyncNow: () -> Unit,
    onUnlink: () -> Unit,
    onDismiss: () -> Unit
) {
    val binding = uiState.binding
    val isLinked = binding != null
    val emerald = Color(0xFF10B981)
    val lastSyncedLabel = remember(binding?.lastSyncedAtMs) {
        val ts = binding?.lastSyncedAtMs ?: 0L
        if (ts > 0L) {
            SimpleDateFormat("MMM d, HH:mm:ss", Locale.getDefault()).format(Date(ts))
        } else {
            null
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.FolderCopy,
                    contentDescription = null,
                    tint = if (isLinked) emerald else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = IdeUiStrings.text(IdeStrKey.SAF_DIALOG_TITLE, guideLanguage),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = projectName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = IdeUiStrings.text(IdeStrKey.SAF_DIALOG_EXPLANATION, guideLanguage),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (isLinked) emerald.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (isLinked) Icons.Rounded.CheckCircle else Icons.Rounded.FolderOpen,
                                contentDescription = null,
                                tint = if (isLinked) emerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (binding != null) {
                                    "${IdeUiStrings.text(IdeStrKey.SAF_STATUS_LINKED, guideLanguage)}: ${binding.displayName}"
                                } else {
                                    IdeUiStrings.text(IdeStrKey.SAF_STATUS_NOT_LINKED, guideLanguage)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isLinked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("saf_linked_folder_status")
                            )
                        }
                        if (binding != null) {
                            val metaLine = buildString {
                                append("${binding.lastSyncedFileCount} files")
                                if (lastSyncedLabel != null) {
                                    append(" • $lastSyncedLabel")
                                }
                            }
                            Text(
                                text = metaLine,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!uiState.statusMessage.isNullOrBlank()) {
                            Text(
                                text = uiState.statusMessage,
                                style = MaterialTheme.typography.labelSmall,
                                color = emerald
                            )
                        }
                        if (!uiState.errorMessage.isNullOrBlank()) {
                            Text(
                                text = uiState.errorMessage,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                if (binding != null) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 10.dp)
                        ) {
                            Text(
                                text = IdeUiStrings.text(IdeStrKey.SAF_AUTO_MIRROR_TITLE, guideLanguage),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = IdeUiStrings.text(IdeStrKey.SAF_AUTO_MIRROR_SUB, guideLanguage),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = binding.autoMirrorOnSave,
                            onCheckedChange = onToggleAutoMirror,
                            modifier = Modifier.testTag("saf_auto_mirror_switch")
                        )
                    }

                    FilledTonalButton(
                        onClick = onSyncNow,
                        enabled = !uiState.isSyncing,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("saf_sync_now_button")
                    ) {
                        if (uiState.isSyncing) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(IdeUiStrings.text(IdeStrKey.SAF_SYNCING_LABEL, guideLanguage))
                        } else {
                            Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(IdeUiStrings.text(IdeStrKey.SAF_SYNC_NOW_BTN, guideLanguage))
                        }
                    }
                }

                Button(
                    onClick = onLinkOrChangeFolder,
                    enabled = !uiState.isSyncing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("saf_link_folder_button")
                ) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = IdeUiStrings.text(
                            if (isLinked) IdeStrKey.SAF_CHANGE_FOLDER_BTN else IdeStrKey.SAF_LINK_FOLDER_BTN,
                            guideLanguage
                        )
                    )
                }

                if (isLinked) {
                    Text(
                        text = IdeUiStrings.text(IdeStrKey.SAF_UNLINK_HINT, guideLanguage),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(
                        onClick = onUnlink,
                        enabled = !uiState.isSyncing,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("saf_unlink_folder_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LinkOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = IdeUiStrings.text(IdeStrKey.SAF_UNLINK_BTN, guideLanguage),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("saf_dialog_close_button")
            ) {
                Text(IdeUiStrings.text(IdeStrKey.CLOSE, guideLanguage))
            }
        }
    )
}
