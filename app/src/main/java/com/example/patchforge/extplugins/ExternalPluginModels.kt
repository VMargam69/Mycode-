package com.example.patchforge.extplugins

import androidx.compose.runtime.Immutable

enum class ExternalPluginType(val wireName: String, val label: String, val categoryLabel: String) {
    THEME("theme", "Theme", "Themes"),
    WEB_TOOL("web_tool", "Web Tool", "Tools"),
    ACODE_COMPAT("acode_compat", "Acode Compat (Beta)", "Acode Compat"),
    SNIPPETS("snippets", "Snippets", "Snippets"),
    GRAMMAR("grammar", "Grammar", "Grammars"),
    GRAMMAR_PACK("grammar_pack", "Language Pack", "Grammars"),
    WORKFLOW("workflow", "Workflow", "Workflows");

    companion object {
        fun fromWire(value: String?): ExternalPluginType? =
            entries.firstOrNull { it.wireName.equals(value?.trim(), ignoreCase = true) }
    }
}

enum class ExternalPluginPermission(val id: String, val label: String, val riskNote: String) {
    EDITOR_READ("editor.read", "Read Active File", "Can read the open file name and text in Sora Editor."),
    EDITOR_WRITE("editor.write", "Edit Active File", "Can replace text in the active tab (wrapped in Atomic Undo)."),
    TOAST("toast", "Show Notices", "Can display short status banner notifications."),
    CLIPBOARD("clipboard", "Copy to Clipboard", "Can copy generated text to your device clipboard.");

    companion object {
        val ALLOWED_IDS: Set<String> = entries.map { it.id }.toSet()

        fun fromId(id: String?): ExternalPluginPermission? =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) }
    }
}

@Immutable
data class GrammarPackLanguageEntry(
    val id: String,
    val name: String,
    val extensions: List<String> = emptyList(),
    val filenames: List<String> = emptyList(),
    val entry: String
)

