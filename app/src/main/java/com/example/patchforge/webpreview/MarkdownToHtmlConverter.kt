package com.example.patchforge.webpreview

/**
 * Pure-Kotlin, zero-dependency, XSS-safe Markdown-to-HTML converter for CodeForge IDE.
 *
 * Security guarantees:
 * - All raw HTML tags (`<script>`, `<iframe>`, `<img onerror=...>`, `<svg onload=...>`) are
 *   strictly HTML-escaped so arbitrary script or event handler injection is impossible.
 * - All link and image URLs are validated against a strict allowlist (`https:`, `http:`,
 *   `mailto:`, `#fragment`, or clean relative paths), blocking `javascript:`, `vbscript:`,
 *   and `data:` URIs (including mixed case and whitespace obfuscation).
 * - Preserves Odia/Indic UTF-8 NFC + ZWJ (`\u200D`) + ZWNJ (`\u200C`) sequences verbatim.
 */
object MarkdownToHtmlConverter {

    private val HEADING_REGEX = Regex("^(#{1,6})\\s+(.*)$")
    private val HR_REGEX = Regex("^(\\s*[-*_]\\s*){3,}$")
    private val TASK_LIST_REGEX = Regex("^\\s*[-*+]\\s+\\[([ xX])]\\s+(.*)$")
    private val UNORDERED_LIST_REGEX = Regex("^\\s*[-*+]\\s+(.*)$")
    private val ORDERED_LIST_REGEX = Regex("^\\s*\\d+\\.\\s+(.*)$")
    private val TABLE_SEP_REGEX = Regex("^\\s*\\|?\\s*:?-{3,}:?\\s*(\\|\\s*:?-{3,}:?\\s*)*\\|?\\s*$")
    private val INLINE_IMAGE_REGEX = Regex("!\\[([^\\]]*)]\\(([^)\\s]+)(?:\\s+\"[^\"]*\")?\\)")
    private val INLINE_LINK_REGEX = Regex("\\[([^\\]]+)]\\(([^)\\s]+)(?:\\s+\"[^\"]*\")?\\)")
    private val INLINE_CODE_REGEX = Regex("`([^`]+)`")
    private val BOLD_ASTERISK_REGEX = Regex("\\*\\*(.+?)\\*\\*")
    private val BOLD_UNDERSCORE_REGEX = Regex("__(.+?)__")
    private val STRIKE_REGEX = Regex("~~(.+?)~~")
    private val ITALIC_ASTERISK_REGEX = Regex("(?<!\\*)\\*(?!\\*)(.+?)(?<!\\*)\\*(?!\\*)")
    private val ITALIC_UNDERSCORE_REGEX = Regex("(?<!_)_(?!_)(.+?)(?<!_)_(?!_)")

    fun escapeHtml(text: String): String {
        val sb = StringBuilder(text.length + 16)
        for (ch in text) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&#39;")
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    /**
     * Validates a link/image URL against dangerous schemes (`javascript:`, `vbscript:`, `data:`).
     * Returns an HTML-attribute-safe URL or `"#blocked"` when rejected.
     */
    fun sanitizeUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return "#"
        // Strip ASCII control characters and whitespace when checking the scheme
        val normalizedForScheme = trimmed
            .filter { it > ' ' }
            .lowercase()

        if (normalizedForScheme.startsWith("javascript:") ||
            normalizedForScheme.startsWith("vbscript:") ||
            normalizedForScheme.startsWith("data:") ||
            normalizedForScheme.startsWith("file:")
        ) {
            return "#blocked"
        }

        val colonIdx = normalizedForScheme.indexOf(':')
        val slashIdx = normalizedForScheme.indexOf('/')
        val hashIdx = normalizedForScheme.indexOf('#')
        val hasScheme = colonIdx > 0 &&
            (slashIdx < 0 || colonIdx < slashIdx) &&
            (hashIdx < 0 || colonIdx < hashIdx)

        if (hasScheme) {
            val allowed = normalizedForScheme.startsWith("https:") ||
                normalizedForScheme.startsWith("http:") ||
                normalizedForScheme.startsWith("mailto:")
            if (!allowed) return "#blocked"
        }

        return escapeHtml(trimmed)
    }

