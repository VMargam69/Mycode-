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
    OPEN_BUILD_FEATURES,
    GITHUB_OPEN_WORKSPACE,
    GITHUB_OPEN_REPOSITORY,
    GITHUB_OPEN_GIST,
    GITHUB_DELETE_GIST,
    GITHUB_DELETE_GIST_FILE,
    GITHUB_ACCOUNT,
    GITHUB_CLEAR_CACHE,
    OPEN_PLUGIN_STORE,
    IMPORT_PLUGIN_ZIP,
    OPEN_WELCOME_TAB,
    OPEN_TERMINAL,
    NEW_TERMINAL,
    OPEN_BREADCRUMB_BROWSER,
    CHANGE_LANGUAGE_MODE,
    PREVIEW_HTML,
    PREVIEW_MARKDOWN,
    EXPAND_EMMET,
    RENAME_TAG,
    CUSTOMIZE_QUICK_BAR,
    LSP_SETTINGS,
    OPEN_REMOTE_SERVER,
    SETUP_ALPINE_LINUX,
    FORMAT_WITH_PLUGIN,
    PREVIEW_COMPOSE_WIREFRAME,
    OPEN_GUIDED_TEST_APK,
    OPEN_TOOLS_HUB,
    OPEN_THEME_STUDIO,
    OPEN_SETTINGS_HUB,
    BACKUP_SETTINGS_JSON,
    RESTORE_SETTINGS_JSON,
    GITHUB_SYNC_PANEL,
    GITHUB_PUSH_CHANGES,
    GITHUB_CHECK_SYNC_STATUS,
    PERFORMANCE_AUDIT,
    RUN_OFFLINE_PERF_SCAN,
    COMPOSE_STABILITY_AUDIT
}

