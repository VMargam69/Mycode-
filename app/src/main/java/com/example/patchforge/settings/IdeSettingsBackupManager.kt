package com.example.patchforge.settings

import com.example.patchforge.extplugins.ExternalPluginJsonHelpers
import com.example.patchforge.extplugins.SimpleJsonValue
import com.example.patchforge.guide.GuideLanguage
import com.example.patchforge.theme.CodeForgeThemePresets
import java.util.Locale

/**
 * Pure-JVM, zero-dependency `settings.json` serializer, validator, and security-enforced backup manager.
 * - Exports clean, human-readable JSON with strictly whitelisted non-secret keys.
 * - Imports/validates user-edited `settings.json`, clamping out-of-range numeric values
 *   and cleanly ignoring unknown/secret fields while reporting friendly Odia + English errors on syntax failure.
 */
object IdeSettingsBackupManager {

    /**
     * Substrings/keys that MUST NEVER be exported into `settings.json` backups.
     */
    val FORBIDDEN_SECRET_KEYS: Set<String> = setOf(
        "githubpat",
        "github_pat",
        "githubtoken",
        "github_token",
        "oauthtoken",
        "oauth_token",
        "accesstoken",
        "access_token",
        "refreshtoken",
        "refresh_token",
        "password",
        "ftppassword",
        "sftppassword",
        "sshkey",
        "ssh_key",
        "privatekey",
        "private_key",
        "passphrase",
        "applockpin",
        "app_lock_pin",
        "pinhash",
        "pin_hash",
        "keystorepassword",
        "secret"
    )

    fun exportToJson(snapshot: IdeSettingsSnapshot): String {
        val safe = sanitize(snapshot).first
        return buildString {
            append("{\n")
            append("  \"schemaVersion\": ").append(IdeSettingsSnapshot.CURRENT_SCHEMA_VERSION).append(",\n")
            append("  \"general\": {\n")
            append("    \"guideLanguage\": \"").append(escapeJson(safe.guideLanguage.id)).append("\",\n")
            append("    \"showStepByStepTips\": ").append(safe.showStepByStepTips).append(",\n")
            append("    \"confirmBeforeExit\": ").append(safe.confirmBeforeExit).append(",\n")
            append("    \"restoreLastSessionOnStartup\": ").append(safe.restoreLastSessionOnStartup).append("\n")
            append("  },\n")
            append("  \"editor\": {\n")
            append("    \"autosaveEnabled\": ").append(safe.autosaveEnabled).append(",\n")
            append("    \"autosaveDelayMs\": ").append(safe.autosaveDelayMs).append(",\n")
            append("    \"formatOnSave\": ").append(safe.formatOnSave).append(",\n")
            append("    \"wordWrap\": ").append(safe.wordWrap).append(",\n")
            append("    \"fontSizeSp\": ").append(safe.fontSizeSp).append(",\n")
            append("    \"tabSize\": ").append(safe.tabSize).append(",\n")
            append("    \"showSpaces\": ").append(safe.showSpaces).append(",\n")
            append("    \"showIndentGuides\": ").append(safe.showIndentGuides).append(",\n")
            append("    \"rainbowBrackets\": ").append(safe.rainbowBrackets).append(",\n")
            append("    \"inlineColorChips\": ").append(safe.inlineColorChips).append(",\n")
            append("    \"emmetEnabled\": ").append(safe.emmetEnabled).append(",\n")
            append("    \"tagAutoRename\": ").append(safe.tagAutoRename).append("\n")
            append("  },\n")
            append("  \"terminal\": {\n")
            append("    \"terminalFontSizeSp\": ").append(safe.terminalFontSizeSp).append(",\n")
            append("    \"terminalCursorStyle\": \"").append(escapeJson(safe.terminalCursorStyle.id)).append("\",\n")
            append("    \"confirmTerminalClose\": ").append(safe.confirmTerminalClose).append("\n")
            append("  },\n")
            append("  \"theme\": {\n")
            append("    \"appThemeId\": \"").append(escapeJson(safe.appThemeId)).append("\",\n")
            append("    \"editorThemeId\": \"").append(escapeJson(safe.editorThemeId)).append("\",\n")
            append("    \"terminalThemeId\": \"").append(escapeJson(safe.terminalThemeId)).append("\"\n")
            append("  }\n")
            append("}")
        }
    }

    fun importFromJson(rawJson: String): IdeSettingsImportResult {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) {
            return IdeSettingsImportResult.Error(
                messageEn = "settings.json is empty.",
                messageOdia = "settings.json ଖାଲି ଅଛି। ଦୟାକରି ସଠିକ୍ JSON ଦିଅନ୍ତୁ।"
            )
        }

        val parsedElement = ExternalPluginJsonHelpers.parseValueOrNull(trimmed)
            ?: return IdeSettingsImportResult.Error(
                messageEn = "Invalid settings.json syntax — check commas, quotes, or braces.",
                messageOdia = "ଭୁଲ୍ settings.json ଫର୍ମାଟ୍ — କମା, କୋଟ୍ସ କିମ୍ବା ବ୍ରାକେଟ୍ ଯାଞ୍ଚ କରନ୍ତୁ।"
            )

