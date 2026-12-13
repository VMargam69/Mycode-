package com.example.patchforge.lsp

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * Opt-in LSP 3.17 Client Manager supporting loopback TCP sockets (`127.0.0.1:<port>`)
 * and local stdio subprocess transports.
 *
 * Security & lifecycle guarantees:
 * - OFF by default (`config.enabled == false`).
 * - Blocks non-loopback TCP hosts unless the user explicitly enables `allowNonLoopback`.
 * - Enforces socket connect timeouts and RPC request timeouts.
 * - Cleanly sends `shutdown` + `exit` and closes sockets / destroys child processes on disconnect or app exit.
 */
class LspClientManager(
    private val onDiagnosticsUpdated: (List<LspDiagnostic>) -> Unit = {}
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(LspClientUiState())
    val state: StateFlow<LspClientUiState> = _state.asStateFlow()

    private val nextRequestId = AtomicInteger(1)
    private val pendingResponses = ConcurrentHashMap<Int, CompletableDeferred<String>>()
    private val writeLock = Any()

    @Volatile
    private var socket: Socket? = null
    @Volatile
    private var process: Process? = null
    @Volatile
    private var outputStream: OutputStream? = null
    private var readerJob: Job? = null
    private var docVersion = 1

    fun updateConfig(config: LspServerConfig) {
        _state.update { it.copy(config = config, lastError = null) }
        if (!config.enabled && _state.value.connectionState != LspConnectionState.DISCONNECTED) {
            disconnect()
        }
    }

    fun connect(workspaceRoot: File?) {
        val cfg = _state.value.config
        if (!cfg.enabled) {
            _state.update {
                it.copy(
                    connectionState = LspConnectionState.DISCONNECTED,
                    lastError = "Enable LSP Client toggle first (opt-in)."
                )
            }
            return
        }
        if (cfg.transport == LspTransportMode.TCP &&
            !LspServerConfig.isLoopbackHost(cfg.host) &&
            !cfg.allowNonLoopback
        ) {
            _state.update {
                it.copy(
                    connectionState = LspConnectionState.ERROR,
                    lastError = "Blocked non-loopback host '${cfg.host}'. Enable explicit remote confirmation to connect."
                )
            }
            return
        }

        disconnectInternal(sendShutdown = false)
        _state.update {
            it.copy(
                connectionState = LspConnectionState.CONNECTING,
                lastError = null,
                serverName = ""
            )
        }

        scope.launch {
            try {
                val inputStream: InputStream
                val outStream: OutputStream

                if (cfg.transport == LspTransportMode.TCP) {
                    val s = Socket()
                    s.connect(InetSocketAddress(cfg.host.trim(), cfg.port), cfg.connectTimeoutMs)
                    socket = s
                    inputStream = s.getInputStream()
                    outStream = s.getOutputStream()
                } else {
                    val tokens = parseCommandArgs(cfg.stdioCommand)
                    if (tokens.isEmpty()) {
                        throw IllegalArgumentException("Enter a valid stdio server command (e.g., pylsp or clangd)")
                    }
                    val pb = ProcessBuilder(tokens)
                    workspaceRoot?.takeIf { it.exists() && it.isDirectory }?.let { pb.directory(it) }
                    pb.redirectErrorStream(false)
                    val proc = pb.start()
                    process = proc
                    inputStream = proc.inputStream
                    outStream = proc.outputStream
                }

                outputStream = outStream
                startReaderLoop(inputStream)

                // LSP 3.17 Handshake: initialize -> initialized
                val rootUri = workspaceRoot?.toURI()?.toString() ?: "file:///"
                val initId = nextRequestId.getAndIncrement()
                val initResponse = sendRequestAndAwait(
                    id = initId,
                    payload = LspJsonRpcFraming.buildInitializeRequest(initId, rootUri),
                    timeoutMs = 5_000L
                ) ?: throw IllegalStateException("LSP server did not respond to 'initialize' within 5s")

                val serverName = LspJsonRpcFraming.parseInitializeServerName(initResponse)
                    ?: "${cfg.languageId} LSP"

                sendRawMessage(LspJsonRpcFraming.buildInitializedNotification())

                _state.update {
                    it.copy(
                        connectionState = LspConnectionState.CONNECTED,
                        serverName = serverName,
                        lastError = null
                    )
                }
            } catch (e: Throwable) {
                disconnectInternal(sendShutdown = false)
                _state.update {
                    it.copy(
                        connectionState = LspConnectionState.ERROR,
                        lastError = e.message ?: "Failed to connect to LSP server"
                    )
                }
            }
        }
    }

    fun notifyDocumentOpened(file: File, languageId: String, content: String) {
        if (_state.value.connectionState != LspConnectionState.CONNECTED) return
        docVersion = 1
        val uri = file.toURI().toString()
        scope.launch {
            runCatching {
                sendRawMessage(LspJsonRpcFraming.buildDidOpenNotification(uri, languageId, docVersion, content))
            }
        }
    }

    fun notifyDocumentChanged(file: File, content: String) {
        if (_state.value.connectionState != LspConnectionState.CONNECTED) return
        docVersion++
        val uri = file.toURI().toString()
        val versionSnapshot = docVersion
        scope.launch {
            runCatching {
                sendRawMessage(LspJsonRpcFraming.buildDidChangeNotification(uri, versionSnapshot, content))
            }
        }
    }

    fun requestHover(file: File, line1Based: Int, col1Based: Int) {
        if (_state.value.connectionState != LspConnectionState.CONNECTED) return
        scope.launch {
            val id = nextRequestId.getAndIncrement()
            val resp = sendRequestAndAwait(
                id = id,
                payload = LspJsonRpcFraming.buildHoverRequest(
                    id = id,
                    uri = file.toURI().toString(),
                    line0Based = (line1Based - 1).coerceAtLeast(0),
                    char0Based = (col1Based - 1).coerceAtLeast(0)
                ),
                timeoutMs = 3_500L
            )
            val hover = resp?.let { LspJsonRpcFraming.parseHoverResponse(it) }
            _state.update {
                it.copy(lastHoverText = hover?.contents ?: "No hover information at Ln $line1Based:$col1Based")
            }
        }
    }

    fun requestCompletion(file: File, line1Based: Int, col1Based: Int) {
        if (_state.value.connectionState != LspConnectionState.CONNECTED) return
        scope.launch {
            val id = nextRequestId.getAndIncrement()
            val resp = sendRequestAndAwait(
                id = id,
                payload = LspJsonRpcFraming.buildCompletionRequest(
                    id = id,
                    uri = file.toURI().toString(),
                    line0Based = (line1Based - 1).coerceAtLeast(0),
                    char0Based = (col1Based - 1).coerceAtLeast(0)
                ),
                timeoutMs = 3_500L
            )
            val items = resp?.let { LspJsonRpcFraming.parseCompletionResponse(it) }.orEmpty()
            _state.update { it.copy(completionItems = items.take(30)) }
        }
    }

    fun disconnect() {
        scope.launch {
            disconnectInternal(sendShutdown = true)
            _state.update {
                it.copy(
                    connectionState = LspConnectionState.DISCONNECTED,
                    serverName = "",
                    lastError = null,
                    completionItems = emptyList()
                )
            }
        }
    }

    fun shutdownAndRelease() {
        disconnectInternal(sendShutdown = false)
        scope.cancel()
    }

    private fun startReaderLoop(input: InputStream) {
        readerJob?.cancel()
        readerJob = scope.launch {
            try {
                while (true) {
                    val payload = LspJsonRpcFraming.readNextMessage(input) ?: break
                    _state.update { it.copy(messagesReceived = it.messagesReceived + 1) }
                    handleIncomingMessage(payload)
                }
            } catch (_: Throwable) {
                // Stream closed or terminated cleanly
            } finally {
                failPendingRequests()
                if (_state.value.connectionState == LspConnectionState.CONNECTED) {
                    _state.update { it.copy(connectionState = LspConnectionState.DISCONNECTED) }
                }
            }
        }
    }

    private fun handleIncomingMessage(payload: String) {
        val parsed = LspJsonRpcFraming.parseJsonObject(payload) ?: return
        val idNum = (parsed["id"] as? Number)?.toInt()
        if (idNum != null && !parsed.containsKey("method")) {
            pendingResponses.remove(idNum)?.complete(payload)
            return
        }
        if (parsed["method"] == "textDocument/publishDiagnostics") {
            val diagPair = LspJsonRpcFraming.parsePublishDiagnostics(payload) ?: return
            val updated = _state.value.diagnostics
                .filterNot { it.uri == diagPair.first } + diagPair.second
            _state.update { it.copy(diagnostics = updated) }
            onDiagnosticsUpdated(updated)
        }
    }

    private suspend fun sendRequestAndAwait(id: Int, payload: String, timeoutMs: Long): String? {
        val deferred = CompletableDeferred<String>()
        pendingResponses[id] = deferred
        return try {
            sendRawMessage(payload)
            withTimeoutOrNull(timeoutMs) { deferred.await() }
        } finally {
            pendingResponses.remove(id)
        }
    }

    private suspend fun sendRawMessage(jsonPayload: String) = withContext(Dispatchers.IO) {
        val out = outputStream ?: throw IllegalStateException("LSP transport is not connected")
        val framed = LspJsonRpcFraming.encodeMessage(jsonPayload)
        synchronized(writeLock) {
            out.write(framed)
            out.flush()
        }
        _state.update { it.copy(messagesSent = it.messagesSent + 1) }
    }

    private fun disconnectInternal(sendShutdown: Boolean) {
        if (sendShutdown && outputStream != null) {
            runCatching {
                val id = nextRequestId.getAndIncrement()
                val shutdownBytes = LspJsonRpcFraming.encodeMessage(LspJsonRpcFraming.buildShutdownRequest(id))
                val exitBytes = LspJsonRpcFraming.encodeMessage(LspJsonRpcFraming.buildExitNotification())
                synchronized(writeLock) {
                    outputStream?.write(shutdownBytes)
                    outputStream?.write(exitBytes)
                    outputStream?.flush()
                }
            }
        }
        readerJob?.cancel()
        readerJob = null
        failPendingRequests()
        runCatching { outputStream?.close() }
        outputStream = null
        runCatching { socket?.close() }
        socket = null
        runCatching { process?.destroyForcibly() }
        process = null
    }

    private fun failPendingRequests() {
        val keys = pendingResponses.keys.toList()
        for (k in keys) {
            pendingResponses.remove(k)?.cancel()
        }
    }

    private fun parseCommandArgs(command: String): List<String> {
        return command.trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
    }
}
