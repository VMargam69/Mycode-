package com.example.patchforge.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.patchforge.editor.CursorDirection
import com.example.ui.theme.JetBrainsMonoFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val CODE_SYMBOLS = listOf(
    "{" to "{",
    "}" to "}",
    "(" to "(",
    ")" to ")",
    "[" to "[",
    "]" to "]",
    "<" to "<",
    ">" to ">",
    "=" to "=",
    ":" to ":",
    ";" to ";",
    "\"" to "\"",
    "'" to "'",
    "/" to "/",
    "\\" to "\\",
    "|" to "|",
    "&" to "&",
    "!" to "!",
    "+" to "+",
    "-" to "-",
    "->" to "->"
)

/**
 * Stage 6 Upgraded 2-Row Swipeable Mobile Coding Bar:
 * - Compact status strip (Ln/Col, Engine, Fast, Wrap, Preview XML, Build Hub, Console, Line/Split)
 * - Smooth 2-page HorizontalPager with page indicator dots, subtle haptic feedback, and full `imePadding()` + `navigationBarsPadding()`:
 *   * Page 1 (Cursor & Controls): SHIFT (sticky), TAB, ←, →, ↑, ↓ (hold-to-repeat), Find, Save, Undo, Redo, ESC, Hide KB.
 *   * Page 2 (Code Symbols): { } ( ) [ ] < > = : ; " ' / \ | & ! + - ->.
 */
