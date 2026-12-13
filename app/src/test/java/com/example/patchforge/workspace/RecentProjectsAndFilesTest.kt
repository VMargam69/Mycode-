package com.example.patchforge.workspace

import com.example.patchforge.search.CommandPaletteMatcher
import com.example.patchforge.search.IdeCommandId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecentProjectsAndFilesTest {

    @Test
    fun recentProjectsEnforcesCapOfTenAndDeduplicates() {
        var list = emptyList<RecentProjectEntry>()
        for (i in 1..14) {
            list = RecentFilesManager.recordProjectOpened(
                existing = list,
                entry = RecentProjectEntry(
                    projectId = "proj_$i",
                    projectName = "Project $i",
                    rootPath = "/tmp/proj_$i",
                    openedAtEpochMs = i.toLong() * 1000L
                )
            )
        }
        assertEquals(RecentFilesManager.MAX_RECENT_PROJECTS, list.size)
        assertEquals("proj_14", list.first().projectId)

        // Re-opening proj_6 moves it to top without increasing size
        list = RecentFilesManager.recordProjectOpened(
            existing = list,
            entry = RecentProjectEntry(
                projectId = "proj_6",
                projectName = "Project 6",
                rootPath = "/tmp/proj_6",
                openedAtEpochMs = 99_000L
            )
        )
        assertEquals(10, list.size)
        assertEquals("proj_6", list.first().projectId)

        // JSON serialization round-trip
        val json = RecentFilesManager.serializeProjectsToJson(list)
        val restored = RecentFilesManager.parseProjectsFromJson(json)
        assertEquals(list, restored)

        // Individual remove & clear all
        val afterRemove = RecentFilesManager.removeRecentProject(restored, "proj_6")
        assertEquals(9, afterRemove.size)
        assertTrue(afterRemove.none { it.projectId == "proj_6" })
        assertTrue(RecentFilesManager.clearRecentProjects().isEmpty())
    }

    @Test
    fun recentFilesSupportsIndividualRemoveAndClearAll() {
        var list = emptyList<RecentFileEntry>()
        for (i in 1..18) {
            list = RecentFilesManager.recordOpened(
                existing = list,
                entry = RecentFileEntry(
                    projectId = "demo",
                    projectName = "Demo",
                    relativePath = "src/File$i.kt",
                    fileName = "File$i.kt",
                    openedAtEpochMs = i.toLong()
                )
            )
        }
        assertEquals(RecentFilesManager.MAX_RECENT_FILES, list.size)
        val first = list.first()
        val afterRemove = RecentFilesManager.removeRecentFile(list, first.projectId, first.relativePath)
        assertEquals(RecentFilesManager.MAX_RECENT_FILES - 1, afterRemove.size)
        assertTrue(afterRemove.none { it.relativePath == first.relativePath })
        assertTrue(RecentFilesManager.clearRecentFiles().isEmpty())
    }

    @Test
    fun pruneMissingProjectsRemovesDeletedDirectories() {
        val entries = listOf(
            RecentProjectEntry("alive_app", "Alive App", "/tmp/alive_app", 100L),
            RecentProjectEntry("deleted_app", "Deleted App", "/tmp/deleted_app", 90L)
        )
        val pruned = RecentFilesManager.pruneMissingProjects(entries, setOf("alive_app"))
        assertEquals(1, pruned.size)
        assertEquals("alive_app", pruned.first().projectId)
    }

    @Test
    fun stage16CommandPaletteActionsAreDiscoverable() {
        assertTrue(CommandPaletteMatcher.matchCommands("> Tools Hub").any { it.id == IdeCommandId.OPEN_TOOLS_HUB })
        assertTrue(CommandPaletteMatcher.matchCommands("> Theme Studio").any { it.id == IdeCommandId.OPEN_THEME_STUDIO })
        assertTrue(CommandPaletteMatcher.matchCommands("> Settings").any { it.id == IdeCommandId.OPEN_SETTINGS_HUB })
        assertTrue(CommandPaletteMatcher.matchCommands("> Backup Settings").any { it.id == IdeCommandId.BACKUP_SETTINGS_JSON })
        assertTrue(CommandPaletteMatcher.matchCommands("> Restore Settings").any { it.id == IdeCommandId.RESTORE_SETTINGS_JSON })
    }
}
