package com.example.patchforge.smarteditor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RainbowBracketsAndColorChipTest {

    @Test
    fun rainbowBrackets_tracksNestedDepthsAndIgnoresStringsAndComments() {
        val code = """
            fun demo() {
                val msg = "ignore {[( inside string"
                // ignore ( { [ in line comment
                /* ignore } ] ) in block comment */
                val arr = listOf(mapOf("a" to [1, 2]))
            }
        """.trimIndent()

        val analysis = EditorSmartExtrasEngine.analyzeRainbowBrackets(code, cursorOffset = code.indexOf("[1, 2]") + 1)
        assertFalse(analysis.bypassedForPerformance)
        assertEquals(0, analysis.unmatchedCount)
        assertTrue("Expected nested depth >= 3", analysis.maxDepth >= 3)
        assertEquals(4, analysis.cursorDepth)
        assertEquals(EditorSmartExtrasEngine.colorForDepth(3), analysis.activeBracketColorArgb)
    }

    @Test
    fun rainbowBrackets_detectsUnmatchedBracketsAndBypassesInFastModeOrLargeFiles() {
        val broken = "fun bad() { val x = (1 + 2 }"
        val brokenAnalysis = EditorSmartExtrasEngine.analyzeRainbowBrackets(broken)
        assertTrue(brokenAnalysis.unmatchedCount > 0)

        val fastBypass = EditorSmartExtrasEngine.analyzeRainbowBrackets("fun ok() {}", largeFileFastMode = true)
        assertTrue(fastBypass.bypassedForPerformance)
        assertTrue(fastBypass.tokens.isEmpty())

        val hugeContent = "val x = (1)\n".repeat(5_050)
        val hugeAnalysis = EditorSmartExtrasEngine.analyzeRainbowBrackets(hugeContent)
        assertTrue(hugeAnalysis.bypassedForPerformance)
        assertTrue(EditorSmartExtrasEngine.extractColorChips(hugeContent).isEmpty())
    }

    @Test
    fun colorChips_extractsHexAndComposeColorsAndReplacesPreservingFormat() {
        val code = """
            val bg = "#0B0F17"
            val accent = "#FF6366F1"
            val surface = Color(0xFF131926)
            val duplicate = "#0B0F17"
        """.trimIndent()

        val chips = EditorSmartExtrasEngine.extractColorChips(code)
        assertEquals(3, chips.size)
        assertEquals(ColorTokenFormat.HEX_RGB, chips[0].format)
        assertEquals(ColorTokenFormat.HEX_ARGB, chips[1].format)
        assertEquals(ColorTokenFormat.COMPOSE_COLOR, chips[2].format)

        val replacedHex = EditorSmartExtrasEngine.replaceColorChip(code, chips[0], 16, 185, 129)
        assertTrue(replacedHex.contains("\"#10B981\""))

        val replacedCompose = EditorSmartExtrasEngine.replaceColorChip(code, chips[2], 99, 102, 241)
        assertTrue(replacedCompose.contains("Color(0xFF6366F1)"))
    }
}
