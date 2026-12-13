package com.example.patchforge.alpine

import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorOutputStream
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
import java.io.File
import java.nio.charset.StandardCharsets

class AlpineEnvironmentManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `validateHttpsRootfsUrl accepts official Alpine mirror and blocks http or SSRF`() {
        assertNull(AlpineEnvironmentManager.validateHttpsRootfsUrl(AlpineEnvironmentManager.DEFAULT_ROOTFS_URL))
        assertNull(AlpineEnvironmentManager.validateHttpsRootfsUrl("https://github.com/alpinelinux/aports/releases/download/v1/rootfs.tar.gz"))

        assertNotNull(AlpineEnvironmentManager.validateHttpsRootfsUrl("http://dl-cdn.alpinelinux.org/alpine/latest.tar.gz"))
        assertNotNull(AlpineEnvironmentManager.validateHttpsRootfsUrl("https://127.0.0.1/alpine.tar.gz"))
        assertNotNull(AlpineEnvironmentManager.validateHttpsRootfsUrl("https://192.168.1.5/alpine.tar.gz"))
        assertNotNull(AlpineEnvironmentManager.validateHttpsRootfsUrl("https://evil.example.com/alpine.tar.gz"))
    }

    @Test
    fun `extractRootfsTarGzStream rejects Tar-Slip traversal entries`() {
        val alpineDir = File(tempFolder.root, "alpine_slip")
        val manager = AlpineEnvironmentManager(alpineDir)
        val evilTarGz = buildTarGzBytes(
            mapOf(
                "etc/alpine-release" to "3.21.3\n",
                "../escaped.txt" to "pwned"
            )
        )

        val result = manager.extractRootfsTarGzStream(ByteArrayInputStream(evilTarGz))
        assertTrue("Expected Tar-Slip archive to fail", result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("Tar-Slip", ignoreCase = true) == true)
        assertFalse(File(tempFolder.root, "escaped.txt").exists())
    }

    @Test
    fun `extractRootfsTarGzStream writes DNS and HTTPS apk repos, falls back without proot, and uninstalls cleanly`() {
        val alpineDir = File(tempFolder.root, "alpine_ok")
        val manager = AlpineEnvironmentManager(alpineDir)
        val validTarGz = buildTarGzBytes(
            mapOf(
                "etc/alpine-release" to "3.21.3\n",
                "bin/sh" to "#!/bin/sh\n"
            )
        )

        val installRes = manager.extractRootfsTarGzStream(ByteArrayInputStream(validTarGz))
        assertTrue("Valid rootfs should install: ${installRes.exceptionOrNull()}", installRes.isSuccess)
        val state = manager.inspectState()
        assertTrue(state.isRootfsInstalled)
        assertEquals("3.21.3", state.alpineReleaseVersion)
        assertFalse(state.hasProotBinary)
        assertEquals(AlpineInstallStage.READY_ROOTFS_ONLY, state.stage)

        val resolv = File(alpineDir, "rootfs/etc/resolv.conf").readText(StandardCharsets.UTF_8)
        assertTrue(resolv.contains("nameserver 8.8.8.8"))
        assertTrue(resolv.contains("nameserver 1.1.1.1"))

        val repos = File(alpineDir, "rootfs/etc/apk/repositories").readText(StandardCharsets.UTF_8)
        assertTrue(repos.contains("https://dl-cdn.alpinelinux.org/alpine/"))

        // Without proot installed, launch plan gracefully falls back to /system/bin/sh
        val plan = manager.buildShellLaunchPlan(tempFolder.root)
        assertFalse(plan.useProot)
        assertTrue(plan.bannerMessage.contains("proot", ignoreCase = true))

        // 1-tap uninstall cleanly deletes filesDir/alpine/
        assertTrue(manager.uninstallAlpine())
        val afterUninstall = manager.inspectState()
        assertFalse(afterUninstall.isRootfsInstalled)
        assertFalse(alpineDir.exists())
    }

    private fun buildTarGzBytes(entries: Map<String, String>): ByteArray {
        val bos = ByteArrayOutputStream()
        GzipCompressorOutputStream(bos).use { gzos ->
            TarArchiveOutputStream(gzos).use { tos ->
                tos.setLongFileMode(TarArchiveOutputStream.LONGFILE_POSIX)
                for ((name, body) in entries) {
                    val bytes = body.toByteArray(StandardCharsets.UTF_8)
                    val entry = TarArchiveEntry(name)
                    entry.size = bytes.size.toLong()
                    tos.putArchiveEntry(entry)
                    tos.write(bytes)
                    tos.closeArchiveEntry()
                }
            }
        }
        return bos.toByteArray()
    }
}
