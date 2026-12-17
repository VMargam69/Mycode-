package com.example.patchforge.provider

import android.provider.DocumentsContract
import java.io.File
import java.util.Locale

/**
 * Pure JVM-testable path sandbox & MIME mapping guard for [CodeForgeDocumentsProvider].
 *
 * Security Invariants:
 * 1. Exposes ONLY `filesDir/workspaces` via `"root"` and `"ws/<relative/path>"` document IDs.
 * 2. Strictly rejects `..`, `.`, null bytes, backslashes, leading slashes, or symlink escapes.
 * 3. NEVER exposes `SecureTokenStore`, `shared_prefs`, `session/`, `sync_bindings/`, or keystores.
 */
object DocumentsProviderPathGuard {

    const val ROOT_ID = "codeforge_workspaces"
    const val ROOT_DOCUMENT_ID = "root"
    const val WS_DOC_PREFIX = "ws/"

    private val FORBIDDEN_TOP_LEVEL_NAMES = setOf(
        "shared_prefs",
        "session",
        "sync_bindings",
        "keystore",
        "toolchains",
        "plugins",
        "undo_cache",
        "alpine"
    )

    fun resolveDocumentFile(workspacesRoot: File, documentId: String): File {
        val canonicalRoot = workspacesRoot.canonicalFile
        if (documentId == ROOT_DOCUMENT_ID) {
            return canonicalRoot
        }
        if (!documentId.startsWith(WS_DOC_PREFIX)) {
            throw SecurityException("Invalid document ID namespace: $documentId")
        }
        val relPath = documentId.removePrefix(WS_DOC_PREFIX)
        val cleanSegments = validateRelativeSegments(relPath)
        val candidate = File(canonicalRoot, cleanSegments.joinToString(File.separator))
        val canonicalTarget = candidate.canonicalFile
        assertWithinRoot(canonicalRoot, canonicalTarget)
        return canonicalTarget
    }

    fun resolveChildForCreation(
        workspacesRoot: File,
        parentDocumentId: String,
        displayName: String
    ): File {
        val canonicalRoot = workspacesRoot.canonicalFile
        val parentDir = resolveDocumentFile(canonicalRoot, parentDocumentId)
        if (!parentDir.exists() || !parentDir.isDirectory) {
            throw SecurityException("Parent document is not a valid directory: $parentDocumentId")
        }
        val cleanName = validateSingleEntryName(displayName)
        if (parentDocumentId == ROOT_DOCUMENT_ID && cleanName.lowercase(Locale.US) in FORBIDDEN_TOP_LEVEL_NAMES) {
            throw SecurityException("Reserved internal name cannot be created under workspaces root: $cleanName")
        }
        val candidate = File(parentDir, cleanName)
        val canonicalParent = candidate.parentFile?.canonicalFile ?: throw SecurityException("Invalid parent")
        assertWithinRoot(canonicalRoot, canonicalParent)
        val canonicalCandidate = candidate.canonicalFile
        assertWithinRoot(canonicalRoot, canonicalCandidate)
        return candidate
    }

    fun validateRenameTarget(
        workspacesRoot: File,
        targetFile: File,
        newDisplayName: String
    ): File {
        val canonicalRoot = workspacesRoot.canonicalFile
        val canonicalTarget = targetFile.canonicalFile
        if (canonicalTarget == canonicalRoot) {
            throw SecurityException("Cannot rename CodeForge workspaces root")
        }
        assertWithinRoot(canonicalRoot, canonicalTarget)
        val cleanName = validateSingleEntryName(newDisplayName)
        val parentDir = canonicalTarget.parentFile?.canonicalFile
            ?: throw SecurityException("Target has no valid parent")
        val destination = File(parentDir, cleanName)
        assertWithinRoot(canonicalRoot, destination.canonicalFile)
        return destination
    }

    fun documentIdForFile(workspacesRoot: File, target: File): String {
        val canonicalRoot = workspacesRoot.canonicalFile
        val canonicalTarget = target.canonicalFile
        if (canonicalTarget == canonicalRoot) {
            return ROOT_DOCUMENT_ID
        }
        assertWithinRoot(canonicalRoot, canonicalTarget)
        val rel = canonicalTarget.path.removePrefix(canonicalRoot.path + File.separator)
            .replace(File.separatorChar, '/')
        return "$WS_DOC_PREFIX$rel"
    }

