package com.example.patchforge.splash

import androidx.compose.runtime.Immutable
import java.util.Locale

enum class SplashLogoSource(val label: String) {
    APP_ICON("Use App Icon"),
    LOCAL_FILE("Upload Local File")
}

enum class SplashExitAnimation(val label: String) {
    FADE_OUT("Fade out"),
    NONE("None")
}

@Immutable
data class SplashConfig(
    val logoSource: SplashLogoSource = SplashLogoSource.APP_ICON,
    val logoSizeScale: Float = 1.0f,         // 0.50f..1.50f
    val paddingFraction: Float = 0.15f,      // 0.00f..0.35f
    val lightBgHex: String = "#FFFFFF",
    val darkBgHex: String = "#121212",
    val useLightGradient: Boolean = false,
    val iconBgHex: String = "#6366F1",
    val iconBgTransparent: Boolean = true,
    val durationSeconds: Float = 0.8f,       // 0.0f..1.5f
    val exitAnimation: SplashExitAnimation = SplashExitAnimation.FADE_OUT,
    val addGradleDependency: Boolean = true,
    val injectInstallSplashScreen: Boolean = true
)

/**
 * Pure-Kotlin, idempotent Android 12+ Splash Screen resource generator and safe code injector.
 * Produces clean `Theme.App.Starting` XML (Light + Night), optional light gradient drawable,
 * `androidx.core:core-splashscreen` dependency, `installSplashScreen()` injection before
 * `super.onCreate(...)`, and safe `AndroidManifest.xml` launcher activity theme updates.
 */
object SplashConfigInjector {

    const val SPLASH_DEPENDENCY_COORDINATE = "androidx.core:core-splashscreen:1.0.1"
    const val SPLASH_THEME_NAME = "Theme.App.Starting"
    private const val SPLASH_STYLE_BLOCK_REGEX_PATTERN =
        """<style\s+name="Theme\.App\.Starting"[\s\S]*?</style>"""

    fun normalizeHex(input: String, fallback: String): String {
        val clean = input.trim().removePrefix("#")
        return if (clean.length == 6 && clean.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) {
            "#${clean.uppercase(Locale.US)}"
        } else {
            fallback
        }
    }

