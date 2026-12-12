package com.example.patchforge.security

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.appLockDataStore by preferencesDataStore(name = "patchforge_app_lock_prefs")

/**
 * Persists App Lock configuration and salted PBKDF2-HMAC-SHA256 PIN digest in app-private DataStore.
 * Plaintext PINs are NEVER written to disk.
 */
class AppLockStore(private val context: Context) {

    private object Keys {
        val ENABLED = booleanPreferencesKey("lock_enabled")
        val USE_BIOMETRIC = booleanPreferencesKey("lock_use_biometric")
        val TIMEOUT_ID = stringPreferencesKey("lock_timeout_id")
        val PIN_SALT = stringPreferencesKey("lock_pin_salt")
        val PIN_HASH = stringPreferencesKey("lock_pin_hash")
        val FAILED_ATTEMPTS = intPreferencesKey("lock_failed_attempts")
        val LOCKOUT_UNTIL_MS = longPreferencesKey("lock_lockout_until_ms")
    }

    val configFlow: Flow<AppLockConfig> = context.appLockDataStore.data.map { prefs ->
        val hasPin = !prefs[Keys.PIN_SALT].isNullOrBlank() && !prefs[Keys.PIN_HASH].isNullOrBlank()
        AppLockConfig(
            isEnabled = prefs[Keys.ENABLED] ?: false,
            hasPinSet = hasPin,
            useBiometricOrDeviceLock = prefs[Keys.USE_BIOMETRIC] ?: true,
            timeout = AppLockTimeout.fromId(prefs[Keys.TIMEOUT_ID]),
            failedAttempts = prefs[Keys.FAILED_ATTEMPTS] ?: 0,
            lockoutUntilEpochMs = prefs[Keys.LOCKOUT_UNTIL_MS] ?: 0L
        )
    }

    suspend fun savePinAndEnable(pin: String, enableBiometric: Boolean): Result<Unit> {
        val valid = AppLockCrypto.validatePinFormat(pin)
            .getOrElse { return Result.failure(it) }
        val (saltHex, hashHex) = AppLockCrypto.hashPin(valid)
        context.appLockDataStore.edit { prefs ->
            prefs[Keys.PIN_SALT] = saltHex
            prefs[Keys.PIN_HASH] = hashHex
            prefs[Keys.ENABLED] = true
            prefs[Keys.USE_BIOMETRIC] = enableBiometric
            prefs[Keys.FAILED_ATTEMPTS] = 0
            prefs[Keys.LOCKOUT_UNTIL_MS] = 0L
        }
        return Result.success(Unit)
    }

    suspend fun verifyStoredPin(candidatePin: String): Boolean {
        val prefs = context.appLockDataStore.data.first()
        val salt = prefs[Keys.PIN_SALT].orEmpty()
        val hash = prefs[Keys.PIN_HASH].orEmpty()
        if (salt.isBlank() || hash.isBlank()) return false
        return AppLockCrypto.verifyPin(candidatePin, salt, hash)
    }

    suspend fun recordFailedAttemptsState(failedAttempts: Int, lockoutUntilEpochMs: Long) {
        context.appLockDataStore.edit { prefs ->
            prefs[Keys.FAILED_ATTEMPTS] = failedAttempts
            prefs[Keys.LOCKOUT_UNTIL_MS] = lockoutUntilEpochMs
        }
    }

    suspend fun resetFailedAttempts() {
        context.appLockDataStore.edit { prefs ->
            prefs[Keys.FAILED_ATTEMPTS] = 0
            prefs[Keys.LOCKOUT_UNTIL_MS] = 0L
        }
    }

    suspend fun setEnabled(enabled: Boolean) {
        context.appLockDataStore.edit { prefs ->
            prefs[Keys.ENABLED] = enabled
        }
    }

    suspend fun setUseBiometricOrDeviceLock(enabled: Boolean) {
        context.appLockDataStore.edit { prefs ->
            prefs[Keys.USE_BIOMETRIC] = enabled
        }
    }

    suspend fun setTimeout(timeout: AppLockTimeout) {
        context.appLockDataStore.edit { prefs ->
            prefs[Keys.TIMEOUT_ID] = timeout.id
        }
    }

    suspend fun clearAllLockSettings() {
        context.appLockDataStore.edit { prefs ->
            prefs.remove(Keys.ENABLED)
            prefs.remove(Keys.PIN_SALT)
            prefs.remove(Keys.PIN_HASH)
            prefs.remove(Keys.FAILED_ATTEMPTS)
            prefs.remove(Keys.LOCKOUT_UNTIL_MS)
        }
    }
}
