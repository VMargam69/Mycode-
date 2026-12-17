package com.example.patchforge.ui.components

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.patchforge.engine.MatchOccurrence
import com.example.patchforge.guide.ContextualBannerId
import com.example.patchforge.guide.GuideLanguage
import com.example.patchforge.parser.ChunkEvaluation
import com.example.patchforge.parser.ChunkMatchStatus
import com.example.patchforge.parser.OverlapWarning
import com.example.patchforge.parser.PatchChunk
import com.example.patchforge.ui.i18n.IdeStrKey
import com.example.patchforge.ui.i18n.IdeUiStrings
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.JetBrainsMonoFamily

/**
 * Stage 13: Full-Page Multi-File AI Patcher Workspace.
 *
 * Replaces the cramped bottom sheet with a full-screen Deep Obsidian workspace featuring:
 * - Sticky top bar with Back, tappable Target File pill, Undo/Redo, and `?` Bilingual Guide.
 * - AI Response Paste Box with 1-tap Paste & Extract, Auto-Extract, Clear, and live chunk badge.
 * - Multi-Chunk Bar with detected language badges (KT/CPP/XML/JS/etc.), status pills,
 *   Prev/Next, Delete, Apply This Chunk, Auto-Sort, Fix All, and Apply All.
 * - Tall monospace Find/Replace editors with Flexible Indent toggle and Apply Replace All.
 * - Live Contextual Match Preview + Match Stepper (Matches: N, ◀ 1/N ▶, Replace This, Skip),
 *   plus upgraded MismatchDiagnosticCard with visible whitespace glyphs (`·`, `⇥`, `NBSP`, `ZWSP`, `ø`).
 */
