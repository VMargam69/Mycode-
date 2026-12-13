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
import androidx.compose.material3.LinearProgressIndicator
import com.example.patchforge.alpine.AlpineEnvironmentState
import com.example.patchforge.alpine.AlpineInstallStage
import com.example.patchforge.settings.TerminalCursorStyle
import com.example.patchforge.terminal.TerminalOutputLine
import com.example.patchforge.terminal.TerminalSessionUiState
import com.example.patchforge.theme.CodeForgeThemePresets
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
    alpineState: AlpineEnvironmentState = AlpineEnvironmentState(),
    onSetupAlpineLinux: () -> Unit = {},
    onLaunchAlpineShell: () -> Unit = {},
    onUninstallAlpineLinux: () -> Unit = {},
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
    terminalThemeId: String = CodeForgeThemePresets.DEFAULT_THEME_ID,
    terminalFontSizeSp: Int = 13,
    cursorStyle: TerminalCursorStyle = TerminalCursorStyle.BLOCK,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    var commandDraft by remember(session.sessionId) { mutableStateOf("") }
    var ctrlArmed by remember(session.sessionId) { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val termPalette = remember(terminalThemeId) { CodeForgeThemePresets.findById(terminalThemeId).terminal }
    val termBg = Color(termPalette.background)
    val termHeaderSurface = Color(termPalette.headerSurface)
    val termInputSurface = Color(termPalette.inputSurface)
    val termDivider = Color(termPalette.divider)
    val termFg = Color(termPalette.foreground)
    val termSecondary = Color(termPalette.secondaryText)
    val termPromptAccent = Color(termPalette.promptAccent)
    val termCursorColor = Color(termPalette.cursorColor)
    val termChipSurface = Color(termPalette.chipSurface)
    val safeFontSizeSp = terminalFontSizeSp.coerceIn(10, 24)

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
            .background(termBg)
            .navigationBarsPadding()
            .imePadding()
            .testTag("terminal_tab_view_${session.sessionId}")
    ) {
        // Compact Terminal Subheader Bar
        Surface(
            color = termHeaderSurface,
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
                        color = termFg,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = session.workingDir,
                        color = termSecondary,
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

        // Stage 14: On-Demand Alpine Linux ARM64 Compact Status & 1-Tap Setup Strip
        Surface(
            color = SlateSurfaceLow,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("terminal_alpine_strip")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val isBusy = alpineState.stage == AlpineInstallStage.DOWNLOADING ||
                        alpineState.stage == AlpineInstallStage.EXTRACTING
                    val statusTint = when (alpineState.stage) {
                        AlpineInstallStage.READY_WITH_PROOT -> EmeraldAccent
                        AlpineInstallStage.READY_ROOTFS_ONLY -> BadgeCpp
                        AlpineInstallStage.ERROR -> CrimsonError
                        else -> AmberAccent
                    }
                    Surface(
                        color = statusTint.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, statusTint.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = when (alpineState.stage) {
                                AlpineInstallStage.READY_WITH_PROOT -> "Alpine proot"
                                AlpineInstallStage.READY_ROOTFS_ONLY -> "Alpine Rootfs"
                                AlpineInstallStage.DOWNLOADING -> "Alpine ${alpineState.progressPercent}%"
                                AlpineInstallStage.EXTRACTING -> "Extracting…"
                                AlpineInstallStage.ERROR -> "Alpine Error"
                                AlpineInstallStage.NOT_INSTALLED -> "Alpine Linux"
                            },
                            color = statusTint,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = alpineState.errorMessage ?: alpineState.statusDetail,
                        color = if (alpineState.errorMessage != null) CrimsonError else TextSecondary,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (!alpineState.isRootfsInstalled && !isBusy) {
                        Surface(
                            onClick = onSetupAlpineLinux,
                            color = ElectricIndigo.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(7.dp),
                            border = BorderStroke(1.dp, ElectricIndigo.copy(alpha = 0.55f)),
                            modifier = Modifier.testTag("terminal_setup_alpine_btn")
                        ) {
                            Text(
                                text = "Setup Alpine",
                                color = TextPrimary,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    } else if (alpineState.isRootfsInstalled && !isBusy) {
                        Surface(
                            onClick = onLaunchAlpineShell,
                            color = EmeraldAccent.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(7.dp),
                            border = BorderStroke(1.dp, EmeraldAccent.copy(alpha = 0.45f)),
                            modifier = Modifier.testTag("terminal_launch_alpine_btn")
                        ) {
                            Text(
                                text = if (alpineState.hasProotBinary) "Alpine Shell" else "Open Shell",
                                color = EmeraldAccent,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Surface(
                            onClick = onUninstallAlpineLinux,
                            color = CrimsonError.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(7.dp),
                            border = BorderStroke(1.dp, CrimsonError.copy(alpha = 0.4f)),
                            modifier = Modifier.testTag("terminal_uninstall_alpine_btn")
                        ) {
                            Text(
                                text = "Reset",
                                color = CrimsonError,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                if (alpineState.stage == AlpineInstallStage.DOWNLOADING ||
                    alpineState.stage == AlpineInstallStage.EXTRACTING
                ) {
                    LinearProgressIndicator(
                        progress = { (alpineState.progressPercent / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp),
                        color = ElectricIndigo,
                        trackColor = SlateSurfaceContainer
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
                .background(termBg)
                .padding(horizontal = 10.dp),
            contentPadding = PaddingValues(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            items(session.lines, key = { it.id }) { line ->
                TerminalOutputLineRow(
                    line = line,
                    defaultForeground = termFg,
                    fontSizeSp = safeFontSizeSp
                )
            }
        }

        HorizontalDivider(color = termDivider, thickness = 1.dp)

        // Command Input Row with live Cursor Style indicator
        val cursorGlyph = when (cursorStyle) {
            TerminalCursorStyle.BLOCK -> "█"
            TerminalCursorStyle.UNDERLINE -> "_"
            TerminalCursorStyle.BAR -> "│"
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(termInputSurface)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = if (ctrlArmed) "CTRL$" else "$",
                color = if (ctrlArmed) Color(termPalette.accentWarn) else termPromptAccent,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = safeFontSizeSp.sp
            )
            Box(modifier = Modifier.weight(1f)) {
                if (commandDraft.isEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = cursorGlyph,
                            color = termCursorColor,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = safeFontSizeSp.sp
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Enter shell command (ls, pwd, sh, java -version)…",
                            color = termSecondary.copy(alpha = 0.7f),
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = (safeFontSizeSp - 0.5f).coerceAtLeast(10f).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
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
                        color = termFg,
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = safeFontSizeSp.sp
                    ),
                    cursorBrush = SolidColor(termCursorColor),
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
private fun TerminalOutputLineRow(
    line: TerminalOutputLine,
    defaultForeground: Color = TextPrimary,
    fontSizeSp: Int = 12
) {
    val annotated = remember(line.id, defaultForeground) {
        buildAnnotatedString {
            line.spans.forEach { span ->
                val color = span.fgArgb?.let { Color(it) } ?: defaultForeground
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
        fontSize = fontSizeSp.sp,
        lineHeight = (fontSizeSp + 4.5f).sp,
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
