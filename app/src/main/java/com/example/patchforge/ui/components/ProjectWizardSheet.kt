package com.example.patchforge.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.patchforge.wizard.ProjectTemplate
import com.example.patchforge.wizard.ProjectWizardGenerator
import com.example.patchforge.wizard.ProjectWizardSpec

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectWizardSheet(
    onDismiss: () -> Unit,
    onCreateProject: (ProjectWizardSpec) -> Unit,
    onOpenGuide: () -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var appName by remember { mutableStateOf("NovaCompose") }
    var packageId by remember { mutableStateOf("com.patchforge.novacompose") }
    var minSdkText by remember { mutableStateOf("26") }
    var targetSdkText by remember { mutableStateOf("36") }
    var selectedTemplate by remember { mutableStateOf(ProjectTemplate.EMPTY_COMPOSE) }

    val pkgError = ProjectWizardGenerator.validatePackageId(packageId)
    val minSdkVal = minSdkText.toIntOrNull()?.coerceIn(24, 36)
    val targetSdkVal = targetSdkText.toIntOrNull()?.coerceIn(30, 36)
    val isValid = appName.isNotBlank() && pkgError == null && minSdkVal != null && targetSdkVal != null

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
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.AddBox, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "New Android Project Wizard",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "100% Offline • Kotlin + Jetpack Compose + Material 3",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                GuideHelpIconButton(onClick = onOpenGuide, testTag = "wizard_guide_button")
            }

            // Template Picker Cards
            ProjectTemplate.entries.forEach { tpl ->
                val active = selectedTemplate == tpl
                Surface(
                    onClick = { selectedTemplate = tpl },
                    color = if (active) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                    else MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wizard_template_${tpl.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tpl.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = tpl.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (active) {
                            Icon(
                                Icons.Default.CheckCircle,
                                contentDescription = "Selected",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = appName,
                onValueChange = { appName = it },
                label = { Text("App Name") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wizard_app_name_input")
            )

            OutlinedTextField(
                value = packageId,
                onValueChange = { packageId = it.lowercase() },
                label = { Text("Package ID (applicationId)") },
                isError = pkgError != null,
                supportingText = {
                    if (pkgError != null) Text(pkgError, color = MaterialTheme.colorScheme.error)
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wizard_package_id_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = minSdkText,
                    onValueChange = { minSdkText = it.filter(Char::isDigit).take(2) },
                    label = { Text("minSdk") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = targetSdkText,
                    onValueChange = { targetSdkText = it.filter(Char::isDigit).take(2) },
                    label = { Text("targetSdk") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Button(
                onClick = {
                    onCreateProject(
                        ProjectWizardSpec(
                            appName = appName.trim(),
                            packageId = packageId.trim(),
                            template = selectedTemplate,
                            minSdk = minSdkVal ?: 26,
                            targetSdk = targetSdkVal ?: 36
                        )
                    )
                },
                enabled = isValid,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wizard_create_project_button")
            ) {
                Icon(Icons.Default.AddBox, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Create Project Offline")
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
