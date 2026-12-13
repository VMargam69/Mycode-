package com.example.patchforge.parser

import com.example.patchforge.workspace.CodeLanguage

/**
 * Stage 13: Smart Content-Based Language Detection Algorithm.
 *
 * Resolution priority:
 * 1. Explicit file extension / filename (`filePath`) when recognized.
 * 2. Explicit Markdown code-fence hint (`hintLang`) when recognized.
 * 3. Weighted content-based syntax classifier covering Kotlin, Gradle KTS/Groovy,
 *    C/C++17 & JNI, CMake, Android XML, HTML, CSS, JavaScript/TypeScript, JSON,
 *    TOML, and Java — so untagged or fence-less AI chunks and extensionless tabs
 *    never silently fall back to PLAIN when code syntax is clear.
 */
object CodeLanguageDetector {

    private data class WeightedRule(val regex: Regex, val weight: Int)

    private val KOTLIN_RULES = listOf(
        WeightedRule(Regex("""@Composable\b"""), 7),
        WeightedRule(Regex("""\b(?:override\s+|suspend\s+|private\s+|internal\s+|inline\s+)?fun\s+(?:<[^>]+>\s*)?[A-Za-z_]\w*\s*\("""), 6),
        WeightedRule(Regex("""\b(?:data|sealed|enum|value)\s+(?:class|interface|object)\b"""), 6),
        WeightedRule(Regex("""\bcompanion\s+object\b"""), 6),
        WeightedRule(Regex("""\bobject\s+[A-Z]\w*"""), 4),
        WeightedRule(Regex("""\b(?:val|var)\s+[A-Za-z_]\w*\s*(?::\s*[A-Za-z_][\w<>?.,\s]*|\s*=)"""), 4),
        WeightedRule(Regex("""\b(?:Modifier\.|remember\s*\{|mutableStateOf\b|LaunchedEffect\b|StateFlow\b|MutableStateFlow\b)"""), 6),
        WeightedRule(Regex("""\bimport\s+(?:androidx\.compose|kotlinx\.|kotlin\.)"""), 6),
        WeightedRule(Regex("""\blateinit\s+var\b"""), 6),
        WeightedRule(Regex("""\bwhen\s*\("""), 3),
        WeightedRule(Regex("""\?\.\w+|\?:\s*\S"""), 3),
        WeightedRule(Regex("""^\s*package\s+[a-zA-Z_][\w.]+\s*$""", RegexOption.MULTILINE), 3)
    )

    private val GRADLE_RULES = listOf(
        WeightedRule(Regex("""\bplugins\s*\{"""), 7),
        WeightedRule(Regex("""\bandroid\s*\{"""), 7),
        WeightedRule(Regex("""\bdependencies\s*\{"""), 6),
        WeightedRule(Regex("""\bdefaultConfig\s*\{"""), 7),
        WeightedRule(Regex("""\bbuildTypes\s*\{"""), 7),
        WeightedRule(Regex("""\bsigningConfigs\s*\{"""), 7),
        WeightedRule(Regex("""\bbuildFeatures\s*\{"""), 6),
        WeightedRule(Regex("""\b(?:compileSdk|minSdk|targetSdk|namespace|applicationId)\s*="""), 6),
        WeightedRule(Regex("""\b(?:implementation|api|testImplementation|androidTestImplementation|ksp|kapt)\s*\("""), 6),
        WeightedRule(Regex("""\blibs\.[a-zA-Z][\w.]*"""), 5)
    )

