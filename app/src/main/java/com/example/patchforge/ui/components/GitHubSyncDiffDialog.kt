package com.example.patchforge.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ViewStream
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.patchforge.github.sync.DiffLine
import com.example.patchforge.github.sync.DiffLineKind
import com.example.patchforge.github.sync.GitHubConflictResolution
import com.example.patchforge.github.sync.GitHubSyncChangeType
import com.example.patchforge.github.sync.GitHubSyncDiffPreviewState
import com.example.patchforge.guide.GuideLanguage
import com.example.patchforge.ui.i18n.IdeStrKey
import com.example.patchforge.ui.i18n.IdeUiStrings
import com.example.ui.theme.JetBrainsMonoFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val DiffAddedBg = Color(0x2822C55E)
private val DiffAddedGutter = Color(0xFF22C55E)
private val DiffRemovedBg = Color(0x28EF4444)
private val DiffRemovedGutter = Color(0xFFEF4444)

/**
 * Stage 18 Full-Screen Visual Red/Green Diff Viewer.
 * - Defaults to crisp `Unified` mode on portrait phones with 1-tap `Side-by-Side` toggle.
 * - Displays `Last synced with GitHub` vs `Current changes`, `+added` (green) & `-removed` (red) counts.
 * - Strictly respects statusBarsPadding() and navigationBarsPadding() with zero raw Unicode emojis.
 */
