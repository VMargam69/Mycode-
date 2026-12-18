package com.example.patchforge.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.patchforge.github.ci.PlayStoreAutoSignManager
import com.example.patchforge.github.sync.PlayStoreAutoSignUiState
import com.example.patchforge.guide.GuideLanguage
import com.example.patchforge.ui.i18n.IdeStrKey
import com.example.patchforge.ui.i18n.IdeUiStrings
import com.example.ui.theme.JetBrainsMonoFamily

@Composable
fun PlayStoreAutoSignDialog(
    repoOwner: String,
    repoName: String,
    defaultCommonName: String,
    autoSignState: PlayStoreAutoSignUiState,
    guideLanguage: GuideLanguage,
    onGenerateKeystore: (alias: String, storePass: String, keyPass: String, commonName: String) -> Unit,
    onPickImportKeystore: () -> Unit,
    onPickServiceAccountJson: () -> Unit,
    serviceAccountJsonText: String,
    onServiceAccountJsonChanged: (String) -> Unit,
    onSaveKeystoreBackup: () -> Unit,
    onUploadSecrets: (alias: String, storePass: String, keyPass: String, serviceAccountJson: String) -> Unit,
    onCopySecretValue: (secretName: String, value: String) -> Unit,
    onOpenGitHubSecretsPage: (String) -> Unit,
    onOpenPlayStoreGuide: () -> Unit = {},
    onDismiss: () -> Unit
) {
    var modeTab by remember { mutableIntStateOf(0) } // 0 = Generate, 1 = Import
    var keyAlias by remember { mutableStateOf("upload") }
    var storePassword by remember { mutableStateOf("") }
    var keyPassword by remember { mutableStateOf("") }
    var commonName by remember(defaultCommonName) {
        mutableStateOf(defaultCommonName.ifBlank { "CodeForge Developer" })
    }
    var showPasswords by remember { mutableStateOf(false) }

    val emerald = Color(0xFF10B981)
    val passwordsValid = storePassword.length >= 6 && keyPassword.length >= 6
    val canGenerate = keyAlias.isNotBlank() && passwordsValid &&
        !autoSignState.isGeneratingKeystore && !autoSignState.isUploadingSecrets
    val canUpload = autoSignState.hasKeystoreReady && keyAlias.isNotBlank() &&
        passwordsValid && !autoSignState.isUploadingSecrets && !autoSignState.isGeneratingKeystore

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier
            .navigationBarsPadding()
            .imePadding()
            .testTag("playstore_autosign_dialog"),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Key,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = IdeUiStrings.text(IdeStrKey.AUTOSIGN_TITLE, guideLanguage),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$repoOwner/$repoName",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFamily,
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
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Security Guarantee Strip
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = IdeUiStrings.text(IdeStrKey.AUTOSIGN_SECURITY_NOTE, guideLanguage),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                TextButton(
                    onClick = onOpenPlayStoreGuide,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("autosign_open_play_guide_button")
                ) {
                    Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(IdeUiStrings.text(IdeStrKey.PLAY_GUIDE_BTN_STEP_BY_STEP, guideLanguage))
                }

                // Mode Tabs: Generate New / Import Existing
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = modeTab == 0,
                        onClick = { modeTab = 0 },
                        label = { Text(IdeUiStrings.text(IdeStrKey.AUTOSIGN_TAB_GENERATE, guideLanguage)) },
                        modifier = Modifier.testTag("autosign_tab_generate")
                    )
                    FilterChip(
                        selected = modeTab == 1,
                        onClick = { modeTab = 1 },
                        label = { Text(IdeUiStrings.text(IdeStrKey.AUTOSIGN_TAB_IMPORT, guideLanguage)) },
                        modifier = Modifier.testTag("autosign_tab_import")
                    )
                }

                // Keystore Status Banner
                if (autoSignState.hasKeystoreReady) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = emerald.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, emerald.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = emerald,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = autoSignState.keystoreDisplayLabel.ifBlank {
                                    IdeUiStrings.text(IdeStrKey.AUTOSIGN_KEYSTORE_READY, guideLanguage)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = keyAlias,
                    onValueChange = { keyAlias = it },
                    singleLine = true,
                    label = { Text(IdeUiStrings.text(IdeStrKey.AUTOSIGN_ALIAS_LABEL, guideLanguage)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("autosign_alias_input")
                )

                val visualTransform = if (showPasswords) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                }

                OutlinedTextField(
                    value = storePassword,
                    onValueChange = { storePassword = it },
                    singleLine = true,
                    visualTransformation = visualTransform,
                    label = { Text(IdeUiStrings.text(IdeStrKey.AUTOSIGN_STORE_PASS_LABEL, guideLanguage)) },
                    trailingIcon = {
                        IconButton(onClick = { showPasswords = !showPasswords }) {
                            Icon(
                                imageVector = if (showPasswords) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Toggle password visibility"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("autosign_store_pass_input")
                )

                OutlinedTextField(
                    value = keyPassword,
                    onValueChange = { keyPassword = it },
                    singleLine = true,
                    visualTransformation = visualTransform,
                    label = { Text(IdeUiStrings.text(IdeStrKey.AUTOSIGN_KEY_PASS_LABEL, guideLanguage)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("autosign_key_pass_input")
                )

                if (modeTab == 0) {
                    OutlinedTextField(
                        value = commonName,
                        onValueChange = { commonName = it },
                        singleLine = true,
                        label = { Text(IdeUiStrings.text(IdeStrKey.AUTOSIGN_CN_LABEL, guideLanguage)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = {
                            val strong = PlayStoreAutoSignManager.generateStrongPassword(24)
                            storePassword = strong
                            keyPassword = strong
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("autosign_generate_password_button")
                    ) {
                        Icon(Icons.Rounded.Password, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(IdeUiStrings.text(IdeStrKey.AUTOSIGN_GENERATE_PASS_BTN, guideLanguage))
                    }
                    FilledTonalButton(
                        onClick = {
                            onGenerateKeystore(keyAlias.trim(), storePassword, keyPassword, commonName.trim())
                        },
                        enabled = canGenerate,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("autosign_generate_keystore_button")
                    ) {
                        if (autoSignState.isGeneratingKeystore) {
                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                        } else {
                            Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(IdeUiStrings.text(IdeStrKey.AUTOSIGN_GENERATE_KEY_BTN, guideLanguage))
                    }
                } else {
                    FilledTonalButton(
                        onClick = onPickImportKeystore,
                        enabled = !autoSignState.isUploadingSecrets,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("autosign_import_keystore_button")
                    ) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(IdeUiStrings.text(IdeStrKey.AUTOSIGN_IMPORT_KEY_BTN, guideLanguage))
                    }
                }

                if (autoSignState.hasKeystoreReady) {
                    OutlinedButton(
                        onClick = onSaveKeystoreBackup,
                        enabled = !autoSignState.isUploadingSecrets,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("autosign_backup_keystore_button")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(IdeUiStrings.text(IdeStrKey.AUTOSIGN_BACKUP_BTN, guideLanguage))
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Optional Play Service Account JSON
                OutlinedTextField(
                    value = serviceAccountJsonText,
                    onValueChange = onServiceAccountJsonChanged,
                    maxLines = 3,
                    label = { Text(IdeUiStrings.text(IdeStrKey.AUTOSIGN_SERVICE_ACCOUNT_LABEL, guideLanguage)) },
                    placeholder = { Text("{ \"type\": \"service_account\", ... }") },
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(
                    onClick = onPickServiceAccountJson,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(IdeUiStrings.text(IdeStrKey.AUTOSIGN_PICK_JSON_BTN, guideLanguage))
                }

                // Upload Secrets Button
                Button(
                    onClick = {
                        onUploadSecrets(
                            keyAlias.trim(),
                            storePassword,
                            keyPassword,
                            serviceAccountJsonText.trim()
                        )
                    },
                    enabled = canUpload,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("autosign_upload_secrets_button")
                ) {
                    if (autoSignState.isUploadingSecrets) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(IdeUiStrings.text(IdeStrKey.AUTOSIGN_UPLOADING, guideLanguage))
                    } else {
                        Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(IdeUiStrings.text(IdeStrKey.AUTOSIGN_UPLOAD_SECRETS_BTN, guideLanguage))
                    }
                }

                // Status / Error Feedback
                if (!autoSignState.statusMessage.isNullOrBlank()) {
                    Text(
                        text = autoSignState.statusMessage,
                        style = MaterialTheme.typography.labelSmall,
                        color = emerald
                    )
                }
                if (!autoSignState.errorMessage.isNullOrBlank()) {
                    Text(
                        text = autoSignState.errorMessage,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                // Per-secret upload results
                if (autoSignState.uploadResults.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        autoSignState.uploadResults.forEach { res ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (res.succeeded) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = if (res.succeeded) emerald else MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = if (res.succeeded) {
                                        "${res.secretName} (OK)"
                                    } else {
                                        "${res.secretName}: ${res.errorMessage ?: "HTTP ${res.httpCode}"}"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFamily,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                // Fallback Copy & Open GitHub Secrets Page when token lacks write permission
                if (autoSignState.permissionDenied) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = { onCopySecretValue(PlayStoreAutoSignManager.SECRET_KEY_ALIAS, keyAlias.trim()) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Alias", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onCopySecretValue(PlayStoreAutoSignManager.SECRET_STORE_PASSWORD, storePassword) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Pass", maxLines = 1)
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            onOpenGitHubSecretsPage(PlayStoreAutoSignManager.repositorySecretsUrl(repoOwner, repoName))
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("autosign_open_github_secrets_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(IdeUiStrings.text(IdeStrKey.AUTOSIGN_OPEN_SECRETS_PAGE, guideLanguage))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(IdeUiStrings.text(IdeStrKey.CLOSE, guideLanguage))
            }
        }
    )
}
