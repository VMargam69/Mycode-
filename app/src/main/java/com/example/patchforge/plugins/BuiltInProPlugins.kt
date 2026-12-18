package com.example.patchforge.plugins

import androidx.annotation.DrawableRes
import com.example.R
import com.example.patchforge.guide.GuideLanguage
import java.text.Normalizer

enum class BuiltInProPluginId(val key: String) {
    MATERIAL_FILE_ICONS("material_file_icons"),
    CODE_FORMATTER_PRO("code_formatter_pro"),
    STICKY_BREADCRUMBS("sticky_breadcrumbs"),
    SNIPPETS_PRO("snippets_pro"),
    INLINE_ERROR_LENS("inline_error_lens"),
    CODEMAP_OUTLINE("codemap_outline"),
    LOCALHOST_SERVER("localhost_server");

    companion object {
        fun fromKey(raw: String): BuiltInProPluginId? =
            entries.firstOrNull { it.key == raw.trim() }
    }
}

data class BuiltInProPluginSpec(
    val id: BuiltInProPluginId,
    @param:DrawableRes val iconResId: Int,
    val titleEn: String,
    val titleOdia: String,
    val descriptionEn: String,
    val descriptionOdia: String,
    val actionLabelEn: String? = null,
    val actionLabelOdia: String? = null,
    val version: String = "1.0.0"
) {
    fun resolveTitle(language: GuideLanguage): String = when (language) {
        GuideLanguage.ODIA -> titleOdia
        else -> titleEn
    }

    fun resolveDescription(language: GuideLanguage): String = when (language) {
        GuideLanguage.ODIA -> descriptionOdia
        else -> descriptionEn
    }

    fun resolveActionLabel(language: GuideLanguage): String? = when (language) {
        GuideLanguage.ODIA -> actionLabelOdia
        else -> actionLabelEn
    }
}

/**
 * Immutable registry of the 7 pre-installed offline CodeForge IDE Pro plugins.
 * All 7 are enabled by default on first launch; zero network/bloat, zero raw emojis.
 */
object BuiltInProPlugins {

