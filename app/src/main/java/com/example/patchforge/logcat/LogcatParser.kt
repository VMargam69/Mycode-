package com.example.patchforge.logcat

import androidx.compose.runtime.Immutable

enum class LogcatLevel(val code: Char, val label: String, val priority: Int) {
    VERBOSE('V', "V", 0),
    DEBUG('D', "D", 1),
    INFO('I', "I", 2),
    WARN('W', "W", 3),
    ERROR('E', "E", 4),
    ASSERT('A', "E", 5);

    companion object {
        fun fromChar(ch: Char): LogcatLevel = when (ch.uppercaseChar()) {
            'V' -> VERBOSE
            'D' -> DEBUG
            'I' -> INFO
            'W' -> WARN
            'E', 'F' -> ERROR
            'A' -> ASSERT
            else -> INFO
        }
    }
}

@Immutable
data class LogcatEntry(
    val id: Long,
    val timestamp: String,
    val pid: String,
    val tid: String,
    val level: LogcatLevel,
    val tag: String,
    val message: String,
    val rawLine: String,
    val sourceFile: String? = null,
    val sourceLine: Int? = null
)

/**
 * Parses `logcat -v threadtime` lines and extracts Kotlin/Java stacktrace locations
 * (e.g. `at com.example.MainActivity.onCreate(MainActivity.kt:42)`) for Tap-to-Jump in Sora Editor.
 */
object LogcatParser {

    // Example: 12-11 10:15:23.456 12345 12367 E AndroidRuntime: FATAL EXCEPTION: main
    private val THREADTIME_REGEX = Regex(
        """^(\d{2}-\d{2}\s+\d{2}:\d{2}:\d{2}\.\d{3})\s+(\d+)\s+(\d+)\s+([VDIWEFA])\s+([^:]+?)\s*:\s?(.*)$"""
    )

    // Matches (MainActivity.kt:42) or (NativeBridge.java:108) or MainActivity.kt:42
    private val STACKTRACE_REF_REGEX = Regex(
        """\b([A-Za-z0-9_$-]+\.(?:kt|kts|java|cpp|cc|c|h|hpp|xml)):(\d+)\b"""
    )

    fun parseLine(id: Long, rawLine: String): LogcatEntry {
        val trimmed = rawLine.trimEnd('\r', '\n')
        val match = THREADTIME_REGEX.matchEntire(trimmed)
        val stackRef = extractStacktraceLocation(trimmed)

        if (match != null) {
            val timestamp = match.groupValues[1]
            val pid = match.groupValues[2]
            val tid = match.groupValues[3]
            val level = LogcatLevel.fromChar(match.groupValues[4].first())
            val tag = match.groupValues[5].trim()
            val message = match.groupValues[6]
            return LogcatEntry(
                id = id,
                timestamp = timestamp,
                pid = pid,
                tid = tid,
                level = level,
                tag = tag,
                message = message,
                rawLine = trimmed,
                sourceFile = stackRef?.first,
                sourceLine = stackRef?.second
            )
        }

        val inferredLevel = when {
            trimmed.contains("FATAL", ignoreCase = true) ||
                trimmed.contains("Exception", ignoreCase = true) ||
                trimmed.contains("Error", ignoreCase = true) -> LogcatLevel.ERROR
            trimmed.contains("WARN", ignoreCase = true) -> LogcatLevel.WARN
            else -> LogcatLevel.INFO
        }
        return LogcatEntry(
            id = id,
            timestamp = "",
            pid = "",
            tid = "",
            level = inferredLevel,
            tag = "System",
            message = trimmed,
            rawLine = trimmed,
            sourceFile = stackRef?.first,
            sourceLine = stackRef?.second
        )
    }

    fun extractStacktraceLocation(line: String): Pair<String, Int>? {
        val m = STACKTRACE_REF_REGEX.find(line) ?: return null
        val fileName = m.groupValues[1]
        val lineNum = m.groupValues[2].toIntOrNull() ?: return null
        return if (lineNum > 0) fileName to lineNum else null
    }
}
