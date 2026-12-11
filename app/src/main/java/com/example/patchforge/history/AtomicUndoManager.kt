package com.example.patchforge.history

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * Metadata and (optionally in-memory) contents for an atomic multi-file snapshot.
 * When [AtomicUndoManager] is initialized with a [cacheRootDir], full file payloads are stored
 * as GZIP-compressed files under `filesDir/undo_cache/<workspaceId>/<snapshotId>/`, keeping only
 * lightweight metadata in RAM for zero GC stutter and zero OOM on 50+ file batch patches.
 */
data class AtomicSnapshot(
    val id: Long,
    val label: String,
    val timestampMs: Long,
    val beforeContents: Map<String, String?>, // empty when disk-backed
    val afterContents: Map<String, String?>,  // empty when disk-backed
    val affectedPaths: Set<String> = beforeContents.keys + afterContents.keys,
    val isDiskBacked: Boolean = false
)

private data class DiskEntryRecord(
    val relativePath: String,
    val beforeFileName: String?, // null => file did not exist before
    val afterFileName: String?   // null => file deleted after
)

private data class StoredSnapshot(
    val publicMeta: AtomicSnapshot,
    val diskDir: File?,
    val diskRecords: List<DiskEntryRecord>
)

class AtomicUndoManager(
    private val maxSnapshots: Int = 25,
    private var cacheRootDir: File? = null
) {
    private val undoStack = ArrayDeque<StoredSnapshot>()
    private val redoStack = ArrayDeque<StoredSnapshot>()
    private var nextId: Long = 1L

    val canUndo: Boolean
        get() = undoStack.isNotEmpty()

    val canRedo: Boolean
        get() = redoStack.isNotEmpty()

    val undoCount: Int
        get() = undoStack.size

    val redoCount: Int
        get() = redoStack.size

    val lastUndoLabel: String?
        get() = undoStack.lastOrNull()?.publicMeta?.label

    val lastRedoLabel: String?
        get() = redoStack.lastOrNull()?.publicMeta?.label

    val isDiskBackedEnabled: Boolean
        get() = cacheRootDir != null

    /**
     * Switches the disk cache directory (e.g., when switching workspaces) and clears active stacks.
     */
    fun bindWorkspaceCacheDir(newCacheDir: File?) {
        clear()
        cacheRootDir = newCacheDir
        newCacheDir?.mkdirs()
    }

    fun clear() {
        while (undoStack.isNotEmpty()) {
            cleanupDiskSnapshot(undoStack.removeFirst())
        }
        while (redoStack.isNotEmpty()) {
            cleanupDiskSnapshot(redoStack.removeFirst())
        }
    }

    /**
     * Applies [mutations] (`relativePath -> newContent`) atomically while recording a single
     * rollback snapshot (disk-backed GZIP when [cacheRootDir] is configured, else in-memory).
     */
    fun applyBatch(
        label: String,
        mutations: Map<String, String>,
        readFileOrNull: (relativePath: String) -> String?,
        writeFileAtomic: (relativePath: String, content: String) -> Unit
    ): AtomicSnapshot? {
        if (mutations.isEmpty()) return null

        val before = LinkedHashMap<String, String?>(mutations.size)
        val after = LinkedHashMap<String, String?>(mutations.size)

        for ((path, newContent) in mutations) {
            val prev = readFileOrNull(path)
            if (prev == newContent) continue
            before[path] = prev
            after[path] = newContent
        }
        if (after.isEmpty()) return null

        val written = ArrayList<String>(after.size)
        try {
            for ((path, newContent) in after) {
                if (newContent != null) {
                    writeFileAtomic(path, newContent)
                    written.add(path)
                }
            }
        } catch (e: Exception) {
            for (path in written) {
                val orig = before[path]
                if (orig != null) {
                    runCatching { writeFileAtomic(path, orig) }
                }
            }
            throw e
        }

        val snapId = nextId++
        val timestamp = System.currentTimeMillis()
        val diskRoot = cacheRootDir

        val stored = if (diskRoot != null) {
            diskRoot.mkdirs()
            val snapDir = File(diskRoot, "snap_${snapId}_$timestamp").apply { mkdirs() }
            val records = ArrayList<DiskEntryRecord>(after.size)
            var fileIdx = 0
            for (path in after.keys) {
                val bText = before[path]
                val aText = after[path]
                val bName = if (bText != null) {
                    val name = "b_$fileIdx.gz"
                    writeGzipUtf8(File(snapDir, name), bText)
                    name
                } else null
                val aName = if (aText != null) {
                    val name = "a_$fileIdx.gz"
                    writeGzipUtf8(File(snapDir, name), aText)
                    name
                } else null
                records.add(DiskEntryRecord(path, bName, aName))
                fileIdx++
            }
            val meta = AtomicSnapshot(
                id = snapId,
                label = label,
                timestampMs = timestamp,
                beforeContents = emptyMap(),
                afterContents = emptyMap(),
                affectedPaths = after.keys.toSet(),
                isDiskBacked = true
            )
            StoredSnapshot(meta, snapDir, records)
        } else {
            val meta = AtomicSnapshot(
                id = snapId,
                label = label,
                timestampMs = timestamp,
                beforeContents = before,
                afterContents = after,
                affectedPaths = after.keys.toSet(),
                isDiskBacked = false
            )
            StoredSnapshot(meta, null, emptyList())
        }

        undoStack.addLast(stored)
        while (undoStack.size > maxSnapshots) {
            cleanupDiskSnapshot(undoStack.removeFirst())
        }
        while (redoStack.isNotEmpty()) {
            cleanupDiskSnapshot(redoStack.removeFirst())
        }
        return stored.publicMeta
    }

    /**
     * Rolls back the most recent atomic batch across all affected files.
     * Returns the set of relative file paths restored so open tabs can refresh immediately.
     */
    fun undo(
        writeFileAtomic: (relativePath: String, content: String) -> Unit,
        deleteFile: (relativePath: String) -> Unit
    ): Set<String> {
        val stored = undoStack.removeLastOrNull() ?: return emptySet()
        if (stored.diskDir != null) {
            for (rec in stored.diskRecords) {
                if (rec.beforeFileName == null) {
                    deleteFile(rec.relativePath)
                } else {
                    val restored = readGzipUtf8(File(stored.diskDir, rec.beforeFileName))
                    writeFileAtomic(rec.relativePath, restored)
                }
            }
        } else {
            for ((path, prevContent) in stored.publicMeta.beforeContents) {
                if (prevContent == null) deleteFile(path) else writeFileAtomic(path, prevContent)
            }
        }
        redoStack.addLast(stored)
        while (redoStack.size > maxSnapshots) {
            cleanupDiskSnapshot(redoStack.removeFirst())
        }
        return stored.publicMeta.affectedPaths
    }

    /**
     * Re-applies the most recently undone atomic batch across all affected files.
     */
    fun redo(
        writeFileAtomic: (relativePath: String, content: String) -> Unit,
        deleteFile: (relativePath: String) -> Unit
    ): Set<String> {
        val stored = redoStack.removeLastOrNull() ?: return emptySet()
        if (stored.diskDir != null) {
            for (rec in stored.diskRecords) {
                if (rec.afterFileName == null) {
                    deleteFile(rec.relativePath)
                } else {
                    val nextText = readGzipUtf8(File(stored.diskDir, rec.afterFileName))
                    writeFileAtomic(rec.relativePath, nextText)
                }
            }
        } else {
            for ((path, nextContent) in stored.publicMeta.afterContents) {
                if (nextContent == null) deleteFile(path) else writeFileAtomic(path, nextContent)
            }
        }
        undoStack.addLast(stored)
        while (undoStack.size > maxSnapshots) {
            cleanupDiskSnapshot(undoStack.removeFirst())
        }
        return stored.publicMeta.affectedPaths
    }

    private fun cleanupDiskSnapshot(stored: StoredSnapshot) {
        stored.diskDir?.let { dir ->
            if (dir.exists()) runCatching { dir.deleteRecursively() }
        }
    }

    private fun writeGzipUtf8(file: File, content: String) {
        FileOutputStream(file).use { fos ->
            GZIPOutputStream(fos).use { gzos ->
                gzos.write(content.toByteArray(StandardCharsets.UTF_8))
            }
        }
    }

    private fun readGzipUtf8(file: File): String {
        FileInputStream(file).use { fis ->
            GZIPInputStream(fis).use { gzis ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var read = gzis.read(buf)
                while (read != -1) {
                    out.write(buf, 0, read)
                    read = gzis.read(buf)
                }
                return out.toString(StandardCharsets.UTF_8.name())
            }
        }
    }
}
