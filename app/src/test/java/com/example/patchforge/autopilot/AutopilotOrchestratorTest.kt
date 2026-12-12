package com.example.patchforge.autopilot

import com.example.patchforge.github.DefaultBuildMode
import com.example.patchforge.release.GradleReleaseHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class AutopilotOrchestratorTest {

    @Test
    fun sixPointAudit_passesFullyCompliantPlayStoreProject() {
        val workspace = Files.createTempDirectory("pf_audit_ok_").toFile()
        try {
            val gradleFile = File(workspace, "app/build.gradle.kts").apply { parentFile?.mkdirs() }
            gradleFile.writeText(
                """
                android {
                    namespace = "com.example"
                    compileSdk = 36
                    defaultConfig {
                        applicationId = "com.aistudio.patchforge.kxrmzq"
                        minSdk = 26
                        targetSdk = 36
                        versionCode = 7
                        versionName = "1.7.0"
                        ndk {
                            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
                        }
                    }
                    signingConfigs {
                        create("release") {
                            storeFile = file("upload.jks")
                        }
                    }
                    buildTypes {
                        release {
                            signingConfig = signingConfigs.getByName("release")
                        }
                    }
                }
                """.trimIndent()
            )
            val cmakeFile = File(workspace, "app/src/main/cpp/CMakeLists.txt").apply { parentFile?.mkdirs() }
            cmakeFile.writeText(
                """
                cmake_minimum_required(VERSION 3.22.1)
                project("patchforge_engine")
                target_link_options(patchforge_engine PRIVATE "-Wl,-z,max-page-size=16384")
                """.trimIndent()
            )

            val report = AutopilotOrchestrator.runSixPointPlayStoreAudit(
                workspaceRoot = workspace,
                allRelativePaths = listOf(
                    "app/build.gradle.kts",
                    "app/src/main/cpp/CMakeLists.txt",
                    "app/src/main/cpp/engine.cpp"
                ),
                hasLocalKeystoreConfigured = true,
                initialApplicationId = "com.aistudio.patchforge.kxrmzq"
            )

            assertTrue("Expected Play Store ready", report.isPlayStoreReady)
            assertEquals(6, report.items.size)
            assertEquals(6, report.passCount)
            assertEquals(0, report.failCount)
            assertEquals(0, report.warnCount)
            assertEquals(36, report.targetSdk)
            assertEquals(7, report.currentVersionCode)
            assertEquals("1.7.0", report.currentVersionName)
        } finally {
            workspace.deleteRecursively()
        }
    }

    @Test
    fun sixPointAudit_detectsTargetSdkAbiAnd16KbElfFailures() {
        val workspace = Files.createTempDirectory("pf_audit_fail_").toFile()
        try {
            val gradleFile = File(workspace, "app/build.gradle.kts").apply { parentFile?.mkdirs() }
            gradleFile.writeText(
                """
                android {
                    compileSdk = 34
                    defaultConfig {
                        applicationId = "com.demo.legacy"
                        minSdk = 24
                        targetSdk = 34
                        versionCode = 2
                        versionName = "1.0.2"
                        ndk {
                            abiFilters += listOf("armeabi-v7a")
                        }
                    }
                }
                """.trimIndent()
            )
            val cmakeFile = File(workspace, "app/src/main/cpp/CMakeLists.txt").apply { parentFile?.mkdirs() }
            cmakeFile.writeText(
                """
                cmake_minimum_required(VERSION 3.22.1)
                project("legacy_native")
                add_library(legacy_native SHARED native.cpp)
                """.trimIndent()
            )

            val report = AutopilotOrchestrator.runSixPointPlayStoreAudit(
                workspaceRoot = workspace,
                allRelativePaths = listOf(
                    "app/build.gradle.kts",
                    "app/src/main/cpp/CMakeLists.txt",
                    "app/src/main/cpp/native.cpp"
                ),
                hasLocalKeystoreConfigured = false
            )

            assertFalse("Expected audit failure", report.isPlayStoreReady)
            assertEquals(3, report.failCount)
            assertEquals(AuditSeverity.FAIL, report.items.first { it.id == "target_sdk" }.severity)
            assertEquals(AuditSeverity.FAIL, report.items.first { it.id == "abi_arm64" }.severity)
            assertEquals(AuditSeverity.FAIL, report.items.first { it.id == "elf_16kb" }.severity)
            assertEquals(AuditSeverity.WARN, report.items.first { it.id == "release_signing" }.severity)
        } finally {
            workspace.deleteRecursively()
        }
    }

    @Test
    fun selectBestBuilder_autoSelectsAndRespectsManualOverride() {
        val autoLocal = AutopilotOrchestrator.selectBestBuilder(
            isLocalArm64ToolchainReady = true,
            isOnline = true,
            hasGitHubConfigured = true,
            manualOverride = null
        )
        assertEquals(DefaultBuildMode.LOCAL, autoLocal.selectedMode)
        assertTrue(autoLocal.canProceed)

        val autoGithub = AutopilotOrchestrator.selectBestBuilder(
            isLocalArm64ToolchainReady = false,
            isOnline = true,
            hasGitHubConfigured = true,
            manualOverride = null
        )
        assertEquals(DefaultBuildMode.GITHUB, autoGithub.selectedMode)
        assertTrue(autoGithub.canProceed)

        val manualGithub = AutopilotOrchestrator.selectBestBuilder(
            isLocalArm64ToolchainReady = true,
            isOnline = true,
            hasGitHubConfigured = true,
            manualOverride = DefaultBuildMode.GITHUB
        )
        assertEquals(DefaultBuildMode.GITHUB, manualGithub.selectedMode)
        assertTrue(manualGithub.canProceed)

        val offlineBlocked = AutopilotOrchestrator.selectBestBuilder(
            isLocalArm64ToolchainReady = false,
            isOnline = false,
            hasGitHubConfigured = true,
            manualOverride = null
        )
        assertFalse(offlineBlocked.canProceed)
    }

    @Test
    fun releasePipeline_versionBumpPreviewAndStepsAreDeterministic() {
        val gradleContent = """
            android {
                defaultConfig {
                    applicationId = "com.aistudio.patchforge.kxrmzq"
                    targetSdk = 36
                    versionCode = 10
                    versionName = "2.1.0"
                }
            }
        """.trimIndent()

        val preview = GradleReleaseHelper.buildVersionBumpPreview(
            gradleFilePath = "app/build.gradle.kts",
            content = gradleContent,
            newVersionCode = 11,
            newVersionName = GradleReleaseHelper.suggestNextVersionName("2.1.0")
        )
        assertNotNull(preview)
        assertEquals(10, preview!!.oldVersionCode)
        assertEquals(11, preview.newVersionCode)
        assertEquals("2.1.1", preview.newVersionName)
        assertTrue(preview.updatedContent.contains("versionCode = 11"))

        for (pipeline in AutopilotPipelineType.entries) {
            val steps = AutopilotOrchestrator.buildInitialSteps(pipeline)
            assertEquals(4, steps.size)
            assertTrue(steps.all { it.status == AutopilotStepStatus.PENDING })
        }
    }
}
