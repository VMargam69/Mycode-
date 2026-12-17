package com.example.patchforge.engine

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pure-Kotlin deterministic implementation mirroring `patchforge_engine.cpp` algorithm-for-algorithm.
 * Used as the JVM fallback for fast local unit testing (`./gradlew testDebugUnitTest`) and
 * defensive fallback if native `.so` is unavailable.
 */
object JvmPatchEngine {

    private data class LineSpan(
        val start: Int,
        val end: Int,
        val text: String,
        val trimmed: String
    )

    private fun isHorizWs(c: Char): Boolean = c == ' ' || c == '\t'

    private fun trimHoriz(s: String): String {
        var start = 0
        while (start < s.length && isHorizWs(s[start])) start++
        var end = s.length
        while (end > start && isHorizWs(s[end - 1])) end--
        return s.substring(start, end)
    }

    private fun splitLines(text: String): List<LineSpan> {
        val lines = ArrayList<LineSpan>()
        val n = text.length
        var start = 0
        for (i in 0..n) {
            if (i == n || text[i] == '\n') {
                val slice = text.substring(start, i)
                lines.add(LineSpan(start, i, slice, trimHoriz(slice)))
                start = i + 1
            }
        }
        return lines
    }

    private fun offsetToLine1Based(text: String, offset: Int): Int {
        var line = 1
        val limit = min(offset, text.length)
        for (i in 0 until limit) {
            if (text[i] == '\n') line++
        }
        return line
    }

    private fun toAsciiLower(c: Char): Char =
        if (c in 'A'..'Z') (c.code + 32).toChar() else c

    private fun collapseWs(s: String): String {
        val out = StringBuilder(s.length)
        var inWs = false
        for (c in s) {
            if (isHorizWs(c)) {
                if (!inWs && out.isNotEmpty()) out.append(' ')
                inWs = true
            } else {
                out.append(c)
                inWs = false
            }
        }
        if (out.isNotEmpty() && out.last() == ' ') {
            out.deleteCharAt(out.length - 1)
        }
        return out.toString()
    }

    private fun containsGhostChar(s: String): Boolean {
        for (c in s) {
            when (c) {
                '\u00A0', '\u200B', '\uFEFF', '\u201C', '\u201D', '\u2018', '\u2019' -> return true
            }
        }
        return false
    }

    private fun bigramSimilarity(aRaw: String, bRaw: String): Double {
        val a = trimHoriz(aRaw)
        val b = trimHoriz(bRaw)
        if (a.isEmpty() && b.isEmpty()) return 1.0
        if (a.isEmpty() || b.isEmpty()) return 0.0
        if (a == b) return 1.0
        if (a.length < 2 || b.length < 2) {
            return if (a.length == 1 && b.length == 1 && toAsciiLower(a[0]) == toAsciiLower(b[0])) 0.9 else 0.0
        }

        val countsA = HashMap<Int, Int>(a.length)
        for (i in 0 until a.length - 1) {
            val key = (toAsciiLower(a[i]).code shl 16) or toAsciiLower(a[i + 1]).code
            countsA[key] = (countsA[key] ?: 0) + 1
        }
        var intersection = 0
        for (i in 0 until b.length - 1) {
            val key = (toAsciiLower(b[i]).code shl 16) or toAsciiLower(b[i + 1]).code
            val rem = countsA[key] ?: 0
            if (rem > 0) {
                intersection++
                countsA[key] = rem - 1
            }
        }
        val total = ((a.length - 1) + (b.length - 1)).toDouble()
        return (2.0 * intersection) / total
    }

    private fun measureIndentColumns(line: String): Int {
        var cols = 0
        for (c in line) {
            when (c) {
                ' ' -> cols += 1
                '\t' -> cols += 4
                else -> return cols
            }
        }
        return cols
    }

    private fun usesTabsForIndent(block: String): Boolean {
        var tabLines = 0
        var spaceLines = 0
        for (l in splitLines(block)) {
            if (l.trimmed.isEmpty()) continue
            if (l.text.startsWith('\t')) tabLines++
            else if (l.text.startsWith(' ')) spaceLines++
        }
        return tabLines > spaceLines
    }

