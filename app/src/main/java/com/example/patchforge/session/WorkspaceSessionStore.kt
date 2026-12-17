package com.example.patchforge.session

import com.example.patchforge.extplugins.ExternalPluginJsonHelpers
import com.example.patchforge.extplugins.SimpleJsonValue
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

/**
 * Crash-safe atomic session & draft persistence engine.
 *
 * Storage layout under [sessionDir] (e.g. `filesDir/session`):
 * - `session_v1.json`: Atomically written (`.tmp` -> fsync -> rename) workspace & tab snapshot.
 * - `drafts/<sha256>.draft`: Per-tab unsaved draft buffers flushed on debounce & app background.
 */
class WorkspaceSessionStore(private val sessionDir: File) {

    private val sessionFile: File
        get() = File(sessionDir, SESSION_FILE_NAME)

    private val draftsDir: File
        get() = File(sessionDir, DRAFTS_DIR_NAME)

    fun computeDraftKey(projectRootPath: String, relativePath: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val input = "$projectRootPath\u0000$relativePath".toByteArray(StandardCharsets.UTF_8)
        return digest.digest(input).joinToString("") { "%02x".format(it) }
    }

    fun writeDraft(projectRootPath: String, relativePath: String, content: String): String {
        val key = computeDraftKey(projectRootPath, relativePath)
        draftsDir.mkdirs()
        val target = draftFileForKey(key)
        writeStringAtomic(target, content)
        return key
    }

    fun readDraft(draftKey: String): String? {
        if (!isValidDraftKey(draftKey)) return null
        val file = draftFileForKey(draftKey)
        if (!file.exists() || !file.isFile) return null
        return runCatching { file.readText(StandardCharsets.UTF_8) }.getOrNull()
    }

    fun deleteDraft(draftKey: String?) {
        if (draftKey.isNullOrBlank() || !isValidDraftKey(draftKey)) return
        val target = draftFileForKey(draftKey)
        runCatching { target.delete() }
        runCatching { File(draftsDir, "${target.name}.tmp").delete() }
    }

    fun deleteDraftForTab(projectRootPath: String, relativePath: String) {
        deleteDraft(computeDraftKey(projectRootPath, relativePath))
    }

    fun pruneUnusedDrafts(activeDraftKeys: Set<String>) {
        if (!draftsDir.exists() || !draftsDir.isDirectory) return
        val files = draftsDir.listFiles() ?: return
        for (file in files) {
            if (!file.isFile) continue
            val name = file.name
            if (name.endsWith(".tmp")) {
                runCatching { file.delete() }
                continue
            }
            if (name.endsWith(".draft")) {
                val key = name.removeSuffix(".draft")
                if (key !in activeDraftKeys) {
                    runCatching { file.delete() }
                }
            }
        }
    }

    fun saveSnapshot(snapshot: WorkspaceSessionSnapshot) {
        sessionDir.mkdirs()
        val json = serializeSnapshot(snapshot)
        writeStringAtomic(sessionFile, json)
    }

    fun loadSnapshot(): WorkspaceSessionSnapshot? {
        val file = sessionFile
        if (!file.exists() || !file.isFile) return null
        val raw = runCatching { file.readText(StandardCharsets.UTF_8) }.getOrNull() ?: return null
        return deserializeSnapshot(raw)
    }

    fun clearSession() {
        runCatching { sessionFile.delete() }
        runCatching { File(sessionDir, "$SESSION_FILE_NAME.tmp").delete() }
        runCatching { draftsDir.deleteRecursively() }
    }

    internal fun serializeSnapshot(snapshot: WorkspaceSessionSnapshot): String {
        return buildString {
            append("{\n")
            append("  \"schemaVersion\": ").append(snapshot.schemaVersion).append(",\n")
            append("  \"activeProjectRootPath\": ").append(jsonString(snapshot.activeProjectRootPath)).append(",\n")
            append("  \"activeTabPath\": ").append(snapshot.activeTabPath?.let(::jsonString) ?: "null").append(",\n")
            append("  \"savedAtMs\": ").append(snapshot.savedAtMs).append(",\n")
            append("  \"expandedFolderPaths\": [")
            val folders = snapshot.expandedFolderPaths.toList()
            folders.forEachIndexed { idx, folder ->
                if (idx > 0) append(", ")
                append(jsonString(folder))
            }
            append("],\n")
            append("  \"openTabs\": [\n")
            snapshot.openTabs.forEachIndexed { idx, tab ->
                append("    {\n")
                append("      \"relativePath\": ").append(jsonString(tab.relativePath)).append(",\n")
                append("      \"fileName\": ").append(jsonString(tab.fileName)).append(",\n")
                append("      \"cursorLine\": ").append(tab.cursorLine.coerceAtLeast(1)).append(",\n")
                append("      \"cursorColumn\": ").append(tab.cursorColumn.coerceAtLeast(1)).append(",\n")
                append("      \"isDirty\": ").append(tab.isDirty).append(",\n")
                append("      \"isPinned\": ").append(tab.isPinned).append(",\n")
                append("      \"isReadOnly\": ").append(tab.isReadOnly).append(",\n")
                append("      \"isWelcomeTab\": ").append(tab.isWelcomeTab).append(",\n")
                append("      \"isTerminalTab\": ").append(tab.isTerminalTab).append(",\n")
                append("      \"manualGrammarModeId\": ").append(tab.manualGrammarModeId?.let(::jsonString) ?: "null").append(",\n")
                append("      \"isLanguageOverridden\": ").append(tab.isLanguageOverridden).append(",\n")
                append("      \"draftKey\": ").append(tab.draftKey?.let(::jsonString) ?: "null").append("\n")
                append("    }")
                if (idx < snapshot.openTabs.lastIndex) append(",")
                append("\n")
            }
            append("  ]\n")
            append("}")
        }
    }

