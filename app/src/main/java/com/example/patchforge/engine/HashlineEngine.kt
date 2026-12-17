package com.example.patchforge.engine

/**
 * Stage 20C: 2026 Hashline Engine.
 *
 * - Encodes source lines as `<lineNum>:<2-char-hex>| <code>` using a whitespace/tab-insensitive
 *   FNV-1a 8-bit folded checksum (`00..ff`).
 * - Parses Hashline edit operations (`@@ L:H..L:H`, `SWAP L:H..L:H`, `DEL L:H[..L:H]`, `INS_AFTER L:H`).
 * - Validates every referenced line hash fail-closed before applying edits bottom-to-top so line
 *   numbers never drift across multiple ops in a single file.
 */
object HashlineEngine {

    private val WHITESPACE_RUN_REGEX = Regex("""\s+""")

    private val SWAP_OR_AT_HEADER_REGEX = Regex(
        """^\s*(?:SWAP|@@)\s+(\d+):([0-9a-fA-F]{2})(?:\.\.(\d+):([0-9a-fA-F]{2}))?\s*(?:@@)?\s*$""",
        RegexOption.IGNORE_CASE
    )
    private val DEL_HEADER_REGEX = Regex(
        """^\s*DEL\s+(\d+):([0-9a-fA-F]{2})(?:\.\.(\d+):([0-9a-fA-F]{2}))?\s*$""",
        RegexOption.IGNORE_CASE
    )
    private val INS_AFTER_HEADER_REGEX = Regex(
        """^\s*INS_AFTER\s+(\d+):([0-9a-fA-F]{2})\s*$""",
        RegexOption.IGNORE_CASE
    )

    data class ValidationResult(
        val isValid: Boolean,
        val errorMessage: String? = null
    )

    data class ApplyResult(
        val success: Boolean,
        val updatedContent: String? = null,
        val errorMessage: String? = null,
        val occurrences: List<MatchOccurrence> = emptyList()
    )

    /**
     * Computes a deterministic 2-char lowercase hex hash (`00..ff`) for [line],
     * ignoring leading/trailing whitespace and collapsing internal whitespace runs.
     */
    fun computeLineHash(line: String): String {
        val canonical = line.trim().replace(WHITESPACE_RUN_REGEX, " ")
        var hash = 0x811c9dc5.toInt()
        for (i in canonical.indices) {
            hash = hash xor canonical[i].code
            hash *= 0x01000193
        }
        val folded = ((hash ushr 24) xor (hash ushr 16) xor (hash ushr 8) xor hash) and 0xFF
        return folded.toString(16).padStart(2, '0')
    }

    /**
     * Formats [content] with `<lineNum>:<2-char-hex>| <line>` prefixes starting at [startLine1Based].
     */
    fun formatWithHashlines(content: String, startLine1Based: Int = 1): String {
        val norm = PatchEngine.normalize(content)
        val lines = norm.split('\n')
        val start = startLine1Based.coerceAtLeast(1)
        return buildString(norm.length + lines.size * 10) {
            for (i in lines.indices) {
                if (i > 0) append('\n')
                val lineText = lines[i]
                val lineNum = start + i
                append(lineNum)
                append(':')
                append(computeLineHash(lineText))
                append("| ")
                append(lineText)
            }
        }
    }

    /**
     * Parses Hashline directives (`SWAP`, `@@`, `DEL`, `INS_AFTER`) from [blockText].
     * Returns `null` if no Hashline directive headers exist in [blockText].
     */
    fun parseHashlineOps(blockText: String): List<HashlineOp>? {
        val norm = PatchEngine.normalize(blockText)
        val lines = norm.split('\n')
        if (lines.none { isDirectiveHeader(it) }) return null

        val ops = ArrayList<HashlineOp>()
        var currentKind: HashlineOpKind? = null
        var curStartLine = 0
        var curStartHash = ""
        var curEndLine = 0
        var curEndHash = ""
        val bodyLines = ArrayList<String>()

        fun flushCurrent() {
            val kind = currentKind ?: return
            ops.add(
                HashlineOp(
                    kind = kind,
                    startLine = curStartLine,
                    startHash = curStartHash.lowercase(),
                    endLine = curEndLine,
                    endHash = curEndHash.lowercase(),
                    replacementLines = if (kind == HashlineOpKind.DEL) emptyList() else bodyLines.toList()
                )
            )
            currentKind = null
            bodyLines.clear()
        }

        for (line in lines) {
            val swapMatch = SWAP_OR_AT_HEADER_REGEX.matchEntire(line)
            if (swapMatch != null) {
                flushCurrent()
                currentKind = HashlineOpKind.SWAP
                curStartLine = swapMatch.groupValues[1].toInt()
                curStartHash = swapMatch.groupValues[2]
                curEndLine = swapMatch.groupValues[3].toIntOrNull() ?: curStartLine
                curEndHash = swapMatch.groupValues[4].ifEmpty { curStartHash }
                continue
            }

            val delMatch = DEL_HEADER_REGEX.matchEntire(line)
            if (delMatch != null) {
                flushCurrent()
                currentKind = HashlineOpKind.DEL
                curStartLine = delMatch.groupValues[1].toInt()
                curStartHash = delMatch.groupValues[2]
                curEndLine = delMatch.groupValues[3].toIntOrNull() ?: curStartLine
                curEndHash = delMatch.groupValues[4].ifEmpty { curStartHash }
                flushCurrent()
                continue
            }

            val insMatch = INS_AFTER_HEADER_REGEX.matchEntire(line)
            if (insMatch != null) {
                flushCurrent()
                currentKind = HashlineOpKind.INS_AFTER
                curStartLine = insMatch.groupValues[1].toInt()
                curStartHash = insMatch.groupValues[2]
                curEndLine = curStartLine
                curEndHash = curStartHash
                continue
            }

            if (currentKind != null) {
                bodyLines.add(line)
            }
        }
        flushCurrent()
        return ops.takeIf { it.isNotEmpty() }
    }

