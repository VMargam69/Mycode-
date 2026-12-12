package com.example.patchforge.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.patchforge.extplugins.ExternalGrammarSpec
import com.example.patchforge.workspace.CodeLanguage
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.BadgeCpp
import com.example.ui.theme.ElectricIndigo
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale

/**
 * Searchable Language Mode Picker showing all built-in syntax modes + all enabled external
 * `grammar` / `grammar_pack` modes, with 1-tap `Auto-Detect` reset and `Plugin Store` shortcut.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LanguageModePickerSheet(
    activeFileName: String,
    activeBuiltInLanguage: CodeLanguage,
    activeExternalGrammar: ExternalGrammarSpec?,
    isManualOverride: Boolean,
    externalGrammars: List<ExternalGrammarSpec>,
    onSelectAutoDetect: () -> Unit,
    onSelectBuiltIn: (CodeLanguage) -> Unit,
    onSelectExternal: (ExternalGrammarSpec) -> Unit,
    onOpenPluginStore: () -> Unit,
    onOpenHelpGuide: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember { mutableStateOf("") }

    val q = searchQuery.trim().lowercase(Locale.US)
    val filteredBuiltIn = remember(q) {
        CodeLanguage.entries.filter { lang ->
            q.isEmpty() ||
                lang.displayName.lowercase(Locale.US).contains(q) ||
                lang.badge.lowercase(Locale.US).contains(q) ||
                lang.name.lowercase(Locale.US).contains(q)
        }
    }
    val filteredExternal = remember(externalGrammars, q) {
        externalGrammars.filter { spec ->
            q.isEmpty() ||
                spec.displayName.lowercase(Locale.US).contains(q) ||
                spec.id.lowercase(Locale.US).contains(q) ||
                spec.pluginName.lowercase(Locale.US).contains(q) ||
                spec.fileExtensions.any { it.lowercase(Locale.US).contains(q) } ||
                spec.exactFilenames.any { it.lowercase(Locale.US).contains(q) }
        }.sortedBy { it.displayName.lowercase(Locale.US) }
    }

    val currentModeLabel = activeExternalGrammar?.displayName ?: activeBuiltInLanguage.displayName

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SlateSurface,
        contentColor = TextPrimary,
        modifier = Modifier.testTag("language_mode_picker_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 380.dp, max = 620.dp)
                .padding(horizontal = 14.dp)
                .padding(bottom = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Code,
                    contentDescription = null,
                    tint = ElectricIndigo,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Language Mode",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Text(
                        text = "$activeFileName • $currentModeLabel (${if (isManualOverride) "Manual" else "Auto"})",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isManualOverride) AmberAccent else EmeraldAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onOpenHelpGuide,
                    modifier = Modifier.testTag("language_picker_help_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                        contentDescription = "Language Modes Help",
                        tint = BadgeCpp,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search language (YAML, Python, Makefile, Kotlin)…", fontSize = 12.5.sp, color = TextMuted) },
                leadingIcon = { Icon(Icons.Rounded.Search, null, tint = TextSecondary, modifier = Modifier.size(18.dp)) },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ElectricIndigo,
                    unfocusedBorderColor = HairlineBorder,
                    focusedContainerColor = ObsidianBg,
                    unfocusedContainerColor = ObsidianBg,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("language_picker_search_input")
            )

            Spacer(modifier = Modifier.height(8.dp))

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(bottom = 8.dp)
            ) {
                // Auto-Detect Reset Row
                item(key = "auto_detect_row") {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ObsidianBg,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (!isManualOverride) EmeraldAccent else HairlineBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelectAutoDetect()
                                onDismiss()
                            }
                            .testTag("language_mode_auto_detect")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.AutoFixHigh, null, tint = EmeraldAccent, modifier = Modifier.size(18.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Auto-Detect from Filename", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Text("Match by exact filename or extension", color = TextSecondary, fontSize = 11.sp)
                            }
                            if (!isManualOverride) {
                                Icon(Icons.Rounded.CheckCircle, null, tint = EmeraldAccent, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                // External Plugin Grammars Section
                item(key = "header_external") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "EXTERNAL PLUGIN MODES (${filteredExternal.size})",
                            color = TextMuted,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                        TextButton(
                            onClick = {
                                onDismiss()
                                onOpenPluginStore()
                            },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                            modifier = Modifier.testTag("language_picker_get_more_btn")
                        ) {
                            Icon(Icons.Rounded.Extension, null, tint = ElectricIndigo, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text("Get Language Pack", fontSize = 11.sp, color = ElectricIndigo)
                        }
                    }
                }

                if (filteredExternal.isEmpty()) {
                    item(key = "external_empty_hint") {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = ObsidianBg,
                            border = BorderStroke(1.dp, HairlineBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Install the Additional Language Modes Pack from Plugin Store (or export/import it offline via ⋮) to unlock 25+ extra languages like Python, Rust, YAML, CMake, SQL, Dart, Swift & more.",
                                color = TextSecondary,
                                fontSize = 11.5.sp,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                } else {
                    items(filteredExternal, key = { "ext:${it.pluginId}:${it.id}" }) { spec ->
                        val selected = activeExternalGrammar?.id == spec.id && activeExternalGrammar.pluginId == spec.pluginId
                        val matchSummary = buildList {
                            spec.exactFilenames.take(2).forEach { add(it) }
                            spec.fileExtensions.take(3).forEach { add(".$it") }
                        }.joinToString("  ")

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ObsidianBg,
                            border = BorderStroke(1.dp, if (selected) ElectricIndigo else HairlineBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectExternal(spec)
                                    onDismiss()
                                }
                                .testTag("language_mode_ext_${spec.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = spec.displayName,
                                        color = TextPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${spec.pluginName} • $matchSummary",
                                        color = TextSecondary,
                                        fontSize = 10.5.sp,
                                        fontFamily = JetBrainsMonoFamily,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (selected) {
                                    Icon(Icons.Rounded.CheckCircle, null, tint = ElectricIndigo, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

                // Built-in Modes Section
                item(key = "header_builtin") {
                    Text(
                        text = "BUILT-IN MODES (${filteredBuiltIn.size})",
                        color = TextMuted,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                    )
                }

                items(filteredBuiltIn, key = { "builtin:${it.name}" }) { lang ->
                    val selected = activeExternalGrammar == null && activeBuiltInLanguage == lang
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ObsidianBg,
                        border = BorderStroke(1.dp, if (selected) ElectricIndigo else HairlineBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelectBuiltIn(lang)
                                onDismiss()
                            }
                            .testTag("language_mode_builtin_${lang.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = lang.displayName,
                                    color = TextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Built-in • ${lang.badge}",
                                    color = TextSecondary,
                                    fontSize = 10.5.sp,
                                    fontFamily = JetBrainsMonoFamily
                                )
                            }
                            if (selected) {
                                Icon(Icons.Rounded.CheckCircle, null, tint = ElectricIndigo, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
