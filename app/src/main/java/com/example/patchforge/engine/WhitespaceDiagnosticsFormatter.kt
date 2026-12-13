package com.example.patchforge.engine

/**
 * Stage 13: Visual Whitespace Diagnostics Formatter & Exact Column Space/Tab Counter.
 *
 * Pure Kotlin helper (100% JVM unit-testable) that converts invisible whitespace into
 * readable glyphs (`·`, `⇥`, `NBSP`, `ZWSP`, `ø`) and generates column-by-column
 * Odia/English indentation explanations while strictly preserving Odia/Indic
 * UTF-8 NFC + ZWJ (`\u200D`) and ZWNJ (`\u200C`).
 */
enum class WhitespaceTokenKind {
    NORMAL,
    SPACE,
    TAB,
    NBSP,
    ZWSP,
    MISSING
}

data class VisibleWhitespaceToken(
    val text: String,
    val kind: WhitespaceTokenKind
)

object WhitespaceDiagnosticsFormatter {

    const val SPACE_GLYPH = "·"
    const val TAB_GLYPH = "⇥"
    const val MISSING_GLYPH = "ø"

    /**
     * Splits a text slice into visible whitespace tokens while keeping Odia/Indic
     * ZWJ (`\u200D`) and ZWNJ (`\u200C`) intact inside [WhitespaceTokenKind.NORMAL] runs.
     */
    fun tokenizeVisibleWhitespace(
        raw: String,
        isMissingSide: Boolean = false
    ): List<VisibleWhitespaceToken> {
        if (raw.isEmpty()) {
            return if (isMissingSide) {
                listOf(VisibleWhitespaceToken(MISSING_GLYPH, WhitespaceTokenKind.MISSING))
            } else {
                emptyList()
            }
        }
        val tokens = ArrayList<VisibleWhitespaceToken>()
        val normalBuf = StringBuilder()

        fun flushNormal() {
            if (normalBuf.isNotEmpty()) {
                tokens.add(VisibleWhitespaceToken(normalBuf.toString(), WhitespaceTokenKind.NORMAL))
                normalBuf.setLength(0)
            }
        }

        for (c in raw) {
            when (c) {
                ' ' -> {
                    flushNormal()
                    tokens.add(VisibleWhitespaceToken(SPACE_GLYPH, WhitespaceTokenKind.SPACE))
                }
                '\t' -> {
                    flushNormal()
                    tokens.add(VisibleWhitespaceToken(TAB_GLYPH, WhitespaceTokenKind.TAB))
                }
                '\u00A0' -> {
                    flushNormal()
                    tokens.add(VisibleWhitespaceToken("NBSP", WhitespaceTokenKind.NBSP))
                }
                '\u200B', '\uFEFF' -> {
                    flushNormal()
                    tokens.add(VisibleWhitespaceToken("ZWSP", WhitespaceTokenKind.ZWSP))
                }
                else -> {
                    // Preserves Odia/Indic NFC characters including \u200D (ZWJ) and \u200C (ZWNJ)
                    normalBuf.append(c)
                }
            }
        }
        flushNormal()
        return tokens
    }

    /**
     * Renders a flat diagnostic string using visible glyphs (`·`, `⇥`, `[NBSP]`, `[ZWSP]`, `ø`).
     */
    fun formatVisibleWhitespaceString(
        raw: String,
        isMissingSide: Boolean = false
    ): String {
        val tokens = tokenizeVisibleWhitespace(raw, isMissingSide)
        return buildString {
            for (t in tokens) {
                when (t.kind) {
                    WhitespaceTokenKind.NBSP -> append("[NBSP]")
                    WhitespaceTokenKind.ZWSP -> append("[ZWSP]")
                    else -> append(t.text)
                }
            }
        }
    }

