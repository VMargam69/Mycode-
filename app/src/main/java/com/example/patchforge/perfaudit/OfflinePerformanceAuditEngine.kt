package com.example.patchforge.perfaudit

import java.io.File
import java.nio.charset.StandardCharsets

/**
 * Tier 1: 100% Offline Instant Static Performance & Compose Stability Inspector.
 *
 * Scans Kotlin sources under `src/main/` in the active workspace without modifying
 * any files and detects 9 high-signal Android/Compose P0/P1/P2 bottlenecks with
 * exact `File:Line` precision.
 */
object OfflinePerformanceAuditEngine {

    private val SKIP_DIRS = setOf("build", ".gradle", ".git", ".idea", "node_modules")
    private val TEST_DIR_MARKERS = listOf("/src/test/", "/src/androidtest/", "/test/", "/androidtest/")

    private val COMPOSABLE_ANNOTATION_REGEX = Regex("""@Composable\b""")
    private val FUN_SIGNATURE_REGEX = Regex("""^\s*(?:(?:public|internal|private|protected|inline|suspend|override)\s+)*fun\b""")
    private val DATA_CLASS_REGEX = Regex("""^\s*(?:(?:public|internal|private)\s+)?data\s+class\s+([A-Za-z_][A-Za-z0-9_]*)""")
    private val IMMUTABLE_OR_STABLE_REGEX = Regex("""@(?:Immutable|Stable)\b""")

    private val UNSTABLE_COLLECTION_REGEX = Regex("""(?<![A-Za-z0-9_])(List|MutableList|Map|Set)<""")
    private val VIEWMODEL_PARAM_REGEX = Regex("""\b[A-Za-z_][A-Za-z0-9_]*ViewModel\b""")
    private val INLINE_COLLECTION_REGEX = Regex("""(?<![A-Za-z0-9_])(?:listOf|mutableListOf)\s*\(""")
    private val INLINE_CHUNKED_REGEX = Regex("""\.chunked\s*\(""")
    private val CANVAS_OPEN_REGEX = Regex("""\bCanvas\s*\(""")
    private val DRAW_WITH_CACHE_REGEX = Regex("""\bdrawWithCache\s*\{""")
    private val PER_FRAME_ALLOC_REGEX = Regex(
        """\b(?:Path\s*\(|Paint\s*\(|Brush\.(?:radialGradient|verticalGradient|horizontalGradient|linearGradient|sweepGradient)\s*\()"""
    )
    private val REMEMBER_START_REGEX = Regex("""\bremember\s*(?:\([^)]*\))?\s*\{""")
    private val HEAVY_REMEMBER_CALL_REGEX = Regex(
        """\b(?:Bitmap\.createBitmap|PathParser|BitmapFactory\.decode\w*)\b"""
    )
    private val SYNC_LOOP_REGEX = Regex("""^\s*(?:for|while)\s*\(""")
    private val LOOP_PAUSE_GUARD_REGEX = Regex(
        """isScrollInProgress|delay\s*\(|repeatOnLifecycle|awaitPointerEvent|isPaused|isRunning|animateFloat|animateDp"""
    )
    private val ASYNC_IMAGE_REGEX = Regex("""\bAsyncImage\s*\(""")
    private val MUTABLE_STATE_FLOW_DECL_REGEX = Regex(
        """\b(?:private\s+|internal\s+|val\s+)?([A-Za-z_][A-Za-z0-9_]*)\s*(?::\s*MutableStateFlow<[^>]+>)?\s*=\s*MutableStateFlow\b"""
    )
    private val STATE_FLOW_WRITE_REGEX = Regex("""\b([A-Za-z_][A-Za-z0-9_]*)\s*(?:\.\s*(?:value\s*=|update\s*\{|emit\s*\())""")

