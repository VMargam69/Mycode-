package com.example.patchforge.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material3.Button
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Selection & Navigation Utility Sheet (ported from Bulk Code Find & Replace Pro):
 * - Jump to Line (`Line #`)
 * - Select Line Range (`From Line` -> `To Line`) + Copy Selected
 * - Split-into-Parts (`2` to `20` parts) generating dynamic Part 1..N copy buttons
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SelectionUtilitySheet(
    fileName: String,
    totalLines: Int,
    currentLine: Int,
    onDismiss: () -> Unit,
    onJumpToLine: (Int) -> Unit,
    onSelectLineRange: (Int, Int) -> Unit,
    onCopyLineRange: (fromLine: Int, toLine: Int, label: String, useHashline: Boolean) -> Unit,
    onOpenGuide: () -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var jumpLineText by remember { mutableStateOf(currentLine.toString()) }
    var fromLineText by remember { mutableStateOf("1") }
    var toLineText by remember { mutableStateOf(min(totalLines, 100).toString()) }
    var splitPartsFloat by remember { mutableFloatStateOf(4f) }
    var useHashlineFormat by remember { mutableStateOf(false) }
    val splitParts = splitPartsFloat.roundToInt().coerceIn(2, 20)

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
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Selection & Split Tools — $fileName ($totalLines lines)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                GuideHelpIconButton(onClick = onOpenGuide, testTag = "selection_tools_guide_button")
            }

            // 1. Jump to Line
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = jumpLineText,
                    onValueChange = { jumpLineText = it.filter(Char::isDigit) },
                    label = { Text("Jump to Line #") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("jump_line_input")
                )
                Button(
                    onClick = {
                        val line = jumpLineText.toIntOrNull()?.coerceIn(1, maxOf(1, totalLines)) ?: 1
                        onJumpToLine(line)
                        onDismiss()
                    },
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("jump_line_button")
                ) {
                    Icon(Icons.Default.MyLocation, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Go")
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // 2. Select Line Range + Copy Selected
            Text(
                text = "Select Line Range",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = fromLineText,
                    onValueChange = { fromLineText = it.filter(Char::isDigit) },
                    label = { Text("From Line") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("range_from_input")
                )
                OutlinedTextField(
                    value = toLineText,
                    onValueChange = { toLineText = it.filter(Char::isDigit) },
                    label = { Text("To Line") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("range_to_input")
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = {
                        val f = fromLineText.toIntOrNull() ?: 1
                        val t = toLineText.toIntOrNull() ?: totalLines
                        onSelectLineRange(f, t)
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("select_range_button")
                ) {
                    Text("Select Range")
                }
                Button(
                    onClick = {
                        val f = fromLineText.toIntOrNull() ?: 1
                        val t = toLineText.toIntOrNull() ?: totalLines
                        onCopyLineRange(f, t, "Lines $f-$t", useHashlineFormat)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("copy_range_button")
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Copy Selected")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = useHashlineFormat,
                    onClick = { useHashlineFormat = !useHashlineFormat },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Tag,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text("Hashline (line:hash|)") },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("hashline_toggle_chip")
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // 3. Split-into-Parts (2 to 20 parts) for AI Chat Pasting
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Split File into Parts (for AI Chat)",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = "$splitParts Parts",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Slider(
                value = splitPartsFloat,
                onValueChange = { splitPartsFloat = it },
                valueRange = 2f..20f,
                steps = 17,
                modifier = Modifier.testTag("split_parts_slider")
            )

            val safeTotal = maxOf(1, totalLines)
            val chunkSize = ceil(safeTotal.toDouble() / splitParts.toDouble()).toInt().coerceAtLeast(1)

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                for (part in 1..splitParts) {
                    val startLine = ((part - 1) * chunkSize) + 1
                    if (startLine > safeTotal) break
                    val endLine = min(safeTotal, part * chunkSize)
                    Surface(
                        onClick = {
                            onCopyLineRange(
                                startLine,
                                endLine,
                                "Part $part/$splitParts (L$startLine–L$endLine)",
                                useHashlineFormat
                            )
                        },
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.testTag("split_part_button_$part")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "Part $part",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "L$startLine–$endLine",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
