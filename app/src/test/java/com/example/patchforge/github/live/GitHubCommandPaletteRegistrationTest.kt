package com.example.patchforge.github.live

import com.example.patchforge.plugin.BuildPluginRegistry
import com.example.patchforge.search.CommandPaletteMatcher
import com.example.patchforge.search.IdeCommandId
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubCommandPaletteRegistrationTest {

    @Test
    fun `all 7 Stage 9 GitHub Live Workspace commands are registered with exact titles and matchable`() {
        val expected = listOf(
            IdeCommandId.GITHUB_OPEN_WORKSPACE to "GitHub",
            IdeCommandId.GITHUB_OPEN_REPOSITORY to "Open repository",
            IdeCommandId.GITHUB_OPEN_GIST to "Open gist",
            IdeCommandId.GITHUB_DELETE_GIST to "Delete gist",
            IdeCommandId.GITHUB_DELETE_GIST_FILE to "Delete gist file",
            IdeCommandId.GITHUB_ACCOUNT to "GitHub account",
            IdeCommandId.GITHUB_CLEAR_CACHE to "Clear GitHub cache"
        )

        val byId = CommandPaletteMatcher.allCommands.associateBy { it.id }
        for ((id, title) in expected) {
            val cmd = byId[id]
            assertTrue("Missing command $id", cmd != null)
            assertTrue("Expected exact title '$title', got '${cmd?.title}'", cmd?.title == title)

            val matched = CommandPaletteMatcher.matchCommands(">$title")
            assertTrue("Query '>$title' did not return command $id", matched.any { it.id == id })
        }

        // Verify GitHub Live Workspace built-in plugin descriptor is registered
        assertTrue(
            BuildPluginRegistry.registeredPlugins.any { it.id == BuildPluginRegistry.GITHUB_LIVE_WORKSPACE_ID }
        )
    }
}
