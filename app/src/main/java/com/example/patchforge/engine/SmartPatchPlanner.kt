package com.example.patchforge.engine

import com.example.patchforge.parser.AiResponseParser
import com.example.patchforge.parser.ChunkEvaluation
import com.example.patchforge.parser.ChunkMatchStatus
import com.example.patchforge.parser.PatchChunk
import kotlin.math.abs

/**
 * Pure, deterministic Stage 20 patch evaluator & Strict All-or-Nothing Dry-Run planner.
 * Shared directly between `PatchForgeViewModel` and JVM unit tests (`Stage20SmartPatcherEngineTest`).
 */
object SmartPatchPlanner {

    private const val HINT_WINDOW_LINES = 40

    data class AtomicApplyPlan(
        val mutations: Map<String, String>,
        val createdFiles: Set<String>,
        val appliedCount: Int,
        val abortedByStrictGate: Boolean,
        val failingChunkIndices: List<Int>,
        val failureMessage: String?
    )

    fun evaluateChunk(
        chunk: PatchChunk,
        fileContent: String?,
        flexibleIndentEnabled: Boolean,
        selectedCandidateIndex: Int = 0
    ): ChunkEvaluation {
        if (chunk.malformedWarning != null) {
            return ChunkEvaluation(chunk.id, ChunkMatchStatus.MALFORMED)
        }

        if (chunk.isNewFile) {
            val target = chunk.targetFilePath
            if (target == null || AiResponseParser.validateAndNormalizeNewFilePath(target) == null) {
                return ChunkEvaluation(chunk.id, ChunkMatchStatus.MALFORMED)
            }
            if (fileContent != null && PatchEngine.normalize(fileContent) == PatchEngine.normalize(chunk.replaceCode)) {
                return ChunkEvaluation(chunk.id, ChunkMatchStatus.DONE)
            }
            return ChunkEvaluation(chunk.id, ChunkMatchStatus.NEW_FILE)
        }

        if (chunk.targetFilePath == null && chunk.ambiguousCandidates.isNotEmpty()) {
            return ChunkEvaluation(chunk.id, ChunkMatchStatus.AMBIGUOUS_FILE)
        }
        if (chunk.targetFilePath == null || fileContent == null) {
            return ChunkEvaluation(chunk.id, ChunkMatchStatus.NOT_FOUND)
        }

        if (chunk.hashlineOps.isNotEmpty()) {
            val hashRes = HashlineEngine.applyOps(fileContent, chunk.hashlineOps)
            return if (hashRes.success) {
                val hintDist = if (chunk.startLineHint != null && hashRes.occurrences.isNotEmpty()) {
                    abs(hashRes.occurrences.first().startLine - chunk.startLineHint)
                } else {
                    null
                }
                ChunkEvaluation(
                    chunkId = chunk.id,
                    status = ChunkMatchStatus.EXACT,
                    occurrences = hashRes.occurrences,
                    hintDistanceLines = hintDist
                )
            } else {
                ChunkEvaluation(
                    chunkId = chunk.id,
                    status = ChunkMatchStatus.NOT_FOUND,
                    errorNote = hashRes.errorMessage
                )
            }
        }

        val rawOccs = PatchEngine.findOccurrences(fileContent, chunk.findCode, flexibleIndentEnabled)
        if (rawOccs.isNotEmpty()) {
            val (orderedOccs, hintDist) = prioritizeOccurrencesByHint(rawOccs, chunk.startLineHint)
            if (orderedOccs.size > 1 && !chunk.userConfirmedOccurrence) {
                return ChunkEvaluation(
                    chunkId = chunk.id,
                    status = ChunkMatchStatus.AMBIGUOUS_MATCH,
                    occurrences = orderedOccs,
                    hintDistanceLines = hintDist
                )
            }
            val activeOcc = orderedOccs.getOrNull(chunk.activeOccurrenceIndex) ?: orderedOccs.first()
            val status = if (activeOcc.isFlexible) ChunkMatchStatus.FLEXIBLE else ChunkMatchStatus.EXACT
            return ChunkEvaluation(
                chunkId = chunk.id,
                status = status,
                occurrences = orderedOccs,
                hintDistanceLines = hintDist
            )
        }

        val alreadyDone = chunk.replaceCode.isNotBlank() &&
            PatchEngine.findOccurrences(fileContent, chunk.replaceCode, flexibleIndentEnabled).isNotEmpty()
        if (alreadyDone) {
            return ChunkEvaluation(chunk.id, ChunkMatchStatus.DONE)
        }

        val diag = PatchEngine.buildMismatchDiagnostic(
            content = fileContent,
            findBlock = chunk.findCode,
            selectedCandidateIndex = selectedCandidateIndex,
            startLineHint = chunk.startLineHint
        )
        val best = diag.candidates.getOrNull(diag.selectedCandidateIndex)
        val hintDist = if (chunk.startLineHint != null && best != null) {
            abs(best.startLine - chunk.startLineHint)
        } else {
            null
        }
        val status = if (best != null) ChunkMatchStatus.FUZZY else ChunkMatchStatus.NOT_FOUND
        return ChunkEvaluation(
            chunkId = chunk.id,
            status = status,
            bestFuzzy = best,
            diagnostic = diag,
            hintDistanceLines = hintDist
        )
    }

