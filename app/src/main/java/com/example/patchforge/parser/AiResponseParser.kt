package com.example.patchforge.parser

import com.example.patchforge.engine.HashlineEngine
import com.example.patchforge.engine.HashlineOp
import com.example.patchforge.engine.PatchEngine
import com.example.patchforge.workspace.CodeLanguage

/**
 * 7-Layer Sequential Scanner for extracting single-file and multi-file Find/Replace patch chunks
 * from raw Gemini / ChatGPT responses (both Markdown-fenced and Android fence-less copy-paste).
 *
 * Extraction layers:
 * 1. Unified diff blocks (`--- a/...`, `+++ b/...`, `@@ ... @@`) inside or outside code fences.
 * 2. Explicit `### Chunk N` / plain `Chunk N` sections with Find/Replace headers and balanced code fences.
 * 3. Explicit Find/Replace header pairs (`Original Code (Find)` / `Updated Code (Replace)`, `Before`/`After`, etc.).
 * 4. Single fenced block with internal divider (`// Replace`, `=======` conflict markers).
 * 5. Sequential paired fenced code blocks (`` ``` `` or `~~~`) with strict fence-length balancing.
 * 6. Raw unfenced unified diff fallback.
 * 7. Stage 13 Fence-less plain-text header-delimited parser (rescues Android copy-paste that stripped backticks & `###`).
 */
object AiResponseParser {

    private data class CodeFence(
        val startLine: Int,
        val endLine: Int,
        val langHint: String,
        val content: String,
        val headerContext: String
    )

    private val FILE_PATH_PATTERNS = listOf(
        Regex("""(?i)(?:^|\s)(?:#{1,6}\s*)?(?:file|path|target)\s*[:\-]\s*[`*"']?([A-Za-z0-9_.\-/\\]+\.[A-Za-z0-9_]+)[`*"']?"""),
        Regex("""^\s*#{1,6}\s*[`*"']?([A-Za-z0-9_.\-/\\]+/[A-Za-z0-9_.\-]+\.[A-Za-z0-9_]+)[`*"']?\s*$"""),
        Regex("""^\s*\*\*`([^`\n]+\.[A-Za-z0-9_]+)`\*\*\s*$"""),
        Regex("""^\s*`([A-Za-z0-9_.\-/\\]+/[A-Za-z0-9_.\-]+\.[A-Za-z0-9_]+)`\s*$"""),
        Regex("""(?i)^\s*//\s*file\s*:\s*([A-Za-z0-9_.\-/\\]+\.[A-Za-z0-9_]+)\s*$"""),
        Regex("""^\s*\+\+\+\s+(?:b/)?([^\s\t\n]+)\s*$"""),
        Regex("""^\s*---\s+(?:a/)?([^\s\t\n]+)\s*$""")
    )

    // Stage 13: Matches Markdown `### Chunk 1: Title`, bold `**Chunk 1**`, and plain `Chunk 1`, `Step 1`, `Part 1`
    private val CHUNK_HEADER_REGEX = Regex(
        """(?i)^\s*(?:#{1,6}\s*)?(?:\*\*)?(?:chunk|step|part)\s*(\d+)(?:\*\*)?(?:\s*[:\-–—]\s*(.*))?\s*$"""
    )
    private val FIND_HEADER_REGEX = Regex(
        """(?i)^\s*(?:#{1,6}\s*)?(?:\*\*)?(?:original(?:\s+code)?(?:\s*\(find\))?|find(?:\s+code)?|before|search(?:\s+code)?|old\s+code)(?:\*\*)?\s*:?\s*$"""
    )
    private val REPLACE_HEADER_REGEX = Regex(
        """(?i)^\s*(?:#{1,6}\s*)?(?:\*\*)?(?:updated(?:\s+code)?(?:\s*\(replace\))?|replace(?:\s+with|\s+code)?|after|new\s+code)(?:\*\*)?\s*:?\s*$"""
    )
    private val INTERNAL_DIVIDER_REGEX = Regex(
        """(?i)^\s*(?://|#|--|/\*)\s*(?:---\s*)?(?:replace(?:\s+with)?|updated(?:\s+code)?|after)\s*(?:---\s*)?(?:\*/)?\s*$"""
    )
    private val UNIFIED_HUNK_REGEX = Regex("""^@@\s*-\d+(?:,\d+)?\s+\+\d+(?:,\d+)?\s*@@.*$""")

    // Stage 20A: Multi-hunk conflict markers (5-9 markers), Roo Code metadata, and Create New File headers
    private val SEARCH_MARKER_REGEX = Regex("""^\s*<{5,9}(?:\s+.*)?$""")
    private val DIVIDER_MARKER_REGEX = Regex("""^\s*={5,9}\s*$""")
    private val REPLACE_MARKER_REGEX = Regex("""^\s*>{5,9}(?:\s+.*)?$""")
    private val ROO_START_LINE_REGEX = Regex("""(?i):start_line:\s*(\d+)""")
    private val ROO_END_LINE_REGEX = Regex("""(?i)^\s*:end_line:\s*\d+\s*$""")
    private val ROO_META_DIVIDER_REGEX = Regex("""^\s*-{3,}\s*$""")
    private val NEW_FILE_HEADING_REGEX = Regex(
        """(?i)(?:create\s+new\s+file|new\s+file|ନୂଆ\s+ଫାଇଲ୍)"""
    )
    private val RAW_NEW_FILE_PATH_REGEX = Regex(
        """(?i)(?:^|\s)(?:#{1,6}\s*)?(?:file|path|target|create\s+new\s+file|new\s+file|ନୂଆ\s+ଫାଇଲ୍)\s*[:\-]\s*[`*"']?([^\s`*"'\n]+)[`*"']?"""
    )

    private val STRAY_LANG_TAG_SET = setOf(
        "kotlin", "kt", "java", "cpp", "c++", "c", "h", "hpp",
        "xml", "html", "css", "js", "javascript", "ts", "typescript",
        "json", "toml", "gradle", "groovy", "cmake", "diff", "bash", "sh"
    )

    private val CLOSING_ENGLISH_PROSE_REGEX = Regex(
        """(?i)^(?:after\s+applying|once\s+applied|note\s*:|notes\s*:|summary\s*:|important\s*:|next\s+step|let\s+me\s+know|hope\s+this|feel\s+free|this\s+update|these\s+changes|all\s+\d+\s+chunks|build\s+and\s+test|now\s+run|done!|✅|⚠️|📌|🎉|---+|\*\*\*+|===+)"""
    )

