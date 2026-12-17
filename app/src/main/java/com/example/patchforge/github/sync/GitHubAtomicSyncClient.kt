package com.example.patchforge.github.sync

import com.example.patchforge.github.live.GitHubLiveJson
import com.example.patchforge.github.live.GitHubLiveJson.encodeRepoPathSegments
import com.example.patchforge.github.live.GitHubLiveJson.escape
import com.example.patchforge.github.live.GitHubLiveJson.obj
import com.example.patchforge.github.live.GitHubLiveJson.str
import com.example.patchforge.github.live.GitHubRepoItem
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.Base64

data class GitHubSyncCheckResult(
    val status: GitHubSyncStatus,
    val remoteHeadCommitSha: String,
    val remoteBaseTreeSha: String,
    val remoteFileShas: Map<String, String>,
    val changes: List<GitHubSyncFileChange>,
    val skippedOversizedFiles: List<String>,
    val errorMessage: String? = null
)

sealed class GitHubAtomicPushResult {
    data class Success(
        val updatedBinding: GitHubSyncBinding,
        val newCommitSha: String,
        val commitUrl: String,
        val pushedCount: Int
    ) : GitHubAtomicPushResult()

    data class Conflict(val message: String) : GitHubAtomicPushResult()
    data class Error(val statusCode: Int, val message: String) : GitHubAtomicPushResult()
}

sealed class GitHubPullResult {
    data class Success(
        val updatedBinding: GitHubSyncBinding,
        val updatedPaths: List<String>,
        val deletedPaths: List<String>,
        val newHeadCommitSha: String
    ) : GitHubPullResult()

    data class SecurityRejected(val rejectedPath: String, val message: String) : GitHubPullResult()
    data class Error(val statusCode: Int, val message: String) : GitHubPullResult()
}

/**
 * Pure-Kotlin GitHub REST Git Data API client powering Stage 18:
 * - Single-call recursive tree sync status check with exact Git Blob SHA-1 matching
 * - True ONE-commit atomic multi-file push (`blobs` -> `trees` -> `commits` -> `PATCH refs`, `force = false`)
 * - Path-traversal-safe remote pull & blob text fetch for Visual Red/Green Diff
 * - Zero `jgit` / zero native `git` binary bloat; zero secret logging
 */
object GitHubAtomicSyncClient {

    typealias ApiExecutor = (
        method: String,
        url: String,
        token: String,
        body: String?
    ) -> Pair<Int, String>

    private val SAFE_REPO_SEGMENT_REGEX = Regex("^[A-Za-z0-9._-]{1,100}$")

    private fun defaultApiExecutor(
        method: String,
        url: String,
        token: String,
        body: String?
    ): Pair<Int, String> = GitHubLiveJson.executeHttp(
        method = method,
        urlStr = url,
        headers = mapOf(
            "Accept" to "application/vnd.github+json",
            "Authorization" to "Bearer ${token.trim()}",
            "X-GitHub-Api-Version" to "2022-11-28"
        ),
        body = body
    )

    fun validateRepoIdentifiers(owner: String, repo: String, branch: String): String? {
        if (!SAFE_REPO_SEGMENT_REGEX.matches(owner.trim())) return "Invalid GitHub owner '$owner'."
        if (!SAFE_REPO_SEGMENT_REGEX.matches(repo.trim())) return "Invalid GitHub repository '$repo'."
        val cleanBranch = branch.trim()
        if (cleanBranch.isEmpty() || cleanBranch.contains("..") || cleanBranch.contains(" ") || cleanBranch.startsWith("/")) {
            return "Invalid branch name '$branch'."
        }
        return null
    }

    /**
     * Validates that a remote relative path cannot escape [workspaceDir] via `..`, absolute paths,
     * backslashes, or null bytes.
     */
    fun validateConfinedRelativePath(workspaceDir: File, relativePath: String): File? {
        if (relativePath.isBlank()) return null
        if (relativePath.contains('\u0000') || relativePath.contains('\\')) return null
        if (relativePath.startsWith("/") || relativePath.startsWith("~")) return null
        val segments = relativePath.split('/')
        if (segments.any { it.isEmpty() || it == "." || it == ".." }) return null

        val canonicalBase = workspaceDir.canonicalFile
        val target = File(canonicalBase, relativePath).canonicalFile
        val basePathWithSep = canonicalBase.path.trimEnd(File.separatorChar) + File.separatorChar
        if (!target.path.startsWith(basePathWithSep)) return null
        return target
    }

