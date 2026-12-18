package com.example.patchforge.plugins

import java.text.Normalizer
import java.util.Locale

/**
 * Pure-Kotlin offline Prettier-style code formatter supporting JSON, XML/HTML, CSS, JS/TS,
 * Kotlin, Java, C/C++, and Python. Preserves string literals and Odia UTF-8 NFC text verbatim.
 */
object BuiltInCodeFormatter {

    fun format(source: String, fileName: String, indentSize: Int = 2): String {
        if (source.isEmpty()) return source
        val normalized = source.replace("\r\n", "\n").replace("\r", "\n")
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.US)
        val unit = " ".repeat(indentSize.coerceIn(2, 8))

        val result = when {
            ext == "json" -> formatJson(normalized, unit)
            ext == "xml" || ext == "html" || ext == "htm" || ext == "svg" -> formatMarkup(normalized, unit)
            ext == "py" -> formatPython(normalized)
            ext in setOf("kt", "kts", "java", "c", "cc", "cpp", "cxx", "h", "hpp", "js", "jsx", "ts", "tsx", "css", "scss", "gradle") ->
                formatBraceLanguage(normalized, unit)
            else -> normalized.lines().joinToString("\n") { it.trimEnd() }
        }
        return Normalizer.normalize(result, Normalizer.Form.NFC)
    }

    internal fun formatJson(input: String, indentUnit: String): String {
        val out = StringBuilder(input.length + 64)
        var depth = 0
        var inString = false
        var escaped = false

        var i = 0
        while (i < input.length) {
            val ch = input[i]
            if (inString) {
                out.append(ch)
                if (escaped) {
                    escaped = false
                } else if (ch == '\\') {
                    escaped = true
                } else if (ch == '"') {
                    inString = false
                }
                i++
                continue
            }

            when {
                ch == '"' -> {
                    inString = true
                    out.append(ch)
                }
                ch == '{' || ch == '[' -> {
                    out.append(ch)
                    val nextNonWs = peekNextNonWhitespace(input, i + 1)
                    if ((ch == '{' && nextNonWs == '}') || (ch == '[' && nextNonWs == ']')) {
                        // Keep empty {} or [] compact on one line
                    } else {
                        depth++
                        out.append('\n')
                        out.append(indentUnit.repeat(depth))
                    }
                }
                ch == '}' || ch == ']' -> {
                    val prevNonWs = peekPrevNonWhitespace(out)
                    if ((ch == '}' && prevNonWs == '{') || (ch == ']' && prevNonWs == '[')) {
                        out.append(ch)
                    } else {
                        depth = (depth - 1).coerceAtLeast(0)
                        trimTrailingHorizontalSpaces(out)
                        if (out.isNotEmpty() && out.last() != '\n') out.append('\n')
                        out.append(indentUnit.repeat(depth))
                        out.append(ch)
                    }
                }
                ch == ',' -> {
                    trimTrailingHorizontalSpaces(out)
                    out.append(",\n")
                    out.append(indentUnit.repeat(depth))
                }
                ch == ':' -> {
                    trimTrailingHorizontalSpaces(out)
                    out.append(": ")
                }
                ch.isWhitespace() -> {
                    // Collapse formatting whitespace outside strings
                }
                else -> out.append(ch)
            }
            i++
        }
        return out.toString().lines().joinToString("\n") { it.trimEnd() }.trimEnd('\n')
    }

    internal fun formatMarkup(input: String, indentUnit: String): String {
        val voidTags = setOf(
            "area", "base", "br", "col", "embed", "hr", "img", "input",
            "link", "meta", "param", "source", "track", "wbr"
        )
        // Tokenize into tags and text runs while preserving quoted attribute contents verbatim
        val tokens = mutableListOf<String>()
        val buf = StringBuilder()
        var i = 0
        while (i < input.length) {
            val c = input[i]
            if (c == '<') {
                if (buf.isNotEmpty()) {
                    val text = buf.toString()
                    if (text.isNotBlank()) tokens.add(text.trim())
                    buf.clear()
                }
                val start = i
                var quote: Char? = null
                i++
                while (i < input.length) {
                    val tc = input[i]
                    if (quote != null) {
                        if (tc == quote && input[i - 1] != '\\') quote = null
                    } else if (tc == '"' || tc == '\'') {
                        quote = tc
                    } else if (tc == '>') {
                        i++
                        break
                    }
                    i++
                }
                tokens.add(input.substring(start, i))
            } else {
                buf.append(c)
                i++
            }
        }
        if (buf.isNotEmpty() && buf.toString().isNotBlank()) {
            tokens.add(buf.toString().trim())
        }

        val lines = mutableListOf<String>()
        var depth = 0
        for (token in tokens) {
            val isClosing = token.startsWith("</")
            val isDeclarationOrComment = token.startsWith("<?") || token.startsWith("<!")
            val isSelfClosing = token.endsWith("/>") || isDeclarationOrComment
            val tagName = if (token.startsWith("<") && !isDeclarationOrComment) {
                Regex("""^</?\s*([A-Za-z0-9:_-]+)""").find(token)?.groupValues?.get(1)?.lowercase(Locale.US)
            } else {
                null
            }
            val isVoid = tagName != null && tagName in voidTags

            if (isClosing) {
                depth = (depth - 1).coerceAtLeast(0)
            }
            lines.add(indentUnit.repeat(depth) + token)
            if (token.startsWith("<") && !isClosing && !isSelfClosing && !isVoid && tagName != null) {
                depth++
            }
        }
        return lines.joinToString("\n")
    }

    internal fun formatBraceLanguage(input: String, indentUnit: String): String {
        val rawLines = input.lines()
        val out = ArrayList<String>(rawLines.size)
        var depth = 0
        var inBlockComment = false
        var prevBlank = false

        for (rawLine in rawLines) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) {
                if (!prevBlank && out.isNotEmpty()) {
                    out.add("")
                    prevBlank = true
                }
                continue
            }
            prevBlank = false

            // Count leading closing braces so line itself dedents properly
            val leadingCloses = trimmed.takeWhile { it == '}' || it == ']' || it == ')' }.count { it == '}' }
            val lineDepth = (depth - leadingCloses).coerceAtLeast(0)
            out.add(indentUnit.repeat(lineDepth) + trimmed)

            // Update brace depth outside strings and comments
            var i = 0
            var inStr: Char? = null
            var escaped = false
            while (i < trimmed.length) {
                val c = trimmed[i]
                val next = if (i + 1 < trimmed.length) trimmed[i + 1] else '\u0000'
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
                if (c == '/' && next == '/') break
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
                if (c == '{') depth++
                else if (c == '}') depth = (depth - 1).coerceAtLeast(0)
                i++
            }
        }
        return out.joinToString("\n").trimEnd('\n')
    }

    internal fun formatPython(input: String): String {
        val out = mutableListOf<String>()
        var consecutiveBlanks = 0
        for (raw in input.lines()) {
            val cleaned = raw.trimEnd().replace("\t", "    ")
            if (cleaned.isEmpty()) {
                consecutiveBlanks++
                if (consecutiveBlanks <= 2 && out.isNotEmpty()) out.add("")
            } else {
                consecutiveBlanks = 0
                out.add(cleaned)
            }
        }
        return out.joinToString("\n").trimEnd('\n')
    }

    private fun peekNextNonWhitespace(text: String, start: Int): Char? {
        for (i in start until text.length) {
            if (!text[i].isWhitespace()) return text[i]
        }
        return null
    }

    private fun peekPrevNonWhitespace(sb: StringBuilder): Char? {
        for (i in sb.length - 1 downTo 0) {
            if (!sb[i].isWhitespace()) return sb[i]
        }
        return null
    }

    private fun trimTrailingHorizontalSpaces(sb: StringBuilder) {
        while (sb.isNotEmpty() && (sb.last() == ' ' || sb.last() == '\t')) {
            sb.deleteCharAt(sb.length - 1)
        }
    }
}
