package com.example.patchforge.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.patchforge.guide.GuideLanguage
import com.example.patchforge.settings.TerminalCursorStyle
import com.example.patchforge.theme.CodeForgeThemePreset
import com.example.patchforge.theme.CodeForgeThemePresets
import com.example.patchforge.ui.i18n.IdeStrKey
import com.example.patchforge.ui.i18n.IdeUiStrings
import com.example.ui.theme.JetBrainsMonoFamily

/**
 * Stage 16.1 3-Tab Theme Studio (`App` | `Editor` | `Terminal`) with pinned live preview card,
 * 7 curated palettes (including Deep Obsidian default & WCAG AA Clean Light),
 * zero raw emojis, full Odia/English localization, and 1-tap `Sync All to This Theme`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeStudioSheet(
    appThemeId: String,
    editorThemeId: String,
    terminalThemeId: String,
    terminalCursorStyle: TerminalCursorStyle,
    guideLanguage: GuideLanguage,
    onSelectAppTheme: (String) -> Unit,
    onSelectEditorTheme: (String) -> Unit,
    onSelectTerminalTheme: (String) -> Unit,
    onSyncAllThemes: (String) -> Unit,
    onOpenGuide: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = App, 1 = Editor, 2 = Terminal

    val currentTargetId = when (selectedTab) {
        0 -> appThemeId
        1 -> editorThemeId
        else -> terminalThemeId
    }
    val currentPreset = remember(currentTargetId) { CodeForgeThemePresets.findById(currentTargetId) }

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
                .padding(horizontal = 16.dp)
                .testTag("theme_studio_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = IdeUiStrings.text(IdeStrKey.THEME_STUDIO_TITLE, guideLanguage),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = IdeUiStrings.text(IdeStrKey.THEME_STUDIO_SUBTITLE, guideLanguage),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                GuideHelpIconButton(
                    onClick = onOpenGuide,
                    testTag = "theme_studio_guide_button"
                )
            }

            // 3-Tab Selector: App | Editor | Terminal
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = {
                        Text(
                            text = IdeUiStrings.text(IdeStrKey.THEME_TAB_APP, guideLanguage),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    icon = { Icon(Icons.Default.Palette, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("theme_studio_tab_app")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = {
                        Text(
                            text = IdeUiStrings.text(IdeStrKey.THEME_TAB_EDITOR, guideLanguage),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    icon = { Icon(Icons.Default.Code, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("theme_studio_tab_editor")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = {
                        Text(
                            text = IdeUiStrings.text(IdeStrKey.THEME_TAB_TERMINAL, guideLanguage),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    icon = { Icon(Icons.Default.Terminal, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("theme_studio_tab_terminal")
                )
            }

            // Pinned Live Preview Card
            when (selectedTab) {
                0 -> AppThemeLivePreviewCard(preset = currentPreset)
                1 -> EditorThemeLivePreviewCard(preset = currentPreset)
                else -> TerminalThemeLivePreviewCard(preset = currentPreset, cursorStyle = terminalCursorStyle)
            }

            // Sync All to Active Theme Button
            FilledTonalButton(
                onClick = { onSyncAllThemes(currentPreset.id) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .testTag("theme_studio_sync_all_button")
            ) {
                Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "${IdeUiStrings.text(IdeStrKey.THEME_SYNC_ALL, guideLanguage)}: ${currentPreset.displayName}",
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // 7 Curated Theme Cards
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                contentPadding = PaddingValues(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(CodeForgeThemePresets.ALL, key = { it.id }) { preset ->
                    val isSelected = preset.id == currentPreset.id
                    Surface(
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        else MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                when (selectedTab) {
                                    0 -> onSelectAppTheme(preset.id)
                                    1 -> onSelectEditorTheme(preset.id)
                                    else -> onSelectTerminalTheme(preset.id)
                                }
                            }
                            .testTag("theme_preset_${preset.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // 5-dot Palette Swatch Strip
                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                preset.previewSwatches.forEach { argb ->
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(Color(argb))
                                            .border(0.8.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = preset.displayName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        shape = RoundedCornerShape(5.dp)
                                    ) {
                                        Text(
                                            text = if (preset.isDark) {
                                                IdeUiStrings.text(IdeStrKey.DARK, guideLanguage)
                                            } else {
                                                IdeUiStrings.text(IdeStrKey.LIGHT, guideLanguage)
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = when (guideLanguage) {
                                        GuideLanguage.ODIA -> preset.subtitleOdia
                                        GuideLanguage.ENGLISH -> preset.subtitleEn
                                        GuideLanguage.BILINGUAL -> "${preset.subtitleEn} • ${preset.subtitleOdia}"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = IdeUiStrings.text(IdeStrKey.ACTIVE, guideLanguage),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppThemeLivePreviewCard(preset: CodeForgeThemePreset) {
    val app = preset.app
    Surface(
        color = Color(app.background),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, Color(app.outline)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("theme_preview_app_card")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(app.surface))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "CodeForge IDE — ${preset.displayName}",
                    color = Color(app.onSurface),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    color = Color(app.primary),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Bolt,
                            contentDescription = null,
                            tint = Color(app.onPrimary),
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = "AI",
                            color = Color(app.onPrimary),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    color = Color(app.surfaceContainer),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        Text("MainActivity.kt", color = Color(app.onSurface), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Text("Surface & Secondary Text", color = Color(app.onSurfaceVariant), fontSize = 10.sp)
                    }
                }
                Surface(
                    color = Color(app.secondaryContainer),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "Build OK",
                        color = Color(app.onSecondaryContainer),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun EditorThemeLivePreviewCard(preset: CodeForgeThemePreset) {
    val ed = preset.editor
    val codeText = remember(preset.id) {
        buildAnnotatedString {
            withStyle(SpanStyle(color = Color(ed.commentArgb))) { append("// ${preset.displayName} Editor Preview\n") }
            withStyle(SpanStyle(color = Color(ed.keywordArgb), fontWeight = FontWeight.SemiBold)) { append("fun ") }
            withStyle(SpanStyle(color = Color(ed.functionNameArgb))) { append("buildApp") }
            withStyle(SpanStyle(color = Color(ed.operatorArgb))) { append("(") }
            withStyle(SpanStyle(color = Color(ed.textArgb))) { append("version: ") }
            withStyle(SpanStyle(color = Color(ed.numberArgb))) { append("16") }
            withStyle(SpanStyle(color = Color(ed.operatorArgb))) { append(") {\n") }
            withStyle(SpanStyle(color = Color(ed.textArgb))) { append("    val label ") }
            withStyle(SpanStyle(color = Color(ed.operatorArgb))) { append("= ") }
            withStyle(SpanStyle(color = Color(ed.stringArgb))) { append("\"ନମସ୍କାର CodeForge\"") }
            withStyle(SpanStyle(color = Color(ed.operatorArgb))) { append("\n}") }
        }
    }
    Surface(
        color = Color(ed.backgroundArgb),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, Color(ed.dividerArgb)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("theme_preview_editor_card")
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .background(Color(ed.gutterBackgroundArgb))
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.End
            ) {
                listOf("1", "2", "3", "4").forEachIndexed { idx, num ->
                    Text(
                        text = num,
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        color = if (idx == 2) Color(ed.gutterCurrentLineArgb) else Color(ed.gutterTextArgb)
                    )
                }
            }
            Text(
                text = codeText,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 10.dp, vertical = 10.dp)
            )
        }
    }
}

@Composable
private fun TerminalThemeLivePreviewCard(
    preset: CodeForgeThemePreset,
    cursorStyle: TerminalCursorStyle
) {
    val term = preset.terminal
    val cursorGlyph = when (cursorStyle) {
        TerminalCursorStyle.BLOCK -> "█"
        TerminalCursorStyle.UNDERLINE -> "_"
        TerminalCursorStyle.BAR -> "│"
    }
    Surface(
        color = Color(term.background),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, Color(term.divider)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("theme_preview_terminal_card")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = Color(term.promptAccent), fontWeight = FontWeight.Bold)) { append("user@codeforge:~/app$ ") }
                    withStyle(SpanStyle(color = Color(term.foreground))) { append("./gradlew assembleDebug") }
                },
                fontFamily = JetBrainsMonoFamily,
                fontSize = 11.sp
            )
            Text(
                text = "[OK] BUILD SUCCESSFUL in 4s (16 KB aligned)",
                color = Color(term.promptAccent),
                fontFamily = JetBrainsMonoFamily,
                fontSize = 11.sp
            )
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = Color(term.promptAccent), fontWeight = FontWeight.Bold)) { append("user@codeforge:~/app$ ") }
                    withStyle(SpanStyle(color = Color(term.cursorColor), fontWeight = FontWeight.Bold)) { append(cursorGlyph) }
                },
                fontFamily = JetBrainsMonoFamily,
                fontSize = 11.sp
            )
        }
    }
}
