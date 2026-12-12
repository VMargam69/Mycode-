package com.example.patchforge.terminal

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.nio.charset.StandardCharsets
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

@Immutable
data class TerminalSessionUiState(
    val sessionId: String,
    val title: String,
    val pid: Long?,
    val workingDir: String,
    val isRunning: Boolean,
    val lines: List<TerminalOutputLine> = emptyList(),
    val lastExitCode: Int? = null
)

/**
 * Manages live interactive `/system/bin/sh` terminal sessions started in the active workspace folder.
 * - Prepends installed Stage 4 `ToolchainManager` bin directories to `PATH`.
 * - Streams stdout & stderr asynchronously into a bounded 3,000-line ring buffer.
 * - Cleanly destroys child processes (`destroy()` + `destroyForcibly()`) on tab close or ViewModel disposal.
 */
class TerminalSessionManager(
    private val onSessionUpdated: (TerminalSessionUiState) -> Unit
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val counter = AtomicInteger(0)
    private val sessions = ConcurrentHashMap<String, ActiveSession>()

    private class ActiveSession(
        val sessionId: String,
        val title: String,
        val workingDir: File,
        val extraBinDirs: List<String>,
        val buffer: TerminalLineRingBuffer = TerminalLineRingBuffer(),
        @Volatile var process: Process? = null,
        @Volatile var writer: OutputStreamWriter? = null,
        @Volatile var pid: Long? = null,
        @Volatile var isRunning: Boolean = false,
        @Volatile var lastExitCode: Int? = null,
        var readerJobs: MutableList<Job> = mutableListOf()
    )

    fun createSession(
        workingDir: File,
        extraBinDirs: List<String>,
        customTitle: String? = null
    ): TerminalSessionUiState {
        val idx = counter.incrementAndGet()
        val id = "term_$idx"
        val title = customTitle ?: "Terminal $idx"
        val safeDir = if (workingDir.exists() && workingDir.isDirectory) {
            workingDir
        } else {
            workingDir.apply { mkdirs() }
        }

        val session = ActiveSession(
            sessionId = id,
            title = title,
            workingDir = safeDir,
            extraBinDirs = extraBinDirs
        )
        sessions[id] = session
        startShellProcess(session)
        return snapshotState(session)
    }

    fun sendCommand(sessionId: String, command: String) {
        val session = sessions[sessionId] ?: return
        val trimmed = command.trimEnd('\r', '\n')
        session.buffer.append("\u001B[92m$\u001B[0m $trimmed")
        emitState(session)

        if (!session.isRunning || session.process?.isAlive != true) {
            startShellProcess(session)
        }
        scope.launch {
            runCatching {
                val w = session.writer ?: return@launch
                synchronized(w) {
                    w.write(trimmed)
                    w.write("\n")
                    w.flush()
                }
            }.onFailure { err ->
                session.buffer.append("Shell write error: ${err.message ?: "closed"}", isStderr = true)
                emitState(session)
            }
        }
    }

    fun sendRawInput(sessionId: String, raw: String) {
        val session = sessions[sessionId] ?: return
        if (!session.isRunning || session.process?.isAlive != true) return
        scope.launch {
            runCatching {
                val w = session.writer ?: return@launch
                synchronized(w) {
                    w.write(raw)
                    w.flush()
                }
            }
        }
    }

    fun interruptSession(sessionId: String) {
        val session = sessions[sessionId] ?: return
        scope.launch {
            val proc = session.process
            if (proc != null && proc.isAlive) {
                // Send ETX (^C) first, then send SIGINT to process group if PID available
                runCatching {
                    session.writer?.let { w ->
                        synchronized(w) {
                            w.write("\u0003")
                            w.flush()
                        }
                    }
                }
                session.pid?.let { pid ->
                    runCatching {
                        ProcessBuilder("/system/bin/sh", "-c", "kill -INT -$pid 2>/dev/null || kill -INT $pid 2>/dev/null")
                            .start()
                            .waitFor()
                    }
                }
                session.buffer.append("\u001B[93m^C (Interrupt sent)\u001B[0m")
                emitState(session)
            } else {
                session.buffer.append("\u001B[96m[Restarting interactive shell…]\u001B[0m")
                startShellProcess(session)
            }
        }
    }

    fun restartSession(sessionId: String) {
        val session = sessions[sessionId] ?: return
        destroyProcessOnly(session)
        session.buffer.append("\u001B[96m[Shell restarted in ${session.workingDir.name}]\u001B[0m")
        startShellProcess(session)
    }

    fun clearOutput(sessionId: String) {
        val session = sessions[sessionId] ?: return
        session.buffer.clear()
        emitState(session)
    }

    fun extractRecentLogs(sessionId: String, maxLines: Int = 140): List<String> {
        val session = sessions[sessionId] ?: return emptyList()
        return session.buffer.tailPlainText(maxLines)
    }

    fun closeSession(sessionId: String) {
        val session = sessions.remove(sessionId) ?: return
        destroyProcessOnly(session)
    }

    fun closeAllSessions() {
        val keys = sessions.keys.toList()
        for (id in keys) {
            closeSession(id)
        }
        scope.cancel()
    }

    private fun startShellProcess(session: ActiveSession) {
        destroyProcessOnly(session)

        val shellBin = when {
            File("/system/bin/sh").canExecute() -> "/system/bin/sh"
            File("/bin/sh").canExecute() -> "/bin/sh"
            else -> "sh"
        }

        val pb = ProcessBuilder(shellBin)
            .directory(session.workingDir)
            .redirectErrorStream(false)

        val env = pb.environment()
        val existingPath = env["PATH"].orEmpty()
        val extra = session.extraBinDirs.filter { it.isNotBlank() }.distinct()
        if (extra.isNotEmpty()) {
            val prefix = extra.joinToString(File.pathSeparator)
            env["PATH"] = if (existingPath.isNotEmpty()) "$prefix${File.pathSeparator}$existingPath" else prefix
        }
        env["TERM"] = "xterm-256color"
        env["LANG"] = "en_US.UTF-8"
        env["LC_ALL"] = "en_US.UTF-8"
        env["HOME"] = session.workingDir.absolutePath
        env["PWD"] = session.workingDir.absolutePath

        val started = runCatching { pb.start() }.getOrElse { err ->
            session.isRunning = false
            session.pid = null
            session.buffer.append("Failed to start shell ($shellBin): ${err.message}", isStderr = true)
            emitState(session)
            return
        }

        session.process = started
        session.writer = OutputStreamWriter(started.outputStream, StandardCharsets.UTF_8)
        session.pid = extractProcessPid(started)
        session.isRunning = true
        session.lastExitCode = null

        val pidLabel = session.pid?.toString() ?: "active"
        session.buffer.append("\u001B[96mPatchForge Interactive Shell\u001B[0m • PID $pidLabel • ${session.workingDir.absolutePath}")
        if (extra.isNotEmpty()) {
            session.buffer.append("\u001B[90mPATH linked with ${extra.size} local toolchain dir(s)\u001B[0m")
        }
        emitState(session)

        val stdoutJob = scope.launch {
            runCatching {
                BufferedReader(InputStreamReader(started.inputStream, StandardCharsets.UTF_8)).use { reader ->
                    var line = reader.readLine()
                    while (isActive && line != null) {
                        session.buffer.append(line, isStderr = false)
                        emitState(session)
                        line = reader.readLine()
                    }
                }
            }
        }

        val stderrJob = scope.launch {
            runCatching {
                BufferedReader(InputStreamReader(started.errorStream, StandardCharsets.UTF_8)).use { reader ->
                    var line = reader.readLine()
                    while (isActive && line != null) {
                        session.buffer.append(line, isStderr = true)
                        emitState(session)
                        line = reader.readLine()
                    }
                }
            }
        }

        val exitWatchJob = scope.launch {
            val code = runCatching { started.waitFor() }.getOrDefault(-1)
            delay(40)
            if (session.process === started) {
                session.isRunning = false
                session.lastExitCode = code
                session.buffer.append("\u001B[93m[Shell exited with status $code — tap Stop/Restart to respawn]\u001B[0m")
                emitState(session)
            }
        }

        session.readerJobs = mutableListOf(stdoutJob, stderrJob, exitWatchJob)
    }

    private fun destroyProcessOnly(session: ActiveSession) {
        session.readerJobs.forEach { it.cancel() }
        session.readerJobs.clear()
        runCatching { session.writer?.close() }
        session.writer = null
        val proc = session.process
        session.process = null
        session.isRunning = false
        if (proc != null) {
            runCatching { proc.inputStream.close() }
            runCatching { proc.errorStream.close() }
            runCatching { proc.outputStream.close() }
            runCatching { proc.destroy() }
            if (runCatching { proc.isAlive }.getOrDefault(false)) {
                runCatching { proc.destroyForcibly() }
            }
        }
    }

    private fun extractProcessPid(process: Process): Long? {
        // Java 9+ / Android API 34+ Process.pid() via reflection so minSdk 26 compiles cleanly
        runCatching {
            val method = process.javaClass.getMethod("pid")
            val result = method.invoke(process)
            if (result is Long && result > 0) return result
        }
        // Fallback: UNIXProcess / ProcessImpl `pid` field on Android ART
        runCatching {
            val field = process.javaClass.getDeclaredField("pid")
            field.isAccessible = true
            val v = field.get(process)
            if (v is Number && v.toLong() > 0) return v.toLong()
        }
        return null
    }

    private fun snapshotState(session: ActiveSession): TerminalSessionUiState =
        TerminalSessionUiState(
            sessionId = session.sessionId,
            title = session.title,
            pid = session.pid,
            workingDir = session.workingDir.absolutePath,
            isRunning = session.isRunning,
            lines = session.buffer.snapshot(),
            lastExitCode = session.lastExitCode
        )

    private fun emitState(session: ActiveSession) {
        onSessionUpdated(snapshotState(session))
    }
}
