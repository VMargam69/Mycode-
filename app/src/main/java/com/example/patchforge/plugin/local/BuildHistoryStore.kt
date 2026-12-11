package com.example.patchforge.plugin.local

import androidx.compose.runtime.Immutable
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.charset.StandardCharsets

@Immutable
data class BuildHistoryEntry(
    val id: Long,
    val workspaceId: String,
    val timestampMs: Long,
    val mode: String,       // "GitHub" or "Local Offline"
    val variant: String,    // "release" or "debug"
    val format: String,     // "aab" or "apk"
    val success: Boolean,
    val summary: String,
    val artifactPath: String? = null,
    val artifactSizeBytes: Long = 0L,
    val elf16KbAligned: Boolean? = null
)

/**
 * Persists per-workspace build history records under `filesDir/build_history/<workspaceId>.json`.
 */
class BuildHistoryStore(
    private val historyRootDir: File,
    private val maxEntriesPerWorkspace: Int = 30
) {
    init {
        historyRootDir.mkdirs()
    }

    private fun workspaceFile(workspaceId: String): File {
        val safeId = workspaceId.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "default" }
        return File(historyRootDir, "$safeId.json")
    }

    fun loadHistory(workspaceId: String): List<BuildHistoryEntry> {
        val file = workspaceFile(workspaceId)
        if (!file.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(file.readText(StandardCharsets.UTF_8))
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        BuildHistoryEntry(
                            id = o.optLong("id", i.toLong()),
                            workspaceId = o.optString("workspaceId", workspaceId),
                            timestampMs = o.optLong("timestampMs", 0L),
                            mode = o.optString("mode", "Local Offline"),
                            variant = o.optString("variant", "debug"),
                            format = o.optString("format", "apk"),
                            success = o.optBoolean("success", false),
                            summary = o.optString("summary", ""),
                            artifactPath = o.optString("artifactPath", "").ifBlank { null },
                            artifactSizeBytes = o.optLong("artifactSizeBytes", 0L),
                            elf16KbAligned = if (o.has("elf16KbAligned") && !o.isNull("elf16KbAligned")) {
                                o.optBoolean("elf16KbAligned")
                            } else null
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun recordBuild(entry: BuildHistoryEntry): List<BuildHistoryEntry> {
        val existing = loadHistory(entry.workspaceId)
        val updated = (listOf(entry) + existing).take(maxEntriesPerWorkspace)
        saveHistory(entry.workspaceId, updated)
        return updated
    }

    private fun saveHistory(workspaceId: String, entries: List<BuildHistoryEntry>) {
        historyRootDir.mkdirs()
        val arr = JSONArray()
        for (e in entries) {
            val o = JSONObject()
            o.put("id", e.id)
            o.put("workspaceId", e.workspaceId)
            o.put("timestampMs", e.timestampMs)
            o.put("mode", e.mode)
            o.put("variant", e.variant)
            o.put("format", e.format)
            o.put("success", e.success)
            o.put("summary", e.summary)
            if (e.artifactPath != null) o.put("artifactPath", e.artifactPath)
            o.put("artifactSizeBytes", e.artifactSizeBytes)
            if (e.elf16KbAligned != null) o.put("elf16KbAligned", e.elf16KbAligned)
            arr.put(o)
        }
        val target = workspaceFile(workspaceId)
        val tmp = File(historyRootDir, "${target.name}.tmp")
        tmp.writeText(arr.toString(2), StandardCharsets.UTF_8)
        if (!tmp.renameTo(target)) {
            target.writeText(arr.toString(2), StandardCharsets.UTF_8)
            tmp.delete()
        }
    }
}
