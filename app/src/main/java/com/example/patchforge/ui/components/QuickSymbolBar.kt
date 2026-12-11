package com.example.patchforge.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.JetBrainsMonoFamily

private val QUICK_SYMBOLS = listOf(
    "TAB" to "    ",
    "{" to "{",
    "}" to "}",
    "(" to "(",
    ")" to ")",
    "[" to "[",
    "]" to "]",
    ";" to ";",
    "=" to "=",
    "->" to "->",
    "\"" to "\"",
    "'" to "'",
    "/" to "/",
    "<" to "<",
    ">" to ">"
)

/**
 * Bottom Mobile Quick Symbol Bar + Editor Status Strip.
 * Uses full `imePadding()` + `navigationBarsPadding()` so one-tap code symbols remain reachable
 * even when the soft keyboard is open.
 */
@Composable
fun QuickSymbolBar(
    cursorLine: Int,
    cursorColumn: Int,
    totalLines: Int,
    engineLabel: String,
    largeFileFastMode: Boolean,
    wordWrapEnabled: Boolean,
    isBuildRunning: Boolean,
    hasBuildLogs: Boolean,
    isActiveTabLayoutXml: Boolean,
    onInsertSymbol: (String) -> Unit,
    onToggleFastMode: () -> Unit,
    onToggleWordWrap: () -> Unit,
    onOpenXmlPreview: () -> Unit,
    onOpenProBuildDashboard: () -> Unit,
    onOpenBuildConsole: () -> Unit,
    onOpenSelectionTools: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .navigationBarsPadding()
            .imePadding()
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Compact Status Strip (Ln/Col + Fast Mode / Wrap / Build Console / Line-Split)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Ln $cursorLine:$cursorColumn • ${totalLines}L",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = engineLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary
            )
            Surface(
                onClick = onToggleFastMode,
                color = if (largeFileFastMode) MaterialTheme.colorScheme.tertiaryContainer
                else MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(
                    1.dp,
                    if (largeFileFastMode) MaterialTheme.colorScheme.tertiary
                    else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier.testTag("status_fast_mode_chip")
            ) {
                Text(
                    text = if (largeFileFastMode) "Fast:ON" else "Fast",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (largeFileFastMode) MaterialTheme.colorScheme.tertiary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                )
            }
            Surface(
                onClick = onToggleWordWrap,
                color = if (wordWrapEnabled && !largeFileFastMode) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.testTag("status_word_wrap_chip")
            ) {
                Text(
                    text = if (wordWrapEnabled && !largeFileFastMode) "Wrap:ON" else "Wrap",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (wordWrapEnabled && !largeFileFastMode) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                )
            }
            if (isActiveTabLayoutXml) {
                Surface(
                    onClick = onOpenXmlPreview,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
                    modifier = Modifier.testTag("status_preview_xml_chip")
                ) {
                    Text(
                        text = "Preview XML",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }
            Surface(
                onClick = onOpenProBuildDashboard,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                modifier = Modifier.testTag("status_build_dashboard_chip")
            ) {
                Text(
                    text = "Build Hub",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                )
            }
            Surface(
                onClick = onOpenBuildConsole,
                color = if (isBuildRunning) MaterialTheme.colorScheme.secondaryContainer
                else MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(
                    1.dp,
                    if (isBuildRunning) MaterialTheme.colorScheme.secondary
                    else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier.testTag("status_build_console_chip")
            ) {
                Text(
                    text = when {
                        isBuildRunning -> "Building…"
                        hasBuildLogs -> "Console •"
                        else -> "Console"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isBuildRunning) MaterialTheme.colorScheme.secondary
                    else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                )
            }
            Surface(
                onClick = onOpenSelectionTools,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.testTag("status_line_tools_chip")
            ) {
                Text(
                    text = "Line / Split",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                )
            }
        }

        // One-tap Quick Symbol Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            for ((label, insertion) in QUICK_SYMBOLS) {
                Surface(
                    onClick = { onInsertSymbol(insertion) },
                    color = if (label == "TAB") MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .height(38.dp)
                        .widthIn(min = 42.dp)
                        .testTag("quick_sym_$label")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = label,
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (label == "TAB") MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}