    fun parse(
        rawResponse: String,
        workspaceFilePaths: List<String>,
        activeFilePath: String?
    ): List<PatchChunk> {
        val normalized = PatchEngine.normalize(rawResponse)
        if (normalized.isBlank()) return emptyList()

        val lines = normalized.split('\n')
        val globalDefaultPath = extractGlobalInlineTargetPath(lines, workspaceFilePaths) ?: activeFilePath
        val fences = extractBalancedFences(lines)
        val chunks = ArrayList<PatchChunk>()
        val consumedFenceIndices = HashSet<Int>()

        // Layer 1: Unified diff inside code fences
        for ((idx, fence) in fences.withIndex()) {
            if (isUnifiedDiff(fence.langHint, fence.content)) {
                val parsedDiffChunks = parseUnifiedDiff(
                    diffText = fence.content,
                    precedingContext = fence.headerContext,
                    workspaceFilePaths = workspaceFilePaths,
                    activeFilePath = globalDefaultPath,
                    startIndex = chunks.size + 1
                )
                if (parsedDiffChunks.isNotEmpty()) {
                    chunks.addAll(parsedDiffChunks)
                    consumedFenceIndices.add(idx)
                }
            }
        }

        // Layer 2 & 3: Explicit Chunk / Find-Replace header pairs
        var fi = 0
        while (fi < fences.size) {
            if (fi in consumedFenceIndices) {
                fi++
                continue
            }
            val current = fences[fi]
            val currentIsFind = hasHeaderMatch(current.headerContext, FIND_HEADER_REGEX)
            if (currentIsFind && fi + 1 < fences.size && (fi + 1) !in consumedFenceIndices) {
                val next = fences[fi + 1]
                val nextIsReplace = hasHeaderMatch(next.headerContext, REPLACE_HEADER_REGEX)
                if (nextIsReplace || !hasHeaderMatch(next.headerContext, FIND_HEADER_REGEX)) {
                    val combinedCtx = "${current.headerContext}\n${next.headerContext}"
                    val resolution = resolveTargetPath(
                        contextText = combinedCtx,
                        fallbackCode = current.content,
                        workspaceFilePaths = workspaceFilePaths,
                        activeFilePath = globalDefaultPath
                    )
                    val title = extractChunkTitle(current.headerContext)
                        ?: "Chunk ${chunks.size + 1}"
                    chunks.add(
                        buildChunk(
                            index = chunks.size + 1,
                            title = title,
                            resolution = resolution,
                            langHint = current.langHint.ifBlank { next.langHint },
                            findCode = current.content,
                            replaceCode = next.content
                        )
                    )
                    consumedFenceIndices.add(fi)
                    consumedFenceIndices.add(fi + 1)
                    fi += 2
                    continue
                }
            }
            fi++
        }

        // Layer 4: Multi-hunk <<<<<<< SEARCH / ======= / >>>>>>> REPLACE (with Roo :start_line: & Malformed guard)
        //          OR single fenced block with // Replace internal divider
        for ((idx, fence) in fences.withIndex()) {
            if (idx in consumedFenceIndices) continue
            val hunks = extractSearchReplaceHunks(fence.content)
            if (hunks.isNotEmpty()) {
                val baseTitle = extractChunkTitle(fence.headerContext)
                hunks.forEachIndexed { hIdx, hunk ->
                    val combinedCtx = if (hunk.localContext.isNotBlank()) {
                        "${fence.headerContext}\n${hunk.localContext}"
                    } else {
                        fence.headerContext
                    }
                    val hunkTitle = when {
                        baseTitle != null && hunks.size > 1 -> "$baseTitle (Hunk ${hIdx + 1})"
                        baseTitle != null -> baseTitle
                        else -> "Chunk ${chunks.size + 1}"
                    }
                    val emptySearchNewFile = hunk.malformedWarning == null &&
                        hunk.findCode.isBlank() &&
                        hunk.replaceCode.isNotBlank() &&
                        extractRawNewFilePath(combinedCtx) != null
                    if (emptySearchNewFile) {
                        chunks.add(
                            buildNewFileChunk(
                                index = chunks.size + 1,
                                title = hunkTitle,
                                rawPath = extractRawNewFilePath(combinedCtx)!!,
                                langHint = fence.langHint,
                                content = hunk.replaceCode,
                                workspaceFilePaths = workspaceFilePaths
                            )
                        )
                    } else {
                        val resolution = resolveTargetPath(
                            contextText = combinedCtx,
                            fallbackCode = hunk.findCode,
                            workspaceFilePaths = workspaceFilePaths,
                            activeFilePath = globalDefaultPath
                        )
                        chunks.add(
                            buildChunk(
                                index = chunks.size + 1,
                                title = hunkTitle,
                                resolution = resolution,
                                langHint = fence.langHint,
                                findCode = hunk.findCode,
                                replaceCode = hunk.replaceCode,
                                startLineHint = hunk.startLineHint,
                                malformedWarning = hunk.malformedWarning
                            )
                        )
                    }
                }
                consumedFenceIndices.add(idx)
                continue
            }

            val split = splitSingleBlockWithDivider(fence.content)
            if (split != null) {
                val resolution = resolveTargetPath(
                    contextText = fence.headerContext,
                    fallbackCode = split.first,
                    workspaceFilePaths = workspaceFilePaths,
                    activeFilePath = globalDefaultPath
                )
                val title = extractChunkTitle(fence.headerContext) ?: "Chunk ${chunks.size + 1}"
                chunks.add(
                    buildChunk(
                        index = chunks.size + 1,
                        title = title,
                        resolution = resolution,
                        langHint = fence.langHint,
                        findCode = split.first,
                        replaceCode = split.second
                    )
                )
                consumedFenceIndices.add(idx)
            }
        }

        // Layer 4b (Stage 20A): First-class Create New File single fenced block detection
        for ((idx, fence) in fences.withIndex()) {
            if (idx in consumedFenceIndices) continue
            if (NEW_FILE_HEADING_REGEX.containsMatchIn(fence.headerContext)) {
                val rawNewPath = extractRawNewFilePath(fence.headerContext)
                    ?: extractMentionedFilePath(fence.headerContext)
                if (!rawNewPath.isNullOrBlank()) {
                    val title = extractChunkTitle(fence.headerContext)
                        ?: "Create New File: ${rawNewPath.substringAfterLast('/')}"
                    chunks.add(
                        buildNewFileChunk(
                            index = chunks.size + 1,
                            title = title,
                            rawPath = rawNewPath,
                            langHint = fence.langHint,
                            content = fence.content,
                            workspaceFilePaths = workspaceFilePaths
                        )
                    )
                    consumedFenceIndices.add(idx)
                }
            }
        }

        // Layer 4c (Stage 20C): Fenced Hashline edit blocks (`@@ L:H..L:H`, `SWAP`, `DEL`, `INS_AFTER`)
        for ((idx, fence) in fences.withIndex()) {
            if (idx in consumedFenceIndices) continue
            val ops = HashlineEngine.parseHashlineOps(fence.content)
            if (!ops.isNullOrEmpty()) {
                val resolution = resolveTargetPath(
                    contextText = fence.headerContext,
                    fallbackCode = "",
                    workspaceFilePaths = workspaceFilePaths,
                    activeFilePath = globalDefaultPath
                )
                val title = extractChunkTitle(fence.headerContext)
                    ?: "Hashline Patch ${chunks.size + 1}"
                chunks.add(
                    buildHashlineChunk(
                        index = chunks.size + 1,
                        title = title,
                        resolution = resolution,
                        langHint = fence.langHint,
                        ops = ops
                    )
                )
                consumedFenceIndices.add(idx)
            }
        }

        // Layer 5: Sequential paired fenced code blocks (zero chatter leak thanks to balanced fences)
        val remainingIndices = fences.indices.filter { it !in consumedFenceIndices }
        var ri = 0
        while (ri + 1 < remainingIndices.size) {
            val f1 = fences[remainingIndices[ri]]
            val f2 = fences[remainingIndices[ri + 1]]
            val resolution = resolveTargetPath(
                contextText = "${f1.headerContext}\n${f2.headerContext}",
                fallbackCode = f1.content,
                workspaceFilePaths = workspaceFilePaths,
                activeFilePath = globalDefaultPath
            )
            val title = extractChunkTitle(f1.headerContext) ?: "Chunk ${chunks.size + 1}"
            chunks.add(
                buildChunk(
                    index = chunks.size + 1,
                    title = title,
                    resolution = resolution,
                    langHint = f1.langHint.ifBlank { f2.langHint },
                    findCode = f1.content,
                    replaceCode = f2.content
                )
            )
            consumedFenceIndices.add(remainingIndices[ri])
            consumedFenceIndices.add(remainingIndices[ri + 1])
            ri += 2
        }

        // Layer 6: Raw unfenced unified diff fallback if no fenced chunks were extracted
        if (chunks.isEmpty() && lines.any { UNIFIED_HUNK_REGEX.matches(it) }) {
            chunks.addAll(
                parseUnifiedDiff(
                    diffText = normalized,
                    precedingContext = "",
                    workspaceFilePaths = workspaceFilePaths,
                    activeFilePath = globalDefaultPath,
                    startIndex = 1
                )
            )
        }

        // Layer 6b (Stage 20A): Unfenced multi-hunk <<<<<<< SEARCH / ======= / >>>>>>> REPLACE fallback
        if (chunks.isEmpty() && lines.any { SEARCH_MARKER_REGEX.matches(it) }) {
            val unfencedHunks = extractSearchReplaceHunks(normalized)
            unfencedHunks.forEachIndexed { idx, hunk ->
                val ctx = if (hunk.localContext.isNotBlank()) hunk.localContext else normalized.lines().take(8).joinToString("\n")
                val emptySearchNewFile = hunk.malformedWarning == null &&
                    hunk.findCode.isBlank() &&
                    hunk.replaceCode.isNotBlank() &&
                    extractRawNewFilePath(ctx) != null
                if (emptySearchNewFile) {
                    chunks.add(
                        buildNewFileChunk(
                            index = idx + 1,
                            title = "Chunk ${idx + 1}",
                            rawPath = extractRawNewFilePath(ctx)!!,
                            langHint = "",
                            content = hunk.replaceCode,
                            workspaceFilePaths = workspaceFilePaths
                        )
                    )
                } else {
                    val resolution = resolveTargetPath(
                        contextText = ctx,
                        fallbackCode = hunk.findCode,
                        workspaceFilePaths = workspaceFilePaths,
                        activeFilePath = globalDefaultPath
                    )
                    chunks.add(
                        buildChunk(
                            index = idx + 1,
                            title = "Chunk ${idx + 1}",
                            resolution = resolution,
                            langHint = "",
                            findCode = hunk.findCode,
                            replaceCode = hunk.replaceCode,
                            startLineHint = hunk.startLineHint,
                            malformedWarning = hunk.malformedWarning
                        )
                    )
                }
            }
        }

        // Layer 6c (Stage 20C): Raw unfenced Hashline edit blocks fallback
        if (chunks.isEmpty() && lines.any { HashlineEngine.isDirectiveHeader(it) }) {
            chunks.addAll(
                parseUnfencedHashlineSections(
                    lines = lines,
                    workspaceFilePaths = workspaceFilePaths,
                    activeFilePath = globalDefaultPath,
                    startIndex = 1
                )
            )
        }

        // Layer 7 (Stage 13): Fence-less plain-text header-delimited parser
        // Rescues Android copy-paste outputs where Markdown ``` backticks and ### markers were stripped.
        if (chunks.isEmpty()) {
            chunks.addAll(
                parseFencelessHeaderDelimited(
                    lines = lines,
                    workspaceFilePaths = workspaceFilePaths,
                    defaultTargetPath = globalDefaultPath
                )
            )
        }

        return chunks.mapIndexed { idx, c ->
            val idSeed = c.findCode.ifEmpty { c.replaceCode }
            c.copy(index = idx + 1, id = "chunk_${idx + 1}_${idSeed.hashCode()}")
        }
    }

