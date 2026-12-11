package com.example.patchforge.plugin.local

import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipInputStream

data class ElfAlignmentReport(
    val checkedLibraries: List<String>,
    val unalignedLibraries: List<String>
) {
    val isCompliant16Kb: Boolean
        get() = unalignedLibraries.isEmpty()
}

/**
 * Pure-Kotlin ELF binary header inspector that scans `.so` native libraries inside a built
 * `.apk` or `.aab` archive and verifies every `PT_LOAD` segment has `p_align >= 16384` (0x4000).
 */
object ElfAlignmentChecker {

    private const val PAGE_16KB = 16_384L

    fun inspectArchive(artifactFile: File): ElfAlignmentReport {
        val checked = ArrayList<String>()
        val unaligned = ArrayList<String>()
        if (!artifactFile.exists() || !artifactFile.isFile) {
            return ElfAlignmentReport(checked, unaligned)
        }

        ZipInputStream(BufferedInputStream(FileInputStream(artifactFile))).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory && entry.name.endsWith(".so")) {
                    checked.add(entry.name)
                    val headerBytes = readUpTo(zis, 65_536)
                    if (!isElf16KbAligned(headerBytes)) {
                        unaligned.add(entry.name)
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return ElfAlignmentReport(checked, unaligned)
    }

    fun isElf16KbAligned(bytes: ByteArray): Boolean {
        if (bytes.size < 64) return false
        // Verify ELF magic: 0x7F 'E' 'L' 'F'
        if (bytes[0] != 0x7F.toByte() || bytes[1] != 'E'.code.toByte() ||
            bytes[2] != 'L'.code.toByte() || bytes[3] != 'F'.code.toByte()
        ) {
            return false
        }
        val elfClass = bytes[4].toInt() // 1 = 32-bit, 2 = 64-bit
        val littleEndian = bytes[5].toInt() == 1
        val bb = ByteBuffer.wrap(bytes).order(
            if (littleEndian) ByteOrder.LITTLE_ENDIAN else ByteOrder.BIG_ENDIAN
        )

        if (elfClass == 2) {
            // ELF64: e_phoff @ 32 (8 bytes), e_phentsize @ 54 (2), e_phnum @ 56 (2)
            val phOff = bb.getLong(32).toInt()
            val phEntSize = bb.getShort(54).toInt() and 0xFFFF
            val phNum = bb.getShort(56).toInt() and 0xFFFF
            var foundLoad = false
            for (i in 0 until phNum) {
                val off = phOff + i * phEntSize
                if (off + 56 > bytes.size) break
                val pType = bb.getInt(off)
                if (pType == 1) { // PT_LOAD
                    foundLoad = true
                    val pAlign = bb.getLong(off + 48)
                    if (pAlign < PAGE_16KB || (pAlign % PAGE_16KB) != 0L) return false
                }
            }
            return foundLoad
        } else if (elfClass == 1) {
            // 32-bit ARMv7 doesn't require 16 KB pages, treat valid ELF32 as compliant
            return true
        }
        return false
    }

    private fun readUpTo(input: ZipInputStream, maxBytes: Int): ByteArray {
        val out = ByteArray(maxBytes)
        var total = 0
        while (total < maxBytes) {
            val n = input.read(out, total, maxBytes - total)
            if (n <= 0) break
            total += n
        }
        return if (total == maxBytes) out else out.copyOf(total)
    }
}
