package com.example.patchforge.security

import com.example.patchforge.github.live.GitHubAuthManager
import com.example.patchforge.github.live.GitHubAuthMethod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Stage 12 Pure-JVM Unit Tests:
 * - Salted PBKDF2-HMAC-SHA256 App PIN hashing & constant-time verification
 * - 5-attempt 30-second brute-force lockout & auto-lock timeout math
 * - Pre-filled GitHub PAT URL builder, OAuth scope parsing, and live health-check headers
 */
class AppLockAndProLoginTest {

    @Test
    fun pinFormatValidation_accepts4to6DigitsAndRejectsInvalid() {
        assertTrue(AppLockCrypto.validatePinFormat("1234").isSuccess)
        assertTrue(AppLockCrypto.validatePinFormat("987654").isSuccess)
        assertTrue(AppLockCrypto.validatePinFormat("123").isFailure)
        assertTrue(AppLockCrypto.validatePinFormat("1234567").isFailure)
        assertTrue(AppLockCrypto.validatePinFormat("12ab").isFailure)
        assertTrue(AppLockCrypto.validatePinFormat("   ").isFailure)
    }

    @Test
    fun pbkdf2PinHash_usesUniqueRandomSaltsAndVerifiesCorrectly() {
        val (salt1, hash1) = AppLockCrypto.hashPin("4829")
        val (salt2, hash2) = AppLockCrypto.hashPin("4829")

        assertNotEquals("Each PIN hash must generate a fresh random salt", salt1, salt2)
        assertNotEquals("Different salts must yield different PBKDF2 digests", hash1, hash2)
        assertFalse("Hash must never contain plaintext PIN", hash1.contains("4829"))

        assertTrue(AppLockCrypto.verifyPin("4829", salt1, hash1))
        assertTrue(AppLockCrypto.verifyPin("4829", salt2, hash2))
        assertFalse(AppLockCrypto.verifyPin("4828", salt1, hash1))
        assertFalse(AppLockCrypto.verifyPin("4829", salt1, hash2))
    }

    @Test
    fun bruteForceLockout_triggersAfter5FailedAttemptsFor30Seconds() {
        val now = 1_700_000_000_000L
        val e1 = AppLockCrypto.recordFailedAttempt(0, now)
        assertFalse(e1.isLockedOut)
        assertEquals(1, e1.nextFailedAttempts)

        val e4 = AppLockCrypto.recordFailedAttempt(3, now)
        assertFalse(e4.isLockedOut)
        assertEquals(4, e4.nextFailedAttempts)

        val e5 = AppLockCrypto.recordFailedAttempt(4, now)
        assertTrue(e5.isLockedOut)
        assertEquals(30, e5.remainingLockoutSeconds)
        assertEquals(0, e5.nextFailedAttempts)
        assertEquals(now + 30_000L, e5.nextLockoutUntilEpochMs)

        assertEquals(15, AppLockCrypto.remainingLockoutSeconds(e5.nextLockoutUntilEpochMs, now + 15_000L))
        assertEquals(0, AppLockCrypto.remainingLockoutSeconds(e5.nextLockoutUntilEpochMs, now + 31_000L))
    }

    @Test
    fun autoLockOnResume_obeysImmediateOneMinuteAndFiveMinuteTimeouts() {
        val bgAt = 100_000L
        val base = AppLockConfig(isEnabled = true, hasPinSet = true, timeout = AppLockTimeout.ONE_MINUTE)

        assertFalse(AppLockCrypto.shouldAutoLockOnResume(bgAt, bgAt + 59_999L, base))
        assertTrue(AppLockCrypto.shouldAutoLockOnResume(bgAt, bgAt + 60_000L, base))

        val immediate = base.copy(timeout = AppLockTimeout.IMMEDIATE)
        assertTrue(AppLockCrypto.shouldAutoLockOnResume(bgAt, bgAt, immediate))

        val fiveMin = base.copy(timeout = AppLockTimeout.FIVE_MINUTES)
        assertFalse(AppLockCrypto.shouldAutoLockOnResume(bgAt, bgAt + 299_000L, fiveMin))
        assertTrue(AppLockCrypto.shouldAutoLockOnResume(bgAt, bgAt + 300_000L, fiveMin))

        val disabled = base.copy(isEnabled = false)
        assertFalse(AppLockCrypto.shouldAutoLockOnResume(bgAt, bgAt + 600_000L, disabled))
    }

    @Test
    fun githubProLogin_preFilledPatUrlAndDeviceScopeIncludeWorkflow() {
        assertTrue(GitHubAuthManager.DEFAULT_DEVICE_SCOPE.contains("workflow"))
        assertTrue(GitHubAuthManager.DEFAULT_DEVICE_SCOPE.contains("repo"))
        assertTrue(GitHubAuthManager.DEFAULT_DEVICE_SCOPE.contains("gist"))

        val url = GitHubAuthManager.buildPreFilledPatCreateUrl("PatchForge IDE")
        assertTrue(url.startsWith("https://github.com/settings/tokens/new?"))
        assertTrue(url.contains("scopes=repo,workflow,gist,read:user"))

        assertEquals("custom_id", GitHubAuthManager.resolveEffectiveClientId(" custom_id ", "default_id"))
        assertEquals("default_id", GitHubAuthManager.resolveEffectiveClientId("  ", " default_id "))
        assertEquals("", GitHubAuthManager.resolveEffectiveClientId("", "YOUR_GITHUB_OAUTH_CLIENT_ID"))
    }

    @Test
    fun validateTokenWithHealthCheck_extractsScopesAndRateLimitHeaders() {
        val result = GitHubAuthManager.validateTokenWithHealthCheck(
            token = "ghp_test_token_123456",
            authMethod = GitHubAuthMethod.PAT,
            detailedExecutor = { _, _, _, _, _ ->
                Triple(
                    200,
                    """{"login":"odia_dev","name":"Odia Builder","avatar_url":"https://avatars.githubusercontent.com/u/1"}""",
                    mapOf(
                        "X-OAuth-Scopes" to "repo, workflow, gist, read:user",
                        "X-RateLimit-Remaining" to "4982",
                        "X-RateLimit-Limit" to "5000"
                    )
                )
            }
        )

        assertTrue(result.isSuccess)
        val profile = result.getOrThrow()
        assertEquals("odia_dev", profile.username)
        assertTrue(profile.hasRepoScope)
        assertTrue(profile.hasWorkflowScope)
        assertTrue(profile.hasGistScope)
        assertEquals(4982, profile.rateLimitRemaining)
        assertEquals(5000, profile.rateLimitLimit)
    }
}
