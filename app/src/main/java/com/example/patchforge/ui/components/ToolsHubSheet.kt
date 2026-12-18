package com.example.patchforge.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.patchforge.guide.GuideLanguage
import com.example.patchforge.guide.StepByStepGuideCatalog
import com.example.patchforge.ui.i18n.IdeStrKey
import com.example.patchforge.ui.i18n.IdeUiStrings

enum class ToolsHubActionId {
    // 1. AI & Smart Editing
    AI_PATCHER,
    COMMAND_PALETTE,
    SPLIT_SELECT_PARTS,
    QUICK_SYMBOL_CUSTOMIZER,
    FORMAT_CODE_PRO,
    SNIPPETS_PRO,
    CODEMAP_OUTLINE,
    PYTHON_PRO_RUNNER,
    LSP_SETTINGS,
    // 2. Build & Run
    GUIDED_TEST_APK,
    AUTOPILOT_HUB,
    PRO_BUILD_DASHBOARD,
    DIRECT_OFFLINE_BUILD,
    OFFLINE_BUILDS_VAULT,
    BUILD_CONSOLE,
    BUILD_PLUGINS,
    NEW_PROJECT_WIZARD,
    LIVE_LOGCAT,
    PERFORMANCE_AUDIT,
    RELEASE_HELPER,
    PLAY_STORE_GUIDE,
    BUILD_FEATURES,
    // 3. Live Preview & Design
    SMART_PREVIEW,
    LOCALHOST_SERVER,
    SVG_STUDIO,
    APP_ICON_GENERATOR,
    SPLASH_STUDIO,
    // 4. Cloud, Remote & Plugins
    GITHUB_MANAGER_PRO,
    GITHUB_SYNC_PUSH,
    GITHUB_LIVE_WORKSPACE,
    REMOTE_FTP_SFTP,
    PLUGIN_STORE,
    WORKFLOW_PACKS,
    FEATURE_STORE,
    // 5. Terminal & System
    TERMINAL_ALPINE,
    FILE_BROWSER,
    RUNNING_PROCESSES,
    APP_LOCK_SECURITY,
    THEME_STUDIO,
    SETTINGS_HUB,
    STEP_BY_STEP_GUIDES
}

data class ToolsHubItem(
    val id: ToolsHubActionId,
    @param:DrawableRes val badgeResId: Int,
    val titleEn: String,
    val titleOdia: String,
    val subtitleEn: String,
    val subtitleOdia: String,
    val keywords: String
)

data class ToolsHubCategory(
    val key: IdeStrKey,
    val shortLabelEn: String,
    val shortLabelOdia: String,
    @param:DrawableRes val headerBadgeResId: Int,
    val accentColor: Color,
    val items: List<ToolsHubItem>
)

/**
 * Pure-Kotlin catalog & filter helper for Tools Hub Pro (reused by unit tests).
 */
