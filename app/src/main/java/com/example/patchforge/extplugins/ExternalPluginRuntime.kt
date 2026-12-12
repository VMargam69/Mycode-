package com.example.patchforge.extplugins

import android.webkit.JavascriptInterface
import java.io.File
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

/**
 * Resolves relative paths strictly inside a plugin's installation root directory (`filesDir/plugins/<id>/`).
 * Blocks `..` traversal, NUL bytes, absolute paths, and symlink/canonical escapes.
 */
object PluginAssetPathResolver {
    const val VIRTUAL_HOST = "plugin.patchforge.local"

    fun buildEntryUrl(pluginId: String, entryPath: String): String {
        val cleanEntry = entryPath.trim().replace('\\', '/').trimStart('/')
        return "https://$VIRTUAL_HOST/$pluginId/$cleanEntry"
    }

    fun resolveConfinedFile(pluginRootDir: File, relativePath: String): File? {
        val decoded = runCatching {
            URLDecoder.decode(relativePath, StandardCharsets.UTF_8.name())
        }.getOrElse { relativePath }
        val normalized = decoded.trim().replace('\\', '/').trimStart('/')
        if (normalized.isEmpty() || normalized.contains('\u0000') || normalized.contains("..")) {
            return null
        }
        val segments = normalized.split('/')
        if (segments.any { it.isEmpty() || it == "." || it == ".." }) {
            return null
        }
        val canonicalRoot = runCatching { pluginRootDir.canonicalPath }.getOrNull() ?: return null
        val target = File(pluginRootDir, normalized)
        val canonicalTarget = runCatching { target.canonicalPath }.getOrNull() ?: return null
        if (!canonicalTarget.startsWith(canonicalRoot + File.separator)) {
            return null
        }
        return if (target.exists() && target.isFile) target else null
    }

    fun mimeTypeFor(path: String): String {
        val ext = path.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "html", "htm" -> "text/html"
            "js", "mjs" -> "application/javascript"
            "css" -> "text/css"
            "json" -> "application/json"
            "svg" -> "image/svg+xml"
            "png" -> "image/png"
            "jpg", "jpeg" -> "image/jpeg"
            "webp" -> "image/webp"
            "woff2" -> "font/woff2"
            "woff" -> "font/woff"
            "ttf" -> "font/ttf"
            "txt", "md" -> "text/plain"
            else -> "application/octet-stream"
        }
    }
}

/**
 * Pure-JVM parser for external `theme.json` plugin payloads (zero dependency on `android.graphics.Color`).
 */
object ExternalThemeLoader {

    fun parseHexColorArgb(raw: String?): Int? {
        val trimmed = raw?.trim()?.removePrefix("#") ?: return null
        return when (trimmed.length) {
            6 -> {
                val rgb = trimmed.toLongOrNull(16) ?: return null
                (0xFF000000L or rgb).toInt()
            }
            8 -> {
                val argb = trimmed.toLongOrNull(16) ?: return null
                argb.toInt()
            }
            else -> null
        }
    }

    fun parseThemeJson(
        pluginId: String,
        fallbackName: String,
        rawJson: String
    ): Result<ExternalThemeTokens> {
        val obj = ExternalPluginJsonHelpers.parseObjectOrNull(rawJson)
            ?: return Result.failure(IllegalArgumentException("theme.json must be a valid JSON object."))

        val colorsObj = with(ExternalPluginJsonHelpers) { obj.obj("colors") } ?: obj
        fun reqColor(key: String, altKey: String? = null): Int? {
            val raw = with(ExternalPluginJsonHelpers) {
                colorsObj.str(key).ifBlank { altKey?.let { colorsObj.str(it) }.orEmpty() }
            }
            return parseHexColorArgb(raw)
        }

        val canvas = reqColor("canvas", "background")
            ?: return Result.failure(IllegalArgumentException("theme.json is missing a valid '#RRGGBB' canvas color."))
        val surface = reqColor("surface", "gutter") ?: canvas
        val text = reqColor("text", "foreground")
            ?: return Result.failure(IllegalArgumentException("theme.json is missing a valid '#RRGGBB' text color."))
        val keyword = reqColor("keyword") ?: 0xFFC084FC.toInt()
        val string = reqColor("string", "literal") ?: 0xFF34D399.toInt()
        val comment = reqColor("comment") ?: 0xFF64748B.toInt()
        val number = reqColor("number") ?: 0xFFFBBF24.toInt()
        val selection = reqColor("selection") ?: 0xFF283066.toInt()
        val lineHighlight = reqColor("lineHighlight", "currentLine") ?: surface
        val operator = reqColor("operator")
        val functionName = reqColor("functionName", "function")
        val name = with(ExternalPluginJsonHelpers) { obj.str("name", fallbackName).ifBlank { fallbackName } }

        return Result.success(
            ExternalThemeTokens(
                pluginId = pluginId,
                themeName = name,
                canvas = canvas,
                surface = surface,
                text = text,
                keyword = keyword,
                string = string,
                comment = comment,
                number = number,
                selection = selection,
                lineHighlight = lineHighlight,
                operator = operator,
                functionName = functionName
            )
        )
    }
}