@Composable
fun AiPatcherFullScreen(
    rawInput: String,
    chunks: List<PatchChunk>,
    selectedChunk: PatchChunk?,
    evaluations: Map<String, ChunkEvaluation>,
    overlapWarnings: List<OverlapWarning>,
    flexibleIndentEnabled: Boolean,
    bilingualOdiaEnabled: Boolean,
    isNativeCppEngineActive: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    activeWorkspaceFilePath: String?,
    selectedTargetFileContent: String?,
    allWorkspacePaths: List<String>,
    guideLanguage: GuideLanguage,
    onDismiss: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onOpenGuide: () -> Unit,
    onCopyErrorForGemini: (String) -> Unit,
    onRawInputChanged: (String) -> Unit,
    onClearAll: () -> Unit,
    onParseAiResponse: (String) -> Unit,
    onToggleFlexibleIndent: (Boolean) -> Unit,
    onToggleBilingualOdia: (Boolean) -> Unit,
    onSelectChunk: (String) -> Unit,
    onAssignChunkTarget: (String, String) -> Unit,
    onUpdateChunkCode: (String, String, String) -> Unit,
    onDeleteChunk: (String) -> Unit,
    onStepOccurrence: (String, Int) -> Unit,
    onAutoSort: () -> Unit,
    onFixAllChunks: () -> Unit,
    onApplySingleChunk: (String) -> Unit,
    onApplyReplaceAllForChunk: (String) -> Unit,
    onApplyAllChunks: () -> Unit,
    onSelectFuzzyCandidate: (String, Int) -> Unit,
    onDiagnosticFixLine: (String, Int, String) -> Unit,
    onDiagnosticInsertLine: (String, Int, String) -> Unit,
    onDiagnosticDeleteLine: (String, Int) -> Unit,
    onDiagnosticExpandContext: (String) -> Unit,
    onAutoFixChunk: (String) -> Unit,
    strictAllOrNothingEnabled: Boolean = true,
    onToggleStrictAllOrNothing: (Boolean) -> Unit = {},
    onConfirmOccurrence: (String) -> Unit = {},
    onCopyAiFixPrompt: (String) -> Unit = {},
    showStepByStepTips: Boolean = true,
    dismissedGuideBanners: Set<String> = emptySet(),
    onDismissGuideBanner: (ContextualBannerId) -> Unit = {}
) {
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    var showTargetFilePicker by remember { mutableStateOf(false) }
    val effectiveLang = if (bilingualOdiaEnabled && guideLanguage == GuideLanguage.ENGLISH) {
        GuideLanguage.ODIA
    } else {
        guideLanguage
    }

    BackHandler(onBack = onDismiss)

    // Stage 16.2: Render directly inside Activity window (NOT a Dialog) using Material 3 Scaffold
    // so WindowInsets.safeDrawing / navigationBarsPadding / imePadding are respected reliably on Android 14–16.
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        modifier = Modifier
            .fillMaxSize()
            .testTag("ai_patcher_fullscreen"),
        topBar = {
            // === Sticky Top Bar ===
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("ai_patcher_back_button")
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back to Editor",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = IdeUiStrings.text(IdeStrKey.AI_PATCHER_TITLE, guideLanguage),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Surface(
                                        color = if (isNativeCppEngineActive) {
                                            EmeraldAccent.copy(alpha = 0.16f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant
                                        },
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = if (isNativeCppEngineActive) "C++17" else "JVM",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isNativeCppEngineActive) EmeraldAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                // Tappable Target File Pill
                                val displayTarget = selectedChunk?.targetFilePath
                                    ?: activeWorkspaceFilePath
                                    ?: IdeUiStrings.text(IdeStrKey.AI_PATCHER_SELECT_FILE, guideLanguage)
                                Surface(
                                    onClick = { if (allWorkspacePaths.isNotEmpty()) showTargetFilePicker = true },
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .padding(top = 3.dp)
                                        .testTag("ai_patcher_target_file_pill")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.FolderOpen,
                                            contentDescription = "Switch target file",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = displayTarget.substringAfterLast('/'),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            IconButton(
                                onClick = onUndo,
                                enabled = canUndo,
                                modifier = Modifier.testTag("ai_patcher_undo_button")
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.Undo,
                                    contentDescription = "Undo Patch",
                                    tint = if (canUndo) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                )
                            }
                            IconButton(
                                onClick = onRedo,
                                enabled = canRedo,
                                modifier = Modifier.testTag("ai_patcher_redo_button")
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.Redo,
                                    contentDescription = "Redo Patch",
                                    tint = if (canRedo) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                )
                            }
                            IconButton(
                                onClick = onOpenGuide,
                                modifier = Modifier.testTag("ai_patcher_help_button")
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.HelpOutline,
                                    contentDescription = if (guideLanguage == GuideLanguage.ODIA) "AI ପ୍ୟାଚର୍ ଗାଇଡ୍" else "AI Patcher Guide",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        },
        bottomBar = {
            // === Sticky Zero-Clipping Bottom Action Bar (clears Android 14–16 Gesture Nav Bar & IME) ===
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 3.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    if (chunks.isEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = {
                                    val clip = clipboard.getText()?.text.orEmpty()
                                    if (clip.isNotBlank()) {
                                        onRawInputChanged(clip)
                                        onParseAiResponse(clip)
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("ai_patcher_paste_extract_button")
                            ) {
                                Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = IdeUiStrings.text(IdeStrKey.AI_PATCHER_PASTE_AND_EXTRACT, effectiveLang),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            FilledTonalButton(
                                onClick = { onParseAiResponse(rawInput) },
                                enabled = rawInput.isNotBlank(),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("ai_patcher_parse_button")
                            ) {
                                Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = IdeUiStrings.text(IdeStrKey.AI_PATCHER_EXTRACT, effectiveLang),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Button(
                                onClick = onApplyAllChunks,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EmeraldAccent,
                                    contentColor = Color(0xFF042016)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("ai_patcher_sticky_apply_all")
                            ) {
                                Icon(Icons.Default.DoneAll, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = IdeUiStrings.applyAllChunksLabel(chunks.size, effectiveLang),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            Text(
                                text = IdeUiStrings.text(IdeStrKey.AI_PATCHER_UNDO_SAFE, effectiveLang),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        // === Main Body (Flexible full-height paste view when 0 chunks; scrollable workspace when chunks extracted) ===
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
                    val bodyModifier = if (chunks.isEmpty()) {
                        Modifier
                            .fillMaxSize()
                            .widthIn(max = 860.dp)
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .widthIn(max = 860.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    }
                    Column(
                        modifier = bodyModifier,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ContextualNextStepBanner(
                            bannerId = ContextualBannerId.AI_PATCHER,
                            guideLanguage = guideLanguage,
                            showTipsEnabled = showStepByStepTips,
                            dismissedBannerKeys = dismissedGuideBanners,
                            onDismissBanner = onDismissGuideBanner,
                            onOpenFullGuide = onOpenGuide
                        )
                        // 1. AI Response Paste Box Section (fills available vertical space when no chunks yet)
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = if (chunks.isEmpty()) {
                                Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            } else {
                                Modifier.fillMaxWidth()
                            }
                        ) {
                            Column(
                                modifier = if (chunks.isEmpty()) {
                                    Modifier
                                        .fillMaxSize()
                                        .padding(12.dp)
                                } else {
                                    Modifier.padding(12.dp)
                                },
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = IdeUiStrings.text(IdeStrKey.AI_PATCHER_PASTE_HEADER, effectiveLang),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Surface(
                                            color = if (chunks.isNotEmpty()) {
                                                EmeraldAccent.copy(alpha = 0.16f)
                                            } else {
                                                MaterialTheme.colorScheme.surfaceVariant
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.testTag("ai_patcher_chunks_found_badge")
                                        ) {
                                            Text(
                                                text = IdeUiStrings.chunksFoundLabel(chunks.size, effectiveLang),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (chunks.isNotEmpty()) EmeraldAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                softWrap = false,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        if (rawInput.isNotBlank() || chunks.isNotEmpty()) {
                                            IconButton(
                                                onClick = onClearAll,
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .testTag("ai_patcher_clear_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Clear,
                                                    contentDescription = IdeUiStrings.text(IdeStrKey.CLEAR, effectiveLang),
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                        FilterChip(
                                            selected = bilingualOdiaEnabled,
                                            onClick = { onToggleBilingualOdia(!bilingualOdiaEnabled) },
                                            label = { Text("ଓଡ଼ିଆ", style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                                            modifier = Modifier.testTag("ai_patcher_odia_toggle")
                                        )
                                    }
                                }

                                OutlinedTextField(
                                    value = rawInput,
                                    onValueChange = onRawInputChanged,
                                    placeholder = {
                                        Text(
                                            text = IdeUiStrings.text(IdeStrKey.AI_PATCHER_PASTE_PLACEHOLDER, effectiveLang),
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    },
                                    textStyle = TextStyle(
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    minLines = if (chunks.isEmpty()) 8 else 4,
                                    maxLines = if (chunks.isEmpty()) Int.MAX_VALUE else 8,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = if (chunks.isEmpty()) {
                                        Modifier
                                            .fillMaxWidth()
                                            .weight(1f)
                                            .testTag("ai_patcher_raw_input")
                                    } else {
                                        Modifier
                                            .fillMaxWidth()
                                            .testTag("ai_patcher_raw_input")
                                    }
                                )
                            }
                        }

                        // Overlap Warning Banner
                        if (overlapWarnings.isNotEmpty()) {
                            Surface(
                                color = CrimsonError.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, CrimsonError.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.Warning, contentDescription = null, tint = CrimsonError, modifier = Modifier.size(18.dp))
                                    val w = overlapWarnings.first()
                                    Text(
                                        text = "Overlap: Chunk #${w.firstChunkIndex} & #${w.secondChunkIndex} conflict at ${w.filePath.substringAfterLast('/')} L${w.lineStart}-${w.lineEnd}.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        // 2. Multi-Chunk Bar & Scrollable Status Pills
                        if (chunks.isNotEmpty()) {
                            val activeChunk = selectedChunk ?: chunks.first()
                            val activeIndex = chunks.indexOfFirst { it.id == activeChunk.id }.coerceAtLeast(0)
                            val activeEval = evaluations[activeChunk.id]

                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    // Chunk X of Y + Language Badge + Title
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = "Chunk ${activeIndex + 1} of ${chunks.size}",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                        val langColor = languageBadgeColor(activeChunk.language)
                                        Surface(
                                            color = langColor.copy(alpha = 0.18f),
                                            shape = RoundedCornerShape(6.dp),
                                            border = BorderStroke(1.dp, langColor.copy(alpha = 0.45f)),
                                            modifier = Modifier.testTag("ai_patcher_chunk_lang_badge")
                                        ) {
                                            Text(
                                                text = activeChunk.language.badge,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = langColor,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                            )
                                        }
                                        Text(
                                            text = activeChunk.title,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }

                                    // Scrollable Color-Coded Status Pills
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        items(chunks, key = { it.id }) { chunk ->
                                            val ev = evaluations[chunk.id]
                                            val isSelected = chunk.id == activeChunk.id
                                            val (pillLabel, pillColor) = chunkStatusPill(chunk, ev)
                                            Surface(
                                                onClick = { onSelectChunk(chunk.id) },
                                                color = if (isSelected) {
                                                    pillColor.copy(alpha = 0.24f)
                                                } else {
                                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                border = BorderStroke(
                                                    width = if (isSelected) 1.5.dp else 1.dp,
                                                    color = if (isSelected) pillColor else MaterialTheme.colorScheme.outlineVariant
                                                ),
                                                modifier = Modifier.testTag("chunk_pill_${chunk.index}")
                                            ) {
                                                Text(
                                                    text = "#${chunk.index} $pillLabel",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (isSelected) pillColor else MaterialTheme.colorScheme.onSurface,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                                )
                                            }
                                        }
                                    }

                                    // Prev / Next / Delete / Apply This Chunk
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                val prev = (activeIndex - 1 + chunks.size) % chunks.size
                                                onSelectChunk(chunks[prev].id)
                                            },
                                            enabled = chunks.size > 1,
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                            modifier = Modifier.testTag("ai_patcher_prev_chunk")
                                        ) {
                                            Icon(Icons.Default.ChevronLeft, contentDescription = "Previous chunk", modifier = Modifier.size(16.dp))
                                            Text("Prev", style = MaterialTheme.typography.labelSmall)
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                val next = (activeIndex + 1) % chunks.size
                                                onSelectChunk(chunks[next].id)
                                            },
                                            enabled = chunks.size > 1,
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                            modifier = Modifier.testTag("ai_patcher_next_chunk")
                                        ) {
                                            Text("Next", style = MaterialTheme.typography.labelSmall)
                                            Icon(Icons.Default.ChevronRight, contentDescription = "Next chunk", modifier = Modifier.size(16.dp))
                                        }
                                        OutlinedButton(
                                            onClick = { onDeleteChunk(activeChunk.id) },
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                            modifier = Modifier.testTag("ai_patcher_delete_chunk")
                                        ) {
                                            Icon(
                                                Icons.Default.DeleteOutline,
                                                contentDescription = "Delete chunk",
                                                tint = CrimsonError,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        val canApplySingle = (
                                            activeEval?.occurrences?.isNotEmpty() == true &&
                                                activeEval.status != ChunkMatchStatus.AMBIGUOUS_MATCH
                                            ) || activeEval?.status == ChunkMatchStatus.NEW_FILE
                                        Button(
                                            onClick = { onApplySingleChunk(activeChunk.id) },
                                            enabled = canApplySingle,
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("ai_patcher_apply_single")
                                        ) {
                                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Apply This Chunk", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                        }
                                    }

                                    // Batch Controls: Auto-Sort / Fix All Chunks / Apply All Chunks
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        FilledTonalButton(
                                            onClick = onAutoSort,
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("ai_patcher_autosort")
                                        ) {
                                            Icon(Icons.Default.SwapVert, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(3.dp))
                                            Text("Auto-Sort", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                        }
                                        FilledTonalButton(
                                            onClick = onFixAllChunks,
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("ai_patcher_fix_all")
                                        ) {
                                            Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(3.dp))
                                            Text("Fix All", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                        }
                                        val readyCount = chunks.count { c ->
                                            val st = evaluations[c.id]?.status
                                            st == ChunkMatchStatus.EXACT ||
                                                st == ChunkMatchStatus.FLEXIBLE ||
                                                st == ChunkMatchStatus.NEW_FILE
                                        }
                                        Button(
                                            onClick = onApplyAllChunks,
                                            enabled = chunks.isNotEmpty() && overlapWarnings.isEmpty(),
                                            shape = RoundedCornerShape(10.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = EmeraldAccent,
                                                contentColor = Color(0xFF042016)
                                            ),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                            modifier = Modifier
                                                .weight(1.35f)
                                                .testTag("ai_patcher_apply_all")
                                        ) {
                                            Icon(Icons.Default.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Apply All ($readyCount)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1)
                                        }
                                    }

                                    // Ambiguous Target File Selector Chips
                                    if (activeChunk.ambiguousCandidates.isNotEmpty()) {
                                        Surface(
                                            color = AmberAccent.copy(alpha = 0.12f),
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, AmberAccent.copy(alpha = 0.45f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(10.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = "Ambiguous file '${activeChunk.rawMentionedPath}' — select exact target:",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = AmberAccent
                                                )
                                                activeChunk.ambiguousCandidates.forEach { candPath ->
                                                    OutlinedButton(
                                                        onClick = { onAssignChunkTarget(activeChunk.id, candPath) },
                                                        shape = RoundedCornerShape(8.dp),
                                                        modifier = Modifier.fillMaxWidth()
                                                    ) {
                                                        Text(candPath, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // 3. Find Code & Replace With Monospace Editors
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        FilterChip(
                                            selected = flexibleIndentEnabled,
                                            onClick = { onToggleFlexibleIndent(!flexibleIndentEnabled) },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Default.Bolt,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = IdeUiStrings.text(IdeStrKey.AI_PATCHER_FLEXIBLE_INDENT, effectiveLang),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    maxLines = 1
                                                )
                                            },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("ai_patcher_flexible_toggle")
                                        )
                                        FilterChip(
                                            selected = strictAllOrNothingEnabled,
                                            onClick = { onToggleStrictAllOrNothing(!strictAllOrNothingEnabled) },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Default.VerifiedUser,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = IdeUiStrings.text(IdeStrKey.AI_PATCHER_STRICT_DRY_RUN, effectiveLang),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    maxLines = 1
                                                )
                                            },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("ai_patcher_strict_dry_run_toggle")
                                        )
                                        val occCount = activeEval?.occurrences?.size ?: 0
                                        FilledTonalButton(
                                            onClick = { onApplyReplaceAllForChunk(activeChunk.id) },
                                            enabled = occCount > 0 && !activeChunk.isNewFile && activeChunk.hashlineOps.isEmpty(),
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("ai_patcher_replace_all_occurrences")
                                        ) {
                                            Text(
                                                text = if (occCount > 1) "Replace All ($occCount)" else "Replace All",
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1
                                            )
                                        }
                                    }

                                    OutlinedTextField(
                                        value = activeChunk.findCode,
                                        onValueChange = { onUpdateChunkCode(activeChunk.id, it, activeChunk.replaceCode) },
                                        label = { Text("Find Code (Original)") },
                                        textStyle = TextStyle(
                                            fontFamily = JetBrainsMonoFamily,
                                            fontSize = 12.sp,
                                            lineHeight = 17.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        ),
                                        minLines = 5,
                                        maxLines = 11,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("ai_patcher_find_editor")
                                    )

                                    OutlinedTextField(
                                        value = activeChunk.replaceCode,
                                        onValueChange = { onUpdateChunkCode(activeChunk.id, activeChunk.findCode, it) },
                                        label = { Text("Replace With (Updated)") },
                                        textStyle = TextStyle(
                                            fontFamily = JetBrainsMonoFamily,
                                            fontSize = 12.sp,
                                            lineHeight = 17.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        ),
                                        minLines = 5,
                                        maxLines = 11,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("ai_patcher_replace_editor")
                                    )
                                }
                            }

                            // 4. Live Contextual Match Preview & Stepper OR Malformed / New File / Ambiguous / Mismatch Card
                            if (activeChunk.malformedWarning != null) {
                                Surface(
                                    color = CrimsonError.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, CrimsonError.copy(alpha = 0.55f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("ai_patcher_malformed_banner")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(Icons.Default.Warning, contentDescription = null, tint = CrimsonError)
                                            Text(
                                                text = activeChunk.malformedWarning,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = { onCopyAiFixPrompt(activeChunk.id) },
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .testTag("ai_patcher_copy_fix_prompt_malformed")
                                        ) {
                                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = IdeUiStrings.text(IdeStrKey.AI_PATCHER_COPY_FIX_PROMPT, effectiveLang),
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        }
                                    }
                                }
                            } else if (activeChunk.isNewFile) {
                                Surface(
                                    color = Color(0xFF38BDF8).copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.5f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("ai_patcher_new_file_card")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.NoteAdd, contentDescription = null, tint = Color(0xFF38BDF8))
                                            Text(
                                                text = "${IdeUiStrings.text(IdeStrKey.AI_PATCHER_NEW_FILE_BADGE, effectiveLang)}: ${activeChunk.targetFilePath ?: activeChunk.rawMentionedPath ?: ""}",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        if (activeChunk.newFileOverwriteWarning != null) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(Icons.Default.Warning, contentDescription = null, tint = AmberAccent, modifier = Modifier.size(16.dp))
                                                Text(
                                                    text = activeChunk.newFileOverwriteWarning,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = AmberAccent
                                                )
                                            }
                                        }
                                    }
                                }
                            } else if (activeEval != null) {
                                if (activeEval.errorNote != null && activeEval.diagnostic == null) {
                                    Surface(
                                        color = CrimsonError.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, CrimsonError.copy(alpha = 0.5f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("ai_patcher_error_note_card")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(Icons.Default.Warning, contentDescription = null, tint = CrimsonError)
                                                Text(
                                                    text = activeEval.errorNote,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                            OutlinedButton(
                                                onClick = { onCopyAiFixPrompt(activeChunk.id) },
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 48.dp)
                                                    .testTag("ai_patcher_copy_fix_prompt_error")
                                            ) {
                                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    text = IdeUiStrings.text(IdeStrKey.AI_PATCHER_COPY_FIX_PROMPT, effectiveLang),
                                                    style = MaterialTheme.typography.labelMedium
                                                )
                                            }
                                        }
                                    }
                                }

                                if (activeEval.status == ChunkMatchStatus.AMBIGUOUS_MATCH) {
                                    Surface(
                                        color = AmberAccent.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, AmberAccent.copy(alpha = 0.55f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("ai_patcher_ambiguous_match_card")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(Icons.Default.Warning, contentDescription = null, tint = AmberAccent)
                                                Text(
                                                    text = "Matched ${activeEval.occurrences.size}x (${activeEval.occurrences.take(4).joinToString(", ") { "L${it.startLine}" }}) — Confirm match below or expand context",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Button(
                                                    onClick = { onConfirmOccurrence(activeChunk.id) },
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = AmberAccent,
                                                        contentColor = Color(0xFF1F1600)
                                                    ),
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .heightIn(min = 48.dp)
                                                        .testTag("ai_patcher_confirm_occurrence_button")
                                                ) {
                                                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text(
                                                        text = IdeUiStrings.text(IdeStrKey.AI_PATCHER_CONFIRM_MATCH, effectiveLang),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        maxLines = 1
                                                    )
                                                }
                                                FilledTonalButton(
                                                    onClick = { onDiagnosticExpandContext(activeChunk.id) },
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .heightIn(min = 48.dp)
                                                        .testTag("ai_patcher_ambiguous_expand_button")
                                                ) {
                                                    Icon(Icons.Default.UnfoldMore, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text(
                                                        text = IdeUiStrings.text(IdeStrKey.AI_PATCHER_EXPAND_CONTEXT, effectiveLang),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            OutlinedButton(
                                                onClick = { onCopyAiFixPrompt(activeChunk.id) },
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 48.dp)
                                                    .testTag("ai_patcher_copy_fix_prompt_ambiguous")
                                            ) {
                                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    text = IdeUiStrings.text(IdeStrKey.AI_PATCHER_COPY_FIX_PROMPT, effectiveLang),
                                                    style = MaterialTheme.typography.labelMedium
                                                )
                                            }
                                        }
                                    }
                                }

                                when {
                                    activeEval.occurrences.isNotEmpty() -> {
                                        val safeIdx = activeChunk.activeOccurrenceIndex.coerceIn(0, activeEval.occurrences.lastIndex)
                                        val occ = activeEval.occurrences[safeIdx]
                                        ContextualMatchPreviewCard(
                                            occurrence = occ,
                                            activeOccurrenceIndex = safeIdx,
                                            totalOccurrences = activeEval.occurrences.size,
                                            fileContent = selectedTargetFileContent,
                                            bilingualOdia = bilingualOdiaEnabled,
                                            onPrevOccurrence = { onStepOccurrence(activeChunk.id, -1) },
                                            onNextOccurrence = { onStepOccurrence(activeChunk.id, +1) },
                                            onReplaceThis = { onApplySingleChunk(activeChunk.id) },
                                            onSkip = {
                                                if (activeEval.occurrences.size > 1) {
                                                    onStepOccurrence(activeChunk.id, +1)
                                                } else if (chunks.size > 1) {
                                                    val next = (activeIndex + 1) % chunks.size
                                                    onSelectChunk(chunks[next].id)
                                                }
                                            }
                                        )
                                    }

                                    activeEval.status == ChunkMatchStatus.DONE -> {
                                        Surface(
                                            color = EmeraldAccent.copy(alpha = 0.14f),
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(1.dp, EmeraldAccent.copy(alpha = 0.45f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldAccent)
                                                Text(
                                                    text = IdeUiStrings.text(IdeStrKey.AI_PATCHER_ALREADY_APPLIED, effectiveLang),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                    }

                                    activeEval.diagnostic != null -> {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            MismatchDiagnosticCard(
                                                diagnostic = activeEval.diagnostic,
                                                bilingualOdia = bilingualOdiaEnabled,
                                                onSelectCandidate = { idx -> onSelectFuzzyCandidate(activeChunk.id, idx) },
                                                onFixLine = { lineIdx, fileLine -> onDiagnosticFixLine(activeChunk.id, lineIdx, fileLine) },
                                                onInsertLine = { lineIdx, fileLine -> onDiagnosticInsertLine(activeChunk.id, lineIdx, fileLine) },
                                                onDeleteLine = { lineIdx -> onDiagnosticDeleteLine(activeChunk.id, lineIdx) },
                                                onExpandContext = { onDiagnosticExpandContext(activeChunk.id) },
                                                onAutoFixEntireBlock = { onAutoFixChunk(activeChunk.id) },
                                                onCopyAiFixPrompt = { onCopyAiFixPrompt(activeChunk.id) }
                                            )
                                            OutlinedButton(
                                                onClick = {
                                                    val diag = activeEval.diagnostic
                                                    val best = diag.candidates.getOrNull(diag.selectedCandidateIndex)
                                                    val detail = buildString {
                                                        appendLine("AI Patch Mismatch in file: ${activeChunk.targetFilePath ?: "unknown"}")
                                                        appendLine("Chunk #${activeChunk.index}: ${activeChunk.title}")
                                                        if (best != null) {
                                                            appendLine("Closest candidate: L${best.startLine}-${best.endLine} (${best.similarityPercent}%)")
                                                        }
                                                        appendLine("Badges: ${diag.badges.joinToString()}")
                                                        appendLine("--- FIND CODE ---")
                                                        appendLine(activeChunk.findCode)
                                                    }
                                                    onCopyErrorForGemini(detail)
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 48.dp)
                                                    .testTag("ai_patcher_copy_error_gemini")
                                            ) {
                                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    text = IdeUiStrings.text(IdeStrKey.AI_PATCHER_COPY_ERROR, effectiveLang),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (chunks.isNotEmpty()) {
                            Spacer(Modifier.height(20.dp))
                        }
                    }
                }
            }

    // Target File Picker Dialog
    if (showTargetFilePicker) {
        var filterQuery by remember { mutableStateOf("") }
        val filteredPaths = remember(allWorkspacePaths, filterQuery) {
            if (filterQuery.isBlank()) allWorkspacePaths
            else allWorkspacePaths.filter { it.contains(filterQuery.trim(), ignoreCase = true) }
        }
        AlertDialog(
            onDismissRequest = { showTargetFilePicker = false },
            title = {
                Text(
                    text = if (bilingualOdiaEnabled) "ଟାର୍ଗେଟ୍ ଫାଇଲ୍ ବାଛନ୍ତୁ" else "Switch Target File",
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = filterQuery,
                        onValueChange = { filterQuery = it },
                        placeholder = { Text("Filter workspace files...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(filteredPaths, key = { it }) { path ->
                            Surface(
                                onClick = {
                                    val chunkId = selectedChunk?.id ?: chunks.firstOrNull()?.id
                                    if (chunkId != null) {
                                        onAssignChunkTarget(chunkId, path)
                                    }
                                    showTargetFilePicker = false
                                },
                                color = if (path == selectedChunk?.targetFilePath) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                },
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                    Text(
                                        text = path.substringAfterLast('/'),
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = path,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTargetFilePicker = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun ContextualMatchPreviewCard(
    occurrence: MatchOccurrence,
    activeOccurrenceIndex: Int,
    totalOccurrences: Int,
    fileContent: String?,
    bilingualOdia: Boolean,
    onPrevOccurrence: () -> Unit,
    onNextOccurrence: () -> Unit,
    onReplaceThis: () -> Unit,
    onSkip: () -> Unit
) {
    val contextLines = remember(fileContent, occurrence) {
        if (fileContent.isNullOrEmpty()) {
            emptyList()
        } else {
            val allLines = fileContent.replace("\r\n", "\n").split('\n')
            val fromIdx = (occurrence.startLine - 3).coerceAtLeast(0)
            val toIdx = (occurrence.endLine + 1).coerceAtMost(allLines.lastIndex)
            (fromIdx..toIdx).map { idx ->
                val lineNo = idx + 1
                Triple(lineNo, allLines[idx], lineNo in occurrence.startLine..occurrence.endLine)
            }
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, EmeraldAccent.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_patcher_match_preview_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Match Stepper Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = EmeraldAccent.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "Matches: $totalOccurrences • L${occurrence.startLine}-${occurrence.endLine}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldAccent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    if (occurrence.isFlexible) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "Flex",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                if (totalOccurrences > 1) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onPrevOccurrence, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Default.ChevronLeft, contentDescription = "Previous match", modifier = Modifier.size(18.dp))
                        }
                        Text(
                            text = "${activeOccurrenceIndex + 1} / $totalOccurrences",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(onClick = onNextOccurrence, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Default.ChevronRight, contentDescription = "Next match", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            // Contextual File Preview Lines
            if (contextLines.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background, RoundedCornerShape(10.dp))
                        .horizontalScroll(rememberScrollState())
                        .padding(vertical = 6.dp)
                ) {
                    contextLines.forEach { (lineNo, text, isMatched) ->
                        Row(
                            modifier = Modifier
                                .background(
                                    if (isMatched) EmeraldAccent.copy(alpha = 0.14f) else Color.Transparent
                                )
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = lineNo.toString().padStart(4, ' '),
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 11.sp,
                                color = if (isMatched) EmeraldAccent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = text.ifEmpty { " " },
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 11.5.sp,
                                color = if (isMatched) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Stepper Actions: Replace This / Skip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onReplaceThis,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldAccent,
                        contentColor = Color(0xFF042016)
                    ),
                    modifier = Modifier
                        .weight(1.2f)
                        .testTag("ai_patcher_replace_this")
                ) {
                    Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (bilingualOdia) "Replace This • ବଦଳାନ୍ତୁ" else "Replace This",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                OutlinedButton(
                    onClick = onSkip,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(0.8f)
                        .testTag("ai_patcher_skip_match")
                ) {
                    Text("Skip", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Default.SkipNext, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

private fun chunkStatusPill(chunk: PatchChunk, eval: ChunkEvaluation?): Pair<String, Color> {
    val hintSuffix = if (eval?.hintDistanceLines != null && chunk.startLineHint != null) {
        " Δ${eval.hintDistanceLines}L"
    } else {
        ""
    }
    return when (eval?.status) {
        ChunkMatchStatus.EXACT -> "OK L:${eval.primaryLine ?: "?"}$hintSuffix" to EmeraldAccent
        ChunkMatchStatus.FLEXIBLE -> "FLEX L:${eval.primaryLine ?: "?"}$hintSuffix" to EmeraldAccent
        ChunkMatchStatus.DONE -> "Done" to Color(0xFF38BDF8)
        ChunkMatchStatus.NEW_FILE -> "NEW" to Color(0xFF38BDF8)
        ChunkMatchStatus.AMBIGUOUS_MATCH -> "${eval.occurrences.size}x Match$hintSuffix" to AmberAccent
        ChunkMatchStatus.MALFORMED -> "Malformed" to CrimsonError
        ChunkMatchStatus.FUZZY -> {
            val pct = eval.bestFuzzy?.similarityPercent ?: 0
            "L:${eval.primaryLine ?: "?"} ($pct%)$hintSuffix" to AmberAccent
        }
        ChunkMatchStatus.AMBIGUOUS_FILE -> "Pick File" to AmberAccent
        else -> "0%" to CrimsonError
    }
}
