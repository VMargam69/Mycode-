package com.example.patchforge.ui.components

import androidx.compose.ui.unit.dp
import com.example.patchforge.workspace.CodeLanguage
import com.example.patchforge.workspace.FlatFileNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Stage211FileTreeHorizontalScrollTest {

    @Test
    fun emptyNodesReturnsViewportWidthWithoutOverflow() {
        val result = computeFileTreeContentWidthDp(
            nodes = emptyList(),
            viewportWidthDp = 280.dp
        )
        assertEquals(280.dp, result)
    }

    @Test
    fun shortFilenamesThatFitReturnExactViewportWidth() {
        val nodes = listOf(
            FlatFileNode(
                relativePath = "app",
                name = "app",
                isDirectory = true,
                depth = 0,
                language = CodeLanguage.PLAIN,
                isExpanded = true
            ),
            FlatFileNode(
                relativePath = "app/build.gradle.kts",
                name = "build.gradle.kts",
                isDirectory = false,
                depth = 1,
                language = CodeLanguage.GRADLE,
                isExpanded = false
            ),
            FlatFileNode(
                relativePath = "app/src/MainActivity.kt",
                name = "MainActivity.kt",
                isDirectory = false,
                depth = 2,
                language = CodeLanguage.KOTLIN,
                isExpanded = false
            )
        )

        val result = computeFileTreeContentWidthDp(
            nodes = nodes,
            viewportWidthDp = 280.dp
        )
        assertEquals(280.dp, result)
    }

    @Test
    fun deeplyNestedLongFilenameExpandsContentWidthBeyondViewport() {
        val deepLongName = "divyadrishti_location_arena.hpp"
        val nodes = listOf(
            FlatFileNode(
                relativePath = "app",
                name = "app",
                isDirectory = true,
                depth = 0,
                language = CodeLanguage.PLAIN,
                isExpanded = true
            ),
            FlatFileNode(
                relativePath = "app/src/main/cpp/core/arena/$deepLongName",
                name = deepLongName,
                isDirectory = false,
                depth = 6,
                language = CodeLanguage.PLAIN,
                isExpanded = false
            )
        )

        val result = computeFileTreeContentWidthDp(
            nodes = nodes,
            viewportWidthDp = 280.dp
        )
        // 12 + (16 * 6) + 56 + (31 * 8.5 = 263.5) + 28 = 455.5.dp
        assertTrue("Expected contentWidthDp > 280.dp, got $result", result > 280.dp)
        assertEquals(455.5f, result.value, 0.01f)
    }

    @Test
    fun extremeDepthAndHugeFilenameCapsSafelyAt1400Dp() {
        val extremeName = "a".repeat(200)
        val nodes = listOf(
            FlatFileNode(
                relativePath = "very/deep/$extremeName",
                name = extremeName,
                isDirectory = false,
                depth = 25,
                language = CodeLanguage.KOTLIN,
                isExpanded = false
            )
        )

        val result = computeFileTreeContentWidthDp(
            nodes = nodes,
            viewportWidthDp = 280.dp
        )
        assertEquals(1400.dp, result)
    }
}
