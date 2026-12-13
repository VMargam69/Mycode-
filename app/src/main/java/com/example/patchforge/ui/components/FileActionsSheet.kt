package com.example.patchforge.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.patchforge.editor.NewLineMode
import com.example.patchforge.editor.SmartColorFormatter
import com.example.patchforge.extplugins.ExternalSnippetItem
import com.example.patchforge.guide.GuideLanguage
import com.example.patchforge.plugin.toolchain.ToolchainManager
import com.example.patchforge.ui.i18n.IdeStrKey
import com.example.patchforge.ui.i18n.IdeUiStrings
import com.example.patchforge.workspace.CodeLanguage
import com.example.patchforge.workspace.OpenEditorTab
import com.example.ui.theme.JetBrainsMonoFamily
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val SMART_COLOR_SWATCHES = listOf(
    Triple(99, 102, 241),   // Electric Indigo
    Triple(16, 185, 129),   // Emerald
    Triple(245, 158, 11),   // Amber
    Triple(244, 63, 94),    // Rose
    Triple(56, 189, 248),   // Cyan
    Triple(11, 15, 23),     // Deep Obsidian
    Triple(241, 245, 249)   // Slate White
)

/**
 * Stage 6 File & Tab Power Bottom Sheet.
 * Replaces cramped popup menus with a thumb-friendly Material 3 grouped action sheet:
 * - File Properties Header Card (size, lines, UTF-8, LF/CRLF)
 * - Quick Toggles (Read-Only Mode, Word Wrap, Pin Tab)
 * - Pinned-safe Tab Actions (`Close Others`, `Close Left`, `Close Right`)
 * - Power Tools Grid (Format Code, Syntax Override, LF/CRLF converter, Goto Line, Smart Color Picker, Rename, Share)
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FileActionsSheet(
    activeTab: OpenEditorTab?,
    wordWrapEnabled: Boolean,
    totalOpenTabs: Int,
    onDismiss: () -> Unit,
    onToggleReadOnly: () -> Unit,
    onToggleWordWrap: () -> Unit,
    onTogglePinTab: () -> Unit,
    onCloseOtherTabs: () -> Unit,
    onCloseLeftTabs: () -> Unit,
    onCloseRightTabs: () -> Unit,
    onFormatCode: () -> Unit,
    onOverrideLanguage: (CodeLanguage) -> Unit,
    onConvertNewLineMode: (NewLineMode) -> Unit,
    onOpenGotoLine: () -> Unit,
    onInsertSmartColor: (String) -> Unit,
    onRenameActiveFile: (String) -> Unit,
    onShareActiveFile: () -> Unit,
    onOpenInSvgStudio: () -> Unit = {},
    externalSnippets: List<ExternalSnippetItem> = emptyList(),
    onInsertExternalSnippet: (ExternalSnippetItem) -> Unit = {},
    activeLanguageDisplayName: String? = null,
    onOpenLanguageModePicker: (() -> Unit)? = null,
    onOpenHtmlPreview: (() -> Unit)? = null,
    onOpenMarkdownPreview: (() -> Unit)? = null,
    onRenamePairedTag: (() -> Unit)? = null,
    onOpenQuickBarCustomizer: (() -> Unit)? = null,
    onOpenLspSettings: (() -> Unit)? = null,
    onOpenGuide: () -> Unit = {},
    lastModifiedEpochMs: Long = 0L,
    guideLanguage: GuideLanguage = GuideLanguage.BILINGUAL
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showLanguagePicker by remember { mutableStateOf(false) }
    var showColorPicker by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showPropertiesDialog by remember { mutableStateOf(false) }
    var renameInput by remember(activeTab?.fileName) { mutableStateOf(activeTab?.fileName.orEmpty()) }

    // Smart Color Picker RGB state
    var redSlider by remember { mutableFloatStateOf(99f) }
    var greenSlider by remember { mutableFloatStateOf(102f) }
    var blueSlider by remember { mutableFloatStateOf(241f) }
    var hexInput by remember { mutableStateOf("#6366F1") }

    val byteSize = remember(activeTab?.content) {
        activeTab?.content?.toByteArray(StandardCharsets.UTF_8)?.size?.toLong() ?: 0L
    }
    val lineCount = remember(activeTab?.content) {
        activeTab?.content?.count { it == '\n' }?.plus(1) ?: 0
    }
    val currentEol = remember(activeTab?.content) {
        SmartColorFormatter.detectNewLineMode(activeTab?.content.orEmpty())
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (activeTab == null) {
                Text(
                    text = "Open a file first to access File & Tab Power tools.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 20.dp)
                )
            } else {
                // 1. File Properties Header Card
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("file_properties_header_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = activeTab.fileName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                color = languageBadgeColor(activeTab.language).copy(alpha = 0.18f),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = activeTab.language.displayName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = languageBadgeColor(activeTab.language),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            GuideHelpIconButton(onClick = onOpenGuide, testTag = "file_actions_guide_button")
                        }
                        Text(
                            text = activeTab.relativePath,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MetaPill(ToolchainManager.formatBytes(byteSize))
                            MetaPill("$lineCount lines")
                            MetaPill("UTF-8")
                            MetaPill(if (currentEol == NewLineMode.CRLF) "CRLF" else "LF")
                            if (activeTab.isReadOnly) {
                                MetaPill("READ-ONLY", highlight = true)
                            }
                        }
                    }
                }

                // 2. Quick Toggles Row (Read-Only, Word Wrap, Pin Tab)
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                        ToggleItemRow(
                            icon = Icons.Default.Lock,
                            title = "Read-Only Mode",
                            subtitle = "Prevent accidental typing while reading code",
                            checked = activeTab.isReadOnly,
                            testTag = "toggle_read_only_mode",
                            onCheckedChange = { onToggleReadOnly() }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        ToggleItemRow(
                            icon = Icons.AutoMirrored.Filled.FormatAlignLeft,
                            title = "Word Wrap",
                            subtitle = "Wrap long lines inside viewport",
                            checked = wordWrapEnabled,
                            testTag = "toggle_word_wrap_mode",
                            onCheckedChange = { onToggleWordWrap() }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        ToggleItemRow(
                            icon = Icons.Default.PushPin,
                            title = "Pin Active Tab",
                            subtitle = "Protect this tab during Close Others / Left / Right",
                            checked = activeTab.isPinned,
                            testTag = "toggle_pin_tab",
                            onCheckedChange = { onTogglePinTab() }
                        )
                    }
                }

                // 3. Tab Actions Chip Row
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Tab Actions ($totalOpenTabs open • Pinned tabs stay protected)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onCloseOtherTabs,
                            enabled = totalOpenTabs > 1,
                            modifier = Modifier.testTag("tab_action_close_others")
                        ) {
                            Text("Close Others", style = MaterialTheme.typography.labelMedium)
                        }
                        FilledTonalButton(
                            onClick = onCloseLeftTabs,
                            enabled = totalOpenTabs > 1,
                            modifier = Modifier.testTag("tab_action_close_left")
                        ) {
                            Text("Close Left", style = MaterialTheme.typography.labelMedium)
                        }
                        FilledTonalButton(
                            onClick = onCloseRightTabs,
                            enabled = totalOpenTabs > 1,
                            modifier = Modifier.testTag("tab_action_close_right")
                        ) {
                            Text("Close Right", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                // 4. Power Tools Grid
                Text(
                    text = "Power Tools",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PowerToolChip(
                        icon = Icons.AutoMirrored.Filled.FormatAlignLeft,
                        label = "Format Code",
                        tag = "power_tool_format",
                        onClick = {
                            onFormatCode()
                            onDismiss()
                        }
                    )
                    PowerToolChip(
                        icon = Icons.Default.Code,
                        label = "Mode: ${activeLanguageDisplayName ?: activeTab.language.badge}",
                        tag = "power_tool_syntax",
                        active = showLanguagePicker || activeTab.isLanguageOverridden,
                        onClick = {
                            if (onOpenLanguageModePicker != null) {
                                onDismiss()
                                onOpenLanguageModePicker()
                            } else {
                                showLanguagePicker = !showLanguagePicker
                            }
                        }
                    )
                    PowerToolChip(
                        icon = Icons.Default.SwapVert,
                        label = if (currentEol == NewLineMode.LF) "Convert -> CRLF" else "Convert -> LF",
                        tag = "power_tool_eol",
                        onClick = {
                            val next = if (currentEol == NewLineMode.LF) NewLineMode.CRLF else NewLineMode.LF
                            onConvertNewLineMode(next)
                        }
                    )
                    PowerToolChip(
                        icon = Icons.Default.Tag,
                        label = "Goto Line",
                        tag = "power_tool_goto",
                        onClick = {
                            onDismiss()
                            onOpenGotoLine()
                        }
                    )
                    PowerToolChip(
                        icon = Icons.Default.Palette,
                        label = "Insert Color",
                        tag = "power_tool_color",
                        active = showColorPicker,
                        onClick = { showColorPicker = !showColorPicker }
                    )
                    PowerToolChip(
                        icon = Icons.Default.DriveFileRenameOutline,
                        label = "Rename",
                        tag = "power_tool_rename",
                        onClick = {
                            renameInput = activeTab.fileName
                            showRenameDialog = true
                        }
                    )
                    PowerToolChip(
                        icon = Icons.Default.Info,
                        label = IdeUiStrings.text(IdeStrKey.FILE_PROPERTIES, guideLanguage),
                        tag = "power_tool_properties",
                        onClick = { showPropertiesDialog = true }
                    )
                    PowerToolChip(
                        icon = Icons.Default.Share,
                        label = IdeUiStrings.text(IdeStrKey.SHARE, guideLanguage),
                        tag = "power_tool_share",
                        onClick = {
                            onDismiss()
                            onShareActiveFile()
                        }
                    )
                    if (activeTab.relativePath.endsWith(".svg", ignoreCase = true)) {
                        PowerToolChip(
                            icon = Icons.Default.Draw,
                            label = "SVG Studio",
                            tag = "power_tool_svg_studio",
                            onClick = {
                                onDismiss()
                                onOpenInSvgStudio()
                            }
                        )
                    }
                    if (onOpenHtmlPreview != null &&
                        (activeTab.relativePath.endsWith(".html", ignoreCase = true) ||
                            activeTab.relativePath.endsWith(".htm", ignoreCase = true))
                    ) {
                        PowerToolChip(
                            icon = Icons.Default.Language,
                            label = "Preview HTML",
                            tag = "power_tool_preview_html",
                            active = true,
                            onClick = {
                                onDismiss()
                                onOpenHtmlPreview()
                            }
                        )
                    }
                    if (onOpenMarkdownPreview != null &&
                        (activeTab.relativePath.endsWith(".md", ignoreCase = true) ||
                            activeTab.relativePath.endsWith(".markdown", ignoreCase = true))
                    ) {
                        PowerToolChip(
                            icon = Icons.Default.Description,
                            label = "Preview MD",
                            tag = "power_tool_preview_md",
                            active = true,
                            onClick = {
                                onDismiss()
                                onOpenMarkdownPreview()
                            }
                        )
                    }
                    if (onRenamePairedTag != null &&
                        (activeTab.relativePath.endsWith(".html", ignoreCase = true) ||
                            activeTab.relativePath.endsWith(".htm", ignoreCase = true) ||
                            activeTab.relativePath.endsWith(".xml", ignoreCase = true) ||
                            activeTab.relativePath.endsWith(".jsx", ignoreCase = true) ||
                            activeTab.relativePath.endsWith(".tsx", ignoreCase = true))
                    ) {
                        PowerToolChip(
                            icon = Icons.Default.Code,
                            label = "Rename Tag",
                            tag = "power_tool_rename_tag",
                            onClick = {
                                onDismiss()
                                onRenamePairedTag()
                            }
                        )
                    }
                    if (onOpenQuickBarCustomizer != null) {
                        PowerToolChip(
                            icon = Icons.Default.Keyboard,
                            label = "Customize Keys",
                            tag = "power_tool_customize_keys",
                            onClick = {
                                onDismiss()
                                onOpenQuickBarCustomizer()
                            }
                        )
                    }
                    if (onOpenLspSettings != null) {
                        PowerToolChip(
                            icon = Icons.Default.Hub,
                            label = "LSP Settings",
                            tag = "power_tool_lsp_settings",
                            onClick = {
                                onDismiss()
                                onOpenLspSettings()
                            }
                        )
                    }
                }

                // Stage 10: Enabled External Plugin Snippets (1-Tap Atomic Undo insertion)
                if (externalSnippets.isNotEmpty()) {
                    Text(
                        text = "External Plugin Snippets (${externalSnippets.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        externalSnippets.take(20).forEach { snip ->
                            PowerToolChip(
                                icon = Icons.Default.Code,
                                label = "${snip.title} (${snip.prefix})",
                                tag = "ext_snippet_chip_${snip.prefix}",
                                onClick = {
                                    onInsertExternalSnippet(snip)
                                    onDismiss()
                                }
                            )
                        }
                    }
                }

                // Inline Syntax Language Override Picker
                if (showLanguagePicker) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        FlowRow(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CodeLanguage.entries.forEach { lang ->
                                FilterChip(
                                    selected = activeTab.language == lang,
                                    onClick = {
                                        onOverrideLanguage(lang)
                                        showLanguagePicker = false
                                    },
                                    label = { Text(lang.displayName, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                }

                // Inline Smart Color Picker
                if (showColorPicker) {
                    val r = redSlider.toInt().coerceIn(0, 255)
                    val g = greenSlider.toInt().coerceIn(0, 255)
                    val b = blueSlider.toInt().coerceIn(0, 255)
                    val formattedLiteral = SmartColorFormatter.formatColorForFile(activeTab.relativePath, r, g, b)
                    val previewColor = Color(r, g, b)

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("smart_color_picker_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(previewColor)
                                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                                    )
                                    Column {
                                        Text(
                                            text = "Smart Color Picker",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = formattedLiteral,
                                            fontFamily = JetBrainsMonoFamily,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }
                                Button(
                                    onClick = {
                                        onInsertSmartColor(formattedLiteral)
                                        onDismiss()
                                    },
                                    modifier = Modifier.testTag("insert_smart_color_button")
                                ) {
                                    Text("Insert")
                                }
                            }

                            // Quick swatches
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SMART_COLOR_SWATCHES.forEach { (sr, sg, sb) ->
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(Color(sr, sg, sb))
                                            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                            .clickable {
                                                redSlider = sr.toFloat()
                                                greenSlider = sg.toFloat()
                                                blueSlider = sb.toFloat()
                                                hexInput = "#%02X%02X%02X".format(sr, sg, sb)
                                            }
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = hexInput,
                                onValueChange = { txt ->
                                    hexInput = txt
                                    SmartColorFormatter.parseHexColor(txt)?.let { argb ->
                                        redSlider = argb[1].toFloat()
                                        greenSlider = argb[2].toFloat()
                                        blueSlider = argb[3].toFloat()
                                    }
                                },
                                label = { Text("Hex (#RRGGBB)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            ColorChannelSlider("R", redSlider, Color(0xFFF43F5E)) {
                                redSlider = it
                                hexInput = "#%02X%02X%02X".format(it.toInt(), greenSlider.toInt(), blueSlider.toInt())
                            }
                            ColorChannelSlider("G", greenSlider, Color(0xFF10B981)) {
                                greenSlider = it
                                hexInput = "#%02X%02X%02X".format(redSlider.toInt(), it.toInt(), blueSlider.toInt())
                            }
                            ColorChannelSlider("B", blueSlider, Color(0xFF6366F1)) {
                                blueSlider = it
                                hexInput = "#%02X%02X%02X".format(redSlider.toInt(), greenSlider.toInt(), it.toInt())
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }

    if (showRenameDialog && activeTab != null) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Rename File") },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    label = { Text("New filename") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRenameActiveFile(renameInput.trim())
                        showRenameDialog = false
                        onDismiss()
                    }
                ) { Text("Rename") }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showPropertiesDialog && activeTab != null) {
        val charCount = activeTab.content.length
        val formattedDate = remember(lastModifiedEpochMs) {
            if (lastModifiedEpochMs > 0L) {
                SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date(lastModifiedEpochMs))
            } else {
                "In memory (unsaved / remote)"
            }
        }
        AlertDialog(
            onDismissRequest = { showPropertiesDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(IdeUiStrings.text(IdeStrKey.FILE_PROPERTIES, guideLanguage), fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PropertyDetailRow("File Name", activeTab.fileName)
                    PropertyDetailRow("Relative Path", activeTab.relativePath)
                    PropertyDetailRow("Language Mode", activeLanguageDisplayName ?: activeTab.language.displayName)
                    PropertyDetailRow("File Size", "$byteSize bytes (${ToolchainManager.formatBytes(byteSize)})")
                    PropertyDetailRow("Line Count", "$lineCount")
                    PropertyDetailRow("Characters", "$charCount")
                    PropertyDetailRow("Encoding", "UTF-8 (NFC / Odia Safe)")
                    PropertyDetailRow("Line Ending", if (currentEol == NewLineMode.CRLF) "CRLF (Windows)" else "LF (Unix)")
                    PropertyDetailRow("Last Modified", formattedDate)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showPropertiesDialog = false },
                    modifier = Modifier.testTag("file_properties_ok_button")
                ) { Text(IdeUiStrings.text(IdeStrKey.CLOSE, guideLanguage)) }
            }
        )
    }
}

@Composable
private fun PropertyDetailRow(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = JetBrainsMonoFamily,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun MetaPill(label: String, highlight: Boolean = false) {
    Surface(
        color = if (highlight) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (highlight) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun ToggleItemRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Column {
                Text(title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun PowerToolChip(
    icon: ImageVector,
    label: String,
    tag: String,
    active: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            1.dp,
            if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier.testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun ColorChannelSlider(
    label: String,
    value: Float,
    accent: Color,
    onValueChange: (Float) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "$label ${value.toInt().toString().padStart(3, ' ')}",
            fontFamily = JetBrainsMonoFamily,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            modifier = Modifier.width(42.dp)
        )
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = 0f..255f,
            modifier = Modifier.weight(1f)
        )
    }
}
