package com.example.patchforge.github.live

import com.example.patchforge.github.live.GitHubLiveJson.bool
import com.example.patchforge.github.live.GitHubLiveJson.encodeRepoPathSegments
import com.example.patchforge.github.live.GitHubLiveJson.escape
import com.example.patchforge.github.live.GitHubLiveJson.long
import com.example.patchforge.github.live.GitHubLiveJson.obj
import com.example.patchforge.github.live.GitHubLiveJson.str
import com.example.patchforge.github.live.GitHubLiveJson.urlEncode
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.Locale

/**
 * In-memory cache for GitHub Live Workspace repositories, branches, directory listings, and gists.
 * Cleared instantaneously via the `Clear GitHub cache` command or Account sheet button.
 */
class GitHubLiveCache {
    @Volatile var repositories: List<GitHubRepoItem>? = null
    private val branchesByRepo = LinkedHashMap<String, List<GitHubBranchItem>>()
    private val dirContentsByKey = LinkedHashMap<String, List<GitHubContentEntry>>()
    @Volatile var gists: List<GitHubGistItem>? = null

    @Synchronized
    fun getBranches(repoFullName: String): List<GitHubBranchItem>? = branchesByRepo[repoFullName]

    @Synchronized
    fun putBranches(repoFullName: String, branches: List<GitHubBranchItem>) {
        branchesByRepo[repoFullName] = branches
    }

    @Synchronized
    fun getDirectory(owner: String, repo: String, branch: String, path: String): List<GitHubContentEntry>? =
        dirContentsByKey["$owner/$repo@$branch/$path"]

    @Synchronized
    fun putDirectory(owner: String, repo: String, branch: String, path: String, entries: List<GitHubContentEntry>) {
        dirContentsByKey["$owner/$repo@$branch/$path"] = entries
    }

    @Synchronized
    fun invalidateDirectory(owner: String, repo: String, branch: String, path: String) {
        dirContentsByKey.remove("$owner/$repo@$branch/$path")
    }

    @Synchronized
    fun clearAll() {
        repositories = null
        branchesByRepo.clear()
        dirContentsByKey.clear()
        gists = null
    }
}

/**
 * Direct Remote GitHub Repository, Branch & File Contents Client (Edit Without Full Clone).
 * - Strictly preserves UTF-8 NFC & Odia ZWJ (`\u200D`) / ZWNJ (`\u200C`) bytes across Base64.
 * - Handles `409 Conflict` / stale SHA cleanly without ever silently overwriting remote edits.
 */
object GitHubLiveContentsClient {

    typealias ApiExecutor = (
        method: String,
        url: String,
        token: String,
        body: String?
    ) -> Pair<Int, String>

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

    /**
     * Encodes exact UTF-8 bytes (preserving Odia ZWJ `\u200D` / ZWNJ `\u200C` without alteration) to Base64.
     */
    fun encodeUtf8ToBase64(text: String): String =
        Base64.getEncoder().encodeToString(text.toByteArray(StandardCharsets.UTF_8))

    /**
     * Strips line breaks from GitHub's chunked Base64 response and decodes exact UTF-8 bytes.
     */
    fun decodeBase64ToUtf8(chunkedBase64: String): String {
        val cleaned = chunkedBase64.replace("\n", "").replace("\r", "").replace(" ", "").trim()
        val decoded = Base64.getDecoder().decode(cleaned)
        return String(decoded, StandardCharsets.UTF_8)
    }

    fun buildCommitMessage(
        fileName: String,
        customMessage: String?,
        askForCommitMessage: Boolean
    ): String {
        val trimmed = customMessage?.trim().orEmpty()
        return if (askForCommitMessage && trimmed.isNotEmpty()) {
            trimmed
        } else {
            "Update $fileName via PatchForge IDE"
        }
    }

