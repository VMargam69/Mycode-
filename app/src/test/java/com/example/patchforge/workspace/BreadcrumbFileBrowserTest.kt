package com.example.patchforge.workspace

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class BreadcrumbFileBrowserTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun buildSegmentsAndParentDir_constructsAccurateBreadcrumbChain() {
        val segments = BreadcrumbFileBrowserLogic.buildSegments("MyApp", "app/src/main/java")
        assertEquals(
            listOf(
                BreadcrumbSegment("MyApp", ""),
                BreadcrumbSegment("app", "app"),
                BreadcrumbSegment("src", "app/src"),
                BreadcrumbSegment("main", "app/src/main"),
                BreadcrumbSegment("java", "app/src/main/java")
            ),
            segments
        )
        assertEquals("app/src/main", BreadcrumbFileBrowserLogic.parentRelativeDir("app/src/main/java"))
        assertEquals("", BreadcrumbFileBrowserLogic.parentRelativeDir("app"))
        assertEquals("", BreadcrumbFileBrowserLogic.parentRelativeDir(""))
    }

    @Test
    fun resolveConfinedDir_blocksTraversalAndNulEscapes() {
        val workspace = tempFolder.newFolder("workspace")
        File(workspace, "app/src").mkdirs()
        tempFolder.newFolder("outside")

        assertNull(BreadcrumbFileBrowserLogic.resolveConfinedDir(workspace, ".."))
        assertNull(BreadcrumbFileBrowserLogic.resolveConfinedDir(workspace, "../outside"))
        assertNull(BreadcrumbFileBrowserLogic.resolveConfinedDir(workspace, "app/../../outside"))
        assertNull(BreadcrumbFileBrowserLogic.resolveConfinedDir(workspace, "app\u0000/src"))

        val listedEscape = BreadcrumbFileBrowserLogic.listEntries(
            workspaceRoot = workspace,
            relativeDir = "../outside",
            showHidden = true
        )
        assertTrue(listedEscape.isFailure)
    }

    @Test
    fun listEntries_sortsDirectoriesFirst_togglesHidden_andFiltersLiveQuery() {
        val workspace = tempFolder.newFolder("workspace_list")
        File(workspace, "zebra_dir").mkdirs()
        File(workspace, "alpha_dir").mkdirs()
        File(workspace, ".github").mkdirs()
        File(workspace, ".gitignore").writeText("*.iml\n")
        File(workspace, "build.gradle.kts").writeText("plugins {}\n")
        File(workspace, "README.md").writeText("# Docs\n")

        val hiddenOff = BreadcrumbFileBrowserLogic.listEntries(
            workspaceRoot = workspace,
            relativeDir = "",
            showHidden = false
        ).getOrThrow()
        assertEquals(listOf("alpha_dir", "zebra_dir", "build.gradle.kts", "README.md"), hiddenOff.map { it.name })
        assertTrue(hiddenOff[0].isDirectory)
        assertTrue(hiddenOff[1].isDirectory)
        assertFalse(hiddenOff[2].isDirectory)

        val hiddenOn = BreadcrumbFileBrowserLogic.listEntries(
            workspaceRoot = workspace,
            relativeDir = "",
            showHidden = true
        ).getOrThrow()
        assertTrue(hiddenOn.any { it.name == ".github" && it.isHidden && it.isDirectory })
        assertTrue(hiddenOn.any { it.name == ".gitignore" && it.isHidden && !it.isDirectory })

        val filtered = BreadcrumbFileBrowserLogic.listEntries(
            workspaceRoot = workspace,
            relativeDir = "",
            showHidden = true,
            query = "git"
        ).getOrThrow()
        assertEquals(listOf(".github", ".gitignore"), filtered.map { it.name })
    }
}
