package com.example.patchforge.composepreview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.Normalizer

class ComposeWireframeParserTest {

    @Test
    fun smartPreviewRouter_routesXmlHtmlMarkdownAndComposableKotlinCorrectly() {
        assertEquals(
            SmartPreviewTarget.XML_LAYOUT,
            SmartPreviewRouter.resolveTarget("app/src/main/res/layout/activity_main.xml", "<LinearLayout/>")
        )
        assertEquals(
            SmartPreviewTarget.HTML_WEB,
            SmartPreviewRouter.resolveTarget("web/index.html", "<h1>Hi</h1>")
        )
        assertEquals(
            SmartPreviewTarget.MARKDOWN,
            SmartPreviewRouter.resolveTarget("README.md", "# Docs")
        )
        assertEquals(
            SmartPreviewTarget.COMPOSE_WIREFRAME,
            SmartPreviewRouter.resolveTarget(
                "app/src/main/java/HomeScreen.kt",
                "@Composable\nfun HomeScreen() { Column { Text(\"Hello\") } }"
            )
        )
        assertEquals(
            SmartPreviewTarget.UNSUPPORTED,
            SmartPreviewRouter.resolveTarget(
                "app/src/main/java/MathUtil.kt",
                "object MathUtil { fun add(a: Int, b: Int) = a + b }"
            )
        )
    }

    @Test
    fun parse_extractsNestedComposeTreeModifiersAndOdiaUnicodeIntact() {
        val odiaText = "ନମସ୍କାର ଓଡ଼ିଶା\u200Dଜୟ ଜଗନ୍ନାଥ"
        val kotlinCode = """
            package demo

            @Composable
            fun WelcomeCard() {
                Scaffold(
                    topBar = {
                        TopAppBar(title = { Text("CodeForge Demo") })
                    }
                ) {
                    Column(modifier = Modifier.background(Color(0xFF1E293B)).padding(16.dp)) {
                        Card {
                            Row(modifier = Modifier.padding(8.dp)) {
                                Icon(Icons.Default.Star, contentDescription = null)
                                Text(text = "$odiaText", color = Color(0xFF10B981))
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(onClick = {}) {
                            Text("Launch")
                        }
                        HorizontalDivider()
                    }
                }
            }
        """.trimIndent()

        val result = ComposeWireframeParser.parse(kotlinCode)
        assertEquals("WelcomeCard", result.selectedComposableName)
        assertEquals(listOf("WelcomeCard"), result.allComposableNames)
        assertFalse(result.truncatedByGuard)
        assertTrue(result.totalNodeCount >= 9)

        val scaffold = result.rootNodes.first()
        assertEquals(ComposeWidgetKind.SCAFFOLD, scaffold.kind)
        val column = scaffold.children.first { it.kind == ComposeWidgetKind.COLUMN }
        assertEquals(0xFF1E293BL, column.backgroundArgb)
        assertEquals(16, column.paddingDp)

        val textNodes = flattenNodes(result.rootNodes).filter { it.kind == ComposeWidgetKind.TEXT }
        val odiaNode = textNodes.first { it.label == odiaText }
        val odiaLabel = requireNotNull(odiaNode.label)
        assertEquals(0xFF10B981L, odiaNode.textColorArgb)
        assertTrue(Normalizer.isNormalized(odiaLabel, Normalizer.Form.NFC))
        assertTrue(odiaLabel.contains("\u200D"))
    }

    @Test
    fun parse_handlesMalformedAndDeeplyNested5000LineFileWithoutCrashingOrHanging() {
        val deeplyNested = buildString {
            appendLine("@Composable")
            appendLine("fun StressScreen() {")
            repeat(60) { append("Column { ") }
            repeat(400) { idx ->
                appendLine("Text(\"Line #$idx\")")
            }
            // Deliberately unclosed braces & huge comment padding (> 5000 lines)
            repeat(5000) { idx ->
                appendLine("// filler line $idx")
            }
        }

        val startMs = System.currentTimeMillis()
        val result = ComposeWireframeParser.parse(deeplyNested)
        val elapsedMs = System.currentTimeMillis() - startMs

        assertEquals("StressScreen", result.selectedComposableName)
        assertTrue(result.totalNodeCount <= ComposeWireframeParser.MAX_NODES)
        assertTrue(result.truncatedByGuard)
        assertTrue("Parser must complete quickly (< 1500ms), took ${elapsedMs}ms", elapsedMs < 1500L)
    }

    @Test
    fun parse_supportsMultipleComposablesAndPreferredSelection() {
        val code = """
            @Composable
            fun FirstScreen() { Text("First") }

            @Composable
            fun SecondScreen() { Column { Button(onClick = {}) { Text("Second") } } }
        """.trimIndent()

        val result = ComposeWireframeParser.parse(code, preferredComposableName = "SecondScreen")
        assertEquals("SecondScreen", result.selectedComposableName)
        assertEquals(listOf("FirstScreen", "SecondScreen"), result.allComposableNames)
        val all = flattenNodes(result.rootNodes)
        assertTrue(all.any { it.kind == ComposeWidgetKind.BUTTON && it.label == "Second" })
    }

    private fun flattenNodes(nodes: List<ComposeWireframeNode>): List<ComposeWireframeNode> {
        val out = mutableListOf<ComposeWireframeNode>()
        fun visit(n: ComposeWireframeNode) {
            out.add(n)
            n.children.forEach(::visit)
        }
        nodes.forEach(::visit)
        return out
    }
}