@Composable
fun QuickSymbolBar(
    cursorLine: Int,
    cursorColumn: Int,
    totalLines: Int,
    engineLabel: String,
    largeFileFastMode: Boolean,
    wordWrapEnabled: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    isBuildRunning: Boolean,
    hasBuildLogs: Boolean,
    isActiveTabLayoutXml: Boolean,
    onInsertSymbol: (String) -> Unit,
    onMoveCursor: (direction: CursorDirection, extendSelection: Boolean) -> Unit,
    onClearSelection: () -> Unit,
    onHideKeyboard: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSaveActive: () -> Unit,
    onOpenSearch: () -> Unit,
    onToggleFastMode: () -> Unit,
    onToggleWordWrap: () -> Unit,
    onOpenXmlPreview: () -> Unit,
    onOpenProBuildDashboard: () -> Unit,
    onOpenBuildConsole: () -> Unit,
    onOpenSelectionTools: () -> Unit,
    activeLanguageModeLabel: String = "",
    isLanguageModeOverridden: Boolean = false,
    onOpenLanguageModePicker: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 2 })
    var shiftActive by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .navigationBarsPadding()
            .imePadding()
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Compact Status Strip + Pager Indicator Dots
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Page indicator dots
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(end = 4.dp)
            ) {
                repeat(2) { idx ->
                    val active = pagerState.currentPage == idx
                    Box(
                        modifier = Modifier
                            .size(width = if (active) 12.dp else 5.dp, height = 5.dp)
                            .clip(CircleShape)
                            .background(
                                if (active) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant
                            )
                    )
                }
            }

            Text(
                text = "Ln $cursorLine:$cursorColumn • ${totalLines}L",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = engineLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary
            )
            if (activeLanguageModeLabel.isNotBlank()) {
                StatusChip(
                    label = if (isLanguageModeOverridden) "$activeLanguageModeLabel*" else activeLanguageModeLabel,
                    highlighted = isLanguageModeOverridden,
                    tag = "status_language_mode_pill",
                    onClick = onOpenLanguageModePicker
                )
            }
            StatusChip(
                label = if (largeFileFastMode) "Fast:ON" else "Fast",
                highlighted = largeFileFastMode,
                tag = "status_fast_mode_chip",
                onClick = onToggleFastMode
            )
            StatusChip(
                label = if (wordWrapEnabled && !largeFileFastMode) "Wrap:ON" else "Wrap",
                highlighted = wordWrapEnabled && !largeFileFastMode,
                tag = "status_word_wrap_chip",
                onClick = onToggleWordWrap
            )
            if (isActiveTabLayoutXml) {
                StatusChip(
                    label = "Preview XML",
                    highlighted = true,
                    tag = "status_preview_xml_chip",
                    onClick = onOpenXmlPreview
                )
            }
            StatusChip(
                label = "Build Hub",
                highlighted = false,
                tag = "status_build_dashboard_chip",
                onClick = onOpenProBuildDashboard
            )
            StatusChip(
                label = when {
                    isBuildRunning -> "Building…"
                    hasBuildLogs -> "Console •"
                    else -> "Console"
                },
                highlighted = isBuildRunning,
                tag = "status_build_console_chip",
                onClick = onOpenBuildConsole
            )
            StatusChip(
                label = "Line / Split",
                highlighted = false,
                tag = "status_line_tools_chip",
                onClick = onOpenSelectionTools
            )
        }

        // 2-Page Swipeable Accessory Bar (Page 1: Cursor & Controls, Page 2: Code Symbols)
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) { page ->
            if (page == 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CodingKeyButton(
                        label = "SHIFT",
                        highlighted = shiftActive,
                        tag = "quick_key_shift",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            shiftActive = !shiftActive
                        }
                    )
                    CodingKeyButton(
                        label = "TAB",
                        highlighted = true,
                        tag = "quick_sym_TAB",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onInsertSymbol("    ")
                        }
                    )
                    RepeatableCursorKey(
                        label = "←",
                        tag = "quick_key_left",
                        onStep = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onMoveCursor(CursorDirection.LEFT, shiftActive)
                        }
                    )
                    RepeatableCursorKey(
                        label = "→",
                        tag = "quick_key_right",
                        onStep = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onMoveCursor(CursorDirection.RIGHT, shiftActive)
                        }
                    )
                    RepeatableCursorKey(
                        label = "↑",
                        tag = "quick_key_up",
                        onStep = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onMoveCursor(CursorDirection.UP, shiftActive)
                        }
                    )
                    RepeatableCursorKey(
                        label = "↓",
                        tag = "quick_key_down",
                        onStep = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onMoveCursor(CursorDirection.DOWN, shiftActive)
                        }
                    )
                    CodingKeyButton(
                        label = "Find",
                        tag = "quick_key_find",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenSearch()
                        }
                    )
                    CodingKeyButton(
                        label = "Save",
                        tag = "quick_key_save",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSaveActive()
                        }
                    )
                    CodingKeyButton(
                        label = "↶",
                        enabled = canUndo,
                        tag = "atomic_undo_button",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onUndo()
                        }
                    )
                    CodingKeyButton(
                        label = "↷",
                        enabled = canRedo,
                        tag = "atomic_redo_button",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onRedo()
                        }
                    )
                    CodingKeyButton(
                        label = "ESC",
                        tag = "quick_key_esc",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            shiftActive = false
                            onClearSelection()
                        }
                    )
                    CodingKeyButton(
                        label = "⌄ KB",
                        tag = "quick_key_hide_kb",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onHideKeyboard()
                        }
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for ((label, insertion) in CODE_SYMBOLS) {
                        CodingKeyButton(
                            label = label,
                            tag = "quick_sym_$label",
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onInsertSymbol(insertion)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusChip(
    label: String,
    highlighted: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = if (highlighted) MaterialTheme.colorScheme.secondaryContainer
        else MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(
            1.dp,
            if (highlighted) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier.testTag(tag)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (highlighted) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun CodingKeyButton(
    label: String,
    highlighted: Boolean = false,
    enabled: Boolean = true,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        color = when {
            highlighted -> MaterialTheme.colorScheme.primaryContainer
            !enabled -> MaterialTheme.colorScheme.surfaceContainerLow
            else -> MaterialTheme.colorScheme.surfaceContainer
        },
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(
            1.dp,
            if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .height(36.dp)
            .widthIn(min = 40.dp)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = label,
                fontFamily = JetBrainsMonoFamily,
                style = MaterialTheme.typography.labelMedium,
                color = when {
                    !enabled -> MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                    highlighted -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurface
                }
            )
        }
    }
}

@Composable
private fun RepeatableCursorKey(
    label: String,
    tag: String,
    onStep: () -> Unit
) {
    val latestOnStep by rememberUpdatedState(onStep)
    val scope = rememberCoroutineScope()

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .height(36.dp)
            .widthIn(min = 42.dp)
            .testTag(tag)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        latestOnStep()
                        val repeatJob = scope.launch {
                            delay(340L)
                            while (true) {
                                latestOnStep()
                                delay(75L)
                            }
                        }
                        tryAwaitRelease()
                        repeatJob.cancel()
                    }
                )
            }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = label,
                fontFamily = JetBrainsMonoFamily,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
