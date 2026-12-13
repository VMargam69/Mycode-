package com.example.patchforge.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.example.patchforge.extplugins.ExternalThemeTokens
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

@Immutable
data class AppPaletteColors(
    val isDark: Boolean,
    val background: Long,
    val surface: Long,
    val surfaceLow: Long,
    val surfaceContainer: Long,
    val surfaceHigh: Long,
    val primary: Long,
    val onPrimary: Long,
    val primaryContainer: Long,
    val onPrimaryContainer: Long,
    val secondary: Long,
    val onSecondary: Long,
    val secondaryContainer: Long,
    val onSecondaryContainer: Long,
    val tertiary: Long,
    val onTertiary: Long,
    val tertiaryContainer: Long,
    val onTertiaryContainer: Long,
    val error: Long,
    val onError: Long,
    val errorContainer: Long,
    val onErrorContainer: Long,
    val onSurface: Long,
    val onSurfaceVariant: Long,
    val outline: Long,
    val outlineVariant: Long
) {
    fun toMaterial3ColorScheme(): ColorScheme {
        return if (isDark) {
            darkColorScheme(
                primary = Color(primary),
                onPrimary = Color(onPrimary),
                primaryContainer = Color(primaryContainer),
                onPrimaryContainer = Color(onPrimaryContainer),
                secondary = Color(secondary),
                onSecondary = Color(onSecondary),
                secondaryContainer = Color(secondaryContainer),
                onSecondaryContainer = Color(onSecondaryContainer),
                tertiary = Color(tertiary),
                onTertiary = Color(onTertiary),
                tertiaryContainer = Color(tertiaryContainer),
                onTertiaryContainer = Color(onTertiaryContainer),
                error = Color(error),
                onError = Color(onError),
                errorContainer = Color(errorContainer),
                onErrorContainer = Color(onErrorContainer),
                background = Color(background),
                onBackground = Color(onSurface),
                surface = Color(surface),
                onSurface = Color(onSurface),
                surfaceVariant = Color(surfaceContainer),
                onSurfaceVariant = Color(onSurfaceVariant),
                surfaceContainerLowest = Color(background),
                surfaceContainerLow = Color(surfaceLow),
                surfaceContainer = Color(surfaceContainer),
                surfaceContainerHigh = Color(surfaceHigh),
                surfaceContainerHighest = Color(outline),
                outline = Color(outline),
                outlineVariant = Color(outlineVariant)
            )
        } else {
            lightColorScheme(
                primary = Color(primary),
                onPrimary = Color(onPrimary),
                primaryContainer = Color(primaryContainer),
                onPrimaryContainer = Color(onPrimaryContainer),
                secondary = Color(secondary),
                onSecondary = Color(onSecondary),
                secondaryContainer = Color(secondaryContainer),
                onSecondaryContainer = Color(onSecondaryContainer),
                tertiary = Color(tertiary),
                onTertiary = Color(onTertiary),
                tertiaryContainer = Color(tertiaryContainer),
                onTertiaryContainer = Color(onTertiaryContainer),
                error = Color(error),
                onError = Color(onError),
                errorContainer = Color(errorContainer),
                onErrorContainer = Color(onErrorContainer),
                background = Color(background),
                onBackground = Color(onSurface),
                surface = Color(surface),
                onSurface = Color(onSurface),
                surfaceVariant = Color(surfaceContainer),
                onSurfaceVariant = Color(onSurfaceVariant),
                surfaceContainerLowest = Color(background),
                surfaceContainerLow = Color(surfaceLow),
                surfaceContainer = Color(surfaceContainer),
                surfaceContainerHigh = Color(surfaceHigh),
                surfaceContainerHighest = Color(outline),
                outline = Color(outline),
                outlineVariant = Color(outlineVariant)
            )
        }
    }
}

