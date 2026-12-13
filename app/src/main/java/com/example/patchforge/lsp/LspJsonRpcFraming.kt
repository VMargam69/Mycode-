package com.example.patchforge.lsp

import com.example.patchforge.smarteditor.MiniJsonParser
import com.example.patchforge.smarteditor.QuickSymbolBarConfigStore
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.charset.StandardCharsets

/**
 * Pure-Kotlin LSP 3.17 JSON-RPC 2.0 Framing & Message Codec.
 *
 * Implements exact UTF-8 byte-length `Content-Length: N\r\n\r\n{json}` framing so multi-byte
 * Odia/Indic UTF-8 NFC + ZWJ/ZWNJ characters are always framed accurately without truncation.
 */
object LspJsonRpcFraming {

    const val MAX_MESSAGE_BYTES = 8 * 1024 * 1024 // 8 MB safety ceiling

    private fun esc(value: String): String = QuickSymbolBarConfigStore.escapeJson(value)

    /**
     * Frames a JSON-RPC 2.0 payload with exact UTF-8 byte `Content-Length` header.
     */
    fun encodeMessage(jsonPayload: String): ByteArray {
        val bodyBytes = jsonPayload.toByteArray(StandardCharsets.UTF_8)
        val headerBytes = "Content-Length: ${bodyBytes.size}\r\n\r\n"
            .toByteArray(StandardCharsets.US_ASCII)
        val framed = ByteArray(headerBytes.size + bodyBytes.size)
        System.arraycopy(headerBytes, 0, framed, 0, headerBytes.size)
        System.arraycopy(bodyBytes, 0, framed, headerBytes.size, bodyBytes.size)
        return framed
    }

    /**
     * Reads one complete LSP JSON-RPC 2.0 message from [input], returning `null` on clean EOF.
     */
    fun readNextMessage(input: InputStream): String? {
        var contentLength = -1
        val lineBuf = ByteArrayOutputStream(64)

        // Read HTTP-like headers until empty line ("\r\n")
        while (true) {
            lineBuf.reset()
            var prev = -1
            while (true) {
                val b = input.read()
                if (b == -1) {
                    return if (lineBuf.size() == 0 && contentLength < 0) null else null
                }
                if (b == '\n'.code) break
                if (prev == '\r'.code) {
                    lineBuf.write(prev)
                }
                if (b != '\r'.code) {
                    lineBuf.write(b)
                }
                prev = b
                if (lineBuf.size() > 8_192) {
                    throw IllegalStateException("LSP header line exceeded 8 KB limit")
                }
            }
            val headerLine = lineBuf.toString(StandardCharsets.US_ASCII.name()).trim()
            if (headerLine.isEmpty()) {
                if (contentLength >= 0) break
                // Ignore stray leading blank lines
                continue
            }
            val colon = headerLine.indexOf(':')
            if (colon > 0) {
                val name = headerLine.substring(0, colon).trim()
                val value = headerLine.substring(colon + 1).trim()
                if (name.equals("Content-Length", ignoreCase = true)) {
                    contentLength = value.toIntOrNull()
                        ?: throw IllegalArgumentException("Invalid LSP Content-Length: $value")
                }
            }
        }

        if (contentLength < 0 || contentLength > MAX_MESSAGE_BYTES) {
            throw IllegalStateException("Invalid LSP Content-Length: $contentLength")
        }

        val payload = ByteArray(contentLength)
        var offset = 0
        while (offset < contentLength) {
            val read = input.read(payload, offset, contentLength - offset)
            if (read == -1) return null
            offset += read
        }
        return String(payload, StandardCharsets.UTF_8)
    }

    fun buildInitializeRequest(
        id: Int,
        rootUri: String,
        clientName: String = "CodeForge IDE"
    ): String {
        return """{"jsonrpc":"2.0","id":$id,"method":"initialize","params":{"processId":null,"clientInfo":{"name":"${esc(clientName)}","version":"1.0.0"},"rootUri":"${esc(rootUri)}","capabilities":{"textDocument":{"synchronization":{"dynamicRegistration":false,"didSave":true},"completion":{"completionItem":{"snippetSupport":false}},"hover":{"contentFormat":["plaintext","markdown"]},"definition":{"linkSupport":false},"publishDiagnostics":{"relatedInformation":false}}}}}"""
    }

    fun buildInitializedNotification(): String =
        """{"jsonrpc":"2.0","method":"initialized","params":{}}"""

    fun buildDidOpenNotification(
        uri: String,
        languageId: String,
        version: Int,
        text: String
    ): String {
        return """{"jsonrpc":"2.0","method":"textDocument/didOpen","params":{"textDocument":{"uri":"${esc(uri)}","languageId":"${esc(languageId)}","version":$version,"text":"${esc(text)}"}}}"""
    }

    fun buildDidChangeNotification(
        uri: String,
        version: Int,
        text: String
    ): String {
        return """{"jsonrpc":"2.0","method":"textDocument/didChange","params":{"textDocument":{"uri":"${esc(uri)}","version":$version},"contentChanges":[{"text":"${esc(text)}"}]}}"""
    }

    fun buildCompletionRequest(id: Int, uri: String, line0Based: Int, char0Based: Int): String {
        return """{"jsonrpc":"2.0","id":$id,"method":"textDocument/completion","params":{"textDocument":{"uri":"${esc(uri)}"},"position":{"line":${line0Based.coerceAtLeast(0)},"character":${char0Based.coerceAtLeast(0)}}}}"""
    }