    /**
     * Extracts the existing app theme name from `res/values/themes.xml` (e.g. `Theme.MyApp`)
     * so `postSplashScreenTheme` restores the user's real app theme after splash completes.
     */
    fun detectPostSplashThemeName(existingThemesXml: String?): String {
        if (existingThemesXml.isNullOrBlank()) return "Theme.Material3.DayNight.NoActionBar"
        val regex = Regex("""<style\s+name="([^"]+)"""")
        val names = regex.findAll(existingThemesXml)
            .map { it.groupValues[1] }
            .filter { it != SPLASH_THEME_NAME }
            .toList()
        return names.firstOrNull() ?: "Theme.Material3.DayNight.NoActionBar"
    }

    /**
     * Generates or surgically updates `res/values/themes.xml` with `Theme.App.Starting`
     * without deleting any existing `<style>` definitions.
     */
    fun buildLightThemesXml(
        existingXml: String?,
        config: SplashConfig,
        postSplashThemeName: String = detectPostSplashThemeName(existingXml),
        iconDrawableRef: String = "@mipmap/ic_launcher"
    ): String {
        val bgHex = normalizeHex(config.lightBgHex, "#FFFFFF")
        val iconBgLine = if (!config.iconBgTransparent) {
            val iconHex = normalizeHex(config.iconBgHex, "#6366F1")
            """        <item name="windowSplashScreenIconBackgroundColor">$iconHex</item>"""
        } else null

        val styleBlock = buildString {
            appendLine("""    <style name="$SPLASH_THEME_NAME" parent="Theme.SplashScreen">""")
            appendLine("""        <item name="windowSplashScreenBackground">$bgHex</item>""")
            appendLine("""        <item name="windowSplashScreenAnimatedIcon">$iconDrawableRef</item>""")
            if (iconBgLine != null) appendLine(iconBgLine)
            appendLine("""        <item name="postSplashScreenTheme">@style/$postSplashThemeName</item>""")
            if (config.useLightGradient) {
                appendLine("""        <item name="android:windowBackground">@drawable/bg_splash_light_gradient</item>""")
            }
            append("""    </style>""")
        }

        return mergeStyleIntoResourcesXml(existingXml, styleBlock)
    }

    /**
     * Generates or surgically updates `res/values-night/themes.xml` with Dark Mode `Theme.App.Starting`.
     */
    fun buildDarkThemesXml(
        existingXml: String?,
        config: SplashConfig,
        postSplashThemeName: String = detectPostSplashThemeName(existingXml),
        iconDrawableRef: String = "@mipmap/ic_launcher"
    ): String {
        val bgHex = normalizeHex(config.darkBgHex, "#121212")
        val iconBgLine = if (!config.iconBgTransparent) {
            val iconHex = normalizeHex(config.iconBgHex, "#6366F1")
            """        <item name="windowSplashScreenIconBackgroundColor">$iconHex</item>"""
        } else null

        val styleBlock = buildString {
            appendLine("""    <style name="$SPLASH_THEME_NAME" parent="Theme.SplashScreen">""")
            appendLine("""        <item name="windowSplashScreenBackground">$bgHex</item>""")
            appendLine("""        <item name="windowSplashScreenAnimatedIcon">$iconDrawableRef</item>""")
            if (iconBgLine != null) appendLine(iconBgLine)
            appendLine("""        <item name="postSplashScreenTheme">@style/$postSplashThemeName</item>""")
            append("""    </style>""")
        }

        return mergeStyleIntoResourcesXml(existingXml, styleBlock)
    }

    fun buildLightGradientDrawableXml(config: SplashConfig): String {
        val startHex = normalizeHex(config.lightBgHex, "#FFFFFF")
        val endHex = normalizeHex(config.iconBgHex, "#E0E7FF")
        return """
<?xml version="1.0" encoding="utf-8"?>
<shape xmlns:android="http://schemas.android.com/apk/res/android"
    android:shape="rectangle">
    <gradient
        android:angle="270"
        android:startColor="$startHex"
        android:endColor="$endHex"
        android:type="linear" />
</shape>
""".trimIndent() + "\n"
    }

    private fun mergeStyleIntoResourcesXml(existingXml: String?, newStyleBlock: String): String {
        if (existingXml.isNullOrBlank() || !existingXml.contains("</resources>")) {
            return """
<?xml version="1.0" encoding="utf-8"?>
<resources>
$newStyleBlock
</resources>
""".trimIndent() + "\n"
        }
        val existingRegex = Regex(SPLASH_STYLE_BLOCK_REGEX_PATTERN)
        if (existingRegex.containsMatchIn(existingXml)) {
            return existingRegex.replace(existingXml, Regex.escapeReplacement(newStyleBlock.trimStart()))
        }
        return existingXml.replaceFirst("</resources>", "\n$newStyleBlock\n</resources>")
    }

    /**
     * Idempotently adds `androidx.core:core-splashscreen:1.0.1` inside `dependencies { ... }`.
     * Never duplicates if `core-splashscreen` is already declared.
     */
    fun injectSplashDependencyIntoGradle(
        gradleContent: String,
        isKotlinDsl: Boolean = true
    ): String {
        if (gradleContent.contains("core-splashscreen")) return gradleContent

        val depLine = if (isKotlinDsl) {
            """    implementation("$SPLASH_DEPENDENCY_COORDINATE")"""
        } else {
            """    implementation '$SPLASH_DEPENDENCY_COORDINATE'"""
        }

        val depsRegex = Regex("""dependencies\s*\{""")
        val match = depsRegex.find(gradleContent)
        if (match != null) {
            val insertPos = match.range.last + 1
            return gradleContent.substring(0, insertPos) +
                "\n$depLine" +
                gradleContent.substring(insertPos)
        }
        return gradleContent.trimEnd() + "\n\ndependencies {\n$depLine\n}\n"
    }

    /**
     * Idempotently injects `import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen`
     * and places `installSplashScreen()` immediately BEFORE `super.onCreate(savedInstanceState)`.
     * Never duplicates if `installSplashScreen()` is already present.
     */
    fun injectInstallSplashScreenIntoMainActivity(
        sourceCode: String,
        config: SplashConfig
    ): String {
        if (sourceCode.contains("installSplashScreen(")) return sourceCode

        var updated = sourceCode
        val splashImport = "import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen"
        if (!updated.contains(splashImport)) {
            val pkgRegex = Regex("""(?m)^(package\s+[^\r\n]+)$""")
            val pkgMatch = pkgRegex.find(updated)
            updated = if (pkgMatch != null) {
                val insertAt = pkgMatch.range.last + 1
                updated.substring(0, insertAt) + "\n\n$splashImport" + updated.substring(insertAt)
            } else {
                "$splashImport\n$updated"
            }
        }

        val superOnCreateRegex = Regex("""(?m)^([ \t]*)(super\.onCreate\s*\([^\)]*\))""")
        val match = superOnCreateRegex.find(updated) ?: return updated
        val indent = match.groupValues[1]
        val superCall = match.groupValues[2]

        val durationMs = (config.durationSeconds.coerceIn(0f, 1.5f) * 1000f).toLong()
        val injectionBlock = buildString {
            if (durationMs > 0L || config.exitAnimation == SplashExitAnimation.FADE_OUT) {
                appendLine("${indent}val splashScreen = installSplashScreen()")
                if (durationMs > 0L) {
                    appendLine("${indent}val splashStartMs = android.os.SystemClock.uptimeMillis()")
                    appendLine("${indent}splashScreen.setKeepOnScreenCondition { android.os.SystemClock.uptimeMillis() - splashStartMs < ${durationMs}L }")
                }
                if (config.exitAnimation == SplashExitAnimation.FADE_OUT) {
                    appendLine("${indent}splashScreen.setOnExitAnimationListener { provider ->")
                    appendLine("${indent}    provider.view.animate().alpha(0f).setDuration(220L).withEndAction { provider.remove() }.start()")
                    appendLine("${indent}}")
                }
            } else {
                appendLine("${indent}installSplashScreen()")
            }
            append("$indent$superCall")
        }

        return updated.replaceRange(match.range, injectionBlock)
    }

    /**
     * Safely sets `android:theme="@style/Theme.App.Starting"` on the launcher `<activity>`
     * inside `AndroidManifest.xml` without disturbing other attributes or tags.
     */
    fun updateManifestLauncherTheme(
        manifestXml: String,
        themeName: String = SPLASH_THEME_NAME
    ): String {
        val activityRegex = Regex("""<activity\b([\s\S]*?)>([\s\S]*?)</activity>""")
        val targetMatch = activityRegex.findAll(manifestXml).firstOrNull { match ->
            match.groupValues[2].contains("android.intent.action.MAIN")
        } ?: return manifestXml

        val openAttrs = targetMatch.groupValues[1]
        val themeAttrRegex = Regex("""android:theme\s*=\s*"[^"]*"""")
        val updatedOpenAttrs = if (themeAttrRegex.containsMatchIn(openAttrs)) {
            themeAttrRegex.replace(openAttrs, """android:theme="@style/$themeName"""")
        } else {
            "$openAttrs\n            android:theme=\"@style/$themeName\""
        }

        val replacement = "<activity$updatedOpenAttrs>${targetMatch.groupValues[2]}</activity>"
        return manifestXml.replaceRange(targetMatch.range, replacement)
    }
}