    /**
     * Builds the exact JSON payload for `POST /repos/{owner}/{repo}/git/trees`.
     * - For ADDED / MODIFIED files: includes `path`, `mode: "100644"`, `type: "blob"`, `sha`.
     * - For DELETED files: includes `path`, `mode: "100644"`, `type: "blob"`, `sha: null`
     *   and STRICTLY OMITS `content` (required by GitHub Git Trees API).
     */
    fun buildAtomicTreePayload(
        baseTreeSha: String,
        uploadedBlobsByPath: Map<String, String>,
        deletedPaths: List<String>
    ): String {
        return buildString {
            append("{\"base_tree\":\"").append(escape(baseTreeSha)).append("\",\"tree\":[")
            var first = true
            for ((path, blobSha) in uploadedBlobsByPath.entries.sortedBy { it.key }) {
                if (!first) append(',')
                first = false
                append("{\"path\":\"").append(escape(path))
                append("\",\"mode\":\"100644\",\"type\":\"blob\",\"sha\":\"")
                append(escape(blobSha)).append("\"}")
            }
            for (delPath in deletedPaths.sorted()) {
                if (!first) append(',')
                first = false
                append("{\"path\":\"").append(escape(delPath))
                append("\",\"mode\":\"100644\",\"type\":\"blob\",\"sha\":null}")
            }
            append("]}")
        }
    }

    fun buildUpdateRefPayload(newCommitSha: String): String =
        "{\"sha\":\"${escape(newCommitSha)}\",\"force\":false}"

