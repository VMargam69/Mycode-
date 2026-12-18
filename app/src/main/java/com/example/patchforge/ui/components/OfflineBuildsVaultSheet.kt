package com.example.patchforge.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.patchforge.guide.GuideLanguage
import com.example.patchforge.plugin.toolchain.ToolchainManager
import com.example.patchforge.storage.OfflineBuildArtifact
import com.example.patchforge.ui.i18n.IdeStrKey
import com.example.patchforge.ui.i18n.IdeUiStrings
import com.example.ui.theme.JetBrainsMonoFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val VaultEmerald = Color(0xFF10B981)
private val VaultAmber = Color(0xFFF59E0B)

/**
 * Stage 23 Offline APK & AAB Builds Vault.
 * Material 3 full-screen sheet with zero raw emojis, `48.dp` min touch targets,
 * `navigationBarsPadding().imePadding()`, and 1-tap GitHub Releases APK download.
 */
@Composable
fun OfflineBuildsVaultSheet(
    artifacts: List<OfflineBuildArtifact>,
    connectedRepoFullName: String?,
    isOnline: Boolean,
    isDownloadingRelease: Boolean,
    downloadProgress: Float,
    downloadLabel: String,
    errorMessage: String?,
    guideLanguage: GuideLanguage,
    onDownloadLatestReleaseApk: () -> Unit,
    onInstallArtifact: (OfflineBuildArtifact) -> Unit,
    onSaveArtifactToPhone: (OfflineBuildArtifact) -> Unit,
    onShareArtifact: (OfflineBuildArtifact) -> Unit,
    onDeleteArtifact: (String) -> Unit,
    onOpenPlayStoreGuide: () -> Unit = {},
    onCheckArtifactCompliance: (OfflineBuildArtifact) -> Unit = {},
    onDismiss: () -> Unit
) {
    var pendingDeleteArtifact by remember { mutableStateOf<OfflineBuildArtifact?>(null) }
    val totalBytes = remember(artifacts) { artifacts.sumOf { it.sizeBytes } }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("offline_builds_vault_sheet"),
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
                                        imageVector = Icons.Rounded.Inventory2,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = IdeUiStrings.text(IdeStrKey.VAULT_TITLE, guideLanguage),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = IdeUiStrings.text(IdeStrKey.VAULT_SUBTITLE, guideLanguage),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        IconButton(
                            onClick = onOpenPlayStoreGuide,
                            modifier = Modifier.testTag("vault_open_play_guide_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VerifiedUser,
                                contentDescription = IdeUiStrings.text(IdeStrKey.PLAY_GUIDE_BTN_GUIDE, guideLanguage),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("offline_builds_vault_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = IdeUiStrings.text(IdeStrKey.CLOSE, guideLanguage),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    if (isDownloadingRelease) {
                        LinearProgressIndicator(
                            progress = { downloadProgress.coerceIn(0.05f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top summary KPI strip
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = IdeUiStrings.text(IdeStrKey.VAULT_SUMMARY_COUNT, guideLanguage),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = artifacts.size.toString(),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = IdeUiStrings.text(IdeStrKey.VAULT_SUMMARY_STORAGE, guideLanguage),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = ToolchainManager.formatBytes(totalBytes),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // 1-Tap Download Latest APK from GitHub Releases
            if (!connectedRepoFullName.isNullOrBlank()) {
                Button(
                    onClick = onDownloadLatestReleaseApk,
                    enabled = isOnline && !isDownloadingRelease,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("vault_download_latest_github_apk_button")
                ) {
                    if (isDownloadingRelease) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = downloadLabel.ifBlank {
                                IdeUiStrings.text(IdeStrKey.VAULT_DOWNLOADING, guideLanguage)
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = IdeUiStrings.text(IdeStrKey.VAULT_DOWNLOAD_LATEST_APK, guideLanguage),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            if (artifacts.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Inventory2,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = IdeUiStrings.text(IdeStrKey.VAULT_EMPTY_TITLE, guideLanguage),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = IdeUiStrings.text(IdeStrKey.VAULT_EMPTY_SUB, guideLanguage),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .testTag("offline_builds_vault_list"),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    items(artifacts, key = { it.id }) { artifact ->
                        OfflineBuildArtifactCard(
                            artifact = artifact,
                            guideLanguage = guideLanguage,
                            onInstall = { onInstallArtifact(artifact) },
                            onSaveToPhone = { onSaveArtifactToPhone(artifact) },
                            onShare = { onShareArtifact(artifact) },
                            onCheckCompliance = { onCheckArtifactCompliance(artifact) },
                            onDelete = { pendingDeleteArtifact = artifact }
                        )
                    }
                }
            }
        }
    }

    pendingDeleteArtifact?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteArtifact = null },
            icon = {
                Icon(Icons.Rounded.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
            },
            title = { Text(IdeUiStrings.text(IdeStrKey.VAULT_DELETE_TITLE, guideLanguage)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = target.fileName,
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = JetBrainsMonoFamily,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = IdeUiStrings.text(IdeStrKey.VAULT_DELETE_BODY, guideLanguage),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDeleteArtifact = null
                        onDeleteArtifact(target.id)
                    },
                    modifier = Modifier.testTag("vault_delete_confirm_button")
                ) {
                    Text(IdeUiStrings.text(IdeStrKey.VAULT_BTN_DELETE, guideLanguage))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteArtifact = null }) {
                    Text(IdeUiStrings.text(IdeStrKey.CANCEL, guideLanguage))
                }
            }
        )
    }
}

@Composable
private fun OfflineBuildArtifactCard(
    artifact: OfflineBuildArtifact,
    guideLanguage: GuideLanguage,
    onInstall: () -> Unit,
    onSaveToPhone: () -> Unit,
    onShare: () -> Unit,
    onCheckCompliance: () -> Unit,
    onDelete: () -> Unit
) {
    val isApk = artifact.format.equals("apk", ignoreCase = true)
    val dateLabel = remember(artifact.createdAtMs) {
        SimpleDateFormat("MMM d, h:mm a", Locale.US).format(Date(artifact.createdAtMs))
    }
    val sourceLabel = if (guideLanguage == GuideLanguage.ODIA) {
        artifact.source.labelOdia
    } else {
        artifact.source.labelEn
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vault_artifact_card_${artifact.format}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isApk) Icons.Rounded.Android else Icons.Rounded.FolderZip,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = artifact.fileName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${artifact.projectName} • ${ToolchainManager.formatBytes(artifact.sizeBytes)} • $dateLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Metadata Badges Row
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VaultPill(
                    text = artifact.format.uppercase(Locale.US),
                    tint = MaterialTheme.colorScheme.primary
                )
                VaultPill(
                    text = sourceLabel,
                    tint = MaterialTheme.colorScheme.secondary
                )
                if (artifact.is16KbAligned == true) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = VaultEmerald.copy(alpha = 0.14f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = VaultEmerald,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = IdeUiStrings.text(IdeStrKey.VAULT_BADGE_16KB_OK, guideLanguage),
                                style = MaterialTheme.typography.labelSmall,
                                color = VaultEmerald,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                } else if (artifact.is16KbAligned == false) {
                    VaultPill(
                        text = IdeUiStrings.text(IdeStrKey.VAULT_BADGE_16KB_WARN, guideLanguage),
                        tint = VaultAmber
                    )
                }
                if (artifact.sha256Short.isNotBlank()) {
                    Text(
                        text = "#${artifact.sha256Short}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Actions Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isApk) {
                    FilledTonalButton(
                        onClick = onInstall,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("vault_install_button"),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Icon(Icons.Rounded.InstallMobile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = IdeUiStrings.text(IdeStrKey.VAULT_BTN_INSTALL, guideLanguage),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1
                        )
                    }
                }
                OutlinedButton(
                    onClick = onSaveToPhone,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("vault_save_to_phone_button"),
                    contentPadding = PaddingValues(horizontal = 8.dp)
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = IdeUiStrings.text(IdeStrKey.VAULT_BTN_SAVE_TO_PHONE, guideLanguage),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onCheckCompliance,
                    modifier = Modifier.testTag("vault_check_compliance_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = IdeUiStrings.text(
                            if (isApk) IdeStrKey.PLAY_GUIDE_BTN_CHECK_APK else IdeStrKey.PLAY_GUIDE_BTN_CHECK_AAB,
                            guideLanguage
                        ),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(
                    onClick = onShare,
                    modifier = Modifier.testTag("vault_share_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = IdeUiStrings.text(IdeStrKey.VAULT_BTN_SHARE, guideLanguage),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("vault_delete_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = IdeUiStrings.text(IdeStrKey.VAULT_BTN_DELETE, guideLanguage),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun VaultPill(text: String, tint: Color) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = tint.copy(alpha = 0.14f)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}
