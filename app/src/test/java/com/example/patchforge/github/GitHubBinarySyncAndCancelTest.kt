package com.example.patchforge.github

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.Base64

class GitHubBinarySyncAndCancelTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun syncsBinaryPngAsBase64StripsDeviceGradlePropsExcludesSecretsAndCreatesCleanFullTree() {
        val workspace = tempFolder.newFolder("sample_project")

        // Text source file
        val mainKt = File(workspace, "app/src/main/java/com/example/MainActivity.kt").apply {
            parentFile?.mkdirs()
            writeText("package com.example\nclass MainActivity\n", StandardCharsets.UTF_8)
        }
        assertTrue(mainKt.exists())

        // gradle.properties with device-only aapt2FromMavenOverride line
        File(workspace, "gradle.properties").writeText(
            "org.gradle.jvmargs=-Xmx2048m\nandroid.aapt2FromMavenOverride=/data/local/aapt2\nandroid.useAndroidX=true\n",
            StandardCharsets.UTF_8
        )

        // Binary PNG icon
        val pngBytes = byteArrayOf(
            0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
            0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52
        )
        val iconFile = File(workspace, "app/src/main/res/mipmap-xxxhdpi/ic_launcher.png").apply {
            parentFile?.mkdirs()
            writeBytes(pngBytes)
        }
        assertTrue(iconFile.exists())

        // Forbidden / excluded files that must NEVER be uploaded
        File(workspace, "local.properties").writeText("sdk.dir=/secret/sdk", StandardCharsets.UTF_8)
        File(workspace, "release.jks").writeBytes(byteArrayOf(1, 2, 3, 4))
        File(workspace, "app/my.keystore").writeBytes(byteArrayOf(5, 6, 7, 8))
        File(workspace, "build/tmp.txt").apply {
            parentFile?.mkdirs()
            writeText("build output", StandardCharsets.UTF_8)
        }

        val recordedCalls = ArrayList<Triple<String, String, String?>>()
        var blobCounter = 0
        val blobPayloadsBySha = LinkedHashMap<String, String>()

        val fakeExecutor: (String, String, String, String?) -> Pair<Int, String> = { method, url, _, body ->
            recordedCalls.add(Triple(method, url, body))
            when {
                method == "GET" && url.endsWith("/git/ref/heads/main") ->
                    200 to """{"object":{"sha":"parent_commit_sha_111"}}"""
                method == "POST" && url.endsWith("/git/blobs") -> {
                    val sha = "blob_sha_${++blobCounter}"
                    blobPayloadsBySha[sha] = body.orEmpty()
                    201 to """{"sha":"$sha"}"""
                }
                method == "POST" && url.endsWith("/git/trees") ->
                    201 to """{"sha":"clean_tree_sha_222"}"""
                method == "POST" && url.endsWith("/git/commits") ->
                    201 to """{"sha":"new_commit_sha_333"}"""
                method == "PATCH" && url.endsWith("/git/refs/heads/main") ->
                    200 to """{"ref":"refs/heads/main"}"""
                else -> 500 to """{"message":"unexpected call $method $url"}"""
            }
        }

        val report = GitHubCiManager.syncWorkspaceFullGitTree(
            workspaceDir = workspace,
            owner = "alice",
            repo = "my-android-app",
            branch = "main",
            token = "ghp_secret_test_token_12345",
            apiExecutor = fakeExecutor
        )

        assertTrue("Full git tree sync should succeed: ${report.message}", report.success)
        assertEquals(3, report.syncedFileCount)
        assertEquals(1, report.binaryBlobCount)
        assertEquals(2, report.textBlobCount)
        assertEquals("new_commit_sha_333", report.commitSha)

        // Verify PNG blob used base64 encoding with exact PNG bytes
        val expectedBase64 = Base64.getEncoder().encodeToString(pngBytes)
        val pngBlobPayload = blobPayloadsBySha.values.firstOrNull { it.contains(""""encoding":"base64"""") }
        assertTrue("Expected a base64 blob payload for PNG icon", pngBlobPayload != null)
        assertTrue(pngBlobPayload!!.contains(expectedBase64))

        // Verify gradle.properties had aapt2FromMavenOverride stripped
        val gradlePropsPayload = blobPayloadsBySha.values.firstOrNull { it.contains("org.gradle.jvmargs") }
        assertTrue("Expected gradle.properties blob payload", gradlePropsPayload != null)
        assertFalse(
            "Device-only aapt2FromMavenOverride must be stripped",
            gradlePropsPayload!!.contains("aapt2FromMavenOverride")
        )

        // Verify clean full tree payload has NO base_tree and excludes forbidden files
        val treeCall = recordedCalls.first { it.first == "POST" && it.second.endsWith("/git/trees") }
        val treeBody = treeCall.third.orEmpty()
        assertFalse("Full tree must NOT pass base_tree so obsolete files are removed", treeBody.contains("base_tree"))
        assertTrue(treeBody.contains("app/src/main/res/mipmap-xxxhdpi/ic_launcher.png"))
        assertTrue(treeBody.contains("app/src/main/java/com/example/MainActivity.kt"))
        assertTrue(treeBody.contains("gradle.properties"))
        assertFalse(treeBody.contains("local.properties"))
        assertFalse(treeBody.contains("release.jks"))
        assertFalse(treeBody.contains("my.keystore"))
        assertFalse(treeBody.contains("build/tmp.txt"))
    }

    @Test
    fun cancelsWorkflowRunViaRealApiAndHandles202And409Gracefully() {
        var capturedMethod = ""
        var capturedUrl = ""

        val accepted = GitHubCiManager.cancelWorkflowRun(
            owner = "alice",
            repo = "my-android-app",
            runId = 98765L,
            token = "ghp_test"
        ) { method, url, _, _ ->
            capturedMethod = method
            capturedUrl = url
            202 to ""
        }

        assertEquals("POST", capturedMethod)
        assertEquals("https://api.github.com/repos/alice/my-android-app/actions/runs/98765/cancel", capturedUrl)
        assertTrue(accepted.success)
        assertFalse(accepted.alreadyFinished)
        assertEquals(202, accepted.statusCode)

        val conflict = GitHubCiManager.cancelWorkflowRun(
            owner = "alice",
            repo = "my-android-app",
            runId = 98765L,
            token = "ghp_test"
        ) { _, _, _, _ -> 409 to """{"message":"Cannot cancel a workflow run that is completed."}""" }

        assertTrue(conflict.success)
        assertTrue(conflict.alreadyFinished)
        assertEquals(409, conflict.statusCode)

        val forbidden = GitHubCiManager.cancelWorkflowRun(
            owner = "alice",
            repo = "my-android-app",
            runId = 98765L,
            token = "ghp_test"
        ) { _, _, _, _ -> 403 to """{"message":"Resource not accessible"}""" }

        assertFalse(forbidden.success)
        assertFalse(forbidden.alreadyFinished)
        assertEquals(403, forbidden.statusCode)

        assertEquals(
            "https://github.com/alice/my-android-app/actions/runs/98765",
            GitHubCiManager.buildActionsRunWebUrl("alice/my-android-app", 98765L)
        )
    }
}
