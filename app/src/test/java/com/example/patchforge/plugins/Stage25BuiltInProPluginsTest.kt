package com.example.patchforge.plugins

import com.example.patchforge.guide.GuideLanguage
import com.example.patchforge.ui.i18n.IdeStrKey
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.Socket
import java.nio.charset.StandardCharsets
import java.text.Normalizer
import kotlin.io.path.createTempDirectory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Stage25BuiltInProPluginsTest {

    @Test
    fun allSevenBuiltInPluginsRegisteredWithIconsAndPersistenceRoundTrip() {
        assertEquals(7, BuiltInProPlugins.all.size)
        assertEquals(7, BuiltInProPlugins.defaultEnabledIds.size)
        assertEquals(BuiltInProPluginId.entries.toSet(), BuiltInProPlugins.defaultEnabledIds)

        BuiltInProPlugins.all.forEach { spec ->
            assertTrue("Missing drawable resId for ${spec.id}", spec.iconResId != 0)
            assertTrue("Blank EN title for ${spec.id}", spec.titleEn.isNotBlank())
            assertTrue("Blank Odia title for ${spec.id}", spec.titleOdia.isNotBlank())
            assertTrue("Odia title should contain Odia script for ${spec.id}", spec.titleOdia.any { it in '\u0B00'..'\u0B7F' })
            assertEquals(spec.titleOdia, Normalizer.normalize(spec.titleOdia, Normalizer.Form.NFC))
            assertEquals(spec.descriptionOdia, Normalizer.normalize(spec.descriptionOdia, Normalizer.Form.NFC))
            assertEquals(spec.titleOdia, spec.resolveTitle(GuideLanguage.ODIA))
            assertEquals(spec.titleEn, spec.resolveTitle(GuideLanguage.ENGLISH))
        }

        // Empty/null CSV defaults all 7 enabled
        assertEquals(BuiltInProPlugins.defaultEnabledIds, BuiltInProPlugins.decodeEnabledFromDisabledCsv(null))
        assertEquals(BuiltInProPlugins.defaultEnabledIds, BuiltInProPlugins.decodeEnabledFromDisabledCsv(""))

        // Round-trip disabling 2 plugins
        val subset = BuiltInProPlugins.defaultEnabledIds - setOf(
            BuiltInProPluginId.STICKY_BREADCRUMBS,
            BuiltInProPluginId.LOCALHOST_SERVER
        )
        val csv = BuiltInProPlugins.encodeDisabledCsv(subset)
        val restored = BuiltInProPlugins.decodeEnabledFromDisabledCsv(csv)
        assertEquals(subset, restored)
    }

    @Test
    fun builtInCodeFormatterFormatsJsonMarkupKotlinAndPreservesOdiaNfc() {
        val odiaLiteral = Normalizer.normalize("ନମସ୍କାର କୋଡ୍‌ଫୋର୍ଜ IDE", Normalizer.Form.NFC)

        val rawJson = """{"name":"$odiaLiteral","items":[1,2,3],"nested":{"ok":true}}"""
        val formattedJson = BuiltInCodeFormatter.format(rawJson, "data.json", indentSize = 2)
        assertTrue(formattedJson.contains("\n  \"name\": \"$odiaLiteral\""))
        assertTrue(formattedJson.contains("\n  \"nested\": {"))
        assertEquals(formattedJson, Normalizer.normalize(formattedJson, Normalizer.Form.NFC))

        val rawXml = "<root><item id=\"1\"><label>$odiaLiteral</label></item></root>"
        val formattedXml = BuiltInCodeFormatter.format(rawXml, "layout.xml", indentSize = 2)
        assertTrue(formattedXml.contains("<root>\n"))
        assertTrue(formattedXml.contains("  <item id=\"1\">"))
        assertTrue(formattedXml.contains(odiaLiteral))

        val rawKt = "fun greet() {\nval msg = \"$odiaLiteral\"\nprintln(msg)\n}"
        val formattedKt = BuiltInCodeFormatter.format(rawKt, "Main.kt", indentSize = 4)
        assertTrue(formattedKt.contains("fun greet() {"))
        assertTrue(formattedKt.contains(odiaLiteral))
        assertTrue(formattedKt.contains("\n    val msg"))
        assertTrue(formattedKt.contains("\n    println(msg)"))
    }

    @Test
    fun codeSymbolExtractorFindsKotlinComposeCppPythonAndBreadcrumbs() {
        val kotlinSrc = """
            package com.example.demo

            class HomeViewModel {
                fun loadData() {
                    val x = 1
                }
            }

            @Composable
            fun HomeScreen() {
                val title = "Hi"
            }
        """.trimIndent()

        val ktSymbols = CodeSymbolExtractor.extractSymbols(kotlinSrc, "Home.kt")
        assertTrue(ktSymbols.any { it.name == "HomeViewModel" && it.kind == CodeSymbolKind.CLASS })
        assertTrue(ktSymbols.any { it.name == "loadData" && it.kind == CodeSymbolKind.FUNCTION })
        assertTrue(ktSymbols.any { it.name == "HomeScreen" && it.kind == CodeSymbolKind.COMPOSABLE })

        val crumbs = CodeSymbolExtractor.computeBreadcrumbs(kotlinSrc, "Home.kt", cursorLine1Based = 5)
        assertEquals(listOf("HomeViewModel", "loadData"), crumbs.map { it.name })

        val cppSrc = """
            struct Vec2 {
                int x;
            };
            int computeSum(int a, int b) {
                return a + b;
            }
        """.trimIndent()
        val cppSymbols = CodeSymbolExtractor.extractSymbols(cppSrc, "math.cpp")
        assertTrue(cppSymbols.any { it.name == "Vec2" && it.kind == CodeSymbolKind.STRUCT })
        assertTrue(cppSymbols.any { it.name == "computeSum" })

        val pySrc = """
            class Parser:
                def parse(self, text):
                    return text.strip()
        """.trimIndent()
        val pySymbols = CodeSymbolExtractor.extractSymbols(pySrc, "parser.py")
        assertTrue(pySymbols.any { it.name == "Parser" && it.kind == CodeSymbolKind.CLASS })
        assertTrue(pySymbols.any { it.name == "parse" && it.kind == CodeSymbolKind.FUNCTION })

        val htmlSrc = """<div id="hero_banner"><button id='cta_btn'>Go</button></div>"""
        val htmlSymbols = CodeSymbolExtractor.extractSymbols(htmlSrc, "index.html")
        assertTrue(htmlSymbols.any { it.name == "#hero_banner" && it.kind == CodeSymbolKind.HTML_ID })
        assertTrue(htmlSymbols.any { it.name == "#cta_btn" && it.kind == CodeSymbolKind.HTML_ID })
    }

    @Test
    fun inlineErrorLensDetectsBracketsJsonTrailingCommaAndUnclosedXml() {
        val validKt = "fun ok() {\n    val list = listOf(1, 2, 3)\n}\n"
        assertTrue(InlineErrorLensAnalyzer.analyze(validKt, "Ok.kt").isEmpty())

        val badKt = "fun broken() {\n    val x = listOf(1, 2\n"
        val ktIssues = InlineErrorLensAnalyzer.analyze(badKt, "Bad.kt")
        assertTrue(ktIssues.isNotEmpty())
        assertTrue(ktIssues.any { it.severity == ErrorLensSeverity.ERROR })

        val badJson = """{"a": 1,}"""
        val jsonIssues = InlineErrorLensAnalyzer.analyze(badJson, "bad.json")
        assertTrue("Expected JSON trailing comma warning/error", jsonIssues.isNotEmpty())

        val badXml = "<LinearLayout><TextView></LinearLayout>"
        val xmlIssues = InlineErrorLensAnalyzer.analyze(badXml, "bad.xml")
        assertTrue("Expected unclosed/mismatched XML error", xmlIssues.isNotEmpty())
    }

    @Test
    fun snippetsCatalogCoversAllCoreLanguagesAndFilters() {
        assertTrue(BuiltInSnippetsCatalog.filter(SnippetLanguage.ALL, "").size >= 5)
        SnippetLanguage.entries.filter { it != SnippetLanguage.ALL }.forEach { lang ->
            val items = BuiltInSnippetsCatalog.filter(lang, "")
            assertTrue("Expected snippets for $lang", items.isNotEmpty())
        }
        val composeMatches = BuiltInSnippetsCatalog.filter(SnippetLanguage.KOTLIN, "composable")
        assertTrue(composeMatches.isNotEmpty())
    }

    @Test
    fun localhostPreviewServerServesLoopbackAndBlocksPathTraversal() {
        val workspace = createTempDirectory("cf_stage25_srv_").toFile()
        try {
            File(workspace, "index.html").writeText("<!doctype html><html><body>Hello Loopback</body></html>", StandardCharsets.UTF_8)
            val secretSibling = File(workspace.parentFile, "secret_outside_${System.nanoTime()}.txt")
            secretSibling.writeText("TOP_SECRET", StandardCharsets.UTF_8)
            try {
                val server = LocalhostPreviewServer()
                val port = server.start(workspace, preferredPort = 0)
                try {
                    assertTrue(server.isRunning)
                    assertTrue(port > 0)
                    assertEquals("http://127.0.0.1:$port", server.baseUrl)

                    val okResp = sendRawHttpGet(port, "/")
                    assertTrue("Expected 200 OK, got:\n$okResp", okResp.startsWith("HTTP/1.1 200 OK"))
                    assertTrue(okResp.contains("text/html"))
                    assertTrue(okResp.contains("Hello Loopback"))

                    val traversalResp = sendRawHttpGet(port, "/../${secretSibling.name}")
                    assertTrue(
                        "Expected 403/404 for traversal, got:\n$traversalResp",
                        traversalResp.startsWith("HTTP/1.1 403") || traversalResp.startsWith("HTTP/1.1 404")
                    )
                    assertFalse(traversalResp.contains("TOP_SECRET"))
                } finally {
                    server.stop()
                    assertFalse(server.isRunning)
                }
            } finally {
                secretSibling.delete()
            }
        } finally {
            workspace.deleteRecursively()
        }
    }

    @Test
    fun stage25StringsContainZeroSurrogateEmojisAndRealOdiaNfc() {
        val proKeys = IdeStrKey.entries.filter { it.name.startsWith("PRO_") }
        assertTrue("Expected >= 19 PRO_* keys", proKeys.size >= 19)
        proKeys.forEach { key ->
            assertTrue("EN blank for $key", key.en.isNotBlank())
            assertTrue("Odia blank for $key", key.odia.isNotBlank())
            assertTrue("Odia script missing for $key", key.odia.any { it in '\u0B00'..'\u0B7F' })
            assertEquals("Odia not NFC for $key", key.odia, Normalizer.normalize(key.odia, Normalizer.Form.NFC))
            assertFalse("Surrogate emoji found in EN for $key", key.en.any { Character.isSurrogate(it) })
            assertFalse("Surrogate emoji found in Odia for $key", key.odia.any { Character.isSurrogate(it) })
            assertFalse("TODO found in $key", key.en.contains("TODO"))
            assertFalse("FIXME found in $key", key.en.contains("FIXME"))
        }
    }

    private fun sendRawHttpGet(port: Int, rawPath: String): String {
        Socket("127.0.0.1", port).use { socket ->
            socket.soTimeout = 3000
            val out = socket.getOutputStream()
            val req = "GET $rawPath HTTP/1.1\r\nHost: 127.0.0.1:$port\r\nConnection: close\r\n\r\n"
            out.write(req.toByteArray(StandardCharsets.US_ASCII))
            out.flush()
            BufferedReader(InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8)).use { reader ->
                return reader.readText()
            }
        }
    }
}
