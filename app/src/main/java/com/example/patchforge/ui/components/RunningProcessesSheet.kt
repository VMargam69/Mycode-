package com.example.patchforge.ui.components

import android.os.Debug
import android.os.Process
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.JetBrainsMonoFamily

@Immutable
data class IdeProcessItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val pidLabel: String,
    val memoryMb: Double,
    val canStop: Boolean
)

/**
 * Stage 6 Running Processes & Memory Monitor Bottom Sheet.
 * Displays live JVM + Native Heap telemetry, `⚡ C++17 Native Engine Active` status pill,
 * and active IDE background jobs with safe Stop / Kill (⏻) controls.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RunningProcessesSheet(
    isNativeCppEngineActive: Boolean,
    isBuildRunning: Boolean,
    activeBuildStage: String,
    activePluginName: String,
    isLogcatStreaming: Boolean,
    isSearching: Boolean,
    onDismiss: () -> Unit,
    onStopBuild: () -> Unit,
    onStopLogcat: () -> Unit,
    onOpenGuide: () -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var refreshTick by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val memorySnapshot = remember(refreshTick, isBuildRunning, isLogcatStreaming) {
        val rt = Runtime.getRuntime()
        val jvmUsedMb = (rt.totalMemory() - rt.freeMemory()) / (1024.0 * 1024.0)
        val nativeMb = Debug.getNativeHeapAllocatedSize() / (1024.0 * 1024.0)
        val pid = Process.myPid()
        Triple(jvmUsedMb, nativeMb, pid)
    }

    val jvmMb = memorySnapshot.first
    val nativeMb = memorySnapshot.second
    val totalMb = jvmMb + nativeMb
    val pid = memorySnapshot.third

    val processes = remember(refreshTick, isBuildRunning, activeBuildStage, activePluginName, isLogcatStreaming, isSearching, isNativeCppEngineActive) {
        buildList {
            add(
                IdeProcessItem(
                    id = "ide_core",
                    title = "PatchForge IDE Main Process",
                    subtitle = "Compose M3 UI + Sora Editor + Disk-Backed Undo",
                    pidLabel = "PID $pid",
                    memoryMb = jvmMb,
                    canStop = false
                )
            )
            if (isNativeCppEngineActive) {
                add(
                    IdeProcessItem(
                        id = "cpp17_engine",
                        title = "libpatchforge_engine.so (C++17 NDK)",
                        subtitle = "16 KB ELF Aligned Diff/Patch & Myers Fuzzy Engine",
                        pidLabel = "JNI",
                        memoryMb = nativeMb,
                        canStop = false
                    )
                )
            }
            if (isBuildRunning) {
                add(
                    IdeProcessItem(
                        id = "active_build",
                        title = "Build Worker: $activePluginName",
                        subtitle = activeBuildStage,
                        pidLabel = "JOB-BUILD",
                        memoryMb = 24.0,
                        canStop = true
                    )
                )
            }
            if (isLogcatStreaming) {
                add(
                    IdeProcessItem(
                        id = "logcat_stream",
                        title = "Logcat Live Stream",
                        subtitle = "logcat -v threadtime (3,000-line ring buffer)",
                        pidLabel = "IO-LOGCAT",
                        memoryMb = 2.4,
                        canStop = true
                    )
                )
            }
            if (isSearching) {
                add(
                    IdeProcessItem(
                        id = "project_search",
                        title = "Project-Wide Search Scanner",
                        subtitle = "Dispatchers.Default workspace grep",
                        pidLabel = "JOB-SEARCH",
                        memoryMb = 4.0,
                        canStop = false
                    )
                )
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Memory, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text(
                            text = "Running Processes & Memory",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Live IDE telemetry & background worker control",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    GuideHelpIconButton(onClick = onOpenGuide, testTag = "running_processes_guide_button")
                    IconButton(
                        onClick = { refreshTick = System.currentTimeMillis() },
                        modifier = Modifier.testTag("processes_refresh_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh process stats")
                    }
                }
            }

            // Two Material 3 KPI Cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("kpi_active_processes")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "ACTIVE PROCESSES",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${processes.size}",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("kpi_total_memory")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "TOTAL MEMORY (MB)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "%.1f MB".format(totalMb),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }

            // Native C++17 Status Pill
            Surface(
                color = if (isNativeCppEngineActive) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
                else MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(
                    1.dp,
                    if (isNativeCppEngineActive) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Bolt,
                        contentDescription = null,
                        tint = if (isNativeCppEngineActive) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (isNativeCppEngineActive) {
                            "⚡ C++17 Native Engine Active (JVM %.1f MB • Native %.1f MB)".format(jvmMb, nativeMb)
                        } else {
                            "JVM Fallback Engine Active (%.1f MB)".format(jvmMb)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Active Processes List
            processes.forEach { proc ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("process_row_${proc.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = proc.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = RoundedCornerShape(5.dp)
                                ) {
                                    Text(
                                        text = proc.pidLabel,
                                        fontFamily = JetBrainsMonoFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = "${proc.subtitle} • %.1f MB".format(proc.memoryMb),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (proc.canStop) {
                            Spacer(Modifier.width(8.dp))
                            FilledTonalButton(
                                onClick = {
                                    when (proc.id) {
                                        "active_build" -> onStopBuild()
                                        "logcat_stream" -> onStopLogcat()
                                    }
                                    refreshTick = System.currentTimeMillis()
                                },
                                modifier = Modifier.testTag("process_stop_${proc.id}")
                            ) {
                                Icon(
                                    Icons.Default.PowerSettingsNew,
                                    contentDescription = "Stop ${proc.title}",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Stop", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
        }
    }
}
