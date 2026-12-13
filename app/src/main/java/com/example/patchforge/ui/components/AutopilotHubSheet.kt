package com.example.patchforge.ui.components

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.patchforge.autopilot.AuditSeverity
import com.example.patchforge.autopilot.AutopilotPipelineType
import com.example.patchforge.autopilot.AutopilotRunState
import com.example.patchforge.autopilot.AutopilotStepItem
import com.example.patchforge.autopilot.AutopilotStepStatus
import com.example.patchforge.autopilot.PlayStoreAuditReport
import com.example.patchforge.github.DefaultBuildMode
import com.example.patchforge.install.ApkInstallerHelper
import com.example.patchforge.workflows.InstalledWorkflowPack
import java.io.File

/**
 * Stage 7 1-Click Autopilot + Manual Control Hub:
 * 1. 📥 1-Click Import & Play Store Audit (6-Point Compliance Badges)
 * 2. 🤖 1-Click AI Patch (Paste -> Auto-Heal -> Apply All w/ Atomic Undo)
 * 3. 🚀 1-Click Test APK (Auto Builder -> Build Debug APK -> Install & Run)
 * 4. 🏪 1-Click Play Store Release (.aab) (Audit -> Bump versionCode -> Signed .aab -> 16 KB ELF Check -> Export)
 * Every pipeline exposes a collapsible ⚙️ Manual Control panel for full user override.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutopilotHubSheet(
    workspaceName: String,
    isOnline: Boolean,
    isLocalToolchainReady: Boolean,
    hasGitHubPat: Boolean,
    runState: AutopilotRunState,
    installedWorkflowPacks: List<InstalledWorkflowPack>,
    selectedWorkflowPackId: String?,
    onDismiss: () -> Unit,
    onOpenGuide: () -> Unit,
    onSelectWorkflowPack: (String?) -> Unit,
    onOpenWorkflowPacksSheet: () -> Unit,
    // Pipeline 1: Import & Audit
    onRunAuditCurrentWorkspace: () -> Unit,
    onImportGitHubAndAudit: (repoUrl: String, branch: String?) -> Unit,
    onImportZipAndAudit: () -> Unit,
    // Pipeline 2: 1-Click AI Patch
    onRunOneClickAiPatch: (rawText: String, autoHeal: Boolean, applyImmediately: Boolean) -> Unit,
    onOpenFullAiPatcher: () -> Unit,
    // Pipeline 3: 1-Click Test APK
    onRunOneClickTestApk: (builderOverride: DefaultBuildMode?) -> Unit,
    // Pipeline 4: 1-Click Play Store .aab
    onRunOneClickPlayStoreAab: (builderOverride: DefaultBuildMode?, autoBumpVersion: Boolean) -> Unit,
    onConfirmReleaseBumpAndBuild: (builderOverride: DefaultBuildMode?) -> Unit,
    // Artifact / Error actions
    onInstallApk: (String) -> Unit,
    onExportArtifact: (artifactPath: String, suggestedName: String) -> Unit,
    onCopyErrorForGemini: (String) -> Unit,
    // Stage 15: Guided 4-Step Test APK Wizard + Contextual Banner
    guideLanguage: com.example.patchforge.guide.GuideLanguage = com.example.patchforge.guide.GuideLanguage.BILINGUAL,
    showStepByStepTips: Boolean = true,
    dismissedGuideBanners: Set<String> = emptySet(),
    onDismissGuideBanner: (com.example.patchforge.guide.ContextualBannerId) -> Unit = {},
    onOpenGuidedTestApkWizard: () -> Unit = { onRunOneClickTestApk(null) }
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    // Expandable manual control toggles per pipeline
    var expandImportManual by remember { mutableStateOf(false) }
    var expandAiManual by remember { mutableStateOf(false) }
    var expandApkManual by remember { mutableStateOf(false) }
    var expandAabManual by remember { mutableStateOf(false) }

    // Manual override inputs
    var gitHubUrlInput by remember { mutableStateOf("") }
    var gitHubBranchInput by remember { mutableStateOf("") }
    var aiQuickPasteInput by remember { mutableStateOf("") }
    var aiAutoHealEnabled by remember { mutableStateOf(true) }
    var aiApplyImmediately by remember { mutableStateOf(true) }
    var apkBuilderOverride by remember { mutableStateOf<DefaultBuildMode?>(null) }
    var aabBuilderOverride by remember { mutableStateOf<DefaultBuildMode?>(null) }
    var aabAutoBumpEnabled by remember { mutableStateOf(true) }

    val enabledPacks = remember(installedWorkflowPacks) {
        installedWorkflowPacks.filter { it.enabled }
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
                    Icon(
                        imageVector = Icons.Default.Bolt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = "1-Click Autopilot Hub",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "$workspaceName • Auto + Manual Override",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                GuideHelpIconButton(
                    onClick = onOpenGuide,
                    testTag = "autopilot_guide_button"
                )
            }

            ContextualNextStepBanner(
                bannerId = com.example.patchforge.guide.ContextualBannerId.AUTOPILOT_HUB,
                guideLanguage = guideLanguage,
                showTipsEnabled = showStepByStepTips,
                dismissedBannerKeys = dismissedGuideBanners,
                onDismissBanner = onDismissGuideBanner,
                onOpenFullGuide = onOpenGuide
            )

            // Live Step Checklist Banner when a pipeline is running or finished
            if (runState.activePipeline != null && runState.steps.isNotEmpty()) {
                AutopilotLiveChecklistCard(
                    runState = runState,
                    onConfirmReleaseBump = { onConfirmReleaseBumpAndBuild(aabBuilderOverride) },
                    onInstallApk = onInstallApk,
                    onExportArtifact = onExportArtifact,
                    onCopyErrorForGemini = onCopyErrorForGemini
                )
            }

            // Pipeline 1: 1-Click Import & Play Store Audit
            AutopilotPipelineCard(
                icon = Icons.Default.Verified,
                title = "1. 📥 1-Click Import & Play Store Audit",
                subtitle = "Run 6-Point Google Play Store compliance check or import a fresh project.",
                primaryButtonLabel = "Audit Workspace Now",
                primaryTestTag = "autopilot_run_audit_button",
                manualExpanded = expandImportManual,
                onToggleManual = { expandImportManual = !expandImportManual },
                onPrimaryClick = onRunAuditCurrentWorkspace,
                manualContent = {
                    OutlinedTextField(
                        value = gitHubUrlInput,
                        onValueChange = { gitHubUrlInput = it },
                        label = { Text("GitHub Repo URL or owner/repo") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = gitHubBranchInput,
                        onValueChange = { gitHubBranchInput = it },
                        label = { Text("Branch (optional, default main)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                if (gitHubUrlInput.isNotBlank()) {
                                    onImportGitHubAndAudit(
                                        gitHubUrlInput.trim(),
                                        gitHubBranchInput.trim().ifBlank { null }
                                    )
                                }
                            },
                            enabled = isOnline && gitHubUrlInput.isNotBlank(),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (isOnline) "Import GitHub + Audit" else "Offline")
                        }
                        OutlinedButton(
                            onClick = onImportZipAndAudit,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.FolderZip, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Import ZIP + Audit")
                        }
                    }
                },
                extraFooter = {
                    runState.auditReport?.let { report ->
                        PlayStoreAuditBadgesSection(report = report)
                    }
                }
            )

            // Pipeline 2: 1-Click AI Patch
            AutopilotPipelineCard(
                icon = Icons.Default.AutoAwesome,
                title = "2. 🤖 1-Click AI Patch",
                subtitle = "Paste Gemini/AI response, auto-heal indent/fuzzy matches, and apply atomically.",
                primaryButtonLabel = if (aiQuickPasteInput.isNotBlank()) "Parse, Heal & Apply" else "Open AI Patcher",
                primaryTestTag = "autopilot_run_ai_patch_button",
                manualExpanded = expandAiManual,
                onToggleManual = { expandAiManual = !expandAiManual },
                onPrimaryClick = {
                    if (aiQuickPasteInput.isNotBlank()) {
                        onRunOneClickAiPatch(aiQuickPasteInput, aiAutoHealEnabled, aiApplyImmediately)
                    } else {
                        onOpenFullAiPatcher()
                    }
                },
                manualContent = {
                    OutlinedTextField(
                        value = aiQuickPasteInput,
                        onValueChange = { aiQuickPasteInput = it },
                        label = { Text("Paste Gemini / AI Code Blocks or Diff") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Auto-heal indent/fuzzy mismatches", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = aiAutoHealEnabled, onCheckedChange = { aiAutoHealEnabled = it })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Apply All immediately (1-tap Undo ready)", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = aiApplyImmediately, onCheckedChange = { aiApplyImmediately = it })
                    }
                    TextButton(onClick = onOpenFullAiPatcher) {
                        Text("Inspect chunks manually in full AI Patcher →")
                    }
                }
            )

            // Pipeline 3: 1-Click Test APK (Build + Install)
            AutopilotPipelineCard(
                icon = Icons.Default.RocketLaunch,
                title = "3. 🚀 1-Click Test APK (Build + Install)",
                subtitle = "Auto-picks ${if (isLocalToolchainReady) "Local Offline ARM64" else if (isOnline && hasGitHubPat) "GitHub Cloud CI" else "best available builder"} → app-debug.apk → Install & Run.",
                primaryButtonLabel = if (apkBuilderOverride == null) "Open 4-Step Test APK Wizard" else "Build & Install Test APK",
                primaryTestTag = "autopilot_run_test_apk_button",
                manualExpanded = expandApkManual,
                onToggleManual = { expandApkManual = !expandApkManual },
                onPrimaryClick = {
                    if (apkBuilderOverride == null) {
                        onOpenGuidedTestApkWizard()
                    } else {
                        onRunOneClickTestApk(apkBuilderOverride)
                    }
                },
                manualContent = {
                    BuilderOverrideSelector(
                        selected = apkBuilderOverride,
                        onSelect = { apkBuilderOverride = it }
                    )
                    CustomWorkflowPackSelectorRow(
                        enabledPacks = enabledPacks,
                        selectedPackId = selectedWorkflowPackId,
                        onSelectPack = onSelectWorkflowPack,
                        onManagePacks = onOpenWorkflowPacksSheet
                    )
                }
            )

            // Pipeline 4: 1-Click Play Store Release (.aab)
            AutopilotPipelineCard(
                icon = Icons.Default.Store,
                title = "4. 🏪 1-Click Play Store Release (.aab)",
                subtitle = "6-Point Audit → Bump versionCode + 1 → Signed .aab → 16 KB ELF Check → Export.",
                primaryButtonLabel = "Start Release .aab Pipeline",
                primaryTestTag = "autopilot_run_release_aab_button",
                manualExpanded = expandAabManual,
                onToggleManual = { expandAabManual = !expandAabManual },
                onPrimaryClick = { onRunOneClickPlayStoreAab(aabBuilderOverride, aabAutoBumpEnabled) },
                manualContent = {
                    BuilderOverrideSelector(
                        selected = aabBuilderOverride,
                        onSelect = { aabBuilderOverride = it }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Auto-bump versionCode + 1 before build", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = aabAutoBumpEnabled, onCheckedChange = { aabAutoBumpEnabled = it })
                    }
                    CustomWorkflowPackSelectorRow(
                        enabledPacks = enabledPacks,
                        selectedPackId = selectedWorkflowPackId,
                        onSelectPack = onSelectWorkflowPack,
                        onManagePacks = onOpenWorkflowPacksSheet
                    )
                }
            )

            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun AutopilotLiveChecklistCard(
    runState: AutopilotRunState,
    onConfirmReleaseBump: () -> Unit,
    onInstallApk: (String) -> Unit,
    onExportArtifact: (String, String) -> Unit,
    onCopyErrorForGemini: (String) -> Unit
) {
    val completedCount = runState.steps.count { it.status == AutopilotStepStatus.DONE }
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("autopilot_live_checklist_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = runState.activePipeline?.shortTitle ?: "Autopilot",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Step $completedCount/${runState.steps.size}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            runState.steps.forEach { step ->
                AutopilotStepRow(step)
            }

            runState.summaryMessage?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            if (runState.awaitingReleaseBumpConfirm) {
                Button(
                    onClick = onConfirmReleaseBump,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("autopilot_confirm_release_bump_button")
                ) {
                    Text("Confirm versionCode + 1 & Build Signed .aab")
                }
            }

            runState.readyArtifactPath?.let { path ->
                val f = File(path)
                if (f.exists()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (ApkInstallerHelper.isApkPath(path)) {
                            Button(
                                onClick = { onInstallApk(path) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary,
                                    contentColor = MaterialTheme.colorScheme.onSecondary
                                ),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Install & Run")
                            }
                        }
                        FilledTonalButton(
                            onClick = { onExportArtifact(path, f.name) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Export ${f.extension.uppercase()}")
                        }
                    }
                }
            }

            runState.errorSummary?.let { err ->
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        FilledTonalButton(
                            onClick = { onCopyErrorForGemini(err) },
                            modifier = Modifier.testTag("autopilot_copy_error_gemini_button")
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Copy Error for Gemini", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AutopilotStepRow(step: AutopilotStepItem) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        when (step.status) {
            AutopilotStepStatus.DONE -> Icon(
                Icons.Default.CheckCircle,
                contentDescription = "Done",
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(18.dp)
            )
            AutopilotStepStatus.RUNNING -> CircularProgressIndicator(
                strokeWidth = 2.dp,
                modifier = Modifier.size(16.dp)
            )
            AutopilotStepStatus.WARNING -> Icon(
                Icons.Default.Warning,
                contentDescription = "Warning",
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(18.dp)
            )
            AutopilotStepStatus.FAILED -> Icon(
                Icons.Default.Error,
                contentDescription = "Failed",
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(18.dp)
            )
            AutopilotStepStatus.PENDING -> Text(
                text = "${step.index}.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = step.label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (step.detail.isNotBlank()) {
                Text(
                    text = step.detail,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun AutopilotPipelineCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    primaryButtonLabel: String,
    primaryTestTag: String,
    manualExpanded: Boolean,
    onToggleManual: () -> Unit,
    onPrimaryClick: () -> Unit,
    manualContent: @Composable () -> Unit,
    extraFooter: (@Composable () -> Unit)? = null
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onPrimaryClick,
                    modifier = Modifier
                        .weight(1f)
                        .testTag(primaryTestTag)
                ) {
                    Text(primaryButtonLabel, style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(onClick = onToggleManual) {
                    Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Manual", style = MaterialTheme.typography.labelSmall)
                    Icon(
                        imageVector = if (manualExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            AnimatedVisibility(visible = manualExpanded) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    manualContent()
                }
            }

            extraFooter?.invoke()
        }
    }
}

@Composable
private fun PlayStoreAuditBadgesSection(report: PlayStoreAuditReport) {
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.padding(top = 4.dp)
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text(
            text = "6-Point Play Store Audit: ${report.passCount} Pass • ${report.warnCount} Warn • ${report.failCount} Fail",
            style = MaterialTheme.typography.labelMedium,
            color = if (report.isPlayStoreReady) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary
        )
        report.items.forEach { item ->
            val tint = when (item.severity) {
                AuditSeverity.PASS -> MaterialTheme.colorScheme.secondary
                AuditSeverity.WARN -> MaterialTheme.colorScheme.tertiary
                AuditSeverity.FAIL -> MaterialTheme.colorScheme.error
            }
            val badgeIcon = when (item.severity) {
                AuditSeverity.PASS -> Icons.Default.CheckCircle
                AuditSeverity.WARN -> Icons.Default.Warning
                AuditSeverity.FAIL -> Icons.Default.Error
            }
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(badgeIcon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
                Column {
                    Text(item.title, style = MaterialTheme.typography.labelMedium, color = tint)
                    Text(
                        item.detail,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun BuilderOverrideSelector(
    selected: DefaultBuildMode?,
    onSelect: (DefaultBuildMode?) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = "Builder Engine Override",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(
                selected = selected == null,
                onClick = { onSelect(null) },
                label = { Text("Auto") }
            )
            FilterChip(
                selected = selected == DefaultBuildMode.LOCAL,
                onClick = { onSelect(DefaultBuildMode.LOCAL) },
                label = { Text("Local Offline") }
            )
            FilterChip(
                selected = selected == DefaultBuildMode.GITHUB,
                onClick = { onSelect(DefaultBuildMode.GITHUB) },
                label = { Text("GitHub Cloud") }
            )
        }
    }
}

@Composable
internal fun CustomWorkflowPackSelectorRow(
    enabledPacks: List<InstalledWorkflowPack>,
    selectedPackId: String?,
    onSelectPack: (String?) -> Unit,
    onManagePacks: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Workflow Pack (${enabledPacks.size} enabled)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(onClick = onManagePacks) {
                Text("Manage Packs", style = MaterialTheme.typography.labelSmall)
            }
        }
        if (enabledPacks.isEmpty()) {
            Text(
                text = "Using built-in PatchForge Gradle/CI workflow. Load custom packs via Workflow Packs.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = selectedPackId == null,
                    onClick = { onSelectPack(null) },
                    label = { Text("Default CI") }
                )
                enabledPacks.take(3).forEach { pack ->
                    FilterChip(
                        selected = selectedPackId == pack.manifest.id,
                        onClick = { onSelectPack(pack.manifest.id) },
                        label = { Text(pack.manifest.name) }
                    )
                }
            }
        }
    }
}