    /**
     * Checks remote HEAD + recursive tree against the local workspace using exact Git Blob SHA-1.
     */
    fun checkSyncStatus(
        token: String,
        binding: GitHubSyncBinding,
        workspaceDir: File,
        apiExecutor: ApiExecutor = ::defaultApiExecutor,
        onProgress: (label: String, fraction: Float) -> Unit = { _, _ -> }
    ): GitHubSyncCheckResult {
        val validationErr = validateRepoIdentifiers(binding.owner, binding.repo, binding.branch)
        if (validationErr != null) {
            return GitHubSyncCheckResult(
                status = GitHubSyncStatus.ERROR,
                remoteHeadCommitSha = "",
                remoteBaseTreeSha = "",
                remoteFileShas = emptyMap(),
                changes = emptyList(),
                skippedOversizedFiles = emptyList(),
                errorMessage = validationErr
            )
        }

        onProgress("Fetching remote branch state (${binding.branch})...", 0.15f)
        val headRes = fetchBranchHeadAndTree(binding.owner, binding.repo, binding.branch, token, apiExecutor)
        if (headRes.isFailure) {
            return GitHubSyncCheckResult(
                status = GitHubSyncStatus.ERROR,
                remoteHeadCommitSha = "",
                remoteBaseTreeSha = "",
                remoteFileShas = emptyMap(),
                changes = emptyList(),
                skippedOversizedFiles = emptyList(),
                errorMessage = headRes.exceptionOrNull()?.message ?: "Unable to check GitHub sync status."
            )
        }
        val (remoteHeadSha, remoteTreeSha) = headRes.getOrThrow()

        onProgress("Loading remote file tree...", 0.50f)
        val remoteTreeRes = fetchRecursiveBlobTree(binding.owner, binding.repo, remoteTreeSha, token, apiExecutor)
        if (remoteTreeRes.isFailure) {
            return GitHubSyncCheckResult(
                status = GitHubSyncStatus.ERROR,
                remoteHeadCommitSha = remoteHeadSha,
                remoteBaseTreeSha = remoteTreeSha,
                remoteFileShas = emptyMap(),
                changes = emptyList(),
                skippedOversizedFiles = emptyList(),
                errorMessage = remoteTreeRes.exceptionOrNull()?.message ?: "Unable to fetch remote file tree."
            )
        }
        val ignoreFilter = GitSyncIgnoreFilter.fromWorkspace(workspaceDir)
        val remoteFileShas = remoteTreeRes.getOrThrow()
            .filterKeys { !ignoreFilter.isIgnored(it, isDirectory = false) }

        onProgress("Comparing local & remote file differences...", 0.80f)
        val localScan = LocalWorkspaceScanner.scan(workspaceDir)
        val localFiles = localScan.filesByPath
        val remoteMovedAhead = binding.lastSyncedCommitSha.isNotBlank() &&
            binding.lastSyncedCommitSha != remoteHeadSha

        val changes = ArrayList<GitHubSyncFileChange>()

        if (remoteMovedAhead && binding.lastSyncedFileShas.isNotEmpty()) {
            // 3-way check: identify genuine local edits relative to lastSyncedFileShas
            for ((path, localEntry) in localFiles) {
                val baseSha = binding.lastSyncedFileShas[path]
                val remoteSha = remoteFileShas[path]
                if (baseSha == null && remoteSha == null) {
                    changes.add(
                        GitHubSyncFileChange(
                            relativePath = path,
                            changeType = GitHubSyncChangeType.ADDED,
                            localSha = localEntry.sha,
                            remoteSha = null,
                            localSizeBytes = localEntry.sizeBytes,
                            isBinary = localEntry.isBinary
                        )
                    )
                } else if (baseSha != null && localEntry.sha != baseSha && localEntry.sha != remoteSha) {
                    changes.add(
                        GitHubSyncFileChange(
                            relativePath = path,
                            changeType = GitHubSyncChangeType.MODIFIED,
                            localSha = localEntry.sha,
                            remoteSha = remoteSha ?: baseSha,
                            localSizeBytes = localEntry.sizeBytes,
                            isBinary = localEntry.isBinary
                        )
                    )
                }
            }
            for ((basePath, baseSha) in binding.lastSyncedFileShas) {
                if (basePath !in localFiles && basePath in remoteFileShas) {
                    changes.add(
                        GitHubSyncFileChange(
                            relativePath = basePath,
                            changeType = GitHubSyncChangeType.DELETED,
                            localSha = null,
                            remoteSha = remoteFileShas[basePath] ?: baseSha,
                            localSizeBytes = 0L,
                            isBinary = false
                        )
                    )
                }
            }
        } else {
            // Direct comparison against remote tree
            for ((path, localEntry) in localFiles) {
                val remoteSha = remoteFileShas[path]
                if (remoteSha == null) {
                    changes.add(
                        GitHubSyncFileChange(
                            relativePath = path,
                            changeType = GitHubSyncChangeType.ADDED,
                            localSha = localEntry.sha,
                            remoteSha = null,
                            localSizeBytes = localEntry.sizeBytes,
                            isBinary = localEntry.isBinary
                        )
                    )
                } else if (remoteSha != localEntry.sha) {
                    changes.add(
                        GitHubSyncFileChange(
                            relativePath = path,
                            changeType = GitHubSyncChangeType.MODIFIED,
                            localSha = localEntry.sha,
                            remoteSha = remoteSha,
                            localSizeBytes = localEntry.sizeBytes,
                            isBinary = localEntry.isBinary
                        )
                    )
                }
            }
            for ((remotePath, remoteSha) in remoteFileShas) {
                if (remotePath !in localFiles) {
                    changes.add(
                        GitHubSyncFileChange(
                            relativePath = remotePath,
                            changeType = GitHubSyncChangeType.DELETED,
                            localSha = null,
                            remoteSha = remoteSha,
                            localSizeBytes = 0L,
                            isBinary = false
                        )
                    )
                }
            }
        }

        val sortedChanges = changes.sortedWith(
            compareBy<GitHubSyncFileChange> { it.changeType.ordinal }.thenBy { it.relativePath }
        )

        val status = when {
            remoteMovedAhead && sortedChanges.isNotEmpty() -> GitHubSyncStatus.DIVERGED_CONFLICT
            remoteMovedAhead -> GitHubSyncStatus.BEHIND_REMOTE_NEWER
            sortedChanges.isNotEmpty() -> GitHubSyncStatus.AHEAD_READY_TO_PUSH
            else -> GitHubSyncStatus.IN_SYNC
        }

        onProgress("Comparison complete", 1.00f)
        return GitHubSyncCheckResult(
            status = status,
            remoteHeadCommitSha = remoteHeadSha,
            remoteBaseTreeSha = remoteTreeSha,
            remoteFileShas = remoteFileShas,
            changes = sortedChanges,
            skippedOversizedFiles = localScan.skippedOversizedPaths
        )
    }

