package com.example.patchforge.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Cached
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.patchforge.github.live.GitHubAuthManager
import com.example.patchforge.github.live.GitHubDeviceFlowSession
import com.example.patchforge.github.live.GitHubLiveAuthPrefs
import com.example.ui.theme.JetBrainsMonoFamily

/**
 * Sign in with GitHub (OAuth Device Flow) + secondary PAT fallback panel.
 */
@Composable
fun GitHubSignInPanel(
    prefs: GitHubLiveAuthPrefs,
    isOnline: Boolean,
    isBusy: Boolean,
    deviceSession: GitHubDeviceFlowSession?,
    onStartDeviceFlow: (clientId: String) -> Unit,
    onCancelDeviceFlow: () -> Unit,
    onSignInWithPat: (pat: String) -> Unit,
    onCopiedAndOpenedNotice: (String) -> Unit
) {
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current

    var clientIdInput by remember(prefs.oauthClientId) { mutableStateOf(prefs.oauthClientId) }
    var showSetupTip by remember { mutableStateOf(prefs.oauthClientId.isBlank()) }
    var showPatFallback by remember { mutableStateOf(false) }
    var patInput by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!isOnline) {
            OfflineAccountNoticeBanner(hasSavedAccount = prefs.account.isAuthenticated)
        }

        if (deviceSession != null) {
            // Finish Signing In Card (Large 8-char monospace code + MM:SS countdown + 1-tap Copy & Open)
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("github_device_finish_card")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Finish Signing In on GitHub",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.background,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = deviceSession.userCode,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 26.sp,
                            letterSpacing = 3.sp,
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp)
                                .testTag("github_device_user_code")
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (deviceSession.isPolling) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Text(
                            text = "Expires in ${GitHubAuthManager.formatCountdown(deviceSession.remainingSeconds)} • ${deviceSession.statusMessage.ifBlank { "Waiting for authorization..." }}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }

                    Button(
                        onClick = {
                            clipboardManager.setText(AnnotatedString(deviceSession.userCode))
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(deviceSession.verificationUri))
                            runCatching { context.startActivity(intent) }
                            onCopiedAndOpenedNotice("Copied ${deviceSession.userCode} & opened GitHub device login.")
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("github_copy_code_open_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Copy code and open GitHub")
                    }

                    TextButton(
                        onClick = onCancelDeviceFlow,
                        modifier = Modifier.testTag("github_device_cancel_button")
                    ) {
                        Text("Cancel")
                    }
                }
            }
        } else {
            // Primary OAuth Device Flow Sign-In Card
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.VerifiedUser,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Sign in with GitHub",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        TextButton(onClick = { showSetupTip = !showSetupTip }) {
                            Text(if (showSetupTip) "Hide Tip" else "3-Step Setup", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    if (showSetupTip) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Free OAuth Client ID (No client_secret needed) • ଓଡ଼ିଆ / EN",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Text(
                                    text = "1. github.com/settings/developers ଖୋଲି 'New OAuth App' ତିଆରି କରନ୍ତୁ।\n" +
                                        "2. 'Enable Device Flow' ବକ୍ସରେ ଟିକ୍ କରନ୍ତୁ (client_secret ଦରକାର ନାହିଁ)।\n" +
                                        "3. ମିଳିଥିବା Client ID କପି କରି ତଳେ ପେଷ୍ଟ କରନ୍ତୁ।",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                TextButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/settings/developers"))
                                            )
                                        }
                                    }
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Open GitHub Developer Settings", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = clientIdInput,
                        onValueChange = { clientIdInput = it },
                        label = { Text("GitHub OAuth App Client ID") },
                        placeholder = { Text("Ov23li...") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("github_oauth_client_id_input")
                    )

                    Button(
                        enabled = isOnline && !isBusy && clientIdInput.isNotBlank(),
                        onClick = { onStartDeviceFlow(clientIdInput.trim()) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("github_device_sign_in_button")
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isBusy) "Starting Device Login…" else "Sign in with GitHub")
                    }

                    // Clean secondary link below Sign in button
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        TextButton(
                            onClick = { showPatFallback = !showPatFallback },
                            modifier = Modifier.testTag("github_use_pat_link")
                        ) {
                            Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Use personal access token", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    if (showPatFallback) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        OutlinedTextField(
                            value = patInput,
                            onValueChange = { patInput = it },
                            label = { Text("GitHub Personal Access Token (repo, gist)") },
                            placeholder = { Text("ghp_... or github_pat_...") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("github_live_pat_input")
                        )
                        FilledTonalButton(
                            enabled = isOnline && !isBusy && patInput.isNotBlank(),
                            onClick = {
                                onSignInWithPat(patInput.trim())
                                patInput = ""
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("github_live_pat_submit_button")
                        ) {
                            Text("Validate & Save Encrypted PAT")
                        }
                    }
                }
            }
        }
    }
}

