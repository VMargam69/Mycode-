package com.example.patchforge.history

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AtomicUndoManagerTest {

    @Test
    fun `multi-file batch apply supports single-step atomic rollback and redo`() {
        val store = linkedMapOf(
            "app/MainActivity.kt" to "val v = 1",
            "app/native.cpp" to "int x = 10;"
        )
        val manager = AtomicUndoManager(maxSnapshots = 25)

        manager.applyBatch(
            label = "Multi-file AI Patch",
            mutations = mapOf(
                "app/MainActivity.kt" to "val v = 2",
                "app/native.cpp" to "int x = 20;",
                "app/NewHelper.kt" to "fun helper() = true"
            ),
            readFileOrNull = { store[it] },
            writeFileAtomic = { path, content -> store[path] = content }
        )

        assertTrue(manager.canUndo)
        assertFalse(manager.canRedo)
        assertEquals("val v = 2", store["app/MainActivity.kt"])
        assertEquals("int x = 20;", store["app/native.cpp"])
        assertEquals("fun helper() = true", store["app/NewHelper.kt"])

        // Single-step atomic undo restores ALL modified files and removes newly created file
        val restored = manager.undo(
            writeFileAtomic = { path, content -> store[path] = content },
            deleteFile = { path -> store.remove(path) }
        )
        assertEquals(setOf("app/MainActivity.kt", "app/native.cpp", "app/NewHelper.kt"), restored)
        assertEquals("val v = 1", store["app/MainActivity.kt"])
        assertEquals("int x = 10;", store["app/native.cpp"])
        assertFalse(store.containsKey("app/NewHelper.kt"))
        assertFalse(manager.canUndo)
        assertTrue(manager.canRedo)

        // Single-step atomic redo re-applies ALL files
        val redone = manager.redo(
            writeFileAtomic = { path, content -> store[path] = content },
            deleteFile = { path -> store.remove(path) }
        )
        assertEquals(3, redone.size)
        assertEquals("val v = 2", store["app/MainActivity.kt"])
        assertEquals("int x = 20;", store["app/native.cpp"])
        assertEquals("fun helper() = true", store["app/NewHelper.kt"])
    }

    @Test
    fun `enforces bounded 25 snapshot capacity`() {
        val store = linkedMapOf("a.kt" to "0")
        val manager = AtomicUndoManager(maxSnapshots = 25)

        for (i in 1..30) {
            manager.applyBatch(
                label = "Edit $i",
                mutations = mapOf("a.kt" to "$i"),
                readFileOrNull = { store[it] },
                writeFileAtomic = { p, c -> store[p] = c }
            )
        }
        assertEquals(25, manager.undoCount)
    }
}