    fun isDirectiveHeader(line: String): Boolean {
        return SWAP_OR_AT_HEADER_REGEX.matches(line) ||
            DEL_HEADER_REGEX.matches(line) ||
            INS_AFTER_HEADER_REGEX.matches(line)
    }

    /**
     * Fail-closed verification: checks every referenced line number and 2-char hash against [fileContent].
     */
    fun validateOps(fileContent: String, ops: List<HashlineOp>): ValidationResult {
        if (ops.isEmpty()) return ValidationResult(false, "No Hashline operations present")
        val norm = PatchEngine.normalize(fileContent)
        val fileLines = norm.split('\n')
        val lineCount = fileLines.size

        for (op in ops) {
            if (op.startLine < 1 || op.startLine > lineCount) {
                return ValidationResult(
                    false,
                    "Stale line hash at line ${op.startLine} (file has $lineCount lines) — re-copy file"
                )
            }
            if (op.endLine < op.startLine || op.endLine > lineCount) {
                return ValidationResult(
                    false,
                    "Stale line hash at line ${op.endLine} (invalid range ${op.startLine}..${op.endLine}) — re-copy file"
                )
            }
            val actualStartHash = computeLineHash(fileLines[op.startLine - 1])
            if (actualStartHash != op.startHash.lowercase()) {
                return ValidationResult(
                    false,
                    "Stale line hash at line ${op.startLine} (expected ${op.startHash.lowercase()}, found $actualStartHash) — re-copy file"
                )
            }
            if (op.endLine != op.startLine || op.endHash.isNotBlank()) {
                val actualEndHash = computeLineHash(fileLines[op.endLine - 1])
                if (actualEndHash != op.endHash.lowercase()) {
                    return ValidationResult(
                        false,
                        "Stale line hash at line ${op.endLine} (expected ${op.endHash.lowercase()}, found $actualEndHash) — re-copy file"
                    )
                }
            }
        }

        // Check for overlapping edit spans among ops
        val sortedByStart = ops.sortedWith(compareBy<HashlineOp> { it.startLine }.thenBy { it.kind.ordinal })
        for (i in 0 until sortedByStart.size - 1) {
            val a = sortedByStart[i]
            val b = sortedByStart[i + 1]
            if (a.kind != HashlineOpKind.INS_AFTER && b.startLine <= a.endLine) {
                return ValidationResult(
                    false,
                    "Overlapping Hashline operations at lines ${a.startLine}..${a.endLine} and ${b.startLine}..${b.endLine}"
                )
            }
        }
        return ValidationResult(true)
    }

    /**
     * Validates all [ops] fail-closed and applies them bottom-to-top so line numbers never drift.
     */
    fun applyOps(fileContent: String, ops: List<HashlineOp>): ApplyResult {
        val validation = validateOps(fileContent, ops)
        if (!validation.isValid) {
            return ApplyResult(success = false, errorMessage = validation.errorMessage)
        }

        val norm = PatchEngine.normalize(fileContent)
        val fileLines = norm.split('\n')
        val lineStarts = computeLineStartOffsets(norm)
        val occurrences = ops.map { op ->
            val startOff = lineStarts.getOrElse(op.startLine - 1) { 0 }
            val endLineStart = lineStarts.getOrElse(op.endLine - 1) { norm.length }
            val endLineLen = fileLines[op.endLine - 1].length
            MatchOccurrence(
                startOffset = startOff,
                length = (endLineStart + endLineLen) - startOff,
                startLine = op.startLine,
                endLine = op.endLine,
                isFlexible = false
            )
        }

        val mutableLines = fileLines.toMutableList()
        // Sort bottom-to-top; if INS_AFTER targets the same line as SWAP/DEL, INS_AFTER runs after SWAP/DEL at lower index
        val bottomUp = ops.sortedWith(
            compareByDescending<HashlineOp> { it.startLine }
                .thenByDescending { it.kind == HashlineOpKind.INS_AFTER }
        )
        for (op in bottomUp) {
            when (op.kind) {
                HashlineOpKind.SWAP -> {
                    val removeCount = (op.endLine - op.startLine + 1).coerceAtLeast(0)
                    val idx = op.startLine - 1
                    repeat(removeCount) {
                        if (idx < mutableLines.size) mutableLines.removeAt(idx)
                    }
                    mutableLines.addAll(idx, op.replacementLines)
                }
                HashlineOpKind.DEL -> {
                    val removeCount = (op.endLine - op.startLine + 1).coerceAtLeast(0)
                    val idx = op.startLine - 1
                    repeat(removeCount) {
                        if (idx < mutableLines.size) mutableLines.removeAt(idx)
                    }
                }
                HashlineOpKind.INS_AFTER -> {
                    val insertIdx = op.startLine.coerceIn(0, mutableLines.size)
                    mutableLines.addAll(insertIdx, op.replacementLines)
                }
            }
        }

        return ApplyResult(
            success = true,
            updatedContent = mutableLines.joinToString("\n"),
            occurrences = occurrences
        )
    }

    private fun computeLineStartOffsets(norm: String): IntArray {
        val starts = ArrayList<Int>()
        starts.add(0)
        for (i in norm.indices) {
            if (norm[i] == '\n') {
                starts.add(i + 1)
            }
        }
        return starts.toIntArray()
    }
}
