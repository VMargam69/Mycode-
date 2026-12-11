package com.example.patchforge.ui.state

import com.example.patchforge.parser.ChunkEvaluation
import com.example.patchforge.parser.OverlapWarning
import com.example.patchforge.parser.PatchChunk
import com.example.patchforge.plugin.BuildPlugin
import com.example.patchforge.plugin.BuildPluginRegistry
import com.example.patchforge.release.GradleReleaseInfo
import com.example.patchforge.release.KeystoreMetadata
import com.example.patchforge.release.ReleaseGuardrailCheck
import com.example.patchforge.release.VersionBumpPreview
import com.example.patchforge.workspace.FileTreeNode
import com.example.patchforge.workspace.OpenEditorTab
import com.example.patchforge.workspace.WorkspaceProject

enum class ActiveModalSheet {
    NONE,
    AI_PATCHER,
    SELECTION_TOOLS,
    RELEASE_HELPER,
    PLUGIN_MANAGER
}

data class PatchForgeUiState(
    val isLoading: Boolean = true,
    val activeProject: WorkspaceProject? = null,
    val projects: List<WorkspaceProject> = emptyList(),
    val fileTree: List<FileTreeNode> = emptyList(),
    val allRelativeFilePaths: List<String> = emptyList(),
    val expandedFolders: Set<String> = emptySet(),
    val openTabs: List<OpenEditorTab> = emptyList(),
    val activeTabPath: String? = null,
    val cursorLine: Int = 1,
    val cursorColumn: Int = 1,
    val totalLines: Int = 1,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val undoCount: Int = 0,
    val redoCount: Int = 0,
    val activeSheet: ActiveModalSheet = ActiveModalSheet.NONE,
    val statusBannerMessage: String? = null,
    val isUsingNativeEngine: Boolean = false,

    // Stage 2: AI Patcher State
    val rawAiInput: String = "",
    val chunks: List<PatchChunk> = emptyList(),
    val selectedChunkId: String? = null,
    val evaluations: Map<String, ChunkEvaluation> = emptyMap(),
    val overlapWarnings: List<OverlapWarning> = emptyList(),
    val flexibleIndentEnabled: Boolean = true,
    val bilingualOdiaEnabled: Boolean = true,
    val selectedCandidateIndexByChunk: Map<String, Int> = emptyMap(),

    // Stage 3: Release Helper & Plugins
    val releaseInfo: GradleReleaseInfo? = null,
    val releaseGuardrails: List<ReleaseGuardrailCheck> = emptyList(),
    val versionBumpPreview: VersionBumpPreview? = null,
    val keystoreMetadata: KeystoreMetadata? = null,
    val plugins: List<BuildPlugin> = BuildPluginRegistry.registeredPlugins
) {
    val activeTab: OpenEditorTab?
        get() = openTabs.firstOrNull { it.relativePath == activeTabPath }

    val selectedChunk: PatchChunk?
        get() = chunks.firstOrNull { it.id == selectedChunkId } ?: chunks.firstOrNull()
}
