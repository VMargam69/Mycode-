package com.example.patchforge.plugin.toolchain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ToolchainManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun inspectsMissingThenInstalledToolchainsAndResolvesPaths() {
        val root = tempFolder.newFolder("toolchains")
        val manager = ToolchainManager(root)

        // Initially missing
        val initialSdk = manager.inspectSlot(ToolchainSlot.ANDROID_SDK_ARM64)
        assertFalse(initialSdk.isInstalled)
        assertEquals(0L, initialSdk.sizeBytes)
        assertNull(manager.resolveAapt2Path())
        assertNull(manager.resolveJavaHome())

        // Populate OpenJDK 17 marker
        val jdkBin = manager.slotDir(ToolchainSlot.OPENJDK_17).resolve("jdk-17/bin/java")
        jdkBin.parentFile!!.mkdirs()
        jdkBin.writeText("#!/bin/sh\necho java17")

        val jdkStatus = manager.inspectSlot(ToolchainSlot.OPENJDK_17)
        assertTrue(jdkStatus.isInstalled)
        assertTrue(jdkStatus.sizeBytes > 0L)
        assertNotNull(manager.resolveJavaHome())
        assertTrue(manager.verifySlot(ToolchainSlot.OPENJDK_17).isValid)

        // Populate Android SDK ARM64 markers (versioned build-tools/36.0.0/aapt2 + android.jar)
        val aapt2 = manager.slotDir(ToolchainSlot.ANDROID_SDK_ARM64).resolve("build-tools/36.0.0/aapt2")
        aapt2.parentFile!!.mkdirs()
        aapt2.writeBytes(byteArrayOf(0x7F, 'E'.code.toByte(), 'L'.code.toByte(), 'F'.code.toByte()))
        val androidJar = manager.slotDir(ToolchainSlot.ANDROID_SDK_ARM64).resolve("platforms/android-36/android.jar")
        androidJar.parentFile!!.mkdirs()
        androidJar.writeText("stub-jar")

        val sdkStatus = manager.inspectSlot(ToolchainSlot.ANDROID_SDK_ARM64)
        assertTrue(sdkStatus.isInstalled)
        assertEquals(aapt2.absolutePath, manager.resolveAapt2Path())
        assertEquals(manager.slotDir(ToolchainSlot.ANDROID_SDK_ARM64).absolutePath, manager.resolveAndroidHome())

        // Delete removes toolchain cleanly
        assertTrue(manager.deleteSlot(ToolchainSlot.OPENJDK_17))
        assertFalse(manager.inspectSlot(ToolchainSlot.OPENJDK_17).isInstalled)
    }

    @Test
    fun validatesArchiveFormatsAndImportsZipWithSha256AndZipSlipProtection() {
        val root = tempFolder.newFolder("toolchains_archive")
        val manager = ToolchainManager(root)

        assertEquals(ToolchainManager.ArchiveFormat.ZIP, manager.validateArchiveName("sdk-arm64.zip"))
        assertEquals(ToolchainManager.ArchiveFormat.TAR_GZ, manager.validateArchiveName("alpine.tar.gz"))
        assertEquals(ToolchainManager.ArchiveFormat.TAR_XZ, manager.validateArchiveName("ndk-r29.tar.xz"))
        assertNull(manager.validateArchiveName("malicious.exe"))

        // Create valid ZIP containing bin/proot and etc/alpine-release
        val validZipBytes = buildZipBytes(
            mapOf(
                "bin/proot" to "proot-stub",
                "etc/alpine-release" to "3.21.3"
            )
        )
        val sha256 = sha256Hex(validZipBytes)

        val count = manager.importArchiveStream(
            slot = ToolchainSlot.LINUX_SANDBOX,
            fileName = "sandbox.zip",
            inputStream = ByteArrayInputStream(validZipBytes),
            expectedSha256 = sha256
        )
        assertEquals(2, count)
        assertTrue(manager.inspectSlot(ToolchainSlot.LINUX_SANDBOX).isInstalled)
        assertNotNull(manager.resolveProotBinary())
        assertNotNull(manager.resolveLinuxRootfs())

        // Wrong SHA-256 must fail with SecurityException and clean up
        var shaFailed = false
        try {
            manager.importArchiveStream(
                slot = ToolchainSlot.OPENJDK_17,
                fileName = "jdk.zip",
                inputStream = ByteArrayInputStream(validZipBytes),
                expectedSha256 = "0000000000000000000000000000000000000000000000000000000000000000"
            )
        } catch (_: SecurityException) {
            shaFailed = true
        }
        assertTrue("SHA-256 mismatch must throw SecurityException", shaFailed)
        assertFalse(manager.inspectSlot(ToolchainSlot.OPENJDK_17).isInstalled)

        // Zip-Slip payload must be rejected
        val zipSlipBytes = buildZipBytes(mapOf("../../escaped.sh" to "evil"))
        var slipBlocked = false
        try {
            manager.importArchiveStream(
                slot = ToolchainSlot.ANDROID_NDK_ARM64,
                fileName = "evil.zip",
                inputStream = ByteArrayInputStream(zipSlipBytes)
            )
        } catch (_: SecurityException) {
            slipBlocked = true
        }
        assertTrue("Zip-Slip traversal entry must throw SecurityException", slipBlocked)
    }

    private fun buildZipBytes(entries: Map<String, String>): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            for ((name, content) in entries) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
        }
        return baos.toByteArray()
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}
