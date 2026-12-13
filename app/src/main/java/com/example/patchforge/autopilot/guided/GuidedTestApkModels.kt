package com.example.patchforge.autopilot.guided

import androidx.compose.runtime.Immutable
import com.example.patchforge.guide.ErrorDiagnosticsFormatter
import com.example.patchforge.guide.ErrorSourceType
import com.example.patchforge.guide.GuideLanguage
import com.example.patchforge.guide.PlainErrorHint
import com.example.patchforge.plugin.local.BuildConsoleState
import java.text.Normalizer

enum class GuidedWizardStep(val stepNumber: Int, val shortLabelEn: String, val shortLabelOdia: String) {
    STEP_1_GITHUB_LOGIN(1, "Login", "ଲଗ୍‌ଇନ୍"),
    STEP_2_REPO_BINDING(2, "Repo", "ରେପୋ"),
    STEP_3_LIVE_BUILD(3, "Build", "ବିଲ୍ଡ"),
    STEP_4_INSTALL_RUN(4, "Install", "ଇନ୍‌ଷ୍ଟଲ୍");

    fun shortLabelFor(language: GuideLanguage): String = when (language) {
        GuideLanguage.ODIA -> shortLabelOdia
        GuideLanguage.ENGLISH -> shortLabelEn
        GuideLanguage.BILINGUAL -> "$shortLabelOdia / $shortLabelEn"
    }
}

enum class GuidedBuildStageId(
    val order: Int,
    val titleEn: String,
    val titleOdia: String,
    val detailEn: String,
    val detailOdia: String
) {
    SYNC_SOURCE_ICONS(
        order = 1,
        titleEn = "Syncing Source & Icons",
        titleOdia = "କୋଡ୍ ଓ ଆଇକନ୍ Sync",
        detailEn = "Uploading Kotlin, XML, PNG icons & build workflow to your private repo",
        detailOdia = "ଆପଣଙ୍କ Private Repo କୁ କୋଡ୍, PNG ଆଇକନ୍ ଓ ବିଲ୍ଡ ଫାଇଲ୍ ପଠାଯାଉଛି"
    ),
    GITHUB_ACTIONS_BUILD(
        order = 2,
        titleEn = "Building APK on GitHub Actions (~2–3 min)",
        titleOdia = "GitHub Actions ରେ APK ବିଲ୍ଡ (~୨-୩ ମିନିଟ୍)",
        detailEn = "Cloud server compiles Kotlin, Compose & C++ into app-debug.apk",
        detailOdia = "କ୍ଲାଉଡ୍ ସର୍ଭର୍ Kotlin, Compose ଓ C++ କମ୍ପାଇଲ୍ କରି APK ବନାଉଛି"
    ),
    DOWNLOAD_ARTIFACT(
        order = 3,
        titleEn = "Downloading Build Artifact",
        titleOdia = "APK ଡାଉନଲୋଡ୍",
        detailEn = "Fetching signed build artifact archive from GitHub Actions",
        detailOdia = "GitHub Actions ରୁ ତିଆରି ହୋଇଥିବା APK ଫାଇଲ୍ ଡାଉନଲୋଡ୍ ହେଉଛି"
    ),
    EXTRACT_APK(
        order = 4,
        titleEn = "Extracting Verified .apk",
        titleOdia = "APK Extract ଓ ଯାଞ୍ଚ",
        detailEn = "Unpacking and verifying app-debug.apk safely on your phone",
        detailOdia = "ଫୋନ୍‌ରେ app-debug.apk କୁ ସୁରକ୍ଷିତ ଭାବେ Extract ଓ ଯାଞ୍ଚ କରାଯାଉଛି"
    ),
    READY_TO_INSTALL(
        order = 5,
        titleEn = "Ready to Install on Phone",
        titleOdia = "ଇନ୍‌ଷ୍ଟଲ୍ ପାଇଁ ପ୍ରସ୍ତୁତ",
        detailEn = "Tap Install & Run APK to test your app immediately",
        detailOdia = "ତୁରନ୍ତ ଫୋନ୍‌ରେ ଟେଷ୍ଟ କରିବାକୁ 'Install & Run APK' ଦବାନ୍ତୁ"
    );

    fun displayTitle(language: GuideLanguage): String = when (language) {
        GuideLanguage.ODIA -> titleOdia
        GuideLanguage.ENGLISH -> titleEn
        GuideLanguage.BILINGUAL -> "$titleEn ($titleOdia)"
    }

    fun displayDetail(language: GuideLanguage): String = when (language) {
        GuideLanguage.ODIA -> detailOdia
        GuideLanguage.ENGLISH -> detailEn
        GuideLanguage.BILINGUAL -> "$detailOdia • $detailEn"
    }
}

enum class GuidedBuildStageStatus {
    PENDING,
    RUNNING,
    DONE,
    FAILED
}

@Immutable
data class GuidedBuildStageItem(
    val id: GuidedBuildStageId,
    val status: GuidedBuildStageStatus = GuidedBuildStageStatus.PENDING,
    val liveNote: String? = null
)