@Immutable
data class ExternalPluginManifest(
    val id: String,
    val name: String,
    val version: String,
    val author: String,
    val description: String = "",
    val type: String,
    val entry: String,
    val icon: String = "",
    val permissions: List<String> = emptyList(),
    val minAppVersion: String = "1.0.0",
    val sha256: String? = null,
    val languages: List<GrammarPackLanguageEntry> = emptyList()
) {
    val pluginType: ExternalPluginType?
        get() = ExternalPluginType.fromWire(type)

    val parsedPermissions: Set<ExternalPluginPermission>
        get() = permissions.mapNotNull { ExternalPluginPermission.fromId(it) }.toSet()

    companion object {
        val ID_REGEX = Regex("""^[a-z0-9][a-z0-9._-]{1,63}$""")
        private val SHA256_REGEX = Regex("""^[0-9a-fA-F]{64}$""")

        fun parseAndValidate(rawJson: String): Result<ExternalPluginManifest> {
            val trimmed = rawJson.trim()
            if (trimmed.isEmpty()) {
                return Result.failure(IllegalArgumentException("plugin.json is empty."))
            }
            val obj = ExternalPluginJsonHelpers.parseObjectOrNull(trimmed)
                ?: return Result.failure(IllegalArgumentException("Invalid plugin.json format: expected JSON object."))

            val isAcodeCompat = com.example.patchforge.extplugins.acode.AcodeCompatAdapter.isAcodeManifestObject(obj)
            val id = with(ExternalPluginJsonHelpers) { obj.str("id").trim() }
            val name = with(ExternalPluginJsonHelpers) { obj.str("name").trim() }
            val version = with(ExternalPluginJsonHelpers) { obj.str("version").trim() }
            val author = if (isAcodeCompat) {
                com.example.patchforge.extplugins.acode.AcodeCompatAdapter.extractAuthor(obj)
            } else {
                with(ExternalPluginJsonHelpers) { obj.str("author").trim() }
            }
            val description = with(ExternalPluginJsonHelpers) { obj.str("description").trim() }
            val rawType = with(ExternalPluginJsonHelpers) { obj.str("type").trim() }
            val type = if (isAcodeCompat && rawType.isEmpty()) ExternalPluginType.ACODE_COMPAT.wireName else rawType
            val entry = if (isAcodeCompat) {
                com.example.patchforge.extplugins.acode.AcodeCompatAdapter.extractEntryPath(obj)
            } else {
                with(ExternalPluginJsonHelpers) { obj.str("entry").trim() }
            }
            val icon = with(ExternalPluginJsonHelpers) { obj.str("icon").trim() }
            val rawPermissions = with(ExternalPluginJsonHelpers) { obj.strList("permissions") }
            val permissions = if (isAcodeCompat && rawPermissions.isEmpty()) {
                com.example.patchforge.extplugins.acode.AcodeCompatAdapter.DEFAULT_ACODE_PERMISSIONS
            } else {
                rawPermissions
            }
            val minAppVersion = with(ExternalPluginJsonHelpers) { obj.str("minAppVersion", "1.0.0").trim() }
            val rawSha = with(ExternalPluginJsonHelpers) { obj.str("sha256").trim() }

            if (!ID_REGEX.matches(id)) {
                return Result.failure(
                    IllegalArgumentException(
                        "Invalid plugin id '$id'. Must match ^[a-z0-9][a-z0-9._-]{1,63}$."
                    )
                )
            }
            if (name.isEmpty()) {
                return Result.failure(IllegalArgumentException("plugin.json 'name' is required."))
            }
            if (version.isEmpty()) {
                return Result.failure(IllegalArgumentException("plugin.json 'version' is required."))
            }
            if (author.isEmpty()) {
                return Result.failure(IllegalArgumentException("plugin.json 'author' is required."))
            }
            val validType = ExternalPluginType.fromWire(type)
                ?: return Result.failure(
                    IllegalArgumentException(
                        "Unsupported plugin type '$type'. Allowed: theme, snippets, grammar, grammar_pack, web_tool, acode_compat, workflow."
                    )
                )
            val cleanEntry = entry.replace('\\', '/')
            if (cleanEntry.isEmpty() || cleanEntry.startsWith("/") || cleanEntry.contains("..") || cleanEntry.contains('\u0000')) {
                return Result.failure(IllegalArgumentException("Invalid or unsafe plugin.json 'entry' path: '$entry'."))
            }
            val parsedLanguages = mutableListOf<GrammarPackLanguageEntry>()
            val rawLanguagesArr = with(ExternalPluginJsonHelpers) { obj.arr("languages") }
            if (rawLanguagesArr != null) {
                for (item in rawLanguagesArr.items) {
                    val langObj = item as? SimpleJsonValue.Obj
                        ?: return Result.failure(IllegalArgumentException("Invalid entry in plugin.json 'languages' array."))
                    val langId = with(ExternalPluginJsonHelpers) { langObj.str("id").trim().lowercase() }
                    val langName = with(ExternalPluginJsonHelpers) { langObj.str("name").trim() }
                    val langEntry = with(ExternalPluginJsonHelpers) { langObj.str("entry").trim().replace('\\', '/') }
                    val langExts = with(ExternalPluginJsonHelpers) { langObj.strList("extensions") }
                        .map { it.trim().trimStart('.').lowercase() }
                        .filter { it.isNotEmpty() }
                        .distinct()
                    val langFiles = with(ExternalPluginJsonHelpers) { langObj.strList("filenames") }
                        .map { it.trim() }
                        .filter { it.isNotEmpty() && !it.contains('/') && !it.contains('\\') && !it.contains("..") }
                        .distinct()

                    if (langId.isEmpty() || !ID_REGEX.matches(langId)) {
                        return Result.failure(IllegalArgumentException("Invalid grammar_pack language id '$langId'."))
                    }
                    if (langName.isEmpty()) {
                        return Result.failure(IllegalArgumentException("grammar_pack language '$langId' is missing 'name'."))
                    }
                    if (langExts.isEmpty() && langFiles.isEmpty()) {
                        return Result.failure(
                            IllegalArgumentException("grammar_pack language '$langId' must declare at least one extension or filename.")
                        )
                    }
                    if (langEntry.isEmpty() || langEntry.startsWith("/") || langEntry.contains("..") || langEntry.contains('\u0000')) {
                        return Result.failure(
                            IllegalArgumentException("Invalid or unsafe grammar_pack entry path '$langEntry' for '$langId'.")
                        )
                    }
                    parsedLanguages.add(
                        GrammarPackLanguageEntry(
                            id = langId,
                            name = langName,
                            extensions = langExts,
                            filenames = langFiles,
                            entry = langEntry
                        )
                    )
                }
            }
            if (validType == ExternalPluginType.GRAMMAR_PACK && parsedLanguages.isEmpty()) {
                return Result.failure(
                    IllegalArgumentException("grammar_pack plugin.json must declare a non-empty 'languages' list.")
                )
            }
            val invalidPerms = permissions.filter { it.trim() !in ExternalPluginPermission.ALLOWED_IDS }
            if (invalidPerms.isNotEmpty()) {
                return Result.failure(
                    IllegalArgumentException(
                        "Unsupported permission(s) declared in plugin.json: ${invalidPerms.joinToString(", ")}"
                    )
                )
            }
            val cleanSha = rawSha.takeIf { it.isNotEmpty() }
            if (cleanSha != null && !SHA256_REGEX.matches(cleanSha)) {
                return Result.failure(IllegalArgumentException("Invalid SHA-256 format in plugin.json."))
            }

            return Result.success(
                ExternalPluginManifest(
                    id = id,
                    name = name,
                    version = version,
                    author = author,
                    description = description,
                    type = validType.wireName,
                    entry = cleanEntry,
                    icon = icon,
                    permissions = permissions.map { it.trim() }.distinct(),
                    minAppVersion = minAppVersion.ifBlank { "1.0.0" },
                    sha256 = cleanSha?.lowercase(),
                    languages = parsedLanguages
                )
            )
        }
    }
}

