package com.example.patchforge.smarteditor

import androidx.compose.runtime.Immutable

enum class ColorTokenFormat {
    HEX_RGB,      // #RRGGBB
    HEX_ARGB,     // #AARRGGBB
    COMPOSE_COLOR // Color(0xAARRGGBB)
}

@Immutable
data class RainbowBracketToken(
    val offset: Int,
    val char: Char,
    val depth: Int,
    val colorArgb: Long,
    val isMatched: Boolean
)

@Immutable
data class RainbowBracketAnalysis(
    val tokens: List<RainbowBracketToken> = emptyList(),
    val unmatchedCount: Int = 0,
    val maxDepth: Int = 0,
    val cursorDepth: Int = 0,
    val activeBracketColorArgb: Long = 0xFF818CF8L,
    val bypassedForPerformance: Boolean = false
)

@Immutable
data class DetectedColorChip(
    val token: String,
    val startIndex: Int,
    val endIndex: Int,
    val argb: Long,
    val format: ColorTokenFormat
)

/**
 * Stage 12 Pure-Kotlin Editor Smart Extras Engine:
 * 1) Rainbow Brackets depth matcher skipping string literals and `//` / `/* */` comments.
 * 2) Inline Color Chip extractor for `#RRGGBB`, `#AARRGGBB`, and `Color(0xAARRGGBB)` literals.
 * Both features automatically bypass when `largeFileFastMode` is enabled or file exceeds 5,000 lines.
 */
object EditorSmartExtrasEngine {

    const val PERFORMANCE_LINE_LIMIT = 5_000
    const val MAX_COLOR_CHIPS = 24

    // 4 Deep Obsidian accessible rainbow bracket accent colors (Indigo, Emerald, Amber, Sky Cyan)
    val RAINBOW_PALETTE: List<Long> = listOf(
        0xFF818CF8L, // Depth 0: Electric Indigo Light
        0xFF34D399L, // Depth 1: Emerald Glow
        0xFFFBBF24L, // Depth 2: Warm Amber
        0xFF38BDF8L  // Depth 3: Sky Cyan
    )

    const val UNMATCHED_BRACKET_COLOR: Long = 0xFFF43F5EL

    private val COLOR_LITERAL_REGEX = Regex(
        """Color\(\s*0[xX]([0-9A-Fa-f]{8})\s*\)|#([0-9A-Fa-f]{8}|[0-9A-Fa-f]{6})\b"""
    )

    fun colorForDepth(depth: Int): Long {
        val safeDepth = if (depth < 0) 0 else depth
        return RAINBOW_PALETTE[safeDepth % RAINBOW_PALETTE.size]
    }

    fun countLinesFast(content: String): Int {
        if (content.isEmpty()) return 1
        var lines = 1
        for (i in content.indices) {
            if (content[i] == '\n') lines++
        }
        return lines
    }