    private fun makeIndent(cols: Int, preferTabs: Boolean): String {
        if (cols <= 0) return ""
        return if (preferTabs) {
            "\t".repeat(cols / 4) + " ".repeat(cols % 4)
        } else {
            " ".repeat(cols)
        }
    }

    private fun firstNonEmptyIndentCols(lines: List<LineSpan>): Int {
        for (l in lines) {
            if (l.trimmed.isNotEmpty()) return measureIndentColumns(l.text)
        }
        return 0
    }

    fun normalizeText(input: String): String {
        val out = StringBuilder(input.length)
        var i = 0
        while (i < input.length) {
            val c = input[i]
            when (c) {
                '\r' -> {
                    if (i + 1 < input.length && input[i + 1] == '\n') i++
                    out.append('\n')
                }
                '\u00A0' -> out.append(' ')
                '\u200B', '\uFEFF' -> {
                    // Strip ZWSP & BOM; strictly preserve ZWJ (\u200D) and ZWNJ (\u200C)
                }
                else -> out.append(c)
            }
            i++
        }
        return out.toString()
    }

    fun findOccurrences(
        content: String,
        findBlock: String,
        flexibleIndent: Boolean
    ): List<MatchOccurrence> {
        val results = ArrayList<MatchOccurrence>()
        if (content.isEmpty() || findBlock.isEmpty()) return results

        // 1. Exact substring match
        var pos = 0
        while (pos <= content.length) {
            val idx = content.indexOf(findBlock, pos)
            if (idx < 0) break
            val len = findBlock.length
            val startLine = offsetToLine1Based(content, idx)
            val endLine = offsetToLine1Based(content, max(idx, idx + len - 1))
            results.add(MatchOccurrence(idx, len, startLine, endLine, isFlexible = false))
            pos = idx + max(1, len)
        }
        if (results.isNotEmpty() || !flexibleIndent) return results

        // 2. Flexible-indent line-by-line match
        val fileLines = splitLines(content)
        val needleLines = splitLines(findBlock)
        if (needleLines.isEmpty() || needleLines.size > fileLines.size) return results

        val m = needleLines.size
        val n = fileLines.size
        var i = 0
        while (i + m <= n) {
            var allMatch = true
            for (j in 0 until m) {
                if (fileLines[i + j].trimmed != needleLines[j].trimmed) {
                    allMatch = false
                    break
                }
            }
            if (allMatch) {
                val startOff = fileLines[i].start
                val endOff = fileLines[i + m - 1].end
                results.add(
                    MatchOccurrence(
                        startOffset = startOff,
                        length = endOff - startOff,
                        startLine = i + 1,
                        endLine = i + m,
                        isFlexible = true
                    )
                )
                i += m
            } else {
                i++
            }
        }
        if (results.isNotEmpty()) return results

        // 3. Stage 13 Collapsed-Line Copy Rescue:
        // When Android copy-paste flattens multi-line code into a single space-separated line,
        // safely match exact contiguous whitespace-separated tokens back to the original multi-line span.
        if (!findBlock.contains('\n')) {
            return findCollapsedWhitespaceOccurrences(content, findBlock)
        }
        return results
    }

    private data class TokenSpan(
        val text: String,
        val startOffset: Int,
        val endOffset: Int
    )

