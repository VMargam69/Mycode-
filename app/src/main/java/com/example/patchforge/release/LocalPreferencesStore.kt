package com.example.patchforge.release

import android.content.Context
import android.net.Uri
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.patchforge.guide.BeginnerMilestone
import com.example.patchforge.guide.ContextualGuideBannerCatalog
import com.example.patchforge.guide.GuideLanguage
import com.example.patchforge.plugins.BuiltInProPluginId
import com.example.patchforge.plugins.BuiltInProPlugins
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
 * and UI preferences (bilingual Odia/English diagnostic toggle, Guide Language, Beginner Walkthrough).
 */
class LocalPreferencesStore(private val context: Context) {

    private object Keys {
        val KEYSTORE_FILE_NAME = stringPreferencesKey("keystore_file_name")
        val KEYSTORE_PATH = stringPreferencesKey("keystore_internal_path")
        val KEYSTORE_ALIAS = stringPreferencesKey("keystore_alias")
        val BILINGUAL_ODIA = booleanPreferencesKey("bilingual_odia_diagnostics")
        val GUIDE_LANGUAGE = stringPreferencesKey("guide_language_pref")
        val COMPLETED_MILESTONES = stringPreferencesKey("beginner_milestones_csv")
        val EXTERNAL_PLUGIN_REGISTRY_URL = stringPreferencesKey("external_plugin_registry_url")
        val ACTIVE_EXTERNAL_THEME_ID = stringPreferencesKey("active_external_theme_plugin_id")
        val RECENT_FILES_JSON = stringPreferencesKey("recent_files_mru_json")
        val TERMINAL_HISTORY_JSON = stringPreferencesKey("terminal_command_history_json")
        val QUICK_SYMBOL_CONFIG_JSON = stringPreferencesKey("quick_symbol_bar_config_json")
        val RAINBOW_BRACKETS_ENABLED = booleanPreferencesKey("rainbow_brackets_enabled")
        val LSP_CONFIG_JSON = stringPreferencesKey("lsp_client_config_json")
        val SHOW_STEP_BY_STEP_TIPS = booleanPreferencesKey("show_step_by_step_tips")
        val DISMISSED_GUIDE_BANNERS = stringPreferencesKey("dismissed_guide_banners_csv")
        val IDE_SETTINGS_JSON = stringPreferencesKey("ide_settings_snapshot_json")
        val RECENT_PROJECTS_JSON = stringPreferencesKey("recent_projects_mru_json")
        val DISABLED_BUILTIN_PRO_PLUGINS = stringPreferencesKey("disabled_builtin_pro_plugins_csv")
        val PINNED_TOOLS_CSV = stringPreferencesKey("pinned_tools_hub_csv")
        val RECENT_TOOLS_CSV = stringPreferencesKey("recent_tools_hub_csv")
        val PINNED_GITHUB_REPOS_CSV = stringPreferencesKey("pinned_github_repos_csv")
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

    val guideLanguageFlow: Flow<GuideLanguage> = context.patchForgeDataStore.data.map { prefs ->
        GuideLanguage.fromId(prefs[Keys.GUIDE_LANGUAGE])
    }

    val completedMilestonesFlow: Flow<Set<BeginnerMilestone>> = context.patchForgeDataStore.data.map { prefs ->
        val raw = prefs[Keys.COMPLETED_MILESTONES].orEmpty()
        raw.split(',')
            .mapNotNull { token -> BeginnerMilestone.entries.firstOrNull { it.name == token.trim() } }
            .toSet()
    }

    val externalPluginRegistryUrlFlow: Flow<String?> = context.patchForgeDataStore.data.map { prefs ->
        prefs[Keys.EXTERNAL_PLUGIN_REGISTRY_URL]?.trim()?.takeIf { it.isNotEmpty() }
    }

    val activeExternalThemeIdFlow: Flow<String?> = context.patchForgeDataStore.data.map { prefs ->
        prefs[Keys.ACTIVE_EXTERNAL_THEME_ID]?.trim()?.takeIf { it.isNotEmpty() }
    }

    val recentFilesJsonFlow: Flow<String> = context.patchForgeDataStore.data.map { prefs ->
        prefs[Keys.RECENT_FILES_JSON].orEmpty()
    }

    val terminalHistoryJsonFlow: Flow<String> = context.patchForgeDataStore.data.map { prefs ->
        prefs[Keys.TERMINAL_HISTORY_JSON].orEmpty()
    }

