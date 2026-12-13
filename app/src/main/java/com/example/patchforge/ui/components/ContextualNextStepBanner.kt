package com.example.patchforge.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.patchforge.guide.ContextualBannerId
import com.example.patchforge.guide.ContextualGuideBannerCatalog
import com.example.patchforge.guide.GuideLanguage

/**
 * Compact, unobtrusive, dismissible Contextual "Next Step" Odia/English Guide Strip.
 * Respects persisted `GuideLanguage` (ଓଡ଼ିଆ / English / Bilingual) and global "Show Step-by-Step Tips" preference.
 */
@Composable
fun ContextualNextStepBanner(
    bannerId: ContextualBannerId,
    guideLanguage: GuideLanguage,
    showTipsEnabled: Boolean,
    dismissedBannerKeys: Set<String>,
    onDismissBanner: (ContextualBannerId) -> Unit,
    onOpenFullGuide: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!ContextualGuideBannerCatalog.shouldShowBanner(bannerId, showTipsEnabled, dismissedBannerKeys)) {
        return
    }
    val banner = ContextualGuideBannerCatalog.getBanner(bannerId)

    Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.42f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("contextual_guide_banner_${bannerId.storageKey}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Lightbulb,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(18.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = banner.formattedHeadline(guideLanguage),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = banner.formattedBody(guideLanguage),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            IconButton(
                onClick = onOpenFullGuide,
                modifier = Modifier
                    .size(36.dp)
                    .testTag("contextual_banner_help_${bannerId.storageKey}")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                    contentDescription = "Open full step-by-step guide",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(
                onClick = { onDismissBanner(bannerId) },
                modifier = Modifier
                    .size(36.dp)
                    .testTag("contextual_banner_dismiss_${bannerId.storageKey}")
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Dismiss tip",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