    /**
     * Pushes all selected local additions, modifications, and deletions as ONE single atomic commit.
     * Strictly uses `force = false` and returns [GitHubAtomicPushResult.Conflict] if remote moved ahead.
     */
    fun pushChangesAtomically(
        token: String,
        binding: GitHubSyncBinding,
        workspaceDir: File,
        selectedChanges: List<GitHubSyncFileChange>,
        commitMessage: String,
        onProgress: (label: String, fraction: Float) -> Unit = { _, _ -> },
        apiExecutor: ApiExecutor = ::defaultApiExecutor,
        onStageChanged: (phase: GitHubPushPhase, detail: String, fraction: Float) -> Unit = { _, _, _ -> }
    ): GitHubAtomicPushResult {
        val validationErr = validateRepoIdentifiers(binding.owner, binding.repo, binding.branch)
        if (validationErr != null) {
            return GitHubAtomicPushResult.Error(400, validationErr)
        }
        val activeChanges = selectedChanges.filter { it.selected }
        if (activeChanges.isEmpty()) {
            return GitHubAtomicPushResult.Error(400, "No files selected to push.")
        }

        val cleanMessage = commitMessage.trim().ifBlank {
            if (activeChanges.size == 1) {
                "Update ${activeChanges.first().relativePath} from CodeForge IDE"
            } else {
                "Update ${activeChanges.size} files from CodeForge IDE"
            }
        }

        // Step 1 & 2: Re-verify remote HEAD & base tree
        onProgress("Verifying remote branch HEAD...", 0.12f)
        onStageChanged(GitHubPushPhase.FETCHING_REMOTE_FILES, "${binding.fullName}@${binding.branch}", 0.12f)
        val headRes = fetchBranchHeadAndTree(binding.owner, binding.repo, binding.branch, token, apiExecutor)
        if (headRes.isFailure) {
            return GitHubAtomicPushResult.Error(0, headRes.exceptionOrNull()?.message ?: "Failed to read remote branch HEAD.")
        }
        val (remoteHeadSha, baseTreeSha) = headRes.getOrThrow()
        if (binding.lastSyncedCommitSha.isNotBlank() && binding.lastSyncedCommitSha != remoteHeadSha) {
            return GitHubAtomicPushResult.Conflict(
                "Remote branch '${binding.branch}' has newer commits. Pull latest changes first — force-push is disabled to protect your repository."
            )
        }

        // Step 3: Upload blobs for ADDED / MODIFIED files
        val toUpload = activeChanges.filter { it.changeType != GitHubSyncChangeType.DELETED }
        val toDelete = activeChanges.filter { it.changeType == GitHubSyncChangeType.DELETED }.map { it.relativePath }
        val uploadedBlobs = LinkedHashMap<String, String>()

        if (toUpload.isEmpty()) {
            onProgress("Preparing ${toDelete.size} deleted file(s)...", 0.65f)
            onStageChanged(GitHubPushPhase.PREPARING_FILES_FOR_COMMIT, "${toDelete.size} deleted", 0.65f)
        }

        toUpload.forEachIndexed { idx, change ->
            val targetFile = validateConfinedRelativePath(workspaceDir, change.relativePath)
                ?: return GitHubAtomicPushResult.Error(400, "Invalid local path: ${change.relativePath}")
            if (!targetFile.exists() || !targetFile.isFile) {
                return GitHubAtomicPushResult.Error(404, "Local file no longer exists: ${change.relativePath}")
            }
            val bytes = targetFile.readBytes()
            if (bytes.size.toLong() > GitBlobShaCalculator.MAX_SYNC_FILE_BYTES) {
                return GitHubAtomicPushResult.Error(413, "File exceeds 10 MB REST upload limit: ${change.relativePath}")
            }
            val pct = if (toUpload.size <= 1) {
                0.55f
            } else {
                0.25f + (0.47f * (idx.toFloat() / (toUpload.size - 1).toFloat()))
            }
            val shortName = change.relativePath.substringAfterLast('/')
            onProgress("Uploading (${idx + 1}/${toUpload.size}): ${change.relativePath}", pct)
            onStageChanged(
                GitHubPushPhase.PREPARING_FILES_FOR_COMMIT,
                "${idx + 1}/${toUpload.size} • $shortName",
                pct
            )

            val b64 = Base64.getEncoder().encodeToString(bytes)
            val blobPayload = """{"content":"$b64","encoding":"base64"}"""
            val blobUrl = "https://api.github.com/repos/${binding.owner}/${binding.repo}/git/blobs"
            val (status, body) = apiExecutor("POST", blobUrl, token, blobPayload)
            if (status !in 200..299) {
                return GitHubAtomicPushResult.Error(
                    status,
                    GitHubLiveJson.httpErrorMessage(status, body, "uploading '${change.relativePath}'")
                )
            }
            val newBlobSha = GitHubLiveJson.parseObject(body)?.str("sha").orEmpty()
            if (newBlobSha.isBlank()) {
                return GitHubAtomicPushResult.Error(status, "GitHub did not return a blob SHA for '${change.relativePath}'.")
            }
            uploadedBlobs[change.relativePath] = newBlobSha
        }

        // Step 4: Create atomic Git tree
        onProgress("Creating atomic Git tree...", 0.78f)
        onStageChanged(GitHubPushPhase.UPLOADING_CHANGES, "Git tree", 0.78f)
        val treePayload = buildAtomicTreePayload(baseTreeSha, uploadedBlobs, toDelete)
        val treeUrl = "https://api.github.com/repos/${binding.owner}/${binding.repo}/git/trees"
        val (treeStatus, treeBody) = apiExecutor("POST", treeUrl, token, treePayload)
        if (treeStatus !in 200..299) {
            return GitHubAtomicPushResult.Error(
                treeStatus,
                GitHubLiveJson.httpErrorMessage(treeStatus, treeBody, "creating Git tree")
            )
        }
        val newTreeSha = GitHubLiveJson.parseObject(treeBody)?.str("sha").orEmpty()
        if (newTreeSha.isBlank()) {
            return GitHubAtomicPushResult.Error(treeStatus, "GitHub did not return a new tree SHA.")
        }

        // Step 5: Create single commit
        onProgress("Creating commit...", 0.88f)
        onStageChanged(GitHubPushPhase.UPLOADING_CHANGES, "Commit", 0.88f)
        val commitPayload = """{"message":"${escape(cleanMessage)}","tree":"${escape(newTreeSha)}","parents":["${escape(remoteHeadSha)}"]}"""
        val commitUrl = "https://api.github.com/repos/${binding.owner}/${binding.repo}/git/commits"
        val (commitStatus, commitBody) = apiExecutor("POST", commitUrl, token, commitPayload)
        if (commitStatus !in 200..299) {
            return GitHubAtomicPushResult.Error(
                commitStatus,
                GitHubLiveJson.httpErrorMessage(commitStatus, commitBody, "creating commit")
            )
        }
        val newCommitSha = GitHubLiveJson.parseObject(commitBody)?.str("sha").orEmpty()
        if (newCommitSha.isBlank()) {
            return GitHubAtomicPushResult.Error(commitStatus, "GitHub did not return a new commit SHA.")
        }

        // Step 6: Update branch ref with force = false (NEVER force-push)
        onProgress("Updating branch '${binding.branch}'...", 0.95f)
        onStageChanged(GitHubPushPhase.UPLOADING_CHANGES, binding.branch, 0.95f)
        val encodedBranch = encodeRepoPathSegments(binding.branch)
        val refUrl = "https://api.github.com/repos/${binding.owner}/${binding.repo}/git/refs/heads/$encodedBranch"
        val (refStatus, refBody) = apiExecutor("PATCH", refUrl, token, buildUpdateRefPayload(newCommitSha))
        if (refStatus == 409 || refStatus == 422) {
            return GitHubAtomicPushResult.Conflict(
                "Branch update rejected (HTTP $refStatus — remote moved ahead or branch is protected). Pull latest changes first."
            )
        }
        if (refStatus !in 200..299) {
            return GitHubAtomicPushResult.Error(
                refStatus,
                GitHubLiveJson.httpErrorMessage(refStatus, refBody, "updating branch '${binding.branch}'")
            )
        }

        // Step 7: Build refreshed lastSyncedFileShas map
        val refreshedShas = LinkedHashMap<String, String>(binding.lastSyncedFileShas)
        val localScan = LocalWorkspaceScanner.scan(workspaceDir)
        // Refresh from local files that were synced, plus remove deleted paths
        for ((p, sha) in uploadedBlobs) {
            refreshedShas[p] = sha
        }
        for (del in toDelete) {
            refreshedShas.remove(del)
        }
        // Seed any unchanged local files if binding was previously empty
        if (binding.lastSyncedFileShas.isEmpty()) {
            for ((p, entry) in localScan.filesByPath) {
                if (p !in refreshedShas) {
                    refreshedShas[p] = entry.sha
                }
            }
        }

        val updatedBinding = binding.copy(
            lastSyncedCommitSha = newCommitSha,
            lastSyncedTreeSha = newTreeSha,
            lastSyncedTimestampMs = System.currentTimeMillis(),
            lastSyncedFileShas = refreshedShas
        )
        val htmlCommitUrl = "https://github.com/${binding.owner}/${binding.repo}/commit/$newCommitSha"
        onProgress("Synced", 1f)
        onStageChanged(GitHubPushPhase.SUCCESSFULLY_PUSHED, newCommitSha.take(7), 1.0f)
        return GitHubAtomicPushResult.Success(
            updatedBinding = updatedBinding,
            newCommitSha = newCommitSha,
            commitUrl = htmlCommitUrl,
            pushedCount = activeChanges.size
        )
    }