@Immutable
data class EditorPaletteColors(
    val isDark: Boolean,
    val backgroundArgb: Int,
    val gutterBackgroundArgb: Int,
    val gutterTextArgb: Int,
    val gutterCurrentLineArgb: Int,
    val dividerArgb: Int,
    val currentLineArgb: Int,
    val selectionArgb: Int,
    val matchedTextArgb: Int,
    val textArgb: Int,
    val keywordArgb: Int,
    val stringArgb: Int,
    val commentArgb: Int,
    val numberArgb: Int,
    val operatorArgb: Int,
    val functionNameArgb: Int,
    val htmlTagArgb: Int
) {
    fun toExternalThemeTokens(
        pluginId: String = "codeforge.builtin.theme",
        themeName: String = "CodeForge Theme"
    ): ExternalThemeTokens = ExternalThemeTokens(
        pluginId = pluginId,
        themeName = themeName,
        canvas = backgroundArgb,
        surface = gutterBackgroundArgb,
        text = textArgb,
        keyword = keywordArgb,
        string = stringArgb,
        comment = commentArgb,
        number = numberArgb,
        functionName = functionNameArgb,
        operator = operatorArgb,
        selection = selectionArgb,
        lineHighlight = currentLineArgb
    )
}

@Immutable
data class TerminalPaletteColors(
    val isDark: Boolean,
    val background: Long,
    val headerSurface: Long,
    val inputSurface: Long,
    val divider: Long,
    val foreground: Long,
    val secondaryText: Long,
    val promptAccent: Long,
    val cursorColor: Long,
    val chipSurface: Long,
    val accentError: Long,
    val accentWarn: Long,
    val accentInfo: Long,
    val ansiColors: List<Long>
)

@Immutable
data class CodeForgeThemePreset(
    val id: String,
    val displayName: String,
    val subtitleEn: String,
    val subtitleOdia: String,
    val isDark: Boolean,
    val previewSwatches: List<Long>,
    val app: AppPaletteColors,
    val editor: EditorPaletteColors,
    val terminal: TerminalPaletteColors
)

/**
 * Stage 16 Curated 7-Theme Studio Registry for App UI, Sora Code Editor, and ANSI Terminal.
 * - `deep_obsidian` preserves 100% of the exact Stage 6–15 default colors bit-for-bit.
 * - `clean_light` is carefully engineered to meet WCAG AA (>= 4.5:1) contrast on all text surfaces.
 */
object CodeForgeThemePresets {

    const val DEFAULT_THEME_ID = "deep_obsidian"

    val DEEP_OBSIDIAN = CodeForgeThemePreset(
        id = "deep_obsidian",
        displayName = "Deep Obsidian",
        subtitleEn = "Default flagship dark studio with Electric Indigo & Emerald",
        subtitleOdia = "ଡିଫଲ୍ଟ ପ୍ରିମିୟମ୍ ଡାର୍କ ଥିମ୍ (Electric Indigo ଓ Emerald)",
        isDark = true,
        previewSwatches = listOf(0xFF0B0F17, 0xFF131926, 0xFF6366F1, 0xFF10B981, 0xFFF59E0B),
        app = AppPaletteColors(
            isDark = true,
            background = 0xFF0B0F17,
            surface = 0xFF131926,
            surfaceLow = 0xFF0F1420,
            surfaceContainer = 0xFF1A2233,
            surfaceHigh = 0xFF202A3E,
            primary = 0xFF818CF8,
            onPrimary = 0xFFF8FAFC,
            primaryContainer = 0xFF1E224A,
            onPrimaryContainer = 0xFF818CF8,
            secondary = 0xFF10B981,
            onSecondary = 0xFF022117,
            secondaryContainer = 0xFF073629,
            onSecondaryContainer = 0xFF10B981,
            tertiary = 0xFFF59E0B,
            onTertiary = 0xFF271700,
            tertiaryContainer = 0xFF3E2806,
            onTertiaryContainer = 0xFFF59E0B,
            error = 0xFFF43F5E,
            onError = 0xFFFFF1F2,
            errorContainer = 0xFF47111F,
            onErrorContainer = 0xFFF43F5E,
            onSurface = 0xFFF1F5F9,
            onSurfaceVariant = 0xFF94A3B8,
            outline = 0xFF64748B,
            outlineVariant = 0xFF263248
        ),
        editor = EditorPaletteColors(
            isDark = true,
            backgroundArgb = 0xFF0B0F17.toInt(),
            gutterBackgroundArgb = 0xFF0F1420.toInt(),
            gutterTextArgb = 0xFF64748B.toInt(),
            gutterCurrentLineArgb = 0xFF818CF8.toInt(),
            dividerArgb = 0xFF263248.toInt(),
            currentLineArgb = 0xFF131926.toInt(),
            selectionArgb = 0xFF283066.toInt(),
            matchedTextArgb = 0xFF3E2806.toInt(),
            textArgb = 0xFFF1F5F9.toInt(),
            keywordArgb = 0xFFC084FC.toInt(),
            stringArgb = 0xFF34D399.toInt(),
            commentArgb = 0xFF64748B.toInt(),
            numberArgb = 0xFFF59E0B.toInt(),
            operatorArgb = 0xFF38BDF8.toInt(),
            functionNameArgb = 0xFF60A5FA.toInt(),
            htmlTagArgb = 0xFFF472B6.toInt()
        ),
        terminal = TerminalPaletteColors(
            isDark = true,
            background = 0xFF0B0F17,
            headerSurface = 0xFF131926,
            inputSurface = 0xFF0F1420,
            divider = 0xFF263248,
            foreground = 0xFFF1F5F9,
            secondaryText = 0xFF94A3B8,
            promptAccent = 0xFF10B981,
            cursorColor = 0xFF6366F1,
            chipSurface = 0xFF1A2233,
            accentError = 0xFFF43F5E,
            accentWarn = 0xFFF59E0B,
            accentInfo = 0xFF38BDF8,
            ansiColors = listOf(
                0xFF1E293B, 0xFFF43F5E, 0xFF10B981, 0xFFF59E0B,
                0xFF6366F1, 0xFFC084FC, 0xFF38BDF8, 0xFFF1F5F9
            )
        )
    )

