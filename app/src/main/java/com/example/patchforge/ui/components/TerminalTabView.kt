package com.example.patchforge.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.patchforge.terminal.TerminalOutputLine
import com.example.patchforge.terminal.TerminalSessionUiState
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.BadgeCpp
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.ElectricIndigo
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceContainer
import com.example.ui.theme.SlateSurfaceLow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Interactive Terminal Tab rendered directly inside the IDE workspace area.
 * - Deep Obsidian `#0B0F17` monospace canvas with ANSI SGR 16-color output (3,000-line ring buffer)
 * - Compact subheader showing active PID, working folder, `Stop / Ctrl+C`, `Clear`, `Copy for Gemini`, `+ New Terminal`, and `?` Guide
 * - Command input with persisted `↑` / `↓` history navigation + 1-row tactile Extra-Keys bar
 */
@Composable
fun TerminalTabView(
    session: TerminalSessionUiState,
    onSendCommand: (String) -> Unit,
    onSendRawInput: (String) -> Unit,
    onHistoryPrevious: (String) -> String?,
    onHistoryNext: () -> String?,
    onInterrupt: () -> Unit,
    onRestart: () -> Unit,
    onClear: () -> Unit,
    onCopyLogsForGemini: () -> Unit,
    onNewTerminalTab: () -> Unit,
    onOpenHelpGuide: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    var commandDraft by remember(session.sessionId) { mutableStateOf("") }
    var ctrlArmed by remember(session.sessionId) { mutableStateOf(false) }
    val listState = rememberLazyListState()

    LaunchedEffect(session.lines.size) {
        if (session.lines.isNotEmpty()) {
            listState.scrollToItem(session.lines.lastIndex)
        }
    }

    fun submitCurrentCommand() {
        val cmd = commandDraft.trim()
        if (cmd.isEmpty()) return
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onSendCommand(cmd)
        commandDraft = ""
        ctrlArmed = false
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .navigationBarsPadding()
            .imePadding()
            .testTag("terminal_tab_view_${session.sessionId}")
    ) {
        // Compact Terminal Subheader Bar
        Surface(
            color = SlateSurface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Terminal,
                    contentDescription = null,
                    tint = if (session.isRunning) EmeraldAccent else AmberAccent,
                    modifier = Modifier.size(16.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = buildString {
                            append(session.title)
                            append(" • PID ")
                            append(session.pid?.toString() ?: "—")
                            if (!session.isRunning) append(" (Exited)")
                        },
                        color = TextPrimary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = session.workingDir,
                        color = TextMuted,
                        fontSize = 10.sp,
                        fontFamily = JetBrainsMonoFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (session.isRunning) onInterrupt() else onRestart()
                    },
                    modifier = Modifier
                        .size(34.dp)
                        .testTag("terminal_stop_btn")
                ) {
                    Icon(
                        imageVector = if (session.isRunning) Icons.Rounded.Stop else Icons.Rounded.Refresh,
                        contentDescription = if (session.isRunning) "Stop / Ctrl+C" else "Restart shell",
                        tint = if (session.isRunning) CrimsonError else EmeraldAccent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onClear,
                    modifier = Modifier
                        .size(34.dp)
                        .testTag("terminal_clear_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteSweep,
                        contentDescription = "Clear terminal",
                        tint = TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onCopyLogsForGemini,
                    modifier = Modifier
                        .size(34.dp)
                        .testTag("terminal_copy_gemini_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "Copy Error for Gemini",
                        tint = BadgeCpp,
                        modifier = Modifier.size(16.dp)
                    )
                }
                IconButton(
                    onClick = onNewTerminalTab,
                    modifier = Modifier
                        .size(34.dp)
                        .testTag("terminal_new_tab_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "New Terminal Tab",
                        tint = ElectricIndigo,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onOpenHelpGuide,
                    modifier = Modifier
                        .size(34.dp)
                        .testTag("terminal_help_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                        contentDescription = "Terminal help guide",
                        tint = TextSecondary,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }

        HorizontalDivider(color = HairlineBorder, thickness = 1.dp)

        // Monospace ANSI Output Canvas
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(ObsidianBg)
                .padding(horizontal = 10.dp),
            contentPadding = PaddingValues(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            items(session.lines, key = { it.id }) { line ->
                TerminalOutputLineRow(line = line)
            }
        }

        HorizontalDivider(color = HairlineBorder, thickness = 1.dp)

        // Command Input Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SlateSurfaceLow)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = if (ctrlArmed) "CTRL$" else "$",
                color = if (ctrlArmed) AmberAccent else EmeraldAccent,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp
            )
            Box(modifier = Modifier.weight(1f)) {
                if (commandDraft.isEmpty()) {
                    Text(
                        text = "Enter shell command (ls, pwd, sh, java -version)…",
                        color = TextMuted,
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = commandDraft,
                    onValueChange = { updated ->
                        if (ctrlArmed && updated.length > commandDraft.length) {
                            val ch = updated.last().lowercaseChar()
                            ctrlArmed = false
                            when (ch) {
                                'c' -> onInterrupt()
                                'l' -> onClear()
                                'd' -> onSendRawInput("\u0004")
                                else -> commandDraft = updated
                            }
                        } else {
                            commandDraft = updated
                        }
                    },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = TextPrimary,
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 13.sp
                    ),
                    cursorBrush = SolidColor(ElectricIndigo),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { submitCurrentCommand() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("terminal_command_input")
                )
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = ElectricIndigo,
                onClick = { submitCurrentCommand() },
                modifier = Modifier.testTag("terminal_run_command_btn")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Run command",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Run",
                        color = Color.White,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // 1-Row Tactile Terminal Extra-Keys Bar
        Surface(
            color = SlateSurface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TerminalExtraKeyButton("Tab") {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    commandDraft += "\t"
                }
                TerminalExtraKeyButton(
                    label = "Ctrl",
                    highlighted = ctrlArmed
                ) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    ctrlArmed = !ctrlArmed
                }
                TerminalExtraKeyButton("Ctrl+C", accentColor = CrimsonError) {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    ctrlArmed = false
                    onInterrupt()
                }
                TerminalExtraKeyButton("Esc") {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    ctrlArmed = false
                    onSendRawInput("\u001B")
                }
                TerminalExtraKeyButton("|") { commandDraft += "|" }
                TerminalExtraKeyButton("/") { commandDraft += "/" }
                TerminalExtraKeyButton("~") { commandDraft += "~" }
                TerminalExtraKeyButton("-") { commandDraft += "-" }
                TerminalExtraKeyButton("↑") {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onHistoryPrevious(commandDraft)?.let { commandDraft = it }
                }
                TerminalExtraKeyButton("↓") {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onHistoryNext()?.let { commandDraft = it }
                }
            }
        }
    }
}

@Composable
private fun TerminalOutputLineRow(line: TerminalOutputLine) {
    val annotated = remember(line.id) {
        buildAnnotatedString {
            line.spans.forEach { span ->
                val color = span.fgArgb?.let { Color(it) } ?: TextPrimary
                withStyle(
                    SpanStyle(
                        color = color,
                        fontWeight = if (span.bold) FontWeight.Bold else FontWeight.Normal
                    )
                ) {
                    append(span.text)
                }
            }
        }
    }
    Text(
        text = annotated,
        fontFamily = JetBrainsMonoFamily,
        fontSize = 12.sp,
        lineHeight = 16.5.sp,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun TerminalExtraKeyButton(
    label: String,
    highlighted: Boolean = false,
    accentColor: Color = TextPrimary,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(7.dp),
        color = if (highlighted) ElectricIndigo.copy(alpha = 0.25f) else SlateSurfaceContainer,
        border = BorderStroke(
            width = 1.dp,
            color = if (highlighted) ElectricIndigo else HairlineBorder
        ),
        onClick = onClick,
        modifier = Modifier
            .height(34.dp)
            .testTag("terminal_key_${label.lowercase().replace("+", "_")}")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 11.dp)
        ) {
            Text(
                text = label,
                color = if (highlighted) Color.White else accentColor,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