    fun scanWorkspace(
        workspaceDir: File,
        existingCompilerMetrics: ComposeCompilerMetricsSummary? = null,
        existingBenchmarks: List<MeasuredBenchmarkRow> = emptyList()
    ): PerformanceAuditReport {
        val startNs = System.nanoTime()
        if (!workspaceDir.exists() || !workspaceDir.isDirectory) {
            return PerformanceAuditReport(
                compilerMetrics = existingCompilerMetrics,
                benchmarks = existingBenchmarks,
                generatedAtMs = System.currentTimeMillis()
            )
        }

        val allKotlinFiles = collectKotlinSourceFiles(workspaceDir)
        val findings = ArrayList<PerfFinding>()
        var totalDataClasses = 0
        var annotatedDataClasses = 0
        var unstableCollectionParamSites = 0
        var inlineListAllocationSites = 0

        for (file in allKotlinFiles) {
            val relPath = file.relativeTo(workspaceDir).path.replace('\\', '/')
            val content = runCatching { file.readText(StandardCharsets.UTF_8) }.getOrNull() ?: continue
            val fileScan = scanSourceText(relPath, content)
            findings.addAll(fileScan.findings)
            totalDataClasses += fileScan.totalDataClasses
            annotatedDataClasses += fileScan.annotatedImmutableOrStable
            unstableCollectionParamSites += fileScan.unstableCollectionParamSites
            inlineListAllocationSites += fileScan.inlineListAllocationSites
        }

        val sortedFindings = findings.sortedWith(
            compareBy<PerfFinding> { it.severity.rank }
                .thenBy { it.relativePath }
                .thenBy { it.lineNumber }
                .thenBy { it.ruleId }
        )

        val coverage = if (totalDataClasses == 0) {
            100
        } else {
            ((annotatedDataClasses * 100.0) / totalDataClasses).toInt().coerceIn(0, 100)
        }

        val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)

