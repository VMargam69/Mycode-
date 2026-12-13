package com.example.patchforge.plugin.github

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.patchforge.github.live.GitHubAccountProfile
import com.example.patchforge.github.live.GitHubAuthMethod
import com.example.patchforge.github.live.GitHubLiveAuthPrefs
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private val Context.githubSecureDataStore by preferencesDataStore(name = "patchforge_github_secure")

data class GitHubActionsConfig(
    val repoFullName: String = "",
    val branch: String = "main",
    val workflowFile: String = "build-release-aab.yml",
    val hasTokenSaved: Boolean = false
)

/**
 * Encrypts and persists the GitHub OAuth / Personal Access Token (PAT) using Android Keystore AES-256-GCM
 * inside app-private DataStore. Tokens are NEVER logged or stored in plaintext.
 */
class SecureTokenStore(private val context: Context) {

    private object Keys {
        val REPO = stringPreferencesKey("gh_repo")
        val BRANCH = stringPreferencesKey("gh_branch")
        val WORKFLOW = stringPreferencesKey("gh_workflow")
        val ENCRYPTED_PAT = stringPreferencesKey("gh_pat_enc")
        val OAUTH_CLIENT_ID = stringPreferencesKey("gh_oauth_client_id")
        val AUTH_METHOD = stringPreferencesKey("gh_auth_method")
        val USERNAME = stringPreferencesKey("gh_username")
        val DISPLAY_NAME = stringPreferencesKey("gh_display_name")
        val AVATAR_URL = stringPreferencesKey("gh_avatar_url")
        val GRANTED_SCOPES = stringPreferencesKey("gh_granted_scopes")
        val RATE_LIMIT_REMAINING = stringPreferencesKey("gh_rate_remaining")
        val RATE_LIMIT_LIMIT = stringPreferencesKey("gh_rate_limit")
        val ASK_COMMIT_MSG = booleanPreferencesKey("gh_ask_commit_msg")
        val LIVE_PLUGIN_ENABLED = booleanPreferencesKey("gh_live_plugin_enabled")
    }

    val configFlow: Flow<GitHubActionsConfig> = context.githubSecureDataStore.data.map { prefs ->
        GitHubActionsConfig(
            repoFullName = prefs[Keys.REPO].orEmpty(),
            branch = prefs[Keys.BRANCH]?.ifBlank { "main" } ?: "main",
            workflowFile = prefs[Keys.WORKFLOW]?.ifBlank { "build-release-aab.yml" } ?: "build-release-aab.yml",
            hasTokenSaved = !prefs[Keys.ENCRYPTED_PAT].isNullOrBlank()
        )
    }

    val liveAuthPrefsFlow: Flow<GitHubLiveAuthPrefs> = context.githubSecureDataStore.data.map { prefs ->
        val hasToken = !prefs[Keys.ENCRYPTED_PAT].isNullOrBlank()
        val method = GitHubAuthMethod.fromId(prefs[Keys.AUTH_METHOD]).let { parsed ->
            if (hasToken && parsed == GitHubAuthMethod.NONE) GitHubAuthMethod.PAT else parsed
        }
        GitHubLiveAuthPrefs(
            oauthClientId = prefs[Keys.OAUTH_CLIENT_ID].orEmpty(),
            account = GitHubAccountProfile(
                username = prefs[Keys.USERNAME].orEmpty(),
                displayName = prefs[Keys.DISPLAY_NAME].orEmpty(),
                avatarUrl = prefs[Keys.AVATAR_URL].orEmpty(),
                authMethod = method,
                hasEncryptedToken = hasToken,
                grantedScopes = prefs[Keys.GRANTED_SCOPES]
                    ?.split(',')
                    ?.map { it.trim() }
                    ?.filter { it.isNotEmpty() }
                    .orEmpty(),
                rateLimitRemaining = prefs[Keys.RATE_LIMIT_REMAINING]?.toIntOrNull(),
                rateLimitLimit = prefs[Keys.RATE_LIMIT_LIMIT]?.toIntOrNull()
            ),
            askForCommitMessage = prefs[Keys.ASK_COMMIT_MSG] ?: true,
            livePluginEnabled = prefs[Keys.LIVE_PLUGIN_ENABLED] ?: true
        )
    }

    suspend fun saveConfig(
        repoFullName: String,
        branch: String,
        workflowFile: String,
        personalAccessToken: String? = null
    ) {
        context.githubSecureDataStore.edit { prefs ->
            prefs[Keys.REPO] = repoFullName.trim()
            prefs[Keys.BRANCH] = branch.trim().ifBlank { "main" }
            prefs[Keys.WORKFLOW] = workflowFile.trim().ifBlank { "build-release-aab.yml" }
            if (!personalAccessToken.isNullOrBlank()) {
                prefs[Keys.ENCRYPTED_PAT] = encrypt(personalAccessToken.trim())
                prefs[Keys.AUTH_METHOD] = GitHubAuthMethod.PAT.id
            }
        }
    }

    suspend fun saveOAuthClientId(clientId: String) {
        context.githubSecureDataStore.edit { prefs ->
            prefs[Keys.OAUTH_CLIENT_ID] = clientId.trim()
        }
    }

