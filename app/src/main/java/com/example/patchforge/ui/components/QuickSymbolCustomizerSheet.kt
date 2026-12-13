package com.example.patchforge.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.patchforge.smarteditor.QuickKeyActionType
import com.example.patchforge.smarteditor.QuickSymbolBarConfig
import com.example.patchforge.smarteditor.QuickSymbolPreset
import com.example.ui.theme.ElectricIndigo
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceContainer
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Stage 12 Customizable Quick Symbol Bar Sheet.
 * Allows users to customize Page 1 & Page 2 keys: Add custom symbols/snippets,
 * Remove keys, Reorder (↑ / ↓), apply Presets (`Kotlin / Android`, `Web HTML/CSS/JS`, `C++ NDK`),
 * or Reset to Defaults.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickSymbolCustomizerSheet(
    config: QuickSymbolBarConfig,
    onAddKey: (pageIndex: Int, label: String, insertText: String) -> Unit,
    onRemoveKey: (pageIndex: Int, keyId: String) -> Unit,
    onMoveKey: (pageIndex: Int, index: Int, delta: Int) -> Unit,
    onApplyPreset: (QuickSymbolPreset) -> Unit,
    onResetDefaults: () -> Unit,
    onOpenGuide: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedPage by remember { mutableIntStateOf(1) }
    var labelInput by remember { mutableStateOf("") }
    var insertInput by remember { mutableStateOf("") }

    val activeKeys = if (selectedPage == 0) config.page1Keys else config.page2Keys

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SlateSurface,
        contentColor = TextPrimary,
        modifier = Modifier.testTag("quick_symbol_customizer_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .heightIn(min = 460.dp, max = 680.dp)
                .padding(horizontal = 14.dp)
                .padding(bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Keyboard, contentDescription = null, tint = ElectricIndigo)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Customize Quick Symbol Bar",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Text(
                        text = "Add, remove, reorder keys or pick a language preset",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
                GuideHelpIconButton(onClick = onOpenGuide, testTag = "quick_bar_customizer_guide_button")
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = TextSecondary)
                }
            }

            // Built-in Presets
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "PRESETS",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    QuickSymbolPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = config.presetId == preset.id,
                            onClick = { onApplyPreset(preset) },
                            label = { Text(preset.displayName, fontSize = 11.sp) },
                            modifier = Modifier.testTag("quick_bar_preset_${preset.id}")
                        )
                    }
                }
            }

            // Page selector + Reset
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedPage == 0,
                        onClick = { selectedPage = 0 },
                        label = { Text("Page 1 (${config.page1Keys.size})", fontSize = 12.sp) },
                        modifier = Modifier.testTag("quick_bar_page_1_tab")
                    )
                    FilterChip(
                        selected = selectedPage == 1,
                        onClick = { selectedPage = 1 },
                        label = { Text("Page 2 (${config.page2Keys.size})", fontSize = 12.sp) },
                        modifier = Modifier.testTag("quick_bar_page_2_tab")
                    )
                }
                OutlinedButton(
                    onClick = onResetDefaults,
                    modifier = Modifier.testTag("quick_bar_reset_defaults")
                ) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("Reset", fontSize = 12.sp)
                }
            }

            // Add Custom Key Form
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = SlateSurfaceContainer,
                border = BorderStroke(1.dp, HairlineBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = labelInput,
                        onValueChange = { labelInput = it },
                        label = { Text("Label", fontSize = 11.sp) },
                        placeholder = { Text("=>", fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(0.9f)
                            .testTag("quick_bar_add_label_input")
                    )
                    OutlinedTextField(
                        value = insertInput,
                        onValueChange = { insertInput = it },
                        label = { Text("Insert text", fontSize = 11.sp) },
                        placeholder = { Text("optional", fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1.1f)
                            .testTag("quick_bar_add_insert_input")
                    )
                    Button(
                        onClick = {
                            if (labelInput.isNotBlank()) {
                                onAddKey(selectedPage, labelInput, insertInput)
                                labelInput = ""
                                insertInput = ""
                            }
                        },
                        enabled = labelInput.isNotBlank(),
                        modifier = Modifier.testTag("quick_bar_add_key_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add key", modifier = Modifier.size(18.dp))
                    }
                }
            }

            // Key list with ↑ / ↓ reorder & Remove
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                itemsIndexed(activeKeys, key = { _, item -> item.id }) { index, key ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = ObsidianBg,
                        border = BorderStroke(1.dp, HairlineBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = SlateSurfaceContainer,
                                border = BorderStroke(1.dp, ElectricIndigo.copy(alpha = 0.45f))
                            ) {
                                Text(
                                    text = key.label,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = EmeraldAccent,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (key.actionType == QuickKeyActionType.INSERT_TEXT) {
                                        "Insert: \"${key.insertText}\""
                                    } else {
                                        "Action: ${key.actionType.name}"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { onMoveKey(selectedPage, index, -1) },
                                enabled = index > 0,
                                modifier = Modifier.testTag("quick_bar_move_up_${key.id}")
                            ) {
                                Icon(
                                    Icons.Rounded.ArrowUpward,
                                    contentDescription = "Move up",
                                    tint = if (index > 0) TextPrimary else TextSecondary.copy(alpha = 0.3f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onMoveKey(selectedPage, index, 1) },
                                enabled = index < activeKeys.lastIndex,
                                modifier = Modifier.testTag("quick_bar_move_down_${key.id}")
                            ) {
                                Icon(
                                    Icons.Rounded.ArrowDownward,
                                    contentDescription = "Move down",
                                    tint = if (index < activeKeys.lastIndex) TextPrimary else TextSecondary.copy(alpha = 0.3f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onRemoveKey(selectedPage, key.id) },
                                enabled = activeKeys.size > 1,
                                modifier = Modifier.testTag("quick_bar_remove_${key.id}")
                            ) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "Remove key",
                                    tint = if (activeKeys.size > 1) CrimsonError else TextSecondary.copy(alpha = 0.3f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}
