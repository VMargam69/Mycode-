package com.example.patchforge.editor

import com.example.patchforge.workspace.CodeLanguage
import com.example.patchforge.workspace.OpenEditorTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TabManagerLogicTest {

    private fun makeTab(path: String, pinned: Boolean = false, readOnly: Boolean = false): OpenEditorTab {
        return OpenEditorTab(
            relativePath = path,
            fileName = path.substringAfterLast('/'),
            language = CodeLanguage.KOTLIN,
            content = "",
            savedContent = "",
            isPinned = pinned,
            isReadOnly = readOnly
        )
    }

    @Test
    fun `togglePin and toggleReadOnly only affect target tab`() {
        val tabs = listOf(makeTab("A.kt"), makeTab("B.kt"))
        val pinned = TabManagerLogic.togglePin(tabs, "A.kt")
        assertTrue(pinned[0].isPinned)
        assertFalse(pinned[1].isPinned)

        val readOnly = TabManagerLogic.toggleReadOnly(pinned, "B.kt")
        assertFalse(readOnly[0].isReadOnly)
        assertTrue(readOnly[1].isReadOnly)
    }

    @Test
    fun `closeOthers closeLeft and closeRight strictly preserve pinned tabs`() {
        val tabs = listOf(
            makeTab("PinnedLeft.kt", pinned = true),
            makeTab("LeftUnpinned.kt", pinned = false),
            makeTab("Active.kt", pinned = false),
            makeTab("RightUnpinned.kt", pinned = false),
            makeTab("PinnedRight.kt", pinned = true)
        )

        val afterCloseOthers = TabManagerLogic.closeOthers(tabs, "Active.kt")
        assertEquals(
            listOf("PinnedLeft.kt", "Active.kt", "PinnedRight.kt"),
            afterCloseOthers.map { it.relativePath }
        )

        val afterCloseLeft = TabManagerLogic.closeLeft(tabs, "Active.kt")
        assertEquals(
            listOf("PinnedLeft.kt", "Active.kt", "RightUnpinned.kt", "PinnedRight.kt"),
            afterCloseLeft.map { it.relativePath }
        )

        val afterCloseRight = TabManagerLogic.closeRight(tabs, "Active.kt")
        assertEquals(
            listOf("PinnedLeft.kt", "LeftUnpinned.kt", "Active.kt", "PinnedRight.kt"),
            afterCloseRight.map { it.relativePath }
        )
    }
}