    /**
     * Stage 13 Collapsed-Line Copy Rescue:
     * Tokenizes [singleLineFind] and [content] by any whitespace run, finds exact contiguous
     * token sequences, and maps each match back to the exact original multi-line character span.
     */
    fun findCollapsedWhitespaceOccurrences(
        content: String,
        singleLineFind: String
    ): List<MatchOccurrence> {
        val results = ArrayList<MatchOccurrence>()
        if (content.isEmpty() || singleLineFind.isEmpty() || singleLineFind.contains('\n')) return results

        val needleTokens = tokenizeByAnyWhitespace(singleLineFind)
        // Require at least 2 tokens so single bare identifiers never trigger collapsed-line matching
        if (needleTokens.size < 2) return results

        val fileTokens = tokenizeByAnyWhitespace(content)
        if (needleTokens.size > fileTokens.size) return results

        val m = needleTokens.size
        val n = fileTokens.size
        var i = 0
        while (i + m <= n) {
            var matched = true
            for (j in 0 until m) {
                if (fileTokens[i + j].text != needleTokens[j].text) {
                    matched = false
                    break
                }
            }
            if (matched) {
                var startOff = fileTokens[i].startOffset
                val endOff = fileTokens[i + m - 1].endOffset
                // Include leading horizontal indent if first matched token begins its line
                var back = startOff
                while (back > 0 && isHorizWs(content[back - 1])) back--
                if (back == 0 || content[back - 1] == '\n') {
                    startOff = back
                }
                val startLine = offsetToLine1Based(content, startOff)
                val endLine = offsetToLine1Based(content, max(startOff, endOff - 1))
                results.add(
                    MatchOccurrence(
                        startOffset = startOff,
                        length = endOff - startOff,
                        startLine = startLine,
                        endLine = endLine,
                        isFlexible = true
                    )
                )
                i += m
            } else {
                i++
            }
        }
        return results
    }

    private fun tokenizeByAnyWhitespace(text: String): List<TokenSpan> {
        val tokens = ArrayList<TokenSpan>()
        val len = text.length
        var i = 0
        while (i < len) {
            while (i < len && isAnyWhitespace(text[i])) i++
            if (i >= len) break
            val start = i
            while (i < len && !isAnyWhitespace(text[i])) i++
            tokens.add(TokenSpan(text.substring(start, i), start, i))
        }
        return tokens
    }

    private fun isAnyWhitespace(c: Char): Boolean {
        return c == ' ' || c == '\t' || c == '\n' || c == '\r' || c == '\u00A0'
    }

    fun findFuzzyCandidates(
        content: String,
        findBlock: String,
        minSimilarity: Double = 0.65,
        maxResults: Int = 3
    ): List<FuzzyCandidate> {
        val candidates = ArrayList<FuzzyCandidate>()
        if (content.isEmpty() || findBlock.isEmpty() || maxResults <= 0) return candidates

        val fileLines = splitLines(content)
        val needleLines = splitLines(findBlock)
        if (fileLines.isEmpty() || needleLines.isEmpty()) return candidates

        val fCount = fileLines.size
        val nCount = needleLines.size

        val nonEmptyIndices = needleLines.indices.filter { needleLines[it].trimmed.isNotEmpty() }
        if (nonEmptyIndices.isEmpty()) return candidates

        val anchorSet = LinkedHashSet<Int>(8)
        anchorSet.add(nonEmptyIndices.first())
        anchorSet.add(nonEmptyIndices[nonEmptyIndices.size / 2])
        anchorSet.add(nonEmptyIndices.last())
        nonEmptyIndices
            .sortedByDescending { needleLines[it].trimmed.length }
            .take(5)
            .forEach { anchorSet.add(it) }
        val anchorIndices = anchorSet.take(8)

        val proposedStarts = HashSet<Int>()
        for (anchorIdx in anchorIndices) {
            val anchorText = needleLines[anchorIdx].trimmed
            for (fi in 0 until fCount) {
                if (fileLines[fi].trimmed.isEmpty()) continue
                if (bigramSimilarity(fileLines[fi].trimmed, anchorText) >= 0.50) {
                    val estStart = max(0, fi - anchorIdx)
                    for (delta in -2..2) {
                        val candStart = estStart + delta
                        if (candStart in 0 until fCount) proposedStarts.add(candStart)
                    }
                }
            }
        }

        if (proposedStarts.isEmpty() && fCount <= 1500) {
            for (fi in 0 until fCount) proposedStarts.add(fi)
        }

        val maxSpanDelta = max(3, (nCount * 0.25).roundToInt())
        data class ScoredWindow(val startIdx: Int, val endIdx: Int, val score: Double)
        val scored = ArrayList<ScoredWindow>(proposedStarts.size)

        for (startIdx in proposedStarts) {
            val endIdx = min(fCount - 1, startIdx + nCount - 1)
            val windowLen = endIdx - startIdx + 1
            // Proportionality Guard (±25% or minimum ±3 lines for short blocks)
            if (abs(windowLen - nCount) > maxSpanDelta) continue

            var weightedSum = 0.0
            var totalWeight = 0.0

            for (j in 0 until nCount) {
                val nTrim = needleLines[j].trimmed
                val weight = max(1, nTrim.length).toDouble()
                totalWeight += weight

                var bestLineSim = 0.0
                for (offset in -1..1) {
                    val targetFi = startIdx + j + offset
                    if (targetFi in startIdx..endIdx) {
                        val lineSim = bigramSimilarity(fileLines[targetFi].trimmed, nTrim)
                        val penalty = if (offset == 0) 1.0 else 0.94
                        bestLineSim = max(bestLineSim, lineSim * penalty)
                    }
                }
                weightedSum += bestLineSim * weight
            }

            val coverage = windowLen.toDouble() / nCount.toDouble()
            val finalScore = if (totalWeight > 0.0) (weightedSum / totalWeight) * coverage else 0.0
            if (finalScore >= minSimilarity) {
                scored.add(ScoredWindow(startIdx, endIdx, finalScore))
            }
        }

        scored.sortWith { a, b ->
            if (abs(a.score - b.score) > 1e-6) b.score.compareTo(a.score)
            else a.startIdx.compareTo(b.startIdx)
        }

        for (sw in scored) {
            val overlaps = candidates.any { chosen ->
                val cStart = chosen.startLine - 1
                val cEnd = chosen.endLine - 1
                !(sw.endIdx < cStart || sw.startIdx > cEnd)
            }
            if (!overlaps) {
                val startOff = fileLines[sw.startIdx].start
                val endOff = fileLines[sw.endIdx].end
                val pct = (sw.score * 100.0).roundToInt().coerceIn(0, 100)
                candidates.add(
                    FuzzyCandidate(
                        startLine = sw.startIdx + 1,
                        endLine = sw.endIdx + 1,
                        startOffset = startOff,
                        length = endOff - startOff,
                        similarityPercent = pct
                    )
                )
                if (candidates.size >= maxResults) break
            }
        }
        return candidates
    }