    /**
     * Converts Markdown source to sanitized HTML body fragment (no `<html>`/`<body>` wrapper).
     */
    fun convertToBodyHtml(markdown: String): String {
        val lines = markdown.replace("\r\n", "\n").replace('\r', '\n').split('\n')
        val out = StringBuilder(markdown.length * 2 + 128)
        var i = 0

        while (i < lines.size) {
            val line = lines[i]
            val trimmed = line.trim()

            // Blank line
            if (trimmed.isEmpty()) {
                i++
                continue
            }

            // Fenced code block ```lang
            if (trimmed.startsWith("```")) {
                val lang = escapeHtml(trimmed.removePrefix("```").trim())
                val codeLines = mutableListOf<String>()
                i++
                while (i < lines.size && !lines[i].trim().startsWith("```")) {
                    codeLines.add(lines[i])
                    i++
                }
                if (i < lines.size) i++ // consume closing ```
                out.append("<div class=\"code-wrap\">")
                if (lang.isNotEmpty()) {
                    out.append("<div class=\"code-lang\">").append(lang).append("</div>")
                }
                out.append("<pre><code>")
                    .append(escapeHtml(codeLines.joinToString("\n")))
                    .append("</code></pre></div>\n")
                continue
            }

            // Heading (# .. ######)
            val headingMatch = HEADING_REGEX.matchEntire(trimmed)
            if (headingMatch != null) {
                val level = headingMatch.groupValues[1].length.coerceIn(1, 6)
                val titleHtml = renderInline(headingMatch.groupValues[2].trim())
                out.append("<h$level>").append(titleHtml).append("</h$level>\n")
                i++
                continue
            }

            // Horizontal Rule
            if (HR_REGEX.matches(trimmed)) {
                out.append("<hr/>\n")
                i++
                continue
            }

            // Pipe Table (header row + separator row)
            if (trimmed.contains('|') && i + 1 < lines.size && TABLE_SEP_REGEX.matches(lines[i + 1])) {
                val headers = splitTableRow(line)
                i += 2
                out.append("<div class=\"table-wrap\"><table><thead><tr>")
                for (h in headers) {
                    out.append("<th>").append(renderInline(h)).append("</th>")
                }
                out.append("</tr></thead><tbody>\n")
                while (i < lines.size && lines[i].trim().isNotEmpty() && lines[i].contains('|')) {
                    val cells = splitTableRow(lines[i])
                    out.append("<tr>")
                    for (colIdx in headers.indices) {
                        val cell = cells.getOrElse(colIdx) { "" }
                        out.append("<td>").append(renderInline(cell)).append("</td>")
                    }
                    out.append("</tr>\n")
                    i++
                }
                out.append("</tbody></table></div>\n")
                continue
            }

            // Blockquote
            if (trimmed.startsWith(">")) {
                val quoteLines = mutableListOf<String>()
                while (i < lines.size && lines[i].trim().startsWith(">")) {
                    quoteLines.add(lines[i].trim().removePrefix(">").trimStart())
                    i++
                }
                out.append("<blockquote>")
                    .append(quoteLines.joinToString("<br/>") { renderInline(it) })
                    .append("</blockquote>\n")
                continue
            }

            // Task list / Unordered list
            if (TASK_LIST_REGEX.matches(line) || UNORDERED_LIST_REGEX.matches(line)) {
                out.append("<ul class=\"md-list\">\n")
                while (i < lines.size) {
                    val taskMatch = TASK_LIST_REGEX.matchEntire(lines[i])
                    if (taskMatch != null) {
                        val checked = taskMatch.groupValues[1].equals("x", ignoreCase = true)
                        val body = renderInline(taskMatch.groupValues[2])
                        val attr = if (checked) " checked" else ""
                        out.append("<li class=\"task-item\"><input type=\"checkbox\" disabled$attr/> <span>")
                            .append(body)
                            .append("</span></li>\n")
                        i++
                        continue
                    }
                    val ulMatch = UNORDERED_LIST_REGEX.matchEntire(lines[i])
                    if (ulMatch != null) {
                        out.append("<li>").append(renderInline(ulMatch.groupValues[1])).append("</li>\n")
                        i++
                        continue
                    }
                    break
                }
                out.append("</ul>\n")
                continue
            }

            // Ordered list
            if (ORDERED_LIST_REGEX.matches(line)) {
                out.append("<ol class=\"md-list\">\n")
                while (i < lines.size) {
                    val olMatch = ORDERED_LIST_REGEX.matchEntire(lines[i]) ?: break
                    out.append("<li>").append(renderInline(olMatch.groupValues[1])).append("</li>\n")
                    i++
                }
                out.append("</ol>\n")
                continue
            }

            // Paragraph (collect consecutive plain lines)
            val paraLines = mutableListOf<String>()
            while (i < lines.size) {
                val cur = lines[i]
                val curTrim = cur.trim()
                if (curTrim.isEmpty() ||
                    curTrim.startsWith("```") ||
                    HEADING_REGEX.matches(curTrim) ||
                    HR_REGEX.matches(curTrim) ||
                    curTrim.startsWith(">") ||
                    TASK_LIST_REGEX.matches(cur) ||
                    UNORDERED_LIST_REGEX.matches(cur) ||
                    ORDERED_LIST_REGEX.matches(cur) ||
                    (curTrim.contains('|') && i + 1 < lines.size && TABLE_SEP_REGEX.matches(lines[i + 1]))
                ) {
                    break
                }
                paraLines.add(curTrim)
                i++
            }
            out.append("<p>")
                .append(paraLines.joinToString("<br/>") { renderInline(it) })
                .append("</p>\n")
        }

        return out.toString()
    }

