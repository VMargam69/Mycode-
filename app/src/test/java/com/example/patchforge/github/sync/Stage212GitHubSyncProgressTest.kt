package com.example.patchforge.github.sync

import com.example.patchforge.guide.GuideLanguage
import com.example.patchforge.ui.i18n.IdeStrKey
import com.example.patchforge.ui.i18n.IdeUiStrings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.text.Normalizer

class Stage212GitHubSyncProgressTest {

    private val rawEmojiRegex = Regex("[\\u2600-\\u27BF\\u23F0-\\u23FA\\uFE0F]|[\\uD83C-\\uD83E][\\uDC00-\\uDFFF]")
    private val odiaUnicodeRegex = Regex("[\\u0B00-\\u0B7F]")

    private fun newTempDir(prefix: String): File =
        Files.createTempDirectory(prefix).toFile().also { it.deleteOnExit() }

    @Test
    fun checkSyncStatus_reportsMonotonicProgressEndingAtOne() {
        val dir = newTempDir("stage212_check_progress")
        try {
            val mainFile = File(dir, "src/Main.kt").apply {
                parentFile?.mkdirs()
                writeText("fun main() = println(\"hello\")\n", StandardCharsets.UTF_8)
            }
            val sha = GitBlobShaCalculator.compute(mainFile.readBytes())
            val binding = GitHubSyncBinding(
                workspaceId = "ws_212",
                owner = "alice",
                repo = "codeforge",
                branch = "main",
                lastSyncedCommitSha = "head_1",
                lastSyncedTreeSha = "tree_1",
                lastSyncedFileShas = mapOf("src/Main.kt" to sha)
            )
            val executor: GitHubAtomicSyncClient.ApiExecutor = { method, url, _, _ ->
                when {
                    method == "GET" && url.endsWith("/git/refs/heads/main") ->
                        200 to """{"object":{"sha":"head_1"}}"""
                    method == "GET" && url.endsWith("/git/commits/head_1") ->
                        200 to """{"tree":{"sha":"tree_1"}}"""
                    method == "GET" && url.contains("/git/trees/tree_1?recursive=1") ->
                        200 to """{"tree":[{"path":"src/Main.kt","type":"blob","sha":"$sha"}]}"""
                    else -> 404 to """{"message":"Not Found"}"""
                }
            }

            val progressEvents = mutableListOf<Pair<String, Float>>()
            val result = GitHubAtomicSyncClient.checkSyncStatus(
                token = "tok",
                binding = binding,
                workspaceDir = dir,
                apiExecutor = executor,
                onProgress = { label, fraction ->
                    progressEvents.add(label to fraction)
                }
            )

            assertEquals(GitHubSyncStatus.IN_SYNC, result.status)
            assertEquals(4, progressEvents.size)
            assertEquals(1.0f, progressEvents.last().second, 0.0001f)
            assertTrue(progressEvents.all { it.first.isNotBlank() })
            for (i in 1 until progressEvents.size) {
                assertTrue(
                    "Expected strictly increasing progress, got ${progressEvents.map { it.second }}",
                    progressEvents[i].second > progressEvents[i - 1].second
                )
            }
            assertEquals(listOf(0.15f, 0.50f, 0.80f, 1.00f), progressEvents.map { it.second })
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun pushChangesAtomically_emitsAllFourPhasesInExactOrderOnSuccess() {
        val dir = newTempDir("stage212_push_phases")
        try {
            val f1 = File(dir, "app/FileOne.kt").apply {
                parentFile?.mkdirs()
                writeText("val one = 1\n", StandardCharsets.UTF_8)
            }
            val f2 = File(dir, "app/FileTwo.kt").apply {
                parentFile?.mkdirs()
                writeText("val two = 2\n", StandardCharsets.UTF_8)
            }
            val sha1 = GitBlobShaCalculator.compute(f1.readBytes())
            val sha2 = GitBlobShaCalculator.compute(f2.readBytes())

            val binding = GitHubSyncBinding(
                workspaceId = "ws_push_212",
                owner = "alice",
                repo = "codeforge",
                branch = "main",
                lastSyncedCommitSha = "head_10",
                lastSyncedTreeSha = "tree_10",
                lastSyncedFileShas = emptyMap()
            )
            val changes = listOf(
                GitHubSyncFileChange("app/FileOne.kt", GitHubSyncChangeType.ADDED, localSha = sha1, selected = true),
                GitHubSyncFileChange("app/FileTwo.kt", GitHubSyncChangeType.ADDED, localSha = sha2, selected = true)
            )
            var blobCounter = 0
            val executor: GitHubAtomicSyncClient.ApiExecutor = { method, url, _, _ ->
                when {
                    method == "GET" && url.endsWith("/git/refs/heads/main") ->
                        200 to """{"object":{"sha":"head_10"}}"""
                    method == "GET" && url.endsWith("/git/commits/head_10") ->
                        200 to """{"tree":{"sha":"tree_10"}}"""
                    method == "POST" && url.endsWith("/git/blobs") -> {
                        blobCounter++
                        201 to """{"sha":"blob_$blobCounter"}"""
                    }
                    method == "POST" && url.endsWith("/git/trees") ->
                        201 to """{"sha":"tree_11"}"""
                    method == "POST" && url.endsWith("/git/commits") ->
                        201 to """{"sha":"commit_11"}"""
                    method == "PATCH" && url.endsWith("/git/refs/heads/main") ->
                        200 to """{"object":{"sha":"commit_11"}}"""
                    else -> 500 to """{"message":"Unexpected $method $url"}"""
                }
            }

            val stageEvents = mutableListOf<Triple<GitHubPushPhase, String, Float>>()
            val result = GitHubAtomicSyncClient.pushChangesAtomically(
                token = "tok",
                binding = binding,
                workspaceDir = dir,
                selectedChanges = changes,
                commitMessage = "Stage 21.2 test",
                apiExecutor = executor,
                onStageChanged = { phase, detail, fraction ->
                    stageEvents.add(Triple(phase, detail, fraction))
                }
            )

            assertTrue(result is GitHubAtomicPushResult.Success)
            val distinctOrderedPhases = stageEvents.map { it.first }.distinct()
            assertEquals(
                listOf(
                    GitHubPushPhase.FETCHING_REMOTE_FILES,
                    GitHubPushPhase.PREPARING_FILES_FOR_COMMIT,
                    GitHubPushPhase.UPLOADING_CHANGES,
                    GitHubPushPhase.SUCCESSFULLY_PUSHED
                ),
                distinctOrderedPhases
            )
            val prepEvents = stageEvents.filter { it.first == GitHubPushPhase.PREPARING_FILES_FOR_COMMIT }
            assertEquals(2, prepEvents.size)
            assertTrue(prepEvents[0].second.contains("1/2"))
            assertTrue(prepEvents[1].second.contains("2/2"))
            assertTrue(prepEvents.all { it.third in 0.25f..0.72f })
            assertEquals(1.0f, stageEvents.last().third, 0.0001f)
            assertEquals(GitHubPushPhase.SUCCESSFULLY_PUSHED, stageEvents.last().first)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun pushChangesAtomically_neverEmitsSuccessPhaseOnConflictOrHttpError() {
        val dir = newTempDir("stage212_push_fail")
        try {
            val f1 = File(dir, "app/Main.kt").apply {
                parentFile?.mkdirs()
                writeText("fun main() {}\n", StandardCharsets.UTF_8)
            }
            val sha1 = GitBlobShaCalculator.compute(f1.readBytes())
            val binding = GitHubSyncBinding(
                workspaceId = "ws_fail_212",
                owner = "alice",
                repo = "codeforge",
                branch = "main",
                lastSyncedCommitSha = "head_1",
                lastSyncedTreeSha = "tree_1"
            )
            val changes = listOf(
                GitHubSyncFileChange("app/Main.kt", GitHubSyncChangeType.MODIFIED, localSha = sha1, selected = true)
            )

            // 1. Non-fast-forward conflict (HTTP 422 on PATCH ref)
            val conflictPhases = mutableListOf<GitHubPushPhase>()
            val conflictRes = GitHubAtomicSyncClient.pushChangesAtomically(
                token = "tok",
                binding = binding,
                workspaceDir = dir,
                selectedChanges = changes,
                commitMessage = "Should fail with 422",
                apiExecutor = { method, url, _, _ ->
                    when {
                        method == "GET" && url.endsWith("/git/refs/heads/main") ->
                            200 to """{"object":{"sha":"head_1"}}"""
                        method == "GET" && url.endsWith("/git/commits/head_1") ->
                            200 to """{"tree":{"sha":"tree_1"}}"""
                        method == "POST" && url.endsWith("/git/blobs") ->
                            201 to """{"sha":"$sha1"}"""
                        method == "POST" && url.endsWith("/git/trees") ->
                            201 to """{"sha":"tree_2"}"""
                        method == "POST" && url.endsWith("/git/commits") ->
                            201 to """{"sha":"commit_2"}"""
                        method == "PATCH" && url.endsWith("/git/refs/heads/main") ->
                            422 to """{"message":"Update is not a fast forward"}"""
                        else -> 500 to """{"message":"Error"}"""
                    }
                },
                onStageChanged = { phase, _, _ -> conflictPhases.add(phase) }
            )
            assertTrue(conflictRes is GitHubAtomicPushResult.Conflict)
            assertFalse(conflictPhases.contains(GitHubPushPhase.SUCCESSFULLY_PUSHED))

            // 2. HTTP 500 error during commit creation
            val errorPhases = mutableListOf<GitHubPushPhase>()
            val errorRes = GitHubAtomicSyncClient.pushChangesAtomically(
                token = "tok",
                binding = binding,
                workspaceDir = dir,
                selectedChanges = changes,
                commitMessage = "Should fail with 500",
                apiExecutor = { method, url, _, _ ->
                    when {
                        method == "GET" && url.endsWith("/git/refs/heads/main") ->
                            200 to """{"object":{"sha":"head_1"}}"""
                        method == "GET" && url.endsWith("/git/commits/head_1") ->
                            200 to """{"tree":{"sha":"tree_1"}}"""
                        method == "POST" && url.endsWith("/git/blobs") ->
                            201 to """{"sha":"$sha1"}"""
                        method == "POST" && url.endsWith("/git/trees") ->
                            201 to """{"sha":"tree_2"}"""
                        method == "POST" && url.endsWith("/git/commits") ->
                            500 to """{"message":"Internal Server Error"}"""
                        else -> 500 to """{"message":"Error"}"""
                    }
                },
                onStageChanged = { phase, _, _ -> errorPhases.add(phase) }
            )
            assertTrue(errorRes is GitHubAtomicPushResult.Error)
            assertFalse(errorPhases.contains(GitHubPushPhase.SUCCESSFULLY_PUSHED))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun stage212LocalizationKeys_areNonBlankNfcNormalizedAndZeroEmoji() {
        val keys = listOf(
            IdeStrKey.GH_SYNC_LOADING_DIFFERENCES,
            IdeStrKey.GH_SYNC_PUSHING_HEADER,
            IdeStrKey.GH_SYNC_STAGE_FETCHING_REMOTE,
            IdeStrKey.GH_SYNC_STAGE_PREPARING_COMMIT,
            IdeStrKey.GH_SYNC_STAGE_UPLOADING,
            IdeStrKey.GH_SYNC_STAGE_PUSHED_MERGED
        )
        for (key in keys) {
            val en = IdeUiStrings.text(key, GuideLanguage.ENGLISH)
            val odia = IdeUiStrings.text(key, GuideLanguage.ODIA)
            assertTrue("English text blank for $key", en.isNotBlank())
            assertTrue("Odia text blank for $key", odia.isNotBlank())
            assertTrue("Odia script missing for $key: $odia", odiaUnicodeRegex.containsMatchIn(odia))
            assertEquals("Odia text not NFC for $key", Normalizer.normalize(odia, Normalizer.Form.NFC), odia)
            assertFalse("Raw emoji in English $key", rawEmojiRegex.containsMatchIn(en))
            assertFalse("Raw emoji in Odia $key", rawEmojiRegex.containsMatchIn(odia))
        }
    }
}
