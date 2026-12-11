package com.example.patchforge.preview

import androidx.compose.runtime.Immutable
import org.w3c.dom.Element
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.File
import java.io.StringReader
import java.nio.charset.StandardCharsets
import javax.xml.parsers.DocumentBuilderFactory
import org.xml.sax.InputSource

@Immutable
data class XmlPreviewNode(
    val nodeKey: String,
    val tagName: String,
    val simpleTag: String,
    val androidId: String?,
    val layoutWidth: String,
    val layoutHeight: String,
    val orientation: String,
    val text: String?,
    val hint: String?,
    val textColorHex: String?,
    val backgroundColorHex: String?,
    val textSizeSp: Float?,
    val paddingDp: Float,
    val marginDp: Float,
    val checked: Boolean,
    val isSupported: Boolean,
    val children: List<XmlPreviewNode>
)

@Immutable
data class XmlPreviewParseResult(
    val root: XmlPreviewNode? = null,
    val errorMessage: String? = null,
    val unsupportedTags: List<String> = emptyList()
)

data class ProjectXmlResources(
    val strings: Map<String, String> = emptyMap(),
    val colors: Map<String, String> = emptyMap()
)

/**
 * Built-in Native Android XML Layout Parser for PatchForge IDE.
 * Uses `XmlPullParser` on Android runtime (with safe XXE-hardened DOM fallback on desktop JVM),
 * resolves `@string/` and `@color/` references from the active project's `res/values/`, and
 * gracefully reports malformed XML or unsupported custom views.
 */
object XmlLayoutPreviewParser {

    val SUPPORTED_SIMPLE_TAGS: Set<String> = setOf(
        "LinearLayout",
        "FrameLayout",
        "RelativeLayout",
        "ConstraintLayout",
        "ScrollView",
        "NestedScrollView",
        "CardView",
        "MaterialCardView",
        "TextView",
        "MaterialTextView",
        "Button",
        "MaterialButton",
        "EditText",
        "TextInputEditText",
        "ImageView",
        "CheckBox",
        "Switch",
        "SwitchCompat",
        "SwitchMaterial",
        "RecyclerView",
        "View",
        "Space"
    )

    private val STRING_ENTRY_REGEX = Regex("""<string\s+name="([^"]+)"[^>]*>(.*?)</string>""", RegexOption.DOT_MATCHES_ALL)
    private val COLOR_ENTRY_REGEX = Regex("""<color\s+name="([^"]+)"[^>]*>(.*?)</color>""", RegexOption.DOT_MATCHES_ALL)

    fun isLayoutXmlPath(relativePath: String?): Boolean {
        if (relativePath.isNullOrBlank()) return false
        val norm = relativePath.replace('\\', '/').lowercase()
        return norm.endsWith(".xml") && (norm.contains("/res/layout/") || norm.contains("/res/layout-"))
    }

    fun loadProjectResources(workspaceDir: File): ProjectXmlResources {
        val strings = LinkedHashMap<String, String>()
        val colors = LinkedHashMap<String, String>()
        val valuesDirs = listOf(
            File(workspaceDir, "app/src/main/res/values"),
            File(workspaceDir, "src/main/res/values")
        )
        for (dir in valuesDirs) {
            if (!dir.exists() || !dir.isDirectory) continue
            dir.listFiles()?.filter { it.isFile && it.name.endsWith(".xml") }?.forEach { file ->
                val text = runCatching { file.readText(StandardCharsets.UTF_8) }.getOrNull() ?: return@forEach
                STRING_ENTRY_REGEX.findAll(text).forEach { m ->
                    val name = m.groupValues[1]
                    val value = unescapeXmlEntities(m.groupValues[2].trim())
                    strings[name] = value
                }
                COLOR_ENTRY_REGEX.findAll(text).forEach { m ->
                    val name = m.groupValues[1]
                    val value = m.groupValues[2].trim()
                    if (value.startsWith("#")) colors[name] = value
                }
            }
        }
        return ProjectXmlResources(strings = strings, colors = colors)
    }