    /**
     * Extracts fenced code blocks using strict fence-character (` or ~) and fence-length matching,
     * so nested triple-backticks inside a 4-backtick outer fence never prematurely close the block.
     */
    private fun extractBalancedFences(lines: List<String>): List<CodeFence> {
        val result = ArrayList<CodeFence>()
        var inFence = false
        var fenceChar = '`'
        var fenceLen = 0
        var fenceStart = -1
        var langHint = ""
        val bodyLines = ArrayList<String>()
        var lastFenceEnd = -1

        for (i in lines.indices) {
            val line = lines[i]
            val trimmed = line.trimStart()

            if (!inFence) {
                val open = parseFenceOpener(trimmed)
                if (open != null) {
                    inFence = true
                    fenceChar = open.first
                    fenceLen = open.second
                    langHint = open.third
                    fenceStart = i
                    bodyLines.clear()
                }
            } else {
                if (isFenceCloser(trimmed, fenceChar, fenceLen)) {
                    val ctxStart = maxOf(lastFenceEnd + 1, fenceStart - 12)
                    val ctx = if (ctxStart < fenceStart) {
                        lines.subList(ctxStart, fenceStart).joinToString("\n")
                    } else {
                        ""
                    }
                    result.add(
                        CodeFence(
                            startLine = fenceStart,
                            endLine = i,
                            langHint = langHint,
                            content = bodyLines.joinToString("\n"),
                            headerContext = ctx
                        )
                    )
                    inFence = false
                    lastFenceEnd = i
                } else {
                    bodyLines.add(line)
                }
            }
        }
        return result
    }

