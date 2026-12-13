package com.example.patchforge.composepreview

import androidx.compose.runtime.Immutable
import com.example.patchforge.preview.XmlLayoutPreviewParser
import com.example.patchforge.webpreview.WorkspaceWebAssetResolver

enum class SmartPreviewTarget {
    XML_LAYOUT,
    HTML_WEB,
    MARKDOWN,
    COMPOSE_WIREFRAME,
    UNSUPPORTED
}

/**
 * Pure-JVM Smart Editor Preview Router:
 * Automatically picks XML Preview, HTML Live Preview, Markdown Preview,
 * or Offline Static Compose Wireframe Preview for the active editor file.
 */
object SmartPreviewRouter {
    private val COMPOSABLE_ANNOTATION_REGEX = Regex("""@Composable\b""")

    fun isComposableKotlinFile(filePath: String?, content: String?): Boolean {
        if (filePath.isNullOrBlank()) return false
        val lower = filePath.lowercase()
        if (!lower.endsWith(".kt") && !lower.endsWith(".kts")) return false
        if (content.isNullOrBlank()) return false
        return COMPOSABLE_ANNOTATION_REGEX.containsMatchIn(content)
    }

    fun resolveTarget(filePath: String?, content: String?): SmartPreviewTarget = when {
        XmlLayoutPreviewParser.isLayoutXmlPath(filePath) -> SmartPreviewTarget.XML_LAYOUT
        WorkspaceWebAssetResolver.isHtmlPath(filePath) -> SmartPreviewTarget.HTML_WEB
        WorkspaceWebAssetResolver.isMarkdownPath(filePath) -> SmartPreviewTarget.MARKDOWN
        isComposableKotlinFile(filePath, content) -> SmartPreviewTarget.COMPOSE_WIREFRAME
        else -> SmartPreviewTarget.UNSUPPORTED
    }
}

enum class ComposeWidgetKind(val displayTag: String) {
    COLUMN("Column"),
    ROW("Row"),
    BOX("Box"),
    CARD("Card"),
    SURFACE("Surface"),
    SCAFFOLD("Scaffold"),
    TOP_APP_BAR("TopAppBar"),
    TEXT("Text"),
    BUTTON("Button"),
    OUTLINED_BUTTON("OutlinedButton"),
    TEXT_FIELD("TextField"),
    SPACER("Spacer"),
    ICON("Icon"),
    IMAGE("Image"),
    HORIZONTAL_DIVIDER("HorizontalDivider")
}

@Immutable
data class ComposeWireframeNode(
    val nodeKey: String,
    val kind: ComposeWidgetKind,
    val label: String? = null,
    val backgroundArgb: Long? = null,
    val textColorArgb: Long? = null,
    val paddingDp: Int? = null,
    val heightDp: Int? = null,
    val sizeDp: Int? = null,
    val children: List<ComposeWireframeNode> = emptyList()
)

@Immutable
data class ComposeWireframeParseResult(
    val selectedComposableName: String? = null,
    val allComposableNames: List<String> = emptyList(),
    val rootNodes: List<ComposeWireframeNode> = emptyList(),
    val totalNodeCount: Int = 0,
    val truncatedByGuard: Boolean = false,
    val warningMessage: String? = null
)

/**
 * Pure-Kotlin, zero-compiler Offline Static Compose Wireframe Parser.
 * Extracts `@Composable` functions and builds a bounded UI wireframe tree
 * (`MAX_DEPTH = 24`, `MAX_NODES = 250`) so malformed or >5,000-line `.kt` files
 * never hang, crash, or overflow the call stack. Preserves Odia UTF-8 NFC + ZWJ/ZWNJ.
 */
object ComposeWireframeParser {

    const val MAX_DEPTH = 24
    const val MAX_NODES = 250
    const val MAX_SCAN_CHARS = 160_000

    private val COMPOSABLE_FUN_REGEX = Regex(
        """@Composable(?:\s+@\w+(?:\([^)]*\))?)*\s+(?:(?:private|internal|public|inline)\s+)*fun\s+(?:<[^>]+>\s+)?([A-Za-z_][A-Za-z0-9_]*)\s*\("""
    )

