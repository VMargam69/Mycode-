package com.example.patchforge.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.patchforge.autopilot.guided.GuidedBuildStageStatus
import com.example.patchforge.autopilot.guided.GuidedTestApkState
import com.example.patchforge.autopilot.guided.GuidedWizardStep
import com.example.patchforge.guide.GuideLanguage
import com.example.patchforge.install.ApkInstallLaunchResult
import com.example.patchforge.install.ApkInstallerHelper
import com.example.ui.theme.JetBrainsMonoFamily
import java.io.File

private val EmeraldInstallColor = Color(0xFF10B981)

/**
 * Stage 15 — Ultra-Easy 4-Step Guided `1-Click Test APK` Wizard.
 * Walks any beginner cleanly through:
 * 1. Guided GitHub Login Check (Device Flow 8-char code OR 30-second PAT paste)
 * 2. Zero-Touch Private Repo Binding & Auto-Sync
 * 3. Live 5-Stage Plain-Language Build Tracker + Secret-Scrubbed `Copy Error for Gemini`
 * 4. Guided 1-Tap APK Install & Run (with pre-Settings Unknown Sources helper card)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuidedTestApkWizardSheet(
    state: GuidedTestApkState,
    isOnline: Boolean,
    guideLanguage: GuideLanguage,
    onSelectStep: (GuidedWizardStep) -> Unit,
    onStartDeviceFlowLogin: () -> Unit,
    onConnectGitHubPat: (String) -> Unit,
    onConfirmRepoAndStartBuild: (repoNameOrSlug: String, branch: String) -> Unit,
    onCancelBuild: () -> Unit,
    onRetryBuild: () -> Unit,
    onExportApk: (String) -> Unit,
    onInstallFeedback: (String) -> Unit,
    onOpenGuide: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var patInput by remember { mutableStateOf("") }
    var showPatGuide by remember { mutableStateOf(false) }
    var repoInput by remember(state.boundRepoFullName, state.suggestedRepoName) {
        mutableStateOf(
            state.boundRepoFullName.ifBlank { state.suggestedRepoName }
        )
    }
    var branchInput by remember(state.boundBranch) {
        mutableStateOf(state.boundBranch.ifBlank { "main" })
    }
    var showUnknownSourcesCard by remember(state.readyApkPath) {
        mutableStateOf(!ApkInstallerHelper.canInstallPackages(context))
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
                        imageVector = Icons.Default.RocketLaunch,
                        contentDescription = null,
                        tint = EmeraldInstallColor
                    )
                    Column {
                        Text(
                            text = when (guideLanguage) {
                                GuideLanguage.ODIA -> "1-Click Test APK ଗାଇଡ୍ (୪ଟି ସହଜ ଷ୍ଟେପ୍)"
                                GuideLanguage.ENGLISH -> "Guided 1-Click Test APK Wizard"
                                GuideLanguage.BILINGUAL -> "Guided 1-Click Test APK (୪ଟି ସହଜ ଷ୍ଟେପ୍)"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Step ${state.currentStep.stepNumber} of 4 • Zero-config Private Cloud APK Builder",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                GuideHelpIconButton(
                    onClick = onOpenGuide,
                    testTag = "guided_apk_wizard_guide_button"
                )
            }

            // 4-Step Progress Stepper
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("guided_apk_stepper"),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                GuidedWizardStep.entries.forEach { step ->
                    val isActive = step == state.currentStep
                    val isCompleted = step.stepNumber < state.currentStep.stepNumber ||
                        (step == GuidedWizardStep.STEP_4_INSTALL_RUN && !state.readyApkPath.isNullOrBlank())
                    val chipBg = when {
                        isActive -> MaterialTheme.colorScheme.primaryContainer
                        isCompleted -> EmeraldInstallColor.copy(alpha = 0.16f)
                        else -> MaterialTheme.colorScheme.surfaceContainerHigh
                    }
                    val borderColor = when {
                        isActive -> MaterialTheme.colorScheme.primary
                        isCompleted -> EmeraldInstallColor.copy(alpha = 0.65f)
                        else -> MaterialTheme.colorScheme.outlineVariant
                    }
                    Surface(
                        color = chipBg,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, borderColor),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onSelectStep(step) }
                            .testTag("guided_step_tab_${step.stepNumber}")
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (isCompleted && !isActive) "${step.stepNumber} OK" else "${step.stepNumber}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = when {
                                    isActive -> MaterialTheme.colorScheme.primary
                                    isCompleted -> EmeraldInstallColor
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                            Text(
                                text = when (guideLanguage) {
                                    GuideLanguage.ODIA -> step.shortLabelOdia
                                    else -> step.shortLabelEn
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (!isOnline) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = when (guideLanguage) {
                            GuideLanguage.ODIA -> "ଅଫଲାଇନ୍ ଅଛନ୍ତି: GitHub Actions କ୍ଲାଉଡ୍ APK ବିଲ୍ଡ ପାଇଁ ଇଣ୍ଟରନେଟ୍ ଅନ୍ କରନ୍ତୁ।"
                            GuideLanguage.ENGLISH -> "You are currently offline. Connect to the internet to run Cloud APK Builds."
                            GuideLanguage.BILINGUAL -> "ଇଣ୍ଟରନେଟ୍ ଅନ୍ କରନ୍ତୁ • Connect to the internet for Cloud APK Builds."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            state.statusHint?.takeIf { it.isNotBlank() }?.let { hint ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = hint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            when (state.currentStep) {
                GuidedWizardStep.STEP_1_GITHUB_LOGIN -> {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("guided_step_1_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = when (guideLanguage) {
                                    GuideLanguage.ODIA -> "Step 1: GitHub ରେ ଲଗ୍‌ଇନ୍ କରନ୍ତୁ"
                                    GuideLanguage.ENGLISH -> "Step 1: Sign in to GitHub"
                                    GuideLanguage.BILINGUAL -> "Step 1: GitHub ରେ ଲଗ୍‌ଇନ୍ କରନ୍ତୁ / Sign in to GitHub"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = when (guideLanguage) {
                                    GuideLanguage.ODIA -> "GitHub ମାଗଣା କ୍ଲାଉଡ୍ ସର୍ଭର୍‌ରେ ଆପଣଙ୍କ ଆପ୍‌ର APK ବନାଏ। ଥରେ ଲଗ୍‌ଇନ୍ କଲେ ଟୋକେନ୍ AES-256 ଏନକ୍ରିପ୍ଟ ହୋଇ ସୁରକ୍ଷିତ ରହେ।"
                                    GuideLanguage.ENGLISH -> "GitHub compiles your Android APK for free on cloud runners. Your token is stored with hardware-backed AES-256-GCM encryption."
                                    GuideLanguage.BILINGUAL -> "GitHub ମାଗଣା କ୍ଲାଉଡ୍‌ରେ APK ବନାଏ (AES-256 ସୁରକ୍ଷିତ) • Free cloud Android APK builds with encrypted login."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Button(
                                onClick = onStartDeviceFlowLogin,
                                enabled = isOnline && !state.isConnectingPat,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("guided_step1_device_flow_btn")
                            ) {
                                Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Sign in with GitHub (8-char Code)")
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            Text(
                                text = when (guideLanguage) {
                                    GuideLanguage.ODIA -> "କିମ୍ବା Personal Access Token (PAT) ପେଷ୍ଟ କରନ୍ତୁ:"
                                    GuideLanguage.ENGLISH -> "Or paste a Personal Access Token (PAT):"
                                    GuideLanguage.BILINGUAL -> "କିମ୍ବା PAT ପେଷ୍ଟ କରନ୍ତୁ / Or Paste Personal Access Token:"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            OutlinedTextField(
                                value = patInput,
                                onValueChange = { patInput = it },
                                label = { Text("ghp_... or github_pat_...") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("guided_step1_pat_input")
                            )

                            Button(
                                onClick = { onConnectGitHubPat(patInput.trim()) },
                                enabled = patInput.trim().length >= 10 && !state.isConnectingPat,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("guided_step1_connect_pat_btn")
                            ) {
                                if (state.isConnectingPat) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Verifying GitHub Token…")
                                } else {
                                    Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Save Encrypted PAT & Continue")
                                }
                            }

                            // Expandable 30-second Odia/English beginner PAT guide
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showPatGuide = !showPatGuide }
                                    .testTag("guided_step1_pat_guide_toggle")
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "30-Second PAT Guide (କିପରି PAT ବନାଇବେ?)",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Icon(
                                            imageVector = if (showPatGuide) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                            contentDescription = "Toggle PAT guide",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    if (showPatGuide) {
                                        Text(
                                            text = "1. GitHub.com → Settings → Developer settings → Personal access tokens → Tokens (classic) ଖୋଲନ୍ତୁ।\n" +
                                                "2. 'Generate new token (classic)' ଦବାନ୍ତୁ ଏବଂ 'repo' + 'workflow' ଦୁଇଟି ବକ୍ସ ଟିକ୍ କରନ୍ତୁ।\n" +
                                                "3. Generate କରି ghp_... ଟୋକେନ୍ କପି କରି ଉପରେ ପେଷ୍ଟ କରନ୍ତୁ (30 ସେକେଣ୍ଡରେ ସରିଯିବ!)।",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        OutlinedButton(
                                            onClick = {
                                                runCatching {
                                                    context.startActivity(
                                                        Intent(
                                                            Intent.ACTION_VIEW,
                                                            Uri.parse("https://github.com/settings/tokens/new?scopes=repo,workflow&description=CodeForge+IDE")
                                                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                    )
                                                }
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Open GitHub Token Page")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                GuidedWizardStep.STEP_2_REPO_BINDING -> {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("guided_step_2_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = when (guideLanguage) {
                                    GuideLanguage.ODIA -> "Step 2: Private Repo ଓ ଅଟୋ-Sync ନିଶ୍ଚିତ କରନ୍ତୁ"
                                    GuideLanguage.ENGLISH -> "Step 2: Zero-Touch Repo Binding & Auto-Sync"
                                    GuideLanguage.BILINGUAL -> "Step 2: Private Repo Binding & Auto-Sync (କୌଣସି YAML ଲେଖିବା ଦରକାର ନାହିଁ)"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (state.isBoundToRepo) {
                                    "Bound to ${state.boundRepoFullName}. Tap below to sync all code + PNG icons, refresh Java 21 / SDK 36 workflow, and build your APK."
                                } else {
                                    "CodeForge will auto-create a Private GitHub repository, sync your code & PNG icons, and generate .github/workflows/patchforge-android-build.yml (Java 21 + Gradle + SDK 36) automatically."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            OutlinedTextField(
                                value = repoInput,
                                onValueChange = { repoInput = it },
                                label = { Text(if (state.githubUsername != null) "Private Repo (or owner/repo)" else "owner/repo or private repo name") },
                                supportingText = {
                                    val previewSlug = if (repoInput.contains("/")) repoInput.trim()
                                    else "${state.githubUsername ?: "<your-github>"}/${repoInput.trim()}"
                                    Text("Target: $previewSlug (Private)")
                                },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("guided_step2_repo_input")
                            )

                            OutlinedTextField(
                                value = branchInput,
                                onValueChange = { branchInput = it },
                                label = { Text("Branch") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("guided_step2_branch_input")
                            )

                            Button(
                                onClick = {
                                    onConfirmRepoAndStartBuild(
                                        repoInput.trim().ifBlank { state.suggestedRepoName },
                                        branchInput.trim().ifBlank { "main" }
                                    )
                                },
                                enabled = isOnline && !state.isRunning,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EmeraldInstallColor,
                                    contentColor = Color.Black
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("guided_step2_start_build_btn")
                            ) {
                                Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (state.isBoundToRepo) "Sync Code & Build Test APK Now"
                                    else "Create Private Repo, Sync & Build APK",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                GuidedWizardStep.STEP_3_LIVE_BUILD -> {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("guided_step_3_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = when (guideLanguage) {
                                    GuideLanguage.ODIA -> "Step 3: ଲାଇଭ୍ ୫-ଷ୍ଟେଜ୍ APK ବିଲ୍ଡ ଟ୍ରାକର୍"
                                    GuideLanguage.ENGLISH -> "Step 3: Live 5-Stage Build Tracker"
                                    GuideLanguage.BILINGUAL -> "Step 3: Live 5-Stage Build Tracker (ଲାଇଭ୍ APK ବିଲ୍ଡ)"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            if (state.isRunning) {
                                LinearProgressIndicator(
                                    progress = { state.progressFraction.coerceIn(0.05f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(7.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .testTag("guided_step3_progress_bar")
                                )
                                if (state.liveJobStepLabel.isNotBlank()) {
                                    Text(
                                        text = "Live: ${state.liveJobStepLabel}",
                                        fontFamily = JetBrainsMonoFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            // 5-Stage Visual Checklist
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                state.stages.forEach { stage ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("guided_stage_${stage.id.order}"),
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .padding(top = 2.dp)
                                                .size(20.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            when (stage.status) {
                                                GuidedBuildStageStatus.DONE -> Icon(
                                                    imageVector = Icons.Default.CheckCircle,
                                                    contentDescription = "Done",
                                                    tint = EmeraldInstallColor,
                                                    modifier = Modifier.size(19.dp)
                                                )
                                                GuidedBuildStageStatus.RUNNING -> CircularProgressIndicator(
                                                    modifier = Modifier.size(17.dp),
                                                    strokeWidth = 2.2.dp
                                                )
                                                GuidedBuildStageStatus.FAILED -> Icon(
                                                    imageVector = Icons.Default.Error,
                                                    contentDescription = "Failed",
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(19.dp)
                                                )
                                                GuidedBuildStageStatus.PENDING -> Box(
                                                    modifier = Modifier
                                                        .size(10.dp)
                                                        .clip(CircleShape)
                                                        .background(MaterialTheme.colorScheme.outlineVariant)
                                                )
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${stage.id.order}. ${stage.id.displayTitle(guideLanguage)}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = if (stage.status == GuidedBuildStageStatus.RUNNING) FontWeight.Bold else FontWeight.Medium,
                                                color = when (stage.status) {
                                                    GuidedBuildStageStatus.FAILED -> MaterialTheme.colorScheme.error
                                                    GuidedBuildStageStatus.DONE -> EmeraldInstallColor
                                                    else -> MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                            Text(
                                                text = stage.liveNote?.takeIf { stage.status == GuidedBuildStageStatus.RUNNING }
                                                    ?: stage.id.displayDetail(guideLanguage),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }

                            // Action controls: Open on GitHub Actions + Cancel Build
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                state.actionsRunUrl?.let { url ->
                                    OutlinedButton(
                                        onClick = {
                                            runCatching {
                                                context.startActivity(
                                                    Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                )
                                            }
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("guided_step3_open_actions_btn")
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("GitHub Actions", maxLines = 1)
                                    }
                                }
                                if (state.isRunning) {
                                    OutlinedButton(
                                        onClick = onCancelBuild,
                                        enabled = !state.isCancelling,
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            contentColor = MaterialTheme.colorScheme.error
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("guided_step3_cancel_build_btn")
                                    ) {
                                        Icon(Icons.Default.Cancel, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (state.isCancelling) "Cancelling…" else "Cancel Build")
                                    }
                                }
                            }

                            // Plain-language Odia/English failure card + Secret-Scrubbed Copy Error for Gemini
                            state.extractedFailure?.let { failure ->
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("guided_step3_failure_card")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = when (guideLanguage) {
                                                GuideLanguage.ODIA -> failure.plainHint.titleOdia
                                                GuideLanguage.ENGLISH -> failure.plainHint.titleEn
                                                GuideLanguage.BILINGUAL -> "${failure.plainHint.titleOdia} • ${failure.plainHint.titleEn}"
                                            },
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                        Text(
                                            text = when (guideLanguage) {
                                                GuideLanguage.ODIA -> failure.plainHint.explanationOdia
                                                GuideLanguage.ENGLISH -> failure.plainHint.explanationEn
                                                GuideLanguage.BILINGUAL -> "${failure.plainHint.explanationOdia}\n${failure.plainHint.explanationEn}"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                        Surface(
                                            color = Color(0xFF0B0F17),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = failure.rootErrorLines.take(6).joinToString("\n"),
                                                fontFamily = JetBrainsMonoFamily,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFFFCA5A5),
                                                modifier = Modifier.padding(8.dp)
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Button(
                                                onClick = {
                                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                    clipboard?.setPrimaryClip(
                                                        ClipData.newPlainText("CodeForge Build Error", failure.geminiCopyBundle)
                                                    )
                                                    onInstallFeedback("Scrubbed build error copied! Paste into Gemini for an instant fix.")
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("guided_step3_copy_gemini_btn")
                                            ) {
                                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Copy Error for Gemini", maxLines = 1)
                                            }
                                            OutlinedButton(
                                                onClick = onRetryBuild,
                                                modifier = Modifier.testTag("guided_step3_retry_btn")
                                            ) {
                                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Retry")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                GuidedWizardStep.STEP_4_INSTALL_RUN -> {
                    val apkPath = state.readyApkPath
                    val apkFile = apkPath?.let { File(it) }
                    val apkExists = apkFile?.exists() == true

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, EmeraldInstallColor.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("guided_step_4_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = EmeraldInstallColor
                                )
                                Text(
                                    text = when (guideLanguage) {
                                        GuideLanguage.ODIA -> "Step 4: ଫୋନ୍‌ରେ APK ଇନ୍‌ଷ୍ଟଲ୍ ଓ ଚଳାନ୍ତୁ"
                                        GuideLanguage.ENGLISH -> "Step 4: Install & Run Verified APK"
                                        GuideLanguage.BILINGUAL -> "Step 4: Install & Run APK (ଇନ୍‌ଷ୍ଟଲ୍ ପାଇଁ ପ୍ରସ୍ତୁତ)"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            if (apkFile != null && apkFile.exists()) {
                                val sizeMb = String.format("%.2f MB", apkFile.length().toDouble() / (1024.0 * 1024.0))
                                Text(
                                    text = "${apkFile.name} • $sizeMb",
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = EmeraldInstallColor
                                )
                            } else {
                                Text(
                                    text = "No verified .apk artifact is ready yet. Complete Step 3 to build your app-debug.apk.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            // Friendly 2-line Odia/English Unknown Sources helper card BEFORE launching Android Settings
                            if (showUnknownSourcesCard) {
                                Surface(
                                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.48f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("guided_step4_unknown_sources_card")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "1. 'Allow from this source' ଅନ୍ କରନ୍ତୁ → 2. Back ଆସନ୍ତୁ → 3. ପୁଣି 'Install & Run APK' ଦବାନ୍ତୁ",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "1. Turn ON 'Allow from this source' → 2. Come back → 3. Tap 'Install & Run APK' again.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        OutlinedButton(
                                            onClick = {
                                                val res = ApkInstallerHelper.openUnknownSourcesSettings(context)
                                                if (res is ApkInstallLaunchResult.Error) {
                                                    onInstallFeedback(res.message)
                                                }
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("guided_step4_open_settings_btn")
                                        ) {
                                            Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Open 'Install unknown apps' Settings")
                                        }
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    if (!ApkInstallerHelper.canInstallPackages(context)) {
                                        showUnknownSourcesCard = true
                                        onInstallFeedback("First enable 'Allow from this source' using the helper card above, then tap Install again.")
                                        return@Button
                                    }
                                    showUnknownSourcesCard = false
                                    if (apkFile != null && apkExists) {
                                        when (val res = ApkInstallerHelper.installApk(context, apkFile)) {
                                            ApkInstallLaunchResult.InstallerOpened ->
                                                onInstallFeedback("Android APK Installer opened for ${apkFile.name}")
                                            ApkInstallLaunchResult.NeedsUnknownSourcesPermission -> {
                                                showUnknownSourcesCard = true
                                                onInstallFeedback("Enable 'Allow from this source', return, and tap Install & Run APK.")
                                            }
                                            is ApkInstallLaunchResult.Error ->
                                                onInstallFeedback(res.message)
                                        }
                                    }
                                },
                                enabled = apkExists,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EmeraldInstallColor,
                                    contentColor = Color.Black
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("guided_step4_install_apk_btn")
                            ) {
                                Icon(Icons.Default.InstallMobile, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Install & Run APK", fontWeight = FontWeight.Bold)
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (apkPath != null && apkExists) {
                                    OutlinedButton(
                                        onClick = { onExportApk(apkPath) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("guided_step4_export_apk_btn")
                                    ) {
                                        Icon(Icons.Default.SaveAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Export .apk")
                                    }
                                }
                                OutlinedButton(
                                    onClick = onRetryBuild,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("guided_step4_rebuild_btn")
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Rebuild APK")
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}