    private fun parseFenceOpener(trimmed: String): Triple<Char, Int, String>? {
        if (trimmed.length < 3) return null
        val ch = trimmed[0]
        if (ch != '`' && ch != '~') return null
        var count = 0
        while (count < trimmed.length && trimmed[count] == ch) count++
        if (count < 3) return null
        val info = trimmed.substring(count).trim()
        // Per CommonMark, backtick info strings cannot contain backticks
        if (ch == '`' && info.contains('`')) return null
        val lang = info.split(' ', '\t').firstOrNull().orEmpty().lowercase()
        return Triple(ch, count, lang)
    }

    private fun isFenceCloser(trimmed: String, fenceChar: Char, minLen: Int): Boolean {
        if (trimmed.length < minLen || trimmed[0] != fenceChar) return false
        var count = 0
        while (count < trimmed.length && trimmed[count] == fenceChar) count++
        return count >= minLen && trimmed.substring(count).isBlank()
    }

    private fun isUnifiedDiff(langHint: String, content: String): Boolean {
        if (langHint == "diff" || langHint == "patch") return true
        return content.lines().any { UNIFIED_HUNK_REGEX.matches(it) }
    }

    private fun parseUnifiedDiff(
        diffText: String,
        precedingContext: String,
        workspaceFilePaths: List<String>,
        activeFilePath: String?,
        startIndex: Int
    ): List<PatchChunk> {
        val out = ArrayList<PatchChunk>()
        val lines = diffText.split('\n')
        var currentFileContext = precedingContext
        var inHunk = false
        val findLines = ArrayList<String>()
        val replaceLines = ArrayList<String>()

        fun flushHunk() {
            if (!inHunk) return
            if (findLines.isNotEmpty() || replaceLines.isNotEmpty()) {
                val findStr = findLines.joinToString("\n")
                val replStr = replaceLines.joinToString("\n")
                val resolution = resolveTargetPath(
                    contextText = currentFileContext,
                    fallbackCode = findStr,
                    workspaceFilePaths = workspaceFilePaths,
                    activeFilePath = activeFilePath
                )
                out.add(
                    buildChunk(
                        index = startIndex + out.size,
                        title = "Diff Hunk ${out.size + 1}",
                        resolution = resolution,
                        langHint = "",
                        findCode = findStr,
                        replaceCode = replStr
                    )
                )
            }
            findLines.clear()
            replaceLines.clear()
            inHunk = false
        }

        for (line in lines) {
            when {
                line.startsWith("--- ") || line.startsWith("+++ ") -> {
                    flushHunk()
                    currentFileContext = "$currentFileContext\n$line"
                }
                UNIFIED_HUNK_REGEX.matches(line) -> {
                    flushHunk()
                    inHunk = true
                }
                inHunk -> {
                    when {
                        line.startsWith("-") && !line.startsWith("---") -> {
                            findLines.add(line.substring(1))
                        }
                        line.startsWith("+") && !line.startsWith("+++") -> {
                            replaceLines.add(line.substring(1))
                        }
                        line.startsWith(" ") -> {
                            val ctx = line.substring(1)
                            findLines.add(ctx)
                            replaceLines.add(ctx)
                        }
                        line == "\\ No newline at end of file" -> {
                            // ignore diff metadata marker
                        }
                        line.isEmpty() -> {
                            findLines.add("")
                            replaceLines.add("")
                        }
                    }
                }
            }
        }
        flushHunk()
        return out
    }

    private data class ParsedSearchReplaceHunk(
        val findCode: String,
        val replaceCode: String,
        val startLineHint: Int?,
        val malformedWarning: String?,
        val localContext: String = ""
    )

    private enum class HunkParseState {
        IDLE,
        IN_SEARCH,
        IN_REPLACE,
        SKIP_BROKEN_HUNK
    }

