package com.example.patchforge.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Cached
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.patchforge.github.live.GitHubAuthManager
import com.example.patchforge.github.live.GitHubDeviceFlowSession
import com.example.patchforge.github.live.GitHubLiveAuthPrefs
import com.example.patchforge.guide.GuideLanguage
import com.example.patchforge.security.AppLockBiometricBridge
import com.example.patchforge.security.AppLockConfig
import com.example.patchforge.security.AppLockTimeout
import com.example.ui.theme.JetBrainsMonoFamily

/**
 * Upgraded Bilingual (Odia + English) GitHub Sign-In Panel:
 * - Tab 0: Quick Token (15s) with 1-Tap Pre-filled GitHub Token URL (`repo,workflow,gist,read:user`),
 *   1-Tap Paste button, and Show/Hide visibility toggle.
 * - Tab 1: OAuth Device Code Flow (uses optional BuildConfig public Client ID or custom Client ID;
 *   zero client_secret needed).
 */
@Composable
fun GitHubSignInPanel(
    prefs: GitHubLiveAuthPrefs,
    isOnline: Boolean,
    isBusy: Boolean,
    deviceSession: GitHubDeviceFlowSession?,
    guideLanguage: GuideLanguage = GuideLanguage.BILINGUAL,
    onStartDeviceFlow: (clientId: String) -> Unit,
    onCancelDeviceFlow: () -> Unit,
    onSignInWithPat: (pat: String) -> Unit,
    onCopiedAndOpenedNotice: (String) -> Unit
) {
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current

    val builtInClientId = remember { BuildConfig.GITHUB_OAUTH_CLIENT_ID.trim() }
    val hasBuiltInClientId = builtInClientId.isNotEmpty()
    // Default to Quick Token (0) unless Device Flow is already running or built-in Client ID is set
    var selectedLoginMode by remember(deviceSession != null) {
        mutableIntStateOf(if (deviceSession != null || hasBuiltInClientId) 1 else 0)
    }
    var clientIdInput by remember(prefs.oauthClientId) { mutableStateOf(prefs.oauthClientId) }
    var showCustomClientField by remember { mutableStateOf(!hasBuiltInClientId) }
    var showSetupTip by remember { mutableStateOf(false) }
    var patInput by remember { mutableStateOf("") }
    var patVisible by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!isOnline) {
            OfflineAccountNoticeBanner(hasSavedAccount = prefs.account.isAuthenticated, guideLanguage = guideLanguage)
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
                        text = if (guideLanguage == GuideLanguage.ENGLISH) {
                            "Finish Signing In on GitHub"
                        } else {
                            "GitHub ରେ କୋଡ୍ ପେଷ୍ଟ କରି Login ସମ୍ପୂର୍ଣ୍ଣ କରନ୍ତୁ"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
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
                        Text("Copy code & open GitHub")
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
            // Bilingual 2-Mode Login Card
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
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when (guideLanguage) {
                                    GuideLanguage.ODIA -> "GitHub ଆକାଉଣ୍ଟ ଲଗଇନ୍ କରନ୍ତୁ"
                                    GuideLanguage.ENGLISH -> "Sign in to GitHub"
                                    GuideLanguage.BILINGUAL -> "GitHub ଲଗଇନ୍ • Sign in to GitHub"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (guideLanguage == GuideLanguage.ENGLISH) {
                                    "Unlocks Live Repos, Gists, Autopilot & Cloud APK Builds"
                                } else {
                                    "ଥରେ ଲଗଇନ୍ କଲେ Live Repo, Gist ଓ Cloud APK Build ସବୁ କାମ କରିବ"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // 2-Mode Selector Chips
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedLoginMode == 0,
                            onClick = { selectedLoginMode = 0 },
                            leadingIcon = { Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Quick Token (15s)", style = MaterialTheme.typography.labelMedium) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("github_mode_quick_token_chip")
                        )
                        FilterChip(
                            selected = selectedLoginMode == 1,
                            onClick = { selectedLoginMode = 1 },
                            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Device Code", style = MaterialTheme.typography.labelMedium) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("github_mode_device_code_chip")
                        )
                    }

                    if (selectedLoginMode == 0) {
                        // Mode 0: 15-Second Pre-filled GitHub Token Flow (Zero Client ID friction)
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
                                    text = if (guideLanguage == GuideLanguage.ENGLISH) {
                                        "1. Tap 'Open GitHub & Generate Token' (repo, workflow, gist pre-ticked).\n" +
                                            "2. Scroll down on GitHub, tap 'Generate token' & copy the ghp_ code.\n" +
                                            "3. Tap Paste below and sign in — encrypted in Android Keystore."
                                    } else {
                                        "୧. ତଳ ବଟନ୍ ଦବାଇ GitHub ଖୋଲନ୍ତୁ (repo, workflow, gist ଆପେ ଟିକ୍ ହୋଇଥିବ)।\n" +
                                            "୨. ତଳକୁ ସ୍କ୍ରୋଲ୍ କରି 'Generate token' ଦବାନ୍ତୁ ଓ ghp_ କୋଡ୍ କପି କରନ୍ତୁ।\n" +
                                            "୩. ଏଠାରେ Paste ଦବାଇ Login କରନ୍ତୁ (Android Keystore ରେ ସୁରକ୍ଷିତ ରହିବ)।"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        FilledTonalButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(GitHubAuthManager.QUICK_PAT_CREATE_URL))
                                    )
                                }
                                onCopiedAndOpenedNotice("Opened GitHub token page with repo + workflow + gist pre-selected.")
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("github_open_prefilled_pat_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (guideLanguage == GuideLanguage.ENGLISH) {
                                    "1-Tap Open GitHub & Generate Token"
                                } else {
                                    "1-Tap GitHub ଖୋଲି Token ବନାନ୍ତୁ"
                                }
                            )
                        }

                        OutlinedTextField(
                            value = patInput,
                            onValueChange = { patInput = it },
                            label = { Text("GitHub Token (repo, workflow, gist)") },
                            placeholder = { Text("ghp_... or github_pat_...") },
                            visualTransformation = if (patVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            singleLine = true,
                            trailingIcon = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            val clip = clipboardManager.getText()?.text?.trim().orEmpty()
                                            if (clip.isNotEmpty()) {
                                                patInput = clip
                                                onCopiedAndOpenedNotice("Pasted token from clipboard.")
                                            } else {
                                                onCopiedAndOpenedNotice("Clipboard is empty.")
                                            }
                                        },
                                        modifier = Modifier.testTag("github_pat_paste_button")
                                    ) {
                                        Icon(Icons.Default.ContentPaste, contentDescription = "Paste token", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = { patVisible = !patVisible },
                                        modifier = Modifier.testTag("github_pat_visibility_button")
                                    ) {
                                        Icon(
                                            imageVector = if (patVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = if (patVisible) "Hide token" else "Show token",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("github_live_pat_input")
                        )

                        Button(
                            enabled = isOnline && !isBusy && patInput.isNotBlank(),
                            onClick = {
                                onSignInWithPat(patInput.trim())
                                patInput = ""
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("github_live_pat_submit_button")
                        ) {
                            Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (isBusy) "Validating Token…" else if (guideLanguage == GuideLanguage.ENGLISH) {
                                    "Sign in & Save Encrypted Token"
                                } else {
                                    "ଲଗଇନ୍ ଓ ସେଭ୍ କରନ୍ତୁ • Sign In"
                                }
                            )
                        }
                    } else {
                        // Mode 1: GitHub OAuth Device Flow (No client_secret needed)
                        if (hasBuiltInClientId) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = if (guideLanguage == GuideLanguage.ENGLISH) {
                                            "Built-in OAuth Client ID ready — tap below for instant 8-character Device Login."
                                        } else {
                                            "OAuth Client ID ରେଡି ଅଛି — ତଳ ବଟନ୍ ଦବାଇ ସିଧା 8-ଅକ୍ଷର କୋଡ୍ ରେ ଲଗଇନ୍ କରନ୍ତୁ।"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (hasBuiltInClientId) {
                                TextButton(onClick = { showCustomClientField = !showCustomClientField }) {
                                    Text(
                                        if (showCustomClientField) "Use Default Client ID" else "Use Custom Client ID",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            } else {
                                Spacer(Modifier.width(1.dp))
                            }
                            TextButton(onClick = { showSetupTip = !showSetupTip }) {
                                Text(if (showSetupTip) "Hide Tip" else "3-Step Setup (ଓଡ଼ିଆ/EN)", style = MaterialTheme.typography.labelSmall)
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

                        if (showCustomClientField) {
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
                        }

                        val effectiveClientId = GitHubAuthManager.resolveEffectiveClientId(clientIdInput, builtInClientId)
                        Button(
                            enabled = isOnline && !isBusy && effectiveClientId.isNotBlank(),
                            onClick = { onStartDeviceFlow(effectiveClientId) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("github_device_sign_in_button")
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isBusy) "Starting Device Login…" else "Sign in with GitHub Device Code")
                        }
                    }
                }
            }
        }
    }
}

