package com.example.patchforge.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.patchforge.engine.DiffOp
import com.example.patchforge.engine.LineDiagnosticRow
import com.example.patchforge.engine.LineDriftKind
import com.example.patchforge.engine.MismatchDiagnostic
import com.example.patchforge.engine.TriageBadge
import com.example.patchforge.engine.WhitespaceDiagnosticsFormatter
import com.example.patchforge.engine.WhitespaceTokenKind
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.DiffFileHighlight
import com.example.ui.theme.DiffFileLineBg
import com.example.ui.theme.DiffFindHighlight
import com.example.ui.theme.DiffFindLineBg
import com.example.ui.theme.JetBrainsMonoFamily

/**
 * Smart Mismatch Diagnostic Card with bilingual Odia + English hybrid labels:
 * - Top fuzzy candidate selector chips (`#1 Line X (Y%)`)
 * - Triage Badges (`Unbalanced Brackets`, `Ghost Chars`, `Case Mismatch`, `Indentation Only`)
 * - Red `FILE` vs Amber `FIND` character-level LCS diff view
 * - One-tap actions: Fix Line, Insert Line, Delete Line, Expand Context (+2), Auto-Fix Entire Find Block
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MismatchDiagnosticCard(
    diagnostic: MismatchDiagnostic,
    bilingualOdia: Boolean,
    onSelectCandidate: (Int) -> Unit,
    onFixLine: (findLineIndex: Int, fileLine: String) -> Unit,
    onInsertLine: (insertIndex: Int, fileLine: String) -> Unit,
    onDeleteLine: (deleteIndex: Int) -> Unit,
    onExpandContext: () -> Unit,
    onAutoFixEntireBlock: () -> Unit,
    onCopyAiFixPrompt: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("mismatch_diagnostic_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (bilingualOdia) {
                    "Smart Mismatch Diagnostic • ଅମେଳ ବିଶ୍ଳେଷଣ"
                } else {
                    "Smart Mismatch Diagnostic"
                },
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.tertiary
            )

            // Top Fuzzy Candidates Selector
            if (diagnostic.candidates.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    diagnostic.candidates.forEachIndexed { idx, cand ->
                        val selected = idx == diagnostic.selectedCandidateIndex
                        Surface(
                            onClick = { onSelectCandidate(idx) },
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) MaterialTheme.colorScheme.tertiaryContainer
                            else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.tertiary
                                else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.testTag("fuzzy_candidate_chip_${idx + 1}")
                        ) {
                            Text(
                                text = "#${idx + 1} Line ${cand.startLine} (${cand.similarityPercent}%)",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) MaterialTheme.colorScheme.tertiary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = if (bilingualOdia) {
                        "କୌଣସି ନିକଟତମ ମ୍ୟାଚ୍ (≥65%) ମିଳିଲା ନାହିଁ • No fuzzy candidate ≥65% found"
                    } else {
                        "No fuzzy candidate ≥65% found in target file"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            // Triage Badges
            if (diagnostic.badges.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (badge in diagnostic.badges) {
                        val (label, bg, fg) = when (badge) {
                            TriageBadge.UNBALANCED_BRACKETS -> Triple(
                                if (bilingualOdia) "Unbalanced Brackets • ଅସନ୍ତୁଳିତ ବ୍ରାକେଟ୍" else "Unbalanced Brackets",
                                MaterialTheme.colorScheme.errorContainer,
                                MaterialTheme.colorScheme.error
                            )
                            TriageBadge.GHOST_CHARS -> Triple(
                                if (bilingualOdia) "Ghost Chars • ଅଦୃଶ୍ୟ ଅକ୍ଷର" else "Ghost Chars",
                                MaterialTheme.colorScheme.tertiaryContainer,
                                MaterialTheme.colorScheme.tertiary
                            )
                            TriageBadge.CASE_MISMATCH -> Triple(
                                if (bilingualOdia) "Case Mismatch • କେସ୍ ଅମେଳ" else "Case Mismatch",
                                MaterialTheme.colorScheme.primaryContainer,
                                MaterialTheme.colorScheme.primary
                            )
                            TriageBadge.INDENTATION_ONLY -> Triple(
                                if (bilingualOdia) "Indentation Only • କେବଳ ଇଣ୍ଡେଣ୍ଟ" else "Indentation Only",
                                MaterialTheme.colorScheme.secondaryContainer,
                                MaterialTheme.colorScheme.secondary
                            )
                        }
                        Surface(
                            color = bg,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = fg,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            // Mismatched Lines with Character-Level LCS Diff + Per-Line Surgical Actions
            val mismatchedRows = diagnostic.lineRows.filter { it.fileLine != it.findLine }
            if (mismatchedRows.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (row in mismatchedRows.take(6)) {
                        DiffLineDiagnosticBlock(
                            row = row,
                            bilingualOdia = bilingualOdia,
                            onFixLine = { onFixLine(row.findLineIndex, row.fileLine) },
                            onInsertLine = { onInsertLine(row.findLineIndex, row.fileLine) },
                            onDeleteLine = { onDeleteLine(row.findLineIndex) }
                        )
                    }
                }
            }

            // Block-level One-Tap Recovery Actions
            if (diagnostic.candidates.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = onExpandContext,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("diag_expand_context_button"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.UnfoldMore, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (bilingualOdia) "Context +2" else "Expand (+2)",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    Button(
                        onClick = onAutoFixEntireBlock,
                        modifier = Modifier
                            .weight(1.3f)
                            .testTag("diag_autofix_block_button"),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        )
                    ) {
                        Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (bilingualOdia) "Auto-Fix Find • ଠିକ୍ କର" else "Auto-Fix Find Block",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            if (onCopyAiFixPrompt != null) {
                OutlinedButton(
                    onClick = onCopyAiFixPrompt,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("diag_copy_ai_fix_prompt_button")
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (bilingualOdia) "Copy AI Fix Prompt • AI ଫିକ୍ସ ପ୍ରମ୍ପ୍ଟ କପି" else "Copy AI Fix Prompt",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun DiffLineDiagnosticBlock(
    row: LineDiagnosticRow,
    bilingualOdia: Boolean,
    onFixLine: () -> Unit,
    onInsertLine: () -> Unit,
    onDeleteLine: () -> Unit
) {
    val wsMutedColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
    val columnNotes = WhitespaceDiagnosticsFormatter.buildColumnWhitespaceNotes(
        fileLine = row.fileLine,
        findLine = row.findLine,
        bilingualOdia = bilingualOdia
    )

    fun AnnotatedString.Builder.appendVisibleTokens(
        raw: String,
        highlightBg: Color?,
        isMissingSide: Boolean = false
    ) {
        val tokens = WhitespaceDiagnosticsFormatter.tokenizeVisibleWhitespace(raw, isMissingSide)
        for (tok in tokens) {
            when (tok.kind) {
                WhitespaceTokenKind.NORMAL -> {
                    if (highlightBg != null) {
                        withStyle(SpanStyle(background = highlightBg)) { append(tok.text) }
                    } else {
                        append(tok.text)
                    }
                }
                WhitespaceTokenKind.SPACE, WhitespaceTokenKind.TAB -> {
                    withStyle(
                        SpanStyle(
                            color = if (highlightBg != null) AmberAccent else wsMutedColor,
                            background = highlightBg ?: Color.Transparent,
                            fontWeight = if (highlightBg != null) FontWeight.Bold else FontWeight.Normal
                        )
                    ) {
                        append(tok.text)
                    }
                }
                WhitespaceTokenKind.NBSP -> {
                    withStyle(
                        SpanStyle(
                            color = Color(0xFF042016),
                            background = AmberAccent,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        )
                    ) {
                        append(" NBSP ")
                    }
                }
                WhitespaceTokenKind.ZWSP -> {
                    withStyle(
                        SpanStyle(
                            color = Color.White,
                            background = CrimsonError,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        )
                    ) {
                        append(" ZWSP ")
                    }
                }
                WhitespaceTokenKind.MISSING -> {
                    withStyle(
                        SpanStyle(
                            color = CrimsonError,
                            background = highlightBg ?: CrimsonError.copy(alpha = 0.16f),
                            fontWeight = FontWeight.Bold
                        )
                    ) {
                        append("ø")
                    }
                }
            }
        }
    }

    val fileAnnotated = buildAnnotatedString {
        if (row.fileLine.isEmpty()) {
            appendVisibleTokens("", DiffFileHighlight, isMissingSide = true)
        } else {
            for (seg in row.diff.segments) {
                when (seg.op) {
                    DiffOp.EQ -> appendVisibleTokens(seg.text, highlightBg = null)
                    DiffOp.DEL -> appendVisibleTokens(seg.text, highlightBg = DiffFileHighlight)
                    DiffOp.INS -> Unit
                }
            }
        }
    }
    val findAnnotated = buildAnnotatedString {
        if (row.findLine.isEmpty()) {
            appendVisibleTokens("", DiffFindHighlight, isMissingSide = true)
        } else {
            for (seg in row.diff.segments) {
                when (seg.op) {
                    DiffOp.EQ -> appendVisibleTokens(seg.text, highlightBg = null)
                    DiffOp.INS -> appendVisibleTokens(seg.text, highlightBg = DiffFindHighlight)
                    DiffOp.DEL -> Unit
                }
            }
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "L${row.fileLineNumber} • Col ${row.diff.firstDiffColumn + 1}" +
                        if (row.diff.leadingWhitespaceDelta != 0) " • Indent Δ${row.diff.leadingWhitespaceDelta}" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (row.driftKind != LineDriftKind.MATCH_OR_DIFF) {
                    val (driftLabel, driftBg, driftFg) = when (row.driftKind) {
                        LineDriftKind.MISSING_IN_FIND -> Triple(
                            if (bilingualOdia) "Missing in FIND • FIND ରେ ନାହିଁ" else "Missing in FIND",
                            MaterialTheme.colorScheme.errorContainer,
                            MaterialTheme.colorScheme.error
                        )
                        LineDriftKind.EXTRA_IN_FIND -> Triple(
                            if (bilingualOdia) "Extra in FIND • FIND ରେ ଅଧିକ" else "Extra in FIND",
                            MaterialTheme.colorScheme.tertiaryContainer,
                            MaterialTheme.colorScheme.tertiary
                        )
                        LineDriftKind.MATCH_OR_DIFF -> Triple("", Color.Transparent, Color.Transparent)
                    }
                    Surface(
                        color = driftBg,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = driftLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = driftFg,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // Red FILE line
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DiffFileLineBg, RoundedCornerShape(6.dp))
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "FILE ",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.error
                )
                Text(
                    text = fileAnnotated,
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            // Amber FIND line
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DiffFindLineBg, RoundedCornerShape(6.dp))
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "FIND ",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.tertiary
                )
                Text(
                    text = findAnnotated,
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            // Stage 13: Exact Column-by-Column Space / Tab / Ghost Character Explanation Notes
            if (columnNotes.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(AmberAccent.copy(alpha = 0.08f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    columnNotes.forEach { note ->
                        Text(
                            text = "• $note",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberAccent
                        )
                    }
                }
            }

            // Per-line one-tap surgical buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    onClick = onFixLine,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.testTag("diag_fix_line_${row.findLineIndex}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            Icons.Default.Build,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (bilingualOdia) "Fix Line • ଠିକ୍" else "Fix Line",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
                Surface(
                    onClick = onInsertLine,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.testTag("diag_insert_line_${row.findLineIndex}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            Icons.Default.Add,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (bilingualOdia) "Insert • ଯୋଡ଼" else "Insert Line",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Surface(
                    onClick = onDeleteLine,
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.testTag("diag_delete_line_${row.findLineIndex}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            Icons.Default.DeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (bilingualOdia) "Delete • ହଟାଅ" else "Delete Line",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}