@Immutable
data class ExtractedBuildFailure(
    val rootErrorLines: List<String>,
    val plainHint: PlainErrorHint,
    val geminiCopyBundle: String
)

@Immutable
data class GuidedTestApkState(
    val currentStep: GuidedWizardStep = GuidedWizardStep.STEP_1_GITHUB_LOGIN,
    val suggestedRepoName: String = "codeforge-android-app",
    val githubUsername: String? = null,
    val isBoundToRepo: Boolean = false,
    val boundRepoFullName: String = "",
    val boundBranch: String = "main",
    val stages: List<GuidedBuildStageItem> = GuidedTestApkStateMachine.initialStages(),
    val liveJobStepLabel: String = "",
    val progressFraction: Float = 0f,
    val actionsRunUrl: String? = null,
    val readyApkPath: String? = null,
    val readyApkSizeBytes: Long = 0L,
    val extractedFailure: ExtractedBuildFailure? = null,
    val isRunning: Boolean = false,
    val isCancelling: Boolean = false,
    val isConnectingPat: Boolean = false,
    val statusHint: String? = null
)

/**
 * Pure-JVM deterministic state machine for Stage 15's Ultra-Easy 4-Step Guided
 * `1-Click Test APK` Wizard. Keeps ViewModel clean and 100% unit-testable.
 */
object GuidedTestApkStateMachine {

    private val NON_SLUG_CHARS = Regex("[^a-z0-9-]+")
    private val MULTI_DASH = Regex("-{2,}")

    fun initialStages(): List<GuidedBuildStageItem> =
        GuidedBuildStageId.entries.map { GuidedBuildStageItem(it, GuidedBuildStageStatus.PENDING) }

    /**
     * Produces a clean, GitHub-safe private repository slug (`codeforge-<project-slug>`).
     * Never returns blank or invalid GitHub characters.
     */
    fun suggestPrivateRepoSlug(projectName: String?): String {
        val raw = projectName?.trim().orEmpty()
        val ascii = Normalizer.normalize(raw, Normalizer.Form.NFKD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .lowercase()
            .replace('_', '-')
            .replace(' ', '-')
            .replace(NON_SLUG_CHARS, "-")
            .replace(MULTI_DASH, "-")
            .trim('-')

        val base = when {
            ascii.isEmpty() -> "android-app"
            ascii.startsWith("codeforge-") -> ascii.removePrefix("codeforge-").trim('-').ifEmpty { "android-app" }
            else -> ascii
        }
        return "codeforge-$base".take(55).trimEnd('-')
    }

    /**
     * Resolves which of the 4 steps the wizard should start on based on live user state:
     * - No GitHub auth -> Step 1 (Guided GitHub Login Check)
     * - Has GitHub auth, no bound repo -> Step 2 (Zero-Touch Repo Binding & Auto-Sync)
     * - Build currently running or failed -> Step 3 (Live 5-Stage Build Tracker)
     * - Ready `.apk` already built -> Step 4 (Guided 1-Tap Install & Run)
     * - Bound repo & idle -> Step 2 (1-tap confirm & start build)
     */
    fun resolveInitialStep(
        hasGitHubAuth: Boolean,
        isRepoBound: Boolean,
        isBuildRunning: Boolean,
        hasBuildFailure: Boolean,
        readyApkPath: String?
    ): GuidedWizardStep = when {
        isBuildRunning -> GuidedWizardStep.STEP_3_LIVE_BUILD
        !hasGitHubAuth -> GuidedWizardStep.STEP_1_GITHUB_LOGIN
        !readyApkPath.isNullOrBlank() && readyApkPath.lowercase().endsWith(".apk") ->
            GuidedWizardStep.STEP_4_INSTALL_RUN
        hasBuildFailure -> GuidedWizardStep.STEP_3_LIVE_BUILD
        !isRepoBound -> GuidedWizardStep.STEP_2_REPO_BINDING
        else -> GuidedWizardStep.STEP_2_REPO_BINDING
    }

    /**
     * Maps live [BuildConsoleState] logs + progress into the 5-stage visual checklist.
     */
    fun mapBuildConsoleToStages(console: BuildConsoleState): Pair<List<GuidedBuildStageItem>, Float> {
        val stageLower = console.currentStage.lowercase()
        val recentLogText = console.logs.takeLast(30).joinToString("\n") { it.text.lowercase() }
        val lastResult = console.lastResult

        if (lastResult != null && lastResult.success && !lastResult.outputArtifactPath.isNullOrBlank()) {
            val allDone = GuidedBuildStageId.entries.map {
                GuidedBuildStageItem(it, GuidedBuildStageStatus.DONE)
            }
            return allDone to 1.0f
        }

        val activeStageIndex = when {
            stageLower.contains("extract") || recentLogText.contains("extractrealartifact") ||
                recentLogText.contains("extracted apk") -> 3
            stageLower.contains("download") || recentLogText.contains("downloading artifact") ||
                recentLogText.contains("artifact zip") -> 2
            stageLower.contains("dispatch") || stageLower.contains("github") ||
                stageLower.contains("compile") || stageLower.contains("assemble") ||
                stageLower.contains("step ") || console.activeGitHubRunId != null -> 1
            else -> 0
        }

        val isFailed = lastResult != null && !lastResult.success && !console.isRunning
        val mapped = GuidedBuildStageId.entries.mapIndexed { idx, stageId ->
            val status = when {
                idx < activeStageIndex -> GuidedBuildStageStatus.DONE
                idx == activeStageIndex -> if (isFailed) GuidedBuildStageStatus.FAILED else if (console.isRunning) GuidedBuildStageStatus.RUNNING else GuidedBuildStageStatus.PENDING
                else -> GuidedBuildStageStatus.PENDING
            }
            val liveNote = if (idx == activeStageIndex && console.currentStage.isNotBlank()) {
                console.currentStage
            } else null
            GuidedBuildStageItem(stageId, status, liveNote)
        }

        val progress = when {
            lastResult?.success == true -> 1.0f
            !console.isRunning && lastResult == null -> 0f
            activeStageIndex == 0 -> 0.14f
            activeStageIndex == 1 -> {
                val sub = if (console.stepTotal > 0) {
                    (console.stepCurrent.toFloat() / console.stepTotal.toFloat()).coerceIn(0f, 1f)
                } else 0.35f
                0.22f + sub * 0.48f
            }
            activeStageIndex == 2 -> 0.78f
            activeStageIndex == 3 -> 0.90f
            else -> 0.96f
        }.coerceIn(0f, 1f)

        return mapped to progress
    }
}

/**
 * Pure-JVM Gradle / Kotlin / C++ / GitHub Actions failure extractor for Stage 15 Step 3.
 * Extracts the highest-signal root cause lines and strictly scrubs ALL secrets via
 * [ErrorDiagnosticsFormatter.scrubAllSecrets] before returning anything for UI display or clipboard copy.
 */
object GradleBuildErrorExtractor {

