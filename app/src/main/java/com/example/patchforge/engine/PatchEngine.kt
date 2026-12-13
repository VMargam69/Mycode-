package com.example.patchforge.engine

import java.text.Normalizer

/**
 * Unified PatchForge engine facade.
 * Uses C++17 NDK (`NativePatchEngine`) on Android devices and automatically falls back
 * to `JvmPatchEngine` in local JVM unit tests.
 */
object PatchEngine {

    val isNativeCppEngineActive: Boolean
        get() = NativePatchEngine.isAvailable

    val isUsingNativeEngine: Boolean
        get() = isNativeCppEngineActive

    /**
     * Full UTF-8 NFC normalization preserving ZWJ (`\u200D`) and ZWNJ (`\u200C`)
     * so Odia/Hindi/Indic script clusters are never corrupted.
     */
    fun normalize(input: String): String {
        val nfc = if (Normalizer.isNormalized(input, Normalizer.Form.NFC)) {
            input
        } else {
            Normalizer.normalize(input, Normalizer.Form.NFC)
        }
        return if (NativePatchEngine.isAvailable) {
            NativePatchEngine.normalizeText(nfc)
        } else {
            JvmPatchEngine.normalizeText(nfc)
        }
    }

    fun findOccurrences(
        content: String,
        findBlock: String,
        flexibleIndent: Boolean = true
    ): List<MatchOccurrence> {
        val normContent = normalize(content)
        val normFind = normalize(findBlock)
        val primary = if (NativePatchEngine.isAvailable) {
            NativePatchEngine.findOccurrences(normContent, normFind, flexibleIndent)
        } else {
            JvmPatchEngine.findOccurrences(normContent, normFind, flexibleIndent)
        }
        if (primary.isNotEmpty() || !flexibleIndent || normFind.contains('\n')) {
            return primary
        }
        // Stage 13 Collapsed-Line Copy Rescue (also active when C++17 native engine is loaded)
        return JvmPatchEngine.findCollapsedWhitespaceOccurrences(normContent, normFind)
    }

    fun findFuzzyCandidates(
        content: String,
        findBlock: String,
        minSimilarity: Double = 0.65,
        maxResults: Int = 3
    ): List<FuzzyCandidate> {
        val normContent = normalize(content)
        val normFind = normalize(findBlock)
        return if (NativePatchEngine.isAvailable) {
            NativePatchEngine.findFuzzyCandidates(normContent, normFind, minSimilarity, maxResults)
        } else {
            JvmPatchEngine.findFuzzyCandidates(normContent, normFind, minSimilarity, maxResults)
        }
    }

    fun computeLineDiff(fileLine: String, findLine: String): LineDiffResult {
        return if (NativePatchEngine.isAvailable) {
            NativePatchEngine.computeLineDiff(fileLine, findLine)
        } else {
            JvmPatchEngine.computeLineDiff(fileLine, findLine)
        }
    }

    fun isBracketBalanced(text: String): Boolean {
        return if (NativePatchEngine.isAvailable) {
            NativePatchEngine.isBracketBalanced(text)
        } else {
            JvmPatchEngine.isBracketBalanced(text)
        }
    }

    fun autoFixFindBlock(
        content: String,
        startLine1Based: Int,
        endLine1Based: Int
    ): AutoFixResult {
        val normContent = normalize(content)
        if (!NativePatchEngine.isAvailable) {
            return JvmPatchEngine.autoFixFindBlock(normContent, startLine1Based, endLine1Based)
        }
        val nativeRes = NativePatchEngine.autoFixFindBlock(normContent, startLine1Based, endLine1Based)
        val exactCount = findOccurrences(normContent, nativeRes.fixedFindBlock, flexibleIndent = false).size
        return if (exactCount > 1 || nativeRes.resultingMatchCount > 1) {
            JvmPatchEngine.autoFixFindBlock(normContent, nativeRes.healedStartLine, nativeRes.healedEndLine)
        } else {
            nativeRes.copy(resultingMatchCount = exactCount)
        }
    }