    fun groupRepositoriesByOwner(
        repositories: List<GitHubRepoItem>,
        query: String
    ): Map<String, List<GitHubRepoItem>> {
        val cleanQuery = query.trim().lowercase(Locale.US)
        val filtered = if (cleanQuery.isEmpty()) {
            repositories
        } else {
            repositories.filter { repo ->
                repo.owner.lowercase(Locale.US).contains(cleanQuery) ||
                    repo.name.lowercase(Locale.US).contains(cleanQuery) ||
                    repo.fullName.lowercase(Locale.US).contains(cleanQuery)
            }
        }
        return filtered.groupBy { it.owner }.toSortedMap(String.CASE_INSENSITIVE_ORDER)
    }

    fun listUserRepositories(
        token: String,
        apiExecutor: ApiExecutor = ::defaultApiExecutor
    ): Result<List<GitHubRepoItem>> {
        val url = "https://api.github.com/user/repos?sort=updated&per_page=100&affiliation=owner,collaborator,organization_member"
        val (status, body) = apiExecutor("GET", url, token, null)
        if (status !in 200..299) {
            return Result.failure(IllegalStateException(GitHubLiveJson.httpErrorMessage(status, body, "loading repositories")))
        }
        val arr = GitHubLiveJson.parseArray(body)
            ?: return Result.failure(IllegalStateException("Invalid repositories JSON from GitHub."))
        val items = arr.mapNotNull { entry ->
            @Suppress("UNCHECKED_CAST")
            val m = entry as? Map<String, Any?> ?: return@mapNotNull null
            val ownerObj = m.obj("owner")
            val owner = ownerObj?.str("login").orEmpty()
            val name = m.str("name")
            if (owner.isBlank() || name.isBlank()) return@mapNotNull null
            GitHubRepoItem(
                owner = owner,
                name = name,
                fullName = m.str("full_name", "$owner/$name"),
                defaultBranch = m.str("default_branch", "main").ifBlank { "main" },
                isPrivate = m.bool("private", false),
                description = m.str("description"),
                updatedAt = m.str("updated_at")
            )
        }
        return Result.success(items)
    }

    fun listBranches(
        owner: String,
        repo: String,
        defaultBranch: String,
        token: String,
        apiExecutor: ApiExecutor = ::defaultApiExecutor
    ): Result<List<GitHubBranchItem>> {
        val url = "https://api.github.com/repos/$owner/$repo/branches?per_page=100"
        val (status, body) = apiExecutor("GET", url, token, null)
        if (status !in 200..299) {
            return Result.failure(IllegalStateException(GitHubLiveJson.httpErrorMessage(status, body, "loading branches")))
        }
        val arr = GitHubLiveJson.parseArray(body)
            ?: return Result.failure(IllegalStateException("Invalid branches JSON from GitHub."))
        val branches = arr.mapNotNull { entry ->
            @Suppress("UNCHECKED_CAST")
            val m = entry as? Map<String, Any?> ?: return@mapNotNull null
            val name = m.str("name")
            val sha = m.obj("commit")?.str("sha").orEmpty()
            if (name.isBlank()) return@mapNotNull null
            GitHubBranchItem(
                name = name,
                commitSha = sha,
                isProtected = m.bool("protected", false)
            )
        }.sortedWith(
            compareByDescending<GitHubBranchItem> { it.name == defaultBranch }
                .thenBy { it.name.lowercase(Locale.US) }
        )
        return Result.success(branches)
    }

    private val invalidBranchCharsRegex = Regex("""[\s~^:?*\[\\]""")

    /**
     * Validates a Git branch name according to Git ref naming rules.
     */
    fun isValidBranchName(rawName: String): Boolean {
        val name = rawName.trim().removePrefix("refs/heads/")
        if (name.isEmpty() || name.length > 200) return false
        if (invalidBranchCharsRegex.containsMatchIn(name)) return false
        if (name.contains("..") || name.contains("@{") || name.contains("//")) return false
        if (name.startsWith('/') || name.endsWith('/') || name.startsWith('.') || name.endsWith('.')) return false
        if (name.endsWith(".lock")) return false
        return true
    }