    /**
     * Stage 20A: Extracts EVERY `<<<<<<< SEARCH` ... `=======` ... `>>>>>>> REPLACE` hunk inside
     * a block (5-9 markers), supporting Roo Code `:start_line:N` / `:end_line:M` / `-------`
     * metadata and failing closed with `malformedWarning` on unclosed or duplicate `=======` diffs
     * (Cline #2197 bug prevention).
     */
    private fun extractSearchReplaceHunks(content: String): List<ParsedSearchReplaceHunk> {
        val lines = content.split('\n')
        val out = ArrayList<ParsedSearchReplaceHunk>()
        var state = HunkParseState.IDLE
        val searchLines = ArrayList<String>()
        val replaceLines = ArrayList<String>()
        val contextBeforeHunk = ArrayList<String>()
        var startLineHint: Int? = null
        var sawRooMeta = false
        var inSearchHeaderMeta = false

        fun resetHunkBuffers() {
            searchLines.clear()
            replaceLines.clear()
            startLineHint = null
            sawRooMeta = false
            inSearchHeaderMeta = false
        }

        fun consumeHeaderHint(line: String): Boolean {
            val startMatch = ROO_START_LINE_REGEX.find(line)
            if (startMatch != null && searchLines.isEmpty() && line.trim().startsWith(":start_line:", ignoreCase = true)) {
                startLineHint = startMatch.groupValues[1].toIntOrNull()
                sawRooMeta = true
                return true
            }
            if (ROO_END_LINE_REGEX.matches(line) && searchLines.isEmpty()) {
                sawRooMeta = true
                return true
            }
            if (sawRooMeta && searchLines.isEmpty() && ROO_META_DIVIDER_REGEX.matches(line)) {
                sawRooMeta = false
                inSearchHeaderMeta = false
                return true
            }
            return false
        }

        for (line in lines) {
            val isSearchOpen = SEARCH_MARKER_REGEX.matches(line)
            val isDivider = DIVIDER_MARKER_REGEX.matches(line)
            val isReplaceClose = REPLACE_MARKER_REGEX.matches(line)

            when (state) {
                HunkParseState.IDLE -> {
                    when {
                        isSearchOpen -> {
                            resetHunkBuffers()
                            ROO_START_LINE_REGEX.find(line)?.let { m ->
                                startLineHint = m.groupValues[1].toIntOrNull()
                            }
                            inSearchHeaderMeta = true
                            state = HunkParseState.IN_SEARCH
                        }
                        isDivider || isReplaceClose -> {
                            // Standalone stray diff marker without opening <<<<<<< SEARCH
                            out.add(
                                ParsedSearchReplaceHunk(
                                    findCode = "",
                                    replaceCode = "",
                                    startLineHint = null,
                                    malformedWarning = "Malformed SEARCH/REPLACE block: unexpected '${line.trim()}' without opening <<<<<<< SEARCH.",
                                    localContext = contextBeforeHunk.joinToString("\n")
                                )
                            )
                            contextBeforeHunk.clear()
                        }
                        else -> {
                            if (contextBeforeHunk.size >= 6) contextBeforeHunk.removeAt(0)
                            contextBeforeHunk.add(line)
                        }
                    }
                }
                HunkParseState.IN_SEARCH -> {
                    when {
                        isDivider -> {
                            inSearchHeaderMeta = false
                            state = HunkParseState.IN_REPLACE
                        }
                        isSearchOpen -> {
                            out.add(
                                ParsedSearchReplaceHunk(
                                    findCode = searchLines.joinToString("\n"),
                                    replaceCode = "",
                                    startLineHint = startLineHint,
                                    malformedWarning = "Malformed SEARCH/REPLACE block: unclosed <<<<<<< SEARCH (missing ======= and >>>>>>> REPLACE).",
                                    localContext = contextBeforeHunk.joinToString("\n")
                                )
                            )
                            contextBeforeHunk.clear()
                            resetHunkBuffers()
                            ROO_START_LINE_REGEX.find(line)?.let { m ->
                                startLineHint = m.groupValues[1].toIntOrNull()
                            }
                            inSearchHeaderMeta = true
                            state = HunkParseState.IN_SEARCH
                        }
                        isReplaceClose -> {
                            out.add(
                                ParsedSearchReplaceHunk(
                                    findCode = searchLines.joinToString("\n"),
                                    replaceCode = "",
                                    startLineHint = startLineHint,
                                    malformedWarning = "Malformed SEARCH/REPLACE block: encountered >>>>>>> REPLACE without ======= divider.",
                                    localContext = contextBeforeHunk.joinToString("\n")
                                )
                            )
                            contextBeforeHunk.clear()
                            resetHunkBuffers()
                            state = HunkParseState.IDLE
                        }
                        else -> {
                            if (inSearchHeaderMeta && consumeHeaderHint(line)) {
                                // stripped Roo metadata line
                            } else {
                                inSearchHeaderMeta = false
                                searchLines.add(line)
                            }
                        }
                    }
                }
                HunkParseState.IN_REPLACE -> {
                    when {
                        isReplaceClose -> {
                            out.add(
                                ParsedSearchReplaceHunk(
                                    findCode = searchLines.joinToString("\n"),
                                    replaceCode = replaceLines.joinToString("\n"),
                                    startLineHint = startLineHint,
                                    malformedWarning = null,
                                    localContext = contextBeforeHunk.joinToString("\n")
                                )
                            )
                            contextBeforeHunk.clear()
                            resetHunkBuffers()
                            state = HunkParseState.IDLE
                        }
                        isDivider -> {
                            // Cline #2197 guard: second ======= before >>>>>>> REPLACE
                            out.add(
                                ParsedSearchReplaceHunk(
                                    findCode = searchLines.joinToString("\n"),
                                    replaceCode = replaceLines.joinToString("\n"),
                                    startLineHint = startLineHint,
                                    malformedWarning = "Malformed SEARCH/REPLACE block: unexpected second ======= divider before closing >>>>>>> REPLACE.",
                                    localContext = contextBeforeHunk.joinToString("\n")
                                )
                            )
                            contextBeforeHunk.clear()
                            resetHunkBuffers()
                            state = HunkParseState.SKIP_BROKEN_HUNK
                        }
                        isSearchOpen -> {
                            out.add(
                                ParsedSearchReplaceHunk(
                                    findCode = searchLines.joinToString("\n"),
                                    replaceCode = replaceLines.joinToString("\n"),
                                    startLineHint = startLineHint,
                                    malformedWarning = "Malformed SEARCH/REPLACE block: missing closing >>>>>>> REPLACE marker before next <<<<<<< SEARCH.",
                                    localContext = contextBeforeHunk.joinToString("\n")
                                )
                            )
                            contextBeforeHunk.clear()
                            resetHunkBuffers()
                            ROO_START_LINE_REGEX.find(line)?.let { m ->
                                startLineHint = m.groupValues[1].toIntOrNull()
                            }
                            inSearchHeaderMeta = true
                            state = HunkParseState.IN_SEARCH
                        }
                        else -> replaceLines.add(line)
                    }
                }
                HunkParseState.SKIP_BROKEN_HUNK -> {
                    if (isReplaceClose) {
                        state = HunkParseState.IDLE
                    } else if (isSearchOpen) {
                        resetHunkBuffers()
                        ROO_START_LINE_REGEX.find(line)?.let { m ->
                            startLineHint = m.groupValues[1].toIntOrNull()
                        }
                        inSearchHeaderMeta = true
                        state = HunkParseState.IN_SEARCH
                    }
                }
            }
        }

        when (state) {
            HunkParseState.IN_SEARCH -> {
                out.add(
                    ParsedSearchReplaceHunk(
                        findCode = searchLines.joinToString("\n"),
                        replaceCode = "",
                        startLineHint = startLineHint,
                        malformedWarning = "Malformed SEARCH/REPLACE block: unclosed <<<<<<< SEARCH at end of block (missing ======= and >>>>>>> REPLACE).",
                        localContext = contextBeforeHunk.joinToString("\n")
                    )
                )
            }
            HunkParseState.IN_REPLACE -> {
                out.add(
                    ParsedSearchReplaceHunk(
                        findCode = searchLines.joinToString("\n"),
                        replaceCode = replaceLines.joinToString("\n"),
                        startLineHint = startLineHint,
                        malformedWarning = "Malformed SEARCH/REPLACE block: unclosed ======= section at end of block (missing >>>>>>> REPLACE).",
                        localContext = contextBeforeHunk.joinToString("\n")
                    )
                )
            }
            HunkParseState.IDLE, HunkParseState.SKIP_BROKEN_HUNK -> Unit
        }
        return out
    }

