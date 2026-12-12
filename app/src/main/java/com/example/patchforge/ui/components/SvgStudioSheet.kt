package com.example.patchforge.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.patchforge.svg.SvgBitmapRenderer
import com.example.patchforge.svg.SvgDocument
import com.example.patchforge.svg.SvgToVectorConverter
import com.example.ui.theme.JetBrainsMonoFamily

private val SVG_COLOR_SWATCHES = listOf(
    "#6366F1", "#10B981", "#F59E0B", "#F43F5E", "#38BDF8", "#FFFFFF", "#0F172A", "none"
)

/**
 * Stage 8 SVG Studio:
 * - Local SAF `.svg` import, workspace `.svg` picker, or built-in sample SVG
 * - Live Canvas preview & editable XML Source view toggle
 * - XXE-safe Tag Tree (`<svg>`, `<g>`, `<path>`, `<circle>`, `<rect>`) + Property Inspector
 * - 1-Click `→ Vector` conversion saving `res/drawable/ic_<sanitized_name>.xml` with Atomic Undo
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SvgStudioSheet(
    initialSvgXml: String?,
    initialFileName: String?,
    workspaceSvgPaths: List<String>,
    onDismiss: () -> Unit,
    onOpenGuide: () -> Unit,
    onImportLocalSvg: () -> Unit,
    onLoadWorkspaceSvg: (String) -> Unit,
    onSaveVectorDrawable: (sanitizedResourceName: String, vectorXml: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var sourceXml by remember(initialSvgXml) {
        mutableStateOf(initialSvgXml?.takeIf { it.isNotBlank() } ?: SvgToVectorConverter.SAMPLE_PATCHFORGE_SVG)
    }
    var resourceNameInput by remember(initialFileName) {
        mutableStateOf(SvgToVectorConverter.sanitizeDrawableResourceName(initialFileName ?: "custom_vector"))
    }
    var showSourceMode by remember { mutableStateOf(false) }

    val parsedResult = remember(sourceXml) { SvgToVectorConverter.parseSvg(sourceXml) }
    val svgDoc: SvgDocument? = parsedResult.getOrNull()
    val parseError: String? = parsedResult.exceptionOrNull()?.message

    val flatNodes = remember(svgDoc) { svgDoc?.flattenNodes().orEmpty() }
    var selectedNodeId by remember(svgDoc?.root?.id) { mutableStateOf(svgDoc?.root?.id.orEmpty()) }
    LaunchedEffect(flatNodes) {
        if (flatNodes.isNotEmpty() && flatNodes.none { it.id == selectedNodeId }) {
            selectedNodeId = flatNodes.first().id
        }
    }
    val selectedNode = flatNodes.firstOrNull { it.id == selectedNodeId }

    val previewBitmap = remember(svgDoc) {
        svgDoc?.let { runCatching { SvgBitmapRenderer.renderToBitmap(it, 384) }.getOrNull() }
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
                    Icon(Icons.Default.Draw, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text(
                            text = "SVG Studio",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Inspect & edit SVG tags, then convert 1-click to Android Vector Drawable",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                GuideHelpIconButton(onClick = onOpenGuide, testTag = "svg_studio_guide_button")
            }

            // Source buttons row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onImportLocalSvg,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("svg_import_local_button")
                ) {
                    Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Import .svg", style = MaterialTheme.typography.labelMedium)
                }
                FilledTonalButton(
                    onClick = {
                        sourceXml = SvgToVectorConverter.SAMPLE_PATCHFORGE_SVG
                        resourceNameInput = "ic_sample_badge"
                    },
                    modifier = Modifier.testTag("svg_load_sample_button")
                ) {
                    Text("Sample SVG", style = MaterialTheme.typography.labelMedium)
                }
            }

            // Workspace SVG quick chips
            if (workspaceSvgPaths.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    workspaceSvgPaths.take(12).forEach { relPath ->
                        FilterChip(
                            selected = initialFileName == relPath.substringAfterLast('/'),
                            onClick = { onLoadWorkspaceSvg(relPath) },
                            label = {
                                Text(
                                    text = relPath.substringAfterLast('/'),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        )
                    }
                }
            }

            // Preview / Source Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = !showSourceMode,
                    onClick = { showSourceMode = false },
                    leadingIcon = { Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(15.dp)) },
                    label = { Text("Live Preview") },
                    modifier = Modifier.testTag("svg_mode_preview_chip")
                )
                FilterChip(
                    selected = showSourceMode,
                    onClick = { showSourceMode = true },
                    leadingIcon = { Icon(Icons.Default.Code, contentDescription = null, modifier = Modifier.size(15.dp)) },
                    label = { Text("Source XML") },
                    modifier = Modifier.testTag("svg_mode_source_chip")
                )
            }

            if (parseError != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = parseError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            if (showSourceMode) {
                OutlinedTextField(
                    value = sourceXml,
                    onValueChange = { sourceXml = it },
                    label = { Text("SVG XML Source") },
                    textStyle = TextStyle(
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    minLines = 7,
                    maxLines = 12,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("svg_source_editor")
                )
            } else {
                // Live SVG Canvas Preview Card
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("svg_live_preview_card")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(176.dp)
                            .padding(12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (previewBitmap != null) {
                            val img = remember(previewBitmap) { previewBitmap.asImageBitmap() }
                            Image(
                                bitmap = img,
                                contentDescription = "SVG live preview",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(148.dp)
                            )
                        } else {
                            Text(
                                text = "Unable to render SVG preview",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Tag Tree & Property Inspector
            if (svgDoc != null && flatNodes.isNotEmpty()) {
                Text(
                    text = "Tag Tree (${flatNodes.size} elements)",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        flatNodes.forEach { node ->
                            val isSelected = node.id == selectedNodeId
                            val fillSummary = node.attributes["fill"] ?: node.attributes["stroke"]
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                        else Color.Transparent
                                    )
                                    .clickable { selectedNodeId = node.id }
                                    .padding(
                                        start = (8 + node.depth * 14).dp,
                                        end = 8.dp,
                                        top = 6.dp,
                                        bottom = 6.dp
                                    ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "<${node.tagName}>${node.attributes["id"]?.let { " #$it" } ?: ""}",
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!fillSummary.isNullOrBlank()) {
                                    Text(
                                        text = fillSummary,
                                        fontFamily = JetBrainsMonoFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                if (selectedNode != null) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp))
                        Text(
                            text = "Inspector: <${selectedNode.tagName}>",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    val applyAttr: (String, String) -> Unit = { key, value ->
                        val updated = SvgToVectorConverter.updateNodeAttribute(svgDoc, selectedNode.id, key, value)
                        sourceXml = updated.rawXml
                    }

                    if (selectedNode.tagName == "svg") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = selectedNode.attributes["width"].orEmpty(),
                                onValueChange = { applyAttr("width", it) },
                                label = { Text("width") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = selectedNode.attributes["height"].orEmpty(),
                                onValueChange = { applyAttr("height", it) },
                                label = { Text("height") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = selectedNode.attributes["viewBox"].orEmpty(),
                            onValueChange = { applyAttr("viewBox", it) },
                            label = { Text("viewBox (minX minY w h)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    // Quick fill color swatches
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Fill:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        SVG_COLOR_SWATCHES.forEach { swatch ->
                            val isNone = swatch == "none"
                            val swatchColor = if (isNone) Color.Transparent else Color(android.graphics.Color.parseColor(swatch))
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(swatchColor)
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                                    .clickable { applyAttr("fill", swatch) },
                                contentAlignment = Alignment.Center
                            ) {
                                if (isNone) {
                                    Text("∅", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = selectedNode.attributes["fill"].orEmpty(),
                            onValueChange = { applyAttr("fill", it) },
                            label = { Text("fill") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = selectedNode.attributes["stroke"].orEmpty(),
                            onValueChange = { applyAttr("stroke", it) },
                            label = { Text("stroke") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = selectedNode.attributes["stroke-width"].orEmpty(),
                            onValueChange = { applyAttr("stroke-width", it) },
                            label = { Text("stroke-width") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = selectedNode.attributes["opacity"].orEmpty(),
                            onValueChange = { applyAttr("opacity", it) },
                            label = { Text("opacity") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = selectedNode.attributes["fill-opacity"].orEmpty(),
                            onValueChange = { applyAttr("fill-opacity", it) },
                            label = { Text("fill-opacity") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = selectedNode.attributes["stroke-opacity"].orEmpty(),
                            onValueChange = { applyAttr("stroke-opacity", it) },
                            label = { Text("stroke-opacity") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // 1-Click -> Vector Conversion
            val sanitizedName = remember(resourceNameInput) {
                SvgToVectorConverter.sanitizeDrawableResourceName(resourceNameInput)
            }
            OutlinedTextField(
                value = resourceNameInput,
                onValueChange = { resourceNameInput = it.take(48) },
                label = { Text("Output Drawable Name") },
                supportingText = { Text("Saves to app/src/main/res/drawable/$sanitizedName.xml (Atomic Undo)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("svg_output_name_input")
            )

            Button(
                onClick = {
                    val vectorXml = svgDoc?.let { SvgToVectorConverter.convertDocumentToVectorDrawable(it) }
                    if (vectorXml != null) {
                        onSaveVectorDrawable(sanitizedName, vectorXml)
                    }
                },
                enabled = svgDoc != null,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("svg_convert_to_vector_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("→ Vector (Save $sanitizedName.xml)")
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
