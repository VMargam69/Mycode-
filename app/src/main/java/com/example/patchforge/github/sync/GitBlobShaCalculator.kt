package com.example.patchforge.github.sync

import java.io.File
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

/**
 * Exact Git Blob SHA-1 calculator matching Git & GitHub REST Git Data API:
 * `SHA-1("blob " + bytes.size + "\u0000" + bytes)` -> lowercase 40-char hex string.
 */
object GitBlobShaCalculator {

    const val MAX_SYNC_FILE_BYTES: Long = 10L * 1024L * 1024L // 10 MB safe REST API cap

    fun compute(bytes: ByteArray): String {
        val header = "blob ${bytes.size}\u0000".toByteArray(StandardCharsets.US_ASCII)
        val md = MessageDigest.getInstance("SHA-1")
        md.update(header)
        md.update(bytes)
        val digest = md.digest()
        val hexChars = CharArray(digest.size * 2)
        val lut = "0123456789abcdef"
        for (i in digest.indices) {
            val v = digest[i].toInt() and 0xFF
            hexChars[i * 2] = lut[v ushr 4]
            hexChars[i * 2 + 1] = lut[v and 0x0F]
        }
        return String(hexChars)
    }

    fun computeForText(text: String): String = compute(text.toByteArray(StandardCharsets.UTF_8))

    fun isLikelyBinary(bytes: ByteArray): Boolean {
        if (bytes.isEmpty()) return false
        val inspectLen = minOf(bytes.size, 8192)
        var nonTextCount = 0
        for (i in 0 until inspectLen) {
            val b = bytes[i].toInt() and 0xFF
            if (b == 0) return true
            if (b < 0x09 || (b in 0x0E..0x1F)) {
                nonTextCount++
            }
        }
        return nonTextCount.toDouble() / inspectLen.toDouble() > 0.15
    }
}

/**
 * Built-in safe ignore filter + basic `.gitignore` rule evaluator for workspace GitHub sync.
 * Always protects against accidentally uploading build artifacts, `.git/`, keystores, or `local.properties`.
 */
