package com.example.patchforge.github

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class GitHubWorkflowGeneratorTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun generateWorkflowYamlContainsJdk21Sdk36SigningSecretsAndAapt2Sanitizer() {
        val cfg = ProjectGitHubConfig(
            repoFullName = "octocat/patchforge-sample",
            branch = "main",
            defaultBuildMode = DefaultBuildMode.GITHUB,
            format = "aab",
            variant = "release",
            compileSdk = 36,
            minSdk = 26,
            targetSdk = 36
        )

        val yaml = GitHubCiManager.generateWorkflowYaml(cfg)

        assertTrue(yaml.contains("java-version: '21'"))
        assertTrue(yaml.contains("platforms;android-36"))
        assertTrue(yaml.contains("./gradlew :app:assembleDebug"))
        assertTrue(yaml.contains("./gradlew :app:assembleRelease"))
        assertTrue(yaml.contains("./gradlew :app:bundleRelease"))
        assertTrue(yaml.contains("secrets.KEYSTORE_BASE64"))
        assertTrue(yaml.contains("secrets.STORE_PASSWORD"))
        assertTrue(yaml.contains("secrets.KEY_PASSWORD"))
        assertTrue(yaml.contains("secrets.KEY_ALIAS"))
        assertTrue(yaml.contains("sed -i '/android\\.aapt2FromMavenOverride/d' gradle.properties"))
    }

    @Test
    fun stripDeviceOnlyGradlePropertiesRemovesAapt2OverrideOnly() {
        val input = """
            org.gradle.jvmargs=-Xmx2048m
            android.useAndroidX=true
            android.aapt2FromMavenOverride=/data/user/0/com.example/files/toolchains/aapt2
            kotlin.code.style=official
        """.trimIndent() + "\n"

        val sanitized = GitHubCiManager.stripDeviceOnlyGradleProperties(input)
        assertFalse(sanitized.contains("aapt2FromMavenOverride"))
        assertTrue(sanitized.contains("org.gradle.jvmargs=-Xmx2048m"))
        assertTrue(sanitized.contains("android.useAndroidX=true"))
        assertTrue(sanitized.contains("kotlin.code.style=official"))
    }

    @Test
    fun projectGitHubConfigRoundTripPersistsCleanly() {
        val workspace = tempFolder.newFolder("ws_github_cfg")
        val original = ProjectGitHubConfig(
            repoFullName = "devuser/my-android-app",
            branch = "develop",
            defaultBuildMode = DefaultBuildMode.GITHUB,
            autoCreatePrivateRepo = true,
            format = "apk",
            variant = "debug",
            compileSdk = 36,
            minSdk = 26,
            targetSdk = 36
        )

        GitHubCiManager.saveProjectConfig(workspace, original)
        val loaded = GitHubCiManager.loadProjectConfig(workspace)

        assertEquals(original, loaded)
    }

    @Test
    fun extractRealArtifactFromWrapperZipExtractsGenuineAabAndApk() {
        val outDir = tempFolder.newFolder("artifact_out")
        val wrapperZip = File(tempFolder.root, "github-artifact-wrapper.zip")
        val fakeAabPayload = "PK_FAKE_AAB_BUNDLE_BYTES".toByteArray(StandardCharsets.UTF_8)

        ZipOutputStream(FileOutputStream(wrapperZip)).use { zos ->
            zos.putNextEntry(ZipEntry("app/build/outputs/bundle/release/app-release.aab"))
            zos.write(fakeAabPayload)
            zos.closeEntry()
            zos.putNextEntry(ZipEntry("app/build/outputs/apk/debug/app-debug.apk"))
            zos.write("APK_BYTES".toByteArray(StandardCharsets.UTF_8))
            zos.closeEntry()
        }

        val aabRes = GitHubCiManager.extractRealArtifactFromZip(wrapperZip, outDir, preferredFormat = "aab")
        assertTrue(aabRes.wasExtractedFromWrapperZip)
        assertEquals("app-release.aab", aabRes.artifactFile.name)
        assertEquals(fakeAabPayload.size.toLong(), aabRes.artifactFile.length())

        val apkRes = GitHubCiManager.extractRealArtifactFromZip(wrapperZip, outDir, preferredFormat = "apk")
        assertTrue(apkRes.wasExtractedFromWrapperZip)
        assertEquals("app-debug.apk", apkRes.artifactFile.name)
    }

    @Test
    fun gitHubRepoImporterParsesUrlsSlugsAndBranches() {
        val fromHttps = GitHubRepoImporter.parseRepoInput("https://github.com/octocat/hello-world.git")
        assertNotNull(fromHttps)
        assertEquals("octocat/hello-world", fromHttps?.fullName)
        assertNull(fromHttps?.branch)

        val fromTreeUrl = GitHubRepoImporter.parseRepoInput("https://github.com/octocat/hello-world/tree/release-v2")
        assertEquals("octocat/hello-world", fromTreeUrl?.fullName)
        assertEquals("release-v2", fromTreeUrl?.branch)

        val fromSlugWithOverride = GitHubRepoImporter.parseRepoInput("owner_1/my.repo", branchOverride = "main")
        assertEquals("owner_1/my.repo", fromSlugWithOverride?.fullName)
        assertEquals("main", fromSlugWithOverride?.branch)

        assertNull(GitHubRepoImporter.parseRepoInput("not-a-valid-repo"))
    }
}
