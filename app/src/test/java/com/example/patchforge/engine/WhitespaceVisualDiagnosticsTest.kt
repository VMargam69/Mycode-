package com.example.patchforge.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WhitespaceVisualDiagnosticsTest {

    @Test
    fun rendersVisibleSpacesTabsNbspZwspAndMissingMarkers() {
        val sample = "  \tval\u00A0x\u200B= 1"
        val formatted = WhitespaceDiagnosticsFormatter.formatVisibleWhitespaceString(sample)
        assertEquals("··⇥val[NBSP]x[ZWSP]=·1", formatted)

        val missing = WhitespaceDiagnosticsFormatter.formatVisibleWhitespaceString("", isMissingSide = true)
        assertEquals("ø", missing)
    }

    @Test
    fun generatesExactOdiaAndEnglishLeadingIndentSpaceCounters() {
        val fileLine = "    val alpha = 1"
        val findLine = "  val alpha = 1"

        val odiaNotes = WhitespaceDiagnosticsFormatter.buildColumnWhitespaceNotes(
            fileLine = fileLine,
            findLine = findLine,
            bilingualOdia = true
        )
        assertTrue("Expected Odia indent note", odiaNotes.isNotEmpty())
        assertTrue(odiaNotes[0].contains("Col 1"))
        assertTrue(odiaNotes[0].contains("4ଟି Space"))
        assertTrue(odiaNotes[0].contains("2ଟି"))
        assertTrue(odiaNotes[0].contains("2ଟି Space କମ୍ ଅଛି"))

        val enNotes = WhitespaceDiagnosticsFormatter.buildColumnWhitespaceNotes(
            fileLine = fileLine,
            findLine = findLine,
            bilingualOdia = false
        )
        assertTrue(enNotes[0].contains("4 space(s)"))
        assertTrue(enNotes[0].contains("2 space(s) missing"))
    }

    @Test
    fun detectsTabVsSpaceMismatchAndInvisibleNbsp() {
        val tabNotes = WhitespaceDiagnosticsFormatter.buildColumnWhitespaceNotes(
            fileLine = "\tval x = 1",
            findLine = "    val x = 1",
            bilingualOdia = true
        )
        assertTrue(tabNotes.any { it.contains("Tab (⇥)") && it.contains("4ଟି Space") })

        val nbspNotes = WhitespaceDiagnosticsFormatter.buildColumnWhitespaceNotes(
            fileLine = "val x = 1",
            findLine = "val\u00A0x = 1",
            bilingualOdia = true
        )
        assertTrue(nbspNotes.any { it.contains("Col 4") && it.contains("NBSP") })
    }

    @Test
    fun preservesOdiaZwjAndZwnjWithoutGhostFalsePositives() {
        val odiaLine = "    val title = \"କ\u0B4D\u200Dଷ ଓ ସ\u0B4D\u200Cଥ\""
        val tokens = WhitespaceDiagnosticsFormatter.tokenizeVisibleWhitespace(odiaLine)

        assertFalse(
            "Odia ZWJ/ZWNJ must never be flagged as ZWSP ghost token",
            tokens.any { it.kind == WhitespaceTokenKind.ZWSP || it.kind == WhitespaceTokenKind.NBSP }
        )
        val reconstructedText = tokens.filter { it.kind == WhitespaceTokenKind.NORMAL }.joinToString("") { it.text }
        assertTrue(reconstructedText.contains('\u200D'))
        assertTrue(reconstructedText.contains('\u200C'))
    }
}