    private val HIGH_SIGNAL_PATTERNS = listOf(
        Regex("""(?i)\be:\s+file://"""),
        Regex("""(?i)\be:\s+"""),
        Regex("""(?i)^FAILURE:"""),
        Regex("""(?i)^\* What went wrong:"""),
        Regex("""(?i)Execution failed for task"""),
        Regex("""(?i)\bUnresolved reference\b"""),
        Regex("""(?i)\bType mismatch\b"""),
        Regex("""(?i)\bExpecting\b.*\b(element|member|')"""),
        Regex("""(?i)\b(?:ld\.lld|clang\+\+|CMake Error|ninja: build stopped)\b"""),
        Regex("""(?i)\berror:\s+"""),
        Regex("""(?i)\bCould not resolve\b"""),
        Regex("""(?i)\bManifest merger failed\b"""),
        Regex("""(?i)\bAAPT:\s+error\b"""),
        Regex("""(?i)\bHTTP\s+[45]\d\d\b"""),
        Regex("""(?i)\bMissing GitHub PAT\b"""),
        Regex("""(?i)\bRepository sync failed\b""")
    )

    fun extract(
        rawLogLines: List<String>,
        projectName: String,
        activeFilePath: String? = null,
        activeLine: Int? = null,
        buildMode: String = "GitHub Cloud Auto-CI (Debug APK)",
        targetSdk: Int? = 36,
        extraSecretsToScrub: List<String> = emptyList()
    ): ExtractedBuildFailure {
        val scrubbedAll = rawLogLines
            .filter { it.isNotBlank() }
            .map { ErrorDiagnosticsFormatter.scrubAllSecrets(it, extraSecretsToScrub) }

        val extracted = LinkedHashSet<String>()
        for (i in scrubbedAll.indices) {
            val line = scrubbedAll[i]
            if (HIGH_SIGNAL_PATTERNS.any { it.containsMatchIn(line) }) {
                extracted.add(line)
                // Capture immediate next line after "* What went wrong:" or "Execution failed for task"
                if ((line.contains("What went wrong", ignoreCase = true) ||
                        line.contains("Execution failed for task", ignoreCase = true)) &&
                    i + 1 < scrubbedAll.size
                ) {
                    val nextLine = scrubbedAll[i + 1]
                    if (nextLine.isNotBlank()) extracted.add(nextLine)
                }
            }
        }

        val finalLines = when {
            extracted.isNotEmpty() -> extracted.toList().take(24)
            scrubbedAll.isNotEmpty() -> scrubbedAll.takeLast(14)
            else -> listOf("Build failed before Gradle logs were received. Check GitHub Actions run details.")
        }

        val joined = finalLines.joinToString("\n")
        val hint = ErrorDiagnosticsFormatter.diagnosePlainLanguage(ErrorSourceType.BUILD, joined)
        val bundle = ErrorDiagnosticsFormatter.formatForGemini(
            sourceType = ErrorSourceType.BUILD,
            projectName = projectName,
            activeFilePath = activeFilePath,
            activeLine = activeLine,
            buildMode = buildMode,
            targetSdk = targetSdk,
            rawErrorLines = finalLines,
            extraSecretsToScrub = extraSecretsToScrub
        )
        return ExtractedBuildFailure(
            rootErrorLines = finalLines,
            plainHint = hint,
            geminiCopyBundle = bundle
        )
    }
}
