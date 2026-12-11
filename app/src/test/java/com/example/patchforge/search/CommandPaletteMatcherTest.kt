package com.example.patchforge.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CommandPaletteMatcherTest {

    private val workspaceFiles = listOf(
        "app/build.gradle.kts",
        "app/src/main/AndroidManifest.xml",
        "app/src/main/java/com/example/MainActivity.kt",
        "app/src/main/java/com/example/patchforge/editor/SoraEditorHost.kt",
        "app/src/main/cpp/patchforge_engine.cpp"
    )

    @Test
    fun `empty query pins Recently used files first`() {
        val recents = listOf(
            "app/src/main/cpp/patchforge_engine.cpp",
            "app/build.gradle.kts"
        )
        val results = CommandPaletteMatcher.matchFiles(
            rawQuery = "",
            allRelativePaths = workspaceFiles,
            recentPaths = recents
        )
        assertEquals(workspaceFiles.size, results.size)
        assertEquals("app/src/main/cpp/patchforge_engine.cpp", results[0].relativePath)
        assertTrue(results[0].isRecent)
        assertEquals("app/build.gradle.kts", results[1].relativePath)
        assertTrue(results[1].isRecent)
        assertFalse(results[2].isRecent)
    }

    @Test
    fun `fuzzy filename matching ranks exact and subsequence hits accurately`() {
        val results = CommandPaletteMatcher.matchFiles(
            rawQuery = "MainAct",
            allRelativePaths = workspaceFiles,
            recentPaths = emptyList()
        )
        assertTrue(results.isNotEmpty())
        assertEquals("MainActivity.kt", results.first().fileName)

        // Subsequence match: "seh" -> SoraEditorHost.kt
        val subseq = CommandPaletteMatcher.matchFiles(
            rawQuery = "seh",
            allRelativePaths = workspaceFiles,
            recentPaths = emptyList()
        )
        assertTrue(subseq.any { it.fileName == "SoraEditorHost.kt" })
    }

    @Test
    fun `command mode triggers on greater-than prefix and filters IDE actions`() {
        assertTrue(CommandPaletteMatcher.isCommandMode(">build"))
        assertTrue(CommandPaletteMatcher.isCommandMode("  > logcat"))
        assertFalse(CommandPaletteMatcher.isCommandMode("MainActivity.kt"))

        val aabCommands = CommandPaletteMatcher.matchCommands(">aab")
        assertTrue(aabCommands.any { it.id == IdeCommandId.BUILD_RELEASE_AAB })

        val logcatCommands = CommandPaletteMatcher.matchCommands(">logcat")
        assertEquals(IdeCommandId.OPEN_LOGCAT, logcatCommands.first().id)

        val allCommands = CommandPaletteMatcher.matchCommands(">")
        assertEquals(CommandPaletteMatcher.allCommands.size, allCommands.size)
    }
}
