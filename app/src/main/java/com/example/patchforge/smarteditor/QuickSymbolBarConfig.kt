package com.example.patchforge.smarteditor

import androidx.compose.runtime.Immutable

enum class QuickKeyActionType {
    INSERT_TEXT,
    SHIFT,
    TAB,
    CURSOR_LEFT,
    CURSOR_RIGHT,
    CURSOR_UP,
    CURSOR_DOWN,
    FIND,
    SAVE,
    UNDO,
    REDO,
    ESC,
    HIDE_KB,
    EMMET
}

@Immutable
data class QuickSymbolKey(
    val id: String,
    val label: String,
    val actionType: QuickKeyActionType = QuickKeyActionType.INSERT_TEXT,
    val insertText: String = ""
)

enum class QuickSymbolPreset(val id: String, val displayName: String) {
    KOTLIN_ANDROID("kotlin_android", "Kotlin / Android"),
    WEB_HTML_CSS_JS("web_html_css_js", "Web HTML/CSS/JS"),
    CPP_NDK("cpp_ndk", "C++ NDK")
}

@Immutable
data class QuickSymbolBarConfig(
    val presetId: String = QuickSymbolPreset.KOTLIN_ANDROID.id,
    val page1Keys: List<QuickSymbolKey> = defaultPage1Keys(),
    val page2Keys: List<QuickSymbolKey> = defaultPage2Keys(QuickSymbolPreset.KOTLIN_ANDROID)
) {
    companion object {
        fun defaultPage1Keys(): List<QuickSymbolKey> = listOf(
            QuickSymbolKey("shift", "SHIFT", QuickKeyActionType.SHIFT),
            QuickSymbolKey("tab", "TAB", QuickKeyActionType.TAB, "    "),
            QuickSymbolKey("left", "←", QuickKeyActionType.CURSOR_LEFT),
            QuickSymbolKey("right", "→", QuickKeyActionType.CURSOR_RIGHT),
            QuickSymbolKey("up", "↑", QuickKeyActionType.CURSOR_UP),
            QuickSymbolKey("down", "↓", QuickKeyActionType.CURSOR_DOWN),
            QuickSymbolKey("emmet", "⚡Emmet", QuickKeyActionType.EMMET),
            QuickSymbolKey("find", "Find", QuickKeyActionType.FIND),
            QuickSymbolKey("save", "Save", QuickKeyActionType.SAVE),
            QuickSymbolKey("undo", "↶", QuickKeyActionType.UNDO),
            QuickSymbolKey("redo", "↷", QuickKeyActionType.REDO),
            QuickSymbolKey("esc", "ESC", QuickKeyActionType.ESC),
            QuickSymbolKey("hide_kb", "⌄ KB", QuickKeyActionType.HIDE_KB)
        )

        fun defaultPage2Keys(preset: QuickSymbolPreset): List<QuickSymbolKey> = when (preset) {
            QuickSymbolPreset.KOTLIN_ANDROID -> listOf(
                sym("lbrace", "{"), sym("rbrace", "}"),
                sym("lparen", "("), sym("rparen", ")"),
                sym("lbrack", "["), sym("rbrack", "]"),
                sym("lt", "<"), sym("gt", ">"),
                sym("eq", "="), sym("colon", ":"),
                sym("semi", ";"), sym("dquote", "\""),
                sym("squote", "'"), sym("slash", "/"),
                sym("bslash", "\\"), sym("pipe", "|"),
                sym("amp", "&"), sym("bang", "!"),
                sym("plus", "+"), sym("minus", "-"),
                sym("arrow", "->"), sym("elvis", "?:"),
                sym("safe_call", "?.")
            )
            QuickSymbolPreset.WEB_HTML_CSS_JS -> listOf(
                sym("tag_open", "<"), sym("tag_close", ">"),
                sym("close_slash", "</"), sym("self_close", "/>"),
                sym("eq_quote", "=\"\""), sym("lbrace", "{"),
                sym("rbrace", "}"), sym("lparen", "("),
                sym("rparen", ")"), sym("lbrack", "["),
                sym("rbrack", "]"), sym("fat_arrow", "=>"),
                sym("const_eq", "==="), sym("colon", ":"),
                sym("semi", ";"), sym("hash", "#"),
                sym("dot", "."), sym("dquote", "\""),
                sym("squote", "'"), sym("backtick", "`"),
                sym("tpl_var", "\${}")
            )
            QuickSymbolPreset.CPP_NDK -> listOf(
                sym("lbrace", "{"), sym("rbrace", "}"),
                sym("lparen", "("), sym("rparen", ")"),
                sym("lbrack", "["), sym("rbrack", "]"),
                sym("scope", "::"), sym("ptr_arrow", "->"),
                sym("star", "*"), sym("amp", "&"),
                sym("lt", "<"), sym("gt", ">"),
                sym("shift_l", "<<"), sym("shift_r", ">>"),
                sym("semi", ";"), sym("eq", "="),
                sym("hash", "#"), sym("dquote", "\""),
                sym("squote", "'"), sym("slash", "/"),
                sym("bang", "!")
            )
        }

        private fun sym(id: String, text: String): QuickSymbolKey = QuickSymbolKey(
            id = "sym_$id",
            label = text,
            actionType = QuickKeyActionType.INSERT_TEXT,
            insertText = text
        )

        fun forPreset(preset: QuickSymbolPreset): QuickSymbolBarConfig = QuickSymbolBarConfig(
            presetId = preset.id,
            page1Keys = defaultPage1Keys(),
            page2Keys = defaultPage2Keys(preset)
        )
    }
}