object ToolsHubCatalog {
    fun buildCategories(guideCount: Int = StepByStepGuideCatalog.allGuides().size): List<ToolsHubCategory> = listOf(
        ToolsHubCategory(
            key = IdeStrKey.TOOLS_CAT_AI,
            shortLabelEn = "Editor & AI",
            shortLabelOdia = "ଏଡିଟର୍ ଓ AI",
            headerBadgeResId = R.drawable.ic_tool_ai_editor,
            accentColor = Color(0xFF38BDF8),
            items = listOf(
                ToolsHubItem(
                    id = ToolsHubActionId.AI_PATCHER,
                    badgeResId = R.drawable.ic_tool_ai_editor,
                    titleEn = "AI Patcher (Full-Page)",
                    titleOdia = "AI ପ୍ୟାଚର୍ (ଫୁଲ୍-ପେଜ୍)",
                    subtitleEn = "Paste Gemini/ChatGPT code diffs & apply safely with 1-tap Undo",
                    subtitleOdia = "Gemini କୋଡ୍ ପେଷ୍ଟ କରି ୧-ଟ୍ୟାପ୍‌ରେ ସୁରକ୍ଷିତ ଭାବେ Apply କରନ୍ତୁ",
                    keywords = "ai patch diff gemini chatgpt code apply undo"
                ),
                ToolsHubItem(
                    id = ToolsHubActionId.COMMAND_PALETTE,
                    badgeResId = R.drawable.ic_tool_ai_editor,
                    titleEn = "Command Palette & Quick Open",
                    titleOdia = "କମାଣ୍ଡ୍ ପ୍ୟାଲେଟ୍ ଓ କ୍ୱିକ୍ ଓପନ୍",
                    subtitleEn = "Jump to any file or run any IDE command instantly",
                    subtitleOdia = "ଯେକୌଣସି ଫାଇଲ୍ କିମ୍ବା କମାଣ୍ଡ୍ ତୁରନ୍ତ ଖୋଜନ୍ତୁ",
                    keywords = "command palette search quick open jump"
                ),
                ToolsHubItem(
                    id = ToolsHubActionId.SPLIT_SELECT_PARTS,
                    badgeResId = R.drawable.ic_tool_ai_editor,
                    titleEn = "Split / Select Parts & Goto Line",
                    titleOdia = "ଫାଇଲ୍ ଭାଗ କରନ୍ତୁ ଓ ଲାଇନ୍‌କୁ ଯାଆନ୍ତୁ",
                    subtitleEn = "Split long files into clean parts or jump to any line",
                    subtitleOdia = "ବଡ଼ ଫାଇଲ୍‌କୁ ଭାଗ ଭାଗ କରି କପି କରନ୍ତୁ କିମ୍ବା ଲାଇନ୍‌କୁ ଯାଆନ୍ତୁ",
                    keywords = "split select parts goto line copy range"
                ),
                ToolsHubItem(
                    id = ToolsHubActionId.QUICK_SYMBOL_CUSTOMIZER,
                    badgeResId = R.drawable.ic_tool_ai_editor,
                    titleEn = "Quick Symbol Bar Customizer",
                    titleOdia = "କ୍ୱିକ୍ ସିମ୍ବଲ୍ ବାର୍ କଷ୍ଟମାଇଜର୍",
                    subtitleEn = "Add, remove, or reorder coding shortcut keys above keyboard",
                    subtitleOdia = "କିବୋର୍ଡ୍ ଉପର ଶର୍ଟକଟ୍ ଚିହ୍ନଗୁଡ଼ିକୁ ନିଜ ଇଚ୍ଛାରେ ସଜାନ୍ତୁ",
                    keywords = "quick bar symbol keyboard shortcut keys"
                ),
                ToolsHubItem(
                    id = ToolsHubActionId.FORMAT_CODE_PRO,
                    badgeResId = R.drawable.ic_plugin_formatter,
                    titleEn = IdeStrKey.PRO_FORMATTER_TITLE.en,
                    titleOdia = IdeStrKey.PRO_FORMATTER_TITLE.odia,
                    subtitleEn = IdeStrKey.PRO_FORMATTER_SUB.en,
                    subtitleOdia = IdeStrKey.PRO_FORMATTER_SUB.odia,
                    keywords = "format code prettier beautify indent json xml html kotlin java cpp python"
                ),
                ToolsHubItem(
                    id = ToolsHubActionId.SNIPPETS_PRO,
                    badgeResId = R.drawable.ic_plugin_snippets,
                    titleEn = IdeStrKey.PRO_SNIPPETS_TITLE.en,
                    titleOdia = IdeStrKey.PRO_SNIPPETS_TITLE.odia,
                    subtitleEn = IdeStrKey.PRO_SNIPPETS_SUB.en,
                    subtitleOdia = IdeStrKey.PRO_SNIPPETS_SUB.odia,
                    keywords = "snippets pro template compose cpp python web gradle insert"
                ),
                ToolsHubItem(
                    id = ToolsHubActionId.CODEMAP_OUTLINE,
                    badgeResId = R.drawable.ic_plugin_codemap,
                    titleEn = IdeStrKey.PRO_CODEMAP_TITLE.en,
                    titleOdia = IdeStrKey.PRO_CODEMAP_TITLE.odia,
                    subtitleEn = "Jump to any class, function, composable, or HTML ID",
                    subtitleOdia = "କ୍ଲାସ୍, ଫଙ୍କ୍‌ସନ୍ ବା HTML ID କୁ ୧-ଟ୍ୟାପ୍ ଜମ୍ପ୍",
                    keywords = "codemap outline symbols classes functions jump navigation breadcrumbs"
                ),
                ToolsHubItem(
                    id = ToolsHubActionId.PYTHON_PRO_RUNNER,
                    badgeResId = R.drawable.ic_plugin_python,
                    titleEn = IdeStrKey.PRO_PYTHON_TITLE.en,
                    titleOdia = IdeStrKey.PRO_PYTHON_TITLE.odia,
                    subtitleEn = IdeStrKey.PRO_PYTHON_SUB.en,
                    subtitleOdia = IdeStrKey.PRO_PYTHON_SUB.odia,
                    keywords = "python pyodide run script repl matplotlib pillow micropip"
                ),
                ToolsHubItem(
                    id = ToolsHubActionId.LSP_SETTINGS,
                    badgeResId = R.drawable.ic_plugin_errorlens,
                    titleEn = "LSP Code Intelligence",
                    titleOdia = "LSP କୋଡ୍ ଇଣ୍ଟେଲିଜେନ୍ସ",
                    subtitleEn = "Optional language server for live errors, hover & completions",
                    subtitleOdia = "LSP ସର୍ଭର୍ ଯୋଡ଼ି ଲାଇଭ୍ ଏରର୍ ଓ କୋଡ୍ ସଜେସନ୍ ପାଆନ୍ତୁ",
                    keywords = "lsp language server diagnostics hover autocomplete"
                )
            )
        ),
        ToolsHubCategory(
            key = IdeStrKey.TOOLS_CAT_BUILD,
            shortLabelEn = "Build & Play Store",
            shortLabelOdia = "ବିଲ୍ଡ୍ ଓ Play Store",
            headerBadgeResId = R.drawable.ic_tool_build_play,
            accentColor = Color(0xFF10B981),
            items = listOf(
                ToolsHubItem(
                    id = ToolsHubActionId.GUIDED_TEST_APK,
                    badgeResId = R.drawable.ic_tool_build_play,
                    titleEn = "1-Click Test APK Wizard (4 Steps)",
                    titleOdia = "୧-କ୍ଲିକ୍ ଟେଷ୍ଟ APK ୱିଜାର୍ଡ (୪ ଷ୍ଟେପ୍)",
                    subtitleEn = "Guided GitHub build & install APK directly on your phone",
                    subtitleOdia = "୪ଟି ସହଜ ଷ୍ଟେପ୍‌ରେ Test APK ତିଆରି କରି ଫୋନ୍‌ରେ ଚଲାନ୍ତୁ",
                    keywords = "1 click test apk wizard guided build install"
                ),
                ToolsHubItem(
                    id = ToolsHubActionId.AUTOPILOT_HUB,
                    badgeResId = R.drawable.ic_tool_build_play,
                    titleEn = "Autopilot Hub",
                    titleOdia = "ଅଟୋପାଇଲଟ୍ ହବ୍",
                    subtitleEn = "Import, Play Store Audit, AI Patch, Test APK & Release .aab",
                    subtitleOdia = "ସମସ୍ତ କାମ ଗୋଟିଏ ସ୍କ୍ରିନ୍‌ରେ — Audit, Patch ଓ Build",
                    keywords = "autopilot hub audit apk aab play store"
                ),
                ToolsHubItem(
                    id = ToolsHubActionId.PRO_BUILD_DASHBOARD,
                    badgeResId = R.drawable.ic_tool_build_play,
                    titleEn = "Pro Build Dashboard",
                    titleOdia = "ପ୍ରୋ ବିଲ୍ଡ୍ ଡ୍ୟାସବୋର୍ଡ",
                    subtitleEn = "Live GitHub Actions progress, Local ARM64 builds & history",
                    subtitleOdia = "ଲାଇଭ୍ ବିଲ୍ଡ୍ ପ୍ରୋଗ୍ରେସ୍, Local ARM64 ଓ ପୁରୁଣା ହିଷ୍ଟ୍ରି ଦେଖନ୍ତୁ",
                    keywords = "pro build dashboard github actions local arm64 history"
                ),
                ToolsHubItem(
                    id = ToolsHubActionId.DIRECT_OFFLINE_BUILD,
                    badgeResId = R.drawable.ic_tool_build_play,
                    titleEn = "Direct Offline APK & Play Store .aab (No Gradle)",
                    titleOdia = "ସିଧା ଅଫଲାଇନ୍ APK ଓ Play Store .aab (Gradle ବିନା)",
                    subtitleEn = "Fast Gradle-less AAPT2 + D8 + bundletool offline builder",
                    subtitleOdia = "Gradle ବିନା ସିଧା AAPT2, D8 ଓ bundletool ରେ ଅଫଲାଇନ୍ ବିଲ୍ଡ",
                    keywords = "direct offline build no gradle apk aab play store bundletool aapt2 d8 jarsigner"
                ),
                ToolsHubItem(
                    id = ToolsHubActionId.OFFLINE_BUILDS_VAULT,
                    badgeResId = R.drawable.ic_tool_build_play,
                    titleEn = IdeStrKey.MENU_OFFLINE_BUILDS_VAULT.en,
                    titleOdia = IdeStrKey.MENU_OFFLINE_BUILDS_VAULT.odia,
                    subtitleEn = "Saved offline APKs/AABs, 1-tap GitHub Releases download & install",
                    subtitleOdia = "ସେଭ୍ ଥିବା APK/AAB ଦେଖନ୍ତୁ, GitHub ରୁ ଡାଉନଲୋଡ୍ ଓ ଇନ୍‌ଷ୍ଟଲ୍ କରନ୍ତୁ",
                    keywords = "offline builds vault apk aab download github release install share"
                ),
                ToolsHubItem(
                    id = ToolsHubActionId.LIVE_LOGCAT,
                    badgeResId = R.drawable.ic_plugin_errorlens,
                    titleEn = "Live Logcat & Crash Viewer",
                    titleOdia = "ଲାଇଭ୍ Logcat ଓ କ୍ରାସ୍ ଭ୍ୟୁୟର୍",
                    subtitleEn = "Watch real-time app logs and tap stacktraces to jump to code",
                    subtitleOdia = "ଆପ୍ କ୍ରାସ୍ ଓ ଲାଇଭ୍ ଲଗ୍ ଦେଖି ସିଧା କୋଡ୍ ଲାଇନ୍‌କୁ ଯାଆନ୍ତୁ",
                    keywords = "logcat crash logs debug stacktrace"
                ),
                ToolsHubItem(
                    id = ToolsHubActionId.PERFORMANCE_AUDIT,
                    badgeResId = R.drawable.ic_tool_build_play,
                    titleEn = IdeStrKey.MENU_PERFORMANCE_AUDIT.en,
                    titleOdia = IdeStrKey.MENU_PERFORMANCE_AUDIT.odia,
                    subtitleEn = "Offline P0/P1/P2 bottleneck audit, Compose stability & benchmark metrics",
                    subtitleOdia = "ସ୍କ୍ରୋଲ୍ ଜାମ୍, Canvas GC, Compose ସ୍ଥିରତା ଓ ବେଞ୍ଚମାର୍କ ଅଡିଟ୍",
                    keywords = "performance audit compose stability p0 p1 p2 benchmark metrics gc scroll"
                ),
                ToolsHubItem(
                    id = ToolsHubActionId.RELEASE_HELPER,
                    badgeResId = R.drawable.ic_tool_build_play,
                    titleEn = "Play Store Release Audit",
                    titleOdia = "Play Store ରିଲିଜ୍ ଅଡିଟ୍",
                    subtitleEn = "Bump versionCode, verify 16 KB & keystore signing guardrails",
                    subtitleOdia = "versionCode ବଢ଼ାନ୍ତୁ ଓ Play Store ନିୟମ ଯାଞ୍ଚ କରନ୍ତୁ",
                    keywords = "release helper play store audit version keystore signing"
                ),
                ToolsHubItem(
                    id = ToolsHubActionId.PLAY_STORE_GUIDE,
                    badgeResId = R.drawable.ic_tool_build_play,
                    titleEn = IdeStrKey.PLAY_GUIDE_TOOLS_TITLE.en,
                    titleOdia = IdeStrKey.PLAY_GUIDE_TOOLS_TITLE.odia,
                    subtitleEn = IdeStrKey.PLAY_GUIDE_TOOLS_SUB.en,
                    subtitleOdia = IdeStrKey.PLAY_GUIDE_TOOLS_SUB.odia,
                    keywords = "play store guide aab apk compliance 5 point checklist publishing troubleshooting odia"
                ),
                ToolsHubItem(
                    id = ToolsHubActionId.BUILD_CONSOLE,
                    badgeResId = R.drawable.ic_tool_terminal_sys,
                    titleEn = IdeStrKey.MENU_BUILD_CONSOLE.en,
                    titleOdia = IdeStrKey.MENU_BUILD_CONSOLE.odia,
                    subtitleEn = "Inspect live build output, compiler logs & error jumps",
                    subtitleOdia = "ଲାଇଭ୍ ବିଲ୍ଡ୍ ଆଉଟପୁଟ୍, କମ୍ପାଇଲର୍ ଲଗ୍ ଓ ତ୍ରୁଟି ଦେଖନ୍ତୁ",
                    keywords = "build console output compiler logs errors gradle"
                ),
                ToolsHubItem(
                    id = ToolsHubActionId.BUILD_PLUGINS,
                    badgeResId = R.drawable.ic_tool_github_cloud,
                    titleEn = IdeStrKey.MENU_PLUGINS.en,
                    titleOdia = IdeStrKey.MENU_PLUGINS.odia,
                    subtitleEn = "Manage GitHub Actions, Android CI & build helper plugins",
                    subtitleOdia = "GitHub Actions ଓ ବିଲ୍ଡ୍ ପ୍ଲଗିନ୍ସ ପରିଚାଳନା କରନ୍ତୁ",
                    keywords = "build plugins github actions ci manager"
                ),
                ToolsHubItem(
                    id = ToolsHubActionId.NEW_PROJECT_WIZARD,
                    badgeResId = R.drawable.ic_tool_build_play,
                    titleEn = IdeStrKey.MENU_PROJECT_WIZARD.en,
                    titleOdia = IdeStrKey.MENU_PROJECT_WIZARD.odia,
                    subtitleEn = "Create a fresh Compose, XML, Web, or Kotlin project template",
                    subtitleOdia = "ନୂଆ Compose, XML, Web କିମ୍ବା Kotlin ପ୍ରୋଜେକ୍ଟ ତିଆରି କରନ୍ତୁ",
                    keywords = "new project wizard create template compose android web"
                ),
                ToolsHubItem(
                    id = ToolsHubActionId.BUILD_FEATURES,
                    badgeResId = R.drawable.ic_tool_build_play,
                    titleEn = "Build & App Features",
                    titleOdia = "ବିଲ୍ଡ୍ ଓ ଆପ୍ ଫିଚର୍ସ",
                    subtitleEn = "Edit applicationId, Java 11/17/21, ViewBinding, MultiDex & R8",
                    subtitleOdia = "Package ID, Java ଭର୍ସନ୍, ViewBinding ଓ R8 ସେଟିଂସ୍ ବଦଳାନ୍ତୁ",
                    keywords = "build features gradle applicationid namespace java r8"
                )
            )
        ),
        ToolsHubCategory(
            key = IdeStrKey.TOOLS_CAT_PREVIEW,
            shortLabelEn = "Preview & Design",
            shortLabelOdia = "ପ୍ରିଭ୍ୟୁ ଓ ଡିଜାଇନ୍",
            headerBadgeResId = R.drawable.ic_tool_preview_design,
            accentColor = Color(0xFFF59E0B),
            items = listOf(
                ToolsHubItem(
                    id = ToolsHubActionId.SMART_PREVIEW,
                    badgeResId = R.drawable.ic_tool_preview_design,
                    titleEn = "Smart Preview (Compose / XML / HTML / MD)",
                    titleOdia = "ସ୍ମାର୍ଟ ପ୍ରିଭ୍ୟୁ (Compose / XML / HTML / MD)",
                    subtitleEn = "Auto-detects active file for offline wireframe or live web preview",
                    subtitleOdia = "Compose, XML, HTML କିମ୍ବା Markdown ଫାଇଲ୍‌ର ତୁରନ୍ତ ପ୍ରିଭ୍ୟୁ ଦେଖନ୍ତୁ",
                    keywords = "preview compose wireframe xml html markdown live"
                ),
                ToolsHubItem(
                    id = ToolsHubActionId.LOCALHOST_SERVER,
                    badgeResId = R.drawable.ic_plugin_localhost,
                    titleEn = IdeStrKey.PRO_LOCALHOST_TITLE.en,
                    titleOdia = IdeStrKey.PRO_LOCALHOST_TITLE.odia,
                    subtitleEn = IdeStrKey.PRO_LOCALHOST_SUB.en,
                    subtitleOdia = IdeStrKey.PRO_LOCALHOST_SUB.odia,
                    keywords = "localhost server 127.0.0.1 preview html css js wasm loopback"
                ),
                ToolsHubItem(
                    id = ToolsHubActionId.SVG_STUDIO,
                    badgeResId = R.drawable.ic_tool_preview_design,
                    titleEn = "SVG Studio & Vector Converter",
                    titleOdia = "SVG ଷ୍ଟୁଡିଓ ଓ ଭେକ୍ଟର୍ କନଭର୍ଟର୍",
                    subtitleEn = "Inspect .svg files & convert 1-click to Android Vector Drawable",
                    subtitleOdia = "SVG ଫାଇଲ୍ ଦେଖନ୍ତୁ ଓ Android Vector XML ରେ ବଦଳାନ୍ତୁ",
                    keywords = "svg studio vector drawable xml icon"
                ),
                ToolsHubItem(
                    id = ToolsHubActionId.APP_ICON_GENERATOR,
                    badgeResId = R.drawable.ic_plugin_material_icons,
                    titleEn = "Local App Icon Generator",
                    titleOdia = "ଆପ୍ ଆଇକନ୍ ଜେନେରେଟର୍",
                    subtitleEn = "Generate adaptive mipmap icons for all 5 densities offline",
                    subtitleOdia = "ଯେକୌଣସି ଫଟୋରୁ ସବୁ ସାଇଜ୍‌ର ଆପ୍ ଆଇକନ୍ ତିଆରି କରନ୍ତୁ",
                    keywords = "app icon generator launcher adaptive mipmap png"
                ),
                ToolsHubItem(
                    id = ToolsHubActionId.SPLASH_STUDIO,
                    badgeResId = R.drawable.ic_tool_preview_design,
                    titleEn = "Android 12+ Splash Studio",
                    titleOdia = "Android 12+ ସ୍ପ୍ଲାସ୍ ଷ୍ଟୁଡିଓ",
                    subtitleEn = "Design Light/Dark launch screen with safe SplashScreen setup",
                    subtitleOdia = "ଆପ୍ ଖୋଲିବା ବେଳର ସୁନ୍ଦର Splash ସ୍କ୍ରିନ୍ ଡିଜାଇନ୍ କରନ୍ତୁ",
                    keywords = "splash studio launch screen android 12 logo"
                )
            )
        ),
        ToolsHubCategory(
            key = IdeStrKey.TOOLS_CAT_CLOUD,
            shortLabelEn = "GitHub & Plugins",
            shortLabelOdia = "GitHub ଓ ପ୍ଲଗିନ୍",
            headerBadgeResId = R.drawable.ic_tool_github_cloud,
            accentColor = Color(0xFFA78BFA),
            items = listOf(
                ToolsHubItem(
                    id = ToolsHubActionId.GITHUB_MANAGER_PRO,
                    badgeResId = R.drawable.ic_plugin_github_manager,
                    titleEn = IdeStrKey.PRO_GHMGR_TITLE.en,
                    titleOdia = IdeStrKey.PRO_GHMGR_TITLE.odia,
                    subtitleEn = IdeStrKey.PRO_GHMGR_SUB.en,
                    subtitleOdia = IdeStrKey.PRO_GHMGR_SUB.odia,
                    keywords = "github manager pro branch crud quick commit pinned repo gist conflict"
                ),
                ToolsHubItem(
                    id = ToolsHubActionId.GITHUB_SYNC_PUSH,
                    badgeResId = R.drawable.ic_tool_github_cloud,
                    titleEn = "GitHub Sync & Push (Visual Diff)",
                    titleOdia = "GitHub ସିଙ୍କ୍ ଓ ପୁସ୍ (ଭିଜୁଆଲ୍ ଡିଫ୍)",
                    subtitleEn = "Check sync status, inspect red/green diffs & push 1 atomic commit",
                    subtitleOdia = "ପରିବର୍ତ୍ତନ ଦେଖନ୍ତୁ, ଲାଲ୍/ସବୁଜ ଡିଫ୍ ଯାଞ୍ଚ କରି ୧-କ୍ଲିକ୍‌ରେ ପୁସ୍ କରନ୍ତୁ",
                    keywords = "github sync push pull diff atomic commit branch disconnect"
                ),
                ToolsHubItem(
                    id = ToolsHubActionId.GITHUB_LIVE_WORKSPACE,
                    badgeResId = R.drawable.ic_plugin_github_manager,
                    titleEn = "GitHub Live Workspace & Gists",
                    titleOdia = "GitHub ଲାଇଭ୍ ୱାର୍କସ୍ପେସ୍ ଓ Gists",
                    subtitleEn = "Edit GitHub repo files & Gists directly without cloning",
                    subtitleOdia = "GitHub ରିପୋ ଓ Gist ଫାଇଲ୍ ସିଧା ଏଡିଟ୍ ଓ କମିଟ୍ କରନ୍ତୁ",
                    keywords = "github live workspace repo branch gist commit"
                ),
                ToolsHubItem(
                    id = ToolsHubActionId.REMOTE_FTP_SFTP,
                    badgeResId = R.drawable.ic_tool_github_cloud,
                    titleEn = "Remote FTP / FTPS / SFTP Explorer",
                    titleOdia = "ରିମୋଟ୍ FTP / FTPS / SFTP",
                    subtitleEn = "Connect to remote servers & edit files with encrypted credentials",
                    subtitleOdia = "FTP କିମ୍ବା SFTP ସର୍ଭର୍ ସହ ଯୋଡ଼ି ଫାଇଲ୍ ଏଡିଟ୍ କରନ୍ତୁ",
                    keywords = "remote ftp ftps sftp ssh server vps"
                ),
                ToolsHubItem(
                    id = ToolsHubActionId.PLUGIN_STORE,
                    badgeResId = R.drawable.ic_plugin_material_icons,
                    titleEn = "Plugin Store & Acode Compat",
                    titleOdia = "ପ୍ଲଗିନ୍ ଷ୍ଟୋର୍ ଓ Acode ସପୋର୍ଟ",
                    subtitleEn = "Install zero-bloat themes, web tools, snippets & Acode plugins",
                    subtitleOdia = "ନୂଆ ଥିମ୍, ସ୍ନିପେଟ୍ ଓ Acode ପ୍ଲଗିନ୍ ଇନ୍‌ଷ୍ଟଲ୍ କରନ୍ତୁ",
                    keywords = "plugin store acode compat theme web tool snippet"
                ),
                ToolsHubItem(
                    id = ToolsHubActionId.WORKFLOW_PACKS,
                    badgeResId = R.drawable.ic_tool_github_cloud,
                    titleEn = "Custom Workflow Packs",
                    titleOdia = "କଷ୍ଟମ୍ ୱାର୍କଫ୍ଲୋ ପ୍ୟାକ୍",
                    subtitleEn = "Import verified CI workflow .zip packs from CDN or local storage",
                    subtitleOdia = "କଷ୍ଟମ୍ GitHub CI ୱାର୍କଫ୍ଲୋ ପ୍ୟାକ୍ ଲୋଡ୍ କରନ୍ତୁ",
                    keywords = "workflow pack ci github actions zip"
                ),
                ToolsHubItem(
                    id = ToolsHubActionId.FEATURE_STORE,
                    badgeResId = R.drawable.ic_tool_github_cloud,
                    titleEn = "Feature & Dependency Store",
                    titleOdia = "ଫିଚର୍ ଓ ଡିପେଣ୍ଡେନ୍ସି ଷ୍ଟୋର୍",
                    subtitleEn = "Add Room, Retrofit, Coil, permissions & ready-to-use snippets",
                    subtitleOdia = "Room, Retrofit ଓ ଦରକାରୀ Permissions ୧-ଟ୍ୟାପ୍‌ରେ ଯୋଡ଼ନ୍ତୁ",
                    keywords = "feature store maven room retrofit coil permissions snippet"
                )
            )
        ),
        ToolsHubCategory(
            key = IdeStrKey.TOOLS_CAT_SYSTEM,
            shortLabelEn = "Terminal & System",
            shortLabelOdia = "ଟର୍ମିନାଲ୍ ଓ ସିଷ୍ଟମ୍",
            headerBadgeResId = R.drawable.ic_tool_terminal_sys,
            accentColor = Color(0xFF2DD4BF),
            items = listOf(
                ToolsHubItem(
                    id = ToolsHubActionId.TERMINAL_ALPINE,
                    badgeResId = R.drawable.ic_tool_terminal_sys,
                    titleEn = "Multi-Tab Terminal & Alpine Linux",
                    titleOdia = "ଟର୍ମିନାଲ୍ ଓ Alpine Linux",
                    subtitleEn = "Run shell commands or 1-tap on-demand Alpine Linux with apk",
                    subtitleOdia = "ଟର୍ମିନାଲ୍ ଖୋଲନ୍ତୁ କିମ୍ବା ୧-ଟ୍ୟାପ୍ Alpine Linux ଚଲାନ୍ତୁ",
                    keywords = "terminal shell bash alpine linux proot apk"
                ),
                ToolsHubItem(
                    id = ToolsHubActionId.FILE_BROWSER,
                    badgeResId = R.drawable.ic_plugin_breadcrumbs,
                    titleEn = IdeStrKey.MENU_FILE_BROWSER.en,
                    titleOdia = IdeStrKey.MENU_FILE_BROWSER.odia,
                    subtitleEn = "Navigate project folders with breadcrumb path bar & file tools",
                    subtitleOdia = "ବ୍ରେଡକ୍ରମ୍ବ ପାଥ୍ ବାର୍ ସହ ପ୍ରୋଜେକ୍ଟ ଫୋଲ୍ଡର୍ ଓ ଫାଇଲ୍ ଦେଖନ୍ତୁ",
                    keywords = "file browser breadcrumb folder explorer workspace"
                ),
                ToolsHubItem(
                    id = ToolsHubActionId.RUNNING_PROCESSES,
                    badgeResId = R.drawable.ic_tool_terminal_sys,
                    titleEn = "Running Processes & Memory",
                    titleOdia = "ଚାଲୁଥିବା ପ୍ରୋସେସ୍ ଓ ମେମୋରୀ",
                    subtitleEn = "Inspect JVM/Native heap usage and stop background tasks",
                    subtitleOdia = "ଚାଲୁଥିବା ଟାସ୍କ୍ ଓ ମେମୋରୀ ବ୍ୟବହାର ଦେଖନ୍ତୁ",
                    keywords = "running processes memory heap monitor stop"
                ),
                ToolsHubItem(
                    id = ToolsHubActionId.APP_LOCK_SECURITY,
                    badgeResId = R.drawable.ic_tool_terminal_sys,
                    titleEn = "Account & App Lock Security",
                    titleOdia = "ଆକାଉଣ୍ଟ ଓ ଆପ୍ ଲକ୍ ସୁରକ୍ଷା",
                    subtitleEn = "Manage GitHub login and optional PIN / Biometric IDE lock",
                    subtitleOdia = "GitHub ଲଗଇନ୍ ଓ PIN/ଫିଙ୍ଗରପ୍ରିଣ୍ଟ ଆପ୍ ଲକ୍ ସେଟ୍ କରନ୍ତୁ",
                    keywords = "app lock pin biometric security github account"
                ),
                ToolsHubItem(
                    id = ToolsHubActionId.THEME_STUDIO,
                    badgeResId = R.drawable.ic_tool_preview_design,
                    titleEn = "Theme Studio (App • Editor • Terminal)",
                    titleOdia = "ଥିମ୍ ଷ୍ଟୁଡିଓ (ଆପ୍ • ଏଡିଟର୍ • ଟର୍ମିନାଲ୍)",
                    subtitleEn = "7 curated palettes with live preview & 1-tap Sync All",
                    subtitleOdia = "App, Editor ଓ Terminal ର ରଙ୍ଗ ଅଲଗା ଅଲଗା ବଦଳାନ୍ତୁ",
                    keywords = "theme studio dark light amoled dracula nord gruvbox colors"
                ),
                ToolsHubItem(
                    id = ToolsHubActionId.SETTINGS_HUB,
                    badgeResId = R.drawable.ic_tool_terminal_sys,
                    titleEn = "Settings Hub & settings.json Backup",
                    titleOdia = "ସେଟିଂସ୍ ହବ୍ ଓ settings.json ବ୍ୟାକଅପ୍",
                    subtitleEn = "Autosave, font size, tab size, cursor style & JSON backup",
                    subtitleOdia = "ଅଟୋସେଭ୍, ଫଣ୍ଟ ସାଇଜ୍ ଓ settings.json ବ୍ୟାକଅପ୍ କରନ୍ତୁ",
                    keywords = "settings hub preferences autosave backup restore json"
                ),
                ToolsHubItem(
                    id = ToolsHubActionId.STEP_BY_STEP_GUIDES,
                    badgeResId = R.drawable.ic_plugin_codemap,
                    titleEn = "Step-by-Step Guides (ଓଡ଼ିଆ / EN)",
                    titleOdia = "ଷ୍ଟେପ୍-ବାଇ-ଷ୍ଟେପ୍ ଗାଇଡ୍ (ଓଡ଼ିଆ / EN)",
                    subtitleEn = "$guideCount interactive beginner tutorials covering every IDE screen",
                    subtitleOdia = "ସବୁ ସ୍କ୍ରିନ୍ ପାଇଁ $guideCount ଟି ସହଜ ଓଡ଼ିଆ ଓ ଇଂରାଜୀ ଗାଇଡ୍ ପଢ଼ନ୍ତୁ",
                    keywords = "help guide odia english tutorial beginner"
                )
            )
        )
    )

