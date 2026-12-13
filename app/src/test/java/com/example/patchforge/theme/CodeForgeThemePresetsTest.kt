package com.example.patchforge.theme

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.TextPrimary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CodeForgeThemePresetsTest {

    @Test
    fun allSevenCuratedPalettesExistWithUniqueIds() {
        val all = CodeForgeThemePresets.ALL
        assertEquals(7, all.size)
        assertEquals(7, all.map { it.id }.toSet().size)
        val expectedIds = setOf(
            "deep_obsidian",
            "amoled_black",
            "one_dark",
            "dracula",
            "nord",
            "gruvbox_dark",
            "clean_light"
        )
        assertEquals(expectedIds, all.map { it.id }.toSet())
    }

    @Test
    fun defaultDeepObsidianPreservesExactLegacyHexTokens() {
        val def = CodeForgeThemePresets.findById(CodeForgeThemePresets.DEFAULT_THEME_ID)
        assertEquals("deep_obsidian", def.id)
        assertTrue(def.isDark)
        assertEquals(ObsidianBg, Color(def.app.background))
        assertEquals(SlateSurface, Color(def.app.surface))
        assertEquals(TextPrimary, Color(def.app.onSurface))
    }

    @Test
    fun unknownThemeIdSafelyFallsBackToDeepObsidian() {
        val fallback = CodeForgeThemePresets.findById("non_existent_theme_xyz")
        assertEquals(CodeForgeThemePresets.DEFAULT_THEME_ID, fallback.id)
    }

    @Test
    fun allPalettesMeetWcagAaPrimaryTextContrastIncludingCleanLight() {
        val cleanLight = CodeForgeThemePresets.findById("clean_light")
        assertFalse(cleanLight.isDark)

        CodeForgeThemePresets.ALL.forEach { preset ->
            val appRatio = CodeForgeThemePresets.wcagContrastRatio(
                preset.app.onSurface,
                preset.app.background
            )
            assertTrue(
                "App theme ${preset.id} primary text contrast ($appRatio) must be >= 4.5",
                appRatio >= 4.5
            )
            val editorRatio = CodeForgeThemePresets.wcagContrastRatio(
                preset.editor.textArgb.toLong() and 0xFFFFFFFFL,
                preset.editor.backgroundArgb.toLong() and 0xFFFFFFFFL
            )
            assertTrue(
                "Editor theme ${preset.id} text contrast ($editorRatio) must be >= 4.5",
                editorRatio >= 4.5
            )
            val termRatio = CodeForgeThemePresets.wcagContrastRatio(
                preset.terminal.foreground,
                preset.terminal.background
            )
            assertTrue(
                "Terminal theme ${preset.id} text contrast ($termRatio) must be >= 4.5",
                termRatio >= 4.5
            )
            val m3 = preset.app.toMaterial3ColorScheme()
            assertEquals(Color(preset.app.background), m3.background)
            assertEquals(Color(preset.app.primary), m3.primary)
        }
    }
}
