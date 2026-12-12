package com.example.patchforge.github.live

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubLiveContentsClientTest {

    @Test
    fun `base64 encode and decode preserves UTF-8 NFC and Odia ZWJ and ZWNJ bytes`() {
        val odiaCode = "// ଓଡ଼ିଆ ସ୍କ୍ରିପ୍ଟ — କ୍ଷ + ର୍ + \u200D + \u200C + ଡ଼ି\nval title = \"ପଞ୍ଚାଙ୍ଗ ଡାଟା\""
        val encoded = GitHubLiveContentsClient.encodeUtf8ToBase64(odiaCode)
        // Simulate GitHub API's 60-char newline-chunked Base64 response
        val chunked = encoded.chunked(60).joinToString("\n") + "\n"
        val decoded = GitHubLiveContentsClient.decodeBase64ToUtf8(chunked)

        assertEquals(odiaCode, decoded)
        assertTrue(decoded.contains("\u200D"))
        assertTrue(decoded.contains("\u200C"))
    }

    @Test
    fun `commitFileContent returns Success on 200 and Conflict on 409 without silent overwrite`() {
        var sentPayload = ""
        val ok = GitHubLiveContentsClient.commitFileContent(
            owner = "VMargam69",
            repo = "Mycode-",
            path = "app/src/Main.kt",
            branch = "main",
            contentText = "fun main() { println(\"ଓଡ଼ିଆ\") }",
            existingSha = "old_sha_111",
            commitMessage = "Update Main.kt",
            token = "test_token",
            apiExecutor = { method, url, _, body ->
                assertEquals("PUT", method)
                assertTrue(url.endsWith("/repos/VMargam69/Mycode-/contents/app/src/Main.kt"))
                sentPayload = body.orEmpty()
                200 to """{"content":{"sha":"new_sha_222"},"commit":{"sha":"commit_abc999"}}"""
            }
        )

        assertTrue(ok is GitHubCommitResult.Success)
        assertEquals("new_sha_222", (ok as GitHubCommitResult.Success).newFileSha)
        assertEquals("commit_abc999", ok.commitSha)
        assertTrue(sentPayload.contains("\"sha\":\"old_sha_111\""))
        assertTrue(sentPayload.contains("\"branch\":\"main\""))

        val conflict = GitHubLiveContentsClient.commitFileContent(
            owner = "VMargam69",
            repo = "Mycode-",
            path = "app/src/Main.kt",
            branch = "main",
            contentText = "stale edit",
            existingSha = "stale_sha_000",
            commitMessage = "Stale save",
            token = "test_token",
            apiExecutor = { _, _, _, _ ->
                409 to """{"message":"app/src/Main.kt does not match stale_sha_000"}"""
            }
        )
        assertTrue(conflict is GitHubCommitResult.Conflict)
        assertTrue((conflict as GitHubCommitResult.Conflict).message.contains("409"))
    }

    @Test
    fun `createBranch, groupRepositoriesByOwner, and buildCommitMessage behave deterministically`() {
        val branchRes = GitHubLiveContentsClient.createBranch(
            owner = "VMargam69",
            repo = "Mycode-",
            newBranchName = "feature/stage9",
            baseBranchSha = "base_sha_777",
            token = "test_token",
            apiExecutor = { method, url, _, body ->
                assertEquals("POST", method)
                assertTrue(url.endsWith("/repos/VMargam69/Mycode-/git/refs"))
                assertTrue(body.orEmpty().contains("\"ref\":\"refs/heads/feature/stage9\""))
                assertTrue(body.orEmpty().contains("\"sha\":\"base_sha_777\""))
                201 to """{"ref":"refs/heads/feature/stage9","object":{"sha":"base_sha_777"}}"""
            }
        )
        assertTrue(branchRes.isSuccess)
        assertEquals("feature/stage9", branchRes.getOrThrow().name)

        val repos = listOf(
            GitHubRepoItem("VMargam69", "Mycode-", "VMargam69/Mycode-", "main", true),
            GitHubRepoItem("AcmeOrg", "PanchangApp", "AcmeOrg/PanchangApp", "main", false),
            GitHubRepoItem("VMargam69", "PatchForge", "VMargam69/PatchForge", "main", false)
        )
        val groupedAll = GitHubLiveContentsClient.groupRepositoriesByOwner(repos, "")
        assertEquals(listOf("AcmeOrg", "VMargam69"), groupedAll.keys.toList())
        assertEquals(2, groupedAll["VMargam69"]?.size)

        val groupedFiltered = GitHubLiveContentsClient.groupRepositoriesByOwner(repos, "mycode")
        assertEquals(1, groupedFiltered.size)
        assertEquals("Mycode-", groupedFiltered["VMargam69"]?.first()?.name)

        assertEquals(
            "Fix parser",
            GitHubLiveContentsClient.buildCommitMessage("Main.kt", "Fix parser", askForCommitMessage = true)
        )
        assertEquals(
            "Update Main.kt via PatchForge IDE",
            GitHubLiveContentsClient.buildCommitMessage("Main.kt", "Ignored custom", askForCommitMessage = false)
        )
    }
}
