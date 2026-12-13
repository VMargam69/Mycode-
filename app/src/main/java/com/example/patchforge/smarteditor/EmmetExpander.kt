package com.example.patchforge.smarteditor

/**
 * Pure-Kotlin Emmet Expander for HTML, XML, JSX, and TSX files.
 *
 * Supported expressions:
 * - `!` -> Complete UTF-8 HTML5 boilerplate document
 * - Tags (`div`, `section`, `button`, `LinearLayout`)
 * - Implicit `div` for `.card` or `#app`
 * - Multiple classes (`div.card.dark`), IDs (`#root`)
 * - Attributes (`a[href="#"]`, `input[type="text" placeholder="Name"]`)
 * - Inline text (`button{Save}`, Odia UTF-8 NFC/ZWJ/ZWNJ text preserved verbatim)
 * - Children (`ul>li`), Siblings (`h1+p`), Climb-up (`^`)
 * - Repetition (`ul>li*3`, `li.item-$*3{Item $}`)
 */
object EmmetExpander {

    private val VOID_HTML_TAGS = setOf(
        "area", "base", "br", "col", "embed", "hr", "img", "input",
        "link", "meta", "param", "source", "track", "wbr"
    )

    private val SUPPORTED_EXTENSIONS = setOf("html", "htm", "xml", "jsx", "tsx")

    data class CursorExpansionResult(
        val abbreviation: String,
        val expandedText: String,
        val updatedContent: String,
        val newCursorOffset: Int
    )

    private data class EmmetNode(
        val tagName: String,
        val id: String?,
        val classes: List<String>,
        val attributes: List<Pair<String, String?>>,
        val textContent: String?,
        val repeatCount: Int = 1,
        val children: MutableList<EmmetNode> = mutableListOf()
    )

    fun isSupportedFile(relativePath: String?): Boolean {
        val ext = relativePath?.substringAfterLast('.', "")?.lowercase() ?: return false
        return ext in SUPPORTED_EXTENSIONS
    }

    /**
     * Expands an Emmet abbreviation into formatted markup, or returns `null` if invalid/empty.
     */
    fun expand(rawAbbreviation: String, baseIndent: String = ""): String? {
        val abbr = rawAbbreviation.trim()
        if (abbr.isEmpty()) return null

        if (abbr == "!") {
            return html5Boilerplate(baseIndent)
        }

        val roots = parseExpression(abbr) ?: return null
        if (roots.isEmpty()) return null

        val rendered = roots.joinToString("\n") { node ->
            renderNode(node, indent = baseIndent, indexOverride = null)
        }
        return rendered.ifBlank { null }
    }

    /**
     * Extracts the Emmet abbreviation immediately before [cursorOffset] in [content],
     * expands it, and returns the updated buffer + new cursor offset.
     */
    fun expandAtCursor(
        content: String,
        cursorOffset: Int,
        relativePath: String? = null
    ): CursorExpansionResult? {
        if (relativePath != null && !isSupportedFile(relativePath)) return null
        val clamped = cursorOffset.coerceIn(0, content.length)
        val lineStart = content.lastIndexOf('\n', (clamped - 1).coerceAtLeast(0))
            .let { if (it < 0) 0 else it + 1 }
        val linePrefix = content.substring(lineStart, clamped)
        val baseIndent = linePrefix.takeWhile { it == ' ' || it == '\t' }

        // Walk backward from cursor to find start of Emmet token (allowing spaces inside [...] or {...})
        var start = clamped
        var bracketDepth = 0
        var braceDepth = 0
        while (start > lineStart) {
            val ch = content[start - 1]
            when (ch) {
                ']' -> bracketDepth++
                '[' -> if (bracketDepth > 0) bracketDepth-- else break
                '}' -> braceDepth++
                '{' -> if (braceDepth > 0) braceDepth-- else break
                ' ', '\t', '\r', '\n' -> if (bracketDepth == 0 && braceDepth == 0) break
            }
            start--
        }

        val abbr = content.substring(start, clamped).trim()
        if (abbr.isEmpty()) return null

        val expanded = expand(abbr, baseIndent = baseIndent) ?: return null
        // Avoid duplicating leading baseIndent when abbreviation started right after indentation
        val insertion = if (start == lineStart + baseIndent.length && expanded.startsWith(baseIndent)) {
            expanded.removePrefix(baseIndent)
        } else {
            expanded
        }

        val updated = content.substring(0, start) + insertion + content.substring(clamped)
        return CursorExpansionResult(
            abbreviation = abbr,
            expandedText = expanded,
            updatedContent = updated,
            newCursorOffset = start + insertion.length
        )
    }

