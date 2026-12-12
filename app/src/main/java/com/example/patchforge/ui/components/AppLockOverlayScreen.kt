package com.example.patchforge.ui.components

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.patchforge.guide.GuideLanguage
import com.example.patchforge.security.AppLockBiometricBridge
import com.example.patchforge.security.AppLockConfig
import com.example.patchforge.security.AppLockCrypto
import kotlinx.coroutines.delay

/**
 * Full-screen Deep Obsidian Bilingual (Odia + English) App Lock Overlay.
 * Supports Android Biometric / Device Screen Lock (API 26–36 safe) + Salted PBKDF2 4–6 digit PIN
 * with 5-attempt 30-second brute-force lockout protection and safe "Forgot PIN" recovery.
 */
@Composable
fun AppLockOverlayScreen(
    config: AppLockConfig,
    guideLanguage: GuideLanguage,
    errorMessage: String?,
    onSubmitPin: (String) -> Unit,
    onBiometricUnlockSuccess: () -> Unit,
    onBiometricError: (String) -> Unit,
    onResetPinAndSignOut: () -> Unit,
    onOpenSecurityGuide: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var pinInput by remember { mutableStateOf("") }
    var showForgotDialog by remember { mutableStateOf(false) }
    var lockoutRemainingSec by remember(config.lockoutUntilEpochMs) {
        mutableIntStateOf(
            AppLockCrypto.remainingLockoutSeconds(config.lockoutUntilEpochMs, System.currentTimeMillis())
        )
    }

    val deviceLockAvailable = remember(context) {
        AppLockBiometricBridge.isDeviceLockOrBiometricAvailable(context)
    }

    val legacyCredentialLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            onBiometricUnlockSuccess()
        } else {
            onBiometricError("Device unlock cancelled.")
        }
    }

    fun triggerBiometricUnlock() {
        val title = if (guideLanguage == GuideLanguage.ENGLISH) {
            "Unlock PatchForge IDE"
        } else {
            "PatchForge IDE ଅନ୍‌ଲକ୍ କରନ୍ତୁ"
        }
        val subtitle = if (guideLanguage == GuideLanguage.ENGLISH) {
            "Verify with fingerprint, face, or phone screen lock"
        } else {
            "ଫିଙ୍ଗରପ୍ରିଣ୍ଟ୍, ଫେସ୍ କିମ୍ବା ଫୋନ୍ PIN ଦେଇ ଖୋଲନ୍ତୁ"
        }
        if (AppLockBiometricBridge.canUseNativeBiometricPromptApi30()) {
            AppLockBiometricBridge.authenticateApi30Plus(
                context = context,
                title = title,
                subtitle = subtitle,
                onSuccess = onBiometricUnlockSuccess,
                onError = onBiometricError
            )
        } else {
            val intent = AppLockBiometricBridge.createLegacyDeviceCredentialIntent(context, title, subtitle)
            if (intent != null) {
                legacyCredentialLauncher.launch(intent)
            } else {
                onBiometricError("Phone screen lock not set. Please unlock with your App PIN.")
            }
        }
    }

    // Live countdown for 30s lockout
    LaunchedEffect(config.lockoutUntilEpochMs) {
        while (true) {
            val rem = AppLockCrypto.remainingLockoutSeconds(config.lockoutUntilEpochMs, System.currentTimeMillis())
            lockoutRemainingSec = rem
            if (rem <= 0) break
            delay(500L)
        }
    }

    // Clear input when an error arrives
    LaunchedEffect(errorMessage) {
        if (!errorMessage.isNullOrBlank()) {
            pinInput = ""
        }
    }

    // Intercept back press while locked so user cannot bypass lock screen
    BackHandler(enabled = true) { }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("app_lock_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                GuideHelpIconButton(
                    onClick = onOpenSecurityGuide,
                    testTag = "app_lock_guide_button"
                )
            }

            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                shape = CircleShape,
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
                modifier = Modifier.size(68.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Locked",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }

            Text(
                text = when (guideLanguage) {
                    GuideLanguage.ODIA -> "PatchForge IDE ଲକ୍ ଅଛି"
                    GuideLanguage.ENGLISH -> "PatchForge IDE is Locked"
                    GuideLanguage.BILINGUAL -> "PatchForge IDE ଲକ୍ ଅଛି • Locked"
                },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )

            Text(
                text = when (guideLanguage) {
                    GuideLanguage.ODIA -> "ଆପଣଙ୍କ କୋଡ୍ ଓ GitHub ଟୋକେନ୍ ସୁରକ୍ଷିତ ଅଛି। ଖୋଲିବା ପାଇଁ PIN କିମ୍ବା ଫିଙ୍ଗରପ୍ରିଣ୍ଟ୍ ଦିଅନ୍ତୁ।"
                    GuideLanguage.ENGLISH -> "Your workspaces & encrypted GitHub tokens are protected. Unlock with PIN or biometric."
                    GuideLanguage.BILINGUAL -> "ଆପଣଙ୍କ କୋଡ୍ ଓ GitHub ଟୋକେନ୍ ସୁରକ୍ଷିତ ଅଛି।\nUnlock with your App PIN or phone biometric."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            if (config.useBiometricOrDeviceLock && deviceLockAvailable) {
                Button(
                    onClick = { triggerBiometricUnlock() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("app_lock_biometric_button")
                ) {
                    Icon(Icons.Default.Fingerprint, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (guideLanguage == GuideLanguage.ENGLISH) {
                            "Unlock with Fingerprint / Phone PIN"
                        } else {
                            "ଫିଙ୍ଗରପ୍ରିଣ୍ଟ୍ / Phone PIN ରେ ଖୋଲନ୍ତୁ"
                        }
                    )
                }
            }

            if (config.hasPinSet) {
                // PIN Dot Indicators
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(vertical = 4.dp)
                ) {
                    val dotsCount = maxOf(AppLockCrypto.MIN_PIN_LENGTH, pinInput.length).coerceAtMost(AppLockCrypto.MAX_PIN_LENGTH)
                    repeat(dotsCount) { idx ->
                        val filled = idx < pinInput.length
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(
                                    if (filled) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceContainerHighest
                                )
                        )
                    }
                }

                if (lockoutRemainingSec > 0) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (guideLanguage == GuideLanguage.ENGLISH) {
                                "Too many incorrect attempts. Try again in ${lockoutRemainingSec}s."
                            } else {
                                "ଅଧିକ ଭୁଲ୍ PIN ଦେଇଛନ୍ତି — ${lockoutRemainingSec} ସେକେଣ୍ଡ୍ ପରେ ପୁଣି ଚେଷ୍ଟା କରନ୍ତୁ।"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                } else if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center
                    )
                }

                // Compact Tactile Numeric Keypad
                val keypadRows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("DEL", "0", "OK")
                )
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    keypadRows.forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            row.forEach { key ->
                                val isAction = key == "DEL" || key == "OK"
                                val enabled = lockoutRemainingSec <= 0 &&
                                    (key != "OK" || pinInput.length >= AppLockCrypto.MIN_PIN_LENGTH)
                                Surface(
                                    color = when {
                                        key == "OK" && enabled -> MaterialTheme.colorScheme.primary
                                        isAction -> MaterialTheme.colorScheme.surfaceContainerHigh
                                        else -> MaterialTheme.colorScheme.surfaceContainer
                                    },
                                    shape = CircleShape,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .clickable(enabled = enabled) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            when (key) {
                                                "DEL" -> if (pinInput.isNotEmpty()) pinInput = pinInput.dropLast(1)
                                                "OK" -> onSubmitPin(pinInput)
                                                else -> if (pinInput.length < AppLockCrypto.MAX_PIN_LENGTH) {
                                                    pinInput += key
                                                }
                                            }
                                        }
                                        .testTag("pin_key_$key")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        when (key) {
                                            "DEL" -> Icon(
                                                Icons.AutoMirrored.Filled.Backspace,
                                                contentDescription = "Delete digit",
                                                tint = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.size(22.dp)
                                            )
                                            "OK" -> Icon(
                                                Icons.Default.Check,
                                                contentDescription = "Unlock",
                                                tint = if (enabled) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(24.dp)
                                            )
                                            else -> Text(
                                                text = key,
                                                fontSize = 22.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            TextButton(
                onClick = { showForgotDialog = true },
                modifier = Modifier.testTag("app_lock_forgot_pin_button")
            ) {
                Text(
                    text = if (guideLanguage == GuideLanguage.ENGLISH) {
                        "Forgot PIN? Safe Reset"
                    } else {
                        "PIN ଭୁଲିଗଲେ? (Safe Reset)"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (showForgotDialog) {
        AlertDialog(
            onDismissRequest = { showForgotDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            icon = { Icon(Icons.Default.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = {
                Text(
                    if (guideLanguage == GuideLanguage.ENGLISH) "Reset App PIN Safely?"
                    else "PIN ରିସେଟ୍ କରିବେ କି? • Safe Reset"
                )
            },
            text = {
                Text(
                    text = if (guideLanguage == GuideLanguage.ENGLISH) {
                        "To protect your saved GitHub tokens from unauthorized access, resetting your App PIN will also sign out your GitHub account. Your local code workspaces stay untouched."
                    } else {
                        "ଆପଣଙ୍କ GitHub ଟୋକେନ୍ ସୁରକ୍ଷିତ ରଖିବା ପାଇଁ, App PIN ରିସେଟ୍ କଲେ GitHub ଆକାଉଣ୍ଟ ମଧ୍ୟ ସାଇନ୍-ଆଉଟ୍ ହୋଇଯିବ। ଆପଣଙ୍କ ଲୋକାଲ୍ ପ୍ରୋଜେକ୍ଟ ଫାଇଲ୍ ସମ୍ପୂର୍ଣ୍ଣ ସୁରକ୍ଷିତ ରହିବ।"
                    },
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        showForgotDialog = false
                        onResetPinAndSignOut()
                    },
                    modifier = Modifier.testTag("app_lock_confirm_reset_button")
                ) {
                    Text("Reset PIN & Sign Out")
                }
            },
            dismissButton = {
                TextButton(onClick = { showForgotDialog = false }) { Text("Cancel") }
            }
        )
    }
}

/**
 * Bilingual Set / Change App PIN Dialog (4–6 numeric digits, PBKDF2-HMAC-SHA256 hashed).
 */
@Composable
fun SetAppPinDialog(
    isChangingExisting: Boolean,
    guideLanguage: GuideLanguage,
    onConfirmPin: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var pin1 by remember { mutableStateOf("") }
    var pin2 by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Text(
                text = if (isChangingExisting) {
                    if (guideLanguage == GuideLanguage.ENGLISH) "Change App PIN"
                    else "App PIN ବଦଳାନ୍ତୁ • Change PIN"
                } else {
                    if (guideLanguage == GuideLanguage.ENGLISH) "Set 4–6 Digit App PIN"
                    else "୪–୬ ଅଙ୍କ App PIN ସେଟ୍ କରନ୍ତୁ"
                }
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (guideLanguage == GuideLanguage.ENGLISH) {
                        "Your PIN is hashed with salted PBKDF2-SHA256 and never stored in plaintext."
                    } else {
                        "ଏହି PIN ଆପଣଙ୍କ କୋଡ୍ ଓ GitHub ଟୋକେନ୍ କୁ ସୁରକ୍ଷିତ ରଖିବ (କେବେ ପ୍ଲେନ୍‌ଟେକ୍ସଟ୍‌ରେ ସେଭ୍ ହୁଏନି)।"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = pin1,
                    onValueChange = { raw ->
                        pin1 = raw.filter { it.isDigit() }.take(AppLockCrypto.MAX_PIN_LENGTH)
                        localError = null
                    },
                    label = { Text("Enter 4–6 digit PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("set_app_pin_input")
                )
                OutlinedTextField(
                    value = pin2,
                    onValueChange = { raw ->
                        pin2 = raw.filter { it.isDigit() }.take(AppLockCrypto.MAX_PIN_LENGTH)
                        localError = null
                    },
                    label = { Text("Confirm PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("confirm_app_pin_input")
                )
                localError?.let { err ->
                    Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                }
            }
        },
        confirmButton = {
            FilledTonalButton(
                onClick = {
                    val fmt = AppLockCrypto.validatePinFormat(pin1)
                    if (fmt.isFailure) {
                        localError = fmt.exceptionOrNull()?.message
                    } else if (pin1 != pin2) {
                        localError = if (guideLanguage == GuideLanguage.ENGLISH) {
                            "PINs do not match."
                        } else {
                            "ଦୁଇଟି PIN ସମାନ ହେଉନାହିଁ (PINs do not match)।"
                        }
                    } else {
                        onConfirmPin(pin1)
                    }
                },
                modifier = Modifier.testTag("save_app_pin_button")
            ) {
                Text("Save PIN")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
