package com.example.patchforge.parser

import com.example.patchforge.engine.FuzzyCandidate
import com.example.patchforge.engine.HashlineOp
import com.example.patchforge.engine.MatchOccurrence
import com.example.patchforge.engine.MismatchDiagnostic
import com.example.patchforge.workspace.CodeLanguage

data class PatchChunk(
    val id: String,
    val index: Int, // 1-based display index
    val title: String,
    val targetFilePath: String?, // resolved relative workspace path
    val rawMentionedPath: String?,
    val ambiguousCandidates: List<String> = emptyList(),
    val language: CodeLanguage,
    val findCode: String,
    val replaceCode: String,
    val activeOccurrenceIndex: Int = 0,
    val isNewFile: Boolean = false,
    val startLineHint: Int? = null,
    val malformedWarning: String? = null,
    val newFileOverwriteWarning: String? = null,
    val userConfirmedOccurrence: Boolean = false,
    val hashlineOps: List<HashlineOp> = emptyList()
)

enum class ChunkMatchStatus {
    EXACT,
    FLEXIBLE,
    DONE,
    FUZZY,
    NOT_FOUND,
    AMBIGUOUS_FILE,
    NEW_FILE,
    AMBIGUOUS_MATCH,
    MALFORMED
}

data class ChunkEvaluation(
    val chunkId: String,
    val status: ChunkMatchStatus,
    val occurrences: List<MatchOccurrence> = emptyList(),
    val bestFuzzy: FuzzyCandidate? = null,
    val diagnostic: MismatchDiagnostic? = null,
    val hintDistanceLines: Int? = null,
    val errorNote: String? = null
) {
    val primaryLine: Int?
        get() = occurrences.firstOrNull()?.startLine ?: bestFuzzy?.startLine
}

data class OverlapWarning(
    val filePath: String,
    val firstChunkIndex: Int,
    val secondChunkIndex: Int,
    val lineStart: Int,
    val lineEnd: Int
)