    /**
     * Safely pulls changed remote blobs into [workspaceDir] with strict path-traversal rejection.
     */
    fun pullLatestChanges(
        token: String,
        binding: GitHubSyncBinding,
        workspaceDir: File,
        onProgress: (label: String, fraction: Float) -> Unit = { _, _ -> },
        apiExecutor: ApiExecutor = ::defaultApiExecutor
    ): GitHubPullResult {
        val validationErr = validateRepoIdentifiers(binding.owner, binding.repo, binding.branch)
        if (validationErr != null) {
            return GitHubPullResult.Error(400, validationErr)
        }

        onProgress("Fetching latest branch state...", 0.1f)
        val headRes = fetchBranchHeadAndTree(binding.owner, binding.repo, binding.branch, token, apiExecutor)
        if (headRes.isFailure) {
            return GitHubPullResult.Error(0, headRes.exceptionOrNull()?.message ?: "Failed to read remote branch.")
        }
        val (remoteHeadSha, remoteTreeSha) = headRes.getOrThrow()

        val treeRes = fetchRecursiveBlobTree(binding.owner, binding.repo, remoteTreeSha, token, apiExecutor)
        if (treeRes.isFailure) {
            return GitHubPullResult.Error(0, treeRes.exceptionOrNull()?.message ?: "Failed to fetch remote file tree.")
        }
        val rawRemoteMap = treeRes.getOrThrow()
        val ignoreFilter = GitSyncIgnoreFilter.fromWorkspace(workspaceDir)

        // Validate EVERY remote path before touching disk!
        val safeRemoteMap = LinkedHashMap<String, String>()
        for ((remotePath, sha) in rawRemoteMap) {
            if (ignoreFilter.isIgnored(remotePath, isDirectory = false)) continue
            val confined = validateConfinedRelativePath(workspaceDir, remotePath)
                ?: return GitHubPullResult.SecurityRejected(
                    rejectedPath = remotePath,
                    message = "Blocked unsafe remote path '$remotePath' (path traversal protection)."
                )
            // Keep canonical check verified
            if (confined.path.isNotBlank()) {
                safeRemoteMap[remotePath] = sha
            }
        }

        val localScan = LocalWorkspaceScanner.scan(workspaceDir)
        val toDownload = safeRemoteMap.entries.filter { (path, remoteSha) ->
            localScan.filesByPath[path]?.sha != remoteSha
        }
        val toRemoveLocally = binding.lastSyncedFileShas.keys.filter { basePath ->
            basePath !in safeRemoteMap && basePath in localScan.filesByPath
        }

        val updatedPaths = ArrayList<String>()
        toDownload.forEachIndexed { idx, (path, blobSha) ->
            val pct = 0.2f + (0.7f * ((idx + 1).toFloat() / maxOf(1, toDownload.size).toFloat()))
            onProgress("Pulling (${idx + 1}/${toDownload.size}): $path", pct)

            val bytesRes = fetchBlobBytes(binding.owner, binding.repo, blobSha, token, apiExecutor)
            if (bytesRes.isFailure) {
                return GitHubPullResult.Error(
                    0,
                    bytesRes.exceptionOrNull()?.message ?: "Failed to download '$path'."
                )
            }
            val dest = validateConfinedRelativePath(workspaceDir, path)
                ?: return GitHubPullResult.SecurityRejected(path, "Blocked unsafe path '$path'.")
            dest.parentFile?.mkdirs()
            val tmp = File(dest.parentFile, "${dest.name}.sync.tmp")
            tmp.writeBytes(bytesRes.getOrThrow())
            if (!tmp.renameTo(dest)) {
                dest.writeBytes(bytesRes.getOrThrow())
                tmp.delete()
            }
            updatedPaths.add(path)
        }

        val deletedPaths = ArrayList<String>()
        for (delPath in toRemoveLocally) {
            val dest = validateConfinedRelativePath(workspaceDir, delPath) ?: continue
            if (dest.exists() && dest.isFile && dest.delete()) {
                deletedPaths.add(delPath)
            }
        }

        val updatedBinding = binding.copy(
            lastSyncedCommitSha = remoteHeadSha,
            lastSyncedTreeSha = remoteTreeSha,
            lastSyncedTimestampMs = System.currentTimeMillis(),
            lastSyncedFileShas = safeRemoteMap
        )
        onProgress("Pull complete", 1f)
        return GitHubPullResult.Success(
            updatedBinding = updatedBinding,
            updatedPaths = updatedPaths,
            deletedPaths = deletedPaths,
            newHeadCommitSha = remoteHeadSha
        )
    }

