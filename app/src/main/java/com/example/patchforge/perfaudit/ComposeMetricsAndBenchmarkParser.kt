package com.example.patchforge.perfaudit

import java.io.File
import java.nio.charset.StandardCharsets

/**
 * Tier 2: Real Compose Compiler Metrics Parser (`*-classes.txt`, `*-composables.txt`),
 * Structured Benchmark Log Parser (`PERF_BENCH|...` + JUnit XML timings),
 * and Non-Destructive Cloud Performance Workflow generator.
 */
object ComposeMetricsAndBenchmarkParser {

    private val CLASS_LINE_REGEX = Regex("""^\s*(stable|unstable|runtime)\s+(?:class|interface|object)\s+""")
    private val COMPOSABLE_FUN_REGEX = Regex("""^(?:.*?\b(restartable)\b.*?)?\b(?:(skippable)\b.*?)?fun\s+""")
    private val PERF_BENCH_LINE_REGEX = Regex(
        """^\s*PERF_BENCH\|([^|]+)\|([0-9]+(?:\.[0-9]+)?)\|([0-9]+(?:\.[0-9]+)?)\|([0-9]+(?:\.[0-9]+)?)\|([0-9]+(?:\.[0-9]+)?)(?:\|(.*))?$"""
    )
    private val JUNIT_TESTCASE_REGEX = Regex(
        """<testcase\b[^>]*\bname="([^"]+)"[^>]*\btime="([0-9]+(?:\.[0-9]+)?)"[^>]*/?>"""
    )

    data class WorkspaceMetricsScanResult(
        val compilerMetrics: ComposeCompilerMetricsSummary?,
        val benchmarks: List<MeasuredBenchmarkRow>,
        val sourceInfo: String
    )

    /**
     * Automatically scans existing build/compose_compiler and benchmark log outputs inside
     * [workspaceDir] without mutating any production source file.
     */
    fun scanWorkspaceMetrics(workspaceDir: File): WorkspaceMetricsScanResult {
        if (!workspaceDir.exists() || !workspaceDir.isDirectory) {
            return WorkspaceMetricsScanResult(null, emptyList(), "No workspace directory.")
        }

        val classesContents = ArrayList<String>()
        val composablesContents = ArrayList<String>()
        val benchRows = ArrayList<MeasuredBenchmarkRow>()
        val foundSources = ArrayList<String>()

        val candidateDirs = listOf(
            File(workspaceDir, "app/build/compose_compiler"),
            File(workspaceDir, "build/compose_compiler")
        ).filter { it.exists() && it.isDirectory }

        candidateDirs.forEach { dir ->
            dir.listFiles()?.forEach { file ->
                if (file.isFile) {
                    val name = file.name
                    when {
                        name.endsWith("-classes.txt") -> {
                            runCatching { file.readText(StandardCharsets.UTF_8) }.getOrNull()?.let {
                                classesContents.add(it)
                                foundSources.add(file.relativeTo(workspaceDir).path.replace('\\', '/'))
                            }
                        }
                        name.endsWith("-composables.txt") -> {
                            runCatching { file.readText(StandardCharsets.UTF_8) }.getOrNull()?.let {
                                composablesContents.add(it)
                                foundSources.add(file.relativeTo(workspaceDir).path.replace('\\', '/'))
                            }
                        }
                    }
                }
            }
        }

        val logCandidates = listOf(
            File(workspaceDir, "perf-bench.log"),
            File(workspaceDir, "build/perf-bench.log"),
            File(workspaceDir, "app/build/perf-bench.log")
        ).filter { it.exists() && it.isFile }

        logCandidates.forEach { logFile ->
            runCatching { logFile.readText(StandardCharsets.UTF_8) }.getOrNull()?.let { text ->
                val parsed = parseBenchmarkOutput(text)
                if (parsed.isNotEmpty()) {
                    benchRows.addAll(parsed)
                    foundSources.add(logFile.relativeTo(workspaceDir).path.replace('\\', '/'))
                }
            }
        }

        val compilerMetrics = if (classesContents.isNotEmpty() || composablesContents.isNotEmpty()) {
            parseComposeCompilerMetrics(
                classesText = classesContents.joinToString("\n"),
                composablesText = composablesContents.joinToString("\n"),
                sourceLabel = foundSources.take(2).joinToString(", ")
            )
        } else {
            null
        }

        val info = if (foundSources.isEmpty()) {
            "No existing compose_compiler reports or benchmark logs found in workspace."
        } else {
            "Loaded from: ${foundSources.distinct().joinToString(", ")}"
        }
        return WorkspaceMetricsScanResult(
            compilerMetrics = compilerMetrics,
            benchmarks = benchRows,
            sourceInfo = info
        )
    }