    val AMOLED_BLACK = CodeForgeThemePreset(
        id = "amoled_black",
        displayName = "AMOLED Black",
        subtitleEn = "True #000000 OLED pitch-black for battery savings & crisp focus",
        subtitleOdia = "ସମ୍ପୂର୍ଣ୍ଣ କଳା (#000000) OLED ଥିମ୍ — ବ୍ୟାଟେରୀ ବଞ୍ଚାଏ",
        isDark = true,
        previewSwatches = listOf(0xFF000000, 0xFF0A0A0D, 0xFF818CF8, 0xFF34D399, 0xFF38BDF8),
        app = AppPaletteColors(
            isDark = true,
            background = 0xFF000000,
            surface = 0xFF08090C,
            surfaceLow = 0xFF050608,
            surfaceContainer = 0xFF11131A,
            surfaceHigh = 0xFF1A1D27,
            primary = 0xFF818CF8,
            onPrimary = 0xFF090B1A,
            primaryContainer = 0xFF212654,
            onPrimaryContainer = 0xFFE0E7FF,
            secondary = 0xFF34D399,
            onSecondary = 0xFF04261B,
            secondaryContainer = 0xFF093125,
            onSecondaryContainer = 0xFFA7F3D0,
            tertiary = 0xFFFBBF24,
            onTertiary = 0xFF291900,
            tertiaryContainer = 0xFF3A2605,
            onTertiaryContainer = 0xFFFEF3C7,
            error = 0xFFFB7185,
            onError = 0xFF2E0710,
            errorContainer = 0xFF47101C,
            onErrorContainer = 0xFFFFE4E6,
            onSurface = 0xFFF8FAFC,
            onSurfaceVariant = 0xFFA1A8B8,
            outline = 0xFF2A2F3D,
            outlineVariant = 0xFF1D212B
        ),
        editor = EditorPaletteColors(
            isDark = true,
            backgroundArgb = 0xFF000000.toInt(),
            gutterBackgroundArgb = 0xFF050608.toInt(),
            gutterTextArgb = 0xFF6B7280.toInt(),
            gutterCurrentLineArgb = 0xFF818CF8.toInt(),
            dividerArgb = 0xFF1D212B.toInt(),
            currentLineArgb = 0xFF0F1117.toInt(),
            selectionArgb = 0xFF242B5E.toInt(),
            matchedTextArgb = 0xFF3A2605.toInt(),
            textArgb = 0xFFF8FAFC.toInt(),
            keywordArgb = 0xFFD8B4FE.toInt(),
            stringArgb = 0xFF4ADE80.toInt(),
            commentArgb = 0xFF6B7280.toInt(),
            numberArgb = 0xFFFBBF24.toInt(),
            operatorArgb = 0xFF38BDF8.toInt(),
            functionNameArgb = 0xFF93C5FD.toInt(),
            htmlTagArgb = 0xFFFB7185.toInt()
        ),
        terminal = TerminalPaletteColors(
            isDark = true,
            background = 0xFF000000,
            headerSurface = 0xFF090B0F,
            inputSurface = 0xFF050608,
            divider = 0xFF1E222D,
            foreground = 0xFFF8FAFC,
            secondaryText = 0xFF9CA3AF,
            promptAccent = 0xFF34D399,
            cursorColor = 0xFF818CF8,
            chipSurface = 0xFF12151E,
            accentError = 0xFFFB7185,
            accentWarn = 0xFFFBBF24,
            accentInfo = 0xFF38BDF8,
            ansiColors = listOf(
                0xFF18181B, 0xFFFB7185, 0xFF4ADE80, 0xFFFBBF24,
                0xFF818CF8, 0xFFD8B4FE, 0xFF38BDF8, 0xFFF8FAFC
            )
        )
    )