/**
 * Account Management panel: profile, auth method, Commit Message toggle, Plugin toggle,
 * Reconnect, Replace PAT, Switch Account, Sign Out, and Clear GitHub Cache.
 */
@Composable
fun GitHubAccountPanel(
    prefs: GitHubLiveAuthPrefs,
    isOnline: Boolean,
    isBusy: Boolean,
    deviceSession: GitHubDeviceFlowSession?,
    onStartDeviceFlow: (clientId: String) -> Unit,
    onCancelDeviceFlow: () -> Unit,
    onSignInWithPat: (pat: String) -> Unit,
    onReconnect: () -> Unit,
    onSignOut: () -> Unit,
    onClearCache: () -> Unit,
    onToggleAskCommitMessage: (Boolean) -> Unit,
    onToggleLivePluginEnabled: (Boolean) -> Unit,
    onCopiedAndOpenedNotice: (String) -> Unit
) {
    var showReplacePatDialog by remember { mutableStateOf(false) }
    var replacePatInput by remember { mutableStateOf("") }
    var showSwitchAccountLogin by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!isOnline) {
            OfflineAccountNoticeBanner(hasSavedAccount = prefs.account.isAuthenticated)
        }

        if (!prefs.account.isAuthenticated || showSwitchAccountLogin || deviceSession != null) {
            GitHubSignInPanel(
                prefs = prefs,
                isOnline = isOnline,
                isBusy = isBusy,
                deviceSession = deviceSession,
                onStartDeviceFlow = onStartDeviceFlow,
                onCancelDeviceFlow = {
                    onCancelDeviceFlow()
                    showSwitchAccountLogin = false
                },
                onSignInWithPat = { pat ->
                    onSignInWithPat(pat)
                    showSwitchAccountLogin = false
                },
                onCopiedAndOpenedNotice = onCopiedAndOpenedNotice
            )
            if (showSwitchAccountLogin && prefs.account.isAuthenticated && deviceSession == null) {
                TextButton(
                    onClick = { showSwitchAccountLogin = false },
                    modifier = Modifier.align(Alignment.End)
                ) { Text("Back to Current Account") }
            }
        } else {
            // Authenticated Profile Card
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = prefs.account.username.take(2).uppercase(),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = prefs.account.displayName.ifBlank { prefs.account.username },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "@${prefs.account.username} • ${prefs.account.authMethod.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = "Token encrypted in Android Keystore (AES-256-GCM)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Preferences Card: Ask for commit message + Plugin toggle
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Ask for commit message", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                            Text(
                                text = "Prompt before committing remote GitHub file edits (off = auto message)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = prefs.askForCommitMessage,
                            onCheckedChange = onToggleAskCommitMessage,
                            modifier = Modifier.testTag("github_ask_commit_switch")
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("GitHub Live Workspace Plugin", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                            Text(
                                text = "Built-in direct repo/branch/gist editing plugin",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = prefs.livePluginEnabled,
                            onCheckedChange = onToggleLivePluginEnabled,
                            modifier = Modifier.testTag("github_live_plugin_switch")
                        )
                    }
                }
            }

            // Account Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    enabled = isOnline && !isBusy,
                    onClick = onReconnect,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("github_account_reconnect_button")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Reconnect", style = MaterialTheme.typography.labelMedium)
                }
                FilledTonalButton(
                    onClick = { showReplacePatDialog = true },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("github_account_replace_pat_button")
                ) {
                    Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Replace PAT", style = MaterialTheme.typography.labelMedium)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { showSwitchAccountLogin = true },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("github_account_switch_button")
                ) {
                    Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Switch Account", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = onClearCache,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("github_account_clear_cache_button")
                ) {
                    Icon(Icons.Default.Cached, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Clear Cache", style = MaterialTheme.typography.labelMedium)
                }
            }

            OutlinedButton(
                onClick = onSignOut,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.65f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("github_account_sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Sign Out", color = MaterialTheme.colorScheme.error)
            }
        }
    }

    if (showReplacePatDialog) {
        AlertDialog(
            onDismissRequest = { showReplacePatDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Replace Personal Access Token") },
            text = {
                OutlinedTextField(
                    value = replacePatInput,
                    onValueChange = { replacePatInput = it },
                    label = { Text("New GitHub PAT (repo, gist)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    enabled = isOnline && replacePatInput.isNotBlank(),
                    onClick = {
                        onSignInWithPat(replacePatInput.trim())
                        replacePatInput = ""
                        showReplacePatDialog = false
                    }
                ) { Text("Validate & Save") }
            },
            dismissButton = {
                TextButton(onClick = { showReplacePatDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun OfflineAccountNoticeBanner(hasSavedAccount: Boolean) {
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Default.CloudOff, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp))
            Text(
                text = if (hasSavedAccount) {
                    "You are offline. Your saved GitHub account remains intact—reconnect to browse or commit."
                } else {
                    "You are offline. Connect to the internet to sign in to GitHub Live Workspace."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
