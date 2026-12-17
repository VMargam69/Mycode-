package com.example.patchforge.perfaudit

import com.example.patchforge.guide.GuideScreenId
import com.example.patchforge.guide.StepByStepGuideCatalog
import com.example.patchforge.search.CommandPaletteMatcher
import com.example.patchforge.search.IdeCommandId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.charset.StandardCharsets

class PerformanceAuditEngineTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun offlineEngineDetectsAllP0P1P2RulesAndPreservesWorkspaceNonDestructively() {
        val workspace = tempFolder.newFolder("sample-android-app")
        val srcMainUi = File(workspace, "app/src/main/java/com/demo/ui").apply { mkdirs() }
        val srcMainState = File(workspace, "app/src/main/java/com/demo/state").apply { mkdirs() }
        val srcMainVm = File(workspace, "app/src/main/java/com/demo/vm").apply { mkdirs() }
        // Test directory files must be ignored
        val srcTestDir = File(workspace, "app/src/test/java/com/demo/ui").apply { mkdirs() }

        val uiFile = File(srcMainUi, "BadDashboardScreen.kt")
        val uiSource = """
            package com.demo.ui

            import androidx.compose.foundation.Canvas
            import androidx.compose.foundation.lazy.LazyColumn
            import androidx.compose.foundation.lazy.rememberLazyListState
            import androidx.compose.runtime.Composable
            import androidx.compose.runtime.LaunchedEffect
            import androidx.compose.runtime.remember
            import androidx.compose.runtime.withFrameNanos
            import androidx.compose.ui.Modifier
            import androidx.compose.ui.graphics.Brush
            import androidx.compose.ui.graphics.Color
            import androidx.compose.ui.graphics.Path
            import android.graphics.Bitmap
            import coil.compose.AsyncImage

            @Composable
            fun BadDashboardScreen(
                items: List<String>,
                viewModel: DashboardViewModel
            ) {
                val listState = rememberLazyListState()
                val scrolling = listState.isScrollInProgress
                val rows = items.chunked(2)
                val staticTabs = listOf("A", "B")
                val cachedBmp = remember {
                    Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
                }

                LaunchedEffect(Unit) {
                    while (true) {
                        withFrameNanos { }
                    }
                }

                Canvas(modifier = Modifier) {
                    val p = Path()
                    val brush = Brush.radialGradient(listOf(Color.Red, Color.Blue))
                }

                AsyncImage(
                    model = "https://example.com/photo.jpg",
                    contentDescription = "Photo"
                )
            }
        """.trimIndent()
        uiFile.writeText(uiSource, StandardCharsets.UTF_8)

        val stateFile = File(srcMainState, "DashboardUiState.kt")
        stateFile.writeText(
            """
            package com.demo.state

            data class DashboardUiState(
                val title: String = "",
                val count: Int = 0
            )
            """.trimIndent(),
            StandardCharsets.UTF_8
        )

        val vmFile = File(srcMainVm, "DashboardViewModel.kt")
        vmFile.writeText(
            """
            package com.demo.vm

            import kotlinx.coroutines.flow.MutableStateFlow

            class DashboardViewModel {
                private val _loading = MutableStateFlow(false)
                private val _items = MutableStateFlow(emptyList<String>())
                private val _error = MutableStateFlow<String?>(null)

                fun refresh() {
                    _loading.value = true
                    _items.value = listOf("x")
                    _error.value = null
                }
            }
            """.trimIndent(),
            StandardCharsets.UTF_8
        )

        // Ignored test file with intentional patterns
        File(srcTestDir, "FakeIgnoredTest.kt").writeText(
            """
            package com.demo.ui
            import androidx.compose.runtime.Composable
            @Composable
            fun IgnoredTestUi(items: List<String>) {
                val x = listOf("ignored")
            }
            """.trimIndent(),
            StandardCharsets.UTF_8
        )

        val report = OfflinePerformanceAuditEngine.scanWorkspace(workspace)