    private val CPP_RULES = listOf(
        WeightedRule(Regex("""^\s*#\s*include\s*[<"][^>"]+[>"]""", RegexOption.MULTILINE), 8),
        WeightedRule(Regex("""\b(?:JNIEXPORT|JNICALL|JNIEnv\s*\*|jstring|jobject|jint|jboolean)\b"""), 8),
        WeightedRule(Regex("""\bextern\s+"C"\b"""), 7),
        WeightedRule(Regex("""\bstd::[A-Za-z_]\w*"""), 7),
        WeightedRule(Regex("""\bnullptr\b"""), 6),
        WeightedRule(Regex("""\btemplate\s*<"""), 6),
        WeightedRule(Regex("""\bnamespace\s+[A-Za-z_]\w*\s*\{"""), 6),
        WeightedRule(Regex("""^\s*#\s*(?:pragma\s+once|ifndef|ifdef|define|endif)\b""", RegexOption.MULTILINE), 6),
        WeightedRule(Regex("""\b(?:size_t|uint8_t|uint32_t|int64_t|const\s+char\s*\*|static_cast<|reinterpret_cast<)"""), 5),
        WeightedRule(Regex("""\b[A-Za-z_]\w*::[A-Za-z_~]\w*"""), 4)
    )

    private val CMAKE_RULES = listOf(
        WeightedRule(Regex("""(?i)\bcmake_minimum_required\s*\("""), 9),
        WeightedRule(Regex("""(?i)\b(?:add_library|add_executable|target_link_libraries|target_include_directories|find_library)\s*\("""), 8),
        WeightedRule(Regex("""(?i)\bset\s*\(\s*CMAKE_[A-Z0-9_]+"""), 7),
        WeightedRule(Regex("""(?i)\bproject\s*\(\s*["A-Za-z0-9_.-]+"""), 5)
    )

    private val XML_RULES = listOf(
        WeightedRule(Regex("""<\?xml\s+version="""), 9),
        WeightedRule(Regex("""\bxmlns:(?:android|app|tools)\s*="""), 9),
        WeightedRule(Regex("""\bandroid:[a-zA-Z_]+\s*="""), 7),
        WeightedRule(Regex("""<(?:manifest|resources|application|vector|adaptive-icon|selector|shape|LinearLayout|ConstraintLayout|FrameLayout|RelativeLayout|TextView|ImageView|string)\b"""), 6),
        WeightedRule(Regex("""</(?:manifest|resources|application|vector|adaptive-icon|LinearLayout|ConstraintLayout)>"""), 5)
    )

    private val HTML_RULES = listOf(
        WeightedRule(Regex("""(?i)<!DOCTYPE\s+html"""), 10),
        WeightedRule(Regex("""(?i)<(?:html|head|body|main|section|article|nav|footer|header)\b"""), 7),
        WeightedRule(Regex("""(?i)<(?:div|span|script|style|button|input|form|h[1-6]|p|ul|li|table|canvas)\b"""), 5),
        WeightedRule(Regex("""(?i)\b(?:href|src|class|onclick)\s*=\s*["']"""), 4),
        WeightedRule(Regex("""(?i)</(?:html|body|div|script|style|section)>"""), 5)
    )

    private val CSS_RULES = listOf(
        WeightedRule(Regex("""@(?:media|keyframes|import|supports|font-face)\b"""), 7),
        WeightedRule(Regex(""":root\s*\{"""), 7),
        WeightedRule(Regex("""--[a-zA-Z0-9-]+\s*:\s*[^;]+;"""), 6),
        WeightedRule(Regex("""\b(?:display|flex-direction|justify-content|align-items|background-color|border-radius|font-size|grid-template-columns|box-shadow|z-index|font-weight|text-align)\s*:\s*[^;{]+;"""), 6),
        WeightedRule(Regex("""^\s*[.#][a-zA-Z][\w-]*\s*\{""", RegexOption.MULTILINE), 5)
    )

