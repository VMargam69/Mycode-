package com.example.patchforge.github.sync

import androidx.compose.runtime.Immutable
import com.example.patchforge.github.ci.CiWorkflowPreset
import com.example.patchforge.github.ci.SecretUploadItemResult
import com.example.patchforge.github.live.GitHubLiveJson
import com.example.patchforge.github.live.GitHubLiveJson.escape
import com.example.patchforge.github.live.GitHubLiveJson.long
import com.example.patchforge.github.live.GitHubLiveJson.obj
import com.example.patchforge.github.live.GitHubLiveJson.str
import java.io.File
import java.nio.charset.StandardCharsets

/**
 * Per-workspace GitHub Sync binding persisted under `filesDir/sync_bindings/`.
 * Strictly stores non-secret sync metadata only — NEVER stores GitHub tokens or passwords.
 */
@Immutable
data class GitHubSyncBinding(
    val workspaceId: String,
    val owner: String,
    val repo: String,
    val branch: String = "main",
    val lastSyncedCommitSha: String = "",
    val lastSyncedTreeSha: String = "",
    val lastSyncedTimestampMs: Long = 0L,
    val lastSyncedFileShas: Map<String, String> = emptyMap()
) {
    val fullName: String
        get() = if (owner.isNotBlank() && repo.isNotBlank()) "$owner/$repo" else ""

    val htmlUrl: String
        get() = if (owner.isNotBlank() && repo.isNotBlank()) "https://github.com/$owner/$repo" else ""

    val branchHtmlUrl: String
        get() = if (owner.isNotBlank() && repo.isNotBlank()) {
            "https://github.com/$owner/$repo/tree/${branch.ifBlank { "main" }}"
        } else ""

    val isConnected: Boolean
        get() = owner.isNotBlank() && repo.isNotBlank() && branch.isNotBlank()
}

enum class GitHubSyncChangeType {
    ADDED,
    MODIFIED,
    DELETED
}

enum class GitHubConflictResolution {
    KEEP_LOCAL,
    USE_REMOTE
}

@Immutable
data class GitHubSyncFileChange(
    val relativePath: String,
    val changeType: GitHubSyncChangeType,
    val localSha: String? = null,
    val remoteSha: String? = null,
    val localSizeBytes: Long = 0L,
    val isBinary: Boolean = false,
    val selected: Boolean = true,
    val conflictResolution: GitHubConflictResolution = GitHubConflictResolution.KEEP_LOCAL
)

enum class GitHubSyncStatus {
    DISCONNECTED,
    CHECKING,
    IN_SYNC,
    AHEAD_READY_TO_PUSH,
    BEHIND_REMOTE_NEWER,
    DIVERGED_CONFLICT,
    PUSHING,
    PULLING,
    ERROR
}

enum class GitHubPushPhase {
    IDLE,
    FETCHING_REMOTE_FILES,
    PREPARING_FILES_FOR_COMMIT,
    UPLOADING_CHANGES,
    SUCCESSFULLY_PUSHED
}

@Immutable
data class GitHubSyncDiffPreviewState(
    val fileChange: GitHubSyncFileChange,
    val isLoading: Boolean = true,
    val diffResult: GitHubDiffResult? = null,
    val errorMessage: String? = null,
    val lastSyncedTimestampMs: Long = 0L
)

@Immutable
data class GitHubSyncUiState(
    val binding: GitHubSyncBinding? = null,
    val status: GitHubSyncStatus = GitHubSyncStatus.DISCONNECTED,
    val changes: List<GitHubSyncFileChange> = emptyList(),
    val skippedOversizedFiles: List<String> = emptyList(),
    val remoteHeadCommitSha: String = "",
    val remoteBaseTreeSha: String = "",
    val commitMessage: String = "",
    val progressLabel: String = "",
    val progressFraction: Float = 0f,
    val pushPhase: GitHubPushPhase = GitHubPushPhase.IDLE,
    val pushStepDetail: String = "",
    val errorMessage: String? = null,
    val lastPushCommitSha: String = "",
    val lastPushCommitUrl: String = "",
    val activeDiffPreview: GitHubSyncDiffPreviewState? = null,
    val installedCiPresets: Set<CiWorkflowPreset> = emptySet(),
    val autoSignState: PlayStoreAutoSignUiState = PlayStoreAutoSignUiState(),
    val conflictResolutions: Map<String, GitHubConflictResolution> = emptyMap()
) {
    val selectedChangeCount: Int
        get() = changes.count { it.selected }

    val hasLocalChanges: Boolean
        get() = changes.isNotEmpty()

    fun resolutionFor(relativePath: String): GitHubConflictResolution =
        conflictResolutions[relativePath] ?: GitHubConflictResolution.KEEP_LOCAL
}