    fun applyProportionalIndent(
        matchedFileBlock: String,
        originalFindBlock: String,
        replaceBlock: String
    ): String {
        return if (NativePatchEngine.isAvailable) {
            NativePatchEngine.applyProportionalIndent(matchedFileBlock, originalFindBlock, replaceBlock)
        } else {
            JvmPatchEngine.applyProportionalIndent(matchedFileBlock, originalFindBlock, replaceBlock)
        }
    }

    /**
     * Builds a rich diagnostic report for a mismatched Find block against a file.
     */
    fun buildMismatchDiagnostic(
        content: String,
        findBlock: String,
        selectedCandidateIndex: Int = 0
    ): MismatchDiagnostic {
        val normContent = normalize(content)
        val candidates = findFuzzyCandidates(normContent, findBlock, minSimilarity = 0.65, maxResults = 3)
        val badges = LinkedHashSet<TriageBadge>()

        if (!isBracketBalanced(findBlock)) {
            badges.add(TriageBadge.UNBALANCED_BRACKETS)
        }
        if (containsRawGhostChars(findBlock)) {
            badges.add(TriageBadge.GHOST_CHARS)
        }

        if (candidates.isEmpty()) {
            return MismatchDiagnostic(
                candidates = emptyList(),
                selectedCandidateIndex = 0,
                badges = badges,
                lineRows = emptyList()
            )
        }

        val clampedIdx = selectedCandidateIndex.coerceIn(0, candidates.lastIndex)
        val cand = candidates[clampedIdx]
        val fileLines = normContent.split('\n')
        val findLines = normalize(findBlock).split('\n')
        val candSlice = fileLines.subList(
            (cand.startLine - 1).coerceIn(0, fileLines.size),
            cand.endLine.coerceIn(0, fileLines.size)
        )

        val rowCount = maxOf(candSlice.size, findLines.size)
        val rows = ArrayList<LineDiagnosticRow>(rowCount)
        var anyNonIndentDiff = false
        var anyIndentDiff = false
        var anyCaseDiff = false

        for (i in 0 until rowCount) {
            val fLine = candSlice.getOrElse(i) { "" }
            val pLine = findLines.getOrElse(i) { "" }
            val diff = computeLineDiff(fLine, pLine)
            if (diff.hasGhostChars) badges.add(TriageBadge.GHOST_CHARS)
            if (diff.caseOnlyDiff) anyCaseDiff = true
            if (fLine != pLine) {
                if (fLine.trim() == pLine.trim()) {
                    anyIndentDiff = true
                } else {
                    anyNonIndentDiff = true
                }
            }
            rows.add(
                LineDiagnosticRow(
                    findLineIndex = i,
                    fileLineNumber = cand.startLine + i,
                    fileLine = fLine,
                    findLine = pLine,
                    diff = diff
                )
            )
        }

        if (anyCaseDiff) badges.add(TriageBadge.CASE_MISMATCH)
        if (anyIndentDiff && !anyNonIndentDiff) badges.add(TriageBadge.INDENTATION_ONLY)

        return MismatchDiagnostic(
            candidates = candidates,
            selectedCandidateIndex = clampedIdx,
            badges = badges,
            lineRows = rows
        )
    }

    /**
     * Applies a single replacement occurrence with proportional indentation dual-sync.
     */
    fun applyReplacement(
        content: String,
        occurrence: MatchOccurrence,
        originalFindBlock: String,
        replaceBlock: String
    ): String {
        val normContent = normalize(content)
        val normFind = normalize(originalFindBlock)
        val normReplace = normalize(replaceBlock)
        val start = occurrence.startOffset.coerceIn(0, normContent.length)
        val end = (occurrence.startOffset + occurrence.length).coerceIn(start, normContent.length)
        val matchedFileBlock = normContent.substring(start, end)
        val alignedReplace = if (occurrence.isFlexible) {
            applyProportionalIndent(matchedFileBlock, normFind, normReplace)
        } else {
            normReplace
        }
        return buildString(normContent.length - occurrence.length + alignedReplace.length) {
            append(normContent, 0, start)
            append(alignedReplace)
            append(normContent, end, normContent.length)
        }
    }

    private fun containsRawGhostChars(s: String): Boolean {
        for (c in s) {
            when (c) {
                '\u00A0', '\u200B', '\uFEFF', '\u201C', '\u201D', '\u2018', '\u2019' -> return true
            }
        }
        return false
    }
}