/**
 * Rich Account & App Lock Security Panel:
 * - GitHub Profile Card with live Scope Health Pills (`repo`, `workflow`, `gist`) & API Rate Limit status.
 * - Optional App Lock & Security Card (PBKDF2 PIN + Fingerprint/Face/Phone PIN + Auto-lock Timeout + Lock Now)
 *   always accessible even when signed out of GitHub or offline.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GitHubAccountPanel(
    prefs: GitHubLiveAuthPrefs,
    isOnline: Boolean,
    isBusy: Boolean,
    deviceSession: GitHubDeviceFlowSession?,
    guideLanguage: GuideLanguage = GuideLanguage.BILINGUAL,
    appLockConfig: AppLockConfig = AppLockConfig(),
    onStartDeviceFlow: (clientId: String) -> Unit,
    onCancelDeviceFlow: () -> Unit,
    onSignInWithPat: (pat: String) -> Unit,
    onReconnect: () -> Unit,
    onSignOut: () -> Unit,
    onClearCache: () -> Unit,
    onToggleAskCommitMessage: (Boolean) -> Unit,
    onToggleLivePluginEnabled: (Boolean) -> Unit,
    onCopiedAndOpenedNotice: (String) -> Unit,
    onSaveAppPin: (pin: String) -> Unit = {},
    onToggleAppLockEnabled: (Boolean) -> Unit = {},
    onToggleAppLockBiometric: (Boolean) -> Unit = {},
    onSelectAppLockTimeout: (AppLockTimeout) -> Unit = {},
    onLockAppNow: () -> Unit = {},
    onOpenSecurityGuide: () -> Unit = {}
) {
    val context = LocalContext.current
    var showReplacePatDialog by remember { mutableStateOf(false) }
    var replacePatInput by remember { mutableStateOf("") }
    var showSwitchAccountLogin by remember { mutableStateOf(false) }
    var showSetPinDialog by remember { mutableStateOf(false) }
    val deviceLockAvailable = remember(context) {
        AppLockBiometricBridge.isDeviceLockOrBiometricAvailable(context)
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!isOnline) {
            OfflineAccountNoticeBanner(hasSavedAccount = prefs.account.isAuthenticated, guideLanguage = guideLanguage)
        }

        if (!prefs.account.isAuthenticated || showSwitchAccountLogin || deviceSession != null) {
            GitHubSignInPanel(
                prefs = prefs,
                isOnline = isOnline,
                isBusy = isBusy,
                deviceSession = deviceSession,
                guideLanguage = guideLanguage,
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
            // Rich Authenticated Profile Card + Live Scope & API Rate Limit Health
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.28f)
                                        )
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = prefs.account.username.take(2).uppercase(),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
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
                                text = if (guideLanguage == GuideLanguage.ENGLISH) {
                                    "Encrypted in Android Keystore (AES-256-GCM)"
                                } else {
                                    "Android Keystore (AES-256-GCM) ରେ ସୁରକ୍ଷିତ"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Live Scope Badges + Rate Limit Pill
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (prefs.account.grantedScopes.isNotEmpty()) {
                            ScopeStatusPill("repo", prefs.account.hasRepoScope)
                            ScopeStatusPill("workflow", prefs.account.hasWorkflowScope)
                            ScopeStatusPill("gist", prefs.account.hasGistScope)
                        }
                        val rem = prefs.account.rateLimitRemaining
                        val lim = prefs.account.rateLimitLimit
                        if (rem != null && lim != null) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Text(
                                    text = "API: $rem / $lim",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    if (prefs.account.grantedScopes.isNotEmpty() && !prefs.account.hasWorkflowScope) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(16.dp))
                                Text(
                                    text = if (guideLanguage == GuideLanguage.ENGLISH) {
                                        "'workflow' scope is missing. Tap Replace PAT to enable Cloud GitHub Actions APK builds."
                                    } else {
                                        "'workflow' permission ନାହିଁ — Cloud APK Build ପାଇଁ Replace PAT ଦବାଇ ନୂଆ ଟୋକେନ୍ ଦିଅନ୍ତୁ।"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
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

        // === Bilingual App Lock & Security Card (Always accessible on Account Tab) ===
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(
                1.dp,
                if (appLockConfig.isEnabled) MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
                else MaterialTheme.colorScheme.outlineVariant
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("app_lock_settings_card")
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = null,
                            tint = if (appLockConfig.isEnabled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = when (guideLanguage) {
                                    GuideLanguage.ODIA -> "ଆପ୍ ଲକ୍ ଓ ସୁରକ୍ଷା (PIN / ଫିଙ୍ଗରପ୍ରିଣ୍ଟ୍)"
                                    GuideLanguage.ENGLISH -> "App Lock & Security (PIN / Biometric)"
                                    GuideLanguage.BILINGUAL -> "ଆପ୍ ଲକ୍ • App Lock & Security"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (guideLanguage == GuideLanguage.ENGLISH) {
                                    "Protect workspaces & GitHub tokens with PIN or phone biometric"
                                } else {
                                    "ଆପଣଙ୍କ ପ୍ରୋଜେକ୍ଟ ଓ GitHub ଟୋକେନ୍ କୁ PIN କିମ୍ବା ଫିଙ୍ଗରପ୍ରିଣ୍ଟ୍ ରେ ଲକ୍ ରଖନ୍ତୁ"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    GuideHelpIconButton(
                        onClick = onOpenSecurityGuide,
                        testTag = "app_lock_card_guide_button"
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (guideLanguage == GuideLanguage.ENGLISH) "Enable App Lock" else "ଆପ୍ ଲକ୍ ଅନ୍ କରନ୍ତୁ • Enable App Lock",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (appLockConfig.isEnabled) {
                                if (appLockConfig.hasPinSet) "Active (PIN + ${if (appLockConfig.useBiometricOrDeviceLock) "Biometric" else "PIN only"})"
                                else "Active (Device Biometric / Phone Lock)"
                            } else {
                                "Optional • Off by default"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (appLockConfig.isEnabled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = appLockConfig.isEnabled,
                        onCheckedChange = { enable ->
                            if (enable && !appLockConfig.hasPinSet) {
                                showSetPinDialog = true
                            } else {
                                onToggleAppLockEnabled(enable)
                            }
                        },
                        modifier = Modifier.testTag("app_lock_enable_switch")
                    )
                }

                if (appLockConfig.isEnabled || appLockConfig.hasPinSet) {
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
                            Icon(Icons.Default.Fingerprint, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Column {
                                Text(
                                    text = if (guideLanguage == GuideLanguage.ENGLISH) "Fingerprint / Face / Phone PIN" else "ଫିଙ୍ଗରପ୍ରିଣ୍ଟ୍ / Phone PIN ଅନ୍‌ଲକ୍",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (deviceLockAvailable) "Hardware / Screen lock detected" else "No phone screen lock set — App PIN active",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = appLockConfig.useBiometricOrDeviceLock,
                            onCheckedChange = onToggleAppLockBiometric,
                            modifier = Modifier.testTag("app_lock_biometric_switch")
                        )
                    }

                    Text(
                        text = if (guideLanguage == GuideLanguage.ENGLISH) "Auto-lock after leaving app:" else "ଅଟୋ-ଲକ୍ ସମୟ (Auto-lock timeout):",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AppLockTimeout.entries.forEach { t ->
                            FilterChip(
                                selected = appLockConfig.timeout == t,
                                onClick = { onSelectAppLockTimeout(t) },
                                label = {
                                    Text(
                                        text = if (guideLanguage == GuideLanguage.ENGLISH) t.labelEn else t.labelOdia,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                },
                                modifier = Modifier.testTag("app_lock_timeout_${t.id}")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showSetPinDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("app_lock_change_pin_button")
                        ) {
                            Icon(Icons.Default.Pin, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (appLockConfig.hasPinSet) "Change PIN" else "Set PIN", style = MaterialTheme.typography.labelSmall)
                        }
                        FilledTonalButton(
                            enabled = appLockConfig.isEnabled,
                            onClick = onLockAppNow,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("app_lock_now_button")
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Lock Now", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }

    if (showSetPinDialog) {
        SetAppPinDialog(
            isChangingExisting = appLockConfig.hasPinSet,
            guideLanguage = guideLanguage,
            onConfirmPin = { newPin ->
                onSaveAppPin(newPin)
                showSetPinDialog = false
            },
            onDismiss = { showSetPinDialog = false }
        )
    }

    if (showReplacePatDialog) {
        AlertDialog(
            onDismissRequest = { showReplacePatDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Replace Personal Access Token") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(GitHubAuthManager.QUICK_PAT_CREATE_URL))
                                )
                            }
                        }
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Generate new token (repo + workflow + gist)", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedTextField(
                        value = replacePatInput,
                        onValueChange = { replacePatInput = it },
                        label = { Text("New GitHub PAT") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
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
private fun ScopeStatusPill(scopeName: String, granted: Boolean) {
    Surface(
        color = if (granted) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f)
        },
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(
            1.dp,
            if (granted) MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
        )
    ) {
        Text(
            text = if (granted) "$scopeName OK" else "$scopeName !",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = if (granted) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun OfflineAccountNoticeBanner(
    hasSavedAccount: Boolean,
    guideLanguage: GuideLanguage = GuideLanguage.BILINGUAL
) {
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
                    if (guideLanguage == GuideLanguage.ENGLISH) {
                        "You are offline. Your saved GitHub account remains intact—reconnect to browse or commit."
                    } else {
                        "ଆପଣ ଅଫ୍‌ଲାଇନ୍ ଅଛନ୍ତି। ଆପଣଙ୍କ ସେଭ୍ ହୋଇଥିବା GitHub ଆକାଉଣ୍ଟ ସୁରକ୍ଷିତ ଅଛି।"
                    }
                } else {
                    if (guideLanguage == GuideLanguage.ENGLISH) {
                        "You are offline. Connect to the internet to sign in to GitHub (App Lock works 100% offline)."
                    } else {
                        "ଆପଣ ଅଫ୍‌ଲାଇନ୍ ଅଛନ୍ତି। GitHub ଲଗଇନ୍ ପାଇଁ ଇଣ୍ଟରନେଟ୍ ଅନ୍ କରନ୍ତୁ (App Lock ଅଫ୍‌ଲାଇନ୍‌ରେ ବି କାମ କରେ)।"
                    }
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
