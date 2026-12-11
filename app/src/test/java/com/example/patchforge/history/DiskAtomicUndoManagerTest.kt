package com.example.patchforge.history

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class DiskAtomicUndoManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun diskBackedSnapshotStoresCompressedFilesOnDiskAndKeepsRamMetadataLight() {
        val cacheDir = tempFolder.newFolder("undo_cache_ws1")
        val manager = AtomicUndoManager(maxSnapshots = 25, cacheRootDir = cacheDir)
        assertTrue(manager.isDiskBackedEnabled)

        val zwj = "\u200D"
        val zwnj = "\u200C"
        val diskState = LinkedHashMap<String, String>()
        for (i in 1..12) {
            diskState["app/src/File$i.kt"] = "val label$i = \"ଓଡ଼ିଆ${zwj}କୋଡ୍${zwnj}_v1_$i\""
        }

        val mutations = LinkedHashMap<String, String>()
        for (i in 1..12) {
            mutations["app/src/File$i.kt"] = "val label$i = \"ଓଡ଼ିଆ${zwj}କୋଡ୍${zwnj}_v2_$i\""
        }

        val snap = manager.applyBatch(
            label = "Batch patch 12 files",
            mutations = mutations,
            readFileOrNull = { diskState[it] },
            writeFileAtomic = { p, c -> diskState[p] = c }
        )

        assertNotNull(snap)
        assertTrue(snap!!.isDiskBacked)
        assertTrue("RAM beforeContents must be empty when disk-backed", snap.beforeContents.isEmpty())
        assertTrue("RAM afterContents must be empty when disk-backed", snap.afterContents.isEmpty())
        assertEquals(12, snap.affectedPaths.size)

        val snapDirs = cacheDir.listFiles()?.filter { it.isDirectory }.orEmpty()
        assertEquals(1, snapDirs.size)
        val gzFiles = snapDirs.first().listFiles()?.filter { it.name.endsWith(".gz") }.orEmpty()
        assertEquals("Expect 12 before + 12 after .gz files", 24, gzFiles.size)

        // Atomic Undo restores all 12 files with Odia ZWJ/ZWNJ intact
        val undone = manager.undo(
            writeFileAtomic = { p, c -> diskState[p] = c },
            deleteFile = { p -> diskState.remove(p) }
        )
        assertEquals(12, undone.size)
        for (i in 1..12) {
            assertEquals("val label$i = \"ଓଡ଼ିଆ${zwj}କୋଡ୍${zwnj}_v1_$i\"", diskState["app/src/File$i.kt"])
        }
        assertFalse(manager.canUndo)
        assertTrue(manager.canRedo)

        // Atomic Redo re-applies all 12 files cleanly
        val redone = manager.redo(
            writeFileAtomic = { p, c -> diskState[p] = c },
            deleteFile = { p -> diskState.remove(p) }
        )
        assertEquals(12, redone.size)
        for (i in 1..12) {
            assertEquals("val label$i = \"ଓଡ଼ିଆ${zwj}କୋଡ୍${zwnj}_v2_$i\"", diskState["app/src/File$i.kt"])
        }
    }

    @Test
    fun lruEvictionDeletesOldestDiskSnapshotsPastMaxLimit() {
        val cacheDir = tempFolder.newFolder("undo_cache_lru")
        val manager = AtomicUndoManager(maxSnapshots = 3, cacheRootDir = cacheDir)
        val diskState = mutableMapOf("Main.kt" to "v0")

        for (step in 1..5) {
            manager.applyBatch(
                label = "Step $step",
                mutations = mapOf("Main.kt" to "v$step"),
                readFileOrNull = { diskState[it] },
                writeFileAtomic = { p, c -> diskState[p] = c }
            )
        }

        assertEquals(3, manager.undoCount)
        val remainingDirs = cacheDir.listFiles()?.filter { it.isDirectory }.orEmpty()
        assertEquals("LRU eviction must keep only 3 snapshot directories on disk", 3, remainingDirs.size)

        // Undo 3 times returns v5 -> v4 -> v3 -> v2
        repeat(3) {
            manager.undo(
                writeFileAtomic = { p, c -> diskState[p] = c },
                deleteFile = { p -> diskState.remove(p) }
            )
        }
        assertEquals("v2", diskState["Main.kt"])
        assertFalse(manager.canUndo)

        // Clearing wipes remaining disk cache folders
        manager.clear()
        val afterClear = cacheDir.listFiles()?.filter { it.isDirectory }.orEmpty()
        assertEquals(0, afterClear.size)
    }

    @Test
    fun undoRestoresNewlyCreatedFileByDeletingIt() {
        val cacheDir = tempFolder.newFolder("undo_cache_newfile")
        val manager = AtomicUndoManager(maxSnapshots = 5, cacheRootDir = cacheDir)
        val files = mutableMapOf<String, String>()

        manager.applyBatch(
            label = "Create generated file",
            mutations = mapOf("app/New.kt" to "class New"),
            readFileOrNull = { files[it] },
            writeFileAtomic = { p, c -> files[p] = c }
        )
        assertEquals("class New", files["app/New.kt"])

        val deleted = mutableListOf<String>()
        manager.undo(
            writeFileAtomic = { p, c -> files[p] = c },
            deleteFile = { p ->
                deleted.add(p)
                files.remove(p)
            }
        )
        assertEquals(listOf("app/New.kt"), deleted)
        assertFalse(files.containsKey("app/New.kt"))

        manager.redo(
            writeFileAtomic = { p, c -> files[p] = c },
            deleteFile = { p -> files.remove(p) }
        )
        assertEquals("class New", files["app/New.kt"])
    }
}
