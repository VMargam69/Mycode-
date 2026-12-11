package com.example.patchforge.release

import android.content.Context
import android.net.Uri
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

private val Context.patchForgeDataStore by preferencesDataStore(name = "patchforge_prefs")

data class KeystoreMetadata(
    val fileName: String,
    val internalPath: String,
    val keyAlias: String
)

/**
 * Persists app-private Keystore file + alias metadata (never logs or stores passwords)
 * and UI preferences (e.g., bilingual Odia/English diagnostic toggle).
 */
class LocalPreferencesStore(private val context: Context) {

    private object Keys {
        val KEYSTORE_FILE_NAME = stringPreferencesKey("keystore_file_name")
        val KEYSTORE_PATH = stringPreferencesKey("keystore_internal_path")
        val KEYSTORE_ALIAS = stringPreferencesKey("keystore_alias")
        val BILINGUAL_ODIA = booleanPreferencesKey("bilingual_odia_diagnostics")
    }

    val keystoreMetadataFlow: Flow<KeystoreMetadata?> = context.patchForgeDataStore.data.map { prefs ->
        val path = prefs[Keys.KEYSTORE_PATH]
        val name = prefs[Keys.KEYSTORE_FILE_NAME]
        val alias = prefs[Keys.KEYSTORE_ALIAS].orEmpty()
        if (!path.isNullOrBlank() && !name.isNullOrBlank() && File(path).exists()) {
            KeystoreMetadata(fileName = name, internalPath = path, keyAlias = alias)
        } else {
            null
        }
    }

    val bilingualOdiaFlow: Flow<Boolean> = context.patchForgeDataStore.data.map { prefs ->
        prefs[Keys.BILINGUAL_ODIA] ?: true
    }

    suspend fun setBilingualOdia(enabled: Boolean) {
        context.patchForgeDataStore.edit { prefs ->
            prefs[Keys.BILINGUAL_ODIA] = enabled
        }
    }

    /**
     * Copies a user-selected `.jks` or `.keystore` into app-private `filesDir/keystores/`
     * and stores only path + alias metadata (never logs secrets or passwords).
     */
    suspend fun importKeystore(
        uri: Uri,
        displayName: String,
        alias: String
    ): KeystoreMetadata = withContext(Dispatchers.IO) {
        val safeName = displayName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            .ifBlank { "release_keystore.jks" }
        val keystoreDir = File(context.filesDir, "keystores").apply { mkdirs() }
        val destFile = File(keystoreDir, safeName)

        val input = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("Could not read selected keystore file")
        input.use { stream ->
            FileOutputStream(destFile).use { fos ->
                stream.copyTo(fos)
                fos.fd.sync()
            }
        }

        val meta = KeystoreMetadata(
            fileName = safeName,
            internalPath = destFile.absolutePath,
            keyAlias = alias.trim()
        )
        context.patchForgeDataStore.edit { prefs ->
            prefs[Keys.KEYSTORE_FILE_NAME] = meta.fileName
            prefs[Keys.KEYSTORE_PATH] = meta.internalPath
            prefs[Keys.KEYSTORE_ALIAS] = meta.keyAlias
        }
        meta
    }

    suspend fun updateKeystoreAlias(alias: String) {
        context.patchForgeDataStore.edit { prefs ->
            prefs[Keys.KEYSTORE_ALIAS] = alias.trim()
        }
    }

    suspend fun clearKeystore() = withContext(Dispatchers.IO) {
        context.patchForgeDataStore.edit { prefs ->
            val oldPath = prefs[Keys.KEYSTORE_PATH]
            if (!oldPath.isNullOrBlank()) {
                runCatching { File(oldPath).delete() }
            }
            prefs.remove(Keys.KEYSTORE_FILE_NAME)
            prefs.remove(Keys.KEYSTORE_PATH)
            prefs.remove(Keys.KEYSTORE_ALIAS)
        }
    }
}
