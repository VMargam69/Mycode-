package com.example.patchforge.editor

import android.graphics.Color
import com.example.patchforge.workspace.CodeLanguage
import io.github.rosemoe.sora.lang.EmptyLanguage
import io.github.rosemoe.sora.lang.analysis.AnalyzeManager
import io.github.rosemoe.sora.lang.analysis.SimpleAnalyzeManager
import io.github.rosemoe.sora.lang.styling.MappedSpans
import io.github.rosemoe.sora.lang.styling.Styles
import io.github.rosemoe.sora.lang.styling.TextStyle
import io.github.rosemoe.sora.widget.schemes.EditorColorScheme

/**
 * Custom Dark IDE color scheme matching PatchForge's Obsidian/Cyan/Emerald palette.
 */
class PatchForgeEditorColorScheme : EditorColorScheme(true) {
    init {
        applyDefault()
        setColor(WHOLE_BACKGROUND, Color.parseColor("#0B0F14"))
        setColor(LINE_NUMBER_BACKGROUND, Color.parseColor("#0F141B"))
        setColor(LINE_NUMBER_PANEL, Color.parseColor("#17202C"))
        setColor(LINE_NUMBER_PANEL_TEXT, Color.parseColor("#E6EDF3"))
        setColor(LINE_NUMBER, Color.parseColor("#54657A"))
        setColor(LINE_NUMBER_CURRENT, Color.parseColor("#38BDF8"))
        setColor(LINE_DIVIDER, Color.parseColor("#1D2836"))
        setColor(CURRENT_LINE, Color.parseColor("#131C27"))
        setColor(TEXT_NORMAL, Color.parseColor("#E6EDF3"))
        setColor(SELECTION_INSERT, Color.parseColor("#38BDF8"))
        setColor(SELECTION_HANDLE, Color.parseColor("#38BDF8"))
        setColor(SELECTED_TEXT_BACKGROUND, Color.parseColor("#1F4B6E"))
        setColor(MATCHED_TEXT_BACKGROUND, Color.parseColor("#3B2E0D"))
        setColor(SCROLL_BAR_THUMB, Color.parseColor("#2B3C52"))
        setColor(SCROLL_BAR_THUMB_PRESSED, Color.parseColor("#38BDF8"))
        setColor(SCROLL_BAR_TRACK, Color.parseColor("#0B0F14"))
        setColor(BLOCK_LINE, Color.parseColor("#1F2D3D"))
        setColor(BLOCK_LINE_CURRENT, Color.parseColor("#38BDF8"))

        // Syntax token colors
        setColor(KEYWORD, Color.parseColor("#C084FC"))           // Soft purple keywords
        setColor(OPERATOR, Color.parseColor("#38BDF8"))          // Electric cyan operators/punct
        setColor(LITERAL, Color.parseColor("#34D399"))           // Emerald strings & literals
        setColor(COMMENT, Color.parseColor("#64748B"))           // Muted slate comments
        setColor(ANNOTATION, Color.parseColor("#F59E0B"))        // Amber annotations/tags
        setColor(FUNCTION_NAME, Color.parseColor("#60A5FA"))     // Sky blue identifiers/functions
        setColor(IDENTIFIER_NAME, Color.parseColor("#E6EDF3"))   // Primary text
        setColor(IDENTIFIER_VAR, Color.parseColor("#FBBF24"))    // Numbers & constants
        setColor(ATTRIBUTE_NAME, Color.parseColor("#7DD3FC"))    // XML/HTML attribute names
        setColor(ATTRIBUTE_VALUE, Color.parseColor("#34D399"))   // XML/HTML attribute values
        setColor(HTML_TAG, Color.parseColor("#F472B6"))          // XML/HTML tag names
    }
}

/**
 * Fast, 100% offline deterministic Sora Editor language/lexer configuration with zero external assets.
 * Supports Kotlin, Java, C/C++, XML, Gradle, TOML, JSON, HTML, CSS, JS, and CMake.
 */
class PatchForgeLanguage(
    private val language: CodeLanguage
) : EmptyLanguage() {

    private val analyzer = PatchForgeAnalyzeManager(language)

    override fun getAnalyzeManager(): AnalyzeManager = analyzer
}

