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
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.patchforge.icons.AppIconGenerator
import com.example.patchforge.icons.IconMaskShape

private val PRESET_BG_COLORS = listOf(
    "#0F172A",
    "#1E293B",
    "#0B1120",
    "#1D4ED8",
    "#065F46",
    "#7C2D12",
    "#FFFFFF"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppIconGeneratorSheet(
    selectedBitmap: Bitmap?,
    selectedFileName: String?,
    isGenerating: Boolean,
    onDismiss: () -> Unit,
    onPickImage: () -> Unit,
    onGenerateIcons: (backgroundHex: String, foregroundScale: Float) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedMask by remember { mutableStateOf(IconMaskShape.SQUIRCLE) }
    var bgHex by remember { mutableStateOf("#0F172A") }
    var scale by remember { mutableFloatStateOf(0.72f) }

    val parsedBgColor = remember(bgHex) {
        val norm = AppIconGenerator.normalizeHexColor(bgHex)
        runCatching { Color(android.graphics.Color.parseColor(norm)) }.getOrDefault(Color(0xFF0F172A))
    }

    val maskShape = when (selectedMask) {
        IconMaskShape.CIRCLE -> CircleShape
        IconMaskShape.SQUIRCLE -> RoundedCornerShape(30.dp)
        IconMaskShape.SQUARE -> RoundedCornerShape(16.dp)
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text(
                        text = "1-Tap App Icon Generator",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Generates mdpi → xxxhdpi + adaptive XML directly into app/src/main/res/",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Live Adaptive Preview Box
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(120.dp)
                        .clip(maskShape)
                        .background(parsedBgColor)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, maskShape)
                        .testTag("icon_preview_box"),
                    contentAlignment = Alignment.Center
                ) {
                    if (selectedBitmap != null) {
                        val imgBitmap = remember(selectedBitmap) { selectedBitmap.asImageBitmap() }
                        Image(
                            bitmap = imgBitmap,
                            contentDescription = "Selected icon preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size((120f * scale).dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Image,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(44.dp)
                        )
                    }
                }

                // Mask Preview Selector
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconMaskShape.entries.forEach { mask ->
                        FilterChip(
                            selected = selectedMask == mask,
                            onClick = { selectedMask = mask },
                            label = { Text(mask.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }

            FilledTonalButton(
                onClick = onPickImage,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("icon_pick_image_button")
            ) {
                Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(selectedFileName?.let { "Selected: $it" } ?: "Pick Source Image (Photo Picker)")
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

            Column {
                Text(
                    text = "Foreground Safe-Zone Scale: ${(scale * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Slider(
                    value = scale,
                    onValueChange = { scale = it },
                    valueRange = 0.50f..0.95f
                )
            }

            Button(
                onClick = { onGenerateIcons(bgHex, scale) },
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