    private fun html5Boilerplate(indent: String): String {
        val lines = listOf(
            "<!DOCTYPE html>",
            "<html lang=\"en\">",
            "<head>",
            "  <meta charset=\"UTF-8\">",
            "  <meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">",
            "  <title>Document</title>",
            "</head>",
            "<body>",
            "  ",
            "</body>",
            "</html>"
        )
        return lines.joinToString("\n") { if (indent.isEmpty()) it else "$indent$it" }
    }

    private fun parseExpression(expr: String): List<EmmetNode>? {
        val roots = mutableListOf<EmmetNode>()
        val parentStack = ArrayDeque<EmmetNode>()

        var i = 0
        val len = expr.length
        var lastNode: EmmetNode? = null
        var pendingRelation = '+' // '+' sibling, '>' child

        while (i < len) {
            // Read one segment up to top-level '>', '+', or '^'
            val segStart = i
            var bracketDepth = 0
            var braceDepth = 0
            while (i < len) {
                val c = expr[i]
                when (c) {
                    '[' -> bracketDepth++
                    ']' -> if (bracketDepth > 0) bracketDepth--
                    '{' -> braceDepth++
                    '}' -> if (braceDepth > 0) braceDepth--
                    '>', '+', '^' -> if (bracketDepth == 0 && braceDepth == 0) break
                }
                i++
            }
            val segment = expr.substring(segStart, i).trim()
            if (segment.isNotEmpty()) {
                val node = parseSingleNode(segment) ?: return null
                when (pendingRelation) {
                    '>' -> {
                        val parent = lastNode
                        if (parent != null) {
                            parentStack.addLast(parent)
                            parent.children.add(node)
                        } else {
                            roots.add(node)
                        }
                    }
                    else -> {
                        val currentParent = parentStack.lastOrNull()
                        if (currentParent != null) {
                            currentParent.children.add(node)
                        } else {
                            roots.add(node)
                        }
                    }
                }
                lastNode = node
            }

            if (i < len) {
                val op = expr[i]
                when (op) {
                    '>' -> {
                        pendingRelation = '>'
                        i++
                    }
                    '+' -> {
                        pendingRelation = '+'
                        i++
                    }
                    '^' -> {
                        while (i < len && expr[i] == '^') {
                            if (parentStack.isNotEmpty()) {
                                lastNode = parentStack.removeLast()
                            }
                            i++
                        }
                        pendingRelation = '+'
                    }
                }
            }
        }
        return roots
    }