    val ONE_DARK = CodeForgeThemePreset(
        id = "one_dark",
        displayName = "One Dark",
        subtitleEn = "Classic Atom / VS Code One Dark balanced syntax palette",
        subtitleOdia = "ଲୋକପ୍ରିୟ VS Code One Dark ଆରାମଦାୟକ କୋଡିଂ ଥିମ୍",
        isDark = true,
        previewSwatches = listOf(0xFF282C34, 0xFF21252B, 0xFF61AFEF, 0xFF98C379, 0xFFC678DD),
        app = AppPaletteColors(
            isDark = true,
            background = 0xFF21252B,
            surface = 0xFF282C34,
            surfaceLow = 0xFF23272E,
            surfaceContainer = 0xFF2F343E,
            surfaceHigh = 0xFF373D49,
            primary = 0xFF61AFEF,
            onPrimary = 0xFF0B1C2C,
            primaryContainer = 0xFF23394E,
            onPrimaryContainer = 0xFFD7ECFD,
            secondary = 0xFF98C379,
            onSecondary = 0xFF17270D,
            secondaryContainer = 0xFF2B3B22,
            onSecondaryContainer = 0xFFDCF2CC,
            tertiary = 0xFFE5C07B,
            onTertiary = 0xFF2C2008,
            tertiaryContainer = 0xFF43351C,
            onTertiaryContainer = 0xFFF9E9C8,
            error = 0xFFE06C75,
            onError = 0xFF2B0E11,
            errorContainer = 0xFF472024,
            onErrorContainer = 0xFFFAD8DB,
            onSurface = 0xFFDCDEE4,
            onSurfaceVariant = 0xFF9DA5B4,
            outline = 0xFF4B5263,
            outlineVariant = 0xFF3A404D
        ),
        editor = EditorPaletteColors(
            isDark = true,
            backgroundArgb = 0xFF282C34.toInt(),
            gutterBackgroundArgb = 0xFF21252B.toInt(),
            gutterTextArgb = 0xFF636D83.toInt(),
            gutterCurrentLineArgb = 0xFFABB2BF.toInt(),
            dividerArgb = 0xFF3A404D.toInt(),
            currentLineArgb = 0xFF2C313C.toInt(),
            selectionArgb = 0xFF3E4451.toInt(),
            matchedTextArgb = 0xFF43351C.toInt(),
            textArgb = 0xFFABB2BF.toInt(),
            keywordArgb = 0xFFC678DD.toInt(),
            stringArgb = 0xFF98C379.toInt(),
            commentArgb = 0xFF7F848E.toInt(),
            numberArgb = 0xFFD19A66.toInt(),
            operatorArgb = 0xFF56B6C2.toInt(),
            functionNameArgb = 0xFF61AFEF.toInt(),
            htmlTagArgb = 0xFFE06C75.toInt()
        ),
        terminal = TerminalPaletteColors(
            isDark = true,
            background = 0xFF21252B,
            headerSurface = 0xFF282C34,
            inputSurface = 0xFF23272E,
            divider = 0xFF3A404D,
            foreground = 0xFFDCDEE4,
            secondaryText = 0xFF9DA5B4,
            promptAccent = 0xFF98C379,
            cursorColor = 0xFF61AFEF,
            chipSurface = 0xFF2F343E,
            accentError = 0xFFE06C75,
            accentWarn = 0xFFE5C07B,
            accentInfo = 0xFF56B6C2,
            ansiColors = listOf(
                0xFF282C34, 0xFFE06C75, 0xFF98C379, 0xFFE5C07B,
                0xFF61AFEF, 0xFFC678DD, 0xFF56B6C2, 0xFFABB2BF
            )
        )
    )

