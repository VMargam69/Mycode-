package com.example.patchforge.workspace

import androidx.compose.runtime.Immutable
import java.io.File
import java.util.Locale

@Immutable
data class BreadcrumbSegment(
    val label: String,
    val relativeDir: String
)

@Immutable
data class BrowserFileEntry(
    val name: String,
    val relativePath: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val language: CodeLanguage,
    val isHidden: Boolean
)

/**
 * Pure-JVM logic for PatchForge's Breadcrumb File Browser.
 * Strictly enforces canonical path confinement inside `workspaceRoot` (blocks `..` escapes).
 */
object BreadcrumbFileBrowserLogic {

    fun normalizeRelativeDir(raw: String): String {
        val cleaned = raw.trim().replace('\\', '/').trim('/')
        if (cleaned.isEmpty()) return ""
        val parts = cleaned.split('/').filter { it.isNotEmpty() && it != "." }
        if (parts.any { it == ".." || it.contains('\u0000') }) {
            throw SecurityException("Blocked path traversal outside workspace boundary.")
        }
        return parts.joinToString("/")
    }

    fun buildSegments(rootLabel: String, relativeDir: String): List<BreadcrumbSegment> {
        val safeRoot = rootLabel.ifBlank { "workspace" }
        val list = mutableListOf(BreadcrumbSegment(label = safeRoot, relativeDir = ""))
        val normalized = runCatching { normalizeRelativeDir(relativeDir) }.getOrDefault("")
        if (normalized.isEmpty()) return list
        val acc = StringBuilder()
        for (part in normalized.split('/')) {
            if (acc.isNotEmpty()) acc.append('/')
            acc.append(part)
            list.add(BreadcrumbSegment(label = part, relativeDir = acc.toString()))
        }
        return list
    }

    fun parentRelativeDir(relativeDir: String): String {
        val normalized = runCatching { normalizeRelativeDir(relativeDir) }.getOrDefault("")
        if (normalized.isEmpty() || !normalized.contains('/')) return ""
        return normalized.substringBeforeLast('/')
    }

    fun resolveConfinedDir(workspaceRoot: File, relativeDir: String): File? {
        val normalized = runCatching { normalizeRelativeDir(relativeDir) }.getOrNull() ?: return null
        val canonicalRoot = runCatching { workspaceRoot.canonicalPath }.getOrNull() ?: return null
        val target = if (normalized.isEmpty()) workspaceRoot else File(workspaceRoot, normalized)
        val canonicalTarget = runCatching { target.canonicalPath }.getOrNull() ?: return null
        val confined = canonicalTarget == canonicalRoot ||
            canonicalTarget.startsWith(canonicalRoot + File.separator)
        if (!confined) return null
        return if (target.exists() && target.isDirectory) target else null
    }

    fun listEntries(
        workspaceRoot: File,
        relativeDir: String,
        showHidden: Boolean,
        query: String = ""
    ): Result<List<BrowserFileEntry>> {
        val normalized = runCatching { normalizeRelativeDir(relativeDir) }
            .getOrElse { return Result.failure(it) }
        val dir = resolveConfinedDir(workspaceRoot, normalized)
            ?: return Result.failure(SecurityException("Directory outside workspace or not found: '$relativeDir'"))

        val q = query.trim().lowercase(Locale.US)
        val children = dir.listFiles().orEmpty()
        val entries = children.mapNotNull { file ->
            val name = file.name
            val hidden = name.startsWith(".")
            if (hidden && !showHidden) return@mapNotNull null
            if (q.isNotEmpty() && !name.lowercase(Locale.US).contains(q)) return@mapNotNull null
            val rel = if (normalized.isEmpty()) name else "$normalized/$name"
            BrowserFileEntry(
                name = name,
                relativePath = rel,
                isDirectory = file.isDirectory,
                sizeBytes = if (file.isFile) file.length() else 0L,
                language = if (file.isDirectory) CodeLanguage.PLAIN else CodeLanguage.fromFileName(name),
                isHidden = hidden
            )
        }.sortedWith(
            compareByDescending<BrowserFileEntry> { it.isDirectory }
                .thenBy { it.name.lowercase(Locale.US) }
        )
        return Result.success(entries)
    }
}
