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
    LANGUAGE_MODES_PACK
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
            titleOdia = "AI ମଲ୍ଟି-ଫାଇଲ୍ ପ୍ୟାଚର୍ ଗାଇଡ୍",
            titleEn = "AI Multi-File Patcher Guide",
            summaryOdia = "Gemini ରୁ ମିଳିଥିବା କୋଡ୍‌କୁ ବିନା ଭୁଲ୍‌ରେ ଏକାଥରେ ଅନେକ ଫାଇଲ୍‌ରେ ଲଗାନ୍ତୁ।",
            summaryEn = "Apply multi-file Gemini code changes safely with C++17 matching and 1-tap Undo.",
            steps = listOf(
                GuideStep(
                    1,
                    "Gemini କୋଡ୍ ପେଷ୍ଟ କରନ୍ତୁ",
                    "Paste Gemini Output",
                    "Gemini ଦେଇଥିବା Find/Replace କିମ୍ବା Diff କୋଡ୍‌କୁ ବକ୍ସରେ ପେଷ୍ଟ କରି Parse ଦବାନ୍ତୁ।",
                    "Paste the Find/Replace blocks or Unified Diff from Gemini and tap Parse."
                ),
                GuideStep(
                    2,
                    "ଭୁଲ୍ ଥିଲେ Auto-Heal କରନ୍ତୁ",
                    "Auto-Heal Mismatches",
                    "ଯଦି କୌଣସି ଲାଇନ୍ ମିଳୁନି, Fix All କିମ୍ବା ହଳଦିଆ କାର୍ଡ୍‌ରେ ଥିବା ବଟନ୍ ଦବାଇ ଠିକ୍ କରନ୍ତୁ।",
                    "If a block shows amber/red, tap Fix All or use the diagnostic card to heal indentation."
                ),
                GuideStep(
                    3,
                    "ଏକାଥରେ Apply କରନ୍ତୁ",
                    "Apply Atomically",
                    "Apply All ଦବାନ୍ତୁ। କିଛି ଅସୁବିଧା ହେଲେ ↶ Undo ଦବାଇ ସବୁ ଫାଇଲ୍ ପୂର୍ବ ଅବସ୍ଥାକୁ ଫେରାଇ ପାରିବେ।",
                    "Tap Apply All. Every change is backed up so ↶ Undo restores all files in one tap."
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
            titleOdia = "GitHub ଲାଇଭ୍ ୱାର୍କସ୍ପେସ୍ ଗାଇଡ୍",
            titleEn = "GitHub Live Workspace Guide",
            summaryOdia = "ପୂରା ରିପୋ କ୍ଲୋନ୍ ନ କରି ସିଧା GitHub ଫାଇଲ୍, ବ୍ରାଞ୍ଚ୍ ଏବଂ Gists ଏଡିଟ୍ ଓ କମିଟ୍ କରନ୍ତୁ।",
            summaryEn = "Sign in with OAuth Device Flow or PAT, edit remote repo files & Gists directly, and commit safely.",
            steps = listOf(
                GuideStep(
                    1,
                    "Device Flow କିମ୍ବା PAT ଲଗଇନ୍",
                    "Sign In via Device Flow or PAT",
                    "GitHub Settings > Developer settings > OAuth Apps > Device Flow ଅନ କରି Client ID ଦିଅନ୍ତୁ, କିମ୍ବା PAT ବ୍ୟବହାର କରନ୍ତୁ।",
                    "Paste your GitHub OAuth App Client ID (Device Flow enabled) to get an 8-char code, or sign in with a PAT."
                ),
                GuideStep(
                    2,
                    "ସିଧା ଫାଇଲ୍ ଏଡିଟ୍ ଓ କମିଟ୍",
                    "Direct File Edit & Safe Commit",
                    "ଯେକୌଣସି ରିପୋ ଓ ବ୍ରାଞ୍ଚ୍ ଖୋଲି ଫାଇଲ୍ ଏଡିଟ୍ କରନ୍ତୁ। Save ଦବାଇଲେ ସିଧା GitHub ରେ କମିଟ୍ ହେବ।",
                    "Browse repos, switch or create branches, open any file in Sora Editor, and tap Save to commit directly."
                ),
                GuideStep(
                    3,
                    "Gists ଓ ସୁରକ୍ଷା ନିୟନ୍ତ୍ରଣ",
                    "Manage Gists & Account Safety",
                    "Gists ଟ୍ୟାବ୍‌ରେ ସ୍ନିପେଟ୍ ତିଆରି/ଏଡିଟ୍ କରନ୍ତୁ। ଅଫଲାଇନ୍ ହେଲେ ଆପଣଙ୍କ ଲଗଇନ୍ କେବେ କଟିବ ନାହିଁ।",
                    "Edit or delete Gists with confirmation dialogs. Offline errors never wipe your encrypted GitHub session."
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
        )
    )

    fun getGuide(screenId: GuideScreenId): ScreenGuide {
        return guidesByScreen[screenId] ?: error("Missing guide for $screenId")
    }

    fun allGuides(): List<ScreenGuide> = GuideScreenId.entries.map { getGuide(it) }
}