    val DRACULA = CodeForgeThemePreset(
        id = "dracula",
        displayName = "Dracula",
        subtitleEn = "Vibrant purple, pink, cyan & mint dark developer theme",
        subtitleOdia = "ରଙ୍ଗୀନ ବାଇଗଣୀ ଓ ସବୁଜ Dracula ଡାର୍କ ଥିମ୍",
        isDark = true,
        previewSwatches = listOf(0xFF282A36, 0xFF1E1F29, 0xFFBD93F9, 0xFF50FA7B, 0xFFFF79C6),
        app = AppPaletteColors(
            isDark = true,
            background = 0xFF1E1F29,
            surface = 0xFF282A36,
            surfaceLow = 0xFF21222C,
            surfaceContainer = 0xFF313442,
            surfaceHigh = 0xFF3C3F51,
            primary = 0xFFBD93F9,
            onPrimary = 0xFF1A0F2E,
            primaryContainer = 0xFF3D2E5E,
            onPrimaryContainer = 0xFFECE0FF,
            secondary = 0xFF50FA7B,
            onSecondary = 0xFF072910,
            secondaryContainer = 0xFF1B3F28,
            onSecondaryContainer = 0xFFC5FFD4,
            tertiary = 0xFFFFB86C,
            onTertiary = 0xFF2F1A04,
            tertiaryContainer = 0xFF4A3016,
            onTertiaryContainer = 0xFFFFE5C7,
            error = 0xFFFF5555,
            onError = 0xFF2D0404,
            errorContainer = 0xFF4D1A1D,
            onErrorContainer = 0xFFFFD4D4,
            onSurface = 0xFFF8F8F2,
            onSurfaceVariant = 0xFFB0B8D4,
            outline = 0xFF535975,
            outlineVariant = 0xFF44475A
        ),
        editor = EditorPaletteColors(
            isDark = true,
            backgroundArgb = 0xFF282A36.toInt(),
            gutterBackgroundArgb = 0xFF21222C.toInt(),
            gutterTextArgb = 0xFF6272A4.toInt(),
            gutterCurrentLineArgb = 0xFFBD93F9.toInt(),
            dividerArgb = 0xFF44475A.toInt(),
            currentLineArgb = 0xFF323544.toInt(),
            selectionArgb = 0xFF44475A.toInt(),
            matchedTextArgb = 0xFF4A3016.toInt(),
            textArgb = 0xFFF8F8F2.toInt(),
            keywordArgb = 0xFFFF79C6.toInt(),
            stringArgb = 0xFFF1FA8C.toInt(),
            commentArgb = 0xFF6272A4.toInt(),
            numberArgb = 0xFFBD93F9.toInt(),
            operatorArgb = 0xFF8BE9FD.toInt(),
            functionNameArgb = 0xFF50FA7B.toInt(),
            htmlTagArgb = 0xFFFF79C6.toInt()
        ),
        terminal = TerminalPaletteColors(
            isDark = true,
            background = 0xFF1E1F29,
            headerSurface = 0xFF282A36,
            inputSurface = 0xFF21222C,
            divider = 0xFF44475A,
            foreground = 0xFFF8F8F2,
            secondaryText = 0xFFB0B8D4,
            promptAccent = 0xFF50FA7B,
            cursorColor = 0xFFBD93F9,
            chipSurface = 0xFF313442,
            accentError = 0xFFFF5555,
            accentWarn = 0xFFFFB86C,
            accentInfo = 0xFF8BE9FD,
            ansiColors = listOf(
                0xFF21222C, 0xFFFF5555, 0xFF50FA7B, 0xFFF1FA8C,
                0xFFBD93F9, 0xFFFF79C6, 0xFF8BE9FD, 0xFFF8F8F2
            )
        )
    )

