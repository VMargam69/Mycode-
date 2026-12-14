package com.example.patchforge.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.TabletAndroid
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.patchforge.composepreview.ComposeWidgetKind
import com.example.patchforge.composepreview.ComposeWireframeNode
import com.example.patchforge.composepreview.ComposeWireframeParseResult
import com.example.patchforge.guide.GuideLanguage
import com.example.patchforge.ui.i18n.IdeStrKey
import com.example.patchforge.ui.i18n.IdeUiStrings
import com.example.ui.theme.JetBrainsMonoFamily

private enum class WireframeDeviceFrame(val strKey: IdeStrKey, val widthDp: Float) {
    SMALL(IdeStrKey.COMPOSE_PREVIEW_SMALL, 252f),
    PHONE(IdeStrKey.COMPOSE_PREVIEW_PHONE, 304f),
    TABLET(IdeStrKey.COMPOSE_PREVIEW_TABLET, 460f)
}

/**
 * Stage 15 + 16.1 — Fast Offline Static Compose Wireframe Preview.
 * Clean 360dp-safe multi-row header (never crushes title vertically), zero raw emojis,
 * full Odia/English localization, evenly spaced device frame selector, and 1-tap Test APK bar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComposeWireframePreviewSheet(
    fileName: String,
    parseResult: ComposeWireframeParseResult,
    guideLanguage: GuideLanguage = GuideLanguage.BILINGUAL,
    onSelectComposable: (String) -> Unit,
    onLaunchOneClickTestApk: () -> Unit,
    onOpenGuide: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var deviceFrame by remember { mutableStateOf(WireframeDeviceFrame.PHONE) }
    var lightSurface by remember { mutableStateOf(false) }
    var inspectedNode by remember(parseResult.selectedComposableName) {
        mutableStateOf(parseResult.rootNodes.firstOrNull())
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
            // Row 1: Clean Full-Width Single-Line Title + Subtitle + Help & Close
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Widgets,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = IdeUiStrings.text(IdeStrKey.COMPOSE_PREVIEW_TITLE, guideLanguage),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = IdeUiStrings.widgetCountSubtitle(fileName, parseResult.totalNodeCount, guideLanguage),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                GuideHelpIconButton(
                    onClick = onOpenGuide,
                    testTag = "compose_preview_guide_button"
                )
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = CircleShape,
                    modifier = Modifier.size(40.dp)
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("compose_preview_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = IdeUiStrings.text(IdeStrKey.CLOSE, guideLanguage),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Row 2: Dedicated Action Bar (1-Click Test APK + Light/Dark Surface Toggle)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onLaunchOneClickTestApk,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    ),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("compose_preview_one_click_apk_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = IdeUiStrings.text(IdeStrKey.COMPOSE_PREVIEW_ONE_CLICK_APK, guideLanguage),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                FilterChip(
                    selected = lightSurface,
                    onClick = { lightSurface = !lightSurface },
                    leadingIcon = {
                        Icon(
                            imageVector = if (lightSurface) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = {
                        Text(
                            text = IdeUiStrings.text(
                                if (lightSurface) IdeStrKey.LIGHT else IdeStrKey.DARK,
                                guideLanguage
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    modifier = Modifier
                        .height(44.dp)
                        .testTag("compose_preview_surface_toggle")
                )
            }

            // Row 3: Clean Info Strip (Vector Icon Only, Localized)
            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.65f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("compose_preview_honest_notice")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = IdeUiStrings.text(IdeStrKey.COMPOSE_PREVIEW_OFFLINE_NOTICE, guideLanguage),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // @Composable Function Picker Chips (when multiple composables exist in file)
            if (parseResult.allComposableNames.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "@Composable:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    parseResult.allComposableNames.forEach { fnName ->
                        FilterChip(
                            selected = fnName == parseResult.selectedComposableName,
                            onClick = { onSelectComposable(fnName) },
                            label = { Text(fnName, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                            modifier = Modifier.testTag("compose_preview_fn_$fnName")
                        )
                    }
                }
            }

            // Row 4: Evenly Spaced Device Frame Selector (Small 360dp | Phone 411dp | Tablet 800dp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                WireframeDeviceFrame.entries.forEach { frame ->
                    val selected = deviceFrame == frame
                    Surface(
                        onClick = { deviceFrame = frame },
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .testTag("compose_preview_frame_${frame.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (frame == WireframeDeviceFrame.TABLET) {
                                    Icons.Rounded.TabletAndroid
                                } else {
                                    Icons.Rounded.PhoneAndroid
                                },
                                contentDescription = null,
                                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = IdeUiStrings.text(frame.strKey, guideLanguage),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            parseResult.warningMessage?.let { warn ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = warn,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            // Responsive Device Frame Canvas
            val canvasBg = if (lightSurface) Color(0xFFF8FAFC) else Color(0xFF0B0F17)
            val defaultFg = if (lightSurface) Color(0xFF0F172A) else Color(0xFFE2E8F0)
            val cardBg = if (lightSurface) Color(0xFFFFFFFF) else Color(0xFF1E293B)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = canvasBg,
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(2.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .width(deviceFrame.widthDp.dp)
                        .heightIn(min = 280.dp)
                        .testTag("compose_wireframe_device_frame")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .width(56.dp)
                                .height(5.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(MaterialTheme.colorScheme.outlineVariant)
                        )
                        if (parseResult.rootNodes.isEmpty()) {
                            Text(
                                text = IdeUiStrings.text(IdeStrKey.COMPOSE_PREVIEW_EMPTY, guideLanguage),
                                style = MaterialTheme.typography.bodySmall,
                                color = defaultFg.copy(alpha = 0.7f),
                                modifier = Modifier.padding(12.dp)
                            )
                        } else {
                            parseResult.rootNodes.forEach { node ->
                                RenderWireframeNode(
                                    node = node,
                                    defaultFg = defaultFg,
                                    cardBg = cardBg,
                                    selectedKey = inspectedNode?.nodeKey,
                                    onSelect = { inspectedNode = it }
                                )
                            }
                        }
                    }
                }
            }

            // Selected Node Inspector Bar
            inspectedNode?.let { sel ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("compose_wireframe_inspector")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Widget: ${sel.kind.displayTag}" + (sel.label?.let { " • \"$it\"" } ?: ""),
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "pad=${sel.paddingDp ?: 0}dp • h=${sel.heightDp ?: 0}dp • size=${sel.sizeDp ?: 0}dp • children=${sel.children.size}",
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun RenderWireframeNode(
    node: ComposeWireframeNode,
    defaultFg: Color,
    cardBg: Color,
    selectedKey: String?,
    onSelect: (ComposeWireframeNode) -> Unit
) {
    val isSelected = node.nodeKey == selectedKey
    val bgColor = node.backgroundArgb?.let { Color(it) }
    val textColor = node.textColorArgb?.let { Color(it) } ?: defaultFg
    val padDp = (node.paddingDp ?: 4).coerceIn(0, 24).dp

    val baseMod = Modifier
        .let { m -> if (bgColor != null) m.background(bgColor, RoundedCornerShape(8.dp)) else m }
        .let { m ->
            if (isSelected) m.border(1.5.dp, Color(0xFFF59E0B), RoundedCornerShape(8.dp)) else m
        }
        .clickable { onSelect(node) }
        .padding(padDp)

    when (node.kind) {
        ComposeWidgetKind.COLUMN, ComposeWidgetKind.SCAFFOLD -> {
            Column(
                modifier = baseMod.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                node.children.forEach { child ->
                    RenderWireframeNode(child, defaultFg, cardBg, selectedKey, onSelect)
                }
            }
        }

        ComposeWidgetKind.ROW -> {
            Row(
                modifier = baseMod.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                node.children.forEach { child ->
                    RenderWireframeNode(child, defaultFg, cardBg, selectedKey, onSelect)
                }
            }
        }

        ComposeWidgetKind.BOX -> {
            Box(modifier = baseMod) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    node.children.forEach { child ->
                        RenderWireframeNode(child, defaultFg, cardBg, selectedKey, onSelect)
                    }
                }
            }
        }

        ComposeWidgetKind.CARD, ComposeWidgetKind.SURFACE -> {
            Surface(
                color = bgColor ?: cardBg,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(
                    width = if (isSelected) 1.5.dp else 1.dp,
                    color = if (isSelected) Color(0xFFF59E0B) else defaultFg.copy(alpha = 0.16f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelect(node) }
            ) {
                Column(
                    modifier = Modifier.padding((node.paddingDp ?: 10).coerceIn(4, 24).dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (node.children.isEmpty()) {
                        Text(
                            text = node.kind.displayTag,
                            style = MaterialTheme.typography.labelSmall,
                            color = defaultFg.copy(alpha = 0.6f)
                        )
                    } else {
                        node.children.forEach { child ->
                            RenderWireframeNode(child, defaultFg, cardBg, selectedKey, onSelect)
                        }
                    }
                }
            }
        }

        ComposeWidgetKind.TOP_APP_BAR -> {
            Surface(
                color = bgColor ?: MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelect(node) }
            ) {
                Text(
                    text = node.label ?: "TopAppBar",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = defaultFg,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                )
            }
        }

        ComposeWidgetKind.TEXT -> {
            Text(
                text = node.label ?: "Text",
                color = textColor,
                fontSize = 13.sp,
                modifier = baseMod
            )
        }

        ComposeWidgetKind.BUTTON -> {
            Button(
                onClick = { onSelect(node) },
                modifier = Modifier.let { m ->
                    if (isSelected) m.border(1.5.dp, Color(0xFFF59E0B), RoundedCornerShape(12.dp)) else m
                }
            ) {
                Text(text = node.label ?: "Button", fontSize = 12.sp)
            }
        }

        ComposeWidgetKind.OUTLINED_BUTTON -> {
            OutlinedButton(onClick = { onSelect(node) }) {
                Text(text = node.label ?: "Action", fontSize = 12.sp)
            }
        }

        ComposeWidgetKind.TEXT_FIELD -> {
            OutlinedTextField(
                value = "",
                onValueChange = {},
                readOnly = true,
                placeholder = { Text(node.label ?: "Input", fontSize = 12.sp) },
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelect(node) }
            )
        }

        ComposeWidgetKind.SPACER -> {
            Spacer(modifier = Modifier.height((node.heightDp ?: node.sizeDp ?: 8).coerceIn(4, 48).dp))
        }

        ComposeWidgetKind.ICON -> {
            Icon(
                imageVector = Icons.Default.Star,
                contentDescription = node.label,
                tint = textColor,
                modifier = Modifier
                    .size((node.sizeDp ?: 20).coerceIn(14, 42).dp)
                    .clickable { onSelect(node) }
            )
        }

        ComposeWidgetKind.IMAGE -> {
            Box(
                modifier = Modifier
                    .size((node.sizeDp ?: 56).coerceIn(32, 120).dp)
                    .background(cardBg, RoundedCornerShape(8.dp))
                    .border(1.dp, defaultFg.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                    .clickable { onSelect(node) },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Image, contentDescription = node.label, tint = defaultFg.copy(alpha = 0.7f))
            }
        }

        ComposeWidgetKind.HORIZONTAL_DIVIDER -> {
            HorizontalDivider(color = defaultFg.copy(alpha = 0.2f))
        }
    }
}
