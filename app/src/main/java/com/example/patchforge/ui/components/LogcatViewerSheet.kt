package com.example.patchforge.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.patchforge.guide.ErrorSourceType
import com.example.patchforge.guide.GuideLanguage
import com.example.patchforge.logcat.LogcatEntry
import com.example.patchforge.logcat.LogcatLevel
import com.example.ui.theme.JetBrainsMonoFamily

/**
 * Built-In Live Logcat & Crash Viewer (3,000-line ring buffer on Dispatchers.IO).
 * - Severity filter chips (`V`, `D`, `I`, `W`, `E`), live search, Pause/Clear/Copy.
 * - Tap-to-Jump on any Kotlin/Java stacktrace line (`MainActivity.kt:42`).
 * - Clear, honest Android per-app logcat sandbox notice + 1-Tap Copy Error for Gemini.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogcatViewerSheet(
    entries: List<LogcatEntry>,
    isStreaming: Boolean,
    isPaused: Boolean,
    guideLanguage: GuideLanguage = GuideLanguage.BILINGUAL,
    onDismiss: () -> Unit,
    onOpenGuide: () -> Unit = {},
    onTogglePause: () -> Unit,
    onClear: () -> Unit,
    onCopyLogs: (String) -> Unit,
    onCopyErrorForGemini: (List<String>) -> Unit = {},
    onJumpToStacktrace: (fileName: String, line1Based: Int) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var minLevel by remember { mutableStateOf(LogcatLevel.VERBOSE) }
    var searchFilter by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val filtered = remember(entries, minLevel, searchFilter) {
        val q = searchFilter.trim()
        entries.filter { entry ->
            entry.level.priority >= minLevel.priority &&
                (q.isEmpty() || entry.tag.contains(q, ignoreCase = true) || entry.message.contains(q, ignoreCase = true))
        }
    }

    LaunchedEffect(filtered.size, isPaused) {
        if (!isPaused && filtered.isNotEmpty()) {
            listState.scrollToItem(filtered.lastIndex)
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
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header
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
                    Icon(Icons.Default.BugReport, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Column {
                        Text(
                            text = "Live Logcat & Crash Viewer",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${filtered.size} shown • ${if (isPaused) "Paused" else if (isStreaming) "Streaming live" else "Idle"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row {
                    IconButton(
                        onClick = onTogglePause,
                        modifier = Modifier.testTag("logcat_pause_button")
                    ) {
                        Icon(
                            imageVector = if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                            contentDescription = if (isPaused) "Resume logcat" else "Pause logcat",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = {
                            val text = filtered.takeLast(300).joinToString("\n") { it.rawLine }
                            onCopyLogs(text)
                        },
                        modifier = Modifier.testTag("logcat_copy_button")
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy logs")
                    }
                    IconButton(
                        onClick = onClear,
                        modifier = Modifier.testTag("logcat_clear_button")
                    ) {
                        Icon(Icons.Default.CleaningServices, contentDescription = "Clear logs")
                    }
                    GuideHelpIconButton(
                        onClick = onOpenGuide,
                        testTag = "logcat_guide_button"
                    )
                }
            }

            val errorLines = remember(filtered) {
                filtered.filter { it.level.priority >= LogcatLevel.ERROR.priority }.takeLast(25).map { it.rawLine }
            }
            if (errorLines.isNotEmpty()) {
                PlainLanguageErrorHelperBanner(
                    sourceType = ErrorSourceType.LOGCAT_CRASH,
                    rawErrorText = errorLines.joinToString("\n"),
                    guideLanguage = guideLanguage,
                    onCopyErrorForGemini = { onCopyErrorForGemini(errorLines) },
                    testTag = "logcat_copy_error_gemini_button"
                )
            }

            // Honest Android per-app sandbox notice
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                    Text(
                        text = "Android's security sandbox scopes in-app logcat to this app's PID. For external third-party APK logs, connect Wireless Debugging (ADB).",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Severity filter chips + Search input
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    LogcatLevel.VERBOSE,
                    LogcatLevel.DEBUG,
                    LogcatLevel.INFO,
                    LogcatLevel.WARN,
                    LogcatLevel.ERROR
                ).forEach { lvl ->
                    FilterChip(
                        selected = minLevel == lvl,
                        onClick = { minLevel = lvl },
                        label = { Text(lvl.label, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("logcat_level_${lvl.label}")
                    )
                }
            }

            OutlinedTextField(
                value = searchFilter,
                onValueChange = { searchFilter = it },
                placeholder = { Text("Filter by tag, exception, or message…") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("logcat_search_input")
            )

            // Ring-Buffered Live Log Stream
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(330.dp)
                    .background(MaterialTheme.colorScheme.background, RoundedCornerShape(10.dp))
                    .padding(6.dp)
            ) {
                if (filtered.isEmpty()) {
                    Text(
                        text = "Waiting for logcat events matching filter…",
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
                        items(filtered, key = { it.id }) { entry ->
                            val levelColor = when (entry.level) {
                                LogcatLevel.ERROR, LogcatLevel.ASSERT -> MaterialTheme.colorScheme.error
                                LogcatLevel.WARN -> MaterialTheme.colorScheme.tertiary
                                LogcatLevel.INFO -> MaterialTheme.colorScheme.secondary
                                LogcatLevel.DEBUG -> MaterialTheme.colorScheme.primary
                                LogcatLevel.VERBOSE -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            val jumpFile = entry.sourceFile
                            val jumpLine = entry.sourceLine
                            val hasJump = jumpFile != null && jumpLine != null
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(
                                        if (jumpFile != null && jumpLine != null) {
                                            Modifier
                                                .background(
                                                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.28f),
                                                    RoundedCornerShape(4.dp)
                                                )
                                                .clickable {
                                                    onJumpToStacktrace(jumpFile, jumpLine)
                                                }
                                        } else Modifier
                                    )
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Surface(
                                    color = levelColor.copy(alpha = 0.2f),
                                    shape = RoundedCornerShape(3.dp)
                                ) {
                                    Text(
                                        text = entry.level.label,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 10.sp,
                                        color = levelColor,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                                Text(
                                    text = if (entry.tag.isNotBlank()) "${entry.tag}: ${entry.message}" else entry.message,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp,
                                    color = levelColor,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (hasJump) {
                                    Spacer(Modifier.width(2.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = "Jump to ${entry.sourceFile}:${entry.sourceLine}",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}
