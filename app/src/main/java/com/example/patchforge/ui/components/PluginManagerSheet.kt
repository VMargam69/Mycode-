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
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.patchforge.plugin.BuildType
import com.example.patchforge.plugin.github.GitHubActionsConfig
import com.example.patchforge.plugin.toolchain.ResolvedToolchainRelease
import com.example.patchforge.plugin.toolchain.ToolchainManager
import com.example.patchforge.plugin.toolchain.ToolchainSlot
import com.example.patchforge.plugin.toolchain.ToolchainStatus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PluginManagerSheet(
    isOnline: Boolean,
    toolchainStatuses: List<ToolchainStatus>,
    resolvedReleases: Map<ToolchainSlot, ResolvedToolchainRelease>,
    isCheckingReleases: Boolean,
    selectedBuildType: BuildType,
    localOfflineMode: Boolean,
    hasKeystoreConfigured: Boolean,
    githubConfig: GitHubActionsConfig,
    isBuildRunning: Boolean,
    onDismiss: () -> Unit,
    onOpenBuildConsole: () -> Unit,
    onSelectBuildType: (BuildType) -> Unit,
    onToggleOfflineMode: (Boolean) -> Unit,
    onCheckLatestReleases: () -> Unit,
    onDownloadToolchainOnline: (ToolchainSlot, String) -> Unit,
    onImportToolchainOffline: (ToolchainSlot) -> Unit,
    onVerifyToolchain: (ToolchainSlot) -> Unit,
    onDeleteToolchain: (ToolchainSlot) -> Unit,
    onStartLocalBuild: (storePassword: String?, keyPassword: String?) -> Unit,
    onSaveGitHubConfig: (repo: String, branch: String, workflow: String, pat: String?) -> Unit,
    onClearGitHubToken: () -> Unit,
    onStartGitHubBuild: () -> Unit,
    isGitHubLivePluginEnabled: Boolean = true,
    onToggleGitHubLivePlugin: (Boolean) -> Unit = {},
    onOpenGitHubLiveWorkspace: () -> Unit = {},
    onOpenGuide: () -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(0) }

    // Ephemeral in-memory signing passwords (never persisted or logged)
    var storePassword by remember { mutableStateOf("") }
    var keyPassword by remember { mutableStateOf("") }

    // GitHub Actions form state
    var repoInput by remember(githubConfig.repoFullName) { mutableStateOf(githubConfig.repoFullName) }
    var branchInput by remember(githubConfig.branch) { mutableStateOf(githubConfig.branch) }
    var workflowInput by remember(githubConfig.workflowFile) { mutableStateOf(githubConfig.workflowFile) }
    var patInput by remember { mutableStateOf("") }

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
            // Header + Console shortcut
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
                    Icon(Icons.Default.Extension, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text(
                            text = "Stage 4 Build & Plugin Studio",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Offline ARM64 AAB/APK Builder + GitHub Fallback",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    GuideHelpIconButton(onClick = onOpenGuide, testTag = "plugin_manager_guide_button")
                    FilledTonalButton(
                        onClick = onOpenBuildConsole,
                        modifier = Modifier.testTag("plugin_open_console_button")
                    ) {
                        Icon(Icons.Default.Terminal, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isBuildRunning) "Live" else "Console", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            // Built-in Toggleable Plugin: GitHub Live Workspace (Stage 9)
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(
                    1.dp,
                    if (isGitHubLivePluginEnabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                    else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("plugin_card_github_live")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "GitHub Live Workspace",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "OAuth Device Flow, direct repo/branch file editing & Gists",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (isGitHubLivePluginEnabled) {
                        FilledTonalButton(
                            onClick = onOpenGitHubLiveWorkspace,
                            modifier = Modifier.testTag("plugin_open_github_live_button")
                        ) {
                            Text("Open", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Switch(
                        checked = isGitHubLivePluginEnabled,
                        onCheckedChange = onToggleGitHubLivePlugin,
                        modifier = Modifier.testTag("plugin_toggle_github_live_switch")
                    )
                }
            }

            SecondaryTabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Local Offline ARM64") },
                    modifier = Modifier.testTag("plugin_tab_local")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("GitHub Cloud Fallback") },
                    modifier = Modifier.testTag("plugin_tab_github")
                )
            }

            // Shared Build Type Selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                BuildType.entries.forEach { bt ->
                    FilterChip(
                        selected = selectedBuildType == bt,
                        onClick = { onSelectBuildType(bt) },
                        label = { Text(bt.label, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("build_type_${bt.name}")
                    )
                }
            }

            if (selectedTab == 0) {
                // === TAB 1: LOCAL OFFLINE ARM64 BUILDER ===
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Gradle --offline Flag",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Run without network after Maven dependencies are cached once online.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = localOfflineMode,
                        onCheckedChange = onToggleOfflineMode,
                        modifier = Modifier.testTag("local_offline_mode_switch")
                    )
                }

                if (localOfflineMode) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp))
                            Text(
                                text = "First build note: Gradle needs Maven dependencies cached once online before --offline succeeds.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // Ephemeral Release Signing Passwords (if release build & keystore imported)
                if (selectedBuildType != BuildType.DEBUG_APK && hasKeystoreConfigured) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = storePassword,
                            onValueChange = { storePassword = it },
                            label = { Text("Store Password") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = keyPassword,
                            onValueChange = { keyPassword = it },
                            label = { Text("Key Password") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Button(
                    onClick = {
                        onStartLocalBuild(
                            storePassword.takeIf { it.isNotBlank() },
                            keyPassword.takeIf { it.isNotBlank() }
                        )
                        storePassword = ""
                        keyPassword = ""
                    },
                    enabled = !isBuildRunning,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("run_local_build_button")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Run Local ${selectedBuildType.label} Build")
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Modular ARM64 Toolchains",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    FilledTonalButton(
                        onClick = onCheckLatestReleases,
                        enabled = isOnline && !isCheckingReleases,
                        modifier = Modifier.testTag("check_latest_arm64_releases_button")
                    ) {
                        Text(
                            text = when {
                                isCheckingReleases -> "Checking…"
                                isOnline -> "Check Latest ARM64 Releases"
                                else -> "Offline"
                            },
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }

                val items = toolchainStatuses.ifEmpty {
                    ToolchainSlot.entries.map {
                        ToolchainStatus(it, false, java.io.File(""), 0L, it.requiredMarkers)
                    }
                }

                items.forEach { status ->
                    val release = resolvedReleases[status.slot]
                    ToolchainSlotCard(
                        status = status,
                        resolvedRelease = release,
                        isOnline = isOnline,
                        onDownloadOnline = {
                            onDownloadToolchainOnline(
                                status.slot,
                                release?.downloadUrl ?: status.slot.defaultDownloadUrl
                            )
                        },
                        onImportOffline = { onImportToolchainOffline(status.slot) },
                        onVerify = { onVerifyToolchain(status.slot) },
                        onDelete = { onDeleteToolchain(status.slot) }
                    )
                }
            } else {
                // === TAB 2: GITHUB ACTIONS CLOUD BUILDER (FALLBACK) ===
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "GitHub Actions REST Dispatch",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        OutlinedTextField(
                            value = repoInput,
                            onValueChange = { repoInput = it },
                            label = { Text("Repository (owner/repo)") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("github_repo_input")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = branchInput,
                                onValueChange = { branchInput = it },
                                label = { Text("Branch") },
                                singleLine = true,
                                modifier = Modifier.weight(0.9f)
                            )
                            OutlinedTextField(
                                value = workflowInput,
                                onValueChange = { workflowInput = it },
                                label = { Text("Workflow YAML") },
                                singleLine = true,
                                modifier = Modifier.weight(1.3f)
                            )
                        }

                        OutlinedTextField(
                            value = patInput,
                            onValueChange = { patInput = it },
                            label = {
                                Text(
                                    if (githubConfig.hasTokenSaved) "Personal Access Token (Saved • Encrypted)"
                                    else "GitHub Personal Access Token (PAT)"
                                )
                            },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("github_pat_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    onSaveGitHubConfig(repoInput, branchInput, workflowInput, patInput.takeIf { it.isNotBlank() })
                                    patInput = ""
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("github_save_config_button")
                            ) {
                                Text("Save Encrypted")
                            }
                            if (githubConfig.hasTokenSaved) {
                                TextButton(onClick = onClearGitHubToken) {
                                    Text("Clear PAT", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }

                        Button(
                            onClick = {
                                if (repoInput.isNotBlank()) {
                                    onSaveGitHubConfig(repoInput, branchInput, workflowInput, patInput.takeIf { it.isNotBlank() })
                                    patInput = ""
                                }
                                onStartGitHubBuild()
                            },
                            enabled = !isBuildRunning && repoInput.contains("/"),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("github_trigger_workflow_button")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Trigger Workflow Dispatch (${selectedBuildType.label})")
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ToolchainSlotCard(
    status: ToolchainStatus,
    resolvedRelease: ResolvedToolchainRelease?,
    isOnline: Boolean,
    onDownloadOnline: () -> Unit,
    onImportOffline: () -> Unit,
    onVerify: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            1.dp,
            if (status.isInstalled) MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("toolchain_card_${status.slot.id}")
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
                    text = status.slot.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    color = if (status.isInstalled) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.tertiaryContainer,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = if (status.isInstalled) {
                            "Installed • ${ToolchainManager.formatBytes(status.sizeBytes)}"
                        } else {
                            "Missing"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (status.isInstalled) MaterialTheme.colorScheme.secondary
                        else MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Text(
                text = status.slot.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            resolvedRelease?.let { rel ->
                Text(
                    text = "Latest GitHub Release: ${rel.tagName} (${rel.assetName} • ${ToolchainManager.formatBytes(rel.sizeBytes)})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            status.progressPercent?.let { pct ->
                LinearProgressIndicator(
                    progress = { (pct / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalButton(
                    onClick = onDownloadOnline,
                    enabled = isOnline && status.progressPercent == null,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isOnline) "Online" else "Offline", style = MaterialTheme.typography.labelSmall)
                }
                FilledTonalButton(
                    onClick = onImportOffline,
                    enabled = status.progressPercent == null,
                    modifier = Modifier.weight(1.1f)
                ) {
                    Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Import", style = MaterialTheme.typography.labelSmall)
                }
                IconButton(
                    onClick = onVerify,
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        Icons.Default.Verified,
                        contentDescription = "Verify Toolchain",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                if (status.sizeBytes > 0L) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Delete Toolchain",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
