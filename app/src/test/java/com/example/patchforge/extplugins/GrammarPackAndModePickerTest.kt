package com.example.patchforge.extplugins

import org.junit.Assert.assertEquals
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

class GrammarPackAndModePickerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun additionalLanguageModesPack_installsCleanlyAndResolvesExactFilenamesExtensionsAndOverrides() {
        val pluginsRoot = tempFolder.newFolder("plugins")
        val installer = ExternalPluginInstaller(pluginsRoot)

        val zipBytes = installer.buildAdditionalLanguageModesPackZipBytes()
        val installed = installer.installFromZipStream(
            inputStream = ByteArrayInputStream(zipBytes),
            sourceLabel = "test-offline-zip"
        ).getOrThrow()

        assertEquals(ExternalPluginType.GRAMMAR_PACK, installed.pluginType)
        assertEquals(25, installed.manifest.languages.size)

        val grammars = ExternalGrammarLoader.loadGrammarsFromPlugin(installed) { relPath ->
            installer.readPluginFileUtf8(installed, relPath)
        }
        assertEquals(25, grammars.size)

        val byFilename = linkedMapOf<String, ExternalGrammarSpec>()
        val byExt = linkedMapOf<String, ExternalGrammarSpec>()
        grammars.forEach { spec ->
            spec.exactFilenames.forEach { fn ->
                byFilename[fn] = spec
                byFilename[fn.lowercase()] = spec
            }
            spec.fileExtensions.forEach { ext ->
                byExt[ext.lowercase()] = spec
            }
        }

        // Exact filename matching
        val makefile = ExternalGrammarLoader.resolveGrammarForFile("Makefile", null, grammars, byFilename, byExt)
        assertNotNull(makefile)
        assertEquals("makefile", makefile?.id)

        val cmake = ExternalGrammarLoader.resolveGrammarForFile("app/src/main/cpp/CMakeLists.txt", null, grammars, byFilename, byExt)
        assertNotNull(cmake)
        assertEquals("cmake", cmake?.id)

        val dockerfile = ExternalGrammarLoader.resolveGrammarForFile("Dockerfile", null, grammars, byFilename, byExt)
        assertNotNull(dockerfile)
        assertEquals("dockerfile", dockerfile?.id)

        val gitignore = ExternalGrammarLoader.resolveGrammarForFile(".gitignore", null, grammars, byFilename, byExt)
        assertNotNull(gitignore)
        assertEquals("gitignore", gitignore?.id)

        // Extension matching
        val yaml = ExternalGrammarLoader.resolveGrammarForFile("build-apk.yml", null, grammars, byFilename, byExt)
        assertEquals("yaml", yaml?.id)
        val python = ExternalGrammarLoader.resolveGrammarForFile("script.py", null, grammars, byFilename, byExt)
        assertEquals("python", python?.id)
        val rust = ExternalGrammarLoader.resolveGrammarForFile("lib.rs", null, grammars, byFilename, byExt)
        assertEquals("rust", rust?.id)
        val sql = ExternalGrammarLoader.resolveGrammarForFile("schema.sql", null, grammars, byFilename, byExt)
        assertEquals("sql", sql?.id)
        val svelte = ExternalGrammarLoader.resolveGrammarForFile("App.svelte", null, grammars, byFilename, byExt)
        assertEquals("svelte", svelte?.id)

        // Manual override takes highest precedence over exact filename and extension
        val overridden = ExternalGrammarLoader.resolveGrammarForFile(
            fileName = "Makefile",
            manualModeId = "python",
            allGrammars = grammars,
            byFilename = byFilename,
            byExt = byExt
        )
        assertEquals("python", overridden?.id)
    }

    @Test
    fun grammarPackManifestValidation_rejectsEmptyLanguagesAndPathTraversal() {
        val emptyLanguagesManifest = """
            {
              "id": "bad.empty-pack",
              "name": "Empty Pack",
              "version": "1.0.0",
              "type": "grammar_pack",
              "entry": "plugin.json",
              "languages": []
            }
        """.trimIndent()
        assertTrue(ExternalPluginManifest.parseAndValidate(emptyLanguagesManifest).isFailure)

        val traversalManifest = """
            {
              "id": "bad.traversal-pack",
              "name": "Traversal Pack",
              "version": "1.0.0",
              "type": "grammar_pack",
              "entry": "plugin.json",
              "languages": [
                {
                  "id": "yaml",
                  "name": "YAML",
                  "extensions": ["yml"],
                  "entry": "../evil.tmLanguage.json"
                }
              ]
            }
        """.trimIndent()
        assertTrue(ExternalPluginManifest.parseAndValidate(traversalManifest).isFailure)
    }

    @Test
    fun grammarPackInstaller_rejectsMissingGrammarFileAndExecutableDexPayloads() {
        val pluginsRoot = tempFolder.newFolder("plugins_sec")
        val installer = ExternalPluginInstaller(pluginsRoot)

        val manifestJson = """
            {
              "id": "sec.missing-entry",
              "name": "Missing Grammar Entry",
              "version": "1.0.0",
              "type": "grammar_pack",
              "entry": "plugin.json",
              "languages": [
                {
                  "id": "yaml",
                  "name": "YAML",
                  "extensions": ["yml"],
                  "entry": "grammars/yaml.tmLanguage.json"
                }
              ]
            }
        """.trimIndent()

        // 1. Missing declared grammar file inside ZIP
        val missingZip = buildZip(mapOf("plugin.json" to manifestJson.toByteArray(StandardCharsets.UTF_8)))
        assertTrue(installer.installFromZipStream(ByteArrayInputStream(missingZip), "test").isFailure)

        // 2. Executable .dex smuggling inside grammar_pack ZIP (Play DCL prohibition)
        val dexZip = buildZip(
            mapOf(
                "plugin.json" to manifestJson.toByteArray(StandardCharsets.UTF_8),
                "grammars/yaml.tmLanguage.json" to """{"scopeName":"source.yaml","fileTypes":["yml"]}""".toByteArray(StandardCharsets.UTF_8),
                "classes.dex" to byteArrayOf(0x64, 0x65, 0x78)
            )
        )
        assertTrue(installer.installFromZipStream(ByteArrayInputStream(dexZip), "test").isFailure)
    }

    private fun buildZip(files: Map<String, ByteArray>): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            files.forEach { (name, bytes) ->
                zos.putNextEntry(ZipEntry(name))
                zos.write(bytes)
                zos.closeEntry()
            }
        }
        return baos.toByteArray()
    }
}
