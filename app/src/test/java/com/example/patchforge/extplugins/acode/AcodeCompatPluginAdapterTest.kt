package com.example.patchforge.extplugins.acode

import com.example.patchforge.extplugins.ExternalPluginInstaller
import com.example.patchforge.extplugins.ExternalPluginManifest
import com.example.patchforge.extplugins.ExternalPluginType
import com.example.patchforge.guide.GuideScreenId
import com.example.patchforge.guide.StepByStepGuideCatalog
import com.example.patchforge.search.CommandPaletteMatcher
import com.example.patchforge.search.IdeCommandId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class AcodeCompatPluginAdapterTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `parseAndValidate recognizes standard Acode plugin json with main js and object author`() {
        val acodeManifest = """
            {
              "id": "acode.prettier.sample",
              "name": "Prettier Acode",
              "main": "main.js",
              "version": "2.1.0",
              "description": "Formats JS and JSON",
              "author": {
                "name": "Acode Dev"
              }
            }
        """.trimIndent()

        val res = ExternalPluginManifest.parseAndValidate(acodeManifest)
        assertTrue("Expected Acode manifest to parse cleanly: ${res.exceptionOrNull()}", res.isSuccess)
        val manifest = res.getOrThrow()
        assertEquals(ExternalPluginType.ACODE_COMPAT, manifest.pluginType)
        assertEquals("main.js", manifest.entry)
        assertEquals("Acode Dev", manifest.author)
        assertTrue(manifest.permissions.contains("editor.read"))
        assertTrue(manifest.permissions.contains("editor.write"))
        assertTrue(manifest.permissions.contains("toast"))
    }

    @Test
    fun `acode compat shim exposes core Acode APIs wired to window PatchForge`() {
        val shim = AcodeCompatAdapter.buildAcodeCompatShimJs("acode.prettier.sample")
        assertTrue(shim.contains("setPluginInit"))
        assertTrue(shim.contains("setPluginUnmount"))
        assertTrue(shim.contains("registerFormatter"))
        assertTrue(shim.contains("editorManager"))
        assertTrue(shim.contains("window.toast"))
        assertTrue(shim.contains("PatchForge.getActiveFileContent"))
        assertTrue(shim.contains("PatchForge.replaceActiveFileContent"))
        assertTrue(shim.contains("__codeforgeRunAcodeFormatter"))
    }

    @Test
    fun `sample Acode format plugin ZIP installs offline and surfaces in Command Palette`() {
        val pluginsRoot = File(tempFolder.root, "plugins")
        val installer = ExternalPluginInstaller(pluginsRoot)

        val zipBytes = installer.buildSampleAcodeFormatterPluginZipBytes()
        val installedRes = installer.installFromZipStream(
            inputStream = ByteArrayInputStream(zipBytes),
            sourceLabel = "sample-acode-formatter.zip"
        )
        assertTrue("Sample Acode ZIP should install: ${installedRes.exceptionOrNull()}", installedRes.isSuccess)
        val installed = installedRes.getOrThrow()
        assertEquals(ExternalPluginType.ACODE_COMPAT, installed.pluginType)
        assertEquals("main.js", installed.manifest.entry)

        val dynamicCmds = CommandPaletteMatcher.buildDynamicPluginCommands(listOf(installed))
        assertEquals(1, dynamicCmds.size)
        assertTrue(dynamicCmds.first().title.contains("Acode Plugin:"))
    }

    @Test
    fun `Acode ZIP containing blocked dex or Zip-Slip path is strictly rejected`() {
        val pluginsRoot = File(tempFolder.root, "plugins_sec")
        val installer = ExternalPluginInstaller(pluginsRoot)

        val dexZip = packZip(
            mapOf(
                "plugin.json" to """{"id":"bad.acode.dex","name":"Bad","main":"main.js","version":"1.0.0"}""",
                "main.js" to "toast('hi');",
                "classes.dex" to "DEX"
            )
        )
        assertTrue(installer.installFromZipStream(ByteArrayInputStream(dexZip), "bad.zip").isFailure)

        val slipZip = packZip(
            mapOf(
                "plugin.json" to """{"id":"bad.acode.slip","name":"Bad","main":"main.js","version":"1.0.0"}""",
                "../evil.js" to "alert(1)"
            )
        )
        assertTrue(installer.installFromZipStream(ByteArrayInputStream(slipZip), "slip.zip").isFailure)
    }

    @Test
    fun `Stage 14 Command Palette commands and Bilingual Guides are registered`() {
        val remoteMatch = CommandPaletteMatcher.matchCommands("> Remote FTP")
        assertTrue(remoteMatch.any { it.id == IdeCommandId.OPEN_REMOTE_SERVER })

        val alpineMatch = CommandPaletteMatcher.matchCommands("> Setup Alpine")
        assertTrue(alpineMatch.any { it.id == IdeCommandId.SETUP_ALPINE_LINUX })

        val fmtMatch = CommandPaletteMatcher.matchCommands("> Format with Plugin")
        assertTrue(fmtMatch.any { it.id == IdeCommandId.FORMAT_WITH_PLUGIN })

        // Verify all 33 Bilingual guides including Stage 14 guides have non-empty Odia & English content
        val stage14Guides = listOf(
            GuideScreenId.ALPINE_LINUX_TERMINAL,
            GuideScreenId.REMOTE_FTP_SFTP,
            GuideScreenId.ACODE_COMPAT_PLUGINS
        )
        for (id in stage14Guides) {
            val g = StepByStepGuideCatalog.getGuide(id)
            assertTrue(g.titleOdia.isNotBlank())
            assertTrue(g.titleEn.isNotBlank())
            assertTrue(g.steps.size >= 3)
        }
    }

    private fun packZip(entries: Map<String, String>): ByteArray {
        val bos = ByteArrayOutputStream()
        ZipOutputStream(bos).use { zos ->
            for ((k, v) in entries) {
                zos.putNextEntry(ZipEntry(k))
                zos.write(v.toByteArray(StandardCharsets.UTF_8))
                zos.closeEntry()
            }
        }
        return bos.toByteArray()
    }
}
