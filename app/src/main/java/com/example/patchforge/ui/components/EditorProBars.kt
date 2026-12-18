package com.example.patchforge.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.patchforge.plugins.CodeSymbol
import com.example.patchforge.plugins.ErrorLensDiagnostic
import com.example.patchforge.plugins.ErrorLensSeverity
import com.example.ui.theme.JetBrainsMonoFamily

private val ErrorLensAmber = Color(0xFFF59E0B)

/**
 * Slim clickable 1-line Sticky Breadcrumbs strip above the code editor (`File > Class > Function`).
 */
@Composable
fun StickyBreadcrumbsBar(
    fileName: String,
    breadcrumbs: List<CodeSymbol>,
    onJumpToLine: (Int) -> Unit,
    onOpenCodeMap: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .fillMaxWidth()
            .testTag("sticky_breadcrumbs_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = fileName,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMonoFamily,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                modifier = Modifier
                    .clickable(onClick = onOpenCodeMap)
                    .padding(horizontal = 4.dp, vertical = 3.dp)
            )
            breadcrumbs.forEach { sym ->
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = sym.name,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    modifier = Modifier
                        .clickable { onJumpToLine(sym.lineNumber) }
                        .padding(horizontal = 4.dp, vertical = 3.dp)
                )
            }
        }
    }
}

/**
 * Compact inline ErrorLens summary strip showing first diagnostic with 1-tap jump-to-line.
 */
@Composable
fun InlineErrorLensPill(
    diagnostics: List<ErrorLensDiagnostic>,
    onJumpToLine: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val first = diagnostics.firstOrNull() ?: return
    val errorCount = diagnostics.count { it.severity == ErrorLensSeverity.ERROR }
    val tint = if (errorCount > 0) MaterialTheme.colorScheme.error else ErrorLensAmber
    val icon = if (errorCount > 0) Icons.Rounded.ErrorOutline else Icons.Rounded.Warning

    Surface(
        shape = RoundedCornerShape(6.dp),
        color = tint.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.4f)),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .heightIn(min = 30.dp)
            .clickable { onJumpToLine(first.lineNumber) }
            .testTag("inline_error_lens_pill")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
            Text(
                text = "L${first.lineNumber}: ${first.message}",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMonoFamily,
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (diagnostics.size > 1) {
                Text(
                    text = "+${diagnostics.size - 1}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = tint
                )
            }
        }
    }
}

/**
 * Compact 1-tap Run Python pill displayed above `.py` files when `PYTHON_PRO_RUNNER` is enabled.
 */
@Composable
fun RunPythonPill(
    label: String,
    fileName: String,
    onRunClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = Color(0xFF3776AB).copy(alpha = 0.16f),
        border = BorderStroke(1.dp, Color(0xFFFFD43B).copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .heightIn(min = 40.dp)
            .clickable(onClick = onRunClick)
            .testTag("editor_run_python_pill")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_plugin_python),
                contentDescription = null,
                tint = Color.Unspecified,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "$label — $fileName",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = label,
                tint = Color(0xFF34D399),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