    private fun splitSingleBlockWithDivider(content: String): Pair<String, String>? {
        val lines = content.split('\n')
        // Internal // Replace divider
        val divIdx = lines.indexOfFirst { INTERNAL_DIVIDER_REGEX.matches(it) }
        if (divIdx in 1 until lines.lastIndex) {
            val findLines = lines.subList(0, divIdx).dropWhile {
                val t = it.trim().lowercase()
                t == "// find" || t == "// original" || t == "# find"
            }
            val replLines = lines.subList(divIdx + 1, lines.size)
            return findLines.joinToString("\n") to replLines.joinToString("\n")
        }
        return null
    }

    private fun extractRawNewFilePath(contextText: String): String? {
        for (line in contextText.split('\n').asReversed()) {
            val m = RAW_NEW_FILE_PATH_REGEX.find(line)
            if (m != null) {
                val candidate = m.groupValues[1].trim()
                if (candidate.isNotBlank() && candidate != "/dev/null") {
                    return candidate
                }
            }
        }
        return extractMentionedFilePath(contextText)
    }

    internal fun validateAndNormalizeNewFilePath(rawPath: String): String? {
        val normalized = rawPath.trim().replace('\\', '/')
        if (normalized.isEmpty()) return null
        if (normalized.startsWith("/")) return null
        if (normalized.contains("..")) return null
        val segments = normalized.split('/')
        if (segments.any { it.isBlank() || it == "." || it == ".." }) return null
        return normalized
    }

    private data class PathResolution(
        val resolvedPath: String?,
        val rawMentioned: String?,
        val ambiguousCandidates: List<String> = emptyList()
    )

    private fun resolveTargetPath(
        contextText: String,
        fallbackCode: String,
        workspaceFilePaths: List<String>,
        activeFilePath: String?
    ): PathResolution {
        val mentioned = extractMentionedFilePath(contextText)
            ?: extractMentionedFilePath(fallbackCode.lines().take(2).joinToString("\n"))

        if (mentioned.isNullOrBlank()) {
            return PathResolution(resolvedPath = activeFilePath, rawMentioned = null)
        }

        val clean = mentioned.replace('\\', '/').trimStart('/').removePrefix("a/").removePrefix("b/")
        // 1. Exact relative path match
        workspaceFilePaths.firstOrNull { it.equals(clean, ignoreCase = true) }?.let {
            return PathResolution(resolvedPath = it, rawMentioned = clean)
        }
        // 2. Suffix path match (e.g. src/main/MainActivity.kt -> app/src/main/MainActivity.kt)
        val suffixMatches = workspaceFilePaths.filter {
            it.endsWith("/$clean", ignoreCase = true)
        }
        if (suffixMatches.size == 1) {
            return PathResolution(resolvedPath = suffixMatches[0], rawMentioned = clean)
        }
        // 3. Basename fallback match
        val baseName = clean.substringAfterLast('/')
        val baseMatches = workspaceFilePaths.filter {
            it.substringAfterLast('/').equals(baseName, ignoreCase = true)
        }
        return when {
            baseMatches.size == 1 -> PathResolution(resolvedPath = baseMatches[0], rawMentioned = clean)
            baseMatches.size > 1 -> PathResolution(
                resolvedPath = null,
                rawMentioned = clean,
                ambiguousCandidates = baseMatches
            )
            else -> PathResolution(resolvedPath = activeFilePath, rawMentioned = clean)
        }
    }

    private fun extractMentionedFilePath(text: String): String? {
        val lines = text.split('\n').asReversed()
        for (line in lines) {
            for (regex in FILE_PATH_PATTERNS) {
                val m = regex.find(line)
                if (m != null) {
                    val candidate = m.groupValues[1].trim()
                    if (candidate.isNotBlank() && candidate != "/dev/null") {
                        return candidate
                    }
                }
            }
        }
        return null
    }

    private fun extractChunkTitle(contextText: String): String? {
        for (line in contextText.split('\n').asReversed()) {
            val m = CHUNK_HEADER_REGEX.find(line)
            if (m != null) {
                val num = m.groupValues[1]
                val desc = m.groupValues[2].trim().removeSuffix("**").trim()
                return when {
                    num.isNotBlank() && desc.isNotBlank() -> "Chunk $num: $desc"
                    num.isNotBlank() -> "Chunk $num"
                    desc.isNotBlank() -> desc
                    else -> null
                }
            }
        }
        return null
    }

    private fun hasHeaderMatch(contextText: String, regex: Regex): Boolean {
        return contextText.split('\n').any { regex.matches(it) }
    }

    /**
     * Stage 13: Scans the response preamble/intro (before the first chunk/find header or fence)
     * for any exact relative path or unique workspace filename substring, even when embedded
     * inside an Odia or English sentence.
     */
    internal fun extractGlobalInlineTargetPath(
        lines: List<String>,
        workspaceFilePaths: List<String>
    ): String? {
        if (workspaceFilePaths.isEmpty()) return null
        val firstMarkerIdx = lines.indexOfFirst { line ->
            val trimmed = line.trimStart()
            CHUNK_HEADER_REGEX.matches(line) ||
                FIND_HEADER_REGEX.matches(line) ||
                parseFenceOpener(trimmed) != null
        }
        val preamble = if (firstMarkerIdx > 0) {
            lines.subList(0, firstMarkerIdx).joinToString("\n")
        } else if (firstMarkerIdx < 0) {
            lines.take(20).joinToString("\n")
        } else {
            ""
        }
        if (preamble.isBlank()) return null

        val normalizedPreamble = preamble.replace('\\', '/')
        // 1. Longest exact relative path match inside prose
        val sortedByLen = workspaceFilePaths.sortedByDescending { it.length }
        for (wsPath in sortedByLen) {
            val cleanWs = wsPath.replace('\\', '/')
            val pattern = Regex("(?<![A-Za-z0-9_./-])${Regex.escape(cleanWs)}(?![A-Za-z0-9_])", RegexOption.IGNORE_CASE)
            if (pattern.containsMatchIn(normalizedPreamble)) {
                return wsPath
            }
        }
        // 2. Explicit header pattern in preamble
        extractMentionedFilePath(preamble)?.let { raw ->
            val clean = raw.replace('\\', '/').trimStart('/')
            workspaceFilePaths.firstOrNull { it.equals(clean, ignoreCase = true) }?.let { return it }
            val suffix = workspaceFilePaths.filter { it.endsWith("/$clean", ignoreCase = true) }
            if (suffix.size == 1) return suffix[0]
        }
        // 3. Unique basename substring inside prose
        val byBasename = workspaceFilePaths.groupBy { it.substringAfterLast('/').lowercase() }
        for ((_, paths) in byBasename) {
            if (paths.size != 1) continue
            val candidatePath = paths[0]
            val fileName = candidatePath.substringAfterLast('/')
            if (fileName.length < 4 || !fileName.contains('.')) continue
            val pattern = Regex("(?<![A-Za-z0-9_./-])${Regex.escape(fileName)}(?![A-Za-z0-9_])", RegexOption.IGNORE_CASE)
            if (pattern.containsMatchIn(normalizedPreamble)) {
                return candidatePath
            }
        }
        return null
    }

