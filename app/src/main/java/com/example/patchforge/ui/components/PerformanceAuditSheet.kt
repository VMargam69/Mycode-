package com.example.patchforge.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.patchforge.guide.GuideLanguage
import com.example.patchforge.perfaudit.ComposeCompilerMetricsSummary
import com.example.patchforge.perfaudit.ComposeStabilitySummary
import com.example.patchforge.perfaudit.MeasuredBenchmarkRow
import com.example.patchforge.perfaudit.PerfCategory
import com.example.patchforge.perfaudit.PerfFinding
import com.example.patchforge.perfaudit.PerfSeverity
import com.example.patchforge.perfaudit.PerformanceAuditUiState
import com.example.patchforge.ui.i18n.IdeStrKey
import com.example.patchforge.ui.i18n.IdeUiStrings
import com.example.ui.theme.JetBrainsMonoFamily
import java.util.Locale

private val PerfCriticalColor = Color(0xFFEF4444)
private val PerfHighColor = Color(0xFFF59E0B)
private val PerfMediumColor = Color(0xFF6366F1)
private val PerfEmeraldColor = Color(0xFF10B981)

/**
 * Stage 19 Full-Screen Performance Diagnostic & Compose Stability Auditor.
 * - Material 3 Scaffold with sticky bottomBar (`navigationBarsPadding().imePadding()`).
 * - Zero raw Unicode emojis (Material 3 vector icons only).
 * - Full Odia / English / Bilingual localization via [IdeUiStrings].
 */
