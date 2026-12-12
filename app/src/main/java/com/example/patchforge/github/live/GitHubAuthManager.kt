package com.example.patchforge.github.live

import com.example.patchforge.github.live.GitHubLiveJson.int
import com.example.patchforge.github.live.GitHubLiveJson.str
import java.net.URLEncoder

/**
 * GitHub OAuth Device Flow & PAT Authentication Manager.
 * - Uses GitHub's standard Device Authorization Grant (NO client_secret required).
 * - Respects server polling `interval` and backs off automatically on `slow_down`.
 * - Preserves saved encrypted sessions on offline / transient network errors.
 */
object GitHubAuthManager {

    const val DEFAULT_DEVICE_SCOPE = "repo workflow gist read:user"
    const val DEVICE_CODE_URL = "https://github.com/login/device/code"
    const val ACCESS_TOKEN_URL = "https://github.com/login/oauth/access_token"
    const val USER_PROFILE_URL = "https://api.github.com/user"
    const val DEFAULT_VERIFICATION_URI = "https://github.com/login/device"
    const val QUICK_PAT_CREATE_URL =
        "https://github.com/settings/tokens/new?description=PatchForge+IDE&scopes=repo,workflow,gist,read:user"

    typealias FormHttpExecutor = (
        method: String,
        url: String,
        headers: Map<String, String>,
        body: String?,
        contentType: String
    ) -> Pair<Int, String>

    typealias DetailedHttpExecutor = (
        method: String,
        url: String,
        headers: Map<String, String>,
        body: String?,
        contentType: String
    ) -> Triple<Int, String, Map<String, String>>

    fun buildPreFilledPatCreateUrl(description: String = "PatchForge IDE"): String {
        val desc = URLEncoder.encode(description.trim().ifBlank { "PatchForge IDE" }, "UTF-8")
        return "https://github.com/settings/tokens/new?description=$desc&scopes=repo,workflow,gist,read:user"
    }

    fun resolveEffectiveClientId(userEnteredClientId: String, buildConfigClientId: String): String {
        val custom = userEnteredClientId.trim()
        if (custom.isNotEmpty()) return custom
        val configured = buildConfigClientId.trim()
        if (configured.equals("YOUR_GITHUB_OAUTH_CLIENT_ID", ignoreCase = true)) return ""
        return configured
    }

    fun parseOAuthScopes(headerValue: String?): List<String> {
        if (headerValue.isNullOrBlank()) return emptyList()
        return headerValue
            .split(',', ' ')
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .distinct()
    }

    private fun defaultHttpExecutor(
        method: String,
        url: String,
        headers: Map<String, String>,
        body: String?,
        contentType: String
    ): Pair<Int, String> = GitHubLiveJson.executeHttp(method, url, headers, body, contentType)

    /**
     * Step 1 of GitHub Device Flow: Request an 8-character short user code & verification URI.
     */
    fun requestDeviceCode(
        clientId: String,
        scope: String = DEFAULT_DEVICE_SCOPE,
        httpExecutor: FormHttpExecutor = ::defaultHttpExecutor
    ): Result<GitHubDeviceCodeResponse> {
        val cleanClientId = clientId.trim()
        if (cleanClientId.isEmpty()) {
            return Result.failure(
                IllegalArgumentException("Enter your GitHub OAuth App Client ID first (free at github.com/settings/developers).")
            )
        }

        val encodedBody = "client_id=${URLEncoder.encode(cleanClientId, "UTF-8")}" +
            "&scope=${URLEncoder.encode(scope.trim(), "UTF-8")}"

        val (status, body) = httpExecutor(
            "POST",
            DEVICE_CODE_URL,
            mapOf("Accept" to "application/json"),
            encodedBody,
            "application/x-www-form-urlencoded"
        )
        if (status == 0) {
            return Result.failure(IllegalStateException("Offline or unable to reach GitHub Device Login."))
        }
        val obj = GitHubLiveJson.parseObject(body)
            ?: return Result.failure(IllegalStateException("Unexpected response from GitHub Device Login (HTTP $status)."))

        val apiErr = obj.str("error")
        if (apiErr.isNotBlank()) {
            val desc = obj.str("error_description").ifBlank { apiErr }
            return Result.failure(IllegalStateException("GitHub Device Flow error: $desc"))
        }

        val deviceCode = obj.str("device_code")
        val userCode = obj.str("user_code")
        val verificationUri = obj.str("verification_uri", DEFAULT_VERIFICATION_URI)
        val expiresIn = obj.int("expires_in", 900).coerceAtLeast(60)
        val interval = obj.int("interval", 5).coerceAtLeast(5)

        if (deviceCode.isBlank() || userCode.isBlank()) {
            return Result.failure(
                IllegalStateException("GitHub did not return a device code. Ensure 'Enable Device Flow' is checked on your OAuth App.")
            )
        }

        return Result.success(
            GitHubDeviceCodeResponse(
                deviceCode = deviceCode,
                userCode = userCode,
                verificationUri = verificationUri,
                expiresInSeconds = expiresIn,
                intervalSeconds = interval
            )
        )
    }