    private val WIDGET_MAP: Map<String, ComposeWidgetKind> = mapOf(
        "Column" to ComposeWidgetKind.COLUMN,
        "LazyColumn" to ComposeWidgetKind.COLUMN,
        "Row" to ComposeWidgetKind.ROW,
        "LazyRow" to ComposeWidgetKind.ROW,
        "FlowRow" to ComposeWidgetKind.ROW,
        "Box" to ComposeWidgetKind.BOX,
        "BoxWithConstraints" to ComposeWidgetKind.BOX,
        "Card" to ComposeWidgetKind.CARD,
        "ElevatedCard" to ComposeWidgetKind.CARD,
        "OutlinedCard" to ComposeWidgetKind.CARD,
        "Surface" to ComposeWidgetKind.SURFACE,
        "Scaffold" to ComposeWidgetKind.SCAFFOLD,
        "TopAppBar" to ComposeWidgetKind.TOP_APP_BAR,
        "CenterAlignedTopAppBar" to ComposeWidgetKind.TOP_APP_BAR,
        "SmallTopAppBar" to ComposeWidgetKind.TOP_APP_BAR,
        "LargeTopAppBar" to ComposeWidgetKind.TOP_APP_BAR,
        "Text" to ComposeWidgetKind.TEXT,
        "Button" to ComposeWidgetKind.BUTTON,
        "FilledTonalButton" to ComposeWidgetKind.BUTTON,
        "ElevatedButton" to ComposeWidgetKind.BUTTON,
        "ExtendedFloatingActionButton" to ComposeWidgetKind.BUTTON,
        "FloatingActionButton" to ComposeWidgetKind.BUTTON,
        "OutlinedButton" to ComposeWidgetKind.OUTLINED_BUTTON,
        "TextButton" to ComposeWidgetKind.OUTLINED_BUTTON,
        "OutlinedTextField" to ComposeWidgetKind.TEXT_FIELD,
        "TextField" to ComposeWidgetKind.TEXT_FIELD,
        "Spacer" to ComposeWidgetKind.SPACER,
        "Icon" to ComposeWidgetKind.ICON,
        "IconButton" to ComposeWidgetKind.ICON,
        "Image" to ComposeWidgetKind.IMAGE,
        "HorizontalDivider" to ComposeWidgetKind.HORIZONTAL_DIVIDER,
        "Divider" to ComposeWidgetKind.HORIZONTAL_DIVIDER
    )