    suspend fun saveAuthenticatedAccount(
        token: String,
        profile: GitHubAccountProfile
    ) {
        context.githubSecureDataStore.edit { prefs ->
            prefs[Keys.ENCRYPTED_PAT] = encrypt(token.trim())
            prefs[Keys.AUTH_METHOD] = profile.authMethod.id
            prefs[Keys.USERNAME] = profile.username.trim()
            prefs[Keys.DISPLAY_NAME] = profile.displayName.trim()
            prefs[Keys.AVATAR_URL] = profile.avatarUrl.trim()
            prefs[Keys.GRANTED_SCOPES] = profile.grantedScopes.joinToString(",")
            profile.rateLimitRemaining?.let { prefs[Keys.RATE_LIMIT_REMAINING] = it.toString() }
                ?: prefs.remove(Keys.RATE_LIMIT_REMAINING)
            profile.rateLimitLimit?.let { prefs[Keys.RATE_LIMIT_LIMIT] = it.toString() }
                ?: prefs.remove(Keys.RATE_LIMIT_LIMIT)
        }
    }

    suspend fun saveAskForCommitMessage(ask: Boolean) {
        context.githubSecureDataStore.edit { prefs ->
            prefs[Keys.ASK_COMMIT_MSG] = ask
        }
    }

    suspend fun saveLivePluginEnabled(enabled: Boolean) {
        context.githubSecureDataStore.edit { prefs ->
            prefs[Keys.LIVE_PLUGIN_ENABLED] = enabled
        }
    }

    suspend fun signOutAccount() {
        context.githubSecureDataStore.edit { prefs ->
            prefs.remove(Keys.ENCRYPTED_PAT)
            prefs.remove(Keys.AUTH_METHOD)
            prefs.remove(Keys.USERNAME)
            prefs.remove(Keys.DISPLAY_NAME)
            prefs.remove(Keys.AVATAR_URL)
            prefs.remove(Keys.GRANTED_SCOPES)
            prefs.remove(Keys.RATE_LIMIT_REMAINING)
            prefs.remove(Keys.RATE_LIMIT_LIMIT)
        }
    }

    suspend fun clearToken() {
        signOutAccount()
    }

    suspend fun readDecryptedToken(): String? {
        val encoded = context.githubSecureDataStore.data.first()[Keys.ENCRYPTED_PAT] ?: return null
        return runCatching { decrypt(encoded) }.getOrNull()
    }

    /**
     * Stage 14: Generic hardware-backed AES-256-GCM secret storage (used by FTP/FTPS/SFTP passwords & SSH keys).
     * Plaintext secrets are NEVER logged or stored unencrypted.
     */
    suspend fun saveEncryptedSecret(secretId: String, plaintext: String) {
        val safeId = secretId.trim().replace(Regex("""[^A-Za-z0-9._-]"""), "_")
        if (safeId.isEmpty() || plaintext.isEmpty()) return
        val prefKey = stringPreferencesKey("sec_enc_$safeId")
        val cipherText = encrypt(plaintext)
        context.githubSecureDataStore.edit { prefs ->
            prefs[prefKey] = cipherText
        }
    }

    suspend fun readEncryptedSecret(secretId: String): String? {
        val safeId = secretId.trim().replace(Regex("""[^A-Za-z0-9._-]"""), "_")
        if (safeId.isEmpty()) return null
        val prefKey = stringPreferencesKey("sec_enc_$safeId")
        val encoded = context.githubSecureDataStore.data.first()[prefKey] ?: return null
        return runCatching { decrypt(encoded) }.getOrNull()
    }

    suspend fun deleteEncryptedSecret(secretId: String) {
        val safeId = secretId.trim().replace(Regex("""[^A-Za-z0-9._-]"""), "_")
        if (safeId.isEmpty()) return
        val prefKey = stringPreferencesKey("sec_enc_$safeId")
        context.githubSecureDataStore.edit { prefs ->
            prefs.remove(prefKey)
        }
    }

    suspend fun hasEncryptedSecret(secretId: String): Boolean {
        val safeId = secretId.trim().replace(Regex("""[^A-Za-z0-9._-]"""), "_")
        if (safeId.isEmpty()) return false
        val prefKey = stringPreferencesKey("sec_enc_$safeId")
        return !context.githubSecureDataStore.data.first()[prefKey].isNullOrBlank()
    }

    suspend fun saveRemoteProfilesJson(json: String) {
        val prefKey = stringPreferencesKey("remote_server_profiles_json")
        context.githubSecureDataStore.edit { prefs ->
            prefs[prefKey] = json
        }
    }

    suspend fun readRemoteProfilesJson(): String? {
        val prefKey = stringPreferencesKey("remote_server_profiles_json")
        return context.githubSecureDataStore.data.first()[prefKey]
    }

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGen.init(spec)
        return keyGen.generateKey()
    }

    private fun encrypt(plaintext: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
        val combined = ByteArray(1 + iv.size + ciphertext.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(ciphertext, 0, combined, 1 + iv.size, ciphertext.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decrypt(encoded: String): String {
        val combined = Base64.decode(encoded, Base64.NO_WRAP)
        val ivLen = combined[0].toInt() and 0xFF
        val iv = combined.copyOfRange(1, 1 + ivLen)
        val ciphertext = combined.copyOfRange(1 + ivLen, combined.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8)
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "patchforge_github_pat_aes256"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