@Immutable
data class RegistryPluginEntry(
    val id: String,
    val name: String,
    val version: String,
    val author: String,
    val description: String = "",
    val type: String,
    val downloadUrl: String,
    val sizeBytes: Long = 0L,
    val icon: String = "",
    val permissions: List<String> = emptyList(),
    val sha256: String? = null
) {
    val pluginType: ExternalPluginType?
        get() = ExternalPluginType.fromWire(type)
}

@Immutable
data class ExternalPluginRegistryCatalog(
    val registryName: String = "PatchForge External Plugin Registry",
    val updatedAt: String = "",
    val plugins: List<RegistryPluginEntry> = emptyList()
)

@Immutable
data class InstalledExternalPlugin(
    val manifest: ExternalPluginManifest,
    val installDirPath: String,
    val enabled: Boolean,
    val sourceLabel: String,
    val sha256Hex: String,
    val installedSizeBytes: Long,
    val installedAtEpochMs: Long
) {
    val id: String get() = manifest.id
    val pluginType: ExternalPluginType get() = manifest.pluginType ?: ExternalPluginType.WEB_TOOL
}

@Immutable
data class ExternalThemeTokens(
    val pluginId: String,
    val themeName: String,
    val canvas: Int,
    val surface: Int,
    val text: Int,
    val keyword: Int,
    val string: Int,
    val comment: Int,
    val number: Int,
    val selection: Int,
    val lineHighlight: Int,
    val operator: Int? = null,
    val functionName: Int? = null
)

@Immutable
data class ExternalSnippetItem(
    val pluginId: String,
    val pluginName: String,
    val prefix: String,
    val title: String,
    val body: String,
    val languages: List<String> = emptyList()
)

@Immutable
data class ExternalGrammarSpec(
    val pluginId: String,
    val pluginName: String,
    val scopeName: String,
    val fileExtensions: Set<String>,
    val keywords: Set<String>,
    val lineComment: String? = "//",
    val blockCommentStart: String? = "/*",
    val blockCommentEnd: String? = "*/",
    val id: String = scopeName.substringAfterLast('.', pluginId).lowercase(),
    val displayName: String = pluginName,
    val exactFilenames: Set<String> = emptySet()
)