        val root = parsedElement as? SimpleJsonValue.Obj ?: return IdeSettingsImportResult.Error(
            messageEn = "settings.json root must be a JSON object { ... }.",
            messageOdia = "settings.json ର ଆରମ୍ଭ ଓ ଶେଷ { ... } ଅବଜେକ୍ଟ ହେବା ଦରକାର।"
        )

        val warnings = mutableListOf<String>()
        val generalObj = (root.entries["general"] as? SimpleJsonValue.Obj) ?: root
        val editorObj = (root.entries["editor"] as? SimpleJsonValue.Obj) ?: root
        val terminalObj = (root.entries["terminal"] as? SimpleJsonValue.Obj) ?: root
        val themeObj = (root.entries["theme"] as? SimpleJsonValue.Obj) ?: root

        if (containsForbiddenSecretKeys(root)) {
            warnings += "Sensitive credential keys found in input were ignored for security."
        }

        val defaults = IdeSettingsSnapshot.DEFAULT

        val rawLang = generalObj.stringOrNull("guideLanguage")
        val guideLanguage = if (rawLang != null) {
            val matched = GuideLanguage.entries.firstOrNull {
                it.id.equals(rawLang, ignoreCase = true) || it.name.equals(rawLang, ignoreCase = true)
            }
            if (matched == null) {
                warnings += "Unknown guideLanguage '$rawLang'; fell back to bilingual."
                GuideLanguage.BILINGUAL
            } else {
                matched
            }
        } else {
            defaults.guideLanguage
        }

        val rawAppTheme = themeObj.stringOrNull("appThemeId")
        val appThemeId = resolveThemeWithWarning("appThemeId", rawAppTheme, defaults.appThemeId, warnings)
        val rawEditorTheme = themeObj.stringOrNull("editorThemeId")
        val editorThemeId = resolveThemeWithWarning("editorThemeId", rawEditorTheme, defaults.editorThemeId, warnings)
        val rawTerminalTheme = themeObj.stringOrNull("terminalThemeId")
        val terminalThemeId = resolveThemeWithWarning("terminalThemeId", rawTerminalTheme, defaults.terminalThemeId, warnings)

        val rawCursor = terminalObj.stringOrNull("terminalCursorStyle")
        val cursorStyle = if (rawCursor != null) {
            if (!TerminalCursorStyle.isValidId(rawCursor)) {
                warnings += "Unknown terminalCursorStyle '$rawCursor'; fell back to block."
                TerminalCursorStyle.BLOCK
            } else {
                TerminalCursorStyle.fromId(rawCursor)
            }
        } else {
            defaults.terminalCursorStyle
        }

        val candidate = IdeSettingsSnapshot(
            schemaVersion = IdeSettingsSnapshot.CURRENT_SCHEMA_VERSION,
            guideLanguage = guideLanguage,
            showStepByStepTips = generalObj.boolOrNull("showStepByStepTips") ?: defaults.showStepByStepTips,
            confirmBeforeExit = generalObj.boolOrNull("confirmBeforeExit") ?: defaults.confirmBeforeExit,
            restoreLastSessionOnStartup = generalObj.boolOrNull("restoreLastSessionOnStartup") ?: defaults.restoreLastSessionOnStartup,
            autosaveEnabled = editorObj.boolOrNull("autosaveEnabled") ?: defaults.autosaveEnabled,
            autosaveDelayMs = editorObj.longOrNull("autosaveDelayMs") ?: defaults.autosaveDelayMs,
            formatOnSave = editorObj.boolOrNull("formatOnSave") ?: defaults.formatOnSave,
            wordWrap = editorObj.boolOrNull("wordWrap") ?: defaults.wordWrap,
            fontSizeSp = editorObj.intOrNull("fontSizeSp") ?: defaults.fontSizeSp,
            tabSize = editorObj.intOrNull("tabSize") ?: defaults.tabSize,
            showSpaces = editorObj.boolOrNull("showSpaces") ?: defaults.showSpaces,
            showIndentGuides = editorObj.boolOrNull("showIndentGuides") ?: defaults.showIndentGuides,
            rainbowBrackets = editorObj.boolOrNull("rainbowBrackets") ?: defaults.rainbowBrackets,
            inlineColorChips = editorObj.boolOrNull("inlineColorChips") ?: defaults.inlineColorChips,
            emmetEnabled = editorObj.boolOrNull("emmetEnabled") ?: defaults.emmetEnabled,
            tagAutoRename = editorObj.boolOrNull("tagAutoRename") ?: defaults.tagAutoRename,
            terminalFontSizeSp = terminalObj.intOrNull("terminalFontSizeSp") ?: defaults.terminalFontSizeSp,
            terminalCursorStyle = cursorStyle,
            confirmTerminalClose = terminalObj.boolOrNull("confirmTerminalClose") ?: defaults.confirmTerminalClose,
            appThemeId = appThemeId,
            editorThemeId = editorThemeId,
            terminalThemeId = terminalThemeId
        )

