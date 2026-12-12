package com.example.patchforge.security

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat

/**
 * Zero-dependency, API 26–36 safe Android Biometric & Device Screen-Lock helper.
 * - API 30+ (Android 11+): Uses `android.hardware.biometrics.BiometricPrompt` with
 *   `BIOMETRIC_STRONG | BIOMETRIC_WEAK | DEVICE_CREDENTIAL` (never sets a conflicting negative button).
 * - API 26–29 (Android 8–10): Uses `KeyguardManager.createConfirmDeviceCredentialIntent`
 *   via Compose `StartActivityForResult` launcher so it never crashes on legacy devices.
 */
object AppLockBiometricBridge {

    fun isDeviceLockOrBiometricAvailable(context: Context): Boolean {
        val kg = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        if (kg?.isDeviceSecure == true) return true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bm = context.getSystemService(BiometricManager::class.java)
            val status = bm?.canAuthenticate(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
            return status == BiometricManager.BIOMETRIC_SUCCESS
        }
        return false
    }

    fun canUseNativeBiometricPromptApi30(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R

    fun authenticateApi30Plus(
        context: Context,
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            onError("Use device screen lock or App PIN on this Android version.")
            return
        }
        runCatching {
            val prompt = BiometricPrompt.Builder(context)
                .setTitle(title)
                .setSubtitle(subtitle)
                .setAllowedAuthenticators(
                    BiometricManager.Authenticators.BIOMETRIC_STRONG or
                        BiometricManager.Authenticators.BIOMETRIC_WEAK or
                        BiometricManager.Authenticators.DEVICE_CREDENTIAL
                )
                .build()
            val cancellationSignal = CancellationSignal()
            val executor = ContextCompat.getMainExecutor(context)
            prompt.authenticate(
                cancellationSignal,
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                        onSuccess()
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                        val msg = errString?.toString()?.takeIf { it.isNotBlank() }
                            ?: "Authentication cancelled."
                        onError(msg)
                    }

                    override fun onAuthenticationFailed() {
                        // System prompt stays open for retry
                    }
                }
            )
        }.onFailure { err ->
            onError(err.message ?: "Biometric prompt unavailable — please use your App PIN.")
        }
    }

    @Suppress("DEPRECATION")
    fun createLegacyDeviceCredentialIntent(
        context: Context,
        title: String,
        description: String
    ): Intent? {
        val kg = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager ?: return null
        if (!kg.isDeviceSecure) return null
        return kg.createConfirmDeviceCredentialIntent(title, description)
    }
}
