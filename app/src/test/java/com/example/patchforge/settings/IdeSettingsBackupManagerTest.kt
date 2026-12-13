package com.example.patchforge.settings

import com.example.patchforge.guide.GuideLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IdeSettingsBackupManagerTest {

    @Test
    fun exportAndImportRoundTripPreservesAllSettingsWithZeroSecrets() {
        val original = IdeSettingsSnapshot(
            appThemeId = "clean_light",
            editorThemeId = "dracula",
            terminalThemeId = "nord",
            autosaveEnabled = true,
            autosaveDelayMs = 2500L,
            formatOnSave = true,
            wordWrap = false,
            fontSizeSp = 16,
            tabSize = 2,
            showSpaces = true,
            showIndentGuides = false,
            rainbowBrackets = false,
            inlineColorChips = true,
            emmetEnabled = true,
            tagAutoRename = false,
            terminalFontSizeSp = 15,
            terminalCursorStyle = TerminalCursorStyle.BAR,
            confirmTerminalClose = false,
            guideLanguage = GuideLanguage.ODIA,
            showStepByStepTips = false
        )

        val json = IdeSettingsBackupManager.exportToJson(original)
        assertFalse("Exported settings.json must NEVER contain secret keys", IdeSettingsBackupManager.containsForbiddenSecretKeys(json))
        assertFalse(json.contains("ghp_"))
        assertFalse(json.contains("password"))
        assertFalse(json.contains("privateKey"))

        val imported = IdeSettingsBackupManager.importFromJson(json)
        assertTrue(imported is IdeSettingsImportResult.Success)
        val success = imported as IdeSettingsImportResult.Success
        assertTrue(success.warnings.isEmpty())
        assertEquals(original, success.snapshot)
    }

    @Test
    fun importClampsOutOfRangeValuesAndFallsBackUnknownEnumsWithWarnings() {
        val messyJson = """
            {
              "schemaVersion": 1,
              "appThemeId": "unknown_galaxy",
              "editorThemeId": "one_dark",
              "terminalThemeId": "ghost_theme",
              "fontSizeSp": 999,
              "terminalFontSizeSp": 2,
              "tabSize": 7,
              "autosaveDelayMs": 50,
              "terminalCursorStyle": "LASER",
              "guideLanguage": "KLINGON"
            }
        """.trimIndent()

        val result = IdeSettingsBackupManager.importFromJson(messyJson)
        assertTrue(result is IdeSettingsImportResult.Success)
        val success = result as IdeSettingsImportResult.Success
        val snap = success.snapshot
        assertEquals("deep_obsidian", snap.appThemeId)
        assertEquals("one_dark", snap.editorThemeId)
        assertEquals("deep_obsidian", snap.terminalThemeId)
        assertEquals(28, snap.fontSizeSp)
        assertEquals(10, snap.terminalFontSizeSp)
        assertEquals(8, snap.tabSize)
        assertEquals(500L, snap.autosaveDelayMs)
        assertEquals(TerminalCursorStyle.BLOCK, snap.terminalCursorStyle)
        assertEquals(GuideLanguage.BILINGUAL, snap.guideLanguage)
        assertTrue("Expected warnings for unknown theme/cursor/language/clamped values", success.warnings.size >= 4)
    }

    @Test
    fun malformedJsonReturnsCalmBilingualErrorWithoutCrash() {
        val bad = IdeSettingsBackupManager.importFromJson("{ not valid json !!!")
        assertTrue(bad is IdeSettingsImportResult.Error)
        val err = bad as IdeSettingsImportResult.Error
        assertTrue(err.messageEn.contains("Invalid settings.json"))
        assertTrue(err.messageOdia.isNotBlank())
    }

    @Test
    fun forbiddenSecretDetectorFlagsLeakedCredentialKeys() {
        val unsafe = """{"githubToken": "ghp_12345", "appThemeId": "nord"}"""
        assertTrue(IdeSettingsBackupManager.containsForbiddenSecretKeys(unsafe))
        val safe = IdeSettingsBackupManager.exportToJson(IdeSettingsSnapshot())
        assertFalse(IdeSettingsBackupManager.containsForbiddenSecretKeys(safe))
    }
}
