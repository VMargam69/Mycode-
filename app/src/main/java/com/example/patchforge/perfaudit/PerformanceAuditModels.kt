package com.example.patchforge.perfaudit

import androidx.compose.runtime.Immutable

enum class PerfSeverity(
    val rank: Int,
    val badgeLabel: String,
    val titleEn: String,
    val titleOr: String
) {
    P0_CRITICAL(
        rank = 0,
        badgeLabel = "P0",
        titleEn = "P0 Critical",
        titleOr = "P0 ଗୁରୁତର"
    ),
    P1_HIGH(
        rank = 1,
        badgeLabel = "P1",
        titleEn = "P1 High",
        titleOr = "P1 ଉଚ୍ଚ"
    ),
    P2_MEDIUM(
        rank = 2,
        badgeLabel = "P2",
        titleEn = "P2 Medium",
        titleOr = "P2 ମଧ୍ୟମ"
    )
}

enum class PerfCategory(
    val titleEn: String,
    val titleOr: String
) {
    SCROLL_RECOMPOSITION(
        titleEn = "Scroll & Recomposition",
        titleOr = "ସ୍କ୍ରୋଲ୍ ଓ ରିକମ୍ପୋଜିସନ୍"
    ),
    DRAW_GC_ALLOCATION(
        titleEn = "Draw & GC Allocation",
        titleOr = "ଡ୍ର ଓ GC ଆଲୋକେସନ୍"
    ),
    MAIN_THREAD_STARTUP(
        titleEn = "Main Thread & Startup",
        titleOr = "ମେନ୍ ଥ୍ରେଡ୍ ଓ ଷ୍ଟାର୍ଟଅପ୍"
    ),
    COMPOSE_STABILITY(
        titleEn = "Compose Stability",
        titleOr = "Compose ସ୍ଥିରତା"
    ),
    IMAGE_MEMORY(
        titleEn = "Image & Memory",
        titleOr = "ଇମେଜ୍ ଓ ମେମୋରୀ"
    )
}

@Immutable
data class PerfFinding(
    val id: String,
    val severity: PerfSeverity,
    val category: PerfCategory,
    val ruleId: String,
    val titleEn: String,
    val titleOr: String,
    val detailEn: String,
    val detailOr: String,
    val fixHintEn: String,
    val fixHintOr: String,
    val relativePath: String,
    val lineNumber: Int,
    val codeSnippet: String
)

@Immutable
data class ComposeStabilitySummary(
    val totalDataClasses: Int,
    val annotatedImmutableOrStable: Int,
    val unstableCollectionParamSites: Int,
    val inlineListAllocationSites: Int,
    val stabilityCoveragePercent: Int
)

@Immutable
data class MeasuredBenchmarkRow(
    val name: String,
    val avgMs: Double,
    val p95Ms: Double,
    val minMs: Double,
    val maxMs: Double,
    val note: String = ""
)

@Immutable
data class ComposeCompilerMetricsSummary(
    val totalClasses: Int,
    val stableClasses: Int,
    val unstableClasses: Int,
    val runtimeClasses: Int = 0,
    val restartableComposables: Int,
    val skippableComposables: Int,
    val nonSkippableComposables: Int,
    val sourceLabel: String = ""
)

@Immutable
data class PerformanceAuditReport(
    val findings: List<PerfFinding> = emptyList(),
    val stabilitySummary: ComposeStabilitySummary = ComposeStabilitySummary(
        totalDataClasses = 0,
        annotatedImmutableOrStable = 0,
        unstableCollectionParamSites = 0,
        inlineListAllocationSites = 0,
        stabilityCoveragePercent = 100
    ),
    val compilerMetrics: ComposeCompilerMetricsSummary? = null,
    val benchmarks: List<MeasuredBenchmarkRow> = emptyList(),
    val scannedFileCount: Int = 0,
    val scanDurationMs: Long = 0L,
    val generatedAtMs: Long = 0L
) {
    val p0Count: Int get() = findings.count { it.severity == PerfSeverity.P0_CRITICAL }
    val p1Count: Int get() = findings.count { it.severity == PerfSeverity.P1_HIGH }
    val p2Count: Int get() = findings.count { it.severity == PerfSeverity.P2_MEDIUM }
}

@Immutable
data class PerformanceAuditUiState(
    val isScanning: Boolean = false,
    val report: PerformanceAuditReport? = null,
    val selectedSeverityFilter: PerfSeverity? = null,
    val activeTabIndex: Int = 0,
    val metricsSourceInfo: String = "",
    val generatedWorkflowPath: String? = null,
    val errorMessage: String? = null
)
