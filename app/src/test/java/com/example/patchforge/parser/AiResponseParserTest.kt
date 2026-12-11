package com.example.patchforge.parser

import com.example.patchforge.workspace.CodeLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiResponseParserTest {

    private val workspaceFiles = listOf(
        "app/build.gradle.kts",
        "app/src/main/java/com/demo/MainActivity.kt",
        "app/src/main/cpp/native_math.cpp",
        "app/src/main/res/values/strings.xml",
        "featureA/Utils.kt",
        "featureB/Utils.kt"
    )

    @Test
    fun `extracts multi-file explicit chunks with exact and basename path resolution`() {
        val zwj = "\u200D"
        val response = """
            Here are the two updates:

            ### Chunk 1: Update MainActivity greeting
            File: app/src/main/java/com/demo/MainActivity.kt

            ### Original Code (Find)
            ```kotlin
            val title = "Old"
            ```
            ### Updated Code (Replace)
            ```kotlin
            val title = "ନମସ୍କାର${zwj}ଓଡ଼ିଶା"
            ```

            ### Chunk 2: Optimize C++ checksum
            **`native_math.cpp`**

            ### Original Code (Find)
            ```cpp
            return sum;
            ```
            ### Updated Code (Replace)
            ```cpp
            return sum * 2;
            ```
        """.trimIndent()

        val chunks = AiResponseParser.parse(response, workspaceFiles, activeFilePath = "app/build.gradle.kts")
        assertEquals(2, chunks.size)

        assertEquals("app/src/main/java/com/demo/MainActivity.kt", chunks[0].targetFilePath)
        assertEquals(CodeLanguage.KOTLIN, chunks[0].language)
        assertTrue(chunks[0].replaceCode.contains("\u200D"))
        assertTrue(chunks[0].replaceCode.contains("ନମସ୍କାର"))

        assertEquals("app/src/main/cpp/native_math.cpp", chunks[1].targetFilePath)
        assertEquals(CodeLanguage.CPP, chunks[1].language)
        assertEquals("return sum;", chunks[1].findCode)
        assertEquals("return sum * 2;", chunks[1].replaceCode)
    }

    @Test
    fun `falls back to active file for single-file responses without file path`() {
        val response = """
            ```kotlin
            val a = 1
            ```
            ```kotlin
            val a = 2
            ```
        """.trimIndent()

        val chunks = AiResponseParser.parse(
            rawResponse = response,
            workspaceFilePaths = workspaceFiles,
            activeFilePath = "app/src/main/java/com/demo/MainActivity.kt"
        )
        assertEquals(1, chunks.size)
        assertEquals("app/src/main/java/com/demo/MainActivity.kt", chunks[0].targetFilePath)
        assertEquals("val a = 1", chunks[0].findCode)
        assertEquals("val a = 2", chunks[0].replaceCode)
    }

    @Test
    fun `parses unified diff format cleanly`() {
        val response = """
            ```diff
            --- a/app/src/main/cpp/native_math.cpp
            +++ b/app/src/main/cpp/native_math.cpp
            @@ -4,3 +4,3 @@
             int64_t sum = 0;
            -return sum;
            +return sum + 42;
            ```
        """.trimIndent()

        val chunks = AiResponseParser.parse(response, workspaceFiles, activeFilePath = null)
        assertEquals(1, chunks.size)
        assertEquals("app/src/main/cpp/native_math.cpp", chunks[0].targetFilePath)
        assertEquals("int64_t sum = 0;\nreturn sum;", chunks[0].findCode)
        assertEquals("int64_t sum = 0;\nreturn sum + 42;", chunks[0].replaceCode)
    }

    @Test
    fun `balances 4-backtick fences containing inner triple-backticks without leaking AI chatter`() {
        val response = """
            File: app/src/main/java/com/demo/MainActivity.kt

            ### Original Code (Find)
            ````kotlin
            val sample = '''
            ```
            inner
            ```
            '''
            ````

            Some AI explanation chatter that must NEVER leak into the extracted code.

            ### Updated Code (Replace)
            ````kotlin
            val sample = '''
            ```
            updated
            ```
            '''
            ````
        """.trimIndent()

        val chunks = AiResponseParser.parse(response, workspaceFiles, activeFilePath = null)
        assertEquals(1, chunks.size)
        assertTrue(chunks[0].findCode.contains("```"))
        assertTrue(!chunks[0].findCode.contains("AI explanation chatter"))
        assertTrue(!chunks[0].replaceCode.contains("AI explanation chatter"))
    }

    @Test
    fun `flags ambiguous basename so user can choose target file`() {
        val response = """
            File: Utils.kt

            ```kotlin
            fun helper() = 1
            ```
            ```kotlin
            fun helper() = 2
            ```
        """.trimIndent()

        val chunks = AiResponseParser.parse(response, workspaceFiles, activeFilePath = "app/build.gradle.kts")
        assertEquals(1, chunks.size)
        assertNull(chunks[0].targetFilePath)
        assertEquals(listOf("featureA/Utils.kt", "featureB/Utils.kt"), chunks[0].ambiguousCandidates)
    }

    @Test
    fun `preserves Odia ZWJ and ZWNJ characters during parsing`() {
        val odiaWithJoiners = "କ\u200Dଷ ଏବଂ ଅ\u200Cନ୍ୟ"
        val response = """
            ### Original Code (Find)
            ```xml
            <string name="msg">old</string>
            ```
            ### Updated Code (Replace)
            ```xml
            <string name="msg">$odiaWithJoiners</string>
            ```
        """.trimIndent()

        val chunks = AiResponseParser.parse(
            response,
            workspaceFiles,
            activeFilePath = "app/src/main/res/values/strings.xml"
        )
        assertEquals(1, chunks.size)
        assertTrue(chunks[0].replaceCode.contains("\u200D"))
        assertTrue(chunks[0].replaceCode.contains("\u200C"))
        assertTrue(chunks[0].replaceCode.contains(odiaWithJoiners))
    }
}
