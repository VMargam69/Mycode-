package com.example.patchforge.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.patchforge.splash.SplashConfig
import com.example.patchforge.splash.SplashConfigInjector
import com.example.patchforge.splash.SplashExitAnimation
import com.example.patchforge.splash.SplashLogoSource
import java.util.Locale

private val SPLASH_LIGHT_SWATCHES = listOf("#FFFFFF", "#F8FAFC", "#EEF2FF", "#ECFDF5", "#FEF3C7")
private val SPLASH_DARK_SWATCHES = listOf("#121212", "#0B0F17", "#131926", "#1E1B4B", "#064E3B")

/**
 * Stage 8 Android 12+ Splash Studio:
 * - Logo Source: Use App Icon OR Upload Local File
 * - Light/Dark live launch preview, Logo Size (50-150%), Padding (0-35%)
 * - Light/Dark background colors + Light Gradient option + Android 12+ Icon BG + Transparent toggle
 * - Duration (0.0s-1.5s) + Exit Animation (Fade out / None)
 * - Opt-in idempotent code injection checkboxes (Gradle dependency + MainActivity installSplashScreen())
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SplashStudioSheet(
    appIconBitmap: Bitmap?,
    customLogoBitmap: Bitmap?,
    customLogoFileName: String?,
    isApplying: Boolean,
    onDismiss: () -> Unit,
    onOpenGuide: () -> Unit,
    onUploadLocalLogoFile: () -> Unit,
    onApplySplashScreen: (SplashConfig) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var logoSource by remember { mutableStateOf(SplashLogoSource.APP_ICON) }
    var previewDarkMode by remember { mutableStateOf(true) }
    var logoSizeScale by remember { mutableFloatStateOf(1.0f) }
    var paddingFraction by remember { mutableFloatStateOf(0.15f) }
    var lightBgHex by remember { mutableStateOf("#FFFFFF") }
    var darkBgHex by remember { mutableStateOf("#121212") }
    var useLightGradient by remember { mutableStateOf(false) }
    var iconBgHex by remember { mutableStateOf("#6366F1") }
    var iconBgTransparent by remember { mutableStateOf(true) }
    var durationSeconds by remember { mutableFloatStateOf(0.8f) }
    var exitAnimation by remember { mutableStateOf(SplashExitAnimation.FADE_OUT) }
    var addGradleDep by remember { mutableStateOf(true) }
    var injectMainActivity by remember { mutableStateOf(true) }

    val activePreviewBitmap = when (logoSource) {
        SplashLogoSource.APP_ICON -> appIconBitmap ?: customLogoBitmap
        SplashLogoSource.LOCAL_FILE -> customLogoBitmap ?: appIconBitmap
    }

    val lightBgColor = remember(lightBgHex) {
        runCatching { Color(android.graphics.Color.parseColor(SplashConfigInjector.normalizeHex(lightBgHex, "#FFFFFF"))) }
            .getOrDefault(Color.White)
    }
    val darkBgColor = remember(darkBgHex) {
        runCatching { Color(android.graphics.Color.parseColor(SplashConfigInjector.normalizeHex(darkBgHex, "#121212"))) }
            .getOrDefault(Color(0xFF121212))
    }
    val iconBgColor = remember(iconBgHex) {
        runCatching { Color(android.graphics.Color.parseColor(SplashConfigInjector.normalizeHex(iconBgHex, "#6366F1"))) }
            .getOrDefault(Color(0xFF6366F1))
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text(
                            text = "Splash Studio (Android 12+)",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Design Theme.SplashScreen + safe idempotent MainActivity setup",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                GuideHelpIconButton(onClick = onOpenGuide, testTag = "splash_studio_guide_button")
            }

            // Live Launch Screen Preview (Light / Dark Toggle)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = !previewDarkMode,
                    onClick = { previewDarkMode = false },
                    leadingIcon = { Icon(Icons.Default.LightMode, contentDescription = null, modifier = Modifier.size(15.dp)) },
                    label = { Text("Light Preview") },
                    modifier = Modifier.testTag("splash_preview_light_chip")
                )
                FilterChip(
                    selected = previewDarkMode,
                    onClick = { previewDarkMode = true },
                    leadingIcon = { Icon(Icons.Default.DarkMode, contentDescription = null, modifier = Modifier.size(15.dp)) },
                    label = { Text("Dark Preview") },
                    modifier = Modifier.testTag("splash_preview_dark_chip")
                )
            }

            val previewBgModifier = if (!previewDarkMode && useLightGradient) {
                Modifier.background(Brush.verticalGradient(listOf(lightBgColor, iconBgColor.copy(alpha = 0.25f))))
            } else {
                Modifier.background(if (previewDarkMode) darkBgColor else lightBgColor)
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .then(previewBgModifier)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                    .testTag("splash_live_preview_box"),
                contentAlignment = Alignment.Center
            ) {
                // Android 12+ Circular Splash Icon Badge
                Box(
                    modifier = Modifier
                        .size(92.dp)
                        .clip(CircleShape)
                        .background(if (iconBgTransparent) Color.Transparent else iconBgColor),
                    contentAlignment = Alignment.Center
                ) {
                    val effectiveDp = (92f * (1f - 2f * paddingFraction).coerceAtLeast(0.25f) * logoSizeScale).coerceIn(28f, 96f).dp
                    if (activePreviewBitmap != null) {
                        val img = remember(activePreviewBitmap) { activePreviewBitmap.asImageBitmap() }
                        Image(
                            bitmap = img,
                            contentDescription = "Splash screen logo preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(effectiveDp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Image,
                            contentDescription = null,
                            tint = if (previewDarkMode) Color.White else Color(0xFF0F172A),
                            modifier = Modifier.size(44.dp)
                        )
                    }
                }

                // Bottom duration / animation badge
                Surface(
                    color = Color.Black.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp)
                ) {
                    Text(
                        text = "${String.format(Locale.US, "%.1fs", durationSeconds)} • ${exitAnimation.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            // Logo Source Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SplashLogoSource.entries.forEach { src ->
                    FilterChip(
                        selected = logoSource == src,
                        onClick = { logoSource = src },
                        label = { Text(src.label, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            if (logoSource == SplashLogoSource.LOCAL_FILE) {
                FilledTonalButton(
                    onClick = onUploadLocalLogoFile,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("splash_upload_local_logo_button")
                ) {
                    Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(customLogoFileName?.let { "Logo: $it" } ?: "Upload Local Logo (PNG/WebP/SVG)")
                }
            }

            // Size & Padding Sliders
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Logo Size: ${(logoSizeScale * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Slider(value = logoSizeScale, onValueChange = { logoSizeScale = it }, valueRange = 0.50f..1.50f)

                Text(
                    text = "Padding: ${(paddingFraction * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Slider(value = paddingFraction, onValueChange = { paddingFraction = it }, valueRange = 0.00f..0.35f)
            }

            // Background Colors (Light & Dark)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = lightBgHex,
                    onValueChange = { lightBgHex = it.take(7) },
                    label = { Text("Background (Light)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = darkBgHex,
                    onValueChange = { darkBgHex = it.take(7) },
                    label = { Text("Background (Dark)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SPLASH_LIGHT_SWATCHES.forEach { hex ->
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color(android.graphics.Color.parseColor(hex)))
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                                .clickable { lightBgHex = hex }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SPLASH_DARK_SWATCHES.forEach { hex ->
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color(android.graphics.Color.parseColor(hex)))
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                                .clickable { darkBgHex = hex }
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clickable { useLightGradient = !useLightGradient }
            ) {
                Checkbox(checked = useLightGradient, onCheckedChange = { useLightGradient = it })
                Text("Gradient Background (Light)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
            }

            // Android 12+ Icon Background Color + Transparent Checkbox
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = iconBgHex,
                    onValueChange = { iconBgHex = it.take(7) },
                    enabled = !iconBgTransparent,
                    label = { Text("Android 12+ Icon BG") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { iconBgTransparent = !iconBgTransparent }
                ) {
                    Checkbox(checked = iconBgTransparent, onCheckedChange = { iconBgTransparent = it })
                    Text("Transparent", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                }
            }

            // Duration + Exit Animation
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Splash Duration: ${String.format(Locale.US, "%.1fs", durationSeconds)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Slider(value = durationSeconds, onValueChange = { durationSeconds = it }, valueRange = 0.0f..1.5f)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SplashExitAnimation.entries.forEach { anim ->
                        FilterChip(
                            selected = exitAnimation == anim,
                            onClick = { exitAnimation = anim },
                            label = { Text(anim.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Safe Idempotent Code Injection Checkboxes
            Text(
                text = "Safe Auto-Setup (Idempotent + Atomic Undo)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { addGradleDep = !addGradleDep }
            ) {
                Checkbox(checked = addGradleDep, onCheckedChange = { addGradleDep = it })
                Text(
                    text = "Add androidx.core:core-splashscreen to app/build.gradle.kts",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { injectMainActivity = !injectMainActivity }
            ) {
                Checkbox(checked = injectMainActivity, onCheckedChange = { injectMainActivity = it })
                Text(
                    text = "Inject installSplashScreen() into MainActivity",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Button(
                onClick = {
                    onApplySplashScreen(
                        SplashConfig(
                            logoSource = logoSource,
                            logoSizeScale = logoSizeScale,
                            paddingFraction = paddingFraction,
                            lightBgHex = lightBgHex,
                            darkBgHex = darkBgHex,
                            useLightGradient = useLightGradient,
                            iconBgHex = iconBgHex,
                            iconBgTransparent = iconBgTransparent,
                            durationSeconds = durationSeconds,
                            exitAnimation = exitAnimation,
                            addGradleDependency = addGradleDep,
                            injectInstallSplashScreen = injectMainActivity
                        )
                    )
                },
                enabled = !isApplying,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("splash_apply_button")
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isApplying) "Applying Splash Screen…" else "Apply Splash Screen (Atomic Undo)")
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
