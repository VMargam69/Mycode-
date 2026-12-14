package com.example.patchforge.github.sync

import androidx.compose.runtime.Immutable

enum class DiffLineKind {
    UNCHANGED,
    ADDED,
    REMOVED
}

@Immutable
data class DiffLine(
    val kind: DiffLineKind,
    val oldLineNum: Int?,
    val newLineNum: Int?,
    val text: String
)

@Immutable
data class DiffHunk(
    val header: String,
    val oldStart: Int,
    val newStart: Int,
    val lines: List<DiffLine>
)

@Immutable
data class GitHubDiffResult(
    val hunks: List<DiffHunk>,
    val allLines: List<DiffLine>,
    val addedCount: Int,
    val removedCount: Int,
    val isBinary: Boolean = false,
    val isTruncated: Boolean = false
)

/**
 * Pure-Kotlin line-by-line diff engine comparing remote GitHub content ("Last synced with GitHub")
 * against local workspace content ("Current changes") for Visual Red/Green Diff rendering.
 */
object GitHubSyncDiffEngine {

    private const val MAX_LCS_MATRIX_LINES = 1400
    private const val MAX_DISPLAY_LINES = 4000
    private const val CONTEXT_LINES = 3

    fun computeDiff(
        remoteContent: String?,
        localContent: String?,
        isBinary: Boolean = false
    ): GitHubDiffResult {
        if (isBinary) {
            return GitHubDiffResult(
                hunks = emptyList(),
                allLines = emptyList(),
                addedCount = 0,
                removedCount = 0,
                isBinary = true,
                isTruncated = false
            )
        }

        val oldLines = splitLines(remoteContent)
        val newLines = splitLines(localContent)

        if (oldLines.isEmpty() && newLines.isEmpty()) {
            return GitHubDiffResult(emptyList(), emptyList(), 0, 0)
        }

        if (oldLines.isEmpty()) {
            val capped = newLines.take(MAX_DISPLAY_LINES)
            val lines = capped.mapIndexed { idx, txt ->
                DiffLine(DiffLineKind.ADDED, null, idx + 1, txt)
            }
            val hunk = DiffHunk("@@ -0,0 +1,${capped.size} @@", 0, 1, lines)
            return GitHubDiffResult(
                hunks = listOf(hunk),
                allLines = lines,
                addedCount = newLines.size,
                removedCount = 0,
                isTruncated = newLines.size > MAX_DISPLAY_LINES
            )
        }

        if (newLines.isEmpty()) {
            val capped = oldLines.take(MAX_DISPLAY_LINES)
            val lines = capped.mapIndexed { idx, txt ->
                DiffLine(DiffLineKind.REMOVED, idx + 1, null, txt)
            }
            val hunk = DiffHunk("@@ -1,${capped.size} +0,0 @@", 1, 0, lines)
            return GitHubDiffResult(
                hunks = listOf(hunk),
                allLines = lines,
                addedCount = 0,
                removedCount = oldLines.size,
                isTruncated = oldLines.size > MAX_DISPLAY_LINES
            )
        }

        // Trim common prefix and suffix first for fast O(N) performance on real edits
        var prefix = 0
        val minLen = minOf(oldLines.size, newLines.size)
        while (prefix < minLen && oldLines[prefix] == newLines[prefix]) {
            prefix++
        }
        var oldEnd = oldLines.size
        var newEnd = newLines.size
        while (oldEnd > prefix && newEnd > prefix && oldLines[oldEnd - 1] == newLines[newEnd - 1]) {
            oldEnd--
            newEnd--
        }

        val diffLines = ArrayList<DiffLine>(maxOf(oldLines.size, newLines.size) + 16)
        for (i in 0 until prefix) {
            diffLines.add(DiffLine(DiffLineKind.UNCHANGED, i + 1, i + 1, oldLines[i]))
        }

        val midOld = oldLines.subList(prefix, oldEnd)
        val midNew = newLines.subList(prefix, newEnd)
        var truncated = false

        if (midOld.isNotEmpty() || midNew.isNotEmpty()) {
            if (midOld.size <= MAX_LCS_MATRIX_LINES && midNew.size <= MAX_LCS_MATRIX_LINES) {
                diffLines.addAll(computeLcsMiddle(midOld, midNew, prefix + 1, prefix + 1))
            } else {
                // Safe linear fallback for huge files so UI never OOMs
                truncated = (midOld.size + midNew.size) > MAX_DISPLAY_LINES
                var oldNo = prefix + 1
                var newNo = prefix + 1
                val limitOld = minOf(midOld.size, MAX_DISPLAY_LINES / 2)
                val limitNew = minOf(midNew.size, MAX_DISPLAY_LINES / 2)
                for (i in 0 until limitOld) {
                    diffLines.add(DiffLine(DiffLineKind.REMOVED, oldNo++, null, midOld[i]))
                }
                for (i in 0 until limitNew) {
                    diffLines.add(DiffLine(DiffLineKind.ADDED, null, newNo++, midNew[i]))
                }
            }
        }

        var tailOld = oldEnd + 1
        var tailNew = newEnd + 1
        for (i in oldEnd until oldLines.size) {
            diffLines.add(DiffLine(DiffLineKind.UNCHANGED, tailOld++, tailNew++, oldLines[i]))
        }

        val addedCount = diffLines.count { it.kind == DiffLineKind.ADDED }
        val removedCount = diffLines.count { it.kind == DiffLineKind.REMOVED }
        val finalLines = if (diffLines.size > MAX_DISPLAY_LINES) {
            truncated = true
            diffLines.take(MAX_DISPLAY_LINES)
        } else {
            diffLines
        }
        val hunks = buildHunks(finalLines)

        return GitHubDiffResult(
            hunks = hunks,
            allLines = finalLines,
            addedCount = addedCount,
            removedCount = removedCount,
            isBinary = false,
            isTruncated = truncated
        )
    }

