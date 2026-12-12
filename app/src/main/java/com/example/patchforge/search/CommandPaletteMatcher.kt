package com.example.patchforge.search

import androidx.compose.runtime.Immutable

enum class IdeCommandId {
    BUILD_RELEASE_AAB,
    BUILD_DEBUG_APK,
    OPEN_AI_PATCHER,
    OPEN_XML_PREVIEW,
    OPEN_RELEASE_HELPER,
    OPEN_ICON_GENERATOR,
    OPEN_FEATURE_STORE,
    OPEN_PROJECT_WIZARD,
    OPEN_PRO_BUILD_DASHBOARD,
    OPEN_PLUGIN_MANAGER,
    OPEN_RUNNING_PROCESSES,
    OPEN_LOGCAT,
    OPEN_FILE_ACTIONS,
    OPEN_PROJECT_SEARCH,
    OPEN_SELECTION_TOOLS,
    SAVE_ACTIVE_FILE,
    EXPORT_PROJECT_ZIP,
    OPEN_AUTOPILOT_HUB,
    OPEN_WORKFLOW_PACKS,
    OPEN_STEP_BY_STEP_GUIDE,
    OPEN_SVG_STUDIO,
    OPEN_SPLASH_STUDIO,
    OPEN_BUILD_FEATURES
}

@Immutable
data class IdePaletteCommand(
    val id: IdeCommandId,
    val title: String,
    val subtitle: String,
    val keywords: String
)

@Immutable
data class FilePaletteEntry(
    val relativePath: String,
    val fileName: String,
    val directoryPath: String,
    val isRecent: Boolean,
    val score: Int
)

/**
 * Deterministic fuzzy matcher powering PatchForge's Unified Quick-Open File & `>` Command Palette.
 */
object CommandPaletteMatcher {

