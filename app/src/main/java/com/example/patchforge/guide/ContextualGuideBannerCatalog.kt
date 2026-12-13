package com.example.patchforge.guide

import androidx.compose.runtime.Immutable

/**
 * The 6 primary beginner screens displaying dismissible Contextual "Next Step" Odia/English guide strips.
 */
enum class ContextualBannerId(
    val storageKey: String,
    val linkedGuideScreen: GuideScreenId
) {
    WELCOME_HOME("welcome_home", GuideScreenId.WELCOME_AND_BROWSER),
    AI_PATCHER("ai_patcher", GuideScreenId.AI_PATCHER),
    AUTOPILOT_HUB("autopilot_hub", GuideScreenId.AUTOPILOT_HUB),
    PRO_BUILD_DASHBOARD("pro_build_dashboard", GuideScreenId.PRO_BUILD_DASHBOARD),
    GITHUB_LIVE_WORKSPACE("github_live_workspace", GuideScreenId.GITHUB_LIVE_WORKSPACE),
    EXTERNAL_PLUGIN_STORE("external_plugin_store", GuideScreenId.EXTERNAL_PLUGIN_STORE)
}

@Immutable
data class ContextualBannerContent(
    val id: ContextualBannerId,
    val stepTagOdia: String,
    val stepTagEn: String,
    val messageOdia: String,
    val messageEn: String
) {
    fun formattedHeadline(language: GuideLanguage): String = when (language) {
        GuideLanguage.ODIA -> stepTagOdia
        GuideLanguage.ENGLISH -> stepTagEn
        GuideLanguage.BILINGUAL -> "$stepTagOdia • $stepTagEn"
    }

    fun formattedBody(language: GuideLanguage): String = when (language) {
        GuideLanguage.ODIA -> messageOdia
        GuideLanguage.ENGLISH -> messageEn
        GuideLanguage.BILINGUAL -> "$messageOdia\n$messageEn"
    }
}

/**
 * Pure-JVM catalog & visibility resolver for Stage 15 Contextual "Next Step" Guide Strips.
 * Preserves UTF-8 NFC Odia text and respects the persisted global toggle + dismissed banner IDs.
 */
object ContextualGuideBannerCatalog {

