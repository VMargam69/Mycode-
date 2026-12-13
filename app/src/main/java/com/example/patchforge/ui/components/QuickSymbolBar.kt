package com.example.patchforge.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.patchforge.editor.CursorDirection
import com.example.patchforge.smarteditor.DetectedColorChip
import com.example.patchforge.smarteditor.QuickKeyActionType
import com.example.patchforge.smarteditor.QuickSymbolBarConfig
import com.example.patchforge.smarteditor.RainbowBracketAnalysis
import com.example.ui.theme.JetBrainsMonoFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Stage 12 Upgraded Customizable 2-Row Swipeable Mobile Coding Bar:
 * - Optional compact Inline Color Chips row (clickable color swatches opening Smart Color Picker).
 * - Compact status strip (Ln/Col, Engine, Language Mode, Rainbow Brackets pill, Preview HTML/MD/XML,
 *   LSP pill, Fast, Wrap, Build Hub, Console, Line/Split, ⚙ Keys).
 * - Smooth 2-page HorizontalPager consuming user-customized Page 1 & Page 2 keys (including ⚡Emmet).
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
    isActiveTabHtml: Boolean = false,
    isActiveTabMarkdown: Boolean = false,
    onOpenHtmlPreview: () -> Unit = {},
    onOpenMarkdownPreview: () -> Unit = {},
    quickSymbolConfig: QuickSymbolBarConfig = QuickSymbolBarConfig(),
    onOpenCustomizeQuickBar: () -> Unit = {},
    onExpandEmmet: () -> Unit = {},
    rainbowBracketsEnabled: Boolean = true,
    rainbowBracketAnalysis: RainbowBracketAnalysis = RainbowBracketAnalysis(),
    onToggleRainbowBrackets: () -> Unit = {},
    detectedColorChips: List<DetectedColorChip> = emptyList(),
    onColorChipClicked: (DetectedColorChip) -> Unit = {},
    lspStatusLabel: String = "",
    isLspConnected: Boolean = false,
    onOpenLspSettings: () -> Unit = {},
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

        // Stage 12 Inline Color Chips bar (unobtrusive single slim strip; bypassed in Fast Mode)
        if (!largeFileFastMode && detectedColorChips.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .testTag("inline_color_chips_bar"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Colors:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                detectedColorChips.forEach { chip ->
                    val swatchColor = Color(chip.argb.toInt())
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .clickable { onColorChipClicked(chip) }
                            .testTag("color_chip_${chip.token}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(11.dp)
                                    .clip(CircleShape)
                                    .background(swatchColor)
                                    .border(0.8.dp, MaterialTheme.colorScheme.outline, CircleShape)
                            )
                            Text(
                                text = chip.token,
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        }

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
            if (isActiveTabHtml) {
                StatusChip(
                    label = "Preview HTML",
                    highlighted = true,
                    tag = "status_preview_html_chip",
                    onClick = onOpenHtmlPreview
                )
            }
            if (isActiveTabMarkdown) {
                StatusChip(
                    label = "Preview MD",
                    highlighted = true,
                    tag = "status_preview_md_chip",
                    onClick = onOpenMarkdownPreview
                )
            }
            if (isActiveTabLayoutXml) {
                StatusChip(
                    label = "Preview XML",
                    highlighted = true,
                    tag = "status_preview_xml_chip",
                    onClick = onOpenXmlPreview
                )
            }
            // Rainbow Brackets live depth pill
            val rainbowLabel = when {
                !rainbowBracketsEnabled -> "{ } OFF"
                rainbowBracketAnalysis.bypassedForPerformance -> "{ } Fast"
                rainbowBracketAnalysis.unmatchedCount > 0 -> "{ } !${rainbowBracketAnalysis.unmatchedCount}"
                else -> "{ } D${rainbowBracketAnalysis.cursorDepth}"
            }
            val rainbowTint = when {
                !rainbowBracketsEnabled -> null
                rainbowBracketAnalysis.unmatchedCount > 0 -> Color(0xFFF43F5E)
                else -> Color(rainbowBracketAnalysis.activeBracketColorArgb.toInt())
            }
            StatusChip(
                label = rainbowLabel,
                highlighted = rainbowBracketsEnabled && !rainbowBracketAnalysis.bypassedForPerformance,
                customTint = rainbowTint,
                tag = "status_rainbow_brackets_chip",
                onClick = onToggleRainbowBrackets
            )
            if (lspStatusLabel.isNotBlank()) {
                StatusChip(
                    label = lspStatusLabel,
                    highlighted = isLspConnected,
                    tag = "status_lsp_chip",
                    onClick = onOpenLspSettings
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
            StatusChip(
                label = "⚙ Keys",
                highlighted = false,
                tag = "status_customize_keys_chip",
                onClick = onOpenCustomizeQuickBar
            )
        }

        // 2-Page Swipeable Customizable Accessory Bar
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) { page ->
            val keys = if (page == 0) quickSymbolConfig.page1Keys else quickSymbolConfig.page2Keys
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                keys.forEach { key ->
                    when (key.actionType) {
                        QuickKeyActionType.SHIFT -> CodingKeyButton(
                            label = key.label,
                            highlighted = shiftActive,
                            tag = "quick_key_shift",
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                shiftActive = !shiftActive
                            }
                        )
                        QuickKeyActionType.TAB -> CodingKeyButton(
                            label = key.label,
                            highlighted = true,
                            tag = "quick_sym_TAB",
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onInsertSymbol(key.insertText.ifEmpty { "    " })
                            }
                        )
                        QuickKeyActionType.CURSOR_LEFT -> RepeatableCursorKey(
                            label = key.label,
                            tag = "quick_key_left",
                            onStep = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onMoveCursor(CursorDirection.LEFT, shiftActive)
                            }
                        )
                        QuickKeyActionType.CURSOR_RIGHT -> RepeatableCursorKey(
                            label = key.label,
                            tag = "quick_key_right",
                            onStep = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onMoveCursor(CursorDirection.RIGHT, shiftActive)
                            }
                        )
                        QuickKeyActionType.CURSOR_UP -> RepeatableCursorKey(
                            label = key.label,
                            tag = "quick_key_up",
                            onStep = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onMoveCursor(CursorDirection.UP, shiftActive)
                            }
                        )
                        QuickKeyActionType.CURSOR_DOWN -> RepeatableCursorKey(
                            label = key.label,
                            tag = "quick_key_down",
                            onStep = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onMoveCursor(CursorDirection.DOWN, shiftActive)
                            }
                        )
                        QuickKeyActionType.EMMET -> CodingKeyButton(
                            label = key.label,
                            highlighted = true,
                            tag = "quick_key_emmet",
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onExpandEmmet()
                            }
                        )
                        QuickKeyActionType.FIND -> CodingKeyButton(
                            label = key.label,
                            tag = "quick_key_find",
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onOpenSearch()
                            }
                        )
                        QuickKeyActionType.SAVE -> CodingKeyButton(
                            label = key.label,
                            tag = "quick_key_save",
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSaveActive()
                            }
                        )
                        QuickKeyActionType.UNDO -> CodingKeyButton(
                            label = key.label,
                            enabled = canUndo,
                            tag = "atomic_undo_button",
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onUndo()
                            }
                        )
                        QuickKeyActionType.REDO -> CodingKeyButton(
                            label = key.label,
                            enabled = canRedo,
                            tag = "atomic_redo_button",
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onRedo()
                            }
                        )
                        QuickKeyActionType.ESC -> CodingKeyButton(
                            label = key.label,
                            tag = "quick_key_esc",
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                shiftActive = false
                                onClearSelection()
                            }
                        )
                        QuickKeyActionType.HIDE_KB -> CodingKeyButton(
                            label = key.label,
                            tag = "quick_key_hide_kb",
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onHideKeyboard()
                            }
                        )
                        QuickKeyActionType.INSERT_TEXT -> CodingKeyButton(
                            label = key.label,
                            tag = "quick_sym_${key.label}",
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onInsertSymbol(key.insertText.ifEmpty { key.label })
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
    customTint: Color? = null,
    onClick: () -> Unit
) {
    val activeTint = customTint ?: MaterialTheme.colorScheme.secondary
    Surface(
        onClick = onClick,
        color = if (highlighted) activeTint.copy(alpha = 0.16f)
        else MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(
            1.dp,
            if (highlighted) activeTint else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier.testTag(tag)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (highlighted) activeTint else MaterialTheme.colorScheme.onSurfaceVariant,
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
