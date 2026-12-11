package com.example.patchforge.plugin.github

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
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
 * Encrypts and persists the GitHub Personal Access Token (PAT) using Android Keystore AES-256-GCM
 * inside app-private DataStore. Tokens are NEVER logged or stored in plaintext.
 */
class SecureTokenStore(private val context: Context) {

    private object Keys {
        val REPO = stringPreferencesKey("gh_repo")
        val BRANCH = stringPreferencesKey("gh_branch")
        val WORKFLOW = stringPreferencesKey("gh_workflow")
        val ENCRYPTED_PAT = stringPreferencesKey("gh_pat_enc")
    }

    val configFlow: Flow<GitHubActionsConfig> = context.githubSecureDataStore.data.map { prefs ->
        GitHubActionsConfig(
            repoFullName = prefs[Keys.REPO].orEmpty(),
            branch = prefs[Keys.BRANCH]?.ifBlank { "main" } ?: "main",
            workflowFile = prefs[Keys.WORKFLOW]?.ifBlank { "build-release-aab.yml" } ?: "build-release-aab.yml",
            hasTokenSaved = !prefs[Keys.ENCRYPTED_PAT].isNullOrBlank()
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
            }
        }
    }

    suspend fun clearToken() {
        context.githubSecureDataStore.edit { prefs ->
            prefs.remove(Keys.ENCRYPTED_PAT)
        }
    }

    suspend fun readDecryptedToken(): String? {
        val encoded = context.githubSecureDataStore.data.first()[Keys.ENCRYPTED_PAT] ?: return null
        return runCatching { decrypt(encoded) }.getOrNull()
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
