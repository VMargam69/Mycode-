package com.example.patchforge.plugins

import java.util.Locale

enum class ErrorLensSeverity {
    ERROR,
    WARN
}

data class ErrorLensDiagnostic(
    val lineNumber: Int,
    val severity: ErrorLensSeverity,
    val message: String
)

/**
 * Pure-Kotlin fast static analyzer powering Inline ErrorLens.
 * Checks unmatched brackets/braces/parens, invalid JSON basics, unclosed XML/HTML tags,
 * and common Compose/Gradle typos without requiring an external LSP server.
 */
object InlineErrorLensAnalyzer {

    private val voidHtmlTags = setOf(
        "area", "base", "br", "col", "embed", "hr", "img", "input",
        "link", "meta", "param", "source", "track", "wbr"
    )

    fun analyze(content: String, fileName: String): List<ErrorLensDiagnostic> {
        if (content.isBlank()) return emptyList()
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.US)
        val diagnostics = mutableListOf<ErrorLensDiagnostic>()

        if (ext == "json") {
            diagnostics.addAll(checkBrackets(content))
            diagnostics.addAll(checkJsonBasics(content))
        } else if (ext == "xml" || ext == "html" || ext == "htm" || ext == "svg") {
            diagnostics.addAll(checkMarkupTags(content, isHtml = ext == "html" || ext == "htm"))
        } else if (ext in setOf("kt", "kts", "java", "c", "cc", "cpp", "h", "hpp", "js", "ts", "css", "gradle", "py")) {
            diagnostics.addAll(checkBrackets(content))
            if (ext == "kt" || ext == "kts" || ext == "gradle") {
                diagnostics.addAll(checkCommonComposeGradleTypos(content))
            }
        }
        return diagnostics.sortedBy { it.lineNumber }
    }

    private fun checkBrackets(content: String): List<ErrorLensDiagnostic> {
        data class OpenBracket(val ch: Char, val line: Int)
        val stack = ArrayDeque<OpenBracket>()
        val issues = mutableListOf<ErrorLensDiagnostic>()

        var line = 1
        var i = 0
        var inStr: Char? = null
        var inBlockComment = false
        var inLineComment = false
        var escaped = false

        while (i < content.length) {
            val c = content[i]
            val next = if (i + 1 < content.length) content[i + 1] else '\u0000'
            if (c == '\n') {
                line++
                inLineComment = false
                i++
                continue
            }
            if (inLineComment) {
                i++
                continue
            }
            if (inBlockComment) {
                if (c == '*' && next == '/') {
                    inBlockComment = false
                    i += 2
                    continue
                }
                i++
                continue
            }
            if (inStr != null) {
                if (escaped) {
                    escaped = false
                } else if (c == '\\') {
                    escaped = true
                } else if (c == inStr) {
                    inStr = null
                }
                i++
                continue
            }
            if (c == '/' && next == '/') {
                inLineComment = true
                i += 2
                continue
            }
            if (c == '/' && next == '*') {
                inBlockComment = true
                i += 2
                continue
            }
            if (c == '"' || c == '\'') {
                inStr = c
                i++
                continue
            }
            if (c == '{' || c == '(' || c == '[') {
                stack.addLast(OpenBracket(c, line))
            } else if (c == '}' || c == ')' || c == ']') {
                val expected = when (c) {
                    '}' -> '{'
                    ')' -> '('
                    else -> '['
                }
                if (stack.isEmpty()) {
                    issues.add(ErrorLensDiagnostic(line, ErrorLensSeverity.ERROR, "Unexpected closing '$c'"))
                } else if (stack.last().ch != expected) {
                    val top = stack.removeLast()
                    issues.add(
                        ErrorLensDiagnostic(
                            line,
                            ErrorLensSeverity.ERROR,
                            "Mismatched '$c' (expected closing for '${top.ch}' from line ${top.line})"
                        )
                    )
                } else {
                    stack.removeLast()
                }
            }
            i++
        }

        for (unclosed in stack.take(5)) {
            issues.add(
                ErrorLensDiagnostic(
                    unclosed.line,
                    ErrorLensSeverity.ERROR,
                    "Unclosed '${unclosed.ch}'"
                )
            )
        }
        return issues
    }

    private fun checkJsonBasics(content: String): List<ErrorLensDiagnostic> {
        val issues = mutableListOf<ErrorLensDiagnostic>()
        val lines = content.lines()
        for ((idx, line) in lines.withIndex()) {
            val trimmed = line.trim()
            if (Regex(""",\s*[\}\]]""").containsMatchIn(trimmed)) {
                issues.add(ErrorLensDiagnostic(idx + 1, ErrorLensSeverity.ERROR, "Trailing comma in JSON"))
            }
            if (idx + 1 < lines.size && trimmed.endsWith(",")) {
                val nextTrim = lines[idx + 1].trim()
                if (nextTrim.startsWith("}") || nextTrim.startsWith("]")) {
                    issues.add(ErrorLensDiagnostic(idx + 1, ErrorLensSeverity.ERROR, "Trailing comma before '$nextTrim'"))
                }
            }
        }
        return issues
    }

    private fun checkMarkupTags(content: String, isHtml: Boolean): List<ErrorLensDiagnostic> {
        data class OpenTag(val name: String, val line: Int)
        val stack = ArrayDeque<OpenTag>()
        val issues = mutableListOf<ErrorLensDiagnostic>()

        val tagRegex = Regex("""<(/?)([A-Za-z][A-Za-z0-9:_-]*)[^>]*?(/?)>""")
        // Ignore comments/declarations by replacing them with same-line-count spaces
        val stripped = Regex("""<!--[\s\S]*?-->|<\?[\s\S]*?\?>|<!DOCTYPE[^>]*>""", RegexOption.IGNORE_CASE)
            .replace(content) { m -> m.value.map { if (it == '\n') '\n' else ' ' }.joinToString("") }

        var lastPos = 0
        var line = 1
        for (m in tagRegex.findAll(stripped)) {
            for (k in lastPos until m.range.first) {
                if (stripped[k] == '\n') line++
            }
            lastPos = m.range.first

            val isClose = m.groupValues[1] == "/"
            val name = m.groupValues[2].lowercase(Locale.US)
            val isSelfClose = m.groupValues[3] == "/"
            if (isSelfClose || (isHtml && name in voidHtmlTags)) continue

            if (!isClose) {
                stack.addLast(OpenTag(name, line))
            } else {
                if (stack.isEmpty()) {
                    issues.add(ErrorLensDiagnostic(line, ErrorLensSeverity.ERROR, "Unexpected </$name>"))
                } else if (stack.last().name != name) {
                    val top = stack.last()
                    issues.add(
                        ErrorLensDiagnostic(
                            line,
                            ErrorLensSeverity.ERROR,
                            "Mismatched </$name> (expected </${top.name}> from line ${top.line})"
                        )
                    )
                    if (stack.any { it.name == name }) {
                        while (stack.isNotEmpty() && stack.removeLast().name != name) {
                            // unwind to matching tag
                        }
                    }
                } else {
                    stack.removeLast()
                }
            }
        }
        for (unclosed in stack.take(4)) {
            issues.add(ErrorLensDiagnostic(unclosed.line, ErrorLensSeverity.ERROR, "Unclosed <${unclosed.name}>"))
        }
        return issues
    }

    private fun checkCommonComposeGradleTypos(content: String): List<ErrorLensDiagnostic> {
        val issues = mutableListOf<ErrorLensDiagnostic>()
        content.lines().forEachIndexed { idx, line ->
            val trimmed = line.trim()
            if (trimmed.contains("isDebuggable = true")) {
                issues.add(
                    ErrorLensDiagnostic(
                        idx + 1,
                        ErrorLensSeverity.WARN,
                        "isDebuggable = true should not be used in release builds"
                    )
                )
            }
            if (Regex("""\b@Composable\b""").containsMatchIn(trimmed) && trimmed.contains("override fun")) {
                issues.add(
                    ErrorLensDiagnostic(
                        idx + 1,
                        ErrorLensSeverity.WARN,
                        "@Composable is not typically placed on override fun"
                    )
                )
            }
            if (Regex("""\btargetSdk\s*=\s*(3[0-4]|2\d)\b""").containsMatchIn(trimmed)) {
                issues.add(
                    ErrorLensDiagnostic(
                        idx + 1,
                        ErrorLensSeverity.WARN,
                        "targetSdk below 35 does not meet Google Play policy"
                    )
                )
            }
        }
        return issues
    }
}