    fun parse(
        xmlContent: String,
        resources: ProjectXmlResources = ProjectXmlResources()
    ): XmlPreviewParseResult {
        val trimmed = xmlContent.trim()
        if (trimmed.isEmpty()) {
            return XmlPreviewParseResult(errorMessage = "Layout XML file is empty.")
        }
        // Reject DOCTYPE / external entity declarations to prevent XXE
        if (trimmed.contains("<!DOCTYPE", ignoreCase = true) || trimmed.contains("<!ENTITY", ignoreCase = true)) {
            return XmlPreviewParseResult(errorMessage = "External XML DOCTYPE/ENTITY declarations are blocked for safety.")
        }

        val pullFactory = runCatching {
            XmlPullParserFactory.newInstance().apply {
                isNamespaceAware = false
            }
        }.getOrNull()

        return if (pullFactory != null) {
            parseWithPullParser(pullFactory, trimmed, resources)
        } else {
            parseWithDomFallback(trimmed, resources)
        }
    }

    private fun parseWithPullParser(
        factory: XmlPullParserFactory,
        xmlContent: String,
        resources: ProjectXmlResources
    ): XmlPreviewParseResult {
        return try {
            val parser = factory.newPullParser()
            parser.setInput(StringReader(xmlContent))
            val unsupported = LinkedHashSet<String>()
            val stack = ArrayDeque<MutableNodeBuilder>()
            var rootBuilder: MutableNodeBuilder? = null
            var counter = 0

            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        val tag = parser.name.orEmpty()
                        val attrs = LinkedHashMap<String, String>()
                        for (i in 0 until parser.attributeCount) {
                            attrs[parser.getAttributeName(i)] = parser.getAttributeValue(i)
                        }
                        val builder = createNodeBuilder("n_${counter++}", tag, attrs, resources, unsupported)
                        if (stack.isEmpty()) {
                            rootBuilder = builder
                        } else {
                            stack.last().children.add(builder)
                        }
                        stack.addLast(builder)
                    }
                    XmlPullParser.END_TAG -> {
                        if (stack.isNotEmpty()) stack.removeLast()
                    }
                }
                eventType = parser.next()
            }

            val root = rootBuilder?.build()
            if (root == null) {
                XmlPreviewParseResult(errorMessage = "No root layout element found in XML.")
            } else {
                XmlPreviewParseResult(root = root, unsupportedTags = unsupported.toList())
            }
        } catch (e: Exception) {
            XmlPreviewParseResult(errorMessage = "Malformed XML: ${e.message ?: "Parse error"}")
        }
    }

    private fun parseWithDomFallback(
        xmlContent: String,
        resources: ProjectXmlResources
    ): XmlPreviewParseResult {
        return try {
            val dbf = DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = false
                runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
                runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
                runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
            }
            val doc = dbf.newDocumentBuilder().parse(InputSource(StringReader(xmlContent)))
            val rootEl = doc.documentElement
                ?: return XmlPreviewParseResult(errorMessage = "No root layout element found in XML.")

            val unsupported = LinkedHashSet<String>()
            var counter = 0

            fun walk(el: Element): XmlPreviewNode {
                val attrs = LinkedHashMap<String, String>()
                val map = el.attributes
                for (i in 0 until map.length) {
                    val item = map.item(i)
                    attrs[item.nodeName] = item.nodeValue
                }
                val builder = createNodeBuilder("n_${counter++}", el.tagName, attrs, resources, unsupported)
                val kids = el.childNodes
                for (i in 0 until kids.length) {
                    val child = kids.item(i)
                    if (child is Element) {
                        builder.builtChildren.add(walk(child))
                    }
                }
                return builder.build()
            }

            XmlPreviewParseResult(
                root = walk(rootEl),
                unsupportedTags = unsupported.toList()
            )
        } catch (e: Exception) {
            XmlPreviewParseResult(errorMessage = "Malformed XML: ${e.message ?: "Parse error"}")
        }
    }

    private class MutableNodeBuilder(
        val nodeKey: String,
        val tagName: String,
        val simpleTag: String,
        val androidId: String?,
        val layoutWidth: String,
        val layoutHeight: String,
        val orientation: String,
        val text: String?,
        val hint: String?,
        val textColorHex: String?,
        val backgroundColorHex: String?,
        val textSizeSp: Float?,
        val paddingDp: Float,
        val marginDp: Float,
        val checked: Boolean,
        val isSupported: Boolean
    ) {
        val children = ArrayList<MutableNodeBuilder>()
        val builtChildren = ArrayList<XmlPreviewNode>()

        fun build(): XmlPreviewNode {
            val finalChildren = if (builtChildren.isNotEmpty()) builtChildren else children.map { it.build() }
            return XmlPreviewNode(
                nodeKey = nodeKey,
                tagName = tagName,
                simpleTag = simpleTag,
                androidId = androidId,
                layoutWidth = layoutWidth,
                layoutHeight = layoutHeight,
                orientation = orientation,
                text = text,
                hint = hint,
                textColorHex = textColorHex,
                backgroundColorHex = backgroundColorHex,
                textSizeSp = textSizeSp,
                paddingDp = paddingDp,
                marginDp = marginDp,
                checked = checked,
                isSupported = isSupported,
                children = finalChildren
            )
        }
    }

    private fun createNodeBuilder(
        nodeKey: String,
        tagName: String,
        attrs: Map<String, String>,
        resources: ProjectXmlResources,
        unsupportedOut: MutableSet<String>
    ): MutableNodeBuilder {
        val simpleTag = tagName.substringAfterLast('.')
        val supported = simpleTag in SUPPORTED_SIMPLE_TAGS
        if (!supported) {
            unsupportedOut.add(tagName)
        }
        fun attr(name: String): String? =
            attrs["android:$name"] ?: attrs["app:$name"] ?: attrs["tools:$name"] ?: attrs[name]

        val rawId = attr("id")?.substringAfterLast('/')
        val width = attr("layout_width") ?: "wrap_content"
        val height = attr("layout_height") ?: "wrap_content"
        val orientation = attr("orientation") ?: "vertical"
        val text = resolveString(attr("text"), resources)
        val hint = resolveString(attr("hint"), resources)
        val textColor = resolveColor(attr("textColor"), resources)
        val bgColor = resolveColor(attr("background") ?: attr("cardBackgroundColor"), resources)
        val textSize = parseDimension(attr("textSize"))
        val padding = parseDimension(attr("padding")) ?: 0f
        val margin = parseDimension(attr("layout_margin")) ?: 0f
        val checked = attr("checked").equals("true", ignoreCase = true)

        return MutableNodeBuilder(
            nodeKey = nodeKey,
            tagName = tagName,
            simpleTag = simpleTag,
            androidId = rawId,
            layoutWidth = width,
            layoutHeight = height,
            orientation = orientation,
            text = text,
            hint = hint,
            textColorHex = textColor,
            backgroundColorHex = bgColor,
            textSizeSp = textSize,
            paddingDp = padding,
            marginDp = margin,
            checked = checked,
            isSupported = supported
        )
    }

    private fun resolveString(raw: String?, resources: ProjectXmlResources): String? {
        if (raw == null) return null
        if (raw.startsWith("@string/")) {
            val key = raw.removePrefix("@string/")
            return resources.strings[key] ?: raw
        }
        return raw
    }

    private fun resolveColor(raw: String?, resources: ProjectXmlResources): String? {
        if (raw == null) return null
        if (raw.startsWith("@color/")) {
            val key = raw.removePrefix("@color/")
            return resources.colors[key]
        }
        return if (raw.startsWith("#") && (raw.length == 7 || raw.length == 9)) raw else null
    }

    private fun parseDimension(raw: String?): Float? {
        if (raw.isNullOrBlank()) return null
        val num = raw.trim().removeSuffix("dp").removeSuffix("dip").removeSuffix("sp").removeSuffix("px")
        return num.toFloatOrNull()
    }

    private fun unescapeXmlEntities(value: String): String {
        return value
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
    }
}