    /**
     * Builds exact column-by-column Odia or English whitespace mismatch explanations
     * comparing [fileLine] against [findLine].
     */
    fun buildColumnWhitespaceNotes(
        fileLine: String,
        findLine: String,
        bilingualOdia: Boolean
    ): List<String> {
        if (fileLine == findLine) return emptyList()
        val notes = ArrayList<String>()

        // 1. Leading indentation comparison (Col 1)
        val fileLead = measureLeadingWhitespace(fileLine)
        val findLead = measureLeadingWhitespace(findLine)
        if (fileLead != findLead) {
            when {
                fileLead.tabs > 0 && findLead.tabs == 0 && findLead.spaces > 0 -> {
                    notes.add(
                        if (bilingualOdia) {
                            "Col 1 (ଆରମ୍ଭ Indent): ଫାଇଲ୍‌ରେ ${fileLead.tabs}ଟି Tab (⇥) ଅଛି, କିନ୍ତୁ Find ରେ ${findLead.spaces}ଟି Space (·) ଅଛି"
                        } else {
                            "Col 1 (Leading Indent): File has ${fileLead.tabs} Tab(s) (⇥), but Find has ${findLead.spaces} Space(s) (·)"
                        }
                    )
                }
                findLead.tabs > 0 && fileLead.tabs == 0 && fileLead.spaces > 0 -> {
                    notes.add(
                        if (bilingualOdia) {
                            "Col 1 (ଆରମ୍ଭ Indent): ଫାଇଲ୍‌ରେ ${fileLead.spaces}ଟି Space (·) ଅଛି, କିନ୍ତୁ Find ରେ ${findLead.tabs}ଟି Tab (⇥) ଅଛି"
                        } else {
                            "Col 1 (Leading Indent): File has ${fileLead.spaces} Space(s) (·), but Find has ${findLead.tabs} Tab(s) (⇥)"
                        }
                    )
                }
                fileLead.spaces != findLead.spaces -> {
                    val delta = kotlin.math.abs(fileLead.spaces - findLead.spaces)
                    if (bilingualOdia) {
                        val dir = if (fileLead.spaces > findLead.spaces) "କମ୍ ଅଛି" else "ଅଧିକ ଅଛି"
                        notes.add(
                            "Col 1 (ଆରମ୍ଭ Indent): ଫାଇଲ୍‌ରେ ${fileLead.spaces}ଟି Space ଅଛି, କିନ୍ତୁ Find ରେ ${findLead.spaces}ଟି ଅଛି — ${delta}ଟି Space $dir"
                        )
                    } else {
                        val dir = if (fileLead.spaces > findLead.spaces) "missing" else "extra"
                        notes.add(
                            "Col 1 (Leading Indent): File has ${fileLead.spaces} space(s), Find has ${findLead.spaces} — $delta space(s) $dir"
                        )
                    }
                }
                fileLead.tabs != findLead.tabs -> {
                    val delta = kotlin.math.abs(fileLead.tabs - findLead.tabs)
                    if (bilingualOdia) {
                        val dir = if (fileLead.tabs > findLead.tabs) "କମ୍ ଅଛି" else "ଅଧିକ ଅଛି"
                        notes.add(
                            "Col 1 (ଆରମ୍ଭ Indent): ଫାଇଲ୍‌ରେ ${fileLead.tabs}ଟି Tab ଅଛି, କିନ୍ତୁ Find ରେ ${findLead.tabs}ଟି ଅଛି — ${delta}ଟି Tab $dir"
                        )
                    } else {
                        val dir = if (fileLead.tabs > findLead.tabs) "missing" else "extra"
                        notes.add(
                            "Col 1 (Leading Indent): File has ${fileLead.tabs} tab(s), Find has ${findLead.tabs} — $delta tab(s) $dir"
                        )
                    }
                }
            }
        }

        // 2. Trailing whitespace comparison
        val fileTrail = countTrailingWhitespace(fileLine)
        val findTrail = countTrailingWhitespace(findLine)
        if (fileTrail != findTrail && (fileTrail > 0 || findTrail > 0)) {
            val col = maxOf(1, minOf(fileLine.length - fileTrail, findLine.length - findTrail) + 1)
            notes.add(
                if (bilingualOdia) {
                    "Col $col (ଶେଷ Space): ଫାଇଲ୍ ଶେଷରେ ${fileTrail}ଟି ଓ Find ଶେଷରେ ${findTrail}ଟି ଅତିରିକ୍ତ Space ଅଛି"
                } else {
                    "Col $col (Trailing Space): File has $fileTrail trailing space(s), Find has $findTrail"
                }
            )
        }

        // 3. Ghost invisible characters (NBSP / ZWSP / BOM) — never flags Odia ZWJ/ZWNJ
        for (idx in findLine.indices) {
            when (findLine[idx]) {
                '\u00A0' -> notes.add(
                    if (bilingualOdia) {
                        "Col ${idx + 1}: Find ରେ ଅଦୃଶ୍ୟ NBSP (Non-Breaking Space) ଅଛି — ସାଧାରଣ Space ଦରକାର"
                    } else {
                        "Col ${idx + 1}: Invisible NBSP (\\u00A0) found in Find block — expected regular space"
                    }
                )
                '\u200B', '\uFEFF' -> notes.add(
                    if (bilingualOdia) {
                        "Col ${idx + 1}: Find ରେ ଅଦୃଶ୍ୟ ZWSP/BOM ଅକ୍ଷର ଅଛି — Fix Line ଦବାଇ ହଟାନ୍ତୁ"
                    } else {
                        "Col ${idx + 1}: Invisible ZWSP/BOM character found in Find block — tap Fix Line"
                    }
                )
            }
        }

        // 4. Internal spacing mismatch (when tokens match after collapsing horizontal spaces)
        val fileBody = fileLine.trim()
        val findBody = findLine.trim()
        if (fileBody != findBody &&
            collapseHorizontalSpaces(fileBody) == collapseHorizontalSpaces(findBody)
        ) {
            val firstDiffCol = findFirstDiffColumn(fileLine, findLine)
            notes.add(
                if (bilingualOdia) {
                    "Col $firstDiffCol (ମଝି Space): କୋଡ୍ ଶବ୍ଦ ସମାନ ଅଛି, କିନ୍ତୁ ମଝିରେ Space ସଂଖ୍ୟା ଅଲଗା ଅଛି"
                } else {
                    "Col $firstDiffCol (Inner Spacing): Tokens match, but inline space count differs"
                }
            )
        }

        return notes.distinct().take(4)
    }

    private data class LeadingWs(val spaces: Int, val tabs: Int)

    private fun measureLeadingWhitespace(line: String): LeadingWs {
        var spaces = 0
        var tabs = 0
        for (c in line) {
            when (c) {
                ' ' -> spaces++
                '\t' -> tabs++
                else -> break
            }
        }
        return LeadingWs(spaces, tabs)
    }

    private fun countTrailingWhitespace(line: String): Int {
        var count = 0
        var i = line.lastIndex
        while (i >= 0 && (line[i] == ' ' || line[i] == '\t')) {
            count++
            i--
        }
        return count
    }

    private fun collapseHorizontalSpaces(s: String): String {
        val out = StringBuilder(s.length)
        var inWs = false
        for (c in s) {
            if (c == ' ' || c == '\t' || c == '\u00A0') {
                if (!inWs) out.append(' ')
                inWs = true
            } else {
                out.append(c)
                inWs = false
            }
        }
        return out.toString()
    }

    private fun findFirstDiffColumn(a: String, b: String): Int {
        val len = minOf(a.length, b.length)
        for (i in 0 until len) {
            if (a[i] != b[i]) return i + 1
        }
        return len + 1
    }
}