    private val COLOR_HEX_REGEX = Regex("""Color\(\s*0x([0-9A-Fa-f]{6,8})\s*\)""")
    private val BG_COLOR_REGEX = Regex("""\.background\s*\(\s*Color\(\s*0x([0-9A-Fa-f]{6,8})\s*\)""")
    private val CONTAINER_COLOR_REGEX = Regex("""(?:containerColor|color)\s*=\s*Color\(\s*0x([0-9A-Fa-f]{6,8})\s*\)""")
    private val TEXT_COLOR_REGEX = Regex("""color\s*=\s*Color\(\s*0x([0-9A-Fa-f]{6,8})\s*\)""")
    private val PADDING_DP_REGEX = Regex("""\.padding\s*\([^)]*?(\d+)\s*\.dp""")
    private val HEIGHT_DP_REGEX = Regex("""\.height\s*\(\s*(\d+)\s*\.dp\s*\)""")
    private val SIZE_DP_REGEX = Regex("""\.size\s*\(\s*(\d+)\s*\.dp\s*\)""")
    private val TEXT_ARG_REGEX = Regex("""(?:text|label|placeholder)\s*=\s*"((?:\\.|[^"\\])*)"""")
    private val QUOTED_LITERAL_REGEX = Regex(""""((?:\\.|[^"\\])*)"""")
    private val ICON_NAME_REGEX = Regex("""Icons\.(?:AutoMirrored\.)?(?:Filled|Outlined|Rounded|Default)\.([A-Za-z0-9_]+)""")

    fun parse(
        kotlinSource: String,
        preferredComposableName: String? = null
    ): ComposeWireframeParseResult {
        if (kotlinSource.isBlank()) {
            return ComposeWireframeParseResult(
                warningMessage = "Active Kotlin file is empty."
            )
        }

        val safeSource = if (kotlinSource.length > MAX_SCAN_CHARS) {
            kotlinSource.substring(0, MAX_SCAN_CHARS)
        } else kotlinSource

        val composables = extractComposableBodies(safeSource)
        if (composables.isEmpty()) {
            return ComposeWireframeParseResult(
                warningMessage = "No @Composable function detected in this .kt file."
            )
        }

        val allNames = composables.map { it.first }
        val chosen = composables.firstOrNull { it.first == preferredComposableName }
            ?: composables.firstOrNull { it.first.endsWith("Preview", ignoreCase = true) }
            ?: composables.first()

        val state = ParseCounter()
        val nodes = parseBlock(
            block = chosen.second,
            depth = 0,
            counter = state
        )

        val warning = when {
            state.truncated -> "Preview capped at $MAX_NODES nodes / depth $MAX_DEPTH for fast offline rendering."
            nodes.isEmpty() -> "Found @Composable fun ${chosen.first}(), but no standard M3 layout widgets were detected."
            else -> null
        }

        return ComposeWireframeParseResult(
            selectedComposableName = chosen.first,
            allComposableNames = allNames,
            rootNodes = nodes,
            totalNodeCount = state.count,
            truncatedByGuard = state.truncated,
            warningMessage = warning
        )
    }

    private class ParseCounter(var count: Int = 0, var truncated: Boolean = false)

    private fun extractComposableBodies(source: String): List<Pair<String, String>> {
        val results = mutableListOf<Pair<String, String>>()
        val matches = COMPOSABLE_FUN_REGEX.findAll(source)
        for (m in matches) {
            val name = m.groupValues[1]
            val openParenIdx = m.range.last
            val closeParenIdx = findMatchingDelimiter(source, openParenIdx, '(', ')') ?: continue
            // Find opening '{' of function body after parameter list
            var idx = closeParenIdx + 1
            var braceIdx = -1
            var angleOrParen = 0
            while (idx < source.length && idx < closeParenIdx + 400) {
                val c = source[idx]
                when (c) {
                    '(', '<' -> angleOrParen++
                    ')', '>' -> if (angleOrParen > 0) angleOrParen--
                    '{' -> if (angleOrParen == 0) {
                        braceIdx = idx
                        break
                    }
                    '=' -> if (angleOrParen == 0) {
                        // Single-expression @Composable fun Foo() = Column { ... }
                        val endOfExpr = findSingleExpressionEnd(source, idx + 1)
                        results.add(name to source.substring(idx + 1, endOfExpr))
                        break
                    }
                }
                idx++
            }
            if (braceIdx >= 0) {
                val closeBrace = findMatchingDelimiter(source, braceIdx, '{', '}')
                    ?: (source.length - 1).coerceAtLeast(braceIdx)
                val body = if (closeBrace > braceIdx) source.substring(braceIdx + 1, closeBrace) else ""
                results.add(name to body)
            }
        }
        return results
    }

    private fun findSingleExpressionEnd(source: String, start: Int): Int {
        var i = start
        var depthParen = 0
        var depthBrace = 0
        var sawBrace = false
        while (i < source.length) {
            val c = source[i]
            if (c == '"') {
                i = skipStringLiteral(source, i)
                continue
            }
            when (c) {
                '(' -> depthParen++
                ')' -> if (depthParen > 0) depthParen--
                '{' -> {
                    depthBrace++
                    sawBrace = true
                }
                '}' -> {
                    if (depthBrace > 0) depthBrace--
                    if (sawBrace && depthBrace == 0 && depthParen == 0) return i + 1
                }
                '\n' -> if (!sawBrace && depthParen == 0 && depthBrace == 0 && i > start + 2) return i
            }
            i++
        }
        return source.length
    }

    private fun parseBlock(
        block: String,
        depth: Int,
        counter: ParseCounter
    ): List<ComposeWireframeNode> {
        if (depth >= MAX_DEPTH || counter.count >= MAX_NODES) {
            counter.truncated = true
            return emptyList()
        }

        val nodes = mutableListOf<ComposeWireframeNode>()
        var i = 0
        val n = block.length

        while (i < n) {
            if (counter.count >= MAX_NODES) {
                counter.truncated = true
                break
            }
            val c = block[i]
            // Skip comments & string literals cleanly
            if (c == '/' && i + 1 < n && block[i + 1] == '/') {
                val nl = block.indexOf('\n', i + 2)
                i = if (nl < 0) n else nl + 1
                continue
            }
            if (c == '/' && i + 1 < n && block[i + 1] == '*') {
                val end = block.indexOf("*/", i + 2)
                i = if (end < 0) n else end + 2
                continue
            }
            if (c == '"') {
                i = skipStringLiteral(block, i)
                continue
            }

            if (c.isUpperCase()) {
                val identStart = i
                var identEnd = i + 1
                while (identEnd < n && (block[identEnd].isLetterOrDigit() || block[identEnd] == '_')) {
                    identEnd++
                }
                val ident = block.substring(identStart, identEnd)
                val prevNonSpace = previousNonWhitespaceChar(block, identStart)
                val widgetKind = if (prevNonSpace != '.') WIDGET_MAP[ident] else null

                if (widgetKind != null) {
                    var scan = skipWhitespace(block, identEnd)
                    var argsContent = ""
                    if (scan < n && block[scan] == '(') {
                        val closeParen = findMatchingDelimiter(block, scan, '(', ')')
                        if (closeParen != null) {
                            argsContent = block.substring(scan + 1, closeParen)
                            scan = skipWhitespace(block, closeParen + 1)
                        } else {
                            // Unclosed paren: grab bounded slice and advance safely
                            argsContent = block.substring(scan + 1, minOf(n, scan + 240))
                            scan = n
                        }
                    }

                    var bodyContent: String? = null
                    if (scan < n && block[scan] == '{') {
                        val closeBrace = findMatchingDelimiter(block, scan, '{', '}')
                        if (closeBrace != null) {
                            bodyContent = block.substring(scan + 1, closeBrace)
                            scan = closeBrace + 1
                        } else {
                            bodyContent = block.substring(scan + 1)
                            scan = n
                        }
                    } else if (argsContent.isEmpty() && bodyContent == null) {
                        // Identifier was not a call (e.g. a type reference like `Surface`)
                        i = identEnd
                        continue
                    }

                    counter.count++
                    val nodeKey = "n_${counter.count}_${widgetKind.name}"

                    val children = mutableListOf<ComposeWireframeNode>()
                    // Also inspect lambda parameters inside args (e.g. TopAppBar(title = { Text(...) }), Scaffold(topBar = { ... }))
                    if (widgetKind == ComposeWidgetKind.SCAFFOLD || widgetKind == ComposeWidgetKind.TOP_APP_BAR ||
                        widgetKind == ComposeWidgetKind.TEXT_FIELD
                    ) {
                        if (argsContent.contains('{')) {
                            children.addAll(parseBlock(argsContent, depth + 1, counter))
                        }
                    }
                    if (!bodyContent.isNullOrBlank()) {
                        children.addAll(parseBlock(bodyContent, depth + 1, counter))
                    }

                    val parsedNode = buildNode(
                        nodeKey = nodeKey,
                        kind = widgetKind,
                        args = argsContent,
                        children = children
                    )
                    nodes.add(parsedNode)
                    i = scan
                    continue
                }
                i = identEnd
                continue
            }
            i++
        }
        return nodes
    }

    private fun buildNode(
        nodeKey: String,
        kind: ComposeWidgetKind,
        args: String,
        children: List<ComposeWireframeNode>
    ): ComposeWireframeNode {
        val bgHex = BG_COLOR_REGEX.find(args)?.groupValues?.getOrNull(1)
            ?: if (kind == ComposeWidgetKind.CARD || kind == ComposeWidgetKind.SURFACE) {
                CONTAINER_COLOR_REGEX.find(args)?.groupValues?.getOrNull(1)
            } else null

        val textHex = if (kind == ComposeWidgetKind.TEXT) {
            TEXT_COLOR_REGEX.find(args)?.groupValues?.getOrNull(1)
        } else null

        val paddingDp = PADDING_DP_REGEX.find(args)?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 48)
        val heightDp = HEIGHT_DP_REGEX.find(args)?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceIn(2, 320)
        val sizeDp = SIZE_DP_REGEX.find(args)?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceIn(8, 220)

        val label = when (kind) {
            ComposeWidgetKind.TEXT -> extractFirstStringLiteral(args) ?: "Text"
            ComposeWidgetKind.BUTTON, ComposeWidgetKind.OUTLINED_BUTTON ->
                extractFirstStringLiteral(args) ?: children.firstOrNull { it.kind == ComposeWidgetKind.TEXT }?.label
            ComposeWidgetKind.TEXT_FIELD ->
                extractFirstStringLiteral(args) ?: children.firstOrNull { it.kind == ComposeWidgetKind.TEXT }?.label ?: "Input"
            ComposeWidgetKind.TOP_APP_BAR ->
                extractFirstStringLiteral(args) ?: children.firstOrNull { it.kind == ComposeWidgetKind.TEXT }?.label ?: "TopAppBar"
            ComposeWidgetKind.ICON ->
                ICON_NAME_REGEX.find(args)?.groupValues?.getOrNull(1) ?: extractFirstStringLiteral(args) ?: "Icon"
            ComposeWidgetKind.IMAGE ->
                extractFirstStringLiteral(args) ?: "Image"
            else -> null
        }

        return ComposeWireframeNode(
            nodeKey = nodeKey,
            kind = kind,
            label = label,
            backgroundArgb = parseHexArgb(bgHex),
            textColorArgb = parseHexArgb(textHex),
            paddingDp = paddingDp,
            heightDp = heightDp,
            sizeDp = sizeDp,
            children = children
        )
    }

    private fun extractFirstStringLiteral(args: String): String? {
        val raw = TEXT_ARG_REGEX.find(args)?.groupValues?.getOrNull(1)
            ?: QUOTED_LITERAL_REGEX.find(args)?.groupValues?.getOrNull(1)
            ?: return null
        return unescapeKotlinString(raw).take(120)
    }

    private fun unescapeKotlinString(raw: String): String {
        return raw
            .replace("\\n", "\n")
            .replace("\\t", "  ")
            .replace("\\\"", "\"")
            .replace("\\\\", "\\")
    }

    private fun parseHexArgb(hex: String?): Long? {
        if (hex.isNullOrBlank()) return null
        val normalized = when (hex.length) {
            6 -> "FF$hex"
            8 -> hex
            else -> return null
        }
        return normalized.toLongOrNull(16)
    }

    private fun previousNonWhitespaceChar(text: String, beforeIndex: Int): Char? {
        var i = beforeIndex - 1
        while (i >= 0) {
            val c = text[i]
            if (!c.isWhitespace()) return c
            i--
        }
        return null
    }

    private fun skipWhitespace(text: String, start: Int): Int {
        var i = start
        while (i < text.length && text[i].isWhitespace()) i++
        return i
    }

    private fun skipStringLiteral(text: String, startQuote: Int): Int {
        val n = text.length
        // Triple-quoted raw string
        if (startQuote + 2 < n && text[startQuote + 1] == '"' && text[startQuote + 2] == '"') {
            val close = text.indexOf("\"\"\"", startQuote + 3)
            return if (close < 0) n else close + 3
        }
        var i = startQuote + 1
        while (i < n) {
            val c = text[i]
            if (c == '\\') {
                i += 2
                continue
            }
            if (c == '"') return i + 1
            i++
        }
        return n
    }

    private fun findMatchingDelimiter(text: String, openIndex: Int, openChar: Char, closeChar: Char): Int? {
        var depth = 0
        var i = openIndex
        val n = text.length
        while (i < n) {
            val c = text[i]
            if (c == '"') {
                i = skipStringLiteral(text, i)
                continue
            }
            if (c == '/' && i + 1 < n && text[i + 1] == '/') {
                val nl = text.indexOf('\n', i + 2)
                i = if (nl < 0) n else nl + 1
                continue
            }
            if (c == '/' && i + 1 < n && text[i + 1] == '*') {
                val end = text.indexOf("*/", i + 2)
                i = if (end < 0) n else end + 2
                continue
            }
            if (c == openChar) {
                depth++
            } else if (c == closeChar) {
                depth--
                if (depth == 0) return i
            }
            i++
        }
        return null
    }
}
