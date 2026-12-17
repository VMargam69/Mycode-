package com.example.patchforge.engine

import com.example.patchforge.parser.AiResponseParser
import com.example.patchforge.parser.ChunkMatchStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Stage20HashlineEngineTest {

    private val sampleFile = """
        package com.demo

        fun greet(name: String): String {
            val prefix = "Hello"
            return "${'$'}prefix, ${'$'}name!"
        }

        fun farewell(name: String): String {
            return "Bye, ${'$'}name"
        }
    """.trimIndent()

    @Test
    fun `computeLineHash produces stable 2-char hex ignoring whitespace and tabs`() {
        val h1 = HashlineEngine.computeLineHash("    val   prefix = \"Hello\"")
        val h2 = HashlineEngine.computeLineHash("\t\tval\tprefix = \"Hello\"   ")
        assertEquals(2, h1.length)
        assertTrue(h1.all { it in '0'..'9' || it in 'a'..'f' })
        assertEquals(h1, h2)
    }

    @Test
    fun `formatWithHashlines starts at arbitrary 1-based line number`() {
        val slice = "val a = 1\nval b = 2"
        val formatted = HashlineEngine.formatWithHashlines(slice, startLine1Based = 42)
        val lines = formatted.lines()
        assertEquals(2, lines.size)
        val hA = HashlineEngine.computeLineHash("val a = 1")
        val hB = HashlineEngine.computeLineHash("val b = 2")
        assertEquals("42:$hA| val a = 1", lines[0])
        assertEquals("43:$hB| val b = 2", lines[1])
    }

    @Test
    fun `AiResponseParser parses fenced and unfenced Hashline directives and applies bottom-to-top without drift`() {
        val lines = sampleFile.lines()
        val hLine4 = HashlineEngine.computeLineHash(lines[3]) // val prefix = "Hello"
        val hLine5 = HashlineEngine.computeLineHash(lines[4]) // return "$prefix, $name!"
        val hLine8 = HashlineEngine.computeLineHash(lines[7]) // fun farewell
        val hLine9 = HashlineEngine.computeLineHash(lines[8]) // return "Bye, $name"

        val fencedResponse = """
            File: app/src/main/java/com/demo/Greeting.kt

            ```hashline
            SWAP 4:$hLine4..5:$hLine5
                val prefix = "Namaste"
                return "${'$'}prefix, ${'$'}name!"
            INS_AFTER 8:$hLine8
                val clean = name.trim()
            @@ 9:$hLine9..9:$hLine9 @@
                return "See you, ${'$'}clean"
            ```
        """.trimIndent()

        val chunks = AiResponseParser.parse(
            rawResponse = fencedResponse,
            workspaceFilePaths = listOf("app/src/main/java/com/demo/Greeting.kt"),
            activeFilePath = null
        )
        assertEquals(1, chunks.size)
        assertEquals(3, chunks[0].hashlineOps.size)
        assertEquals("app/src/main/java/com/demo/Greeting.kt", chunks[0].targetFilePath)

        val eval = SmartPatchPlanner.evaluateChunk(
            chunk = chunks[0],
            fileContent = sampleFile,
            flexibleIndentEnabled = true
        )
        assertEquals(ChunkMatchStatus.EXACT, eval.status)

        val plan = SmartPatchPlanner.planAtomicApply(
            chunks = chunks,
            readFileOrNull = { if (it == "app/src/main/java/com/demo/Greeting.kt") sampleFile else null },
            flexibleIndentEnabled = true,
            strictAllOrNothing = true
        )
        assertFalse(plan.abortedByStrictGate)
        assertEquals(1, plan.appliedCount)
        val updated = plan.mutations["app/src/main/java/com/demo/Greeting.kt"]
        assertNotNull(updated)
        assertTrue(updated!!.contains("""val prefix = "Namaste""""))
        assertTrue(updated.contains("val clean = name.trim()"))
        assertTrue(updated.contains("""return "See you, ${'$'}clean""""))

        // Also test unfenced DEL directive
        val unfencedDel = """
            File: app/src/main/java/com/demo/Greeting.kt
            DEL 4:$hLine4
        """.trimIndent()
        val delChunks = AiResponseParser.parse(
            rawResponse = unfencedDel,
            workspaceFilePaths = listOf("app/src/main/java/com/demo/Greeting.kt"),
            activeFilePath = null
        )
        assertEquals(1, delChunks.size)
        assertEquals(HashlineOpKind.DEL, delChunks[0].hashlineOps[0].kind)
    }

    @Test
    fun `stale Hashline fails closed and aborts Strict All-or-Nothing gate with zero mutations`() {
        val lines = sampleFile.lines()
        val realHash = HashlineEngine.computeLineHash(lines[3])
        val staleHash = if (realHash == "00") "ff" else "00"

        val staleResponse = """
            File: app/src/main/java/com/demo/Greeting.kt

            ```hashline
            SWAP 4:$staleHash
                val prefix = "Broken"
            ```
        """.trimIndent()

        val chunks = AiResponseParser.parse(
            rawResponse = staleResponse,
            workspaceFilePaths = listOf("app/src/main/java/com/demo/Greeting.kt"),
            activeFilePath = null
        )
        val eval = SmartPatchPlanner.evaluateChunk(
            chunk = chunks[0],
            fileContent = sampleFile,
            flexibleIndentEnabled = true
        )
        assertEquals(ChunkMatchStatus.NOT_FOUND, eval.status)
        assertNotNull(eval.errorNote)
        assertTrue(eval.errorNote!!.contains("Stale line hash at line 4"))

        val plan = SmartPatchPlanner.planAtomicApply(
            chunks = chunks,
            readFileOrNull = { sampleFile },
            flexibleIndentEnabled = true,
            strictAllOrNothing = true
        )
        assertTrue(plan.abortedByStrictGate)
        assertTrue(plan.mutations.isEmpty())
    }
}