    private fun parseSingleNode(segment: String): EmmetNode? {
        var idx = 0
        val len = segment.length

        // Tag name (optional when starting with . or #)
        val tagStart = idx
        while (idx < len && (segment[idx].isLetterOrDigit() || segment[idx] in listOf('-', '_', ':', '.'))) {
            if (segment[idx] == '.') break
            idx++
        }
        val rawTag = segment.substring(tagStart, idx)
        val classes = mutableListOf<String>()
        var id: String? = null
        val attrs = mutableListOf<Pair<String, String?>>()
        var textContent: String? = null
        var repeatCount = 1

        while (idx < len) {
            when (val ch = segment[idx]) {
                '#' -> {
                    idx++
                    val s = idx
                    while (idx < len && segment[idx] !in listOf('.', '#', '[', '{', '*')) idx++
                    val parsedId = segment.substring(s, idx)
                    if (parsedId.isEmpty()) return null
                    id = parsedId
                }
                '.' -> {
                    idx++
                    val s = idx
                    while (idx < len && segment[idx] !in listOf('.', '#', '[', '{', '*')) idx++
                    val cls = segment.substring(s, idx)
                    if (cls.isEmpty()) return null
                    classes.add(cls)
                }
                '[' -> {
                    idx++
                    val close = segment.indexOf(']', idx)
                    if (close < 0) return null
                    val attrBody = segment.substring(idx, close).trim()
                    attrs.addAll(parseAttributes(attrBody))
                    idx = close + 1
                }
                '{' -> {
                    idx++
                    val close = segment.indexOf('}', idx)
                    if (close < 0) return null
                    textContent = segment.substring(idx, close)
                    idx = close + 1
                }
                '*' -> {
                    idx++
                    val s = idx
                    while (idx < len && segment[idx].isDigit()) idx++
                    val parsed = segment.substring(s, idx).toIntOrNull() ?: return null
                    repeatCount = parsed.coerceIn(1, 50)
                }
                else -> return null
            }
        }

        val finalTag = when {
            rawTag.isNotEmpty() -> rawTag
            id != null || classes.isNotEmpty() || attrs.isNotEmpty() || textContent != null -> "div"
            else -> return null
        }

        // Validate tag starts with letter
        if (!finalTag.first().isLetter()) return null

        return EmmetNode(
            tagName = finalTag,
            id = id,
            classes = classes,
            attributes = attrs,
            textContent = textContent,
            repeatCount = repeatCount
        )
    }

    private fun parseAttributes(body: String): List<Pair<String, String?>> {
        if (body.isEmpty()) return emptyList()
        val result = mutableListOf<Pair<String, String?>>()
        var i = 0
        val len = body.length
        while (i < len) {
            while (i < len && body[i].isWhitespace()) i++
            if (i >= len) break
            val nameStart = i
            while (i < len && body[i] != '=' && !body[i].isWhitespace()) i++
            val name = body.substring(nameStart, i)
            if (name.isEmpty()) break
            if (i < len && body[i] == '=') {
                i++
                val value = if (i < len && (body[i] == '"' || body[i] == '\'')) {
                    val quote = body[i++]
                    val vStart = i
                    while (i < len && body[i] != quote) i++
                    val v = body.substring(vStart, i)
                    if (i < len && body[i] == quote) i++
                    v
                } else {
                    val vStart = i
                    while (i < len && !body[i].isWhitespace()) i++
                    body.substring(vStart, i)
                }
                result.add(name to value)
            } else {
                result.add(name to null)
            }
        }
        return result
    }

    private fun renderNode(node: EmmetNode, indent: String, indexOverride: Int?): String {
        val count = node.repeatCount.coerceIn(1, 50)
        return (1..count).joinToString("\n") { n ->
            val currentNumber = indexOverride ?: n
            fun sub(s: String): String = s.replace("$", currentNumber.toString())

            val attrParts = mutableListOf<String>()
            if (!node.id.isNullOrEmpty()) {
                attrParts.add("id=\"${sub(node.id)}\"")
            }
            if (node.classes.isNotEmpty()) {
                attrParts.add("class=\"${node.classes.joinToString(" ") { sub(it) }}\"")
            }
            for ((k, v) in node.attributes) {
                if (v == null) attrParts.add(k) else attrParts.add("$k=\"${sub(v)}\"")
            }
            val attrSuffix = if (attrParts.isEmpty()) "" else " " + attrParts.joinToString(" ")

            val isVoid = node.tagName.lowercase() in VOID_HTML_TAGS && node.children.isEmpty() && node.textContent == null
            if (isVoid) {
                "$indent<${node.tagName}$attrSuffix>"
            } else if (node.children.isEmpty()) {
                val text = node.textContent?.let { sub(it) }.orEmpty()
                "$indent<${node.tagName}$attrSuffix>$text</${node.tagName}>"
            } else {
                val childIndent = "$indent  "
                val innerLines = mutableListOf<String>()
                node.textContent?.let { innerLines.add("$childIndent${sub(it)}") }
                for (child in node.children) {
                    innerLines.add(renderNode(child, childIndent, indexOverride = null))
                }
                "$indent<${node.tagName}$attrSuffix>\n${innerLines.joinToString("\n")}\n$indent</${node.tagName}>"
            }
        }
    }
}