    private val entriesById: Map<ContextualBannerId, ContextualBannerContent> = mapOf(
        ContextualBannerId.WELCOME_HOME to ContextualBannerContent(
            id = ContextualBannerId.WELCOME_HOME,
            stepTagOdia = "ପରବର୍ତ୍ତୀ ପଦକ୍ଷେପ",
            stepTagEn = "Next Step",
            messageOdia = "୧. ନୂଆ ପ୍ରୋଜେକ୍ଟ କିମ୍ବା ZIP/GitHub ରୁ ଆପ୍ ଖୋଲନ୍ତୁ → ୨. ⚡ AI Patcher ରେ କୋଡ୍ ଅପଡେଟ୍ କରନ୍ତୁ → ୩. 🚀 1-Click Test APK ଚଳାନ୍ତୁ।",
            messageEn = "1. Open/Create a project → 2. Apply AI edits in ⚡ AI Patcher → 3. Tap 🚀 1-Click Test APK to test on phone."
        ),
        ContextualBannerId.AI_PATCHER to ContextualBannerContent(
            id = ContextualBannerId.AI_PATCHER,
            stepTagOdia = "ସହଜ ପ୍ୟାଚ୍ ଟିପ୍",
            stepTagEn = "AI Patch Tip",
            messageOdia = "Gemini ର ପୁରା ଉତ୍ତର ପେଷ୍ଟ କରନ୍ତୁ → Auto-Heal ଯାଞ୍ଚ କରନ୍ତୁ → 1-ଟ୍ୟାପ୍ Apply All (ସବୁବେଳେ Atomic Undo ସୁରକ୍ଷିତ)।",
            messageEn = "Paste full Gemini output → Auto-Heal matches spaces & collapsed lines → Tap Apply All (safe 1-tap Atomic Undo)."
        ),
        ContextualBannerId.AUTOPILOT_HUB to ContextualBannerContent(
            id = ContextualBannerId.AUTOPILOT_HUB,
            stepTagOdia = "ଅଟୋପାଇଲଟ୍ ମାର୍ଗଦର୍ଶିକା",
            stepTagEn = "Autopilot Guide",
            messageOdia = "ଫୋନ୍‌ରେ ଆପ୍ ଦେଖିବା ପାଇଁ '🚀 1-Click Test APK' ଚଳାନ୍ତୁ — ଲଗ୍‌ଇନ୍, Repo, ବିଲ୍ଡ ଓ ଇନ୍‌ଷ୍ଟଲ୍ ସବୁ ୪ଟି ସହଜ ଷ୍ଟେପ୍‌ରେ ହେବ।",
            messageEn = "Tap '🚀 1-Click Test APK' for the guided 4-step Login → Repo → Live Build → Install wizard."
        ),
        ContextualBannerId.PRO_BUILD_DASHBOARD to ContextualBannerContent(
            id = ContextualBannerId.PRO_BUILD_DASHBOARD,
            stepTagOdia = "ବିଲ୍ଡ୍ ଟିପ୍",
            stepTagEn = "Build Tip",
            messageOdia = "ତୁରନ୍ତ ଟେଷ୍ଟ ପାଇଁ Debug APK ବାଛନ୍ତୁ; କୌଣସି ତ୍ରୁଟି ଆସିଲେ 'Copy Error for Gemini' ଦବାଇ ସୁରକ୍ଷିତ ଭାବେ ଫିକ୍ସ ପାଆନ୍ତୁ।",
            messageEn = "Pick Debug APK for phone testing; if any build fails, tap 'Copy Error for Gemini' for a secret-scrubbed fix."
        ),
        ContextualBannerId.GITHUB_LIVE_WORKSPACE to ContextualBannerContent(
            id = ContextualBannerId.GITHUB_LIVE_WORKSPACE,
            stepTagOdia = "GitHub ଲାଇଭ୍ ଟିପ୍",
            stepTagEn = "GitHub Live Tip",
            messageOdia = "ଆପଣଙ୍କ GitHub ରେପୋ ବାଛନ୍ତୁ, ସିଧା କୋଡ୍ ବଦଳାନ୍ତୁ ଏବଂ Save କଲେ ତୁରନ୍ତ Commit ହୋଇଯିବ — Clone କରିବା ଦରକାର ନାହିଁ।",
            messageEn = "Browse any repo or branch, edit directly in Sora Editor, and commit straight back to GitHub without cloning."
        ),
        ContextualBannerId.EXTERNAL_PLUGIN_STORE to ContextualBannerContent(
            id = ContextualBannerId.EXTERNAL_PLUGIN_STORE,
            stepTagOdia = "ପ୍ଲଗିନ୍ ଷ୍ଟୋର୍ ଟିପ୍",
            stepTagEn = "Plugin Store Tip",
            messageOdia = "ଥିମ୍, ସ୍ନିପେଟ୍ କିମ୍ବା ଭାଷା ପ୍ୟାକ୍ ଅନ୍-ଡିମାଣ୍ଡ ଇନ୍‌ଷ୍ଟଲ୍ କରନ୍ତୁ — ଆପ୍ ସାଇଜ୍ ସବୁବେଳେ ହାଲୁକା ରହିବ।",
            messageEn = "Install themes, web tools, or language packs on demand — zero bloat is added to the base APK."
        )
    )

    fun allBanners(): List<ContextualBannerContent> =
        ContextualBannerId.entries.map { getBanner(it) }

    fun getBanner(id: ContextualBannerId): ContextualBannerContent =
        entriesById[id] ?: error("Missing contextual banner definition for $id")

    fun shouldShowBanner(
        id: ContextualBannerId,
        showStepByStepTipsEnabled: Boolean,
        dismissedBannerKeys: Set<String>
    ): Boolean {
        if (!showStepByStepTipsEnabled) return false
        return id.storageKey !in dismissedBannerKeys
    }

    fun encodeDismissedCsv(keys: Set<String>): String =
        keys.filter { it.isNotBlank() }.sorted().joinToString(",")

    fun decodeDismissedCsv(csv: String?): Set<String> =
        csv.orEmpty()
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()
}
