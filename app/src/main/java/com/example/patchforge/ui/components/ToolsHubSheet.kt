package com.example.patchforge.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.patchforge.guide.GuideLanguage

enum class ToolsHubActionId {
    // 1. AI & Smart Editing
    AI_PATCHER,
    COMMAND_PALETTE,
    SPLIT_SELECT_PARTS,
    QUICK_SYMBOL_CUSTOMIZER,
    LSP_SETTINGS,
    // 2. Build & Run
    GUIDED_TEST_APK,
    AUTOPILOT_HUB,
    PRO_BUILD_DASHBOARD,
    LIVE_LOGCAT,
    RELEASE_HELPER,
    BUILD_FEATURES,
    // 3. Live Preview & Design
    SMART_PREVIEW,
    SVG_STUDIO,
    APP_ICON_GENERATOR,
    SPLASH_STUDIO,
    // 4. Cloud, Remote & Plugins
    GITHUB_LIVE_WORKSPACE,
    REMOTE_FTP_SFTP,
    PLUGIN_STORE,
    WORKFLOW_PACKS,
    FEATURE_STORE,
    // 5. Terminal & System
    TERMINAL_ALPINE,
    RUNNING_PROCESSES,
    APP_LOCK_SECURITY,
    THEME_STUDIO,
    SETTINGS_HUB,
    STEP_BY_STEP_GUIDES
}

private data class ToolsHubItem(
    val id: ToolsHubActionId,
    val icon: ImageVector,
    val titleEn: String,
    val subtitleEn: String,
    val subtitleOdia: String,
    val keywords: String
)

private data class ToolsHubCategory(
    val headerEn: String,
    val headerOdia: String,
    val accentProvider: @Composable () -> Color,
    val items: List<ToolsHubItem>
)

