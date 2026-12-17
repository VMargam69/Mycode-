package com.example.patchforge.session

/**
 * Serializable snapshot of a single open IDE tab for crash-safe session restoration.
 *
 * SECURITY INVARIANT:
 * Contains ONLY workspace-relative file metadata and local cursor positions.
 * Remote GitHub / SFTP tabs and credentials are never stored here.
 */
data class SessionTabSnapshot(
    val relativePath: String,
    val fileName: String,
    val cursorLine: Int = 1,
    val cursorColumn: Int = 1,
    val isDirty: Boolean = false,
    val isPinned: Boolean = false,
    val isReadOnly: Boolean = false,
    val isWelcomeTab: Boolean = false,
    val isTerminalTab: Boolean = false,
    val manualGrammarModeId: String? = null,
    val isLanguageOverridden: Boolean = false,
    val draftKey: String? = null
)

/**
 * Versioned workspace session state persisted atomically to `filesDir/session/session_v1.json`.
 */
data class WorkspaceSessionSnapshot(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val activeProjectRootPath: String,
    val activeTabPath: String? = null,
    val openTabs: List<SessionTabSnapshot> = emptyList(),
    val expandedFolderPaths: Set<String> = emptySet(),
    val savedAtMs: Long = System.currentTimeMillis()
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}
