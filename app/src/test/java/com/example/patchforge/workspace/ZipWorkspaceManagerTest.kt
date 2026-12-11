package com.example.patchforge.workspace

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ZipWorkspaceManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `round-trip ZIP export and import preserves directory hierarchy and Odia UTF-8 text`() {
        val srcDir = tempFolder.newFolder("src_project")
        val odiaCode = "val msg = \"ନମସ୍କାର\u200Dଓଡ଼ିଶା\u200C\"\n"

        ZipWorkspaceManager.writeFileAtomic(srcDir, "app/src/main/java/Main.kt", odiaCode)
        ZipWorkspaceManager.writeFileAtomic(srcDir, "app/src/main/cpp/engine.cpp", "int main() { return 0; }\n")
        // Ignored directories should be excluded from export and scan
        File(srcDir, ".git/config").apply { parentFile?.mkdirs(); writeText("secret") }
        File(srcDir, "build/outputs/a.txt").apply { parentFile?.mkdirs(); writeText("artifact") }

        val zipBytes = ByteArrayOutputStream()
        val exportedCount = ZipWorkspaceManager.exportDirectoryToZip(srcDir, zipBytes)
        assertEquals(2, exportedCount)

        val dstDir = tempFolder.newFolder("imported_project")
        val importedCount = ZipWorkspaceManager.extractZipToDirectory(
            ByteArrayInputStream(zipBytes.toByteArray()),
            dstDir
        )
        assertEquals(2, importedCount)

        val relPaths = ZipWorkspaceManager.listAllRelativeFilePaths(dstDir)
        assertEquals(listOf("app/src/main/cpp/engine.cpp", "app/src/main/java/Main.kt"), relPaths.sorted())
        assertEquals(odiaCode, ZipWorkspaceManager.readFileUtf8(dstDir, "app/src/main/java/Main.kt"))
        assertFalse(File(dstDir, ".git/config").exists())
        assertFalse(File(dstDir, "build/outputs/a.txt").exists())
    }

    @Test
    fun `blocks Zip-Slip path traversal attacks`() {
        val maliciousZip = ByteArrayOutputStream()
        ZipOutputStream(maliciousZip).use { zos ->
            zos.putNextEntry(ZipEntry("../../escaped_evil.txt"))
            zos.write("pwned".toByteArray(StandardCharsets.UTF_8))
            zos.closeEntry()
        }

        val targetDir = tempFolder.newFolder("safe_workspace")
        try {
            ZipWorkspaceManager.extractZipToDirectory(
                ByteArrayInputStream(maliciousZip.toByteArray()),
                targetDir
            )
            fail("Expected SecurityException for Zip-Slip traversal entry")
        } catch (expected: SecurityException) {
            assertTrue(expected.message.orEmpty().contains("Zip-Slip"))
        }

        assertFalse(File(tempFolder.root, "escaped_evil.txt").exists())
    }
}
