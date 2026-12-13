package com.example.patchforge.autopilot.guided

import com.example.patchforge.guide.GuideLanguage
import com.example.patchforge.plugin.BuildPluginResult
import com.example.patchforge.plugin.local.BuildConsoleState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GuidedTestApkWizardStateTest {

    @Test
    fun resolveInitialStep_routesUnauthenticatedUserToStep1() {
        val step = GuidedTestApkStateMachine.resolveInitialStep(
            hasGitHubAuth = false,
            isRepoBound = false,
            isBuildRunning = false,
            hasBuildFailure = false,
            readyApkPath = null
        )
        assertEquals(GuidedWizardStep.STEP_1_GITHUB_LOGIN, step)
    }

    @Test
    fun resolveInitialStep_routesAuthenticatedUnboundUserToStep2() {
        val step = GuidedTestApkStateMachine.resolveInitialStep(
            hasGitHubAuth = true,
            isRepoBound = false,
            isBuildRunning = false,
            hasBuildFailure = false,
            readyApkPath = null
        )
        assertEquals(GuidedWizardStep.STEP_2_REPO_BINDING, step)
    }

    @Test
    fun resolveInitialStep_routesRunningBuildToStep3AndReadyApkToStep4() {
        val runningStep = GuidedTestApkStateMachine.resolveInitialStep(
            hasGitHubAuth = true,
            isRepoBound = true,
            isBuildRunning = true,
            hasBuildFailure = false,
            readyApkPath = null
        )
        assertEquals(GuidedWizardStep.STEP_3_LIVE_BUILD, runningStep)

        val readyStep = GuidedTestApkStateMachine.resolveInitialStep(
            hasGitHubAuth = true,
            isRepoBound = true,
            isBuildRunning = false,
            hasBuildFailure = false,
            readyApkPath = "/data/user/0/com.example/files/artifacts/app-debug.apk"
        )
        assertEquals(GuidedWizardStep.STEP_4_INSTALL_RUN, readyStep)
    }

    @Test
    fun suggestPrivateRepoSlug_sanitizesUnicodeSpacesAndSymbols() {
        assertEquals("codeforge-my-odia-app", GuidedTestApkStateMachine.suggestPrivateRepoSlug("My Odia App! 2026").take(21))
        assertEquals("codeforge-hello-world", GuidedTestApkStateMachine.suggestPrivateRepoSlug("  Hello___World!! "))
        assertEquals("codeforge-android-app", GuidedTestApkStateMachine.suggestPrivateRepoSlug("ଓଡ଼ିଆ"))
        assertEquals("codeforge-demo", GuidedTestApkStateMachine.suggestPrivateRepoSlug("codeforge-demo"))
    }

    @Test
    fun mapBuildConsoleToStages_tracksProgressAndAllDoneOnSuccess() {
        val runningConsole = BuildConsoleState(
            isRunning = true,
            currentStage = "Step 4/8: Run Gradle assembleDebug",
            stepCurrent = 4,
            stepTotal = 8,
            activeGitHubRunId = 98765L
        )
        val (runningStages, progress) = GuidedTestApkStateMachine.mapBuildConsoleToStages(runningConsole)
        assertEquals(5, runningStages.size)
        assertEquals(GuidedBuildStageStatus.DONE, runningStages[0].status)
        assertEquals(GuidedBuildStageStatus.RUNNING, runningStages[1].status)
        assertEquals(GuidedBuildStageStatus.PENDING, runningStages[2].status)
        assertTrue(progress in 0.25f..0.75f)

        val doneConsole = BuildConsoleState(
            isRunning = false,
            currentStage = "Build Succeeded",
            lastResult = BuildPluginResult(
                success = true,
                summaryMessage = "APK ready",
                outputArtifactPath = "/tmp/app-debug.apk"
            )
        )
        val (doneStages, doneProgress) = GuidedTestApkStateMachine.mapBuildConsoleToStages(doneConsole)
        assertTrue(doneStages.all { it.status == GuidedBuildStageStatus.DONE })
        assertEquals(1.0f, doneProgress, 0.001f)
    }

    @Test
    fun gradleBuildErrorExtractor_extractsRootErrorsAndScrubsAllSecrets() {
        val rawLogs = listOf(
            "> Task :app:compileDebugKotlin",
            "Authorization: Bearer super_secret_bearer_token_998877",
            "github_pat_11ABCDEF1234567890_SECRETVALUE",
            "-Pandroid.injected.signing.store.password=MyTopSecretStorePass!",
            "sftp://admin:MySftpPass99@192.168.1.50/var/www",
            "e: file:///app/src/main/java/Main.kt:42:18 Unresolved reference: FooWidget",
            "FAILURE: Build failed with an exception.",
            "* What went wrong:",
            "Execution failed for task ':app:compileDebugKotlin'."
        )
        val failure = GradleBuildErrorExtractor.extract(
            rawLogLines = rawLogs,
            projectName = "CodeForge Demo",
            activeFilePath = "app/src/main/java/Main.kt",
            activeLine = 42,
            extraSecretsToScrub = listOf("MyCustomSecret123")
        )

        assertTrue(failure.rootErrorLines.any { it.contains("Unresolved reference: FooWidget") })
        assertTrue(failure.rootErrorLines.any { it.contains("Execution failed for task") })
        assertFalse(failure.geminiCopyBundle.contains("super_secret_bearer_token_998877"))
        assertFalse(failure.geminiCopyBundle.contains("github_pat_11ABCDEF1234567890_SECRETVALUE"))
        assertFalse(failure.geminiCopyBundle.contains("MyTopSecretStorePass!"))
        assertFalse(failure.geminiCopyBundle.contains("MySftpPass99"))
        assertTrue(failure.plainHint.titleOdia.isNotBlank())
        assertTrue(failure.plainHint.titleEn.contains("Missing Import"))
    }

    @Test
    fun stageLabelsRespectOdiaEnglishAndBilingualModes() {
        val stage = GuidedBuildStageId.SYNC_SOURCE_ICONS
        assertEquals("କୋଡ୍ ଓ ଆଇକନ୍ Sync", stage.displayTitle(GuideLanguage.ODIA))
        assertEquals("Syncing Source & Icons", stage.displayTitle(GuideLanguage.ENGLISH))
        assertTrue(stage.displayTitle(GuideLanguage.BILINGUAL).contains("Syncing Source & Icons"))
        assertTrue(stage.displayTitle(GuideLanguage.BILINGUAL).contains("କୋଡ୍ ଓ ଆଇକନ୍"))
    }
}