    /**
     * Parses any user-imported metrics/benchmark file (`*-classes.txt`, `*-composables.txt`,
     * `PERF_BENCH|...` log, or JUnit XML timing report).
     */
    fun parseImportedText(
        fileName: String,
        content: String,
        existingCompilerMetrics: ComposeCompilerMetricsSummary? = null,
        existingBenchmarks: List<MeasuredBenchmarkRow> = emptyList()
    ): WorkspaceMetricsScanResult {
        val lower = fileName.lowercase()
        var mergedCompiler = existingCompilerMetrics
        val mergedBench = ArrayList<MeasuredBenchmarkRow>(existingBenchmarks)

        when {
            lower.endsWith("-classes.txt") || content.contains("<runtime stability>") -> {
                val parsed = parseComposeCompilerMetrics(
                    classesText = content,
                    composablesText = "",
                    sourceLabel = fileName
                )
                mergedCompiler = ComposeCompilerMetricsSummary(
                    totalClasses = parsed.totalClasses,
                    stableClasses = parsed.stableClasses,
                    unstableClasses = parsed.unstableClasses,
                    runtimeClasses = parsed.runtimeClasses,
                    restartableComposables = existingCompilerMetrics?.restartableComposables ?: 0,
                    skippableComposables = existingCompilerMetrics?.skippableComposables ?: 0,
                    nonSkippableComposables = existingCompilerMetrics?.nonSkippableComposables ?: 0,
                    sourceLabel = fileName
                )
            }
            lower.endsWith("-composables.txt") || content.contains("restartable ") -> {
                val parsed = parseComposeCompilerMetrics(
                    classesText = "",
                    composablesText = content,
                    sourceLabel = fileName
                )
                mergedCompiler = ComposeCompilerMetricsSummary(
                    totalClasses = existingCompilerMetrics?.totalClasses ?: 0,
                    stableClasses = existingCompilerMetrics?.stableClasses ?: 0,
                    unstableClasses = existingCompilerMetrics?.unstableClasses ?: 0,
                    runtimeClasses = existingCompilerMetrics?.runtimeClasses ?: 0,
                    restartableComposables = parsed.restartableComposables,
                    skippableComposables = parsed.skippableComposables,
                    nonSkippableComposables = parsed.nonSkippableComposables,
                    sourceLabel = fileName
                )
            }
            else -> {
                val parsedBench = parseBenchmarkOutput(content)
                if (parsedBench.isNotEmpty()) {
                    mergedBench.addAll(parsedBench)
                }
            }
        }

        // Also extract any inline PERF_BENCH lines regardless of filename
        if (!lower.endsWith("-classes.txt") && !lower.endsWith("-composables.txt")) {
            val extraBench = parseBenchmarkOutput(content)
            if (extraBench.isNotEmpty() && mergedBench.isEmpty()) {
                mergedBench.addAll(extraBench)
            }
        }

        return WorkspaceMetricsScanResult(
            compilerMetrics = mergedCompiler,
            benchmarks = mergedBench.distinctBy { it.name },
            sourceInfo = "Imported $fileName"
        )
    }

