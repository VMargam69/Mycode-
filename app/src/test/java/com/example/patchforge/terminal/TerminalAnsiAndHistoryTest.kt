package com.example.patchforge.terminal

import com.example.patchforge.plugin.toolchain.ToolchainManager
import com.example.patchforge.plugin.toolchain.ToolchainSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class TerminalAnsiAndHistoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun ansiParser_parses16ColorsBoldResetAndPreservesOdiaIndicText() {
        val raw = "\u001B[1;32mBUILD SUCCESS\u001B[0m — \u001B[91mଓଡ଼ିଆ_\u200Dଟେଷ୍ଟ_\u200C\u001B[0m"
        val spans = TerminalAnsiParser.parseLine(raw)
        assertEquals(3, spans.size)

        assertEquals("BUILD SUCCESS", spans[0].text)
        assertTrue(spans[0].bold)
        assertEquals(0xFF34D399.toInt(), spans[0].fgArgb)

        assertEquals(" — ", spans[1].text)
        assertEquals(false, spans[1].bold)
        assertNull(spans[1].fgArgb)

        assertEquals("ଓଡ଼ିଆ_\u200Dଟେଷ୍ଟ_\u200C", spans[2].text)
        assertEquals(0xFFFCA5A5.toInt(), spans[2].fgArgb)
        assertTrue(spans[2].text.contains('\u200D'))
        assertTrue(spans[2].text.contains('\u200C'))

        assertEquals("BUILD SUCCESS — ଓଡ଼ିଆ_\u200Dଟେଷ୍ଟ_\u200C", TerminalAnsiParser.stripAnsi(raw))

        // Stderr lines default to red tint when no explicit SGR code is present
        val errSpans = TerminalAnsiParser.parseLine("error: command not found", isStderr = true)
        assertEquals(1, errSpans.size)
        assertEquals(0xFFF87171.toInt(), errSpans[0].fgArgb)
    }

    @Test
    fun ringBuffer_capsStrictlyAt3000LinesAndEvictsOldest() {
        val buffer = TerminalLineRingBuffer(maxLines = TerminalLineRingBuffer.DEFAULT_MAX_LINES)
        for (i in 1..3_250) {
            buffer.append("line-$i")
        }
        assertEquals(3_000, buffer.size)
        val snap = buffer.snapshot()
        assertEquals(3_000, snap.size)
        assertEquals("line-251", snap.first().rawText)
        assertEquals("line-3250", snap.last().rawText)
    }

    @Test
    fun commandHistory_capsAt50_navigatesUpDownWithDraftRestore_andRoundTripsJson() {
        val history = TerminalCommandHistory(maxEntries = 50)
        for (i in 1..60) {
            history.record("echo step-$i")
        }
        assertEquals(50, history.entries().size)
        assertEquals("echo step-11", history.entries().first())
        assertEquals("echo step-60", history.entries().last())

        // Navigate up twice from a half-typed draft, then back down to restore draft
        assertEquals("echo step-60", history.previous("ls -la "))
        assertEquals("echo step-59", history.previous("ignored"))
        assertEquals("echo step-60", history.next())
        assertEquals("ls -la ", history.next())
        assertNull(history.next())

        // Persist & reload via JSON
        val json = history.serializeToJson()
        val restored = TerminalCommandHistory(maxEntries = 50)
        restored.loadFromJson(json)
        assertEquals(history.entries(), restored.entries())
    }

    @Test
    fun toolchainManager_exposesOptionalAlpineSlotAndCollectsExecutableBinDirs() {
        val root = tempFolder.newFolder("toolchains")
        val manager = ToolchainManager(root)

        val alpineDir = manager.slotDir(ToolchainSlot.ALPINE_ROOTFS_OPTIONAL)
        File(alpineDir, "etc/alpine-release").apply {
            parentFile?.mkdirs()
            writeText("3.21.3\n")
        }
        File(alpineDir, "bin").mkdirs()

        val jdkBin = File(manager.slotDir(ToolchainSlot.OPENJDK_17), "bin").apply {
            mkdirs()
            File(this, "java").writeText("#!/bin/sh\n")
        }

        val verification = manager.verifySlot(ToolchainSlot.ALPINE_ROOTFS_OPTIONAL)
        assertTrue(verification.isValid)
        assertNotNull(ToolchainSlot.ALPINE_ROOTFS_OPTIONAL.defaultDownloadUrl)
        assertTrue(ToolchainSlot.ALPINE_ROOTFS_OPTIONAL.defaultDownloadUrl.startsWith("https://"))

        val binDirs = manager.collectExecutableBinDirs()
        assertTrue(binDirs.any { File(it).canonicalPath == File(alpineDir, "bin").canonicalPath })
        assertTrue(binDirs.any { File(it).canonicalPath == jdkBin.canonicalPath })
    }
}