    fun filterCategories(
        categories: List<ToolsHubCategory>,
        selectedCategoryKey: IdeStrKey?,
        query: String
    ): List<ToolsHubCategory> {
        val scoped = if (selectedCategoryKey == null) {
            categories
        } else {
            categories.filter { it.key == selectedCategoryKey }
        }
        val clean = query.trim().lowercase()
        if (clean.isEmpty()) return scoped
        return scoped.mapNotNull { cat ->
            val matched = cat.items.filter { item ->
                item.titleEn.lowercase().contains(clean) ||
                    item.titleOdia.lowercase().contains(clean) ||
                    item.subtitleEn.lowercase().contains(clean) ||
                    item.subtitleOdia.lowercase().contains(clean) ||
                    item.keywords.contains(clean)
            }
            if (matched.isEmpty()) null else cat.copy(items = matched)
        }
    }
}

/**
 * Stage 26 Tools Hub Pro:
 * - Multi-color vector icon badges on every category & tool card
 * - Category Filter Chip Row with item count badges (bilingual Odia / English)
 * - Compact Pinned / Recent quick-access strip (max 5 items, persisted via DataStore)
 * - Dynamic guide count from StepByStepGuideCatalog.allGuides().size
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolsHubSheet(
    guideLanguage: GuideLanguage,
    onDismiss: () -> Unit,
    onSelectAction: (ToolsHubActionId) -> Unit,
    onOpenGuide: () -> Unit,
    pinnedToolIds: List<String> = emptyList(),
    recentToolIds: List<String> = emptyList(),
    onTogglePinTool: (ToolsHubActionId) -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var filterQuery by remember { mutableStateOf("") }
    var selectedCategoryKey by remember { mutableStateOf<IdeStrKey?>(null) }

    val guideCount = remember { StepByStepGuideCatalog.allGuides().size }
    val categories = remember(guideCount) { ToolsHubCatalog.buildCategories(guideCount) }
    val allItemsById = remember(categories) {
        categories.flatMap { it.items }.associateBy { it.id.name }
    }
    val totalCount = remember(categories) { categories.sumOf { it.items.size } }

    val quickAccessItems = remember(pinnedToolIds, recentToolIds, allItemsById) {
        val merged = (pinnedToolIds + recentToolIds).distinct().take(5)
        merged.mapNotNull { allItemsById[it] }
    }

    val filteredCategories = remember(categories, selectedCategoryKey, filterQuery) {
        ToolsHubCatalog.filterCategories(categories, selectedCategoryKey, filterQuery)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp)
                .testTag("tools_hub_sheet"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = IdeUiStrings.text(IdeStrKey.TOOLS_HUB_TITLE, guideLanguage),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = IdeUiStrings.text(IdeStrKey.TOOLS_HUB_SUBTITLE, guideLanguage),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                GuideHelpIconButton(
                    onClick = onOpenGuide,
                    testTag = "tools_hub_guide_button"
                )
            }

            OutlinedTextField(
                value = filterQuery,
                onValueChange = { filterQuery = it },
                placeholder = {
                    Text(
                        text = IdeUiStrings.text(IdeStrKey.TOOLS_SEARCH_PLACEHOLDER, guideLanguage),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                },
                trailingIcon = {
                    if (filterQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { filterQuery = "" },
                            modifier = Modifier.testTag("tools_hub_clear_search")
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = IdeUiStrings.text(IdeStrKey.CLEAR, guideLanguage),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tools_hub_search_input")
            )

            // Category Filter Chip Row with bilingual labels + item count badges
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .testTag("tools_hub_filter_chips"),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = selectedCategoryKey == null,
                    onClick = { selectedCategoryKey = null },
                    label = {
                        Text(
                            text = "${IdeUiStrings.text(IdeStrKey.TOOLS_FILTER_ALL, guideLanguage)} ($totalCount)",
                            fontSize = 11.sp
                        )
                    },
                    modifier = Modifier.testTag("tools_chip_ALL")
                )
                categories.forEach { cat ->
                    val label = if (guideLanguage == GuideLanguage.ODIA) cat.shortLabelOdia else cat.shortLabelEn
                    FilterChip(
                        selected = selectedCategoryKey == cat.key,
                        onClick = {
                            selectedCategoryKey = if (selectedCategoryKey == cat.key) null else cat.key
                        },
                        leadingIcon = {
                            Icon(
                                painter = painterResource(cat.headerBadgeResId),
                                contentDescription = null,
                                tint = Color.Unspecified,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("$label (${cat.items.size})", fontSize = 11.sp) },
                        modifier = Modifier.testTag("tools_chip_${cat.key.name}")
                    )
                }
            }

            // Compact Pinned / Recent Quick-Access Strip
            if (filterQuery.isBlank() && quickAccessItems.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = IdeUiStrings.text(IdeStrKey.TOOLS_PINNED_RECENT_TITLE, guideLanguage),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .testTag("tools_hub_pinned_strip"),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        quickAccessItems.forEach { tool ->
                            val isPinned = tool.id.name in pinnedToolIds
                            val chipTitle = if (guideLanguage == GuideLanguage.ODIA) tool.titleOdia else tool.titleEn
                            Surface(
                                onClick = {
                                    onDismiss()
                                    onSelectAction(tool.id)
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(
                                    1.dp,
                                    if (isPinned) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                    else MaterialTheme.colorScheme.outlineVariant
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(tool.badgeResId),
                                        contentDescription = null,
                                        tint = Color.Unspecified,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = chipTitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                contentPadding = PaddingValues(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (filteredCategories.isEmpty()) {
                    item {
                        Text(
                            text = "${IdeUiStrings.text(IdeStrKey.TOOLS_EMPTY_RESULTS, guideLanguage)} (\"$filterQuery\")",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 20.dp)
                        )
                    }
                } else {
                    filteredCategories.forEach { category ->
                        item(key = "header_${category.key.name}") {
                            Row(
                                modifier = Modifier.padding(top = 6.dp, bottom = 2.dp, start = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    painter = painterResource(category.headerBadgeResId),
                                    contentDescription = null,
                                    tint = Color.Unspecified,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = IdeUiStrings.subtitle(category.key, guideLanguage),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = category.accentColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        items(category.items, key = { it.id.name }) { tool ->
                            val isPinned = tool.id.name in pinnedToolIds
                            val title = if (guideLanguage == GuideLanguage.ODIA) tool.titleOdia else tool.titleEn
                            val subtitle = when (guideLanguage) {
                                GuideLanguage.ODIA -> tool.subtitleOdia
                                GuideLanguage.ENGLISH -> tool.subtitleEn
                                GuideLanguage.BILINGUAL -> "${tool.subtitleEn} • ${tool.subtitleOdia}"
                            }
                            Surface(
                                onClick = {
                                    onDismiss()
                                    onSelectAction(tool.id)
                                },
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("tools_hub_item_${tool.id.name}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(tool.badgeResId),
                                        contentDescription = title,
                                        tint = Color.Unspecified,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(
                                        onClick = { onTogglePinTool(tool.id) },
                                        modifier = Modifier.testTag("tools_hub_pin_${tool.id.name}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PushPin,
                                            contentDescription = if (isPinned) {
                                                IdeUiStrings.text(IdeStrKey.TOOLS_UNPIN_ACTION, guideLanguage)
                                            } else {
                                                IdeUiStrings.text(IdeStrKey.TOOLS_PIN_ACTION, guideLanguage)
                                            },
                                            tint = if (isPinned) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
