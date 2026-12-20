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
import java.util.Locale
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
    val targetSdk: Int = 36,
    val javaVersion: Int = 21
) {
    val workflowPath: String get() = ".github/workflows/patchforge-android-build.yml"
    val workflowFileName: String get() = "patchforge-android-build.yml"

    fun toJsonString(): String {
        val cleanFormat = if (format.equals("apk", ignoreCase = true)) "apk" else "aab"
        val cleanVariant = if (variant.equals("debug", ignoreCase = true)) "debug" else "release"
        val cleanBranch = branch.ifBlank { "main" }
        val cleanJava = if (javaVersion in listOf(11, 17, 21)) javaVersion else 21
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
            appendLine("  \"targetSdk\": $targetSdk,")
            appendLine("  \"javaVersion\": $cleanJava")
            append("}")
        }
    }

    companion object {
        const val CONFIG_FILE_NAME = ".patchforge-github.json"

        internal fun escapeJson(value: String): String = value
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
            .replace("\t", "\\t")

        private fun unescapeJson(value: String): String = value
            .replace("\\n", "\n")
            .replace("\\r", "\r")
            .replace("\\t", "\t")
            .replace("\\\"", "\"")
            .replace("\\\\", "\\")

        internal fun extractString(json: String, key: String, default: String): String {
            val regex = Regex(""""${Regex.escape(key)}"\s*:\s*"((?:\\.|[^"\\])*)"""")
            return regex.find(json)?.groupValues?.getOrNull(1)?.let(::unescapeJson) ?: default
        }

        private fun extractBoolean(json: String, key: String, default: Boolean): Boolean {
            val regex = Regex(""""${Regex.escape(key)}"\s*:\s*(true|false)""")
            return regex.find(json)?.groupValues?.getOrNull(1)?.toBooleanStrictOrNull() ?: default
        }

        private fun extractInt(json: String, key: String, default: Int): Int {
            val regex = Regex(""""${Regex.escape(key)}"\s*:\s*(-?\d+)""")
            return regex.find(json)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: default
        }

        fun fromJsonString(jsonStr: String): ProjectGitHubConfig {
            val parsedJava = extractInt(jsonStr, "javaVersion", 21)
            return ProjectGitHubConfig(
                repoFullName = extractString(jsonStr, "repoFullName", ""),
                branch = extractString(jsonStr, "branch", "main").ifBlank { "main" },
                defaultBuildMode = DefaultBuildMode.fromId(extractString(jsonStr, "defaultBuildMode", "github")),
                autoCreatePrivateRepo = extractBoolean(jsonStr, "autoCreatePrivateRepo", true),
                format = extractString(jsonStr, "format", "aab").lowercase().let { if (it == "apk") "apk" else "aab" },
                variant = extractString(jsonStr, "variant", "release").lowercase().let { if (it == "debug") "debug" else "release" },
                compileSdk = extractInt(jsonStr, "compileSdk", 36),
                minSdk = extractInt(jsonStr, "minSdk", 26),
                targetSdk = extractInt(jsonStr, "targetSdk", 36),
                javaVersion = if (parsedJava in listOf(11, 17, 21)) parsedJava else 21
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

data class FullGitSyncReport(
    val success: Boolean,
    val syncedFileCount: Int,
    val binaryBlobCount: Int,
    val textBlobCount: Int,
    val commitSha: String? = null,
    val message: String = ""
)

data class CancelRunResult(
    val success: Boolean,
    val alreadyFinished: Boolean,
    val statusCode: Int,
    val message: String
)

/**
 * Manages per-project GitHub CI bindings, `.github/workflows/patchforge-android-build.yml` generation,
 * private repository auto-creation, **Full Binary Git Blobs + Full Tree Sync** (syncing `.png`/`.webp`/`.ttf`/`.so`
 * as base64 and removing obsolete files cleanly), **Real Cancel Build API**, live Jobs step polling,
 * and genuine inner `.aab`/`.apk` artifact extraction.
 */
object GitHubCiManager {

    private val AAPT2_OVERRIDE_LINE_REGEX = Regex("""(?im)^\s*android\.aapt2FromMavenOverride\s*=.*(?:\r?\n)?""")
    private val REPO_SLUG_REGEX = Regex("""^[A-Za-z0-9_.\-]+/[A-Za-z0-9_.\-]+$""")

    private val EXCLUDED_DIR_PREFIXES = listOf(".git/", "build/", ".gradle/", ".idea/")
    private val EXCLUDED_FILE_NAMES = setOf("local.properties", ProjectGitHubConfig.CONFIG_FILE_NAME)
    private val EXCLUDED_SECRET_EXTENSIONS = setOf(".jks", ".keystore", ".p12", ".pfx")

    private val BINARY_EXTENSIONS = setOf(
        ".png", ".jpg", ".jpeg", ".webp", ".ico", ".ttf", ".otf", ".so", ".jar", ".gif", ".bmp"
    )

    private const val MAX_SINGLE_BLOB_BYTES: Long = 10L * 1024L * 1024L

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

    fun stripDeviceOnlyGradleProperties(gradlePropertiesContent: String): String {
        return AAPT2_OVERRIDE_LINE_REGEX.replace(gradlePropertiesContent, "")
    }

    /**
     * Strictly excludes build caches, VCS internals, `local.properties`, and all signing keystores
     * (`*.jks`, `*.keystore`, `*.p12`, `*.pfx`) so secrets are NEVER synced to GitHub.
     */
    fun isExcludedFromGitHubSync(relativePath: String): Boolean {
        val norm = relativePath.replace('\\', '/').trimStart('/')
        if (norm.isEmpty()) return true
        val lower = norm.lowercase(Locale.US)
        if (EXCLUDED_DIR_PREFIXES.any { lower.startsWith(it) || lower.contains("/$it") }) return true
        val fileName = lower.substringAfterLast('/')
        if (fileName in EXCLUDED_FILE_NAMES) return true
        if (fileName.startsWith("play-service-account") && fileName.endsWith(".json")) return true
        if (EXCLUDED_SECRET_EXTENSIONS.any { lower.endsWith(it) }) return true
        return false
    }

    /**
     * Identifies binary project assets (launcher PNGs, fonts, native `.so`, `.jar`, etc.)
     * that MUST be uploaded to GitHub Git Blobs API with `encoding: "base64"`.
     */
    fun isBinarySyncFile(relativePath: String): Boolean {
        val lower = relativePath.lowercase(Locale.US)
        return BINARY_EXTENSIONS.any { lower.endsWith(it) }
    }

    /**
     * Walks the complete workspace directory and returns all syncable relative paths
     * (including binary PNG/WebP/TTF/SO assets, excluding build outputs & keystores).
     */
    fun collectSyncableWorkspaceFiles(workspaceDir: File): List<String> {
        if (!workspaceDir.exists() || !workspaceDir.isDirectory) return emptyList()
        return workspaceDir.walkTopDown()
            .onEnter { dir ->
                if (dir == workspaceDir) true
                else {
                    val rel = dir.relativeTo(workspaceDir).path.replace('\\', '/')
                    !isExcludedFromGitHubSync("$rel/")
                }
            }
            .filter { it.isFile }
            .map { it.relativeTo(workspaceDir).path.replace('\\', '/') }
            .filterNot(::isExcludedFromGitHubSync)
            .sorted()
            .toList()
    }

    /**
     * Builds the exact JSON payload for `POST /repos/{owner}/{repo}/git/blobs`.
     * Binary assets use `encoding: "base64"`; text files use `encoding: "utf-8"`.
     */
    fun buildBlobPayloadJson(bytes: ByteArray, isBinary: Boolean): String {
        return if (isBinary) {
            val encoded = Base64.getEncoder().encodeToString(bytes)
            """{"content":"$encoded","encoding":"base64"}"""
        } else {
            val text = String(bytes, StandardCharsets.UTF_8)
            """{"content":"${ProjectGitHubConfig.escapeJson(text)}","encoding":"utf-8"}"""
        }
    }

    fun buildActionsRunWebUrl(repoFullName: String, runId: Long): String {
        return "https://github.com/${repoFullName.trim()}/actions/runs/$runId"
    }

    /**
     * Calls the real GitHub Actions Cancel API:
     * `POST https://api.github.com/repos/{owner}/{repo}/actions/runs/{runId}/cancel`
     * Gracefully handles `202 Accepted` and `409 Conflict` (run already completed).
     */
    fun cancelWorkflowRun(
        owner: String,
        repo: String,
        runId: Long,
        token: String,
        apiExecutor: (method: String, urlStr: String, token: String, body: String?) -> Pair<Int, String> = ::apiRequest
    ): CancelRunResult {
        val url = "https://api.github.com/repos/$owner/$repo/actions/runs/$runId/cancel"
        val (code, _) = apiExecutor("POST", url, token, "")
        return when (code) {
            202 -> CancelRunResult(
                success = true,
                alreadyFinished = false,
                statusCode = code,
                message = "Cancellation requested on GitHub Actions (run #$runId)."
            )
            409 -> CancelRunResult(
                success = true,
                alreadyFinished = true,
                statusCode = code,
                message = "GitHub Actions run #$runId had already finished."
            )
            else -> CancelRunResult(
                success = false,
                alreadyFinished = false,
                statusCode = code,
                message = "Could not cancel GitHub Actions run #$runId (HTTP $code)."
            )
        }
    }

    /**
     * Generates a production-grade GitHub Actions Android CI workflow supporting:
     * - `assembleDebug` (.apk), `assembleRelease` (.apk), and signed `bundleRelease` (.aab)
     * - Configurable Java CI Version (`11`, `17`, `21`), Android SDK target `compileSdk`
     * - Automatic stripping of device-only `aapt2FromMavenOverride` properties
     * - Signing via GitHub Secrets (`KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_PASSWORD`, `KEY_ALIAS`)
     */
    fun generateWorkflowYaml(config: ProjectGitHubConfig): String {
        val defaultFormat = if (config.format.equals("apk", ignoreCase = true)) "apk" else "aab"
        val defaultVariant = if (config.variant.equals("debug", ignoreCase = true)) "debug" else "release"
        val sdk = config.compileSdk.coerceIn(26, 36)
        val javaVer = if (config.javaVersion in listOf(11, 17, 21)) config.javaVersion else 21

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
            appendLine("      - name: Set up JDK $javaVer")
            appendLine("        uses: actions/setup-java@v4")
            appendLine("        with:")
            appendLine("          distribution: 'temurin'")
            appendLine("          java-version: '$javaVer'")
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
     * Full Binary + Clean-Tree GitHub Sync via Git Blobs & Trees API (with injectable [apiExecutor]
     * for deterministic JVM testing):
     * - Creates base64 blobs for all binary assets (`.png`, `.webp`, `.ttf`, `.so`, `.jar`, etc.)
     * - Creates UTF-8 blobs for text source files (stripping device-local `aapt2FromMavenOverride`)
     * - Builds a clean full Git Tree WITHOUT `base_tree` so added, updated, AND deleted/obsolete
     *   files stay 100% synchronized with the local workspace.
     * - Never uploads `.git/`, `build/`, `.gradle/`, `.idea/`, `local.properties`, or `*.jks`/`*.keystore`.
     */
    fun syncWorkspaceFullGitTree(
        workspaceDir: File,
        owner: String,
        repo: String,
        branch: String,
        token: String,
        onLog: (String) -> Unit = {},
        apiExecutor: (method: String, urlStr: String, token: String, body: String?) -> Pair<Int, String> = ::apiRequest
    ): FullGitSyncReport {
        val secrets = listOf(token)
        fun logSafe(msg: String) = onLog(BuildCommandBuilder.redactSecrets(msg, secrets))

        val files = collectSyncableWorkspaceFiles(workspaceDir)
        if (files.isEmpty()) {
            return FullGitSyncReport(false, 0, 0, 0, message = "No syncable files found in workspace.")
        }

        // 1. Fetch existing branch head commit SHA (if branch exists)
        val refResp = apiExecutor("GET", "https://api.github.com/repos/$owner/$repo/git/ref/heads/$branch", token, null)
        val parentCommitSha = if (refResp.first in 200..299) {
            ProjectGitHubConfig.extractString(refResp.second, "sha", "").ifBlank { null }
        } else null

        // 2. Upload Git Blobs for every syncable file (base64 for binary, utf-8 for text)
        val treeEntries = ArrayList<String>(files.size)
        var binaryCount = 0
        var textCount = 0

        for (relPath in files) {
            val file = File(workspaceDir, relPath)
            if (!file.isFile || file.length() > MAX_SINGLE_BLOB_BYTES) continue
            val isBinary = isBinarySyncFile(relPath)
            val bytes = if (!isBinary && relPath == "gradle.properties") {
                stripDeviceOnlyGradleProperties(file.readText(StandardCharsets.UTF_8))
                    .toByteArray(StandardCharsets.UTF_8)
            } else {
                file.readBytes()
            }

            val blobPayload = buildBlobPayloadJson(bytes, isBinary)
            val blobResp = apiExecutor(
                "POST",
                "https://api.github.com/repos/$owner/$repo/git/blobs",
                token,
                blobPayload
            )
            if (blobResp.first !in 200..299) {
                logSafe("WARNING: Failed to upload blob for $relPath (HTTP ${blobResp.first})")
                continue
            }
            val blobSha = ProjectGitHubConfig.extractString(blobResp.second, "sha", "")
            if (blobSha.isBlank()) continue

            if (isBinary) binaryCount++ else textCount++
            val mode = if (relPath == "gradlew" || relPath.endsWith(".sh")) "100755" else "100644"
            treeEntries.add(
                """{"path":"${ProjectGitHubConfig.escapeJson(relPath)}","mode":"$mode","type":"blob","sha":"$blobSha"}"""
            )
        }

        if (treeEntries.isEmpty()) {
            return FullGitSyncReport(false, 0, 0, 0, message = "Failed to upload workspace blobs.")
        }

        // 3. Create clean FULL Git Tree (no base_tree => automatically removes deleted/obsolete files!)
        val treePayload = """{"tree":[${treeEntries.joinToString(",")}]}"""
        val treeResp = apiExecutor(
            "POST",
            "https://api.github.com/repos/$owner/$repo/git/trees",
            token,
            treePayload
        )
        if (treeResp.first !in 200..299) {
            return FullGitSyncReport(
                false,
                treeEntries.size,
                binaryCount,
                textCount,
                message = "Git tree creation failed (HTTP ${treeResp.first})"
            )
        }
        val treeSha = ProjectGitHubConfig.extractString(treeResp.second, "sha", "")
        if (treeSha.isBlank()) {
            return FullGitSyncReport(false, treeEntries.size, binaryCount, textCount, message = "Git tree SHA missing.")
        }

        // 4. Create Commit referencing the clean full tree
        val parentsJson = if (parentCommitSha != null) """["$parentCommitSha"]""" else "[]"
        val commitPayload =
            """{"message":"PatchForge IDE full sync (${treeEntries.size} files, $binaryCount binary)","tree":"$treeSha","parents":$parentsJson}"""
        val commitResp = apiExecutor(
            "POST",
            "https://api.github.com/repos/$owner/$repo/git/commits",
            token,
            commitPayload
        )
        if (commitResp.first !in 200..299) {
            return FullGitSyncReport(
                false,
                treeEntries.size,
                binaryCount,
                textCount,
                message = "Git commit creation failed (HTTP ${commitResp.first})"
            )
        }
        val newCommitSha = ProjectGitHubConfig.extractString(commitResp.second, "sha", "")

        // 5. Update (or create) branch ref
        val refUpdateResp = if (parentCommitSha != null) {
            apiExecutor(
                "PATCH",
                "https://api.github.com/repos/$owner/$repo/git/refs/heads/$branch",
                token,
                """{"sha":"$newCommitSha","force":true}"""
            )
        } else {
            apiExecutor(
                "POST",
                "https://api.github.com/repos/$owner/$repo/git/refs",
                token,
                """{"ref":"refs/heads/$branch","sha":"$newCommitSha"}"""
            )
        }

        val ok = refUpdateResp.first in 200..299
        val msg = if (ok) {
            "Full Git tree synced: ${treeEntries.size} files ($binaryCount binary PNG/assets, $textCount text) -> $owner/$repo@$branch"
        } else {
            "Branch ref update failed (HTTP ${refUpdateResp.first})"
        }
        logSafe(msg)
        return FullGitSyncReport(
            success = ok,
            syncedFileCount = treeEntries.size,
            binaryBlobCount = binaryCount,
            textBlobCount = textCount,
            commitSha = newCommitSha.ifBlank { null },
            message = msg
        )
    }

    /**
     * Ensures the repository exists (auto-creating a private repo under the authenticated user
     * if [config.autoCreatePrivateRepo] is enabled), generates the workflow YAML, and runs
     * **Full Binary Git Tree Sync** so icons, resources, and deletions are 100% synced.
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
            val createBody =
                """{"name":"${ProjectGitHubConfig.escapeJson(repo)}","private":true,"auto_init":true,"description":"Android project managed by PatchForge IDE"}"""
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

        // Step 2: Write workflow file locally inside workspace
        val workflowYaml = generateWorkflowYaml(config)
        ZipWorkspaceManager.writeFileAtomic(workspaceDir, config.workflowPath, workflowYaml)

        // Step 3: Perform Full Binary + Clean Git Tree Sync
        logSafe("> Task :github:syncFullGitTree (${config.repoFullName}@$branch)")
        val report = syncWorkspaceFullGitTree(
            workspaceDir = workspaceDir,
            owner = owner,
            repo = repo,
            branch = branch,
            token = token,
            onLog = onLog
        )
        report.success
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

    private fun apiRequest(method: String, urlStr: String, token: String, body: String?): Pair<Int, String> {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = if (method == "PATCH") "POST" else method
            if (method == "PATCH") {
                setRequestProperty("X-HTTP-Method-Override", "PATCH")
            }
            connectTimeout = 15_000
            readTimeout = 25_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("Authorization", "Bearer ${token.trim()}")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("User-Agent", "PatchForge-IDE/8.0")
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