    /**
     * Fetches a remote GitHub blob as UTF-8 text (used by Visual Diff Viewer).
     */
    fun fetchBlobText(
        token: String,
        owner: String,
        repo: String,
        blobSha: String,
        apiExecutor: ApiExecutor = ::defaultApiExecutor
    ): Result<String> {
        return fetchBlobBytes(owner, repo, blobSha, token, apiExecutor).map { bytes ->
            String(bytes, StandardCharsets.UTF_8)
        }
    }

    fun fetchBlobBytes(
        owner: String,
        repo: String,
        blobSha: String,
        token: String,
        apiExecutor: ApiExecutor = ::defaultApiExecutor
    ): Result<ByteArray> {
        val url = "https://api.github.com/repos/$owner/$repo/git/blobs/${escape(blobSha.trim())}"
        val (status, body) = apiExecutor("GET", url, token, null)
        if (status !in 200..299) {
            return Result.failure(
                IllegalStateException(GitHubLiveJson.httpErrorMessage(status, body, "reading remote blob"))
            )
        }
        val obj = GitHubLiveJson.parseObject(body)
            ?: return Result.failure(IllegalStateException("Invalid blob JSON from GitHub."))
        val encoding = obj.str("encoding", "base64")
        val content = obj.str("content")
        return if (encoding.equals("base64", ignoreCase = true)) {
            runCatching {
                val cleaned = content.replace("\n", "").replace("\r", "").replace(" ", "").trim()
                Base64.getDecoder().decode(cleaned)
            }
        } else {
            Result.success(content.toByteArray(StandardCharsets.UTF_8))
        }
    }

