package com.example.patchforge.github.live

import androidx.compose.runtime.Immutable

enum class GitHubAuthMethod(val id: String, val label: String) {
    NONE("none", "Not signed in"),
    DEVICE_FLOW("device_flow", "Device Flow"),
    PAT("pat", "Personal Access Token");

    companion object {
        fun fromId(id: String?): GitHubAuthMethod =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: NONE
    }
}

enum class GitHubWorkspaceTab(val label: String) {
    REPOS("Repositories"),
    GISTS("Gists"),
    ACCOUNT("Account")
}

@Immutable
data class GitHubAccountProfile(
    val username: String = "",
    val displayName: String = "",
    val avatarUrl: String = "",
    val authMethod: GitHubAuthMethod = GitHubAuthMethod.NONE,
    val hasEncryptedToken: Boolean = false,
    val grantedScopes: List<String> = emptyList(),
    val rateLimitRemaining: Int? = null,
    val rateLimitLimit: Int? = null
) {
    val isAuthenticated: Boolean
        get() = hasEncryptedToken && username.isNotBlank()

    val hasRepoScope: Boolean
        get() = grantedScopes.any { it.equals("repo", ignoreCase = true) || it.equals("public_repo", ignoreCase = true) }

    val hasWorkflowScope: Boolean
        get() = grantedScopes.any { it.equals("workflow", ignoreCase = true) }

    val hasGistScope: Boolean
        get() = grantedScopes.any { it.equals("gist", ignoreCase = true) }
}

@Immutable
data class GitHubLiveAuthPrefs(
    val oauthClientId: String = "",
    val account: GitHubAccountProfile = GitHubAccountProfile(),
    val askForCommitMessage: Boolean = true,
    val livePluginEnabled: Boolean = true
)

@Immutable
data class GitHubDeviceCodeResponse(
    val deviceCode: String,
    val userCode: String,
    val verificationUri: String,
    val expiresInSeconds: Int,
    val intervalSeconds: Int
)

sealed class GitHubDevicePollResult {
    data class Authorized(
        val accessToken: String,
        val tokenType: String,
        val scope: String
    ) : GitHubDevicePollResult()

    data class Pending(val nextIntervalSeconds: Int) : GitHubDevicePollResult()
    data class SlowDown(val nextIntervalSeconds: Int) : GitHubDevicePollResult()
    data object Expired : GitHubDevicePollResult()
    data object AccessDenied : GitHubDevicePollResult()
    data class OfflineOrNetworkError(val message: String) : GitHubDevicePollResult()
    data class Error(val message: String) : GitHubDevicePollResult()
}

@Immutable
data class GitHubDeviceFlowSession(
    val userCode: String = "",
    val verificationUri: String = "https://github.com/login/device",
    val remainingSeconds: Int = 0,
    val statusMessage: String = "",
    val isPolling: Boolean = false
)

@Immutable
data class GitHubRepoItem(
    val owner: String,
    val name: String,
    val fullName: String,
    val defaultBranch: String,
    val isPrivate: Boolean,
    val description: String = "",
    val updatedAt: String = ""
)

@Immutable
data class GitHubBranchItem(
    val name: String,
    val commitSha: String,
    val isProtected: Boolean = false
)

@Immutable
data class GitHubContentEntry(
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val sha: String,
    val sizeBytes: Long = 0L
)

@Immutable
data class GitHubRemoteFileContent(
    val owner: String,
    val repo: String,
    val branch: String,
    val path: String,
    val sha: String,
    val contentText: String,
    val sizeBytes: Long = 0L
)

sealed class GitHubCommitResult {
    data class Success(
        val newFileSha: String,
        val commitSha: String,
        val message: String
    ) : GitHubCommitResult()

    data class Conflict(val message: String) : GitHubCommitResult()
    data class Error(val statusCode: Int, val message: String) : GitHubCommitResult()
}

@Immutable
data class GitHubGistFile(
    val fileName: String,
    val content: String = "",
    val language: String = "",
    val sizeBytes: Long = 0L
)

@Immutable
data class GitHubGistItem(
    val id: String,
    val description: String,
    val isPublic: Boolean,
    val htmlUrl: String = "",
    val updatedAt: String = "",
    val files: List<GitHubGistFile> = emptyList()
)

sealed class RemoteTabOrigin {
    data class GitHubRepoFile(
        val owner: String,
        val repo: String,
        val branch: String,
        val path: String,
        val sha: String
    ) : RemoteTabOrigin() {
        val badgeLabel: String get() = "GitHub • $owner/$repo@$branch"
        val virtualTabKey: String get() = "gh://$owner/$repo@$branch/$path"
    }

    data class GitHubGistFileRef(
        val gistId: String,
        val gistDescription: String,
        val fileName: String
    ) : RemoteTabOrigin() {
        val badgeLabel: String get() = "Gist • ${gistId.take(8)}"
        val virtualTabKey: String get() = "gist://$gistId/$fileName"
    }

    fun displayBadge(): String = when (this) {
        is GitHubRepoFile -> badgeLabel
        is GitHubGistFileRef -> badgeLabel
    }
}

@Immutable
data class PendingRemoteCommitPrompt(
    val tabPath: String,
    val fileName: String,
    val suggestedMessage: String
)

@Immutable
data class PendingRemoteConflictPrompt(
    val tabPath: String,
    val fileName: String,
    val owner: String,
    val repo: String,
    val branch: String,
    val path: String,
    val message: String
)

enum class GitHubDestructiveMode {
    NONE,
    DELETE_GIST,
    DELETE_GIST_FILE
}

@Immutable
data class GitHubLiveWorkspaceState(
    val prefs: GitHubLiveAuthPrefs = GitHubLiveAuthPrefs(),
    val activeTab: GitHubWorkspaceTab = GitHubWorkspaceTab.REPOS,
    val isBusy: Boolean = false,
    val statusError: String? = null,
    val deviceFlowSession: GitHubDeviceFlowSession? = null,
    // Repositories & Remote File Browser
    val repoSearchQuery: String = "",
    val repositories: List<GitHubRepoItem> = emptyList(),
    val selectedRepo: GitHubRepoItem? = null,
    val branches: List<GitHubBranchItem> = emptyList(),
    val selectedBranch: String = "",
    val currentDirPath: String = "",
    val directoryEntries: List<GitHubContentEntry> = emptyList(),
    // Gists
    val gists: List<GitHubGistItem> = emptyList(),
    val destructivePickerMode: GitHubDestructiveMode = GitHubDestructiveMode.NONE
)
