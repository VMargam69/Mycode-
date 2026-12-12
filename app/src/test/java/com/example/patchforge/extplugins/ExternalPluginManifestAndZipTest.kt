package com.example.patchforge.extplugins

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ExternalPluginManifestAndZipTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `valid plugin json parses cleanly and rejects invalid id or unsupported permissions`() {
        val validJson = """
            {
              "id": "community.json-tools",
              "name": "JSON Tools",
              "version": "1.2.0",
              "author": "PatchForge",
              "description": "Format JSON",
              "type": "web_tool",
              "entry": "index.html",
              "icon": "🧩",
              "permissions": ["editor.read", "editor.write", "toast"],
              "minAppVersion": "1.0.0"
            }
        """.trimIndent()
        val ok = ExternalPluginManifest.parseAndValidate(validJson)
        assertTrue(ok.isSuccess)
        assertEquals("community.json-tools", ok.getOrThrow().id)
        assertEquals(ExternalPluginType.WEB_TOOL, ok.getOrThrow().pluginType)
        assertEquals(3, ok.getOrThrow().parsedPermissions.size)

        val badId = validJson.replace("community.json-tools", "../evil-id")
        assertTrue(ExternalPluginManifest.parseAndValidate(badId).isFailure)

        val badPerm = validJson.replace("editor.read", "filesystem.root")
        assertTrue(ExternalPluginManifest.parseAndValidate(badPerm).isFailure)
    }

    @Test
    fun `zip installer blocks zip slip path traversal and executable dcl binaries`() {
        val installer = ExternalPluginInstaller(tempFolder.newFolder("plugins"))

        val zipSlipBytes = makeZip(
            mapOf(
                "plugin.json" to minimalWebManifest("test.slip"),
                "../escape.txt" to "pwned",
                "index.html" to "<h1>ok</h1>"
            )
        )
        val slipRes = installer.installFromZipStream(ByteArrayInputStream(zipSlipBytes), "local:slip.zip")
        assertTrue("Zip-Slip must be rejected", slipRes.isFailure)
        assertTrue(slipRes.exceptionOrNull()?.message.orEmpty().contains("Zip-Slip", ignoreCase = true))

        val dexBytes = makeZip(
            mapOf(
                "plugin.json" to minimalWebManifest("test.dex"),
                "index.html" to "<h1>ok</h1>",
                "payload.dex" to "dex035"
            )
        )
        val dexRes = installer.installFromZipStream(ByteArrayInputStream(dexBytes), "local:dex.zip")
        assertTrue("DCL .dex binary must be rejected", dexRes.isFailure)
        assertTrue(dexRes.exceptionOrNull()?.message.orEmpty().contains("Executable", ignoreCase = true))
    }

    @Test
    fun `zip installer verifies sha256 checksum, enforces 10MB cap, and supports atomic lifecycle`() {
        val installer = ExternalPluginInstaller(tempFolder.newFolder("plugins_lifecycle"))
        val sampleBytes = installer.buildSampleJsonFormatterPluginZipBytes()
        val goodSha = ExternalPluginInstaller.computeSha256Hex(sampleBytes)
        val wrongSha = "0".repeat(64)

        val mismatchRes = installer.installFromZipStream(
            ByteArrayInputStream(sampleBytes),
            "local:sample.zip",
            expectedSha256 = wrongSha
        )
        assertTrue("Mismatched SHA-256 must fail", mismatchRes.isFailure)

        val okRes = installer.installFromZipStream(
            ByteArrayInputStream(sampleBytes),
            "local:sample.zip",
            expectedSha256 = goodSha
        )
        assertTrue("Matching SHA-256 must succeed", okRes.isSuccess)
        val installed = okRes.getOrThrow()
        assertEquals("sample.json-formatter", installed.id)
        assertTrue(installed.enabled)
        assertNotNull(installer.readPluginFileUtf8(installed, "index.html"))

        // Toggle disable & verify persisted
        assertTrue(installer.setPluginEnabled(installed.id, false))
        assertFalse(installer.listInstalledPlugins().first { it.id == installed.id }.enabled)

        // Also verify sample Dracula theme ZIP installs cleanly
        val themeRes = installer.installFromZipStream(
            ByteArrayInputStream(installer.buildSampleDraculaThemePluginZipBytes()),
            "local:dracula.zip"
        )
        assertTrue(themeRes.isSuccess)
        assertEquals(ExternalPluginType.THEME, themeRes.getOrThrow().pluginType)

        // Uninstall cleanly
        assertTrue(installer.uninstallPlugin(installed.id))
        assertTrue(installer.listInstalledPlugins().none { it.id == installed.id })

        // Verify 10 MB archive cap rejects oversized streams immediately
        val oversizedStream = object : java.io.InputStream() {
            private var remaining = ExternalPluginInstaller.MAX_ARCHIVE_BYTES + 4096L
            override fun read(): Int = if (remaining-- > 0) 0 else -1
            override fun read(b: ByteArray, off: Int, len: Int): Int {
                if (remaining <= 0) return -1
                val toRead = minOf(len.toLong(), remaining).toInt()
                remaining -= toRead
                return toRead
            }
        }
        val capRes = installer.installFromZipStream(oversizedStream, "local:huge.zip")
        assertTrue("Archive > 10 MB must be rejected", capRes.isFailure)
        assertTrue(capRes.exceptionOrNull()?.message.orEmpty().contains("10 MB"))
    }

    private fun minimalWebManifest(id: String): String = """
        {
          "id": "$id",
          "name": "Test Plugin",
          "version": "1.0.0",
          "author": "Tester",
          "type": "web_tool",
          "entry": "index.html",
          "permissions": ["editor.read"]
        }
    """.trimIndent()

    private fun makeZip(files: Map<String, String>): ByteArray {
        val bos = ByteArrayOutputStream()
        ZipOutputStream(bos).use { zos ->
            for ((name, body) in files) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(body.toByteArray(StandardCharsets.UTF_8))
                zos.closeEntry()
            }
        }
        return bos.toByteArray()
    }
}
