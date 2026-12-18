package com.example.patchforge.workspace

import androidx.compose.runtime.Immutable
import com.example.patchforge.extplugins.ExternalPluginJsonHelpers
import com.example.patchforge.extplugins.SimpleJsonValue
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.text.Normalizer

@Immutable
data class ProjectCardMeta(
    val project: WorkspaceProject,
    val fileCount: Int,
    val lastModifiedMs: Long,
    val projectTypeBadge: String,
    val isPinned: Boolean,
    val isGitHubLinked: Boolean,
    val isSafLinked: Boolean
)

/**
 * Pure Kotlin helper for Home Page Multi-Project Hub metadata, type detection,
 * deterministic sorting/filtering, and safe rename validation.
 */
object ProjectHubHelper {

    private val IGNORED_SCAN_DIRS: Set<String> = setOf(
        ".git", ".gradle", "build", "node_modules", ".idea", "__pycache__", ".dart_tool"
    )

    private const val MAX_RENAME_LENGTH = 64
    private const val MAX_MTIME_SCAN_FILES = 300

    fun detectProjectTypeBadge(rootDir: File): String {
        if (!rootDir.exists() || !rootDir.isDirectory) return "Code"
        val hasTop = { name: String -> File(rootDir, name).exists() }
        return when {
            hasTop("build.gradle.kts") ||
                hasTop("build.gradle") ||
                hasTop("AndroidManifest.xml") ||
                File(rootDir, "app/build.gradle.kts").exists() ||
                File(rootDir, "app/build.gradle").exists() ||
                File(rootDir, "app/src/main/AndroidManifest.xml").exists() -> "Android"
            hasTop("package.json") -> "Web/JS"
            hasTop("CMakeLists.txt") -> "C/C++"
            hasTop("index.html") -> "HTML"
            hasTop("pyproject.toml") || hasTop("requirements.txt") -> "Python"
            else -> "Code"
        }
    }

    fun filterAndSortProjects(
        items: List<ProjectCardMeta>,
        query: String,
        activeProjectId: String?
    ): List<ProjectCardMeta> {
        val needle = query.trim().lowercase()
        val filtered = if (needle.isEmpty()) {
            items
        } else {
            items.filter { meta ->
                meta.project.name.lowercase().contains(needle) ||
                    meta.projectTypeBadge.lowercase().contains(needle)
            }
        }
        return filtered.sortedWith(
            compareByDescending<ProjectCardMeta> { it.isPinned }
                .thenByDescending { activeProjectId != null && it.project.id == activeProjectId }
                .thenByDescending { it.lastModifiedMs }
                .thenBy { it.project.name.lowercase() }
                .thenBy { it.project.id }
        )
    }

    fun sanitizeProjectRename(rawName: String): String? {
        val normalized = Normalizer.normalize(rawName.trim(), Normalizer.Form.NFC)
        if (normalized.isEmpty()) return null
        if (normalized == "." || normalized == "..") return null
        if (normalized.contains('/') || normalized.contains('\\') || normalized.contains('\u0000')) {
            return null
        }
        if (normalized.any { it.code < 0x20 }) return null
        val capped = normalized.take(MAX_RENAME_LENGTH).trim()
        if (capped.isEmpty() || capped == "." || capped == "..") return null
        return capped
    }

    fun computeProjectLastModifiedMs(rootDir: File): Long {
        if (!rootDir.exists() || !rootDir.isDirectory) return 0L
        var latest = rootDir.lastModified()
        var visited = 0
        fun walk(dir: File, depth: Int) {
            if (depth > 4 || visited >= MAX_MTIME_SCAN_FILES) return
            val children = dir.listFiles() ?: return
            for (child in children) {
                if (visited >= MAX_MTIME_SCAN_FILES) return
                val name = child.name
                if (name in IGNORED_SCAN_DIRS) continue
                visited++
                val m = child.lastModified()
                if (m > latest) latest = m
                if (child.isDirectory) {
                    walk(child, depth + 1)
                }
            }
        }
        walk(rootDir, 0)
        return latest
    }

    fun formatRelativeAge(lastModifiedMs: Long, nowMs: Long = System.currentTimeMillis()): String {
        if (lastModifiedMs <= 0L) return "—"
        val deltaMs = (nowMs - lastModifiedMs).coerceAtLeast(0L)
        val minutes = deltaMs / 60_000L
        val hours = minutes / 60L
        val days = hours / 24L
        return when {
            minutes < 1L -> "Just now"
            minutes < 60L -> "${minutes}m ago"
            hours < 24L -> "${hours}h ago"
            days < 30L -> "${days}d ago"
            else -> java.text.SimpleDateFormat("MMM d", java.util.Locale.getDefault())
                .format(java.util.Date(lastModifiedMs))
        }
    }
}