        val (sanitized, clampWarnings) = sanitize(candidate)
        warnings.addAll(clampWarnings)

        return IdeSettingsImportResult.Success(
            snapshot = sanitized,
            warnings = warnings
        )
    }

    fun sanitize(snapshot: IdeSettingsSnapshot): Pair<IdeSettingsSnapshot, List<String>> {
        val warnings = mutableListOf<String>()

        val clampedFont = snapshot.fontSizeSp.coerceIn(
            IdeSettingsSnapshot.MIN_EDITOR_FONT_SP,
            IdeSettingsSnapshot.MAX_EDITOR_FONT_SP
        )
        if (clampedFont != snapshot.fontSizeSp) {
            warnings += "fontSizeSp clamped from ${snapshot.fontSizeSp} to $clampedFont."
        }

        val clampedTermFont = snapshot.terminalFontSizeSp.coerceIn(
            IdeSettingsSnapshot.MIN_TERMINAL_FONT_SP,
            IdeSettingsSnapshot.MAX_TERMINAL_FONT_SP
        )
        if (clampedTermFont != snapshot.terminalFontSizeSp) {
            warnings += "terminalFontSizeSp clamped from ${snapshot.terminalFontSizeSp} to $clampedTermFont."
        }

        val validTabSize = if (snapshot.tabSize in IdeSettingsSnapshot.ALLOWED_TAB_SIZES) {
            snapshot.tabSize
        } else {
            val nearest = IdeSettingsSnapshot.ALLOWED_TAB_SIZES.minByOrNull { kotlin.math.abs(it - snapshot.tabSize) } ?: 4
            warnings += "tabSize ${snapshot.tabSize} adjusted to supported value $nearest."
            nearest
        }

        val clampedAutosave = snapshot.autosaveDelayMs.coerceIn(
            IdeSettingsSnapshot.MIN_AUTOSAVE_DELAY_MS,
            IdeSettingsSnapshot.MAX_AUTOSAVE_DELAY_MS
        )
        if (clampedAutosave != snapshot.autosaveDelayMs) {
            warnings += "autosaveDelayMs clamped from ${snapshot.autosaveDelayMs} to $clampedAutosave."
        }

        val sanitized = snapshot.copy(
            schemaVersion = IdeSettingsSnapshot.CURRENT_SCHEMA_VERSION,
            fontSizeSp = clampedFont,
            terminalFontSizeSp = clampedTermFont,
            tabSize = validTabSize,
            autosaveDelayMs = clampedAutosave,
            appThemeId = CodeForgeThemePresets.findById(snapshot.appThemeId).id,
            editorThemeId = CodeForgeThemePresets.findById(snapshot.editorThemeId).id,
            terminalThemeId = CodeForgeThemePresets.findById(snapshot.terminalThemeId).id
        )
        return sanitized to warnings
    }

    fun containsForbiddenSecretKeys(rawJson: String): Boolean {
        val parsed = ExternalPluginJsonHelpers.parseValueOrNull(rawJson) ?: return false
        return containsForbiddenSecretKeys(parsed)
    }

    private fun containsForbiddenSecretKeys(element: SimpleJsonValue): Boolean {
        val obj = element as? SimpleJsonValue.Obj ?: return false
        for ((key, value) in obj.entries) {
            val normalized = key.lowercase(Locale.US).replace("-", "_")
            if (FORBIDDEN_SECRET_KEYS.any { forbidden -> normalized == forbidden || normalized.contains(forbidden) }) {
                return true
            }
            if (value is SimpleJsonValue.Obj && containsForbiddenSecretKeys(value)) {
                return true
            }
        }
        return false
    }

    private fun resolveThemeWithWarning(
        fieldName: String,
        raw: String?,
        fallback: String,
        warnings: MutableList<String>
    ): String {
        if (raw == null) return fallback
        return if (CodeForgeThemePresets.isValidId(raw)) {
            CodeForgeThemePresets.findById(raw).id
        } else {
            warnings += "Unknown $fieldName '$raw'; fell back to '$fallback'."
            fallback
        }
    }

    private fun SimpleJsonValue.Obj.stringOrNull(key: String): String? =
        (this.entries[key] as? SimpleJsonValue.Str)?.value?.trim()

    private fun SimpleJsonValue.Obj.boolOrNull(key: String): Boolean? =
        (this.entries[key] as? SimpleJsonValue.Bool)?.value

    private fun SimpleJsonValue.Obj.intOrNull(key: String): Int? =
        when (val v = this.entries[key]) {
            is SimpleJsonValue.Num -> v.raw.toIntOrNull() ?: v.raw.toDoubleOrNull()?.toInt()
            else -> null
        }

    private fun SimpleJsonValue.Obj.longOrNull(key: String): Long? =
        when (val v = this.entries[key]) {
            is SimpleJsonValue.Num -> v.raw.toLongOrNull() ?: v.raw.toDoubleOrNull()?.toLong()
            else -> null
        }

    private fun escapeJson(s: String): String = buildString(s.length + 8) {
        for (c in s) {
            when (c) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(c)
            }
        }
    }
}
