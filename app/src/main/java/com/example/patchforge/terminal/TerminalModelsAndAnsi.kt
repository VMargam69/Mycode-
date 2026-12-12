package com.example.patchforge.terminal

import androidx.compose.runtime.Immutable
import com.example.patchforge.extplugins.ExternalPluginJsonHelpers
import com.example.patchforge.extplugins.SimpleJsonValue
import java.text.Normalizer

@Immutable
data class AnsiSpan(
    val text: String,
    val fgArgb: Int? = null,
    val bold: Boolean = false
)

@Immutable
data class TerminalOutputLine(
    val id: Long,
    val rawText: String,
    val spans: List<AnsiSpan>,
    val isStderr: Boolean = false
)

/**
 * Pure-JVM ANSI SGR 16-color parser & sanitizer for PatchForge's Interactive Terminal.
 * Supports standard foreground (`30..37`), bright foreground (`90..97`), bold (`1`), reset (`0`/`39`),
 * and cleanly strips unsupported CSI/OSC sequences while preserving Odia/Indic UTF-8 NFC + ZWJ/ZWNJ.
 */
object TerminalAnsiParser {

    // Deep Obsidian-tuned 16-color ANSI palette (readable on #0B0F17)
    private val STANDARD_FG = intArrayOf(
        0xFF475569.toInt(), // 30 Black (Slate)
        0xFFF87171.toInt(), // 31 Red
        0xFF34D399.toInt(), // 32 Green
        0xFFFBBF24.toInt(), // 33 Yellow
        0xFF60A5FA.toInt(), // 34 Blue
        0xFFC084FC.toInt(), // 35 Magenta
        0xFF22D3EE.toInt(), // 36 Cyan
        0xFFE2E8F0.toInt()  // 37 White
    )

    private val BRIGHT_FG = intArrayOf(
        0xFF94A3B8.toInt(), // 90 Bright Black (Gray)
        0xFFFCA5A5.toInt(), // 91 Bright Red
        0xFF6EE7B7.toInt(), // 92 Bright Green
        0xFFFDE68A.toInt(), // 93 Bright Yellow
        0xFF93C5FD.toInt(), // 94 Bright Blue
        0xFFD8B4FE.toInt(), // 95 Bright Magenta
        0xFF67E8F9.toInt(), // 96 Bright Cyan
        0xFFF8FAFC.toInt()  // 97 Bright White
    )

    // Matches CSI sequences (`ESC [ ... <final>`) and OSC sequences (`ESC ] ... BEL/ST`)
    private val ANSI_SEQ_REGEX = Regex("""\u001B(?:\[([0-9;?]*)([A-Za-z])|\][^\u0007\u001B]*(?:\u0007|\u001B\\))""")

    fun parseLine(raw: String, isStderr: Boolean = false): List<AnsiSpan> {
        val cleaned = normalizePreservingIndic(raw).replace("\r", "")
        if (cleaned.isEmpty()) return listOf(AnsiSpan(""))

        val spans = mutableListOf<AnsiSpan>()
        var currentFg: Int? = if (isStderr) 0xFFF87171.toInt() else null
        var currentBold = false
        var lastIdx = 0

        for (match in ANSI_SEQ_REGEX.findAll(cleaned)) {
            val start = match.range.first
            if (start > lastIdx) {
                spans.add(AnsiSpan(cleaned.substring(lastIdx, start), currentFg, currentBold))
            }
            val finalChar = match.groupValues.getOrElse(2) { "" }
            if (finalChar == "m") {
                val paramsStr = match.groupValues.getOrElse(1) { "" }
                val codes = if (paramsStr.isEmpty()) {
                    listOf(0)
                } else {
                    paramsStr.split(';').mapNotNull { it.toIntOrNull() }.ifEmpty { listOf(0) }
                }
                for (code in codes) {
                    when (code) {
                        0 -> {
                            currentFg = if (isStderr) 0xFFF87171.toInt() else null
                            currentBold = false
                        }
                        1 -> currentBold = true
                        22 -> currentBold = false
                        39 -> currentFg = if (isStderr) 0xFFF87171.toInt() else null
                        in 30..37 -> currentFg = STANDARD_FG[code - 30]
                        in 90..97 -> currentFg = BRIGHT_FG[code - 90]
                    }
                }
            }
            lastIdx = match.range.last + 1
        }

        if (lastIdx < cleaned.length) {
            spans.add(AnsiSpan(cleaned.substring(lastIdx), currentFg, currentBold))
        }
        return if (spans.isEmpty()) listOf(AnsiSpan("")) else spans
    }