    /**
     * Step 2 of GitHub Device Flow: Single poll iteration against `/login/oauth/access_token`.
     * Strictly obeys GitHub's `interval` and backs off cleanly on `slow_down`.
     */
    fun pollDeviceAccessTokenOnce(
        clientId: String,
        deviceCode: String,
        currentIntervalSeconds: Int,
        httpExecutor: FormHttpExecutor = ::defaultHttpExecutor
    ): GitHubDevicePollResult {
        val encodedBody = "client_id=${URLEncoder.encode(clientId.trim(), "UTF-8")}" +
            "&device_code=${URLEncoder.encode(deviceCode.trim(), "UTF-8")}" +
            "&grant_type=urn:ietf:params:oauth:grant-type:device_code"

        val (status, body) = httpExecutor(
            "POST",
            ACCESS_TOKEN_URL,
            mapOf("Accept" to "application/json"),
            encodedBody,
            "application/x-www-form-urlencoded"
        )
        if (status == 0) {
            return GitHubDevicePollResult.OfflineOrNetworkError(
                "Network interrupted while waiting for GitHub authorization."
            )
        }

        val obj = GitHubLiveJson.parseObject(body)
            ?: return GitHubDevicePollResult.Error("Invalid token response from GitHub (HTTP $status).")

        val token = obj.str("access_token")
        if (token.isNotBlank()) {
            return GitHubDevicePollResult.Authorized(
                accessToken = token,
                tokenType = obj.str("token_type", "bearer"),
                scope = obj.str("scope", DEFAULT_DEVICE_SCOPE)
            )
        }

        return when (val err = obj.str("error")) {
            "authorization_pending" -> GitHubDevicePollResult.Pending(
                nextIntervalSeconds = currentIntervalSeconds.coerceAtLeast(5)
            )
            "slow_down" -> {
                val serverInterval = obj.int("interval", 0)
                val nextInterval = if (serverInterval > currentIntervalSeconds) {
                    serverInterval
                } else {
                    currentIntervalSeconds + 5
                }
                GitHubDevicePollResult.SlowDown(nextIntervalSeconds = nextInterval.coerceAtLeast(10))
            }
            "expired_token" -> GitHubDevicePollResult.Expired
            "access_denied" -> GitHubDevicePollResult.AccessDenied
            else -> {
                val desc = obj.str("error_description").ifBlank { err.ifBlank { "HTTP $status" } }
                GitHubDevicePollResult.Error("GitHub sign-in failed: $desc")
            }
        }
    }