        // Verify test directory was excluded and all 3 main files were scanned
        assertEquals(3, report.scannedFileCount)
        assertTrue(report.scanDurationMs >= 1L)

        val ruleIds = report.findings.map { it.ruleId }.toSet()
        assertTrue("Expected ROOT_SCROLL_STATE_READ", "ROOT_SCROLL_STATE_READ" in ruleIds)
        assertTrue("Expected UNBOUNDED_VSYNC_LOOP", "UNBOUNDED_VSYNC_LOOP" in ruleIds)
        assertTrue("Expected CANVAS_PER_FRAME_ALLOC", "CANVAS_PER_FRAME_ALLOC" in ruleIds)
        assertTrue("Expected MAIN_THREAD_HEAVY_REMEMBER", "MAIN_THREAD_HEAVY_REMEMBER" in ruleIds)
        assertTrue("Expected UNSTABLE_COMPOSABLE_COLLECTION_PARAM", "UNSTABLE_COMPOSABLE_COLLECTION_PARAM" in ruleIds)
        assertTrue("Expected INLINE_COLLECTION_IN_COMPOSABLE", "INLINE_COLLECTION_IN_COMPOSABLE" in ruleIds)
        assertTrue("Expected MISSING_IMMUTABLE_ANNOTATION", "MISSING_IMMUTABLE_ANNOTATION" in ruleIds)
        assertTrue("Expected UNBOUNDED_COIL_ASYNC_IMAGE", "UNBOUNDED_COIL_ASYNC_IMAGE" in ruleIds)
        assertTrue("Expected MULTI_STATEFLOW_CASCADE", "MULTI_STATEFLOW_CASCADE" in ruleIds)

        // Ranking must strictly follow P0 -> P1 -> P2
        val ranks = report.findings.map { it.severity.rank }
        assertEquals(ranks.sorted(), ranks)
        assertTrue(report.p0Count >= 4)
        assertTrue(report.p1Count >= 3)
        assertTrue(report.p2Count >= 2)

        // Stability summary check
        assertEquals(1, report.stabilitySummary.totalDataClasses)
        assertEquals(0, report.stabilitySummary.annotatedImmutableOrStable)
        assertEquals(0, report.stabilitySummary.stabilityCoveragePercent)

