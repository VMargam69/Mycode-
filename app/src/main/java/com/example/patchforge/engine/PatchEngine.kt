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

    private val ELISION_LINE_REGEX = Regex(
        """^\s*(?:\.\.\.|//\s*\.\.\.(?:\s+existing\s+code\s*\.\.\.)?|/\*\s*\.\.\.\s*\*/|#\s*\.\.\.|<!--\s*\.\.\.\s*-->)\s*$""",
        RegexOption.IGNORE_CASE
    )

    private fun findOccurrencesCore(
        normContent: String,
        normFind: String,
        flexibleIndent: Boolean
    ): List<MatchOccurrence> {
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

    fun findOccurrences(
        content: String,
        findBlock: String,
        flexibleIndent: Boolean = true
    ): List<MatchOccurrence> {
        val normContent = normalize(content)
        val normFind = normalize(findBlock)
        val primary = findOccurrencesCore(normContent, normFind, flexibleIndent)
        if (primary.isNotEmpty()) {
            return primary
        }
        // Stage 20B: Aider-style elision (`// ...`, `...`, `// ... existing code ...`) guarded fallback
        return tryDotDotDots(normContent, normFind, flexibleIndent)
    }

    /**
     * Aider-style `tryDotDotDots` elision matcher:
     * Splits [normFind] on a single standalone elision line into prefix and suffix anchors.
     * Succeeds ONLY when both anchors are non-blank, each matches uniquely (`size == 1`),
     * `prefixEnd <= suffixStart`, and the elided middle span is <= 250 lines.
     */
    internal fun tryDotDotDots(
        normContent: String,
        normFind: String,
        flexibleIndent: Boolean = true
    ): List<MatchOccurrence> {
        if (normContent.isEmpty() || !normFind.contains('\n')) return emptyList()
        val lines = normFind.split('\n')
        val elisionIndices = lines.indices.filter { ELISION_LINE_REGEX.matches(lines[it]) }
        if (elisionIndices.size != 1) return emptyList()

        val splitIdx = elisionIndices[0]
        if (splitIdx <= 0 || splitIdx >= lines.lastIndex) return emptyList()

        val prefix = lines.subList(0, splitIdx).joinToString("\n")
        val suffix = lines.subList(splitIdx + 1, lines.size).joinToString("\n")
        if (prefix.isBlank() || suffix.isBlank()) return emptyList()

        val prefixOccs = findOccurrencesCore(normContent, prefix, flexibleIndent)
        if (prefixOccs.size != 1) return emptyList()

        val suffixOccs = findOccurrencesCore(normContent, suffix, flexibleIndent)
        if (suffixOccs.size != 1) return emptyList()

        val pOcc = prefixOccs[0]
        val sOcc = suffixOccs[0]
        if (pOcc.startOffset + pOcc.length > sOcc.startOffset) return emptyList()
        val middleSpanLines = sOcc.startLine - pOcc.endLine
        if (middleSpanLines < 0 || middleSpanLines > 250) return emptyList()

        return listOf(
            MatchOccurrence(
                startOffset = pOcc.startOffset,
                length = (sOcc.startOffset + sOcc.length) - pOcc.startOffset,
                startLine = pOcc.startLine,
                endLine = sOcc.endLine,
                isFlexible = pOcc.isFlexible || sOcc.isFlexible,
                isElisionMatch = true
            )
        )
    }

    fun findFuzzyCandidates(
        content: String,
        findBlock: String,
        minSimilarity: Double = 0.65,
        maxResults: Int = 3
    ): List<FuzzyCandidate> {
        val normContent = normalize(content)
        val normFind = normalize(findBlock)
        val needleCount = normFind.split('\n').size.coerceAtLeast(1)
        val maxSpanDelta = kotlin.math.max(3, kotlin.math.round(needleCount * 0.25).toInt())

        val raw = if (NativePatchEngine.isAvailable) {
            val nativeCandidates = NativePatchEngine.findFuzzyCandidates(normContent, normFind, minSimilarity, maxResults)
            if (nativeCandidates.isNotEmpty() || needleCount <= 8) {
                nativeCandidates
            } else {
                // Supplement with 8-anchor JVM matcher on larger blocks if native 4-anchor missed
                JvmPatchEngine.findFuzzyCandidates(normContent, normFind, minSimilarity, maxResults)
            }
        } else {
            JvmPatchEngine.findFuzzyCandidates(normContent, normFind, minSimilarity, maxResults)
        }
        return raw.filter { cand ->
            val span = cand.endLine - cand.startLine + 1
            kotlin.math.abs(span - needleCount) <= maxSpanDelta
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
     * Builds a rich diagnostic report for a mismatched Find block against a file,
     * with ±4 line-drift alignment so single inserted/deleted lines do not cascade false errors.
     */
    fun buildMismatchDiagnostic(
        content: String,
        findBlock: String,
        selectedCandidateIndex: Int = 0,
        startLineHint: Int? = null
    ): MismatchDiagnostic {
        val normContent = normalize(content)
        val rawCandidates = findFuzzyCandidates(normContent, findBlock, minSimilarity = 0.65, maxResults = 3)
        val candidates = if (startLineHint != null && rawCandidates.size > 1) {
            rawCandidates.sortedWith(
                compareBy<FuzzyCandidate> { cand ->
                    val dist = kotlin.math.abs(cand.startLine - startLineHint)
                    if (dist <= 40) 0 else 1
                }.thenBy { cand ->
                    val dist = kotlin.math.abs(cand.startLine - startLineHint)
                    if (dist <= 40) dist else -cand.similarityPercent
                }.thenByDescending { it.similarityPercent }
            )
        } else {
            rawCandidates
        }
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

        val rows = ArrayList<LineDiagnosticRow>(maxOf(candSlice.size, findLines.size))
        var anyNonIndentDiff = false
        var anyIndentDiff = false
        var anyCaseDiff = false

        var fIdx = 0
        var pIdx = 0
        while (fIdx < candSlice.size || pIdx < findLines.size) {
            val fLine = candSlice.getOrNull(fIdx)
            val pLine = findLines.getOrNull(pIdx)

            if (fLine != null && pLine != null && fLine.trim() == pLine.trim()) {
                val diff = computeLineDiff(fLine, pLine)
                if (diff.hasGhostChars) badges.add(TriageBadge.GHOST_CHARS)
                if (diff.caseOnlyDiff) anyCaseDiff = true
                if (fLine != pLine) anyIndentDiff = true
                rows.add(
                    LineDiagnosticRow(
                        findLineIndex = pIdx,
                        fileLineNumber = cand.startLine + fIdx,
                        fileLine = fLine,
                        findLine = pLine,
                        diff = diff,
                        driftKind = LineDriftKind.MATCH_OR_DIFF
                    )
                )
                fIdx++
                pIdx++
                continue
            }

            // Lookahead up to +4 in file slice -> Missing line(s) in FIND block
            var missingShift = 0
            if (pLine != null && pLine.trim().isNotEmpty()) {
                for (shift in 1..4) {
                    val peek = candSlice.getOrNull(fIdx + shift) ?: break
                    if (peek.trim() == pLine.trim()) {
                        missingShift = shift
                        break
                    }
                }
            }
            if (missingShift > 0) {
                anyNonIndentDiff = true
                repeat(missingShift) {
                    val skippedFileLine = candSlice[fIdx]
                    val diff = computeLineDiff(skippedFileLine, "")
                    if (diff.hasGhostChars) badges.add(TriageBadge.GHOST_CHARS)
                    rows.add(
                        LineDiagnosticRow(
                            findLineIndex = pIdx,
                            fileLineNumber = cand.startLine + fIdx,
                            fileLine = skippedFileLine,
                            findLine = "",
                            diff = diff,
                            driftKind = LineDriftKind.MISSING_IN_FIND
                        )
                    )
                    fIdx++
                }
                continue
            }

            // Lookahead up to +4 in FIND lines -> Extra line(s) in FIND block
            var extraShift = 0
            if (fLine != null && fLine.trim().isNotEmpty()) {
                for (shift in 1..4) {
                    val peek = findLines.getOrNull(pIdx + shift) ?: break
                    if (peek.trim() == fLine.trim()) {
                        extraShift = shift
                        break
                    }
                }
            }
            if (extraShift > 0) {
                anyNonIndentDiff = true
                repeat(extraShift) {
                    val extraFindLine = findLines[pIdx]
                    val diff = computeLineDiff("", extraFindLine)
                    if (diff.hasGhostChars) badges.add(TriageBadge.GHOST_CHARS)
                    rows.add(
                        LineDiagnosticRow(
                            findLineIndex = pIdx,
                            fileLineNumber = cand.startLine + fIdx.coerceAtMost(candSlice.size),
                            fileLine = "",
                            findLine = extraFindLine,
                            diff = diff,
                            driftKind = LineDriftKind.EXTRA_IN_FIND
                        )
                    )
                    pIdx++
                }
                continue
            }

            // Direct mismatch or tail surplus
            val safeFile = fLine ?: ""
            val safeFind = pLine ?: ""
            val diff = computeLineDiff(safeFile, safeFind)
            if (diff.hasGhostChars) badges.add(TriageBadge.GHOST_CHARS)
            if (diff.caseOnlyDiff) anyCaseDiff = true
            if (safeFile != safeFind) {
                if (safeFile.trim() == safeFind.trim()) {
                    anyIndentDiff = true
                } else {
                    anyNonIndentDiff = true
                }
            }
            val driftKind = when {
                fLine == null -> LineDriftKind.EXTRA_IN_FIND
                pLine == null -> LineDriftKind.MISSING_IN_FIND
                else -> LineDriftKind.MATCH_OR_DIFF
            }
            rows.add(
                LineDiagnosticRow(
                    findLineIndex = pIdx.coerceAtMost(maxOf(0, findLines.lastIndex)),
                    fileLineNumber = cand.startLine + fIdx,
                    fileLine = safeFile,
                    findLine = safeFind,
                    diff = diff,
                    driftKind = driftKind
                )
            )
            if (fIdx < candSlice.size) fIdx++
            if (pIdx < findLines.size) pIdx++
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
     * Applies a single replacement occurrence with proportional indentation dual-sync
     * and Aider elision middle-span preservation when [MatchOccurrence.isElisionMatch] is true.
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

        val resolvedReplace = if (occurrence.isElisionMatch) {
            spliceElidedMiddleIfNeeded(matchedFileBlock, normFind, normReplace)
        } else {
            normReplace
        }

        val alignedReplace = if (occurrence.isFlexible && !occurrence.isElisionMatch) {
            applyProportionalIndent(matchedFileBlock, normFind, resolvedReplace)
        } else {
            resolvedReplace
        }
        return buildString(normContent.length - occurrence.length + alignedReplace.length) {
            append(normContent, 0, start)
            append(alignedReplace)
            append(normContent, end, normContent.length)
        }
    }

    private fun spliceElidedMiddleIfNeeded(
        matchedFileBlock: String,
        normFind: String,
        normReplace: String
    ): String {
        val findLines = normFind.split('\n')
        val replLines = normReplace.split('\n')
        val findElisionIdx = findLines.indexOfFirst { ELISION_LINE_REGEX.matches(it) }
        val replElisionIdx = replLines.indexOfFirst { ELISION_LINE_REGEX.matches(it) }
        if (findElisionIdx <= 0 || replElisionIdx < 0) return normReplace

        val fileLines = matchedFileBlock.split('\n')
        val prefixCount = findElisionIdx
        val suffixCount = findLines.size - 1 - findElisionIdx
        if (prefixCount + suffixCount > fileLines.size) return normReplace

        val middleLines = fileLines.subList(prefixCount, fileLines.size - suffixCount)
        val out = ArrayList<String>(replLines.size + middleLines.size)
        out.addAll(replLines.subList(0, replElisionIdx))
        out.addAll(middleLines)
        if (replElisionIdx + 1 < replLines.size) {
            out.addAll(replLines.subList(replElisionIdx + 1, replLines.size))
        }
        return out.joinToString("\n")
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