@Composable
fun GitHubSyncDiffDialog(
    preview: GitHubSyncDiffPreviewState,
    guideLanguage: GuideLanguage,
    onDismiss: () -> Unit,
    conflictResolution: GitHubConflictResolution = GitHubConflictResolution.KEEP_LOCAL,
    onSelectResolution: ((GitHubConflictResolution) -> Unit)? = null
) {
    BackHandler(onBack = onDismiss)
    var isSideBySide by remember { mutableStateOf(false) }

    val formattedSyncTime = remember(preview.lastSyncedTimestampMs) {
        if (preview.lastSyncedTimestampMs > 0L) {
            SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(preview.lastSyncedTimestampMs))
        } else {
            null
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("github_sync_diff_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                tonalElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = preview.fileChange.relativePath,
                                style = MaterialTheme.typography.titleSmall,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val subtitleLeft = buildString {
                                append(IdeUiStrings.text(IdeStrKey.GH_SYNC_DIFF_LAST_SYNCED, guideLanguage))
                                if (formattedSyncTime != null) append(" ($formattedSyncTime)")
                                append("  ->  ")
                                append(IdeUiStrings.text(IdeStrKey.GH_SYNC_DIFF_CURRENT, guideLanguage))
                            }
                            Text(
                                text = subtitleLeft,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("github_sync_diff_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = IdeUiStrings.text(IdeStrKey.CLOSE, guideLanguage),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SyncChangeBadge(
                                changeType = preview.fileChange.changeType,
                                guideLanguage = guideLanguage
                            )
                            val result = preview.diffResult
                            if (result != null && !result.isBinary) {
                                Surface(
                                    color = DiffAddedBg,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = "+${result.addedCount}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = DiffAddedGutter,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }
                                Surface(
                                    color = DiffRemovedBg,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = "-${result.removedCount}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = DiffRemovedGutter,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = !isSideBySide,
                                onClick = { isSideBySide = false },
                                leadingIcon = {
                                    Icon(Icons.Rounded.ViewStream, contentDescription = null, modifier = Modifier.size(14.dp))
                                },
                                label = {
                                    Text(
                                        text = IdeUiStrings.text(IdeStrKey.GH_SYNC_DIFF_UNIFIED, guideLanguage),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                modifier = Modifier.testTag("github_diff_mode_unified")
                            )
                            FilterChip(
                                selected = isSideBySide,
                                onClick = { isSideBySide = true },
                                leadingIcon = {
                                    Icon(Icons.AutoMirrored.Rounded.CompareArrows, contentDescription = null, modifier = Modifier.size(14.dp))
                                },
                                label = {
                                    Text(
                                        text = IdeUiStrings.text(IdeStrKey.GH_SYNC_DIFF_SPLIT, guideLanguage),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                modifier = Modifier.testTag("github_diff_mode_split")
                            )
                        }
                    }
                    if (onSelectResolution != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("github_conflict_resolution_bar"),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = IdeUiStrings.text(IdeStrKey.PRO_GHMGR_CONFLICT_TITLE, guideLanguage),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            FilterChip(
                                selected = conflictResolution == GitHubConflictResolution.KEEP_LOCAL,
                                onClick = { onSelectResolution(GitHubConflictResolution.KEEP_LOCAL) },
                                label = {
                                    Text(
                                        text = IdeUiStrings.text(IdeStrKey.PRO_GHMGR_KEEP_LOCAL, guideLanguage),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                modifier = Modifier.testTag("github_conflict_keep_local")
                            )
                            FilterChip(
                                selected = conflictResolution == GitHubConflictResolution.USE_REMOTE,
                                onClick = { onSelectResolution(GitHubConflictResolution.USE_REMOTE) },
                                label = {
                                    Text(
                                        text = IdeUiStrings.text(IdeStrKey.PRO_GHMGR_USE_REMOTE, guideLanguage),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                modifier = Modifier.testTag("github_conflict_use_remote")
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
        ) {
            when {
                preview.isLoading -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp))
                        Text(
                            text = "Loading visual diff...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                !preview.errorMessage.isNullOrBlank() -> {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(20.dp)
                    ) {
                        Text(
                            text = preview.errorMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
                preview.diffResult?.isBinary == true -> {
                    Text(
                        text = IdeUiStrings.subtitle(IdeStrKey.GH_SYNC_DIFF_BINARY, guideLanguage),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp)
                    )
                }
                preview.diffResult != null -> {
                    val result = preview.diffResult
                    if (isSideBySide) {
                        SideBySideDiffView(
                            lines = result.allLines,
                            guideLanguage = guideLanguage
                        )
                    } else {
                        UnifiedDiffView(lines = result.allLines)
                    }
                }
            }
        }
    }
}

@Composable
private fun UnifiedDiffView(lines: List<DiffLine>) {
    val hScroll = rememberScrollState()
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .horizontalScroll(hScroll)
            .padding(vertical = 6.dp)
    ) {
        items(lines) { line ->
            val bg = when (line.kind) {
                DiffLineKind.ADDED -> DiffAddedBg
                DiffLineKind.REMOVED -> DiffRemovedBg
                DiffLineKind.UNCHANGED -> Color.Transparent
            }
            val sign = when (line.kind) {
                DiffLineKind.ADDED -> "+"
                DiffLineKind.REMOVED -> "-"
                DiffLineKind.UNCHANGED -> " "
            }
            val signColor = when (line.kind) {
                DiffLineKind.ADDED -> DiffAddedGutter
                DiffLineKind.REMOVED -> DiffRemovedGutter
                DiffLineKind.UNCHANGED -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(bg)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = line.oldLineNum?.toString()?.padStart(4, ' ') ?: "    ",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.width(34.dp)
                )
                Text(
                    text = line.newLineNum?.toString()?.padStart(4, ' ') ?: "    ",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.width(34.dp)
                )
                Text(
                    text = sign,
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = signColor,
                    modifier = Modifier.width(14.dp)
                )
                Text(
                    text = line.text,
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    softWrap = false
                )
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

private data class SideBySideRow(
    val left: DiffLine?,
    val right: DiffLine?
)

@Composable
private fun SideBySideDiffView(
    lines: List<DiffLine>,
    guideLanguage: GuideLanguage
) {
    val rows = remember(lines) {
        val out = ArrayList<SideBySideRow>(lines.size)
        var i = 0
        while (i < lines.size) {
            val cur = lines[i]
            if (cur.kind == DiffLineKind.UNCHANGED) {
                out.add(SideBySideRow(cur, cur))
                i++
            } else {
                val removed = ArrayList<DiffLine>()
                val added = ArrayList<DiffLine>()
                while (i < lines.size && lines[i].kind != DiffLineKind.UNCHANGED) {
                    if (lines[i].kind == DiffLineKind.REMOVED) removed.add(lines[i])
                    else added.add(lines[i])
                    i++
                }
                val pairCount = maxOf(removed.size, added.size)
                for (k in 0 until pairCount) {
                    out.add(SideBySideRow(removed.getOrNull(k), added.getOrNull(k)))
                }
            }
        }
        out
    }

    val hScroll = rememberScrollState()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .horizontalScroll(hScroll)
    ) {
        Row(
            modifier = Modifier
                .width(720.dp)
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Text(
                text = IdeUiStrings.text(IdeStrKey.GH_SYNC_DIFF_LAST_SYNCED, guideLanguage),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(350.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = IdeUiStrings.text(IdeStrKey.GH_SYNC_DIFF_CURRENT, guideLanguage),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(350.dp)
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        LazyColumn(modifier = Modifier.width(720.dp)) {
            items(rows) { row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                ) {
                    SideDiffCell(
                        line = row.left,
                        isLeft = true,
                        modifier = Modifier
                            .width(358.dp)
                            .fillMaxHeight()
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.outlineVariant)
                    )
                    SideDiffCell(
                        line = row.right,
                        isLeft = false,
                        modifier = Modifier
                            .width(358.dp)
                            .fillMaxHeight()
                    )
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun SideDiffCell(
    line: DiffLine?,
    isLeft: Boolean,
    modifier: Modifier = Modifier
) {
    val bg = when {
        line == null -> MaterialTheme.colorScheme.surfaceContainerLowest
        line.kind == DiffLineKind.REMOVED -> DiffRemovedBg
        line.kind == DiffLineKind.ADDED -> DiffAddedBg
        else -> Color.Transparent
    }
    val num = if (isLeft) line?.oldLineNum else line?.newLineNum
    Row(
        modifier = modifier
            .background(bg)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = num?.toString()?.padStart(4, ' ') ?: "    ",
            fontFamily = JetBrainsMonoFamily,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
            modifier = Modifier.width(34.dp)
        )
        Text(
            text = line?.text.orEmpty(),
            fontFamily = JetBrainsMonoFamily,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurface,
            softWrap = false
        )
    }
}

@Composable
internal fun SyncChangeBadge(
    changeType: GitHubSyncChangeType,
    guideLanguage: GuideLanguage
) {
    val (labelKey, fgColor, bgColor) = when (changeType) {
        GitHubSyncChangeType.ADDED -> Triple(IdeStrKey.GH_SYNC_BADGE_ADDED, Color(0xFF22C55E), Color(0x2422C55E))
        GitHubSyncChangeType.MODIFIED -> Triple(IdeStrKey.GH_SYNC_BADGE_MODIFIED, Color(0xFFF59E0B), Color(0x24F59E0B))
        GitHubSyncChangeType.DELETED -> Triple(IdeStrKey.GH_SYNC_BADGE_DELETED, Color(0xFFEF4444), Color(0x24EF4444))
    }
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(6.dp)
    ) {
        Text(
            text = IdeUiStrings.text(labelKey, guideLanguage),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = fgColor,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}
