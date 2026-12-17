package com.example.patchforge.engine

import com.example.patchforge.history.AtomicUndoManager
import com.example.patchforge.parser.AiResponseParser
import com.example.patchforge.parser.ChunkMatchStatus
import com.example.patchforge.parser.PatchChunk
import com.example.patchforge.workspace.CodeLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Stage20SmartPatcherEngineTest {

    @Test
    fun `ambiguous duplicate match fails closed until confirmed and strict gate aborts batch with zero writes`() {
        val fileText = """
            fun first() {
                val target = 1
                println(target)
            }

            fun second() {
                val target = 1
                println(target)
            }
        """.trimIndent()

        val dupChunk = PatchChunk(
            id = "c1",
            index = 1,
            title = "Update target",
            targetFilePath = "App.kt",
            rawMentionedPath = "App.kt",
            language = CodeLanguage.KOTLIN,
            findCode = "    val target = 1\n    println(target)",
            replaceCode = "    val target = 99\n    println(target)"
        )

        val evalUnconfirmed = SmartPatchPlanner.evaluateChunk(dupChunk, fileText, flexibleIndentEnabled = true)
        assertEquals(ChunkMatchStatus.AMBIGUOUS_MATCH, evalUnconfirmed.status)
        assertEquals(2, evalUnconfirmed.occurrences.size)

        val abortedPlan = SmartPatchPlanner.planAtomicApply(
            chunks = listOf(dupChunk),
            readFileOrNull = { fileText },
            flexibleIndentEnabled = true,
            strictAllOrNothing = true
        )
        assertTrue(abortedPlan.abortedByStrictGate)
        assertTrue(abortedPlan.mutations.isEmpty())

        val confirmedChunk = dupChunk.copy(activeOccurrenceIndex = 1, userConfirmedOccurrence = true)
        val evalConfirmed = SmartPatchPlanner.evaluateChunk(confirmedChunk, fileText, flexibleIndentEnabled = true)
        assertEquals(ChunkMatchStatus.EXACT, evalConfirmed.status)

        val okPlan = SmartPatchPlanner.planAtomicApply(
            chunks = listOf(confirmedChunk),
            readFileOrNull = { fileText },
            flexibleIndentEnabled = true,
            strictAllOrNothing = true
        )
        assertFalse(okPlan.abortedByStrictGate)
        val patched = okPlan.mutations["App.kt"]!!
        assertTrue(patched.contains("fun first() {\n    val target = 1"))
        assertTrue(patched.contains("fun second() {\n    val target = 99"))
    }

    @Test
    fun `strict all-or-nothing gate aborts mixed batch with zero mutations while non-strict applies valid chunks`() {
        val fileA = "val a = 1\nval b = 2"
        val goodChunk = PatchChunk(
            id = "c1",
            index = 1,
            title = "Good",
            targetFilePath = "A.kt",
            rawMentionedPath = "A.kt",
            language = CodeLanguage.KOTLIN,
            findCode = "val a = 1",
            replaceCode = "val a = 10"
        )
        val badChunk = PatchChunk(
            id = "c2",
            index = 2,
            title = "Bad",
            targetFilePath = "A.kt",
            rawMentionedPath = "A.kt",
            language = CodeLanguage.KOTLIN,
            findCode = "val missing = 999",
            replaceCode = "val missing = 0"
        )

        val strictPlan = SmartPatchPlanner.planAtomicApply(
            chunks = listOf(goodChunk, badChunk),
            readFileOrNull = { fileA },
            flexibleIndentEnabled = true,
            strictAllOrNothing = true
        )
        assertTrue(strictPlan.abortedByStrictGate)
        assertEquals(0, strictPlan.appliedCount)
        assertTrue(strictPlan.mutations.isEmpty())
        assertEquals(listOf(2), strictPlan.failingChunkIndices)

        val partialPlan = SmartPatchPlanner.planAtomicApply(
            chunks = listOf(goodChunk, badChunk),
            readFileOrNull = { fileA },
            flexibleIndentEnabled = true,
            strictAllOrNothing = false
        )
        assertFalse(partialPlan.abortedByStrictGate)
        assertEquals(1, partialPlan.appliedCount)
        assertEquals("val a = 10\nval b = 2", partialPlan.mutations["A.kt"])
    }

    @Test
    fun `isNewFile creates file atomically and AtomicUndoManager undo deletes created file`() {
        val files = LinkedHashMap<String, String>()
        val undoManager = AtomicUndoManager()

        val parsed = AiResponseParser.parse(
            rawResponse = """
                ### Create New File
                File: src/main/java/com/demo/Router.kt
                ```kotlin
                package com.demo

                object Router
                ```
            """.trimIndent(),
            workspaceFilePaths = emptyList(),
            activeFilePath = null
        )
        assertEquals(1, parsed.size)
        val eval = SmartPatchPlanner.evaluateChunk(parsed[0], fileContent = null, flexibleIndentEnabled = true)
        assertEquals(ChunkMatchStatus.NEW_FILE, eval.status)

        val plan = SmartPatchPlanner.planAtomicApply(
            chunks = parsed,
            readFileOrNull = { files[it] },
            flexibleIndentEnabled = true,
            strictAllOrNothing = true
        )
        assertFalse(plan.abortedByStrictGate)
        assertTrue("src/main/java/com/demo/Router.kt" in plan.createdFiles)

        undoManager.applyBatch(
            label = "Create Router",
            mutations = plan.mutations,
            readFileOrNull = { files[it] },
            writeFileAtomic = { path, content -> files[path] = content }
        )
        assertTrue(files.containsKey("src/main/java/com/demo/Router.kt"))

        val undone = undoManager.undo(
            writeFileAtomic = { path, content -> files[path] = content },
            deleteFile = { path -> files.remove(path) }
        )
        assertTrue("src/main/java/com/demo/Router.kt" in undone)
        assertNull(files["src/main/java/com/demo/Router.kt"])
    }

    @Test
    fun `startLineHint within 40 lines prioritizes closest duplicate occurrence first`() {
        val filler = (1..70).joinToString("\n") { "// line $it" }
        val fileText = "val dup = 1\n$filler\nval dup = 1"

        val chunk = PatchChunk(
            id = "h1",
            index = 1,
            title = "Hinted",
            targetFilePath = "Dup.kt",
            rawMentionedPath = "Dup.kt",
            language = CodeLanguage.KOTLIN,
            findCode = "val dup = 1",
            replaceCode = "val dup = 2",
            startLineHint = 71
        )
        val eval = SmartPatchPlanner.evaluateChunk(chunk, fileText, flexibleIndentEnabled = true)
        assertEquals(ChunkMatchStatus.AMBIGUOUS_MATCH, eval.status)
        assertEquals(72, eval.occurrences.first().startLine)
        assertEquals(1, eval.hintDistanceLines)
    }

    @Test
    fun `tryDotDotDots matches unique anchors with elision, preserves middle lines, and bails on ambiguous anchor`() {
        val fileText = """
            fun configureEngine() {
                val timeoutMs = 5000
                val retries = 3
                val secretMiddleKeep = "preserve-me"
                val bufferSize = 4096
                return Unit
            }
        """.trimIndent()

        val findElided = """
            fun configureEngine() {
                val timeoutMs = 5000
            // ... existing code ...
                val bufferSize = 4096
                return Unit
            }
        """.trimIndent()
        val replaceElided = """
            fun configureEngine() {
                val timeoutMs = 9000
            // ...
                val bufferSize = 8192
                return Unit
            }
        """.trimIndent()

        val occs = PatchEngine.findOccurrences(fileText, findElided, flexibleIndent = true)
        assertEquals(1, occs.size)
        assertTrue(occs[0].isElisionMatch)

        val patched = PatchEngine.applyReplacement(fileText, occs[0], findElided, replaceElided)
        assertTrue(patched.contains("val timeoutMs = 9000"))
        assertTrue("Elided middle line must be preserved", patched.contains("""val secretMiddleKeep = "preserve-me""""))
        assertTrue(patched.contains("val bufferSize = 8192"))

        // Ambiguous prefix anchor must bail out cleanly (fail-closed)
        val dupPrefixFile = """
            val commonStart = 1
            val middleA = 2
            val uniqueEnd = 3
            val commonStart = 1
            val other = 4
        """.trimIndent()
        val ambiguousElided = "val commonStart = 1\n...\nval uniqueEnd = 3"
        assertTrue(PatchEngine.findOccurrences(dupPrefixFile, ambiguousElided, flexibleIndent = true).isEmpty())
    }

    @Test
    fun `fuzzy matcher enforces 25 percent proportionality bound and 8-anchor recall`() {
        val fileLines = (1..40).map { idx ->
            if (idx == 20) "    val changedLine = 999" else "    val line$idx = $idx"
        }
        val fileText = fileLines.joinToString("\n")
        val findLines = (10..30).map { idx ->
            if (idx == 20) "    val changedLine = 100" else "    val line$idx = $idx"
        }
        val findText = findLines.joinToString("\n")

        val candidates = PatchEngine.findFuzzyCandidates(fileText, findText, minSimilarity = 0.65, maxResults = 3)
        assertTrue("Expected fuzzy candidate via 8-anchor recall", candidates.isNotEmpty())
        val needleCount = findLines.size
        val maxDelta = kotlin.math.max(3, kotlin.math.round(needleCount * 0.25).toInt())
        candidates.forEach { cand ->
            val span = cand.endLine - cand.startLine + 1
            assertTrue(
                "Candidate span $span exceeded ±25% proportionality bound from $needleCount",
                kotlin.math.abs(span - needleCount) <= maxDelta
            )
        }
    }

    @Test
    fun `line drift diagnostic identifies MISSING_IN_FIND and EXTRA_IN_FIND within lookahead 4 without cascading`() {
        val fileWithInsert = """
            fun compute() {
                val a = 1
                val insertedExtraLine = 42
                val b = 2
                val c = 3
                val d = 4
            }
        """.trimIndent()
        val findMissingInsert = """
            fun compute() {
                val a = 1
                val b = 2
                val c = 3
                val d = 4
            }
        """.trimIndent()

        val diagMissing = PatchEngine.buildMismatchDiagnostic(fileWithInsert, findMissingInsert)
        assertTrue(diagMissing.candidates.isNotEmpty())
        assertTrue(
            "Expected MISSING_IN_FIND drift row",
            diagMissing.lineRows.any { it.driftKind == LineDriftKind.MISSING_IN_FIND && it.fileLine.contains("insertedExtraLine") }
        )
        // Trailing matching lines should stay aligned cleanly rather than cascading diffs
        assertTrue(diagMissing.lineRows.any { it.fileLine.contains("val d = 4") && it.findLine.contains("val d = 4") })

        val fileWithoutLine = """
            fun computeValues() {
                val firstValue = 1
                val secondValue = 2
                val thirdValue = 3
                val fourthValue = 4
                val fifthValue = 5
                val sixthValue = 6
            }
        """.trimIndent()
        val findWithExtra = """
            fun computeValues() {
                val firstValue = 1
                val staleExtra = 99
                val secondValue = 2
                val thirdValue = 3
                val fourthValue = 4
                val fifthValue = 5
                val sixthValue = 6
            }
        """.trimIndent()

        val diagExtra = PatchEngine.buildMismatchDiagnostic(fileWithoutLine, findWithExtra)
        assertTrue(diagExtra.candidates.isNotEmpty())
        assertTrue(
            "Expected EXTRA_IN_FIND drift row",
            diagExtra.lineRows.any { it.driftKind == LineDriftKind.EXTRA_IN_FIND && it.findLine.contains("staleExtra") }
        )
        assertTrue(
            "Trailing line should stay aligned after lookahead",
            diagExtra.lineRows.any { it.fileLine.contains("sixthValue") && it.findLine.contains("sixthValue") }
        )
    }

    @Test
    fun `CorrectivePromptBuilder outputs structured English fix prompt with context lines`() {
        val chunk = PatchChunk(
            id = "c1",
            index = 1,
            title = "Fix Login",
            targetFilePath = "src/Auth.kt",
            rawMentionedPath = "src/Auth.kt",
            language = CodeLanguage.KOTLIN,
            findCode = "val token = old()",
            replaceCode = "val token = next()",
            startLineHint = 3
        )
        val fileContent = "package auth\n\nfun login() {\n    val token = current()\n}\n"
        val eval = SmartPatchPlanner.evaluateChunk(chunk, fileContent, flexibleIndentEnabled = true)
        val prompt = CorrectivePromptBuilder.build(chunk, eval, fileContent)

        assertNotNull(prompt)
        assertTrue(prompt.contains("src/Auth.kt"))
        assertTrue(prompt.contains("Failure Reason"))
        assertTrue(prompt.contains("val token = current()"))
    }
}
