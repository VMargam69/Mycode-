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
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tune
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
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.example.patchforge.ui.i18n.IdeStrKey
import com.example.patchforge.ui.i18n.IdeUiStrings
import com.example.ui.theme.JetBrainsMonoFamily
import kotlin.math.roundToInt

/**
 * Stage 16.1 Categorized Beginner-Friendly Settings Hub:
 * - Zero raw Unicode emojis (crisp Material 3 vector icons on every section header).
 * - 100% localized via `IdeUiStrings` (Odia / English / Bilingual).
 * - Includes `confirmBeforeExit` and `confirmTerminalClose` safety toggles wired end-to-end.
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
                        text = IdeUiStrings.text(IdeStrKey.SETTINGS_TITLE, lang),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = IdeUiStrings.text(IdeStrKey.SETTINGS_SUBTITLE, lang),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                GuideHelpIconButton(
                    onClick = onOpenGuide,
                    testTag = "settings_hub_guide_button"
                )
            }

            // 1. Appearance & Theme
            SettingsGroupCard(
                icon = Icons.Default.Palette,
                title = IdeUiStrings.text(IdeStrKey.SETTINGS_SEC_APPEARANCE, lang)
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
                            text = IdeUiStrings.text(IdeStrKey.SETTINGS_OPEN_THEME_STUDIO, lang),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${IdeUiStrings.text(IdeStrKey.THEME_TAB_APP, lang)}: $appThemeName • ${IdeUiStrings.text(IdeStrKey.THEME_TAB_EDITOR, lang)}: $editorThemeName • ${IdeUiStrings.text(IdeStrKey.THEME_TAB_TERMINAL, lang)}: $terminalThemeName",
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
                icon = Icons.Default.Tune,
                title = IdeUiStrings.text(IdeStrKey.SETTINGS_SEC_EDITOR, lang)
            ) {
                SettingsToggleRow(
                    title = IdeUiStrings.text(IdeStrKey.SETTINGS_AUTOSAVE_TITLE, lang),
                    subtitle = IdeUiStrings.autosaveSubtitle(settings.autosaveDelayMs, lang),
                    checked = settings.autosaveEnabled,
                    testTag = "settings_toggle_autosave",
                    onCheckedChange = { onUpdateSettings(settings.copy(autosaveEnabled = it)) }
                )
                Column(
                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = IdeUiStrings.text(IdeStrKey.SETTINGS_AUTOSAVE_DELAY_LABEL, lang),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            500L to "0.5s",
                            1500L to "1.5s",
                            3000L to "3s",
                            5000L to "5s"
                        ).forEach { (delayMs, label) ->
                            FilterChip(
                                selected = settings.autosaveDelayMs == delayMs,
                                enabled = settings.autosaveEnabled,
                                onClick = { onUpdateSettings(settings.copy(autosaveDelayMs = delayMs)) },
                                label = { Text(label, maxLines = 1) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_autosave_delay_$delayMs")
                            )
                        }
                    }
                    Text(
                        text = IdeUiStrings.text(IdeStrKey.SETTINGS_AUTOSAVE_APP_SWITCH_SUB, lang),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsToggleRow(
                    title = IdeUiStrings.text(IdeStrKey.SETTINGS_FORMAT_ON_SAVE_TITLE, lang),
                    subtitle = IdeUiStrings.text(IdeStrKey.SETTINGS_FORMAT_ON_SAVE_SUB, lang),
                    checked = settings.formatOnSave,
                    testTag = "settings_toggle_format_on_save",
                    onCheckedChange = { onUpdateSettings(settings.copy(formatOnSave = it)) }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsToggleRow(
                    title = IdeUiStrings.text(IdeStrKey.SETTINGS_WORD_WRAP_TITLE, lang),
                    subtitle = IdeUiStrings.text(IdeStrKey.SETTINGS_WORD_WRAP_SUB, lang),
                    checked = settings.wordWrap,
                    testTag = "settings_toggle_word_wrap",
                    onCheckedChange = { onUpdateSettings(settings.copy(wordWrap = it)) }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Font Size Slider (10..28 sp)
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = IdeUiStrings.text(IdeStrKey.SETTINGS_EDITOR_FONT_SIZE, lang),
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
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = IdeUiStrings.text(IdeStrKey.SETTINGS_TAB_SIZE, lang),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val unitLabel = IdeUiStrings.text(IdeStrKey.SETTINGS_SPACES_UNIT, lang)
                        listOf(2, 4, 8).forEach { size ->
                            FilterChip(
                                selected = settings.tabSize == size,
                                onClick = { onUpdateSettings(settings.copy(tabSize = size)) },
                                label = { Text("$size $unitLabel", maxLines = 1) },
                                modifier = Modifier.testTag("settings_tab_size_$size")
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsToggleRow(
                    title = IdeUiStrings.text(IdeStrKey.SETTINGS_SHOW_SPACES_TITLE, lang),
                    subtitle = IdeUiStrings.text(IdeStrKey.SETTINGS_SHOW_SPACES_SUB, lang),
                    checked = settings.showSpaces,
                    testTag = "settings_toggle_show_spaces",
                    onCheckedChange = { onUpdateSettings(settings.copy(showSpaces = it)) }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsToggleRow(
                    title = IdeUiStrings.text(IdeStrKey.SETTINGS_INDENT_GUIDES_TITLE, lang),
                    subtitle = IdeUiStrings.text(IdeStrKey.SETTINGS_INDENT_GUIDES_SUB, lang),
                    checked = settings.showIndentGuides,
                    testTag = "settings_toggle_indent_guides",
                    onCheckedChange = { onUpdateSettings(settings.copy(showIndentGuides = it)) }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsToggleRow(
                    title = IdeUiStrings.text(IdeStrKey.SETTINGS_RAINBOW_BRACKETS_TITLE, lang),
                    subtitle = IdeUiStrings.text(IdeStrKey.SETTINGS_RAINBOW_BRACKETS_SUB, lang),
                    checked = settings.rainbowBrackets,
                    testTag = "settings_toggle_rainbow_brackets",
                    onCheckedChange = { onUpdateSettings(settings.copy(rainbowBrackets = it)) }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsToggleRow(
                    title = IdeUiStrings.text(IdeStrKey.SETTINGS_COLOR_CHIPS_TITLE, lang),
                    subtitle = IdeUiStrings.text(IdeStrKey.SETTINGS_COLOR_CHIPS_SUB, lang),
                    checked = settings.inlineColorChips,
                    testTag = "settings_toggle_color_chips",
                    onCheckedChange = { onUpdateSettings(settings.copy(inlineColorChips = it)) }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsToggleRow(
                    title = IdeUiStrings.text(IdeStrKey.SETTINGS_EMMET_TITLE, lang),
                    subtitle = IdeUiStrings.text(IdeStrKey.SETTINGS_EMMET_SUB, lang),
                    checked = settings.emmetEnabled,
                    testTag = "settings_toggle_emmet",
                    onCheckedChange = { onUpdateSettings(settings.copy(emmetEnabled = it)) }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsToggleRow(
                    title = IdeUiStrings.text(IdeStrKey.SETTINGS_TAG_RENAME_TITLE, lang),
                    subtitle = IdeUiStrings.text(IdeStrKey.SETTINGS_TAG_RENAME_SUB, lang),
                    checked = settings.tagAutoRename,
                    testTag = "settings_toggle_tag_rename",
                    onCheckedChange = { onUpdateSettings(settings.copy(tagAutoRename = it)) }
                )
            }

            // 3. Terminal Settings
            SettingsGroupCard(
                icon = Icons.Default.Terminal,
                title = IdeUiStrings.text(IdeStrKey.SETTINGS_SEC_TERMINAL, lang)
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = IdeUiStrings.text(IdeStrKey.SETTINGS_TERMINAL_FONT_SIZE, lang),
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
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = IdeUiStrings.text(IdeStrKey.SETTINGS_CURSOR_STYLE, lang),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TerminalCursorStyle.entries.forEach { style ->
                            FilterChip(
                                selected = settings.terminalCursorStyle == style,
                                onClick = { onUpdateSettings(settings.copy(terminalCursorStyle = style)) },
                                label = {
                                    Text(
                                        text = if (lang == GuideLanguage.ODIA) style.labelOdia else style.labelEn,
                                        maxLines = 1
                                    )
                                },
                                modifier = Modifier.testTag("settings_cursor_${style.id}")
                            )
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsToggleRow(
                    title = IdeUiStrings.text(IdeStrKey.SETTINGS_CONFIRM_TERMINAL_TITLE, lang),
                    subtitle = IdeUiStrings.text(IdeStrKey.SETTINGS_CONFIRM_TERMINAL_SUB, lang),
                    checked = settings.confirmTerminalClose,
                    testTag = "settings_toggle_confirm_terminal",
                    onCheckedChange = { onUpdateSettings(settings.copy(confirmTerminalClose = it)) }
                )
            }

            // 4. General, Guides & Language
            SettingsGroupCard(
                icon = Icons.Default.Translate,
                title = IdeUiStrings.text(IdeStrKey.SETTINGS_SEC_GUIDES_LANG, lang)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = IdeUiStrings.text(IdeStrKey.SETTINGS_GUIDE_LANGUAGE, lang),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GuideLanguage.entries.forEach { gl ->
                            FilterChip(
                                selected = settings.guideLanguage == gl,
                                onClick = { onUpdateSettings(settings.copy(guideLanguage = gl)) },
                                label = { Text(gl.label, maxLines = 1) },
                                modifier = Modifier.testTag("settings_lang_${gl.id}")
                            )
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsToggleRow(
                    title = IdeUiStrings.text(IdeStrKey.SETTINGS_RESTORE_SESSION_TITLE, lang),
                    subtitle = IdeUiStrings.text(IdeStrKey.SETTINGS_RESTORE_SESSION_SUB, lang),
                    checked = settings.restoreLastSessionOnStartup,
                    testTag = "settings_toggle_restore_session",
                    onCheckedChange = { onUpdateSettings(settings.copy(restoreLastSessionOnStartup = it)) }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsToggleRow(
                    title = IdeUiStrings.text(IdeStrKey.SETTINGS_CONFIRM_EXIT_TITLE, lang),
                    subtitle = IdeUiStrings.text(IdeStrKey.SETTINGS_CONFIRM_EXIT_SUB, lang),
                    checked = settings.confirmBeforeExit,
                    testTag = "settings_toggle_confirm_exit",
                    onCheckedChange = { onUpdateSettings(settings.copy(confirmBeforeExit = it)) }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsToggleRow(
                    title = IdeUiStrings.text(IdeStrKey.SETTINGS_SHOW_TIPS_TITLE, lang),
                    subtitle = IdeUiStrings.text(IdeStrKey.SETTINGS_SHOW_TIPS_SUB, lang),
                    checked = settings.showStepByStepTips,
                    testTag = "settings_toggle_tips",
                    onCheckedChange = { onUpdateSettings(settings.copy(showStepByStepTips = it)) }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.FolderOpen,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = IdeUiStrings.text(IdeStrKey.SETTINGS_SYSTEM_FILES_TITLE, lang),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = IdeUiStrings.text(IdeStrKey.SETTINGS_SYSTEM_FILES_SUB, lang),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = IdeUiStrings.text(IdeStrKey.SETTINGS_DISMISSED_BANNERS, lang),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = onResetDismissedGuideBanners,
                        modifier = Modifier.testTag("settings_reset_banners")
                    ) {
                        Text(
                            text = IdeUiStrings.text(IdeStrKey.SETTINGS_SHOW_ALL_AGAIN, lang),
                            maxLines = 1
                        )
                    }
                }
            }

            // 5. Backup & Advanced
            SettingsGroupCard(
                icon = Icons.Default.Save,
                title = IdeUiStrings.text(IdeStrKey.SETTINGS_SEC_BACKUP, lang)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = IdeUiStrings.text(IdeStrKey.SETTINGS_SECURITY_NOTE, lang),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onBackupSettingsViaSaf,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .testTag("settings_backup_saf_button")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = IdeUiStrings.text(IdeStrKey.SETTINGS_BACKUP, lang),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        FilledTonalButton(
                            onClick = onRestoreSettingsViaSaf,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .testTag("settings_restore_saf_button")
                        ) {
                            Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = IdeUiStrings.text(IdeStrKey.SETTINGS_RESTORE, lang),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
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
                            .heightIn(min = 44.dp)
                            .testTag("settings_edit_json_button")
                    ) {
                        Icon(Icons.Default.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = IdeUiStrings.text(IdeStrKey.SETTINGS_EDIT_JSON_DIRECT, lang),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = { showRestoreDefaultsConfirm = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp)
                            .testTag("settings_restore_defaults_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.RestartAlt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = IdeUiStrings.text(IdeStrKey.SETTINGS_RESTORE_DEFAULTS, lang),
                            color = MaterialTheme.colorScheme.error,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    if (showJsonEditorDialog) {
        AlertDialog(
            onDismissRequest = { showJsonEditorDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = {
                Text(
                    text = IdeUiStrings.text(IdeStrKey.SETTINGS_EDIT_JSON_TITLE, lang),
                    fontWeight = FontWeight.Bold
                )
            },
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
                                jsonError = when (lang) {
                                    GuideLanguage.ODIA -> res.messageOdia
                                    GuideLanguage.ENGLISH -> res.messageEn
                                    GuideLanguage.BILINGUAL -> "${res.messageEn}\n${res.messageOdia}"
                                }
                            }
                        }
                    },
                    modifier = Modifier.testTag("settings_json_apply_button")
                ) {
                    Text(IdeUiStrings.text(IdeStrKey.APPLY_AND_SAVE, lang))
                }
            },
            dismissButton = {
                TextButton(onClick = { showJsonEditorDialog = false }) {
                    Text(IdeUiStrings.text(IdeStrKey.CANCEL, lang))
                }
            }
        )
    }

    if (showRestoreDefaultsConfirm) {
        AlertDialog(
            onDismissRequest = { showRestoreDefaultsConfirm = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(IdeUiStrings.text(IdeStrKey.SETTINGS_RESTORE_DEFAULTS_TITLE, lang)) },
            text = {
                Text(text = IdeUiStrings.text(IdeStrKey.SETTINGS_RESTORE_DEFAULTS_BODY, lang))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRestoreDefaultsConfirm = false
                        onRestoreDefaults()
                    },
                    modifier = Modifier.testTag("settings_restore_defaults_confirm")
                ) {
                    Text(
                        text = IdeUiStrings.text(IdeStrKey.SETTINGS_RESTORE_DEFAULTS, lang),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreDefaultsConfirm = false }) {
                    Text(IdeUiStrings.text(IdeStrKey.CANCEL, lang))
                }
            }
        )
    }
}

@Composable
private fun SettingsGroupCard(
    icon: ImageVector,
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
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
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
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
