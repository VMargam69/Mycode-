package com.example.patchforge.plugin.toolchain

import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream
import org.apache.commons.compress.compressors.xz.XZCompressorOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets

class TarXzToolchainTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun buildTarXzBytes(entries: Map<String, String>): ByteArray {
        val rawOut = ByteArrayOutputStream()
        XZCompressorOutputStream(rawOut).use { xzOut ->
            TarArchiveOutputStream(xzOut).use { tarOut ->
                tarOut.setLongFileMode(TarArchiveOutputStream.LONGFILE_POSIX)
                for ((name, content) in entries) {
                    val bytes = content.toByteArray(StandardCharsets.UTF_8)
                    val entry = TarArchiveEntry(name)
                    entry.size = bytes.size.toLong()
                    entry.mode = 0b111_101_101 // 0755 executable
                    tarOut.putArchiveEntry(entry)
                    tarOut.write(bytes)
                    tarOut.closeArchiveEntry()
                }
            }
        }
        return rawOut.toByteArray()
    }

    @Test
    fun importValidTarXzExtractsNdkAndMarksSlotInstalled() {
        val manager = ToolchainManager(tempFolder.newFolder("toolchains"))
        val tarXz = buildTarXzBytes(
            mapOf(
                "android-ndk-r29/ndk-build" to "#!/bin/sh\necho ndk-build\n",
                "android-ndk-r29/cmake/bin/cmake" to "#!/bin/sh\necho cmake\n"
            )
        )

        val extracted = manager.importArchiveStream(
            slot = ToolchainSlot.ANDROID_NDK_ARM64,
            fileName = "android-ndk-r29-aarch64.tar.xz",
            inputStream = ByteArrayInputStream(tarXz)
        )

        assertEquals(2, extracted)
        val status = manager.inspectSlot(ToolchainSlot.ANDROID_NDK_ARM64)
        assertTrue("NDK slot should be installed after .tar.xz import", status.isInstalled)
        assertTrue("Missing markers should be empty", status.missingMarkers.isEmpty())
        assertTrue("resolveNdkHome should locate extracted NDK root", manager.resolveNdkHome() != null)
    }

    @Test
    fun importTarXzRejectsTarSlipPathTraversal() {
        val manager = ToolchainManager(tempFolder.newFolder("toolchains_slip"))
        val maliciousTarXz = buildTarXzBytes(
            mapOf(
                "../../evil_escape.sh" to "#!/bin/sh\necho pwned\n"
            )
        )

        try {
            manager.importArchiveStream(
                slot = ToolchainSlot.ANDROID_NDK_ARM64,
                fileName = "evil-ndk.tar.xz",
                inputStream = ByteArrayInputStream(maliciousTarXz)
            )
            fail("Expected SecurityException for Tar-Slip entry")
        } catch (_: SecurityException) {
            // Expected
        }

        val status = manager.inspectSlot(ToolchainSlot.ANDROID_NDK_ARM64)
        assertFalse("Slot must remain uninstalled after rejected Tar-Slip archive", status.isInstalled)
    }
}