    fun parseComposeCompilerMetrics(
        classesText: String,
        composablesText: String,
        sourceLabel: String = ""
    ): ComposeCompilerMetricsSummary {
        var stableClasses = 0
        var unstableClasses = 0
        var runtimeClasses = 0

        for (rawLine in classesText.lineSequence()) {
            val match = CLASS_LINE_REGEX.find(rawLine) ?: continue
            when (match.groupValues[1]) {
                "stable" -> stableClasses++
                "unstable" -> unstableClasses++
                "runtime" -> runtimeClasses++
            }
        }
        val totalClasses = stableClasses + unstableClasses + runtimeClasses

        var restartable = 0
        var skippable = 0
        var nonSkippable = 0

        for (rawLine in composablesText.lineSequence()) {
            val trimmed = rawLine.trim()
            if (!trimmed.contains("fun ")) continue
            val m = COMPOSABLE_FUN_REGEX.find(trimmed) ?: continue
            val isRestartable = m.groupValues[1] == "restartable" || trimmed.contains("restartable ")
            val isSkippable = m.groupValues[2] == "skippable" || trimmed.contains(" skippable ")
            if (isRestartable) {
                restartable++
                if (isSkippable) {
                    skippable++
                } else {
                    nonSkippable++
                }
            }
        }

        return ComposeCompilerMetricsSummary(
            totalClasses = totalClasses,
            stableClasses = stableClasses,
            unstableClasses = unstableClasses,
            runtimeClasses = runtimeClasses,
            restartableComposables = restartable,
            skippableComposables = skippable,
            nonSkippableComposables = nonSkippable,
            sourceLabel = sourceLabel
        )
    }

    fun parseBenchmarkOutput(rawText: String): List<MeasuredBenchmarkRow> {
        val rows = ArrayList<MeasuredBenchmarkRow>()
        for (line in rawText.lineSequence()) {
            val m = PERF_BENCH_LINE_REGEX.find(line)
            if (m != null) {
                val name = m.groupValues[1].trim()
                val avg = m.groupValues[2].toDoubleOrNull() ?: continue
                val p95 = m.groupValues[3].toDoubleOrNull() ?: avg
                val min = m.groupValues[4].toDoubleOrNull() ?: avg
                val max = m.groupValues[5].toDoubleOrNull() ?: avg
                val note = m.groupValues.getOrNull(6)?.trim().orEmpty()
                rows.add(
                    MeasuredBenchmarkRow(
                        name = name,
                        avgMs = avg,
                        p95Ms = p95,
                        minMs = min,
                        maxMs = max,
                        note = note
                    )
                )
            }
        }
        if (rows.isNotEmpty()) return rows

        // Optional fallback: extract <testcase name="..." time="..."> timings from JUnit XML reports
        JUNIT_TESTCASE_REGEX.findAll(rawText).forEach { m ->
            val name = m.groupValues[1]
            val sec = m.groupValues[2].toDoubleOrNull() ?: return@forEach
            val ms = sec * 1000.0
            rows.add(
                MeasuredBenchmarkRow(
                    name = name,
                    avgMs = ms,
                    p95Ms = ms,
                    minMs = ms,
                    maxMs = ms,
                    note = "JUnit test duration"
                )
            )
        }
        return rows
    }

    /**
     * Generates a non-destructive read-only GitHub Actions workflow `.github/workflows/perf-audit.yml`
     * that compiles with `-PcomposeCompilerReports=true` and runs `:app:testDebugUnitTest`
     * without altering any production `.kt` files.
     */
    fun generateCloudPerfWorkflowYaml(javaVersion: Int = 17): String {
        val cleanJava = if (javaVersion in listOf(11, 17, 21)) javaVersion else 17
        return """
name: CodeForge Performance & Compose Stability Audit

on:
  workflow_dispatch:

jobs:
  perf-audit:
    runs-on: ubuntu-latest
    steps:
      - name: Checkout repository
        uses: actions/checkout@v4

      - name: Set up JDK $cleanJava
        uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: '$cleanJava'

      - name: Setup Gradle
        uses: gradle/actions/setup-gradle@v4

      - name: Compile & Emit Compose Compiler Metrics
        run: |
          chmod +x ./gradlew || true
          ./gradlew :app:compileReleaseKotlin -PcomposeCompilerReports=true --no-daemon

      - name: Run Unit Benchmarks
        run: |
          ./gradlew :app:testDebugUnitTest --no-daemon

      - name: Upload Compose Metrics & Test Timings
        if: always()
        uses: actions/upload-artifact@v4
        with:
          name: codeforge-perf-audit-reports
          path: |
            app/build/compose_compiler/*
            app/build/test-results/testDebugUnitTest/TEST-*.xml
          if-no-files-found: warn
""".trimIndent() + "\n"
    }
}
