package com.example.patchforge.workspace

import com.example.patchforge.search.CommandPaletteMatcher
import com.example.patchforge.search.IdeCommandId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class WelcomeAndRecentFilesTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun recordOpened_deduplicatesAndCapsAt15NewestFirst() {
        var list = emptyList<RecentFileEntry>()
        for (i in 1..20) {
            list = RecentFilesManager.recordOpened(
                existing = list,
                entry = RecentFileEntry(
                    projectId = "proj-1",
                    projectName = "DemoApp",
                    relativePath = "app/src/File$i.kt",
                    fileName = "File$i.kt",
                    openedAtEpochMs = i * 1000L
                )
            )
        }
        assertEquals(RecentFilesManager.MAX_RECENT_FILES, list.size)
        assertEquals("app/src/File20.kt", list.first().relativePath)
        assertEquals("app/src/File6.kt", list.last().relativePath)

        // Re-opening an older entry promotes it to index 0 without creating a duplicate
        val promoted = RecentFilesManager.recordOpened(
            existing = list,
            entry = RecentFileEntry(
                projectId = "proj-1",
                projectName = "DemoApp",
                relativePath = "app/src/File10.kt",
                fileName = "File10.kt",
                openedAtEpochMs = 99_000L
            )
        )
        assertEquals(RecentFilesManager.MAX_RECENT_FILES, promoted.size)
        assertEquals("app/src/File10.kt", promoted.first().relativePath)
        assertEquals(1, promoted.count { it.relativePath == "app/src/File10.kt" })
    }

    @Test
    fun pruneMissing_removesDeletedFilesAndBlocksTraversal() {
        val projectRoot = tempFolder.newFolder("proj-root")
        val existingFile = File(projectRoot, "app/MainActivity.kt").apply {
            parentFile?.mkdirs()
            writeText("fun main() {}")
        }
        val outsideFile = File(tempFolder.root, "secret.txt").apply {
            writeText("top-secret")
        }
        assertTrue(existingFile.exists() && outsideFile.exists())

        val entries = listOf(
            RecentFileEntry("p1", "App", "app/MainActivity.kt", "MainActivity.kt", 10L),
            RecentFileEntry("p1", "App", "app/Deleted.kt", "Deleted.kt", 20L),
            RecentFileEntry("p1", "App", "../secret.txt", "secret.txt", 30L),
            RecentFileEntry("missing-proj", "Gone", "app/MainActivity.kt", "MainActivity.kt", 40L)
        )

        val pruned = RecentFilesManager.pruneMissing(entries, mapOf("p1" to projectRoot))
        assertEquals(1, pruned.size)
        assertEquals("app/MainActivity.kt", pruned.first().relativePath)
    }

    @Test
    fun jsonRoundTrip_preservesOdiaUtf8NfcZwjAndZwnjFilenames() {
        val odiaName = "ଓଡ଼ିଆ_\u200Dପଞ୍ଚାଙ୍ଗ_\u200Cନୋଟ୍.kt"
        val entries = listOf(
            RecentFileEntry(
                projectId = "proj-odia",
                projectName = "ଓଡ଼ିଆ ଆପ୍",
                relativePath = "app/src/$odiaName",
                fileName = odiaName,
                openedAtEpochMs = 1_735_000_000_000L
            )
        )
        val json = RecentFilesManager.serializeToJson(entries)
        val restored = RecentFilesManager.parseFromJson(json)
        assertEquals(1, restored.size)
        assertEquals("proj-odia", restored[0].projectId)
        assertEquals("ଓଡ଼ିଆ ଆପ୍", restored[0].projectName)
        assertEquals("app/src/$odiaName", restored[0].relativePath)
        assertEquals(odiaName, restored[0].fileName)
        assertTrue(restored[0].fileName.contains('\u200D'))
        assertTrue(restored[0].fileName.contains('\u200C'))
        assertEquals(1_735_000_000_000L, restored[0].openedAtEpochMs)
    }

    @Test
    fun commandPalette_resolvesStage11Commands() {
        val welcomeMatches = CommandPaletteMatcher.matchCommands("> welcome")
        assertTrue(welcomeMatches.any { it.id == IdeCommandId.OPEN_WELCOME_TAB })

        val terminalMatches = CommandPaletteMatcher.matchCommands("> terminal")
        assertTrue(terminalMatches.any { it.id == IdeCommandId.OPEN_TERMINAL })
        assertTrue(terminalMatches.any { it.id == IdeCommandId.NEW_TERMINAL })

        val browserMatches = CommandPaletteMatcher.matchCommands("> breadcrumb")
        assertTrue(browserMatches.any { it.id == IdeCommandId.OPEN_BREADCRUMB_BROWSER })

        val langMatches = CommandPaletteMatcher.matchCommands("> change language mode")
        assertTrue(langMatches.any { it.id == IdeCommandId.CHANGE_LANGUAGE_MODE })
        assertFalse(langMatches.isEmpty())
    }
}