/**
 * Pure-JVM parser for external `snippets.json` plugins.
 * Supports both PatchForge array schema (`[{"prefix","title","body","languages"}]`)
 * and standard VS Code snippet map schema (`{"Title": {"prefix": "...", "body": ["..."]}}`).
 */
object ExternalSnippetLoader {

    fun parseSnippetsJson(
        pluginId: String,
        pluginName: String,
        rawJson: String
    ): Result<List<ExternalSnippetItem>> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("snippets.json is empty."))
        }
        val root = ExternalPluginJsonHelpers.parseValueOrNull(trimmed)
            ?: return Result.failure(IllegalArgumentException("Invalid snippets.json syntax."))

        val items = mutableListOf<ExternalSnippetItem>()
        when (root) {
            is SimpleJsonValue.Arr -> {
                for (el in root.items) {
                    val obj = el as? SimpleJsonValue.Obj ?: continue
                    extractSnippetObject(pluginId, pluginName, fallbackTitle = "", obj = obj)?.let { items.add(it) }
                }
            }
            is SimpleJsonValue.Obj -> {
                val nestedArray = with(ExternalPluginJsonHelpers) { root.arr("snippets") }
                if (nestedArray != null) {
                    for (el in nestedArray.items) {
                        val obj = el as? SimpleJsonValue.Obj ?: continue
                        extractSnippetObject(pluginId, pluginName, fallbackTitle = "", obj = obj)?.let { items.add(it) }
                    }
                } else {
                    for ((key, value) in root.entries) {
                        val obj = value as? SimpleJsonValue.Obj ?: continue
                        extractSnippetObject(pluginId, pluginName, fallbackTitle = key, obj = obj)?.let { items.add(it) }
                    }
                }
            }
            else -> return Result.failure(IllegalArgumentException("snippets.json must be a JSON array or object."))
        }

        if (items.isEmpty()) {
            return Result.failure(IllegalArgumentException("No valid snippets found in snippets.json."))
        }
        return Result.success(items)
    }

    private fun extractSnippetObject(
        pluginId: String,
        pluginName: String,
        fallbackTitle: String,
        obj: SimpleJsonValue.Obj
    ): ExternalSnippetItem? {
        val prefix = with(ExternalPluginJsonHelpers) { obj.str("prefix").trim() }
        val title = with(ExternalPluginJsonHelpers) { obj.str("title").trim() }
            .ifBlank { fallbackTitle.ifBlank { prefix } }

        val bodyElement = obj.entries["body"] ?: return null
        val body = when (bodyElement) {
            is SimpleJsonValue.Str -> bodyElement.value
            is SimpleJsonValue.Arr -> bodyElement.items
                .mapNotNull { (it as? SimpleJsonValue.Str)?.value }
                .joinToString("\n")
            else -> ""
        }
        if (body.isEmpty() || (prefix.isEmpty() && title.isEmpty())) return null

        val langs = with(ExternalPluginJsonHelpers) { obj.strList("languages") }
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }

        return ExternalSnippetItem(
            pluginId = pluginId,
            pluginName = pluginName,
            prefix = prefix.ifBlank { title.lowercase().replace(' ', '_') },
            title = title.ifBlank { prefix },
            body = body,
            languages = langs
        )
    }
}

/**
 * Pure-JVM TextMate `.tmLanguage.json` grammar parser for zero-bloat external syntax highlighting.
 * Extracts file extensions (`fileTypes`), scopeName, keyword word-lists from regex matches, and comment markers.
 */
object ExternalGrammarLoader {
    private val WORD_ALT_REGEX = Regex("""\\b\(([A-Za-z0-9_|.-]+)\)\\b""")
    private val SIMPLE_WORD_REGEX = Regex("""^[A-Za-z_][A-Za-z0-9_-]{1,32}$""")

