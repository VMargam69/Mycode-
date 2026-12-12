package com.example.patchforge.plugin.github

import com.example.patchforge.github.GitHubCiManager
import com.example.patchforge.plugin.BuildPlugin
import com.example.patchforge.plugin.BuildPluginRegistry
import com.example.patchforge.plugin.BuildPluginResult
import com.example.patchforge.plugin.BuildType
import com.example.patchforge.plugin.local.BuildCommandBuilder
import com.example.patchforge.plugin.local.BuildSessionBus
import com.example.patchforge.plugin.local.ElfAlignmentChecker
import com.example.patchforge.plugin.toolchain.ToolchainManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import kotlin.coroutines.coroutineContext

/**
 * Lightweight GitHub Actions Cloud Builder Plugin (Fallback) using standard `HttpURLConnection`.
 * Triggers `workflow_dispatch`, polls live run status into the shared Build Console, and
 * downloads the finished `.aab` / `.apk` artifact directly into app-private storage.
 */
class GitHubActionsBuildPlugin(
    private val configProvider: () -> GitHubActionsConfig,
    private val tokenProvider: suspend () -> String?,
    private val artifactsOutputDir: File
) : BuildPlugin {

    override val id: String = BuildPluginRegistry.GITHUB_ACTIONS_ID
    override val name: String = "GitHub Actions Cloud Builder (Fallback)"
    override val description: String =
        "Triggers remote GitHub Actions workflows using your encrypted PAT and downloads finished .aab/.apk artifacts."
    override val badge: String = "STAGE 4 • CLOUD"

    override val isInstalled: Boolean
        get() {
            val cfg = configProvider()
            return cfg.repoFullName.contains("/") && cfg.workflowFile.isNotBlank() && cfg.hasTokenSaved
        }

    override suspend fun executeBuild(
        projectDir: File,
        buildType: BuildType,
        onLog: (String) -> Unit
    ): BuildPluginResult = withContext(Dispatchers.IO) {
        val cfg = configProvider()
        val token = tokenProvider()?.trim()
        val secrets = listOfNotNull(token)

        fun logSafe(msg: String) {
            onLog(BuildCommandBuilder.redactSecrets(msg, secrets))
        }

        if (!REPO_REGEX.matches(cfg.repoFullName)) {
            val err = "Invalid repository format. Expected 'owner/repo'."
            logSafe("e: $err")
            return@withContext BuildPluginResult(success = false, summaryMessage = err)
        }
        if (!WORKFLOW_REGEX.matches(cfg.workflowFile)) {
            val err = "Invalid workflow filename. Expected e.g. 'build-release-aab.yml'."
            logSafe("e: $err")
            return@withContext BuildPluginResult(success = false, summaryMessage = err)
        }
        if (token.isNullOrBlank()) {
            val err = "GitHub Personal Access Token (PAT) is not configured."
            logSafe("e: $err")
            return@withContext BuildPluginResult(success = false, summaryMessage = err)
        }

        val (owner, repo) = cfg.repoFullName.split("/")
        val branch = cfg.branch.ifBlank { "main" }
        val workflow = cfg.workflowFile

        logSafe("> Task :github:dispatchWorkflow (${cfg.repoFullName} @ $branch — $workflow)")
        val dispatchUrl = "https://api.github.com/repos/$owner/$repo/actions/workflows/$workflow/dispatches"
        val payload = JSONObject().apply {
            put("ref", branch)
            put("inputs", JSONObject().apply {
                put("build_type", buildType.name.lowercase())
            })
        }.toString()

        val dispatchResp = httpRequest("POST", dispatchUrl, token, payload)
        if (dispatchResp.first !in 200..299) {
            val err = "Workflow dispatch failed (HTTP ${dispatchResp.first}): ${dispatchResp.second.take(200)}"
            logSafe("e: $err")
            return@withContext BuildPluginResult(success = false, summaryMessage = err)
        }

        logSafe("Workflow dispatched successfully. Waiting for GitHub Actions run to appear…")
        delay(3_000L)

        // Poll latest workflow run up to 90 attempts (~7.5 min max)
        var runId: Long? = null
        var conclusion: String? = null
        val runsUrl = "https://api.github.com/repos/$owner/$repo/actions/workflows/$workflow/runs?branch=$branch&per_page=1"

        for (attempt in 1..90) {
            if (!coroutineContext.isActive) {
                return@withContext BuildPluginResult(success = false, summaryMessage = "Cloud build polling cancelled")
            }
            val runsResp = httpRequest("GET", runsUrl, token, null)
            if (runsResp.first == 200) {
                val root = JSONObject(runsResp.second)
                val runs = root.optJSONArray("workflow_runs")
                if (runs != null && runs.length() > 0) {
                    val latest = runs.getJSONObject(0)
                    runId = latest.getLong("id")
                    BuildSessionBus.updateActiveGitHubRun(cfg.repoFullName, runId)
                    val status = latest.optString("status", "unknown")
                    conclusion = latest.optString("conclusion", "").ifBlank { null }
                    val stepProg = GitHubCiManager.pollRunStepProgress(owner, repo, runId, token)
                    if (stepProg != null) {
                        BuildSessionBus.updateStepProgress(
                            stepCurrent = stepProg.completedSteps,
                            stepTotal = stepProg.totalSteps,
                            stageLabel = "Step ${stepProg.completedSteps}/${stepProg.totalSteps}: ${stepProg.activeStepName}"
                        )
                        logSafe("> Task :github:step ${stepProg.completedSteps}/${stepProg.totalSteps}: ${stepProg.activeStepName} ($status)")
                    } else {
                        logSafe("> Task :github:pollRun #$runId — status=$status${conclusion?.let { " ($it)" } ?: ""}")
                    }
                    if (status == "completed" || BuildSessionBus.state.value.isCancelling) break
                }
            } else {
                logSafe("WARNING: Poll returned HTTP ${runsResp.first}")
            }
            if (BuildSessionBus.state.value.isCancelling) {
                return@withContext BuildPluginResult(success = false, summaryMessage = "GitHub Actions build cancelled")
            }
            delay(5_000L)
        }

        if (runId == null || conclusion != "success") {
            val err = "GitHub Actions run #${runId ?: "?"} finished with conclusion=${conclusion ?: "timeout"}"
            logSafe("BUILD FAILED — $err")
            return@withContext BuildPluginResult(success = false, summaryMessage = err)
        }

        // Download finished artifact ZIP
        logSafe("> Task :github:downloadArtifact (run #$runId)")
        val artifactsUrl = "https://api.github.com/repos/$owner/$repo/actions/runs/$runId/artifacts"
        val artResp = httpRequest("GET", artifactsUrl, token, null)
        if (artResp.first != 200) {
            val err = "Run succeeded, but listing artifacts failed (HTTP ${artResp.first})"
            logSafe("WARNING: $err")
            return@withContext BuildPluginResult(success = true, summaryMessage = err)
        }

        val artifacts = JSONObject(artResp.second).optJSONArray("artifacts")
        if (artifacts == null || artifacts.length() == 0) {
            val msg = "BUILD SUCCESSFUL on GitHub Actions (run #$runId), no downloadable artifacts uploaded."
            logSafe(msg)
            return@withContext BuildPluginResult(success = true, summaryMessage = msg)
        }

        val chosen = artifacts.getJSONObject(0)
        val artName = chosen.optString("name", "build_artifact").replace(Regex("[^A-Za-z0-9._-]"), "_")
        val downloadUrl = chosen.getString("archive_download_url")
        artifactsOutputDir.mkdirs()
        val outZipFile = File(artifactsOutputDir, "${artName}_run_${runId}.zip")

        val downloaded = downloadArtifactFile(downloadUrl, token, outZipFile)
        if (!downloaded) {
            val err = "Run succeeded, but artifact download failed."
            logSafe("WARNING: $err")
            return@withContext BuildPluginResult(success = true, summaryMessage = err)
        }

        // Automatically extract the real inner .aab or .apk from GitHub Actions wrapper ZIP
        val preferredFormat = if (buildType == BuildType.RELEASE_AAB) "aab" else "apk"
        val extracted = GitHubCiManager.extractRealArtifactFromZip(
            artifactZipFile = outZipFile,
            outputDir = File(artifactsOutputDir, "run_$runId"),
            preferredFormat = preferredFormat
        )
        val finalArtifact = extracted.artifactFile
        if (extracted.wasExtractedFromWrapperZip) {
            logSafe("Extracted real artifact ${finalArtifact.name} from GitHub wrapper ZIP")
            outZipFile.delete()
        }

        val elfReport = ElfAlignmentChecker.inspectArchive(finalArtifact)
        logSafe("SUCCESS: Ready ${finalArtifact.name} (${ToolchainManager.formatBytes(finalArtifact.length())})")
        BuildPluginResult(
            success = true,
            outputArtifactPath = finalArtifact.absolutePath,
            outputArtifactSizeBytes = finalArtifact.length(),
            elf16KbAligned = if (elfReport.checkedLibraries.isNotEmpty()) elfReport.isCompliant16Kb else null,
            summaryMessage = "Ready ${finalArtifact.name} (${ToolchainManager.formatBytes(finalArtifact.length())})"
        )
    }

    private fun httpRequest(method: String, urlStr: String, token: String, body: String?): Pair<Int, String> {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15_000
            readTimeout = 20_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("User-Agent", "PatchForge-IDE/1.0")
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }
        return try {
            if (body != null) {
                conn.outputStream.use { it.write(body.toByteArray(StandardCharsets.UTF_8)) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }.orEmpty()
            code to text
        } finally {
            conn.disconnect()
        }
    }

    private fun downloadArtifactFile(urlStr: String, token: String, destFile: File): Boolean {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 20_000
            readTimeout = 60_000
            instanceFollowRedirects = false // GitHub redirects to signed Azure Blob URL (do not leak Bearer header!)
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("User-Agent", "PatchForge-IDE/1.0")
        }
        return try {
            val code = conn.responseCode
            val streamConn = if (code in 300..399) {
                val redirectUrl = conn.getHeaderField("Location") ?: return false
                conn.disconnect()
                (URL(redirectUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 20_000
                    readTimeout = 60_000
                }
            } else {
                conn
            }
            try {
                if (streamConn.responseCode !in 200..299) return false
                streamConn.inputStream.use { input ->
                    FileOutputStream(destFile).use { fos ->
                        input.copyTo(fos)
                    }
                }
                true
            } finally {
                streamConn.disconnect()
            }
        } catch (_: Exception) {
            false
        }
    }

    companion object {
        private val REPO_REGEX = Regex("""^[A-Za-z0-9_.\-]+/[A-Za-z0-9_.\-]+$""")
        private val WORKFLOW_REGEX = Regex("""^[A-Za-z0-9_.\-]+\.(?:ya?ml)$""")
    }
}
