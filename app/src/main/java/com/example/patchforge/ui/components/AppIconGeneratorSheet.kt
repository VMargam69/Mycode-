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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.patchforge.icons.AppIconGenerator
import com.example.patchforge.icons.AppIconTransformConfig

private val PRESET_BG_COLORS = listOf(
    "#0F172A",
    "#131926",
    "#6366F1",
    "#10B981",
    "#F59E0B",
    "#F43F5E",
    "#FFFFFF"
)

/**
 * Stage 8 Upgraded Local-File App Icon Generator (100% Offline — NO online icon store):
 * - Direct Local File Upload (PNG / JPEG / WebP / SVG via OpenDocument) + Zero-Permission Gallery Picker
 * - Live 3-Style Preview: Launcher (Adaptive Squircle), Round, and Home Screen Mock with app name
 * - Precision sliders: Image Scale (50–150%), Padding (0–35%), Offset X/Y (-25..+25%) + Adaptive BG Color
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppIconGeneratorSheet(
    appDisplayName: String,
    selectedBitmap: Bitmap?,
    selectedFileName: String?,
    isGenerating: Boolean,
    onDismiss: () -> Unit,
    onPickImageGallery: () -> Unit,
    onUploadDirectLocalFile: () -> Unit,
    onGenerateIcons: (AppIconTransformConfig) -> Unit,
    onOpenGuide: () -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var bgHex by remember { mutableStateOf("#0F172A") }
    var imageScale by remember { mutableFloatStateOf(1.0f) }
    var paddingFraction by remember { mutableFloatStateOf(0.12f) }
    var offsetXFraction by remember { mutableFloatStateOf(0.0f) }
    var offsetYFraction by remember { mutableFloatStateOf(0.0f) }

    val parsedBgColor = remember(bgHex) {
        val norm = AppIconGenerator.normalizeHexColor(bgHex)
        runCatching { Color(android.graphics.Color.parseColor(norm)) }.getOrDefault(Color(0xFF0F172A))
    }

    val currentConfig = AppIconTransformConfig(
        backgroundHex = bgHex,
        imageScale = imageScale,
        paddingFraction = paddingFraction,
        offsetXFraction = offsetXFraction,
        offsetYFraction = offsetYFraction
    )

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Direct-File App Icon Generator",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "100% local PNG/JPG/WebP/SVG → 5 mipmap densities + adaptive XML",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                GuideHelpIconButton(onClick = onOpenGuide, testTag = "app_icon_guide_button")
            }

            // Live 3-Style Preview Strip: Launcher (Squircle), Round, Home Screen Mock
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("icon_preview_box")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // 1. Launcher (Adaptive Squircle)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconPreviewTile(
                            bitmap = selectedBitmap,
                            bgColor = parsedBgColor,
                            shape = RoundedCornerShape(18.dp),
                            tileSize = 66.dp,
                            config = currentConfig
                        )
                        Text("Launcher", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    // 2. Round
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconPreviewTile(
                            bitmap = selectedBitmap,
                            bgColor = parsedBgColor,
                            shape = CircleShape,
                            tileSize = 66.dp,
                            config = currentConfig
                        )
                        Text("Round", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    // 3. Home Screen Mock
                    Surface(
                        color = MaterialTheme.colorScheme.background,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.width(96.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            IconPreviewTile(
                                bitmap = selectedBitmap,
                                bgColor = parsedBgColor,
                                shape = RoundedCornerShape(14.dp),
                                tileSize = 48.dp,
                                config = currentConfig
                            )
                            Text(
                                text = appDisplayName.ifBlank { "My App" },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Home Mock",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Local Source Pickers: Direct File Upload + Gallery Picker (NO Online Store)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onUploadDirectLocalFile,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("icon_upload_local_file_button")
                ) {
                    Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Upload File", style = MaterialTheme.typography.labelMedium)
                }
                FilledTonalButton(
                    onClick = onPickImageGallery,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("icon_pick_image_button")
                ) {
                    Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Gallery", style = MaterialTheme.typography.labelMedium)
                }
            }

            if (!selectedFileName.isNullOrBlank()) {
                Text(
                    text = "Selected local file: $selectedFileName",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Background Swatches + Hex Field
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PRESET_BG_COLORS.forEach { hex ->
                    val color = Color(android.graphics.Color.parseColor(hex))
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(color)
                            .border(
                                width = if (bgHex.equals(hex, ignoreCase = true)) 2.dp else 1.dp,
                                color = if (bgHex.equals(hex, ignoreCase = true)) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant,
                                shape = CircleShape
                            )
                            .clickable { bgHex = hex }
                    )
                }
            }

            OutlinedTextField(
                value = bgHex,
                onValueChange = { bgHex = it.take(7) },
                label = { Text("Adaptive Background Hex") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // Precision Transform Sliders
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Image Scale: ${(imageScale * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Slider(value = imageScale, onValueChange = { imageScale = it }, valueRange = 0.50f..1.50f)

                Text(
                    text = "Padding: ${(paddingFraction * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Slider(value = paddingFraction, onValueChange = { paddingFraction = it }, valueRange = 0.00f..0.35f)

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Offset X: ${(offsetXFraction * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Slider(value = offsetXFraction, onValueChange = { offsetXFraction = it }, valueRange = -0.25f..0.25f)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Offset Y: ${(offsetYFraction * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Slider(value = offsetYFraction, onValueChange = { offsetYFraction = it }, valueRange = -0.25f..0.25f)
                    }
                }
            }

            Button(
                onClick = { onGenerateIcons(currentConfig) },
                enabled = selectedBitmap != null && !isGenerating,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("icon_generate_all_button")
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isGenerating) "Generating 5 Densities…" else "Generate Adaptive Icons (5 Densities)")
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun IconPreviewTile(
    bitmap: Bitmap?,
    bgColor: Color,
    shape: Shape,
    tileSize: Dp,
    config: AppIconTransformConfig
) {
    Box(
        modifier = Modifier
            .size(tileSize)
            .clip(shape)
            .background(bgColor)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            val imgBitmap = remember(bitmap) { bitmap.asImageBitmap() }
            val padFrac = config.paddingFraction.coerceIn(0f, 0.35f)
            val effectiveSize = tileSize * ((1f - 2f * padFrac).coerceAtLeast(0.20f) * config.imageScale.coerceIn(0.50f, 1.50f))
            Image(
                bitmap = imgBitmap,
                contentDescription = "App icon preview",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(effectiveSize)
                    .offset(
                        x = tileSize * config.offsetXFraction,
                        y = tileSize * config.offsetYFraction
                    )
            )
        } else {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.Image,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(tileSize * 0.45f)
                )
            }
        }
    }
}
