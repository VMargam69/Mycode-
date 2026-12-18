package com.example.patchforge.guide

import androidx.compose.runtime.Immutable

enum class GuideLanguage(val id: String, val label: String) {
    ODIA("odia", "ଓଡ଼ିଆ"),
    ENGLISH("english", "English"),
    BILINGUAL("bilingual", "ଓଡ଼ିଆ + EN");

    companion object {
        fun fromId(id: String?): GuideLanguage =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: BILINGUAL
    }
}

enum class GuideScreenId {
    EDITOR,
    AI_PATCHER,
    AUTOPILOT_HUB,
    PRO_BUILD_DASHBOARD,
    RELEASE_HELPER,
    GITHUB_IMPORT,
    FEATURE_STORE,
    XML_PREVIEW,
    WORKFLOW_PACKS,
    LOGCAT_VIEWER,
    SVG_STUDIO,
    SPLASH_STUDIO,
    BUILD_FEATURES,
    GITHUB_LIVE_WORKSPACE,
    EXTERNAL_PLUGIN_STORE,
    WELCOME_AND_BROWSER,
    INTERACTIVE_TERMINAL,
    LANGUAGE_MODES_PACK,
    PROJECT_WIZARD,
    APP_ICON_GENERATOR,
    PLUGIN_MANAGER,
    BUILD_CONSOLE,
    COMMAND_PALETTE,
    FILE_ACTIONS,
    SELECTION_TOOLS,
    RUNNING_PROCESSES,
    APP_LOCK_AND_SECURITY,
    WEB_AND_MARKDOWN_PREVIEW,
    EDITOR_SMART_EXTRAS,
    LSP_CLIENT,
    ALPINE_LINUX_TERMINAL,
    REMOTE_FTP_SFTP,
    ACODE_COMPAT_PLUGINS,
    GUIDED_TEST_APK_WIZARD,
    COMPOSE_WIREFRAME_PREVIEW,
    TOOLS_HUB_AND_SEARCH,
    THEME_STUDIO_AND_SETTINGS,
    DIRECT_OFFLINE_BUILD,
    GITHUB_SYNC_AND_PUSH,
    PERFORMANCE_AUDIT,
    SESSION_AND_FILES_ACCESS,
    PLAY_STORE_GUIDE
}

enum class BeginnerMilestone(
    val stepNumber: Int,
    val titleOdia: String,
    val titleEn: String,
    val hintOdia: String,
    val hintEn: String
) {
    IMPORT_PROJECT(
        stepNumber = 1,
        titleOdia = "ପ୍ରୋଜେକ୍ଟ ଇମ୍ପୋର୍ଟ କରନ୍ତୁ",
        titleEn = "Import Project",
        hintOdia = "GitHub URL କିମ୍ବା ZIP ରୁ ପ୍ରୋଜେକ୍ଟ ଖୋଲନ୍ତୁ।",
        hintEn = "Open a project from GitHub URL, ZIP, or Project Wizard."
    ),
    AI_PATCH(
        stepNumber = 2,
        titleOdia = "AI ପ୍ୟାଚ୍ ଲଗାନ୍ତୁ",
        titleEn = "AI Patch",
        hintOdia = "Gemini କୋଡ୍ ପେଷ୍ଟ କରି 1-ଟ୍ୟାପ୍‌ରେ Apply କରନ୍ତୁ।",
        hintEn = "Paste Gemini output and apply cleanly with 1-tap Undo."
    ),
    TEST_APK(
        stepNumber = 3,
        titleOdia = "ଟେଷ୍ଟ APK ଇନ୍‌ଷ୍ଟଲ୍ କରନ୍ତୁ",
        titleEn = "Test APK",
        hintOdia = "Debug APK ତିଆରି କରି ଫୋନ୍‌ରେ ଚଲାଇ ଦେଖନ୍ତୁ।",
        hintEn = "Build app-debug.apk and run it on your phone."
    ),
    PLAY_STORE_AAB(
        stepNumber = 4,
        titleOdia = "Play Store .aab ତିଆରି କରନ୍ତୁ",
        titleEn = "Play Store .aab",
        hintOdia = "6-Point Audit ପରେ Signed .aab Export କରନ୍ତୁ।",
        hintEn = "Run 6-Point Audit, bump versionCode, and export signed .aab."
    )
}

@Immutable
data class GuideStep(
    val stepNumber: Int,
    val titleOdia: String,
    val titleEn: String,
    val bodyOdia: String,
    val bodyEn: String
)

@Immutable
data class ScreenGuide(
    val screenId: GuideScreenId,
    val titleOdia: String,
    val titleEn: String,
    val summaryOdia: String,
    val summaryEn: String,
    val steps: List<GuideStep>
)

/**
 * Friendly, jargon-free Bilingual (Odia + English) Step-by-Step Guide Catalog
 * covering every major PatchForge IDE screen. Preserves clean UTF-8 NFC Odia text.
 */
object StepByStepGuideCatalog {

