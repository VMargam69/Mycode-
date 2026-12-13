package com.example.patchforge.guide

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.Normalizer

class StepByStepGuideCatalogTest {

    private fun containsOdiaScript(text: String): Boolean {
        return text.any { ch -> ch in '\u0B00'..'\u0B7F' }
    }

    @Test
    fun allGuideScreens_haveValidBilingualOdiaNfcAndEnglishSteps() {
        val guides = StepByStepGuideCatalog.allGuides()
        assertEquals(37, GuideScreenId.entries.size)
        assertEquals(GuideScreenId.entries.size, guides.size)

        for (screenId in GuideScreenId.entries) {
            val guide = StepByStepGuideCatalog.getGuide(screenId)
            assertEquals(screenId, guide.screenId)
            assertTrue("Title Odia blank for $screenId", guide.titleOdia.isNotBlank())
            assertTrue("Title English blank for $screenId", guide.titleEn.isNotBlank())
            assertTrue("Summary Odia blank for $screenId", guide.summaryOdia.isNotBlank())
            assertTrue("Summary English blank for $screenId", guide.summaryEn.isNotBlank())

            assertTrue("Title Odia missing Odia Unicode for $screenId", containsOdiaScript(guide.titleOdia))
            assertTrue("Summary Odia missing Odia Unicode for $screenId", containsOdiaScript(guide.summaryOdia))
            assertTrue(
                "Title Odia not UTF-8 NFC normalized for $screenId",
                Normalizer.isNormalized(guide.titleOdia, Normalizer.Form.NFC)
            )
            assertTrue("Expected at least 3 guide steps for $screenId", guide.steps.size >= 3)

            guide.steps.forEachIndexed { idx, step ->
                assertEquals(idx + 1, step.stepNumber)
                assertTrue(step.titleOdia.isNotBlank())
                assertTrue(step.titleEn.isNotBlank())
                assertTrue(step.bodyOdia.isNotBlank())
                assertTrue(step.bodyEn.isNotBlank())
                assertTrue("Step body missing Odia script for $screenId#${step.stepNumber}", containsOdiaScript(step.bodyOdia))
                assertTrue(
                    "Step body not NFC for $screenId#${step.stepNumber}",
                    Normalizer.isNormalized(step.bodyOdia, Normalizer.Form.NFC)
                )
            }
        }
    }

    @Test
    fun beginnerMilestones_coverFourOrderedBilingualSteps() {
        val milestones = BeginnerMilestone.entries
        assertEquals(4, milestones.size)
        milestones.forEachIndexed { idx, milestone ->
            assertEquals(idx + 1, milestone.stepNumber)
            assertTrue(containsOdiaScript(milestone.titleOdia))
            assertTrue(milestone.titleEn.isNotBlank())
            assertTrue(containsOdiaScript(milestone.hintOdia))
            assertTrue(milestone.hintEn.isNotBlank())
        }
    }
}