    fun stripAnsi(raw: String): String =
        normalizePreservingIndic(ANSI_SEQ_REGEX.replace(raw, "").replace("\r", ""))

    private fun normalizePreservingIndic(text: String): String {
        return if (Normalizer.isNormalized(text, Normalizer.Form.NFC)) {
            text
        } else {
            Normalizer.normalize(text, Normalizer.Form.NFC)
        }
    }
}

/**
 * Bounded thread-safe ring buffer for terminal output lines (default cap: 3,000 lines, zero OOM).
 */
class TerminalLineRingBuffer(
    val maxLines: Int = DEFAULT_MAX_LINES
) {
    companion object {
        const val DEFAULT_MAX_LINES = 3_000
    }

    private val lock = Any()
    private val deque = ArrayDeque<TerminalOutputLine>(minOf(maxLines, 256))
    private var nextId = 1L

    val size: Int
        get() = synchronized(lock) { deque.size }

    fun append(rawLine: String, isStderr: Boolean = false): TerminalOutputLine {
        val spans = TerminalAnsiParser.parseLine(rawLine, isStderr = isStderr)
        val line = TerminalOutputLine(
            id = synchronized(lock) { nextId++ },
            rawText = TerminalAnsiParser.stripAnsi(rawLine),
            spans = spans,
            isStderr = isStderr
        )
        synchronized(lock) {
            if (deque.size >= maxLines) {
                deque.removeFirst()
            }
            deque.addLast(line)
        }
        return line
    }

    fun clear() {
        synchronized(lock) { deque.clear() }
    }

    fun snapshot(): List<TerminalOutputLine> =
        synchronized(lock) { deque.toList() }

    fun tailPlainText(maxCount: Int = 120): List<String> =
        synchronized(lock) {
            val from = (deque.size - maxCount).coerceAtLeast(0)
            deque.drop(from).map { it.rawText }
        }
}

/**
 * Pure-JVM persisted command history (capped at 50 commands) with `↑` / `↓` cursor navigation
 * and zero-dependency JSON serialization.
 */
class TerminalCommandHistory(
    val maxEntries: Int = DEFAULT_MAX_HISTORY
) {
    companion object {
        const val DEFAULT_MAX_HISTORY = 50

        private fun escapeJson(s: String): String = buildString(s.length + 8) {
            for (c in s) {
                when (c) {
                    '\\' -> append("\\\\")
                    '"' -> append("\\\"")
                    '\n' -> append("\\n")
                    '\r' -> append("\\r")
                    '\t' -> append("\\t")
                    else -> append(c)
                }
            }
        }
    }

    private val items = ArrayList<String>()
    private var cursor: Int = -1
    private var savedDraft: String = ""

    fun loadEntries(loaded: List<String>) {
        items.clear()
        loaded.map { it.trim() }
            .filter { it.isNotEmpty() }
            .takeLast(maxEntries)
            .forEach { items.add(it) }
        resetCursor()
    }

    fun entries(): List<String> = items.toList()

    fun record(command: String): List<String> {
        val trimmed = command.trim()
        if (trimmed.isEmpty()) return items.toList()
        if (items.lastOrNull() != trimmed) {
            items.add(trimmed)
            while (items.size > maxEntries) {
                items.removeAt(0)
            }
        }
        resetCursor()
        return items.toList()
    }

    fun previous(currentDraft: String): String? {
        if (items.isEmpty()) return null
        if (cursor == -1) {
            savedDraft = currentDraft
            cursor = items.lastIndex
        } else if (cursor > 0) {
            cursor--
        }
        return items[cursor]
    }

    fun next(): String? {
        if (cursor == -1) return null
        return if (cursor < items.lastIndex) {
            cursor++
            items[cursor]
        } else {
            cursor = -1
            savedDraft
        }
    }

    fun resetCursor() {
        cursor = -1
        savedDraft = ""
    }

    fun serializeToJson(): String = buildString {
        append('[')
        items.forEachIndexed { idx, cmd ->
            if (idx > 0) append(',')
            append('"').append(escapeJson(cmd)).append('"')
        }
        append(']')
    }

    fun loadFromJson(rawJson: String) {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) {
            loadEntries(emptyList())
            return
        }
        val parsed = ExternalPluginJsonHelpers.parseValueOrNull(trimmed) as? SimpleJsonValue.Arr ?: return
        val list = parsed.items.mapNotNull { (it as? SimpleJsonValue.Str)?.value }
        loadEntries(list)
    }
}
