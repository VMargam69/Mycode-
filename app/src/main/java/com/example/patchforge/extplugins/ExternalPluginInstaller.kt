package com.example.patchforge.extplugins

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Security-hardened External Plugin Package Installer (`filesDir/plugins/<plugin_id>/`).
 * - Supports 1-tap HTTPS download from allowlisted GitHub/jsDelivr hosts AND offline local `.zip` SAF import.
 * - Enforces 10 MB archive cap, optional SHA-256 checksum verification, canonical Zip-Slip confinement,
 *   Play-policy DCL rejection (blocks `.dex`, `.jar`, `.so`, `.apk` inside plugin zips),
 *   strict `plugin.json` validation, and `entry` file presence check.
 * - Also includes an on-demand Sample Plugin ZIP generator for instant offline testing.
 */
class ExternalPluginInstaller(private val pluginsRootDir: File) {

    companion object {
        const val MAX_ARCHIVE_BYTES: Long = 10L * 1024L * 1024L // 10 MB archive cap
        private const val MAX_EXTRACTED_BYTES: Long = 25L * 1024L * 1024L
        private const val MAX_ZIP_ENTRIES: Int = 400
        private const val MANIFEST_FILE = "plugin.json"
        private const val META_FILE = ".patchforge-plugin-meta.json"
        private val BLOCKED_EXECUTABLE_EXTENSIONS = setOf(".dex", ".jar", ".so", ".apk", ".oat", ".odex")

        fun computeSha256Hex(bytes: ByteArray): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
            val sb = StringBuilder(digest.size * 2)
            for (b in digest) sb.append("%02x".format(b.toInt() and 0xFF))
            return sb.toString()
        }

        private fun normalizeSha256(raw: String?): String? =
            raw?.trim()?.lowercase()?.replace(Regex("""\s+"""), "")?.takeIf { it.isNotEmpty() }