    fun parseTmLanguageJson(
        pluginId: String,
        pluginName: String,
        rawJson: String,
        overrideId: String? = null,
        overrideName: String? = null,
        extraExtensions: Collection<String> = emptyList(),
        extraFilenames: Collection<String> = emptyList()
    ): Result<ExternalGrammarSpec> {
        val obj = ExternalPluginJsonHelpers.parseObjectOrNull(rawJson)
            ?: return Result.failure(IllegalArgumentException("Grammar file must be a valid .tmLanguage.json object."))

        val scopeName = with(ExternalPluginJsonHelpers) { obj.str("scopeName").trim() }
        if (scopeName.isEmpty()) {
            return Result.failure(IllegalArgumentException("Grammar file is missing 'scopeName'."))
        }

        val exts = mutableSetOf<String>()
        val rawFileTypes = with(ExternalPluginJsonHelpers) {
            obj.strList("fileTypes").ifEmpty { obj.strList("fileExtensions") }
        }
        (rawFileTypes + extraExtensions).forEach { raw ->
            val ext = raw.trim().trimStart('.').lowercase()
            if (ext.isNotEmpty()) exts.add(ext)
        }
        val exactFiles = extraFilenames.map { it.trim() }.filter { it.isNotEmpty() }.toMutableSet()
        with(ExternalPluginJsonHelpers) { obj.strList("filenames") }.forEach { f ->
            f.trim().takeIf { it.isNotEmpty() }?.let { exactFiles.add(it) }
        }

        if (exts.isEmpty() && exactFiles.isEmpty()) {
            val inferred = scopeName.substringAfterLast('.', "").lowercase()
            if (inferred.isNotEmpty()) exts.add(inferred)
        }
        if (exts.isEmpty() && exactFiles.isEmpty()) {
            return Result.failure(IllegalArgumentException("Grammar file must declare at least one extension in 'fileTypes'."))
        }

        val keywords = mutableSetOf<String>()
        var lineComment: String? = "//"
        var blockStart: String? = "/*"
        var blockEnd: String? = "*/"

        with(ExternalPluginJsonHelpers) { obj.strList("keywords") }.forEach { tok ->
            tok.trim().takeIf { it.isNotEmpty() }?.let { keywords.add(it) }
        }
        (obj.entries["lineComment"] as? SimpleJsonValue.Str)?.value?.let { lineComment = it.ifBlank { null } }
        (obj.entries["blockCommentStart"] as? SimpleJsonValue.Str)?.value?.let { blockStart = it.ifBlank { null } }
        (obj.entries["blockCommentEnd"] as? SimpleJsonValue.Str)?.value?.let { blockEnd = it.ifBlank { null } }

        fun inspectPatternObject(patternObj: SimpleJsonValue.Obj) {
            val name = with(ExternalPluginJsonHelpers) { patternObj.str("name").lowercase() }
            val match = with(ExternalPluginJsonHelpers) { patternObj.str("match") }
            val begin = with(ExternalPluginJsonHelpers) { patternObj.str("begin") }
            val end = with(ExternalPluginJsonHelpers) { patternObj.str("end") }

            if (name.contains("keyword") || name.contains("storage") || name.contains("constant.language") || name.contains("support.type")) {
                WORD_ALT_REGEX.findAll(match).forEach { m ->
                    m.groupValues[1].split('|').forEach { tok ->
                        val cleaned = tok.trim()
                        if (SIMPLE_WORD_REGEX.matches(cleaned)) keywords.add(cleaned)
                    }
                }
            }
            if (name.contains("comment.line")) {
                when {
                    match.contains("#") || begin.contains("#") -> lineComment = "#"
                    match.contains("--") || begin.contains("--") -> lineComment = "--"
                    match.contains("//") || begin.contains("//") -> lineComment = "//"
                }
            }
            if (name.contains("comment.block") && begin.isNotEmpty() && end.isNotEmpty()) {
                if (begin.contains("/*") && end.contains("*/")) {
                    blockStart = "/*"
                    blockEnd = "*/"
                }
            }

            with(ExternalPluginJsonHelpers) { patternObj.arr("patterns") }?.items?.forEach { child ->
                (child as? SimpleJsonValue.Obj)?.let { inspectPatternObject(it) }
            }
        }

        with(ExternalPluginJsonHelpers) { obj.arr("patterns") }?.items?.forEach { el ->
            (el as? SimpleJsonValue.Obj)?.let { inspectPatternObject(it) }
        }
        with(ExternalPluginJsonHelpers) { obj.obj("repository") }?.entries?.values?.forEach { el ->
            (el as? SimpleJsonValue.Obj)?.let { inspectPatternObject(it) }
        }

        val resolvedId = overrideId?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
            ?: scopeName.substringAfterLast('.', pluginId).lowercase()
        val resolvedDisplayName = overrideName?.trim()?.takeIf { it.isNotEmpty() }
            ?: with(ExternalPluginJsonHelpers) { obj.str("name").trim() }.ifBlank { pluginName }

        return Result.success(
            ExternalGrammarSpec(
                pluginId = pluginId,
                pluginName = pluginName,
                scopeName = scopeName,
                fileExtensions = exts,
                keywords = keywords,
                lineComment = lineComment,
                blockCommentStart = blockStart,
                blockCommentEnd = blockEnd,
                id = resolvedId,
                displayName = resolvedDisplayName,
                exactFilenames = exactFiles
            )
        )
    }