    fun createBranch(
        owner: String,
        repo: String,
        newBranchName: String,
        baseBranchSha: String,
        token: String,
        apiExecutor: ApiExecutor = ::defaultApiExecutor
    ): Result<GitHubBranchItem> {
        val cleanName = newBranchName.trim().removePrefix("refs/heads/")
        if (!isValidBranchName(cleanName)) {
            return Result.failure(IllegalArgumentException("Invalid branch name '$newBranchName'."))
        }
        val payload = """{"ref":"refs/heads/${escape(cleanName)}","sha":"${escape(baseBranchSha.trim())}"}"""
        val url = "https://api.github.com/repos/$owner/$repo/git/refs"
        val (status, body) = apiExecutor("POST", url, token, payload)
        if (status !in 200..299) {
            return Result.failure(IllegalStateException(GitHubLiveJson.httpErrorMessage(status, body, "creating branch '$cleanName'")))
        }
        val obj = GitHubLiveJson.parseObject(body)
        val sha = obj?.obj("object")?.str("sha").orEmpty().ifBlank { baseBranchSha.trim() }
        return Result.success(GitHubBranchItem(name = cleanName, commitSha = sha, isProtected = false))
    }

    /**
     * Deletes a remote Git branch via `DELETE /repos/{owner}/{repo}/git/refs/heads/{branch}`.
     * Strictly refuses deleting the repository's default branch and requires explicit confirmation match.
     */
    fun deleteBranch(
        owner: String,
        repo: String,
        branchName: String,
        defaultBranch: String,
        confirmedBranchName: String,
        token: String,
        apiExecutor: ApiExecutor = ::defaultApiExecutor
    ): Result<String> {
        val cleanName = branchName.trim().removePrefix("refs/heads/")
        if (!isValidBranchName(cleanName)) {
            return Result.failure(IllegalArgumentException("Invalid branch name '$branchName'."))
        }
        if (cleanName.equals(defaultBranch.trim(), ignoreCase = false)) {
            return Result.failure(IllegalStateException("Protected: default branch '$defaultBranch' cannot be deleted."))
        }
        if (confirmedBranchName.trim() != cleanName) {
            return Result.failure(IllegalStateException("Deletion blocked: explicit confirmation matching branch name is required."))
        }
        val encodedBranch = encodeRepoPathSegments(cleanName)
        val url = "https://api.github.com/repos/$owner/$repo/git/refs/heads/$encodedBranch"
        val (status, body) = apiExecutor("DELETE", url, token, null)
        if (status !in 200..299) {
            return Result.failure(IllegalStateException(GitHubLiveJson.httpErrorMessage(status, body, "deleting branch '$cleanName'")))
        }
        return Result.success("Deleted branch '$cleanName' from $owner/$repo")
    }

    /**
     * Quick-commits a single file by fetching its current remote SHA first (404 allowed for new files).
     * Never force-pushes; preserves UTF-8 NFC & Odia ZWJ/ZWNJ bytes.
     */
    fun quickCommitActiveFile(
        owner: String,
        repo: String,
        branch: String,
        path: String,
        contentText: String,
        commitMessage: String,
        token: String,
        apiExecutor: ApiExecutor = ::defaultApiExecutor
    ): GitHubCommitResult {
        val encodedPath = encodeRepoPathSegments(path)
        if (encodedPath.isEmpty()) {
            return GitHubCommitResult.Error(422, "File path cannot be empty.")
        }
        val getUrl = "https://api.github.com/repos/$owner/$repo/contents/$encodedPath?ref=${urlEncode(branch)}"
        val (getStatus, getBody) = apiExecutor("GET", getUrl, token, null)
        val existingSha = when (getStatus) {
            in 200..299 -> GitHubLiveJson.parseObject(getBody)?.str("sha")?.takeIf { it.isNotBlank() }
            404 -> null
            else -> return GitHubCommitResult.Error(
                statusCode = getStatus,
                message = GitHubLiveJson.httpErrorMessage(getStatus, getBody, "checking remote SHA for '$path'")
            )
        }
        return commitFileContent(
            owner = owner,
            repo = repo,
            path = path,
            branch = branch,
            contentText = contentText,
            existingSha = existingSha,
            commitMessage = commitMessage,
            token = token,
            apiExecutor = apiExecutor
        )
    }