    /**
     * Creates a new private GitHub repository (`auto_init = true` so `main` branch exists immediately)
     * for 1-tap "Create New Private Repo & Connect" inside GitHubSyncSheet.
     */
    fun createPrivateRepository(
        token: String,
        repoName: String,
        description: String = "Managed with CodeForge IDE",
        apiExecutor: ApiExecutor = ::defaultApiExecutor
    ): Result<GitHubRepoItem> {
        val cleanName = repoName.trim().replace(Regex("[^A-Za-z0-9._-]"), "-")
        if (cleanName.isBlank()) {
            return Result.failure(IllegalArgumentException("Repository name cannot be empty."))
        }
        val payload = """{"name":"${escape(cleanName)}","private":true,"auto_init":true,"description":"${escape(description)}"}"""
        val (status, body) = apiExecutor("POST", "https://api.github.com/user/repos", token, payload)
        if (status !in 200..299) {
            return Result.failure(
                IllegalStateException(GitHubLiveJson.httpErrorMessage(status, body, "creating repository '$cleanName'"))
            )
        }
        val obj = GitHubLiveJson.parseObject(body)
            ?: return Result.failure(IllegalStateException("Invalid create-repo JSON from GitHub."))
        val owner = obj.obj("owner")?.str("login").orEmpty()
        val name = obj.str("name", cleanName)
        val defaultBranch = obj.str("default_branch", "main").ifBlank { "main" }
        return Result.success(
            GitHubRepoItem(
                owner = owner,
                name = name,
                fullName = obj.str("full_name", "$owner/$name"),
                defaultBranch = defaultBranch,
                isPrivate = true,
                description = description
            )
        )
    }