    val allCommands: List<IdePaletteCommand> = listOf(
        IdePaletteCommand(
            id = IdeCommandId.BUILD_RELEASE_AAB,
            title = "Build Release .aab (Play Store Bundle)",
            subtitle = "Open Pro Build Dashboard configured for Release .aab",
            keywords = "aab bundle release play store build ci"
        ),
        IdePaletteCommand(
            id = IdeCommandId.BUILD_DEBUG_APK,
            title = "Build Debug .apk",
            subtitle = "Compile & install debug APK via Local or GitHub CI",
            keywords = "apk debug build run install"
        ),
        IdePaletteCommand(
            id = IdeCommandId.OPEN_AI_PATCHER,
            title = "AI Multi-File Patcher (C++17)",
            subtitle = "Paste AI code blocks or diffs for 6-layer atomic patching",
            keywords = "ai patch diff find replace chunk"
        ),
        IdePaletteCommand(
            id = IdeCommandId.OPEN_XML_PREVIEW,
            title = "XML Live Layout Preview",
            subtitle = "Render active res/layout/*.xml in responsive device frames",
            keywords = "xml layout preview blueprint phone tablet"
        ),
        IdePaletteCommand(
            id = IdeCommandId.OPEN_RELEASE_HELPER,
            title = "Gradle Release Helper & Keystore",
            subtitle = "Bump versionCode/versionName and verify Play guardrails",
            keywords = "release version bump keystore signing"
        ),
        IdePaletteCommand(
            id = IdeCommandId.OPEN_ICON_GENERATOR,
            title = "App Icon Generator (5 Densities)",
            subtitle = "Generate adaptive mipmap icons from any image",
            keywords = "icon launcher adaptive mipmap png"
        ),
        IdePaletteCommand(
            id = IdeCommandId.OPEN_FEATURE_STORE,
            title = "Hybrid Feature & Snippet Store",
            subtitle = "Inject Room, Retrofit, Coil, permissions, or code snippets",
            keywords = "store dependency permission snippet maven room retrofit"
        ),
        IdePaletteCommand(
            id = IdeCommandId.OPEN_PROJECT_WIZARD,
            title = "New Project Wizard (Offline Compose)",
            subtitle = "Scaffold a new Kotlin + Jetpack Compose M3 project",
            keywords = "new project wizard template compose"
        ),
        IdePaletteCommand(
            id = IdeCommandId.OPEN_PRO_BUILD_DASHBOARD,
            title = "Pro Build Dashboard & History",
            subtitle = "Live Step X/Y CI progress, local ARM64 build, and history",
            keywords = "dashboard build history github actions"
        ),
        IdePaletteCommand(
            id = IdeCommandId.OPEN_PLUGIN_MANAGER,
            title = "Toolchains & GitHub PAT Setup",
            subtitle = "Manage ARM64 NDK/SDK/JDK .tar.xz toolchains & encrypted PAT",
            keywords = "plugin toolchain ndk jdk sdk pat github"
        ),
        IdePaletteCommand(
            id = IdeCommandId.OPEN_RUNNING_PROCESSES,
            title = "Running Processes & Memory Monitor",
            subtitle = "Inspect active build jobs, JVM/native heap, and stop tasks",
            keywords = "process memory heap kill stop monitor"
        ),
        IdePaletteCommand(
            id = IdeCommandId.OPEN_LOGCAT,
            title = "Live Logcat & Crash Viewer",
            subtitle = "Stream app logs with severity filters & stacktrace jump",
            keywords = "logcat crash stacktrace logs debug"
        ),
        IdePaletteCommand(
            id = IdeCommandId.OPEN_FILE_ACTIONS,
            title = "File & Tab Power Sheet",
            subtitle = "Read-Only lock, Pin Tab, Format Code, LF/CRLF, Color Picker",
            keywords = "file tab pin readonly format color crlf lf"
        ),
        IdePaletteCommand(
            id = IdeCommandId.OPEN_PROJECT_SEARCH,
            title = "Search in Files (Project-Wide)",
            subtitle = "Find & Replace across workspace with regex & globs",
            keywords = "search find replace grep files"
        ),
        IdePaletteCommand(
            id = IdeCommandId.OPEN_SELECTION_TOOLS,
            title = "Goto Line & Split-into-Parts",
            subtitle = "Jump to line number or split long files for AI review",
            keywords = "goto line split select copy"
        ),
        IdePaletteCommand(
            id = IdeCommandId.SAVE_ACTIVE_FILE,
            title = "Save Active File",
            subtitle = "Write active editor buffer atomically to disk",
            keywords = "save write file"
        ),
        IdePaletteCommand(
            id = IdeCommandId.EXPORT_PROJECT_ZIP,
            title = "Export Workspace as ZIP",
            subtitle = "Package full patched project to a shareable ZIP archive",
            keywords = "export zip backup share"
        ),
        IdePaletteCommand(
            id = IdeCommandId.OPEN_AUTOPILOT_HUB,
            title = "⚡ 1-Click Autopilot Hub",
            subtitle = "Import & Play Audit, 1-Click AI Patch, Test APK, and Play Store .aab",
            keywords = "autopilot one click audit play store aab apk manual"
        ),
        IdePaletteCommand(
            id = IdeCommandId.OPEN_WORKFLOW_PACKS,
            title = "Custom Workflow Packs (GitHub CDN / ZIP)",
            subtitle = "Load verified .zip CI workflow packs with SHA-256 & Zip-Slip safety",
            keywords = "workflow pack cdn zip custom github actions ci"
        ),
        IdePaletteCommand(
            id = IdeCommandId.OPEN_STEP_BY_STEP_GUIDE,
            title = "Bilingual Step-by-Step Guide (ଓଡ଼ିଆ / EN)",
            subtitle = "Open beginner-friendly Odia & English interactive help",
            keywords = "guide help odia english beginner tutorial"
        ),
        IdePaletteCommand(
            id = IdeCommandId.OPEN_SVG_STUDIO,
            title = "🎨 SVG Studio & Vector Converter",
            subtitle = "Inspect/edit local .svg tags and convert 1-click to Android Vector Drawable",
            keywords = "svg vector drawable studio xml icon path circle rect"
        ),
        IdePaletteCommand(
            id = IdeCommandId.OPEN_SPLASH_STUDIO,
            title = "✨ Splash Studio (Android 12+)",
            subtitle = "Design Light/Dark Launch Screen + safe installSplashScreen() setup",
            keywords = "splash screen launch theme android 12 animation logo"
        ),
        IdePaletteCommand(
            id = IdeCommandId.OPEN_BUILD_FEATURES,
            title = "⚙️ App & Build Features (Gradle)",
            subtitle = "Configure applicationId, namespace, Java 11/17/21, ViewBinding, MultiDex & R8",
            keywords = "build features gradle applicationid namespace viewbinding databinding multidex r8 java"
        )
    )