    fun listDirectoryContents(
        owner: String,
        repo: String,
        path: String,
        branch: String,
        token: String,
        apiExecutor: ApiExecutor = ::defaultApiExecutor
    ): Result<List<GitHubContentEntry>> {
        val encodedPath = encodeRepoPathSegments(path)
        val baseUrl = if (encodedPath.isEmpty()) {
            "https://api.github.com/repos/$owner/$repo/contents"
        } else {
            "https://api.github.com/repos/$owner/$repo/contents/$encodedPath"
        }
        val url = "$baseUrl?ref=${urlEncode(branch)}"
        val (status, body) = apiExecutor("GET", url, token, null)
        if (status !in 200..299) {
            return Result.failure(IllegalStateException(GitHubLiveJson.httpErrorMessage(status, body, "browsing '/$path'")))
        }
        val arr = GitHubLiveJson.parseArray(body)
            ?: return Result.failure(IllegalStateException("Expected directory listing JSON from GitHub."))
        val entries = arr.mapNotNull { entry ->
            @Suppress("UNCHECKED_CAST")
            val m = entry as? Map<String, Any?> ?: return@mapNotNull null
            val name = m.str("name")
            val entryPath = m.str("path")
            val type = m.str("type")
            if (name.isBlank() || entryPath.isBlank()) return@mapNotNull null
            GitHubContentEntry(
                name = name,
                path = entryPath,
                isDirectory = type.equals("dir", ignoreCase = true),
                sha = m.str("sha"),
                sizeBytes = m.long("size", 0L)
            )
        }.sortedWith(
            compareByDescending<GitHubContentEntry> { it.isDirectory }
                .thenBy { it.name.lowercase(Locale.US) }
        )
        return Result.success(entries)
    }

    fun fetchFileContent(
        owner: String,
        repo: String,
        path: String,
        branch: String,
        token: String,
        apiExecutor: ApiExecutor = ::defaultApiExecutor
    ): Result<GitHubRemoteFileContent> {
        val encodedPath = encodeRepoPathSegments(path)
        val url = "https://api.github.com/repos/$owner/$repo/contents/$encodedPath?ref=${urlEncode(branch)}"
        val (status, body) = apiExecutor("GET", url, token, null)
        if (status !in 200..299) {
            return Result.failure(IllegalStateException(GitHubLiveJson.httpErrorMessage(status, body, "opening '$path'")))
        }
        val obj = GitHubLiveJson.parseObject(body)
            ?: return Result.failure(IllegalStateException("Invalid file payload from GitHub."))
        val sha = obj.str("sha")
        val encoding = obj.str("encoding", "base64")
        val rawContent = obj.str("content")
        val decodedText = if (encoding.equals("base64", ignoreCase = true)) {
            runCatching { decodeBase64ToUtf8(rawContent) }
                .getOrElse { return Result.failure(IllegalStateException("Failed to decode Base64 file content.")) }
        } else {
            rawContent
        }
        return Result.success(
            GitHubRemoteFileContent(
                owner = owner,
                repo = repo,
                branch = branch,
                path = obj.str("path", path),
                sha = sha,
                contentText = decodedText,
                sizeBytes = obj.long("size", decodedText.toByteArray(StandardCharsets.UTF_8).size.toLong())
            )
        )
    }