/**
 * Pure-Kotlin config reducer & zero-dependency JSON serializer/deserializer
 * for the customizable Quick Symbol Bar (runs cleanly on both Android & pure JVM tests).
 */
object QuickSymbolBarConfigStore {

    fun addCustomKey(
        config: QuickSymbolBarConfig,
        pageIndex: Int,
        label: String,
        insertText: String
    ): QuickSymbolBarConfig {
        val cleanLabel = label.trim()
        val cleanInsert = insertText.ifEmpty { cleanLabel }
        if (cleanLabel.isEmpty()) return config
        val newKey = QuickSymbolKey(
            id = "custom_${System.nanoTime()}_${cleanLabel.hashCode()}",
            label = cleanLabel,
            actionType = QuickKeyActionType.INSERT_TEXT,
            insertText = cleanInsert
        )
        return if (pageIndex == 0) {
            config.copy(page1Keys = config.page1Keys + newKey)
        } else {
            config.copy(page2Keys = config.page2Keys + newKey)
        }
    }

    fun removeKey(config: QuickSymbolBarConfig, pageIndex: Int, keyId: String): QuickSymbolBarConfig {
        return if (pageIndex == 0) {
            val filtered = config.page1Keys.filterNot { it.id == keyId }
            if (filtered.isEmpty()) config else config.copy(page1Keys = filtered)
        } else {
            val filtered = config.page2Keys.filterNot { it.id == keyId }
            if (filtered.isEmpty()) config else config.copy(page2Keys = filtered)
        }
    }

    fun moveKey(config: QuickSymbolBarConfig, pageIndex: Int, fromIndex: Int, delta: Int): QuickSymbolBarConfig {
        val source = if (pageIndex == 0) config.page1Keys else config.page2Keys
        val targetIndex = fromIndex + delta
        if (fromIndex !in source.indices || targetIndex !in source.indices) return config
        val mutable = source.toMutableList()
        val item = mutable.removeAt(fromIndex)
        mutable.add(targetIndex, item)
        return if (pageIndex == 0) config.copy(page1Keys = mutable) else config.copy(page2Keys = mutable)
    }

    fun applyPreset(preset: QuickSymbolPreset): QuickSymbolBarConfig = QuickSymbolBarConfig.forPreset(preset)