    fun isChild(workspacesRoot: File, parentDocumentId: String, documentId: String): Boolean {
        return runCatching {
            val parent = resolveDocumentFile(workspacesRoot, parentDocumentId).canonicalFile
            val child = resolveDocumentFile(workspacesRoot, documentId).canonicalFile
            if (parent == child) return@runCatching false
            child.path.startsWith(parent.path + File.separator)
        }.getOrDefault(false)
    }

    fun validateSingleEntryName(rawName: String): String {
        if (rawName.contains('\u0000')) {
            throw SecurityException("Null byte is not allowed in file name")
        }
        if (rawName.contains('/') || rawName.contains('\\')) {
            throw SecurityException("Path separator is not allowed in file name: $rawName")
        }
        val trimmed = rawName.trim()
        if (trimmed.isEmpty() || trimmed == "." || trimmed == "..") {
            throw SecurityException("Unsafe file name: '$rawName'")
        }
        return trimmed
    }

    fun validateRelativeSegments(relPath: String): List<String> {
        if (relPath.isEmpty()) {
            throw SecurityException("Empty relative document path")
        }
        if (relPath.contains('\u0000') || relPath.contains('\\')) {
            throw SecurityException("Forbidden character in document path: $relPath")
        }
        if (relPath.startsWith('/')) {
            throw SecurityException("Absolute paths are not allowed: $relPath")
        }
        val segments = relPath.split('/')
        for (seg in segments) {
            if (seg.isEmpty() || seg == "." || seg == "..") {
                throw SecurityException("Path traversal segment rejected: $relPath")
            }
        }
        return segments
    }

    private fun assertWithinRoot(canonicalRoot: File, canonicalTarget: File) {
        val rootPrefix = canonicalRoot.path + File.separator
        if (canonicalTarget.path != canonicalRoot.path && !canonicalTarget.path.startsWith(rootPrefix)) {
            throw SecurityException("Path escapes CodeForge workspaces sandbox: ${canonicalTarget.path}")
        }
    }

    fun guessMimeType(file: File): String = guessMimeTypeFromName(file.name, file.isDirectory)

    fun guessMimeTypeFromName(fileName: String, isDirectory: Boolean): String {
        if (isDirectory) return DocumentsContract.Document.MIME_TYPE_DIR
        val lower = fileName.lowercase(Locale.US)
        return when {
            lower.endsWith(".kt") || lower.endsWith(".kts") -> "text/x-kotlin"
            lower.endsWith(".java") -> "text/x-java-source"
            lower.endsWith(".xml") -> "application/xml"
            lower.endsWith(".json") -> "application/json"
            lower.endsWith(".html") || lower.endsWith(".htm") -> "text/html"
            lower.endsWith(".css") -> "text/css"
            lower.endsWith(".js") || lower.endsWith(".mjs") -> "application/javascript"
            lower.endsWith(".ts") -> "text/typescript"
            lower.endsWith(".md") || lower.endsWith(".markdown") -> "text/markdown"
            lower.endsWith(".cpp") || lower.endsWith(".cc") || lower.endsWith(".c") ||
                lower.endsWith(".h") || lower.endsWith(".hpp") -> "text/x-c"
            lower.endsWith(".gradle") || lower.endsWith(".toml") || lower.endsWith(".properties") ||
                lower.endsWith(".pro") || lower.endsWith(".txt") || lower.endsWith(".yaml") ||
                lower.endsWith(".yml") || lower.endsWith(".sh") || lower == ".gitignore" ||
                lower == "cmakelists.txt" || lower == "makefile" || lower == "dockerfile" -> "text/plain"
            lower.endsWith(".svg") -> "image/svg+xml"
            lower.endsWith(".png") -> "image/png"
            lower.endsWith(".jpg") || lower.endsWith(".jpeg") -> "image/jpeg"
            lower.endsWith(".webp") -> "image/webp"
            lower.endsWith(".zip") -> "application/zip"
            lower.endsWith(".apk") -> "application/vnd.android.package-archive"
            lower.endsWith(".aab") || lower.endsWith(".jar") || lower.endsWith(".so") -> "application/octet-stream"
            else -> "text/plain"
        }
    }
}
