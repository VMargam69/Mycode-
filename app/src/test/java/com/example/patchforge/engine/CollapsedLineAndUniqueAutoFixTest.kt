package com.example.patchforge.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CollapsedLineAndUniqueAutoFixTest {

    @Test
    fun collapsedSingleLineImportsMatchOriginalMultiLineSpanAndReplaceCleanly() {
        val fileContent = """
            package com.example.ui

            import androidx.compose.runtime.Composable
            import androidx.compose.ui.Modifier
            import kotlinx.coroutines.delay

            @Composable
            fun Screen() {}
        """.trimIndent()

        // Android copy-paste collapsed newlines into single spaces
        val collapsedFind = "import androidx.compose.runtime.Composable import androidx.compose.ui.Modifier import kotlinx.coroutines.delay"
        val replaceBlock = """
            import androidx.compose.runtime.Composable
            import androidx.compose.runtime.LaunchedEffect
            import androidx.compose.ui.Modifier
            import kotlinx.coroutines.delay
        """.trimIndent()

        val occs = PatchEngine.findOccurrences(fileContent, collapsedFind, flexibleIndent = true)
        assertEquals("Collapsed single-line paste should match 1 multi-line span", 1, occs.size)
        assertEquals(3, occs[0].startLine)
        assertEquals(5, occs[0].endLine)
        assertTrue(occs[0].isFlexible)

        val patched = PatchEngine.applyReplacement(fileContent, occs[0], collapsedFind, replaceBlock)
        assertTrue(patched.contains("import androidx.compose.runtime.LaunchedEffect"))
        assertTrue(patched.contains("package com.example.ui"))
        assertTrue(patched.contains("fun Screen() {}"))
    }

    @Test
    fun singleTokenDoesNotTriggerCollapsedLineRescue() {
        val fileContent = "val alpha = 1\nval beta = 2\n"
        val occs = JvmPatchEngine.findCollapsedWhitespaceOccurrences(fileContent, "alpha")
        assertTrue("Single-token find must not trigger collapsed-line rescue", occs.isEmpty())
    }

    @Test
    fun autoFixExpandsSymmetricallyUntilExactMatchCountIsOne() {
        val fileContent = """
            fun firstSection() {
                val tag = "first"
                val x = 0
                println(x)
            }

            fun targetSection() {
                val tag = "second"
                val x = 0
                println(x)
            }

            fun thirdSection() {
                val tag = "third"
                val x = 0
                println(x)
            }
        """.trimIndent()

        // Lines 9-10 (`val x = 0` / `println(x)`) appear 3 times in fileContent.
        // Auto-Fix must expand context above & below until Matches == 1!
        val result = PatchEngine.autoFixFindBlock(
            content = fileContent,
            startLine1Based = 9,
            endLine1Based = 10
        )

        assertEquals("Auto-Fix must guarantee unique exact match (Matches == 1)", 1, result.resultingMatchCount)
        assertTrue("Context should have expanded at least 1 step", result.contextLinesExpanded >= 1)
        assertTrue("Expanded block must include unique surrounding tag", result.fixedFindBlock.contains("\"second\""))

        val exactCheck = PatchEngine.findOccurrences(fileContent, result.fixedFindBlock, flexibleIndent = false)
        assertEquals(1, exactCheck.size)
    }
}
