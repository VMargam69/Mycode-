package com.example.patchforge.engine

import com.example.patchforge.parser.ChunkEvaluation
import com.example.patchforge.parser.ChunkMatchStatus
import com.example.patchforge.parser.PatchChunk
import kotlin.math.max
import kotlin.math.min

/**
 * Stage 20C: Builds a compact, ready-to-paste English correction prompt for an AI assistant
 * whenever a chunk fails to match, matches ambiguously, or has a malformed diff marker.
 */
object CorrectivePromptBuilder {

    fun build(
        chunk: PatchChunk,
        evaluation: ChunkEvaluation?,
        fileContent: String?
    ): String {
        val targetPath = chunk.targetFilePath ?: chunk.rawMentionedPath ?: "(unresolved file)"
        val failureReason = when {
            chunk.malformedWarning != null ->
                "Malformed diff: ${chunk.malformedWarning}"
            evaluation?.errorNote != null ->
                evaluation.errorNote
            evaluation?.status == ChunkMatchStatus.AMBIGUOUS_MATCH -> {
                val lines = evaluation.occurrences.joinToString(", ") { it.startLine.toString() }
                "Matched ${evaluation.occurrences.size} times at lines $lines — add 3 lines of surrounding context"
            }
            evaluation?.status == ChunkMatchStatus.AMBIGUOUS_FILE ->
                "Ambiguous file '${chunk.rawMentionedPath}' matched ${chunk.ambiguousCandidates.joinToString(", ")} — specify full path"
            evaluation?.bestFuzzy != null -> {
                val cand = evaluation.bestFuzzy
                "0% exact match — nearest candidate at lines ${cand.startLine}–${cand.endLine} (${cand.similarityPercent}%)"
            }
            else -> "0% match — SEARCH block was not found in `$targetPath`"
        }

        val anchorStartLine: Int
        val anchorEndLine: Int
        when {
            evaluation?.bestFuzzy != null -> {
                anchorStartLine = evaluation.bestFuzzy.startLine
                anchorEndLine = evaluation.bestFuzzy.endLine
            }
            evaluation?.occurrences?.isNotEmpty() == true -> {
                val occ = evaluation.occurrences.getOrNull(chunk.activeOccurrenceIndex)
                    ?: evaluation.occurrences.first()
                anchorStartLine = occ.startLine
                anchorEndLine = occ.endLine
            }
            chunk.startLineHint != null -> {
                anchorStartLine = chunk.startLineHint
                anchorEndLine = chunk.startLineHint
            }
            else -> {
                anchorStartLine = 1
                anchorEndLine = 1
            }
        }

        val contextBlock = buildContextSlice(fileContent, anchorStartLine, anchorEndLine, radius = 5)

        return buildString {
            appendLine("Your previous patch chunk failed to apply cleanly. Please regenerate ONLY this chunk using exact file lines.")
            appendLine()
            appendLine("- **File:** `$targetPath`")
            appendLine("- **Chunk:** ${chunk.title}")
            appendLine("- **Failure Reason:** $failureReason")
            if (contextBlock.isNotBlank()) {
                appendLine()
                appendLine("### Real File Context (±5 lines around L$anchorStartLine–$anchorEndLine):")
                appendLine("```")
                appendLine(contextBlock)
                appendLine("```")
            }
            appendLine()
            append("Reply with one clean `<<<<<<< SEARCH ... ======= ... >>>>>>> REPLACE` block for `$targetPath`.")
        }
    }

    private fun buildContextSlice(
        fileContent: String?,
        startLine1Based: Int,
        endLine1Based: Int,
        radius: Int
    ): String {
        if (fileContent.isNullOrBlank()) return ""
        val lines = PatchEngine.normalize(fileContent).split('\n')
        if (lines.isEmpty()) return ""
        val fromIdx = max(0, startLine1Based - 1 - radius)
        val toIdx = min(lines.lastIndex, max(startLine1Based, endLine1Based) - 1 + radius)
        if (fromIdx > toIdx) return ""
        return buildString {
            for (i in fromIdx..toIdx) {
                if (i > fromIdx) append('\n')
                append(String.format("%4d | %s", i + 1, lines[i]))
            }
        }
    }
}