@Immutable
data class ExternalPluginStoreState(
    val registryUrl: String = ExternalPluginRegistryClient.DEFAULT_REGISTRY_URL,
    val explorePlugins: List<RegistryPluginEntry> = emptyList(),
    val installedPlugins: List<InstalledExternalPlugin> = emptyList(),
    val activeThemePluginId: String? = null,
    val activeThemeTokens: ExternalThemeTokens? = null,
    val externalSnippets: List<ExternalSnippetItem> = emptyList(),
    val externalGrammarsByExt: Map<String, ExternalGrammarSpec> = emptyMap(),
    val externalGrammarsByFilename: Map<String, ExternalGrammarSpec> = emptyMap(),
    val allExternalGrammars: List<ExternalGrammarSpec> = emptyList(),
    val isRefreshingRegistry: Boolean = false,
    val installingPluginId: String? = null,
    val installProgressPercent: Int = 0,
    val statusError: String? = null,
    val isUsingCachedRegistry: Boolean = false,
    val activeWebToolPlugin: InstalledExternalPlugin? = null
)

/**
 * Zero-dependency, pure-JVM RFC-8259 JSON parser (preserves UTF-8 / Odia / ZWJ / ZWNJ cleanly
 * with zero APK bloat and 100% compatibility in local JVM unit tests).
 */
internal sealed interface SimpleJsonValue {
    data class Obj(val entries: Map<String, SimpleJsonValue>) : SimpleJsonValue
    data class Arr(val items: List<SimpleJsonValue>) : SimpleJsonValue
    data class Str(val value: String) : SimpleJsonValue
    data class Num(val raw: String) : SimpleJsonValue
    data class Bool(val value: Boolean) : SimpleJsonValue
    data object Null : SimpleJsonValue
}

internal object ExternalPluginJsonHelpers {

    fun parseValueOrNull(raw: String): SimpleJsonValue? =
        runCatching { Parser(raw).parseRoot() }.getOrNull()

    fun parseObjectOrNull(raw: String): SimpleJsonValue.Obj? =
        parseValueOrNull(raw) as? SimpleJsonValue.Obj

    fun SimpleJsonValue.Obj.str(key: String, default: String = ""): String =
        (this.entries[key] as? SimpleJsonValue.Str)?.value ?: default

    fun SimpleJsonValue.Obj.bool(key: String, default: Boolean = false): Boolean =
        (this.entries[key] as? SimpleJsonValue.Bool)?.value ?: default

    fun SimpleJsonValue.Obj.long(key: String, default: Long = 0L): Long =
        when (val v = this.entries[key]) {
            is SimpleJsonValue.Num -> v.raw.toLongOrNull() ?: v.raw.toDoubleOrNull()?.toLong() ?: default
            is SimpleJsonValue.Str -> v.value.toLongOrNull() ?: default
            else -> default
        }

    fun SimpleJsonValue.Obj.arr(key: String): SimpleJsonValue.Arr? =
        this.entries[key] as? SimpleJsonValue.Arr

    fun SimpleJsonValue.Obj.obj(key: String): SimpleJsonValue.Obj? =
        this.entries[key] as? SimpleJsonValue.Obj

    fun SimpleJsonValue.Obj.strList(key: String): List<String> =
        arr(key)?.items?.mapNotNull { (it as? SimpleJsonValue.Str)?.value }.orEmpty()

    private class Parser(private val s: String) {
        private var pos = 0

        fun parseRoot(): SimpleJsonValue {
            skipWs()
            val v = parseValue()
            skipWs()
            if (pos != s.length) throw IllegalArgumentException("Trailing characters in JSON at $pos")
            return v
        }