@Immutable
data class DynamicPluginCommand(
    val pluginId: String,
    val title: String,
    val subtitle: String,
    val keywords: String
)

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
        ),
        IdePaletteCommand(
            id = IdeCommandId.GITHUB_OPEN_WORKSPACE,
            title = "GitHub",
            subtitle = "Open GitHub Live Workspace (Repositories, Gists & Account)",
            keywords = "github live workspace plugin remote oauth device flow"
        ),
        IdePaletteCommand(
            id = IdeCommandId.GITHUB_OPEN_REPOSITORY,
            title = "Open repository",
            subtitle = "Browse GitHub repositories, branches & edit files directly without cloning",
            keywords = "github open repository repo branch remote edit commit"
        ),
        IdePaletteCommand(
            id = IdeCommandId.GITHUB_OPEN_GIST,
            title = "Open gist",
            subtitle = "List, view, create, or edit GitHub Gists directly in Sora Editor",
            keywords = "github open gist snippet remote edit"
        ),
        IdePaletteCommand(
            id = IdeCommandId.GITHUB_DELETE_GIST,
            title = "Delete gist",
            subtitle = "Choose a GitHub Gist to permanently delete (confirmation required)",
            keywords = "github delete gist remove"
        ),
        IdePaletteCommand(
            id = IdeCommandId.GITHUB_DELETE_GIST_FILE,
            title = "Delete gist file",
            subtitle = "Remove a single file inside a GitHub Gist (confirmation required)",
            keywords = "github delete gist file remove"
        ),
        IdePaletteCommand(
            id = IdeCommandId.GITHUB_ACCOUNT,
            title = "GitHub account",
            subtitle = "Sign in (Device Flow / PAT), reconnect, switch account, or sign out",
            keywords = "github account oauth login pat reconnect sign out settings"
        ),
        IdePaletteCommand(
            id = IdeCommandId.GITHUB_CLEAR_CACHE,
            title = "Clear GitHub cache",
            subtitle = "Clear cached GitHub repositories, branches, directories & Gist listings",
            keywords = "github clear cache refresh sync"
        ),
        IdePaletteCommand(
            id = IdeCommandId.OPEN_PLUGIN_STORE,
            title = "Plugins",
            subtitle = "Open External Plugin Store (Themes, Web Tools, Snippets, Grammars)",
            keywords = "plugins store external acode theme snippet grammar web tool"
        ),
        IdePaletteCommand(
            id = IdeCommandId.IMPORT_PLUGIN_ZIP,
            title = "Import Plugin ZIP",
            subtitle = "Install an offline external plugin from a local .zip archive",
            keywords = "import plugin zip offline local install"
        ),
        IdePaletteCommand(
            id = IdeCommandId.OPEN_WELCOME_TAB,
            title = "Welcome",
            subtitle = "Open the PatchForge Welcome & Recent Files start tab",
            keywords = "welcome start home recent files configure learn"
        ),
        IdePaletteCommand(
            id = IdeCommandId.OPEN_TERMINAL,
            title = "Terminal",
            subtitle = "Focus or open an interactive shell Terminal tab in active workspace",
            keywords = "terminal shell sh bash console command line cli"
        ),
        IdePaletteCommand(
            id = IdeCommandId.NEW_TERMINAL,
            title = "New Terminal",
            subtitle = "Open an additional interactive Terminal tab (Terminal 1, Terminal 2…)",
            keywords = "new terminal shell tab split bash sh"
        ),
        IdePaletteCommand(
            id = IdeCommandId.OPEN_BREADCRUMB_BROWSER,
            title = "Open File Browser (Breadcrumbs)",
            subtitle = "Navigate workspace folders with clickable breadcrumbs & SAF shortcut",
            keywords = "file browser open folder breadcrumbs explorer saf"
        ),
        IdePaletteCommand(
            id = IdeCommandId.CHANGE_LANGUAGE_MODE,
            title = "Change Language Mode",
            subtitle = "Switch syntax highlighting mode (built-in or installed language pack)",
            keywords = "change language mode syntax grammar yaml python rust kotlin auto"
        ),
        IdePaletteCommand(
            id = IdeCommandId.PREVIEW_HTML,
            title = "Preview HTML",
            subtitle = "Render active .html/.htm file in sandboxed Live Preview with JS Console",
            keywords = "preview html web live browser css js console device frame"
        ),
        IdePaletteCommand(
            id = IdeCommandId.PREVIEW_MARKDOWN,
            title = "Preview Markdown",
            subtitle = "Render active .md/.markdown file with XSS-safe Dark/Light reader",
            keywords = "preview markdown md readme docs render"
        ),
        IdePaletteCommand(
            id = IdeCommandId.EXPAND_EMMET,
            title = "Expand Emmet",
            subtitle = "Expand Emmet abbreviation at cursor (e.g. !, ul>li*3, div.card)",
            keywords = "emmet expand html xml jsx snippet abbreviation"
        ),
        IdePaletteCommand(
            id = IdeCommandId.RENAME_TAG,
            title = "Rename Tag",
            subtitle = "Atomically rename paired opening & closing XML/HTML tags at cursor",
            keywords = "rename tag auto pair xml html edit"
        ),
        IdePaletteCommand(
            id = IdeCommandId.CUSTOMIZE_QUICK_BAR,
            title = "Customize Quick Bar",
            subtitle = "Add, remove, reorder Quick Symbol Bar keys or pick language presets",
            keywords = "customize quick bar symbol keys preset keyboard"
        ),
        IdePaletteCommand(
            id = IdeCommandId.LSP_SETTINGS,
            title = "LSP Settings",
            subtitle = "Configure opt-in LSP 3.17 TCP/Stdio server for diagnostics, hover & completions",
            keywords = "lsp language server json rpc diagnostics hover completion tcp stdio"
        ),
        IdePaletteCommand(
            id = IdeCommandId.OPEN_REMOTE_SERVER,
            title = "Remote FTP / SFTP",
            subtitle = "Connect to FTP, FTPS, or SFTP servers & edit remote files directly in Sora Editor",
            keywords = "remote ftp ftps sftp ssh server upload browse vps"
        ),
        IdePaletteCommand(
            id = IdeCommandId.SETUP_ALPINE_LINUX,
            title = "Setup Alpine Linux",
            subtitle = "1-tap on-demand ARM64 alpine-minirootfs (~3.5 MB) with apk add in Terminal",
            keywords = "alpine linux proot apk terminal shell rootfs nodejs python git"
        ),
        IdePaletteCommand(
            id = IdeCommandId.FORMAT_WITH_PLUGIN,
            title = "Format with Plugin",
            subtitle = "Run an enabled Acode-compat formatter plugin on the active editor file",
            keywords = "format formatter acode plugin prettier beautify code"
        ),
        IdePaletteCommand(
            id = IdeCommandId.PREVIEW_COMPOSE_WIREFRAME,
            title = "Preview Compose Wireframe",
            subtitle = "Offline static wireframe layout preview for active @Composable .kt file",
            keywords = "preview compose wireframe kotlin ui layout offline phone tablet"
        ),
        IdePaletteCommand(
            id = IdeCommandId.OPEN_GUIDED_TEST_APK,
            title = "Guided 1-Click Test APK",
            subtitle = "4-step beginner wizard: GitHub Login -> Private Repo -> Live Build -> Install APK",
            keywords = "guided 1 click test apk wizard build install github actions beginner"
        ),
        IdePaletteCommand(
            id = IdeCommandId.OPEN_TOOLS_HUB,
            title = "Tools Hub",
            subtitle = "Searchable 5-category hub for AI, Build, Preview, Cloud/Plugins & System tools",
            keywords = "tools hub menu beginner all features search"
        ),
        IdePaletteCommand(
            id = IdeCommandId.OPEN_THEME_STUDIO,
            title = "Theme Studio",
            subtitle = "Customize App, Editor & Terminal palettes independently with live preview",
            keywords = "theme studio dark light amoled dracula nord gruvbox one dark colors"
        ),
        IdePaletteCommand(
            id = IdeCommandId.OPEN_SETTINGS_HUB,
            title = "Settings Hub",
            subtitle = "Categorized Appearance, Editor, Terminal, Guides & settings.json backup",
            keywords = "settings preferences autosave font tab size cursor"
        ),
        IdePaletteCommand(
            id = IdeCommandId.BACKUP_SETTINGS_JSON,
            title = "Backup Settings",
            subtitle = "Export safe non-secret IDE settings to settings.json via Android SAF",
            keywords = "backup export settings json preferences"
        ),
        IdePaletteCommand(
            id = IdeCommandId.RESTORE_SETTINGS_JSON,
            title = "Restore Settings",
            subtitle = "Import and validate IDE settings from a settings.json backup file",
            keywords = "restore import settings json preferences"
        ),
        IdePaletteCommand(
            id = IdeCommandId.GITHUB_SYNC_PANEL,
            title = "GitHub Sync & Push",
            subtitle = "Open AI Studio-style GitHub Sync panel with visual diff & 1-click atomic push",
            keywords = "github sync push pull diff atomic commit branch repository"
        ),
        IdePaletteCommand(
            id = IdeCommandId.GITHUB_PUSH_CHANGES,
            title = "Push Changes to GitHub",
            subtitle = "Review changed files, inspect red/green diff, and push 1 atomic commit to GitHub",
            keywords = "push changes github commit atomic upload sync"
        ),
        IdePaletteCommand(
            id = IdeCommandId.GITHUB_CHECK_SYNC_STATUS,
            title = "Check GitHub Sync Status",
            subtitle = "Compare local workspace Git Blob SHA-1 hashes against remote GitHub branch",
            keywords = "check github sync status pull diff sha compare"
        ),
        IdePaletteCommand(
            id = IdeCommandId.PERFORMANCE_AUDIT,
            title = "Performance Audit",
            subtitle = "Inspect offline P0/P1/P2 bottlenecks, Compose stability & real benchmark metrics",
            keywords = "performance audit diagnostic p0 p1 p2 compose stability benchmark metrics"
        ),
        IdePaletteCommand(
            id = IdeCommandId.RUN_OFFLINE_PERF_SCAN,
            title = "Run Offline Performance Scan",
            subtitle = "Scan src/main Kotlin sources for scroll hitches, Canvas GC & @Immutable gaps",
            keywords = "run offline performance scan audit inspector kotlin"
        ),
        IdePaletteCommand(
            id = IdeCommandId.COMPOSE_STABILITY_AUDIT,
            title = "Compose Stability Audit",
            subtitle = "Check @Immutable coverage, unstable collection params & compiler stability metrics",
            keywords = "compose stability audit immutable classes composables skippable"
        )
    )

    fun buildDynamicPluginCommands(
        enabledWebTools: List<com.example.patchforge.extplugins.InstalledExternalPlugin>
    ): List<DynamicPluginCommand> {
        return enabledWebTools
            .filter {
                it.enabled && (
                    it.pluginType == com.example.patchforge.extplugins.ExternalPluginType.WEB_TOOL ||
                        it.pluginType == com.example.patchforge.extplugins.ExternalPluginType.ACODE_COMPAT
                    )
            }
            .map { plugin ->
                val isAcode = plugin.pluginType == com.example.patchforge.extplugins.ExternalPluginType.ACODE_COMPAT
                DynamicPluginCommand(
                    pluginId = plugin.id,
                    title = if (isAcode) "Acode Plugin: ${plugin.manifest.name}" else "Plugin: ${plugin.manifest.name}",
                    subtitle = plugin.manifest.description.ifBlank {
                        if (isAcode) {
                            "Launch Acode Compat (Beta) v${plugin.manifest.version} (${plugin.id})"
                        } else {
                            "Launch sandboxed Web Tool v${plugin.manifest.version} (${plugin.id})"
                        }
                    },
                    keywords = "plugin tool web acode formatter ${plugin.id} ${plugin.manifest.name} ${plugin.manifest.author}"
                )
            }
    }

    fun matchDynamicPluginCommands(
        rawQuery: String,
        enabledWebTools: List<com.example.patchforge.extplugins.InstalledExternalPlugin>
    ): List<DynamicPluginCommand> {
        val dynamic = buildDynamicPluginCommands(enabledWebTools)
        val clean = rawQuery.trimStart().removePrefix(">").trim()
        if (clean.isEmpty()) return dynamic
        return dynamic.mapNotNull { cmd ->
            val titleScore = fuzzyScore(clean, cmd.title)
            val kwScore = fuzzyScore(clean, cmd.keywords)
            val subScore = fuzzyScore(clean, cmd.subtitle)
            val best = maxOf(
                if (titleScore > 0) titleScore + 40 else 0,
                kwScore,
                if (subScore > 0) subScore / 2 else 0
            )
            if (best > 0) cmd to best else null
        }.sortedByDescending { it.second }.map { it.first }
    }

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
