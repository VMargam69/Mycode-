package com.example.patchforge.storage

import com.example.patchforge.plugin.local.OfflineGradlePreflightChecker
import com.example.patchforge.plugin.toolchain.ToolchainManager
import com.example.patchforge.plugin.toolchain.ToolchainSlot
import com.example.patchforge.ui.i18n.IdeStrKey
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.text.Normalizer
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class Stage23OfflineToolchainAndVaultTest {

    @get:Rule
    val tempDir = TemporaryFolder()

    @Test
    fun toolchainSlotsUseLightweightJdk21NdkR30AndSdkToolsUrls() {
        val jdk21 = ToolchainSlot.OPENJDK_21
        assertEquals("openjdk-21", jdk21.id)
        assertTrue(jdk21.defaultDownloadUrl.contains("adoptium.net"))
        assertTrue(jdk21.defaultDownloadUrl.contains("/21/"))
        assertTrue(jdk21.defaultDownloadUrl.contains("aarch64"))
        assertTrue(jdk21.requiredMarkers.contains("bin/java"))

        // Backward compatibility: OPENJDK_17 preserved
        assertEquals("openjdk-17", ToolchainSlot.OPENJDK_17.id)

        val ndk = ToolchainSlot.ANDROID_NDK_ARM64
        assertEquals(
            "https://github.com/HomuHomu833/android-ndk-custom/releases/download/r30/android-ndk-r30-aarch64-linux-musl.tar.xz",
            ndk.defaultDownloadUrl
        )

        val sdk = ToolchainSlot.ANDROID_SDK_ARM64
        assertEquals(
            "https://github.com/lzhiyong/android-sdk-tools/releases/latest/download/android-sdk-tools-static-aarch64.zip",
            sdk.defaultDownloadUrl
        )
    }

    @Test
    fun toolchainManagerSupportsDualNdkLayoutsAndPrefersJdk21() {
        val root = tempDir.newFolder("toolchains")
        val manager = ToolchainManager(root)

        // JDK 17 + JDK 21 installed -> prefers JDK 21
        val jdk17Bin = File(manager.slotDir(ToolchainSlot.OPENJDK_17), "jdk-17/bin/java")
        jdk17Bin.parentFile!!.mkdirs()
        jdk17Bin.writeText("#!/bin/sh\n")
        assertTrue(manager.resolveJavaHome()!!.contains("jdk-17"))

        val jdk21Bin = File(manager.slotDir(ToolchainSlot.OPENJDK_21), "jdk-21/bin/java")
        jdk21Bin.parentFile!!.mkdirs()
        jdk21Bin.writeText("#!/bin/sh\n")
        assertTrue(manager.resolveJavaHome()!!.contains("jdk-21"))
        assertNotNull(manager.resolveJava21Home())

        // HomuHomu833 layout (toolchains/llvm/prebuilt without ndk-build)
        val llvmDir = File(manager.slotDir(ToolchainSlot.ANDROID_NDK_ARM64), "android-ndk-r30/toolchains/llvm/prebuilt")
        val clangStub = File(llvmDir, "linux-aarch64/bin/clang")
        clangStub.parentFile!!.mkdirs()
        clangStub.writeText("#!/bin/sh\n")
        assertTrue(manager.inspectSlot(ToolchainSlot.ANDROID_NDK_ARM64).isInstalled)
        assertNotNull(manager.resolveNdkHome())
    }

    @Test
    fun offlineGradlePreflightCheckerFlagsLowResourcesAndMissingTools() {
        val ok = OfflineGradlePreflightChecker.evaluatePreflight(
            freeStorageMb = 2500L,
            availableRamMb = 3000L,
            hasJdk21 = true,
            hasArm64Aapt2 = true,
            hasNdk = false,
            projectNeedsNdk = false
        )
        assertTrue(ok.canAttemptLocalGradle)
        assertTrue(ok.warnings.isEmpty())

        val lowStorage = OfflineGradlePreflightChecker.evaluatePreflight(
            freeStorageMb = 800L,
            availableRamMb = 3000L,
            hasJdk21 = true,
            hasArm64Aapt2 = true,
            hasNdk = true,
            projectNeedsNdk = false
        )
        assertFalse(lowStorage.canAttemptLocalGradle)
        assertTrue(lowStorage.warnings.any { it.contains("storage", ignoreCase = true) })

        val lowRam = OfflineGradlePreflightChecker.evaluatePreflight(
            freeStorageMb = 2500L,
            availableRamMb = 1000L,
            hasJdk21 = true,
            hasArm64Aapt2 = true,
            hasNdk = true,
            projectNeedsNdk = false
        )
        assertFalse(lowRam.canAttemptLocalGradle)
        assertTrue(lowRam.warnings.any { it.contains("RAM", ignoreCase = true) })

        val missingJdk21 = OfflineGradlePreflightChecker.evaluatePreflight(
            freeStorageMb = 2500L,
            availableRamMb = 3000L,
            hasJdk21 = false,
            hasArm64Aapt2 = true,
            hasNdk = true,
            projectNeedsNdk = false
        )
        assertFalse(missingJdk21.canAttemptLocalGradle)
        assertTrue(missingJdk21.warnings.any { it.contains("21") })

        val missingNdkNeeded = OfflineGradlePreflightChecker.evaluatePreflight(
            freeStorageMb = 2500L,
            availableRamMb = 3000L,
            hasJdk21 = true,
            hasArm64Aapt2 = true,
            hasNdk = false,
            projectNeedsNdk = true
        )
        assertFalse(missingNdkNeeded.canAttemptLocalGradle)
        assertTrue(missingNdkNeeded.warnings.any { it.contains("NDK", ignoreCase = true) })

        val args = OfflineGradlePreflightChecker.buildOfflineGradleArgs(
            task = ":app:assembleDebug",
            aapt2Path = "/data/user/0/app/files/toolchains/android-sdk-arm64/build-tools/aapt2",
            useOfflineFlag = true,
            ndkDirPath = "/data/user/0/app/files/toolchains/android-ndk-arm64/android-ndk-r30"
        )
        assertTrue(args.contains(":app:assembleDebug"))
        assertTrue(args.contains("--no-daemon"))
        assertTrue(args.contains("--offline"))
        assertTrue(args.any { it.startsWith("-Pandroid.aapt2FromMavenOverride=") })
        assertTrue(args.any { it.startsWith("-Pandroid.ndkPath=") })
    }

    @Test
    fun offlineBuildsVaultRegistersListsHashesSanitizesAndDeletes() {
        val vaultDir = tempDir.newFolder("builds_vault")
        val manager = OfflineBuildsVaultManager(vaultDir)

        val srcApk = tempDir.newFile("app-debug.apk")
        writeMinimalZip(srcApk)

        val registered = manager.registerArtifact(
            sourceFile = srcApk,
            projectName = "My Test App",
            source = BuildArtifactSource.LOCAL_DIRECT,
            is16KbAligned = true,
            preferredFileName = "../../evil/dir/my-app.apk"
        )

        assertTrue(registered.fileName.endsWith(".apk"))
        assertFalse(registered.fileName.contains(".."))
        assertFalse(registered.fileName.contains('/'))
        assertEquals(12, registered.sha256Short.length)
        assertEquals(true, registered.is16KbAligned)
        assertTrue(File(registered.filePath).canonicalPath.startsWith(vaultDir.canonicalPath))

        val listed = manager.listArtifacts()
        assertEquals(1, listed.size)
        assertEquals(registered.id, listed.first().id)

        // Persist across new instance
        val reloaded = OfflineBuildsVaultManager(vaultDir).listArtifacts()
        assertEquals(1, reloaded.size)
        assertEquals(registered.sha256Short, reloaded.first().sha256Short)

        // Delete removes file and index entry
        assertTrue(manager.deleteArtifact(registered.id))
        assertTrue(manager.listArtifacts().isEmpty())
        assertFalse(File(registered.filePath).exists())
    }

    @Test
    fun offlineBuildsVaultSelectsBestReleaseApkAndDownloadsViaMockedApi() {
        val vaultDir = tempDir.newFolder("vault_dl")
        val manager = OfflineBuildsVaultManager(vaultDir)

        val releaseJson = """
            {
              "tag_name": "v2.3.0",
              "assets": [
                {"name": "app-debug.apk", "browser_download_url": "https://example.com/app-debug.apk", "url": "https://api.github.com/repos/o/r/releases/assets/1"},
                {"name": "app-previewRelease.apk", "browser_download_url": "https://example.com/app-previewRelease.apk", "url": "https://api.github.com/repos/o/r/releases/assets/2"},
                {"name": "checksums.txt", "browser_download_url": "https://example.com/checksums.txt", "url": "https://api.github.com/repos/o/r/releases/assets/3"}
              ]
            }
        """.trimIndent()

        val selected = OfflineBuildsVaultManager.selectBestApkAsset(releaseJson)
        assertNotNull(selected)
        assertEquals("v2.3.0", selected!!.tagName)
        assertEquals("app-previewRelease.apk", selected.assetName)

        val result = manager.downloadLatestReleaseApkToVault(
            owner = "octocat",
            repo = "codeforge",
            token = null,
            projectName = "CodeForge",
            apiExecutor = { _, _, _, _ -> 200 to releaseJson },
            binaryDownloader = { _, _, destFile, onProgress ->
                writeMinimalZip(destFile)
                onProgress(1f)
            }
        )
        assertTrue(result.success)
        assertEquals("v2.3.0", result.releaseTag)
        assertEquals("app-previewRelease.apk", result.artifact?.fileName)
        assertEquals(BuildArtifactSource.GITHUB_RELEASE, result.artifact?.source)
        assertEquals(1, manager.listArtifacts().size)

        // Reject invalid non-ZIP payload cleanly
        val badResult = manager.downloadLatestReleaseApkToVault(
            owner = "octocat",
            repo = "codeforge",
            token = null,
            projectName = "CodeForge",
            apiExecutor = { _, _, _, _ -> 200 to releaseJson },
            binaryDownloader = { _, _, destFile, _ ->
                destFile.writeText("NOT_A_ZIP_FILE", StandardCharsets.UTF_8)
            }
        )
        assertFalse(badResult.success)
        assertNull(badResult.artifact)
    }

    @Test
    fun stage23StringsAndManifestMeetPlayProtectAndNfcOdiaStandards() {
        val keys = IdeStrKey.entries.filter {
            it.name.startsWith("VAULT_") ||
                it.name.startsWith("PREFLIGHT_") ||
                it.name == "MENU_OFFLINE_BUILDS_VAULT" ||
                it.name == "TOOLCHAIN_JDK21_LABEL"
        }
        assertTrue(keys.size >= 18)
        for (key in keys) {
            assertTrue("${key.name} en blank", key.en.isNotBlank())
            assertTrue("${key.name} odia blank", key.odia.isNotBlank())
            assertEquals("${key.name} odia not NFC", Normalizer.normalize(key.odia, Normalizer.Form.NFC), key.odia)
            assertTrue(
                "${key.name} odia missing Odia chars",
                key.odia.any { it.code in 0x0B00..0x0B7F }
            )
            assertFalse("${key.name} en has emoji", key.en.any { Character.isHighSurrogate(it) })
            assertFalse("${key.name} odia has emoji", key.odia.any { Character.isHighSurrogate(it) })
        }

        val manifest = File("src/main/AndroidManifest.xml")
            .takeIf { it.exists() }
            ?: File("app/src/main/AndroidManifest.xml")
        assertTrue(manifest.exists())
        val xml = manifest.readText(StandardCharsets.UTF_8)
        assertFalse(xml.contains("CodeForgeDocumentsProvider"))
        assertFalse(xml.contains("MANAGE_DOCUMENTS"))
        assertFalse(Regex("""<provider[^>]*android:exported="true"""").containsMatchIn(xml))
        assertTrue(xml.contains("android:launchMode=\"singleTop\""))
    }

    private fun writeMinimalZip(dest: File) {
        ZipOutputStream(FileOutputStream(dest)).use { zos ->
            zos.putNextEntry(ZipEntry("AndroidManifest.xml"))
            zos.write("manifest".toByteArray(StandardCharsets.UTF_8))
            zos.closeEntry()
        }
    }
}
