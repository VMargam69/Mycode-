package com.example.patchforge.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.patchforge.extplugins.ExternalPluginPermission
import com.example.patchforge.extplugins.ExternalPluginStoreState
import com.example.patchforge.extplugins.ExternalPluginType
import com.example.patchforge.extplugins.ExternalSnippetItem
import com.example.patchforge.extplugins.InstalledExternalPlugin
import com.example.patchforge.extplugins.RegistryPluginEntry
import com.example.patchforge.guide.ContextualBannerId
import com.example.patchforge.guide.GuideLanguage
import com.example.patchforge.plugins.BuiltInProPluginId
import com.example.patchforge.plugins.BuiltInProPlugins
import com.example.patchforge.ui.i18n.IdeStrKey
import com.example.patchforge.ui.i18n.IdeUiStrings
import com.example.ui.theme.AmberAccent as ObsidianAccentAmber
import com.example.ui.theme.BadgeCpp as ObsidianAccentBlue
import com.example.ui.theme.CrimsonError as ObsidianAccentRose
import com.example.ui.theme.ElectricIndigo as ObsidianAccentIndigo
import com.example.ui.theme.EmeraldAccent as ObsidianAccentEmerald
import com.example.ui.theme.HairlineBorder as ObsidianBorder
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateSurface as ObsidianSurface
import com.example.ui.theme.SlateSurfaceContainer as ObsidianSurfaceVariant
import com.example.ui.theme.TextMuted as ObsidianTextTertiary
import com.example.ui.theme.TextPrimary as ObsidianTextPrimary
import com.example.ui.theme.TextSecondary as ObsidianTextSecondary
import java.util.Locale

private sealed interface PluginDetailTarget {
    data class Remote(val entry: RegistryPluginEntry, val installed: InstalledExternalPlugin?) : PluginDetailTarget
    data class Local(val installed: InstalledExternalPlugin) : PluginDetailTarget
}