/**
 * Stage 16 Beginner-Friendly 5-Category Searchable Tools Hub.
 * Replaces cluttered nested menus with 5 clean categories, plain Odia/English subtitles,
 * and instant keyword filtering so every IDE power tool is reachable in 2 taps.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolsHubSheet(
    guideLanguage: GuideLanguage,
    onDismiss: () -> Unit,
    onSelectAction: (ToolsHubActionId) -> Unit,
    onOpenGuide: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var filterQuery by remember { mutableStateOf("") }

    val categories = remember {
        listOf(
            ToolsHubCategory(
                headerEn = "🤖 AI & Smart Editing",
                headerOdia = "🤖 AI ଓ ସ୍ମାର୍ଟ ଏଡିଟିଂ",
                accentProvider = { MaterialTheme.colorScheme.primary },
                items = listOf(
                    ToolsHubItem(
                        id = ToolsHubActionId.AI_PATCHER,
                        icon = Icons.Default.Bolt,
                        titleEn = "AI Patcher (Full-Page)",
                        subtitleEn = "Paste Gemini/ChatGPT code diffs & apply safely with 1-tap Undo",
                        subtitleOdia = "Gemini କୋଡ୍ ପେଷ୍ଟ କରି 1-ଟ୍ୟାପ୍‌ରେ ସୁରକ୍ଷିତ ଭାବେ Apply କରନ୍ତୁ",
                        keywords = "ai patch diff gemini chatgpt code apply undo"
                    ),
                    ToolsHubItem(
                        id = ToolsHubActionId.COMMAND_PALETTE,
                        icon = Icons.Default.Search,
                        titleEn = "Command Palette & Quick Open",
                        subtitleEn = "Jump to any file or run any IDE command instantly",
                        subtitleOdia = "ଯେକୌଣସି ଫାଇଲ୍ କିମ୍ବା କମାଣ୍ଡ୍ ତୁରନ୍ତ ଖୋଜନ୍ତୁ",
                        keywords = "command palette search quick open jump"
                    ),
                    ToolsHubItem(
                        id = ToolsHubActionId.SPLIT_SELECT_PARTS,
                        icon = Icons.Default.ContentCut,
                        titleEn = "Split / Select Parts & Goto Line",
                        subtitleEn = "Split long files into clean parts or jump to any line",
                        subtitleOdia = "ବଡ଼ ଫାଇଲ୍‌କୁ ଭାଗ ଭାଗ କରି କପି କରନ୍ତୁ କିମ୍ବା ଲାଇନ୍‌କୁ ଯାଆନ୍ତୁ",
                        keywords = "split select parts goto line copy range"
                    ),
                    ToolsHubItem(
                        id = ToolsHubActionId.QUICK_SYMBOL_CUSTOMIZER,
                        icon = Icons.Default.Keyboard,
                        titleEn = "Quick Symbol Bar Customizer",
                        subtitleEn = "Add, remove, or reorder coding shortcut keys above keyboard",
                        subtitleOdia = "କିବୋର୍ଡ୍ ଉପର ଶର୍ଟକଟ୍ ଚିହ୍ନଗୁଡ଼ିକୁ ନିଜ ଇଚ୍ଛାରେ ସଜାନ୍ତୁ",
                        keywords = "quick bar symbol keyboard shortcut keys"
                    ),
                    ToolsHubItem(
                        id = ToolsHubActionId.LSP_SETTINGS,
                        icon = Icons.Default.Hub,
                        titleEn = "LSP Code Intelligence",
                        subtitleEn = "Optional language server for live errors, hover & completions",
                        subtitleOdia = "LSP ସର୍ଭର୍ ଯୋଡ଼ି ଲାଇଭ୍ ଏରର୍ ଓ କୋଡ୍ ସଜେସନ୍ ପାଆନ୍ତୁ",
                        keywords = "lsp language server diagnostics hover autocomplete"
                    )
                )
            ),
            ToolsHubCategory(
                headerEn = "🚀 Build & Run",
                headerOdia = "🚀 ବିଲ୍ଡ୍ ଓ ରନ୍ (APK / AAB)",
                accentProvider = { MaterialTheme.colorScheme.secondary },
                items = listOf(
                    ToolsHubItem(
                        id = ToolsHubActionId.GUIDED_TEST_APK,
                        icon = Icons.Default.RocketLaunch,
                        titleEn = "1-Click Test APK Wizard (4 Steps)",
                        subtitleEn = "Guided GitHub build & install APK directly on your phone",
                        subtitleOdia = "୪ଟି ସହଜ ଷ୍ଟେପ୍‌ରେ Test APK ତିଆରି କରି ଫୋନ୍‌ରେ ଚଲାନ୍ତୁ",
                        keywords = "1 click test apk wizard guided build install"
                    ),
                    ToolsHubItem(
                        id = ToolsHubActionId.AUTOPILOT_HUB,
                        icon = Icons.Default.Bolt,
                        titleEn = "Autopilot Hub",
                        subtitleEn = "Import, Play Store Audit, AI Patch, Test APK & Release .aab",
                        subtitleOdia = "ସମସ୍ତ କାମ ଗୋଟିଏ ସ୍କ୍ରିନ୍‌ରେ — Audit, Patch ଓ Build",
                        keywords = "autopilot hub audit apk aab play store"
                    ),
                    ToolsHubItem(
                        id = ToolsHubActionId.PRO_BUILD_DASHBOARD,
                        icon = Icons.Default.Build,
                        titleEn = "Pro Build Dashboard",
                        subtitleEn = "Live GitHub Actions progress, Local ARM64 builds & history",
                        subtitleOdia = "ଲାଇଭ୍ ବିଲ୍ଡ୍ ପ୍ରୋଗ୍ରେସ୍, Local ARM64 ଓ ପୁରୁଣା ହିଷ୍ଟ୍ରି ଦେଖନ୍ତୁ",
                        keywords = "pro build dashboard github actions local arm64 history"
                    ),
                    ToolsHubItem(
                        id = ToolsHubActionId.LIVE_LOGCAT,
                        icon = Icons.Default.BugReport,
                        titleEn = "Live Logcat & Crash Viewer",
                        subtitleEn = "Watch real-time app logs and tap stacktraces to jump to code",
                        subtitleOdia = "ଆପ୍ କ୍ରାସ୍ ଓ ଲାଇଭ୍ ଲଗ୍ ଦେଖି ସିଧା କୋଡ୍ ଲାଇନ୍‌କୁ ଯାଆନ୍ତୁ",
                        keywords = "logcat crash logs debug stacktrace"
                    ),
                    ToolsHubItem(
                        id = ToolsHubActionId.RELEASE_HELPER,
                        icon = Icons.Default.RocketLaunch,
                        titleEn = "Play Store Release Audit",
                        subtitleEn = "Bump versionCode, verify 16 KB & keystore signing guardrails",
                        subtitleOdia = "versionCode ବଢ଼ାନ୍ତୁ ଓ Play Store ନିୟମ ଯାଞ୍ଚ କରନ୍ତୁ",
                        keywords = "release helper play store audit version keystore signing"
                    ),
                    ToolsHubItem(
                        id = ToolsHubActionId.BUILD_FEATURES,
                        icon = Icons.Default.Tune,
                        titleEn = "Build & App Features",
                        subtitleEn = "Edit applicationId, Java 11/17/21, ViewBinding, MultiDex & R8",
                        subtitleOdia = "Package ID, Java ଭର୍ସନ୍, ViewBinding ଓ R8 ସେଟିଂସ୍ ବଦଳାନ୍ତୁ",
                        keywords = "build features gradle applicationid namespace java r8"
                    )
                )
            ),
            ToolsHubCategory(
                headerEn = "👁️ Live Preview & Design",
                headerOdia = "👁️ ଲାଇଭ୍ ପ୍ରିଭ୍ୟୁ ଓ ଡିଜାଇନ୍",
                accentProvider = { MaterialTheme.colorScheme.tertiary },
                items = listOf(
                    ToolsHubItem(
                        id = ToolsHubActionId.SMART_PREVIEW,
                        icon = Icons.Default.Visibility,
                        titleEn = "Smart Preview (Compose / XML / HTML / MD)",
                        subtitleEn = "Auto-detects active file for offline wireframe or live web preview",
                        subtitleOdia = "Compose, XML, HTML କିମ୍ବା Markdown ଫାଇଲ୍‌ର ତୁରନ୍ତ ପ୍ରିଭ୍ୟୁ ଦେଖନ୍ତୁ",
                        keywords = "preview compose wireframe xml html markdown live"
                    ),
                    ToolsHubItem(
                        id = ToolsHubActionId.SVG_STUDIO,
                        icon = Icons.Default.Draw,
                        titleEn = "SVG Studio & Vector Converter",
                        subtitleEn = "Inspect .svg files & convert 1-click to Android Vector Drawable",
                        subtitleOdia = "SVG ଫାଇଲ୍ ଦେଖନ୍ତୁ ଓ Android Vector XML ରେ ବଦଳାନ୍ତୁ",
                        keywords = "svg studio vector drawable xml icon"
                    ),
                    ToolsHubItem(
                        id = ToolsHubActionId.APP_ICON_GENERATOR,
                        icon = Icons.Default.AutoAwesome,
                        titleEn = "Local App Icon Generator",
                        subtitleEn = "Generate adaptive mipmap icons for all 5 densities offline",
                        subtitleOdia = "ଯେକୌଣସି ଫଟୋରୁ ସବୁ ସାଇଜ୍‌ର ଆପ୍ ଆଇକନ୍ ତିଆରି କରନ୍ତୁ",
                        keywords = "app icon generator launcher adaptive mipmap png"
                    ),
                    ToolsHubItem(
                        id = ToolsHubActionId.SPLASH_STUDIO,
                        icon = Icons.Default.AutoAwesome,
                        titleEn = "Android 12+ Splash Studio",
                        subtitleEn = "Design Light/Dark launch screen with safe SplashScreen setup",
                        subtitleOdia = "ଆପ୍ ଖୋଲିବା ବେଳର ସୁନ୍ଦର Splash ସ୍କ୍ରିନ୍ ଡିଜାଇନ୍ କରନ୍ତୁ",
                        keywords = "splash studio launch screen android 12 logo"
                    )
                )
            ),
            ToolsHubCategory(
                headerEn = "🌐 Cloud, Remote & Plugins",
                headerOdia = "🌐 କ୍ଲାଉଡ୍, ରିମୋଟ୍ ଓ ପ୍ଲଗିନ୍ସ",
                accentProvider = { MaterialTheme.colorScheme.primary },
                items = listOf(
                    ToolsHubItem(
                        id = ToolsHubActionId.GITHUB_LIVE_WORKSPACE,
                        icon = Icons.Default.Cloud,
                        titleEn = "GitHub Live Workspace & Gists",
                        subtitleEn = "Edit GitHub repo files & Gists directly without cloning",
                        subtitleOdia = "GitHub ରିପୋ ଓ Gist ଫାଇଲ୍ ସିଧା ଏଡିଟ୍ ଓ କମିଟ୍ କରନ୍ତୁ",
                        keywords = "github live workspace repo branch gist commit"
                    ),
                    ToolsHubItem(
                        id = ToolsHubActionId.REMOTE_FTP_SFTP,
                        icon = Icons.Default.Dns,
                        titleEn = "Remote FTP / FTPS / SFTP Explorer",
                        subtitleEn = "Connect to remote servers & edit files with encrypted credentials",
                        subtitleOdia = "FTP କିମ୍ବା SFTP ସର୍ଭର୍ ସହ ଯୋଡ଼ି ଫାଇଲ୍ ଏଡିଟ୍ କରନ୍ତୁ",
                        keywords = "remote ftp ftps sftp ssh server vps"
                    ),
                    ToolsHubItem(
                        id = ToolsHubActionId.PLUGIN_STORE,
                        icon = Icons.Default.Extension,
                        titleEn = "Plugin Store & Acode Compat",
                        subtitleEn = "Install zero-bloat themes, web tools, snippets & Acode plugins",
                        subtitleOdia = "ନୂଆ ଥିମ୍, ସ୍ନିପେଟ୍ ଓ Acode ପ୍ଲଗିନ୍ ଇନ୍‌ଷ୍ଟଲ୍ କରନ୍ତୁ",
                        keywords = "plugin store acode compat theme web tool snippet"
                    ),
                    ToolsHubItem(
                        id = ToolsHubActionId.WORKFLOW_PACKS,
                        icon = Icons.Default.Extension,
                        titleEn = "Custom Workflow Packs",
                        subtitleEn = "Import verified CI workflow .zip packs from CDN or local storage",
                        subtitleOdia = "କଷ୍ଟମ୍ GitHub CI ୱାର୍କଫ୍ଲୋ ପ୍ୟାକ୍ ଲୋଡ୍ କରନ୍ତୁ",
                        keywords = "workflow pack ci github actions zip"
                    ),
                    ToolsHubItem(
                        id = ToolsHubActionId.FEATURE_STORE,
                        icon = Icons.Default.Storefront,
                        titleEn = "Feature & Dependency Store",
                        subtitleEn = "Add Room, Retrofit, Coil, permissions & ready-to-use snippets",
                        subtitleOdia = "Room, Retrofit ଓ ଦରକାରୀ Permissions 1-ଟ୍ୟାପ୍‌ରେ ଯୋଡ଼ନ୍ତୁ",
                        keywords = "feature store maven room retrofit coil permissions snippet"
                    )
                )
            ),
            ToolsHubCategory(
                headerEn = "💻 Terminal & System",
                headerOdia = "💻 ଟର୍ମିନାଲ୍ ଓ ସିଷ୍ଟମ୍",
                accentProvider = { MaterialTheme.colorScheme.secondary },
                items = listOf(
                    ToolsHubItem(
                        id = ToolsHubActionId.TERMINAL_ALPINE,
                        icon = Icons.Default.Terminal,
                        titleEn = "Multi-Tab Terminal & Alpine Linux",
                        subtitleEn = "Run shell commands or 1-tap on-demand Alpine Linux with apk",
                        subtitleOdia = "ଟର୍ମିନାଲ୍ ଖୋଲନ୍ତୁ କିମ୍ବା 1-ଟ୍ୟାପ୍ Alpine Linux ଚଲାନ୍ତୁ",
                        keywords = "terminal shell bash alpine linux proot apk"
                    ),
                    ToolsHubItem(
                        id = ToolsHubActionId.RUNNING_PROCESSES,
                        icon = Icons.Default.Memory,
                        titleEn = "Running Processes & Memory",
                        subtitleEn = "Inspect JVM/Native heap usage and stop background tasks",
                        subtitleOdia = "ଚାଲୁଥିବା ଟାସ୍କ୍ ଓ ମେମୋରୀ ବ୍ୟବହାର ଦେଖନ୍ତୁ",
                        keywords = "running processes memory heap monitor stop"
                    ),
                    ToolsHubItem(
                        id = ToolsHubActionId.APP_LOCK_SECURITY,
                        icon = Icons.Default.Security,
                        titleEn = "Account & App Lock Security",
                        subtitleEn = "Manage GitHub login and optional PIN / Biometric IDE lock",
                        subtitleOdia = "GitHub ଲଗଇନ୍ ଓ PIN/ଫିଙ୍ଗରପ୍ରିଣ୍ଟ ଆପ୍ ଲକ୍ ସେଟ୍ କରନ୍ତୁ",
                        keywords = "app lock pin biometric security github account"
                    ),
                    ToolsHubItem(
                        id = ToolsHubActionId.THEME_STUDIO,
                        icon = Icons.Default.Palette,
                        titleEn = "Theme Studio (App • Editor • Terminal)",
                        subtitleEn = "7 curated palettes with live preview & 1-tap Sync All",
                        subtitleOdia = "App, Editor ଓ Terminal ର ରଙ୍ଗ ଅଲଗା ଅଲଗା ବଦଳାନ୍ତୁ",
                        keywords = "theme studio dark light amoled dracula nord gruvbox colors"
                    ),
                    ToolsHubItem(
                        id = ToolsHubActionId.SETTINGS_HUB,
                        icon = Icons.Default.Settings,
                        titleEn = "Settings Hub & settings.json Backup",
                        subtitleEn = "Autosave, font size, tab size, cursor style & JSON backup",
                        subtitleOdia = "ଅଟୋସେଭ୍, ଫଣ୍ଟ ସାଇଜ୍ ଓ settings.json ବ୍ୟାକଅପ୍ କରନ୍ତୁ",
                        keywords = "settings hub preferences autosave backup restore json"
                    ),
                    ToolsHubItem(
                        id = ToolsHubActionId.STEP_BY_STEP_GUIDES,
                        icon = Icons.AutoMirrored.Filled.HelpOutline,
                        titleEn = "Step-by-Step Guides (ଓଡ଼ିଆ / EN)",
                        subtitleEn = "37 interactive beginner tutorials covering every IDE screen",
                        subtitleOdia = "ସବୁ ସ୍କ୍ରିନ୍ ପାଇଁ ସହଜ ଓଡ଼ିଆ ଓ ଇଂରାଜୀ ଗାଇଡ୍ ପଢ଼ନ୍ତୁ",
                        keywords = "help guide odia english tutorial beginner"
                    )
                )
            )
        )
    }

    val cleanFilter = filterQuery.trim().lowercase()
    val filteredCategories = remember(categories, cleanFilter) {
        if (cleanFilter.isEmpty()) {
            categories
        } else {
            categories.mapNotNull { cat ->
                val matched = cat.items.filter { item ->
                    item.titleEn.lowercase().contains(cleanFilter) ||
                        item.subtitleEn.lowercase().contains(cleanFilter) ||
                        item.subtitleOdia.lowercase().contains(cleanFilter) ||
                        item.keywords.contains(cleanFilter)
                }
                if (matched.isEmpty()) null else cat.copy(items = matched)
            }
        }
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
                        text = if (guideLanguage == GuideLanguage.ODIA) "ଟୁଲ୍ସ ହବ୍ (Tools Hub)" else "Tools Hub",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = when (guideLanguage) {
                            GuideLanguage.ODIA -> "୫ଟି ସରଳ ବିଭାଗରେ ଆପ୍‌ର ସବୁ ଫିଚର୍ ଖୋଜନ୍ତୁ"
                            GuideLanguage.ENGLISH -> "Every IDE feature organized into 5 clear categories"
                            GuideLanguage.BILINGUAL -> "5 clear categories • ୫ଟି ସରଳ ବିଭାଗରେ ସବୁ ଟୁଲ୍"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
                        text = if (guideLanguage == GuideLanguage.ODIA) "ଟୁଲ୍ ଖୋଜନ୍ତୁ (AI, APK, Theme, Terminal)…"
                        else "Search tools (AI, APK, Theme, Terminal, SFTP)…",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                },
                trailingIcon = {
                    if (filterQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { filterQuery = "" },
                            modifier = Modifier.testTag("tools_hub_clear_search")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Clear filter", modifier = Modifier.size(18.dp))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tools_hub_search_input")
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                contentPadding = PaddingValues(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (filteredCategories.isEmpty()) {
                    item {
                        Text(
                            text = "No matching tools for \"$filterQuery\".",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 20.dp)
                        )
                    }
                } else {
                    filteredCategories.forEach { category ->
                        item(key = "header_${category.headerEn}") {
                            Text(
                                text = when (guideLanguage) {
                                    GuideLanguage.ODIA -> category.headerOdia
                                    GuideLanguage.ENGLISH -> category.headerEn
                                    GuideLanguage.BILINGUAL -> "${category.headerEn}  •  ${category.headerOdia.substringAfter(' ')}"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = category.accentProvider(),
                                modifier = Modifier.padding(top = 8.dp, bottom = 2.dp, start = 2.dp)
                            )
                        }
                        items(category.items, key = { it.id.name }) { tool ->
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
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Surface(
                                        color = category.accentProvider().copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(9.dp),
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Icon(
                                                imageVector = tool.icon,
                                                contentDescription = null,
                                                tint = category.accentProvider(),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = tool.titleEn,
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
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
