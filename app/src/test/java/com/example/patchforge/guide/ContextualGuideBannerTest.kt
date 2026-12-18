package com.example.patchforge.guide

import com.example.patchforge.search.CommandPaletteMatcher
import com.example.patchforge.search.IdeCommandId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.Normalizer

class ContextualGuideBannerTest {

    @Test
    fun allSixPrimaryBeginnerScreensHaveOdiaNfcAndEnglishCopy() {
        val banners = ContextualGuideBannerCatalog.allBanners()
        assertEquals(6, banners.size)
        banners.forEach { b ->
            assertTrue("Missing Odia copy for ${b.id}", b.messageOdia.isNotBlank())
            assertTrue("Missing English copy for ${b.id}", b.messageEn.isNotBlank())
            assertTrue(
                "Odia copy for ${b.id} must be UTF-8 NFC",
                Normalizer.isNormalized(b.messageOdia, Normalizer.Form.NFC)
            )
            // Verify linked guide screen exists in StepByStepGuideCatalog
            val linkedGuide = StepByStepGuideCatalog.getGuide(b.id.linkedGuideScreen)
            assertTrue(linkedGuide.steps.isNotEmpty())
        }
    }

    @Test
    fun bannerFormattingRespectsGuideLanguageSelection() {
        val banner = ContextualGuideBannerCatalog.getBanner(ContextualBannerId.WELCOME_HOME)
        val odia = banner.formattedBody(GuideLanguage.ODIA)
        val english = banner.formattedBody(GuideLanguage.ENGLISH)
        val bilingual = banner.formattedBody(GuideLanguage.BILINGUAL)

        assertEquals(banner.messageOdia, odia)
        assertEquals(banner.messageEn, english)
        assertTrue(bilingual.contains(banner.messageOdia))
        assertTrue(bilingual.contains(banner.messageEn))
    }

    @Test
    fun bannerVisibilityRespectsGlobalToggleAndIndividualDismissal() {
        val id = ContextualBannerId.AI_PATCHER
        assertTrue(ContextualGuideBannerCatalog.shouldShowBanner(id, true, emptySet()))
        assertFalse(ContextualGuideBannerCatalog.shouldShowBanner(id, false, emptySet()))
        assertFalse(ContextualGuideBannerCatalog.shouldShowBanner(id, true, setOf(id.storageKey)))
        assertTrue(ContextualGuideBannerCatalog.shouldShowBanner(ContextualBannerId.AUTOPILOT_HUB, true, setOf(id.storageKey)))
    }

    @Test
    fun dismissedCsvEncodeDecodeRoundTripsCleanly() {
        val validOriginal = setOf(
            ContextualBannerId.WELCOME_HOME.storageKey,
            ContextualBannerId.EXTERNAL_PLUGIN_STORE.storageKey
        )
        val csv = ContextualGuideBannerCatalog.encodeDismissedCsv(validOriginal)
        val decoded = ContextualGuideBannerCatalog.decodeDismissedCsv(csv)
        assertEquals(validOriginal, decoded)
        assertTrue(ContextualGuideBannerCatalog.decodeDismissedCsv("").isEmpty())
    }

    @Test
    fun stage15GuidesAndCommandPaletteEntriesAreRegistered() {
        assertEquals(42, StepByStepGuideCatalog.allGuides().size)
        val guidedWizardGuide = StepByStepGuideCatalog.getGuide(GuideScreenId.GUIDED_TEST_APK_WIZARD)
        val composeGuide = StepByStepGuideCatalog.getGuide(GuideScreenId.COMPOSE_WIREFRAME_PREVIEW)
        assertEquals(4, guidedWizardGuide.steps.size)
        assertEquals(3, composeGuide.steps.size)

        val composeCmd = CommandPaletteMatcher.matchCommands("> Preview Compose Wireframe")
        val guidedApkCmd = CommandPaletteMatcher.matchCommands("> Guided 1-Click Test APK")
        assertTrue(composeCmd.any { it.id == IdeCommandId.PREVIEW_COMPOSE_WIREFRAME })
        assertTrue(guidedApkCmd.any { it.id == IdeCommandId.OPEN_GUIDED_TEST_APK })
    }
}