    val NORD = CodeForgeThemePreset(
        id = "nord",
        displayName = "Nord",
        subtitleEn = "Calm arctic blue-slate tones designed for long sessions",
        subtitleOdia = "ଆଖିକୁ ଶାନ୍ତି ଦେଉଥିବା ନୀଳ-ସ୍ଲେଟ୍ Nord ଥିମ୍",
        isDark = true,
        previewSwatches = listOf(0xFF2E3440, 0xFF242933, 0xFF88C0D0, 0xFFA3BE8C, 0xFFEBCB8B),
        app = AppPaletteColors(
            isDark = true,
            background = 0xFF242933,
            surface = 0xFF2E3440,
            surfaceLow = 0xFF282D38,
            surfaceContainer = 0xFF3B4252,
            surfaceHigh = 0xFF434C5E,
            primary = 0xFF88C0D0,
            onPrimary = 0xFF0E252D,
            primaryContainer = 0xFF2B4652,
            onPrimaryContainer = 0xFFD9F1F7,
            secondary = 0xFFA3BE8C,
            onSecondary = 0xFF192610,
            secondaryContainer = 0xFF314029,
            onSecondaryContainer = 0xFFE0EED4,
            tertiary = 0xFFEBCB8B,
            onTertiary = 0xFF2D2109,
            tertiaryContainer = 0xFF473B21,
            onTertiaryContainer = 0xFFFAEDD0,
            error = 0xFFBF616A,
            onError = 0xFFFFFFFF,
            errorContainer = 0xFF4A252A,
            onErrorContainer = 0xFFF7D4D8,
            onSurface = 0xFFECEFF4,
            onSurfaceVariant = 0xFFB8C2D4,
            outline = 0xFF566075,
            outlineVariant = 0xFF434C5E
        ),
        editor = EditorPaletteColors(
            isDark = true,
            backgroundArgb = 0xFF2E3440.toInt(),
            gutterBackgroundArgb = 0xFF242933.toInt(),
            gutterTextArgb = 0xFF67748C.toInt(),
            gutterCurrentLineArgb = 0xFF88C0D0.toInt(),
            dividerArgb = 0xFF434C5E.toInt(),
            currentLineArgb = 0xFF3B4252.toInt(),
            selectionArgb = 0xFF434C5E.toInt(),
            matchedTextArgb = 0xFF473B21.toInt(),
            textArgb = 0xFFECEFF4.toInt(),
            keywordArgb = 0xFF81A1C1.toInt(),
            stringArgb = 0xFFA3BE8C.toInt(),
            commentArgb = 0xFF7B88A1.toInt(),
            numberArgb = 0xFFB48EAD.toInt(),
            operatorArgb = 0xFF88C0D0.toInt(),
            functionNameArgb = 0xFF8FBCBB.toInt(),
            htmlTagArgb = 0xFFD08770.toInt()
        ),
        terminal = TerminalPaletteColors(
            isDark = true,
            background = 0xFF242933,
            headerSurface = 0xFF2E3440,
            inputSurface = 0xFF282D38,
            divider = 0xFF434C5E,
            foreground = 0xFFECEFF4,
            secondaryText = 0xFFB8C2D4,
            promptAccent = 0xFFA3BE8C,
            cursorColor = 0xFF88C0D0,
            chipSurface = 0xFF3B4252,
            accentError = 0xFFBF616A,
            accentWarn = 0xFFEBCB8B,
            accentInfo = 0xFF88C0D0,
            ansiColors = listOf(
                0xFF3B4252, 0xFFBF616A, 0xFFA3BE8C, 0xFFEBCB8B,
                0xFF81A1C1, 0xFFB48EAD, 0xFF88C0D0, 0xFFE5E9F0
            )
        )
    )