    /**
     * Loads one or more [ExternalGrammarSpec] definitions from either a single `grammar` plugin
     * or a multi-language `grammar_pack` plugin.
     */
    fun loadGrammarsFromPlugin(
        plugin: InstalledExternalPlugin,
        readRelativeUtf8: (String) -> String?
    ): List<ExternalGrammarSpec> {
        return when (plugin.pluginType) {
            ExternalPluginType.GRAMMAR -> {
                val raw = readRelativeUtf8(plugin.manifest.entry) ?: return emptyList()
                parseTmLanguageJson(
                    pluginId = plugin.id,
                    pluginName = plugin.manifest.name,
                    rawJson = raw
                ).getOrNull()?.let { listOf(it) } ?: emptyList()
            }
            ExternalPluginType.GRAMMAR_PACK -> {
                plugin.manifest.languages.mapNotNull { lang ->
                    val raw = readRelativeUtf8(lang.entry) ?: return@mapNotNull null
                    parseTmLanguageJson(
                        pluginId = plugin.id,
                        pluginName = plugin.manifest.name,
                        rawJson = raw,
                        overrideId = lang.id,
                        overrideName = lang.name,
                        extraExtensions = lang.extensions,
                        extraFilenames = lang.filenames
                    ).getOrNull()
                }
            }
            else -> emptyList()
        }
    }

    /**
     * Resolves an external grammar for a file with precedence:
     * 1. Explicit manual mode override (`manualModeId`)
     * 2. Exact filename match (e.g., `Makefile`, `CMakeLists.txt`, `Dockerfile`, `.gitignore`)
     * 3. Lowercased file extension match (e.g., `yaml`, `py`, `rs`, `svelte`)
     */
    fun resolveGrammarForFile(
        fileName: String,
        manualModeId: String?,
        allGrammars: List<ExternalGrammarSpec>,
        byFilename: Map<String, ExternalGrammarSpec>,
        byExt: Map<String, ExternalGrammarSpec>
    ): ExternalGrammarSpec? {
        if (!manualModeId.isNullOrBlank()) {
            return allGrammars.firstOrNull { it.id.equals(manualModeId, ignoreCase = true) }
        }
        val baseName = fileName.substringAfterLast('/').substringAfterLast('\\')
        byFilename[baseName]?.let { return it }
        byFilename[baseName.lowercase()]?.let { return it }
        val ext = baseName.substringAfterLast('.', "").lowercase()
        if (ext.isNotEmpty() && baseName.contains('.')) {
            byExt[ext]?.let { return it }
        }
        return null
    }
}

/**
 * Permission-checked JS Bridge exposed to sandboxed `web_tool` plugins as `window.PatchForge`.
 * Strictly enforces permissions declared in `plugin.json` (`editor.read`, `editor.write`, `toast`, `clipboard`).
 * Zero access to `SecureTokenStore`, tokens, passwords, or arbitrary device paths.
 */
class PatchForgeJsBridge(
    private val grantedPermissions: Set<ExternalPluginPermission>,
    private val readActiveFileName: () -> String,
    private val readActiveFileContent: () -> String,
    private val writeActiveFileContent: (String) -> Boolean,
    private val onShowToast: (String) -> Unit,
    private val onCopyToClipboard: (String) -> Unit
) {
    @JavascriptInterface
    fun hasPermission(permissionId: String?): Boolean {
        val perm = ExternalPluginPermission.fromId(permissionId) ?: return false
        return perm in grantedPermissions
    }

    @JavascriptInterface
    fun getActiveFileName(): String {
        if (ExternalPluginPermission.EDITOR_READ !in grantedPermissions) return ""
        return runCatching { readActiveFileName() }.getOrDefault("")
    }

    @JavascriptInterface
    fun getActiveFileContent(): String {
        if (ExternalPluginPermission.EDITOR_READ !in grantedPermissions) return ""
        return runCatching { readActiveFileContent() }.getOrDefault("")
    }

    @JavascriptInterface
    fun replaceActiveFileContent(newText: String?): Boolean {
        if (ExternalPluginPermission.EDITOR_WRITE !in grantedPermissions) return false
        val safeText = newText ?: return false
        return runCatching { writeActiveFileContent(safeText) }.getOrDefault(false)
    }

    @JavascriptInterface
    fun showToast(message: String?): Boolean {
        if (ExternalPluginPermission.TOAST !in grantedPermissions) return false
        val trimmed = message?.trim()?.take(240) ?: return false
        if (trimmed.isEmpty()) return false
        onShowToast(trimmed)
        return true
    }

    @JavascriptInterface
    fun copyText(text: String?): Boolean {
        if (ExternalPluginPermission.CLIPBOARD !in grantedPermissions) return false
        val payload = text ?: return false
        onCopyToClipboard(payload)
        return true
    }
}
