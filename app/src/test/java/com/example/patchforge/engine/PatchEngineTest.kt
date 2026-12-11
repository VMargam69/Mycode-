package com.example.patchforge.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PatchEngineTest {

    @Test
    fun `normalizes CRLF and NBSP strips ZWSP and BOM while strictly preserving ZWJ and ZWNJ`() {
        val raw = "\uFEFFline1\u00A0ok\r\nଓଡ଼ିଆ\u200Dଜ୍ଞାନ\u200C\u200B\r\n"
        val normalized = PatchEngine.normalize(raw)

        assertEquals("line1 ok\nଓଡ଼ିଆ\u200Dଜ୍ଞାନ\u200C\n", normalized)
        assertTrue(normalized.contains("\u200D"))
        assertTrue(normalized.contains("\u200C"))
        assertFalse(normalized.contains("\u200B"))
        assertFalse(normalized.contains("\uFEFF"))
        assertFalse(normalized.contains("\u00A0"))
        assertFalse(normalized.contains("\r"))
    }

    @Test
    fun `exact match takes priority and flexible indent matches when indentation differs`() {
        val fileContent = """
            class Demo {
                fun calculate(x: Int): Int {
                    val doubled = x * 2
                    return doubled + 1
                }
            }
        """.trimIndent()

        val exactOccs = PatchEngine.findOccurrences(
            content = fileContent,
            findBlock = "        val doubled = x * 2\n        return doubled + 1",
            flexibleIndent = true
        )
        assertEquals(1, exactOccs.size)
        assertFalse(exactOccs[0].isFlexible)
        assertEquals(3, exactOccs[0].startLine)
        assertEquals(4, exactOccs[0].endLine)

        val flexOccs = PatchEngine.findOccurrences(
            content = fileContent,
            findBlock = "val doubled = x * 2\nreturn doubled + 1",
            flexibleIndent = true
        )
        assertEquals(1, flexOccs.size)
        assertTrue(flexOccs[0].isFlexible)
        assertEquals(3, flexOccs[0].startLine)
        assertEquals(4, flexOccs[0].endLine)
    }

    @Test
    fun `weighted fuzzy block locator finds high-similarity candidate with line numbers`() {
        val fileContent = """
            package demo

            fun greetUser(userName: String): String {
                val cleanName = userName.trim()
                val message = "Hello, " + cleanName + "!"
                return message
            }

            fun unrelatedHelper(): Int = 99
        """.trimIndent()

        val slightlyDriftedFind = """
            fun greetUser(userName: String): String {
                val cleanName = userName.trim()
                val message = "Hi, " + cleanName + "!"
                return message
            }
        """.trimIndent()

        val candidates = PatchEngine.findFuzzyCandidates(fileContent, slightlyDriftedFind, minSimilarity = 0.65, maxResults = 3)
        assertTrue(candidates.isNotEmpty())
        assertEquals(3, candidates[0].startLine)
        assertEquals(7, candidates[0].endLine)
        assertTrue(candidates[0].similarityPercent >= 80)
    }

    @Test
    fun `character LCS diff detects exact column index whitespace delta and ghost chars`() {
        val fileLine = "    val title = \"Hello\""
        val findLine = "  val title = \u201CHello\u201D"

        val diff = PatchEngine.computeLineDiff(fileLine, findLine)
        assertEquals(2, diff.leadingWhitespaceDelta)
        assertTrue(diff.hasGhostChars)
        assertTrue(diff.firstDiffColumn >= 0)
        assertTrue(diff.segments.any { it.op == DiffOp.DEL })
        assertTrue(diff.segments.any { it.op == DiffOp.INS })
        assertTrue(diff.segments.any { it.op == DiffOp.EQ })
    }

    @Test
    fun `autoFixFindBlock heals clipped closing brace and expands context until unique`() {
        val fileContent = """
            fun first() {
                if (ready) {
                    runTask()
                }
            }

            fun second() {
                if (ready) {
                    runTask()
                }
            }
        """.trimIndent()

        // Lines 2..3 clip the closing '}' of `if (ready) {` and also duplicate lines 8..9
        val fixResult = PatchEngine.autoFixFindBlock(fileContent, startLine1Based = 2, endLine1Based = 3)
        assertTrue(fixResult.wasBracketHealed)
        assertTrue(PatchEngine.isBracketBalanced(fixResult.fixedFindBlock))
        assertEquals(1, fixResult.resultingMatchCount)
        assertTrue(fixResult.contextLinesExpanded >= 1)
        assertTrue(fixResult.fixedFindBlock.contains("fun first()"))
    }

    @Test
    fun `proportional indentation dual-sync shifts replace block to match actual file indentation`() {
        val matchedFileBlock = "        if (valid) {\n            process()\n        }"
        val originalFindBlock = "if (valid) {\n    process()\n}"
        val replaceBlock = "if (valid) {\n    logStart()\n    process()\n}"

        val aligned = PatchEngine.applyProportionalIndent(matchedFileBlock, originalFindBlock, replaceBlock)
        val expected = "        if (valid) {\n            logStart()\n            process()\n        }"
        assertEquals(expected, aligned)
    }
}
