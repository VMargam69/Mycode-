package com.example.patchforge.github

import com.example.patchforge.plugin.local.BuildCommandBuilder
import com.example.patchforge.workspace.ZipWorkspaceManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.zip.ZipInputStream

enum class DefaultBuildMode(val id: String, val label: String) {
    GITHUB("github", "GitHub Cloud CI"),
    LOCAL("local", "Local Offline ARM64");

    companion object {
        fun fromId(id: String?): DefaultBuildMode =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: LOCAL
    }
}

/**
 * Per-project GitHub & CI configuration persisted in `<workspace>/.patchforge-github.json`.
 */
data class ProjectGitHubConfig(
    val repoFullName: String = "",
    val branch: String = "main",
    val defaultBuildMode: DefaultBuildMode = DefaultBuildMode.GITHUB,
    val autoCreatePrivateRepo: Boolean = true,
    val format: String = "aab",       // "aab" or "apk"
    val variant: String = "release",  // "release" or "debug"
    val compileSdk: Int = 36,
    val minSdk: Int = 26,
    val targetSdk: Int = 36
) {
    val workflowPath: String get() = ".github/workflows/patchforge-android-build.yml"
    val workflowFileName: String get() = "patchforge-android-build.yml"

    fun toJsonString(): String {
        val cleanFormat = if (format.equals("apk", ignoreCase = true)) "apk" else "aab"
        val cleanVariant = if (variant.equals("debug", ignoreCase = true)) "debug" else "release"
        val cleanBranch = branch.ifBlank { "main" }
        return buildString {
            appendLine("{")
            appendLine("  \"repoFullName\": \"${escapeJson(repoFullName)}\",")
            appendLine("  \"branch\": \"${escapeJson(cleanBranch)}\",")
            appendLine("  \"defaultBuildMode\": \"${escapeJson(defaultBuildMode.id)}\",")
            appendLine("  \"autoCreatePrivateRepo\": $autoCreatePrivateRepo,")
            appendLine("  \"format\": \"$cleanFormat\",")
            appendLine("  \"variant\": \"$cleanVariant\",")
            appendLine("  \"compileSdk\": $compileSdk,")
            appendLine("  \"minSdk\": $minSdk,")
            appendLine("  \"targetSdk\": $targetSdk")
            append("}")
        }
    }

    companion object {
        const val CONFIG_FILE_NAME = ".patchforge-github.json"

        private fun escapeJson(value: String): String = value
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")

        private fun unescapeJson(value: String): String = value
            .replace("\\n", "\n")
            .replace("\\r", "\r")
            .replace("\\\"", "\"")
            .replace("\\\\", "\\")

        private fun extractString(json: String, key: String, default: String): String {
            val regex = Regex(""""$key"\s*:\s*"((?:\\.|[^"\\])*)"""")
            return regex.find(json)?.groupValues?.getOrNull(1)?.let(::unescapeJson) ?: default
        }

        private fun extractBoolean(json: String, key: String, default: Boolean): Boolean {
            val regex = Regex(""""$key"\s*:\s*(true|false)""")
            return regex.find(json)?.groupValues?.getOrNull(1)?.toBooleanStrictOrNull() ?: default
        }

        private fun extractInt(json: String, key: String, default: Int): Int {
            val regex = Regex(""""$key"\s*:\s*(-?\d+)""")
            return regex.find(json)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: default
        }

        fun fromJsonString(jsonStr: String): ProjectGitHubConfig {
            return ProjectGitHubConfig(
                repoFullName = extractString(jsonStr, "repoFullName", ""),
                branch = extractString(jsonStr, "branch", "main").ifBlank { "main" },
                defaultBuildMode = DefaultBuildMode.fromId(extractString(jsonStr, "defaultBuildMode", "github")),
                autoCreatePrivateRepo = extractBoolean(jsonStr, "autoCreatePrivateRepo", true),
                format = extractString(jsonStr, "format", "aab").lowercase().let { if (it == "apk") "apk" else "aab" },
                variant = extractString(jsonStr, "variant", "release").lowercase().let { if (it == "debug") "debug" else "release" },
                compileSdk = extractInt(jsonStr, "compileSdk", 36),
                minSdk = extractInt(jsonStr, "minSdk", 26),
                targetSdk = extractInt(jsonStr, "targetSdk", 36)
            )
        }
    }
}

data class GitHubStepProgress(
    val completedSteps: Int,
    val totalSteps: Int,
    val activeStepName: String
)

data class ExtractedArtifactResult(
    val artifactFile: File,
    val wasExtractedFromWrapperZip: Boolean
)

/**
 * Manages per-project GitHub CI bindings, `.github/workflows/patchforge-android-build.yml` generation,
 * private repository auto-creation, Contents API upload, live Jobs step polling, and genuine
 * inner `.aab`/`.apk` artifact extraction from GitHub Actions wrapper ZIPs.
 */
object GitHubCiManager {

    private val AAPT2_OVERRIDE_LINE_REGEX = Regex("""(?im)^\s*android\.aapt2FromMavenOverride\s*=.*(?:\r?\n)?""")
    private val REPO_SLUG_REGEX = Regex("""^[A-Za-z0-9_.\-]+/[A-Za-z0-9_.\-]+$""")

    fun loadProjectConfig(workspaceDir: File): ProjectGitHubConfig {
        val file = File(workspaceDir, ProjectGitHubConfig.CONFIG_FILE_NAME)
        if (!file.exists()) return ProjectGitHubConfig()
        return runCatching {
            ProjectGitHubConfig.fromJsonString(file.readText(StandardCharsets.UTF_8))
        }.getOrDefault(ProjectGitHubConfig())
    }

    fun saveProjectConfig(workspaceDir: File, config: ProjectGitHubConfig) {
        ZipWorkspaceManager.writeFileAtomic(
            rootDir = workspaceDir,
            relativePath = ProjectGitHubConfig.CONFIG_FILE_NAME,
            content = config.toJsonString()
        )
    }

    /**
     * Strips any device-local `android.aapt2FromMavenOverride=...` property so cloud Linux runners
     * use standard Maven x86_64 AAPT2 without failing.
     */
    fun stripDeviceOnlyGradleProperties(gradlePropertiesContent: String): String {
        return AAPT2_OVERRIDE_LINE_REGEX.replace(gradlePropertiesContent, "")
    }

    /**
     * Generates a production-grade GitHub Actions Android CI workflow supporting:
     * - `assembleDebug` (.apk), `assembleRelease` (.apk), and signed `bundleRelease` (.aab)
     * - JDK 17 (Temurin), Android SDK target `compileSdk`
     * - Automatic stripping of device-only `aapt2FromMavenOverride` properties
     * - Signing via GitHub Secrets (`KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_PASSWORD`, `KEY_ALIAS`)
     */
    fun generateWorkflowYaml(config: ProjectGitHubConfig): String {
        val defaultFormat = if (config.format.equals("apk", ignoreCase = true)) "apk" else "aab"
        val defaultVariant = if (config.variant.equals("debug", ignoreCase = true)) "debug" else "release"
        val sdk = config.compileSdk.coerceIn(26, 36)

        return buildString {
            appendLine("name: PatchForge Android CI Build")
            appendLine()
            appendLine("on:")
            appendLine("  workflow_dispatch:")
            appendLine("    inputs:")
            appendLine("      build_type:")
            appendLine("        description: 'Build target (debug_apk, release_apk, release_aab)'")
            appendLine("        required: false")
            appendLine("        default: '${defaultVariant}_${defaultFormat}'")
            appendLine("      format:")
            appendLine("        description: 'Output artifact format (aab or apk)'")
            appendLine("        required: false")
            appendLine("        default: '$defaultFormat'")
            appendLine("      variant:")
            appendLine("        description: 'Build variant (release or debug)'")
            appendLine("        required: false")
            appendLine("        default: '$defaultVariant'")
            appendLine()
            appendLine("jobs:")
            appendLine("  android-build:")
            appendLine("    runs-on: ubuntu-latest")
            appendLine("    steps:")
            appendLine("      - name: Checkout repository")
            appendLine("        uses: actions/checkout@v4")
            appendLine()
            appendLine("      - name: Set up JDK 17")
            appendLine("        uses: actions/setup-java@v4")
            appendLine("        with:")
            appendLine("          distribution: 'temurin'")
            appendLine("          java-version: '17'")
            appendLine("          cache: 'gradle'")
            appendLine()
            appendLine("      - name: Setup Android SDK (API $sdk)")
            appendLine("        uses: android-actions/setup-android@v3")
            appendLine("        with:")
            appendLine("          packages: 'platforms;android-$sdk build-tools;$sdk.0.0'")
            appendLine()
            appendLine("      - name: Sanitize device-only Gradle properties")
            appendLine("        run: |")
            appendLine("          if [ -f gradle.properties ]; then")
            appendLine("            sed -i '/android\\.aapt2FromMavenOverride/d' gradle.properties")
            appendLine("          fi")
            appendLine("          chmod +x ./gradlew || true")
            appendLine()
            appendLine("      - name: Decode release upload keystore")
            appendLine("        env:")
            appendLine("          KEYSTORE_BASE64: \${{ secrets.KEYSTORE_BASE64 }}")
            appendLine("        run: |")
            appendLine("          if [ -n \"\$KEYSTORE_BASE64\" ]; then")
            appendLine("            echo \"\$KEYSTORE_BASE64\" | base64 --decode > my-upload-key.jks")
            appendLine("          fi")
            appendLine()
            appendLine("      - name: Build Android Artifact")
            appendLine("        env:")
            appendLine("          KEYSTORE_PATH: \${{ github.workspace }}/my-upload-key.jks")
            appendLine("          STORE_PASSWORD: \${{ secrets.STORE_PASSWORD }}")
            appendLine("          KEY_PASSWORD: \${{ secrets.KEY_PASSWORD }}")
            appendLine("          KEY_ALIAS: \${{ secrets.KEY_ALIAS }}")
            appendLine("        run: |")
            appendLine("          BUILD_TYPE=\"\${{ github.event.inputs.build_type }}\"")
            appendLine("          if [ \"\$BUILD_TYPE\" = \"debug_apk\" ] || [ \"\${{ github.event.inputs.variant }}\" = \"debug\" ]; then")
            appendLine("            ./gradlew :app:assembleDebug --console=plain")
            appendLine("          elif [ \"\$BUILD_TYPE\" = \"release_apk\" ] || [ \"\${{ github.event.inputs.format }}\" = \"apk\" ]; then")
            appendLine("            ./gradlew :app:assembleRelease --console=plain")
            appendLine("          else")
            appendLine("            ./gradlew :app:bundleRelease --console=plain")
            appendLine("          fi")
            appendLine()
            appendLine("      - name: Upload built AAB / APK artifact")
            appendLine("        uses: actions/upload-artifact@v4")
            appendLine("        with:")
            appendLine("          name: patchforge-android-output")
            appendLine("          path: |")
            appendLine("            app/build/outputs/bundle/release/*.aab")
            appendLine("            app/build/outputs/apk/release/*.apk")
            appendLine("            app/build/outputs/apk/debug/*.apk")
            appendLine("          if-no-files-found: error")
        }
    }

    /**
     * Inspects a downloaded GitHub Actions artifact wrapper ZIP and extracts the genuine inner
     * `.aab` or `.apk` file with Zip-Slip protection so users never receive a zip-as-apk file.
     */
    fun extractRealArtifactFromZip(
        artifactZipFile: File,
        outputDir: File,
        preferredFormat: String = "aab"
    ): ExtractedArtifactResult {
        outputDir.mkdirs()
        val lowerName = artifactZipFile.name.lowercase()
        if (lowerName.endsWith(".aab") || lowerName.endsWith(".apk")) {
            return ExtractedArtifactResult(artifactZipFile, wasExtractedFromWrapperZip = false)
        }

        val extractedArtifacts = ArrayList<File>()
        val buf = ByteArray(16_384)
        ZipInputStream(FileInputStream(artifactZipFile)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val entryName = entry.name
                val entryLower = entryName.lowercase()
                if (!entry.isDirectory && (entryLower.endsWith(".aab") || entryLower.endsWith(".apk"))) {
                    val safeFlatName = entryName.replace('\\', '/').substringAfterLast('/')
                    val destFile = ZipWorkspaceManager.validateZipEntryDestination(outputDir, safeFlatName)
                    FileOutputStream(destFile).use { fos ->
                        var read = zis.read(buf)
                        while (read != -1) {
                            fos.write(buf, 0, read)
                            read = zis.read(buf)
                        }
                    }
                    extractedArtifacts.add(destFile)
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val preferredExt = if (preferredFormat.equals("apk", ignoreCase = true)) ".apk" else ".aab"
        val chosen = extractedArtifacts.firstOrNull { it.name.lowercase().endsWith(preferredExt) }
            ?: extractedArtifacts.firstOrNull()
            ?: return ExtractedArtifactResult(artifactZipFile, wasExtractedFromWrapperZip = false)

        return ExtractedArtifactResult(chosen, wasExtractedFromWrapperZip = true)
    }

    /**
     * Ensures the repository exists (auto-creating a private repo under the authenticated user
     * if [config.autoCreatePrivateRepo] is enabled), then uploads the auto-generated workflow YAML
     * and modified source files via GitHub Contents API.
     */
    suspend fun syncWorkspaceAndWorkflowToGitHub(
        workspaceDir: File,
        config: ProjectGitHubConfig,
        token: String,
        onLog: (String) -> Unit
    ): Boolean = withContext(Dispatchers.IO) {
        val secrets = listOf(token)
        fun logSafe(msg: String) = onLog(BuildCommandBuilder.redactSecrets(msg, secrets))

        if (!REPO_SLUG_REGEX.matches(config.repoFullName)) {
            logSafe("e: Invalid GitHub repository '${config.repoFullName}'. Expected 'owner/repo'.")
            return@withContext false
        }

        val (owner, repo) = config.repoFullName.split("/")
        val branch = config.branch.ifBlank { "main" }

        // Step 1: Check repository existence or auto-create private repo
        logSafe("> Task :github:verifyRepository (${config.repoFullName})")
        val checkResp = apiRequest("GET", "https://api.github.com/repos/$owner/$repo", token, null)
        if (checkResp.first == 404) {
            if (!config.autoCreatePrivateRepo) {
                logSafe("e: Repository '${config.repoFullName}' does not exist and Auto-Create Private Repo is OFF.")
                return@withContext false
            }
            logSafe("> Task :github:createPrivateRepo ($repo)")
            val createBody = JSONObject().apply {
                put("name", repo)
                put("private", true)
                put("auto_init", true)
                put("description", "Android project managed by PatchForge IDE")
            }.toString()
            val createResp = apiRequest("POST", "https://api.github.com/user/repos", token, createBody)
            if (createResp.first !in 200..299) {
                logSafe("e: Could not auto-create private repo (HTTP ${createResp.first}): ${createResp.second.take(180)}")
                return@withContext false
            }
            logSafe("Created private GitHub repository ${config.repoFullName}")
        } else if (checkResp.first !in 200..299) {
            logSafe("e: Repository access error (HTTP ${checkResp.first})")
            return@withContext false
        }

        // Step 2: Write workflow file locally inside workspace & sanitize gradle.properties for CI
        val workflowYaml = generateWorkflowYaml(config)
        ZipWorkspaceManager.writeFileAtomic(workspaceDir, config.workflowPath, workflowYaml)

        // Step 3: Push workflow + key workspace source files via GitHub Contents API
        val allFiles = ZipWorkspaceManager.listAllRelativeFilePaths(workspaceDir)
            .filterNot { it == ProjectGitHubConfig.CONFIG_FILE_NAME || it.endsWith(".jks") || it.endsWith(".keystore") }
            .take(60) // Bounded per sync to respect GitHub API rate limits cleanly

        var uploaded = 0
        for (relPath in allFiles) {
            val file = File(workspaceDir, relPath)
            if (!file.exists() || !file.isFile || file.length() > 1_048_576L) continue
            val bytes = if (relPath == "gradle.properties") {
                stripDeviceOnlyGradleProperties(file.readText(StandardCharsets.UTF_8))
                    .toByteArray(StandardCharsets.UTF_8)
            } else {
                file.readBytes()
            }
            val ok = upsertGitHubFileContent(owner, repo, branch, relPath, bytes, token)
            if (ok) uploaded++
        }

        logSafe("Synced $uploaded file(s) & workflow '${config.workflowPath}' to ${config.repoFullName}@$branch")
        uploaded > 0
    }

    /**
     * Queries GitHub Actions Jobs API to report live `Step X/Y: <step name>` progress.
     */
    fun pollRunStepProgress(
        owner: String,
        repo: String,
        runId: Long,
        token: String
    ): GitHubStepProgress? {
        val resp = apiRequest(
            method = "GET",
            urlStr = "https://api.github.com/repos/$owner/$repo/actions/runs/$runId/jobs",
            token = token,
            body = null
        )
        if (resp.first != 200) return null
        return runCatching {
            val jobs = JSONObject(resp.second).optJSONArray("jobs") ?: return null
            if (jobs.length() == 0) return null
            val job = jobs.getJSONObject(0)
            val steps = job.optJSONArray("steps") ?: return null
            val total = steps.length()
            if (total == 0) return null

            var completed = 0
            var activeName = job.optString("name", "Running workflow")
            for (i in 0 until total) {
                val st = steps.getJSONObject(i)
                val status = st.optString("status", "")
                val name = st.optString("name", "Step ${i + 1}")
                if (status == "completed") {
                    completed++
                } else if (status == "in_progress") {
                    activeName = name
                    break
                }
            }
            val currentStep = (completed + if (completed < total) 1 else 0).coerceAtMost(total)
            GitHubStepProgress(
                completedSteps = currentStep,
                totalSteps = total,
                activeStepName = activeName
            )
        }.getOrNull()
    }

    private fun upsertGitHubFileContent(
        owner: String,
        repo: String,
        branch: String,
        relPath: String,
        bytes: ByteArray,
        token: String
    ): Boolean {
        val apiUrl = "https://api.github.com/repos/$owner/$repo/contents/$relPath"
        val existingResp = apiRequest("GET", "$apiUrl?ref=$branch", token, null)
        val existingSha = if (existingResp.first == 200) {
            runCatching { JSONObject(existingResp.second).optString("sha", "").ifBlank { null } }.getOrNull()
        } else null

        val encoded = Base64.getEncoder().encodeToString(bytes)
        val body = JSONObject().apply {
            put("message", "PatchForge IDE sync: $relPath")
            put("content", encoded)
            put("branch", branch)
            if (existingSha != null) put("sha", existingSha)
        }.toString()

        val putResp = apiRequest("PUT", apiUrl, token, body)
        return putResp.first in 200..299
    }

    private fun apiRequest(method: String, urlStr: String, token: String, body: String?): Pair<Int, String> {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15_000
            readTimeout = 20_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("Authorization", "Bearer ${token.trim()}")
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
        } catch (e: Exception) {
            0 to (e.message ?: "Network error")
        } finally {
            conn.disconnect()
        }
    }
}
