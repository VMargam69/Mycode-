package com.example.patchforge.webpreview

import java.io.File
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

/**
 * Hardened scoped asset resolver for CodeForge IDE's built-in HTML/CSS/JS Live Preview.
 *
 * Security guarantees:
 * - Virtual HTTPS origin (`https://preview.codeforge.local/`).
 * - Rejects `..` path traversal, backslashes, null bytes, and symlink/canonical escapes
 *   outside the active workspace project root.
 * - Serves unsaved active editor buffer content in-memory when the requested path matches
 *   the active file so edits preview instantaneously without requiring disk writes first.
 */
object WorkspaceWebAssetResolver {

    const val VIRTUAL_HOST = "preview.codeforge.local"
    const val VIRTUAL_ORIGIN = "https://$VIRTUAL_HOST"

    fun isHtmlPath(path: String?): Boolean {
        val lower = path?.trim()?.lowercase() ?: return false
        return lower.endsWith(".html") || lower.endsWith(".htm")
    }

    fun isMarkdownPath(path: String?): Boolean {
        val lower = path?.trim()?.lowercase() ?: return false
        return lower.endsWith(".md") || lower.endsWith(".markdown")
    }

    fun normalizeRelativePath(raw: String): String {
        return raw.replace('\\', '/').trimStart('/').trim()
    }

    fun buildEntryUrl(relativePath: String): String {
        val clean = normalizeRelativePath(relativePath)
        val encodedSegments = clean.split('/')
            .filter { it.isNotEmpty() }
            .joinToString("/") { segment ->
                java.net.URLEncoder.encode(segment, StandardCharsets.UTF_8.name())
                    .replace("+", "%20")
            }
        return "$VIRTUAL_ORIGIN/$encodedSegments"
    }

    /**
     * Resolves a virtual URL request (`https://preview.codeforge.local/...`) to a normalized
     * relative path inside the workspace, or returns `null` if the URL targets another origin
     * or attempts directory traversal.
     */
    fun extractSafeRelativePath(urlString: String): String? {
        val uri = runCatching { URI(urlString) }.getOrNull() ?: return null
        if (!uri.scheme.equals("https", ignoreCase = true)) return null
        if (!uri.host.equals(VIRTUAL_HOST, ignoreCase = true)) return null

        val rawPath = uri.rawPath ?: return null
        val decoded = runCatching {
            URLDecoder.decode(rawPath, StandardCharsets.UTF_8.name())
        }.getOrNull() ?: return null

        if (decoded.indexOf('\u0000') >= 0 || decoded.contains('\\')) return null
        val trimmed = decoded.trimStart('/')
        if (trimmed.isEmpty()) return null

        val segments = trimmed.split('/')
        if (segments.any { it == ".." || it == "." || it.isEmpty() }) return null
        return segments.joinToString("/")
    }

    /**
     * Resolves a safe relative path strictly within [projectRoot]. Returns `null` if the
     * canonical target escapes [projectRoot] or does not exist as a readable file.
     */
    fun resolveWorkspaceFile(projectRoot: File, relativePath: String): File? {
        if (relativePath.isBlank() || relativePath.indexOf('\u0000') >= 0 || relativePath.contains('\\')) {
            return null
        }
        val segments = relativePath.trimStart('/').split('/')
        if (segments.any { it.isEmpty() || it == "." || it == ".." }) return null

        val canonicalRoot = runCatching { projectRoot.canonicalFile }.getOrNull() ?: return null
        val candidate = runCatching { File(canonicalRoot, relativePath).canonicalFile }.getOrNull() ?: return null

        val rootPath = canonicalRoot.path.trimEnd(File.separatorChar) + File.separatorChar
        if (!candidate.path.startsWith(rootPath)) return null
        if (!candidate.exists() || !candidate.isFile) return null
        return candidate
    }

    fun guessMimeType(path: String): String {
        return when (path.substringAfterLast('.', "").lowercase()) {
            "html", "htm" -> "text/html"
            "css" -> "text/css"
            "js", "mjs", "cjs" -> "application/javascript"
            "json", "map" -> "application/json"
            "svg" -> "image/svg+xml"
            "png" -> "image/png"
            "jpg", "jpeg" -> "image/jpeg"
            "gif" -> "image/gif"
            "webp" -> "image/webp"
            "ico" -> "image/x-icon"
            "woff" -> "font/woff"
            "woff2" -> "font/woff2"
            "ttf" -> "font/ttf"
            "otf" -> "font/otf"
            "xml" -> "application/xml"
            "txt", "md", "markdown" -> "text/plain"
            else -> "application/octet-stream"
        }
    }
}