    fun computeLineDiff(fileLine: String, findLine: String): LineDiffResult {
        val leadingDelta = measureIndentColumns(fileLine) - measureIndentColumns(findLine)
        val hasGhost = containsGhostChar(fileLine) || containsGhostChar(findLine)

        var fileTrail = 0
        while (fileTrail < fileLine.length && isHorizWs(fileLine[fileLine.length - 1 - fileTrail])) fileTrail++
        var findTrail = 0
        while (findTrail < findLine.length && isHorizWs(findLine[findLine.length - 1 - findTrail])) findTrail++
        val trailingDiff = fileTrail != findTrail

        val internalWsOnly = fileLine != findLine && collapseWs(fileLine) == collapseWs(findLine)
        val caseOnly = fileLine != findLine &&
            fileLine.length == findLine.length &&
            fileLine.indices.all { toAsciiLower(fileLine[it]) == toAsciiLower(findLine[it]) }

        val minLen = min(fileLine.length, findLine.length)
        var prefix = 0
        while (prefix < minLen && fileLine[prefix] == findLine[prefix]) prefix++

        val segments = ArrayList<DiffSegment>()
        if (prefix == fileLine.length && prefix == findLine.length) {
            if (fileLine.isNotEmpty()) segments.add(DiffSegment(DiffOp.EQ, fileLine))
            return LineDiffResult(
                segments = segments,
                firstDiffColumn = -1,
                leadingWhitespaceDelta = leadingDelta,
                trailingWhitespaceDiff = trailingDiff,
                internalWhitespaceOnly = internalWsOnly,
                caseOnlyDiff = caseOnly,
                hasGhostChars = hasGhost
            )
        }

        var suffix = 0
        while (suffix < (fileLine.length - prefix) &&
            suffix < (findLine.length - prefix) &&
            fileLine[fileLine.length - 1 - suffix] == findLine[findLine.length - 1 - suffix]
        ) {
            suffix++
        }

        val midA = fileLine.substring(prefix, fileLine.length - suffix)
        val midB = findLine.substring(prefix, findLine.length - suffix)

        val rawSegs = ArrayList<Pair<DiffOp, StringBuilder>>()
        fun appendChar(op: DiffOp, c: Char) {
            if (rawSegs.isNotEmpty() && rawSegs.last().first == op) {
                rawSegs.last().second.append(c)
            } else {
                rawSegs.add(op to StringBuilder().append(c))
            }
        }
        fun appendStr(op: DiffOp, s: String) {
            if (s.isEmpty()) return
            if (rawSegs.isNotEmpty() && rawSegs.last().first == op) {
                rawSegs.last().second.append(s)
            } else {
                rawSegs.add(op to StringBuilder(s))
            }
        }

        if (prefix > 0) appendStr(DiffOp.EQ, fileLine.substring(0, prefix))

        val m = midA.length
        val n = midB.length
        if (m == 0 && n > 0) {
            appendStr(DiffOp.INS, midB)
        } else if (n == 0 && m > 0) {
            appendStr(DiffOp.DEL, midA)
        } else if (m.toLong() * n.toLong() <= 262144L) {
            val stride = n + 1
            val dp = IntArray((m + 1) * stride)
            for (i in m - 1 downTo 0) {
                for (j in n - 1 downTo 0) {
                    dp[i * stride + j] = if (midA[i] == midB[j]) {
                        dp[(i + 1) * stride + (j + 1)] + 1
                    } else {
                        max(dp[(i + 1) * stride + j], dp[i * stride + (j + 1)])
                    }
                }
            }
            var i = 0
            var j = 0
            while (i < m && j < n) {
                if (midA[i] == midB[j]) {
                    appendChar(DiffOp.EQ, midA[i])
                    i++
                    j++
                } else if (dp[(i + 1) * stride + j] >= dp[i * stride + (j + 1)]) {
                    appendChar(DiffOp.DEL, midA[i])
                    i++
                } else {
                    appendChar(DiffOp.INS, midB[j])
                    j++
                }
            }
            while (i < m) appendChar(DiffOp.DEL, midA[i++])
            while (j < n) appendChar(DiffOp.INS, midB[j++])
        } else {
            appendStr(DiffOp.DEL, midA)
            appendStr(DiffOp.INS, midB)
        }

        if (suffix > 0) appendStr(DiffOp.EQ, fileLine.substring(fileLine.length - suffix))

        for ((op, sb) in rawSegs) {
            segments.add(DiffSegment(op, sb.toString()))
        }

        return LineDiffResult(
            segments = segments,
            firstDiffColumn = prefix,
            leadingWhitespaceDelta = leadingDelta,
            trailingWhitespaceDiff = trailingDiff,
            internalWhitespaceOnly = internalWsOnly,
            caseOnlyDiff = caseOnly,
            hasGhostChars = hasGhost
        )
    }

