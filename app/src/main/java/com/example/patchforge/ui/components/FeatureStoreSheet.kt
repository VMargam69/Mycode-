package com.example.patchforge.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.patchforge.store.FeatureCodeSnippet
import com.example.patchforge.store.FeatureDependency
import com.example.patchforge.store.FeaturePermission
import com.example.patchforge.store.FeatureStoreCatalog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeatureStoreSheet(
    isOnline: Boolean,
    resolvedMavenVersions: Map<String, String>,
    isRefreshingVersions: Boolean,
    onDismiss: () -> Unit,
    onOpenGuide: () -> Unit = {},
    onRefreshLatestVersions: () -> Unit,
    onInjectDependency: (FeatureDependency) -> Unit,
    onInjectPermission: (FeaturePermission) -> Unit,
    onInsertSnippet: (FeatureCodeSnippet) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(0) }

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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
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
                    Icon(Icons.Default.Storefront, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text(
                            text = "Hybrid Feature & Snippet Store",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Idempotent + 1-Tap Atomic Undo • Works 100% Offline",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    GuideHelpIconButton(
                        onClick = onOpenGuide,
                        testTag = "feature_store_guide_button"
                    )
                    FilledTonalButton(
                        onClick = onRefreshLatestVersions,
                        enabled = isOnline && !isRefreshingVersions,
                        modifier = Modifier.testTag("store_refresh_versions_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = when {
                                isRefreshingVersions -> "Checking…"
                                isOnline -> "Latest"
                                else -> "Offline"
                            },
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }

            SecondaryTabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Dependencies") },
                    modifier = Modifier.testTag("store_tab_deps")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Permissions") },
                    modifier = Modifier.testTag("store_tab_perms")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Snippets") },
                    modifier = Modifier.testTag("store_tab_snippets")
                )
            }

            when (selectedTab) {
                0 -> {
                    FeatureStoreCatalog.dependencies.forEach { dep ->
                        val ver = resolvedMavenVersions[dep.id] ?: dep.bundledVersion
                        val isLive = resolvedMavenVersions.containsKey(dep.id)
                        StoreItemCard(
                            title = dep.title,
                            badge = if (isLive) "v$ver • Live" else "v$ver",
                            subtitle = "${dep.group}:${dep.artifact} — ${dep.description}",
                            buttonLabel = "Inject",
                            testTag = "store_inject_dep_${dep.id}",
                            onAction = { onInjectDependency(dep) }
                        )
                    }
                }
                1 -> {
                    FeatureStoreCatalog.permissions.forEach { perm ->
                        StoreItemCard(
                            title = perm.title,
                            badge = "Manifest",
                            subtitle = "${perm.androidPermission} — ${perm.description}",
                            buttonLabel = "Add",
                            testTag = "store_inject_perm_${perm.id}",
                            icon = { Icon(Icons.Default.Security, contentDescription = null, modifier = Modifier.size(15.dp)) },
                            onAction = { onInjectPermission(perm) }
                        )
                    }
                }
                else -> {
                    FeatureStoreCatalog.snippets.forEach { snippet ->
                        StoreItemCard(
                            title = snippet.title,
                            badge = snippet.languageBadge,
                            subtitle = snippet.description,
                            buttonLabel = "Insert",
                            testTag = "store_insert_snippet_${snippet.id}",
                            icon = { Icon(Icons.Default.Code, contentDescription = null, modifier = Modifier.size(15.dp)) },
                            onAction = { onInsertSnippet(snippet) }
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun StoreItemCard(
    title: String,
    badge: String,
    subtitle: String,
    buttonLabel: String,
    testTag: String,
    icon: (@Composable () -> Unit)? = null,
    onAction: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            FilledTonalButton(
                onClick = onAction,
                modifier = Modifier.testTag(testTag)
            ) {
                if (icon != null) {
                    icon()
                } else {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                }
                Spacer(Modifier.width(4.dp))
                Text(buttonLabel, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
