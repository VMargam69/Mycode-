package com.example.patchforge.perfaudit

import com.example.patchforge.guide.ErrorDiagnosticsFormatter
import java.util.Locale

/**
 * Formats a clean, data-driven Markdown Performance Audit Report ready to paste straight
 * into Gemini (`Copy Audit Report for Gemini`), strictly scrubbed of all tokens/secrets.
 */
object PerfAuditMarkdownFormatter {

    fun formatMarkdown(
        projectName: String,
        report: PerformanceAuditReport,
        extraSecretsToScrub: List<String> = emptyList()
    ): String {
        val raw = buildString {
            appendLine("# Performance Audit Report — $projectName")
            appendLine()
            appendLine("- **Scanned Kotlin Files:** ${report.scannedFileCount} (${report.scanDurationMs} ms)")
            appendLine("- **Severity Summary:** ${report.p0Count} P0 Critical | ${report.p1Count} P1 High | ${report.p2Count} P2 Medium")
            appendLine("- **Compose Stability Coverage:** ${report.stabilitySummary.stabilityCoveragePercent}% (${report.stabilitySummary.annotatedImmutableOrStable}/${report.stabilitySummary.totalDataClasses} UI state classes annotated `@Immutable`/`@Stable`)")
            appendLine()

            if (report.benchmarks.isNotEmpty()) {
                appendLine("## Measured Benchmark Table")
                appendLine("| Benchmark | Avg (ms) | P95 (ms) | Min (ms) | Max (ms) | Note |")
                appendLine("|---|---:|---:|---:|---:|---|")
                for (row in report.benchmarks) {
                    appendLine(
                        String.format(
                            Locale.US,
                            "| `%s` | %.2f | %.2f | %.2f | %.2f | %s |",
                            row.name,
                            row.avgMs,
                            row.p95Ms,
                            row.minMs,
                            row.maxMs,
                            row.note.ifBlank { "-" }
                        )
                    )
                }
                appendLine()
            }

            report.compilerMetrics?.let { metrics ->
                appendLine("## Official Compose Compiler Metrics")
                if (metrics.sourceLabel.isNotBlank()) {
                    appendLine("- **Source:** `${metrics.sourceLabel}`")
                }
                appendLine("- **Classes:** ${metrics.stableClasses} stable / ${metrics.unstableClasses} unstable / ${metrics.runtimeClasses} runtime (${metrics.totalClasses} total)")
                appendLine("- **Composables:** ${metrics.skippableComposables} skippable / ${metrics.nonSkippableComposables} non-skippable (${metrics.restartableComposables} restartable)")
                appendLine()
            }

            appendLine("## Ranked Root-Cause Bottlenecks (P0 -> P1 -> P2)")
            if (report.findings.isEmpty()) {
                appendLine("No P0/P1/P2 performance bottlenecks detected across scanned Kotlin files.")
            } else {
                report.findings.forEachIndexed { idx, f ->
                    appendLine("${idx + 1}. **[${f.severity.badgeLabel}] ${f.titleEn}** (`${f.ruleId}`)")
                    appendLine("   - **Location:** `${f.relativePath}:${f.lineNumber}`")
                    appendLine("   - **Impact:** ${f.detailEn}")
                    appendLine("   - **Recommended Fix:** ${f.fixHintEn}")
                    if (f.codeSnippet.isNotBlank()) {
                        appendLine("   - **Code:** `${f.codeSnippet.take(140)}`")
                    }
                }
            }
            appendLine()
            appendLine("## Zero-Removal Optimization Checklist")
            appendLine("- [ ] Defer `isScrollInProgress` / scroll offsets into `derivedStateOf` or `graphicsLayer { }`")
            appendLine("- [ ] Cache `Path()`, `Brush.*Gradient`, and `Paint()` inside `Modifier.drawWithCache`")
            appendLine("- [ ] Offload heavy bitmap/parsing work from `remember { }` to `LaunchedEffect(Dispatchers.Default)`")
            appendLine("- [ ] Annotate UI state data classes with `@Immutable` and avoid raw `List`/`Map` composable params")
            appendLine()
            append("Please provide clean PatchForge Find/Replace fixes for the P0/P1 bottlenecks above without removing any features.")
        }

        return ErrorDiagnosticsFormatter.scrubAllSecrets(raw, extraSecretsToScrub)
    }
}
