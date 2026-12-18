package com.example.patchforge.plugins

import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Pure-Kotlin lightweight HTTP/1.1 static file server strictly bound to `127.0.0.1` (loopback only).
 * Enforces canonical-path workspace jail against `../` traversal and cleanly releases sockets on stop.
 */
class LocalhostPreviewServer {

    private var serverSocket: ServerSocket? = null
    private var acceptThread: Thread? = null
    private val workerPool = Executors.newCachedThreadPool { r ->
        Thread(r, "CodeForgeLocalhostWorker").apply { isDaemon = true }
    }
    private val running = AtomicBoolean(false)

    @Volatile
    var activePort: Int = -1
        private set

    @Volatile
    var rootDir: File? = null
        private set

    val isRunning: Boolean
        get() = running.get() && serverSocket?.isClosed == false

    val baseUrl: String?
        get() = if (isRunning && activePort > 0) "http://127.0.0.1:$activePort" else null

    @Synchronized
    fun start(workspaceDir: File, preferredPort: Int = 8080): Int {
        stop()
        val canonicalRoot = workspaceDir.canonicalFile
        require(canonicalRoot.isDirectory) { "Workspace directory does not exist" }

        val loopback = InetAddress.getByName("127.0.0.1")
        val socket = try {
            ServerSocket(preferredPort, 16, loopback)
        } catch (_: Exception) {
            ServerSocket(0, 16, loopback)
        }
        serverSocket = socket
        activePort = socket.localPort
        rootDir = canonicalRoot
        running.set(true)

        acceptThread = Thread({
            while (running.get() && !socket.isClosed) {
                try {
                    val client = socket.accept()
                    workerPool.execute { handleClient(client, canonicalRoot) }
                } catch (_: Exception) {
                    break
                }
            }
        }, "CodeForgeLocalhostAccept").apply {
            isDaemon = true
            start()
        }
        return activePort
    }

    @Synchronized
    fun stop() {
        running.set(false)
        activePort = -1
        runCatching { serverSocket?.close() }
        serverSocket = null
        acceptThread?.interrupt()
        acceptThread = null
    }

    private fun handleClient(socket: Socket, canonicalRoot: File) {
        socket.use { s ->
            s.soTimeout = 5000
            val reader = BufferedReader(InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8))
            val requestLine = reader.readLine() ?: return
            // Drain headers safely (bounded)
            var headerCount = 0
            while (headerCount < 64) {
                val line = reader.readLine() ?: break
                if (line.isEmpty()) break
                headerCount++
            }

            val parts = requestLine.split(' ')
            if (parts.size < 2 || (parts[0] != "GET" && parts[0] != "HEAD")) {
                writeResponse(s, 405, "Method Not Allowed", "text/plain; charset=utf-8", "Method Not Allowed".toByteArray(), true)
                return
            }

            val rawTarget = parts[1].substringBefore('?').substringBefore('#')
            val decoded = runCatching { URLDecoder.decode(rawTarget, "UTF-8") }.getOrElse { rawTarget }
            // Reject null bytes and obvious traversal patterns immediately
            if (decoded.contains('\u0000') || decoded.contains("..")) {
                writeResponse(s, 403, "Forbidden", "text/plain; charset=utf-8", "Forbidden".toByteArray(), parts[0] == "HEAD")
                return
            }

            val relative = decoded.trimStart('/').ifEmpty { "index.html" }
            val candidate = File(canonicalRoot, relative).canonicalFile
            val rootPath = canonicalRoot.path
            val insideRoot = candidate.path == rootPath || candidate.path.startsWith(rootPath + File.separator)
            if (!insideRoot) {
                writeResponse(s, 403, "Forbidden", "text/plain; charset=utf-8", "Forbidden".toByteArray(), parts[0] == "HEAD")
                return
            }

            val targetFile = if (candidate.isDirectory) File(candidate, "index.html").canonicalFile else candidate
            if (!targetFile.path.startsWith(rootPath + File.separator) || !targetFile.isFile) {
                writeResponse(s, 404, "Not Found", "text/plain; charset=utf-8", "Not Found".toByteArray(), parts[0] == "HEAD")
                return
            }

            val bytes = targetFile.readBytes()
            val mime = mimeTypeFor(targetFile.extension)
            writeResponse(s, 200, "OK", mime, bytes, parts[0] == "HEAD")
        }
    }

    private fun writeResponse(
        socket: Socket,
        code: Int,
        reason: String,
        contentType: String,
        body: ByteArray,
        headOnly: Boolean
    ) {
        val header = buildString {
            append("HTTP/1.1 $code $reason\r\n")
            append("Content-Type: $contentType\r\n")
            append("Content-Length: ${body.size}\r\n")
            append("X-Content-Type-Options: nosniff\r\n")
            append("Connection: close\r\n\r\n")
        }.toByteArray(StandardCharsets.US_ASCII)

        val out = socket.getOutputStream()
        out.write(header)
        if (!headOnly && body.isNotEmpty()) {
            out.write(body)
        }
        out.flush()
    }

    private fun mimeTypeFor(extension: String): String = when (extension.lowercase(Locale.US)) {
        "html", "htm" -> "text/html; charset=utf-8"
        "css" -> "text/css; charset=utf-8"
        "js", "mjs" -> "application/javascript; charset=utf-8"
        "json" -> "application/json; charset=utf-8"
        "svg" -> "image/svg+xml"
        "png" -> "image/png"
        "jpg", "jpeg" -> "image/jpeg"
        "wasm" -> "application/wasm"
        "txt", "md" -> "text/plain; charset=utf-8"
        "xml" -> "application/xml; charset=utf-8"
        else -> "application/octet-stream"
    }
}
