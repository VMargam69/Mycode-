package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.example.patchforge.theme.CodeForgeThemePresets

@Composable
fun PatchForgeTheme(
    appThemeId: String = CodeForgeThemePresets.DEFAULT_THEME_ID,
    content: @Composable () -> Unit
) {
    val colorScheme = remember(appThemeId) {
        CodeForgeThemePresets.findById(appThemeId).app.toMaterial3ColorScheme()
    }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
