package com.example.patchforge.extplugins

import com.example.patchforge.search.CommandPaletteMatcher
import com.example.patchforge.search.IdeCommandId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExternalThemeAndSnippetLoaderTest {

    @Test
    fun `theme loader parses valid theme json hex colors into ExternalThemeTokens`() {
        val raw = """
            {
              "name": "Nord Obsidian",
              "canvas": "#191D24",
              "surface": "#242933",
              "text": "#ECEFF4",
              "keyword": "#81A1C1",
              "string": "#A3BE8C",
              "comment": "#616E88",
              "number": "#B48EAD",
              "selection": "#434C5E",
              "lineHighlight": "#2E3440",
              "operator": "#88C0D0",
              "functionName": "#8FBCBB"
            }
        """.trimIndent()
        val res = ExternalThemeLoader.parseThemeJson("community.nord", "Fallback", raw)
        assertTrue(res.isSuccess)
        val tokens = res.getOrThrow()
        assertEquals("Nord Obsidian", tokens.themeName)
        assertEquals(0xFF191D24.toInt(), tokens.canvas)
        assertEquals(0xFF81A1C1.toInt(), tokens.keyword)
        assertEquals(0xFF88C0D0.toInt(), tokens.operator)
    }

    @Test
    fun `snippet loader supports both array and vscode object formats`() {
        val arrayJson = """
            [
              {
                "prefix": "comp",
                "title": "Compose Screen",
                "body": "@Composable\nfun MyScreen() {}",
                "languages": ["kotlin"]
              }
            ]
        """.trimIndent()
        val arrRes = ExternalSnippetLoader.parseSnippetsJson("snip.compose", "Compose Snippets", arrayJson)
        assertTrue(arrRes.isSuccess)
        assertEquals(1, arrRes.getOrThrow().size)
        assertEquals("comp", arrRes.getOrThrow().first().prefix)

        val mapJson = """
            {
              "Odia Log": {
                "prefix": "olog",
                "body": ["Log.d(\"Tag\", \"ଓଡ଼ିଆ\")"]
              }
            }
        """.trimIndent()
        val mapRes = ExternalSnippetLoader.parseSnippetsJson("snip.odia", "Odia Snippets", mapJson)
        assertTrue(mapRes.isSuccess)
        assertEquals("Odia Log", mapRes.getOrThrow().first().title)
        assertTrue(mapRes.getOrThrow().first().body.contains("ଓଡ଼ିଆ"))
    }

    @Test
    fun `grammar loader parses tmLanguage json extensions, keywords, and comment style`() {
        val tmJson = """
            {
              "scopeName": "source.python",
              "fileTypes": ["py", "pyw"],
              "patterns": [
                {
                  "name": "keyword.control.python",
                  "match": "\\b(def|class|async|await|import|return)\\b"
                },
                {
                  "name": "comment.line.number-sign.python",
                  "match": "#.*$"
                }
              ]
            }
        """.trimIndent()
        val res = ExternalGrammarLoader.parseTmLanguageJson("gram.python", "Python Grammar", tmJson)
        assertTrue(res.isSuccess)
        val spec = res.getOrThrow()
        assertTrue("py" in spec.fileExtensions)
        assertTrue("def" in spec.keywords && "async" in spec.keywords)
        assertEquals("#", spec.lineComment)
    }

    @Test
    fun `command palette exposes Plugins, Import Plugin ZIP, and dynamic enabled web_tool commands only`() {
        val builtIn = CommandPaletteMatcher.matchCommands(">plugin")
        assertTrue(builtIn.any { it.id == IdeCommandId.OPEN_PLUGIN_STORE })
        assertTrue(builtIn.any { it.id == IdeCommandId.IMPORT_PLUGIN_ZIP })

        val enabledTool = InstalledExternalPlugin(
            manifest = ExternalPluginManifest(
                id = "tool.json-fmt",
                name = "JSON Formatter",
                version = "1.0.0",
                author = "Community",
                type = "web_tool",
                entry = "index.html",
                permissions = listOf("editor.read", "editor.write")
            ),
            installDirPath = "/tmp/tool.json-fmt",
            enabled = true,
            sourceLabel = "local",
            sha256Hex = "",
            installedSizeBytes = 2048,
            installedAtEpochMs = 0L
        )
        val disabledTool = enabledTool.copy(
            manifest = enabledTool.manifest.copy(id = "tool.disabled", name = "Disabled Tool"),
            enabled = false
        )
        val themePlugin = enabledTool.copy(
            manifest = enabledTool.manifest.copy(id = "theme.nord", name = "Nord", type = "theme", entry = "theme.json"),
            enabled = true
        )

        val dynamic = CommandPaletteMatcher.matchDynamicPluginCommands(
            ">json",
            listOf(enabledTool, disabledTool, themePlugin)
        )
        assertEquals(1, dynamic.size)
        assertEquals("Plugin: JSON Formatter", dynamic.first().title)
        assertEquals("tool.json-fmt", dynamic.first().pluginId)
    }
}
