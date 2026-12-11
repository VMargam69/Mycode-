package com.example.patchforge.engine

data class MatchOccurrence(
    val startOffset: Int,
    val length: Int,
    val startLine: Int, // 1-based
    val endLine: Int,   // 1-based
    val isFlexible: Boolean
)

data class FuzzyCandidate(
    val startLine: Int, // 1-based
    val endLine: Int,   // 1-based
    val startOffset: Int,
    val length: Int,
    val similarityPercent: Int // 0..100
)

enum class DiffOp {
    EQ,
    DEL,
    INS
}

data class DiffSegment(
    val op: DiffOp,
    val text: String
)

data class LineDiffResult(
    val segments: List<DiffSegment>,
    val firstDiffColumn: Int,       // 0-based, -1 if identical
    val leadingWhitespaceDelta: Int, // fileLeading - findLeading
    val trailingWhitespaceDiff: Boolean,
    val internalWhitespaceOnly: Boolean,
    val caseOnlyDiff: Boolean,
    val hasGhostChars: Boolean
)

data class AutoFixResult(
    val fixedFindBlock: String,
    val healedStartLine: Int, // 1-based
    val healedEndLine: Int,   // 1-based
    val wasBracketHealed: Boolean,
    val contextLinesExpanded: Int,
    val resultingMatchCount: Int
)

enum class TriageBadge {
    UNBALANCED_BRACKETS,
    GHOST_CHARS,
    CASE_MISMATCH,
    INDENTATION_ONLY
}

data class LineDiagnosticRow(
    val findLineIndex: Int, // 0-based inside findBlock
    val fileLineNumber: Int, // 1-based in file
    val fileLine: String,
    val findLine: String,
    val diff: LineDiffResult
)

data class MismatchDiagnostic(
    val candidates: List<FuzzyCandidate>,
    val selectedCandidateIndex: Int,
    val badges: Set<TriageBadge>,
    val lineRows: List<LineDiagnosticRow>
)