    fun commitFileContent(
        owner: String,
        repo: String,
        path: String,
        branch: String,
        contentText: String,
        existingSha: String?,
        commitMessage: String,
        token: String,
        apiExecutor: ApiExecutor = ::defaultApiExecutor
    ): GitHubCommitResult {
        val encodedBase64 = encodeUtf8ToBase64(contentText)
        return commitRawBase64(
            owner = owner,
            repo = repo,
            path = path,
            branch = branch,
            base64Content = encodedBase64,
            existingSha = existingSha,
            commitMessage = commitMessage,
            token = token,
            apiExecutor = apiExecutor
        )
    }

    fun uploadBinaryFile(
        owner: String,
        repo: String,
        path: String,
        branch: String,
        bytes: ByteArray,
        existingSha: String?,
        commitMessage: String,
        token: String,
        apiExecutor: ApiExecutor = ::defaultApiExecutor
    ): GitHubCommitResult {
        val encodedBase64 = Base64.getEncoder().encodeToString(bytes)
        return commitRawBase64(
            owner = owner,
            repo = repo,
            path = path,
            branch = branch,
            base64Content = encodedBase64,
            existingSha = existingSha,
            commitMessage = commitMessage,
            token = token,
            apiExecutor = apiExecutor
        )
    }

    private fun commitRawBase64(
        owner: String,
        repo: String,
        path: String,
        branch: String,
        base64Content: String,
        existingSha: String?,
        commitMessage: String,
        token: String,
        apiExecutor: ApiExecutor
    ): GitHubCommitResult {
        val encodedPath = encodeRepoPathSegments(path)
        if (encodedPath.isEmpty()) {
            return GitHubCommitResult.Error(422, "File path cannot be empty.")
        }
        val shaField = if (!existingSha.isNullOrBlank()) {
            ""","sha":"${escape(existingSha.trim())}""""
        } else ""
        val payload = """{"message":"${escape(commitMessage.trim().ifBlank { "Update $path via PatchForge IDE" })}","content":"$base64Content","branch":"${escape(branch)}"$shaField}"""
        val url = "https://api.github.com/repos/$owner/$repo/contents/$encodedPath"
        val (status, body) = apiExecutor("PUT", url, token, payload)

        if (status == 409) {
            return GitHubCommitResult.Conflict(
                GitHubLiveJson.httpErrorMessage(409, body, "saving '$path'")
            )
        }
        if (status !in 200..299) {
            return GitHubCommitResult.Error(
                statusCode = status,
                message = GitHubLiveJson.httpErrorMessage(status, body, "committing '$path'")
            )
        }
        val parsed = GitHubLiveJson.parseObject(body)
        val newSha = parsed?.obj("content")?.str("sha").orEmpty()
        val commitSha = parsed?.obj("commit")?.str("sha").orEmpty()
        return GitHubCommitResult.Success(
            newFileSha = newSha,
            commitSha = commitSha,
            message = "Committed $path to $owner/$repo@$branch"
        )
    }

    fun deleteRemoteFile(
        owner: String,
        repo: String,
        path: String,
        branch: String,
        sha: String,
        commitMessage: String,
        token: String,
        apiExecutor: ApiExecutor = ::defaultApiExecutor
    ): Result<String> {
        val encodedPath = encodeRepoPathSegments(path)
        if (encodedPath.isEmpty() || sha.isBlank()) {
            return Result.failure(IllegalArgumentException("Path and file SHA are required to delete a GitHub file."))
        }
        val payload = """{"message":"${escape(commitMessage.trim().ifBlank { "Delete $path via PatchForge IDE" })}","sha":"${escape(sha.trim())}","branch":"${escape(branch)}"}"""
        val url = "https://api.github.com/repos/$owner/$repo/contents/$encodedPath"
        val (status, body) = apiExecutor("DELETE", url, token, payload)
        if (status !in 200..299) {
            return Result.failure(IllegalStateException(GitHubLiveJson.httpErrorMessage(status, body, "deleting '$path'")))
        }
        return Result.success("Deleted $path from $owner/$repo@$branch")
    }
}