    internal fun deserializeSnapshot(rawJson: String): WorkspaceSessionSnapshot? {
        val root = ExternalPluginJsonHelpers.parseObjectOrNull(rawJson) ?: return null
        val schemaVersion = root.intOrNull("schemaVersion") ?: return null
        if (schemaVersion != WorkspaceSessionSnapshot.CURRENT_SCHEMA_VERSION) return null
        val rootPath = root.stringOrNull("activeProjectRootPath")?.takeIf { it.isNotBlank() } ?: return null
        val activeTabPath = root.stringOrNull("activeTabPath")?.takeIf { it.isNotBlank() }
        val savedAtMs = root.longOrNull("savedAtMs") ?: 0L

        val expanded = LinkedHashSet<String>()
        val expandedArr = root.entries["expandedFolderPaths"] as? SimpleJsonValue.Arr
        expandedArr?.items?.forEach { item ->
            (item as? SimpleJsonValue.Str)?.value?.takeIf { it.isNotBlank() }?.let { expanded.add(it) }
        }

        val tabs = mutableListOf<SessionTabSnapshot>()
        val tabsArr = root.entries["openTabs"] as? SimpleJsonValue.Arr
        tabsArr?.items?.forEach { item ->
            val obj = item as? SimpleJsonValue.Obj ?: return@forEach
            val relPath = obj.stringOrNull("relativePath")?.takeIf { it.isNotBlank() } ?: return@forEach
            val fileName = obj.stringOrNull("fileName")?.takeIf { it.isNotBlank() }
                ?: relPath.substringAfterLast('/')
            tabs.add(
                SessionTabSnapshot(
                    relativePath = relPath,
                    fileName = fileName,
                    cursorLine = (obj.intOrNull("cursorLine") ?: 1).coerceAtLeast(1),
                    cursorColumn = (obj.intOrNull("cursorColumn") ?: 1).coerceAtLeast(1),
                    isDirty = obj.boolOrNull("isDirty") ?: false,
                    isPinned = obj.boolOrNull("isPinned") ?: false,
                    isReadOnly = obj.boolOrNull("isReadOnly") ?: false,
                    isWelcomeTab = obj.boolOrNull("isWelcomeTab") ?: false,
                    isTerminalTab = obj.boolOrNull("isTerminalTab") ?: false,
                    manualGrammarModeId = obj.stringOrNull("manualGrammarModeId")?.takeIf { it.isNotBlank() },
                    isLanguageOverridden = obj.boolOrNull("isLanguageOverridden") ?: false,
                    draftKey = obj.stringOrNull("draftKey")?.takeIf { isValidDraftKey(it) }
                )
            )
        }

        return WorkspaceSessionSnapshot(
            schemaVersion = schemaVersion,
            activeProjectRootPath = rootPath,
            activeTabPath = activeTabPath,
            openTabs = tabs,
            expandedFolderPaths = expanded,
            savedAtMs = savedAtMs
        )
    }

    private fun draftFileForKey(draftKey: String): File {
        require(isValidDraftKey(draftKey)) { "Invalid draft key" }
        return File(draftsDir, "$draftKey.draft")
    }

    private fun isValidDraftKey(key: String): Boolean {
        return key.length == 64 && key.all { ch -> ch in '0'..'9' || ch in 'a'..'f' }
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
            if (target.exists()) {
                target.delete()
            }
            check(tmp.renameTo(target)) { "Failed to atomically replace ${target.name}" }
        }
    }

    private fun SimpleJsonValue.Obj.stringOrNull(key: String): String? =
        (entries[key] as? SimpleJsonValue.Str)?.value

    private fun SimpleJsonValue.Obj.boolOrNull(key: String): Boolean? =
        (entries[key] as? SimpleJsonValue.Bool)?.value

    private fun SimpleJsonValue.Obj.intOrNull(key: String): Int? =
        (entries[key] as? SimpleJsonValue.Num)?.let { it.raw.toIntOrNull() ?: it.raw.toDoubleOrNull()?.toInt() }

    private fun SimpleJsonValue.Obj.longOrNull(key: String): Long? =
        (entries[key] as? SimpleJsonValue.Num)?.let { it.raw.toLongOrNull() ?: it.raw.toDoubleOrNull()?.toLong() }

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
                else -> {
                    if (ch.code < 0x20) {
                        sb.append("\\u%04x".format(ch.code))
                    } else {
                        sb.append(ch)
                    }
                }
            }
        }
        sb.append('"')
        return sb.toString()
    }

    companion object {
        const val SESSION_FILE_NAME = "session_v1.json"
        const val DRAFTS_DIR_NAME = "drafts"
    }
}