    fun resetToDefaults(): QuickSymbolBarConfig = QuickSymbolBarConfig()

    fun toJson(config: QuickSymbolBarConfig): String {
        val sb = StringBuilder(1024)
        sb.append("{\"presetId\":\"").append(escapeJson(config.presetId)).append("\",")
        sb.append("\"page1\":").append(encodeKeys(config.page1Keys)).append(',')
        sb.append("\"page2\":").append(encodeKeys(config.page2Keys)).append('}')
        return sb.toString()
    }

    fun fromJson(rawJson: String?): QuickSymbolBarConfig {
        if (rawJson.isNullOrBlank()) return QuickSymbolBarConfig()
        return runCatching {
            val parsed = MiniJsonParser(rawJson).parseValue() as? Map<*, *> ?: return QuickSymbolBarConfig()
            val presetId = (parsed["presetId"] as? String)?.ifBlank { QuickSymbolPreset.KOTLIN_ANDROID.id }
                ?: QuickSymbolPreset.KOTLIN_ANDROID.id
            val p1 = decodeKeys(parsed["page1"] as? List<*>).ifEmpty { QuickSymbolBarConfig.defaultPage1Keys() }
            val p2 = decodeKeys(parsed["page2"] as? List<*>).ifEmpty {
                QuickSymbolBarConfig.defaultPage2Keys(QuickSymbolPreset.KOTLIN_ANDROID)
            }
            QuickSymbolBarConfig(presetId = presetId, page1Keys = p1, page2Keys = p2)
        }.getOrElse { QuickSymbolBarConfig() }
    }

    private fun encodeKeys(keys: List<QuickSymbolKey>): String {
        return keys.joinToString(prefix = "[", postfix = "]", separator = ",") { key ->
            buildString {
                append("{\"id\":\"").append(escapeJson(key.id)).append("\",")
                append("\"label\":\"").append(escapeJson(key.label)).append("\",")
                append("\"actionType\":\"").append(key.actionType.name).append("\",")
                append("\"insertText\":\"").append(escapeJson(key.insertText)).append("\"}")
            }
        }
    }

    private fun decodeKeys(list: List<*>?): List<QuickSymbolKey> {
        if (list == null) return emptyList()
        val out = ArrayList<QuickSymbolKey>(list.size)
        list.forEachIndexed { idx, elem ->
            val obj = elem as? Map<*, *> ?: return@forEachIndexed
            val id = (obj["id"] as? String)?.ifBlank { "key_$idx" } ?: "key_$idx"
            val label = (obj["label"] as? String)?.ifBlank { null } ?: return@forEachIndexed
            val actionName = (obj["actionType"] as? String) ?: QuickKeyActionType.INSERT_TEXT.name
            val actionType = runCatching { QuickKeyActionType.valueOf(actionName) }
                .getOrDefault(QuickKeyActionType.INSERT_TEXT)
            val insertText = (obj["insertText"] as? String) ?: ""
            out.add(QuickSymbolKey(id = id, label = label, actionType = actionType, insertText = insertText))
        }
        return out
    }

    internal fun escapeJson(s: String): String {
        val sb = StringBuilder(s.length + 8)
        for (ch in s) {
            when (ch) {
                '\\' -> sb.append("\\\\")
                '"' -> sb.append("\\\"")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                else -> if (ch.code < 0x20) {
                    sb.append("\\u%04x".format(ch.code))
                } else {
                    sb.append(ch)
                }
            }
        }
        return sb.toString()
    }
}

/**
 * Compact pure-Kotlin RFC-8259 JSON parser shared across Stage 12 pure-JVM components
 * (Quick Symbol Bar config & LSP JSON-RPC 2.0 messages) with zero Android dependencies.
 */
internal class MiniJsonParser(private val input: String) {
    private var pos = 0

    fun parseValue(): Any? {
        skipWhitespace()
        if (pos >= input.length) return null
        return when (input[pos]) {
            '{' -> parseObject()
            '[' -> parseArray()
            '"' -> parseString()
            't', 'f' -> parseBoolean()
            'n' -> parseNull()
            else -> parseNumber()
        }
    }

