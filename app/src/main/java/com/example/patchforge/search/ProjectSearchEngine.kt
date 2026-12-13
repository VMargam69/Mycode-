package com.example.patchforge.search

import androidx.compose.runtime.Immutable
import com.example.patchforge.workspace.ZipWorkspaceManager
import java.io.File
import java.util.regex.Pattern

@Immutable
data class ProjectSearchOptions(
    val caseSensitive: Boolean = false,
    val wholeWord: Boolean = false,
    val useRegex: Boolean = false,
    val indexedFastSearch: Boolean = true,
    val includeGlob: String = "",
    val excludeGlob: String = ""
)

@Immutable
data class SearchLineMatch(
    val relativePath: String,
    val line1Based: Int,
    val column1Based: Int,
    val matchLength: Int,
    val lineSnippet: String
)

@Immutable
data class FileSearchGroup(
    val relativePath: String,
    val fileName: String,
    val matches: List<SearchLineMatch>
)

@Immutable
data class ProjectSearchResult(
    val query: String = "",
    val groups: List<FileSearchGroup> = emptyList(),
    val totalMatches: Int = 0,
    val filesSearched: Int = 0,
    val indexedModeUsed: Boolean = true,
    val errorMessage: String? = null
)

/**
 * Off-main-thread Project-Wide Search & Replace Engine.
 * - Automatically skips `.git/`, `build/`, `.gradle/`, `.idea/`, and binary files.
 * - Supports Case Sensitive (`aA`), Whole Word (`a-z`), Regex (`.*`), Indexed Fast Search (`IDX`),
 *   and Include/Exclude globs.
 * - Computes multi-file replace mutations for atomic execution via `AtomicUndoManager`.
 */
object ProjectSearchEngine {

    private val SKIPPED_SEGMENTS = setOf(".git", "build", ".gradle", ".idea", "node_modules", ".cxx")
    private val BINARY_EXTENSIONS = setOf(
        "png", "jpg", "jpeg", "webp", "gif", "ico", "jar", "apk", "aab", "so", "dex",
        "zip", "tar", "gz", "xz", "jks", "keystore", "ttf", "otf", "mp3", "mp4", "pdf"
    )
    private const val MAX_FILE_BYTES = 2 * 1024 * 1024L
    private const val MAX_MATCHES_TOTAL = 2_000

    fun searchWorkspace(
        workspaceRoot: File,
        query: String,
        options: ProjectSearchOptions = ProjectSearchOptions(),
        openTabContentOverrides: Map<String, String> = emptyMap()
    ): ProjectSearchResult {
        if (query.isEmpty()) return ProjectSearchResult(query = "", indexedModeUsed = options.indexedFastSearch)

        val regex = compileSearchRegex(query, options)
            ?: return ProjectSearchResult(
                query = query,
                indexedModeUsed = options.indexedFastSearch,
                errorMessage = "Invalid regex — check brackets or escape characters."
            )

        val includeMatchers = parseGlobs(options.includeGlob)
        val excludeMatchers = parseGlobs(options.excludeGlob)

        val allRelPaths = ZipWorkspaceManager.listAllRelativeFilePaths(workspaceRoot)
            .filter { shouldSearchPath(it, includeMatchers, excludeMatchers) }

        val groups = ArrayList<FileSearchGroup>()
        var totalMatches = 0
        var filesSearched = 0
        val useFastLiteralPreCheck = options.indexedFastSearch && !options.useRegex

        for (relPath in allRelPaths) {
            if (totalMatches >= MAX_MATCHES_TOTAL) break
            val file = File(workspaceRoot, relPath)
            val content = openTabContentOverrides[relPath] ?: run {
                if (!file.exists() || !file.isFile || file.length() > MAX_FILE_BYTES) continue
                runCatching { ZipWorkspaceManager.readFileUtf8(workspaceRoot, relPath) }.getOrNull() ?: continue
            }
            filesSearched++

            // IDX fast-search pre-check avoids line splitting when literal query is absent
            if (useFastLiteralPreCheck && !content.contains(query, ignoreCase = !options.caseSensitive)) {
                continue
            }

            val fileMatches = ArrayList<SearchLineMatch>()
            val lines = content.split('\n')
            for (lineIdx in lines.indices) {
                val rawLine = lines[lineIdx].trimEnd('\r')
                if (useFastLiteralPreCheck && !rawLine.contains(query, ignoreCase = !options.caseSensitive)) {
                    continue
                }
                val m = regex.matcher(rawLine)
                while (m.find()) {
                    if (totalMatches >= MAX_MATCHES_TOTAL) break
                    val start = m.start()
                    val len = (m.end() - start).coerceAtLeast(1)
                    fileMatches.add(
                        SearchLineMatch(
                            relativePath = relPath,
                            line1Based = lineIdx + 1,
                            column1Based = start + 1,
                            matchLength = len,
                            lineSnippet = rawLine.trim().take(160)
                        )
                    )
                    totalMatches++
                    if (m.start() == m.end()) break // Prevent infinite loop on zero-width regex
                }
                if (totalMatches >= MAX_MATCHES_TOTAL) break
            }

            if (fileMatches.isNotEmpty()) {
                groups.add(
                    FileSearchGroup(
                        relativePath = relPath,
                        fileName = relPath.substringAfterLast('/'),
                        matches = fileMatches
                    )
                )
            }
        }

        return ProjectSearchResult(
            query = query,
            groups = groups,
            totalMatches = totalMatches,
            filesSearched = filesSearched,
            indexedModeUsed = options.indexedFastSearch
        )
    }