    val GRUVBOX_DARK = CodeForgeThemePreset(
        id = "gruvbox_dark",
        displayName = "Gruvbox Dark",
        subtitleEn = "Warm retro charcoal with amber, sage green & aqua accents",
        subtitleOdia = "ଉଷ୍ମ ରେଟ୍ରୋ Gruvbox ଡାର୍କ ଥିମ୍ (ଆମ୍ବର୍ ଓ ସବୁଜ)",
        isDark = true,
        previewSwatches = listOf(0xFF282828, 0xFF1D2021, 0xFFFABD2F, 0xFFB8BB26, 0xFF83A598),
        app = AppPaletteColors(
            isDark = true,
            background = 0xFF1D2021,
            surface = 0xFF282828,
            surfaceLow = 0xFF222222,
            surfaceContainer = 0xFF32302F,
            surfaceHigh = 0xFF3C3836,
            primary = 0xFFFABD2F,
            onPrimary = 0xFF281E00,
            primaryContainer = 0xFF503D10,
            onPrimaryContainer = 0xFFFFEAB0,
            secondary = 0xFFB8BB26,
            onSecondary = 0xFF1F2204,
            secondaryContainer = 0xFF3C3E14,
            onSecondaryContainer = 0xFFEAF0AE,
            tertiary = 0xFF83A598,
            onTertiary = 0xFF11231D,
            tertiaryContainer = 0xFF263B35,
            onTertiaryContainer = 0xFFD4ECE3,
            error = 0xFFFB4934,
            onError = 0xFF2B0602,
            errorContainer = 0xFF4F1A14,
            onErrorContainer = 0xFFFFD5CE,
            onSurface = 0xFFEBDBB2,
            onSurfaceVariant = 0xFFBDAE93,
            outline = 0xFF665C54,
            outlineVariant = 0xFF504945
        ),
        editor = EditorPaletteColors(
            isDark = true,
            backgroundArgb = 0xFF282828.toInt(),
            gutterBackgroundArgb = 0xFF1D2021.toInt(),
            gutterTextArgb = 0xFF7C6F64.toInt(),
            gutterCurrentLineArgb = 0xFFFABD2F.toInt(),
            dividerArgb = 0xFF504945.toInt(),
            currentLineArgb = 0xFF32302F.toInt(),
            selectionArgb = 0xFF504945.toInt(),
            matchedTextArgb = 0xFF503D10.toInt(),
            textArgb = 0xFFEBDBB2.toInt(),
            keywordArgb = 0xFFFB4934.toInt(),
            stringArgb = 0xFFB8BB26.toInt(),
            commentArgb = 0xFF928374.toInt(),
            numberArgb = 0xFFD3869B.toInt(),
            operatorArgb = 0xFF8EC07C.toInt(),
            functionNameArgb = 0xFFFABD2F.toInt(),
            htmlTagArgb = 0xFFFE8019.toInt()
        ),
        terminal = TerminalPaletteColors(
            isDark = true,
            background = 0xFF1D2021,
            headerSurface = 0xFF282828,
            inputSurface = 0xFF222222,
            divider = 0xFF504945,
            foreground = 0xFFEBDBB2,
            secondaryText = 0xFFBDAE93,
            promptAccent = 0xFFB8BB26,
            cursorColor = 0xFFFABD2F,
            chipSurface = 0xFF32302F,
            accentError = 0xFFFB4934,
            accentWarn = 0xFFFE8019,
            accentInfo = 0xFF83A598,
            ansiColors = listOf(
                0xFF282828, 0xFFFB4934, 0xFFB8BB26, 0xFFFABD2F,
                0xFF83A598, 0xFFD3869B, 0xFF8EC07C, 0xFFEBDBB2
            )
        )
    )

