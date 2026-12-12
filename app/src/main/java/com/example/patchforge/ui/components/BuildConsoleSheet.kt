package com.example.patchforge.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.patchforge.guide.ErrorSourceType
import com.example.patchforge.guide.GuideLanguage
import com.example.patchforge.install.ApkInstallerHelper
import com.example.patchforge.plugin.local.BuildConsoleState
import com.example.patchforge.plugin.local.BuildLogLine
import com.example.patchforge.plugin.local.LogSeverity
import com.example.patchforge.plugin.toolchain.ToolchainManager
import com.example.ui.theme.JetBrainsMonoFamily
import java.io.File

/**
 * Live Colorized Build Console (capped at 5,000 ring-buffered lines for zero UI lag).
 * Tapping any parsed Kotlin/Java/Clang/Gradle error jumps directly to that file & line in Sora Editor.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BuildConsoleSheet(
    consoleState: BuildConsoleState,
    guideLanguage: GuideLanguage = GuideLanguage.BILINGUAL,
    onDismiss: () -> Unit,
    onCancelBuild: () -> Unit,
    onClearLogs: () -> Unit,
    onJumpToError: (filePath: String, line1Based: Int) -> Unit,
    onExportArtifact: (artifactPath: String, suggestedName: String) -> Unit,
    onInstallApk: (artifactPath: String) -> Unit,
    onCopyErrorForGemini: () -> Unit = {},
    onOpenGuide: () -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val listState = rememberLazyListState()

    LaunchedEffect(consoleState.logs.size) {
        if (consoleState.logs.isNotEmpty()) {
            listState.animateScrollToItem(consoleState.logs.lastIndex)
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
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header + Cancel / Clear
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Terminal,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = "Build Console",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${consoleState.currentStage} • ${consoleState.logs.size} lines",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GuideHelpIconButton(onClick = onOpenGuide, testTag = "build_console_guide_button")
                    if (consoleState.isRunning) {
                        Button(
                            onClick = onCancelBuild,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            modifier = Modifier.testTag("console_cancel_build_button")
                        ) {
                            Icon(Icons.Default.Cancel, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Cancel", style = MaterialTheme.typography.labelMedium)
                        }
                    } else {
                        IconButton(
                            onClick = onClearLogs,
                            modifier = Modifier.testTag("console_clear_logs_button")
                        ) {
                            Icon(
                                Icons.Default.CleaningServices,
                                contentDescription = "Clear Build Logs",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (consoleState.isRunning) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary
                )
            }

            // Artifact Summary & 16 KB ELF Alignment Card
            consoleState.lastResult?.let { result ->
                Surface(
                    color = if (result.success) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                    else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (result.success) MaterialTheme.colorScheme.secondary
                        else MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("build_result_card")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (result.success) Icons.Default.CheckCircle else Icons.Default.Error,
                                contentDescription = null,
                                tint = if (result.success) MaterialTheme.colorScheme.secondary
                                else MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = result.summaryMessage,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            result.elf16KbAligned?.let { aligned ->
                                Surface(
                                    color = if (aligned) MaterialTheme.colorScheme.secondaryContainer
                                    else MaterialTheme.colorScheme.errorContainer,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = if (aligned) "16 KB ELF Alignment: PASS" else "16 KB ELF Alignment: FAIL",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (aligned) MaterialTheme.colorScheme.secondary
                                        else MaterialTheme.colorScheme.error,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            result.outputArtifactPath?.let { path ->
                                val f = File(path)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (ApkInstallerHelper.isApkPath(path) && f.exists()) {
                                        Button(
                                            onClick = { onInstallApk(path) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.secondary,
                                                contentColor = MaterialTheme.colorScheme.onSecondary
                                            ),
                                            modifier = Modifier.testTag("console_install_apk_button")
                                        ) {
                                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Install & Run", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                    Button(
                                        onClick = { onExportArtifact(path, f.name) },
                                        modifier = Modifier.testTag("export_artifact_button")
                                    ) {
                                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = "Export (${ToolchainManager.formatBytes(result.outputArtifactSizeBytes)})",
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                }
                            }
                        }

                        if (!result.success) {
                            val errorSnippet = consoleState.logs
                                .filter { it.severity == LogSeverity.ERROR }
                                .takeLast(5)
                                .joinToString("\n") { it.text }
                                .ifBlank { result.summaryMessage }
                            PlainLanguageErrorHelperBanner(
                                sourceType = ErrorSourceType.BUILD,
                                rawErrorText = errorSnippet,
                                guideLanguage = guideLanguage,
                                onCopyErrorForGemini = onCopyErrorForGemini,
                                testTag = "console_copy_error_gemini_button"
                            )
                        }
                    }
                }
            }

            // Ring-Buffered Colorized Log Stream
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp)
                    .background(MaterialTheme.colorScheme.background, RoundedCornerShape(10.dp))
                    .padding(8.dp)
            ) {
                if (consoleState.logs.isEmpty()) {
                    Text(
                        text = "No build output yet. Launch a Local Offline or GitHub Actions build from Plugin Manager.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.Center)
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        items(
                            items = consoleState.logs,
                            key = { it.id },
                            contentType = { if (it.parsedError != null) "error_jump" else "log" }
                        ) { logLine ->
                            ConsoleLogRow(
                                line = logLine,
                                onJumpToError = onJumpToError
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun ConsoleLogRow(
    line: BuildLogLine,
    onJumpToError: (filePath: String, line1Based: Int) -> Unit
) {
    val textColor = when (line.severity) {
        LogSeverity.ERROR -> MaterialTheme.colorScheme.error
        LogSeverity.WARN -> MaterialTheme.colorScheme.tertiary
        LogSeverity.TASK -> MaterialTheme.colorScheme.primary
        LogSeverity.SUCCESS -> MaterialTheme.colorScheme.secondary
        LogSeverity.INFO -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val err = line.parsedError
    if (err != null) {
        Surface(
            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onJumpToError(err.filePath, err.line) }
                .testTag("console_error_jump_${line.id}")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = "Jump to error line",
                    tint = textColor,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = "${err.filePath.substringAfterLast('/')}:${err.line} — ${err.message}",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    color = textColor
                )
            }
        }
    } else {
        Text(
            text = line.text,
            fontFamily = JetBrainsMonoFamily,
            fontSize = 11.sp,
            lineHeight = 15.sp,
            color = textColor,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
        )
    }
}
