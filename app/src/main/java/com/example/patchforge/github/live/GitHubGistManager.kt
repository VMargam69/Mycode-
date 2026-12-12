package com.example.patchforge.github.live

import com.example.patchforge.github.live.GitHubLiveJson.bool
import com.example.patchforge.github.live.GitHubLiveJson.escape
import com.example.patchforge.github.live.GitHubLiveJson.long
import com.example.patchforge.github.live.GitHubLiveJson.obj
import com.example.patchforge.github.live.GitHubLiveJson.str

/**
 * GitHub Gists API Manager (list, fetch, create, update/add file, delete gist, delete single file).
 * Destructive delete operations enforce an explicit target confirmation check before firing HTTP calls.
 */
object GitHubGistManager {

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

    fun listGists(
        token: String,
        apiExecutor: GitHubLiveContentsClient.ApiExecutor = ::defaultApiExecutor
    ): Result<List<GitHubGistItem>> {
        val (status, body) = apiExecutor("GET", "https://api.github.com/gists?per_page=100", token, null)
        if (status !in 200..299) {
            return Result.failure(IllegalStateException(GitHubLiveJson.httpErrorMessage(status, body, "loading gists")))
        }
        val arr = GitHubLiveJson.parseArray(body)
            ?: return Result.failure(IllegalStateException("Invalid Gists JSON from GitHub."))
        val gists = arr.mapNotNull { entry ->
            @Suppress("UNCHECKED_CAST")
            val m = entry as? Map<String, Any?> ?: return@mapNotNull null
            parseGistObject(m)
        }
        return Result.success(gists)
    }

    fun fetchGist(
        gistId: String,
        token: String,
        apiExecutor: GitHubLiveContentsClient.ApiExecutor = ::defaultApiExecutor
    ): Result<GitHubGistItem> {
        val cleanId = gistId.trim()
        val (status, body) = apiExecutor("GET", "https://api.github.com/gists/$cleanId", token, null)
        if (status !in 200..299) {
            return Result.failure(IllegalStateException(GitHubLiveJson.httpErrorMessage(status, body, "opening gist '$cleanId'")))
        }
        val obj = GitHubLiveJson.parseObject(body)
            ?: return Result.failure(IllegalStateException("Invalid Gist JSON from GitHub."))
        val gist = parseGistObject(obj)
            ?: return Result.failure(IllegalStateException("Missing gist ID in response."))
        return Result.success(gist)
    }

    fun createGist(
        description: String,
        isPublic: Boolean,
        fileName: String,
        content: String,
        token: String,
        apiExecutor: GitHubLiveContentsClient.ApiExecutor = ::defaultApiExecutor
    ): Result<GitHubGistItem> {
        val cleanFile = fileName.trim()
        if (cleanFile.isEmpty()) {
            return Result.failure(IllegalArgumentException("Gist filename cannot be empty."))
        }
        val safeContent = content.ifEmpty { " " }
        val payload = """{"description":"${escape(description.trim())}","public":$isPublic,"files":{"${escape(cleanFile)}":{"content":"${escape(safeContent)}"}}}"""
        val (status, body) = apiExecutor("POST", "https://api.github.com/gists", token, payload)
        if (status !in 200..299) {
            return Result.failure(IllegalStateException(GitHubLiveJson.httpErrorMessage(status, body, "creating gist")))
        }
        val obj = GitHubLiveJson.parseObject(body)
            ?: return Result.failure(IllegalStateException("Invalid response after creating gist."))
        val gist = parseGistObject(obj)
            ?: return Result.failure(IllegalStateException("Created gist ID missing."))
        return Result.success(gist)
    }