    val CLEAN_LIGHT = CodeForgeThemePreset(
        id = "clean_light",
        displayName = "Clean Light",
        subtitleEn = "High-contrast daylight studio (WCAG AA readable outdoors)",
        subtitleOdia = "ଦିନବେଳା ସ୍ପଷ୍ଟ ଦେଖାଯାଉଥିବା Clean Light ଥିମ୍ (WCAG AA)",
        isDark = false,
        previewSwatches = listOf(0xFFF8FAFC, 0xFFFFFFFF, 0xFF4338CA, 0xFF047857, 0xFFB45309),
        app = AppPaletteColors(
            isDark = false,
            background = 0xFFF8FAFC,
            surface = 0xFFFFFFFF,
            surfaceLow = 0xFFF1F5F9,
            surfaceContainer = 0xFFEBF0F7,
            surfaceHigh = 0xFFE2E8F0,
            primary = 0xFF4338CA,
            onPrimary = 0xFFFFFFFF,
            primaryContainer = 0xFFE0E7FF,
            onPrimaryContainer = 0xFF1E1B4B,
            secondary = 0xFF047857,
            onSecondary = 0xFFFFFFFF,
            secondaryContainer = 0xFFD1FAE5,
            onSecondaryContainer = 0xFF064E3B,
            tertiary = 0xFFB45309,
            onTertiary = 0xFFFFFFFF,
            tertiaryContainer = 0xFFFEF3C7,
            onTertiaryContainer = 0xFF451A03,
            error = 0xFFBE123C,
            onError = 0xFFFFFFFF,
            errorContainer = 0xFFFFE4E6,
            onErrorContainer = 0xFF4C0519,
            onSurface = 0xFF0F172A,
            onSurfaceVariant = 0xFF475569,
            outline = 0xFF94A3B8,
            outlineVariant = 0xFFCBD5E1
        ),
        editor = EditorPaletteColors(
            isDark = false,
            backgroundArgb = 0xFFFFFFFF.toInt(),
            gutterBackgroundArgb = 0xFFF1F5F9.toInt(),
            gutterTextArgb = 0xFF475569.toInt(),
            gutterCurrentLineArgb = 0xFF4338CA.toInt(),
            dividerArgb = 0xFFCBD5E1.toInt(),
            currentLineArgb = 0xFFF1F5F9.toInt(),
            selectionArgb = 0xFFC7D2FE.toInt(),
            matchedTextArgb = 0xFFFEF08A.toInt(),
            textArgb = 0xFF0F172A.toInt(),
            keywordArgb = 0xFF6D28D9.toInt(),
            stringArgb = 0xFF047857.toInt(),
            commentArgb = 0xFF475569.toInt(),
            numberArgb = 0xFFB45309.toInt(),
            operatorArgb = 0xFF0369A1.toInt(),
            functionNameArgb = 0xFF1D4ED8.toInt(),
            htmlTagArgb = 0xFFBE123C.toInt()
        ),
        terminal = TerminalPaletteColors(
            isDark = false,
            background = 0xFFF8FAFC,
            headerSurface = 0xFFFFFFFF,
            inputSurface = 0xFFF1F5F9,
            divider = 0xFFCBD5E1,
            foreground = 0xFF0F172A,
            secondaryText = 0xFF475569,
            promptAccent = 0xFF047857,
            cursorColor = 0xFF4338CA,
            chipSurface = 0xFFE2E8F0,
            accentError = 0xFFBE123C,
            accentWarn = 0xFFB45309,
            accentInfo = 0xFF0369A1,
            ansiColors = listOf(
                0xFF0F172A, 0xFFBE123C, 0xFF047857, 0xFFB45309,
                0xFF1D4ED8, 0xFF6D28D9, 0xFF0369A1, 0xFF334155
            )
        )
    )

    val ALL: List<CodeForgeThemePreset> = listOf(
        DEEP_OBSIDIAN,
        AMOLED_BLACK,
        ONE_DARK,
        DRACULA,
        NORD,
        GRUVBOX_DARK,
        CLEAN_LIGHT
    )

    fun findById(id: String?): CodeForgeThemePreset {
        if (id.isNullOrBlank()) return DEEP_OBSIDIAN
        return ALL.firstOrNull { it.id.equals(id.trim(), ignoreCase = true) } ?: DEEP_OBSIDIAN
    }

    fun isValidId(id: String?): Boolean {
        if (id.isNullOrBlank()) return false
        return ALL.any { it.id.equals(id.trim(), ignoreCase = true) }
    }

    /**
     * Computes WCAG 2.1 relative luminance contrast ratio (1.0 .. 21.0) between two ARGB colors.
     * Standard AA readability requires >= 4.5 for normal text.
     */
    fun wcagContrastRatio(foregroundArgb: Long, backgroundArgb: Long): Double {
        val l1 = relativeLuminance(foregroundArgb)
        val l2 = relativeLuminance(backgroundArgb)
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    private fun relativeLuminance(argb: Long): Double {
        val r = linearize(((argb shr 16) and 0xFF) / 255.0)
        val g = linearize(((argb shr 8) and 0xFF) / 255.0)
        val b = linearize((argb and 0xFF) / 255.0)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    private fun linearize(channel: Double): Double {
        return if (channel <= 0.03928) channel / 12.92 else ((channel + 0.055) / 1.055).pow(2.4)
    }
}