    /**
     * Simulates all mutations in memory first.
     * When [strictAllOrNothing] is true, ANY failing, malformed, ambiguous, or unconfirmed
     * multi-match chunk aborts the entire batch with 0 mutations.
     */
    fun planAtomicApply(
        chunks: List<PatchChunk>,
        readFileOrNull: (relativePath: String) -> String?,
        flexibleIndentEnabled: Boolean,
        strictAllOrNothing: Boolean = true
    ): AtomicApplyPlan {
        if (chunks.isEmpty()) {
            return AtomicApplyPlan(
                mutations = emptyMap(),
                createdFiles = emptySet(),
                appliedCount = 0,
                abortedByStrictGate = false,
                failingChunkIndices = emptyList(),
                failureMessage = "No chunks to apply"
            )
        }

        val workingFiles = LinkedHashMap<String, String>()
        val createdFiles = LinkedHashSet<String>()
        val failingReasons = ArrayList<String>()
        val failingIndices = ArrayList<Int>()
        var applied = 0

        for (chunk in chunks) {
            if (chunk.malformedWarning != null) {
                failingIndices.add(chunk.index)
                failingReasons.add("Chunk #${chunk.index}: ${chunk.malformedWarning}")
                continue
            }

            val target = chunk.targetFilePath
            if (target == null) {
                failingIndices.add(chunk.index)
                val reason = if (chunk.ambiguousCandidates.isNotEmpty()) {
                    "Chunk #${chunk.index}: Ambiguous file path"
                } else {
                    "Chunk #${chunk.index}: Missing target file"
                }
                failingReasons.add(reason)
                continue
            }

            if (chunk.isNewFile) {
                val safePath = AiResponseParser.validateAndNormalizeNewFilePath(target)
                if (safePath == null) {
                    failingIndices.add(chunk.index)
                    failingReasons.add("Chunk #${chunk.index}: Unsafe new file path '$target'")
                    continue
                }
                val existing = workingFiles[safePath] ?: readFileOrNull(safePath)
                if (existing == null) {
                    createdFiles.add(safePath)
                }
                val normalizedNew = PatchEngine.normalize(chunk.replaceCode)
                if (existing == null || PatchEngine.normalize(existing) != normalizedNew) {
                    workingFiles[safePath] = normalizedNew
                    applied++
                }
                continue
            }

            val currentText = workingFiles[target] ?: readFileOrNull(target)
            if (currentText == null) {
                failingIndices.add(chunk.index)
                failingReasons.add("Chunk #${chunk.index}: File '$target' not found")
                continue
            }

            if (chunk.hashlineOps.isNotEmpty()) {
                val hashRes = HashlineEngine.applyOps(currentText, chunk.hashlineOps)
                if (!hashRes.success || hashRes.updatedContent == null) {
                    failingIndices.add(chunk.index)
                    failingReasons.add("Chunk #${chunk.index}: ${hashRes.errorMessage ?: "Stale Hashline reference"}")
                } else {
                    workingFiles[target] = hashRes.updatedContent
                    applied++
                }
                continue
            }

            val rawOccs = PatchEngine.findOccurrences(currentText, chunk.findCode, flexibleIndentEnabled)
            if (rawOccs.isEmpty()) {
                val alreadyDone = chunk.replaceCode.isNotBlank() &&
                    PatchEngine.findOccurrences(currentText, chunk.replaceCode, flexibleIndentEnabled).isNotEmpty()
                if (!alreadyDone) {
                    failingIndices.add(chunk.index)
                    val hintNote = chunk.startLineHint?.let { " near L$it" } ?: ""
                    failingReasons.add("Chunk #${chunk.index}: No exact/flexible match in ${target.substringAfterLast('/')}$hintNote")
                }
                continue
            }

            val (orderedOccs, _) = prioritizeOccurrencesByHint(rawOccs, chunk.startLineHint)
            if (orderedOccs.size > 1 && !chunk.userConfirmedOccurrence) {
                failingIndices.add(chunk.index)
                val lineList = orderedOccs.take(4).joinToString(", ") { "L${it.startLine}" }
                failingReasons.add("Chunk #${chunk.index}: Matched ${orderedOccs.size}x ($lineList) — confirm match or expand context")
                continue
            }

            val occ = orderedOccs.getOrNull(chunk.activeOccurrenceIndex) ?: orderedOccs.first()
            workingFiles[target] = PatchEngine.applyReplacement(currentText, occ, chunk.findCode, chunk.replaceCode)
            applied++
        }

        if (strictAllOrNothing && failingIndices.isNotEmpty()) {
            return AtomicApplyPlan(
                mutations = emptyMap(),
                createdFiles = emptySet(),
                appliedCount = 0,
                abortedByStrictGate = true,
                failingChunkIndices = failingIndices,
                failureMessage = "Strict Dry-Run Aborted (0 files written): ${failingReasons.take(3).joinToString("; ")}"
            )
        }

        return AtomicApplyPlan(
            mutations = workingFiles,
            createdFiles = createdFiles,
            appliedCount = applied,
            abortedByStrictGate = false,
            failingChunkIndices = failingIndices,
            failureMessage = if (applied == 0 && failingReasons.isNotEmpty()) failingReasons.first() else null
        )
    }

    internal fun prioritizeOccurrencesByHint(
        occs: List<MatchOccurrence>,
        startLineHint: Int?
    ): Pair<List<MatchOccurrence>, Int?> {
        if (startLineHint == null || occs.isEmpty()) return occs to null
        val sorted = occs.sortedWith(
            compareBy<MatchOccurrence> { occ ->
                if (abs(occ.startLine - startLineHint) <= HINT_WINDOW_LINES) 0 else 1
            }.thenBy { occ ->
                abs(occ.startLine - startLineHint)
            }
        )
        val bestDist = abs(sorted.first().startLine - startLineHint)
        return sorted to bestDist
    }
}