@Composable
fun PerformanceAuditSheet(
    uiState: PerformanceAuditUiState,
    guideLanguage: GuideLanguage,
    onSelectTab: (Int) -> Unit,
    onSelectSeverityFilter: (PerfSeverity?) -> Unit,
    onRescanOffline: () -> Unit,
    onJumpToLine: (relativePath: String, lineNumber: Int) -> Unit,
    onCopyAuditForGemini: () -> Unit,
    onScanWorkspaceMetrics: () -> Unit,
    onImportMetricsFile: () -> Unit,
    onGenerateCloudPerfWorkflow: () -> Unit,
    onOpenGuide: () -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    val report = uiState.report

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("performance_audit_screen"),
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
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Speed,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = IdeUiStrings.text(IdeStrKey.PERF_AUDIT_TITLE, guideLanguage),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val subtitleText = if (report != null) {
                                if (guideLanguage == GuideLanguage.ODIA) {
                                    "${report.scannedFileCount}ଟି Kotlin ଫାଇଲ୍ ${report.scanDurationMs} ms ରେ ସ୍କାନ୍"
                                } else {
                                    "Scanned ${report.scannedFileCount} files in ${report.scanDurationMs} ms"
                                }
                            } else {
                                IdeUiStrings.text(IdeStrKey.PERF_NON_DESTRUCTIVE_NOTE, guideLanguage)
                            }
                            Text(
                                text = subtitleText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        GuideHelpIconButton(
                            onClick = onOpenGuide,
                            testTag = "perf_audit_guide_button"
                        )
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("perf_audit_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = IdeUiStrings.text(IdeStrKey.CLOSE, guideLanguage),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    // 4 Compact Scorecard KPI Pills
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PerfKpiPill(
                            label = IdeUiStrings.text(IdeStrKey.PERF_KPI_P0, guideLanguage),
                            value = (report?.p0Count ?: 0).toString(),
                            accent = PerfCriticalColor,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("perf_kpi_p0")
                        )
                        PerfKpiPill(
                            label = IdeUiStrings.text(IdeStrKey.PERF_KPI_P1, guideLanguage),
                            value = (report?.p1Count ?: 0).toString(),
                            accent = PerfHighColor,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("perf_kpi_p1")
                        )
                        PerfKpiPill(
                            label = IdeUiStrings.text(IdeStrKey.PERF_KPI_P2, guideLanguage),
                            value = (report?.p2Count ?: 0).toString(),
                            accent = PerfMediumColor,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("perf_kpi_p2")
                        )
                        PerfKpiPill(
                            label = IdeUiStrings.text(IdeStrKey.PERF_KPI_STABILITY, guideLanguage),
                            value = "${report?.stabilitySummary?.stabilityCoveragePercent ?: 100}%",
                            accent = PerfEmeraldColor,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("perf_kpi_stability")
                        )
                    }

                    TabRow(
                        selectedTabIndex = uiState.activeTabIndex,
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = MaterialTheme.colorScheme.primary
                    ) {
                        Tab(
                            selected = uiState.activeTabIndex == 0,
                            onClick = { onSelectTab(0) },
                            text = {
                                Text(
                                    text = IdeUiStrings.text(IdeStrKey.PERF_TAB_OFFLINE, guideLanguage),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier.testTag("perf_tab_offline")
                        )
                        Tab(
                            selected = uiState.activeTabIndex == 1,
                            onClick = { onSelectTab(1) },
                            text = {
                                Text(
                                    text = IdeUiStrings.text(IdeStrKey.PERF_TAB_METRICS, guideLanguage),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier.testTag("perf_tab_metrics")
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                tonalElevation = 4.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onRescanOffline,
                            enabled = !uiState.isScanning,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("perf_rescan_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = IdeUiStrings.text(IdeStrKey.PERF_RESCAN_OFFLINE, guideLanguage),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Button(
                            onClick = onCopyAuditForGemini,
                            enabled = !uiState.isScanning && report != null,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("perf_copy_gemini_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = IdeUiStrings.text(IdeStrKey.PERF_COPY_FOR_GEMINI, guideLanguage),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (uiState.isScanning) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = IdeUiStrings.text(IdeStrKey.PERF_SCANNING, guideLanguage),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else if (uiState.activeTabIndex == 0) {
                OfflineInspectorTab(
                    findings = report?.findings.orEmpty(),
                    stabilitySummary = report?.stabilitySummary,
                    selectedFilter = uiState.selectedSeverityFilter,
                    guideLanguage = guideLanguage,
                    onSelectFilter = onSelectSeverityFilter,
                    onJumpToLine = onJumpToLine
                )
            } else {
                RealMetricsAndBenchmarksTab(
                    compilerMetrics = report?.compilerMetrics,
                    benchmarks = report?.benchmarks.orEmpty(),
                    sourceInfo = uiState.metricsSourceInfo,
                    generatedWorkflowPath = uiState.generatedWorkflowPath,
                    errorMessage = uiState.errorMessage,
                    guideLanguage = guideLanguage,
                    onScanWorkspaceMetrics = onScanWorkspaceMetrics,
                    onImportMetricsFile = onImportMetricsFile,
                    onGenerateCloudPerfWorkflow = onGenerateCloudPerfWorkflow
                )
            }
        }
    }
}

@Composable
private fun PerfKpiPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = accent.copy(alpha = 0.12f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun OfflineInspectorTab(
    findings: List<PerfFinding>,
    stabilitySummary: ComposeStabilitySummary?,
    selectedFilter: PerfSeverity?,
    guideLanguage: GuideLanguage,
    onSelectFilter: (PerfSeverity?) -> Unit,
    onJumpToLine: (String, Int) -> Unit
) {
    val filtered = remember(findings, selectedFilter) {
        if (selectedFilter == null) findings else findings.filter { it.severity == selectedFilter }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = selectedFilter == null,
                    onClick = { onSelectFilter(null) },
                    label = {
                        Text(
                            text = "${IdeUiStrings.text(IdeStrKey.PERF_FILTER_ALL, guideLanguage)} (${findings.size})",
                            maxLines = 1
                        )
                    },
                    modifier = Modifier.testTag("perf_filter_all")
                )
                FilterChip(
                    selected = selectedFilter == PerfSeverity.P0_CRITICAL,
                    onClick = { onSelectFilter(PerfSeverity.P0_CRITICAL) },
                    label = {
                        val c = findings.count { it.severity == PerfSeverity.P0_CRITICAL }
                        Text("P0 ($c)", maxLines = 1)
                    },
                    modifier = Modifier.testTag("perf_filter_p0")
                )
                FilterChip(
                    selected = selectedFilter == PerfSeverity.P1_HIGH,
                    onClick = { onSelectFilter(PerfSeverity.P1_HIGH) },
                    label = {
                        val c = findings.count { it.severity == PerfSeverity.P1_HIGH }
                        Text("P1 ($c)", maxLines = 1)
                    },
                    modifier = Modifier.testTag("perf_filter_p1")
                )
                FilterChip(
                    selected = selectedFilter == PerfSeverity.P2_MEDIUM,
                    onClick = { onSelectFilter(PerfSeverity.P2_MEDIUM) },
                    label = {
                        val c = findings.count { it.severity == PerfSeverity.P2_MEDIUM }
                        Text("P2 ($c)", maxLines = 1)
                    },
                    modifier = Modifier.testTag("perf_filter_p2")
                )
            }
        }

        if (stabilitySummary != null) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Layers,
                                contentDescription = null,
                                tint = PerfEmeraldColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = if (guideLanguage == GuideLanguage.ODIA) {
                                        "Compose ସ୍ଥିରତା: ${stabilitySummary.annotatedImmutableOrStable}/${stabilitySummary.totalDataClasses} @Immutable"
                                    } else {
                                        "Compose Stability: ${stabilitySummary.annotatedImmutableOrStable}/${stabilitySummary.totalDataClasses} @Immutable"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Unstable params: ${stabilitySummary.unstableCollectionParamSites} • Inline lists: ${stabilitySummary.inlineListAllocationSites}",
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
        }

        if (filtered.isEmpty()) {
            item {
                Surface(
                    color = PerfEmeraldColor.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, PerfEmeraldColor.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("perf_empty_clean_card")
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = PerfEmeraldColor,
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            text = IdeUiStrings.text(IdeStrKey.PERF_EMPTY_CLEAN, guideLanguage),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        } else {
            items(filtered, key = { it.id }) { finding ->
                PerfFindingCard(
                    finding = finding,
                    guideLanguage = guideLanguage,
                    onJumpToLine = { onJumpToLine(finding.relativePath, finding.lineNumber) }
                )
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun PerfFindingCard(
    finding: PerfFinding,
    guideLanguage: GuideLanguage,
    onJumpToLine: () -> Unit
) {
    val accent = when (finding.severity) {
        PerfSeverity.P0_CRITICAL -> PerfCriticalColor
        PerfSeverity.P1_HIGH -> PerfHighColor
        PerfSeverity.P2_MEDIUM -> PerfMediumColor
    }
    val categoryIcon: ImageVector = when (finding.category) {
        PerfCategory.SCROLL_RECOMPOSITION -> Icons.Rounded.Bolt
        PerfCategory.DRAW_GC_ALLOCATION -> Icons.Rounded.Brush
        PerfCategory.MAIN_THREAD_STARTUP -> Icons.Rounded.Memory
        PerfCategory.COMPOSE_STABILITY -> Icons.Rounded.Layers
        PerfCategory.IMAGE_MEMORY -> Icons.Rounded.Image
    }
    val title = when (guideLanguage) {
        GuideLanguage.ODIA -> finding.titleOr
        else -> finding.titleEn
    }
    val detail = when (guideLanguage) {
        GuideLanguage.ODIA -> finding.detailOr
        GuideLanguage.ENGLISH -> finding.detailEn
        GuideLanguage.BILINGUAL -> "${finding.detailEn} • ${finding.detailOr}"
    }
    val fixHint = when (guideLanguage) {
        GuideLanguage.ODIA -> finding.fixHintOr
        else -> finding.fixHintEn
    }
    val catLabel = when (guideLanguage) {
        GuideLanguage.ODIA -> finding.category.titleOr
        else -> finding.category.titleEn
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.42f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("perf_finding_card_${finding.ruleId}")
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
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = accent.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = finding.severity.badgeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.ExtraBold,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = categoryIcon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = catLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (finding.codeSnippet.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = finding.codeSnippet,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFamily,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }

            Text(
                text = fixHint,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Text(
                        text = "${finding.relativePath}:${finding.lineNumber}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                TextButton(
                    onClick = onJumpToLine,
                    modifier = Modifier.testTag("perf_jump_to_line_${finding.lineNumber}")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = IdeUiStrings.text(IdeStrKey.PERF_JUMP_TO_LINE, guideLanguage),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun RealMetricsAndBenchmarksTab(
    compilerMetrics: ComposeCompilerMetricsSummary?,
    benchmarks: List<MeasuredBenchmarkRow>,
    sourceInfo: String,
    generatedWorkflowPath: String?,
    errorMessage: String?,
    guideLanguage: GuideLanguage,
    onScanWorkspaceMetrics: () -> Unit,
    onImportMetricsFile: () -> Unit,
    onGenerateCloudPerfWorkflow: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!errorMessage.isNullOrBlank()) {
            item {
                Surface(
                    color = PerfCriticalColor.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, PerfCriticalColor.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Warning, contentDescription = null, tint = PerfCriticalColor)
                        Text(errorMessage, style = MaterialTheme.typography.bodySmall, color = PerfCriticalColor)
                    }
                }
            }
        }

        if (compilerMetrics != null) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, PerfEmeraldColor.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("perf_compiler_metrics_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Assessment, contentDescription = null, tint = PerfEmeraldColor)
                            Text(
                                text = IdeUiStrings.text(IdeStrKey.PERF_COMPILER_METRICS_TITLE, guideLanguage),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (compilerMetrics.sourceLabel.isNotBlank()) {
                            Text(
                                text = compilerMetrics.sourceLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFamily,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PerfKpiPill(
                                label = "Stable Classes",
                                value = "${compilerMetrics.stableClasses}/${compilerMetrics.totalClasses}",
                                accent = PerfEmeraldColor,
                                modifier = Modifier.weight(1f)
                            )
                            PerfKpiPill(
                                label = "Unstable",
                                value = compilerMetrics.unstableClasses.toString(),
                                accent = if (compilerMetrics.unstableClasses > 0) PerfHighColor else PerfEmeraldColor,
                                modifier = Modifier.weight(1f)
                            )
                            PerfKpiPill(
                                label = "Skippable",
                                value = "${compilerMetrics.skippableComposables}/${compilerMetrics.restartableComposables}",
                                accent = PerfMediumColor,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        if (benchmarks.isNotEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("perf_benchmark_table_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = IdeUiStrings.text(IdeStrKey.PERF_BENCHMARK_TABLE_TITLE, guideLanguage),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Benchmark", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.7f))
                            Text("AVG", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.65f))
                            Text("P95", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.65f))
                            Text("MAX", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.65f))
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        benchmarks.forEach { row ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1.7f)) {
                                    Text(
                                        text = row.name,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMonoFamily,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (row.note.isNotBlank()) {
                                        Text(
                                            text = row.note,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Text(String.format(Locale.US, "%.1f", row.avgMs), style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFamily, modifier = Modifier.weight(0.65f))
                                Text(String.format(Locale.US, "%.1f", row.p95Ms), style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFamily, modifier = Modifier.weight(0.65f))
                                Text(String.format(Locale.US, "%.1f", row.maxMs), style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFamily, modifier = Modifier.weight(0.65f))
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        }
                    }
                }
            }
        }

        if (compilerMetrics == null && benchmarks.isEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Speed, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = IdeUiStrings.text(IdeStrKey.PERF_HONEST_TIMING_TITLE, guideLanguage),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = IdeUiStrings.text(IdeStrKey.PERF_HONEST_TIMING_BODY, guideLanguage),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (sourceInfo.isNotBlank()) {
            item {
                Text(
                    text = sourceInfo,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }

        if (!generatedWorkflowPath.isNullOrBlank()) {
            item {
                Surface(
                    color = PerfEmeraldColor.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, PerfEmeraldColor.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.CloudDone, contentDescription = null, tint = PerfEmeraldColor, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Generated non-destructive workflow: $generatedWorkflowPath",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFamily,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onScanWorkspaceMetrics,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("perf_scan_workspace_metrics_button")
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = IdeUiStrings.text(IdeStrKey.PERF_SCAN_WORKSPACE_METRICS, guideLanguage),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = onImportMetricsFile,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("perf_import_metrics_button")
                ) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = IdeUiStrings.text(IdeStrKey.PERF_IMPORT_METRICS_LOG, guideLanguage),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Button(
                    onClick = onGenerateCloudPerfWorkflow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("perf_generate_cloud_workflow_button")
                ) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = IdeUiStrings.text(IdeStrKey.PERF_GEN_CLOUD_WORKFLOW, guideLanguage),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}
