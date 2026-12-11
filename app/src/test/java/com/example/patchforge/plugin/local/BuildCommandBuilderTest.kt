package com.example.patchforge.plugin.local

import com.example.patchforge.plugin.BuildType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class BuildCommandBuilderTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun buildsReleaseAabCommandWithAapt2OverrideOfflineFlagAndEnvSecretsOnly() {
        val projectDir = tempFolder.newFolder("sample_project")
        val gradlew = projectDir.resolve("gradlew").apply { writeText("#!/bin/sh\n") }
        assertTrue(gradlew.exists())

        val spec = BuildCommandBuilder.build(
            LocalBuildConfig(
                projectDir = projectDir,
                buildType = BuildType.RELEASE_AAB,
                offlineMode = true,
                aapt2Path = "/data/user/0/app/files/toolchains/android-sdk-arm64/build-tools/aapt2",
                androidHome = "/data/user/0/app/files/toolchains/android-sdk-arm64",
                androidNdkHome = "/data/user/0/app/files/toolchains/android-ndk-arm64",
                javaHome = "/data/user/0/app/files/toolchains/openjdk-17",
                gradleUserHome = "/data/user/0/app/files/gradle_home",
                keystorePath = "/data/user/0/app/files/keystores/upload.jks",
                keyAlias = "upload",
                storePassword = "MySuperSecretStorePass!99",
                keyPassword = "MySuperSecretKeyPass!88"
            )
        )

        assertEquals(":app:bundleRelease", spec.gradleTask)
        assertTrue(spec.command.contains("./gradlew"))
        assertTrue(spec.command.contains(":app:bundleRelease"))
        assertTrue(spec.command.contains("--offline"))
        assertTrue(
            spec.command.contains("-Pandroid.aapt2FromMavenOverride=/data/user/0/app/files/toolchains/android-sdk-arm64/build-tools/aapt2")
        )

        // Signing passwords must NEVER appear in CLI args
        val joinedArgs = spec.command.joinToString(" ")
        assertFalse(joinedArgs.contains("MySuperSecretStorePass!99"))
        assertFalse(joinedArgs.contains("MySuperSecretKeyPass!88"))

        // Environment carries toolchain paths and signing variables
        assertEquals("/data/user/0/app/files/toolchains/android-sdk-arm64", spec.environment["ANDROID_HOME"])
        assertEquals("/data/user/0/app/files/toolchains/android-ndk-arm64", spec.environment["ANDROID_NDK_HOME"])
        assertEquals("/data/user/0/app/files/toolchains/openjdk-17", spec.environment["JAVA_HOME"])
        assertEquals("/data/user/0/app/files/gradle_home", spec.environment["GRADLE_USER_HOME"])
        assertEquals("MySuperSecretStorePass!99", spec.environment["STORE_PASSWORD"])
        assertEquals("MySuperSecretKeyPass!88", spec.environment["KEY_PASSWORD"])
        assertTrue(spec.secretsToRedact.contains("MySuperSecretStorePass!99"))
        assertTrue(spec.secretsToRedact.contains("MySuperSecretKeyPass!88"))
        assertTrue(
            "Offline warning expected when gradle cache dir does not exist",
            spec.preflightWarnings.any { it.contains("Offline mode enabled") }
        )
    }

    @Test
    fun buildsDebugAndReleaseApkTasksAndWarnsWhenAapt2Missing() {
        val projectDir = tempFolder.newFolder("debug_project")

        val debugSpec = BuildCommandBuilder.build(
            LocalBuildConfig(projectDir = projectDir, buildType = BuildType.DEBUG_APK)
        )
        assertEquals(":app:assembleDebug", debugSpec.gradleTask)
        assertTrue(debugSpec.command.contains(":app:assembleDebug"))
        assertFalse(debugSpec.command.contains("--offline"))
        assertTrue(debugSpec.preflightWarnings.any { it.contains("aapt2") })

        val releaseApkSpec = BuildCommandBuilder.build(
            LocalBuildConfig(projectDir = projectDir, buildType = BuildType.RELEASE_APK)
        )
        assertEquals(":app:assembleRelease", releaseApkSpec.gradleTask)
        assertTrue(releaseApkSpec.command.contains(":app:assembleRelease"))
    }

    @Test
    fun redactSecretsScrubsRawPasswordsEnvVarsBearerAndGitHubTokens() {
        val raw = "STORE_PASSWORD=secret123 KEY_PASSWORD=keyPass456 Authorization: Bearer abc.def.ghi token=ghp_1234567890abcdefghij123456 raw=MyExactPass!"
        val clean = BuildCommandBuilder.redactSecrets(raw, listOf("MyExactPass!"))

        assertFalse(clean.contains("secret123"))
        assertFalse(clean.contains("keyPass456"))
        assertFalse(clean.contains("abc.def.ghi"))
        assertFalse(clean.contains("ghp_1234567890abcdefghij123456"))
        assertFalse(clean.contains("MyExactPass!"))
        assertTrue(clean.contains("***REDACTED***"))
        assertTrue(clean.contains("***REDACTED_TOKEN***"))
    }
}