    /**
     * Stage 13 Layer 7: Fence-less plain-text header-delimited parser.
     * Extracts Find/Replace blocks when Android copy-paste stripped Markdown ``` backticks
     * and ### markers, cleanly stripping trailing Odia/English commentary paragraphs.
     */
    private fun parseFencelessHeaderDelimited(
        lines: List<String>,
        workspaceFilePaths: List<String>,
        defaultTargetPath: String?
    ): List<PatchChunk> {
        val out = ArrayList<PatchChunk>()
        var i = 0
        var pendingTitle: String? = null
        val pendingContext = ArrayList<String>()

        while (i < lines.size) {
            val line = lines[i]
            if (CHUNK_HEADER_REGEX.matches(line)) {
                pendingTitle = extractChunkTitle(line)
                pendingContext.clear()
                pendingContext.add(line)
                i++
                continue
            }

            if (FIND_HEADER_REGEX.matches(line)) {
                // Find matching REPLACE_HEADER_REGEX before next FIND/CHUNK header
                var replaceIdx = -1
                var scan = i + 1
                while (scan < lines.size) {
                    val sLine = lines[scan]
                    if (REPLACE_HEADER_REGEX.matches(sLine)) {
                        replaceIdx = scan
                        break
                    }
                    if (FIND_HEADER_REGEX.matches(sLine) || CHUNK_HEADER_REGEX.matches(sLine)) {
                        break
                    }
                    scan++
                }

                if (replaceIdx > i) {
                    // Find end of replace section (next CHUNK_HEADER_REGEX or FIND_HEADER_REGEX or EOF)
                    var endIdx = replaceIdx + 1
                    while (endIdx < lines.size) {
                        val eLine = lines[endIdx]
                        if (CHUNK_HEADER_REGEX.matches(eLine) || FIND_HEADER_REGEX.matches(eLine)) {
                            break
                        }
                        endIdx++
                    }

                    val rawFindLines = lines.subList(i + 1, replaceIdx)
                    val rawReplaceLines = lines.subList(replaceIdx + 1, endIdx)

                    val (findHint, cleanFindLines) = stripStrayLanguageTag(trimBlankEdges(rawFindLines))
                    val (replaceHint, trimmedReplaceLines) = stripStrayLanguageTag(trimBlankEdges(rawReplaceLines))
                    val cleanReplaceLines = trimTrailingProseLines(trimmedReplaceLines)

                    val findCode = cleanFindLines.joinToString("\n")
                    val replaceCode = cleanReplaceLines.joinToString("\n")

                    if (findCode.isNotBlank() || replaceCode.isNotBlank()) {
                        val ctxStr = pendingContext.joinToString("\n")
                        val inlineLocalPath = extractGlobalInlineTargetPath(pendingContext, workspaceFilePaths)
                        val resolution = resolveTargetPath(
                            contextText = ctxStr,
                            fallbackCode = findCode,
                            workspaceFilePaths = workspaceFilePaths,
                            activeFilePath = inlineLocalPath ?: defaultTargetPath
                        )
                        val chunkTitle = pendingTitle ?: "Chunk ${out.size + 1}"
                        out.add(
                            buildChunk(
                                index = out.size + 1,
                                title = chunkTitle,
                                resolution = resolution,
                                langHint = findHint.ifBlank { replaceHint },
                                findCode = findCode,
                                replaceCode = replaceCode
                            )
                        )
                    }

                    pendingTitle = null
                    pendingContext.clear()
                    i = endIdx
                    continue
                }
            }

            if (pendingContext.size >= 10) pendingContext.removeAt(0)
            pendingContext.add(line)
            i++
        }

        return out
    }

    private fun trimBlankEdges(lines: List<String>): List<String> {
        var start = 0
        var end = lines.size
        while (start < end && lines[start].isBlank()) start++
        while (end > start && lines[end - 1].isBlank()) end--
        return if (start < end) lines.subList(start, end) else emptyList()
    }

    private fun stripStrayLanguageTag(lines: List<String>): Pair<String, List<String>> {
        if (lines.size >= 2) {
            val first = lines[0].trim().lowercase()
            if (first in STRAY_LANG_TAG_SET) {
                return first to trimBlankEdges(lines.subList(1, lines.size))
            }
        }
        return "" to lines
    }

