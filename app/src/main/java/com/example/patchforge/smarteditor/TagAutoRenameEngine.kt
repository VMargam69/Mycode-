package com.example.patchforge.smarteditor

/**
 * Pure-Kotlin Paired XML / HTML Tag Auto-Rename Engine.
 *
 * Locates the matching opening/closing tag pair around a cursor offset while:
 * - Correctly handling nested tags of the same name (`<div><div></div></div>`).
 * - Strictly skipping self-closing tags (`<ImageView />`) and HTML void tags
 *   (`br`, `img`, `input`, `meta`, `link`, `hr`, etc.).
 * - Supporting Android qualified XML tags (`androidx.constraintlayout.widget.ConstraintLayout`).
 * - Returning an atomic dual-tag rename result ready for `AtomicUndoManager`.
 */
object TagAutoRenameEngine {

    val HTML_VOID_TAGS: Set<String> = setOf(
        "area", "base", "br", "col", "embed", "hr", "img", "input",
        "link", "meta", "param", "source", "track", "wbr"
    )

    private val VALID_TAG_NAME_REGEX = Regex("^[A-Za-z_][A-Za-z0-9._:-]*$")
    private val TAG_SCAN_REGEX = Regex("<(/?)([A-Za-z_][A-Za-z0-9._:-]*)([^<>]*?)(/?)>")

    data class TagSpan(
        val tagName: String,
        val nameStart: Int,
        val nameEnd: Int,
        val isClosing: Boolean,
        val isSelfClosing: Boolean
    )

    data class PairedTagMatch(
        val tagName: String,
        val openNameRange: IntRange,
        val closeNameRange: IntRange
    )

    data class TagRenameResult(
        val oldTagName: String,
        val newTagName: String,
        val updatedContent: String
    )

    fun isValidTagName(name: String): Boolean = VALID_TAG_NAME_REGEX.matches(name.trim())

    /**
     * Finds the paired opening and closing tag enclosing or touching [cursorOffset].
     * Returns `null` for self-closing tags, HTML void tags, or unmatched tags.
     */
    fun findPairedTagAtCursor(content: String, cursorOffset: Int): PairedTagMatch? {
        if (content.isEmpty()) return null
        val clamped = cursorOffset.coerceIn(0, content.length)

        val tags = scanTags(content)
        if (tags.isEmpty()) return null

        // Pair tags using a stack
        val stack = ArrayDeque<TagSpan>()
        val pairs = mutableListOf<PairedTagMatch>()

        for (tag in tags) {
            if (tag.isSelfClosing || (!tag.isClosing && tag.tagName.lowercase() in HTML_VOID_TAGS)) {
                continue
            }
            if (!tag.isClosing) {
                stack.addLast(tag)
            } else {
                // Find nearest matching open tag on stack
                var matchedOpen: TagSpan? = null
                val temp = ArrayDeque<TagSpan>()
                while (stack.isNotEmpty()) {
                    val top = stack.removeLast()
                    if (top.tagName == tag.tagName) {
                        matchedOpen = top
                        break
                    } else {
                        temp.addLast(top)
                    }
                }
                if (matchedOpen != null) {
                    pairs.add(
                        PairedTagMatch(
                            tagName = matchedOpen.tagName,
                            openNameRange = matchedOpen.nameStart until matchedOpen.nameEnd,
                            closeNameRange = tag.nameStart until tag.nameEnd
                        )
                    )
                } else {
                    // Restore stack if no matching opener existed
                    while (temp.isNotEmpty()) stack.addLast(temp.removeLast())
                }
            }
        }

        // 1. Direct hit when cursor is on opening or closing tag name (inclusive of end boundary)
        pairs.firstOrNull { pair ->
            clamped in pair.openNameRange.first..(pair.openNameRange.last + 1) ||
                clamped in pair.closeNameRange.first..(pair.closeNameRange.last + 1)
        }?.let { return it }

        // 2. Fallback: innermost enclosing paired tag containing cursorOffset
        return pairs
            .filter { clamped >= it.openNameRange.first && clamped <= it.closeNameRange.last + 1 }
            .minByOrNull { it.closeNameRange.last - it.openNameRange.first }
    }

    /**
     * Atomically renames both the opening and closing tags matched at [cursorOffset].
     */
    fun renamePairedTag(
        content: String,
        cursorOffset: Int,
        newTagNameRaw: String
    ): TagRenameResult? {
        val newTagName = newTagNameRaw.trim()
        if (!isValidTagName(newTagName)) return null

        val match = findPairedTagAtCursor(content, cursorOffset) ?: return null
        if (match.tagName == newTagName) {
            return TagRenameResult(match.tagName, newTagName, content)
        }

        // Replace closing tag first (higher index) so opening tag indices remain valid!
        val afterClose = content.substring(0, match.closeNameRange.first) +
            newTagName +
            content.substring(match.closeNameRange.last + 1)

        val updated = afterClose.substring(0, match.openNameRange.first) +
            newTagName +
            afterClose.substring(match.openNameRange.last + 1)

        return TagRenameResult(
            oldTagName = match.tagName,
            newTagName = newTagName,
            updatedContent = updated
        )
    }

    private fun scanTags(content: String): List<TagSpan> {
        val result = mutableListOf<TagSpan>()
        for (m in TAG_SCAN_REGEX.findAll(content)) {
            val isClosing = m.groupValues[1] == "/"
            val tagName = m.groupValues[2]
            val trailingSlash = m.groupValues[4] == "/"
            val nameGroup = m.groups[2] ?: continue
            result.add(
                TagSpan(
                    tagName = tagName,
                    nameStart = nameGroup.range.first,
                    nameEnd = nameGroup.range.last + 1,
                    isClosing = isClosing,
                    isSelfClosing = !isClosing && trailingSlash
                )
            )
        }
        return result
    }
}
