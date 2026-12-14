package com.example.patchforge.github.sync

import com.example.patchforge.search.CommandPaletteMatcher
import com.example.patchforge.search.IdeCommandId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.util.Base64

class GitHubAtomicSyncTest {

    private fun newTempDir(prefix: String): File =
        Files.createTempDirectory(prefix).toFile().also { it.deleteOnExit() }

    @Test
    fun gitBlobShaCalculator_matchesExactGitHashObjectVectorAndOdiaUtf8NfcZwj() {
        // Standard `printf "hello\n" | git hash-object --stdin` vector
        val sha = GitBlobShaCalculator.compute("hello\n".toByteArray(StandardCharsets.UTF_8))
        assertEquals("ce013625030ba8dba906f756967f9e9ca394464a", sha)

        // Odia UTF-8 NFC + ZWJ/ZWNJ stability check
        val odia = "ଓଡ଼ିଆ କୋଡ୍\u200Dଫୋର୍ଜ\u200C ସିଙ୍କ୍\n"
        val odiaSha1 = GitBlobShaCalculator.computeForText(odia)
        val odiaSha2 = GitBlobShaCalculator.compute(odia.toByteArray(StandardCharsets.UTF_8))
        assertEquals(40, odiaSha1.length)
        assertEquals(odiaSha1, odiaSha2)
        assertFalse(GitBlobShaCalculator.isLikelyBinary(odia.toByteArray(StandardCharsets.UTF_8)))
        assertTrue(GitBlobShaCalculator.isLikelyBinary(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x00, 0x01)))
    }

    @Test
    fun ignoreFilter_blocksBuildKeystoreGitAndCustomGitIgnoreRules() {
        val filter = GitSyncIgnoreFilter.fromGitIgnoreContent(
            """
            # Custom ignores
            *.log
            secrets/
            dist/*.map
            """.trimIndent()
        )
        // Always-ignored paths
        assertTrue(filter.isIgnored(".git/config"))
        assertTrue(filter.isIgnored("app/build/outputs/apk/app-debug.apk"))
        assertTrue(filter.isIgnored(".gradle/8.7/cache.bin"))
        assertTrue(filter.isIgnored(".idea/workspace.xml"))
        assertTrue(filter.isIgnored("release.apk"))
        assertTrue(filter.isIgnored("playstore.aab"))
        assertTrue(filter.isIgnored("signing/upload.jks"))
        assertTrue(filter.isIgnored("debug.keystore"))
        assertTrue(filter.isIgnored("local.properties"))

        // Custom .gitignore rules
        assertTrue(filter.isIgnored("debug.log"))
        assertTrue(filter.isIgnored("secrets/api.txt"))
        assertTrue(filter.isIgnored("dist/bundle.map"))

        // Normal source files MUST NOT be ignored
        assertFalse(filter.isIgnored("src/MainActivity.kt"))
        assertFalse(filter.isIgnored("README.md"))
        assertFalse(filter.isIgnored("app/src/main/res/values/strings.xml"))
    }

    @Test
    fun diffEngine_computesExactAddedRemovedCountsHunksAndBinaryFlag() {
        val remote = """
            package demo

            fun greet(): String {
                return "Hello"
            }
        """.trimIndent()
        val local = """
            package demo

            fun greet(name: String): String {
                return "Namaskar ${'$'}name"
            }
        """.trimIndent()

        val diff = GitHubSyncDiffEngine.computeDiff(remote, local)
        assertFalse(diff.isBinary)
        assertEquals(2, diff.addedCount)
        assertEquals(2, diff.removedCount)
        assertTrue(diff.hunks.isNotEmpty())
        assertTrue(diff.allLines.any { it.kind == DiffLineKind.REMOVED && it.text.contains("return \"Hello\"") })
        assertTrue(diff.allLines.any { it.kind == DiffLineKind.ADDED && it.text.contains("Namaskar") })

        val binDiff = GitHubSyncDiffEngine.computeDiff(null, null, isBinary = true)
        assertTrue(binDiff.isBinary)
        assertEquals(0, binDiff.addedCount)
        assertEquals(0, binDiff.removedCount)
    }

    @Test
    fun buildAtomicTreePayload_emitsShaNullAndStrictlyOmitsContentForDeletes() {
        val payload = GitHubAtomicSyncClient.buildAtomicTreePayload(
            baseTreeSha = "base_tree_111",
            uploadedBlobsByPath = mapOf(
                "src/New.kt" to "blob_sha_new",
                "src/Edited.kt" to "blob_sha_edited"
            ),
            deletedPaths = listOf("src/OldDeleted.kt")
        )
        assertTrue(payload.contains("\"base_tree\":\"base_tree_111\""))
        assertTrue(payload.contains("\"path\":\"src/Edited.kt\",\"mode\":\"100644\",\"type\":\"blob\",\"sha\":\"blob_sha_edited\""))
        assertTrue(payload.contains("\"path\":\"src/New.kt\",\"mode\":\"100644\",\"type\":\"blob\",\"sha\":\"blob_sha_new\""))
        assertTrue(payload.contains("\"path\":\"src/OldDeleted.kt\",\"mode\":\"100644\",\"type\":\"blob\",\"sha\":null}"))
        assertFalse("Deleted tree entries must NOT include content field", payload.contains("\"content\""))
    }

    @Test
    fun checkSyncStatus_detectsInSyncAheadBehindAndDivergedStates() {
        val dir = newTempDir("sync_status_test")
        try {
            val mainFile = File(dir, "src/Main.kt").apply {
                parentFile?.mkdirs()
                writeText("fun main() = println(\"v1\")\n", StandardCharsets.UTF_8)
            }
            val shaV1 = GitBlobShaCalculator.compute(mainFile.readBytes())

            fun stubExecutor(headSha: String, remoteFiles: Map<String, String>): GitHubAtomicSyncClient.ApiExecutor =
                { method, url, _, _ ->
                    when {
                        method == "GET" && url.endsWith("/git/refs/heads/main") ->
                            200 to """{"object":{"sha":"$headSha"}}"""
                        method == "GET" && url.endsWith("/git/commits/$headSha") ->
                            200 to """{"tree":{"sha":"tree_$headSha"}}"""
                        method == "GET" && url.contains("/git/trees/tree_$headSha?recursive=1") -> {
                            val entries = remoteFiles.entries.joinToString(",") { (p, s) ->
                                """{"path":"$p","type":"blob","sha":"$s"}"""
                            }
                            200 to """{"tree":[$entries]}"""
                        }
                        else -> 404 to """{"message":"Not Found"}"""
                    }
                }

            val baseBinding = GitHubSyncBinding(
                workspaceId = "ws_1",
                owner = "alice",
                repo = "demo",
                branch = "main",
                lastSyncedCommitSha = "commit_1",
                lastSyncedTreeSha = "tree_commit_1",
                lastSyncedFileShas = mapOf("src/Main.kt" to shaV1)
            )

            // 1. IN_SYNC
            val inSync = GitHubAtomicSyncClient.checkSyncStatus(
                token = "tok",
                binding = baseBinding,
                workspaceDir = dir,
                apiExecutor = stubExecutor("commit_1", mapOf("src/Main.kt" to shaV1))
            )
            assertEquals(GitHubSyncStatus.IN_SYNC, inSync.status)
            assertTrue(inSync.changes.isEmpty())

            // 2. AHEAD_READY_TO_PUSH (Added + Modified + Deleted)
            mainFile.writeText("fun main() = println(\"v2\")\n", StandardCharsets.UTF_8)
            File(dir, "src/Extra.kt").writeText("val x = 1\n", StandardCharsets.UTF_8)
            val ahead = GitHubAtomicSyncClient.checkSyncStatus(
                token = "tok",
                binding = baseBinding,
                workspaceDir = dir,
                apiExecutor = stubExecutor(
                    "commit_1",
                    mapOf("src/Main.kt" to shaV1, "src/Removed.kt" to "remote_removed_sha")
                )
            )
            assertEquals(GitHubSyncStatus.AHEAD_READY_TO_PUSH, ahead.status)
            assertEquals(3, ahead.changes.size)
            assertTrue(ahead.changes.any { it.relativePath == "src/Extra.kt" && it.changeType == GitHubSyncChangeType.ADDED })
            assertTrue(ahead.changes.any { it.relativePath == "src/Main.kt" && it.changeType == GitHubSyncChangeType.MODIFIED })
            assertTrue(ahead.changes.any { it.relativePath == "src/Removed.kt" && it.changeType == GitHubSyncChangeType.DELETED })

            // 3. BEHIND_REMOTE_NEWER (local unchanged vs base, remote moved to commit_2)
            mainFile.writeText("fun main() = println(\"v1\")\n", StandardCharsets.UTF_8)
            File(dir, "src/Extra.kt").delete()
            val behind = GitHubAtomicSyncClient.checkSyncStatus(
                token = "tok",
                binding = baseBinding,
                workspaceDir = dir,
                apiExecutor = stubExecutor("commit_2", mapOf("src/Main.kt" to "remote_sha_v2"))
            )
            assertEquals(GitHubSyncStatus.BEHIND_REMOTE_NEWER, behind.status)
            assertTrue(behind.changes.isEmpty())

            // 4. DIVERGED_CONFLICT (both remote moved and local edited)
            mainFile.writeText("fun main() = println(\"local_edit\")\n", StandardCharsets.UTF_8)
            val diverged = GitHubAtomicSyncClient.checkSyncStatus(
                token = "tok",
                binding = baseBinding,
                workspaceDir = dir,
                apiExecutor = stubExecutor("commit_2", mapOf("src/Main.kt" to "remote_sha_v2"))
            )
            assertEquals(GitHubSyncStatus.DIVERGED_CONFLICT, diverged.status)
            assertEquals(1, diverged.changes.size)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun pushChangesAtomically_executesSingleCommitWithForceFalseAndHandlesConflict422() {
        val dir = newTempDir("atomic_push_test")
        try {
            val fileA = File(dir, "app/Main.kt").apply {
                parentFile?.mkdirs()
                writeText("fun main() {}\n", StandardCharsets.UTF_8)
            }
            val shaA = GitBlobShaCalculator.compute(fileA.readBytes())

            val binding = GitHubSyncBinding(
                workspaceId = "ws_atomic",
                owner = "alice",
                repo = "codeforge-demo",
                branch = "main",
                lastSyncedCommitSha = "head_100",
                lastSyncedTreeSha = "tree_100",
                lastSyncedFileShas = mapOf("app/Old.kt" to "old_sha")
            )
            val changes = listOf(
                GitHubSyncFileChange("app/Main.kt", GitHubSyncChangeType.ADDED, localSha = shaA, selected = true),
                GitHubSyncFileChange("app/Old.kt", GitHubSyncChangeType.DELETED, remoteSha = "old_sha", selected = true)
            )

            val calls = mutableListOf<Triple<String, String, String?>>()
            val successExecutor: GitHubAtomicSyncClient.ApiExecutor = { method, url, _, body ->
                calls.add(Triple(method, url, body))
                when {
                    method == "GET" && url.endsWith("/git/refs/heads/main") ->
                        200 to """{"object":{"sha":"head_100"}}"""
                    method == "GET" && url.endsWith("/git/commits/head_100") ->
                        200 to """{"tree":{"sha":"tree_100"}}"""
                    method == "POST" && url.endsWith("/git/blobs") ->
                        201 to """{"sha":"$shaA"}"""
                    method == "POST" && url.endsWith("/git/trees") ->
                        201 to """{"sha":"tree_101"}"""
                    method == "POST" && url.endsWith("/git/commits") ->
                        201 to """{"sha":"commit_101"}"""
                    method == "PATCH" && url.endsWith("/git/refs/heads/main") ->
                        200 to """{"object":{"sha":"commit_101"}}"""
                    else -> 500 to """{"message":"Unexpected $method $url"}"""
                }
            }

            val result = GitHubAtomicSyncClient.pushChangesAtomically(
                token = "secret_tok",
                binding = binding,
                workspaceDir = dir,
                selectedChanges = changes,
                commitMessage = "Atomic update",
                apiExecutor = successExecutor
            )
            assertTrue(result is GitHubAtomicPushResult.Success)
            val ok = result as GitHubAtomicPushResult.Success
            assertEquals("commit_101", ok.newCommitSha)
            assertEquals(2, ok.pushedCount)
            assertEquals("commit_101", ok.updatedBinding.lastSyncedCommitSha)
            assertEquals(shaA, ok.updatedBinding.lastSyncedFileShas["app/Main.kt"])
            assertNull(ok.updatedBinding.lastSyncedFileShas["app/Old.kt"])

            // Verify atomic sequence & force:false invariant
            val treeCall = calls.first { it.first == "POST" && it.second.endsWith("/git/trees") }
            assertTrue(treeCall.third.orEmpty().contains("\"path\":\"app/Old.kt\",\"mode\":\"100644\",\"type\":\"blob\",\"sha\":null}"))
            assertFalse(treeCall.third.orEmpty().contains("\"content\""))

            val refPatchCall = calls.first { it.first == "PATCH" && it.second.endsWith("/git/refs/heads/main") }
            assertEquals("""{"sha":"commit_101","force":false}""", refPatchCall.third)

            // Verify HTTP 422 non-fast-forward conflict returns Conflict cleanly (never force-pushes)
            val conflictExecutor: GitHubAtomicSyncClient.ApiExecutor = { method, url, token, body ->
                if (method == "PATCH" && url.endsWith("/git/refs/heads/main")) {
                    422 to """{"message":"Update is not a fast forward"}"""
                } else {
                    successExecutor(method, url, token, body)
                }
            }
            val conflictRes = GitHubAtomicSyncClient.pushChangesAtomically(
                token = "secret_tok",
                binding = binding,
                workspaceDir = dir,
                selectedChanges = changes,
                commitMessage = "Should conflict",
                apiExecutor = conflictExecutor
            )
            assertTrue(conflictRes is GitHubAtomicPushResult.Conflict)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun pullLatestChanges_writesSafeRemoteFilesAndRejectsPathTraversal() {
        val dir = newTempDir("safe_pull_test")
        try {
            val binding = GitHubSyncBinding(
                workspaceId = "ws_pull",
                owner = "alice",
                repo = "demo",
                branch = "main",
                lastSyncedCommitSha = "c1"
            )

            // 1. Path traversal attack MUST be rejected before writing anything
            val maliciousExecutor: GitHubAtomicSyncClient.ApiExecutor = { method, url, _, _ ->
                when {
                    method == "GET" && url.endsWith("/git/refs/heads/main") ->
                        200 to """{"object":{"sha":"c2"}}"""
                    method == "GET" && url.endsWith("/git/commits/c2") ->
                        200 to """{"tree":{"sha":"t2"}}"""
                    method == "GET" && url.contains("/git/trees/t2?recursive=1") ->
                        200 to """{"tree":[{"path":"../escape.txt","type":"blob","sha":"badsha"}]}"""
                    else -> 404 to "{}"
                }
            }
            val rejected = GitHubAtomicSyncClient.pullLatestChanges(
                token = "tok",
                binding = binding,
                workspaceDir = dir,
                apiExecutor = maliciousExecutor
            )
            assertTrue(rejected is GitHubPullResult.SecurityRejected)
            assertEquals("../escape.txt", (rejected as GitHubPullResult.SecurityRejected).rejectedPath)
            assertFalse(File(dir.parentFile, "escape.txt").exists())

            // 2. Valid pull writes decoded UTF-8 Odia/Kotlin file safely inside workspaceDir
            val remoteText = "// ଓଡ଼ିଆ comment\nfun ok() = true\n"
            val remoteBytes = remoteText.toByteArray(StandardCharsets.UTF_8)
            val remoteSha = GitBlobShaCalculator.compute(remoteBytes)
            val b64 = Base64.getEncoder().encodeToString(remoteBytes)

            val validExecutor: GitHubAtomicSyncClient.ApiExecutor = { method, url, _, _ ->
                when {
                    method == "GET" && url.endsWith("/git/refs/heads/main") ->
                        200 to """{"object":{"sha":"c3"}}"""
                    method == "GET" && url.endsWith("/git/commits/c3") ->
                        200 to """{"tree":{"sha":"t3"}}"""
                    method == "GET" && url.contains("/git/trees/t3?recursive=1") ->
                        200 to """{"tree":[{"path":"src/Safe.kt","type":"blob","sha":"$remoteSha"}]}"""
                    method == "GET" && url.endsWith("/git/blobs/$remoteSha") ->
                        200 to """{"encoding":"base64","content":"$b64"}"""
                    else -> 404 to "{}"
                }
            }
            val pulled = GitHubAtomicSyncClient.pullLatestChanges(
                token = "tok",
                binding = binding,
                workspaceDir = dir,
                apiExecutor = validExecutor
            )
            assertTrue(pulled is GitHubPullResult.Success)
            val ok = pulled as GitHubPullResult.Success
            assertEquals(listOf("src/Safe.kt"), ok.updatedPaths)
            assertEquals("c3", ok.newHeadCommitSha)
            assertEquals(remoteText, File(dir, "src/Safe.kt").readText(StandardCharsets.UTF_8))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun bindingStore_persistsRoundTripWithoutSecretsAndCommandPaletteMatchesSyncActions() {
        val dir = newTempDir("binding_store_test")
        try {
            val store = GitHubSyncBindingStore(dir)
            val binding = GitHubSyncBinding(
                workspaceId = "my_app",
                owner = "babul",
                repo = "codeforge-app",
                branch = "main",
                lastSyncedCommitSha = "abc1234",
                lastSyncedTreeSha = "tree5678",
                lastSyncedTimestampMs = 1730000000000L,
                lastSyncedFileShas = mapOf("README.md" to "sha1", "app/Main.kt" to "sha2")
            )
            store.save(binding)
            val loaded = store.load("my_app")
            assertNotNull(loaded)
            assertEquals(binding, loaded)

            // Ensure serialized JSON contains zero secret/token fields
            val rawJson = GitHubSyncBindingStore.toJson(binding)
            assertFalse(rawJson.contains("token", ignoreCase = true))
            assertFalse(rawJson.contains("password", ignoreCase = true))

            assertTrue(store.delete("my_app"))
            assertNull(store.load("my_app"))
        } finally {
            dir.deleteRecursively()
        }

        // Command Palette Stage 18 commands
        assertTrue(CommandPaletteMatcher.matchCommands("> GitHub Sync & Push").any { it.id == IdeCommandId.GITHUB_SYNC_PANEL })
        assertTrue(CommandPaletteMatcher.matchCommands("> Push Changes to GitHub").any { it.id == IdeCommandId.GITHUB_PUSH_CHANGES })
        assertTrue(CommandPaletteMatcher.matchCommands("> Check GitHub Sync Status").any { it.id == IdeCommandId.GITHUB_CHECK_SYNC_STATUS })
    }
}
