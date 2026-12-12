package com.example.patchforge.svg

import androidx.compose.runtime.Immutable
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.InputSource
import java.io.StringReader
import java.util.Locale
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory

@Immutable
data class SvgNode(
    val id: String,
    val tagName: String,
    val attributes: Map<String, String>,
    val children: List<SvgNode>,
    val depth: Int
)

@Immutable
data class SvgDocument(
    val width: Float,
    val height: Float,
    val viewBoxMinX: Float,
    val viewBoxMinY: Float,
    val viewBoxWidth: Float,
    val viewBoxHeight: Float,
    val root: SvgNode,
    val rawXml: String
) {
    fun flattenNodes(): List<SvgNode> {
        val out = ArrayList<SvgNode>()
        fun visit(node: SvgNode) {
            out.add(node)
            node.children.forEach(::visit)
        }
        visit(root)
        return out
    }
}

/**
 * Pure-Kotlin, XXE-hardened SVG Parser, Attribute Editor, and Android Vector Drawable Converter.
 * Supports `<svg>`, `<g>`, `<path>`, `<circle>`, and `<rect>` elements with 100% offline execution.
 */
object SvgToVectorConverter {

    private val SUPPORTED_TAGS = setOf("svg", "g", "path", "circle", "rect")
    private val DOCTYPE_OR_ENTITY_REGEX = Regex("""(?i)<!\s*(?:DOCTYPE|ENTITY)\b""")
    private val TRANSLATE_REGEX = Regex("""translate\(\s*([+-]?\d*\.?\d+)(?:[\s,]+([+-]?\d*\.?\d+))?\s*\)""")
    private val SCALE_REGEX = Regex("""scale\(\s*([+-]?\d*\.?\d+)(?:[\s,]+([+-]?\d*\.?\d+))?\s*\)""")
    private val ROTATE_REGEX = Regex("""rotate\(\s*([+-]?\d*\.?\d+)(?:[\s,]+([+-]?\d*\.?\d+)[\s,]+([+-]?\d*\.?\d+))?\s*\)""")

    private val NAMED_COLORS = mapOf(
        "black" to "#000000",
        "white" to "#FFFFFF",
        "red" to "#EF4444",
        "green" to "#10B981",
        "blue" to "#3B82F6",
        "indigo" to "#6366F1",
        "amber" to "#F59E0B",
        "yellow" to "#EAB308",
        "cyan" to "#06B6D4",
        "gray" to "#64748B",
        "grey" to "#64748B",
        "orange" to "#F97316",
        "purple" to "#A855F7",
        "pink" to "#EC4899",
        "transparent" to "#00000000"
    )

    val SAMPLE_PATCHFORGE_SVG: String = """
        <svg xmlns="http://www.w3.org/2000/svg" width="96" height="96" viewBox="0 0 96 96">
          <rect x="6" y="6" width="84" height="84" rx="20" fill="#131926" stroke="#6366F1" stroke-width="3" />
          <g fill="#6366F1" opacity="1">
            <circle cx="48" cy="48" r="24" fill="#1A2233" stroke="#10B981" stroke-width="3" />
            <path d="M36 48 L45 57 L62 38" fill="none" stroke="#10B981" stroke-width="5" />
          </g>
        </svg>
    """.trimIndent()

    /**
     * Sanitizes any filename into a strictly aapt2-compliant Android drawable resource name
     * (`[a-z0-9_]+`, always prefixed with `ic_`).
     */
    fun sanitizeDrawableResourceName(rawName: String): String {
        val base = rawName.trim()
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .substringBeforeLast('.')
            .lowercase(Locale.US)
            .replace(Regex("""[^a-z0-9]+"""), "_")
            .trim('_')
            .ifBlank { "vector_asset" }
        val prefixed = if (base.startsWith("ic_")) base else "ic_$base"
        return prefixed.take(48).trimEnd('_').ifBlank { "ic_vector_asset" }
    }

