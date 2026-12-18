package com.example.patchforge.plugins

import java.util.Locale

enum class CodeSymbolKind(val badge: String) {
    PACKAGE("PKG"),
    CLASS("CLS"),
    OBJECT("OBJ"),
    INTERFACE("INT"),
    STRUCT("STR"),
    COMPOSABLE("UI"),
    FUNCTION("FN"),
    METHOD("FN"),
    HTML_ID("ID")
}

data class CodeSymbol(
    val name: String,
    val kind: CodeSymbolKind,
    val lineNumber: Int,
    val indentLevel: Int
)

/**
 * Pure-Kotlin symbol extractor powering both Sticky Breadcrumbs and CodeMap Outline.
 * Supports Kotlin/Compose, Java, C/C++, Python, JS/TS, and HTML IDs.
 */
object CodeSymbolExtractor {

    private val kotlinClassRegex = Regex("""^\s*(?:public|private|internal|protected|open|abstract|sealed|data|enum|inner|\s)*\b(class|object|interface)\s+([A-Za-z_][A-Za-z0-9_]*)""")
    private val kotlinFunRegex = Regex("""^\s*(?:public|private|internal|protected|override|suspend|inline|operator|open|abstract|external|\s)*\bfun\s+(?:<[^>]+>\s*)?(?:[A-Za-z0-9_.?]+\.)?([A-Za-z_][A-Za-z0-9_]*)\s*\(""")
    private val packageRegex = Regex("""^\s*package\s+([A-Za-z0-9_.]+)""")
    private val cppStructClassRegex = Regex("""^\s*(?:template\s*<[^>]*>\s*)?\b(class|struct|namespace)\s+([A-Za-z_][A-Za-z0-9_]*)""")
    private val cppFuncRegex = Regex("""^\s*(?:static|inline|virtual|extern|const|constexpr|unsigned|signed|JNIEXPORT|[\w:<>*&]+)\s+(?:JNICALL\s+)?(?:[A-Za-z_][A-Za-z0-9_]*::)?([A-Za-z_][A-Za-z0-9_]*)\s*\([^;]*\)\s*(?:const\s*)?(?:override\s*)?\{?\s*$""")
    private val pyClassRegex = Regex("""^(\s*)class\s+([A-Za-z_][A-Za-z0-9_]*)""")
    private val pyDefRegex = Regex("""^(\s*)(?:async\s+)?def\s+([A-Za-z_][A-Za-z0-9_]*)\s*\(""")
    private val jsFuncRegex = Regex("""^\s*(?:export\s+)?(?:default\s+)?(?:async\s+)?function\s+([A-Za-z_][A-Za-z0-9_]*)\s*\(""")
    private val jsClassRegex = Regex("""^\s*(?:export\s+)?class\s+([A-Za-z_][A-Za-z0-9_]*)""")
    private val htmlIdRegex = Regex("""\bid\s*=\s*"([^"]+)"|\bid\s*=\s*'([^']+)'""")

    private val cppKeywords = setOf("if", "for", "while", "switch", "catch", "return", "sizeof", "else", "do")

    fun extractSymbols(content: String, fileName: String): List<CodeSymbol> {
        if (content.isBlank()) return emptyList()
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.US)
        val lines = content.lines()
        val symbols = mutableListOf<CodeSymbol>()

