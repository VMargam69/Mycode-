package com.example.patchforge.github

import com.example.patchforge.workspace.ZipWorkspaceManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class ParsedGitHubRepo(
    val owner: String,
    val repo: String,
    val branch: String?
) {
    val fullName: String get() = "$owner/$repo"
}

data class GitHubRepoImportResult(
    val workspaceDir: File,
    val repoFullName: String,
    val branch: String?,
    val extractedFileCount: Int
)

/**
 * Downloads and imports any public or private GitHub repository directly into `filesDir/workspaces/`
 * using GitHub REST API zipball download with strict Zip-Slip protection and safe redirect handling
 * (Authorization header is attached ONLY to `api.github.com` and stripped on CDN redirects).
 */
object GitHubRepoImporter {

    private val OWNER_REPO_REGEX = Regex("""^[A-Za-z0-9_.\-]+/[A-Za-z0-9_.\-]+$""")
    private val URL_REGEX = Regex(
        """^(?:https?://)?(?:www\.)?github\.com/([A-Za-z0-9_.\-]+)/([A-Za-z0-9_.\-]+?)(?:\.git)?(?:/tree/([^/?#]+))?(?:/.*)?$""",
        RegexOption.IGNORE_CASE
    )
    private val BRANCH_REGEX = Regex("""^[A-Za-z0-9_./\-]+$""")

    fun parseRepoInput(rawInput: String, branchOverride: String? = null): ParsedGitHubRepo? {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) return null

        val cleanedBranchOverride = branchOverride?.trim()?.takeIf { it.isNotBlank() }
        if (cleanedBranchOverride != null && !BRANCH_REGEX.matches(cleanedBranchOverride)) {
            return null
        }

        val urlMatch = URL_REGEX.matchEntire(trimmed)
        if (urlMatch != null) {
            val owner = urlMatch.groupValues[1]
            val repo = urlMatch.groupValues[2]
            val urlBranch = urlMatch.groupValues[3].takeIf { it.isNotBlank() }
            return ParsedGitHubRepo(owner, repo, cleanedBranchOverride ?: urlBranch)
        }

        val stripped = trimmed.removeSuffix(".git").trim('/')
        if (OWNER_REPO_REGEX.matches(stripped)) {
            val parts = stripped.split('/')
            return ParsedGitHubRepo(parts[0], parts[1], cleanedBranchOverride)
        }
        return null
    }

    suspend fun importRepository(
        rawRepoInput: String,
        branchOverride: String?,
        token: String?,
        workspacesRoot: File
    ): GitHubRepoImportResult = withContext(Dispatchers.IO) {
        val parsed = parseRepoInput(rawRepoInput, branchOverride)
            ?: throw IllegalArgumentException("Invalid GitHub URL or 'owner/repo' format")

        val safeDirName = parsed.repo.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "github_repo" }
        var destDir = File(workspacesRoot, safeDirName)
        if (destDir.exists()) {
            destDir = File(workspacesRoot, "${safeDirName}_${System.currentTimeMillis() % 10000}")
        }

        val apiUrl = if (!parsed.branch.isNullOrBlank()) {
            "https://api.github.com/repos/${parsed.owner}/${parsed.repo}/zipball/${parsed.branch}"
        } else {
            "https://api.github.com/repos/${parsed.owner}/${parsed.repo}/zipball"
        }

        val conn = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 20_000
            readTimeout = 45_000
            instanceFollowRedirects = false // Never leak Authorization token across redirect to codeload CDN
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("User-Agent", "PatchForge-IDE/1.0")
            if (!token.isNullOrBlank()) {
                setRequestProperty("Authorization", "Bearer ${token.trim()}")
            }
        }

        try {
            val statusCode = conn.responseCode
            val downloadConn = if (statusCode in 300..399) {
                val location = conn.getHeaderField("Location")
                    ?: throw IllegalStateException("GitHub returned redirect without Location header")
                conn.disconnect()
                val redirectUrl = URL(location)
                require(redirectUrl.protocol.equals("https", ignoreCase = true)) {
                    "Refused non-HTTPS redirect from GitHub archive endpoint"
                }
                (redirectUrl.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 20_000
                    readTimeout = 60_000
                    setRequestProperty("User-Agent", "PatchForge-IDE/1.0")
                }
            } else {
                conn
            }

            try {
                val finalCode = downloadConn.responseCode
                if (finalCode !in 200..299) {
                    val hint = when (finalCode) {
                        404 -> "Repository or branch not found (or private repo needs PAT)"
                        401, 403 -> "Authentication required or rate-limited (configure PAT in Build Studio)"
                        else -> "GitHub returned HTTP $finalCode"
                    }
                    throw IllegalStateException(hint)
                }

                val extractedCount = BufferedInputStream(downloadConn.inputStream).use { stream ->
                    ZipWorkspaceManager.extractZipToDirectory(stream, destDir)
                }
                if (extractedCount == 0) {
                    destDir.deleteRecursively()
                    throw IllegalStateException("Repository archive contained no extractable files")
                }

                GitHubRepoImportResult(
                    workspaceDir = destDir,
                    repoFullName = parsed.fullName,
                    branch = parsed.branch,
                    extractedFileCount = extractedCount
                )
            } finally {
                downloadConn.disconnect()
            }
        } catch (e: Exception) {
            if (destDir.exists()) destDir.deleteRecursively()
            throw e
        }
    }
}