    /**
     * Renders inline Markdown formatting while strictly escaping all raw HTML first.
     */
    internal fun renderInline(raw: String): String {
        // 1. Extract inline code spans before escaping/formatting so backtick content stays literal
        val codeTokens = mutableListOf<String>()
        val withoutCode = INLINE_CODE_REGEX.replace(raw) { match ->
            val idx = codeTokens.size
            codeTokens.add("<code>${escapeHtml(match.groupValues[1])}</code>")
            "\u0000CODE$idx\u0000"
        }

        // 2. Escape ALL remaining raw HTML characters so no raw tags/handlers can survive
        var text = escapeHtml(withoutCode)

        // 3. Images: ![alt](url)
        text = INLINE_IMAGE_REGEX.replace(text) { match ->
            val alt = match.groupValues[1]
            val safeSrc = sanitizeUrl(unescapeAmp(match.groupValues[2]))
            if (safeSrc == "#blocked") {
                "<span class=\"blocked-url\">[blocked image]</span>"
            } else {
                "<img src=\"$safeSrc\" alt=\"$alt\" loading=\"lazy\"/>"
            }
        }

        // 4. Links: [label](url)
        text = INLINE_LINK_REGEX.replace(text) { match ->
            val label = match.groupValues[1]
            val safeHref = sanitizeUrl(unescapeAmp(match.groupValues[2]))
            "<a href=\"$safeHref\" rel=\"noopener noreferrer\">$label</a>"
        }

        // 5. Bold, strikethrough, italic
        text = BOLD_ASTERISK_REGEX.replace(text) { "<strong>${it.groupValues[1]}</strong>" }
        text = BOLD_UNDERSCORE_REGEX.replace(text) { "<strong>${it.groupValues[1]}</strong>" }
        text = STRIKE_REGEX.replace(text) { "<del>${it.groupValues[1]}</del>" }
        text = ITALIC_ASTERISK_REGEX.replace(text) { "<em>${it.groupValues[1]}</em>" }
        text = ITALIC_UNDERSCORE_REGEX.replace(text) { "<em>${it.groupValues[1]}</em>" }

        // 6. Restore inline code placeholders
        for (idx in codeTokens.indices) {
            text = text.replace("\u0000CODE$idx\u0000", codeTokens[idx])
        }
        return text
    }

