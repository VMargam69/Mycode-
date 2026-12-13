package com.example.patchforge.lsp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.nio.charset.StandardCharsets

class LspJsonRpcFramingTest {

    @Test
    fun framing_encodesAndDecodesExactUtf8ByteLengthWithOdiaText() {
        val odiaMessage = "ଓଡ଼ିଆ କୋଡ୍ ଠିକ୍ ଅଛି • କ\u0B4D\u200Dଷ"
        val json = LspJsonRpcFraming.buildDidOpenNotification(
            uri = "file:///workspace/Main.kt",
            languageId = "kotlin",
            version = 1,
            text = "val s = \"$odiaMessage\""
        )
        val framed = LspJsonRpcFraming.encodeMessage(json)
        val expectedByteLen = json.toByteArray(StandardCharsets.UTF_8).size
        val framedAsAsciiPrefix = String(framed, 0, 32, StandardCharsets.US_ASCII)
        assertTrue(
            "Header must use UTF-8 byte count ($expectedByteLen), not char count (${json.length})",
            framedAsAsciiPrefix.startsWith("Content-Length: $expectedByteLen\r\n\r\n")
        )

        // Stream back two concatenated framed messages
        val second = LspJsonRpcFraming.buildInitializedNotification()
        val combined = framed + LspJsonRpcFraming.encodeMessage(second)
        val input = ByteArrayInputStream(combined)
        assertEquals(json, LspJsonRpcFraming.readNextMessage(input))
        assertEquals(second, LspJsonRpcFraming.readNextMessage(input))
        assertNull(LspJsonRpcFraming.readNextMessage(input))
    }

    @Test
    fun lspParsers_parseDiagnosticsCompletionsHoverDefinitionAndServerInfo() {
        val initResp = """{"jsonrpc":"2.0","id":1,"result":{"serverInfo":{"name":"kotlin-language-server","version":"1.3.12"}}}"""
        assertEquals("kotlin-language-server 1.3.12", LspJsonRpcFraming.parseInitializeServerName(initResp))

        val diagPayload = """
            {"jsonrpc":"2.0","method":"textDocument/publishDiagnostics","params":{
              "uri":"file:///app/Main.kt",
              "diagnostics":[
                {"range":{"start":{"line":4,"character":10}},"severity":1,"source":"kotlinc","message":"Unresolved reference: foo"},
                {"range":{"start":{"line":8,"character":2}},"severity":2,"source":"kotlinc","message":"Unused variable"}
              ]
            }}
        """.trimIndent()
        val parsedDiags = LspJsonRpcFraming.parsePublishDiagnostics(diagPayload)
        assertNotNull(parsedDiags)
        assertEquals("file:///app/Main.kt", parsedDiags!!.first)
        assertEquals(2, parsedDiags.second.size)
        assertEquals(5, parsedDiags.second[0].line) // 0-based -> 1-based
        assertTrue(parsedDiags.second[0].isError)
        assertTrue(parsedDiags.second[1].isWarning)

        val compResp = """{"jsonrpc":"2.0","id":2,"result":{"isIncomplete":false,"items":[{"label":"println","detail":"Unit","insertText":"println()"}]}}"""
        val completions = LspJsonRpcFraming.parseCompletionResponse(compResp)
        assertEquals(1, completions.size)
        assertEquals("println()", completions[0].insertText)

        val hoverResp = """{"jsonrpc":"2.0","id":3,"result":{"contents":{"kind":"markdown","value":"fun println(message: Any?)"}}}"""
        val hover = LspJsonRpcFraming.parseHoverResponse(hoverResp)
        assertEquals("fun println(message: Any?)", hover?.contents)

        val defResp = """{"jsonrpc":"2.0","id":4,"result":[{"uri":"file:///app/Helper.kt","range":{"start":{"line":11,"character":4}}}]}"""
        val defs = LspJsonRpcFraming.parseDefinitionResponse(defResp)
        assertEquals(1, defs.size)
        assertEquals(12, defs[0].line)
    }

    @Test
    fun lspConfig_defaultsToOptInOffEnforcesLoopbackAndRoundTripsJson() {
        val defaultCfg = LspServerConfig()
        assertFalse("LSP must be opt-in OFF by default", defaultCfg.enabled)
        assertTrue(LspServerConfig.isLoopbackHost("127.0.0.1"))
        assertTrue(LspServerConfig.isLoopbackHost("localhost"))
        assertTrue(LspServerConfig.isLoopbackHost("::1"))
        assertFalse(LspServerConfig.isLoopbackHost("192.168.1.25"))
        assertFalse(LspServerConfig.isLoopbackHost("example.com"))

        val custom = LspServerConfig(
            enabled = true,
            languageId = "python",
            transport = LspTransportMode.STDIO,
            host = "127.0.0.1",
            port = 3099,
            allowNonLoopback = false,
            stdioCommand = "pylsp"
        )
        val restored = LspServerConfig.fromJson(LspServerConfig.toJson(custom))
        assertEquals(custom, restored)
    }
}
