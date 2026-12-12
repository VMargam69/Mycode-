package com.example.patchforge.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.patchforge.workspace.CodeLanguage
import com.example.ui.theme.JetBrainsMonoFamily
import java.util.Locale

/**
 * Compact VS Code / Acode-style file-type glyph icon rendered inside a uniform square box
 * so filenames stay perfectly aligned across the File Explorer tree and Editor Tab strip.
 */
@Composable
fun CompactFileTypeIcon(
    fileName: String,
    language: CodeLanguage,
    modifier: Modifier = Modifier,
    boxSize: Dp = 18.dp
) {
    val lower = fileName.lowercase(Locale.US)
    Box(
        modifier = modifier.size(boxSize),
        contentAlignment = Alignment.Center
    ) {
        when {
            lower == ".gitignore" || lower == ".gitattributes" || lower == ".gitmodules" -> {
                Icon(
                    imageVector = Icons.Default.AccountTree,
                    contentDescription = null,
                    tint = Color(0xFFF97316),
                    modifier = Modifier.size(boxSize - 2.dp)
                )
            }
            lower.endsWith(".gradle") || lower.endsWith(".gradle.kts") || lower == "gradle.properties" -> {
                Icon(
                    imageVector = Icons.Default.Build,
                    contentDescription = null,
                    tint = Color(0xFF14B8A6),
                    modifier = Modifier.size(boxSize - 3.dp)
                )
            }
            lower.endsWith(".properties") || lower.endsWith(".pro") || lower.endsWith(".cfg") -> {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = null,
                    tint = Color(0xFF60A5FA),
                    modifier = Modifier.size(boxSize - 2.dp)
                )
            }
            lower == "gradlew" || lower.endsWith(".sh") || lower.endsWith(".bat") -> {
                Icon(
                    imageVector = Icons.Default.Terminal,
                    contentDescription = null,
                    tint = Color(0xFF94A3B8),
                    modifier = Modifier.size(boxSize - 2.dp)
                )
            }
            lower.endsWith(".json") -> {
                GlyphText("{}", Color(0xFFFBBF24), 11f)
            }
            lower.endsWith(".yml") || lower.endsWith(".yaml") -> {
                GlyphText("YML", Color(0xFFF59E0B), 7.5f)
            }
            lower.endsWith(".toml") -> {
                GlyphText("[T]", Color(0xFF94A3B8), 9.5f)
            }
            lower.endsWith(".kt") || lower.endsWith(".kts") -> {
                GlyphText("K", Color(0xFFA78BFA), 11.5f)
            }
            lower.endsWith(".java") -> {
                GlyphText("J", Color(0xFFFB923C), 11.5f)
            }
            lower.endsWith(".xml") || lower.endsWith(".svg") || lower.endsWith(".html") -> {
                GlyphText("<>", Color(0xFFF97316), 9.5f)
            }
            lower.endsWith(".cpp") || lower.endsWith(".cc") || lower.endsWith(".c") ||
                lower.endsWith(".h") || lower.endsWith(".hpp") || lower == "cmakelists.txt" -> {
                GlyphText("C+", Color(0xFF38BDF8), 9.5f)
            }
            lower.endsWith(".js") || lower.endsWith(".ts") -> {
                GlyphText("JS", Color(0xFFFACC15), 9f)
            }
            lower.endsWith(".css") -> {
                GlyphText("#", Color(0xFF34D399), 11.5f)
            }
            lower.endsWith(".md") -> {
                GlyphText("M", Color(0xFF60A5FA), 11f)
            }
            else -> {
                Icon(
                    imageVector = Icons.Default.Description,
                    contentDescription = null,
                    tint = languageBadgeColor(language),
                    modifier = Modifier.size(boxSize - 2.dp)
                )
            }
        }
    }
}

@Composable
private fun GlyphText(
    symbol: String,
    color: Color,
    fontSizeSp: Float
) {
    Text(
        text = symbol,
        color = color,
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = fontSizeSp.sp,
        lineHeight = (fontSizeSp + 1f).sp,
        maxLines = 1
    )
}