    fun isBracketBalanced(text: String): Boolean {
        var curly = 0
        var paren = 0
        var square = 0
        var inSingle = false
        var inDouble = false
        var inLineComment = false
        var inBlockComment = false
        var escaped = false

        var i = 0
        val n = text.length
        while (i < n) {
            val c = text[i]
            val next = if (i + 1 < n) text[i + 1] else '\u0000'
            when {
                inLineComment -> if (c == '\n') inLineComment = false
                inBlockComment -> if (c == '*' && next == '/') {
                    inBlockComment = false
                    i++
                }
                inSingle -> when {
                    escaped -> escaped = false
                    c == '\\' -> escaped = true
                    c == '\'' || c == '\n' -> inSingle = false
                }
                inDouble -> when {
                    escaped -> escaped = false
                    c == '\\' -> escaped = true
                    c == '"' || c == '\n' -> inDouble = false
                }
                c == '/' && next == '/' -> {
                    inLineComment = true
                    i++
                }
                c == '/' && next == '*' -> {
                    inBlockComment = true
                    i++
                }
                c == '\'' -> inSingle = true
                c == '"' -> inDouble = true
                else -> when (c) {
                    '{' -> curly++
                    '}' -> if (--curly < 0) return false
                    '(' -> paren++
                    ')' -> if (--paren < 0) return false
                    '[' -> square++
                    ']' -> if (--square < 0) return false
                }
            }
            i++
        }
        return curly == 0 && paren == 0 && square == 0
    }