    /**
     * Strips trailing non-code Odia/English prose/commentary paragraphs from the end of a
     * fence-less Replace block without ever stripping Odia strings/comments inside actual code.
     */
    private fun trimTrailingProseLines(lines: List<String>): List<String> {
        if (lines.isEmpty()) return lines
        var end = lines.size
        while (end > 0) {
            val raw = lines[end - 1]
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) {
                end--
                continue
            }
            if (isTrailingNonCodeProseLine(trimmed)) {
                end--
            } else {
                break
            }
        }
        return if (end > 0) lines.subList(0, end) else emptyList()
    }

    private fun isTrailingNonCodeProseLine(trimmed: String): Boolean {
        if (trimmed.isEmpty()) return true
        // Never treat actual code comments or quoted code statements as trailing chatter
        if (trimmed.startsWith("//") || trimmed.startsWith("/*") || trimmed.startsWith("*") ||
            trimmed.startsWith("<!--") || trimmed.startsWith("#include") || trimmed.startsWith("#define")
        ) {
            return false
        }
        val hasCodePunctuation = trimmed.contains('{') || trimmed.contains('}') ||
            trimmed.contains(';') || trimmed.contains(" = ") ||
            trimmed.contains("==") || trimmed.contains("->") ||
            trimmed.contains("(\"") || trimmed.contains("\")") ||
            (trimmed.startsWith("<") && trimmed.endsWith(">"))

        // 1. Odia / Devanagari trailing prose outside quotes & code punctuation
        val hasIndicScript = trimmed.any { ch -> ch in '\u0B00'..'\u0B7F' || ch in '\u0900'..'\u097F' }
        if (hasIndicScript && !hasCodePunctuation && !trimmed.contains('"')) {
            return true
        }

        // 2. Pure English closing prose / horizontal rule outside code punctuation
        if (CLOSING_ENGLISH_PROSE_REGEX.containsMatchIn(trimmed) && !hasCodePunctuation) {
            return true
        }

        return false
    }

    private fun buildNewFileChunk(
        index: Int,
        title: String,
        rawPath: String,
        langHint: String,
        content: String,
        workspaceFilePaths: List<String>
    ): PatchChunk {
        val cleanPath = validateAndNormalizeNewFilePath(rawPath)
        if (cleanPath == null) {
            val lang = CodeLanguageDetector.detect(code = content, hintLang = langHint, filePath = rawPath)
            return PatchChunk(
                id = "chunk_${index}_${content.hashCode()}",
                index = index,
                title = title,
                targetFilePath = null,
                rawMentionedPath = rawPath,
                language = lang,
                findCode = "",
                replaceCode = content,
                isNewFile = true,
                malformedWarning = "Unsafe or invalid new file path rejected: '$rawPath'"
            )
        }
        val existingExact = workspaceFilePaths.firstOrNull { it.equals(cleanPath, ignoreCase = true) }
        val resolved = existingExact ?: cleanPath
        val overwriteWarning = if (existingExact != null) {
            "Target file '$existingExact' already exists — will overwrite"
        } else {
            null
        }
        val lang = CodeLanguageDetector.detect(code = content, hintLang = langHint, filePath = resolved)
        return PatchChunk(
            id = "chunk_${index}_${content.hashCode()}",
            index = index,
            title = title,
            targetFilePath = resolved,
            rawMentionedPath = cleanPath,
            language = lang,
            findCode = "",
            replaceCode = content,
            isNewFile = true,
            newFileOverwriteWarning = overwriteWarning
        )
    }

    private fun buildChunk(
        index: Int,
        title: String,
        resolution: PathResolution,
        langHint: String,
        findCode: String,
        replaceCode: String,
        startLineHint: Int? = null,
        malformedWarning: String? = null
    ): PatchChunk {
        val lang = CodeLanguageDetector.detect(
            code = findCode.ifBlank { replaceCode },
            hintLang = langHint,
            filePath = resolution.resolvedPath ?: resolution.rawMentioned
        )
        return PatchChunk(
            id = "chunk_${index}_${findCode.hashCode()}",
            index = index,
            title = title,
            targetFilePath = resolution.resolvedPath,
            rawMentionedPath = resolution.rawMentioned,
            ambiguousCandidates = resolution.ambiguousCandidates,
            language = lang,
            findCode = findCode,
            replaceCode = replaceCode,
            startLineHint = startLineHint,
            malformedWarning = malformedWarning
        )
    }

    private fun buildHashlineChunk(
        index: Int,
        title: String,
        resolution: PathResolution,
        langHint: String,
        ops: List<HashlineOp>
    ): PatchChunk {
        val findSummary = ops.joinToString("\n") { op ->
            val range = if (op.endLine != op.startLine) {
                "${op.startLine}:${op.startHash}..${op.endLine}:${op.endHash}"
            } else {
                "${op.startLine}:${op.startHash}"
            }
            "${op.kind.name} $range"
        }
        val replaceSummary = ops.joinToString("\n") { op ->
            if (op.replacementLines.isEmpty()) "(delete)" else op.replacementLines.joinToString("\n")
        }
        val lang = CodeLanguageDetector.detect(
            code = replaceSummary,
            hintLang = langHint,
            filePath = resolution.resolvedPath ?: resolution.rawMentioned
        )
        return PatchChunk(
            id = "chunk_${index}_${findSummary.hashCode()}",
            index = index,
            title = title,
            targetFilePath = resolution.resolvedPath,
            rawMentionedPath = resolution.rawMentioned,
            ambiguousCandidates = resolution.ambiguousCandidates,
            language = lang,
            findCode = findSummary,
            replaceCode = replaceSummary,
            startLineHint = ops.minOfOrNull { it.startLine },
            hashlineOps = ops
        )
    }

    private fun parseUnfencedHashlineSections(
        lines: List<String>,
        workspaceFilePaths: List<String>,
        activeFilePath: String?,
        startIndex: Int
    ): List<PatchChunk> {
        val result = ArrayList<PatchChunk>()
        val headerLines = ArrayList<String>()
        val bodyLines = ArrayList<String>()
        var sawDirective = false

        fun flushSection() {
            if (!sawDirective || bodyLines.isEmpty()) return
            val ops = HashlineEngine.parseHashlineOps(bodyLines.joinToString("\n"))
            if (!ops.isNullOrEmpty()) {
                val headerCtx = headerLines.joinToString("\n")
                val resolution = resolveTargetPath(
                    contextText = headerCtx,
                    fallbackCode = "",
                    workspaceFilePaths = workspaceFilePaths,
                    activeFilePath = activeFilePath
                )
                val nextIndex = startIndex + result.size
                val title = extractChunkTitle(headerCtx) ?: "Hashline Patch $nextIndex"
                result.add(
                    buildHashlineChunk(
                        index = nextIndex,
                        title = title,
                        resolution = resolution,
                        langHint = "",
                        ops = ops
                    )
                )
            }
            headerLines.clear()
            bodyLines.clear()
            sawDirective = false
        }

        for (line in lines) {
            val isDirective = HashlineEngine.isDirectiveHeader(line)
            val isBoundaryHeader = !isDirective && (
                FILE_PATH_PATTERNS.any { it.containsMatchIn(line) } ||
                    CHUNK_HEADER_REGEX.matches(line)
                )
            if (isBoundaryHeader && sawDirective) {
                flushSection()
            }
            if (isDirective) {
                sawDirective = true
                bodyLines.add(line)
            } else if (!sawDirective) {
                headerLines.add(line)
            } else {
                bodyLines.add(line)
            }
        }
        flushSection()
        return result
    }
}
