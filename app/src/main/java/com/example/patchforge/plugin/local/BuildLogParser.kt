package com.example.patchforge.plugin.local

import androidx.compose.runtime.Immutable

enum class LogSeverity {
    ERROR,
    WARN,
    TASK,
    SUCCESS,
    INFO
}

@Immutable
data class ParsedBuildError(
    val filePath: String,
    val line: Int,
    val column: Int?,
    val severity: LogSeverity,
    val message: String
)

@Immutable
data class BuildLogLine(
    val id: Long,
    val text: String,
    val severity: LogSeverity,
    val parsedError: ParsedBuildError? = null
)

/**
 * Parses Kotlin, Java, C/C++ Clang, and Gradle build error lines into exact
 * `(filePath, line, column, message)` tuples for one-tap jump-to-line in Sora Editor.
 */
object BuildLogParser {

    // Kotlin 2.x: "e: file:///path/MainActivity.kt:42:15 Unresolved reference"
    private val KOTLIN_URI_REGEX = Regex(
        """^\s*([ew]):\s*file://([^\s:]+):(\d+):(\d+)\s+(.+)$"""
    )

    // Kotlin legacy: "e: /path/MainActivity.kt: (42, 15): Unresolved reference"
    private val KOTLIN_PAREN_REGEX = Regex(
        """^\s*([ew]):\s*([^:\n]+):\s*\((\d+),\s*(\d+)\):\s*(.+)$"""
    )

    // C/C++ Clang / GCC: "/path/engine.cpp:120:5: error: expected ';'"
    private val CLANG_REGEX = Regex(
        """^\s*([^:\n]+\.(?:cpp|cc|cxx|c|hpp|h|hh)):(\d+):(\d+):\s*(fatal error|error|warning):\s*(.+)$""",
        RegexOption.IGNORE_CASE
    )

    // Java javac: "/path/Main.java:42: error: cannot find symbol"
    private val JAVA_REGEX = Regex(
        """^\s*([^:\n]+\.java):(\d+):\s*(error|warning):\s*(.+)$""",
        RegexOption.IGNORE_CASE
    )

    // Gradle script: "Build file '/path/app/build.gradle.kts' line: 42"
    private val GRADLE_FILE_REGEX = Regex(
        """(?i)(?:Build|Script)\s+file\s+'([^']+)'\s+line:\s*(\d+)"""
    )

    fun parseError(line: String, projectRootPath: String? = null): ParsedBuildError? {
        KOTLIN_URI_REGEX.find(line)?.let { m ->
            val sev = if (m.groupValues[1].equals("e", ignoreCase = true)) LogSeverity.ERROR else LogSeverity.WARN
            return ParsedBuildError(
                filePath = normalizePath(m.groupValues[2], projectRootPath),
                line = m.groupValues[3].toIntOrNull() ?: 1,
                column = m.groupValues[4].toIntOrNull(),
                severity = sev,
                message = m.groupValues[5].trim()
            )
        }

        KOTLIN_PAREN_REGEX.find(line)?.let { m ->
            val sev = if (m.groupValues[1].equals("e", ignoreCase = true)) LogSeverity.ERROR else LogSeverity.WARN
            return ParsedBuildError(
                filePath = normalizePath(m.groupValues[2], projectRootPath),
                line = m.groupValues[3].toIntOrNull() ?: 1,
                column = m.groupValues[4].toIntOrNull(),
                severity = sev,
                message = m.groupValues[5].trim()
            )
        }

        CLANG_REGEX.find(line)?.let { m ->
            val kind = m.groupValues[4].lowercase()
            val sev = if (kind.contains("warn")) LogSeverity.WARN else LogSeverity.ERROR
            return ParsedBuildError(
                filePath = normalizePath(m.groupValues[1], projectRootPath),
                line = m.groupValues[2].toIntOrNull() ?: 1,
                column = m.groupValues[3].toIntOrNull(),
                severity = sev,
                message = m.groupValues[5].trim()
            )
        }

        JAVA_REGEX.find(line)?.let { m ->
            val kind = m.groupValues[3].lowercase()
            val sev = if (kind.contains("warn")) LogSeverity.WARN else LogSeverity.ERROR
            return ParsedBuildError(
                filePath = normalizePath(m.groupValues[1], projectRootPath),
                line = m.groupValues[2].toIntOrNull() ?: 1,
                column = null,
                severity = sev,
                message = m.groupValues[4].trim()
            )
        }

        GRADLE_FILE_REGEX.find(line)?.let { m ->
            return ParsedBuildError(
                filePath = normalizePath(m.groupValues[1], projectRootPath),
                line = m.groupValues[2].toIntOrNull() ?: 1,
                column = null,
                severity = LogSeverity.ERROR,
                message = line.trim()
            )
        }

        return null
    }

    fun classifySeverity(line: String, parsedError: ParsedBuildError? = null): LogSeverity {
        if (parsedError != null) return parsedError.severity
        val trimmed = line.trim()
        return when {
            trimmed.startsWith("> Task ") -> LogSeverity.TASK
            trimmed.startsWith("BUILD SUCCESSFUL") || trimmed.startsWith("SUCCESS") ||
                trimmed.contains("16 KB ELF alignment: PASS") -> LogSeverity.SUCCESS
            trimmed.startsWith("e:") || trimmed.startsWith("FAILURE:") ||
                trimmed.startsWith("BUILD FAILED") || trimmed.contains("Execution failed for task") ||
                trimmed.contains("error:", ignoreCase = true) -> LogSeverity.ERROR
            trimmed.startsWith("w:") || trimmed.startsWith("WARNING:") ||
                trimmed.contains("warning:", ignoreCase = true) -> LogSeverity.WARN
            else -> LogSeverity.INFO
        }
    }

    fun parseLogLine(id: Long, rawLine: String, projectRootPath: String? = null): BuildLogLine {
        val parsed = parseError(rawLine, projectRootPath)
        val severity = classifySeverity(rawLine, parsed)
        return BuildLogLine(
            id = id,
            text = rawLine,
            severity = severity,
            parsedError = parsed
        )
    }

    private fun normalizePath(rawPath: String, projectRootPath: String?): String {
        val cleaned = rawPath.trim().replace('\\', '/')
        if (!projectRootPath.isNullOrBlank()) {
            val rootNorm = projectRootPath.replace('\\', '/').trimEnd('/') + "/"
            if (cleaned.startsWith(rootNorm)) {
                return cleaned.removePrefix(rootNorm)
            }
        }
        return cleaned.removePrefix("/")
    }
}