        private fun parseValue(): SimpleJsonValue {
            skipWs()
            if (pos >= s.length) throw IllegalArgumentException("Unexpected end of JSON")
            return when (val c = s[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> SimpleJsonValue.Str(parseString())
                't', 'f' -> parseBool()
                'n' -> parseNull()
                '-', in '0'..'9' -> parseNumber()
                else -> throw IllegalArgumentException("Unexpected char '$c' at $pos")
            }
        }

        private fun parseObject(): SimpleJsonValue.Obj {
            pos++ // '{'
            skipWs()
            val map = LinkedHashMap<String, SimpleJsonValue>()
            if (pos < s.length && s[pos] == '}') {
                pos++
                return SimpleJsonValue.Obj(map)
            }
            while (pos < s.length) {
                skipWs()
                if (pos >= s.length || s[pos] != '"') throw IllegalArgumentException("Expected string key at $pos")
                val key = parseString()
                skipWs()
                if (pos >= s.length || s[pos] != ':') throw IllegalArgumentException("Expected ':' at $pos")
                pos++
                val value = parseValue()
                map[key] = value
                skipWs()
                if (pos < s.length && s[pos] == ',') {
                    pos++
                    skipWs()
                    if (pos < s.length && s[pos] == '}') { // tolerate trailing comma
                        pos++
                        break
                    }
                } else if (pos < s.length && s[pos] == '}') {
                    pos++
                    break
                } else {
                    throw IllegalArgumentException("Expected ',' or '}' at $pos")
                }
            }
            return SimpleJsonValue.Obj(map)
        }

        private fun parseArray(): SimpleJsonValue.Arr {
            pos++ // '['
            skipWs()
            val list = ArrayList<SimpleJsonValue>()
            if (pos < s.length && s[pos] == ']') {
                pos++
                return SimpleJsonValue.Arr(list)
            }
            while (pos < s.length) {
                list.add(parseValue())
                skipWs()
                if (pos < s.length && s[pos] == ',') {
                    pos++
                    skipWs()
                    if (pos < s.length && s[pos] == ']') {
                        pos++
                        break
                    }
                } else if (pos < s.length && s[pos] == ']') {
                    pos++
                    break
                } else {
                    throw IllegalArgumentException("Expected ',' or ']' at $pos")
                }
            }
            return SimpleJsonValue.Arr(list)
        }

        private fun parseString(): String {
            pos++ // opening '"'
            val sb = StringBuilder()
            while (pos < s.length) {
                val c = s[pos++]
                when (c) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= s.length) throw IllegalArgumentException("Unterminated escape")
                        when (val esc = s[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > s.length) throw IllegalArgumentException("Invalid unicode escape")
                                val hex = s.substring(pos, pos + 4)
                                sb.append(hex.toInt(16).toChar())
                                pos += 4
                            }
                            else -> sb.append(esc)
                        }
                    }
                    else -> sb.append(c)
                }
            }
            throw IllegalArgumentException("Unterminated string literal")
        }

        private fun parseBool(): SimpleJsonValue.Bool {
            return when {
                s.startsWith("true", pos) -> {
                    pos += 4
                    SimpleJsonValue.Bool(true)
                }
                s.startsWith("false", pos) -> {
                    pos += 5
                    SimpleJsonValue.Bool(false)
                }
                else -> throw IllegalArgumentException("Invalid boolean at $pos")
            }
        }

        private fun parseNull(): SimpleJsonValue.Null {
            if (!s.startsWith("null", pos)) throw IllegalArgumentException("Invalid null at $pos")
            pos += 4
            return SimpleJsonValue.Null
        }

        private fun parseNumber(): SimpleJsonValue.Num {
            val start = pos
            if (pos < s.length && s[pos] == '-') pos++
            while (pos < s.length && s[pos] in '0'..'9') pos++
            if (pos < s.length && s[pos] == '.') {
                pos++
                while (pos < s.length && s[pos] in '0'..'9') pos++
            }
            if (pos < s.length && (s[pos] == 'e' || s[pos] == 'E')) {
                pos++
                if (pos < s.length && (s[pos] == '+' || s[pos] == '-')) pos++
                while (pos < s.length && s[pos] in '0'..'9') pos++
            }
            return SimpleJsonValue.Num(s.substring(start, pos))
        }

        private fun skipWs() {
            while (pos < s.length && s[pos] in " \t\r\n") pos++
        }
    }
}