    private val JS_RULES = listOf(
        WeightedRule(Regex("""\b(?:const|let)\s+[A-Za-z_$][\w$]*\s*="""), 5),
        WeightedRule(Regex("""\b(?:async\s+)?function\s+[A-Za-z_$][\w$]*\s*\("""), 6),
        WeightedRule(Regex("""=>\s*\{"""), 5),
        WeightedRule(Regex("""\bconsole\.(?:log|warn|error)\s*\("""), 6),
        WeightedRule(Regex("""\b(?:document\.(?:getElementById|querySelector|createElement)|window\.)"""), 7),
        WeightedRule(Regex("""\bexport\s+(?:default\s+)?(?:const|function|class|async)\b"""), 6),
        WeightedRule(Regex("""\bimport\s+\{[^}]+\}\s+from\s+['"]"""), 7),
        WeightedRule(Regex("""\bmodule\.exports\b"""), 6),
        WeightedRule(Regex("""===|!==|\baddEventListener\s*\("""), 4)
    )

    private val TOML_RULES = listOf(
        WeightedRule(Regex("""^\s*\[(?:versions|libraries|plugins|bundles|package|dependencies)\]\s*$""", RegexOption.MULTILINE), 8),
        WeightedRule(Regex("""^\s*[A-Za-z0-9_.-]+\s*=\s*\{[^}\n]*(?:module|group|version\.ref|id)\s*=""", RegexOption.MULTILINE), 7),
        WeightedRule(Regex("""^\s*[A-Za-z0-9_.-]+\s*=\s*"[^"\n]*"\s*$""", RegexOption.MULTILINE), 3)
    )

    private val JAVA_RULES = listOf(
        WeightedRule(Regex("""\bpublic\s+static\s+void\s+main\s*\("""), 9),
        WeightedRule(Regex("""\bpublic\s+(?:final\s+|abstract\s+)?class\s+[A-Z]\w*"""), 6),
        WeightedRule(Regex("""\bprivate\s+final\s+[A-Z]\w*\s+\w+\s*;"""), 6),
        WeightedRule(Regex("""\bSystem\.out\.println\s*\("""), 7),
        WeightedRule(Regex("""@Override\b"""), 4),
        WeightedRule(Regex("""\b(?:implements|extends)\s+[A-Z]\w*"""), 4),
        WeightedRule(Regex("""^\s*(?:package|import)\s+[a-zA-Z_][\w.*]+\s*;\s*$""", RegexOption.MULTILINE), 6),
        WeightedRule(Regex("""\b(?:public|private|protected)\s+(?:static\s+)?(?:void|int|boolean|String|long|double)\s+\w+\s*\("""), 6)
    )

    private val JSON_KEY_VALUE_REGEX = Regex(""""[^"\n\\]+"\s*:\s*(?:"|\d|true|false|null|\{|\[)""")

    fun detect(
        code: String,
        hintLang: String? = null,
        filePath: String? = null
    ): CodeLanguage {
        // Priority 1: Explicit file path / extension
        if (!filePath.isNullOrBlank()) {
            val fileName = filePath.replace('\\', '/').substringAfterLast('/')
            val byFile = CodeLanguage.fromFileName(fileName)
            if (byFile != CodeLanguage.PLAIN) return byFile
        }

        // Priority 2: Explicit fence language hint
        if (!hintLang.isNullOrBlank()) {
            val byHint = fromHint(hintLang)
            if (byHint != CodeLanguage.PLAIN) return byHint
        }

        // Priority 3: Weighted content-based syntax classification
        return detectFromContent(code)
    }

    fun fromHint(hint: String): CodeLanguage {
        return when (hint.trim().lowercase()) {
            "kt", "kotlin" -> CodeLanguage.KOTLIN
            "java" -> CodeLanguage.JAVA
            "c", "h", "cpp", "cc", "cxx", "hpp", "c++", "cxx" -> CodeLanguage.CPP
            "xml" -> CodeLanguage.XML
            "gradle", "groovy", "kts" -> CodeLanguage.GRADLE
            "toml" -> CodeLanguage.TOML
            "json", "jsonc" -> CodeLanguage.JSON
            "html", "htm", "xhtml" -> CodeLanguage.HTML
            "css", "scss" -> CodeLanguage.CSS
            "js", "javascript", "mjs", "cjs", "ts", "typescript", "jsx", "tsx" -> CodeLanguage.JS
            "cmake" -> CodeLanguage.CMAKE
            else -> CodeLanguage.PLAIN
        }
    }

