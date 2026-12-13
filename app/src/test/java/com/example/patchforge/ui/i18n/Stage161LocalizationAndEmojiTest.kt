package com.example.patchforge.ui.i18n

import com.example.patchforge.guide.ContextualGuideBannerCatalog
import com.example.patchforge.guide.GuideLanguage
import com.example.patchforge.settings.IdeSettingsBackupManager
import com.example.patchforge.settings.IdeSettingsImportResult
import com.example.patchforge.settings.IdeSettingsSnapshot
import java.io.File
import java.text.Normalizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Stage 16.1 Verification Suite:
 * 1. Verifies ZERO raw Unicode emojis across all IdeUiStrings, ContextualGuideBannerCatalog,
 *    and active UI Composables (replacing cluttered emojis with Material 3 vector icons).
 * 2. Verifies 100% Odia UTF-8 NFC localization coverage across all IdeStrKey entries and
 *    dynamic formatters (`ODIA`, `ENGLISH`, `BILINGUAL`).
 * 3. Verifies `confirmTerminalClose` & `confirmBeforeExit` persist cleanly in `settings.json`
 *    backup/restore and reset properly on `IdeSettingsSnapshot.DEFAULT`.
 */
class Stage161LocalizationAndEmojiTest {

    private val rawEmojiRegex = Regex("[\\u2600-\\u27BF\\u23F0-\\u23FA\\uFE0F]|[\\uD83C-\\uD83E][\\uDC00-\\uDFFF]")
    private val odiaUnicodeRegex = Regex("[\\u0B00-\\u0B7F]")

    @Test
    fun allIdeStrKeys_haveNonBlankNormalizedOdiaAndEnglish_withZeroEmojis() {
        assertTrue("Expected comprehensive IdeStrKey registry (>= 80 keys)", IdeStrKey.entries.size >= 80)

        for (key in IdeStrKey.entries) {
            assertTrue("English text blank for $key", key.en.isNotBlank())
            assertTrue("Odia text blank for $key", key.odia.isNotBlank())
            assertTrue(
                "Odia text for $key must contain Odia script characters: '${key.odia}'",
                odiaUnicodeRegex.containsMatchIn(key.odia)
            )
            assertEquals(
                "Odia text for $key must be UTF-8 NFC normalized",
                Normalizer.normalize(key.odia, Normalizer.Form.NFC),
                key.odia
            )
            assertFalse("Raw emoji found in English string for $key: '${key.en}'", rawEmojiRegex.containsMatchIn(key.en))
            assertFalse("Raw emoji found in Odia string for $key: '${key.odia}'", rawEmojiRegex.containsMatchIn(key.odia))

            assertEquals(key.odia, IdeUiStrings.text(key, GuideLanguage.ODIA))
            assertEquals(key.en, IdeUiStrings.text(key, GuideLanguage.ENGLISH))
            assertEquals(key.en, IdeUiStrings.text(key, GuideLanguage.BILINGUAL))
            assertTrue(IdeUiStrings.subtitle(key, GuideLanguage.BILINGUAL).contains(key.odia))
        }
    }

    @Test
    fun dynamicIdeUiFormatters_renderCorrectlyAcrossAllThreeLanguages_withZeroEmojis() {
        for (lang in GuideLanguage.entries) {
            val samples = listOf(
                IdeUiStrings.autosaveSubtitle(1500L, lang),
                IdeUiStrings.chunksFoundLabel(3, lang),
                IdeUiStrings.applyAllChunksLabel(4, lang),
                IdeUiStrings.widgetCountSubtitle("MainScreen.kt", 7, lang),
                IdeUiStrings.exitAppUnsavedBody(2, lang)
            )
            samples.forEach { text ->
                assertTrue("Formatter returned blank for $lang", text.isNotBlank())
                assertFalse("Raw emoji found in formatter output ($lang): '$text'", rawEmojiRegex.containsMatchIn(text))
                if (lang == GuideLanguage.ODIA) {
                    assertTrue("Odia formatter output must contain Odia script: '$text'", odiaUnicodeRegex.containsMatchIn(text))
                }
            }
        }
    }

    @Test
    fun contextualGuideBanners_containZeroRawEmojis_andValidOdiaNfc() {
        for (banner in ContextualGuideBannerCatalog.allBanners()) {
            assertFalse("Raw emoji in banner ${banner.id} Odia", rawEmojiRegex.containsMatchIn(banner.messageOdia))
            assertFalse("Raw emoji in banner ${banner.id} English", rawEmojiRegex.containsMatchIn(banner.messageEn))
            assertEquals(
                Normalizer.normalize(banner.messageOdia, Normalizer.Form.NFC),
                banner.messageOdia
            )
        }
    }

    @Test
    fun stage161SafetyToggles_confirmTerminalClose_and_confirmBeforeExit_roundTripAndRestoreDefaults() {
        val defaultSnap = IdeSettingsSnapshot.DEFAULT
        assertTrue("confirmTerminalClose should default to true", defaultSnap.confirmTerminalClose)
        assertTrue("confirmBeforeExit should default to true", defaultSnap.confirmBeforeExit)

        val customized = defaultSnap.copy(
            confirmTerminalClose = false,
            confirmBeforeExit = false,
            guideLanguage = GuideLanguage.ODIA
        )
        val json = IdeSettingsBackupManager.exportToJson(customized)
        val imported = IdeSettingsBackupManager.importFromJson(json)
        assertTrue("Expected valid settings JSON import", imported is IdeSettingsImportResult.Success)
        val restored = (imported as IdeSettingsImportResult.Success).snapshot
        assertFalse(restored.confirmTerminalClose)
        assertFalse(restored.confirmBeforeExit)
        assertEquals(GuideLanguage.ODIA, restored.guideLanguage)
    }

    @Test
    fun primaryUiSourceFiles_containZeroRawEmojisInCodeLines() {
        val uiRoot = listOf(
            File("src/main/java/com/example/patchforge/ui"),
            File("app/src/main/java/com/example/patchforge/ui")
        ).firstOrNull { it.exists() && it.isDirectory }
        if (uiRoot == null) return // Safe skip if working directory differs

        val offenders = mutableListOf<String>()
        uiRoot.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { file ->
                file.readLines().forEachIndexed { idx, line ->
                    val trimmed = line.trimStart()
                    if (trimmed.startsWith("//") || trimmed.startsWith("*") || trimmed.startsWith("/*")) {
                        return@forEachIndexed
                    }
                    if (rawEmojiRegex.containsMatchIn(line)) {
                        offenders.add("${file.name}:${idx + 1}: ${trimmed.take(80)}")
                    }
                }
            }
        assertTrue(
            "Found raw Unicode emojis in UI code lines:\n${offenders.joinToString("\n")}",
            offenders.isEmpty()
        )
    }
}