        when (ext) {
            "kt", "kts", "java" -> {
                var sawComposable = false
                for ((idx, line) in lines.withIndex()) {
                    val trimmed = line.trim()
                    if (trimmed.startsWith("@Composable")) {
                        sawComposable = true
                        continue
                    }
                    packageRegex.find(line)?.let {
                        symbols.add(CodeSymbol(it.groupValues[1], CodeSymbolKind.PACKAGE, idx + 1, 0))
                        sawComposable = false
                        continue
                    }
                    val indent = leadingIndent(line)
                    kotlinClassRegex.find(line)?.let { m ->
                        val kw = m.groupValues[1]
                        val name = m.groupValues[2]
                        val kind = when (kw) {
                            "object" -> CodeSymbolKind.OBJECT
                            "interface" -> CodeSymbolKind.INTERFACE
                            else -> CodeSymbolKind.CLASS
                        }
                        symbols.add(CodeSymbol(name, kind, idx + 1, indent))
                        sawComposable = false
                        continue
                    }
                    kotlinFunRegex.find(line)?.let { m ->
                        val name = m.groupValues[1]
                        symbols.add(
                            CodeSymbol(
                                name = name,
                                kind = if (sawComposable) CodeSymbolKind.COMPOSABLE else CodeSymbolKind.FUNCTION,
                                lineNumber = idx + 1,
                                indentLevel = indent
                            )
                        )
                        sawComposable = false
                        continue
                    }
                    if (trimmed.isNotEmpty() && !trimmed.startsWith("@") && !trimmed.startsWith("//")) {
                        sawComposable = false
                    }
                }
            }
            "c", "cc", "cpp", "cxx", "h", "hpp" -> {
                for ((idx, line) in lines.withIndex()) {
                    val trimmed = line.trim()
                    if (trimmed.startsWith("//") || trimmed.startsWith("#")) continue
                    val indent = leadingIndent(line)
                    cppStructClassRegex.find(line)?.let { m ->
                        val kw = m.groupValues[1]
                        val kind = if (kw == "struct") CodeSymbolKind.STRUCT else CodeSymbolKind.CLASS
                        symbols.add(CodeSymbol(m.groupValues[2], kind, idx + 1, indent))
                        continue
                    }
                    cppFuncRegex.find(line)?.let { m ->
                        val name = m.groupValues[1]
                        if (name !in cppKeywords) {
                            symbols.add(CodeSymbol(name, CodeSymbolKind.FUNCTION, idx + 1, indent))
                        }
                    }
                }
            }
            "py" -> {
                for ((idx, line) in lines.withIndex()) {
                    pyClassRegex.find(line)?.let { m ->
                        symbols.add(CodeSymbol(m.groupValues[2], CodeSymbolKind.CLASS, idx + 1, m.groupValues[1].length))
                        continue
                    }
                    pyDefRegex.find(line)?.let { m ->
                        symbols.add(CodeSymbol(m.groupValues[2], CodeSymbolKind.FUNCTION, idx + 1, m.groupValues[1].length))
                    }
                }
            }
            "js", "jsx", "ts", "tsx" -> {
                for ((idx, line) in lines.withIndex()) {
                    val indent = leadingIndent(line)
                    jsClassRegex.find(line)?.let { m ->
                        symbols.add(CodeSymbol(m.groupValues[1], CodeSymbolKind.CLASS, idx + 1, indent))
                        continue
                    }
                    jsFuncRegex.find(line)?.let { m ->
                        symbols.add(CodeSymbol(m.groupValues[1], CodeSymbolKind.FUNCTION, idx + 1, indent))
                    }
                }
            }
            "html", "htm", "xml" -> {
                for ((idx, line) in lines.withIndex()) {
                    val indent = leadingIndent(line)
                    htmlIdRegex.findAll(line).forEach { m ->
                        val idVal = m.groupValues[1].ifBlank { m.groupValues[2] }
                        if (idVal.isNotBlank()) {
                            symbols.add(CodeSymbol("#$idVal", CodeSymbolKind.HTML_ID, idx + 1, indent))
                        }
                    }
                }
            }
        }
        return symbols
    }

    /**
     * Computes enclosing clickable breadcrumb trail (`Class > Function`) for a 1-based cursor line.
     */
    fun computeBreadcrumbs(
        content: String,
        fileName: String,
        cursorLine1Based: Int
    ): List<CodeSymbol> {
        val symbols = extractSymbols(content, fileName)
        if (symbols.isEmpty()) return emptyList()

        val eligible = symbols.filter {
            it.lineNumber <= cursorLine1Based && it.kind != CodeSymbolKind.PACKAGE
        }
        if (eligible.isEmpty()) return emptyList()

        val enclosingClass = eligible.lastOrNull {
            it.kind == CodeSymbolKind.CLASS || it.kind == CodeSymbolKind.OBJECT ||
                it.kind == CodeSymbolKind.INTERFACE || it.kind == CodeSymbolKind.STRUCT
        }
        val enclosingFn = eligible.lastOrNull {
            it.kind == CodeSymbolKind.FUNCTION || it.kind == CodeSymbolKind.COMPOSABLE ||
                it.kind == CodeSymbolKind.METHOD || it.kind == CodeSymbolKind.HTML_ID
        }

        val trail = mutableListOf<CodeSymbol>()
        if (enclosingClass != null) trail.add(enclosingClass)
        if (enclosingFn != null && (enclosingClass == null || enclosingFn.lineNumber >= enclosingClass.lineNumber)) {
            trail.add(enclosingFn)
        }
        return trail
    }

    private fun leadingIndent(line: String): Int =
        line.takeWhile { it == ' ' || it == '\t' }.sumOf { if (it == '\t') 4L else 1L }.toInt()
}