    /**
     * Computes a deterministic map of `relativePath -> updatedContent` for all matching files
     * so callers can apply them inside a single `AtomicUndoManager.applyBatch(...)` transaction.
     */
    fun buildReplaceAllMutations(
        workspaceRoot: File,
        query: String,
        replacement: String,
        options: ProjectSearchOptions = ProjectSearchOptions(),
        openTabContentOverrides: Map<String, String> = emptyMap()
    ): Map<String, String> {
        if (query.isEmpty()) return emptyMap()
        val regex = compileSearchRegex(query, options) ?: return emptyMap()
        val includeMatchers = parseGlobs(options.includeGlob)
        val excludeMatchers = parseGlobs(options.excludeGlob)

        val mutations = LinkedHashMap<String, String>()
        val allRelPaths = ZipWorkspaceManager.listAllRelativeFilePaths(workspaceRoot)
            .filter { shouldSearchPath(it, includeMatchers, excludeMatchers) }

        val safeReplacement = if (options.useRegex) replacement else java.util.regex.Matcher.quoteReplacement(replacement)

        for (relPath in allRelPaths) {
            val file = File(workspaceRoot, relPath)
            val content = openTabContentOverrides[relPath] ?: run {
                if (!file.exists() || !file.isFile || file.length() > MAX_FILE_BYTES) continue
                runCatching { ZipWorkspaceManager.readFileUtf8(workspaceRoot, relPath) }.getOrNull() ?: continue
            }
            val matcher = regex.matcher(content)
            if (matcher.find()) {
                val replaced = matcher.replaceAll(safeReplacement)
                if (replaced != content) {
                    mutations[relPath] = replaced
                }
            }
        }
        return mutations
    }

    internal fun shouldSearchPath(
        relativePath: String,
        includeGlobs: List<Regex>,
        excludeGlobs: List<Regex>
    ): Boolean {
        val norm = relativePath.replace('\\', '/')
        val segments = norm.split('/')
        if (segments.any { it in SKIPPED_SEGMENTS }) return false

        val ext = norm.substringAfterLast('.', "").lowercase()
        if (ext in BINARY_EXTENSIONS) return false

        val fileName = norm.substringAfterLast('/')
        if (includeGlobs.isNotEmpty()) {
            val matchedInclude = includeGlobs.any { it.matches(norm) || it.matches(fileName) }
            if (!matchedInclude) return false
        }
        if (excludeGlobs.isNotEmpty()) {
            val matchedExclude = excludeGlobs.any { it.matches(norm) || it.matches(fileName) }
            if (matchedExclude) return false
        }
        return true
    }

    internal fun parseGlobs(raw: String): List<Regex> {
        if (raw.isBlank()) return emptyList()
        return raw.split(',', ';')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { globToRegex(it) }
    }

    private fun globToRegex(glob: String): Regex {
        val sb = StringBuilder("^")
        var i = 0
        while (i < glob.length) {
            when (val ch = glob[i]) {
                '*' -> {
                    if (i + 1 < glob.length && glob[i + 1] == '*') {
                        sb.append(".*")
                        i++
                    } else {
                        sb.append("[^/]*")
                    }
                }
                '?' -> sb.append("[^/]")
                '.', '(', ')', '+', '|', '^', '$', '@', '%', '[', ']', '{', '}', '\\' -> {
                    sb.append('\\').append(ch)
                }
                else -> sb.append(ch)
            }
            i++
        }
        sb.append("$")
        return Regex(sb.toString(), RegexOption.IGNORE_CASE)
    }

    private fun compileSearchRegex(query: String, options: ProjectSearchOptions): Pattern? {
        return runCatching {
            val base = if (options.useRegex) query else Pattern.quote(query)
            val patternStr = if (options.wholeWord) "\\b(?:$base)\\b" else base
            var flags = Pattern.UNICODE_CHARACTER_CLASS
            if (!options.caseSensitive) {
                flags = flags or Pattern.CASE_INSENSITIVE or Pattern.UNICODE_CASE
            }
            Pattern.compile(patternStr, flags)
        }.getOrNull()
    }
}