    private val guidesByScreen: Map<GuideScreenId, ScreenGuide> = mapOf(
        GuideScreenId.EDITOR to ScreenGuide(
            screenId = GuideScreenId.EDITOR,
            titleOdia = "କୋଡ୍ ଏଡିଟର୍ ଗାଇଡ୍",
            titleEn = "Code Editor Guide",
            summaryOdia = "ଫାଇଲ୍ ଖୋଲିବା, କୋଡ୍ ବଦଳାଇବା ଏବଂ ସୁରକ୍ଷିତ ସେଭ୍ କରିବାର ସହଜ ଉପାୟ।",
            summaryEn = "Open files, edit comfortably on mobile, and save with 1-tap Atomic Undo.",
            steps = listOf(
                GuideStep(
                    1,
                    "ଫାଇଲ୍ ଖୋଲନ୍ତୁ",
                    "Open Any File",
                    "ବାମ ପାଖ ମେନୁ (☰) କିମ୍ବା 🔍 ସର୍ଚ୍ଚ ଆଇକନ୍ ଦବାଇ ତୁରନ୍ତ ଯେକୌଣସି ଫାଇଲ୍ ଖୋଲନ୍ତୁ।",
                    "Tap the left menu (☰) or 🔍 Quick Open to jump to any project file."
                ),
                GuideStep(
                    2,
                    "ସହଜ ମୋବାଇଲ୍ କୋଡିଂ ବାର୍",
                    "Use the Swipeable Coding Bar",
                    "ତଳେ ଥିବା ବାର୍‌କୁ ବାମ/ଡାହାଣ ସ୍ୱାଇପ୍ କରି କର୍ସର୍ ତୀର, Undo/Redo, ଏବଂ { } ( ) ସିମ୍ବଲ୍ ବ୍ୟବହାର କରନ୍ତୁ।",
                    "Swipe the bottom bar between cursor arrows/Undo/Save and quick code symbols."
                ),
                GuideStep(
                    3,
                    "ଫାଇଲ୍ ଟୁଲ୍ସ ଓ ସେଭ୍",
                    "File Actions & Safe Save",
                    "✏️ ଆଇକନ୍‌ରେ ଟ୍ୟାପ୍ କରି Pin Tab, Read-Only, Format Code କିମ୍ବା Color Picker ବ୍ୟବହାର କରନ୍ତୁ।",
                    "Tap ✏️ for Pin Tab, Read-Only lock, Code Formatter, and Smart Color Picker."
                )
            )
        ),
        GuideScreenId.AI_PATCHER to ScreenGuide(
            screenId = GuideScreenId.AI_PATCHER,
            titleOdia = "ଫୁଲ୍-ପେଜ୍ AI ମଲ୍ଟି-ଫାଇଲ୍ ପ୍ୟାଚର୍ ଗାଇଡ୍",
            titleEn = "Full-Page AI Multi-File Patcher Guide",
            summaryOdia = "Gemini/ChatGPT ର କୋଡ୍ (``` ଥାଉ ବା ନ ଥାଉ) ସିଧା ପେଷ୍ଟ କରି 1-ଟ୍ୟାପ୍‌ରେ ସୁରକ୍ଷିତ ଭାବେ ଆପ୍ଲାଏ କରନ୍ତୁ।",
            summaryEn = "Paste fenced or plain-text Gemini/ChatGPT patches into the full-page workspace with auto language detection and 1-tap Undo.",
            steps = listOf(
                GuideStep(
                    1,
                    "Paste & Extract ଦବାନ୍ତୁ (Fence ନ ଥିଲେ ବି କାମ କରେ)",
                    "1-Tap Paste & Extract (Works Without Backticks)",
                    "ଫୋନ୍‌ରେ କପି କଲାବେଳେ ``` କିମ୍ବା ### ହଟିଯାଇଥିଲେ ମଧ୍ୟ Paste & Extract ଦବାନ୍ତୁ। ଏହା ଆପେ ସବୁ Chunk, ଫାଇଲ୍ ନାମ ଓ Kotlin/C++/XML ଭାଷା ଚିହ୍ନିବ।",
                    "Tap Paste & Extract even if Android copy-paste stripped ``` backticks or ### headers. It auto-detects chunks, inline file paths, and Kotlin/C++/XML syntax."
                ),
                GuideStep(
                    2,
                    "ଦୃଶ୍ୟମାନ Space (·, ⇥, NBSP) ଦେଖି Auto-Fix କରନ୍ତୁ",
                    "Inspect Visual Whitespace (·, ⇥, NBSP, ø) & Auto-Fix",
                    "ଯଦି କୌଣସି Chunk ହଳଦିଆ/ଲାଲ୍ ଦେଖାଏ, ଡାଇଗ୍ନୋଷ୍ଟିକ୍ କାର୍ଡ୍‌ରେ Space (·), Tab (⇥), NBSP, ZWSP ଓ ସଠିକ୍ Space ସଂଖ୍ୟା ଦେଖି Fix All କିମ୍ବା Auto-Fix Find ଦବାନ୍ତୁ।",
                    "When a chunk turns amber/red, inspect visible spaces (·), tabs (⇥), NBSP/ZWSP chips, missing markers (ø), and exact column notes, then tap Auto-Fix Find for a guaranteed unique match."
                ),
                GuideStep(
                    3,
                    "Live Preview ଦେଖି Apply All କରନ୍ତୁ",
                    "Verify Live Match Preview & Apply Atomically",
                    "ମ୍ୟାଚ୍ ପ୍ରିଭ୍ୟୁରେ ଲାଇନ୍ ନମ୍ବର ଦେଖି Replace This କିମ୍ବା Apply All ଦବାନ୍ତୁ। ଭୁଲ୍ ହେଲେ ଉପରେ ଥିବା ↶ Undo ଦବାଇ ସବୁ ଫାଇଲ୍ ଫେରାଇ ପାରିବେ।",
                    "Check the live contextual line preview, then tap Replace This or Apply All. Use the top bar ↶ Undo / ↷ Redo anytime."
                )
            )
        ),
        GuideScreenId.AUTOPILOT_HUB to ScreenGuide(
            screenId = GuideScreenId.AUTOPILOT_HUB,
            titleOdia = "୧-କ୍ଲିକ୍ ଅଟୋପାଇଲଟ୍ ଗାଇଡ୍",
            titleEn = "1-Click Autopilot Guide",
            summaryOdia = "ଅଟୋମେଟିକ୍ କାମ ସହ ଯେକୌଣସି ସମୟରେ Manual ନିୟନ୍ତ୍ରଣ ରଖନ୍ତୁ।",
            summaryEn = "Run end-to-end workflows in one tap, or expand ⚙️ Manual to customize every step.",
            steps = listOf(
                GuideStep(
                    1,
                    "ପ୍ରୋଜେକ୍ଟ ଅଡିଟ୍ କରନ୍ତୁ",
                    "1-Click Import & Play Audit",
                    "ପ୍ରଥମ କାର୍ଡ୍‌ରେ ଟ୍ୟାପ୍ କରି ଆପଣଙ୍କ ଆପ୍ Play Store ନିୟମ (API 36, 64-bit, 16 KB) ମାନୁଛି କି ନାହିଁ ଦେଖନ୍ତୁ।",
                    "Run Card 1 to verify Play Store readiness (targetSdk 36, 64-bit ABI, 16 KB ELF, signing)."
                ),
                GuideStep(
                    2,
                    "ଟେଷ୍ଟ APK ଚଲାନ୍ତୁ",
                    "1-Click Test APK",
                    "କାର୍ଡ୍ ୩ ଆପେ ସବୁଠୁ ଭଲ ବିଲ୍ଡର୍ ବାଛି Debug APK ତିଆରି କରେ ଏବଂ ସିଧା Install & Run ଖୋଲେ।",
                    "Card 3 picks Local or GitHub CI automatically, compiles app-debug.apk, and opens Installer."
                ),
                GuideStep(
                    3,
                    "Play Store .aab ରିଲିଜ୍",
                    "1-Click Play Store .aab",
                    "କାର୍ଡ୍ ୪ versionCode ବଢ଼ାଇ Signed .aab ତିଆରି କରେ ଓ 16 KB alignment ଯାଞ୍ଚ କରି Export ଦିଏ।",
                    "Card 4 runs pre-flight audit, bumps versionCode + 1, builds signed .aab, and verifies 16 KB ELF."
                )
            )
        ),
        GuideScreenId.PRO_BUILD_DASHBOARD to ScreenGuide(
            screenId = GuideScreenId.PRO_BUILD_DASHBOARD,
            titleOdia = "ପ୍ରୋ ବିଲ୍ଡ ଡ୍ୟାସବୋର୍ଡ ଗାଇଡ୍",
            titleEn = "Pro Build Dashboard Guide",
            summaryOdia = "ଅନଲାଇନ୍ GitHub CI କିମ୍ବା ଅଫଲାଇନ୍ ଫୋନ୍ ବିଲ୍ଡ — ଦୁଇଟିରୁ ଯାହା ଚାହିଁବେ ବାଛନ୍ତୁ।",
            summaryEn = "Build .apk or .aab using GitHub Cloud CI (online) or Local ARM64 (offline).",
            steps = listOf(
                GuideStep(
                    1,
                    "ଫର୍ମାଟ୍ ବାଛନ୍ତୁ",
                    "Choose APK or AAB",
                    "ଫୋନ୍‌ରେ ପରୀକ୍ଷା ପାଇଁ Debug APK ଏବଂ Play Store ଅପଲୋଡ୍ ପାଇଁ Release AAB ବାଛନ୍ତୁ।",
                    "Pick Debug APK for phone testing, or Release AAB for Google Play Console."
                ),
                GuideStep(
                    2,
                    "ବିଲ୍ଡ ଆରମ୍ଭ କରନ୍ତୁ",
                    "Start Cloud or Local Build",
                    "ଅନଲାଇନ୍ ଥିଲେ Auto GitHub CI ଦବାନ୍ତୁ; ଅଫଲାଇନ୍ ଥିଲେ Local Offline Build ବ୍ୟବହାର କରନ୍ତୁ।",
                    "Use GitHub Auto-CI when online, or Local Offline Build if ARM64 toolchains are installed."
                ),
                GuideStep(
                    3,
                    "ଇନ୍‌ଷ୍ଟଲ୍ କିମ୍ବା ଏରର୍ କପି",
                    "Install APK or Copy Error",
                    "ବିଲ୍ଡ ସରିଲେ ▶ Install & Run ଦବାନ୍ତୁ। ଏରର୍ ଆସିଲେ 'Copy Error for Gemini' ଦବାଇ ତୁରନ୍ତ ସମାଧାନ ପାଆନ୍ତୁ।",
                    "Tap ▶ Install & Run on built APKs, or tap Copy Error for Gemini if a build fails."
                )
            )
        ),
        GuideScreenId.RELEASE_HELPER to ScreenGuide(
            screenId = GuideScreenId.RELEASE_HELPER,
            titleOdia = "ରିଲିଜ୍ ହେଲ୍ପର୍ ଓ Keystore ଗାଇଡ୍",
            titleEn = "Release Helper & Keystore Guide",
            summaryOdia = "Play Store ଅପଡେଟ୍ ପୂର୍ବରୁ versionCode ଏବଂ ସାଇନିଂ Keystore ସୁରକ୍ଷିତ ଭାବେ ସେଟ୍ କରନ୍ତୁ।",
            summaryEn = "Safely bump versionCode/versionName and attach your upload keystore without storing passwords.",
            steps = listOf(
                GuideStep(
                    1,
                    "ଭର୍ସନ୍ ବଢ଼ାନ୍ତୁ",
                    "Bump Version Safely",
                    "ପ୍ରତ୍ୟେକ ନୂଆ Play Store ଅପଡେଟ୍ ପାଇଁ versionCode କୁ +1 ବଢ଼ାଇ Preview ଦେଖି Confirm କରନ୍ତୁ।",
                    "Increment versionCode by +1 for each Play release, inspect the diff preview, and confirm."
                ),
                GuideStep(
                    2,
                    "Keystore ଯୋଡ଼ନ୍ତୁ",
                    "Attach Upload Keystore",
                    "ଆପଣଙ୍କ .jks/.keystore ଫାଇଲ୍ ବାଛନ୍ତୁ। ପାସୱାର୍ଡ କେବେ ବି ସେଭ୍ କିମ୍ବା ଲଗ୍ ହୁଏ ନାହିଁ।",
                    "Pick your .jks/.keystore file and alias. Passwords are never saved to disk or logs."
                ),
                GuideStep(
                    3,
                    "ଗାର୍ଡରେଲ୍ ଯାଞ୍ଚ କରନ୍ତୁ",
                    "Check Guardrails",
                    "ସବୁ ଚେକ୍ ସବୁଜ (OK) ଅଛି କି ନାହିଁ ଦେଖନ୍ତୁ ଯେପରି Play Console ଅପଲୋଡ୍ ବିଫଳ ନ ହେବ।",
                    "Verify targetSdk 36, unchanged applicationId, and signing status are green before release."
                )
            )
        ),
        GuideScreenId.GITHUB_IMPORT to ScreenGuide(
            screenId = GuideScreenId.GITHUB_IMPORT,
            titleOdia = "GitHub ଇମ୍ପୋର୍ଟ ଗାଇଡ୍",
            titleEn = "GitHub Direct Import Guide",
            summaryOdia = "GitHub ରିପୋଜିଟୋରୀକୁ ସିଧା ଫୋନ୍ ୱାର୍କସ୍ପେସ୍‌କୁ ଆଣନ୍ତୁ।",
            summaryEn = "Download any public or private GitHub repository directly into PatchForge IDE.",
            steps = listOf(
                GuideStep(
                    1,
                    "Repo ଲିଙ୍କ୍ ଦିଅନ୍ତୁ",
                    "Enter Repo URL or Slug",
                    "owner/repo କିମ୍ବା ସମ୍ପୂର୍ଣ୍ଣ https://github.com/... ଲିଙ୍କ୍ ଲେଖନ୍ତୁ।",
                    "Type owner/repo or paste the full https://github.com/owner/repo URL."
                ),
                GuideStep(
                    2,
                    "ପ୍ରାଇଭେଟ୍ Repo ପାଇଁ PAT",
                    "Private Repos Use Encrypted PAT",
                    "ପ୍ରାଇଭେଟ୍ ରିପୋ ପାଇଁ Plugins & Build ରେ GitHub PAT ସେଭ୍ ଥିଲେ ତାହା ଆପେ ବ୍ୟବହାର ହେବ।",
                    "Private repos automatically use your AES-256-GCM encrypted GitHub PAT from Plugins."
                ),
                GuideStep(
                    3,
                    "ଅଫଲାଇନ୍‌ରେ କାମ କରନ୍ତୁ",
                    "Edit Offline Anytime",
                    "ଥରେ ଡାଉନଲୋଡ୍ ହୋଇଗଲେ ବିନା ଇଣ୍ଟରନେଟ୍‌ରେ ସମ୍ପୂର୍ଣ୍ଣ କୋଡ୍ ଏଡିଟ୍ ଓ ପ୍ୟାଚ୍ କରିପାରିବେ।",
                    "Once imported, the entire project lives privately on device for 100% offline editing."
                )
            )
        ),
        GuideScreenId.FEATURE_STORE to ScreenGuide(
            screenId = GuideScreenId.FEATURE_STORE,
            titleOdia = "ଫିଚର୍ ଓ ସ୍ନିପେଟ୍ ଷ୍ଟୋର୍ ଗାଇଡ୍",
            titleEn = "Feature & Snippet Store Guide",
            summaryOdia = "ଗୋଟିଏ କ୍ଲିକ୍‌ରେ ଲାଇବ୍ରେରୀ, ପରମିଶନ୍ ଏବଂ କୋଡ୍ ସ୍ନିପେଟ୍ ଯୋଡ଼ନ୍ତୁ।",
            summaryEn = "Inject verified Android dependencies, permissions, and Compose snippets in one tap.",
            steps = listOf(
                GuideStep(
                    1,
                    "ଟ୍ୟାବ୍ ବାଛନ୍ତୁ",
                    "Pick Libraries, Permissions, or Snippets",
                    "ଉପରେ ଥିବା ଟ୍ୟାବ୍ ରୁ Dependencies, Permissions କିମ୍ବା Code Snippets ବାଛନ୍ତୁ।",
                    "Switch between Dependencies, Manifest Permissions, and reusable Code Snippets."
                ),
                GuideStep(
                    2,
                    "ଲେଟେଷ୍ଟ ଭର୍ସନ୍ ରିଫ୍ରେଶ୍",
                    "Refresh Live Maven Versions",
                    "ଅନଲାଇନ୍ ଥିଲେ Refresh ଦବାଇ Maven Central ରୁ ନୂଆ ଭର୍ସନ୍ ଦେଖିପାରିବେ।",
                    "When online, tap Refresh to fetch the newest stable versions from Maven Central."
                ),
                GuideStep(
                    3,
                    "ସୁରକ୍ଷିତ 1-ଟ୍ୟାପ୍ ଇଞ୍ଜେକ୍ଟ",
                    "1-Tap Undoable Injection",
                    "Add ଦବାଇଲେ build.gradle.kts କିମ୍ବା AndroidManifest.xml ରେ ସଠିକ୍ ସ୍ଥାନରେ କୋଡ୍ ଯୋଡ଼ି ହେବ।",
                    "Every injection is wrapped in Atomic Undo so you can revert with one tap."
                )
            )
        ),
        GuideScreenId.XML_PREVIEW to ScreenGuide(
            screenId = GuideScreenId.XML_PREVIEW,
            titleOdia = "XML ଲାଇଭ୍ ପ୍ରିଭ୍ୟୁ ଗାଇଡ୍",
            titleEn = "XML Layout Preview Guide",
            summaryOdia = "ବିଲ୍ଡ ନ କରି ବି ଆପଣଙ୍କ XML ଲେଆଉଟ୍ ଛୋଟ ଫୋନ୍ ଓ ଟ୍ୟାବଲେଟ୍‌ରେ କିପରି ଦେଖାଯିବ ଦେଖନ୍ତୁ।",
            summaryEn = "Preview res/layout/*.xml offline across phone and tablet sizes with font scaling.",
            steps = listOf(
                GuideStep(
                    1,
                    "ସ୍କ୍ରିନ୍ ସାଇଜ୍ ବଦଳାନ୍ତୁ",
                    "Switch Device Frames",
                    "Small (360dp), Phone (411dp), କିମ୍ବା Tablet (800dp) ଚିପ୍ ଦବାଇ ରେସ୍ପନ୍ସିଭ୍ ଡିଜାଇନ୍ ପରଖନ୍ତୁ।",
                    "Tap Small, Phone, or Tablet chips to inspect responsive layout behavior."
                ),
                GuideStep(
                    2,
                    "Light/Dark ଓ Font Scale",
                    "Test Light/Dark & Accessibility Fonts",
                    "Light/Dark ଏବଂ 1.0x / 1.25x / 1.5x ଫଣ୍ଟ୍ ସାଇଜ୍ ବଦଳାଇ ଟେକ୍ସଟ୍ କଟିଯାଉଛି କି ଦେଖନ୍ତୁ।",
                    "Toggle Light/Dark surfaces and 1.0x–1.5x font scale to verify readability."
                ),
                GuideStep(
                    3,
                    "ଉଇଜେଟ୍ ଇନ୍‌ସ୍ପେକ୍ଟ କରନ୍ତୁ",
                    "Tap Any Widget to Inspect",
                    "ଯେକୌଣସି ବଟନ୍ କିମ୍ବା ଟେକ୍ସଟ୍ ଉପରେ ଟ୍ୟାପ୍ କରି ତାହାର id, width, height ଦେଖନ୍ତୁ।",
                    "Tap any rendered view to inspect its Android ID, layout dimensions, and text."
                )
            )
        ),
        GuideScreenId.WORKFLOW_PACKS to ScreenGuide(
            screenId = GuideScreenId.WORKFLOW_PACKS,
            titleOdia = "କଷ୍ଟମ୍ ୱାର୍କଫ୍ଲୋ ପ୍ୟାକ୍ ଗାଇଡ୍",
            titleEn = "Custom Workflow Packs Guide",
            summaryOdia = "GitHub CDN କିମ୍ବା ଲୋକଲ୍ ZIP ରୁ କଷ୍ଟମ୍ ବିଲ୍ଡ ୱାର୍କଫ୍ଲୋ ସୁରକ୍ଷିତ ଭାବେ ଲୋଡ୍ କରନ୍ତୁ।",
            summaryEn = "Import verified .zip build workflow packs from GitHub CDN (HTTPS) or local storage.",
            steps = listOf(
                GuideStep(
                    1,
                    "HTTPS CDN କିମ୍ବା Local ZIP",
                    "Import Online or Offline",
                    "ଅନଲାଇନ୍ ଥିଲେ GitHub/jsDelivr HTTPS ଲିଙ୍କ୍ ଦିଅନ୍ତୁ (ସର୍ବାଧିକ 25 MB), ନହେଲେ Local ZIP ବାଛନ୍ତୁ।",
                    "Paste a trusted GitHub/jsDelivr HTTPS URL (max 25 MB) or pick a local .zip file offline."
                ),
                GuideStep(
                    2,
                    "ସୁରକ୍ଷା ଯାଞ୍ଚ (SHA-256)",
                    "Built-In Safety Validation",
                    "PatchForge ଆପେ manifest.json, Zip-Slip ସୁରକ୍ଷା ଏବଂ ଇଚ୍ଛାଧୀନ SHA-256 ହ୍ୟାଶ୍ ଯାଞ୍ଚ କରେ।",
                    "PatchForge validates manifest.json, blocks path traversal, and verifies optional SHA-256."
                ),
                GuideStep(
                    3,
                    "ପ୍ରୋଜେକ୍ଟରେ Apply କରନ୍ତୁ",
                    "1-Click Apply to Project",
                    "Apply Workflow ଦବାଇଲେ .github/workflows/ ରେ ଫାଇଲ୍ ଯୋଡ଼ି ହେବ ଏବଂ 1-ଟ୍ୟାପ୍ Undo ମଧ୍ୟ ରହିବ।",
                    "Tap Apply to write .github/workflows/<name>.yml atomically with 1-tap Undo support."
                )
            )
        ),
        GuideScreenId.LOGCAT_VIEWER to ScreenGuide(
            screenId = GuideScreenId.LOGCAT_VIEWER,
            titleOdia = "ଲାଇଭ୍ Logcat ଓ କ୍ରାସ୍ ଭ୍ୟୁଅର୍ ଗାଇଡ୍",
            titleEn = "Live Logcat & Crash Viewer Guide",
            summaryOdia = "ଆପ୍ କ୍ରାସ୍ ଲାଇନ୍ ଖୋଜନ୍ତୁ, ସିଧା କୋଡ୍‌କୁ ଯାଆନ୍ତୁ, କିମ୍ବା Gemini ପାଇଁ କପି କରନ୍ତୁ।",
            summaryEn = "Filter live app logs, jump straight to crash lines, or copy a scrubbed report for Gemini.",
            steps = listOf(
                GuideStep(
                    1,
                    "Error ଫିଲ୍ଟର୍ ବାଛନ୍ତୁ",
                    "Filter by Severity",
                    "କେବଳ ଜରୁରୀ ତ୍ରୁଟି ଦେଖିବା ପାଇଁ W କିମ୍ବା E ଚିପ୍ ଦବାନ୍ତୁ ଏବଂ ସର୍ଚ୍ଚ ବକ୍ସ ବ୍ୟବହାର କରନ୍ତୁ।",
                    "Tap W or E chips to isolate warnings/errors, or search by tag and keyword."
                ),
                GuideStep(
                    2,
                    "କ୍ରାସ୍ ଲାଇନ୍‌ରେ ଟ୍ୟାପ୍ କରନ୍ତୁ",
                    "Tap Stacktrace to Jump",
                    "ଲାଲ୍ ରଙ୍ଗରେ ଥିବା (MainActivity.kt:42) ଭଳି ଲାଇନ୍‌ରେ ଟ୍ୟାପ୍ କଲେ ସିଧା ସେହି କୋଡ୍ ଖୋଲିଯିବ।",
                    "Tap any highlighted stacktrace line (e.g. MainActivity.kt:42) to open that exact line."
                ),
                GuideStep(
                    3,
                    "Gemini ପାଇଁ କପି କରନ୍ତୁ",
                    "Copy Error for Gemini",
                    "'Copy Error for Gemini' ଦବାଇ ପାସୱାର୍ଡ-ମୁକ୍ତ ରିପୋର୍ଟ କପି କରି Gemini ରେ ପେଷ୍ଟ କରନ୍ତୁ।",
                    "Tap Copy Error for Gemini to copy a secret-scrubbed crash summary ready to paste."
                )
            )
        ),
        GuideScreenId.SVG_STUDIO to ScreenGuide(
            screenId = GuideScreenId.SVG_STUDIO,
            titleOdia = "SVG ଷ୍ଟୁଡିଓ ଓ ଭେକ୍ଟର୍ ଗାଇଡ୍",
            titleEn = "SVG Studio & Vector Guide",
            summaryOdia = "ଫୋନ୍‌ରୁ .svg ଫାଇଲ୍ ଖୋଲି ରଙ୍ଗ ବଦଳାନ୍ତୁ ଏବଂ ୧-କ୍ଲିକ୍‌ରେ Android Vector Drawable ତିଆରି କରନ୍ତୁ।",
            summaryEn = "Import local .svg assets, inspect/edit tags offline, and export clean Android Vector XML.",
            steps = listOf(
                GuideStep(
                    1,
                    "SVG ଲୋଡ୍ କରନ୍ତୁ",
                    "Import or Pick Local SVG",
                    "Import .svg ଦବାଇ ଫୋନ୍‌ରୁ ଫାଇଲ୍ ବାଛନ୍ତୁ କିମ୍ବା ୱାର୍କସ୍ପେସ୍ / Sample SVG ଖୋଲନ୍ତୁ।",
                    "Tap Import .svg to open a local file, pick one from your project, or load the Sample SVG."
                ),
                GuideStep(
                    2,
                    "ରଙ୍ଗ ଓ ସାଇଜ୍ ବଦଳାନ୍ତୁ",
                    "Edit Tags & Properties",
                    "Tag Tree ରୁ <path>, <circle> କିମ୍ବା <rect> ବାଛି fill, stroke, opacity ଏବଂ viewBox ବଦଳାନ୍ତୁ।",
                    "Select any tag in the Tag Tree to adjust fill, stroke, opacity, or switch to Source XML."
                ),
                GuideStep(
                    3,
                    "Vector Drawable ସେଭ୍",
                    "1-Click → Vector Export",
                    "→ Vector ବଟନ୍ ଦବାଇଲେ res/drawable/ic_<name>.xml ରେ Atomic Undo ସହ ସେଭ୍ ହୋଇଯିବ।",
                    "Tap → Vector to save a sanitized Android Vector Drawable into res/drawable/ with Undo."
                )
            )
        ),
        GuideScreenId.SPLASH_STUDIO to ScreenGuide(
            screenId = GuideScreenId.SPLASH_STUDIO,
            titleOdia = "ସ୍ପ୍ଲାସ୍ ଷ୍ଟୁଡିଓ ଗାଇଡ୍ (Android 12+)",
            titleEn = "Splash Studio Guide (Android 12+)",
            summaryOdia = "ଆପ୍ ଖୋଲିବା ବେଳର ସୁନ୍ଦର Light ଓ Dark ସ୍ପ୍ଲାସ୍ ସ୍କ୍ରିନ୍ ବିନା କୋଡ୍ ତ୍ରୁଟିରେ ସେଟ୍ କରନ୍ତୁ।",
            summaryEn = "Design an Android 12+ Launch Screen with Light/Dark themes and safe MainActivity setup.",
            steps = listOf(
                GuideStep(
                    1,
                    "ଲୋଗୋ ଓ ଥିମ୍ ବାଛନ୍ତୁ",
                    "Pick Logo & Preview Light/Dark",
                    "App Icon ବ୍ୟବହାର କରନ୍ତୁ କିମ୍ବା ଲୋକଲ୍ ଫାଇଲ୍ ଅପଲୋଡ୍ କରି Light ଓ Dark ପ୍ରିଭ୍ୟୁ ଦେଖନ୍ତୁ।",
                    "Use your App Icon or upload a local logo, then toggle Light and Dark previews."
                ),
                GuideStep(
                    2,
                    "ସାଇଜ୍, ରଙ୍ଗ ଓ ଆନିମେସନ୍",
                    "Customize Colors & Exit Animation",
                    "Logo Size, Padding, Background ରଙ୍ଗ, Duration (0.8s) ଏବଂ Fade out ବାଛନ୍ତୁ।",
                    "Adjust size, padding, light/dark backgrounds, icon backdrop, duration, and Fade out."
                ),
                GuideStep(
                    3,
                    "ସୁରକ୍ଷିତ Auto-Setup",
                    "Apply with Atomic Undo",
                    "Apply ଦବାଇଲେ themes.xml, Manifest, core-splashscreen ଓ MainActivity ସୁରକ୍ଷିତ ଅପଡେଟ୍ ହେବ।",
                    "Tap Apply to generate Light/Dark themes and safely inject installSplashScreen() once."
                )
            )
        ),
        GuideScreenId.BUILD_FEATURES to ScreenGuide(
            screenId = GuideScreenId.BUILD_FEATURES,
            titleOdia = "ଆପ୍ ଓ ବିଲ୍ଡ ଫିଚର୍ସ ଗାଇଡ୍",
            titleEn = "App & Build Features Guide",
            summaryOdia = "applicationId, namespace, Java CI ଭର୍ସନ୍ ଏବଂ ViewBinding/R8 ସହଜରେ ସେଟ୍ କରନ୍ତୁ।",
            summaryEn = "Configure package IDs, GitHub CI Java version, ViewBinding, MultiDex, and R8 cleanly.",
            steps = listOf(
                GuideStep(
                    1,
                    "ପ୍ୟାକେଜ୍ ନାମ ଯାଞ୍ଚ",
                    "Set Valid Package IDs",
                    "com.company.myapp ଭଳି ସଠିକ୍ applicationId ଏବଂ namespace ଲେଖନ୍ତୁ।",
                    "Enter a valid reverse-domain applicationId and namespace (validated before saving)."
                ),
                GuideStep(
                    2,
                    "Java CI ଓ ବିଲ୍ଡ ଫ୍ଲାଗ୍",
                    "Choose Java Version & Features",
                    "GitHub CI ପାଇଁ Java 11/17/21 ବାଛନ୍ତୁ ଏବଂ ViewBinding, DataBinding, MultiDex ବା R8 ଅନ କରନ୍ତୁ।",
                    "Select Java 11/17/21 for CI and toggle View Binding, Data Binding, MultiDex, or R8 Minify."
                ),
                GuideStep(
                    3,
                    "Atomic Undo ସହ ସେଭ୍",
                    "Save Surgically to Gradle",
                    "Save ଦବାଇଲେ app/build.gradle.kts ର ଅନ୍ୟ କୋଡ୍ ନ ଭାଙ୍ଗି କେବଳ ଜରୁରୀ ସେଟିଂସ୍ ଅପଡେଟ୍ ହେବ।",
                    "Tap Save to update Gradle surgically with 1-tap Atomic Undo and sync Java version to CI."
                )
            )
        ),
        GuideScreenId.GITHUB_LIVE_WORKSPACE to ScreenGuide(
            screenId = GuideScreenId.GITHUB_LIVE_WORKSPACE,
            titleOdia = "GitHub ପ୍ରୋ ଲଗଇନ୍ ଓ ଲାଇଭ୍ ୱାର୍କସ୍ପେସ୍",
            titleEn = "GitHub Pro Login & Live Workspace",
            summaryOdia = "୧୫ ସେକେଣ୍ଡ୍ Quick Token କିମ୍ବା Device Code ରେ ସୁରକ୍ଷିତ ଲଗଇନ୍ କରି ସିଧା ରିପୋ, ବ୍ରାଞ୍ଚ୍ ଏବଂ Gists ଏଡିଟ୍ କରନ୍ତୁ।",
            summaryEn = "Sign in securely in 15 seconds via Quick Token or Device Code, inspect live scope health, and edit repos & Gists directly.",
            steps = listOf(
                GuideStep(
                    1,
                    "୧୫ ସେକେଣ୍ଡ୍ Quick Token ଲଗଇନ୍ (ସହଜ)",
                    "Quick Token Login (Recommended — 15s)",
                    "Account ଟ୍ୟାବ୍‌ରେ 'Generate Token on GitHub' ଦବାନ୍ତୁ — repo, workflow, gist ଓ read:user ଟିକ୍ ଆପେ ଲାଗିଥିବ। Token କପି କରି 'Paste' ଓ 'Sign In' ଦବାନ୍ତୁ।",
                    "In the Account tab, tap 'Generate Token on GitHub' with repo, workflow, gist & read:user pre-selected. Copy the token, tap Paste, and Sign In."
                ),
                GuideStep(
                    2,
                    "Device Code ଲଗଇନ୍ (ବିକଳ୍ପ)",
                    "OAuth Device Code Sign-In (Alternative)",
                    "Device Code ଟ୍ୟାବ୍‌ରେ ଆପଣଙ୍କ OAuth App Client ID ଦେଇ 'Start Device Login' ଦବାନ୍ତୁ, ୮-ଅକ୍ଷର କୋଡ୍ କପି କରି github.com/login/device ରେ ପେଷ୍ଟ କରନ୍ତୁ।",
                    "Switch to Device Code, enter your GitHub OAuth Client ID (Device Flow enabled), copy the 8-char code, and authorize at github.com/login/device."
                ),
                GuideStep(
                    3,
                    "ସ୍କୋପ୍ ହେଲ୍‌ଥ୍ ଓ API ଲିମିଟ୍ ଯାଞ୍ଚ",
                    "Check Live Scope Health & API Rate Limit",
                    "ଲଗଇନ୍ ପରେ ସବୁଜ repo, workflow, gist ପିଲ୍ ଏବଂ ବାକି API କଲ୍ ଦେଖାଯିବ। workflow ହଳଦିଆ ଥିଲେ Cloud APK ବିଲ୍ଡ ପାଇଁ ନୂଆ ଟୋକେନ୍ ନିଅନ୍ତୁ।",
                    "After sign-in, verify green repo, workflow, and gist pills plus remaining GitHub API calls. If workflow is missing, generate a fresh token for Cloud CI."
                ),
                GuideStep(
                    4,
                    "ସିଧା ଫାଇଲ୍ ଏଡିଟ୍, କମିଟ୍ ଓ Gists",
                    "Direct File Editing, Safe Commits & Gists",
                    "ରିପୋ ଓ ବ୍ରାଞ୍ଚ୍ ଖୋଲି ଫାଇଲ୍ ଏଡିଟ୍ କରନ୍ତୁ ଓ Save ଦବାଇ ସିଧା କମିଟ୍ କରନ୍ତୁ। ଅଫଲାଇନ୍ ହେଲେ ଆପଣଙ୍କ AES-256-GCM ସେସନ୍ କେବେ କଟିବ ନାହିଁ।",
                    "Browse repos, switch or create branches, edit files directly in Sora Editor, and manage Gists. Offline errors never wipe your encrypted session."
                )
            )
        ),
        GuideScreenId.EXTERNAL_PLUGIN_STORE to ScreenGuide(
            screenId = GuideScreenId.EXTERNAL_PLUGIN_STORE,
            titleOdia = "ଏକ୍ସଟର୍ଣ୍ଣାଲ୍ ପ୍ଲଗିନ୍ ଷ୍ଟୋର୍ ଗାଇଡ୍",
            titleEn = "External Plugin Store Guide",
            summaryOdia = "ଆପ୍ ସାଇଜ୍ ନ ବଢ଼ାଇ GitHub ରେଜିଷ୍ଟ୍ରି କିମ୍ବା ଅଫଲାଇନ୍ .zip ରୁ ଥିମ୍, ସ୍ନିପେଟ୍, ଗ୍ରାମାର୍ ଓ ୱେବ୍ ଟୁଲ୍ ପ୍ଲଗିନ୍ ଯୋଡ଼ନ୍ତୁ।",
            summaryEn = "Install Themes, Web Tools, Snippets, and Grammars on-demand from a GitHub registry or local .zip with zero APK bloat.",
            steps = listOf(
                GuideStep(
                    1,
                    "GitHub ରେଜିଷ୍ଟ୍ରି କିମ୍ବା .zip ରୁ ଇନ୍‌ଷ୍ଟଲ୍",
                    "Install from Registry or Local .zip",
                    "Explore ଟ୍ୟାବ୍‌ରେ ୧-ଟ୍ୟାପ୍‌ରେ ପ୍ଲଗିନ୍ ଇନ୍‌ଷ୍ଟଲ୍ କରନ୍ତୁ କିମ୍ବା '+' ଦବାଇ ଅଫଲାଇନ୍ .zip ଫାଇଲ୍ ଇମ୍ପୋର୍ଟ କରନ୍ତୁ।",
                    "Tap Download in Explore for 1-tap HTTPS install, or tap '+' to import any local plugin .zip completely offline."
                ),
                GuideStep(
                    2,
                    "ନିଜର ମାଗଣା GitHub ରେଜିଷ୍ଟ୍ରି ତିଆରି",
                    "Host Your Own Free GitHub Registry",
                    "GitHub ରିପୋରେ ଗୋଟିଏ registry.json ଫାଇଲ୍ ରଖି ⋮ > Custom Registry URL ରେ ତାହାର jsDelivr/GitHub HTTPS ଲିଙ୍କ୍ ଦିଅନ୍ତୁ।",
                    "Publish a registry.json on GitHub, then paste its HTTPS GitHub or jsDelivr link under ⋮ > Custom Registry URL."
                ),
                GuideStep(
                    3,
                    "ସ୍ୟାଣ୍ଡବକ୍ସ ଅନୁମତି ଓ ସୁରକ୍ଷା",
                    "Sandbox Permissions & Safety",
                    "ପ୍ରତ୍ୟେକ ପ୍ଲଗିନ୍‌ର ଅନୁମତି (editor.read/write) ସ୍ପଷ୍ଟ ଭାବେ ଦେଖାଯାଏ। କୌଣସି ପ୍ଲଗିନ୍ ଆପଣଙ୍କ GitHub ଟୋକେନ୍ ଦେଖିପାରିବ ନାହିଁ।",
                    "Inspect transparent permission badges before launching. Sandboxed plugins cannot access tokens, passwords, or device files."
                )
            )
        ),
        GuideScreenId.WELCOME_AND_BROWSER to ScreenGuide(
            screenId = GuideScreenId.WELCOME_AND_BROWSER,
            titleOdia = "ୱେଲ୍‌କମ୍ ଟ୍ୟାବ୍ ଓ ଫାଇଲ୍ ବ୍ରାଉଜର୍ ଗାଇଡ୍",
            titleEn = "Welcome Tab & File Browser Guide",
            summaryOdia = "ନୂଆ ଫାଇଲ୍, ନିକଟରେ ଖୋଲାଯାଇଥିବା ଫାଇଲ୍ ଏବଂ ବ୍ରେଡ୍‌କ୍ରମ୍ବ ଫୋଲ୍ଡର୍ ନ୍ୟାଭିଗେସନ୍ ସହଜରେ ବ୍ୟବହାର କରନ୍ତୁ।",
            summaryEn = "Jump straight into recent files, start a terminal, change themes, or browse folders with clickable breadcrumbs.",
            steps = listOf(
                GuideStep(
                    1,
                    "ୱେଲ୍‌କମ୍ ଷ୍ଟାର୍ଟ ସ୍କ୍ରିନ୍",
                    "Welcome Start Screen",
                    "ସବୁ ଟ୍ୟାବ୍ ବନ୍ଦ ଥିଲେ କିମ୍ବା ⋮ > Welcome ଟ୍ୟାପ୍ କଲେ ନୂଆ ଫାଇଲ୍, Recent Files (15) ଏବଂ Terminal ତୁରନ୍ତ ମିଳିବ।",
                    "Access New File, Recent Files (last 15), Terminal, Themes, and Plugins whenever no tab is open or via > Welcome."
                ),
                GuideStep(
                    2,
                    "ବ୍ରେଡ୍‌କ୍ରମ୍ବ ଫାଇଲ୍ ବ୍ରାଉଜର୍",
                    "Breadcrumb Path Navigation",
                    "ଉପରେ ଥିବା / workspace > app > src ପଥରେ ଟ୍ୟାପ୍ କରି ଯେକୌଣସି ଫୋଲ୍ଡର୍‌କୁ ତୁରନ୍ତ ଫେରନ୍ତୁ ଏବଂ '+' ଦବାଇ ନୂଆ ଫାଇଲ୍ ତିଆରି କରନ୍ତୁ।",
                    "Tap any breadcrumb segment to jump back up folders, search files live, or use '+' to create files and folders."
                ),
                GuideStep(
                    3,
                    "ସୁରକ୍ଷିତ SAF ଡକ୍ୟୁମେଣ୍ଟ୍ ଇମ୍ପୋର୍ଟ",
                    "Zero-Permission SAF Document Import",
                    "ରୁଟ୍ ଫୋଲ୍ଡର୍‌ରେ ଥିବା 'Select document (SAF)' ଦବାଇ ବିନା ଷ୍ଟୋରେଜ୍ ପରମିଶନ୍‌ରେ ଯେକୌଣସି ଫାଇଲ୍ ୱାର୍କସ୍ପେସ୍‌କୁ ଆଣନ୍ତୁ।",
                    "Tap Select document (SAF) at the workspace root to import any file safely without requesting broad storage permissions."
                )
            )
        ),
        GuideScreenId.INTERACTIVE_TERMINAL to ScreenGuide(
            screenId = GuideScreenId.INTERACTIVE_TERMINAL,
            titleOdia = "ଇଣ୍ଟରାକ୍ଟିଭ୍ ଟର୍ମିନାଲ୍ ଟ୍ୟାବ୍ ଗାଇଡ୍",
            titleEn = "Interactive Terminal Tab Guide",
            summaryOdia = "କୋଡ୍ ଟ୍ୟାବ୍ ପାଖରେ ସିଧା ଶେଲ୍ କମାଣ୍ଡ୍ ଚଲାନ୍ତୁ, ANSI ରଙ୍ଗ ଦେଖନ୍ତୁ ଏବଂ ଏକାଧିକ ଟର୍ମିନାଲ୍ ଖୋଲନ୍ତୁ।",
            summaryEn = "Run interactive shell commands inside your active workspace with ANSI color output, command history, and extra keys.",
            steps = listOf(
                GuideStep(
                    1,
                    "ଟର୍ମିନାଲ୍ ଟ୍ୟାବ୍ ଖୋଲନ୍ତୁ",
                    "Open One or More Terminal Tabs",
                    "⋮ > Interactive Terminal କିମ୍ବା > Terminal କମାଣ୍ଡ୍ ଦବାନ୍ତୁ। '+' ଦବାଇ Terminal 1, Terminal 2 ଖୋଲିପାରିବେ।",
                    "Launch via ⋮ > Interactive Terminal or Command Palette > Terminal. Tap '+' to open additional Terminal tabs."
                ),
                GuideStep(
                    2,
                    "Extra-Keys ଓ କମାଣ୍ଡ୍ ହିଷ୍ଟ୍ରି",
                    "Use Extra-Keys & Command History",
                    "ତଳେ ଥିବା Tab, Ctrl, Ctrl+C, Esc, |, /, ~, - ଏବଂ ↑/↓ ବଟନ୍ ଦବାଇ ପୂର୍ବ 50ଟି କମାଣ୍ଡ୍ ସହଜରେ ଚଲାନ୍ତୁ।",
                    "Use the tactile Extra-Keys bar for Tab, Ctrl+C, pipes, paths, and ↑/↓ navigation across your last 50 commands."
                ),
                GuideStep(
                    3,
                    "ଏରର୍ କପି ଓ ସୁରକ୍ଷିତ ବନ୍ଦ",
                    "Copy for Gemini & Clean Cleanup",
                    "କପି ବଟନ୍ ଦବାଇ ପାସୱାର୍ଡ-ମୁକ୍ତ ଟର୍ମିନାଲ୍ ଲଗ୍ Gemini ପାଇଁ କପି କରନ୍ତୁ। ଟ୍ୟାବ୍ ବନ୍ଦ କଲେ ପ୍ରୋସେସ୍ ଆପେ ବନ୍ଦ ହେବ।",
                    "Tap Copy to share secret-scrubbed logs with Gemini. Closing a Terminal tab cleanly terminates its shell process."
                )
            )
        ),
        GuideScreenId.LANGUAGE_MODES_PACK to ScreenGuide(
            screenId = GuideScreenId.LANGUAGE_MODES_PACK,
            titleOdia = "ଅତିରିକ୍ତ ଭାଷା ମୋଡ୍ ଓ ମୋଡ୍ ପିକର୍ ଗାଇଡ୍",
            titleEn = "Additional Language Modes & Picker Guide",
            summaryOdia = "ଆପ୍ ସାଇଜ୍ ନ ବଢ଼ାଇ 25+ ଅତିରିକ୍ତ ପ୍ରୋଗ୍ରାମିଂ ଭାଷା (YAML, Python, Rust, Makefile, CMake) ଯୋଡ଼ନ୍ତୁ।",
            summaryEn = "Unlock 25+ extra syntax modes via an external grammar_pack plugin and switch any file's mode in one tap.",
            steps = listOf(
                GuideStep(
                    1,
                    "25+ ଭାଷା ପ୍ୟାକ୍ ଇନ୍‌ଷ୍ଟଲ୍ କରନ୍ତୁ",
                    "Install the 25+ Language Modes Pack",
                    "Plugin Store > ⋮ > Export Language Modes Pack ZIP ଦବାଇ ସେଭ୍ କରନ୍ତୁ ଓ '+' ଦବାଇ ଅଫଲାଇନ୍ ଇମ୍ପୋର୍ଟ କରନ୍ତୁ।",
                    "In Plugin Store, open ⋮ > Export Language Modes Pack ZIP (25+) and import it with '+' — zero APK bloat!"
                ),
                GuideStep(
                    2,
                    "ସଠିକ୍ ଫାଇଲ୍ ନାମ ଚିହ୍ନଟ",
                    "Automatic Filename & Extension Matching",
                    "Makefile, CMakeLists.txt, Dockerfile, .gitignore ଏବଂ .yaml, .py, .rs, .sql, .dart ଆପେ ଚିହ୍ନଟ ହୁଏ।",
                    "Exact filenames (Makefile, Dockerfile, .gitignore) and 25+ extensions auto-detect syntax automatically."
                ),
                GuideStep(
                    3,
                    "୧-ଟ୍ୟାପ୍ ମାନୁଆଲ୍ ମୋଡ୍ ପରିବର୍ତ୍ତନ",
                    "1-Tap Manual Language Mode Override",
                    "ତଳ ବାର୍‌ରେ ଥିବା ଭାଷା ପିଲ୍ କିମ୍ବା > Change Language Mode ଦବାଇ ଯେକୌଣସି ଫାଇଲ୍‌ର ସିଣ୍ଟାକ୍ସ ବଦଳାନ୍ତୁ କିମ୍ବା Auto କରନ୍ତୁ।",
                    "Tap the language pill on the bottom status strip or run > Change Language Mode to override or reset to Auto."
                )
            )
        ),
        GuideScreenId.PROJECT_WIZARD to ScreenGuide(
            screenId = GuideScreenId.PROJECT_WIZARD,
            titleOdia = "ନୂଆ ଆଣ୍ଡ୍ରଏଡ୍ ପ୍ରୋଜେକ୍ଟ ୱିଜାର୍ଡ ଗାଇଡ୍",
            titleEn = "New Android Project Wizard Guide",
            summaryOdia = "ବିନା ଇଣ୍ଟରନେଟ୍‌ରେ ୧୦୦% ଅଫଲାଇନ୍‌ରେ Kotlin + Jetpack Compose କିମ୍ବା NDK ଆପ୍ ଢାଞ୍ଚା ତିଆରି କରନ୍ତୁ।",
            summaryEn = "Scaffold a clean Kotlin + Jetpack Compose Material 3 or C++ NDK Android project 100% offline.",
            steps = listOf(
                GuideStep(
                    1,
                    "ଟେମ୍ପଲେଟ୍ ବାଛନ୍ତୁ",
                    "Choose Your App Template",
                    "Empty Compose, Navigation Drawer, କିମ୍ବା NDK C++17 ଭିତରୁ ଆପଣଙ୍କ ଦରକାର ଅନୁସାରେ ଗୋଟିଏ ଟେମ୍ପଲେଟ୍ ବାଛନ୍ତୁ।",
                    "Select Empty Compose, Material 3 Starter, or C++17 NDK template based on your app needs."
                ),
                GuideStep(
                    2,
                    "ଆପ୍ ନାମ ଓ Package ID ଦିଅନ୍ତୁ",
                    "Set App Name & Valid Package ID",
                    "ଆପ୍‌ର ନାମ ଏବଂ com.yourname.myapp ଭଳି ସଠିକ୍ Package ID ଲେଖନ୍ତୁ (ସବୁ ଛୋଟ ଅକ୍ଷର ଓ ଅତି କମ୍‌ରେ ୨ଟି ଭାଗ)।",
                    "Enter your app display name and a valid reverse-domain Package ID (e.g. com.company.myapp)."
                ),
                GuideStep(
                    3,
                    "Min SDK ଓ Target SDK ଯାଞ୍ଚ",
                    "Verify Min & Target SDK (API 36)",
                    "Play Store ନିୟମ ପାଇଁ Target SDK 36 ଏବଂ ଅଧିକାଂଶ ଫୋନ୍ ପାଇଁ Min SDK 26 ରଖିବା ସବୁଠୁ ଭଲ।",
                    "Keep Target SDK 36 for Google Play compliance and Min SDK 26 for broad Android support."
                ),
                GuideStep(
                    4,
                    "ପ୍ରୋଜେକ୍ଟ ତିଆରି କରି କୋଡିଂ ଆରମ୍ଭ",
                    "Create & Open Workspace Instantly",
                    "'Create Project' ଦବାଇଲେ Gradle, Manifest ଓ MainActivity.kt ଆପେ ତିଆରି ହୋଇ ଏଡିଟର୍‌ରେ ଖୋଲିଯିବ।",
                    "Tap Create Project to generate Gradle, Manifest, and Kotlin starter files and open them right away."
                )
            )
        ),
        GuideScreenId.APP_ICON_GENERATOR to ScreenGuide(
            screenId = GuideScreenId.APP_ICON_GENERATOR,
            titleOdia = "ଆପ୍ ଆଇକନ୍ ଜେନେରେଟର୍ ଗାଇଡ୍",
            titleEn = "Direct-File App Icon Generator Guide",
            summaryOdia = "ଫୋନ୍‌ରେ ଥିବା PNG/JPG/WebP/SVG ଫଟୋରୁ ୧୦୦% ଅଫଲାଇନ୍‌ରେ ସବୁ ୫ଟି ଆଣ୍ଡ୍ରଏଡ୍ ଆଇକନ୍ ସାଇଜ୍ ତିଆରି କରନ୍ତୁ।",
            summaryEn = "Turn any local PNG, JPG, WebP, or SVG into all 5 mipmap densities plus Adaptive Icon XML offline.",
            steps = listOf(
                GuideStep(
                    1,
                    "ଲୋକଲ୍ ଫାଇଲ୍ କିମ୍ବା ଗ୍ୟାଲେରୀରୁ ବାଛନ୍ତୁ",
                    "Pick Local File or Gallery Photo",
                    "'Upload Local File' (PNG/JPG/WebP/SVG) କିମ୍ବା 'Pick from Gallery' ଦବାଇ ଆପଣଙ୍କ ଲୋଗୋ ବାଛନ୍ତୁ (କୌଣସି ଷ୍ଟୋରେଜ୍ ପରମିଶନ୍ ଦରକାର ନାହିଁ)।",
                    "Tap Upload Local File (PNG/JPG/WebP/SVG) or Gallery Picker — zero broad storage permissions needed."
                ),
                GuideStep(
                    2,
                    "୩ଟି ଲାଇଭ୍ ପ୍ରିଭ୍ୟୁ ଦେଖନ୍ତୁ",
                    "Check Squircle, Round & Home Previews",
                    "ଉପରେ ଥିବା ଲାଇଭ୍ ପ୍ରିଭ୍ୟୁରେ Launcher, Round ଏବଂ Home Screen ରେ ଆଇକନ୍ କଟିଯାଉଛି କି ନାହିଁ ଦେଖନ୍ତୁ।",
                    "Inspect the live Adaptive Squircle, Round, and Home Screen mockups to ensure nothing is clipped."
                ),
                GuideStep(
                    3,
                    "ସାଇଜ୍, ପ୍ୟାଡିଂ ଓ ବ୍ୟାକଗ୍ରାଉଣ୍ଡ୍ ରଙ୍ଗ",
                    "Tune Scale, Padding & Background Color",
                    "Scale, Padding, X/Y Offset ସ୍ଲାଇଡର୍ ଏବଂ ରଙ୍ଗ ଚିପ୍ ବ୍ୟବହାର କରି ଲୋଗୋକୁ ଠିକ୍ ମଝିରେ ସେଟ୍ କରନ୍ତୁ।",
                    "Use Scale, Padding, Offset sliders, and background color swatches to center your artwork cleanly."
                ),
                GuideStep(
                    4,
                    "୫ଟି Mipmap ସାଇଜ୍ ଓ XML ଜେନେରେଟ୍",
                    "Generate All 5 Densities + Adaptive XML",
                    "'Generate Icons' ଦବାଇଲେ mdpi ରୁ xxxhdpi ଏବଂ ic_launcher.xml ଆପେ ପ୍ରୋଜେକ୍ଟରେ ସେଭ୍ ହୋଇଯିବ।",
                    "Tap Generate Icons to write mdpi through xxxhdpi PNGs and adaptive ic_launcher.xml with Undo."
                )
            )
        ),
        GuideScreenId.PLUGIN_MANAGER to ScreenGuide(
            screenId = GuideScreenId.PLUGIN_MANAGER,
            titleOdia = "ବିଲ୍ଡ ଓ ପ୍ଲଗିନ୍ ଷ୍ଟୁଡିଓ ଗାଇଡ୍",
            titleEn = "Build & Plugin Studio Guide",
            summaryOdia = "ଅଫଲାଇନ୍ ARM64 ଟୁଲ୍‌ଚେନ୍ (JDK 17 + Android SDK), GitHub Cloud CI ଏବଂ ବିଲ୍ଟ-ଇନ୍ ପ୍ଲଗିନ୍ ନିୟନ୍ତ୍ରଣ କରନ୍ତୁ।",
            summaryEn = "Manage offline ARM64 OpenJDK/Android SDK toolchains, GitHub Actions CI fallback, and built-in plugins.",
            steps = listOf(
                GuideStep(
                    1,
                    "GitHub Live ପ୍ଲଗିନ୍ ଅନ/ଅଫ୍",
                    "Toggle GitHub Live Workspace Plugin",
                    "ଉପରେ ଥିବା ସ୍ୱିଚ୍ ଦବାଇ GitHub Live Workspace ପ୍ଲଗିନ୍ ଅନ/ଅଫ୍ କରନ୍ତୁ କିମ୍ବା ସିଧା Open ଦବାନ୍ତୁ।",
                    "Enable or disable the built-in GitHub Live Workspace plugin or tap Open to launch it directly."
                ),
                GuideStep(
                    2,
                    "ଅଫଲାଇନ୍ ARM64 ଟୁଲ୍‌ଚେନ୍ ଇନ୍‌ଷ୍ଟଲ୍",
                    "Install Offline ARM64 Toolchains",
                    "ଅନଲାଇନ୍ ଥିଲେ Check Releases > Download ଦବାନ୍ତୁ, କିମ୍ବା .tar.xz/.zip ଫାଇଲ୍ ଅଫଲାଇନ୍ ଇମ୍ପୋର୍ଟ କରନ୍ତୁ।",
                    "Fetch latest ARM64 OpenJDK 17 & Android SDK releases online, or import local .tar.xz/.zip archives offline."
                ),
                GuideStep(
                    3,
                    "GitHub Actions କ୍ଲାଉଡ୍ ବିଲ୍ଡ ସେଟ୍",
                    "Configure GitHub Actions Cloud Fallback",
                    "GitHub ଟ୍ୟାବ୍‌ରେ repo, branch ଓ workflow ଫାଇଲ୍ ସେଭ୍ କରନ୍ତୁ — ଫୋନ୍‌ରେ ଟୁଲ୍‌ଚେନ୍ ନ ଥିଲେ କ୍ଲାଉଡ୍‌ରେ APK/AAB ବିଲ୍ଡ ହେବ।",
                    "Save your owner/repo, branch, and workflow file in the GitHub tab for fast cloud APK/AAB compilation."
                ),
                GuideStep(
                    4,
                    "ବିଲ୍ଡ କନସୋଲ୍‌ରେ ଲାଇଭ୍ ପ୍ରୋଗ୍ରେସ୍ ଦେଖନ୍ତୁ",
                    "Monitor Live Logs in Build Console",
                    "ଉପରେ ଥିବା 'Console' ବଟନ୍ ଦବାଇ ଲାଇଭ୍ କମ୍ପାଇଲ୍ ଲଗ୍ ଦେଖନ୍ତୁ ଏବଂ ଏରର୍ ଲାଇନ୍‌ରେ ସିଧା ଟ୍ୟାପ୍ କରନ୍ତୁ।",
                    "Tap Console in the header anytime to stream live logs, cancel builds, or jump directly to errors."
                )
            )
        ),
        GuideScreenId.BUILD_CONSOLE to ScreenGuide(
            screenId = GuideScreenId.BUILD_CONSOLE,
            titleOdia = "ଲାଇଭ୍ ବିଲ୍ଡ କନସୋଲ୍ ଗାଇଡ୍",
            titleEn = "Live Build Console Guide",
            summaryOdia = "ରଙ୍ଗୀନ ବିଲ୍ଡ ଲଗ୍ ଦେଖନ୍ତୁ, ଭୁଲ୍ ଲାଇନ୍‌ରେ ସିଧା ଯାଆନ୍ତୁ, APK ଇନ୍‌ଷ୍ଟଲ୍ କରନ୍ତୁ କିମ୍ବା Gemini କୁ ଏରର୍ ପଠାନ୍ତୁ।",
            summaryEn = "Stream colorized Gradle/CI logs, tap compiler errors to jump to code, install APKs, or copy errors for Gemini.",
            steps = listOf(
                GuideStep(
                    1,
                    "ଲାଇଭ୍ ଲଗ୍ ଓ Cancel ନିୟନ୍ତ୍ରଣ",
                    "Stream Logs & Cancel Safely",
                    "ବିଲ୍ଡ ଚାଲିଥିବା ବେଳେ ପ୍ରତ୍ୟେକ ଧାଡ଼ି ରଙ୍ଗୀନ ଭାବେ ଦେଖାଯିବ। ଅଟକାଇବାକୁ ଚାହିଁଲେ ଉପରେ ଥିବା Cancel ଦବାନ୍ତୁ।",
                    "Watch real-time colorized logs (5,000-line ring buffer). Tap Cancel anytime to stop a local or GitHub CI run."
                ),
                GuideStep(
                    2,
                    "ଏରର୍ ଲାଇନ୍‌ରେ ଟ୍ୟାପ୍ କରି କୋଡ୍ ଖୋଲନ୍ତୁ",
                    "Tap Any Error Line to Jump to Code",
                    "ଲାଲ୍ ରଙ୍ଗରେ ଦେଖାଯାଉଥିବା Kotlin/Java/XML ଏରର୍ ଲାଇନ୍‌ରେ ଟ୍ୟାପ୍ କଲେ ସିଧା ସେହି ଫାଇଲ୍ ଓ ଲାଇନ୍ ଖୋଲିଯିବ।",
                    "Tap any red compiler or Gradle error line containing a filename and line number to open it in Sora Editor."
                ),
                GuideStep(
                    3,
                    "୧-ଟ୍ୟାପ୍ APK ଇନ୍‌ଷ୍ଟଲ୍ ଓ 16 KB ଯାଞ୍ଚ",
                    "1-Tap Install APK & Verify 16 KB ELF",
                    "ବିଲ୍ଡ ସଫଳ ହେଲେ 16 KB alignment ବ୍ୟାଜ୍ ଦେଖନ୍ତୁ ଏବଂ 'Install & Run' କିମ୍ବା 'Export' ଦବାନ୍ତୁ।",
                    "Once successful, review the 16 KB ELF alignment status badge and tap Install & Run or Export artifact."
                ),
                GuideStep(
                    4,
                    "Gemini ପାଇଁ ସୁରକ୍ଷିତ ଏରର୍ କପି",
                    "Copy Secret-Scrubbed Error for Gemini",
                    "ବିଲ୍ଡ ବିଫଳ ହେଲେ 'Copy Error for Gemini' ଦବାନ୍ତୁ — ଟୋକେନ୍/ପାସୱାର୍ଡ ହଟାଇ ସଫା ଏରର୍ କପି ହୋଇଯିବ।",
                    "If a build fails, tap Copy Error for Gemini to copy a secret-scrubbed report ready to paste into AI chat."
                )
            )
        ),
        GuideScreenId.COMMAND_PALETTE to ScreenGuide(
            screenId = GuideScreenId.COMMAND_PALETTE,
            titleOdia = "କମାଣ୍ଡ୍ ପ୍ୟାଲେଟ୍ ଓ କ୍ୱିକ୍ ଓପନ୍ ଗାଇଡ୍",
            titleEn = "Command Palette & Quick Open Guide",
            summaryOdia = "ସେକେଣ୍ଡ୍ ଭିତରେ ଯେକୌଣସି ଫାଇଲ୍ ଖୋଲନ୍ତୁ କିମ୍ବା '>' ଟାଇପ୍ କରି ଯେକୌଣସି IDE କମାଣ୍ଡ୍ ଚଲାନ୍ତୁ।",
            summaryEn = "Fuzzy-open any project file in milliseconds or prefix '>' to trigger any IDE command or external plugin.",
            steps = listOf(
                GuideStep(
                    1,
                    "ଫାଇଲ୍ ଖୋଜିବା (Files ମୋଡ୍)",
                    "Instant Fuzzy File Finder",
                    "କେବଳ ଫାଇଲ୍ ନାମର କିଛି ଅକ୍ଷର (ଯେପରି MainAct କିମ୍ବା strings) ଟାଇପ୍ କରନ୍ତୁ — ନିକଟରେ ଖୋଲା ଫାଇଲ୍ ଉପରେ ରହିବ।",
                    "Type a few letters of any filename (e.g. MainAct or build.gradle). Recently used files stay pinned at the top."
                ),
                GuideStep(
                    2,
                    "'>' ଦେଇ IDE କମାଣ୍ଡ୍ ଚଲାନ୍ତୁ",
                    "Run Any IDE Command with '>'",
                    "'> Commands' ଚିପ୍ ଦବାନ୍ତୁ କିମ୍ବା '>' ଲେଖନ୍ତୁ — Terminal, Build, GitHub, Language Mode, Plugin Store ସବୁ ମିଳିବ।",
                    "Tap '> Commands' or type '>' to run commands like > Terminal, > Change Language Mode, > GitHub, or > Welcome."
                ),
                GuideStep(
                    3,
                    "ଏକ୍ସଟର୍ଣ୍ଣାଲ୍ ପ୍ଲଗିନ୍ ତୁରନ୍ତ ଲଞ୍ଚ୍",
                    "Launch Installed Web Tool Plugins",
                    "ଇନ୍‌ଷ୍ଟଲ୍ ହୋଇଥିବା Web Tool ପ୍ଲଗିନ୍‌ଗୁଡ଼ିକ ଆପେ 'Plugin: <Name>' ଭାବରେ କମାଣ୍ଡ୍ ପ୍ୟାଲେଟ୍‌ରେ ଦେଖାଯାଏ।",
                    "Enabled external Web Tool plugins register automatically under '>' as 'Plugin: <Name>' for 1-tap launch."
                )
            )
        ),
        GuideScreenId.FILE_ACTIONS to ScreenGuide(
            screenId = GuideScreenId.FILE_ACTIONS,
            titleOdia = "ଫାଇଲ୍ ଓ ଟ୍ୟାବ୍ ପାୱାର୍ ଟୁଲ୍ସ ଗାଇଡ୍",
            titleEn = "File & Tab Power Tools Guide",
            summaryOdia = "Read-Only ଲକ୍, Pin Tab, Code Formatter, Smart Color Picker, Rename ଓ Share ଗୋଟିଏ ଜାଗାରେ।",
            summaryEn = "Control Read-Only lock, Word Wrap, Pin Tab, Format Code, Smart Color Picker, Snippets, and Sharing.",
            steps = listOf(
                GuideStep(
                    1,
                    "ଫାଇଲ୍ ସୂଚନା ଓ କ୍ୱିକ୍ ସ୍ୱିଚ୍",
                    "File Properties & Quick Toggles",
                    "ଉପରେ ଫାଇଲ୍ ସାଇଜ୍, ଲାଇନ୍ ସଂଖ୍ୟା, UTF-8 ଓ LF/CRLF ଦେଖନ୍ତୁ। Read-Only, Word Wrap ଓ Pin Tab ଅନ/ଅଫ୍ କରନ୍ତୁ।",
                    "Inspect byte size, line count, and line endings at the top, then toggle Read-Only, Word Wrap, or Pin Tab."
                ),
                GuideStep(
                    2,
                    "ଟ୍ୟାବ୍ ପରିଚାଳନା (Pin ସୁରକ୍ଷିତ)",
                    "Bulk Tab Cleanup (Pinned-Safe)",
                    "'Close Others', 'Close Left', କିମ୍ବା 'Close Right' ଦବାଇଲେ ପିନ୍ ହୋଇଥିବା ଟ୍ୟାବ୍ କେବେ ବନ୍ଦ ହେବ ନାହିଁ।",
                    "Use Close Others, Close Left, or Close Right to tidy tabs quickly — pinned tabs are always protected."
                ),
                GuideStep(
                    3,
                    "Code Format ଓ Smart Color Picker",
                    "Format Code & Insert Smart Colors",
                    "Format Code ଦବାଇ ଇଣ୍ଡେଣ୍ଟ୍ ସଜାଡ଼ନ୍ତୁ, କିମ୍ବା Smart Color Picker ରେ ରଙ୍ଗ ବାଛି #HEX / Color(0xFF...) ଇନସର୍ଟ କରନ୍ତୁ।",
                    "Auto-indent with Format Code, switch syntax mode, convert LF/CRLF, or insert HEX/Compose colors directly."
                ),
                GuideStep(
                    4,
                    "ସ୍ନିପେଟ୍, Rename ଓ Share",
                    "External Snippets, Rename & Share",
                    "ଇନ୍‌ଷ୍ଟଲ୍ ହୋଇଥିବା ସ୍ନିପେଟ୍ ଯୋଡ଼ନ୍ତୁ, ଫାଇଲ୍ ନାମ ବଦଳାନ୍ତୁ କିମ୍ବା ସିଧା ଅନ୍ୟ ଆପ୍‌ରେ ଫାଇଲ୍ ସେୟାର୍ କରନ୍ତୁ।",
                    "Insert external plugin snippets, jump to SVG Studio for .svg files, rename the file, or share its contents."
                )
            )
        ),
        GuideScreenId.SELECTION_TOOLS to ScreenGuide(
            screenId = GuideScreenId.SELECTION_TOOLS,
            titleOdia = "ଲାଇନ୍ ଜମ୍ପ୍, ସିଲେକ୍ଟ ଓ ସ୍ପ୍ଲିଟ୍ ଟୁଲ୍ସ ଗାଇଡ୍",
            titleEn = "Jump to Line, Select & Split Tools Guide",
            summaryOdia = "ବଡ଼ ଫାଇଲ୍‌ରେ ନିର୍ଦ୍ଦିଷ୍ଟ ଲାଇନ୍‌କୁ ଯାଆନ୍ତୁ, ଲାଇନ୍ ରେଞ୍ଜ୍ କପି କରନ୍ତୁ କିମ୍ବା ଫାଇଲ୍‌କୁ ୨–୨୦ ଭାଗରେ ବାଣ୍ଟି କପି କରନ୍ତୁ।",
            summaryEn = "Jump straight to any line number, copy exact line ranges, or split huge files into 2–20 clean parts for AI chat.",
            steps = listOf(
                GuideStep(
                    1,
                    "ନିର୍ଦ୍ଦିଷ୍ଟ ଲାଇନ୍‌କୁ ଜମ୍ପ୍ କରନ୍ତୁ",
                    "Jump to Any Line Number",
                    "'Jump to Line #' ବକ୍ସରେ ଲାଇନ୍ ନମ୍ବର୍ ଲେଖି 'Go' ଦବାଇଲେ କର୍ସର୍ ସିଧା ସେହି ଲାଇନ୍‌କୁ ଚାଲିଯିବ।",
                    "Enter any line number in Jump to Line # and tap Go to scroll the editor directly to that exact line."
                ),
                GuideStep(
                    2,
                    "ଲାଇନ୍ ରେଞ୍ଜ୍ ସିଲେକ୍ଟ ଓ କପି",
                    "Select & Copy Exact Line Ranges",
                    "From Line ଏବଂ To Line ନମ୍ବର୍ ଦେଇ 'Select' କିମ୍ବା 'Copy Range' ଦବାଇଲେ ଠିକ୍ ସେହି ଅଂଶ କପି ହେବ।",
                    "Type From and To line numbers, then tap Select in editor or Copy Range straight to your clipboard."
                ),
                GuideStep(
                    3,
                    "ବଡ଼ ଫାଇଲ୍‌କୁ ୨–୨୦ ଭାଗରେ ବାଣ୍ଟି କପି",
                    "Split Huge Files into 2–20 Copyable Parts",
                    "ସ୍ଲାଇଡର୍ ଦବାଇ ୨ ରୁ ୨୦ ଭାଗ ବାଛନ୍ତୁ — Part 1, Part 2 ବଟନ୍ ଦବାଇ ବଡ଼ କୋଡ୍‌କୁ ସହଜରେ Gemini ରେ ପେଷ୍ଟ କରନ୍ତୁ।",
                    "Drag the Split slider (2–20 parts) and tap Part 1, Part 2... to copy large files cleanly for AI chats."
                )
            )
        ),
        GuideScreenId.RUNNING_PROCESSES to ScreenGuide(
            screenId = GuideScreenId.RUNNING_PROCESSES,
            titleOdia = "ରନିଂ ପ୍ରୋସେସ୍ ଓ ମେମୋରୀ ମନିଟର୍ ଗାଇଡ୍",
            titleEn = "Running Processes & Memory Monitor Guide",
            summaryOdia = "JVM ଓ C++17 NDK ମେମୋରୀ ବ୍ୟବହାର ଦେଖନ୍ତୁ ଏବଂ ଚାଲୁଥିବା Build କିମ୍ବା Logcat କୁ ସୁରକ୍ଷିତ ଭାବେ ବନ୍ଦ କରନ୍ତୁ।",
            summaryEn = "Inspect live JVM and C++17 Native heap memory, verify native engine status, and stop background workers safely.",
            steps = listOf(
                GuideStep(
                    1,
                    "C++17 ଇଞ୍ଜିନ୍ ଓ RAM ବ୍ୟବହାର ଦେଖନ୍ତୁ",
                    "Monitor Live JVM & Native C++17 RAM",
                    "ଉପରେ ଥିବା କାର୍ଡ୍‌ରେ JVM Heap, Native Heap ଏବଂ 16 KB C++17 ଇଞ୍ଜିନ୍ ସକ୍ରିୟ ଅଛି କି ନାହିଁ ଦେଖନ୍ତୁ।",
                    "Review live JVM + Native heap MB usage and confirm the 16 KB aligned C++17 NDK engine is active."
                ),
                GuideStep(
                    2,
                    "ରିଫ୍ରେଶ୍ କରି ସଦ୍ୟତମ ତଥ୍ୟ ଦେଖନ୍ତୁ",
                    "Refresh Telemetry Anytime",
                    "ଉପରେ ଡାହାଣ ପାଖରେ ଥିବା ↻ Refresh ବଟନ୍ ଦବାଇ ବର୍ତ୍ତମାନର ମେମୋରୀ ଓ ଚାଲୁଥିବା ଟାସ୍କ ଅପଡେଟ୍ କରନ୍ତୁ।",
                    "Tap the top-right ↻ Refresh button anytime to take a fresh snapshot of heap memory and worker jobs."
                ),
                GuideStep(
                    3,
                    "ବ୍ୟାକଗ୍ରାଉଣ୍ଡ୍ ଜବ୍ ସୁରକ୍ଷିତ ବନ୍ଦ କରନ୍ତୁ",
                    "Safely Stop Build or Logcat Workers",
                    "ଚାଲୁଥିବା Build କିମ୍ବା Logcat ପାଖରେ ଥିବା ⏻ Stop ବଟନ୍ ଦବାଇ ଅନାବଶ୍ୟକ ବ୍ୟାକଗ୍ରାଉଣ୍ଡ୍ କାମ ତୁରନ୍ତ ବନ୍ଦ କରନ୍ତୁ।",
                    "Tap the ⏻ Stop control beside any running Build or Logcat worker to halt it cleanly and free resources."
                )
            )
        ),
        GuideScreenId.APP_LOCK_AND_SECURITY to ScreenGuide(
            screenId = GuideScreenId.APP_LOCK_AND_SECURITY,
            titleOdia = "ଆପ୍ ଲକ୍ ଓ ଆକାଉଣ୍ଟ୍ ସୁରକ୍ଷା ଗାଇଡ୍",
            titleEn = "App Lock & Account Security Guide",
            summaryOdia = "ଇଚ୍ଛାଧୀନ PIN ଓ Fingerprint/Face Lock ଲଗାଇ ଆପଣଙ୍କ କୋଡ୍ ଏବଂ GitHub ଟୋକେନ୍‌କୁ ସୁରକ୍ଷିତ ରଖନ୍ତୁ।",
            summaryEn = "Protect your code and GitHub session with an optional PBKDF2-encrypted PIN and native Biometric/Device Lock.",
            steps = listOf(
                GuideStep(
                    1,
                    "୪–୬ ଅଙ୍କ ବିଶିଷ୍ଟ ସୁରକ୍ଷିତ PIN ସେଟ୍ କରନ୍ତୁ",
                    "Set a 4–6 Digit Encrypted PIN",
                    "'Set PIN' ଦବାଇ ୪ ରୁ ୬ ଅଙ୍କର PIN ଦିଅନ୍ତୁ। PIN କେବେ ସାଧା ଟେକ୍ସଟ୍‌ରେ ସେଭ୍ ହୁଏ ନାହିଁ (PBKDF2 100k ହ୍ୟାଶ୍ ବ୍ୟବହାର ହୁଏ)।",
                    "Tap Set PIN to create a 4–6 digit PIN. It is never stored in plaintext — only a salted PBKDF2-SHA256 hash."
                ),
                GuideStep(
                    2,
                    "Fingerprint / Face / Screen Lock ଯୋଡ଼ନ୍ତୁ",
                    "Enable Biometric / Device Screen Lock",
                    "'Biometric / Screen Lock' ସ୍ୱିଚ୍ ଅନ କଲେ ଆପଣଙ୍କ ଫୋନ୍‌ର ଫିଙ୍ଗରପ୍ରିଣ୍ଟ୍ କିମ୍ବା ସ୍କ୍ରିନ୍ ଲକ୍‌ରେ ୧-ଟ୍ୟାପ୍‌ରେ ଖୋଲିବ।",
                    "Toggle Biometric / Screen Lock ON to unlock instantly using your phone's Fingerprint, Face, or device credential."
                ),
                GuideStep(
                    3,
                    "Auto-Lock ସମୟ ଓ 1-Tap Lock Now",
                    "Choose Auto-Lock Timeout & Lock Now",
                    "ଆପ୍ ମିନିମାଇଜ୍ କଲେ ତୁରନ୍ତ (Immediate), 1 ମିନିଟ୍ କିମ୍ବା 5 ମିନିଟ୍ ପରେ ଆପେ ଲକ୍ ହେବାକୁ ବାଛନ୍ତୁ, କିମ୍ବା 'Lock Now' ଦବାନ୍ତୁ।",
                    "Pick Immediate, 1 min, or 5 min auto-lock timeout when leaving the app, or tap Lock Now anytime."
                ),
                GuideStep(
                    4,
                    "୫ ଭୁଲ୍ ଚେଷ୍ଟା ସୁରକ୍ଷା ଓ PIN ଭୁଲିଗଲେ",
                    "Brute-Force Lockout & Safe PIN Recovery",
                    "୫ ଥର ଭୁଲ୍ PIN ଦେଲେ ୩୦ ସେକେଣ୍ଡ୍ ଲକ୍ ହୁଏ। PIN ଭୁଲିଗଲେ 'Forgot PIN?' ଦବାଇ PIN ରିସେଟ୍ ଓ GitHub ସାଇନ୍-ଆଉଟ୍ କରିପାରିବେ (ଆପଣଙ୍କ କୋଡ୍ ସୁରକ୍ଷିତ ରହିବ)।",
                    "5 wrong PIN tries trigger a 30s cooldown. If forgotten, 'Forgot PIN?' clears the PIN & signs out GitHub while keeping local code safe."
                )
            )
        ),
        GuideScreenId.WEB_AND_MARKDOWN_PREVIEW to ScreenGuide(
            screenId = GuideScreenId.WEB_AND_MARKDOWN_PREVIEW,
            titleOdia = "HTML/JS ଓ Markdown ଲାଇଭ୍ ପ୍ରିଭ୍ୟୁ ଗାଇଡ୍",
            titleEn = "HTML/JS & Markdown Live Preview Guide",
            summaryOdia = "ଆପଣଙ୍କ ୱେବ୍ ପେଜ୍ (.html) ଏବଂ ଡକ୍ୟୁମେଣ୍ଟ୍ (.md) କୁ ତୁରନ୍ତ ଫୋନ୍ ଓ ଟ୍ୟାବଲେଟ୍ ଫ୍ରେମ୍‌ରେ ଚଲାଇ ଦେଖନ୍ତୁ।",
            summaryEn = "Preview .html/.htm web pages with a built-in JS Console and view XSS-safe .md Markdown documents in Dark or Light mode.",
            steps = listOf(
                GuideStep(
                    1,
                    "HTML/CSS/JS ଲାଇଭ୍ ପ୍ରିଭ୍ୟୁ ଖୋଲନ୍ତୁ",
                    "Launch HTML/CSS/JS Live Preview",
                    "ଯେକୌଣସି .html ଫାଇଲ୍ ଖୋଲି ତଳେ ଥିବା 'Preview HTML' ଚିପ୍ କିମ୍ବା କମାଣ୍ଡ୍ ପ୍ୟାଲେଟ୍ (> Preview HTML) ଦବାନ୍ତୁ।",
                    "Open any .html or .htm file and tap the bottom 'Preview HTML' chip or run '> Preview HTML' in Command Palette."
                ),
                GuideStep(
                    2,
                    "ଡିଭାଇସ୍ ଫ୍ରେମ୍ ଓ JS କନସୋଲ୍ ଯାଞ୍ଚ କରନ୍ତୁ",
                    "Switch Device Frames & Inspect JS Console",
                    "360dp, 411dp, 800dp କିମ୍ବା Full ଫ୍ରେମ୍ ବଦଳାଇ ରେସ୍ପନ୍ସିଭ୍ ଡିଜାଇନ୍ ଦେଖନ୍ତୁ। 'Console' ଖୋଲି console.log ଓ JS ତ୍ରୁଟି କପି କରନ୍ତୁ।",
                    "Test responsive layouts with 360dp, 411dp, 800dp, or Full width frames, and expand 'Console' to view or copy JS logs and errors."
                ),
                GuideStep(
                    3,
                    "Markdown (.md) ପ୍ରିଭ୍ୟୁ ଓ ଡାର୍କ/ଲାଇଟ୍ ମୋଡ୍",
                    "Read Markdown Safely in Dark or Light Mode",
                    "README.md ପରି ଫାଇଲ୍ ପାଇଁ 'Preview MD' ଦବାନ୍ତୁ। ଟେବୁଲ୍, ଚେକ୍‌ଲିଷ୍ଟ୍, କୋଡ୍ ବ୍ଲକ୍ ଓ ଓଡ଼ିଆ ଅକ୍ଷର ସୁରକ୍ଷିତ ଭାବେ ଦେଖାଯିବ।",
                    "Tap 'Preview MD' on any .md file to render headings, tables, checklists, code blocks, and Odia UTF-8 text with XSS protection."
                )
            )
        ),
        GuideScreenId.EDITOR_SMART_EXTRAS to ScreenGuide(
            screenId = GuideScreenId.EDITOR_SMART_EXTRAS,
            titleOdia = "ସ୍ମାର୍ଟ ଏଡିଟର୍ ଓ କଷ୍ଟମ୍ କ୍ୱିକ୍ ବାର୍ ଗାଇଡ୍",
            titleEn = "Editor Smart Extras & Custom Quick Bar Guide",
            summaryOdia = "Rainbow Brackets, Inline Color Chips, Emmet, Tag Auto-Rename ଏବଂ ନିଜ ପସନ୍ଦର Quick Bar କୀ ସେଟ୍ କରନ୍ତୁ।",
            summaryEn = "Speed up mobile coding with Rainbow Brackets, clickable Color Chips, Emmet expansion, paired Tag Rename, and customizable Quick Bar keys.",
            steps = listOf(
                GuideStep(
                    1,
                    "Rainbow Brackets ଓ Inline Color Chips",
                    "Use Rainbow Brackets & Inline Color Chips",
                    "ତଳେ ଥିବା '{ }' ପିଲ୍‌ରେ ବ୍ରାକେଟ୍ ଡେପ୍ଥ୍ ଓ ଭୁଲ୍ ବ୍ରାକେଟ୍ ଦେଖନ୍ତୁ। କୋଡ୍‌ରେ #HEX କିମ୍ବା Color(0xFF...) ଥିଲେ ଉପରେ ଦେଖାଯାଉଥିବା ରଙ୍ଗ ଚିପ୍ ଦବାଇ ରଙ୍ଗ ବଦଳାନ୍ତୁ।",
                    "Watch live bracket depth and unmatched counts in the '{ }' pill. Tap any detected #HEX or Color(0xFF...) swatch chip to pick and replace colors atomically."
                ),
                GuideStep(
                    2,
                    "⚡ Emmet ଓ Tag Auto-Rename ବ୍ୟବହାର କରନ୍ତୁ",
                    "Expand Emmet & Rename Paired Tags",
                    "HTML/XML ରେ 'ul>li*3' କିମ୍ବା '!' ଲେଖି '⚡Emmet' ଦବାନ୍ତୁ। ଟ୍ୟାଗ୍ ନାଁ ବଦଳାଇବାକୁ File Actions କିମ୍ବା '> Rename Tag' ବ୍ୟବହାର କରନ୍ତୁ।",
                    "Type '!' or 'ul>li*3' in HTML/XML and tap '⚡Emmet' to expand instantly. Use '> Rename Tag' to rename both opening and closing tags together."
                ),
                GuideStep(
                    3,
                    "ନିଜ ପସନ୍ଦର Quick Symbol Bar ସଜାନ୍ତୁ",
                    "Customize Quick Symbol Bar Keys & Presets",
                    "ତଳେ ଥିବା '⚙ Keys' ଦବାଇ Kotlin, Web କିମ୍ବା C++ ପ୍ରିସେଟ୍ ବାଛନ୍ତୁ, ନୂଆ କୀ ଯୋଡ଼ନ୍ତୁ କିମ୍ବା ↑/↓ ଦବାଇ କ୍ରମ ବଦଳାନ୍ତୁ।",
                    "Tap '⚙ Keys' to pick Kotlin/Android, Web HTML/CSS/JS, or C++ NDK presets, add custom symbols, or reorder keys with ↑/↓."
                )
            )
        ),
        GuideScreenId.LSP_CLIENT to ScreenGuide(
            screenId = GuideScreenId.LSP_CLIENT,
            titleOdia = "LSP ଲାଙ୍ଗୁଏଜ୍ ସର୍ଭର୍ କ୍ଲାଏଣ୍ଟ୍ ଗାଇଡ୍",
            titleEn = "Opt-In LSP 3.17 Client Guide",
            summaryOdia = "ଲୋକାଲ୍ Termux କିମ୍ବା ARM64 LSP ସର୍ଭର୍ ସହ ଯୋଡ଼ି ଲାଇଭ୍ ଡାଇଗ୍ନୋଷ୍ଟିକ୍ସ, ହୋଭର୍ ଓ କୋଡ୍ କମ୍ପ୍ଲିସନ୍ ପାଆନ୍ତୁ।",
            summaryEn = "Connect optionally to a local TCP (127.0.0.1) or Stdio Language Server using JSON-RPC 2.0 for live diagnostics, hover, and completions.",
            steps = listOf(
                GuideStep(
                    1,
                    "ଇଚ୍ଛାଧୀନ LSP ସ୍ୱିଚ୍ ଅନ କରନ୍ତୁ",
                    "Enable the Opt-In LSP Client",
                    "LSP ଡିଫଲ୍ଟ୍ ଭାବେ OFF ଥାଏ। '> LSP Settings' ଖୋଲି 'Enable Opt-In LSP Client' ସ୍ୱିଚ୍ ଅନ କରନ୍ତୁ ଏବଂ ଭାଷା ବାଛନ୍ତୁ।",
                    "LSP is OFF by default for zero overhead. Open '> LSP Settings', toggle Enable ON, and pick your target language."
                ),
                GuideStep(
                    2,
                    "TCP (127.0.0.1) କିମ୍ବା Stdio କମାଣ୍ଡ୍ ଦିଅନ୍ତୁ",
                    "Choose Loopback TCP or Local Stdio Transport",
                    "ସୁରକ୍ଷା ପାଇଁ 127.0.0.1:<port> ବ୍ୟବହାର କରନ୍ତୁ କିମ୍ବା Termux/ARM64 ର stdio କମାଣ୍ଡ୍ (ଯଥା pylsp, clangd) ଦେଇ 'Connect' ଦବାନ୍ତୁ।",
                    "Connect safely via loopback 127.0.0.1:<port> or enter a local stdio command (e.g., pylsp or clangd) and tap Connect."
                ),
                GuideStep(
                    3,
                    "ଲାଇଭ୍ ଡାଇଗ୍ନୋଷ୍ଟିକ୍ସ, Hover ଓ Completions",
                    "Inspect Diagnostics, Hover & Completions",
                    "ସର୍ଭର୍ ଯୋଡ଼ି ହେଲେ କୋଡ୍ ତ୍ରୁଟି Alerts ଟ୍ୟାବ୍‌ରେ ଦେଖାଯିବ। କର୍ସର୍ ସ୍ଥାନରେ 'Hover at Cursor' କିମ୍ବା 'Completions' ଚେଷ୍ଟା କରନ୍ତୁ।",
                    "Published diagnostics appear in the Alerts tab automatically. Tap 'Hover at Cursor' or 'Completions' anytime while connected."
                )
            )
        ),
        GuideScreenId.ALPINE_LINUX_TERMINAL to ScreenGuide(
            screenId = GuideScreenId.ALPINE_LINUX_TERMINAL,
            titleOdia = "୧-ଟ୍ୟାପ୍ Alpine Linux ଟର୍ମିନାଲ୍ ଗାଇଡ୍",
            titleEn = "1-Tap On-Demand Alpine Linux Guide",
            summaryOdia = "ଆପ୍ ସାଇଜ୍ ନ ବଢ଼ାଇ ~3.5 MB Alpine Linux ଡାଉନଲୋଡ୍ କରି apk add (nodejs, python3, git) ଚଲାନ୍ତୁ।",
            summaryEn = "Download official ARM64 alpine-minirootfs (~3.5 MB) on demand into app storage and launch a proot Linux shell with automatic fallback.",
            steps = listOf(
                GuideStep(
                    1,
                    "Setup Alpine Linux ଦବାନ୍ତୁ",
                    "Tap 'Setup Alpine' in Terminal",
                    "ଟର୍ମିନାଲ୍ ଟ୍ୟାବ୍ ଉପରେ ଥିବା 'Setup Alpine' ବଟନ୍ ଦବାନ୍ତୁ। ଏହା ଅଫିସିଆଲ୍ HTTPS Alpine ARM64 rootfs (~3.5 MB) ଡାଉନଲୋଡ୍ କରି DNS ଓ apk repositories ସେଟ୍ କରିବ।",
                    "Tap 'Setup Alpine' in the Terminal header (or run '> Setup Alpine Linux'). It downloads the official HTTPS alpine-minirootfs (~3.5 MB) and configures DNS & apk repositories."
                ),
                GuideStep(
                    2,
                    "proot ଶେଲ୍ ଓ Android W^X ସୁରକ୍ଷା",
                    "Launch Alpine Shell (with Auto Fallback)",
                    "'Alpine Shell' ଦବାଇ proot ରେ root@localhost ଖୋଲନ୍ତୁ ଏବଂ 'apk add nodejs python3 git' ଚଲାନ୍ତୁ। ଯଦି Android 14–16 W^X proot କୁ ଅଟକାଏ, ଟର୍ମିନାଲ୍ ଆପେ /system/bin/sh ରେ ଚାଲିବ।",
                    "Tap 'Alpine Shell' to enter root@localhost via proot and run 'apk add nodejs python3 git'. If Android 14–16 W^X blocks proot execution, it automatically falls back to /system/bin/sh with a clear notice."
                ),
                GuideStep(
                    3,
                    "୧-ଟ୍ୟାପ୍ Reset / Uninstall",
                    "1-Tap Clean Uninstall Anytime",
                    "ଷ୍ଟୋରେଜ୍ ଖାଲି କରିବାକୁ ଟର୍ମିନାଲ୍ ବାର୍‌ରେ ଥିବା 'Reset' ଦବାଇ ସମ୍ପୂର୍ଣ୍ଣ Alpine Linux ଫୋଲ୍ଡର୍ ସଫା କରିପାରିବେ।",
                    "Tap 'Reset' in the Alpine strip anytime to cleanly delete filesDir/alpine/ and reclaim all disk space."
                )
            )
        ),
        GuideScreenId.REMOTE_FTP_SFTP to ScreenGuide(
            screenId = GuideScreenId.REMOTE_FTP_SFTP,
            titleOdia = "ରିମୋଟ୍ FTP / FTPS / SFTP ସର୍ଭର୍ ଗାଇଡ୍",
            titleEn = "Native FTP / FTPS / SFTP Client Guide",
            summaryOdia = "ଆପଣଙ୍କ VPS କିମ୍ବା ୱେବ୍ ସର୍ଭର୍ ଫାଇଲ୍ ସିଧା Sora Editor ରେ ଖୋଲନ୍ତୁ, ଏଡିଟ୍ କରନ୍ତୁ ଏବଂ ସର୍ଭର୍‌ରେ ସେଭ୍ କରନ୍ତୁ।",
            summaryEn = "Connect to SFTP (SSH), FTPS (TLS), or FTP servers with AES-256-GCM encrypted credentials and edit remote files directly in Sora Editor.",
            steps = listOf(
                GuideStep(
                    1,
                    "ସୁରକ୍ଷିତ ସର୍ଭର୍ ପ୍ରୋଫାଇଲ୍ ଯୋଡ଼ନ୍ତୁ",
                    "Add an SFTP, FTPS, or FTP Server",
                    "'> Remote FTP / SFTP' ଖୋଲି '+' ଦବାନ୍ତୁ। SFTP (Port 22), FTPS କିମ୍ବା FTP ବାଛନ୍ତୁ। ପାସୱାର୍ଡ ଓ SSH Private Key Android Keystore AES-256-GCM ରେ ଏନକ୍ରିପ୍ଟ ହୋଇ ରହେ।",
                    "Open '> Remote FTP / SFTP' and tap '+'. Pick SFTP (port 22), FTPS, or FTP. Passwords and SSH PEM private keys are encrypted via hardware-backed AES-256-GCM."
                ),
                GuideStep(
                    2,
                    "ଫୋଲ୍ଡର୍ ବ୍ରାଉଜ୍ କରି Sora Editor ରେ ଖୋଲନ୍ତୁ",
                    "Browse Directories & Edit Directly",
                    "ସର୍ଭର୍ କାର୍ଡ୍‌ରେ ଟ୍ୟାପ୍ କରି ବ୍ରେଡ୍‌କ୍ରମ୍ବ ଫୋଲ୍ଡର୍ ଦେଖନ୍ତୁ। ଯେକୌଣସି କୋଡ୍ ଫାଇଲ୍‌ରେ ଟ୍ୟାପ୍ କଲେ 'SFTP • host:/path' ଟ୍ୟାବ୍‌ରେ ଖୋଲିବ।",
                    "Tap a saved server to browse with clickable breadcrumbs. Tap any text/code file to open it directly in Sora Editor with an 'SFTP • host:/path' tab badge."
                ),
                GuideStep(
                    3,
                    "ସିଧା ସର୍ଭର୍‌ରେ ସେଭ୍ ଓ ଅପଲୋଡ୍ କରନ୍ତୁ",
                    "Save Back to Server or Upload Local Files",
                    "Save ଦବାଇଲେ ଫାଇଲ୍ ସିଧା ସର୍ଭର୍‌ରେ ଅପଡେଟ୍ ହେବ (ଓଡ଼ିଆ UTF-8 NFC + ZWJ ସୁରକ୍ଷିତ)। New File, New Folder, Upload Local ଓ Delete ମଧ୍ୟ ଉପଲବ୍ଧ।",
                    "Tap Save in the editor to push changes straight back to the server (preserving Odia UTF-8 NFC + ZWJ/ZWNJ), or use Upload Local, New File, New Folder, and confirmed Delete."
                )
            )
        ),
        GuideScreenId.ACODE_COMPAT_PLUGINS to ScreenGuide(
            screenId = GuideScreenId.ACODE_COMPAT_PLUGINS,
            titleOdia = "Acode ପ୍ଲଗିନ୍ କମ୍ପାଟିବିଲିଟି (Beta) ଗାଇଡ୍",
            titleEn = "Acode JS Plugin Compatibility (Beta) Guide",
            summaryOdia = "ସାଧାରଣ Acode .zip (main.js) ଫର୍ମାଟର୍ ଓ ୟୁଟିଲିଟି ପ୍ଲଗିନ୍‌ଗୁଡ଼ିକୁ ସୁରକ୍ଷିତ ସ୍ୟାଣ୍ଡବକ୍ସରେ ଚଲାନ୍ତୁ।",
            summaryEn = "Import standard Acode-format .zip plugins (plugin.json with 'main': 'main.js') and run formatters safely inside CodeForge's zero-secret sandbox.",
            steps = listOf(
                GuideStep(
                    1,
                    "Sample Acode ZIP କିମ୍ବା ନିଜ .zip ଇମ୍ପୋର୍ଟ କରନ୍ତୁ",
                    "Export Sample or Import Any Acode .zip",
                    "Plugin Store > ⋮ > 'Export Sample Acode-Format Plugin ZIP' ଦବାଇ ପରୀକ୍ଷା କରନ୍ତୁ, କିମ୍ବା '+' ଦବାଇ Acode .zip ଇମ୍ପୋର୍ଟ କରନ୍ତୁ (.dex/.so ବ୍ଲକ୍ ରହେ)।",
                    "Try Plugin Store > ⋮ > 'Export Sample Acode-Format Plugin ZIP', or tap '+' to import a standard Acode .zip. Zip-Slip and .dex/.jar/.so binaries remain strictly blocked."
                ),
                GuideStep(
                    2,
                    "କେଉଁ Acode API କାମ କରେ (ସତ୍ୟ ସୂଚନା)",
                    "Supported Shimmed APIs (Honest Scope)",
                    "acode.setPluginInit, registerFormatter, alert/confirm/prompt, toast() ଓ editorManager.activeFile କାମ କରେ। ସୁରକ୍ଷା ପାଇଁ Cordova/Node API ବନ୍ଦ ରହେ।",
                    "Shims acode.setPluginInit/Unmount, registerFormatter, alert/confirm/prompt, toast(), and editorManager.activeFile (Atomic Undo). Native Cordova/Node APIs remain blocked for security."
                ),
                GuideStep(
                    3,
                    "୧-ଟ୍ୟାପ୍ Format with Plugin",
                    "Run Formatters via Command Palette",
                    "କୋଡ୍ ଫର୍ମାଟ୍ କରିବାକୁ Command Palette ରେ '> Format with Plugin' ଚଲାନ୍ତୁ କିମ୍ବା ପ୍ଲଗିନ୍ ଖୋଲି 'Format' ଦବାନ୍ତୁ।",
                    "Run '> Format with Plugin' from Command Palette or tap 'Format' inside the plugin sheet to format your active file with 1-tap Atomic Undo."
                )
            )
        ),
        GuideScreenId.GUIDED_TEST_APK_WIZARD to ScreenGuide(
            screenId = GuideScreenId.GUIDED_TEST_APK_WIZARD,
            titleOdia = "୪-ଷ୍ଟେପ୍ ଗାଇଡେଡ୍ 1-Click Test APK",
            titleEn = "Guided 4-Step 1-Click Test APK Wizard",
            summaryOdia = "କୌଣସି ଜଟିଳ YAML କିମ୍ବା ସେଟିଂସ୍ ବିନା ୪ଟି ସହଜ ଷ୍ଟେପ୍‌ରେ ଆପଣଙ୍କ ଆପ୍‌ର APK ତିଆରି କରି ଫୋନ୍‌ରେ ଚଲାନ୍ତୁ।",
            summaryEn = "Build and install a real testable Android APK on your phone in 4 guided steps with zero manual YAML editing.",
            steps = listOf(
                GuideStep(
                    1,
                    "Step 1: GitHub ରେ ଲଗ୍‌ଇନ୍ କରନ୍ତୁ",
                    "Step 1: Guided GitHub Login Check",
                    "8-ଅକ୍ଷର କୋଡ୍ (Device Flow) କିମ୍ବା Personal Access Token (PAT) ପେଷ୍ଟ କରି ଲଗ୍‌ଇନ୍ କରନ୍ତୁ। ଭିତରେ ଥିବା '30-Second PAT Guide' ଦେଖି ୩୦ ସେକେଣ୍ଡରେ ଟୋକେନ୍ ବନାଇପାରିବେ।",
                    "Sign in with GitHub Device Flow (8-char code) or paste a Personal Access Token using the built-in 30-Second PAT Guide. Tokens are encrypted with AES-256-GCM."
                ),
                GuideStep(
                    2,
                    "Step 2: Private Repo ଓ ଅଟୋ-Sync",
                    "Step 2: Zero-Touch Private Repo & Workflow",
                    "ଆପ୍ ନିଜେ ଏକ ସୁରକ୍ଷିତ Private Repo ନାମ (codeforge-<app>) ସଜେଷ୍ଟ କରିବ। ୧-ଟ୍ୟାପ୍ ଦବାଇଲେ କୋଡ୍, PNG ଆଇକନ୍ ଓ Java 21 / SDK 36 ବିଲ୍ଡ ଫାଇଲ୍ ଆପେ Sync ହୋଇଯିବ।",
                    "Confirm the suggested private repo name (codeforge-<project-slug>). One tap creates the private repo, syncs code + binary PNG icons, and writes the Java 21 + SDK 36 workflow."
                ),
                GuideStep(
                    3,
                    "Step 3: ୫-ଷ୍ଟେଜ୍ ଲାଇଭ୍ ବିଲ୍ଡ ଓ Error Copy",
                    "Step 3: Live 5-Stage Tracker & Copy Error for Gemini",
                    "ବିଲ୍ଡ ଚାଲିଥିବା ବେଳେ ୫ଟି ସ୍ପଷ୍ଟ ଷ୍ଟେଜ୍ ଦେଖିପାରିବେ ଓ ଦରକାର ହେଲେ Cancel କରିପାରିବେ। କୌଣସି ତ୍ରୁଟି ଆସିଲେ 'Copy Error for Gemini' ଦବାଇ ସୁରକ୍ଷିତ (ପାସୱାର୍ଡ/PAT ମୁକ୍ତ) ଏରର୍ କପି କରନ୍ତୁ।",
                    "Track all 5 plain-language build stages live or cancel anytime. If compilation fails, root Gradle/Kotlin/C++ errors are extracted and secret-scrubbed for 1-tap 'Copy Error for Gemini'."
                ),
                GuideStep(
                    4,
                    "Step 4: ଫୋନ୍‌ରେ APK ଇନ୍‌ଷ୍ଟଲ୍ ଓ ଚଲାନ୍ତୁ",
                    "Step 4: Guided 1-Tap APK Install & Run",
                    "'Install & Run APK' ଦବାନ୍ତୁ। ଯଦି ପ୍ରଥମ ଥର Android 'Allow from this source' ମାଗେ, ତେବେ ତାହା ଅନ୍ କରି Back ଆସନ୍ତୁ ଓ ପୁଣି 'Install & Run APK' ଦବାନ୍ତୁ।",
                    "Tap the emerald 'Install & Run APK' button. On first install, turn ON 'Allow from this source' using the helper card, return, and tap Install again."
                )
            )
        ),
        GuideScreenId.COMPOSE_WIREFRAME_PREVIEW to ScreenGuide(
            screenId = GuideScreenId.COMPOSE_WIREFRAME_PREVIEW,
            titleOdia = "ଅଫଲାଇନ୍ Compose ୱାୟାରଫ୍ରେମ୍ ପ୍ରିଭ୍ୟୁ",
            titleEn = "Offline Static Compose Wireframe Preview",
            summaryOdia = "ବିନା କମ୍ପାଇଲ୍‌ରେ @Composable Kotlin ଫାଇଲ୍‌ର ଲେଆଉଟ୍ ଢାଞ୍ଚା Phone/Tablet ଫ୍ରେମ୍‌ରେ ତୁରନ୍ତ ଦେଖନ୍ତୁ।",
            summaryEn = "Instantly inspect the layout skeleton of any @Composable Kotlin file offline inside responsive Small, Phone, and Tablet device frames.",
            steps = listOf(
                GuideStep(
                    1,
                    "ସ୍ମାର୍ଟ ପ୍ରିଭ୍ୟୁ ଆଇକନ୍ କିମ୍ବା Command Palette",
                    "Open via Top Bar Eye Icon or Command Palette",
                    "ଯେକୌଣସି @Composable ଥିବା .kt ଫାଇଲ୍ ଖୋଲିଲେ ଉପରେ ଥିବା Eye (👁️) ଆଇକନ୍ ଆପେ ଦେଖାଯିବ। କିମ୍ବା Command Palette ରେ '> Preview Compose Wireframe' ଚଲାନ୍ତୁ।",
                    "When editing any @Composable .kt file, tap the top-bar Eye icon (auto-routed for XML, HTML, Markdown, and Compose) or run '> Preview Compose Wireframe'."
                ),
                GuideStep(
                    2,
                    "Phone / Tablet ଫ୍ରେମ୍ ଓ Light/Dark ଯାଞ୍ଚ",
                    "Test Small (360dp), Phone (411dp) & Tablet (800dp)",
                    "ଉପରେ ଥିବା ଚିପ୍ସ ଦବାଇ Small, Phone, Tablet ସାଇଜ୍ ଓ Light/Dark ଥିମ୍ ଦେଖନ୍ତୁ। କୌଣସି ୱିଜେଟ୍‌ରେ ଟ୍ୟାପ୍ କଲେ ତାହାର padding ଓ ସାଇଜ୍ ତଳେ ଦେଖାଯିବ।",
                    "Switch between Small 360dp, Phone 411dp, Tablet 800dp, and Light/Dark surfaces. Tap any rendered wireframe node to inspect its padding, height, and children."
                ),
                GuideStep(
                    3,
                    "ଅସଲି ଆପ୍ ପାଇଁ 1-Click Test APK",
                    "Run Real Logic & Animations via 1-Click Test APK",
                    "ଏହା ଏକ ଦ୍ରୁତ ଅଫଲାଇନ୍ ଷ୍ଟାଟିକ୍ ୱାୟାରଫ୍ରେମ୍। ଅସଲି ଆନିମେସନ୍, C++ ଇଞ୍ଜିନ୍ ଓ ବଟନ୍ ଲଜିକ୍ ପରୀକ୍ଷା କରିବାକୁ ହେଡର୍‌ରେ ଥିବା '🚀 1-Click Test APK' ବଟନ୍ ଦବାନ୍ତୁ।",
                    "This preview is a fast offline static layout wireframe. Tap '🚀 1-Click Test APK' in the header whenever you want to test real animations, state logic, and C++ code on your phone."
                )
            )
        ),
        GuideScreenId.TOOLS_HUB_AND_SEARCH to ScreenGuide(
            screenId = GuideScreenId.TOOLS_HUB_AND_SEARCH,
            titleOdia = "ଟୁଲ୍ସ ହବ୍ ଓ ଫାଇଲ୍ ସର୍ଚ୍ଚ ଗାଇଡ୍",
            titleEn = "Tools Hub & Clean Search in Files",
            summaryOdia = "୫ଟି ସରଳ ବିଭାଗରେ ଆପ୍‌ର ସବୁ ଫିଚର୍ ଖୋଜନ୍ତୁ ଏବଂ ପୂରା ପ୍ରୋଜେକ୍ଟରେ 1-ସେକେଣ୍ଡରେ କୋଡ୍ ସର୍ଚ୍ଚ ଓ ରିପ୍ଲେସ୍ କରନ୍ତୁ।",
            summaryEn = "Find any IDE tool in 5 clear categories and search/replace cleanly across all workspace files with IDX fast search.",
            steps = listOf(
                GuideStep(
                    1,
                    "ବଟମ୍-ଟୁ-ଟପ୍ Home ଓ Tools Hub",
                    "Top Home Icon & 5-Category Tools Hub",
                    "ଡ୍ରୟର୍‌ର ସବୁଠୁ ଉପରେ ଥିବା Home (🏠) ଆଇକନ୍ ଦବାଇଲେ ଖୋଲା ଥିବା ଟ୍ୟାବ୍ ବନ୍ଦ ନ ହୋଇ Welcome ସ୍କ୍ରିନ୍ ଖୋଲିବ। Tools ଆଇକନ୍ ଦବାଇଲେ ୫ଟି ବିଭାଗରେ ସବୁ ଟୁଲ୍ ମିଳିବ।",
                    "Tap the top Home icon in the left rail to open Welcome Home without closing open tabs. Tap the Tools icon to browse all IDE tools grouped into 5 searchable categories."
                ),
                GuideStep(
                    2,
                    "ସଫା Search in files ଓ IDX ଚିପ୍",
                    "Clean Collapsible Search with aA / a-z / .* / IDX",
                    "ସର୍ଚ୍ଚ ବକ୍ସ ତଳେ ଥିବା aA (ବଡ଼/ଛୋଟ ଅକ୍ଷର), a-z (ପୂରା ଶବ୍ଦ), .* (Regex) ଓ IDX (ଦ୍ରୁତ ସର୍ଚ୍ଚ) ଚିପ୍ ବ୍ୟବହାର କରନ୍ତୁ। Replace ଓ Exclude/Include ଦରକାର ହେଲେ ହିଁ ଖୋଲନ୍ତୁ।",
                    "Use the compact aA (Case), a-z (Whole Word), .* (Regex), and IDX (Fast Indexed Search) chips below Search. Expand Replace or Exclude/Include only when needed."
                ),
                GuideStep(
                    3,
                    "ଫୋଲ୍ଡର୍ ଶର୍ଟକଟ୍ ଓ ଫାଇଲ୍ ସେୟାର୍",
                    "Folder Quick Actions, Properties & Android Share",
                    "ଯେକୌଣସି ଫୋଲ୍ଡର୍‌କୁ ଦବାଇ ରଖିଲେ 'Open in Terminal', 'Insert File' ଓ 'Collapse All' ମିଳିବ। File Actions ରେ 'File Properties' ଓ 'Share' ଦ୍ୱାରା ଫାଇଲ୍ ପଠାନ୍ତୁ।",
                    "Long-press any folder in Explorer for Open in Terminal, Insert File, and Collapse All. Use File Actions -> File Properties to inspect details or Share to send files safely."
                )
            )
        ),
        GuideScreenId.THEME_STUDIO_AND_SETTINGS to ScreenGuide(
            screenId = GuideScreenId.THEME_STUDIO_AND_SETTINGS,
            titleOdia = "ଥିମ୍ ଷ୍ଟୁଡିଓ ଓ ସେଟିଂସ୍ ବ୍ୟାକଅପ୍ (settings.json)",
            titleEn = "Theme Studio & Settings Backup (settings.json)",
            summaryOdia = "App, Editor ଓ Terminal ପାଇଁ ଅଲଗା ଅଲଗା ଥିମ୍ ବାଛନ୍ତୁ ଏବଂ ସୁରକ୍ଷିତ ଭାବେ settings.json ବ୍ୟାକଅପ୍ କିମ୍ବା ରିଷ୍ଟୋର୍ କରନ୍ତୁ।",
            summaryEn = "Pick independent palettes for App, Editor, and Terminal with live preview, and safely back up or restore your IDE settings as JSON.",
            steps = listOf(
                GuideStep(
                    1,
                    "୩-ଟ୍ୟାବ୍ ଥିମ୍ ଷ୍ଟୁଡିଓ (App | Editor | Terminal)",
                    "3-Tab Theme Studio with Live Preview",
                    "Deep Obsidian, AMOLED Black, One Dark, Dracula, Nord, Gruvbox ଓ Clean Light ରୁ ନିଜ ପସନ୍ଦର ଥିମ୍ ବାଛନ୍ତୁ। ଚାହିଁଲେ 1-ଟ୍ୟାପ୍ 'Sync All' ଦବାଇ ସବୁଥିରେ ଏକା ରଙ୍ଗ ଲାଗୁ କରନ୍ତୁ।",
                    "Choose from 7 curated themes including Deep Obsidian, AMOLED Black, and high-contrast Clean Light. Switch App, Editor, and Terminal independently or tap 'Sync All'."
                ),
                GuideStep(
                    2,
                    "ଅଟୋସେଭ୍, ଫଣ୍ଟ ସାଇଜ୍ ଓ କର୍ସର୍ ଷ୍ଟାଇଲ୍",
                    "Autosave, Font Size, Tab Size & Terminal Cursor",
                    "Settings Hub ରେ Autosave, Format on Save, Word Wrap, Font Size (10–28sp), Tab Size (2/4/8) ଏବଂ Terminal Cursor (Block/Underline/Bar) ତୁରନ୍ତ ସେଟ୍ କରନ୍ତୁ।",
                    "Configure Autosave, Format on Save, Word Wrap, Editor/Terminal font sizes, Tab Size, Whitespace markers, Indent Guides, and Terminal Cursor style live."
                ),
                GuideStep(
                    3,
                    "ସୁରକ୍ଷିତ settings.json ବ୍ୟାକଅପ୍ ଓ ରିଷ୍ଟୋର୍",
                    "Zero-Secret settings.json Backup, Edit & Restore",
                    "Backup ଦବାଇ ନିଜ ସେଟିଂସ୍ ସେଭ୍ କରନ୍ତୁ କିମ୍ବା 'Edit settings.json' ରେ ସିଧା ଏଡିଟ୍ କରନ୍ତୁ। GitHub PAT, ପାସୱାର୍ଡ ଓ App Lock PIN କେବେ ବି settings.json ରେ ଯାଏ ନାହିଁ।",
                    "Export or import settings.json via Android storage, or edit JSON directly with live validation. GitHub PATs, FTP/SFTP passwords, SSH keys, and App Lock PINs are never exported."
                )
            )
        ),
        GuideScreenId.DIRECT_OFFLINE_BUILD to ScreenGuide(
            screenId = GuideScreenId.DIRECT_OFFLINE_BUILD,
            titleOdia = "ସିଧା ଅଫଲାଇନ୍ ବିଲ୍ଡ (Gradle ବିନା APK ଓ .aab)",
            titleEn = "Lightweight Offline Build (No Gradle APK & .aab)",
            summaryOdia = "ସରଳ Java/Kotlin/XML Android ଆପ୍‌କୁ Gradle ବିନା ସିଧା AAPT2, D8 ଓ bundletool ଦ୍ୱାରା ଅଫଲାଇନ୍ APK କିମ୍ବା Play Store .aab ତିଆରି କରନ୍ତୁ।",
            summaryEn = "Compile pure Java/Kotlin/XML Android projects directly offline into signed APKs or Play Store .aab bundles using AAPT2, D8, and bundletool without Gradle.",
            steps = listOf(
                GuideStep(
                    1,
                    "ପ୍ରୋଜେକ୍ଟ ଯୋଗ୍ୟତା (Eligibility) ଯାଞ୍ଚ",
                    "Check Direct Build Eligibility Automatically",
                    "Pro Build Dashboard ଖୋଲିଲେ ଆପ୍ ଆପେ ଯାଞ୍ଚ କରେ। ସାଧା Java/Kotlin/XML ପ୍ରୋଜେକ୍ଟରେ ସବୁଜ 'Direct Fast Ready' ବ୍ୟାଜ୍ ଦେଖାଏ। Compose, C++ NDK, Room/KSP କିମ୍ବା ବାହାର Maven .aar ଥିଲେ ୧-କ୍ଲିକ୍ କ୍ଲାଉଡ୍ ବିଲ୍ଡ ବା On-Device Gradle ବ୍ୟବହାର କରନ୍ତୁ।",
                    "Opening Pro Build Dashboard inspects your project automatically. Pure Java/Kotlin/XML apps show a green 'Direct Fast Ready' badge. Projects with Jetpack Compose, C++ NDK, Room/KSP, or remote Maven .aar libraries automatically offer 1-tap Cloud Build or On-Device Gradle."
                ),
                GuideStep(
                    2,
                    "ଅନ୍-ଡିମାଣ୍ଡ ଟୁଲ୍‌ଚେନ୍ (JDK 17, AAPT2 + D8, bundletool.jar)",
                    "Install On-Demand Offline Toolchains (Zero APK Bloat)",
                    "ଆପ୍ ସାଇଜ୍ ହାଲୁକା ରଖିବା ପାଇଁ JDK 17, Android SDK (AAPT2 + D8) ଓ bundletool.jar ଆଗରୁ ପ୍ୟାକ୍ ହୋଇନଥାଏ। ପ୍ରତ୍ୟେକ ଚିପ୍‌ରେ Setup କିମ୍ବା Import ଦବାଇ ଥରେ ଇନ୍‌ଷ୍ଟଲ୍ କରନ୍ତୁ।",
                    "To keep CodeForge IDE lightweight, JDK 17, Android SDK (AAPT2 + D8), and bundletool.jar are never bundled inside the app. Tap Setup or Import on each status chip once to install them offline."
                ),
                GuideStep(
                    3,
                    "ଅଫଲାଇନ୍ APK (apksigner) ଓ Play Store .aab (jarsigner)",
                    "Build Signed Offline APK or Play Store .aab Safely",
                    "'Build Offline APK' ଦବାଇଲେ AAPT2 + D8 + zipalign + apksigner (v2/v3) ରେ APK ତିଆରି ହୁଏ। 'Build Play Store .aab' ଦବାଇଲେ proto-format + bundletool + jarsigner (SHA256withRSA) ରେ targetSdk 36 ଅନୁଯାୟୀ Play Store ବଣ୍ଡଲ୍ ତିଆରି ହୁଏ — ପାସୱାର୍ଡ କେବେ ସେଭ୍ ବା ଲଗ୍ ହୁଏ ନାହିଁ।",
                    "Tap 'Build Offline APK' for AAPT2 + D8 + zipalign + apksigner (v2/v3). Tap 'Build Play Store .aab' for AAPT2 proto-format + bundletool + jarsigner (SHA256withRSA) with targetSdk 36 compliance — keystore passwords are passed via environment variables and never logged or saved."
                )
            )
        ),
        GuideScreenId.GITHUB_SYNC_AND_PUSH to ScreenGuide(
            screenId = GuideScreenId.GITHUB_SYNC_AND_PUSH,
            titleOdia = "GitHub ସିଙ୍କ୍, ଭିଜୁଆଲ୍ ଡିଫ୍ ଓ ଅଟୋମିକ୍ ପୁସ୍",
            titleEn = "GitHub Sync, Visual Diff & Atomic Push",
            summaryOdia = "ଗୋଟିଏ କ୍ଲିକ୍‌ରେ GitHub ସହ ସିଙ୍କ୍ ସ୍ଥିତି ଯାଞ୍ଚ କରନ୍ତୁ, ଲାଲ୍/ସବୁଜ ଡିଫ୍ ଦେଖନ୍ତୁ, ଏବଂ ସବୁ ପରିବର୍ତ୍ତିତ ଫାଇଲ୍‌କୁ ଗୋଟିଏ ଅଟୋମିକ୍ କମିଟ୍‌ରେ ପୁସ୍ କରନ୍ତୁ।",
            summaryEn = "Check exact Git Blob SHA-1 sync status, inspect line-by-line Red/Green visual diffs, and push all changed files in one clean atomic GitHub commit.",
            steps = listOf(
                GuideStep(
                    1,
                    "ଆକାଉଣ୍ଟ ଓ ରିପୋଜିଟୋରୀ ଯୋଡ଼ନ୍ତୁ",
                    "Connect Account & Repository",
                    "ଆପଣଙ୍କ GitHub ଆକାଉଣ୍ଟ ସହ ପୁରୁଣା ରିପୋଜିଟୋରୀ ଯୋଡ଼ନ୍ତୁ କିମ୍ବା ନୂଆ ପ୍ରାଇଭେଟ୍ ରିପୋ ତିଆରି କରନ୍ତୁ। ପରେ ଯେକୌଣସି ସମୟରେ Disconnect ଆଇକନ୍ ଦବାଇ ସୁରକ୍ଷିତ ଭାବେ ଅଲଗା କରିପାରିବେ (GitHub ରୁ ରିପୋ ଡିଲିଟ୍ ହୁଏ ନାହିଁ)।",
                    "Link your workspace to an existing GitHub repository or create a new private repo in one tap. You can safely disconnect anytime without deleting anything on GitHub."
                ),
                GuideStep(
                    2,
                    "ପରିବର୍ତ୍ତିତ ଫାଇଲ୍ ଓ ଲାଲ୍/ସବୁଜ ଭିଜୁଆଲ୍ ଡିଫ୍ ଦେଖନ୍ତୁ",
                    "Review Changed Files & Red/Green Visual Diff",
                    "'Check sync status' ଦବାଇଲେ Modified, Added ଓ Deleted ଫାଇଲ୍ ତାଲିକା ଦେଖାଯିବ। ଯେକୌଣସି ଫାଇଲ୍‌ରେ ଟ୍ୟାପ୍ କରି Unified କିମ୍ବା Side-by-Side ଲାଲ୍/ସବୁଜ ଡିଫ୍ ଦେଖନ୍ତୁ।",
                    "Tap 'Check sync status' to see Modified, Added, and Deleted files. Tap any changed file to inspect its Red/Green visual diff in Unified or Side-by-Side mode."
                ),
                GuideStep(
                    3,
                    "ଗୋଟିଏ ଅଟୋମିକ୍ କମିଟ୍‌ରେ ପୁସ୍ କିମ୍ବା ସୁରକ୍ଷିତ Pull କରନ୍ତୁ",
                    "1-Click Atomic Push or Safe Pull (No Force-Push)",
                    "କମିଟ୍ ମେସେଜ୍ ଲେଖି 'Push changes to GitHub' ଦବାଇଲେ ସବୁ ବାଛିଥିବା ଫାଇଲ୍ ଗୋଟିଏ ସଫା କମିଟ୍‌ରେ ଅପଲୋଡ୍ ହୁଏ। ଯଦି GitHub ରେ ନୂଆ କମିଟ୍ ଥାଏ ତେବେ Force-Push ହୁଏ ନାହିଁ — ପ୍ରଥମେ 'Pull latest' କରି ସୁରକ୍ଷିତ ଭାବେ ଅପଡେଟ୍ କରନ୍ତୁ।",
                    "Enter an optional commit message and tap 'Push changes to GitHub' to upload all selected files in one atomic commit. Force-push is always disabled — if GitHub is newer, tap 'Pull latest' safely."
                )
            )
        ),
        GuideScreenId.PERFORMANCE_AUDIT to ScreenGuide(
            screenId = GuideScreenId.PERFORMANCE_AUDIT,
            titleOdia = "ପର୍ଫରମାନ୍ସ ଅଡିଟ୍ ଓ Compose ସ୍ଥିରତା",
            titleEn = "Performance Audit & Compose Stability Inspector",
            summaryOdia = "କୋଡ୍ ନ ବଦଳାଇ ସ୍କ୍ରୋଲ୍ ଜାମ୍, ଅନାବଶ୍ୟକ ରିକମ୍ପୋଜିସନ୍ ଓ Canvas GC ସମସ୍ୟାକୁ P0/P1/P2 ଭାବରେ ଚିହ୍ନଟ କରନ୍ତୁ ଏବଂ ୧-ଟ୍ୟାପ୍‌ରେ ଏଡିଟର୍‌କୁ ଯାଆନ୍ତୁ।",
            summaryEn = "Detect scroll hitches, recomposition storms, Canvas GC allocations, and Compose stability gaps as ranked P0/P1/P2 findings with 1-tap Jump to Line.",
            steps = listOf(
                GuideStep(
                    1,
                    "ଅଫଲାଇନ୍ P0/P1/P2 ସ୍କାନ୍ ଓ Jump to Line",
                    "Instant Offline P0/P1/P2 Scan & 1-Tap Jump to Line",
                    "Tools Hub କିମ୍ବା ⋮ ମେନୁରୁ Performance Audit ଖୋଲିଲେ src/main/ ର ସବୁ Kotlin ଫାଇଲ୍ ଅଫଲାଇନ୍‌ରେ ସ୍କାନ୍ ହୁଏ। ଯେକୌଣସି କାର୍ଡରେ 'Jump to Line' ଦବାଇ ସିଧା ସେହି ଲାଇନ୍‌କୁ ଏଡିଟର୍‌ରେ ଖୋଲନ୍ତୁ।",
                    "Open Performance Audit from Tools Hub or the overflow menu to scan all Kotlin files under src/main/. Tap 'Jump to Line' on any P0/P1/P2 card to jump directly to that line in Sora Editor."
                ),
                GuideStep(
                    2,
                    "ଅସଲି Compose Compiler ମେଟ୍ରିକ୍ସ ଓ ବେଞ୍ଚମାର୍କ",
                    "Real Compose Compiler Metrics & Benchmarks",
                    "'Real Metrics & Benchmarks' ଟ୍ୟାବ୍‌ରେ *-classes.txt, *-composables.txt କିମ୍ବା PERF_BENCH ଲଗ୍ ସ୍କାନ୍ ଓ ଇମ୍ପୋର୍ଟ କରନ୍ତୁ, କିମ୍ବା 1-ଟ୍ୟାପ୍ Cloud Perf Workflow ତିଆରି କରନ୍ତୁ।",
                    "Switch to 'Real Metrics & Benchmarks' to load workspace or imported *-classes.txt, *-composables.txt, and PERF_BENCH logs, or generate a read-only GitHub Actions perf-audit workflow."
                ),
                GuideStep(
                    3,
                    "Gemini ପାଇଁ ୧-ଟ୍ୟାପ୍ ରିପୋର୍ଟ କପି",
                    "1-Tap Copy Audit Report for Gemini",
                    "ତଳ ବାର୍‌ରେ ଥିବା 'Copy for Gemini' ଦବାଇଲେ ସବୁ P0/P1/P2 ତ୍ରୁଟି File:Line ସହ ସଫା Markdown ରେ କପି ହୁଏ — କୌଣସି ପାସୱାର୍ଡ ବା ଟୋକେନ୍ କେବେ କପି ହୁଏ ନାହିଁ।",
                    "Tap 'Copy for Gemini' in the sticky bottom bar to copy a structured Markdown report with exact File:Line citations (always secret-scrubbed and non-destructive)."
                )
            )
        ),
        GuideScreenId.SESSION_AND_FILES_ACCESS to ScreenGuide(
            screenId = GuideScreenId.SESSION_AND_FILES_ACCESS,
            titleOdia = "ଅଟୋସେଭ୍, ସେସନ୍ ରିଷ୍ଟୋର୍ ଓ ଫୋନ୍ ଫୋଲ୍ଡର୍ ସିଙ୍କ୍ (SAF)",
            titleEn = "Auto-Save, Session Restore & Phone Folder Sync (SAF)",
            summaryOdia = "ଅଟୋସେଭ୍ ସମୟ (0.5s–5s) ସେଟ୍ କରନ୍ତୁ, କ୍ରାଶ୍-ସୁରକ୍ଷିତ ଟ୍ୟାବ୍ ଓ କର୍ସର୍ ଫେରାଇ ଆଣନ୍ତୁ, ଏବଂ Documents/CodeForge ଫୋଲ୍ଡର୍ ସହ ଦୁଇ-ତରଫା ସିଙ୍କ୍ କରନ୍ତୁ।",
            summaryEn = "Configure idle/tab/app-switch Auto-Save, recover exact open tabs & cursor on restart, and mirror projects directly with a Phone Folder (Documents/CodeForge) via Android SAF.",
            steps = listOf(
                GuideStep(
                    1,
                    "ମଲ୍ଟି-ଟ୍ୟାବ୍ ଓ ଆପ୍-ସ୍ୱିଚ୍ ଅଟୋସେଭ୍ (0.5s–5s)",
                    "Multi-Tab & App-Switch Auto-Save (0.5s–5s)",
                    "Settings Hub ରେ Auto-Save ଅନ ରଖି 0.5s, 1.5s, 3s ବା 5s ବାଛନ୍ତୁ। ଟାଇପ୍ ବନ୍ଦ କଲେ, ଟ୍ୟାବ୍ ବଦଳାଇଲେ କିମ୍ବା ଆପ୍ ମିନିମାଇଜ୍ କଲେ ବି ସବୁ ଖୋଲା ଟ୍ୟାବ୍ ଆପେ ସେଭ୍ ହୁଏ।",
                    "Keep Auto-Save enabled in Settings Hub and pick 0.5s, 1.5s, 3s, or 5s delay. Dirty local tabs save automatically after idle, on tab/project switch, and whenever the app is paused or minimized."
                ),
                GuideStep(
                    2,
                    "କ୍ରାଶ୍-ସୁରକ୍ଷିତ ସେସନ୍ ଓ ଡ୍ରାଫ୍ଟ ରିକଭରି",
                    "Crash-Safe Session Restore & Draft Recovery",
                    "ଆପ୍ ବନ୍ଦ ହେଲେ ବା Android ମେମୋରି କ୍ଲିୟର୍ କଲେ ବି ପୁଣି ଖୋଲିଲେ ଶେଷ ପ୍ରୋଜେକ୍ଟ, ସବୁ ଟ୍ୟାବ୍, କର୍ସର୍ ସ୍ଥାନ ଓ ଅସେଭ୍ ଡ୍ରାଫ୍ଟ ଠିକ୍ ସେମିତି ଖୋଲିଯାଏ।",
                    "With Restore Last Session enabled, reopening CodeForge IDE restores your last project, ordered tabs, expanded folders, exact cursor line/column, and any unsaved crash-recovery drafts."
                ),
                GuideStep(
                    3,
                    "ଫୋନ୍ ଫୋଲ୍ଡର୍ ସିଙ୍କ୍ (SAF — Documents/CodeForge)",
                    "Phone Folder Sync (SAF Linked Folder)",
                    "ଉପର ⋮ ମେନୁ କିମ୍ବା ଡ୍ରୟର୍ ⋮ ମେନୁର ପ୍ରଥମ ଆଇଟମ୍ 'ଫୋନ୍ ଫୋଲ୍ଡର୍ ସିଙ୍କ୍ (SAF)' ଖୋଲି Documents/CodeForge ବାଛନ୍ତୁ। Android Files, ZArchiver, MT Manager ଓ PC USB ରୁ ସିଧା ଫାଇଲ୍ ଦେଖି ଏଡିଟ୍ କରିହେବ ଏବଂ ଆପଣଙ୍କ ଟୋକେନ୍ ଓ Keystore ସମ୍ପୂର୍ଣ୍ଣ ସୁରକ୍ଷିତ ରହିବ।",
                    "Tap 'Phone Folder Sync (SAF)' at the very top of the top bar ⋮ menu or Explorer drawer ⋮ menu and pick Documents/CodeForge. Edits auto-mirror on save and sync back cleanly on resume while private tokens and keystores stay strictly isolated."
                )
            )
        ),
        GuideScreenId.PLAY_STORE_GUIDE to ScreenGuide(
            screenId = GuideScreenId.PLAY_STORE_GUIDE,
            titleOdia = "Play Store ୫-ପଏଣ୍ଟ AAB ଯାଞ୍ଚ ଓ ପବ୍ଲିସିଂ ଗାଇଡ୍",
            titleEn = "Play Store 5-Point AAB Compliance & Publishing Guide",
            summaryOdia = "Upload Keystore, targetSdk 35+, 16 KB ELF ଆଲାଇନ୍‌ମେଣ୍ଟ, versionCode (+1) ଏବଂ ପରମିଶନ୍ ଯାଞ୍ଚ କରି ସହଜରେ Play Store ରେ ଆପ୍ ପବ୍ଲିସ୍ କରନ୍ତୁ।",
            summaryEn = "Verify Upload Keystore signing, targetSdk 35+, 64-bit 16 KB ELF alignment, release mode/versionCode (+1), and clean permissions before uploading your .aab to Google Play Console.",
            steps = listOf(
                GuideStep(
                    1,
                    "୫-ପଏଣ୍ଟ କମ୍ପ୍ଲାଏନ୍ସ ଯାଞ୍ଚ ଚଲାନ୍ତୁ",
                    "Run Live 5-Point Compliance Check",
                    "Offline Builds Vault କିମ୍ବା Tools Hub ରୁ Play Store ଗାଇଡ୍ ଖୋଲି ଆପଣଙ୍କ ପ୍ରୋଜେକ୍ଟ କିମ୍ବା .aab/.apk ଫାଇଲ୍ ଯାଞ୍ଚ କରନ୍ତୁ।",
                    "Open Play Store Guide from Builds Vault, Pro Build Dashboard, Auto-Sign, or Tools Hub to audit your project or built .aab/.apk."
                ),
                GuideStep(
                    2,
                    "ଥରେ Upload Keystore ବ୍ୟାକଅପ୍ ରଖନ୍ତୁ",
                    "Create & Back Up Upload Keystore Once",
                    "GitHub Sync > Play Store Auto-Sign ରେ Keystore ତିଆରି କରି Google Drive ରେ ସୁରକ୍ଷିତ ବ୍ୟାକଅପ୍ ରଖନ୍ତୁ — ପାସୱାର୍ଡ କେବେ ବି repo ରେ ଦିଅନ୍ତୁ ନାହିଁ।",
                    "Generate your upload keystore inside GitHub Sync > Play Store Auto-Sign and back it up safely offline. Never commit secrets to git."
                ),
                GuideStep(
                    3,
                    "Internal Testing ପରେ Production",
                    "Bump versionCode (+1) & Publish",
                    "ପ୍ରତି ଅପଡେଟ୍ ପୂର୍ବରୁ versionCode +1 ବଢ଼ାନ୍ତୁ, Signed .aab ବିଲ୍ଡ କରନ୍ତୁ, ପ୍ରଥମେ Internal Testing ରେ ଯାଞ୍ଚ କରି ତାପରେ Production କୁ ପଠାନ୍ତୁ।",
                    "Increment versionCode by +1 on every update, build a signed release .aab, test on Internal Testing first, then roll out to Production."
                )
            )
        )
    )

    fun getGuide(screenId: GuideScreenId): ScreenGuide {
        return guidesByScreen[screenId] ?: error("Missing guide for $screenId")
    }

    fun allGuides(): List<ScreenGuide> = GuideScreenId.entries.map { getGuide(it) }
}