    fun isCommandMode(rawQuery: String): Boolean = rawQuery.trimStart().startsWith(">")

    fun matchCommands(rawQuery: String): List<IdePaletteCommand> {
        val clean = rawQuery.trimStart().removePrefix(">").trim()
        if (clean.isEmpty()) return allCommands
        val scored = allCommands.mapNotNull { cmd ->
            val titleScore = fuzzyScore(clean, cmd.title)
            val kwScore = fuzzyScore(clean, cmd.keywords)
            val subScore = fuzzyScore(clean, cmd.subtitle)
            val best = maxOf(
                if (titleScore > 0) titleScore + 40 else 0,
                kwScore,
                if (subScore > 0) subScore / 2 else 0
            )
            if (best > 0) cmd to best else null
        }
        return scored.sortedByDescending { it.second }.map { it.first }
    }

    fun matchFiles(
        rawQuery: String,
        allRelativePaths: List<String>,
        recentPaths: List<String>,
        limit: Int = 50
    ): List<FilePaletteEntry> {
        val query = rawQuery.trim()
        val recentRank = recentPaths.withIndex().associate { (idx, p) -> p to (recentPaths.size - idx) }

        val entries = allRelativePaths.mapNotNull { path ->
            val fileName = path.substringAfterLast('/')
            val dir = path.substringBeforeLast('/', "")
            val recBoost = (recentRank[path] ?: 0) * 60
            val isRecent = recentRank.containsKey(path)

            if (query.isEmpty()) {
                val baseScore = if (isRecent) 1000 + recBoost else 100
                FilePaletteEntry(path, fileName, dir, isRecent, baseScore)
            } else {
                val nameScore = fuzzyScore(query, fileName)
                val pathScore = fuzzyScore(query, path)
                val best = maxOf(
                    if (nameScore > 0) nameScore + 80 else 0,
                    pathScore
                )
                if (best > 0) {
                    FilePaletteEntry(path, fileName, dir, isRecent, best + recBoost)
                } else null
            }
        }

        return entries
            .sortedWith(
                compareByDescending<FilePaletteEntry> { it.score }
                    .thenBy { it.fileName.length }
                    .thenBy { it.relativePath.lowercase() }
            )
            .take(limit)
    }

    /**
     * Subsequence fuzzy scorer prioritizing exact matches, prefix matches, word-boundary hits,
     * and contiguous character runs. Returns 0 when query is not a subsequence of target.
     */
    internal fun fuzzyScore(query: String, target: String): Int {
        if (query.isEmpty()) return 1
        val q = query.lowercase()
        val t = target.lowercase()
        if (t == q) return 500
        if (t.startsWith(q)) return 380 - (t.length - q.length).coerceAtMost(80)
        val substrIdx = t.indexOf(q)
        if (substrIdx >= 0) {
            val boundaryBonus = if (substrIdx == 0 || t[substrIdx - 1] in listOf('/', '_', '.', '-', ' ')) 60 else 0
            return 240 + boundaryBonus - substrIdx.coerceAtMost(60)
        }

        var qi = 0
        var score = 0
        var consecutive = 0
        for (ti in t.indices) {
            if (qi < q.length && t[ti] == q[qi]) {
                consecutive++
                score += 12 + consecutive * 6
                if (ti == 0 || t[ti - 1] in listOf('/', '_', '.', '-', ' ') || target[ti].isUpperCase()) {
                    score += 18
                }
                qi++
            } else {
                consecutive = 0
            }
        }
        return if (qi == q.length) score.coerceAtLeast(1) else 0
    }
}