    /**
     * Wraps converted Markdown HTML in a complete responsive UTF-8 document with Dark (Deep Obsidian)
     * or Light styling and strict Content-Security-Policy blocking scripts.
     */
    fun renderDocument(
        markdown: String,
        darkTheme: Boolean = true,
        title: String = "Markdown Preview"
    ): String {
        val body = convertToBodyHtml(markdown)
        val bg = if (darkTheme) "#0B0F17" else "#F8FAFC"
        val surface = if (darkTheme) "#131926" else "#FFFFFF"
        val codeBg = if (darkTheme) "#1A2233" else "#F1F5F9"
        val fg = if (darkTheme) "#E2E8F0" else "#0F172A"
        val muted = if (darkTheme) "#94A3B8" else "#475569"
        val accent = if (darkTheme) "#818CF8" else "#4F46E5"
        val border = if (darkTheme) "#243047" else "#CBD5E1"

        return """
            <!DOCTYPE html>
            <html lang="en">
            <head>
              <meta charset="UTF-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0" />
              <meta http-equiv="Content-Security-Policy" content="default-src 'none'; style-src 'unsafe-inline'; img-src https: http: data:;" />
              <title>${escapeHtml(title)}</title>
              <style>
                * { box-sizing: border-box; }
                body {
                  margin: 0;
                  padding: 18px 16px 40px 16px;
                  background: $bg;
                  color: $fg;
                  font-family: -apple-system, BlinkMacSystemFont, "Noto Sans Oriya", "Roboto", sans-serif;
                  font-size: 15px;
                  line-height: 1.65;
                  word-wrap: break-word;
                }
                h1, h2, h3, h4, h5, h6 {
                  margin: 1.2em 0 0.5em 0;
                  line-height: 1.3;
                  font-weight: 700;
                }
                h1 { font-size: 1.65em; border-bottom: 1px solid $border; padding-bottom: 6px; }
                h2 { font-size: 1.38em; border-bottom: 1px solid $border; padding-bottom: 4px; }
                h3 { font-size: 1.18em; }
                p { margin: 0.7em 0; }
                a { color: $accent; text-decoration: none; }
                a:hover { text-decoration: underline; }
                code {
                  font-family: ui-monospace, "JetBrains Mono", monospace;
                  background: $codeBg;
                  border: 1px solid $border;
                  border-radius: 5px;
                  padding: 1px 5px;
                  font-size: 0.88em;
                }
                .code-wrap {
                  margin: 12px 0;
                  border-radius: 10px;
                  border: 1px solid $border;
                  background: $surface;
                  overflow: hidden;
                }
                .code-lang {
                  font-family: ui-monospace, monospace;
                  font-size: 11px;
                  color: $muted;
                  padding: 5px 12px;
                  border-bottom: 1px solid $border;
                  background: $codeBg;
                  text-transform: uppercase;
                }
                pre {
                  margin: 0;
                  padding: 12px;
                  overflow-x: auto;
                }
                pre code {
                  background: transparent;
                  border: none;
                  padding: 0;
                  font-size: 0.86em;
                  line-height: 1.5;
                }
                blockquote {
                  margin: 12px 0;
                  padding: 8px 14px;
                  border-left: 3px solid $accent;
                  background: $surface;
                  color: $muted;
                  border-radius: 0 8px 8px 0;
                }
                hr {
                  border: none;
                  border-top: 1px solid $border;
                  margin: 18px 0;
                }
                ul.md-list, ol.md-list {
                  padding-left: 22px;
                  margin: 8px 0;
                }
                li { margin: 4px 0; }
                li.task-item {
                  list-style: none;
                  margin-left: -18px;
                }
                .table-wrap {
                  overflow-x: auto;
                  margin: 12px 0;
                }
                table {
                  width: 100%;
                  border-collapse: collapse;
                  background: $surface;
                  border: 1px solid $border;
                  border-radius: 8px;
                }
                th, td {
                  border: 1px solid $border;
                  padding: 8px 10px;
                  text-align: left;
                }
                th {
                  background: $codeBg;
                  font-weight: 600;
                }
                img {
                  max-width: 100%;
                  height: auto;
                  border-radius: 8px;
                }
                .blocked-url {
                  color: #F43F5E;
                  font-size: 0.85em;
                }
              </style>
            </head>
            <body>
            $body
            </body>
            </html>
        """.trimIndent()
    }

    private fun splitTableRow(row: String): List<String> {
        val trimmed = row.trim().removePrefix("|").removeSuffix("|")
        return trimmed.split('|').map { it.trim() }
    }

    private fun unescapeAmp(s: String): String = s.replace("&amp;", "&")
}