class GitSyncIgnoreFilter(
    private val customRules: List<GitIgnoreRule> = emptyList()
) {
    data class GitIgnoreRule(
        val pattern: String,
        val directoryOnly: Boolean,
        val negated: Boolean,
        val regex: Regex
    )

    fun isIgnored(relativePath: String, isDirectory: Boolean = false): Boolean {
        val normalized = normalizePath(relativePath)
        if (normalized.isEmpty()) return true
        if (isAlwaysIgnored(normalized, isDirectory)) return true

        var ignored = false
        for (rule in customRules) {
            if (rule.directoryOnly && !isDirectory) {
                // Also match files inside an ignored directory
                val segments = normalized.split('/')
                val matchesParentDir = segments.dropLast(1).indices.any { idx ->
                    val prefix = segments.take(idx + 1).joinToString("/")
                    rule.regex.matches(prefix) || rule.regex.matches(segments[idx])
                }
                if (matchesParentDir) {
                    ignored = !rule.negated
                }
                continue
            }
            val fileName = normalized.substringAfterLast('/')
            val matched = if (rule.pattern.contains('/')) {
                rule.regex.matches(normalized)
            } else {
                rule.regex.matches(normalized) || rule.regex.matches(fileName)
            }
            if (matched) {
                ignored = !rule.negated
            }
        }
        return ignored
    }

    companion object {
        private val ALWAYS_IGNORED_SEGMENTS = setOf(
            ".git",
            "build",
            ".gradle",
            ".idea",
            ".cxx",
            ".externalNativeBuild",
            "node_modules",
            "__pycache__",
            ".patchforge-cache"
        )

        private val ALWAYS_IGNORED_FILENAMES = setOf(
            "local.properties",
            ".ds_store",
            "thumbs.db",
            ".patchforge-github.json"
        )

        private val ALWAYS_IGNORED_EXTENSIONS = setOf(
            "apk",
            "aab",
            "jks",
            "keystore",
            "p12",
            "pfx",
            "hprof"
        )

        fun normalizePath(raw: String): String {
            return raw.replace('\\', '/').trim().trim('/')
        }

        fun isAlwaysIgnored(normalizedPath: String, isDirectory: Boolean = false): Boolean {
            val segments = normalizedPath.split('/')
            for (seg in segments) {
                if (seg in ALWAYS_IGNORED_SEGMENTS) return true
            }
            if (!isDirectory) {
                val fileName = segments.lastOrNull().orEmpty().lowercase()
                if (fileName in ALWAYS_IGNORED_FILENAMES) return true
                if (fileName.startsWith("play-service-account") && fileName.endsWith(".json")) return true
                val ext = fileName.substringAfterLast('.', "")
                if (ext.isNotEmpty() && ext in ALWAYS_IGNORED_EXTENSIONS) return true
            }
            return false
        }

        fun fromWorkspace(workspaceDir: File): GitSyncIgnoreFilter {
            val gitIgnoreFile = File(workspaceDir, ".gitignore")
            if (!gitIgnoreFile.exists() || !gitIgnoreFile.isFile) {
                return GitSyncIgnoreFilter()
            }
            val content = runCatching { gitIgnoreFile.readText(StandardCharsets.UTF_8) }.getOrDefault("")
            return fromGitIgnoreContent(content)
        }

        fun fromGitIgnoreContent(content: String): GitSyncIgnoreFilter {
            val rules = ArrayList<GitIgnoreRule>()
            for (rawLine in content.lineSequence()) {
                val trimmed = rawLine.trim()
                if (trimmed.isEmpty() || trimmed.startsWith("#")) continue
                val negated = trimmed.startsWith("!")
                var pat = if (negated) trimmed.substring(1).trim() else trimmed
                if (pat.isEmpty()) continue
                val dirOnly = pat.endsWith("/")
                if (dirOnly) pat = pat.removeSuffix("/")
                pat = pat.removePrefix("/")
                if (pat.isEmpty()) continue
                val regex = globToRegex(pat)
                rules.add(GitIgnoreRule(pat, dirOnly, negated, regex))
            }
            return GitSyncIgnoreFilter(rules)
        }

        private fun globToRegex(glob: String): Regex {
            val sb = StringBuilder("^")
            var i = 0
            while (i < glob.length) {
                val c = glob[i]
                when {
                    c == '*' && i + 1 < glob.length && glob[i + 1] == '*' -> {
                        sb.append(".*")
                        i += 2
                        if (i < glob.length && glob[i] == '/') i++
                    }
                    c == '*' -> {
                        sb.append("[^/]*")
                        i++
                    }
                    c == '?' -> {
                        sb.append("[^/]")
                        i++
                    }
                    c in ".+()|^$\\[]{}" -> {
                        sb.append('\\').append(c)
                        i++
                    }
                    else -> {
                        sb.append(c)
                        i++
                    }
                }
            }
            sb.append("$")
            return Regex(sb.toString())
        }
    }
}

data class ScannedLocalWorkspace(
    val filesByPath: Map<String, LocalWorkspaceFileEntry>,
    val skippedOversizedPaths: List<String>
)

data class LocalWorkspaceFileEntry(
    val relativePath: String,
    val sha: String,
    val sizeBytes: Long,
    val isBinary: Boolean
)

object LocalWorkspaceScanner {
    fun scan(workspaceDir: File): ScannedLocalWorkspace {
        if (!workspaceDir.exists() || !workspaceDir.isDirectory) {
            return ScannedLocalWorkspace(emptyMap(), emptyList())
        }
        val filter = GitSyncIgnoreFilter.fromWorkspace(workspaceDir)
        val result = LinkedHashMap<String, LocalWorkspaceFileEntry>()
        val skippedOversized = ArrayList<String>()

        fun walk(dir: File, prefix: String) {
            val children = dir.listFiles()?.sortedBy { it.name } ?: return
            for (child in children) {
                val rel = if (prefix.isEmpty()) child.name else "$prefix/${child.name}"
                if (child.isDirectory) {
                    if (!filter.isIgnored(rel, isDirectory = true)) {
                        walk(child, rel)
                    }
                } else if (child.isFile) {
                    if (filter.isIgnored(rel, isDirectory = false)) continue
                    val len = child.length()
                    if (len > GitBlobShaCalculator.MAX_SYNC_FILE_BYTES) {
                        skippedOversized.add(rel)
                        continue
                    }
                    val bytes = runCatching { child.readBytes() }.getOrNull() ?: continue
                    val sha = GitBlobShaCalculator.compute(bytes)
                    result[rel] = LocalWorkspaceFileEntry(
                        relativePath = rel,
                        sha = sha,
                        sizeBytes = bytes.size.toLong(),
                        isBinary = GitBlobShaCalculator.isLikelyBinary(bytes)
                    )
                }
            }
        }

        walk(workspaceDir, "")
        return ScannedLocalWorkspace(result, skippedOversized)
    }
}