    val quickSymbolConfigJsonFlow: Flow<String> = context.patchForgeDataStore.data.map { prefs ->
        prefs[Keys.QUICK_SYMBOL_CONFIG_JSON].orEmpty()
    }

    val rainbowBracketsEnabledFlow: Flow<Boolean> = context.patchForgeDataStore.data.map { prefs ->
        prefs[Keys.RAINBOW_BRACKETS_ENABLED] ?: true
    }

    val lspConfigJsonFlow: Flow<String> = context.patchForgeDataStore.data.map { prefs ->
        prefs[Keys.LSP_CONFIG_JSON].orEmpty()
    }

    val showStepByStepTipsFlow: Flow<Boolean> = context.patchForgeDataStore.data.map { prefs ->
        prefs[Keys.SHOW_STEP_BY_STEP_TIPS] ?: true
    }

    val dismissedGuideBannersFlow: Flow<Set<String>> = context.patchForgeDataStore.data.map { prefs ->
        ContextualGuideBannerCatalog.decodeDismissedCsv(prefs[Keys.DISMISSED_GUIDE_BANNERS])
    }

    val ideSettingsJsonFlow: Flow<String> = context.patchForgeDataStore.data.map { prefs ->
        prefs[Keys.IDE_SETTINGS_JSON].orEmpty()
    }

    val recentProjectsJsonFlow: Flow<String> = context.patchForgeDataStore.data.map { prefs ->
        prefs[Keys.RECENT_PROJECTS_JSON].orEmpty()
    }

    val enabledBuiltInProPluginsFlow: Flow<Set<BuiltInProPluginId>> = context.patchForgeDataStore.data.map { prefs ->
        BuiltInProPlugins.decodeEnabledFromDisabledCsv(prefs[Keys.DISABLED_BUILTIN_PRO_PLUGINS])
    }

    val pinnedToolsFlow: Flow<List<String>> = context.patchForgeDataStore.data.map { prefs ->
        decodeCsvList(prefs[Keys.PINNED_TOOLS_CSV])
    }

    val recentToolsFlow: Flow<List<String>> = context.patchForgeDataStore.data.map { prefs ->
        decodeCsvList(prefs[Keys.RECENT_TOOLS_CSV])
    }

    val pinnedGitHubReposFlow: Flow<Set<String>> = context.patchForgeDataStore.data.map { prefs ->
        decodeCsvList(prefs[Keys.PINNED_GITHUB_REPOS_CSV]).toSet()
    }

    suspend fun setRecentFilesJson(rawJson: String) {
        context.patchForgeDataStore.edit { prefs ->
            prefs[Keys.RECENT_FILES_JSON] = rawJson
        }
    }

    suspend fun setRecentProjectsJson(rawJson: String) {
        context.patchForgeDataStore.edit { prefs ->
            prefs[Keys.RECENT_PROJECTS_JSON] = rawJson
        }
    }

    suspend fun setBuiltInProPluginEnabled(pluginId: BuiltInProPluginId, enabled: Boolean) {
        context.patchForgeDataStore.edit { prefs ->
            val currentEnabled = BuiltInProPlugins.decodeEnabledFromDisabledCsv(
                prefs[Keys.DISABLED_BUILTIN_PRO_PLUGINS]
            ).toMutableSet()
            if (enabled) currentEnabled.add(pluginId) else currentEnabled.remove(pluginId)
            prefs[Keys.DISABLED_BUILTIN_PRO_PLUGINS] = BuiltInProPlugins.encodeDisabledCsv(currentEnabled)
        }
    }

    suspend fun togglePinnedTool(toolId: String, maxPinned: Int = 5) {
        val clean = toolId.trim()
        if (clean.isEmpty()) return
        context.patchForgeDataStore.edit { prefs ->
            val list = decodeCsvList(prefs[Keys.PINNED_TOOLS_CSV]).toMutableList()
            if (!list.remove(clean)) {
                list.add(0, clean)
            }
            prefs[Keys.PINNED_TOOLS_CSV] = list.take(maxPinned).joinToString(",")
        }
    }

    suspend fun recordRecentTool(toolId: String, maxRecent: Int = 5) {
        val clean = toolId.trim()
        if (clean.isEmpty()) return
        context.patchForgeDataStore.edit { prefs ->
            val list = decodeCsvList(prefs[Keys.RECENT_TOOLS_CSV]).toMutableList()
            list.remove(clean)
            list.add(0, clean)
            prefs[Keys.RECENT_TOOLS_CSV] = list.take(maxRecent).joinToString(",")
        }
    }

