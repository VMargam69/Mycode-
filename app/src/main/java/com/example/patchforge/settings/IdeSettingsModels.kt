package com.example.patchforge.settings

import androidx.compose.runtime.Immutable
import com.example.patchforge.guide.GuideLanguage
import com.example.patchforge.theme.CodeForgeThemePresets

enum class TerminalCursorStyle(val id: String, val labelEn: String, val labelOdia: String) {
    BLOCK("block", "Block █", "ବ୍ଲକ୍ █"),
    UNDERLINE("underline", "Underline _", "ଅଣ୍ଡରଲାଇନ୍ _"),
    BAR("bar", "Bar │", "ବାର୍ │");

    companion object {
        fun fromId(id: String?): TerminalCursorStyle =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) } ?: BLOCK

        fun isValidId(id: String?): Boolean =
            !id.isNullOrBlank() && entries.any { it.id.equals(id.trim(), ignoreCase = true) }
    }
}

/**
 * Versioned IDE Settings Snapshot persisted to DataStore and exported/restored via `settings.json`.
 *
 * SECURITY INVARIANT:
 * This model intentionally contains ZERO credentials, tokens, passwords, SSH private keys,
 * or App Lock PIN hashes so `settings.json` exports can be safely backed up or shared.
 */
@Immutable
data class IdeSettingsSnapshot(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    // General
    val guideLanguage: GuideLanguage = GuideLanguage.BILINGUAL,
    val showStepByStepTips: Boolean = true,
    val confirmBeforeExit: Boolean = true,
    val restoreLastSessionOnStartup: Boolean = true,
    // Editor
    val autosaveEnabled: Boolean = true,
    val autosaveDelayMs: Long = 1500L,
    val formatOnSave: Boolean = false,
    val wordWrap: Boolean = false,
    val fontSizeSp: Int = 14,
    val tabSize: Int = 4,
    val showSpaces: Boolean = false,
    val showIndentGuides: Boolean = true,
    val rainbowBrackets: Boolean = true,
    val inlineColorChips: Boolean = true,
    val emmetEnabled: Boolean = true,
    val tagAutoRename: Boolean = true,
    // Terminal
    val terminalFontSizeSp: Int = 13,
    val terminalCursorStyle: TerminalCursorStyle = TerminalCursorStyle.BLOCK,
    val confirmTerminalClose: Boolean = true,
    // Theme (Independent App / Editor / Terminal palettes)
    val appThemeId: String = CodeForgeThemePresets.DEFAULT_THEME_ID,
    val editorThemeId: String = CodeForgeThemePresets.DEFAULT_THEME_ID,
    val terminalThemeId: String = CodeForgeThemePresets.DEFAULT_THEME_ID
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
        const val MIN_EDITOR_FONT_SP = 10
        const val MAX_EDITOR_FONT_SP = 28
        const val MIN_TERMINAL_FONT_SP = 10
        const val MAX_TERMINAL_FONT_SP = 24
        const val MIN_AUTOSAVE_DELAY_MS = 500L
        const val MAX_AUTOSAVE_DELAY_MS = 30_000L
        val ALLOWED_TAB_SIZES: Set<Int> = setOf(2, 4, 8)

        val DEFAULT = IdeSettingsSnapshot()
    }
}

sealed interface IdeSettingsImportResult {
    data class Success(
        val snapshot: IdeSettingsSnapshot,
        val warnings: List<String> = emptyList()
    ) : IdeSettingsImportResult

    data class Error(
        val messageEn: String,
        val messageOdia: String
    ) : IdeSettingsImportResult
}