        return PerformanceAuditReport(
            findings = sortedFindings,
            stabilitySummary = ComposeStabilitySummary(
                totalDataClasses = totalDataClasses,
                annotatedImmutableOrStable = annotatedDataClasses,
                unstableCollectionParamSites = unstableCollectionParamSites,
                inlineListAllocationSites = inlineListAllocationSites,
                stabilityCoveragePercent = coverage
            ),
            compilerMetrics = existingCompilerMetrics,
            benchmarks = existingBenchmarks,
            scannedFileCount = allKotlinFiles.size,
            scanDurationMs = elapsedMs,
            generatedAtMs = System.currentTimeMillis()
        )
    }

    internal data class SingleFileScanResult(
        val findings: List<PerfFinding>,
        val totalDataClasses: Int,
        val annotatedImmutableOrStable: Int,
        val unstableCollectionParamSites: Int,
        val inlineListAllocationSites: Int
    )

    internal fun scanSourceText(relativePath: String, content: String): SingleFileScanResult {
        val lines = content.replace("\r\n", "\n").split('\n')
        val findings = ArrayList<PerfFinding>()
        val isUiOrStateFile = isUiStateOrModelFile(relativePath, content)
        val isViewModelFile = relativePath.contains("ViewModel", ignoreCase = true) ||
            content.contains(": ViewModel(") || content.contains(": AndroidViewModel(")

        var totalDataClasses = 0
        var annotatedDataClasses = 0
        var unstableCollectionParamSites = 0
        var inlineListAllocationSites = 0

        // Precompute brace-aware context per line for accurate Composable, Canvas, and remember scopes
        val sanitizedLines = stripCommentsPreservingLines(lines)
        val contexts = computeLineContexts(lines, sanitizedLines)

        // Check Rule P1-3 (data classes missing @Immutable / @Stable in UI/state/model files)
        for (i in lines.indices) {
            val codeLine = sanitizedLines[i]
            val match = DATA_CLASS_REGEX.find(codeLine) ?: continue
            val className = match.groupValues[1]
            val isPrivate = codeLine.trimStart().startsWith("private ")
            val looksLikeUiStateClass = isUiOrStateFile ||
                className.endsWith("State") ||
                className.endsWith("UiState") ||
                className.endsWith("Item") ||
                className.endsWith("Model") ||
                className.endsWith("Summary")
            if (isPrivate || !looksLikeUiStateClass) continue

            totalDataClasses++
            val hasAnnotation = hasPrecedingAnnotation(sanitizedLines, i, IMMUTABLE_OR_STABLE_REGEX)
            if (hasAnnotation) {
                annotatedDataClasses++
            } else {
                findings.add(
                    PerfFinding(
                        id = "${relativePath}:${i + 1}:MISSING_IMMUTABLE_ANNOTATION",
                        severity = PerfSeverity.P1_HIGH,
                        category = PerfCategory.COMPOSE_STABILITY,
                        ruleId = "MISSING_IMMUTABLE_ANNOTATION",
                        titleEn = "UI state class `$className` lacks @Immutable/@Stable",
                        titleOr = "`$className` କ୍ଲାସ୍‌ରେ @Immutable/@Stable ନାହିଁ",
                        detailEn = "Compose Compiler may treat `$className` as unstable if it contains lists or external types, triggering extra recompositions.",
                        detailOr = "@Immutable କିମ୍ବା @Stable ନ ଥିବାରୁ Compose ଏହି କ୍ଲାସ୍‌କୁ ଅସ୍ଥିର ଭାବି ବାରମ୍ବାର UI ରିକମ୍ପୋଜ୍ କରିପାରେ।",
                        fixHintEn = "Annotate `data class $className` with `@Immutable` (or `@Stable`) and ensure fields use immutable primitives or persistent collections.",
                        fixHintOr = "`data class $className` ଉପରେ `@Immutable` ଯୋଗ କରନ୍ତୁ।",
                        relativePath = relativePath,
                        lineNumber = i + 1,
                        codeSnippet = lines[i].trim()
                    )
                )
            }
        }

        // Check Rule P1-1: Public @Composable signatures accepting unstable List/Map/Set or ViewModel
        var idx = 0
        while (idx < lines.size) {
            val line = sanitizedLines[idx]
            if (COMPOSABLE_ANNOTATION_REGEX.containsMatchIn(line)) {
                // Find the upcoming fun declaration within next 4 non-empty lines
                var sigStart = idx
                var foundFun = false
                for (k in idx until minOf(lines.size, idx + 5)) {
                    if (FUN_SIGNATURE_REGEX.containsMatchIn(sanitizedLines[k])) {
                        sigStart = k
                        foundFun = true
                        break
                    }
                }
                if (foundFun) {
                    val sigTrim = sanitizedLines[sigStart].trimStart()
                    val isPrivate = sigTrim.startsWith("private ")
                    // Collect full parameter block `(...)`
                    val paramEnd = findClosingParenLine(sanitizedLines, sigStart)
                    if (!isPrivate && paramEnd >= sigStart) {
                        var flaggedThisSig = false
                        for (pLineIdx in sigStart..paramEnd) {
                            val pCode = sanitizedLines[pLineIdx]
                            if (pCode.contains("=") && pCode.trimStart().startsWith(")")) continue
                            // Only inspect parameter lines (containing `:`)
                            if (!pCode.contains(':')) continue
                            val hasRawCollection = UNSTABLE_COLLECTION_REGEX.containsMatchIn(pCode) &&
                                !pCode.contains("ImmutableList<") &&
                                !pCode.contains("ImmutableSet<") &&
                                !pCode.contains("ImmutableMap<") &&
                                !pCode.contains("PersistentList<")
                            val hasViewModelParam = VIEWMODEL_PARAM_REGEX.containsMatchIn(pCode)
                            if (hasRawCollection || hasViewModelParam) {
                                unstableCollectionParamSites++
                                if (!flaggedThisSig) {
                                    flaggedThisSig = true
                                    val issueKind = if (hasViewModelParam) "ViewModel" else "raw List/Map/Set"
                                    findings.add(
                                        PerfFinding(
                                            id = "${relativePath}:${pLineIdx + 1}:UNSTABLE_COMPOSABLE_COLLECTION_PARAM",
                                            severity = PerfSeverity.P1_HIGH,
                                            category = PerfCategory.COMPOSE_STABILITY,
                                            ruleId = "UNSTABLE_COMPOSABLE_COLLECTION_PARAM",
                                            titleEn = "Public @Composable takes unstable $issueKind parameter",
                                            titleOr = "@Composable ଫଙ୍କସନ୍‌ରେ ଅସ୍ଥିର $issueKind ପାରାମିଟର୍ ଅଛି",
                                            detailEn = "Passing raw collections or a ViewModel to a public composable defeats skippability when parent state changes.",
                                            detailOr = "ସିଧା List/Map କିମ୍ବା ViewModel ପଠାଇଲେ ଅନାବଶ୍ୟକ recomposition ବଢ଼ିଯାଏ।",
                                            fixHintEn = "Wrap collections in an `@Immutable` state holder or pass lambda callbacks instead of a ViewModel.",
                                            fixHintOr = "`@Immutable` ଷ୍ଟେଟ୍ କ୍ଲାସ୍ କିମ୍ବା କଲବ୍ୟାକ୍ ଲ୍ୟାମ୍ବଡା ପାସ୍ କରନ୍ତୁ।",
                                            relativePath = relativePath,
                                            lineNumber = pLineIdx + 1,
                                            codeSnippet = lines[pLineIdx].trim()
                                        )
                                    )
                                }
                            }
                        }
                    }
                    idx = (paramEnd + 1).coerceAtLeast(idx + 1)
                    continue
                }
            }
            idx++
        }

        // Line-by-line inspection for P0-1, P0-2, P0-3, P0-4, P1-2, P2-1
        var p0ScrollFlaggedForScope = false
        for (i in lines.indices) {
            val code = sanitizedLines[i]
            val ctx = contexts[i]
            if (code.isBlank()) continue

            // P0-1: ROOT_SCROLL_STATE_READ
            if (ctx.inComposableBody && code.contains("isScrollInProgress")) {
                val window = windowText(sanitizedLines, i - 2, i + 1)
                val guarded = window.contains("derivedStateOf") ||
                    window.contains("snapshotFlow") ||
                    ctx.inLaunchedEffect
                if (!guarded && !p0ScrollFlaggedForScope) {
                    p0ScrollFlaggedForScope = true
                    findings.add(
                        PerfFinding(
                            id = "${relativePath}:${i + 1}:ROOT_SCROLL_STATE_READ",
                            severity = PerfSeverity.P0_CRITICAL,
                            category = PerfCategory.SCROLL_RECOMPOSITION,
                            ruleId = "ROOT_SCROLL_STATE_READ",
                            titleEn = "Direct `isScrollInProgress` read inside @Composable body",
                            titleOr = "@Composable ଭିତରେ ସିଧାସଳଖ `isScrollInProgress` ପଢ଼ାଯାଉଛି",
                            detailEn = "Reading `isScrollInProgress` directly during composition recomposes the whole subtree on Frame-1 of every scroll.",
                            detailOr = "ସ୍କ୍ରୋଲ୍ ଆରମ୍ଭ ହେବା ମାତ୍ରେ ପୂରା UI ରିକମ୍ପୋଜ୍ ହୋଇ Frame-1 ଜାମ୍ ହୁଏ।",
                            fixHintEn = "Defer reads into `Modifier.graphicsLayer { }`, `snapshotFlow { state.isScrollInProgress }`, or `remember { derivedStateOf { ... } }`.",
                            fixHintOr = "`snapshotFlow` କିମ୍ବା `derivedStateOf` ଭିତରେ ପଢ଼ନ୍ତୁ।",
                            relativePath = relativePath,
                            lineNumber = i + 1,
                            codeSnippet = lines[i].trim()
                        )
                    )
                }
            }
            if (!ctx.inComposableBody) {
                p0ScrollFlaggedForScope = false
            }

            // P0-2: UNBOUNDED_VSYNC_LOOP
            if (ctx.inComposableBody && (code.contains("withFrameNanos") || Regex("""\bwhile\s*\(\s*true\s*\)""").containsMatchIn(code))) {
                val nearby = windowText(sanitizedLines, i - 2, i + 12)
                val hasThrottleOrPauseGuard = LOOP_PAUSE_GUARD_REGEX.containsMatchIn(nearby)
                if (!hasThrottleOrPauseGuard) {
                    findings.add(
                        PerfFinding(
                            id = "${relativePath}:${i + 1}:UNBOUNDED_VSYNC_LOOP",
                            severity = PerfSeverity.P0_CRITICAL,
                            category = PerfCategory.SCROLL_RECOMPOSITION,
                            ruleId = "UNBOUNDED_VSYNC_LOOP",
                            titleEn = "Unthrottled VSync / infinite animation loop",
                            titleOr = "ବିନା ବିରତିରେ ଚାଲୁଥିବା VSync / ଅନନ୍ତ ଆନିମେସନ୍ ଲୁପ୍",
                            detailEn = "Running `withFrameNanos` or `while (true)` without a scroll-pause or lifecycle guard wakes Choreographer at 60/120Hz continuously.",
                            detailOr = "ଏହି ଲୁପ୍ 60/120Hz ରେ ଲଗାତାର CPU ଓ GPU କୁ ବ୍ୟସ୍ତ ରଖି ଫୋନ୍ ଗରମ ଓ ସ୍କ୍ରୋଲ୍ ସ୍ଲୋ କରେ।",
                            fixHintEn = "Pause during scroll (`snapshotFlow { listState.isScrollInProgress }`) or scope animation work with `repeatOnLifecycle` / finite target.",
                            fixHintOr = "ସ୍କ୍ରୋଲ୍ ବେଳେ ଆନିମେସନ୍ ପଜ୍ କରନ୍ତୁ କିମ୍ବା throttle ଦିଅନ୍ତୁ।",
                            relativePath = relativePath,
                            lineNumber = i + 1,
                            codeSnippet = lines[i].trim()
                        )
                    )
                }
            }

            // P0-3: CANVAS_PER_FRAME_ALLOC
            if (ctx.inCanvasOrDraw && !ctx.inDrawWithCache && !code.contains("remember")) {
                if (PER_FRAME_ALLOC_REGEX.containsMatchIn(code)) {
                    findings.add(
                        PerfFinding(
                            id = "${relativePath}:${i + 1}:CANVAS_PER_FRAME_ALLOC",
                            severity = PerfSeverity.P0_CRITICAL,
                            category = PerfCategory.DRAW_GC_ALLOCATION,
                            ruleId = "CANVAS_PER_FRAME_ALLOC",
                            titleEn = "Per-frame Path/Brush/Paint allocation inside Canvas draw",
                            titleOr = "Canvas ଡ୍ର ଭିତରେ ପ୍ରତି ଫ୍ରେମ୍‌ରେ Path/Brush/Paint ତିଆରି ହେଉଛି",
                            detailEn = "Allocating `Path()`, `Brush.*Gradient(...)`, or `Paint()` inside `Canvas` triggers garbage collection pauses during scrolling and animations.",
                            detailOr = "ପ୍ରତି ଫ୍ରେମ୍‌ରେ ନୂଆ ଅବଜେକ୍ଟ ତିଆରି ହେଲେ GC କାରଣରୁ ସ୍କ୍ରୋଲ୍ ଅଟକିଯାଏ।",
                            fixHintEn = "Move `Path()`, `Brush.*Gradient`, and `Paint()` into `Modifier.drawWithCache { ... onDrawBehind { } }` or `remember { }`.",
                            fixHintOr = "`Modifier.drawWithCache { ... }` କିମ୍ବା `remember { }` ବ୍ୟବହାର କରନ୍ତୁ।",
                            relativePath = relativePath,
                            lineNumber = i + 1,
                            codeSnippet = lines[i].trim()
                        )
                    )
                }
            }

            // P0-4: MAIN_THREAD_HEAVY_REMEMBER
            if (ctx.inRememberBlock && !ctx.inLaunchedEffect) {
                val isHeavyCall = HEAVY_REMEMBER_CALL_REGEX.containsMatchIn(code)
                val isSyncLoop = SYNC_LOOP_REGEX.containsMatchIn(code) &&
                    !code.contains("0 until ") &&
                    !windowText(sanitizedLines, i, i + 1).contains(".coerceAtMost(")
                if (isHeavyCall || isSyncLoop) {
                    findings.add(
                        PerfFinding(
                            id = "${relativePath}:${i + 1}:MAIN_THREAD_HEAVY_REMEMBER",
                            severity = PerfSeverity.P0_CRITICAL,
                            category = PerfCategory.MAIN_THREAD_STARTUP,
                            ruleId = "MAIN_THREAD_HEAVY_REMEMBER",
                            titleEn = "Heavy work executed synchronously inside `remember { }`",
                            titleOr = "`remember { }` ଭିତରେ ମେନ୍ ଥ୍ରେଡ୍‌ରେ ଭାରୀ କାମ ଚାଲୁଛି",
                            detailEn = "Running `Bitmap.createBitmap`, `PathParser`, or synchronous loops inside `remember` blocks initial composition on the Main Thread.",
                            detailOr = "ଏହା ମେନ୍ UI ଥ୍ରେଡ୍‌କୁ ଅଟକାଇ ପ୍ରଥମ ସ୍କ୍ରିନ୍ ଖୋଲିବା ସମୟକୁ ବିଳମ୍ବ କରେ।",
                            fixHintEn = "Offload heavy bitmap/parsing work to `LaunchedEffect` with `Dispatchers.Default` and publish via `produceState` or State.",
                            fixHintOr = "`LaunchedEffect` ଓ `Dispatchers.Default` ରେ ବ୍ୟାକଗ୍ରାଉଣ୍ଡରେ ଚଲାନ୍ତୁ।",
                            relativePath = relativePath,
                            lineNumber = i + 1,
                            codeSnippet = lines[i].trim()
                        )
                    )
                }
            }

            // P1-2: INLINE_COLLECTION_IN_COMPOSABLE
            if (ctx.inComposableBody && !ctx.inRememberBlock && !ctx.inLaunchedEffect && !ctx.inDrawWithCache) {
                val hasInlineAlloc = INLINE_COLLECTION_REGEX.containsMatchIn(code) || INLINE_CHUNKED_REGEX.containsMatchIn(code)
                val isSimpleHelper = code.contains("remember") || code.contains("emptyList()")
                if (hasInlineAlloc && !isSimpleHelper) {
                    inlineListAllocationSites++
                    findings.add(
                        PerfFinding(
                            id = "${relativePath}:${i + 1}:INLINE_COLLECTION_IN_COMPOSABLE",
                            severity = PerfSeverity.P1_HIGH,
                            category = PerfCategory.COMPOSE_STABILITY,
                            ruleId = "INLINE_COLLECTION_IN_COMPOSABLE",
                            titleEn = "Inline `listOf` / `.chunked` allocation during composition",
                            titleOr = "@Composable ଭିତରେ ସିଧା `listOf` / `.chunked` ତିଆରି ହେଉଛି",
                            detailEn = "Allocating new lists directly inside a `@Composable` body creates fresh object identities on every recomposition.",
                            detailOr = "ପ୍ରତି ରିକମ୍ପୋଜିସନ୍‌ରେ ନୂଆ ଲିଷ୍ଟ ତିଆରି ହୋଇ ଅନାବଶ୍ୟକ ମେମୋରୀ ଓ ସ୍କିପିଂ ବାଧା ଦିଏ।",
                            fixHintEn = "Hoist static lists to `private val` / `companion object` or wrap dynamic expressions with `remember(...) { ... }`.",
                            fixHintOr = "ଏହାକୁ `remember(...) { ... }` କିମ୍ବା ସ୍ଥିର `val` ରେ ରଖନ୍ତୁ।",
                            relativePath = relativePath,
                            lineNumber = i + 1,
                            codeSnippet = lines[i].trim()
                        )
                    )
                }
            }

            // P2-1: UNBOUNDED_COIL_ASYNC_IMAGE
            if (ASYNC_IMAGE_REGEX.containsMatchIn(code)) {
                val callWindow = windowText(sanitizedLines, i, i + 8)
                val hasModelBuilder = callWindow.contains("ImageRequest.Builder")
                val hasSizeConstraint = callWindow.contains(".size(")
                if (!hasModelBuilder || !hasSizeConstraint) {
                    findings.add(
                        PerfFinding(
                            id = "${relativePath}:${i + 1}:UNBOUNDED_COIL_ASYNC_IMAGE",
                            severity = PerfSeverity.P2_MEDIUM,
                            category = PerfCategory.IMAGE_MEMORY,
                            ruleId = "UNBOUNDED_COIL_ASYNC_IMAGE",
                            titleEn = "Coil `AsyncImage` missing bounded `ImageRequest.Builder` `.size(...)`",
                            titleOr = "Coil `AsyncImage` ରେ `.size(...)` ମେମୋରୀ ସୀମା ନାହିଁ",
                            detailEn = "Loading images without `.size(...)` can decode full-resolution bitmaps into memory before downscaling.",
                            detailOr = "ଆକାର ସୀମା ନ ଦେଲେ ବଡ଼ ଫଟୋ ପୁରା ରେଜୋଲୁସନ୍‌ରେ ଡିକୋଡ୍ ହୋଇ ଅଧିକ RAM ଖାଇପାରେ।",
                            fixHintEn = "Wrap `model` in `ImageRequest.Builder(LocalContext.current).data(url).size(widthPx, heightPx).crossfade(true).build()`.",
                            fixHintOr = "`ImageRequest.Builder` ସହ `.size(...)` ଯୋଗ କରନ୍ତୁ।",
                            relativePath = relativePath,
                            lineNumber = i + 1,
                            codeSnippet = lines[i].trim()
                        )
                    )
                }
            }
        }

        // P2-2: MULTI_STATEFLOW_CASCADE in ViewModel files
        if (isViewModelFile) {
            detectMultiStateFlowCascades(relativePath, lines, sanitizedLines, findings)
        }

        return SingleFileScanResult(
            findings = findings,
            totalDataClasses = totalDataClasses,
            annotatedImmutableOrStable = annotatedDataClasses,
            unstableCollectionParamSites = unstableCollectionParamSites,
            inlineListAllocationSites = inlineListAllocationSites
        )
    }

    private fun detectMultiStateFlowCascades(
        relativePath: String,
        rawLines: List<String>,
        sanitizedLines: List<String>,
        outFindings: MutableList<PerfFinding>
    ) {
        val declaredFlows = LinkedHashSet<String>()
        for (line in sanitizedLines) {
            val m = MUTABLE_STATE_FLOW_DECL_REGEX.find(line)
            if (m != null) {
                declaredFlows.add(m.groupValues[1])
            }
        }
        if (declaredFlows.size < 3) return

        var i = 0
        while (i < sanitizedLines.size) {
            val line = sanitizedLines[i]
            if (FUN_SIGNATURE_REGEX.containsMatchIn(line) && !line.contains("@Composable")) {
                val fnStart = i
                val fnEnd = findBlockEndLine(sanitizedLines, fnStart)
                val updatedFlows = LinkedHashSet<String>()
                for (k in fnStart..fnEnd) {
                    STATE_FLOW_WRITE_REGEX.findAll(sanitizedLines[k]).forEach { m ->
                        val name = m.groupValues[1]
                        if (name in declaredFlows) updatedFlows.add(name)
                    }
                }
                if (updatedFlows.size >= 3) {
                    outFindings.add(
                        PerfFinding(
                            id = "${relativePath}:${fnStart + 1}:MULTI_STATEFLOW_CASCADE",
                            severity = PerfSeverity.P2_MEDIUM,
                            category = PerfCategory.SCROLL_RECOMPOSITION,
                            ruleId = "MULTI_STATEFLOW_CASCADE",
                            titleEn = "ViewModel function updates ${updatedFlows.size} separate MutableStateFlows",
                            titleOr = "ViewModel ଫଙ୍କସନ୍ ଏକାଥରକେ ${updatedFlows.size}ଟି ଅଲଗା StateFlow ଅପଡେଟ୍ କରୁଛି",
                            detailEn = "Sequentially updating ${updatedFlows.joinToString(", ")} can emit intermediate frames and trigger multiple recomposition passes.",
                            detailOr = "ଏକାଧିକ StateFlow ଅଲଗା ଅଲଗା ଅପଡେଟ୍ ହେଲେ UI ଏକାଧିକ ଥର ରିକମ୍ପୋଜ୍ ହୁଏ।",
                            fixHintEn = "Combine related fields into a single `@Immutable` `UiState` data class and update atomically via `_uiState.update { ... }`.",
                            fixHintOr = "ଏକ `@Immutable` `UiState` କ୍ଲାସ୍‌ରେ ମିଶାଇ `_uiState.update { ... }` କରନ୍ତୁ।",
                            relativePath = relativePath,
                            lineNumber = fnStart + 1,
                            codeSnippet = rawLines[fnStart].trim()
                        )
                    )
                }
                i = (fnEnd + 1).coerceAtLeast(i + 1)
                continue
            }
            i++
        }
    }

    private data class LineContext(
        val inComposableBody: Boolean,
        val inCanvasOrDraw: Boolean,
        val inDrawWithCache: Boolean,
        val inRememberBlock: Boolean,
        val inLaunchedEffect: Boolean
    )

    private fun computeLineContexts(rawLines: List<String>, sanitizedLines: List<String>): List<LineContext> {
        val result = ArrayList<LineContext>(rawLines.size)
        var braceDepth = 0
        var pendingComposable = false
        var composableStartDepth = -1
        var canvasDepth = -1
        var drawWithCacheDepth = -1
        var rememberDepth = -1
        var launchedEffectDepth = -1

        for (i in sanitizedLines.indices) {
            val code = sanitizedLines[i]
            if (COMPOSABLE_ANNOTATION_REGEX.containsMatchIn(code)) {
                pendingComposable = true
            }
            val openCount = code.count { it == '{' }
            val closeCount = code.count { it == '}' }

            if (pendingComposable && FUN_SIGNATURE_REGEX.containsMatchIn(code) && code.contains('{') && composableStartDepth < 0) {
                composableStartDepth = braceDepth + 1
                pendingComposable = false
            } else if (pendingComposable && openCount > 0 && composableStartDepth < 0 && !code.trimStart().startsWith("@")) {
                // Handle multi-line @Composable fun (...) {
                composableStartDepth = braceDepth + 1
                pendingComposable = false
            }

            if (canvasDepth < 0 && (CANVAS_OPEN_REGEX.containsMatchIn(code) || code.contains("drawBehind {") || code.contains("drawBehind{")) && openCount > 0) {
                canvasDepth = braceDepth + 1
            }
            if (drawWithCacheDepth < 0 && DRAW_WITH_CACHE_REGEX.containsMatchIn(code) && openCount > 0) {
                drawWithCacheDepth = braceDepth + 1
            }
            if (rememberDepth < 0 && REMEMBER_START_REGEX.containsMatchIn(code) && openCount > 0) {
                rememberDepth = braceDepth + 1
            }
            if (launchedEffectDepth < 0 && code.contains("LaunchedEffect") && openCount > 0) {
                launchedEffectDepth = braceDepth + 1
            }

            val ctx = LineContext(
                inComposableBody = composableStartDepth in 1..(braceDepth + openCount),
                inCanvasOrDraw = canvasDepth in 1..(braceDepth + openCount),
                inDrawWithCache = drawWithCacheDepth in 1..(braceDepth + openCount),
                inRememberBlock = rememberDepth in 1..(braceDepth + openCount),
                inLaunchedEffect = launchedEffectDepth in 1..(braceDepth + openCount)
            )
            result.add(ctx)

            braceDepth = (braceDepth + openCount - closeCount).coerceAtLeast(0)
            if (composableStartDepth > 0 && braceDepth < composableStartDepth) composableStartDepth = -1
            if (canvasDepth > 0 && braceDepth < canvasDepth) canvasDepth = -1
            if (drawWithCacheDepth > 0 && braceDepth < drawWithCacheDepth) drawWithCacheDepth = -1
            if (rememberDepth > 0 && braceDepth < rememberDepth) rememberDepth = -1
            if (launchedEffectDepth > 0 && braceDepth < launchedEffectDepth) launchedEffectDepth = -1
        }
        return result
    }

    private fun stripCommentsPreservingLines(lines: List<String>): List<String> {
        val out = ArrayList<String>(lines.size)
        var inBlockComment = false
        for (line in lines) {
            val sb = StringBuilder(line.length)
            var i = 0
            var inString = false
            while (i < line.length) {
                val c = line[i]
                val next = if (i + 1 < line.length) line[i + 1] else '\u0000'
                if (inBlockComment) {
                    if (c == '*' && next == '/') {
                        inBlockComment = false
                        i += 2
                    } else {
                        i++
                    }
                    continue
                }
                if (inString) {
                    sb.append(c)
                    if (c == '\\' && i + 1 < line.length) {
                        sb.append(line[i + 1])
                        i += 2
                        continue
                    }
                    if (c == '"') inString = false
                    i++
                    continue
                }
                if (c == '/' && next == '*') {
                    inBlockComment = true
                    i += 2
                    continue
                }
                if (c == '/' && next == '/') {
                    break
                }
                if (c == '"') {
                    inString = true
                }
                sb.append(c)
                i++
            }
            out.add(sb.toString())
        }
        return out
    }

    private fun hasPrecedingAnnotation(sanitizedLines: List<String>, lineIdx: Int, regex: Regex): Boolean {
        for (k in (lineIdx - 1) downTo maxOf(0, lineIdx - 4)) {
            val t = sanitizedLines[k].trim()
            if (t.isEmpty()) continue
            if (regex.containsMatchIn(t)) return true
            if (!t.startsWith("@")) break
        }
        return false
    }

    private fun findClosingParenLine(lines: List<String>, startLine: Int): Int {
        var depth = 0
        var sawParen = false
        for (i in startLine until minOf(lines.size, startLine + 25)) {
            for (ch in lines[i]) {
                if (ch == '(') {
                    depth++
                    sawParen = true
                } else if (ch == ')') {
                    depth--
                    if (sawParen && depth <= 0) return i
                }
            }
        }
        return startLine
    }

    private fun findBlockEndLine(lines: List<String>, startLine: Int): Int {
        var depth = 0
        var sawBrace = false
        for (i in startLine until minOf(lines.size, startLine + 200)) {
            for (ch in lines[i]) {
                if (ch == '{') {
                    depth++
                    sawBrace = true
                } else if (ch == '}') {
                    depth--
                    if (sawBrace && depth <= 0) return i
                }
            }
        }
        return minOf(lines.lastIndex, startLine + 40)
    }

    private fun windowText(lines: List<String>, startInclusive: Int, endInclusive: Int): String {
        val from = startInclusive.coerceAtLeast(0)
        val to = endInclusive.coerceAtMost(lines.lastIndex)
        if (from > to) return ""
        return lines.subList(from, to + 1).joinToString("\n")
    }

    private fun isUiStateOrModelFile(relativePath: String, content: String): Boolean {
        val lower = relativePath.lowercase()
        if (lower.contains("/ui/") || lower.contains("/state/") || lower.contains("/model/") ||
            lower.endsWith("screen.kt") || lower.endsWith("sheet.kt") || lower.endsWith("state.kt")
        ) {
            return true
        }
        return content.contains("@Composable") || content.contains("UiState")
    }

    private fun collectKotlinSourceFiles(workspaceDir: File): List<File> {
        val srcMainDir = File(workspaceDir, "app/src/main").takeIf { it.exists() && it.isDirectory }
            ?: File(workspaceDir, "src/main").takeIf { it.exists() && it.isDirectory }

        val allFiles = workspaceDir.walkTopDown()
            .onEnter { dir ->
                if (dir == workspaceDir) true
                else {
                    val name = dir.name
                    if (name in SKIP_DIRS) return@onEnter false
                    val relLower = "/" + dir.relativeTo(workspaceDir).path.replace('\\', '/').lowercase() + "/"
                    TEST_DIR_MARKERS.none { relLower.contains(it) }
                }
            }
            .filter { it.isFile && it.extension.equals("kt", ignoreCase = true) }
            .filter { file ->
                val relLower = "/" + file.relativeTo(workspaceDir).path.replace('\\', '/').lowercase()
                TEST_DIR_MARKERS.none { relLower.contains(it) }
            }
            .toList()

        return if (srcMainDir != null) {
            // Prefer src/main/ across modules (app/src/main or multi-module src/main), fallback to all non-test .kt
            val mainScoped = allFiles.filter { f ->
                val rel = "/" + f.relativeTo(workspaceDir).path.replace('\\', '/').lowercase()
                rel.contains("/src/main/")
            }
            mainScoped.ifEmpty { allFiles }.sortedBy { it.relativeTo(workspaceDir).path }
        } else {
            allFiles.sortedBy { it.relativeTo(workspaceDir).path }
        }
    }
}