    fun detectFromContent(code: String): CodeLanguage {
        val trimmed = code.trim()
        if (trimmed.isEmpty()) return CodeLanguage.PLAIN

        val scores = LinkedHashMap<CodeLanguage, Int>()
        fun addScore(lang: CodeLanguage, rules: List<WeightedRule>) {
            var total = 0
            for (rule in rules) {
                if (rule.regex.containsMatchIn(trimmed)) {
                    total += rule.weight
                }
            }
            if (total > 0) scores[lang] = (scores[lang] ?: 0) + total
        }

        addScore(CodeLanguage.KOTLIN, KOTLIN_RULES)
        addScore(CodeLanguage.GRADLE, GRADLE_RULES)
        addScore(CodeLanguage.CPP, CPP_RULES)
        addScore(CodeLanguage.CMAKE, CMAKE_RULES)
        addScore(CodeLanguage.XML, XML_RULES)
        addScore(CodeLanguage.HTML, HTML_RULES)
        addScore(CodeLanguage.CSS, CSS_RULES)
        addScore(CodeLanguage.JS, JS_RULES)
        addScore(CodeLanguage.TOML, TOML_RULES)
        addScore(CodeLanguage.JAVA, JAVA_RULES)

        // JSON structural detection (strictly rejects JS/Kotlin/Java code blocks)
        val looksJsonEnvelope = (trimmed.startsWith("{") && trimmed.endsWith("}")) ||
            (trimmed.startsWith("[") && trimmed.endsWith("]"))
        if (looksJsonEnvelope && JSON_KEY_VALUE_REGEX.containsMatchIn(trimmed)) {
            val hasCodeKeywords = Regex("""\b(?:fun|class|function|const|let|var|return|import|#include)\b""").containsMatchIn(trimmed)
            if (!hasCodeKeywords && !trimmed.contains(';')) {
                scores[CodeLanguage.JSON] = (scores[CodeLanguage.JSON] ?: 0) + 12
            }
        }

        // Disambiguation: Kotlin vs Java (Kotlin lacks mandatory semicolons and uses fun/val)
        val ktScore = scores[CodeLanguage.KOTLIN] ?: 0
        val javaScore = scores[CodeLanguage.JAVA] ?: 0
        if (ktScore > 0 && javaScore > 0) {
            val hasKotlinOnly = Regex("""\b(?:fun\s+\w+|val\s+\w+|data\s+class|sealed\s+class|@Composable)\b""").containsMatchIn(trimmed)
            if (hasKotlinOnly) {
                scores[CodeLanguage.KOTLIN] = ktScore + 5
            }
        }

        // Disambiguation: Gradle KTS vs Kotlin
        val gradleScore = scores[CodeLanguage.GRADLE] ?: 0
        if (gradleScore >= 6) {
            scores[CodeLanguage.GRADLE] = gradleScore + 4
        }

        // Disambiguation: Android XML vs HTML
        val xmlScore = scores[CodeLanguage.XML] ?: 0
        val htmlScore = scores[CodeLanguage.HTML] ?: 0
        if (xmlScore > 0 && htmlScore > 0 && trimmed.contains("xmlns:android")) {
            scores[CodeLanguage.XML] = xmlScore + 6
        }

        // Disambiguation: Kotlin/JS import-only blocks without semicolons
        if (scores.isEmpty()) {
            val importLines = trimmed.lines().filter { it.trimStart().startsWith("import ") }
            if (importLines.isNotEmpty() && importLines.all { !it.trimEnd().endsWith(";") && !it.contains(" from ") }) {
                scores[CodeLanguage.KOTLIN] = 5
            }
        }

        val best = scores.entries.maxByOrNull { it.value }
        return if (best != null && best.value >= 4) best.key else CodeLanguage.PLAIN
    }
}
