package com.example.patchforge.github.live

import com.example.patchforge.guide.ErrorDiagnosticsFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubDeviceFlowAuthTest {

    @Test
    fun `requestDeviceCode parses device_code, user_code, verification_uri, expires_in and interval`() {
        val respJson = """
            {
              "device_code": "dc_secret_1234567890",
              "user_code": "ABCD-1234",
              "verification_uri": "https://github.com/login/device",
              "expires_in": 900,
              "interval": 5
            }
        """.trimIndent()

        var capturedMethod = ""
        var capturedUrl = ""
        var capturedBody = ""

        val result = GitHubAuthManager.requestDeviceCode(
            clientId = "Ov23liTestClientId",
            httpExecutor = { method, url, _, body, _ ->
                capturedMethod = method
                capturedUrl = url
                capturedBody = body.orEmpty()
                200 to respJson
            }
        )

        assertTrue(result.isSuccess)
        val data = result.getOrThrow()
        assertEquals("POST", capturedMethod)
        assertEquals(GitHubAuthManager.DEVICE_CODE_URL, capturedUrl)
        assertTrue(capturedBody.contains("client_id=Ov23liTestClientId"))
        assertTrue(capturedBody.contains("scope=repo+workflow+gist+read%3Auser"))
        assertEquals("dc_secret_1234567890", data.deviceCode)
        assertEquals("ABCD-1234", data.userCode)
        assertEquals("https://github.com/login/device", data.verificationUri)
        assertEquals(900, data.expiresInSeconds)
        assertEquals(5, data.intervalSeconds)
    }

    @Test
    fun `pollDeviceAccessTokenOnce handles authorization_pending, slow_down backoff, expired, denied and success`() {
        val pending = GitHubAuthManager.pollDeviceAccessTokenOnce(
            clientId = "Ov23liTest",
            deviceCode = "dc_123",
            currentIntervalSeconds = 5,
            httpExecutor = { _, _, _, _, _ -> 200 to """{"error":"authorization_pending"}""" }
        )
        assertTrue(pending is GitHubDevicePollResult.Pending)
        assertEquals(5, (pending as GitHubDevicePollResult.Pending).nextIntervalSeconds)

        // slow_down with explicit server interval
        val slowDownServer = GitHubAuthManager.pollDeviceAccessTokenOnce(
            clientId = "Ov23liTest",
            deviceCode = "dc_123",
            currentIntervalSeconds = 5,
            httpExecutor = { _, _, _, _, _ -> 200 to """{"error":"slow_down","interval":12}""" }
        )
        assertTrue(slowDownServer is GitHubDevicePollResult.SlowDown)
        assertEquals(12, (slowDownServer as GitHubDevicePollResult.SlowDown).nextIntervalSeconds)

        // slow_down without explicit server interval falls back to +5s
        val slowDownFallback = GitHubAuthManager.pollDeviceAccessTokenOnce(
            clientId = "Ov23liTest",
            deviceCode = "dc_123",
            currentIntervalSeconds = 10,
            httpExecutor = { _, _, _, _, _ -> 200 to """{"error":"slow_down"}""" }
        )
        assertTrue(slowDownFallback is GitHubDevicePollResult.SlowDown)
        assertEquals(15, (slowDownFallback as GitHubDevicePollResult.SlowDown).nextIntervalSeconds)

        val expired = GitHubAuthManager.pollDeviceAccessTokenOnce(
            clientId = "Ov23liTest",
            deviceCode = "dc_123",
            currentIntervalSeconds = 5,
            httpExecutor = { _, _, _, _, _ -> 200 to """{"error":"expired_token"}""" }
        )
        assertEquals(GitHubDevicePollResult.Expired, expired)

        val denied = GitHubAuthManager.pollDeviceAccessTokenOnce(
            clientId = "Ov23liTest",
            deviceCode = "dc_123",
            currentIntervalSeconds = 5,
            httpExecutor = { _, _, _, _, _ -> 200 to """{"error":"access_denied"}""" }
        )
        assertEquals(GitHubDevicePollResult.AccessDenied, denied)

        val authorized = GitHubAuthManager.pollDeviceAccessTokenOnce(
            clientId = "Ov23liTest",
            deviceCode = "dc_123",
            currentIntervalSeconds = 5,
            httpExecutor = { _, _, _, _, _ ->
                200 to """{"access_token":"gho_sampleAuthorizedToken999","token_type":"bearer","scope":"repo,gist,read:user"}"""
            }
        )
        assertTrue(authorized is GitHubDevicePollResult.Authorized)
        assertEquals("gho_sampleAuthorizedToken999", (authorized as GitHubDevicePollResult.Authorized).accessToken)
    }

    @Test
    fun `offline user validation preserves saved session and scrubs OAuth tokens from diagnostics`() {
        val offlineRes = GitHubAuthManager.validateTokenAndFetchUser(
            token = "gho_liveToken1234567890",
            authMethod = GitHubAuthMethod.DEVICE_FLOW,
            httpExecutor = { _, _, _, _, _ -> 0 to "" }
        )
        assertTrue(offlineRes.isFailure)
        val err = offlineRes.exceptionOrNull()!!
        assertTrue(err is OfflineAuthException)
        assertTrue(GitHubAuthManager.shouldPreserveSavedSessionOnError(err))

        val authErrRes = GitHubAuthManager.validateTokenAndFetchUser(
            token = "gho_expiredToken",
            authMethod = GitHubAuthMethod.DEVICE_FLOW,
            httpExecutor = { _, _, _, _, _ -> 401 to """{"message":"Bad credentials"}""" }
        )
        assertTrue(authErrRes.isFailure)
        assertFalse(GitHubAuthManager.shouldPreserveSavedSessionOnError(authErrRes.exceptionOrNull()!!))

        assertEquals("14:59", GitHubAuthManager.formatCountdown(899))
        assertEquals("00:00", GitHubAuthManager.formatCountdown(-5))

        val rawDiag = """
            Authorization: Bearer gho_secretOAuthToken123456789
            {"device_code":"dc_9988776655443322","access_token":"ghp_MyPrivatePat987654321"}
        """.trimIndent()
        val scrubbed = ErrorDiagnosticsFormatter.scrubAllSecrets(rawDiag)
        assertFalse(scrubbed.contains("gho_secretOAuthToken123456789"))
        assertFalse(scrubbed.contains("dc_9988776655443322"))
        assertFalse(scrubbed.contains("ghp_MyPrivatePat987654321"))
    }
}