    /**
     * Validates an OAuth token or PAT via `GET https://api.github.com/user`.
     * Returns a Result containing [GitHubAccountProfile] on HTTP 200.
     * On offline/network failure (HTTP 0), returns [OfflineAuthException] so callers NEVER wipe
     * a valid previously saved encrypted session.
     */
    fun validateTokenAndFetchUser(
        token: String,
        authMethod: GitHubAuthMethod,
        httpExecutor: FormHttpExecutor = ::defaultHttpExecutor
    ): Result<GitHubAccountProfile> {
        val clean = token.trim()
        if (clean.isEmpty()) {
            return Result.failure(IllegalArgumentException("GitHub token is empty."))
        }
        val (status, body) = httpExecutor(
            "GET",
            USER_PROFILE_URL,
            mapOf(
                "Accept" to "application/vnd.github+json",
                "Authorization" to "Bearer $clean",
                "X-GitHub-Api-Version" to "2022-11-28"
            ),
            null,
            "application/json; charset=utf-8"
        )
        if (status == 0) {
            return Result.failure(
                OfflineAuthException("Currently offline — keeping your saved GitHub account intact.")
            )
        }
        if (status !in 200..299) {
            return Result.failure(
                IllegalStateException(GitHubLiveJson.httpErrorMessage(status, body, "validating GitHub account"))
            )
        }
        val obj = GitHubLiveJson.parseObject(body)
            ?: return Result.failure(IllegalStateException("Could not parse GitHub user profile."))
        val login = obj.str("login")
        if (login.isBlank()) {
            return Result.failure(IllegalStateException("GitHub user login missing in /user response."))
        }
        return Result.success(
            GitHubAccountProfile(
                username = login,
                displayName = obj.str("name").ifBlank { login },
                avatarUrl = obj.str("avatar_url"),
                authMethod = authMethod,
                hasEncryptedToken = true
            )
        )
    }

    /**
     * Enhanced token validator that also inspects GitHub response headers (`X-OAuth-Scopes`,
     * `X-RateLimit-Remaining`, `X-RateLimit-Limit`) so the Account UI displays live scope badges
     * (`repo`, `workflow`, `gist`) and API rate limit health.
     */
    fun validateTokenWithHealthCheck(
        token: String,
        authMethod: GitHubAuthMethod,
        fallbackScopes: List<String> = emptyList(),
        detailedExecutor: DetailedHttpExecutor = { m, u, h, b, ct ->
            val r = GitHubLiveJson.executeHttpDetailed(m, u, h, b, ct)
            Triple(r.statusCode, r.body, r.headers)
        }
    ): Result<GitHubAccountProfile> {
        val clean = token.trim()
        if (clean.isEmpty()) {
            return Result.failure(IllegalArgumentException("GitHub token is empty."))
        }
        val (status, body, headers) = detailedExecutor(
            "GET",
            USER_PROFILE_URL,
            mapOf(
                "Accept" to "application/vnd.github+json",
                "Authorization" to "Bearer $clean",
                "X-GitHub-Api-Version" to "2022-11-28"
            ),
            null,
            "application/json; charset=utf-8"
        )
        if (status == 0) {
            return Result.failure(
                OfflineAuthException("Currently offline — keeping your saved GitHub account intact.")
            )
        }
        if (status !in 200..299) {
            return Result.failure(
                IllegalStateException(GitHubLiveJson.httpErrorMessage(status, body, "validating GitHub account"))
            )
        }
        val obj = GitHubLiveJson.parseObject(body)
            ?: return Result.failure(IllegalStateException("Could not parse GitHub user profile."))
        val login = obj.str("login")
        if (login.isBlank()) {
            return Result.failure(IllegalStateException("GitHub user login missing in /user response."))
        }
        val lowerHeaders = headers.entries.associate { (k, v) -> k.lowercase() to v }
        val scopes = parseOAuthScopes(lowerHeaders["x-oauth-scopes"]).ifEmpty { fallbackScopes }
        val remaining = lowerHeaders["x-ratelimit-remaining"]?.trim()?.toIntOrNull()
        val limit = lowerHeaders["x-ratelimit-limit"]?.trim()?.toIntOrNull()

        return Result.success(
            GitHubAccountProfile(
                username = login,
                displayName = obj.str("name").ifBlank { login },
                avatarUrl = obj.str("avatar_url"),
                authMethod = authMethod,
                hasEncryptedToken = true,
                grantedScopes = scopes,
                rateLimitRemaining = remaining,
                rateLimitLimit = limit
            )
        )
    }

    fun formatCountdown(secondsRemaining: Int): String {
        val safe = secondsRemaining.coerceAtLeast(0)
        val mins = safe / 60
        val secs = safe % 60
        return "%02d:%02d".format(mins, secs)
    }

    /**
     * Helper verifying whether a failure should preserve the existing saved GitHub session
     * (offline/transient network error) versus prompting re-authentication.
     */
    fun shouldPreserveSavedSessionOnError(error: Throwable): Boolean = error is OfflineAuthException
}

class OfflineAuthException(message: String) : IllegalStateException(message)
