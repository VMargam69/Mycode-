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
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.patchforge.github.DefaultBuildMode
import com.example.patchforge.github.ProjectGitHubConfig
import com.example.patchforge.guide.ContextualBannerId
import com.example.patchforge.guide.ErrorSourceType
import com.example.patchforge.guide.GuideLanguage
import com.example.patchforge.install.ApkInstallerHelper
import com.example.patchforge.plugin.BuildType
import com.example.patchforge.plugin.directbuild.DirectBuildEligibilityResult
import com.example.patchforge.plugin.directbuild.DirectBuildTarget
import com.example.patchforge.plugin.local.BuildConsoleState
import com.example.patchforge.plugin.local.BuildHistoryEntry
import com.example.patchforge.plugin.local.OfflineGradlePreflightReport
import com.example.patchforge.plugin.toolchain.ToolchainManager
import com.example.patchforge.release.GradleReleaseInfo
import com.example.patchforge.ui.i18n.IdeStrKey
import com.example.patchforge.ui.i18n.IdeUiStrings
import com.example.patchforge.workflows.InstalledWorkflowPack
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Stage 5–7 Pro Build Dashboard:
 * - Build Details Card (Mode, Repo/Workspace, Branch, Variant, Format, SDKs, Version, Java 17)
 * - Custom Workflow Pack Selector + Live Step Progress Bar (`Step X/Y: ...`) + Show Logs + Stop Build
 * - 1-Tap GitHub Auto-CI Sync & Build or Local Offline Build + Plain-Language Error Helper
 * - Persistent Build History List with 1-tap Install APK & Export Artifact
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProBuildDashboardSheet(
    workspaceName: String,
    isOnline: Boolean,
    projectGitHubConfig: ProjectGitHubConfig,
    selectedBuildType: BuildType,
    releaseInfo: GradleReleaseInfo?,
    consoleState: BuildConsoleState,
    buildHistory: List<BuildHistoryEntry>,
    guideLanguage: GuideLanguage = GuideLanguage.BILINGUAL,
    installedWorkflowPacks: List<InstalledWorkflowPack> = emptyList(),
    selectedWorkflowPackId: String? = null,
    onDismiss: () -> Unit,
    onOpenGuide: () -> Unit = {},
    onSelectWorkflowPack: (String?) -> Unit = {},
    onOpenWorkflowPacks: () -> Unit = {},
    onCopyErrorForGemini: () -> Unit = {},
    onUpdateProjectGitHubConfig: (ProjectGitHubConfig) -> Unit,
    onSelectBuildType: (BuildType) -> Unit,
    onRunLocalBuild: () -> Unit,
    onRunAutoGitHubCiBuild: () -> Unit,
    onStopBuild: () -> Unit,
    onShowLogs: () -> Unit,
    onOpenPluginStudio: () -> Unit,
    onOpenBuildFeatures: () -> Unit = {},
    onOpenGitHubActionsUrl: (String) -> Unit = {},
    onExportArtifact: (artifactPath: String, suggestedName: String) -> Unit,
    onInstallApk: (artifactPath: String) -> Unit,
    showStepByStepTips: Boolean = true,
    dismissedGuideBanners: Set<String> = emptySet(),
    onDismissGuideBanner: (ContextualBannerId) -> Unit = {},
    directBuildEligibility: DirectBuildEligibilityResult? = null,
    isJdk17Ready: Boolean = false,
    isAndroidSdkReady: Boolean = false,
    isBundletoolReady: Boolean = false,
    hasKeystoreConfigured: Boolean = false,
    onOpenDirectBuildGuide: () -> Unit = {},
    onRunDirectBuild: (target: DirectBuildTarget, storePassword: String?, keyPassword: String?) -> Unit = { _, _, _ -> },
    vaultArtifactCount: Int = 0,
    isJdk21Ready: Boolean = false,
    offlinePreflightReport: OfflineGradlePreflightReport? = null,
    onOpenOfflineBuildsVault: () -> Unit = {},
    onOpenPlayStoreGuide: () -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val formatLabel = if (selectedBuildType == BuildType.RELEASE_AAB) ".aab" else ".apk"
    val variantLabel = if (selectedBuildType == BuildType.DEBUG_APK) "debug" else "release"
    var pendingSignedDirectTarget by remember { mutableStateOf<DirectBuildTarget?>(null) }
    var directStorePass by remember { mutableStateOf("") }
    var directKeyPass by remember { mutableStateOf("") }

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
                    Icon(Icons.Default.Build, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text(
                            text = "Pro Build Dashboard",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isOnline) "Hybrid Mode • Online + Offline Ready" else "Offline Mode • Local ARM64 Builder Active",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    GuideHelpIconButton(
                        onClick = onOpenGuide,
                        testTag = "pro_build_dashboard_guide_button"
                    )
                    FilledTonalButton(
                        onClick = onShowLogs,
                        modifier = Modifier.testTag("dashboard_show_logs_button")
                    ) {
                        Icon(Icons.Default.Terminal, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Logs", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            ContextualNextStepBanner(
                bannerId = ContextualBannerId.PRO_BUILD_DASHBOARD,
                guideLanguage = guideLanguage,
                showTipsEnabled = showStepByStepTips,
                dismissedBannerKeys = dismissedGuideBanners,
                onDismissBanner = onDismissGuideBanner,
                onOpenFullGuide = onOpenGuide
            )

            // Build Details Card
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pro_build_details_card")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Build Details",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "Java ${projectGitHubConfig.javaVersion} • ${projectGitHubConfig.defaultBuildMode.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    DetailRow(
                        "Workspace / Repo",
                        projectGitHubConfig.repoFullName.ifBlank { workspaceName }
                    )
                    DetailRow("Branch • Variant • Format", "${projectGitHubConfig.branch} • $variantLabel • $formatLabel")
                    DetailRow(
                        "SDK Targets",
                        "compileSdk ${projectGitHubConfig.compileSdk} • minSdk ${releaseInfo?.minSdk ?: projectGitHubConfig.minSdk} • targetSdk ${releaseInfo?.targetSdk ?: projectGitHubConfig.targetSdk}"
                    )
                    DetailRow(
                        "App Version",
                        "${releaseInfo?.versionName ?: "1.0.0"} (code ${releaseInfo?.versionCode ?: 1})"
                    )
                }
            }

            // Stage 17: Ultra-Lightweight Direct Gradle-less Offline APK / Play Store .aab Card
            DirectFastOfflineBuildCard(
                eligibility = directBuildEligibility,
                guideLanguage = guideLanguage,
                isOnline = isOnline,
                isBuildRunning = consoleState.isRunning,
                isJdk17Ready = isJdk17Ready,
                isAndroidSdkReady = isAndroidSdkReady,
                isBundletoolReady = isBundletoolReady,
                selectedBuildType = selectedBuildType,
                onOpenGuide = onOpenDirectBuildGuide,
                onOpenToolchainSetup = onOpenPluginStudio,
                onBuildOfflineApk = {
                    if (selectedBuildType == BuildType.RELEASE_APK && hasKeystoreConfigured) {
                        directStorePass = ""
                        directKeyPass = ""
                        pendingSignedDirectTarget = DirectBuildTarget.DIRECT_RELEASE_APK
                    } else {
                        val target = if (selectedBuildType == BuildType.RELEASE_APK) {
                            DirectBuildTarget.DIRECT_RELEASE_APK
                        } else {
                            DirectBuildTarget.DIRECT_DEBUG_APK
                        }
                        onRunDirectBuild(target, null, null)
                    }
                },
                onBuildPlayStoreAab = {
                    if (hasKeystoreConfigured) {
                        directStorePass = ""
                        directKeyPass = ""
                        pendingSignedDirectTarget = DirectBuildTarget.DIRECT_PLAY_AAB
                    } else {
                        onRunDirectBuild(DirectBuildTarget.DIRECT_PLAY_AAB, null, null)
                    }
                },
                onUseCloudFallback = {
                    onUpdateProjectGitHubConfig(projectGitHubConfig.copy(defaultBuildMode = DefaultBuildMode.GITHUB))
                    onRunAutoGitHubCiBuild()
                },
                onUseGradleFallback = {
                    onUpdateProjectGitHubConfig(projectGitHubConfig.copy(defaultBuildMode = DefaultBuildMode.LOCAL))
                    onRunLocalBuild()
                }
            )

            // Format / Build Type Selector + Auto-Create Private Repo Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                BuildType.entries.forEach { bt ->
                    FilterChip(
                        selected = selectedBuildType == bt,
                        onClick = {
                            onSelectBuildType(bt)
                            onUpdateProjectGitHubConfig(
                                projectGitHubConfig.copy(
                                    format = if (bt == BuildType.RELEASE_AAB) "aab" else "apk",
                                    variant = if (bt == BuildType.DEBUG_APK) "debug" else "release"
                                )
                            )
                        },
                        label = { Text(bt.label, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("dashboard_build_type_${bt.name}")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Auto-Create Private GitHub Repo & Workflow",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Generates .github/workflows/patchforge-android-build.yml and syncs files before dispatch.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = projectGitHubConfig.autoCreatePrivateRepo,
                    onCheckedChange = { checked ->
                        onUpdateProjectGitHubConfig(projectGitHubConfig.copy(autoCreatePrivateRepo = checked))
                    }
                )
            }

            // Stage 7: Selectable Custom Workflow Packs
            CustomWorkflowPackSelectorRow(
                enabledPacks = installedWorkflowPacks.filter { it.enabled },
                selectedPackId = selectedWorkflowPackId,
                onSelectPack = onSelectWorkflowPack,
                onManagePacks = onOpenWorkflowPacks
            )

            // Live Step Progress Card
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(
                    1.dp,
                    if (consoleState.isRunning) MaterialTheme.colorScheme.secondary
                    else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_step_progress_card")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val stepFraction = if (consoleState.stepTotal > 0) {
                        (consoleState.stepCurrent.toFloat() / consoleState.stepTotal.toFloat()).coerceIn(0f, 1f)
                    } else 0f

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (consoleState.isRunning) {
                                "Step ${consoleState.stepCurrent}/${consoleState.stepTotal}: ${consoleState.currentStage}"
                            } else {
                                consoleState.currentStage
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (consoleState.isRunning) {
                            Text(
                                text = "${(stepFraction * 100).toInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }

                    LinearProgressIndicator(
                        progress = { if (consoleState.isRunning || consoleState.lastResult?.success == true) stepFraction else 0f },
                        modifier = Modifier.fillMaxWidth(),
                        color = if (consoleState.lastResult?.success == false && !consoleState.isRunning) {
                            MaterialTheme.colorScheme.error
                        } else MaterialTheme.colorScheme.secondary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (consoleState.isRunning) {
                            Button(
                                onClick = onStopBuild,
                                enabled = !consoleState.isCancelling,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.error
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("dashboard_stop_build_button")
                            ) {
                                Icon(Icons.Default.Cancel, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (consoleState.isCancelling) "Cancelling…" else "Stop Build")
                            }
                        } else {
                            Button(
                                onClick = {
                                    onUpdateProjectGitHubConfig(projectGitHubConfig.copy(defaultBuildMode = DefaultBuildMode.GITHUB))
                                    onRunAutoGitHubCiBuild()
                                },
                                enabled = isOnline,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("dashboard_github_auto_build_button")
                            ) {
                                Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isOnline) "1-Tap GitHub CI" else "Offline")
                            }
                            FilledTonalButton(
                                onClick = {
                                    onUpdateProjectGitHubConfig(projectGitHubConfig.copy(defaultBuildMode = DefaultBuildMode.LOCAL))
                                    onRunLocalBuild()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("dashboard_local_build_button")
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Local Offline")
                            }
                        }
                    }

                    val latestApkPath = consoleState.lastResult?.outputArtifactPath
                        ?.takeIf { ApkInstallerHelper.isApkPath(it) && File(it).exists() }
                    if (latestApkPath != null && !consoleState.isRunning) {
                        Button(
                            onClick = { onInstallApk(latestApkPath) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("dashboard_install_latest_apk_button")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("▶ Install & Run Built APK", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    val failedResult = consoleState.lastResult?.takeIf { !it.success && !consoleState.isRunning }
                    if (failedResult != null) {
                        PlainLanguageErrorHelperBanner(
                            sourceType = ErrorSourceType.BUILD,
                            rawErrorText = failedResult.summaryMessage,
                            guideLanguage = guideLanguage,
                            onCopyErrorForGemini = onCopyErrorForGemini,
                            testTag = "dashboard_copy_error_gemini_button"
                        )
                    }

                    val activeRunRepo = consoleState.activeGitHubRepo
                    val activeRunId = consoleState.activeGitHubRunId
                    if (!activeRunRepo.isNullOrBlank() && activeRunId != null) {
                        val runUrl = com.example.patchforge.github.GitHubCiManager.buildActionsRunWebUrl(activeRunRepo, activeRunId)
                        FilledTonalButton(
                            onClick = { onOpenGitHubActionsUrl(runUrl) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("dashboard_open_github_actions_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open on GitHub Actions (Run #$activeRunId)", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onOpenBuildFeatures,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("dashboard_open_build_features_button")
                        ) {
                            Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Build Features", style = MaterialTheme.typography.labelSmall)
                        }
                        FilledTonalButton(
                            onClick = onOpenPluginStudio,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Toolchains & PAT", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    // Stage 23 & 24: Offline Builds Vault + Play Store Guide & Check shortcuts
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onOpenOfflineBuildsVault,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("dashboard_open_offline_vault_button")
                        ) {
                            Icon(Icons.Default.Inventory2, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (vaultArtifactCount > 0) {
                                    "${IdeUiStrings.text(IdeStrKey.MENU_OFFLINE_BUILDS_VAULT, guideLanguage)} ($vaultArtifactCount)"
                                } else {
                                    IdeUiStrings.text(IdeStrKey.MENU_OFFLINE_BUILDS_VAULT, guideLanguage)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        FilledTonalButton(
                            onClick = onOpenPlayStoreGuide,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("dashboard_open_play_guide_button")
                        ) {
                            Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = IdeUiStrings.text(IdeStrKey.PLAY_GUIDE_BTN_GUIDE, guideLanguage),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (offlinePreflightReport != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("dashboard_preflight_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = if (offlinePreflightReport.canAttemptLocalGradle) {
                                            Icons.Default.CheckCircle
                                        } else {
                                            Icons.Default.Warning
                                        },
                                        contentDescription = null,
                                        tint = if (offlinePreflightReport.canAttemptLocalGradle) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.error
                                        },
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = IdeUiStrings.text(IdeStrKey.PREFLIGHT_TITLE, guideLanguage),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Text(
                                    text = "Free: ${offlinePreflightReport.freeStorageMb} MB • RAM: ${offlinePreflightReport.availableRamMb} MB • JDK 21: ${if (isJdk21Ready) "OK" else "Missing"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                offlinePreflightReport.warnings.take(2).forEach { warn ->
                                    Text(
                                        text = warn,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Build History List
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Default.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Text(
                    text = "Build History (${buildHistory.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (buildHistory.isEmpty()) {
                Text(
                    text = "No builds recorded for this workspace yet. Run Local Offline or 1-Tap GitHub CI above.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                buildHistory.take(10).forEach { entry ->
                    BuildHistoryRowCard(
                        entry = entry,
                        onExportArtifact = onExportArtifact,
                        onInstallApk = onInstallApk
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    val signingTarget = pendingSignedDirectTarget
    if (signingTarget != null) {
        AlertDialog(
            onDismissRequest = {
                directStorePass = ""
                directKeyPass = ""
                pendingSignedDirectTarget = null
            },
            icon = {
                Icon(
                    Icons.Default.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = {
                Text(
                    text = IdeUiStrings.text(IdeStrKey.DIRECT_BUILD_PASS_DIALOG_TITLE, guideLanguage),
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = IdeUiStrings.subtitle(IdeStrKey.DIRECT_BUILD_PASS_DIALOG_BODY, guideLanguage),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = directStorePass,
                        onValueChange = { directStorePass = it },
                        label = { Text(IdeUiStrings.text(IdeStrKey.DIRECT_BUILD_STORE_PASS, guideLanguage)) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("direct_build_store_pass_input")
                    )
                    OutlinedTextField(
                        value = directKeyPass,
                        onValueChange = { directKeyPass = it },
                        label = { Text(IdeUiStrings.text(IdeStrKey.DIRECT_BUILD_KEY_PASS, guideLanguage)) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("direct_build_key_pass_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val sp = directStorePass
                        val kp = directKeyPass.ifBlank { directStorePass }
                        directStorePass = ""
                        directKeyPass = ""
                        pendingSignedDirectTarget = null
                        onRunDirectBuild(signingTarget, sp, kp)
                    },
                    enabled = directStorePass.isNotBlank(),
                    modifier = Modifier.testTag("direct_build_confirm_sign_button")
                ) {
                    Text(IdeUiStrings.text(IdeStrKey.DIRECT_BUILD_START_SIGN, guideLanguage))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        directStorePass = ""
                        directKeyPass = ""
                        pendingSignedDirectTarget = null
                    }
                ) {
                    Text(IdeUiStrings.text(IdeStrKey.CANCEL, guideLanguage))
                }
            }
        )
    }
}

@Composable
private fun DirectFastOfflineBuildCard(
    eligibility: DirectBuildEligibilityResult?,
    guideLanguage: GuideLanguage,
    isOnline: Boolean,
    isBuildRunning: Boolean,
    isJdk17Ready: Boolean,
    isAndroidSdkReady: Boolean,
    isBundletoolReady: Boolean,
    selectedBuildType: BuildType,
    onOpenGuide: () -> Unit,
    onOpenToolchainSetup: () -> Unit,
    onBuildOfflineApk: () -> Unit,
    onBuildPlayStoreAab: () -> Unit,
    onUseCloudFallback: () -> Unit,
    onUseGradleFallback: () -> Unit
) {
    val isEligible = eligibility?.isEligible != false
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            1.dp,
            if (isEligible) MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("direct_fast_offline_build_card")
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Bolt,
                        contentDescription = null,
                        tint = if (isEligible) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = IdeUiStrings.text(IdeStrKey.DIRECT_BUILD_TITLE, guideLanguage),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                GuideHelpIconButton(
                    onClick = onOpenGuide,
                    testTag = "direct_offline_build_guide_button"
                )
            }

            // Eligibility Badge + Honest Explanation
            if (eligibility != null) {
                Surface(
                    color = if (isEligible) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.tertiaryContainer
                    },
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (isEligible) Icons.Default.CheckCircle else Icons.Default.Info,
                            contentDescription = null,
                            tint = if (isEligible) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = IdeUiStrings.text(
                                if (isEligible) IdeStrKey.DIRECT_BUILD_ELIGIBLE_BADGE else IdeStrKey.DIRECT_BUILD_NEEDS_CLOUD_BADGE,
                                guideLanguage
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isEligible) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }

                val summaryText = when (guideLanguage) {
                    GuideLanguage.ODIA -> eligibility.summaryOdia
                    GuideLanguage.ENGLISH -> eligibility.summaryEn
                    GuideLanguage.BILINGUAL -> "${eligibility.summaryEn}\n${eligibility.summaryOdia}"
                }
                Text(
                    text = summaryText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (eligibility.blockers.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        eligibility.blockers.take(3).forEach { blocker ->
                            val blockerLine = when (guideLanguage) {
                                GuideLanguage.ODIA -> "• ${blocker.explanationOdia}"
                                GuideLanguage.ENGLISH -> "• ${blocker.explanationEn}"
                                GuideLanguage.BILINGUAL -> "• ${blocker.explanationEn} (${blocker.explanationOdia})"
                            }
                            Text(
                                text = blockerLine,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = IdeUiStrings.subtitle(IdeStrKey.DIRECT_BUILD_SUBTITLE, guideLanguage),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // 3 On-Demand Toolchain Readiness Chips (Zero APK Bloat)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ToolchainReadyMiniChip(
                    label = IdeUiStrings.text(IdeStrKey.DIRECT_BUILD_CHIP_JDK, guideLanguage),
                    isReady = isJdk17Ready,
                    readyLabel = IdeUiStrings.text(IdeStrKey.DIRECT_BUILD_READY, guideLanguage),
                    setupLabel = IdeUiStrings.text(IdeStrKey.DIRECT_BUILD_SETUP, guideLanguage),
                    onClick = onOpenToolchainSetup,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("direct_chip_jdk17")
                )
                ToolchainReadyMiniChip(
                    label = IdeUiStrings.text(IdeStrKey.DIRECT_BUILD_CHIP_SDK, guideLanguage),
                    isReady = isAndroidSdkReady,
                    readyLabel = IdeUiStrings.text(IdeStrKey.DIRECT_BUILD_READY, guideLanguage),
                    setupLabel = IdeUiStrings.text(IdeStrKey.DIRECT_BUILD_SETUP, guideLanguage),
                    onClick = onOpenToolchainSetup,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("direct_chip_android_sdk")
                )
                ToolchainReadyMiniChip(
                    label = IdeUiStrings.text(IdeStrKey.DIRECT_BUILD_CHIP_BUNDLETOOL, guideLanguage),
                    isReady = isBundletoolReady,
                    readyLabel = IdeUiStrings.text(IdeStrKey.DIRECT_BUILD_READY, guideLanguage),
                    setupLabel = IdeUiStrings.text(IdeStrKey.DIRECT_BUILD_SETUP, guideLanguage),
                    onClick = onOpenToolchainSetup,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("direct_chip_bundletool")
                )
            }

            // Primary Action Buttons
            if (isEligible) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onBuildOfflineApk,
                        enabled = !isBuildRunning,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("direct_build_offline_apk_button")
                    ) {
                        Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (selectedBuildType == BuildType.RELEASE_APK) {
                                "${IdeUiStrings.text(IdeStrKey.DIRECT_BUILD_BTN_APK, guideLanguage)} (Rel)"
                            } else {
                                IdeUiStrings.text(IdeStrKey.DIRECT_BUILD_BTN_APK, guideLanguage)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    FilledTonalButton(
                        onClick = onBuildPlayStoreAab,
                        enabled = !isBuildRunning,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("direct_build_play_aab_button")
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = IdeUiStrings.text(IdeStrKey.DIRECT_BUILD_BTN_AAB, guideLanguage),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onUseCloudFallback,
                        enabled = isOnline && !isBuildRunning,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("direct_fallback_cloud_button")
                    ) {
                        Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = IdeUiStrings.text(IdeStrKey.DIRECT_BUILD_BTN_CLOUD_FALLBACK, guideLanguage),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = onUseGradleFallback,
                        enabled = !isBuildRunning,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("direct_fallback_gradle_button")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = IdeUiStrings.text(IdeStrKey.DIRECT_BUILD_BTN_GRADLE_FALLBACK, guideLanguage),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolchainReadyMiniChip(
    label: String,
    isReady: Boolean,
    readyLabel: String,
    setupLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        color = if (isReady) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
        else MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(
            1.dp,
            if (isReady) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = if (isReady) Icons.Default.CheckCircle else Icons.Default.Download,
                    contentDescription = null,
                    tint = if (isReady) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = if (isReady) readyLabel else setupLabel,
                style = MaterialTheme.typography.labelSmall,
                color = if (isReady) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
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
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun BuildHistoryRowCard(
    entry: BuildHistoryEntry,
    onExportArtifact: (artifactPath: String, suggestedName: String) -> Unit,
    onInstallApk: (artifactPath: String) -> Unit
) {
    val timeLabel = SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(entry.timestampMs))
    val artifactFile = entry.artifactPath?.let { File(it) }?.takeIf { it.exists() }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = if (entry.success) Icons.Default.CheckCircle else Icons.Default.Error,
                    contentDescription = null,
                    tint = if (entry.success) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    Text(
                        text = "${entry.mode} • ${entry.variant} .${entry.format}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "$timeLabel • ${entry.summary}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (artifactFile != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (ApkInstallerHelper.isApkPath(artifactFile.absolutePath)) {
                        Button(
                            onClick = { onInstallApk(artifactFile.absolutePath) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary
                            ),
                            modifier = Modifier.testTag("history_install_${entry.id}")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("Install", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    FilledTonalButton(
                        onClick = { onExportArtifact(artifactFile.absolutePath, artifactFile.name) },
                        modifier = Modifier.testTag("history_export_${entry.id}")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = ToolchainManager.formatBytes(entry.artifactSizeBytes),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        }
    }
}
