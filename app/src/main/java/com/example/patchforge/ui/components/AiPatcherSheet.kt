package com.example.patchforge.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.automirrored.filled.NavigateBefore
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentPasteGo
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.patchforge.guide.ErrorSourceType
import com.example.patchforge.guide.GuideLanguage
import com.example.patchforge.parser.ChunkEvaluation
import com.example.patchforge.parser.ChunkMatchStatus
import com.example.patchforge.parser.OverlapWarning
import com.example.patchforge.parser.PatchChunk
import com.example.ui.theme.JetBrainsMonoFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiPatcherSheet(
    rawInput: String,
    chunks: List<PatchChunk>,
    selectedChunk: PatchChunk?,
    evaluations: Map<String, ChunkEvaluation>,
    overlapWarnings: List<OverlapWarning>,
    flexibleIndentEnabled: Boolean,
    bilingualOdiaEnabled: Boolean,
    isNativeCppEngineActive: Boolean,
    allWorkspacePaths: List<String>,
    guideLanguage: GuideLanguage = GuideLanguage.BILINGUAL,
    onDismiss: () -> Unit,
    onOpenGuide: () -> Unit = {},
    onCopyErrorForGemini: (String) -> Unit = {},
    onRawInputChanged: (String) -> Unit,
    onParseAiResponse: (String) -> Unit,
    onToggleFlexibleIndent: (Boolean) -> Unit,
    onToggleBilingualOdia: (Boolean) -> Unit,
    onSelectChunk: (String) -> Unit,
    onAssignChunkTarget: (chunkId: String, targetPath: String) -> Unit,
    onUpdateChunkCode: (chunkId: String, findCode: String, replaceCode: String) -> Unit,
    onDeleteChunk: (String) -> Unit,
    onStepOccurrence: (chunkId: String, delta: Int) -> Unit,
    onAutoSort: () -> Unit,
    onFixAllChunks: () -> Unit,
    onApplySingleChunk: (String) -> Unit,
    onApplyAllChunks: () -> Unit,
    onSelectFuzzyCandidate: (chunkId: String, candIdx: Int) -> Unit,
    onDiagnosticFixLine: (chunkId: String, findLineIdx: Int, fileLine: String) -> Unit,
    onDiagnosticInsertLine: (chunkId: String, insertIdx: Int, fileLine: String) -> Unit,
    onDiagnosticDeleteLine: (chunkId: String, deleteIdx: Int) -> Unit,
    onDiagnosticExpandContext: (chunkId: String) -> Unit,
    onAutoFixChunk: (chunkId: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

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
            // Header + Toggle Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = if (bilingualOdiaEnabled) "Multi-File AI Patcher • ଅଟୋ ପ୍ୟାଚର୍" else "Multi-File AI Patcher",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            color = if (isNativeCppEngineActive) MaterialTheme.colorScheme.secondaryContainer
                            else MaterialTheme.colorScheme.tertiaryContainer,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(
                                1.dp,
                                if (isNativeCppEngineActive) MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f)
                                else MaterialTheme.colorScheme.tertiary.copy(alpha = 0.6f)
                            ),
                            modifier = Modifier.testTag("ai_patcher_engine_badge")
                        ) {
                            Text(
                                text = if (isNativeCppEngineActive) "C++17 Native" else "JVM Fallback",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isNativeCppEngineActive) MaterialTheme.colorScheme.secondary
                                else MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = "6-Layer Scanner • Offline",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GuideHelpIconButton(
                        onClick = onOpenGuide,
                        testTag = "ai_patcher_guide_button"
                    )
                    FilterChip(
                        selected = bilingualOdiaEnabled,
                        onClick = { onToggleBilingualOdia(!bilingualOdiaEnabled) },
                        label = { Text("ଓଡ଼ିଆ/EN", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("toggle_odia_chip")
                    )
                    FilterChip(
                        selected = flexibleIndentEnabled,
                        onClick = { onToggleFlexibleIndent(!flexibleIndentEnabled) },
                        label = { Text("Flex Indent", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("toggle_flex_indent_chip")
                    )
                }
            }

            // Paste AI Response Input + One-Tap Paste & Extract
            OutlinedTextField(
                value = rawInput,
                onValueChange = onRawInputChanged,
                label = { Text("Paste Gemini / ChatGPT multi-file response or unified diff") },
                textStyle = TextStyle(
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface
                ),
                minLines = 3,
                maxLines = 5,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_response_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        val clip = clipboard.getText()?.text
                        if (!clip.isNullOrBlank()) {
                            onParseAiResponse(clip)
                        } else if (rawInput.isNotBlank()) {
                            onParseAiResponse(rawInput)
                        }
                    },
                    modifier = Modifier
                        .weight(1.3f)
                        .testTag("paste_and_extract_button")
                ) {
                    Icon(Icons.Default.ContentPasteGo, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Paste & Extract")
                }
                FilledTonalButton(
                    onClick = { onParseAiResponse(rawInput) },
                    enabled = rawInput.isNotBlank(),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("extract_chunks_button")
                ) {
                    Text("Extract (${chunks.size})")
                }
            }

            // Overlap Conflict Warning Banner
            if (overlapWarnings.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("overlap_warning_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Warning,
                            contentDescription = "Overlap Conflict",
                            tint = MaterialTheme.colorScheme.error
                        )
                        Column {
                            Text(
                                text = "Overlap Conflict Detected (${overlapWarnings.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                            overlapWarnings.forEach { w ->
                                Text(
                                    text = "${w.filePath.substringAfterLast('/')}: #${w.firstChunkIndex} & #${w.secondChunkIndex} overlap at L${w.lineStart}–${w.lineEnd}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            if (chunks.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Interactive Horizontal Multi-Chunk Status Pills
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (chunk in chunks) {
                        val eval = evaluations[chunk.id]
                        val isSelected = chunk.id == selectedChunk?.id
                        val statusBadge = when (eval?.status) {
                            ChunkMatchStatus.EXACT, ChunkMatchStatus.FLEXIBLE ->
                                "OK L:${eval.primaryLine ?: "?"}"
                            ChunkMatchStatus.DONE -> "Done"
                            ChunkMatchStatus.NEW_FILE -> "NEW"
                            ChunkMatchStatus.AMBIGUOUS_MATCH -> "${eval.occurrences.size}x Match"
                            ChunkMatchStatus.MALFORMED -> "Malformed"
                            ChunkMatchStatus.FUZZY ->
                                "L:${eval.bestFuzzy?.startLine ?: "?"} (${eval.bestFuzzy?.similarityPercent ?: 0}%)"
                            ChunkMatchStatus.AMBIGUOUS_FILE -> "Pick File"
                            else -> "0%"
                        }
                        val fileName = chunk.targetFilePath?.substringAfterLast('/')
                            ?: chunk.rawMentionedPath?.substringAfterLast('/')
                            ?: "Active Tab"

                        Surface(
                            onClick = { onSelectChunk(chunk.id) },
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.testTag("chunk_pill_${chunk.index}")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "#${chunk.index}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = chunk.language.badge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = languageBadgeColor(chunk.language)
                                    )
                                    Text(
                                        text = statusBadge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Text(
                                    text = fileName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Batch Action Bar: Auto-Sort, Fix All Chunks, Apply All
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilledTonalButton(
                        onClick = onAutoSort,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chunks_auto_sort_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Auto-Sort", style = MaterialTheme.typography.labelMedium)
                    }
                    FilledTonalButton(
                        onClick = onFixAllChunks,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chunks_fix_all_button")
                    ) {
                        Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Fix All", style = MaterialTheme.typography.labelMedium)
                    }
                    Button(
                        onClick = onApplyAllChunks,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        ),
                        modifier = Modifier
                            .weight(1.2f)
                            .testTag("chunks_apply_all_button")
                    ) {
                        Icon(Icons.Default.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Apply All", style = MaterialTheme.typography.labelMedium)
                    }
                }

                // Selected Chunk Detail Panel
                selectedChunk?.let { chunk ->
                    val eval = evaluations[chunk.id]

                    // Ambiguous Target File Picker
                    if (chunk.ambiguousCandidates.isNotEmpty() || chunk.targetFilePath == null) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Select target file for Chunk #${chunk.index}:",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                                val choices = chunk.ambiguousCandidates.ifEmpty { allWorkspacePaths.take(6) }
                                choices.forEach { candidatePath ->
                                    Surface(
                                        onClick = { onAssignChunkTarget(chunk.id, candidatePath) },
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = candidatePath,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Selected Chunk Header + Match Stepper + Apply/Delete
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "#${chunk.index} • ${chunk.targetFilePath ?: "No target file"}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val occs = eval?.occurrences.orEmpty()
                            if (occs.isNotEmpty()) {
                                val idx = chunk.activeOccurrenceIndex.coerceIn(0, occs.lastIndex)
                                val occ = occs[idx]
                                Text(
                                    text = "Match ${idx + 1}/${occs.size} • L${occ.startLine}–${occ.endLine}" +
                                        if (occ.isFlexible) " (Flexible Indent)" else " (Exact)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                        IconButton(
                            onClick = { onDeleteChunk(chunk.id) },
                            modifier = Modifier.testTag("delete_chunk_button")
                        ) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = "Delete Chunk",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }

                    // Match Stepper (Prev / Next / Replace This / Skip)
                    if (eval != null && eval.occurrences.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilledTonalButton(
                                onClick = { onStepOccurrence(chunk.id, -1) },
                                enabled = eval.occurrences.size > 1,
                                modifier = Modifier.testTag("stepper_prev_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.NavigateBefore, contentDescription = "Previous Match")
                            }
                            FilledTonalButton(
                                onClick = { onStepOccurrence(chunk.id, 1) },
                                enabled = eval.occurrences.size > 1,
                                modifier = Modifier.testTag("stepper_next_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.NavigateNext, contentDescription = "Next Match")
                            }
                            Button(
                                onClick = { onApplySingleChunk(chunk.id) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("apply_single_chunk_button")
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Replace This")
                            }
                            FilledTonalButton(
                                onClick = {
                                    val nextIdx = (chunks.indexOfFirst { it.id == chunk.id } + 1) % chunks.size
                                    onSelectChunk(chunks[nextIdx].id)
                                },
                                modifier = Modifier.testTag("stepper_skip_button")
                            ) {
                                Icon(Icons.Default.SkipNext, contentDescription = "Skip Chunk")
                            }
                        }
                    }

                    // Smart Mismatch Diagnostic Card when Fuzzy or Not Found
                    if (eval?.diagnostic != null &&
                        (eval.status == ChunkMatchStatus.FUZZY || eval.status == ChunkMatchStatus.NOT_FOUND)
                    ) {
                        MismatchDiagnosticCard(
                            diagnostic = eval.diagnostic,
                            bilingualOdia = bilingualOdiaEnabled,
                            onSelectCandidate = { idx -> onSelectFuzzyCandidate(chunk.id, idx) },
                            onFixLine = { lineIdx, fileLine -> onDiagnosticFixLine(chunk.id, lineIdx, fileLine) },
                            onInsertLine = { insIdx, fileLine -> onDiagnosticInsertLine(chunk.id, insIdx, fileLine) },
                            onDeleteLine = { delIdx -> onDiagnosticDeleteLine(chunk.id, delIdx) },
                            onExpandContext = { onDiagnosticExpandContext(chunk.id) },
                            onAutoFixEntireBlock = { onAutoFixChunk(chunk.id) }
                        )
                        val diagBadges = eval.diagnostic.badges.joinToString(", ") { it.name }.ifBlank { "LINE_MISMATCH" }
                        PlainLanguageErrorHelperBanner(
                            sourceType = ErrorSourceType.AI_PATCH,
                            rawErrorText = "Chunk '${chunk.title}' (${chunk.targetFilePath ?: "unassigned"}) status=${eval.status}: $diagBadges",
                            guideLanguage = guideLanguage,
                            onCopyErrorForGemini = {
                                onCopyErrorForGemini(
                                    "AI Patch mismatch in ${chunk.targetFilePath ?: "active file"} for chunk '${chunk.title}' ($diagBadges):\n\nFind block:\n${chunk.findCode}"
                                )
                            },
                            testTag = "ai_patcher_copy_error_gemini_button"
                        )
                    }

                    // Editable Find & Replace Code Preview
                    OutlinedTextField(
                        value = chunk.findCode,
                        onValueChange = { onUpdateChunkCode(chunk.id, it, chunk.replaceCode) },
                        label = { Text("Find Code (Original)") },
                        textStyle = TextStyle(
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 76.dp, max = 160.dp)
                            .testTag("chunk_find_editor")
                    )

                    OutlinedTextField(
                        value = chunk.replaceCode,
                        onValueChange = { onUpdateChunkCode(chunk.id, chunk.findCode, it) },
                        label = { Text("Replace Code (Updated)") },
                        textStyle = TextStyle(
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 76.dp, max = 160.dp)
                            .testTag("chunk_replace_editor")
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