    private fun parseObject(): Map<String, Any?> {
        pos++ // '{'
        val map = LinkedHashMap<String, Any?>()
        skipWhitespace()
        if (pos < input.length && input[pos] == '}') {
            pos++
            return map
        }
        while (pos < input.length) {
            skipWhitespace()
            val key = parseString()
            skipWhitespace()
            if (pos >= input.length || input[pos] != ':') throw IllegalArgumentException("Expected ':' at $pos")
            pos++
            val value = parseValue()
            map[key] = value
            skipWhitespace()
            if (pos < input.length && input[pos] == ',') {
                pos++
            } else if (pos < input.length && input[pos] == '}') {
                pos++
                return map
            } else {
                throw IllegalArgumentException("Unexpected char in object at $pos")
            }
        }
        throw IllegalArgumentException("Unterminated JSON object")
    }

    private fun parseArray(): List<Any?> {
        pos++ // '['
        val list = ArrayList<Any?>()
        skipWhitespace()
        if (pos < input.length && input[pos] == ']') {
            pos++
            return list
        }
        while (pos < input.length) {
            list.add(parseValue())
            skipWhitespace()
            if (pos < input.length && input[pos] == ',') {
                pos++
            } else if (pos < input.length && input[pos] == ']') {
                pos++
                return list
            } else {
                throw IllegalArgumentException("Unexpected char in array at $pos")
            }
        }
        throw IllegalArgumentException("Unterminated JSON array")
    }

    private fun parseString(): String {
        if (pos >= input.length || input[pos] != '"') throw IllegalArgumentException("Expected '\"' at $pos")
        pos++
        val sb = StringBuilder()
        while (pos < input.length) {
            val c = input[pos++]
            when (c) {
                '"' -> return sb.toString()
                '\\' -> {
                    if (pos >= input.length) throw IllegalArgumentException("Unterminated escape")
                    when (val esc = input[pos++]) {
                        '"' -> sb.append('"')
                        '\\' -> sb.append('\\')
                        '/' -> sb.append('/')
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            if (pos + 4 > input.length) throw IllegalArgumentException("Bad \\u escape")
                            val code = input.substring(pos, pos + 4).toInt(16)
                            sb.append(code.toChar())
                            pos += 4
                        }
                        else -> sb.append(esc)
                    }
                }
                else -> sb.append(c)
            }
        }
        throw IllegalArgumentException("Unterminated JSON string")
    }

    private fun parseBoolean(): Boolean {
        return if (input.startsWith("true", pos)) {
            pos += 4; true
        } else if (input.startsWith("false", pos)) {
            pos += 5; false
        } else {
            throw IllegalArgumentException("Invalid boolean at $pos")
        }
    }

    private fun parseNull(): Any? {
        if (input.startsWith("null", pos)) {
            pos += 4
            return null
        }
        throw IllegalArgumentException("Invalid null at $pos")
    }

    private fun parseNumber(): Number {
        val start = pos
        if (pos < input.length && input[pos] == '-') pos++
        while (pos < input.length && input[pos].isDigit()) pos++
        var isFloat = false
        if (pos < input.length && input[pos] == '.') {
            isFloat = true
            pos++
            while (pos < input.length && input[pos].isDigit()) pos++
        }
        if (pos < input.length && (input[pos] == 'e' || input[pos] == 'E')) {
            isFloat = true
            pos++
            if (pos < input.length && (input[pos] == '+' || input[pos] == '-')) pos++
            while (pos < input.length && input[pos].isDigit()) pos++
        }
        val raw = input.substring(start, pos)
        return if (isFloat) raw.toDouble() else raw.toLong()
    }

    private fun skipWhitespace() {
        while (pos < input.length && input[pos] in charArrayOf(' ', '\t', '\r', '\n')) pos++
    }
}
