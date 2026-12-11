package com.example.patchforge.workspace

import androidx.compose.runtime.Immutable

/**
 * Immutable flattened row representation of a [FileTreeNode] for zero-jank LazyColumn rendering.
 */
@Immutable
data class FlatFileNode(
    val relativePath: String,
    val name: String,
    val isDirectory: Boolean,
    val depth: Int,
    val language: CodeLanguage,
    val isExpanded: Boolean
)

/**
 * Pure deterministic flattener transforming a nested [FileTreeNode] tree into a flat list
 * on `Dispatchers.Default`, filtering ignored directories (`.git`, `build`, `.gradle`).
 */
object FileTreeFlattener {

    fun flatten(
        roots: List<FileTreeNode>,
        expandedFolders: Set<String>
    ): List<FlatFileNode> {
        if (roots.isEmpty()) return emptyList()
        val result = ArrayList<FlatFileNode>(roots.size * 2)
        fun walk(nodes: List<FileTreeNode>) {
            for (node in nodes) {
                if (node.isDirectory && node.name in ZipWorkspaceManager.IGNORED_DIRS) {
                    continue
                }
                val expanded = node.isDirectory && node.relativePath in expandedFolders
                result.add(
                    FlatFileNode(
                        relativePath = node.relativePath,
                        name = node.name,
                        isDirectory = node.isDirectory,
                        depth = node.depth,
                        language = node.language,
                        isExpanded = expanded
                    )
                )
                if (expanded && node.children.isNotEmpty()) {
                    walk(node.children)
                }
            }
        }
        walk(roots)
        return result
    }
}
