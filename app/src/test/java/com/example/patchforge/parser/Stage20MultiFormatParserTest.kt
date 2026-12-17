package com.example.patchforge.parser

import com.example.patchforge.workspace.CodeLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Stage20MultiFormatParserTest {

    private val workspaceFiles = listOf(
        "app/src/main/java/com/demo/MainActivity.kt",
        "app/src/main/java/com/demo/ExistingHelper.kt",
        "app/src/main/res/values/strings.xml"
    )

    @Test
    fun `extracts multiple SEARCH REPLACE hunks and Roo start_line hints from single fenced block`() {
        val response = """
            File: app/src/main/java/com/demo/MainActivity.kt

            ```kotlin
            <<<<<<< SEARCH
            :start_line:12
            :end_line:15
            -------
            val oldA = 1
            =======
            val newA = 10
            >>>>>>> REPLACE
            <<<<<<< SEARCH
            :start_line:48
            -------
            val oldB = 2
            =======
            val newB = 20
            >>>>>>> REPLACE
            ```
        """.trimIndent()

        val chunks = AiResponseParser.parse(response, workspaceFiles, activeFilePath = null)
        assertEquals(2, chunks.size)

        assertEquals(12, chunks[0].startLineHint)
        assertEquals("val oldA = 1", chunks[0].findCode)
        assertEquals("val newA = 10", chunks[0].replaceCode)
        assertNull(chunks[0].malformedWarning)
        assertEquals("app/src/main/java/com/demo/MainActivity.kt", chunks[0].targetFilePath)

        assertEquals(48, chunks[1].startLineHint)
        assertEquals("val oldB = 2", chunks[1].findCode)
        assertEquals("val newB = 20", chunks[1].replaceCode)
        assertNull(chunks[1].malformedWarning)
    }

    @Test
    fun `supports 5 to 9 conflict markers and rejects malformed Cline 2197 unclosed or duplicate divider diffs`() {
        val malformedDuplicateDivider = """
            File: app/src/main/java/com/demo/MainActivity.kt

            ```kotlin
            <<<<< SEARCH
            val a = 1
            =====
            val a = 2
            =====
            val a = 3
            >>>>> REPLACE
            ```
        """.trimIndent()

        val chunks1 = AiResponseParser.parse(malformedDuplicateDivider, workspaceFiles, activeFilePath = null)
        assertEquals(1, chunks1.size)
        assertNotNull("Expected malformedWarning on duplicate ===== divider", chunks1[0].malformedWarning)

        val unclosedEof = """
            File: app/src/main/java/com/demo/MainActivity.kt

            ```kotlin
            <<<<<<< SEARCH
            val x = 1
            =======
            val x = 2
            ```
        """.trimIndent()

        val chunks2 = AiResponseParser.parse(unclosedEof, workspaceFiles, activeFilePath = null)
        assertEquals(1, chunks2.size)
        assertNotNull("Expected malformedWarning when closing >>>>>>> REPLACE is missing", chunks2[0].malformedWarning)
    }

    @Test
    fun `detects Create New File via heading or empty SEARCH and rejects path traversal`() {
        val newFileViaHeading = """
            ### Create New File
            File: app/src/main/java/com/demo/NewRouter.kt
            ```kotlin
            package com.demo

            object NewRouter
            ```
        """.trimIndent()

        val headingChunks = AiResponseParser.parse(newFileViaHeading, workspaceFiles, activeFilePath = null)
        assertEquals(1, headingChunks.size)
        assertTrue(headingChunks[0].isNewFile)
        assertEquals("app/src/main/java/com/demo/NewRouter.kt", headingChunks[0].targetFilePath)
        assertEquals(CodeLanguage.KOTLIN, headingChunks[0].language)
        assertNull(headingChunks[0].malformedWarning)
        assertNull(headingChunks[0].newFileOverwriteWarning)

        val emptySearchExisting = """
            File: app/src/main/java/com/demo/ExistingHelper.kt
            ```kotlin
            <<<<<<< SEARCH
            =======
            package com.demo
            object ExistingHelper
            >>>>>>> REPLACE
            ```
        """.trimIndent()

        val overwriteChunks = AiResponseParser.parse(emptySearchExisting, workspaceFiles, activeFilePath = null)
        assertEquals(1, overwriteChunks.size)
        assertTrue(overwriteChunks[0].isNewFile)
        assertNotNull("Existing file overwrite must warn user", overwriteChunks[0].newFileOverwriteWarning)
        assertTrue(overwriteChunks[0].newFileOverwriteWarning!!.contains("already exists"))

        val unsafePaths = """
            ### Create New File
            File: ../../etc/passwd
            ```text
            root:x:0:0
            ```

            ### ନୂଆ ଫାଇଲ୍
            File: /abs/Secret.kt
            ```kotlin
            val bad = 1
            ```

            ### New File
            File: app/src//BlankSeg.kt
            ```kotlin
            val bad2 = 2
            ```
        """.trimIndent()

        val unsafeChunks = AiResponseParser.parse(unsafePaths, workspaceFiles, activeFilePath = null)
        assertEquals(3, unsafeChunks.size)
        unsafeChunks.forEach { chunk ->
            assertNull("Path traversal must NEVER resolve targetFilePath", chunk.targetFilePath)
            assertNotNull("Path traversal must set malformedWarning", chunk.malformedWarning)
        }
        assertFalse(AiResponseParser.validateAndNormalizeNewFilePath("foo/../bar.kt") != null)
        assertFalse(AiResponseParser.validateAndNormalizeNewFilePath("/leading.kt") != null)
        assertFalse(AiResponseParser.validateAndNormalizeNewFilePath("a//b.kt") != null)
        assertEquals("a/b/c.kt", AiResponseParser.validateAndNormalizeNewFilePath("a\\b\\c.kt"))
    }
}