    private fun computeLcsMiddle(
        oldMid: List<String>,
        newMid: List<String>,
        oldStartNum: Int,
        newStartNum: Int
    ): List<DiffLine> {
        val m = oldMid.size
        val n = newMid.size
        val dp = Array(m + 1) { IntArray(n + 1) }

        for (i in m - 1 downTo 0) {
            val oi = oldMid[i]
            val row = dp[i]
            val nextRow = dp[i + 1]
            for (j in n - 1 downTo 0) {
                row[j] = if (oi == newMid[j]) {
                    nextRow[j + 1] + 1
                } else {
                    maxOf(nextRow[j], row[j + 1])
                }
            }
        }

        val out = ArrayList<DiffLine>(m + n)
        var i = 0
        var j = 0
        while (i < m && j < n) {
            if (oldMid[i] == newMid[j]) {
                out.add(DiffLine(DiffLineKind.UNCHANGED, oldStartNum + i, newStartNum + j, oldMid[i]))
                i++
                j++
            } else if (dp[i + 1][j] >= dp[i][j + 1]) {
                out.add(DiffLine(DiffLineKind.REMOVED, oldStartNum + i, null, oldMid[i]))
                i++
            } else {
                out.add(DiffLine(DiffLineKind.ADDED, null, newStartNum + j, newMid[j]))
                j++
            }
        }
        while (i < m) {
            out.add(DiffLine(DiffLineKind.REMOVED, oldStartNum + i, null, oldMid[i]))
            i++
        }
        while (j < n) {
            out.add(DiffLine(DiffLineKind.ADDED, null, newStartNum + j, newMid[j]))
            j++
        }
        return out
    }

    private fun buildHunks(allLines: List<DiffLine>): List<DiffHunk> {
        val changeIndices = allLines.indices.filter { allLines[it].kind != DiffLineKind.UNCHANGED }
        if (changeIndices.isEmpty()) return emptyList()

        val ranges = ArrayList<IntRange>()
        var rangeStart = (changeIndices.first() - CONTEXT_LINES).coerceAtLeast(0)
        var rangeEnd = (changeIndices.first() + CONTEXT_LINES).coerceAtMost(allLines.lastIndex)

        for (idx in changeIndices.drop(1)) {
            val s = (idx - CONTEXT_LINES).coerceAtLeast(0)
            val e = (idx + CONTEXT_LINES).coerceAtMost(allLines.lastIndex)
            if (s <= rangeEnd + 1) {
                rangeEnd = maxOf(rangeEnd, e)
            } else {
                ranges.add(rangeStart..rangeEnd)
                rangeStart = s
                rangeEnd = e
            }
        }
        ranges.add(rangeStart..rangeEnd)

        return ranges.map { r ->
            val slice = allLines.subList(r.first, r.last + 1)
            val oldStart = slice.firstNotNullOfOrNull { it.oldLineNum } ?: 0
            val newStart = slice.firstNotNullOfOrNull { it.newLineNum } ?: 0
            val oldCount = slice.count { it.kind != DiffLineKind.ADDED }
            val newCount = slice.count { it.kind != DiffLineKind.REMOVED }
            DiffHunk(
                header = "@@ -$oldStart,$oldCount +$newStart,$newCount @@",
                oldStart = oldStart,
                newStart = newStart,
                lines = slice
            )
        }
    }

    private fun splitLines(content: String?): List<String> {
        if (content.isNullOrEmpty()) return emptyList()
        val normalized = content.replace("\r\n", "\n").replace("\r", "\n")
        val lines = normalized.split('\n')
        return if (lines.size > 1 && lines.last().isEmpty()) lines.dropLast(1) else lines
    }
}
