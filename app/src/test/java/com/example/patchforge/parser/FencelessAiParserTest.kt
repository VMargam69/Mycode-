package com.example.patchforge.parser

import com.example.patchforge.workspace.CodeLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FencelessAiParserTest {

    private val workspaceFiles = listOf(
        "app/src/main/java/com/example/MainActivity.kt",
        "app/src/main/java/com/example/ui/components/DivyaSplashRevealOverlay.kt",
        "app/src/main/res/values/strings.xml"
    )

    @Test
    fun extractsAll12FencelessChunksInheritsInlineOdiaFilePathAndStripsTrailingProse() {
        val sb = StringBuilder()
        sb.appendLine("ଏହି ଅପଡେଟ୍ ପାଇଁ କେବଳ ଗୋଟିଏ ଫାଇଲ୍ app/src/main/java/com/example/ui/components/DivyaSplashRevealOverlay.kt ଅପଡେଟ୍ କରିବାକୁ ପଡ଼ିବ।")
        sb.appendLine()
        for (i in 1..12) {
            sb.appendLine("Chunk $i: Update splash step $i")
            sb.appendLine("Original Code (Find)")
            sb.appendLine("    val step$i = $i")
            sb.appendLine("    val label$i = \"Old $i\"")
            sb.appendLine()
            sb.appendLine("Updated Code (Replace)")
            sb.appendLine("    val step$i = ${i * 10}")
            if (i == 12) {
                // Verify Odia string inside actual Kotlin code is NEVER stripped
                sb.appendLine("    val label$i = \"ଜୟ ଜଗନ୍ନାଥ $i\"")
            } else {
                sb.appendLine("    val label$i = \"New $i\"")
            }
            sb.appendLine()
        }
        sb.appendLine("ଏହି ୧୨ଟି ଚଙ୍କ୍ ଆପ୍ଲାଏ କଲା ପରେ ଆପଣଙ୍କ ଆପ୍ ବିଲ୍ଡ କରି ଟେଷ୍ଟ କରନ୍ତୁ।")
        sb.appendLine("After applying these 12 chunks, rebuild and verify on device.")

        val parsed = AiResponseParser.parse(
            rawResponse = sb.toString(),
            workspaceFilePaths = workspaceFiles,
            activeFilePath = "app/src/main/java/com/example/MainActivity.kt"
        )

        assertEquals("Expected all 12 fence-less chunks", 12, parsed.size)
        for ((idx, chunk) in parsed.withIndex()) {
            val num = idx + 1
            assertEquals("app/src/main/java/com/example/ui/components/DivyaSplashRevealOverlay.kt", chunk.targetFilePath)
            assertEquals(CodeLanguage.KOTLIN, chunk.language)
            assertTrue(chunk.title.contains("Chunk $num"))
            assertTrue(chunk.findCode.contains("val step$num = $num"))
            assertTrue(chunk.replaceCode.contains("val step$num = ${num * 10}"))
        }

        val lastReplace = parsed.last().replaceCode
        assertTrue("Odia code string must be preserved", lastReplace.contains("\"ଜୟ ଜଗନ୍ନାଥ 12\""))
        assertFalse("Trailing Odia prose must NOT leak into replaceCode", lastReplace.contains("୧୨ଟି ଚଙ୍କ୍"))
        assertFalse("Trailing English prose must NOT leak into replaceCode", lastReplace.contains("After applying"))
    }

    @Test
    fun stripsStrayLanguageTagAndDetectsUntaggedCppWithoutFilePath() {
        val raw = """
            Step 1 - Optimize native lookup
            Find Code
            cpp
            #include <vector>
            int countMatches(const std::vector<int>& items) {
                return static_cast<int>(items.size());
            }

            Replace With
            cpp
            #include <vector>
            size_t countMatches(const std::vector<int>& items) {
                return items.size();
            }

            Note: Recompile the native shared library after applying.
        """.trimIndent()

        val parsed = AiResponseParser.parse(
            rawResponse = raw,
            workspaceFilePaths = emptyList(),
            activeFilePath = null
        )

        assertEquals(1, parsed.size)
        assertEquals(CodeLanguage.CPP, parsed[0].language)
        assertFalse(parsed[0].findCode.startsWith("cpp\n"))
        assertTrue(parsed[0].findCode.startsWith("#include <vector>"))
        assertFalse(parsed[0].replaceCode.contains("Recompile"))
    }

    @Test
    fun preservesOdiaZwjAndZwnjInsideFencelessCode() {
        val odiaCodeWithZwj = "val greeting = \"କ\u0B4D\u200Dଷ ଏବଂ ସ\u0B4D\u200Cଥ\""
        val raw = """
            Part 1: Odia conjunct label
            Before
            val greeting = "Hello"

            After
            $odiaCodeWithZwj
        """.trimIndent()

        val parsed = AiResponseParser.parse(
            rawResponse = raw,
            workspaceFilePaths = workspaceFiles,
            activeFilePath = "app/src/main/java/com/example/MainActivity.kt"
        )

        assertEquals(1, parsed.size)
        assertEquals(odiaCodeWithZwj, parsed[0].replaceCode)
        assertTrue(parsed[0].replaceCode.contains('\u200D'))
        assertTrue(parsed[0].replaceCode.contains('\u200C'))
    }
}