        private fun escapeJson(s: String): String = buildString(s.length + 8) {
            for (c in s) {
                when (c) {
                    '\\' -> append("\\\\")
                    '"' -> append("\\\"")
                    '\n' -> append("\\n")
                    '\r' -> append("\\r")
                    '\t' -> append("\\t")
                    else -> append(c)
                }
            }
        }
    }

    /**
     * Downloads a plugin `.zip` from an allowlisted HTTPS GitHub/jsDelivr URL and installs atomically.
     */
    suspend fun installFromHttpsUrl(
        downloadUrl: String,
        expectedSha256: String? = null,
        onProgressPercent: (Int) -> Unit = {}
    ): Result<InstalledExternalPlugin> = withContext(Dispatchers.IO) {
        val urlErr = ExternalPluginRegistryClient.validateTrustedHttpsUrl(downloadUrl)
        if (urlErr != null) {
            return@withContext Result.failure(SecurityException(urlErr))
        }

        pluginsRootDir.mkdirs()
        val tempZip = File.createTempFile("pf_ext_plugin_", ".zip", pluginsRootDir)
        try {
            var currentUrl = downloadUrl.trim()
            var connection: HttpURLConnection? = null
            var redirects = 0
            while (redirects < 4) {
                val hopErr = ExternalPluginRegistryClient.validateTrustedHttpsUrl(currentUrl)
                if (hopErr != null) {
                    return@withContext Result.failure(SecurityException("Redirect blocked: $hopErr"))
                }
                val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    instanceFollowRedirects = false
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    setRequestProperty("User-Agent", "PatchForge-IDE/10.0")
                    setRequestProperty("Accept", "application/zip, application/octet-stream, */*")
                }
                val code = conn.responseCode
                if (code in 301..308) {
                    val loc = conn.getHeaderField("Location")
                    conn.disconnect()
                    if (loc.isNullOrBlank()) {
                        return@withContext Result.failure(IllegalStateException("Plugin redirect missing Location header."))
                    }
                    currentUrl = URI(currentUrl).resolve(loc).toString()
                    redirects++
                    continue
                }
                connection = conn
                break
            }

            val activeConn = connection
                ?: return@withContext Result.failure(IllegalStateException("Too many redirects while downloading plugin."))

            try {
                val status = activeConn.responseCode
                if (status !in 200..299) {
                    return@withContext Result.failure(IllegalStateException("Plugin download failed (HTTP $status)."))
                }
                val contentLength = activeConn.contentLengthLong
                if (contentLength > MAX_ARCHIVE_BYTES) {
                    return@withContext Result.failure(
                        IllegalArgumentException("Plugin archive exceeds 10 MB safety cap.")
                    )
                }

                val digest = MessageDigest.getInstance("SHA-256")
                var totalRead = 0L
                activeConn.inputStream.use { inp ->
                    FileOutputStream(tempZip).use { fos ->
                        val buf = ByteArray(16 * 1024)
                        while (true) {
                            val n = inp.read(buf)
                            if (n <= 0) break
                            totalRead += n
                            if (totalRead > MAX_ARCHIVE_BYTES) {
                                return@withContext Result.failure(
                                    IllegalArgumentException("Download aborted: plugin archive exceeds 10 MB safety cap.")
                                )
                            }
                            digest.update(buf, 0, n)
                            fos.write(buf, 0, n)
                            if (contentLength > 0) {
                                onProgressPercent(((totalRead * 100L) / contentLength).toInt().coerceIn(0, 100))
                            }
                        }
                        fos.fd.sync()
                    }
                }
                onProgressPercent(100)

                val actualSha = digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xFF) }
                val expected = normalizeSha256(expectedSha256)
                if (expected != null && actualSha != expected) {
                    return@withContext Result.failure(
                        SecurityException("SHA-256 verification failed! Expected $expected, got $actualSha.")
                    )
                }

                installValidatedZipFile(tempZip, sourceLabel = currentUrl, sha256Hex = actualSha)
            } finally {
                activeConn.disconnect()
            }
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            tempZip.delete()
        }
    }

    /**
     * Installs an offline local `.zip` plugin stream (SAF OpenDocument or unit-test stream).
     */
    fun installFromZipStream(
        inputStream: InputStream,
        sourceLabel: String,
        expectedSha256: String? = null
    ): Result<InstalledExternalPlugin> {
        pluginsRootDir.mkdirs()
        val tempZip = File.createTempFile("pf_ext_local_", ".zip", pluginsRootDir)
        return try {
            val digest = MessageDigest.getInstance("SHA-256")
            var totalRead = 0L
            FileOutputStream(tempZip).use { fos ->
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val n = inputStream.read(buf)
                    if (n <= 0) break
                    totalRead += n
                    if (totalRead > MAX_ARCHIVE_BYTES) {
                        return Result.failure(
                            IllegalArgumentException("Plugin archive exceeds 10 MB safety cap.")
                        )
                    }
                    digest.update(buf, 0, n)
                    fos.write(buf, 0, n)
                }
                fos.fd.sync()
            }
            val actualSha = digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xFF) }
            val expected = normalizeSha256(expectedSha256)
            if (expected != null && actualSha != expected) {
                return Result.failure(
                    SecurityException("SHA-256 verification failed! Expected $expected, got $actualSha.")
                )
            }
            installValidatedZipFile(tempZip, sourceLabel = sourceLabel, sha256Hex = actualSha)
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            tempZip.delete()
        }
    }

    private fun installValidatedZipFile(
        zipFile: File,
        sourceLabel: String,
        sha256Hex: String
    ): Result<InstalledExternalPlugin> {
        val stagingDir = File(pluginsRootDir, ".staging_${System.nanoTime()}").apply { mkdirs() }
        try {
            val canonicalStage = stagingDir.canonicalPath
            var entryCount = 0
            var totalExtracted = 0L

            ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    entryCount++
                    if (entryCount > MAX_ZIP_ENTRIES) {
                        return Result.failure(SecurityException("Plugin ZIP contains too many entries (limit $MAX_ZIP_ENTRIES)."))
                    }
                    val rawName = entry.name.replace('\\', '/')
                    if (rawName.contains('\u0000') || rawName.startsWith("/") || rawName.contains("..")) {
                        return Result.failure(SecurityException("Blocked Zip-Slip path traversal entry: ${entry.name}"))
                    }
                    val lower = rawName.lowercase()
                    if (!entry.isDirectory && BLOCKED_EXECUTABLE_EXTENSIONS.any { lower.endsWith(it) }) {
                        return Result.failure(
                            SecurityException("Executable binary '${entry.name}' is blocked inside external plugins.")
                        )
                    }
                    val target = File(stagingDir, rawName)
                    val canonicalTarget = target.canonicalPath
                    if (!canonicalTarget.startsWith(canonicalStage + File.separator) && canonicalTarget != canonicalStage) {
                        return Result.failure(SecurityException("Blocked Zip-Slip path escape: ${entry.name}"))
                    }

                    if (entry.isDirectory) {
                        target.mkdirs()
                    } else {
                        target.parentFile?.mkdirs()
                        FileOutputStream(target).use { out ->
                            val buf = ByteArray(16 * 1024)
                            while (true) {
                                val read = zis.read(buf)
                                if (read <= 0) break
                                totalExtracted += read
                                if (totalExtracted > MAX_EXTRACTED_BYTES) {
                                    return Result.failure(SecurityException("Extracted plugin exceeds 25 MB safety limit."))
                                }
                                out.write(buf, 0, read)
                            }
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }

            val contentRoot = resolvePluginContentRoot(stagingDir)
                ?: return Result.failure(IllegalArgumentException("Plugin archive is missing a valid plugin.json."))

            val manifestText = File(contentRoot, MANIFEST_FILE).readText(StandardCharsets.UTF_8)
            val manifest = ExternalPluginManifest.parseAndValidate(manifestText)
                .getOrElse { return Result.failure(it) }

            // Verify manifest.sha256 if embedded? (usually registry provides archive sha256; manifest sha256 optional)
            val canonicalContent = contentRoot.canonicalPath
            val entryFile = File(contentRoot, manifest.entry)
            if (!entryFile.canonicalPath.startsWith(canonicalContent + File.separator) ||
                !entryFile.exists() || !entryFile.isFile
            ) {
                return Result.failure(
                    IllegalArgumentException("plugin.json entry '${manifest.entry}' was not found inside the plugin archive.")
                )
            }

            if (manifest.pluginType == ExternalPluginType.GRAMMAR_PACK) {
                for (lang in manifest.languages) {
                    val langFile = File(contentRoot, lang.entry)
                    if (!langFile.canonicalPath.startsWith(canonicalContent + File.separator) ||
                        !langFile.exists() || !langFile.isFile
                    ) {
                        return Result.failure(
                            IllegalArgumentException(
                                "grammar_pack entry '${lang.entry}' for '${lang.name}' was not found inside the archive."
                            )
                        )
                    }
                }
            }

            // Atomic install / upgrade into filesDir/plugins/<plugin_id>/
            val finalDir = File(pluginsRootDir, manifest.id)
            val canonicalRoot = pluginsRootDir.canonicalPath
            if (!finalDir.canonicalPath.startsWith(canonicalRoot + File.separator)) {
                return Result.failure(SecurityException("Unsafe plugin target directory."))
            }

            val backupDir = if (finalDir.exists()) {
                File(pluginsRootDir, ".backup_${manifest.id}_${System.nanoTime()}").also { bak ->
                    if (!finalDir.renameTo(bak)) {
                        finalDir.deleteRecursively()
                    }
                }
            } else null

            try {
                finalDir.mkdirs()
                copyDirectoryConfined(contentRoot, finalDir)
                val sizeBytes = computeDirBytes(finalDir)
                writeMetaFile(
                    pluginDir = finalDir,
                    enabled = true,
                    sourceLabel = sourceLabel,
                    sha256Hex = sha256Hex,
                    installedSizeBytes = sizeBytes,
                    installedAtEpochMs = System.currentTimeMillis()
                )
                val installed = readInstalledPlugin(finalDir)
                    ?: throw IllegalStateException("Failed to verify installed plugin '${manifest.id}'.")
                backupDir?.deleteRecursively()
                return Result.success(installed)
            } catch (t: Throwable) {
                finalDir.deleteRecursively()
                if (backupDir != null && backupDir.exists()) {
                    backupDir.renameTo(finalDir)
                }
                return Result.failure(t)
            }
        } finally {
            stagingDir.deleteRecursively()
        }
    }

    fun listInstalledPlugins(): List<InstalledExternalPlugin> {
        if (!pluginsRootDir.exists()) return emptyList()
        return pluginsRootDir.listFiles()
            ?.filter { it.isDirectory && !it.name.startsWith(".") }
            ?.sortedBy { it.name.lowercase() }
            ?.mapNotNull { readInstalledPlugin(it) }
            .orEmpty()
    }

    fun setPluginEnabled(pluginId: String, enabled: Boolean): Boolean {
        val dir = safePluginDir(pluginId) ?: return false
        val existing = readInstalledPlugin(dir) ?: return false
        writeMetaFile(
            pluginDir = dir,
            enabled = enabled,
            sourceLabel = existing.sourceLabel,
            sha256Hex = existing.sha256Hex,
            installedSizeBytes = existing.installedSizeBytes,
            installedAtEpochMs = existing.installedAtEpochMs
        )
        return true
    }

    fun uninstallPlugin(pluginId: String): Boolean {
        val dir = safePluginDir(pluginId) ?: return false
        return dir.deleteRecursively()
    }

    fun readPluginFileUtf8(plugin: InstalledExternalPlugin, relativePath: String): String? {
        val root = File(plugin.installDirPath)
        val file = PluginAssetPathResolver.resolveConfinedFile(root, relativePath) ?: return null
        return runCatching { file.readText(StandardCharsets.UTF_8) }.getOrNull()
    }

    /**
     * Generates a ready-to-import offline sample Web Tool plugin ZIP (`sample-json-formatter.zip`)
     * so users can test local `.zip` import & sandboxed `window.PatchForge` execution offline immediately.
     */
    fun buildSampleJsonFormatterPluginZipBytes(): ByteArray {
        val manifest = """
            {
              "id": "sample.json-formatter",
              "name": "JSON Formatter & Minifier",
              "version": "1.0.0",
              "author": "PatchForge Community",
              "description": "Format, validate, or minify JSON from your active Sora Editor tab inside a sandboxed WebView.",
              "type": "web_tool",
              "entry": "index.html",
              "icon": "🧩",
              "permissions": ["editor.read", "editor.write", "toast", "clipboard"],
              "minAppVersion": "1.0.0"
            }
        """.trimIndent()

        val html = """
            <!DOCTYPE html>
            <html lang="en">
            <head>
              <meta charset="UTF-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0" />
              <title>JSON Formatter</title>
              <style>
                body { margin:0; padding:14px; font-family: system-ui, sans-serif; background:#0B0F17; color:#E2E8F0; }
                .bar { display:flex; gap:8px; flex-wrap:wrap; margin-bottom:10px; }
                button { background:#6366F1; color:#fff; border:0; border-radius:8px; padding:8px 12px; font-weight:600; font-size:13px; }
                button.sec { background:#1E293B; color:#94A3B8; }
                textarea { width:100%; height:260px; box-sizing:border-box; background:#111827; color:#34D399; border:1px solid #334155; border-radius:10px; padding:10px; font-family:monospace; font-size:12.5px; }
                #status { font-size:12px; color:#38BDF8; margin-top:8px; }
              </style>
            </head>
            <body>
              <div class="bar">
                <button onclick="loadFromEditor()">Load Active File</button>
                <button onclick="formatJson(2)">Pretty (2sp)</button>
                <button class="sec" onclick="formatJson(0)">Minify</button>
                <button onclick="applyToEditor()">Apply to Editor</button>
                <button class="sec" onclick="copyOut()">Copy</button>
              </div>
              <textarea id="box" placeholder='{"hello":"ଓଡ଼ିଆ"}'></textarea>
              <div id="status">Ready</div>
              <script>
                function loadFromEditor() {
                  const name = window.PatchForge.getActiveFileName();
                  const txt = window.PatchForge.getActiveFileContent();
                  document.getElementById('box').value = txt;
                  document.getElementById('status').textContent = 'Loaded: ' + (name || '(empty)');
                }
                function formatJson(spaces) {
                  try {
                    const obj = JSON.parse(document.getElementById('box').value);
                    document.getElementById('box').value = spaces > 0 ? JSON.stringify(obj, null, spaces) : JSON.stringify(obj);
                    document.getElementById('status').textContent = 'Valid JSON formatted.';
                  } catch (e) {
                    document.getElementById('status').textContent = 'JSON Error: ' + e.message;
                  }
                }
                function applyToEditor() {
                  const ok = window.PatchForge.replaceActiveFileContent(document.getElementById('box').value);
                  window.PatchForge.showToast(ok ? 'Applied formatted JSON (Atomic Undo ready)' : 'Write permission denied');
                }
                function copyOut() {
                  window.PatchForge.copyText(document.getElementById('box').value);
                  window.PatchForge.showToast('Copied JSON output');
                }
                loadFromEditor();
              </script>
            </body>
            </html>
        """.trimIndent()

        return packFilesToZip(mapOf("plugin.json" to manifest, "index.html" to html))
    }

    /**
     * Generates a ready-to-import offline sample Dracula Editor Theme plugin ZIP (`sample-dracula-theme.zip`).
     */
    fun buildSampleDraculaThemePluginZipBytes(): ByteArray {
        val manifest = """
            {
              "id": "sample.dracula-theme",
              "name": "Dracula Pro Obsidian Theme",
              "version": "1.0.0",
              "author": "PatchForge Community",
              "description": "High-contrast Dracula syntax palette for Sora Editor.",
              "type": "theme",
              "entry": "theme.json",
              "icon": "🎨",
              "permissions": [],
              "minAppVersion": "1.0.0"
            }
        """.trimIndent()

        val themeJson = """
            {
              "name": "Dracula Pro Obsidian",
              "canvas": "#191A21",
              "surface": "#21222C",
              "text": "#F8F8F2",
              "keyword": "#FF79C6",
              "string": "#F1FA8C",
              "comment": "#6272A4",
              "number": "#BD93F9",
              "selection": "#44475A",
              "lineHighlight": "#282A36",
              "operator": "#8BE9FD",
              "functionName": "#50FA7B"
            }
        """.trimIndent()

        return packFilesToZip(mapOf("plugin.json" to manifest, "theme.json" to themeJson))
    }

    /**
     * Generates an on-demand 25-language `grammar_pack` ZIP (`additional-language-modes.zip`)
     * ready for instant offline `+` import into `filesDir/plugins/` with ZERO APK bloat.
     */
    fun buildAdditionalLanguageModesPackZipBytes(): ByteArray {
        data class CompactLangDef(
            val id: String,
            val name: String,
            val scope: String,
            val exts: List<String>,
            val filenames: List<String>,
            val lineComment: String,
            val blockStart: String,
            val blockEnd: String,
            val keywords: List<String>
        )

        val defs = listOf(
            CompactLangDef("yaml", "YAML", "source.yaml", listOf("yaml", "yml"), emptyList(), "#", "", "", listOf("true", "false", "null", "yes", "no", "on", "off", "jobs", "steps", "runs-on", "uses", "with", "env", "name", "permissions")),
            CompactLangDef("jsonc", "JSON with Comments", "source.json.comments", listOf("jsonc"), emptyList(), "//", "/*", "*/", listOf("true", "false", "null")),
            CompactLangDef("jsonl", "JSON Lines", "source.jsonl", listOf("jsonl", "ndjson"), emptyList(), "", "", "", listOf("true", "false", "null")),
            CompactLangDef("gitignore", "Git Ignore", "source.ignore", listOf("gitignore", "gitattributes", "dockerignore"), listOf(".gitignore", ".gitattributes", ".dockerignore"), "#", "", "", listOf("text", "binary", "eol", "lf", "crlf", "merge", "diff")),
            CompactLangDef("makefile", "Makefile", "source.makefile", listOf("mk", "mak"), listOf("Makefile", "makefile", "GNUmakefile"), "#", "", "", listOf("all", "clean", "install", "PHONY", "ifeq", "ifneq", "ifdef", "endif", "else", "include", "export", "define", "endef")),
            CompactLangDef("cmake", "CMake", "source.cmake", listOf("cmake"), listOf("CMakeLists.txt"), "#", "#[[", "]]", listOf("cmake_minimum_required", "project", "add_library", "add_executable", "target_link_libraries", "target_include_directories", "set", "find_package", "if", "elseif", "else", "endif", "foreach", "endforeach", "function", "endfunction", "message", "option")),
            CompactLangDef("shell", "Shell / Bash", "source.shell", listOf("sh", "bash", "zsh", "env"), listOf(".bashrc", ".zshrc", ".profile", "gradlew"), "#", "", "", listOf("if", "then", "else", "elif", "fi", "for", "while", "do", "done", "case", "esac", "in", "function", "return", "export", "local", "echo", "exit", "set", "trap", "source")),
            CompactLangDef("python", "Python", "source.python", listOf("py", "pyi", "pyw"), emptyList(), "#", "\"\"\"", "\"\"\"", listOf("def", "class", "import", "from", "as", "return", "yield", "async", "await", "if", "elif", "else", "for", "while", "try", "except", "finally", "with", "pass", "break", "continue", "lambda", "True", "False", "None", "and", "or", "not", "in", "is")),
            CompactLangDef("rust", "Rust", "source.rust", listOf("rs"), emptyList(), "//", "/*", "*/", listOf("fn", "let", "mut", "pub", "struct", "enum", "impl", "trait", "for", "while", "loop", "if", "else", "match", "use", "mod", "crate", "async", "await", "return", "const", "static", "unsafe", "where", "type", "Self", "self", "true", "false")),
            CompactLangDef("sql", "SQL", "source.sql", listOf("sql", "ddl", "dml"), emptyList(), "--", "/*", "*/", listOf("SELECT", "FROM", "WHERE", "INSERT", "INTO", "VALUES", "UPDATE", "SET", "DELETE", "CREATE", "TABLE", "ALTER", "DROP", "JOIN", "LEFT", "RIGHT", "INNER", "ON", "GROUP", "BY", "ORDER", "ASC", "DESC", "LIMIT", "INDEX", "PRIMARY", "KEY", "NULL", "NOT", "AND", "OR", "AS")),
            CompactLangDef("dart", "Dart / Flutter", "source.dart", listOf("dart"), emptyList(), "//", "/*", "*/", listOf("class", "abstract", "extends", "implements", "with", "mixin", "enum", "final", "const", "var", "late", "void", "async", "await", "Future", "Stream", "Widget", "BuildContext", "StatelessWidget", "StatefulWidget", "return", "if", "else", "for", "while", "switch", "case", "import", "package", "true", "false", "null")),
            CompactLangDef("swift", "Swift", "source.swift", listOf("swift"), emptyList(), "//", "/*", "*/", listOf("func", "let", "var", "struct", "class", "enum", "protocol", "extension", "import", "if", "else", "guard", "switch", "case", "for", "while", "return", "async", "await", "throws", "try", "catch", "public", "private", "internal", "self", "nil", "true", "false")),
            CompactLangDef("lua", "Lua", "source.lua", listOf("lua"), emptyList(), "--", "--[[", "]]", listOf("function", "local", "end", "if", "then", "else", "elseif", "for", "while", "do", "repeat", "until", "return", "break", "and", "or", "not", "in", "nil", "true", "false", "require")),
            CompactLangDef("latex", "LaTeX", "text.tex.latex", listOf("tex", "sty", "cls", "bib"), emptyList(), "%", "", "", listOf("documentclass", "usepackage", "begin", "end", "section", "subsection", "title", "author", "maketitle", "textbf", "textit", "include", "input", "label", "ref", "cite")),
            CompactLangDef("graphql", "GraphQL", "source.graphql", listOf("graphql", "gql"), emptyList(), "#", "", "", listOf("type", "query", "mutation", "subscription", "fragment", "on", "interface", "union", "enum", "input", "scalar", "schema", "directive", "extend", "implements", "true", "false", "null")),
            CompactLangDef("svelte", "Svelte", "source.svelte", listOf("svelte"), emptyList(), "//", "<!--", "-->", listOf("script", "style", "export", "let", "const", "function", "import", "from", "if", "else", "each", "await", "then", "catch", "onMount", "derived", "state")),
            CompactLangDef("solidity", "Solidity", "source.solidity", listOf("sol"), emptyList(), "//", "/*", "*/", listOf("pragma", "solidity", "contract", "interface", "library", "function", "modifier", "event", "struct", "enum", "mapping", "address", "uint256", "bool", "string", "memory", "storage", "calldata", "public", "private", "external", "internal", "view", "pure", "payable", "returns", "return", "require", "emit")),
            CompactLangDef("zig", "Zig", "source.zig", listOf("zig"), emptyList(), "//", "", "", listOf("const", "var", "fn", "pub", "struct", "enum", "union", "error", "try", "catch", "defer", "errdefer", "if", "else", "switch", "while", "for", "return", "comptime", "inline", "test", "true", "false", "null", "undefined")),
            CompactLangDef("terraform", "Terraform / HCL", "source.hcl", listOf("tf", "tfvars", "hcl"), emptyList(), "#", "/*", "*/", listOf("resource", "data", "variable", "output", "locals", "module", "provider", "terraform", "backend", "required_providers", "for_each", "count", "depends_on", "true", "false", "null")),
            CompactLangDef("toml", "TOML", "source.toml", listOf("toml"), listOf("Cargo.toml", "pyproject.toml"), "#", "", "", listOf("true", "false", "versions", "libraries", "plugins", "bundles", "dependencies", "package", "name", "version")),
            CompactLangDef("dockerfile", "Dockerfile", "source.dockerfile", listOf("dockerfile"), listOf("Dockerfile", "Containerfile"), "#", "", "", listOf("FROM", "AS", "RUN", "CMD", "ENTRYPOINT", "WORKDIR", "COPY", "ADD", "ENV", "ARG", "EXPOSE", "VOLUME", "USER", "LABEL", "HEALTHCHECK", "SHELL")),
            CompactLangDef("assembly", "Assembly (ARM64/x86)", "source.asm", listOf("asm", "s", "S"), emptyList(), ";", "/*", "*/", listOf("mov", "ldr", "str", "add", "sub", "mul", "cmp", "b", "bl", "ret", "push", "pop", "call", "jmp", "je", "jne", "nop", "section", "global", "extern", "text", "data")),
            CompactLangDef("asciidoc", "AsciiDoc", "text.asciidoc", listOf("adoc", "asciidoc", "asc"), emptyList(), "//", "////", "////", listOf("include", "ifdef", "ifndef", "endif", "NOTE", "TIP", "IMPORTANT", "WARNING", "CAUTION", "source")),
            CompactLangDef("handlebars", "Handlebars", "text.html.handlebars", listOf("hbs", "handlebars"), emptyList(), "", "{{!", "}}", listOf("if", "else", "each", "with", "unless", "lookup", "log", "this")),
            CompactLangDef("mustache", "Mustache", "text.html.mustache", listOf("mustache"), emptyList(), "", "{{!", "}}", listOf("section", "inverted", "partial"))
        )

        val files = LinkedHashMap<String, String>()
        val langsManifestJson = defs.joinToString(",\n") { d ->
            val extsJson = d.exts.joinToString(", ") { "\"${escapeJson(it)}\"" }
            val filesJson = d.filenames.joinToString(", ") { "\"${escapeJson(it)}\"" }
            """
                {
                  "id": "${escapeJson(d.id)}",
                  "name": "${escapeJson(d.name)}",
                  "extensions": [$extsJson],
                  "filenames": [$filesJson],
                  "entry": "grammars/${d.id}.tmLanguage.json"
                }
            """.trimIndent()
        }

        val manifest = """
            {
              "id": "community.additional-language-modes",
              "name": "Additional Language Modes Pack (25+)",
              "version": "1.0.0",
              "author": "PatchForge Community",
              "description": "Adds 25+ extra syntax modes (YAML, JSONC, Makefile, CMake, Python, Rust, SQL, Dart, Swift, Lua, LaTeX, GraphQL, Svelte, Solidity, Zig, Terraform, TOML, Dockerfile, Shell, Assembly, Handlebars, Mustache & more).",
              "type": "grammar_pack",
              "entry": "grammars/yaml.tmLanguage.json",
              "icon": "🌐",
              "permissions": [],
              "minAppVersion": "1.0.0",
              "languages": [
                $langsManifestJson
              ]
            }
        """.trimIndent()

        files["plugin.json"] = manifest
        for (d in defs) {
            val extsJson = d.exts.joinToString(", ") { "\"${escapeJson(it)}\"" }
            val kwJson = d.keywords.joinToString(", ") { "\"${escapeJson(it)}\"" }
            files["grammars/${d.id}.tmLanguage.json"] = """
                {
                  "name": "${escapeJson(d.name)}",
                  "scopeName": "${escapeJson(d.scope)}",
                  "fileTypes": [$extsJson],
                  "keywords": [$kwJson],
                  "lineComment": "${escapeJson(d.lineComment)}",
                  "blockCommentStart": "${escapeJson(d.blockStart)}",
                  "blockCommentEnd": "${escapeJson(d.blockEnd)}",
                  "patterns": []
                }
            """.trimIndent()
        }

        return packFilesToZip(files)
    }

    /**
     * Generates a ready-to-import offline Acode-format plugin ZIP (`sample-acode-formatter.zip`)
     * using standard Acode `plugin.json` (`"main": "main.js"`) + `acode.registerFormatter(...)`.
     */
    fun buildSampleAcodeFormatterPluginZipBytes(): ByteArray =
        com.example.patchforge.extplugins.acode.AcodeCompatAdapter.buildSampleAcodeFormatterZipBytes()

    private fun packFilesToZip(files: Map<String, String>): ByteArray {
        val bos = ByteArrayOutputStream()
        ZipOutputStream(bos).use { zos ->
            for ((path, content) in files) {
                zos.putNextEntry(ZipEntry(path))
                zos.write(content.toByteArray(StandardCharsets.UTF_8))
                zos.closeEntry()
            }
        }
        return bos.toByteArray()
    }

    private fun safePluginDir(pluginId: String): File? {
        if (!ExternalPluginManifest.ID_REGEX.matches(pluginId)) return null
        val dir = File(pluginsRootDir, pluginId)
        val canonicalRoot = pluginsRootDir.canonicalPath
        if (!dir.canonicalPath.startsWith(canonicalRoot + File.separator)) return null
        return if (dir.exists() && dir.isDirectory) dir else null
    }

    private fun resolvePluginContentRoot(stagingDir: File): File? {
        if (File(stagingDir, MANIFEST_FILE).isFile) return stagingDir
        val children = stagingDir.listFiles()?.filter { !it.name.startsWith("__MACOSX") } ?: return null
        if (children.size == 1 && children.first().isDirectory) {
            val nested = children.first()
            if (File(nested, MANIFEST_FILE).isFile) return nested
        }
        return null
    }

    private fun copyDirectoryConfined(srcDir: File, dstDir: File) {
        val canonicalDst = dstDir.canonicalPath
        srcDir.walkTopDown().forEach { src ->
            if (src == srcDir) return@forEach
            val rel = src.relativeTo(srcDir).path.replace('\\', '/')
            val target = File(dstDir, rel)
            if (!target.canonicalPath.startsWith(canonicalDst + File.separator)) return@forEach
            if (src.isDirectory) {
                target.mkdirs()
            } else {
                target.parentFile?.mkdirs()
                src.copyTo(target, overwrite = true)
            }
        }
    }

    private fun computeDirBytes(dir: File): Long =
        dir.walkTopDown().filter { it.isFile && it.name != META_FILE }.sumOf { it.length() }

    private fun writeMetaFile(
        pluginDir: File,
        enabled: Boolean,
        sourceLabel: String,
        sha256Hex: String,
        installedSizeBytes: Long,
        installedAtEpochMs: Long
    ) {
        val json = """
            {
              "enabled": $enabled,
              "sourceLabel": "${escapeJson(sourceLabel)}",
              "sha256Hex": "${escapeJson(sha256Hex)}",
              "installedSizeBytes": $installedSizeBytes,
              "installedAtEpochMs": $installedAtEpochMs
            }
        """.trimIndent()
        File(pluginDir, META_FILE).writeText(json, StandardCharsets.UTF_8)
    }

    private fun readInstalledPlugin(pluginDir: File): InstalledExternalPlugin? {
        val manifestFile = File(pluginDir, MANIFEST_FILE)
        if (!manifestFile.isFile) return null
        val manifestText = runCatching { manifestFile.readText(StandardCharsets.UTF_8) }.getOrNull() ?: return null
        val manifest = ExternalPluginManifest.parseAndValidate(manifestText).getOrNull() ?: return null

        val metaRaw = runCatching { File(pluginDir, META_FILE).readText(StandardCharsets.UTF_8) }.getOrDefault("{}")
        val metaObj = ExternalPluginJsonHelpers.parseObjectOrNull(metaRaw)
        val enabled = with(ExternalPluginJsonHelpers) { metaObj?.bool("enabled", true) ?: true }
        val source = with(ExternalPluginJsonHelpers) { metaObj?.str("sourceLabel", "") ?: "" }
        val sha = with(ExternalPluginJsonHelpers) { metaObj?.str("sha256Hex", "") ?: "" }
        val size = with(ExternalPluginJsonHelpers) { metaObj?.long("installedSizeBytes", computeDirBytes(pluginDir)) ?: 0L }
        val installedAt = with(ExternalPluginJsonHelpers) { metaObj?.long("installedAtEpochMs", pluginDir.lastModified()) ?: pluginDir.lastModified() }

        return InstalledExternalPlugin(
            manifest = manifest,
            installDirPath = pluginDir.absolutePath,
            enabled = enabled,
            sourceLabel = source,
            sha256Hex = sha,
            installedSizeBytes = size,
            installedAtEpochMs = installedAt
        )
    }
}
