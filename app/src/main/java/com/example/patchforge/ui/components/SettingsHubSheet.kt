package com.example.patchforge.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.patchforge.guide.GuideLanguage
import com.example.patchforge.settings.IdeSettingsBackupManager
import com.example.patchforge.settings.IdeSettingsImportResult
import com.example.patchforge.settings.IdeSettingsSnapshot
import com.example.patchforge.settings.TerminalCursorStyle
import com.example.patchforge.theme.CodeForgeThemePresets
import com.example.ui.theme.JetBrainsMonoFamily
import kotlin.math.roundToInt

/**
 * Stage 16 Categorized Beginner-Friendly Settings Hub:
 * - Appearance & Theme (launches 3-Tab Theme Studio)
 * - Editor Settings (Autosave, Format on Save, Word Wrap, Font Size, Tab Size, Spaces, Indent Guides, Smart Extras)
 * - Terminal Settings (Font Size, Cursor Style Block/Underline/Bar, Confirm Before Closing)
 * - Guides & Language (Odia / English / Bilingual, Step-by-Step Tips, Reset Dismissed Banners)
 * - Backup & Advanced (SAF Export/Import `settings.json`, Built-in `Edit settings.json` modal, Restore Defaults)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsHubSheet(
    settings: IdeSettingsSnapshot,
    onUpdateSettings: (IdeSettingsSnapshot) -> Unit,
    onOpenThemeStudio: () -> Unit,
    onResetDismissedGuideBanners: () -> Unit,
    onBackupSettingsViaSaf: () -> Unit,
    onRestoreSettingsViaSaf: () -> Unit,
    onApplyEditedJson: (String) -> IdeSettingsImportResult,
    onRestoreDefaults: () -> Unit,
    onOpenGuide: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val lang = settings.guideLanguage
    var showJsonEditorDialog by remember { mutableStateOf(false) }
    var jsonDraft by remember { mutableStateOf("") }
    var jsonError by remember { mutableStateOf<String?>(null) }
    var showRestoreDefaultsConfirm by remember { mutableStateOf(false) }

    val appThemeName = remember(settings.appThemeId) { CodeForgeThemePresets.findById(settings.appThemeId).displayName }
    val editorThemeName = remember(settings.editorThemeId) { CodeForgeThemePresets.findById(settings.editorThemeId).displayName }
    val terminalThemeName = remember(settings.terminalThemeId) { CodeForgeThemePresets.findById(settings.terminalThemeId).displayName }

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
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .testTag("settings_hub_sheet"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (lang == GuideLanguage.ODIA) "ସେଟିଂସ୍ ହବ୍ (Settings Hub)" else "Settings Hub",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = when (lang) {
                            GuideLanguage.ODIA -> "ଥିମ୍, ଏଡିଟର୍, ଟର୍ମିନାଲ୍, ଭାଷା ଓ settings.json ବ୍ୟାକଅପ୍"
                            GuideLanguage.ENGLISH -> "Appearance, Editor, Terminal, Guides & Safe JSON Backup"
                            GuideLanguage.BILINGUAL -> "Appearance • Editor • Terminal • settings.json Backup"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                GuideHelpIconButton(
                    onClick = onOpenGuide,
                    testTag = "settings_hub_guide_button"
                )
            }

            // 1. Appearance & Theme
            SettingsGroupCard(
                title = if (lang == GuideLanguage.ODIA) "🎨 ରୂପରେଖ ଓ ଥିମ୍" else "🎨 Appearance & Theme"
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onDismiss()
                            onOpenThemeStudio()
                        }
                        .padding(horizontal = 12.dp, vertical = 12.dp)
                        .testTag("settings_open_theme_studio"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Palette,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Open Theme Studio",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "App: $appThemeName • Editor: $editorThemeName • Terminal: $terminalThemeName",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 2. Editor Settings
            SettingsGroupCard(
                title = if (lang == GuideLanguage.ODIA) "📝 ଏଡିଟର୍ ସେଟିଂସ୍ (Editor)" else "📝 Editor Settings"
            ) {
                SettingsToggleRow(
                    title = "Autosave Active File",
                    subtitle = if (lang == GuideLanguage.ODIA) {
                        "ଟାଇପ୍ ବନ୍ଦ କରିବାର ${settings.autosaveDelayMs}ms ପରେ ଆପେ ସେଭ୍ ହେବ"
                    } else {
                        "Automatically save edits after ${settings.autosaveDelayMs}ms idle"
                    },
                    checked = settings.autosaveEnabled,
                    testTag = "settings_toggle_autosave",
                    onCheckedChange = { onUpdateSettings(settings.copy(autosaveEnabled = it)) }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsToggleRow(
                    title = "Format on Save",
                    subtitle = if (lang == GuideLanguage.ODIA) "ସେଭ୍ କରିବା ବେଳେ କୋଡ୍ ଅଟୋ-ଫର୍ମାଟ୍ କରନ୍ତୁ" else "Cleanly format indentation when saving",
                    checked = settings.formatOnSave,
                    testTag = "settings_toggle_format_on_save",
                    onCheckedChange = { onUpdateSettings(settings.copy(formatOnSave = it)) }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsToggleRow(
                    title = "Word Wrap",
                    subtitle = if (lang == GuideLanguage.ODIA) "ଲମ୍ବା ଲାଇନ୍‌କୁ ସ୍କ୍ରିନ୍ ଭିତରେ ଭାଙ୍ଗି ଦେଖାନ୍ତୁ" else "Wrap long code lines inside screen width",
                    checked = settings.wordWrap,
                    testTag = "settings_toggle_word_wrap",
                    onCheckedChange = { onUpdateSettings(settings.copy(wordWrap = it)) }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Font Size Slider (10..28 sp)
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Editor Font Size",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${settings.fontSizeSp} sp",
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = settings.fontSizeSp.toFloat(),
                        onValueChange = { value ->
                            onUpdateSettings(settings.copy(fontSizeSp = value.roundToInt()))
                        },
                        valueRange = IdeSettingsSnapshot.MIN_EDITOR_FONT_SP.toFloat()..IdeSettingsSnapshot.MAX_EDITOR_FONT_SP.toFloat(),
                        modifier = Modifier.testTag("settings_editor_font_slider")
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Tab Size selector (2 | 4 | 8)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Tab Size",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(2, 4, 8).forEach { size ->
                            FilterChip(
                                selected = settings.tabSize == size,
                                onClick = { onUpdateSettings(settings.copy(tabSize = size)) },
                                label = { Text("$size spaces") },
                                modifier = Modifier.testTag("settings_tab_size_$size")
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsToggleRow(
                    title = "Show Spaces / Whitespace",
                    subtitle = "Render faint whitespace dots for indentation debugging",
                    checked = settings.showSpaces,
                    testTag = "settings_toggle_show_spaces",
                    onCheckedChange = { onUpdateSettings(settings.copy(showSpaces = it)) }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsToggleRow(
                    title = "Show Indent Guides",
                    subtitle = "Draw subtle vertical guide lines for nested code blocks",
                    checked = settings.showIndentGuides,
                    testTag = "settings_toggle_indent_guides",
                    onCheckedChange = { onUpdateSettings(settings.copy(showIndentGuides = it)) }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsToggleRow(
                    title = "Rainbow Brackets",
                    subtitle = "Color-match nested (), [], and {} pairs",
                    checked = settings.rainbowBrackets,
                    testTag = "settings_toggle_rainbow_brackets",
                    onCheckedChange = { onUpdateSettings(settings.copy(rainbowBrackets = it)) }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsToggleRow(
                    title = "Inline Color Chips",
                    subtitle = "Show clickable color swatches for #HEX / 0xAARRGGBB literals",
                    checked = settings.inlineColorChips,
                    testTag = "settings_toggle_color_chips",
                    onCheckedChange = { onUpdateSettings(settings.copy(inlineColorChips = it)) }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsToggleRow(
                    title = "Emmet Abbreviations",
                    subtitle = "Expand !, ul>li*3, div.card in HTML/XML/JSX",
                    checked = settings.emmetEnabled,
                    testTag = "settings_toggle_emmet",
                    onCheckedChange = { onUpdateSettings(settings.copy(emmetEnabled = it)) }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsToggleRow(
                    title = "Tag Auto-Rename",
                    subtitle = "Quick paired opening & closing tag rename in HTML/XML",
                    checked = settings.tagAutoRename,
                    testTag = "settings_toggle_tag_rename",
                    onCheckedChange = { onUpdateSettings(settings.copy(tagAutoRename = it)) }
                )
            }

            // 3. Terminal Settings
            SettingsGroupCard(
                title = if (lang == GuideLanguage.ODIA) "💻 ଟର୍ମିନାଲ୍ ସେଟିଂସ୍ (Terminal)" else "💻 Terminal Settings"
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Terminal Font Size",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${settings.terminalFontSizeSp} sp",
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = settings.terminalFontSizeSp.toFloat(),
                        onValueChange = { value ->
                            onUpdateSettings(settings.copy(terminalFontSizeSp = value.roundToInt()))
                        },
                        valueRange = IdeSettingsSnapshot.MIN_TERMINAL_FONT_SP.toFloat()..IdeSettingsSnapshot.MAX_TERMINAL_FONT_SP.toFloat(),
                        modifier = Modifier.testTag("settings_terminal_font_slider")
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Cursor Style",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TerminalCursorStyle.entries.forEach { style ->
                            FilterChip(
                                selected = settings.terminalCursorStyle == style,
                                onClick = { onUpdateSettings(settings.copy(terminalCursorStyle = style)) },
                                label = {
                                    Text(if (lang == GuideLanguage.ODIA) style.labelOdia else style.labelEn)
                                },
                                modifier = Modifier.testTag("settings_cursor_${style.id}")
                            )
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsToggleRow(
                    title = "Confirm Before Closing Running Shell",
                    subtitle = "Prevent accidental loss of active terminal sessions",
                    checked = settings.confirmTerminalClose,
                    testTag = "settings_toggle_confirm_terminal",
                    onCheckedChange = { onUpdateSettings(settings.copy(confirmTerminalClose = it)) }
                )
            }

            // 4. Guides & Language
            SettingsGroupCard(
                title = if (lang == GuideLanguage.ODIA) "🗣️ ଗାଇଡ୍ ଓ ଭାଷା (Guides & Language)" else "🗣️ Guides & Language"
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (lang == GuideLanguage.ODIA) "ଗାଇଡ୍ ଭାଷା ବାଛନ୍ତୁ" else "Guide & Tip Language",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        GuideLanguage.entries.forEach { gl ->
                            FilterChip(
                                selected = settings.guideLanguage == gl,
                                onClick = { onUpdateSettings(settings.copy(guideLanguage = gl)) },
                                label = { Text(gl.label) },
                                modifier = Modifier.testTag("settings_lang_${gl.id}")
                            )
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsToggleRow(
                    title = "Show Step-by-Step Guide Strips",
                    subtitle = if (lang == GuideLanguage.ODIA) "ପ୍ରତି ମୁଖ୍ୟ ସ୍କ୍ରିନ୍‌ରେ ସହାୟକ ଟିପ୍ସ୍ ଦେଖାନ୍ତୁ" else "Display friendly 1-line next-step tips on key screens",
                    checked = settings.showStepByStepTips,
                    testTag = "settings_toggle_tips",
                    onCheckedChange = { onUpdateSettings(settings.copy(showStepByStepTips = it)) }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Dismissed guide banners",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(
                        onClick = onResetDismissedGuideBanners,
                        modifier = Modifier.testTag("settings_reset_banners")
                    ) {
                        Text("Show All Again")
                    }
                }
            }

            // 5. Backup & Advanced
            SettingsGroupCard(
                title = if (lang == GuideLanguage.ODIA) "💾 ବ୍ୟାକଅପ୍ ଓ ଆଡଭାନ୍ସଡ୍ (settings.json)" else "💾 Backup & Advanced"
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (lang == GuideLanguage.ODIA) {
                            "ସୁରକ୍ଷା ନିୟମ: settings.json ରେ କେବେ ବି GitHub PAT, ପାସୱାର୍ଡ, SSH Key କିମ୍ବା App Lock PIN ସେଭ୍ ହୁଏ ନାହିଁ।"
                        } else {
                            "Security Guarantee: GitHub PATs, FTP/SFTP passwords, SSH keys, and App Lock PINs are NEVER exported to settings.json."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onBackupSettingsViaSaf,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_backup_saf_button")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Backup", maxLines = 1)
                        }
                        FilledTonalButton(
                            onClick = onRestoreSettingsViaSaf,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_restore_saf_button")
                        ) {
                            Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Restore", maxLines = 1)
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            jsonDraft = IdeSettingsBackupManager.exportToJson(settings)
                            jsonError = null
                            showJsonEditorDialog = true
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_edit_json_button")
                    ) {
                        Icon(Icons.Default.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Edit settings.json Directly")
                    }
                    OutlinedButton(
                        onClick = { showRestoreDefaultsConfirm = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_restore_defaults_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.RestartAlt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Restore Default Settings", color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
        }
    }

    if (showJsonEditorDialog) {
        AlertDialog(
            onDismissRequest = { showJsonEditorDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Edit settings.json", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = jsonDraft,
                        onValueChange = {
                            jsonDraft = it
                            jsonError = null
                        },
                        textStyle = TextStyle(
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 200.dp, max = 320.dp)
                            .testTag("settings_json_editor_input")
                    )
                    jsonError?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        when (val res = onApplyEditedJson(jsonDraft)) {
                            is IdeSettingsImportResult.Success -> {
                                showJsonEditorDialog = false
                            }
                            is IdeSettingsImportResult.Error -> {
                                jsonError = if (lang == GuideLanguage.ODIA) res.messageOdia else "${res.messageEn}\n${res.messageOdia}"
                            }
                        }
                    },
                    modifier = Modifier.testTag("settings_json_apply_button")
                ) {
                    Text("Apply & Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showJsonEditorDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showRestoreDefaultsConfirm) {
        AlertDialog(
            onDismissRequest = { showRestoreDefaultsConfirm = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Restore Default Settings?") },
            text = {
                Text(
                    text = if (lang == GuideLanguage.ODIA) {
                        "ଏହା ଥିମ୍, ଏଡିଟର୍ ଓ ଟର୍ମିନାଲ୍ ସେଟିଂସ୍‌କୁ ଡିଫଲ୍ଟ ଅବସ୍ଥାକୁ ଫେରାଇ ଆଣିବ। ଆପଣଙ୍କ ପ୍ରୋଜେକ୍ଟ ଫାଇଲ୍ ଓ GitHub ଲଗଇନ୍ ସୁରକ୍ଷିତ ରହିବ।"
                    } else {
                        "Reset Theme, Editor, and Terminal preferences to factory defaults? Your project files, GitHub login, and security keys remain untouched."
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRestoreDefaultsConfirm = false
                        onRestoreDefaults()
                    },
                    modifier = Modifier.testTag("settings_restore_defaults_confirm")
                ) {
                    Text("Restore Defaults", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreDefaultsConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SettingsGroupCard(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                content()
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