    private fun fetchBranchHeadAndTree(
        owner: String,
        repo: String,
        branch: String,
        token: String,
        apiExecutor: ApiExecutor
    ): Result<Pair<String, String>> {
        val encodedBranch = encodeRepoPathSegments(branch)
        val refUrl = "https://api.github.com/repos/$owner/$repo/git/refs/heads/$encodedBranch"
        val (refStatus, refBody) = apiExecutor("GET", refUrl, token, null)
        if (refStatus !in 200..299) {
            return Result.failure(
                IllegalStateException(GitHubLiveJson.httpErrorMessage(refStatus, refBody, "reading branch '$branch'"))
            )
        }
        val headSha = GitHubLiveJson.parseObject(refBody)?.obj("object")?.str("sha").orEmpty()
        if (headSha.isBlank()) {
            return Result.failure(IllegalStateException("Could not resolve HEAD commit SHA for branch '$branch'."))
        }

        val commitUrl = "https://api.github.com/repos/$owner/$repo/git/commits/$headSha"
        val (commitStatus, commitBody) = apiExecutor("GET", commitUrl, token, null)
        if (commitStatus !in 200..299) {
            return Result.failure(
                IllegalStateException(GitHubLiveJson.httpErrorMessage(commitStatus, commitBody, "reading commit $headSha"))
            )
        }
        val treeSha = GitHubLiveJson.parseObject(commitBody)?.obj("tree")?.str("sha").orEmpty()
        if (treeSha.isBlank()) {
            return Result.failure(IllegalStateException("Could not resolve base tree SHA for commit $headSha."))
        }
        return Result.success(headSha to treeSha)
    }

    private fun fetchRecursiveBlobTree(
        owner: String,
        repo: String,
        treeSha: String,
        token: String,
        apiExecutor: ApiExecutor
    ): Result<Map<String, String>> {
        val url = "https://api.github.com/repos/$owner/$repo/git/trees/$treeSha?recursive=1"
        val (status, body) = apiExecutor("GET", url, token, null)
        if (status !in 200..299) {
            return Result.failure(
                IllegalStateException(GitHubLiveJson.httpErrorMessage(status, body, "listing repository files"))
            )
        }
        val obj = GitHubLiveJson.parseObject(body)
            ?: return Result.failure(IllegalStateException("Invalid Git tree JSON from GitHub."))
        @Suppress("UNCHECKED_CAST")
        val treeArr = obj["tree"] as? List<Any?> ?: emptyList()
        val map = LinkedHashMap<String, String>()
        for (item in treeArr) {
            @Suppress("UNCHECKED_CAST")
            val entry = item as? Map<String, Any?> ?: continue
            if (entry.str("type") == "blob") {
                val path = entry.str("path")
                val sha = entry.str("sha")
                if (path.isNotBlank() && sha.isNotBlank()) {
                    map[path] = sha
                }
            }
        }
        return Result.success(map)
    }
}