    suspend fun togglePinnedGitHubRepo(repoFullName: String) {
        val clean = repoFullName.trim()
        if (clean.isEmpty()) return
        context.patchForgeDataStore.edit { prefs ->
            val set = decodeCsvList(prefs[Keys.PINNED_GITHUB_REPOS_CSV]).toMutableList()
            if (!set.remove(clean)) {
                set.add(0, clean)
            }
            prefs[Keys.PINNED_GITHUB_REPOS_CSV] = set.joinToString(",")
        }
    }

    private fun decodeCsvList(raw: String?): List<String> =
        raw.orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }.distinct()

    suspend fun setIdeSettingsJson(rawJson: String) {
        context.patchForgeDataStore.edit { prefs ->
            prefs[Keys.IDE_SETTINGS_JSON] = rawJson
        }
    }

    suspend fun setTerminalHistoryJson(rawJson: String) {
        context.patchForgeDataStore.edit { prefs ->
            prefs[Keys.TERMINAL_HISTORY_JSON] = rawJson
        }
    }

    suspend fun setQuickSymbolConfigJson(rawJson: String) {
        context.patchForgeDataStore.edit { prefs ->
            prefs[Keys.QUICK_SYMBOL_CONFIG_JSON] = rawJson
        }
    }

    suspend fun setRainbowBracketsEnabled(enabled: Boolean) {
        context.patchForgeDataStore.edit { prefs ->
            prefs[Keys.RAINBOW_BRACKETS_ENABLED] = enabled
        }
    }

    suspend fun setLspConfigJson(rawJson: String) {
        context.patchForgeDataStore.edit { prefs ->
            prefs[Keys.LSP_CONFIG_JSON] = rawJson
        }
    }

    suspend fun setShowStepByStepTips(enabled: Boolean) {
        context.patchForgeDataStore.edit { prefs ->
            prefs[Keys.SHOW_STEP_BY_STEP_TIPS] = enabled
        }
    }

    suspend fun dismissGuideBanner(bannerKey: String) {
        val cleaned = bannerKey.trim()
        if (cleaned.isEmpty()) return
        context.patchForgeDataStore.edit { prefs ->
            val current = ContextualGuideBannerCatalog.decodeDismissedCsv(prefs[Keys.DISMISSED_GUIDE_BANNERS])
                .toMutableSet()
            current.add(cleaned)
            prefs[Keys.DISMISSED_GUIDE_BANNERS] = ContextualGuideBannerCatalog.encodeDismissedCsv(current)
        }
    }

    suspend fun resetDismissedGuideBanners() {
        context.patchForgeDataStore.edit { prefs ->
            prefs.remove(Keys.DISMISSED_GUIDE_BANNERS)
            prefs[Keys.SHOW_STEP_BY_STEP_TIPS] = true
        }
    }

    suspend fun setExternalPluginRegistryUrl(url: String) {
        context.patchForgeDataStore.edit { prefs ->
            val cleaned = url.trim()
            if (cleaned.isEmpty()) prefs.remove(Keys.EXTERNAL_PLUGIN_REGISTRY_URL)
            else prefs[Keys.EXTERNAL_PLUGIN_REGISTRY_URL] = cleaned
        }
    }

    suspend fun setActiveExternalThemeId(pluginId: String?) {
        context.patchForgeDataStore.edit { prefs ->
            val cleaned = pluginId?.trim().orEmpty()
            if (cleaned.isEmpty()) prefs.remove(Keys.ACTIVE_EXTERNAL_THEME_ID)
            else prefs[Keys.ACTIVE_EXTERNAL_THEME_ID] = cleaned
        }
    }

    suspend fun setBilingualOdia(enabled: Boolean) {
        context.patchForgeDataStore.edit { prefs ->
            prefs[Keys.BILINGUAL_ODIA] = enabled
        }
    }

    suspend fun setGuideLanguage(language: GuideLanguage) {
        context.patchForgeDataStore.edit { prefs ->
            prefs[Keys.GUIDE_LANGUAGE] = language.id
        }
    }

    suspend fun markMilestoneCompleted(milestone: BeginnerMilestone) {
        context.patchForgeDataStore.edit { prefs ->
            val current = prefs[Keys.COMPLETED_MILESTONES].orEmpty()
                .split(',')
                .filter { it.isNotBlank() }
                .toMutableSet()
            current.add(milestone.name)
            prefs[Keys.COMPLETED_MILESTONES] = current.joinToString(",")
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