    fun buildHoverRequest(id: Int, uri: String, line0Based: Int, char0Based: Int): String {
        return """{"jsonrpc":"2.0","id":$id,"method":"textDocument/hover","params":{"textDocument":{"uri":"${esc(uri)}"},"position":{"line":${line0Based.coerceAtLeast(0)},"character":${char0Based.coerceAtLeast(0)}}}}"""
    }

    fun buildDefinitionRequest(id: Int, uri: String, line0Based: Int, char0Based: Int): String {
        return """{"jsonrpc":"2.0","id":$id,"method":"textDocument/definition","params":{"textDocument":{"uri":"${esc(uri)}"},"position":{"line":${line0Based.coerceAtLeast(0)},"character":${char0Based.coerceAtLeast(0)}}}}"""
    }

    fun buildShutdownRequest(id: Int): String =
        """{"jsonrpc":"2.0","id":$id,"method":"shutdown","params":null}"""

    fun buildExitNotification(): String =
        """{"jsonrpc":"2.0","method":"exit","params":null}"""

    fun parseJsonObject(jsonPayload: String): Map<String, Any?>? {
        return runCatching {
            @Suppress("UNCHECKED_CAST")
            MiniJsonParser(jsonPayload).parseValue() as? Map<String, Any?>
        }.getOrNull()
    }

    fun parseInitializeServerName(jsonPayload: String): String? {
        val root = parseJsonObject(jsonPayload) ?: return null
        val result = root["result"] as? Map<*, *> ?: return null
        val serverInfo = result["serverInfo"] as? Map<*, *> ?: return null
        val name = (serverInfo["name"] as? String)?.trim().orEmpty()
        val version = (serverInfo["version"] as? String)?.trim().orEmpty()
        if (name.isEmpty()) return null
        return if (version.isNotEmpty()) "$name $version" else name
    }

    /**
     * Parses `textDocument/publishDiagnostics` notification into `(uri, diagnostics)`.
     */
    fun parsePublishDiagnostics(jsonPayload: String): Pair<String, List<LspDiagnostic>>? {
        val root = parseJsonObject(jsonPayload) ?: return null
        if (root["method"] != "textDocument/publishDiagnostics") return null
        val params = root["params"] as? Map<*, *> ?: return null
        val uri = (params["uri"] as? String) ?: return null
        val rawDiags = params["diagnostics"] as? List<*> ?: emptyList<Any?>()

        val list = rawDiags.mapNotNull { item ->
            val obj = item as? Map<*, *> ?: return@mapNotNull null
            val range = obj["range"] as? Map<*, *>
            val start = range?.get("start") as? Map<*, *>
            val line = (start?.get("line") as? Number)?.toInt() ?: 0
            val charPos = (start?.get("character") as? Number)?.toInt() ?: 0
            val severity = (obj["severity"] as? Number)?.toInt() ?: 1
            val message = (obj["message"] as? String)?.trim().orEmpty()
            val source = (obj["source"] as? String)?.ifBlank { "LSP" } ?: "LSP"
            if (message.isEmpty()) null
            else LspDiagnostic(
                uri = uri,
                line = line + 1, // convert 0-based LSP line to 1-based IDE line
                character = charPos + 1,
                severity = severity,
                message = message,
                source = source
            )
        }
        return uri to list
    }

    fun parseCompletionResponse(jsonPayload: String): List<LspCompletionItem> {
        val root = parseJsonObject(jsonPayload) ?: return emptyList()
        val result = root["result"] ?: return emptyList()
        val rawItems = when (result) {
            is List<*> -> result
            is Map<*, *> -> result["items"] as? List<*> ?: emptyList<Any?>()
            else -> emptyList<Any?>()
        }
        return rawItems.mapNotNull { entry ->
            val obj = entry as? Map<*, *> ?: return@mapNotNull null
            val label = (obj["label"] as? String)?.trim().orEmpty()
            if (label.isEmpty()) return@mapNotNull null
            val detail = (obj["detail"] as? String).orEmpty()
            val insertText = (obj["insertText"] as? String)?.ifBlank { label } ?: label
            LspCompletionItem(label = label, detail = detail, insertText = insertText)
        }
    }

    fun parseHoverResponse(jsonPayload: String): LspHoverInfo? {
        val root = parseJsonObject(jsonPayload) ?: return null
        val result = root["result"] as? Map<*, *> ?: return null
        val contents = result["contents"] ?: return null
        val text = when (contents) {
            is String -> contents
            is Map<*, *> -> (contents["value"] as? String).orEmpty()
            is List<*> -> contents.mapNotNull { part ->
                when (part) {
                    is String -> part
                    is Map<*, *> -> part["value"] as? String
                    else -> null
                }
            }.joinToString("\n")
            else -> ""
        }.trim()
        return if (text.isEmpty()) null else LspHoverInfo(text)
    }

    fun parseDefinitionResponse(jsonPayload: String): List<LspLocation> {
        val root = parseJsonObject(jsonPayload) ?: return emptyList()
        val result = root["result"] ?: return emptyList()
        val items = when (result) {
            is List<*> -> result
            is Map<*, *> -> listOf(result)
            else -> emptyList<Any?>()
        }
        return items.mapNotNull { item ->
            val obj = item as? Map<*, *> ?: return@mapNotNull null
            val uri = (obj["uri"] as? String) ?: (obj["targetUri"] as? String) ?: return@mapNotNull null
            val range = (obj["range"] as? Map<*, *>) ?: (obj["targetRange"] as? Map<*, *>)
            val start = range?.get("start") as? Map<*, *>
            val line = ((start?.get("line") as? Number)?.toInt() ?: 0) + 1
            val ch = ((start?.get("character") as? Number)?.toInt() ?: 0) + 1
            LspLocation(uri = uri, line = line, character = ch)
        }
    }
}