/**
 * Atomic JSON store for Home Page multi-project Hub metadata:
 * - `filesDir/pinned_projects.json` (pinned project IDs)
 * - `filesDir/project_display_names.json` (safe custom display names without renaming workspace dirs)
 * Stores strictly non-sensitive UI metadata (zero tokens or secrets).
 */
class ProjectHubStore(private val filesDir: File) {

    val pinnedProjectsFile: File
        get() = File(filesDir, "pinned_projects.json")

    val displayNamesFile: File
        get() = File(filesDir, "project_display_names.json")

    fun loadPinnedIds(): Set<String> {
        val raw = runCatching {
            if (!pinnedProjectsFile.exists() || !pinnedProjectsFile.isFile) return emptySet()
            pinnedProjectsFile.readText(StandardCharsets.UTF_8)
        }.getOrNull() ?: return emptySet()
        val obj = ExternalPluginJsonHelpers.parseObjectOrNull(raw) ?: return emptySet()
        val arr = obj.entries["pinnedIds"] as? SimpleJsonValue.Arr ?: return emptySet()
        return arr.items.mapNotNullTo(LinkedHashSet()) { item ->
            (item as? SimpleJsonValue.Str)?.value?.takeIf { it.isNotBlank() }
        }
    }

    fun savePinnedIds(pinnedIds: Set<String>) {
        val sorted = pinnedIds.filter { it.isNotBlank() }.sorted()
        val json = buildString {
            append("{\n")
            append("  \"schemaVersion\": 1,\n")
            append("  \"pinnedIds\": [")
            sorted.forEachIndexed { idx, id ->
                if (idx > 0) append(", ")
                append(jsonString(id))
            }
            append("]\n}\n")
        }
        writeStringAtomic(pinnedProjectsFile, json)
    }

    fun togglePinned(projectId: String): Set<String> {
        val current = loadPinnedIds().toMutableSet()
        if (!current.add(projectId)) current.remove(projectId)
        savePinnedIds(current)
        return current
    }

    fun removeProjectMetadata(projectId: String) {
        val pinned = loadPinnedIds()
        if (projectId in pinned) {
            savePinnedIds(pinned - projectId)
        }
        val names = loadDisplayNames()
        if (projectId in names) {
            saveDisplayNames(names - projectId)
        }
    }

    fun loadDisplayNames(): Map<String, String> {
        val raw = runCatching {
            if (!displayNamesFile.exists() || !displayNamesFile.isFile) return emptyMap()
            displayNamesFile.readText(StandardCharsets.UTF_8)
        }.getOrNull() ?: return emptyMap()
        val obj = ExternalPluginJsonHelpers.parseObjectOrNull(raw) ?: return emptyMap()
        val namesObj = obj.entries["displayNames"] as? SimpleJsonValue.Obj ?: return emptyMap()
        val out = LinkedHashMap<String, String>()
        for ((k, v) in namesObj.entries) {
            val s = (v as? SimpleJsonValue.Str)?.value
            if (k.isNotBlank() && !s.isNullOrBlank()) {
                out[k] = Normalizer.normalize(s, Normalizer.Form.NFC)
            }
        }
        return out
    }

    fun saveDisplayName(projectId: String, displayName: String) {
        val sanitized = ProjectHubHelper.sanitizeProjectRename(displayName) ?: return
        val updated = loadDisplayNames().toMutableMap()
        updated[projectId] = sanitized
        saveDisplayNames(updated)
    }

    fun saveDisplayNames(names: Map<String, String>) {
        val json = buildString {
            append("{\n")
            append("  \"schemaVersion\": 1,\n")
            append("  \"displayNames\": {\n")
            val entries = names.entries.sortedBy { it.key }
            entries.forEachIndexed { idx, (k, v) ->
                append("    ").append(jsonString(k)).append(": ").append(jsonString(v))
                if (idx < entries.lastIndex) append(",")
                append("\n")
            }
            append("  }\n}\n")
        }
        writeStringAtomic(displayNamesFile, json)
    }

    private fun writeStringAtomic(target: File, content: String) {
        target.parentFile?.mkdirs()
        val tmp = File(target.parentFile, "${target.name}.tmp")
        FileOutputStream(tmp).use { out ->
            out.write(content.toByteArray(StandardCharsets.UTF_8))
            out.flush()
            runCatching { out.fd.sync() }
        }
        if (!tmp.renameTo(target)) {
            if (target.exists()) target.delete()
            check(tmp.renameTo(target)) { "Failed to atomically write ${target.name}" }
        }
    }

    private fun jsonString(raw: String): String {
        val sb = StringBuilder(raw.length + 2)
        sb.append('"')
        for (ch in raw) {
            when (ch) {
                '\\' -> sb.append("\\\\")
                '"' -> sb.append("\\\"")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                else -> if (ch.code < 0x20) sb.append("\\u%04x".format(ch.code)) else sb.append(ch)
            }
        }
        sb.append('"')
        return sb.toString()
    }
}
