package com.example.patchforge.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.TabletAndroid
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.patchforge.preview.XmlPreviewNode
import com.example.patchforge.preview.XmlPreviewParseResult
import com.example.ui.theme.JetBrainsMonoFamily

private val BlueprintCanvasBg = Color(0xFF132D4E)
private val BlueprintStroke = Color(0xFF56CCF2)

/**
 * 100% Built-In Native Android XML Layout Live Previewer.
 * Features Phone/Tablet device frame, Blueprint Wireframe toggle, 50%–150% zoom,
 * and Tap-to-Inspect widget attribute bar.
 */
private enum class PreviewDevicePreset(val label: String, val previewDp: Float) {
    SMALL("Small (360dp)", 250f),
    PHONE("Phone (411dp)", 300f),
    TABLET("Tablet (800dp)", 460f)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun XmlLayoutPreviewSheet(
    fileName: String,
    parseResult: XmlPreviewParseResult,
    onDismiss: () -> Unit,
    onOpenGuide: () -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var devicePreset by remember { mutableStateOf(PreviewDevicePreset.PHONE) }
    var blueprintMode by remember { mutableStateOf(false) }
    var lightSurfaceMode by remember { mutableStateOf(false) }
    var previewFontScale by remember { mutableFloatStateOf(1.0f) }
    var zoomScale by remember { mutableFloatStateOf(1.0f) }
    var inspectedNode by remember(parseResult.root) { mutableStateOf(parseResult.root) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                    Icon(Icons.Default.Visibility, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text(
                            text = "XML Live Layout Preview",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "$fileName • Built-in Offline Renderer",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                GuideHelpIconButton(
                    onClick = onOpenGuide,
                    testTag = "xml_preview_guide_button"
                )
            }

            // Responsive Device Frame + Blueprint + Light/Dark Controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = devicePreset == PreviewDevicePreset.SMALL,
                    onClick = { devicePreset = PreviewDevicePreset.SMALL },
                    leadingIcon = { Icon(Icons.Default.PhoneAndroid, contentDescription = null, modifier = Modifier.size(15.dp)) },
                    label = { Text(PreviewDevicePreset.SMALL.label, style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("xml_preview_small_chip")
                )
                FilterChip(
                    selected = devicePreset == PreviewDevicePreset.PHONE,
                    onClick = { devicePreset = PreviewDevicePreset.PHONE },
                    leadingIcon = { Icon(Icons.Default.PhoneAndroid, contentDescription = null, modifier = Modifier.size(15.dp)) },
                    label = { Text(PreviewDevicePreset.PHONE.label, style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("xml_preview_phone_chip")
                )
                FilterChip(
                    selected = devicePreset == PreviewDevicePreset.TABLET,
                    onClick = { devicePreset = PreviewDevicePreset.TABLET },
                    leadingIcon = { Icon(Icons.Default.TabletAndroid, contentDescription = null, modifier = Modifier.size(15.dp)) },
                    label = { Text(PreviewDevicePreset.TABLET.label, style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("xml_preview_tablet_chip")
                )
                FilterChip(
                    selected = blueprintMode,
                    onClick = { blueprintMode = !blueprintMode },
                    leadingIcon = { Icon(Icons.Default.GridOn, contentDescription = null, modifier = Modifier.size(15.dp)) },
                    label = { Text("Blueprint", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("xml_preview_blueprint_chip")
                )
                FilterChip(
                    selected = lightSurfaceMode,
                    onClick = { lightSurfaceMode = !lightSurfaceMode },
                    label = { Text(if (lightSurfaceMode) "Light Surface" else "Dark Surface", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("xml_preview_surface_mode_chip")
                )
            }

            // Font Scale Quick Chips (1.0x / 1.25x / 1.5x)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Font Scale:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                listOf(1.0f to "1.0x", 1.25f to "1.25x", 1.5f to "1.5x").forEach { (scaleVal, label) ->
                    FilterChip(
                        selected = previewFontScale == scaleVal,
                        onClick = { previewFontScale = scaleVal },
                        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("xml_preview_font_$label")
                    )
                }
            }

            // Zoom Slider (50% - 150%)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Zoom ${(zoomScale * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Slider(
                    value = zoomScale,
                    onValueChange = { zoomScale = it },
                    valueRange = 0.50f..1.50f,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("xml_preview_zoom_slider")
                )
            }

            // Malformed XML Error Banner
            parseResult.errorMessage?.let { err ->
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("xml_preview_error_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Error, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            // Unsupported Custom Views Notice
            if (parseResult.unsupportedTags.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(16.dp))
                        Text(
                            text = "Custom/unsupported view placeholder(s): ${parseResult.unsupportedTags.joinToString(", ")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Device Frame Canvas
            parseResult.root?.let { rootNode ->
                val baseFrameWidth = devicePreset.previewDp
                val scaledWidthDp = (baseFrameWidth * zoomScale).dp
                val frameBg = when {
                    blueprintMode -> BlueprintCanvasBg
                    lightSurfaceMode -> Color(0xFFF8FAFC)
                    else -> Color(0xFF0B0F17)
                }
                val baseDensity = LocalDensity.current
                val simulatedDensity = remember(baseDensity, previewFontScale) {
                    Density(density = baseDensity.density, fontScale = baseDensity.fontScale * previewFontScale)
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    contentAlignment = Alignment.Center
                ) {
                    CompositionLocalProvider(LocalDensity provides simulatedDensity) {
                        Surface(
                            color = frameBg,
                            shape = RoundedCornerShape(22.dp),
                            border = BorderStroke(
                                width = 2.dp,
                                color = if (blueprintMode) BlueprintStroke else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .width(scaledWidthDp)
                                .heightIn(min = 320.dp)
                                .testTag("xml_preview_device_frame")
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                            // Tiny device status pill
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterHorizontally)
                                    .padding(bottom = 8.dp)
                                    .width(56.dp)
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(
                                        if (blueprintMode) BlueprintStroke.copy(alpha = 0.6f)
                                        else MaterialTheme.colorScheme.outlineVariant
                                    )
                            )
                            RenderPreviewNode(
                                node = rootNode,
                                blueprintMode = blueprintMode,
                                zoomScale = zoomScale,
                                selectedNodeKey = inspectedNode?.nodeKey,
                                onSelectNode = { inspectedNode = it }
                            )
                            }
                        }
                    }
                }
            }

            // Tap-to-Inspect Attribute Bar
            inspectedNode?.let { sel ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("xml_preview_inspector_bar")
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "Inspector: <${sel.simpleTag}>" + (sel.androidId?.let { "  @+id/$it" } ?: ""),
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "w=${sel.layoutWidth} • h=${sel.layoutHeight} • pad=${sel.paddingDp.toInt()}dp • margin=${sel.marginDp.toInt()}dp",
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (!sel.text.isNullOrBlank()) {
                            Text(
                                text = "text=\"${sel.text}\"",
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
        }
    }
}

@Composable
private fun RenderPreviewNode(
    node: XmlPreviewNode,
    blueprintMode: Boolean,
    zoomScale: Float,
    selectedNodeKey: String?,
    onSelectNode: (XmlPreviewNode) -> Unit
) {
    val isSelected = node.nodeKey == selectedNodeKey
    val borderColor = when {
        isSelected -> Color(0xFFF59E0B)
        blueprintMode -> BlueprintStroke
        else -> Color.Transparent
    }
    val parsedBg = if (blueprintMode) {
        BlueprintCanvasBg.copy(alpha = 0.4f)
    } else {
        parseComposeColor(node.backgroundColorHex)
    }
    val textColor = if (blueprintMode) {
        BlueprintStroke
    } else {
        parseComposeColor(node.textColorHex) ?: Color(0xFFE2E8F0)
    }
    val padDp = (node.paddingDp.coerceIn(0f, 32f) * zoomScale).dp
    val marginDp = (node.marginDp.coerceIn(0f, 24f) * zoomScale).dp

    val baseModifier = Modifier
        .padding(marginDp)
        .let { m -> if (node.layoutWidth == "match_parent") m.fillMaxWidth() else m }
        .let { m -> if (parsedBg != null) m.background(parsedBg, RoundedCornerShape(6.dp)) else m }
        .let { m ->
            if (isSelected || blueprintMode) {
                m.border(if (isSelected) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(6.dp))
            } else m
        }
        .clickable { onSelectNode(node) }
        .padding(if (padDp > 0.dp) padDp else 4.dp)

    when (node.simpleTag) {
        "LinearLayout" -> {
            if (node.orientation.equals("horizontal", ignoreCase = true)) {
                Row(
                    modifier = baseModifier,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    node.children.forEach { child ->
                        RenderPreviewNode(child, blueprintMode, zoomScale, selectedNodeKey, onSelectNode)
                    }
                }
            } else {
                Column(
                    modifier = baseModifier,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    node.children.forEach { child ->
                        RenderPreviewNode(child, blueprintMode, zoomScale, selectedNodeKey, onSelectNode)
                    }
                }
            }
        }

        "FrameLayout", "RelativeLayout", "ConstraintLayout", "ScrollView", "NestedScrollView" -> {
            Column(
                modifier = baseModifier,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                node.children.forEach { child ->
                    RenderPreviewNode(child, blueprintMode, zoomScale, selectedNodeKey, onSelectNode)
                }
            }
        }

        "CardView", "MaterialCardView" -> {
            Surface(
                color = if (blueprintMode) BlueprintCanvasBg else (parsedBg ?: Color(0xFF1E293B)),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, if (isSelected) Color(0xFFF59E0B) else if (blueprintMode) BlueprintStroke else Color(0xFF334155)),
                modifier = Modifier
                    .padding(marginDp)
                    .fillMaxWidth()
                    .clickable { onSelectNode(node) }
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    node.children.forEach { child ->
                        RenderPreviewNode(child, blueprintMode, zoomScale, selectedNodeKey, onSelectNode)
                    }
                }
            }
        }

        "TextView", "MaterialTextView" -> {
            Text(
                text = node.text ?: "TextView",
                color = textColor,
                fontSize = ((node.textSizeSp ?: 14f).coerceIn(10f, 30f) * zoomScale).sp,
                modifier = baseModifier
            )
        }

        "Button", "MaterialButton" -> {
            Button(
                onClick = { onSelectNode(node) },
                modifier = Modifier
                    .padding(marginDp)
                    .let { m -> if (node.layoutWidth == "match_parent") m.fillMaxWidth() else m }
                    .let { m -> if (isSelected) m.border(1.5.dp, Color(0xFFF59E0B), RoundedCornerShape(12.dp)) else m }
            ) {
                Text(text = node.text ?: "Button", fontSize = (13f * zoomScale).sp)
            }
        }

        "EditText", "TextInputEditText" -> {
            OutlinedTextField(
                value = node.text.orEmpty(),
                onValueChange = {},
                readOnly = true,
                placeholder = { Text(node.hint ?: "Input", fontSize = (12f * zoomScale).sp) },
                modifier = Modifier
                    .padding(marginDp)
                    .fillMaxWidth()
                    .clickable { onSelectNode(node) }
            )
        }

        "ImageView" -> {
            Box(
                modifier = baseModifier
                    .size((56f * zoomScale).dp)
                    .background(Color(0xFF1E293B), RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Image, contentDescription = null, tint = textColor)
            }
        }

        "CheckBox" -> {
            Row(
                modifier = baseModifier,
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Checkbox(checked = node.checked, onCheckedChange = { onSelectNode(node) })
                Text(text = node.text ?: "CheckBox", color = textColor, fontSize = (13f * zoomScale).sp)
            }
        }

        "Switch", "SwitchCompat", "SwitchMaterial" -> {
            Row(
                modifier = baseModifier,
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(text = node.text ?: "Switch", color = textColor, fontSize = (13f * zoomScale).sp)
                Switch(checked = node.checked, onCheckedChange = { onSelectNode(node) })
            }
        }

        "RecyclerView" -> {
            Column(
                modifier = baseModifier
                    .fillMaxWidth()
                    .border(1.dp, BlueprintStroke.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("RecyclerView (Preview)", color = BlueprintStroke, fontSize = (11f * zoomScale).sp)
                repeat(3) { idx ->
                    Surface(
                        color = Color(0xFF1E293B),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Item #${idx + 1}",
                            color = Color(0xFFCBD5E1),
                            fontSize = (11f * zoomScale).sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        else -> {
            // Unsupported custom view placeholder
            Surface(
                color = Color(0xFF1E293B),
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, Color(0xFFF59E0B)),
                modifier = baseModifier.fillMaxWidth()
            ) {
                Text(
                    text = "<${node.simpleTag}> (Custom View)",
                    fontFamily = JetBrainsMonoFamily,
                    color = Color(0xFFF59E0B),
                    fontSize = (11f * zoomScale).sp,
                    modifier = Modifier.padding(6.dp)
                )
            }
        }
    }
}

private fun parseComposeColor(hex: String?): Color? {
    if (hex.isNullOrBlank()) return null
    return runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrNull()
}