/**
 * Acode-style External Plugin Store (`Explore` + `Installed`) in Deep Obsidian Material 3.
 * Supports 1-tap HTTPS GitHub/jsDelivr registry install, offline `.zip` import, custom registry URL,
 * sample plugin ZIP export, transparent permission badges, live Theme apply/reset, Snippets insertion,
 * and sandboxed Web Tool launch.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PluginStoreSheet(
    state: ExternalPluginStoreState,
    onRefreshRegistry: () -> Unit,
    onUpdateRegistryUrl: (String) -> Unit,
    onInstallFromRegistry: (RegistryPluginEntry) -> Unit,
    onImportLocalZip: () -> Unit,
    onExportSampleJsonFormatterZip: () -> Unit,
    onExportSampleDraculaThemeZip: () -> Unit,
    onExportAdditionalLanguageModesZip: () -> Unit = {},
    onExportSampleAcodePluginZip: () -> Unit = {},
    onTogglePluginEnabled: (String, Boolean) -> Unit,
    onUninstallPlugin: (String) -> Unit,
    onApplyThemePlugin: (String) -> Unit,
    onResetDefaultTheme: () -> Unit,
    onLaunchWebToolPlugin: (String) -> Unit,
    onApplyWorkflowPlugin: (InstalledExternalPlugin) -> Unit,
    onInsertSnippet: (ExternalSnippetItem) -> Unit,
    onOpenHelpGuide: () -> Unit,
    onDismiss: () -> Unit,
    guideLanguage: GuideLanguage = GuideLanguage.BILINGUAL,
    showStepByStepTips: Boolean = true,
    dismissedGuideBanners: Set<String> = emptySet(),
    onDismissGuideBanner: (ContextualBannerId) -> Unit = {},
    enabledBuiltInPlugins: Set<BuiltInProPluginId> = BuiltInProPlugins.defaultEnabledIds,
    onToggleBuiltInPlugin: (BuiltInProPluginId, Boolean) -> Unit = { _, _ -> },
    onRunBuiltInPlugin: (BuiltInProPluginId) -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(if (state.installedPlugins.isNotEmpty() && state.explorePlugins.isEmpty()) 1 else 0) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<ExternalPluginType?>(null) }
    var overflowExpanded by remember { mutableStateOf(false) }
    var showRegistryUrlDialog by remember { mutableStateOf(false) }
    var detailTarget by remember { mutableStateOf<PluginDetailTarget?>(null) }
    var snippetsPluginFilterId by remember { mutableStateOf<String?>(null) }
    var builtInExpanded by remember { mutableStateOf(true) }

    val installedById = remember(state.installedPlugins) {
        state.installedPlugins.associateBy { it.id }
    }

    val filteredExplore = remember(state.explorePlugins, searchQuery, selectedCategory) {
        val q = searchQuery.trim().lowercase(Locale.US)
        state.explorePlugins.filter { entry ->
            val catOk = selectedCategory == null || entry.pluginType == selectedCategory
            val qOk = q.isEmpty() ||
                entry.name.lowercase(Locale.US).contains(q) ||
                entry.id.lowercase(Locale.US).contains(q) ||
                entry.description.lowercase(Locale.US).contains(q) ||
                entry.author.lowercase(Locale.US).contains(q)
            catOk && qOk
        }
    }

    val filteredInstalled = remember(state.installedPlugins, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.US)
        state.installedPlugins.filter { plugin ->
            q.isEmpty() ||
                plugin.manifest.name.lowercase(Locale.US).contains(q) ||
                plugin.id.lowercase(Locale.US).contains(q) ||
                plugin.manifest.author.lowercase(Locale.US).contains(q)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianSurface,
        contentColor = ObsidianTextPrimary,
        modifier = Modifier.testTag("plugin_store_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 460.dp, max = 660.dp)
                .padding(horizontal = 14.dp)
                .padding(bottom = 14.dp)
        ) {
            // Header: Title + Import Local ZIP (+) + Menu (⋮)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Extension,
                    contentDescription = null,
                    tint = ObsidianAccentIndigo,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Plugin Store",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = ObsidianTextPrimary
                    )
                    Text(
                        text = "Zero-bloat on-demand plugins • GitHub or local .zip",
                        style = MaterialTheme.typography.labelSmall,
                        color = ObsidianTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onImportLocalZip,
                    modifier = Modifier.testTag("plugin_store_import_zip_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Import local plugin ZIP",
                        tint = ObsidianAccentEmerald
                    )
                }
                Box {
                    IconButton(
                        onClick = { overflowExpanded = true },
                        modifier = Modifier.testTag("plugin_store_overflow_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Plugin store options",
                            tint = ObsidianTextSecondary
                        )
                    }
                    DropdownMenu(
                        expanded = overflowExpanded,
                        onDismissRequest = { overflowExpanded = false },
                        containerColor = ObsidianSurfaceVariant
                    ) {
                        DropdownMenuItem(
                            text = { Text("Refresh Registry", color = ObsidianTextPrimary, fontSize = 13.sp) },
                            leadingIcon = { Icon(Icons.Rounded.Refresh, null, tint = ObsidianAccentBlue, modifier = Modifier.size(18.dp)) },
                            onClick = {
                                overflowExpanded = false
                                onRefreshRegistry()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Custom Registry URL", color = ObsidianTextPrimary, fontSize = 13.sp) },
                            leadingIcon = { Icon(Icons.Rounded.Link, null, tint = ObsidianAccentIndigo, modifier = Modifier.size(18.dp)) },
                            onClick = {
                                overflowExpanded = false
                                showRegistryUrlDialog = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Import Local .zip", color = ObsidianTextPrimary, fontSize = 13.sp) },
                            leadingIcon = { Icon(Icons.Rounded.FolderZip, null, tint = ObsidianAccentEmerald, modifier = Modifier.size(18.dp)) },
                            onClick = {
                                overflowExpanded = false
                                onImportLocalZip()
                            }
                        )
                        HorizontalDivider(color = ObsidianBorder)
                        DropdownMenuItem(
                            text = { Text("Export Sample Web Tool ZIP", color = ObsidianTextPrimary, fontSize = 13.sp) },
                            leadingIcon = { Icon(Icons.Rounded.Download, null, tint = ObsidianAccentAmber, modifier = Modifier.size(18.dp)) },
                            onClick = {
                                overflowExpanded = false
                                onExportSampleJsonFormatterZip()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Export Sample Theme ZIP", color = ObsidianTextPrimary, fontSize = 13.sp) },
                            leadingIcon = { Icon(Icons.Rounded.Palette, null, tint = ObsidianAccentIndigo, modifier = Modifier.size(18.dp)) },
                            onClick = {
                                overflowExpanded = false
                                onExportSampleDraculaThemeZip()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Export Language Modes Pack ZIP (25+)", color = ObsidianTextPrimary, fontSize = 13.sp) },
                            leadingIcon = { Icon(Icons.Rounded.Code, null, tint = ObsidianAccentEmerald, modifier = Modifier.size(18.dp)) },
                            onClick = {
                                overflowExpanded = false
                                onExportAdditionalLanguageModesZip()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Export Sample Acode-Format Plugin ZIP", color = ObsidianTextPrimary, fontSize = 13.sp) },
                            leadingIcon = { Icon(Icons.Rounded.Extension, null, tint = ObsidianAccentAmber, modifier = Modifier.size(18.dp)) },
                            onClick = {
                                overflowExpanded = false
                                onExportSampleAcodePluginZip()
                            }
                        )
                        HorizontalDivider(color = ObsidianBorder)
                        DropdownMenuItem(
                            text = { Text("? Plugin Store Guide", color = ObsidianTextPrimary, fontSize = 13.sp) },
                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.HelpOutline, null, tint = ObsidianAccentBlue, modifier = Modifier.size(18.dp)) },
                            onClick = {
                                overflowExpanded = false
                                onOpenHelpGuide()
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            ContextualNextStepBanner(
                bannerId = ContextualBannerId.EXTERNAL_PLUGIN_STORE,
                guideLanguage = guideLanguage,
                showTipsEnabled = showStepByStepTips,
                dismissedBannerKeys = dismissedGuideBanners,
                onDismissBanner = onDismissGuideBanner,
                onOpenFullGuide = onOpenHelpGuide
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Compact Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search plugins, themes, snippets...", fontSize = 13.sp, color = ObsidianTextTertiary) },
                leadingIcon = { Icon(Icons.Rounded.Search, null, tint = ObsidianTextSecondary, modifier = Modifier.size(18.dp)) },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ObsidianAccentIndigo,
                    unfocusedBorderColor = ObsidianBorder,
                    focusedContainerColor = ObsidianBg,
                    unfocusedContainerColor = ObsidianBg,
                    focusedTextColor = ObsidianTextPrimary,
                    unfocusedTextColor = ObsidianTextPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("plugin_store_search_input")
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Built-In Pro Plugins (7 Pre-Installed) — collapsible compact section
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ObsidianBg,
                border = BorderStroke(1.dp, ObsidianAccentIndigo.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("builtin_pro_plugins_section")
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { builtInExpanded = !builtInExpanded }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = ObsidianAccentEmerald,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = IdeUiStrings.text(IdeStrKey.PRO_PLUGINS_SECTION_TITLE, guideLanguage),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = ObsidianTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = ObsidianAccentEmerald.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "${enabledBuiltInPlugins.size}/${BuiltInProPlugins.all.size}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = ObsidianAccentEmerald,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Icon(
                            imageVector = if (builtInExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = ObsidianTextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    AnimatedVisibility(visible = builtInExpanded) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 240.dp)
                                .verticalScroll(rememberScrollState())
                                .padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            BuiltInProPlugins.all.forEach { spec ->
                                val isEnabled = spec.id in enabledBuiltInPlugins
                                val actionLabel = spec.resolveActionLabel(guideLanguage)
                                Surface(
                                    shape = RoundedCornerShape(9.dp),
                                    color = ObsidianSurfaceVariant.copy(alpha = 0.55f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isEnabled) ObsidianBorder else ObsidianBorder.copy(alpha = 0.4f)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("builtin_plugin_card_${spec.id.key}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            painter = painterResource(spec.iconResId),
                                            contentDescription = spec.resolveTitle(guideLanguage),
                                            tint = Color.Unspecified,
                                            modifier = Modifier.size(32.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Text(
                                                    text = spec.resolveTitle(guideLanguage),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = ObsidianTextPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                Surface(
                                                    shape = RoundedCornerShape(4.dp),
                                                    color = ObsidianAccentIndigo.copy(alpha = 0.22f)
                                                ) {
                                                    Text(
                                                        text = IdeUiStrings.text(IdeStrKey.PRO_PLUGINS_BADGE, guideLanguage),
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = ObsidianAccentIndigo,
                                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = spec.resolveDescription(guideLanguage),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontSize = 10.sp,
                                                color = ObsidianTextSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (actionLabel != null && isEnabled) {
                                            TextButton(
                                                onClick = { onRunBuiltInPlugin(spec.id) },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("builtin_plugin_run_${spec.id.key}")
                                            ) {
                                                Text(
                                                    text = actionLabel,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = ObsidianAccentEmerald
                                                )
                                            }
                                        }
                                        Switch(
                                            checked = isEnabled,
                                            onCheckedChange = { checked -> onToggleBuiltInPlugin(spec.id, checked) },
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = Color.White,
                                                checkedTrackColor = ObsidianAccentIndigo
                                            ),
                                            modifier = Modifier.testTag("builtin_plugin_toggle_${spec.id.key}")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Explore | Installed Tabs
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = ObsidianSurface,
                contentColor = ObsidianAccentIndigo
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = {
                        Text(
                            text = "Explore (${state.explorePlugins.size})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    modifier = Modifier.testTag("plugin_store_tab_explore")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = {
                        Text(
                            text = "Installed (${state.installedPlugins.size})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    modifier = Modifier.testTag("plugin_store_tab_installed")
                )
            }

            if (state.isRefreshingRegistry) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    color = ObsidianAccentIndigo,
                    trackColor = ObsidianBg
                )
            }

            if (state.statusError != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = ObsidianAccentAmber.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, ObsidianAccentAmber.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = state.statusError,
                        style = MaterialTheme.typography.labelSmall,
                        color = ObsidianAccentAmber,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            if (selectedTab == 0) {
                // Category Filter Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        label = { Text("All", fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ObsidianAccentIndigo.copy(alpha = 0.25f),
                            selectedLabelColor = ObsidianTextPrimary
                        )
                    )
                    ExternalPluginType.entries.forEach { type ->
                        FilterChip(
                            selected = selectedCategory == type,
                            onClick = { selectedCategory = if (selectedCategory == type) null else type },
                            label = { Text(type.categoryLabel, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ObsidianAccentIndigo.copy(alpha = 0.25f),
                                selectedLabelColor = ObsidianTextPrimary
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                if (filteredExplore.isEmpty()) {
                    EmptyPluginListCard(
                        title = if (state.explorePlugins.isEmpty()) "No Registry Plugins Loaded" else "No Matching Plugins",
                        subtitle = "Tap Refresh Registry to fetch from GitHub/jsDelivr, set a custom registry.json URL, or tap '+' to import a local .zip plugin offline.",
                        primaryLabel = "Refresh Registry",
                        secondaryLabel = "Import Local .zip",
                        onPrimary = onRefreshRegistry,
                        onSecondary = onImportLocalZip
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 8.dp)
                    ) {
                        items(filteredExplore, key = { it.id }) { entry ->
                            val installed = installedById[entry.id]
                            ExplorePluginCard(
                                entry = entry,
                                installed = installed,
                                isInstalling = state.installingPluginId == entry.id,
                                installProgress = if (state.installingPluginId == entry.id) state.installProgressPercent else 0,
                                onCardClick = { detailTarget = PluginDetailTarget.Remote(entry, installed) },
                                onInstall = { onInstallFromRegistry(entry) },
                                onLaunchOrApply = {
                                    if (installed != null) {
                                        handleQuickPluginAction(
                                            plugin = installed,
                                            onApplyThemePlugin = onApplyThemePlugin,
                                            onLaunchWebToolPlugin = onLaunchWebToolPlugin,
                                            onApplyWorkflowPlugin = onApplyWorkflowPlugin,
                                            onOpenSnippetsPicker = { snippetsPluginFilterId = installed.id }
                                        )
                                    }
                                }
                            )
                        }
                    }
                }
            } else {
                // Active external theme banner with 1-tap Reset to Deep Obsidian Default
                if (state.activeThemeTokens != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ObsidianAccentIndigo.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, ObsidianAccentIndigo.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Palette, null, tint = ObsidianAccentIndigo, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Active Theme: ${state.activeThemeTokens.themeName}",
                                style = MaterialTheme.typography.labelMedium,
                                color = ObsidianTextPrimary,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            TextButton(
                                onClick = onResetDefaultTheme,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.testTag("plugin_store_reset_theme_btn")
                            ) {
                                Icon(Icons.Rounded.RestartAlt, null, tint = ObsidianAccentAmber, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(3.dp))
                                Text("Reset Default", fontSize = 11.sp, color = ObsidianAccentAmber)
                            }
                        }
                    }
                }

                if (filteredInstalled.isEmpty()) {
                    EmptyPluginListCard(
                        title = "No External Plugins Installed",
                        subtitle = "Install themes, web tools, snippets, or grammars from Explore, or import a local .zip plugin with '+' (or export a sample ZIP from ⋮ to try offline).",
                        primaryLabel = "Import Local .zip",
                        secondaryLabel = "Browse Explore",
                        onPrimary = onImportLocalZip,
                        onSecondary = { selectedTab = 0 }
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 8.dp)
                    ) {
                        items(filteredInstalled, key = { it.id }) { plugin ->
                            InstalledPluginCard(
                                plugin = plugin,
                                isActiveTheme = state.activeThemePluginId == plugin.id,
                                onCardClick = { detailTarget = PluginDetailTarget.Local(plugin) },
                                onToggleEnabled = { onTogglePluginEnabled(plugin.id, it) },
                                onQuickAction = {
                                    handleQuickPluginAction(
                                        plugin = plugin,
                                        onApplyThemePlugin = onApplyThemePlugin,
                                        onLaunchWebToolPlugin = onLaunchWebToolPlugin,
                                        onApplyWorkflowPlugin = onApplyWorkflowPlugin,
                                        onOpenSnippetsPicker = { snippetsPluginFilterId = plugin.id }
                                    )
                                },
                                onUninstall = { onUninstallPlugin(plugin.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    // Custom Registry URL Dialog
    if (showRegistryUrlDialog) {
        var urlInput by remember(state.registryUrl) { mutableStateOf(state.registryUrl) }
        AlertDialog(
            onDismissRequest = { showRegistryUrlDialog = false },
            containerColor = ObsidianSurfaceVariant,
            title = { Text("Custom Plugin Registry URL", color = ObsidianTextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Enter an HTTPS GitHub / jsDelivr URL pointing to a registry.json manifest.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ObsidianTextSecondary
                    )
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        singleLine = true,
                        label = { Text("HTTPS Registry URL", fontSize = 12.sp) },
                        modifier = Modifier.fillMaxWidth().testTag("custom_registry_url_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateRegistryUrl(urlInput.trim())
                        showRegistryUrlDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ObsidianAccentIndigo)
                ) { Text("Save & Refresh") }
            },
            dismissButton = {
                TextButton(onClick = { showRegistryUrlDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Plugin Detail Dialog (transparent permissions + actions)
    detailTarget?.let { target ->
        PluginDetailDialog(
            target = target,
            isActiveTheme = when (target) {
                is PluginDetailTarget.Local -> state.activeThemePluginId == target.installed.id
                is PluginDetailTarget.Remote -> state.activeThemePluginId == target.entry.id
            },
            onInstall = { entry ->
                onInstallFromRegistry(entry)
                detailTarget = null
            },
            onUninstall = { id ->
                onUninstallPlugin(id)
                detailTarget = null
            },
            onLaunchOrApply = { plugin ->
                handleQuickPluginAction(
                    plugin = plugin,
                    onApplyThemePlugin = onApplyThemePlugin,
                    onLaunchWebToolPlugin = onLaunchWebToolPlugin,
                    onApplyWorkflowPlugin = onApplyWorkflowPlugin,
                    onOpenSnippetsPicker = { snippetsPluginFilterId = plugin.id }
                )
                detailTarget = null
            },
            onResetDefaultTheme = {
                onResetDefaultTheme()
                detailTarget = null
            },
            onDismiss = { detailTarget = null }
        )
    }

    // Snippets Picker Dialog for enabled snippet plugins
    snippetsPluginFilterId?.let { filterPluginId ->
        val snippets = state.externalSnippets.filter { it.pluginId == filterPluginId }
        AlertDialog(
            onDismissRequest = { snippetsPluginFilterId = null },
            containerColor = ObsidianSurfaceVariant,
            title = { Text("Insert Plugin Snippet", color = ObsidianTextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = {
                if (snippets.isEmpty()) {
                    Text("No snippets loaded for this plugin. Make sure it is enabled.", color = ObsidianTextSecondary, fontSize = 13.sp)
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(snippets, key = { "${it.pluginId}:${it.prefix}:${it.title}" }) { item ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = ObsidianBg,
                                border = BorderStroke(1.dp, ObsidianBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onInsertSnippet(item)
                                        snippetsPluginFilterId = null
                                    }
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(Icons.Rounded.Code, null, tint = ObsidianAccentEmerald, modifier = Modifier.size(15.dp))
                                        Text(item.title, color = ObsidianTextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                        Spacer(modifier = Modifier.weight(1f))
                                        Text(item.prefix, color = ObsidianAccentBlue, fontSize = 11.sp)
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = item.body.take(120),
                                        color = ObsidianTextSecondary,
                                        fontSize = 11.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { snippetsPluginFilterId = null }) { Text("Close") }
            }
        )
    }
}

private fun handleQuickPluginAction(
    plugin: InstalledExternalPlugin,
    onApplyThemePlugin: (String) -> Unit,
    onLaunchWebToolPlugin: (String) -> Unit,
    onApplyWorkflowPlugin: (InstalledExternalPlugin) -> Unit,
    onOpenSnippetsPicker: () -> Unit
) {
    when (plugin.pluginType) {
        ExternalPluginType.THEME -> onApplyThemePlugin(plugin.id)
        ExternalPluginType.WEB_TOOL, ExternalPluginType.ACODE_COMPAT -> onLaunchWebToolPlugin(plugin.id)
        ExternalPluginType.SNIPPETS -> onOpenSnippetsPicker()
        ExternalPluginType.WORKFLOW -> onApplyWorkflowPlugin(plugin)
        ExternalPluginType.GRAMMAR, ExternalPluginType.GRAMMAR_PACK -> Unit
    }
}

@Composable
private fun ExplorePluginCard(
    entry: RegistryPluginEntry,
    installed: InstalledExternalPlugin?,
    isInstalling: Boolean,
    installProgress: Int,
    onCardClick: () -> Unit,
    onInstall: () -> Unit,
    onLaunchOrApply: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = ObsidianBg,
        border = BorderStroke(1.dp, ObsidianBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onCardClick)
            .testTag("explore_plugin_card_${entry.id}")
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                color = ObsidianAccentIndigo.copy(alpha = 0.16f),
                shape = RoundedCornerShape(9.dp),
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = defaultVectorIconFor(entry.pluginType),
                        contentDescription = null,
                        tint = ObsidianAccentIndigo,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = ObsidianTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "v${entry.version} • ${entry.author} • ${entry.pluginType?.label ?: entry.type}" +
                        if (entry.sizeBytes > 0) " • ${formatBytesCompact(entry.sizeBytes)}" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = ObsidianTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (entry.description.isNotBlank()) {
                    Text(
                        text = entry.description,
                        style = MaterialTheme.typography.labelSmall,
                        color = ObsidianTextTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (isInstalling) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = ObsidianAccentIndigo
                    )
                    if (installProgress > 0) {
                        Text("$installProgress%", fontSize = 10.sp, color = ObsidianAccentIndigo)
                    }
                }
            } else if (installed != null) {
                IconButton(
                    onClick = onLaunchOrApply,
                    modifier = Modifier.testTag("explore_plugin_open_${entry.id}")
                ) {
                    Icon(
                        imageVector = if (installed.pluginType == ExternalPluginType.GRAMMAR || installed.pluginType == ExternalPluginType.GRAMMAR_PACK) Icons.Rounded.CheckCircle else Icons.Rounded.PlayArrow,
                        contentDescription = "Launch or apply ${entry.name}",
                        tint = ObsidianAccentEmerald
                    )
                }
            } else {
                IconButton(
                    onClick = onInstall,
                    modifier = Modifier.testTag("explore_plugin_install_${entry.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = "Install ${entry.name}",
                        tint = ObsidianAccentBlue
                    )
                }
            }
        }
    }
}

@Composable
private fun InstalledPluginCard(
    plugin: InstalledExternalPlugin,
    isActiveTheme: Boolean,
    onCardClick: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onQuickAction: () -> Unit,
    onUninstall: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = ObsidianBg,
        border = BorderStroke(
            width = 1.dp,
            color = if (isActiveTheme) ObsidianAccentIndigo else ObsidianBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onCardClick)
            .testTag("installed_plugin_card_${plugin.id}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = ObsidianAccentIndigo.copy(alpha = 0.16f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = defaultVectorIconFor(plugin.pluginType),
                        contentDescription = null,
                        tint = if (isActiveTheme) ObsidianAccentEmerald else ObsidianAccentIndigo,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = plugin.manifest.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = ObsidianTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "v${plugin.manifest.version} • ${plugin.pluginType.label} • ${formatBytesCompact(plugin.installedSizeBytes)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = when {
                        isActiveTheme -> ObsidianAccentIndigo
                        plugin.pluginType == ExternalPluginType.ACODE_COMPAT -> ObsidianAccentAmber
                        else -> ObsidianTextSecondary
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (plugin.enabled && plugin.pluginType != ExternalPluginType.GRAMMAR && plugin.pluginType != ExternalPluginType.GRAMMAR_PACK) {
                IconButton(
                    onClick = onQuickAction,
                    modifier = Modifier.testTag("installed_plugin_run_${plugin.id}")
                ) {
                    Icon(
                        imageVector = if (plugin.pluginType == ExternalPluginType.THEME) Icons.Rounded.Palette else Icons.Rounded.PlayArrow,
                        contentDescription = "Run or apply ${plugin.manifest.name}",
                        tint = ObsidianAccentEmerald,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Switch(
                checked = plugin.enabled,
                onCheckedChange = onToggleEnabled,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = ObsidianAccentIndigo
                ),
                modifier = Modifier.testTag("installed_plugin_toggle_${plugin.id}")
            )
            IconButton(
                onClick = onUninstall,
                modifier = Modifier.testTag("installed_plugin_uninstall_${plugin.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Uninstall ${plugin.manifest.name}",
                    tint = ObsidianAccentRose,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PluginDetailDialog(
    target: PluginDetailTarget,
    isActiveTheme: Boolean,
    onInstall: (RegistryPluginEntry) -> Unit,
    onUninstall: (String) -> Unit,
    onLaunchOrApply: (InstalledExternalPlugin) -> Unit,
    onResetDefaultTheme: () -> Unit,
    onDismiss: () -> Unit
) {
    val name = when (target) {
        is PluginDetailTarget.Local -> target.installed.manifest.name
        is PluginDetailTarget.Remote -> target.entry.name
    }
    val id = when (target) {
        is PluginDetailTarget.Local -> target.installed.id
        is PluginDetailTarget.Remote -> target.entry.id
    }
    val version = when (target) {
        is PluginDetailTarget.Local -> target.installed.manifest.version
        is PluginDetailTarget.Remote -> target.entry.version
    }
    val author = when (target) {
        is PluginDetailTarget.Local -> target.installed.manifest.author
        is PluginDetailTarget.Remote -> target.entry.author
    }
    val description = when (target) {
        is PluginDetailTarget.Local -> target.installed.manifest.description
        is PluginDetailTarget.Remote -> target.entry.description
    }
    val permissions = when (target) {
        is PluginDetailTarget.Local -> target.installed.manifest.parsedPermissions.toList()
        is PluginDetailTarget.Remote -> target.entry.permissions.mapNotNull { ExternalPluginPermission.fromId(it) }
    }
    val installedPlugin = when (target) {
        is PluginDetailTarget.Local -> target.installed
        is PluginDetailTarget.Remote -> target.installed
    }
    val sha = when (target) {
        is PluginDetailTarget.Local -> target.installed.sha256Hex
        is PluginDetailTarget.Remote -> target.entry.sha256.orEmpty()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurfaceVariant,
        title = {
            Column {
                Text(name, color = ObsidianTextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text("v$version • $author • $id", color = ObsidianTextSecondary, fontSize = 11.sp)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (description.isNotBlank()) {
                    Text(description, color = ObsidianTextPrimary, fontSize = 13.sp)
                }
                if (installedPlugin?.pluginType == ExternalPluginType.ACODE_COMPAT ||
                    (target is PluginDetailTarget.Remote && target.entry.pluginType == ExternalPluginType.ACODE_COMPAT)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = ObsidianAccentAmber.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, ObsidianAccentAmber.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = "Acode Compat (Beta): Runs standard Acode JS plugins (acode.setPluginInit, registerFormatter, editorManager.activeFile, toast) in CodeForge's zero-secret sandbox. Native Cordova/Node APIs remain blocked for safety.",
                            color = ObsidianAccentAmber,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
                Text("Declared Sandbox Permissions", color = ObsidianTextSecondary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                if (permissions.isEmpty()) {
                    Text("No special editor permissions required.", color = ObsidianAccentEmerald, fontSize = 12.sp)
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        permissions.forEach { perm ->
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = ObsidianBg,
                                border = BorderStroke(1.dp, ObsidianAccentBlue.copy(alpha = 0.45f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Rounded.Shield, null, tint = ObsidianAccentBlue, modifier = Modifier.size(13.dp))
                                    Text("${perm.label} (${perm.id})", color = ObsidianTextPrimary, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
                if (sha.isNotBlank()) {
                    Text(
                        text = "SHA-256: ${sha.take(16)}…",
                        color = ObsidianTextTertiary,
                        fontSize = 11.sp
                    )
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (installedPlugin != null) {
                    if (isActiveTheme) {
                        OutlinedButton(onClick = onResetDefaultTheme) {
                            Text("Reset Theme", fontSize = 12.sp)
                        }
                    } else if (installedPlugin.enabled && installedPlugin.pluginType != ExternalPluginType.GRAMMAR && installedPlugin.pluginType != ExternalPluginType.GRAMMAR_PACK) {
                        Button(
                            onClick = { onLaunchOrApply(installedPlugin) },
                            colors = ButtonDefaults.buttonColors(containerColor = ObsidianAccentEmerald)
                        ) {
                            Text(
                                text = if (installedPlugin.pluginType == ExternalPluginType.THEME) "Apply Theme" else "Launch",
                                fontSize = 12.sp
                            )
                        }
                    }
                } else if (target is PluginDetailTarget.Remote) {
                    Button(
                        onClick = { onInstall(target.entry) },
                        colors = ButtonDefaults.buttonColors(containerColor = ObsidianAccentIndigo)
                    ) { Text("Install", fontSize = 12.sp) }
                }
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (installedPlugin != null) {
                    TextButton(onClick = { onUninstall(installedPlugin.id) }) {
                        Text("Uninstall", color = ObsidianAccentRose, fontSize = 12.sp)
                    }
                }
                TextButton(onClick = onDismiss) { Text("Close", fontSize = 12.sp) }
            }
        }
    )
}

@Composable
private fun EmptyPluginListCard(
    title: String,
    subtitle: String,
    primaryLabel: String,
    secondaryLabel: String,
    onPrimary: () -> Unit,
    onSecondary: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ObsidianBg,
        border = BorderStroke(1.dp, ObsidianBorder),
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(title, color = ObsidianTextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(subtitle, color = ObsidianTextSecondary, fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onPrimary,
                    colors = ButtonDefaults.buttonColors(containerColor = ObsidianAccentIndigo)
                ) { Text(primaryLabel, fontSize = 12.sp) }
                OutlinedButton(onClick = onSecondary) { Text(secondaryLabel, fontSize = 12.sp) }
            }
        }
    }
}

private fun defaultVectorIconFor(type: ExternalPluginType?): ImageVector = when (type) {
    ExternalPluginType.THEME -> Icons.Rounded.Palette
    ExternalPluginType.WEB_TOOL -> Icons.Rounded.Extension
    ExternalPluginType.ACODE_COMPAT -> Icons.Rounded.Bolt
    ExternalPluginType.SNIPPETS -> Icons.Rounded.ContentCut
    ExternalPluginType.GRAMMAR -> Icons.Rounded.Code
    ExternalPluginType.GRAMMAR_PACK -> Icons.Rounded.Language
    ExternalPluginType.WORKFLOW -> Icons.Rounded.Cloud
    null -> Icons.Rounded.Extension
}

private fun formatBytesCompact(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> "${bytes / 1024L} KB"
    else -> "$bytes B"
}