    val all: List<BuiltInProPluginSpec> = listOf(
        BuiltInProPluginSpec(
            id = BuiltInProPluginId.MATERIAL_FILE_ICONS,
            iconResId = R.drawable.ic_plugin_material_icons,
            titleEn = "Material File Icons Pro",
            titleOdia = nfc("ମେଟେରିଆଲ୍ ଫାଇଲ୍ ଆଇକନ୍ ପ୍ରୋ"),
            descriptionEn = "Vibrant multi-color vector badges in Explorer & Editor tabs",
            descriptionOdia = nfc("ଫାଇଲ୍ ଏକ୍ସପ୍ଲୋରର୍ ଓ ଟ୍ୟାବ୍ ପାଇଁ ରଙ୍ଗିନ୍ ଭେକ୍ଟର୍ ଆଇକନ୍")
        ),
        BuiltInProPluginSpec(
            id = BuiltInProPluginId.CODE_FORMATTER_PRO,
            iconResId = R.drawable.ic_plugin_formatter,
            titleEn = "Code Formatter (Prettier-Style)",
            titleOdia = nfc("କୋଡ୍ ଫର୍ମାଟର୍ (Prettier-Style)"),
            descriptionEn = "Format JSON, XML, HTML, CSS, JS, Kotlin, Java, C++ & Python offline",
            descriptionOdia = nfc("ଅଫଲାଇନ୍‌ରେ JSON, XML, HTML, Kotlin, C++ ଓ Python ସଜାନ୍ତୁ"),
            actionLabelEn = "Format",
            actionLabelOdia = nfc("ସଜାନ୍ତୁ")
        ),
        BuiltInProPluginSpec(
            id = BuiltInProPluginId.STICKY_BREADCRUMBS,
            iconResId = R.drawable.ic_plugin_breadcrumbs,
            titleEn = "Sticky Breadcrumbs",
            titleOdia = nfc("ଷ୍ଟିକି ବ୍ରେଡ୍‌କ୍ରମ୍ବ୍"),
            descriptionEn = "Clickable File > Class > Function navigation bar above editor",
            descriptionOdia = nfc("ଏଡିଟର୍ ଉପରେ File > Class > Function କ୍ଲିକେବଲ୍ ବାର୍")
        ),
        BuiltInProPluginSpec(
            id = BuiltInProPluginId.SNIPPETS_PRO,
            iconResId = R.drawable.ic_plugin_snippets,
            titleEn = "Snippets Pro",
            titleOdia = nfc("ସ୍ନିପେଟ୍ସ ପ୍ରୋ"),
            descriptionEn = "1-tap offline templates for Compose, C++17/JNI, Python, Web & Gradle",
            descriptionOdia = nfc("Compose, C++17, Python, Web ଓ Gradle ପାଇଁ ୧-ଟ୍ୟାପ୍ କୋଡ୍"),
            actionLabelEn = "Open",
            actionLabelOdia = nfc("ଖୋଲନ୍ତୁ")
        ),
        BuiltInProPluginSpec(
            id = BuiltInProPluginId.INLINE_ERROR_LENS,
            iconResId = R.drawable.ic_plugin_errorlens,
            titleEn = "Inline ErrorLens",
            titleOdia = nfc("ଇନ୍‌ଲାଇନ୍ ErrorLens"),
            descriptionEn = "Fast inline bracket, JSON, XML & Compose/Gradle typo hints",
            descriptionOdia = nfc("ବ୍ରାକେଟ୍, JSON, XML ଓ Compose ତ୍ରୁଟି ତୁରନ୍ତ ଦେଖାନ୍ତୁ")
        ),
        BuiltInProPluginSpec(
            id = BuiltInProPluginId.CODEMAP_OUTLINE,
            iconResId = R.drawable.ic_plugin_codemap,
            titleEn = "CodeMap Outline",
            titleOdia = nfc("କୋଡ୍‌ମ୍ୟାପ୍ ଆଉଟ୍‌ଲାଇନ୍"),
            descriptionEn = "Searchable symbol map of classes, functions & HTML IDs with jump",
            descriptionOdia = nfc("କ୍ଲାସ୍, ଫଙ୍କ୍‌ସନ୍ ଓ ID ର ତାଲିକା ଓ ୧-ଟ୍ୟାପ୍ ଜମ୍ପ୍"),
            actionLabelEn = "Open",
            actionLabelOdia = nfc("ଖୋଲନ୍ତୁ")
        ),
        BuiltInProPluginSpec(
            id = BuiltInProPluginId.LOCALHOST_SERVER,
            iconResId = R.drawable.ic_plugin_localhost,
            titleEn = "Built-In Localhost Server",
            titleOdia = nfc("ବିଲ୍ଟ୍-ଇନ୍ Localhost ସର୍ଭର୍"),
            descriptionEn = "Private 127.0.0.1 preview server for HTML/CSS/JS/WASM apps",
            descriptionOdia = nfc("HTML/CSS/JS/WASM ପାଇଁ ସୁରକ୍ଷିତ 127.0.0.1 ପ୍ରିଭ୍ୟୁ ସର୍ଭର୍"),
            actionLabelEn = "Server",
            actionLabelOdia = nfc("ସର୍ଭର୍")
        )
    )

    val defaultEnabledIds: Set<BuiltInProPluginId> = BuiltInProPluginId.entries.toSet()

    fun findById(id: BuiltInProPluginId): BuiltInProPluginSpec = all.first { it.id == id }

    /**
     * Persists the **disabled** plugin keys CSV so all 7 stay enabled by default when unset,
     * and future built-in plugins automatically default to enabled.
     */
    fun encodeDisabledCsv(enabledIds: Set<BuiltInProPluginId>): String {
        return BuiltInProPluginId.entries
            .filter { it !in enabledIds }
            .joinToString(",") { it.key }
    }

    fun decodeEnabledFromDisabledCsv(disabledCsv: String?): Set<BuiltInProPluginId> {
        if (disabledCsv.isNullOrBlank()) return defaultEnabledIds
        val disabled = disabledCsv.split(',')
            .mapNotNull { BuiltInProPluginId.fromKey(it) }
            .toSet()
        return BuiltInProPluginId.entries.filter { it !in disabled }.toSet()
    }

    private fun nfc(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFC)
}