        // Non-destructive verification: workspace file content unchanged & no temp files created
        assertEquals(uiSource, uiFile.readText(StandardCharsets.UTF_8))
        val fileCountAfter = workspace.walkTopDown().filter { it.isFile }.count()
        assertEquals(4, fileCountAfter)
    }

    @Test
    fun offlineEngineProducesZeroFalsePositivesOnCleanOptimizedComposeCode() {
        val workspace = tempFolder.newFolder("clean-android-app")
        val srcMainUi = File(workspace, "app/src/main/java/com/clean/ui").apply { mkdirs() }
        val srcMainState = File(workspace, "app/src/main/java/com/clean/state").apply { mkdirs() }

        File(srcMainState, "CleanUiState.kt").writeText(
            """
            package com.clean.state

            import androidx.compose.runtime.Immutable

            @Immutable
            data class CleanUiState(
                val title: String = "",
                val count: Int = 0
            )
            """.trimIndent(),
            StandardCharsets.UTF_8
        )

        File(srcMainUi, "CleanDashboardScreen.kt").writeText(
            """
            package com.clean.ui

            import androidx.compose.foundation.layout.Box
            import androidx.compose.foundation.lazy.rememberLazyListState
            import androidx.compose.runtime.Composable
            import androidx.compose.runtime.LaunchedEffect
            import androidx.compose.runtime.derivedStateOf
            import androidx.compose.runtime.getValue
            import androidx.compose.runtime.remember
            import androidx.compose.ui.Modifier
            import androidx.compose.ui.draw.drawWithCache
            import androidx.compose.ui.graphics.Brush
            import androidx.compose.ui.graphics.Color
            import androidx.compose.ui.graphics.Path
            import androidx.compose.ui.platform.LocalContext
            import coil.compose.AsyncImage
            import coil.request.ImageRequest
            import kotlinx.collections.immutable.ImmutableList

            private val STATIC_TABS = listOf("Home", "Tools")

            @Composable
            fun CleanDashboardScreen(
                items: ImmutableList<String>,
                onAction: () -> Unit
            ) {
                val listState = rememberLazyListState()
                val isScrolling by remember { derivedStateOf { listState.isScrollInProgress } }
                val cachedRows = remember(items) { items.chunked(2) }

                LaunchedEffect(Unit) {
                    while (true) {
                        if (listState.isScrollInProgress) {
                            kotlinx.coroutines.delay(50)
                        }
                        kotlinx.coroutines.delay(16)
                    }
                }

                Box(
                    modifier = Modifier.drawWithCache {
                        val cachedPath = Path()
                        val cachedBrush = Brush.radialGradient(listOf(Color.Cyan, Color.Blue))
                        onDrawBehind {
                            drawPath(cachedPath, cachedBrush)
                        }
                    }
                )

                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data("https://example.com/avatar.png")
                        .size(128)
                        .build(),
                    contentDescription = "Avatar"
                )
            }
            """.trimIndent(),
            StandardCharsets.UTF_8
        )

        val report = OfflinePerformanceAuditEngine.scanWorkspace(workspace)
        assertEquals(2, report.scannedFileCount)
        assertEquals(0, report.findings.size)
        assertEquals(100, report.stabilitySummary.stabilityCoveragePercent)
    }

    @Test
    fun tier2ParsersExtractComposeCompilerMetricsBenchmarksAndJUnitTimings() {
        val classesTxt = """
            stable class UiState {
              stable val title: String
              <runtime stability> = Stable
            }
            unstable class LegacyHolder {
              unstable var items: MutableList<String>
              <runtime stability> = Unstable
            }
            runtime class Wrapper {
              runtime val payload: Any
              <runtime stability> = Parameter(T)
            }
        """.trimIndent()

        val composablesTxt = """
            restartable skippable scheme("[androidx.compose.ui.UiComposable]") fun CleanCard(
              stable title: String
            )
            restartable scheme("[androidx.compose.ui.UiComposable]") fun HeavyRow(
              unstable items: List<String>
            )
        """.trimIndent()

        val metrics = ComposeMetricsAndBenchmarkParser.parseComposeCompilerMetrics(
            classesText = classesTxt,
            composablesText = composablesTxt,
            sourceLabel = "app_release"
        )
        assertEquals(3, metrics.totalClasses)
        assertEquals(1, metrics.stableClasses)
        assertEquals(1, metrics.unstableClasses)
        assertEquals(1, metrics.runtimeClasses)
        assertEquals(2, metrics.restartableComposables)
        assertEquals(1, metrics.skippableComposables)
        assertEquals(1, metrics.nonSkippableComposables)

        val benchLog = """
            INFO starting suite
            PERF_BENCH|cold_composition|14.25|21.80|10.10|28.40|Main IDE screen
            PERF_BENCH|search_in_files|8.50|12.30|5.20|15.00|100 files
        """.trimIndent()
        val benchRows = ComposeMetricsAndBenchmarkParser.parseBenchmarkOutput(benchLog)
        assertEquals(2, benchRows.size)
        assertEquals("cold_composition", benchRows[0].name)
        assertEquals(14.25, benchRows[0].avgMs, 0.001)
        assertEquals(21.80, benchRows[0].p95Ms, 0.001)
        assertEquals("Main IDE screen", benchRows[0].note)

        val junitXml = """
            <testsuite name="Suite" tests="2">
              <testcase name="startupTest" classname="com.demo.PerfTest" time="0.042"/>
              <testcase name="scrollTest" classname="com.demo.PerfTest" time="0.128"/>
            </testsuite>
        """.trimIndent()
        val junitRows = ComposeMetricsAndBenchmarkParser.parseBenchmarkOutput(junitXml)
        assertEquals(2, junitRows.size)
        assertEquals("startupTest", junitRows[0].name)
        assertEquals(42.0, junitRows[0].avgMs, 0.001)

        val workflowYaml = ComposeMetricsAndBenchmarkParser.generateCloudPerfWorkflowYaml(17)
        assertTrue(workflowYaml.contains("-PcomposeCompilerReports=true"))
        assertTrue(workflowYaml.contains("app/build/compose_compiler/*"))
        assertTrue(workflowYaml.contains("java-version: '17'"))
    }

    @Test
    fun markdownFormatterIncludesCitationsTableAndScrubsAllSecrets() {
        val sampleReport = PerformanceAuditReport(
            findings = listOf(
                PerfFinding(
                    id = "1",
                    severity = PerfSeverity.P0_CRITICAL,
                    category = PerfCategory.DRAW_GC_ALLOCATION,
                    ruleId = "CANVAS_PER_FRAME_ALLOC",
                    titleEn = "Per-frame Path allocation",
                    titleOr = "Path ତିଆରି",
                    detailEn = "Triggers GC pauses.",
                    detailOr = "GC ବଢ଼ାଏ।",
                    fixHintEn = "Use Modifier.drawWithCache",
                    fixHintOr = "drawWithCache ବ୍ୟବହାର କରନ୍ତୁ",
                    relativePath = "app/src/main/java/com/demo/CanvasCard.kt",
                    lineNumber = 42,
                    codeSnippet = "val token = \"ghp_1234567890abcdefghijklmnop\" // val p = Path()"
                )
            ),
            stabilitySummary = ComposeStabilitySummary(4, 3, 1, 0, 75),
            compilerMetrics = ComposeCompilerMetricsSummary(10, 8, 2, 0, 20, 18, 2, "metrics"),
            benchmarks = listOf(MeasuredBenchmarkRow("scroll_bench", 6.2, 9.8, 4.1, 11.4, "OK")),
            scannedFileCount = 12,
            scanDurationMs = 24L,
            generatedAtMs = 1L
        )

        val md = PerfAuditMarkdownFormatter.formatMarkdown(
            projectName = "DemoApp",
            report = sampleReport,
            extraSecretsToScrub = listOf("github_pat_ABCDEF1234567890XYZ")
        )

        assertTrue(md.contains("# Performance Audit Report — DemoApp"))
        assertTrue(md.contains("`app/src/main/java/com/demo/CanvasCard.kt:42`"))
        assertTrue(md.contains("## Measured Benchmark Table"))
        assertTrue(md.contains("scroll_bench"))
        assertTrue(md.contains("## Official Compose Compiler Metrics"))
        assertFalse("Secret token must be scrubbed", md.contains("ghp_1234567890abcdefghijklmnop"))
    }

    @Test
    fun stage19CommandPaletteAndGuideEntriesExist() {
        val guide = StepByStepGuideCatalog.getGuide(GuideScreenId.PERFORMANCE_AUDIT)
        assertTrue(guide.steps.size >= 3)

        val auditMatches = CommandPaletteMatcher.matchCommands("> Performance Audit")
        val scanMatches = CommandPaletteMatcher.matchCommands("> Run Offline Performance Scan")
        val stabilityMatches = CommandPaletteMatcher.matchCommands("> Compose Stability Audit")

        assertNotNull(auditMatches.firstOrNull { it.id == IdeCommandId.PERFORMANCE_AUDIT })
        assertNotNull(scanMatches.firstOrNull { it.id == IdeCommandId.RUN_OFFLINE_PERF_SCAN })
        assertNotNull(stabilityMatches.firstOrNull { it.id == IdeCommandId.COMPOSE_STABILITY_AUDIT })
    }
}
