package com.example.patchforge.plugin.local

import com.example.patchforge.plugin.BuildPluginResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicLong

data class BuildConsoleState(
    val isRunning: Boolean = false,
    val activePluginName: String = "",
    val currentStage: String = "Idle",
    val stepCurrent: Int = 0,
    val stepTotal: Int = 8,
    val logs: List<BuildLogLine> = emptyList(),
    val lastResult: BuildPluginResult? = null,
    val totalLinesReceived: Int = 0,
    val activeGitHubRepo: String? = null,
    val activeGitHubRunId: Long? = null,
    val isCancelling: Boolean = false
)

/**
 * Shared in-process state bus bridging [BuildForegroundService], [LocalOfflineBuildPlugin],
 * and [GitHubActionsBuildPlugin] to the live Compose Build Console.
 * Enforces a strict 5,000-line ring buffer for zero UI lag during verbose Gradle/NDK logs.
 */
object BuildSessionBus {

    const val MAX_RING_BUFFER_LINES = 5_000

    private val lineIdCounter = AtomicLong(1L)
    private val ringBuffer = ArrayDeque<BuildLogLine>(512)
    private val lock = Any()

    private val _state = MutableStateFlow(BuildConsoleState())
    val state: StateFlow<BuildConsoleState> = _state.asStateFlow()

    @Volatile
    private var cancelCallback: (() -> Unit)? = null

    fun startSession(pluginName: String, initialStage: String, onCancel: () -> Unit) {
        cancelCallback = onCancel
        synchronized(lock) {
            ringBuffer.clear()
        }
        _state.value = BuildConsoleState(
            isRunning = true,
            activePluginName = pluginName,
            currentStage = initialStage,
            stepCurrent = 1,
            stepTotal = 8,
            logs = emptyList(),
            lastResult = null,
            totalLinesReceived = 0,
            activeGitHubRepo = null,
            activeGitHubRunId = null,
            isCancelling = false
        )
    }

    fun updateActiveGitHubRun(repoFullName: String, runId: Long) {
        _state.update {
            it.copy(
                activeGitHubRepo = repoFullName,
                activeGitHubRunId = runId
            )
        }
    }

    fun markCancelling() {
        _state.update {
            it.copy(
                isCancelling = true,
                currentStage = "Cancelling…"
            )
        }
    }

    fun updateStage(stage: String) {
        _state.update {
            val nextStep = if (stage.startsWith(":") || stage.contains("Task")) {
                (it.stepCurrent + 1).coerceAtMost(it.stepTotal)
            } else it.stepCurrent
            it.copy(currentStage = stage, stepCurrent = nextStep)
        }
    }

    fun updateStepProgress(stepCurrent: Int, stepTotal: Int, stageLabel: String) {
        _state.update {
            it.copy(
                stepCurrent = stepCurrent.coerceIn(0, stepTotal.coerceAtLeast(1)),
                stepTotal = stepTotal.coerceAtLeast(1),
                currentStage = stageLabel
            )
        }
    }

    fun appendLog(rawLine: String, projectRootPath: String? = null, secretsToRedact: List<String> = emptyList()) {
        val safeLine = BuildCommandBuilder.redactSecrets(rawLine, secretsToRedact)
        val parsed = BuildLogParser.parseLogLine(
            id = lineIdCounter.getAndIncrement(),
            rawLine = safeLine,
            projectRootPath = projectRootPath
        )
        val snapshot: List<BuildLogLine>
        synchronized(lock) {
            ringBuffer.addLast(parsed)
            while (ringBuffer.size > MAX_RING_BUFFER_LINES) {
                ringBuffer.removeFirst()
            }
            snapshot = ArrayList(ringBuffer)
        }
        _state.update {
            it.copy(
                logs = snapshot,
                totalLinesReceived = it.totalLinesReceived + 1
            )
        }
    }

    fun finishSession(result: BuildPluginResult) {
        cancelCallback = null
        _state.update {
            it.copy(
                isRunning = false,
                isCancelling = false,
                stepCurrent = if (result.success) it.stepTotal else it.stepCurrent,
                currentStage = when {
                    result.success -> "Build Succeeded"
                    it.isCancelling || result.summaryMessage.contains("cancel", ignoreCase = true) -> "Cancelled"
                    else -> "Build Stopped / Failed"
                },
                lastResult = result
            )
        }
    }

    fun requestCancel() {
        markCancelling()
        cancelCallback?.invoke()
    }

    fun clearLogs() {
        synchronized(lock) {
            ringBuffer.clear()
        }
        _state.update { it.copy(logs = emptyList(), totalLinesReceived = 0) }
    }
}