    /**
     * Parses SVG XML safely with XXE & external DTD/entity resolution completely disabled.
     */
    fun parseSvg(xmlText: String): Result<SvgDocument> {
        val trimmed = xmlText.trim()
        if (trimmed.isBlank()) {
            return Result.failure(IllegalArgumentException("SVG input is empty."))
        }
        if (DOCTYPE_OR_ENTITY_REGEX.containsMatchIn(trimmed)) {
            return Result.failure(SecurityException("Blocked unsafe XML DOCTYPE/ENTITY declaration (XXE protection)."))
        }

        return runCatching {
            val factory = DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = false
                isXIncludeAware = false
                isExpandEntityReferences = false
                runCatching { setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true) }
                setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
                setFeature("http://xml.org/sax/features/external-general-entities", false)
                setFeature("http://xml.org/sax/features/external-parameter-entities", false)
                setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false)
            }
            val builder = factory.newDocumentBuilder()
            val doc = builder.parse(InputSource(StringReader(trimmed)))
            val rootElem = doc.documentElement
                ?: throw IllegalArgumentException("Missing root <svg> element.")
            if (!rootElem.tagName.substringAfter(':').equals("svg", ignoreCase = true)) {
                throw IllegalArgumentException("Root element must be <svg>, found <${rootElem.tagName}>.")
            }

            var idCounter = 0
            fun buildNode(elem: Element, depth: Int): SvgNode? {
                val localTag = elem.tagName.substringAfter(':').lowercase(Locale.US)
                if (localTag !in SUPPORTED_TAGS) return null
                val attrs = LinkedHashMap<String, String>()
                val attrMap = elem.attributes
                for (i in 0 until attrMap.length) {
                    val a = attrMap.item(i)
                    attrs[a.nodeName] = a.nodeValue
                }
                val children = ArrayList<SvgNode>()
                val childNodes = elem.childNodes
                for (i in 0 until childNodes.length) {
                    val child = childNodes.item(i)
                    if (child.nodeType == Node.ELEMENT_NODE) {
                        buildNode(child as Element, depth + 1)?.let(children::add)
                    }
                }
                val nodeId = "n_${idCounter++}_$localTag"
                return SvgNode(
                    id = nodeId,
                    tagName = localTag,
                    attributes = attrs,
                    children = children,
                    depth = depth
                )
            }

            val rootNode = buildNode(rootElem, 0)
                ?: throw IllegalArgumentException("Failed to parse <svg> root.")
            val metrics = parseSvgDimensions(rootNode.attributes)
            SvgDocument(
                width = metrics.width,
                height = metrics.height,
                viewBoxMinX = metrics.vbMinX,
                viewBoxMinY = metrics.vbMinY,
                viewBoxWidth = metrics.vbWidth,
                viewBoxHeight = metrics.vbHeight,
                root = rootNode,
                rawXml = trimmed
            )
        }
    }

    /**
     * Updates a single attribute on [nodeId] and regenerates a fresh serialized [SvgDocument].
     */
    fun updateNodeAttribute(
        document: SvgDocument,
        nodeId: String,
        attrName: String,
        attrValue: String
    ): SvgDocument {
        fun rewrite(node: SvgNode): SvgNode {
            val updatedAttrs = if (node.id == nodeId) {
                LinkedHashMap(node.attributes).apply {
                    if (attrValue.isBlank()) remove(attrName) else put(attrName, attrValue.trim())
                }
            } else {
                node.attributes
            }
            return node.copy(
                attributes = updatedAttrs,
                children = node.children.map(::rewrite)
            )
        }
        val updatedRoot = rewrite(document.root)
        val metrics = parseSvgDimensions(updatedRoot.attributes)
        val updatedDoc = document.copy(
            width = metrics.width,
            height = metrics.height,
            viewBoxMinX = metrics.vbMinX,
            viewBoxMinY = metrics.vbMinY,
            viewBoxWidth = metrics.vbWidth,
            viewBoxHeight = metrics.vbHeight,
            root = updatedRoot
        )
        return updatedDoc.copy(rawXml = serializeSvg(updatedDoc))
    }

    fun serializeSvg(document: SvgDocument): String {
        val sb = StringBuilder()
        fun writeNode(node: SvgNode, indent: Int) {
            val pad = "  ".repeat(indent)
            sb.append(pad).append('<').append(node.tagName)
            for ((k, v) in node.attributes) {
                sb.append(' ').append(k).append("=\"").append(escapeXmlAttr(v)).append('"')
            }
            if (node.children.isEmpty()) {
                sb.append(" />\n")
            } else {
                sb.append(">\n")
                node.children.forEach { writeNode(it, indent + 1) }
                sb.append(pad).append("</").append(node.tagName).append(">\n")
            }
        }
        writeNode(document.root, 0)
        return sb.toString().trimEnd()
    }

    /**
     * Converts an SVG string (including `<g>`, `<path>`, `<circle>`, `<rect>`) into a clean
     * Android Vector Drawable (`<vector xmlns:android="...">`) XML file.
     */
    fun convertSvgToVectorDrawable(xmlText: String): Result<String> {
        return parseSvg(xmlText).map { doc ->
            convertDocumentToVectorDrawable(doc)
        }
    }

    fun convertDocumentToVectorDrawable(doc: SvgDocument): String {
        val sb = StringBuilder()
        sb.appendLine("""<?xml version="1.0" encoding="utf-8"?>""")
        sb.appendLine("""<vector xmlns:android="http://schemas.android.com/apk/res/android"""")
        sb.appendLine("""    android:width="${formatNumber(doc.width)}dp"""")
        sb.appendLine("""    android:height="${formatNumber(doc.height)}dp"""")
        sb.appendLine("""    android:viewportWidth="${formatNumber(doc.viewBoxWidth)}"""")
        sb.appendLine("""    android:viewportHeight="${formatNumber(doc.viewBoxHeight)}">""")

        val rootStyle = InheritedStyle.fromAttributes(doc.root.attributes, InheritedStyle())
        val needsViewBoxTranslate = doc.viewBoxMinX != 0f || doc.viewBoxMinY != 0f
        val baseIndent = if (needsViewBoxTranslate) 2 else 1

        if (needsViewBoxTranslate) {
            sb.appendLine("""    <group""")
            sb.appendLine("""        android:translateX="${formatNumber(-doc.viewBoxMinX)}"""")
            sb.appendLine("""        android:translateY="${formatNumber(-doc.viewBoxMinY)}">""")
        }

        doc.root.children.forEach { child ->
            emitVectorNode(sb, child, rootStyle, baseIndent)
        }

        if (needsViewBoxTranslate) {
            sb.appendLine("""    </group>""")
        }
        sb.appendLine("</vector>")
        return sb.toString()
    }

    private data class InheritedStyle(
        val fill: String? = "#000000",
        val stroke: String? = null,
        val strokeWidth: Float? = null,
        val opacity: Float = 1f,
        val fillOpacity: Float = 1f,
        val strokeOpacity: Float = 1f
    ) {
        companion object {
            fun fromAttributes(attrs: Map<String, String>, parent: InheritedStyle): InheritedStyle {
                val styleMap = parseInlineStyle(attrs["style"])
                fun attr(key: String): String? = attrs[key]?.trim()?.ifEmpty { null }
                    ?: styleMap[key]?.trim()?.ifEmpty { null }

                val rawFill = attr("fill")
                val fill = when {
                    rawFill == null -> parent.fill
                    rawFill.equals("none", ignoreCase = true) -> null
                    else -> normalizeSvgColor(rawFill) ?: parent.fill
                }

                val rawStroke = attr("stroke")
                val stroke = when {
                    rawStroke == null -> parent.stroke
                    rawStroke.equals("none", ignoreCase = true) -> null
                    else -> normalizeSvgColor(rawStroke) ?: parent.stroke
                }

                val strokeWidth = attr("stroke-width")?.let(::parseFloatLen) ?: parent.strokeWidth
                val opacity = (attr("opacity")?.toFloatOrNull()?.coerceIn(0f, 1f) ?: 1f) * parent.opacity
                val fillOp = (attr("fill-opacity")?.toFloatOrNull()?.coerceIn(0f, 1f) ?: 1f) * parent.fillOpacity
                val strokeOp = (attr("stroke-opacity")?.toFloatOrNull()?.coerceIn(0f, 1f) ?: 1f) * parent.strokeOpacity

                return InheritedStyle(
                    fill = fill,
                    stroke = stroke,
                    strokeWidth = strokeWidth,
                    opacity = opacity.coerceIn(0f, 1f),
                    fillOpacity = fillOp.coerceIn(0f, 1f),
                    strokeOpacity = strokeOp.coerceIn(0f, 1f)
                )
            }
        }
    }

    private fun emitVectorNode(
        sb: StringBuilder,
        node: SvgNode,
        parentStyle: InheritedStyle,
        indentLevel: Int
    ) {
        val pad = "    ".repeat(indentLevel)
        val merged = InheritedStyle.fromAttributes(node.attributes, parentStyle)
        when (node.tagName) {
            "g" -> {
                val transformAttrs = parseTransformAttributes(node.attributes["transform"])
                val nameAttr = node.attributes["id"]?.takeIf { it.isNotBlank() }
                if (transformAttrs.isNotEmpty() || nameAttr != null) {
                    sb.append(pad).append("<group")
                    if (nameAttr != null) {
                        sb.append("\n").append(pad).append("""    android:name="${escapeXmlAttr(nameAttr)}"""")
                    }
                    transformAttrs.forEach { (k, v) ->
                        sb.append("\n").append(pad).append("""    android:$k="$v"""")
                    }
                    sb.appendLine(">")
                    node.children.forEach { emitVectorNode(sb, it, merged, indentLevel + 1) }
                    sb.append(pad).appendLine("</group>")
                } else {
                    node.children.forEach { emitVectorNode(sb, it, merged, indentLevel) }
                }
            }
            "path" -> {
                val d = node.attributes["d"]?.trim().orEmpty()
                if (d.isNotEmpty()) {
                    emitVectorPath(sb, d, merged, node.attributes["fill-rule"], pad)
                }
            }
            "circle" -> {
                val cx = parseFloatLen(node.attributes["cx"]) ?: 0f
                val cy = parseFloatLen(node.attributes["cy"]) ?: 0f
                val r = parseFloatLen(node.attributes["r"]) ?: 0f
                if (r > 0f) {
                    val pathData = circleToPathData(cx, cy, r)
                    emitVectorPath(sb, pathData, merged, null, pad)
                }
            }
            "rect" -> {
                val x = parseFloatLen(node.attributes["x"]) ?: 0f
                val y = parseFloatLen(node.attributes["y"]) ?: 0f
                val w = parseFloatLen(node.attributes["width"]) ?: 0f
                val h = parseFloatLen(node.attributes["height"]) ?: 0f
                val rx = parseFloatLen(node.attributes["rx"]) ?: parseFloatLen(node.attributes["ry"]) ?: 0f
                val ry = parseFloatLen(node.attributes["ry"]) ?: rx
                if (w > 0f && h > 0f) {
                    val pathData = rectToPathData(x, y, w, h, rx, ry)
                    emitVectorPath(sb, pathData, merged, null, pad)
                }
            }
        }
    }

    private fun emitVectorPath(
        sb: StringBuilder,
        pathData: String,
        style: InheritedStyle,
        fillRule: String?,
        pad: String
    ) {
        sb.append(pad).appendLine("<path")
        sb.append(pad).appendLine("""    android:pathData="${escapeXmlAttr(pathData)}"""")
        if (style.fill != null) {
            sb.append(pad).appendLine("""    android:fillColor="${style.fill}"""")
            val effFillAlpha = (style.opacity * style.fillOpacity).coerceIn(0f, 1f)
            if (effFillAlpha < 0.999f) {
                sb.append(pad).appendLine("""    android:fillAlpha="${formatNumber(effFillAlpha)}"""")
            }
        }
        if (fillRule.equals("evenodd", ignoreCase = true)) {
            sb.append(pad).appendLine("""    android:fillType="evenOdd"""")
        }
        if (style.stroke != null) {
            sb.append(pad).appendLine("""    android:strokeColor="${style.stroke}"""")
            sb.append(pad).appendLine("""    android:strokeWidth="${formatNumber(style.strokeWidth ?: 1f)}"""")
            val effStrokeAlpha = (style.opacity * style.strokeOpacity).coerceIn(0f, 1f)
            if (effStrokeAlpha < 0.999f) {
                sb.append(pad).appendLine("""    android:strokeAlpha="${formatNumber(effStrokeAlpha)}"""")
            }
        }
        sb.append(pad).appendLine("    android:strokeLineCap=\"round\"")
        sb.append(pad).appendLine("    android:strokeLineJoin=\"round\" />")
    }

    fun circleToPathData(cx: Float, cy: Float, r: Float): String {
        val startX = formatNumber(cx - r)
        val cyStr = formatNumber(cy)
        val rStr = formatNumber(r)
        val diamStr = formatNumber(r * 2f)
        return "M$startX,$cyStr a$rStr,$rStr 0 1,0 $diamStr,0 a$rStr,$rStr 0 1,0 -$diamStr,0 Z"
    }

    fun rectToPathData(x: Float, y: Float, w: Float, h: Float, rxRaw: Float, ryRaw: Float): String {
        val rx = rxRaw.coerceIn(0f, w / 2f)
        val ry = ryRaw.coerceIn(0f, h / 2f)
        if (rx <= 0.001f || ry <= 0.001f) {
            return "M${formatNumber(x)},${formatNumber(y)} h${formatNumber(w)} v${formatNumber(h)} h-${formatNumber(w)} Z"
        }
        val right = x + w
        val bottom = y + h
        val rxS = formatNumber(rx)
        val ryS = formatNumber(ry)
        return buildString {
            append("M${formatNumber(x + rx)},${formatNumber(y)} ")
            append("L${formatNumber(right - rx)},${formatNumber(y)} ")
            append("A$rxS,$ryS 0 0,1 ${formatNumber(right)},${formatNumber(y + ry)} ")
            append("L${formatNumber(right)},${formatNumber(bottom - ry)} ")
            append("A$rxS,$ryS 0 0,1 ${formatNumber(right - rx)},${formatNumber(bottom)} ")
            append("L${formatNumber(x + rx)},${formatNumber(bottom)} ")
            append("A$rxS,$ryS 0 0,1 ${formatNumber(x)},${formatNumber(bottom - ry)} ")
            append("L${formatNumber(x)},${formatNumber(y + ry)} ")
            append("A$rxS,$ryS 0 0,1 ${formatNumber(x + rx)},${formatNumber(y)} Z")
        }
    }

    private fun parseTransformAttributes(transform: String?): List<Pair<String, String>> {
        if (transform.isNullOrBlank()) return emptyList()
        val out = ArrayList<Pair<String, String>>()
        TRANSLATE_REGEX.find(transform)?.let { m ->
            val tx = m.groupValues[1].toFloatOrNull() ?: 0f
            val ty = m.groupValues[2].toFloatOrNull() ?: 0f
            out.add("translateX" to formatNumber(tx))
            out.add("translateY" to formatNumber(ty))
        }
        SCALE_REGEX.find(transform)?.let { m ->
            val sx = m.groupValues[1].toFloatOrNull() ?: 1f
            val sy = m.groupValues[2].toFloatOrNull() ?: sx
            out.add("scaleX" to formatNumber(sx))
            out.add("scaleY" to formatNumber(sy))
        }
        ROTATE_REGEX.find(transform)?.let { m ->
            val deg = m.groupValues[1].toFloatOrNull() ?: 0f
            out.add("rotation" to formatNumber(deg))
            m.groupValues[2].toFloatOrNull()?.let { out.add("pivotX" to formatNumber(it)) }
            m.groupValues[3].toFloatOrNull()?.let { out.add("pivotY" to formatNumber(it)) }
        }
        return out
    }

    private data class SvgMetrics(
        val width: Float,
        val height: Float,
        val vbMinX: Float,
        val vbMinY: Float,
        val vbWidth: Float,
        val vbHeight: Float
    )

    private fun parseSvgDimensions(attrs: Map<String, String>): SvgMetrics {
        val vbParts = attrs["viewBox"]
            ?.trim()
            ?.split(Regex("""[\s,]+"""))
            ?.mapNotNull { it.toFloatOrNull() }
            ?.takeIf { it.size == 4 }

        val wAttr = parseFloatLen(attrs["width"])
        val hAttr = parseFloatLen(attrs["height"])

        val vbMinX = vbParts?.get(0) ?: 0f
        val vbMinY = vbParts?.get(1) ?: 0f
        val vbWidth = (vbParts?.get(2) ?: wAttr ?: 24f).coerceAtLeast(1f)
        val vbHeight = (vbParts?.get(3) ?: hAttr ?: 24f).coerceAtLeast(1f)
        val width = (wAttr ?: vbWidth).coerceAtLeast(1f)
        val height = (hAttr ?: vbHeight).coerceAtLeast(1f)
        return SvgMetrics(width, height, vbMinX, vbMinY, vbWidth, vbHeight)
    }

    internal fun parseInlineStyle(style: String?): Map<String, String> {
        if (style.isNullOrBlank()) return emptyMap()
        val map = LinkedHashMap<String, String>()
        style.split(';').forEach { entry ->
            val idx = entry.indexOf(':')
            if (idx > 0) {
                val k = entry.substring(0, idx).trim().lowercase(Locale.US)
                val v = entry.substring(idx + 1).trim()
                if (k.isNotEmpty() && v.isNotEmpty()) map[k] = v
            }
        }
        return map
    }

    internal fun normalizeSvgColor(raw: String?): String? {
        val clean = raw?.trim()?.lowercase(Locale.US) ?: return null
        if (clean.isEmpty() || clean == "none") return null
        NAMED_COLORS[clean]?.let { return it }
        if (clean.startsWith("#")) {
            val hex = clean.removePrefix("#")
            if (hex.length == 3 && hex.all { it in '0'..'9' || it in 'a'..'f' }) {
                val r = hex[0]; val g = hex[1]; val b = hex[2]
                return "#$r$r$g$g$b$b".uppercase(Locale.US)
            }
            if ((hex.length == 6 || hex.length == 8) && hex.all { it in '0'..'9' || it in 'a'..'f' }) {
                return "#${hex.uppercase(Locale.US)}"
            }
        }
        return null
    }

    internal fun parseFloatLen(raw: String?): Float? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw.trim().replace(Regex("""(px|dp|pt|sp|em|rem|%)$""", RegexOption.IGNORE_CASE), "")
        return cleaned.toFloatOrNull()
    }

    private fun formatNumber(value: Float): String {
        val rounded = kotlin.math.round(value * 1000f) / 1000f
        return if (rounded == rounded.toInt().toFloat()) {
            rounded.toInt().toString()
        } else {
            String.format(Locale.US, "%.3f", rounded).trimEnd('0').trimEnd('.')
        }
    }

    private fun escapeXmlAttr(raw: String): String = raw
        .replace("&", "&amp;")
        .replace("\"", "&quot;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
}
