package com.example.patchforge.security

import androidx.compose.runtime.Immutable
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

enum class AppLockTimeout(
    val id: String,
    val durationMs: Long,
    val labelOdia: String,
    val labelEn: String
) {
    IMMEDIATE("immediate", 0L, "ତୁରନ୍ତ", "Immediately"),
    ONE_MINUTE("1m", 60_000L, "୧ ମିନିଟ୍ ପରେ", "After 1 min"),
    FIVE_MINUTES("5m", 300_000L, "୫ ମିନିଟ୍ ପରେ", "After 5 min");

    companion object {
        fun fromId(id: String?): AppLockTimeout =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: ONE_MINUTE
    }
}

@Immutable
data class AppLockConfig(
    val isEnabled: Boolean = false,
    val hasPinSet: Boolean = false,
    val useBiometricOrDeviceLock: Boolean = true,
    val timeout: AppLockTimeout = AppLockTimeout.ONE_MINUTE,
    val failedAttempts: Int = 0,
    val lockoutUntilEpochMs: Long = 0L
)

@Immutable
data class PinAttemptEvaluation(
    val isLockedOut: Boolean,
    val remainingLockoutSeconds: Int,
    val nextFailedAttempts: Int,
    val nextLockoutUntilEpochMs: Long
)

/**
 * Pure-JVM cryptographic App PIN & brute-force lockout manager.
 * - Uses PBKDF2WithHmacSHA256 (100,000 iterations, 16-byte SecureRandom salt, 256-bit key).
 * - Constant-time byte array verification via `MessageDigest.isEqual`.
 * - Enforces 5-attempt brute-force lockout (30 seconds cooldown).
 * - Raw PIN is NEVER persisted or logged.
 */
object AppLockCrypto {
    const val MIN_PIN_LENGTH = 4
    const val MAX_PIN_LENGTH = 6
    const val MAX_FAILED_ATTEMPTS = 5
    const val LOCKOUT_DURATION_MS = 30_000L
    private const val PBKDF2_ITERATIONS = 100_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16

    fun validatePinFormat(rawPin: String): Result<String> {
        val clean = rawPin.trim()
        if (clean.length !in MIN_PIN_LENGTH..MAX_PIN_LENGTH) {
            return Result.failure(
                IllegalArgumentException("PIN must be $MIN_PIN_LENGTH to $MAX_PIN_LENGTH digits.")
            )
        }
        if (!clean.all { it in '0'..'9' }) {
            return Result.failure(IllegalArgumentException("PIN must contain only digits (0–9)."))
        }
        return Result.success(clean)
    }

    fun hashPin(pin: String): Pair<String, String> {
        val valid = validatePinFormat(pin).getOrThrow()
        val salt = ByteArray(SALT_BYTES)
        SecureRandom().nextBytes(salt)
        val derived = derivePbkdf2(valid, salt)
        return toHex(salt) to toHex(derived)
    }

    fun verifyPin(pin: String, saltHex: String, expectedHashHex: String): Boolean {
        val valid = validatePinFormat(pin).getOrNull() ?: return false
        val salt = fromHex(saltHex) ?: return false
        val expected = fromHex(expectedHashHex) ?: return false
        if (salt.size < 8 || expected.size != KEY_LENGTH_BITS / 8) return false
        val actual = derivePbkdf2(valid, salt)
        return MessageDigest.isEqual(actual, expected)
    }

    fun remainingLockoutSeconds(lockoutUntilEpochMs: Long, nowEpochMs: Long): Int {
        val diff = lockoutUntilEpochMs - nowEpochMs
        return if (diff <= 0L) 0 else ((diff + 999L) / 1000L).toInt()
    }

    fun recordFailedAttempt(
        currentFailedAttempts: Int,
        nowEpochMs: Long
    ): PinAttemptEvaluation {
        val next = currentFailedAttempts + 1
        return if (next >= MAX_FAILED_ATTEMPTS) {
            val until = nowEpochMs + LOCKOUT_DURATION_MS
            PinAttemptEvaluation(
                isLockedOut = true,
                remainingLockoutSeconds = (LOCKOUT_DURATION_MS / 1000L).toInt(),
                nextFailedAttempts = 0,
                nextLockoutUntilEpochMs = until
            )
        } else {
            PinAttemptEvaluation(
                isLockedOut = false,
                remainingLockoutSeconds = 0,
                nextFailedAttempts = next,
                nextLockoutUntilEpochMs = 0L
            )
        }
    }

    fun shouldAutoLockOnResume(
        lastBackgroundEpochMs: Long,
        nowEpochMs: Long,
        config: AppLockConfig
    ): Boolean {
        if (!config.isEnabled) return false
        if (!config.hasPinSet && !config.useBiometricOrDeviceLock) return false
        if (lastBackgroundEpochMs <= 0L) return false
        val elapsed = (nowEpochMs - lastBackgroundEpochMs).coerceAtLeast(0L)
        return elapsed >= config.timeout.durationMs
    }

    private fun derivePbkdf2(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun toHex(bytes: ByteArray): String = buildString(bytes.size * 2) {
        for (b in bytes) {
            val v = b.toInt() and 0xFF
            append(HEX_CHARS[v ushr 4])
            append(HEX_CHARS[v and 0x0F])
        }
    }

    private fun fromHex(hex: String): ByteArray? {
        if (hex.length % 2 != 0 || hex.isEmpty()) return null
        val out = ByteArray(hex.length / 2)
        for (i in out.indices) {
            val hi = Character.digit(hex[i * 2], 16)
            val lo = Character.digit(hex[i * 2 + 1], 16)
            if (hi < 0 || lo < 0) return null
            out[i] = ((hi shl 4) or lo).toByte()
        }
        return out
    }

    private const val HEX_CHARS = "0123456789abcdef"
}
