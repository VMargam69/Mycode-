package com.example.patchforge.workspace

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FileTreeFlattenerTest {

    private fun sampleTree(): List<FileTreeNode> {
        return listOf(
            FileTreeNode(
                relativePath = ".git",
                name = ".git",
                isDirectory = true,
                depth = 0,
                language = CodeLanguage.PLAIN,
                children = listOf(
                    FileTreeNode(relativePath = ".git/HEAD", name = "HEAD", isDirectory = false, depth = 1, language = CodeLanguage.PLAIN)
                )
            ),
            FileTreeNode(
                relativePath = ".gradle",
                name = ".gradle",
                isDirectory = true,
                depth = 0,
                language = CodeLanguage.PLAIN,
                children = listOf(
                    FileTreeNode(relativePath = ".gradle/cache.bin", name = "cache.bin", isDirectory = false, depth = 1, language = CodeLanguage.PLAIN)
                )
            ),
            FileTreeNode(
                relativePath = "app",
                name = "app",
                isDirectory = true,
                depth = 0,
                language = CodeLanguage.PLAIN,
                children = listOf(
                    FileTreeNode(
                        relativePath = "app/build",
                        name = "build",
                        isDirectory = true,
                        depth = 1,
                        language = CodeLanguage.PLAIN,
                        children = listOf(
                            FileTreeNode(relativePath = "app/build/out.apk", name = "out.apk", isDirectory = false, depth = 2, language = CodeLanguage.PLAIN)
                        )
                    ),
                    FileTreeNode(
                        relativePath = "app/src",
                        name = "src",
                        isDirectory = true,
                        depth = 1,
                        language = CodeLanguage.PLAIN,
                        children = listOf(
                            FileTreeNode(relativePath = "app/src/MainActivity.kt", name = "MainActivity.kt", isDirectory = false, depth = 2, language = CodeLanguage.KOTLIN)
                        )
                    ),
                    FileTreeNode(relativePath = "app/build.gradle.kts", name = "build.gradle.kts", isDirectory = false, depth = 1, language = CodeLanguage.GRADLE)
                )
            ),
            FileTreeNode(relativePath = "settings.gradle.kts", name = "settings.gradle.kts", isDirectory = false, depth = 0, language = CodeLanguage.GRADLE)
        )
    }

    @Test
    fun flattensExpandedTreeDeterministicallyAndExcludesIgnoredDirectories() {
        val tree = sampleTree()
        val expanded = setOf(".git", ".gradle", "app", "app/build", "app/src")

        val flat = FileTreeFlattener.flatten(tree, expanded)
        val paths = flat.map { it.relativePath }

        assertEquals(
            listOf(
                "app",
                "app/src",
                "app/src/MainActivity.kt",
                "app/build.gradle.kts",
                "settings.gradle.kts"
            ),
            paths
        )

        // Ignored directories must never appear (while keeping app/build.gradle.kts)
        assertFalse(
            paths.any { p ->
                p == ".git" || p.startsWith(".git/") ||
                    p == ".gradle" || p.startsWith(".gradle/") ||
                    p == "app/build" || p.startsWith("app/build/")
            }
        )

        // Verify depths and expanded flags
        assertEquals(0, flat[0].depth)
        assertTrue(flat[0].isExpanded)
        assertEquals(1, flat[1].depth)
        assertTrue(flat[1].isExpanded)
        assertEquals(2, flat[2].depth)
        assertFalse(flat[2].isDirectory)
    }

    @Test
    fun collapsedFolderHidesAllNestedDescendants() {
        val tree = sampleTree()
        val flat = FileTreeFlattener.flatten(tree, expandedFolders = emptySet())

        assertEquals(listOf("app", "settings.gradle.kts"), flat.map { it.relativePath })
        assertFalse(flat[0].isExpanded)
    }
}