    fun updateOrAddGistFile(
        gistId: String,
        fileName: String,
        content: String,
        description: String? = null,
        token: String,
        apiExecutor: GitHubLiveContentsClient.ApiExecutor = ::defaultApiExecutor
    ): Result<GitHubGistItem> {
        val cleanId = gistId.trim()
        val cleanFile = fileName.trim()
        if (cleanId.isEmpty() || cleanFile.isEmpty()) {
            return Result.failure(IllegalArgumentException("Gist ID and filename are required."))
        }
        val descPart = if (description != null) """"description":"${escape(description.trim())}",""" else ""
        val payload = """{$descPart"files":{"${escape(cleanFile)}":{"content":"${escape(content)}"}}}"""
        val (status, body) = apiExecutor("PATCH", "https://api.github.com/gists/$cleanId", token, payload)
        if (status !in 200..299) {
            return Result.failure(IllegalStateException(GitHubLiveJson.httpErrorMessage(status, body, "updating gist file '$cleanFile'")))
        }
        val obj = GitHubLiveJson.parseObject(body)
            ?: return Result.failure(IllegalStateException("Invalid response after updating gist."))
        val gist = parseGistObject(obj)
            ?: return Result.failure(IllegalStateException("Updated gist ID missing."))
        return Result.success(gist)
    }

    /**
     * Permanently deletes a Gist ONLY when [confirmedGistId] strictly matches [gistId].
     */
    fun deleteGist(
        gistId: String,
        confirmedGistId: String,
        token: String,
        apiExecutor: GitHubLiveContentsClient.ApiExecutor = ::defaultApiExecutor
    ): Result<String> {
        val cleanId = gistId.trim()
        if (cleanId.isEmpty() || confirmedGistId.trim() != cleanId) {
            return Result.failure(IllegalStateException("Deletion blocked: explicit confirmation matching gist ID is required."))
        }
        val (status, body) = apiExecutor("DELETE", "https://api.github.com/gists/$cleanId", token, null)
        if (status !in 200..299) {
            return Result.failure(IllegalStateException(GitHubLiveJson.httpErrorMessage(status, body, "deleting gist '$cleanId'")))
        }
        return Result.success("Permanently deleted gist $cleanId")
    }

    /**
     * Permanently deletes a single file from a Gist via `PATCH /gists/{id}` with `{"files":{"<name>":null}}`
     * ONLY when [confirmedFileName] strictly matches [fileName].
     */
    fun deleteGistFile(
        gistId: String,
        fileName: String,
        confirmedFileName: String,
        token: String,
        apiExecutor: GitHubLiveContentsClient.ApiExecutor = ::defaultApiExecutor
    ): Result<GitHubGistItem> {
        val cleanId = gistId.trim()
        val cleanFile = fileName.trim()
        if (cleanId.isEmpty() || cleanFile.isEmpty() || confirmedFileName.trim() != cleanFile) {
            return Result.failure(IllegalStateException("Deletion blocked: explicit confirmation matching filename is required."))
        }
        val payload = """{"files":{"${escape(cleanFile)}":null}}"""
        val (status, body) = apiExecutor("PATCH", "https://api.github.com/gists/$cleanId", token, payload)
        if (status !in 200..299) {
            return Result.failure(IllegalStateException(GitHubLiveJson.httpErrorMessage(status, body, "deleting gist file '$cleanFile'")))
        }
        val obj = GitHubLiveJson.parseObject(body)
            ?: return Result.failure(IllegalStateException("Invalid response after deleting gist file."))
        val gist = parseGistObject(obj)
            ?: return Result.failure(IllegalStateException("Updated gist missing ID."))
        return Result.success(gist)
    }

    private fun parseGistObject(obj: Map<String, Any?>): GitHubGistItem? {
        val id = obj.str("id")
        if (id.isBlank()) return null
        val filesMap = obj.obj("files").orEmpty()
        val files = filesMap.entries.mapNotNull { (key, value) ->
            @Suppress("UNCHECKED_CAST")
            val fm = value as? Map<String, Any?> ?: return@mapNotNull null
            val name = fm.str("filename", key)
            GitHubGistFile(
                fileName = name,
                content = fm.str("content"),
                language = fm.str("language"),
                sizeBytes = fm.long("size", 0L)
            )
        }.sortedBy { it.fileName.lowercase() }

        return GitHubGistItem(
            id = id,
            description = obj.str("description"),
            isPublic = obj.bool("public", false),
            htmlUrl = obj.str("html_url"),
            updatedAt = obj.str("updated_at"),
            files = files
        )
    }
}
