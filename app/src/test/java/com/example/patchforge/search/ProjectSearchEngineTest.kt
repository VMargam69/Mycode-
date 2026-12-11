package com.example.patchforge.search

import com.example.patchforge.history.AtomicUndoManager
import com.example.patchforge.workspace.ZipWorkspaceManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class ProjectSearchEngineTest {

    private fun createSampleWorkspace(): File {
        val root = Files.createTempDirectory("pf_search_test").toFile()
        ZipWorkspaceManager.writeFileAtomic(
            root,
            "app/src/main/java/MainActivity.kt",
            """
            package com.demo
            // ନମସ୍କାର ଓଡ଼ିଶା — କ୍ଷ୍ମ
            class MainActivity {
                val appTheme = "Obsidian"
                val appThemeName = "ObsidianPro"
                val AppTheme = "Capital"
            }
            """.trimIndent()
        )
        ZipWorkspaceManager.writeFileAtomic(
            root,
            "app/src/main/res/layout/activity_main.xml",
            """
            <LinearLayout>
                <TextView android:text="Obsidian" />
            </LinearLayout>
            """.trimIndent()
        )
        // Must be skipped automatically
        ZipWorkspaceManager.writeFileAtomic(root, ".git/HEAD", "Obsidian ref")
        ZipWorkspaceManager.writeFileAtomic(root, "build/output.txt", "Obsidian generated")
        return root
    }

    @Test
    fun `search skips git and build dirs and respects case-sensitive and whole-word options`() {
        val root = createSampleWorkspace()
        try {
            // Case-insensitive default finds all matches in .kt and .xml, skipping .git & build
            val defaultRes = ProjectSearchEngine.searchWorkspace(root, "appTheme")
            assertEquals(1, defaultRes.groups.size)
            assertEquals("app/src/main/java/MainActivity.kt", defaultRes.groups.first().relativePath)
            assertEquals(3, defaultRes.totalMatches)

            // Case-sensitive (aA) excludes AppTheme
            val caseRes = ProjectSearchEngine.searchWorkspace(
                root,
                "appTheme",
                ProjectSearchOptions(caseSensitive = true)
            )
            assertEquals(2, caseRes.totalMatches)

            // Whole-word (a-z) + Case-sensitive matches ONLY exact `appTheme`
            val wholeWordRes = ProjectSearchEngine.searchWorkspace(
                root,
                "appTheme",
                ProjectSearchOptions(caseSensitive = true, wholeWord = true)
            )
            assertEquals(1, wholeWordRes.totalMatches)
            assertEquals(4, wholeWordRes.groups.first().matches.first().line1Based)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `search supports regex and include-exclude globs`() {
        val root = createSampleWorkspace()
        try {
            val regexRes = ProjectSearchEngine.searchWorkspace(
                root,
                """Obsidian(Pro)?""",
                ProjectSearchOptions(useRegex = true, includeGlob = "*.kt")
            )
            assertEquals(1, regexRes.groups.size)
            assertEquals(2, regexRes.totalMatches)

            val excludeXmlRes = ProjectSearchEngine.searchWorkspace(
                root,
                "Obsidian",
                ProjectSearchOptions(excludeGlob = "*.xml")
            )
            assertEquals(1, excludeXmlRes.groups.size)
            assertTrue(excludeXmlRes.groups.none { it.relativePath.endsWith(".xml") })

            val invalidRegex = ProjectSearchEngine.searchWorkspace(
                root,
                "[unclosed",
                ProjectSearchOptions(useRegex = true)
            )
            assertNotNull(invalidRegex.errorMessage)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `multi-file Replace All applies atomically and rolls back via AtomicUndoManager`() {
        val root = createSampleWorkspace()
        try {
            val undoManager = AtomicUndoManager(maxSnapshots = 10, cacheRootDir = null)
            val mutations = ProjectSearchEngine.buildReplaceAllMutations(
                workspaceRoot = root,
                query = "Obsidian",
                replacement = "IndigoDark",
                options = ProjectSearchOptions(caseSensitive = true, wholeWord = true)
            )
            assertEquals(2, mutations.size)

            undoManager.applyBatch(
                label = "Replace All Obsidian -> IndigoDark",
                mutations = mutations,
                readFileOrNull = { p -> ZipWorkspaceManager.readFileUtf8(root, p) },
                writeFileAtomic = { p, c -> ZipWorkspaceManager.writeFileAtomic(root, p, c) }
            )

            val ktAfter = ZipWorkspaceManager.readFileUtf8(root, "app/src/main/java/MainActivity.kt")
            val xmlAfter = ZipWorkspaceManager.readFileUtf8(root, "app/src/main/res/layout/activity_main.xml")
            assertTrue(ktAfter.contains("\"IndigoDark\""))
            assertTrue(ktAfter.contains("\"ObsidianPro\"")) // whole-word preserved ObsidianPro
            assertTrue(ktAfter.contains("ନମସ୍କାର ଓଡ଼ିଶା"))
            assertTrue(xmlAfter.contains("IndigoDark"))

            // Atomic Undo restores both files cleanly
            val restored = undoManager.undo(
                writeFileAtomic = { p, c -> ZipWorkspaceManager.writeFileAtomic(root, p, c) },
                deleteFile = { p -> ZipWorkspaceManager.deletePath(root, p) }
            )
            assertEquals(2, restored.size)
            assertTrue(ZipWorkspaceManager.readFileUtf8(root, "app/src/main/java/MainActivity.kt").contains("\"Obsidian\""))
            assertTrue(ZipWorkspaceManager.readFileUtf8(root, "app/src/main/res/layout/activity_main.xml").contains("\"Obsidian\""))
        } finally {
            root.deleteRecursively()
        }
    }
}