    /**
     * Scans `()`, `{}`, and `[]` across [content], assigning cyclic rainbow depth colors
     * while ignoring brackets inside strings (`"..."`, `'...'`, `` `...` ``) and comments (`//`, `/* */`).
     */
    fun analyzeRainbowBrackets(
        content: String,
        cursorOffset: Int = 0,
        largeFileFastMode: Boolean = false
    ): RainbowBracketAnalysis {
        if (largeFileFastMode || countLinesFast(content) > PERFORMANCE_LINE_LIMIT) {
            return RainbowBracketAnalysis(bypassedForPerformance = true)
        }
        if (content.isEmpty()) return RainbowBracketAnalysis()

        val tokens = ArrayList<RainbowBracketToken>(64)
        // Stack holds Pair(openingChar, tokenIndexInTokensList)
        val stack = ArrayDeque<Pair<Char, Int>>()

        var inSingleQuote = false
        var inDoubleQuote = false
        var inBacktick = false
        var inLineComment = false
        var inBlockComment = false
        var escaped = false

        var maxDepth = 0
        var cursorDepth = 0
        val clampedCursor = cursorOffset.coerceIn(0, content.length)

        var i = 0
        val len = content.length
        while (i < len) {
            if (i == clampedCursor) {
                cursorDepth = stack.size
            }
            val ch = content[i]
            val next = if (i + 1 < len) content[i + 1] else '\u0000'

            if (inLineComment) {
                if (ch == '\n') inLineComment = false
                i++
                continue
            }
            if (inBlockComment) {
                if (ch == '*' && next == '/') {
                    inBlockComment = false
                    i += 2
                    continue
                }
                i++
                continue
            }
            if (inDoubleQuote) {
                if (escaped) {
                    escaped = false
                } else if (ch == '\\') {
                    escaped = true
                } else if (ch == '"') {
                    inDoubleQuote = false
                }
                i++
                continue
            }
            if (inSingleQuote) {
                if (escaped) {
                    escaped = false
                } else if (ch == '\\') {
                    escaped = true
                } else if (ch == '\'') {
                    inSingleQuote = false
                }
                i++
                continue
            }
            if (inBacktick) {
                if (escaped) {
                    escaped = false
                } else if (ch == '\\') {
                    escaped = true
                } else if (ch == '`') {
                    inBacktick = false
                }
                i++
                continue
            }

            // Comment & string entry checks
            if (ch == '/' && next == '/') {
                inLineComment = true
                i += 2
                continue
            }
            if (ch == '/' && next == '*') {
                inBlockComment = true
                i += 2
                continue
            }
            if (ch == '"') {
                inDoubleQuote = true
                i++
                continue
            }
            if (ch == '\'') {
                inSingleQuote = true
                i++
                continue
            }
            if (ch == '`') {
                inBacktick = true
                i++
                continue
            }

            when (ch) {
                '(', '{', '[' -> {
                    val depth = stack.size
                    if (depth + 1 > maxDepth) maxDepth = depth + 1
                    val idx = tokens.size
                    tokens.add(
                        RainbowBracketToken(
                            offset = i,
                            char = ch,
                            depth = depth,
                            colorArgb = colorForDepth(depth),
                            isMatched = true
                        )
                    )
                    stack.addLast(ch to idx)
                }

                ')', '}', ']' -> {
                    val expectedOpen = when (ch) {
                        ')' -> '('
                        '}' -> '{'
                        else -> '['
                    }
                    if (stack.isNotEmpty() && stack.last().first == expectedOpen) {
                        val (_, _) = stack.removeLast()
                        val depth = stack.size
                        tokens.add(
                            RainbowBracketToken(
                                offset = i,
                                char = ch,
                                depth = depth,
                                colorArgb = colorForDepth(depth),
                                isMatched = true
                            )
                        )
                    } else {
                        tokens.add(
                            RainbowBracketToken(
                                offset = i,
                                char = ch,
                                depth = stack.size,
                                colorArgb = UNMATCHED_BRACKET_COLOR,
                                isMatched = false
                            )
                        )
                    }
                }
            }
            i++
        }

        if (clampedCursor == len) {
            cursorDepth = stack.size
        }

        // Mark any still-unclosed opening brackets as unmatched
        var unmatchedCount = tokens.count { !it.isMatched }
        while (stack.isNotEmpty()) {
            val (_, openIdx) = stack.removeLast()
            val old = tokens[openIdx]
            tokens[openIdx] = old.copy(isMatched = false, colorArgb = UNMATCHED_BRACKET_COLOR)
            unmatchedCount++
        }

        val activeColor = if (cursorDepth > 0) {
            colorForDepth(cursorDepth - 1)
        } else {
            colorForDepth(0)
        }

        return RainbowBracketAnalysis(
            tokens = tokens,
            unmatchedCount = unmatchedCount,
            maxDepth = maxDepth,
            cursorDepth = cursorDepth,
            activeBracketColorArgb = activeColor,
            bypassedForPerformance = false
        )
    }

    /**
     * Scans [content] for unique `#RRGGBB`, `#AARRGGBB`, and `Color(0xAARRGGBB)` literals.
     * Bypasses automatically when [largeFileFastMode] is true or line count > 5,000.
     */
    fun extractColorChips(
        content: String,
        largeFileFastMode: Boolean = false,
        maxChips: Int = MAX_COLOR_CHIPS
    ): List<DetectedColorChip> {
        if (largeFileFastMode || countLinesFast(content) > PERFORMANCE_LINE_LIMIT) {
            return emptyList()
        }
        if (content.isBlank()) return emptyList()

        val seenTokens = HashSet<String>()
        val result = ArrayList<DetectedColorChip>()

        for (match in COLOR_LITERAL_REGEX.findAll(content)) {
            if (result.size >= maxChips) break
            val raw = match.value
            val normalizedKey = raw.replace(" ", "").uppercase()
            if (!seenTokens.add(normalizedKey)) continue

            val composeHex = match.groupValues[1]
            val hashHex = match.groupValues[2]

            if (composeHex.isNotEmpty()) {
                val argb = composeHex.toLongOrNull(16) ?: continue
                result.add(
                    DetectedColorChip(
                        token = raw,
                        startIndex = match.range.first,
                        endIndex = match.range.last + 1,
                        argb = argb,
                        format = ColorTokenFormat.COMPOSE_COLOR
                    )
                )
            } else if (hashHex.isNotEmpty()) {
                val parsed = if (hashHex.length == 6) {
                    (0xFF000000L or (hashHex.toLongOrNull(16) ?: continue))
                } else {
                    hashHex.toLongOrNull(16) ?: continue
                }
                val fmt = if (hashHex.length == 6) ColorTokenFormat.HEX_RGB else ColorTokenFormat.HEX_ARGB
                result.add(
                    DetectedColorChip(
                        token = raw,
                        startIndex = match.range.first,
                        endIndex = match.range.last + 1,
                        argb = parsed,
                        format = fmt
                    )
                )
            }
        }
        return result
    }

    /**
     * Formats an RGB(A) color in the exact format of [format].
     */
    fun formatReplacement(format: ColorTokenFormat, r: Int, g: Int, b: Int, a: Int = 255): String {
        val ca = a.coerceIn(0, 255)
        val cr = r.coerceIn(0, 255)
        val cg = g.coerceIn(0, 255)
        val cb = b.coerceIn(0, 255)
        return when (format) {
            ColorTokenFormat.HEX_RGB -> "#%02X%02X%02X".format(cr, cg, cb)
            ColorTokenFormat.HEX_ARGB -> "#%02X%02X%02X%02X".format(ca, cr, cg, cb)
            ColorTokenFormat.COMPOSE_COLOR -> "Color(0x%02X%02X%02X%02X)".format(ca, cr, cg, cb)
        }
    }

    /**
     * Replaces the selected [chip] span in [content] with the newly picked color while
     * preserving the original literal format (`#RRGGBB`, `#AARRGGBB`, or `Color(0x...)`).
     */
    fun replaceColorChip(
        content: String,
        chip: DetectedColorChip,
        r: Int,
        g: Int,
        b: Int,
        a: Int = 255
    ): String {
        val replacement = formatReplacement(chip.format, r, g, b, a)
        if (chip.startIndex in 0..content.length &&
            chip.endIndex in chip.startIndex..content.length &&
            content.substring(chip.startIndex, chip.endIndex) == chip.token
        ) {
            return content.substring(0, chip.startIndex) + replacement + content.substring(chip.endIndex)
        }
        val idx = content.indexOf(chip.token)
        if (idx >= 0) {
            return content.substring(0, idx) + replacement + content.substring(idx + chip.token.length)
        }
        return content
    }
}
