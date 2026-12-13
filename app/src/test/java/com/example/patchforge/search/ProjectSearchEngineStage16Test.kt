package com.example.patchforge.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class ProjectSearchEngineStage16Test {

    private fun createTempWorkspace(): File {
        val root = Files.createTempDirectory("codeforge_search_s16_").toFile()
        File(root, "app/src/main/MainActivity.kt").apply {
            parentFile?.mkdirs()
            writeText(
                """
                package com.demo
                fun greetUser() {
                    val user = "CodeForge"
                    val userName = "CodeForgeIDE"
                    println(user + userName)
                }
                """.trimIndent()
            )
        }
        File(root, "app/src/main/Helper.java").apply {
            parentFile?.mkdirs()
            writeText(
                """
                class Helper {
                    String user = "Alpha";
                }
                """.trimIndent()
            )
        }
        File(root, "build/generated/Temp.kt").apply {
            parentFile?.mkdirs()
            writeText("val user = \"ignored_build\"")
        }
        return root
    }

    @Test
    fun indexedFastSearchAndFullScanReturnIdenticalMatches() {
        val root = createTempWorkspace()
        try {
            val fast = ProjectSearchEngine.searchWorkspace(
                workspaceRoot = root,
                query = "user",
                options = ProjectSearchOptions(
                    wholeWord = true,
                    excludeGlob = "build/**",
                    indexedFastSearch = true
                )
            )
            val full = ProjectSearchEngine.searchWorkspace(
                workspaceRoot = root,
                query = "user",
                options = ProjectSearchOptions(
                    wholeWord = true,
                    excludeGlob = "build/**",
                    indexedFastSearch = false
                )
            )
            assertNull(fast.errorMessage)
            assertTrue(fast.indexedModeUsed)
            assertFalse(full.indexedModeUsed)
            assertEquals(full.totalMatches, fast.totalMatches)
            assertEquals(full.groups.map { it.relativePath }, fast.groups.map { it.relativePath })
            // Should match exact `user` (2 in MainActivity.kt + 1 in Helper.java) but NOT `userName`, and skip `build/**`
            assertEquals(3, fast.totalMatches)
            assertTrue(fast.groups.none { it.relativePath.startsWith("build/") })
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun commaSeparatedIncludeAndExcludeGlobsFilterCleanly() {
        val root = createTempWorkspace()
        try {
            val ktOnly = ProjectSearchEngine.searchWorkspace(
                workspaceRoot = root,
                query = "user",
                options = ProjectSearchOptions(
                    includeGlob = "*.kt",
                    excludeGlob = "build/**, *.java"
                )
            )
            assertNull(ktOnly.errorMessage)
            assertEquals(1, ktOnly.groups.size)
            assertEquals("app/src/main/MainActivity.kt", ktOnly.groups.first().relativePath)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun invalidRegexReturnsCalmErrorMessageWithoutThrowing() {
        val root = createTempWorkspace()
        try {
            val result = ProjectSearchEngine.searchWorkspace(
                workspaceRoot = root,
                query = "[unclosed(",
                options = ProjectSearchOptions(useRegex = true)
            )
            assertNotNull(result.errorMessage)
            assertTrue(result.errorMessage!!.contains("Invalid regex"))
            assertTrue(result.groups.isEmpty())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun replaceAllRespectsWholeWordAndExcludeGlob() {
        val root = createTempWorkspace()
        try {
            val mutations = ProjectSearchEngine.buildReplaceAllMutations(
                workspaceRoot = root,
                query = "user",
                replacement = "member",
                options = ProjectSearchOptions(
                    wholeWord = true,
                    excludeGlob = "build/**"
                )
            )
            assertEquals(2, mutations.size)
            val updatedKt = mutations["app/src/main/MainActivity.kt"]!!
            assertTrue(updatedKt.contains("val member = \"CodeForge\""))
            assertTrue(updatedKt.contains("val userName = \"CodeForgeIDE\""))
        } finally {
            root.deleteRecursively()
        }
    }
}
