package com.example.patchforge.lsp

import androidx.compose.runtime.Immutable
import com.example.patchforge.smarteditor.MiniJsonParser
import com.example.patchforge.smarteditor.QuickSymbolBarConfigStore

enum class LspTransportMode {
    TCP,
    STDIO
}

enum class LspConnectionState(val label: String) {
    DISCONNECTED("Disconnected"),
    CONNECTING("Connecting…"),
    CONNECTED("Connected"),
    ERROR("Error")
}

@Immutable
data class LspServerConfig(
    val enabled: Boolean = false,
    val languageId: String = "kotlin",
    val transport: LspTransportMode = LspTransportMode.TCP,
    val host: String = "127.0.0.1",
    val port: Int = 2087,
    val allowNonLoopback: Boolean = false,
    val stdioCommand: String = "",
    val connectTimeoutMs: Int = 4_000
) {
    companion object {
        private val LOOPBACK_HOSTS = setOf("127.0.0.1", "localhost", "::1", "[::1]")

        fun isLoopbackHost(host: String): Boolean {
            return host.trim().lowercase() in LOOPBACK_HOSTS
        }

        fun toJson(config: LspServerConfig): String {
            return buildString {
                append('{')
                append("\"enabled\":").append(config.enabled).append(',')
                append("\"languageId\":\"").append(QuickSymbolBarConfigStore.escapeJson(config.languageId)).append("\",")
                append("\"transport\":\"").append(config.transport.name).append("\",")
                append("\"host\":\"").append(QuickSymbolBarConfigStore.escapeJson(config.host)).append("\",")
                append("\"port\":").append(config.port).append(',')
                append("\"allowNonLoopback\":").append(config.allowNonLoopback).append(',')
                append("\"stdioCommand\":\"").append(QuickSymbolBarConfigStore.escapeJson(config.stdioCommand)).append("\",")
                append("\"connectTimeoutMs\":").append(config.connectTimeoutMs)
                append('}')
            }
        }

        fun fromJson(rawJson: String?): LspServerConfig {
            if (rawJson.isNullOrBlank()) return LspServerConfig()
            return runCatching {
                val map = MiniJsonParser(rawJson).parseValue() as? Map<*, *> ?: return LspServerConfig()
                val enabled = (map["enabled"] as? Boolean) ?: false
                val lang = (map["languageId"] as? String)?.ifBlank { "kotlin" } ?: "kotlin"
                val transport = runCatching {
                    LspTransportMode.valueOf((map["transport"] as? String) ?: LspTransportMode.TCP.name)
                }.getOrDefault(LspTransportMode.TCP)
                val host = (map["host"] as? String)?.ifBlank { "127.0.0.1" } ?: "127.0.0.1"
                val port = ((map["port"] as? Number)?.toInt() ?: 2087).coerceIn(1, 65535)
                val allowRemote = (map["allowNonLoopback"] as? Boolean) ?: false
                val cmd = (map["stdioCommand"] as? String).orEmpty()
                val timeout = ((map["connectTimeoutMs"] as? Number)?.toInt() ?: 4_000).coerceIn(1_000, 30_000)
                LspServerConfig(
                    enabled = enabled,
                    languageId = lang,
                    transport = transport,
                    host = host,
                    port = port,
                    allowNonLoopback = allowRemote,
                    stdioCommand = cmd,
                    connectTimeoutMs = timeout
                )
            }.getOrElse { LspServerConfig() }
        }
    }
}

@Immutable
data class LspDiagnostic(
    val uri: String,
    val line: Int,
    val character: Int,
    val severity: Int, // 1=Error, 2=Warning, 3=Info, 4=Hint
    val message: String,
    val source: String = "LSP"
) {
    val isError: Boolean get() = severity == 1
    val isWarning: Boolean get() = severity == 2
}

@Immutable
data class LspCompletionItem(
    val label: String,
    val detail: String = "",
    val insertText: String = label
)

@Immutable
data class LspHoverInfo(
    val contents: String
)

@Immutable
data class LspLocation(
    val uri: String,
    val line: Int,
    val character: Int
)

@Immutable
data class LspClientUiState(
    val config: LspServerConfig = LspServerConfig(),
    val connectionState: LspConnectionState = LspConnectionState.DISCONNECTED,
    val serverName: String = "",
    val lastError: String? = null,
    val diagnostics: List<LspDiagnostic> = emptyList(),
    val lastHoverText: String? = null,
    val completionItems: List<LspCompletionItem> = emptyList(),
    val messagesSent: Int = 0,
    val messagesReceived: Int = 0
)
