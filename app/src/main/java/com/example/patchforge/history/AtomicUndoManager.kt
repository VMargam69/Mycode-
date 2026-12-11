package com.example.patchforge.history

/**
 * Atomic multi-file batch undo/redo history manager (bounded to [maxSnapshots]).
 * Every single-file or multi-file patch batch is captured as one atomic snapshot so a single
 * Undo restores ALL files modified in that batch.
 */
data class AtomicSnapshot(
    val id: Long,
    val label: String,
    val timestampMs: Long,
    val beforeContents: Map<String, String?>, // null => file did not exist
    val afterContents: Map<String, String?>
)

class AtomicUndoManager(
    private val maxSnapshots: Int = 25
) {
    private val undoStack = ArrayDeque<AtomicSnapshot>()
    private val redoStack = ArrayDeque<AtomicSnapshot>()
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
        get() = undoStack.lastOrNull()?.label

    val lastRedoLabel: String?
        get() = redoStack.lastOrNull()?.label

    fun clear() {
        undoStack.clear()
        redoStack.clear()
    }

    /**
     * Applies [mutations] (`relativePath -> newContent`) atomically while recording a single
     * rollback snapshot containing every touched file's prior content.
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

        // Write all mutations; roll back already-written files if an I/O exception occurs mid-batch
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

        val snapshot = AtomicSnapshot(
            id = nextId++,
            label = label,
            timestampMs = System.currentTimeMillis(),
            beforeContents = before,
            afterContents = after
        )

        undoStack.addLast(snapshot)
        while (undoStack.size > maxSnapshots) {
            undoStack.removeFirst()
        }
        redoStack.clear()
        return snapshot
    }

    /**
     * Rolls back the most recent atomic batch across all affected files.
     * Returns the set of relative file paths restored so open tabs can refresh immediately.
     */
    fun undo(
        writeFileAtomic: (relativePath: String, content: String) -> Unit,
        deleteFile: (relativePath: String) -> Unit
    ): Set<String> {
        val snapshot = undoStack.removeLastOrNull() ?: return emptySet()
        for ((path, prevContent) in snapshot.beforeContents) {
            if (prevContent == null) {
                deleteFile(path)
            } else {
                writeFileAtomic(path, prevContent)
            }
        }
        redoStack.addLast(snapshot)
        while (redoStack.size > maxSnapshots) {
            redoStack.removeFirst()
        }
        return snapshot.beforeContents.keys
    }

    /**
     * Re-applies the most recently undone atomic batch across all affected files.
     * Returns the set of relative file paths updated.
     */
    fun redo(
        writeFileAtomic: (relativePath: String, content: String) -> Unit,
        deleteFile: (relativePath: String) -> Unit
    ): Set<String> {
        val snapshot = redoStack.removeLastOrNull() ?: return emptySet()
        for ((path, nextContent) in snapshot.afterContents) {
            if (nextContent == null) {
                deleteFile(path)
            } else {
                writeFileAtomic(path, nextContent)
            }
        }
        undoStack.addLast(snapshot)
        while (undoStack.size > maxSnapshots) {
            undoStack.removeFirst()
        }
        return snapshot.afterContents.keys
    }
}