    fun autoFixFindBlock(
        content: String,
        startLine1Based: Int,
        endLine1Based: Int
    ): AutoFixResult {
        val fileLines = splitLines(content)
        if (fileLines.isEmpty()) {
            return AutoFixResult("", 1, 1, false, 0, 0)
        }
        val total = fileLines.size
        var sIdx = (startLine1Based - 1).coerceIn(0, total - 1)
        var eIdx = (endLine1Based - 1).coerceIn(sIdx, total - 1)

        fun sliceRange(a: Int, b: Int): String =
            content.substring(fileLines[a].start, fileLines[b].end)

        var bracketHealed = false
        var candidate = sliceRange(sIdx, eIdx)
        if (!isBracketBalanced(candidate)) {
            var foundBalanced = false
            for (radius in 1..3) {
                if (foundBalanced) break
                for (dDown in 0..radius) {
                    if (foundBalanced) break
                    for (dUp in 0..radius) {
                        if (dDown == 0 && dUp == 0) continue
                        val ns = max(0, sIdx - dUp)
                        val ne = min(total - 1, eIdx + dDown)
                        val testSlice = sliceRange(ns, ne)
                        if (isBracketBalanced(testSlice)) {
                            sIdx = ns
                            eIdx = ne
                            candidate = testSlice
                            bracketHealed = true
                            foundBalanced = true
                            break
                        }
                    }
                }
            }
        }

        val origSpan = eIdx - sIdx + 1
        val maxAdditionalLines = max(4, (origSpan * 0.25).roundToInt())
        var expanded = 0
        var exactOccs = findOccurrences(content, candidate, flexibleIndent = false)
        var flexOccs = findOccurrences(content, candidate, flexibleIndent = true)
        while ((exactOccs.size > 1 || flexOccs.size > 1) && expanded < 4) {
            val ns = max(0, sIdx - 1)
            val ne = min(total - 1, eIdx + 1)
            if (ns == sIdx && ne == eIdx) break
            val nextSpan = ne - ns + 1
            if (nextSpan - origSpan > maxAdditionalLines) break
            sIdx = ns
            eIdx = ne
            expanded++
            candidate = sliceRange(sIdx, eIdx)
            exactOccs = findOccurrences(content, candidate, flexibleIndent = false)
            flexOccs = findOccurrences(content, candidate, flexibleIndent = true)
        }

        return AutoFixResult(
            fixedFindBlock = candidate,
            healedStartLine = sIdx + 1,
            healedEndLine = eIdx + 1,
            wasBracketHealed = bracketHealed,
            contextLinesExpanded = expanded,
            resultingMatchCount = exactOccs.size
        )
    }

    fun applyProportionalIndent(
        matchedFileBlock: String,
        originalFindBlock: String,
        replaceBlock: String
    ): String {
        if (replaceBlock.isEmpty()) return replaceBlock
        val fileLines = splitLines(matchedFileBlock)
        val findLines = splitLines(originalFindBlock)
        val replLines = splitLines(replaceBlock)

        val delta = firstNonEmptyIndentCols(fileLines) - firstNonEmptyIndentCols(findLines)
        if (delta == 0) return replaceBlock

        val preferTabs = usesTabsForIndent(matchedFileBlock)
        val out = StringBuilder(replaceBlock.length + replLines.size * 4)
        for (i in replLines.indices) {
            if (i > 0) out.append('\n')
            val l = replLines[i]
            if (l.trimmed.isEmpty()) {
                out.append(l.text)
            } else {
                val shiftedCols = max(0, measureIndentColumns(l.text) + delta)
                var contentStart = 0
                while (contentStart < l.text.length && isHorizWs(l.text[contentStart])) contentStart++
                out.append(makeIndent(shiftedCols, preferTabs))
                out.append(l.text.substring(contentStart))
            }
        }
        return out.toString()
    }
}