@Immutable
data class PlayStoreAutoSignUiState(
    val hasKeystoreReady: Boolean = false,
    val keystoreDisplayLabel: String = "",
    val isGeneratingKeystore: Boolean = false,
    val isUploadingSecrets: Boolean = false,
    val uploadResults: List<SecretUploadItemResult> = emptyList(),
    val permissionDenied: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

/**
 * Pure-Kotlin private JSON persistence for per-workspace [GitHubSyncBinding] records.
 * Stored inside `filesDir/sync_bindings/<sanitizedWorkspaceId>.json` (zero secrets).
 */
class GitHubSyncBindingStore(
    private val bindingsDir: File
) {
    init {
        bindingsDir.mkdirs()
    }

    private fun bindingFile(workspaceId: String): File {
        val safeId = workspaceId.replace(Regex("[^A-Za-z0-9_.-]"), "_").ifBlank { "default" }
        return File(bindingsDir, "$safeId.json")
    }

    fun load(workspaceId: String): GitHubSyncBinding? {
        val file = bindingFile(workspaceId)
        if (!file.exists() || !file.isFile) return null
        val text = runCatching { file.readText(StandardCharsets.UTF_8) }.getOrNull() ?: return null
        return parseJson(text)
    }

    fun save(binding: GitHubSyncBinding) {
        bindingsDir.mkdirs()
        val file = bindingFile(binding.workspaceId)
        val tmp = File(bindingsDir, "${file.name}.tmp")
        tmp.writeText(toJson(binding), StandardCharsets.UTF_8)
        if (!tmp.renameTo(file)) {
            file.writeText(toJson(binding), StandardCharsets.UTF_8)
            tmp.delete()
        }
    }

    fun delete(workspaceId: String): Boolean {
        val file = bindingFile(workspaceId)
        return !file.exists() || file.delete()
    }

    companion object {
        fun toJson(binding: GitHubSyncBinding): String = buildString {
            append('{')
            append("\"workspaceId\":\"").append(escape(binding.workspaceId)).append("\",")
            append("\"owner\":\"").append(escape(binding.owner)).append("\",")
            append("\"repo\":\"").append(escape(binding.repo)).append("\",")
            append("\"branch\":\"").append(escape(binding.branch)).append("\",")
            append("\"lastSyncedCommitSha\":\"").append(escape(binding.lastSyncedCommitSha)).append("\",")
            append("\"lastSyncedTreeSha\":\"").append(escape(binding.lastSyncedTreeSha)).append("\",")
            append("\"lastSyncedTimestampMs\":").append(binding.lastSyncedTimestampMs).append(',')
            append("\"lastSyncedFileShas\":{")
            val entries = binding.lastSyncedFileShas.entries.sortedBy { it.key }
            entries.forEachIndexed { idx, (path, sha) ->
                if (idx > 0) append(',')
                append('"').append(escape(path)).append("\":\"").append(escape(sha)).append('"')
            }
            append("}}")
        }

        fun parseJson(json: String): GitHubSyncBinding? {
            val root = GitHubLiveJson.parseObject(json) ?: return null
            val workspaceId = root.str("workspaceId")
            val owner = root.str("owner")
            val repo = root.str("repo")
            if (workspaceId.isBlank() || owner.isBlank() || repo.isBlank()) return null
            val shaObj = root.obj("lastSyncedFileShas")
            val fileShas = LinkedHashMap<String, String>()
            shaObj?.forEach { (k, v) ->
                val s = v as? String
                if (k.isNotBlank() && !s.isNullOrBlank()) {
                    fileShas[k] = s
                }
            }
            return GitHubSyncBinding(
                workspaceId = workspaceId,
                owner = owner,
                repo = repo,
                branch = root.str("branch", "main").ifBlank { "main" },
                lastSyncedCommitSha = root.str("lastSyncedCommitSha"),
                lastSyncedTreeSha = root.str("lastSyncedTreeSha"),
                lastSyncedTimestampMs = root.long("lastSyncedTimestampMs", 0L),
                lastSyncedFileShas = fileShas
            )
        }
    }
}
