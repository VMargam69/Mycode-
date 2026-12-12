package com.example.patchforge.workspace

import androidx.compose.runtime.Immutable
import com.example.patchforge.extplugins.ExternalPluginJsonHelpers
import com.example.patchforge.extplugins.SimpleJsonValue
import java.io.File

@Immutable
data class RecentFileEntry(
    val projectId: String,
    val projectName: String,
    val relativePath: String,
    val fileName: String,
    val openedAtEpochMs: Long
)

/**
 * Pure-JVM MRU Recent Files manager persisted across sessions via DataStore.
 * Deduplicates by `(projectId, relativePath)`, keeps newest first, caps at 15 entries,
 * and prunes deleted files safely without crashing.
 */
object RecentFilesManager {
    const val MAX_RECENT_FILES = 15

    fun recordOpened(
        existing: List<RecentFileEntry>,
        entry: RecentFileEntry
    ): List<RecentFileEntry> {
        val cleanPath = entry.relativePath.trim().replace('\\', '/').trimStart('/')
        if (cleanPath.isEmpty() || entry.projectId.isBlank()) return existing
        val normalized = entry.copy(
            relativePath = cleanPath,
            fileName = entry.fileName.ifBlank { cleanPath.substringAfterLast('/') }
        )
        val filtered = existing.filterNot {
            it.projectId == normalized.projectId && it.relativePath == normalized.relativePath
        }
        return (listOf(normalized) + filtered).take(MAX_RECENT_FILES)
    }

    fun pruneMissing(
        entries: List<RecentFileEntry>,
        projectRootsById: Map<String, File>
    ): List<RecentFileEntry> {
        return entries.filter { item ->
            val root = projectRootsById[item.projectId] ?: return@filter false
            val target = resolveConfinedFile(root, item.relativePath) ?: return@filter false
            target.exists() && target.isFile
        }.take(MAX_RECENT_FILES)
    }

    fun serializeToJson(entries: List<RecentFileEntry>): String {
        val items = entries.take(MAX_RECENT_FILES).joinToString(",") { e ->
            buildString {
                append('{')
                append("\"projectId\":\"").append(escapeJson(e.projectId)).append("\",")
                append("\"projectName\":\"").append(escapeJson(e.projectName)).append("\",")
                append("\"relativePath\":\"").append(escapeJson(e.relativePath)).append("\",")
                append("\"fileName\":\"").append(escapeJson(e.fileName)).append("\",")
                append("\"openedAtEpochMs\":").append(e.openedAtEpochMs)
                append('}')
            }
        }
        return "[$items]"
    }

    fun parseFromJson(raw: String?): List<RecentFileEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        val arr = ExternalPluginJsonHelpers.parseValueOrNull(raw) as? SimpleJsonValue.Arr ?: return emptyList()
        val result = ArrayList<RecentFileEntry>(arr.items.size)
        val seen = HashSet<String>()
        for (el in arr.items) {
            val obj = el as? SimpleJsonValue.Obj ?: continue
            val pid = with(ExternalPluginJsonHelpers) { obj.str("projectId").trim() }
            val pname = with(ExternalPluginJsonHelpers) { obj.str("projectName").trim() }
            val rel = with(ExternalPluginJsonHelpers) { obj.str("relativePath").trim().replace('\\', '/').trimStart('/') }
            val fname = with(ExternalPluginJsonHelpers) { obj.str("fileName").trim() }
                .ifBlank { rel.substringAfterLast('/') }
            val ts = with(ExternalPluginJsonHelpers) { obj.long("openedAtEpochMs", 0L) }
            if (pid.isEmpty() || rel.isEmpty()) continue
            val key = "$pid::$rel"
            if (seen.add(key)) {
                result.add(RecentFileEntry(pid, pname.ifBlank { pid }, rel, fname, ts))
            }
            if (result.size >= MAX_RECENT_FILES) break
        }
        return result
    }

    private fun resolveConfinedFile(root: File, relativePath: String): File? {
        if (relativePath.contains("..") || relativePath.contains('\u0000')) return null
        val canonicalRoot = runCatching { root.canonicalPath }.getOrNull() ?: return null
        val target = File(root, relativePath)
        val canonicalTarget = runCatching { target.canonicalPath }.getOrNull() ?: return null
        return if (canonicalTarget.startsWith(canonicalRoot + File.separator)) target else null
    }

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
