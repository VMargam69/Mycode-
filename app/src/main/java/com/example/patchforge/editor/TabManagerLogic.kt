package com.example.patchforge.editor

import com.example.patchforge.workspace.OpenEditorTab

/**
 * Pure tab management operations that strictly protect Pinned Tabs during bulk-close actions.
 */
object TabManagerLogic {

    fun togglePin(tabs: List<OpenEditorTab>, targetPath: String): List<OpenEditorTab> {
        return tabs.map { tab ->
            if (tab.relativePath == targetPath) tab.copy(isPinned = !tab.isPinned) else tab
        }
    }

    fun toggleReadOnly(tabs: List<OpenEditorTab>, targetPath: String): List<OpenEditorTab> {
        return tabs.map { tab ->
            if (tab.relativePath == targetPath) tab.copy(isReadOnly = !tab.isReadOnly) else tab
        }
    }

    /**
     * Closes all unpinned tabs except [activePath]. Pinned tabs always remain open.
     */
    fun closeOthers(tabs: List<OpenEditorTab>, activePath: String): List<OpenEditorTab> {
        return tabs.filter { it.relativePath == activePath || it.isPinned }
    }

    /**
     * Closes all unpinned tabs to the left of [activePath]. Pinned tabs always remain open.
     */
    fun closeLeft(tabs: List<OpenEditorTab>, activePath: String): List<OpenEditorTab> {
        val anchorIdx = tabs.indexOfFirst { it.relativePath == activePath }
        if (anchorIdx <= 0) return tabs
        return tabs.filterIndexed { index, tab ->
            index >= anchorIdx || tab.isPinned
        }
    }

    /**
     * Closes all unpinned tabs to the right of [activePath]. Pinned tabs always remain open.
     */
    fun closeRight(tabs: List<OpenEditorTab>, activePath: String): List<OpenEditorTab> {
        val anchorIdx = tabs.indexOfFirst { it.relativePath == activePath }
        if (anchorIdx < 0 || anchorIdx >= tabs.lastIndex) return tabs
        return tabs.filterIndexed { index, tab ->
            index <= anchorIdx || tab.isPinned
        }
    }
}
