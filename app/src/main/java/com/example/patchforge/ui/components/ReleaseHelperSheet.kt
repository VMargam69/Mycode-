package com.example.patchforge.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.patchforge.release.GradleReleaseHelper
import com.example.patchforge.release.GradleReleaseInfo
import com.example.patchforge.release.GuardrailSeverity
import com.example.patchforge.release.KeystoreMetadata
import com.example.patchforge.release.ReleaseGuardrailCheck
import com.example.patchforge.release.VersionBumpPreview
import com.example.ui.theme.DiffAddedBg
import com.example.ui.theme.DiffFileLineBg
import com.example.ui.theme.JetBrainsMonoFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReleaseHelperSheet(
    releaseInfo: GradleReleaseInfo?,
    guardrails: List<ReleaseGuardrailCheck>,
    bumpPreview: VersionBumpPreview?,
    keystoreMetadata: KeystoreMetadata?,
    onDismiss: () -> Unit,
    onOpenGuide: () -> Unit = {},
    onRequestBumpPreview: (newVersionCode: Int, newVersionName: String) -> Unit,
    onConfirmBump: () -> Unit,
    onCancelBump: () -> Unit,
    onPickKeystore: (alias: String) -> Unit,
    onUpdateKeystoreAlias: (String) -> Unit,
    onRemoveKeystore: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var versionNameInput by remember(releaseInfo?.versionName) {
        mutableStateOf(GradleReleaseHelper.suggestNextVersionName(releaseInfo?.versionName))
    }
    var versionCodeInput by remember(releaseInfo?.versionCode) {
        mutableStateOf(((releaseInfo?.versionCode ?: 0) + 1).toString())
    }
    var keystoreAliasInput by remember(keystoreMetadata?.keyAlias) {
        mutableStateOf(keystoreMetadata?.keyAlias?.ifBlank { "upload" } ?: "upload")
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Play Store Release Helper",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                GuideHelpIconButton(
                    onClick = onOpenGuide,
                    testTag = "release_helper_guide_button"
                )
            }

            if (releaseInfo == null) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No app/build.gradle(.kts) found in this workspace.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                // Current Gradle Metadata Summary Card
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = releaseInfo.gradleFilePath,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        MetadataRow("applicationId", releaseInfo.applicationId ?: "—")
                        MetadataRow("versionCode", releaseInfo.versionCode?.toString() ?: "—")
                        MetadataRow("versionName", releaseInfo.versionName ?: "—")
                        MetadataRow("minSdk / targetSdk", "${releaseInfo.minSdk ?: "—"} / ${releaseInfo.targetSdk ?: "—"}")
                    }
                }

                // One-Tap Bump Version Controls
                Text(
                    text = "Surgical Version Bump",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = versionCodeInput,
                        onValueChange = { versionCodeInput = it.filter(Char::isDigit) },
                        label = { Text("versionCode") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(0.8f)
                            .testTag("bump_version_code_input")
                    )
                    OutlinedTextField(
                        value = versionNameInput,
                        onValueChange = { versionNameInput = it },
                        label = { Text("versionName") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1.2f)
                            .testTag("bump_version_name_input")
                    )
                }

                Button(
                    onClick = {
                        val nextCode = versionCodeInput.toIntOrNull() ?: ((releaseInfo.versionCode ?: 0) + 1)
                        onRequestBumpPreview(nextCode, versionNameInput.ifBlank { "1.0.1" })
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("preview_bump_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.TrendingUp, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Preview Version Bump Diff")
                }

                // Diff Preview Confirmation Card
                bumpPreview?.let { preview ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bump_diff_preview_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Preview Diff (${preview.gradleFilePath})",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            preview.changedLinesPreview.forEach { (oldL, newL) ->
                                Text(
                                    text = "- ${oldL.trim()}",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(DiffFileLineBg, RoundedCornerShape(4.dp))
                                        .padding(horizontal = 6.dp, vertical = 3.dp)
                                )
                                Text(
                                    text = "+ ${newL.trim()}",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(DiffAddedBg, RoundedCornerShape(4.dp))
                                        .padding(horizontal = 6.dp, vertical = 3.dp)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(onClick = onCancelBump) { Text("Cancel") }
                                Spacer(Modifier.width(8.dp))
                                Button(
                                    onClick = onConfirmBump,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.secondary,
                                        contentColor = MaterialTheme.colorScheme.onSecondary
                                    ),
                                    modifier = Modifier.testTag("confirm_bump_button")
                                ) {
                                    Text("Apply Bump")
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Pre-Release Guardrail Checklist
                Text(
                    text = "Pre-Release Guardrail Checklist",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.tertiary
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (check in guardrails) {
                        val (icon, tint, container) = when (check.severity) {
                            GuardrailSeverity.OK -> Triple(
                                Icons.Default.CheckCircle,
                                MaterialTheme.colorScheme.secondary,
                                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                            )
                            GuardrailSeverity.WARNING -> Triple(
                                Icons.Default.Warning,
                                MaterialTheme.colorScheme.tertiary,
                                MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
                            )
                            GuardrailSeverity.ERROR -> Triple(
                                Icons.Default.Error,
                                MaterialTheme.colorScheme.error,
                                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                            )
                        }
                        Surface(
                            color = container,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, tint.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
                                Column {
                                    Text(
                                        text = check.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = tint
                                    )
                                    Text(
                                        text = check.detail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Local Keystore Manager (App-Private Metadata, Never Logs Passwords)
            Text(
                text = "Local Keystore Manager (Stage 4 Ready)",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (keystoreMetadata != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = keystoreMetadata.fileName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Text(
                                    text = "Alias: ${keystoreMetadata.keyAlias.ifBlank { "(not set)" }} • Stored privately",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = onRemoveKeystore) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "Remove Keystore",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "Import your .jks or .keystore file into app-private storage. Passwords are never stored or logged.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = keystoreAliasInput,
                            onValueChange = { keystoreAliasInput = it },
                            label = { Text("Key Alias") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("keystore_alias_input")
                        )
                        if (keystoreMetadata != null) {
                            FilledTonalButton(
                                onClick = { onUpdateKeystoreAlias(keystoreAliasInput) },
                                modifier = Modifier.height(52.dp)
                            ) {
                                Text("Save")
                            }
                        }
                    }

                    FilledTonalButton(
                        onClick = { onPickKeystore(keystoreAliasInput) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("import_keystore_button")
                    ) {
                        Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (keystoreMetadata != null) "Replace .jks / .keystore" else "Import .jks / .keystore")
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun MetadataRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
