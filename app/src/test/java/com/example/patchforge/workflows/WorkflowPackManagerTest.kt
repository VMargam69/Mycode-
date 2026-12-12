package com.example.patchforge.workflows

import com.example.patchforge.history.AtomicUndoManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class WorkflowPackManagerTest {

    private fun buildZipBytes(entries: Map<String, String>): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            for ((name, content) in entries) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(content.toByteArray(StandardCharsets.UTF_8))
                zos.closeEntry()
            }
        }
        return baos.toByteArray()
    }

    private fun sha256Hex(bytes: ByteArray): String {
        return MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString("") { "%02x".format(it.toInt() and 0xFF) }
    }

    private fun validManifestJson(id: String = "play-release-pack"): String = """
        {
          "id": "$id",
          "name": "Play Store Release Pack",
          "version": "1.2.0",
          "description": "Builds signed .aab with 16 KB ELF verification.",
          "author": "PatchForge Community",
          "buildFormat": "aab",
          "workflowPath": "workflows/play-aab-release.yml"
        }
    """.trimIndent()

    @Test
    fun validateCdnUrl_allowsTrustedHttpsHostsAndRejectsUnsafeUrls() {
        assertNull(WorkflowPackManager.validateCdnUrl("https://cdn.jsdelivr.net/gh/user/repo@main/pack.zip"))
        assertNull(WorkflowPackManager.validateCdnUrl("https://raw.githubusercontent.com/user/repo/main/pack.zip"))
        assertNull(WorkflowPackManager.validateCdnUrl("https://github.com/user/repo/releases/download/v1.0/pack.zip"))
        assertNull(WorkflowPackManager.validateCdnUrl("https://codeload.github.com/user/repo/zip/refs/heads/main"))

        assertNotNull(WorkflowPackManager.validateCdnUrl("http://github.com/user/repo/pack.zip"))
        assertNotNull(WorkflowPackManager.validateCdnUrl("file:///etc/passwd"))
        assertNotNull(WorkflowPackManager.validateCdnUrl("https://127.0.0.1/pack.zip"))
        assertNotNull(WorkflowPackManager.validateCdnUrl("https://192.168.1.10/pack.zip"))
        assertNotNull(WorkflowPackManager.validateCdnUrl("https://evil.example.com/pack.zip"))
        assertNotNull(WorkflowPackManager.validateCdnUrl("https://user:pass@github.com/user/repo/pack.zip"))
    }

    @Test
    fun importValidZip_verifiesSha256_togglesAndAppliesWithAtomicUndo() {
        val rootDir = Files.createTempDirectory("pf_wf_packs_").toFile()
        val workspaceDir = Files.createTempDirectory("pf_wf_ws_").toFile()
        try {
            val yamlContent = "name: Play AAB CI\non: workflow_dispatch\njobs:\n  build:\n    runs-on: ubuntu-latest\n"
            val zipBytes = buildZipBytes(
                mapOf(
                    "manifest.json" to validManifestJson(),
                    "workflows/play-aab-release.yml" to yamlContent
                )
            )
            val goodSha = sha256Hex(zipBytes)
            val manager = WorkflowPackManager(rootDir)

            // Mismatched SHA-256 must fail
            val badShaResult = manager.importFromZipStream(
                inputStream = ByteArrayInputStream(zipBytes),
                sourceLabel = "local.zip",
                expectedSha256 = "0".repeat(64)
            )
            assertTrue(badShaResult.isFailure)
            assertTrue(badShaResult.exceptionOrNull() is SecurityException)

            // Matching SHA-256 must succeed
            val okResult = manager.importFromZipStream(
                inputStream = ByteArrayInputStream(zipBytes),
                sourceLabel = "local.zip",
                expectedSha256 = goodSha
            )
            assertTrue(okResult.isSuccess)
            val pack = okResult.getOrThrow()
            assertEquals("play-release-pack", pack.manifest.id)
            assertEquals(WorkflowBuildFormat.AAB, pack.manifest.buildFormat)
            assertEquals(goodSha, pack.sha256Hex)
            assertTrue(pack.enabled)

            // Toggle disable -> re-enable
            assertTrue(manager.setPackEnabled(pack.manifest.id, false))
            assertFalse(manager.listInstalledPacks().first().enabled)
            assertTrue(manager.setPackEnabled(pack.manifest.id, true))
            assertTrue(manager.listInstalledPacks().first().enabled)

            // 1-Click Apply into project workspace via AtomicUndoManager + clean Undo rollback
            val mutation = manager.buildApplyWorkflowMutation(pack)
            assertNotNull(mutation)
            val (relPath, content) = mutation!!
            assertEquals(".github/workflows/play-aab-release.yml", relPath)
            assertEquals(yamlContent, content)

            val undoManager = AtomicUndoManager()
            val targetFile = File(workspaceDir, relPath)
            val snap = undoManager.applyBatch(
                label = "Apply Workflow Pack",
                mutations = mapOf(relPath to content),
                readFileOrNull = { p -> File(workspaceDir, p).takeIf { it.isFile }?.readText() },
                writeFileAtomic = { p, text ->
                    File(workspaceDir, p).apply { parentFile?.mkdirs() }.writeText(text)
                }
            )
            assertNotNull(snap)
            assertTrue(targetFile.isFile)
            assertEquals(yamlContent, targetFile.readText())

            // Undo must cleanly delete the newly injected workflow file
            val restored = undoManager.undo(
                writeFileAtomic = { p, text ->
                    File(workspaceDir, p).apply { parentFile?.mkdirs() }.writeText(text)
                },
                deleteFile = { p -> File(workspaceDir, p).delete() }
            )
            assertTrue(relPath in restored)
            assertFalse(targetFile.exists())
        } finally {
            rootDir.deleteRecursively()
            workspaceDir.deleteRecursively()
        }
    }

    @Test
    fun importZip_blocksZipSlipPathTraversalAndLeavesNothingOutside() {
        val parentDir = Files.createTempDirectory("pf_wf_zipslip_").toFile()
        val packsDir = File(parentDir, "workflow_packs").apply { mkdirs() }
        try {
            val maliciousZip = buildZipBytes(
                mapOf(
                    "manifest.json" to validManifestJson("evil-pack"),
                    "workflows/../../escaped.sh" to "echo pwned"
                )
            )
            val manager = WorkflowPackManager(packsDir)
            val result = manager.importFromZipStream(
                inputStream = ByteArrayInputStream(maliciousZip),
                sourceLabel = "malicious.zip"
            )
            assertTrue("Zip-Slip archive must be rejected", result.isFailure)
            assertTrue(result.exceptionOrNull() is SecurityException)
            assertFalse(File(parentDir, "escaped.sh").exists())
            assertTrue(manager.listInstalledPacks().isEmpty())
        } finally {
            parentDir.deleteRecursively()
        }
    }
}