private class PatchForgeAnalyzeManager(
    private val language: CodeLanguage
) : SimpleAnalyzeManager<Unit>() {

    private val keywords: Set<String> = keywordsFor(language)

    override fun analyze(text: StringBuilder, delegate: Delegate<Unit>): Styles {
        val styles = Styles()
        val spans = MappedSpans.Builder()
        val lines = text.toString().split('\n')

        var inBlockComment = false
        val isMarkup = language == CodeLanguage.XML || language == CodeLanguage.HTML
        val supportsHashComments = language == CodeLanguage.TOML ||
            language == CodeLanguage.CMAKE ||
            language == CodeLanguage.CPP

        for (lineIdx in lines.indices) {
            if (delegate.isCancelled) break
            val line = lines[lineIdx]
            if (line.isEmpty()) {
                spans.addNormalIfNull()
                continue
            }

            if (isMarkup) {
                tokenizeMarkupLine(line, lineIdx, spans)
                continue
            }

            var i = 0
            val n = line.length
            while (i < n) {
                if (inBlockComment) {
                    val end = line.indexOf("*/", i)
                    if (end >= 0) {
                        spans.addIfNeeded(lineIdx, i, TextStyle.makeStyle(EditorColorScheme.COMMENT))
                        i = end + 2
                        inBlockComment = false
                    } else {
                        spans.addIfNeeded(lineIdx, i, TextStyle.makeStyle(EditorColorScheme.COMMENT))
                        i = n
                    }
                    continue
                }

                val c = line[i]
                val next = if (i + 1 < n) line[i + 1] else '\u0000'

                // Line comment //
                if (c == '/' && next == '/') {
                    spans.addIfNeeded(lineIdx, i, TextStyle.makeStyle(EditorColorScheme.COMMENT))
                    break
                }
                // Block comment /*
                if (c == '/' && next == '*') {
                    spans.addIfNeeded(lineIdx, i, TextStyle.makeStyle(EditorColorScheme.COMMENT))
                    val end = line.indexOf("*/", i + 2)
                    if (end >= 0) {
                        i = end + 2
                    } else {
                        inBlockComment = true
                        break
                    }
                    continue
                }
                // Preprocessor (#include) or hash comment (# ...)
                if (c == '#' && supportsHashComments) {
                    val style = if (language == CodeLanguage.CPP) {
                        EditorColorScheme.ANNOTATION
                    } else {
                        EditorColorScheme.COMMENT
                    }
                    spans.addIfNeeded(lineIdx, i, TextStyle.makeStyle(style))
                    break
                }
                // Annotations (@Composable, @Test)
                if (c == '@' && i + 1 < n && line[i + 1].isLetter()) {
                    val start = i
                    i++
                    while (i < n && (line[i].isLetterOrDigit() || line[i] == '_')) i++
                    spans.addIfNeeded(lineIdx, start, TextStyle.makeStyle(EditorColorScheme.ANNOTATION))
                    continue
                }
                // Strings "..." or '...'
                if (c == '"' || c == '\'') {
                    val quote = c
                    val start = i
                    i++
                    var escaped = false
                    while (i < n) {
                        val ch = line[i]
                        if (escaped) {
                            escaped = false
                        } else if (ch == '\\') {
                            escaped = true
                        } else if (ch == quote) {
                            i++
                            break
                        }
                        i++
                    }
                    spans.addIfNeeded(lineIdx, start, TextStyle.makeStyle(EditorColorScheme.LITERAL))
                    continue
                }
                // Numbers
                if (c.isDigit()) {
                    val start = i
                    i++
                    while (i < n && (line[i].isLetterOrDigit() || line[i] == '.' || line[i] == '_')) i++
                    spans.addIfNeeded(lineIdx, start, TextStyle.makeStyle(EditorColorScheme.IDENTIFIER_VAR))
                    continue
                }
                // Identifiers & keywords
                if (c.isLetter() || c == '_') {
                    val start = i
                    i++
                    while (i < n && (line[i].isLetterOrDigit() || line[i] == '_' || line[i] == '-')) i++
                    val word = line.substring(start, i)
                    val colorId = when {
                        word in keywords -> EditorColorScheme.KEYWORD
                        i < n && line[i] == '(' -> EditorColorScheme.FUNCTION_NAME
                        else -> EditorColorScheme.TEXT_NORMAL
                    }
                    spans.addIfNeeded(lineIdx, start, TextStyle.makeStyle(colorId))
                    continue
                }
                // Operators / braces
                if (c in "{}()[]+-*/=<>!&|?:;.,") {
                    spans.addIfNeeded(lineIdx, i, TextStyle.makeStyle(EditorColorScheme.OPERATOR))
                    i++
                    continue
                }
                // Whitespace or Unicode text (Odia/Indic identifiers/text)
                spans.addIfNeeded(lineIdx, i, TextStyle.makeStyle(EditorColorScheme.TEXT_NORMAL))
                i++
            }
        }

        spans.determine(lines.size)
        styles.spans = spans.build()
        return styles
    }

    private fun tokenizeMarkupLine(line: String, lineIdx: Int, spans: MappedSpans.Builder) {
        var i = 0
        val n = line.length
        while (i < n) {
            if (line.startsWith("<!--", i)) {
                spans.addIfNeeded(lineIdx, i, TextStyle.makeStyle(EditorColorScheme.COMMENT))
                val end = line.indexOf("-->", i + 4)
                i = if (end >= 0) end + 3 else n
                continue
            }
            val c = line[i]
            when {
                c == '<' || c == '>' || c == '/' -> {
                    spans.addIfNeeded(lineIdx, i, TextStyle.makeStyle(EditorColorScheme.OPERATOR))
                    i++
                    if (c == '<') {
                        if (i < n && (line[i] == '/' || line[i] == '?' || line[i] == '!')) i++
                        val tagStart = i
                        while (i < n && (line[i].isLetterOrDigit() || line[i] in ":_-")) i++
                        if (i > tagStart) {
                            spans.addIfNeeded(lineIdx, tagStart, TextStyle.makeStyle(EditorColorScheme.HTML_TAG))
                        }
                    }
                }
                c == '"' || c == '\'' -> {
                    val q = c
                    val start = i
                    i++
                    while (i < n && line[i] != q) i++
                    if (i < n) i++
                    spans.addIfNeeded(lineIdx, start, TextStyle.makeStyle(EditorColorScheme.ATTRIBUTE_VALUE))
                }
                c.isLetter() || c == '_' -> {
                    val start = i
                    while (i < n && (line[i].isLetterOrDigit() || line[i] in ":_-")) i++
                    val isAttr = i < n && line[i] == '='
                    val style = if (isAttr) EditorColorScheme.ATTRIBUTE_NAME else EditorColorScheme.TEXT_NORMAL
                    spans.addIfNeeded(lineIdx, start, TextStyle.makeStyle(style))
                }
                else -> {
                    spans.addIfNeeded(lineIdx, i, TextStyle.makeStyle(EditorColorScheme.TEXT_NORMAL))
                    i++
                }
            }
        }
    }

    companion object {
        private fun keywordsFor(lang: CodeLanguage): Set<String> = when (lang) {
            CodeLanguage.KOTLIN, CodeLanguage.GRADLE -> setOf(
                "package", "import", "class", "interface", "object", "fun", "val", "var",
                "data", "sealed", "enum", "override", "private", "public", "internal", "protected",
                "open", "abstract", "companion", "suspend", "inline", "reified", "const", "lateinit",
                "if", "else", "when", "for", "while", "do", "return", "break", "continue", "try",
                "catch", "finally", "throw", "null", "true", "false", "this", "super", "is", "in", "as",
                "plugins", "android", "dependencies", "implementation", "testImplementation",
                "defaultConfig", "buildTypes", "signingConfigs", "externalNativeBuild", "cmake", "ndk"
            )
            CodeLanguage.JAVA -> setOf(
                "package", "import", "class", "interface", "enum", "extends", "implements",
                "public", "private", "protected", "static", "final", "abstract", "synchronized",
                "void", "int", "long", "boolean", "double", "float", "char", "byte", "short",
                "if", "else", "switch", "case", "default", "for", "while", "do", "return",
                "new", "this", "super", "try", "catch", "finally", "throw", "throws", "null", "true", "false"
            )
            CodeLanguage.CPP -> setOf(
                "namespace", "class", "struct", "enum", "union", "template", "typename", "using",
                "const", "constexpr", "static", "inline", "virtual", "override", "final", "explicit",
                "public", "private", "protected", "extern", "auto", "void", "bool", "int", "char",
                "int32_t", "int64_t", "uint32_t", "size_t", "double", "float", "char16_t",
                "if", "else", "switch", "case", "for", "while", "do", "return", "break", "continue",
                "new", "delete", "nullptr", "true", "false", "try", "catch", "throw", "sizeof", "static_cast"
            )
            CodeLanguage.JS -> setOf(
                "function", "const", "let", "var", "class", "extends", "import", "export", "default",
                "async", "await", "return", "if", "else", "switch", "case", "for", "while", "try",
                "catch", "finally", "throw", "new", "this", "null", "undefined", "true", "false"
            )
            CodeLanguage.CSS -> setOf(
                "display", "flex", "grid", "color", "background", "margin", "padding", "border",
                "position", "width", "height", "font-family", "font-size", "font-weight", "z-index"
            )
            CodeLanguage.JSON, CodeLanguage.TOML -> setOf("true", "false", "null")
            CodeLanguage.CMAKE -> setOf(
                "cmake_minimum_required", "project", "set", "add_library", "add_executable",
                "target_link_libraries", "target_link_options", "target_compile_options", "find_library",
                "PRIVATE", "PUBLIC", "INTERFACE", "SHARED", "STATIC", "ON", "OFF"
            )
            else -> emptySet()
        }
    }
}
