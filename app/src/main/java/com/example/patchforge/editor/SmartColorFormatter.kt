package com.example.patchforge.editor

import com.example.patchforge.workspace.CodeLanguage

enum class NewLineMode(val label: String, val sequence: String) {
    LF("LF (Unix)", "\n"),
    CRLF("CRLF (Windows)", "\r\n")
}

/**
 * Context-aware Smart Color literal formatter + New Line Mode converter + safe deterministic formatter.
 * Strictly preserves UTF-8 Odia/Indic ZWJ (`\u200D`) and ZWNJ (`\u200C`) characters.
 */
object SmartColorFormatter {

    /**
     * Formats an ARGB/RGB color into the idiomatic syntax for [filePath]:
     * - `.kt` / `.kts`: `Color(0xAARRGGBB)` (e.g. `Color(0xFF6366F1)`)
     * - `.xml` / `.html` / `.css` / `.json`: `#RRGGBB` (or `#AARRGGBB` when `alpha < 255`)
     * - `.java` / `.cpp` / `.c` / `.h`: `0xAARRGGBB`
     */
    fun formatColorForFile(
        filePath: String?,
        red: Int,
        green: Int,
        blue: Int,
        alpha: Int = 255
    ): String {
        val r = red.coerceIn(0, 255)
        val g = green.coerceIn(0, 255)
        val b = blue.coerceIn(0, 255)
        val a = alpha.coerceIn(0, 255)

        val lower = filePath?.lowercase().orEmpty()
        val rgbHex = "%02X%02X%02X".format(r, g, b)
        val argbHex = "%02X%02X%02X%02X".format(a, r, g, b)

        return when {
            lower.endsWith(".kt") || lower.endsWith(".kts") -> "Color(0x$argbHex)"
            lower.endsWith(".xml") || lower.endsWith(".html") || lower.endsWith(".htm") ||
                lower.endsWith(".css") || lower.endsWith(".json") -> {
                if (a == 255) "#$rgbHex" else "#$argbHex"
            }
            lower.endsWith(".java") || lower.endsWith(".cpp") || lower.endsWith(".c") ||
                lower.endsWith(".h") || lower.endsWith(".hpp") -> "0x$argbHex"
            else -> "#$rgbHex"
        }
    }

    fun parseHexColor(hex: String): IntArray? {
        val clean = hex.trim().removePrefix("#").removePrefix("0x").removePrefix("0X")
        return when (clean.length) {
            6 -> {
                val rgb = clean.toLongOrNull(16) ?: return null
                intArrayOf(
                    255,
                    ((rgb shr 16) and 0xFF).toInt(),
                    ((rgb shr 8) and 0xFF).toInt(),
                    (rgb and 0xFF).toInt()
                )
            }
            8 -> {
                val argb = clean.toLongOrNull(16) ?: return null
                intArrayOf(
                    ((argb shr 24) and 0xFF).toInt(),
                    ((argb shr 16) and 0xFF).toInt(),
                    ((argb shr 8) and 0xFF).toInt(),
                    (argb and 0xFF).toInt()
                )
            }
            else -> null
        }
    }

    fun detectNewLineMode(content: String): NewLineMode {
        return if (content.contains("\r\n")) NewLineMode.CRLF else NewLineMode.LF
    }

    fun convertNewLineMode(content: String, target: NewLineMode): String {
        val normalizedLf = content.replace("\r\n", "\n").replace("\r", "\n")
        return when (target) {
            NewLineMode.LF -> normalizedLf
            NewLineMode.CRLF -> normalizedLf.replace("\n", "\r\n")
        }
    }

    /**
     * Safe deterministic code indentation cleanup for brace-delimited and XML files.
     * Preserves all non-whitespace characters including Odia/Indic ZWJ/ZWNJ sequences.
     */
    fun formatCodeIndentation(content: String, language: CodeLanguage): String {
        val mode = detectNewLineMode(content)
        val lines = content.replace("\r\n", "\n").split('\n')
        val out = ArrayList<String>(lines.size)

        if (language in setOf(CodeLanguage.KOTLIN, CodeLanguage.JAVA, CodeLanguage.CPP, CodeLanguage.GRADLE, CodeLanguage.JS, CodeLanguage.CSS, CodeLanguage.JSON)) {
            var indent = 0
            for (rawLine in lines) {
                val trimmed = rawLine.trim()
                if (trimmed.isEmpty()) {
                    out.add("")
                    continue
                }
                val startsClosing = trimmed.startsWith("}") || trimmed.startsWith(")") || trimmed.startsWith("]")
                val effectiveIndent = if (startsClosing) (indent - 1).coerceAtLeast(0) else indent
                out.add("    ".repeat(effectiveIndent) + trimmed)

                val openCount = trimmed.count { it == '{' }
                val closeCount = trimmed.count { it == '}' }
                indent = (indent + openCount - closeCount).coerceAtLeast(0)
            }
        } else {
            // For XML/HTML/TOML/Plain, trim trailing spaces safely while keeping existing indent
            for (rawLine in lines) {
                out.add(rawLine.trimEnd(' ', '\t'))
            }
        }

        val joined = out.joinToString("\n")
        return if (mode == NewLineMode.CRLF) joined.replace("\n", "\r\n") else joined
    }
}
