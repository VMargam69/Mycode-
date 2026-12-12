package com.example.patchforge.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.patchforge.release.BuildFeaturesConfig
import com.example.patchforge.release.BuildFeaturesGradleEditor

/**
 * Stage 8 App & Build Features UI:
 * - Edits `applicationId`, `namespace` (with strict Java/Android package validation)
 * - Java CI Version selector (`11`, `17`, `21`) persisted to `.patchforge-github.json`
 * - Toggles `viewBinding`, `dataBinding`, `multiDexEnabled`, and `Release Minify (R8)`
 * - Saves surgically with Atomic Undo
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BuildFeaturesSheet(
    gradleFilePath: String?,
    initialConfig: BuildFeaturesConfig,
    onDismiss: () -> Unit,
    onOpenGuide: () -> Unit,
    onSaveFeatures: (BuildFeaturesConfig) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var applicationId by remember(initialConfig) { mutableStateOf(initialConfig.applicationId) }
    var namespace by remember(initialConfig) { mutableStateOf(initialConfig.namespace) }
    var javaVersion by remember(initialConfig) { mutableIntStateOf(initialConfig.javaCiVersion) }
    var viewBinding by remember(initialConfig) { mutableStateOf(initialConfig.viewBinding) }
    var dataBinding by remember(initialConfig) { mutableStateOf(initialConfig.dataBinding) }
    var multiDex by remember(initialConfig) { mutableStateOf(initialConfig.multiDexEnabled) }
    var releaseMinify by remember(initialConfig) { mutableStateOf(initialConfig.releaseMinifyEnabled) }

    val appIdValid = applicationId.isBlank() || BuildFeaturesGradleEditor.isValidAndroidPackageName(applicationId)
    val nsValid = namespace.isBlank() || BuildFeaturesGradleEditor.isValidAndroidPackageName(namespace)
    val canSave = gradleFilePath != null && appIdValid && nsValid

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
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text(
                            text = "App & Build Features",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = gradleFilePath ?: "No app/build.gradle(.kts) found in workspace",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                GuideHelpIconButton(onClick = onOpenGuide, testTag = "build_features_guide_button")
            }

            // Package identifiers
            OutlinedTextField(
                value = applicationId,
                onValueChange = { applicationId = it.trim() },
                label = { Text("applicationId") },
                isError = !appIdValid,
                supportingText = {
                    if (!appIdValid) {
                        Text("Invalid package name — use reverse-domain format (e.g. com.company.myapp)")
                    } else {
                        Text("Unique Google Play package identifier")
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("build_features_appid_input")
            )

            OutlinedTextField(
                value = namespace,
                onValueChange = { namespace = it.trim() },
                label = { Text("namespace") },
                isError = !nsValid,
                supportingText = {
                    if (!nsValid) {
                        Text("Invalid namespace — use lowercase dot-separated segments (e.g. com.example.app)")
                    } else {
                        Text("Generated R & BuildConfig package namespace")
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("build_features_namespace_input")
            )

            // Java CI Version selector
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
                    Text(
                        text = "Java CI Version (GitHub Actions)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BuildFeaturesGradleEditor.ALLOWED_JAVA_VERSIONS.forEach { ver ->
                            FilterChip(
                                selected = javaVersion == ver,
                                onClick = { javaVersion = ver },
                                label = { Text("Java $ver") },
                                modifier = Modifier.testTag("build_features_java_$ver")
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Build Feature Checkboxes
            Text(
                text = "Gradle Build Features",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )

            FeatureCheckboxRow(
                title = "View Binding",
                subtitle = "buildFeatures { viewBinding = true }",
                checked = viewBinding,
                onCheckedChange = { viewBinding = it }
            )
            FeatureCheckboxRow(
                title = "Data Binding",
                subtitle = "buildFeatures { dataBinding = true }",
                checked = dataBinding,
                onCheckedChange = { dataBinding = it }
            )
            FeatureCheckboxRow(
                title = "MultiDex",
                subtitle = "defaultConfig { multiDexEnabled = true }",
                checked = multiDex,
                onCheckedChange = { multiDex = it }
            )
            FeatureCheckboxRow(
                title = "Release Minify (R8)",
                subtitle = "buildTypes { release { isMinifyEnabled = true } }",
                checked = releaseMinify,
                onCheckedChange = { releaseMinify = it }
            )

            Button(
                onClick = {
                    onSaveFeatures(
                        BuildFeaturesConfig(
                            applicationId = applicationId.trim(),
                            namespace = namespace.trim(),
                            javaCiVersion = javaVersion,
                            viewBinding = viewBinding,
                            dataBinding = dataBinding,
                            multiDexEnabled = multiDex,
                            releaseMinifyEnabled = releaseMinify
                        )
                    )
                },
                enabled = canSave,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("build_features_save_button")
            ) {
                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save Build Features (Atomic Undo)")
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun FeatureCheckboxRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = onCheckedChange)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
