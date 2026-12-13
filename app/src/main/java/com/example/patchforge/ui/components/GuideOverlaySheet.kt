package com.example.patchforge.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import com.example.patchforge.guide.BeginnerMilestone
import com.example.patchforge.guide.ErrorDiagnosticsFormatter
import com.example.patchforge.guide.ErrorSourceType
import com.example.patchforge.guide.GuideLanguage
import com.example.patchforge.guide.GuideScreenId
import com.example.patchforge.guide.StepByStepGuideCatalog

/**
 * Reusable accessible `?` Guide icon button placed in every major screen & modal sheet header.
 */
@Composable
fun GuideHelpIconButton(
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    IconButton(
        onClick = onClick,
        modifier = modifier.testTag(testTag)
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.HelpOutline,
            contentDescription = "Step-by-Step Guide",
            tint = MaterialTheme.colorScheme.primary
        )
    }
}

/**
 * Bilingual (Odia / English / Bilingual) Contextual Step-by-Step Guide Overlay Sheet
 * with built-in "All Guides (27) / ସବୁ ଗାଇଡ୍" directory browser.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuideOverlaySheet(
    screenId: GuideScreenId,
    guideLanguage: GuideLanguage,
    onSelectLanguage: (GuideLanguage) -> Unit,
    onDismiss: () -> Unit,
    onSelectScreen: (GuideScreenId) -> Unit = {},
    showStepByStepTips: Boolean = true,
    dismissedBannerCount: Int = 0,
    onToggleShowStepByStepTips: (Boolean) -> Unit = {},
    onResetDismissedTips: () -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var activeScreenId by remember(screenId) { mutableStateOf(screenId) }
    var showAllGuidesIndex by remember { mutableStateOf(false) }
    var indexSearchQuery by remember { mutableStateOf("") }

    val guide = StepByStepGuideCatalog.getGuide(activeScreenId)
    val allGuides = remember { StepByStepGuideCatalog.allGuides() }
    val filteredGuides = remember(indexSearchQuery, allGuides) {
        val q = indexSearchQuery.trim()
        if (q.isEmpty()) {
            allGuides
        } else {
            allGuides.filter { g ->
                g.titleEn.contains(q, ignoreCase = true) ||
                    g.titleOdia.contains(q, ignoreCase = true) ||
                    g.summaryEn.contains(q, ignoreCase = true) ||
                    g.summaryOdia.contains(q, ignoreCase = true)
            }
        }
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (showAllGuidesIndex) Icons.AutoMirrored.Filled.MenuBook else Icons.Default.School,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (showAllGuidesIndex) {
                            when (guideLanguage) {
                                GuideLanguage.ODIA -> "ସବୁ ସ୍କ୍ରିନ୍ ଗାଇଡ୍ (${allGuides.size})"
                                GuideLanguage.ENGLISH -> "All Screen Guides (${allGuides.size})"
                                GuideLanguage.BILINGUAL -> "ସବୁ ସ୍କ୍ରିନ୍ ଗାଇଡ୍ • All Guides (${allGuides.size})"
                            }
                        } else {
                            when (guideLanguage) {
                                GuideLanguage.ODIA -> guide.titleOdia
                                GuideLanguage.ENGLISH -> guide.titleEn
                                GuideLanguage.BILINGUAL -> "${guide.titleOdia} • ${guide.titleEn}"
                            }
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (showAllGuidesIndex) {
                            when (guideLanguage) {
                                GuideLanguage.ODIA -> "ଯେକୌଣସି ଟୁଲ୍‌ରେ ଟ୍ୟାପ୍ କରି ତାହାର ସମ୍ପୂର୍ଣ୍ଣ ଷ୍ଟେପ୍-ବାଏ-ଷ୍ଟେପ୍ ଗାଇଡ୍ ପଢ଼ନ୍ତୁ।"
                                GuideLanguage.ENGLISH -> "Tap any feature below to read its full step-by-step walkthrough."
                                GuideLanguage.BILINGUAL -> "ଯେକୌଣସି ଟୁଲ୍‌ରେ ଟ୍ୟାପ୍ କରି ସମ୍ପୂର୍ଣ୍ଣ ଗାଇଡ୍ ପଢ଼ନ୍ତୁ • Tap any feature below"
                            }
                        } else {
                            when (guideLanguage) {
                                GuideLanguage.ODIA -> guide.summaryOdia
                                GuideLanguage.ENGLISH -> guide.summaryEn
                                GuideLanguage.BILINGUAL -> "${guide.summaryOdia}\n${guide.summaryEn}"
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Persistent Language Switcher Chips + All Guides (27) Directory Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GuideLanguage.entries.forEach { lang ->
                    FilterChip(
                        selected = guideLanguage == lang,
                        onClick = { onSelectLanguage(lang) },
                        label = { Text(lang.label, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("guide_lang_${lang.id}")
                    )
                }
                Spacer(Modifier.weight(1f))
                FilterChip(
                    selected = showAllGuidesIndex,
                    onClick = { showAllGuidesIndex = !showAllGuidesIndex },
                    label = {
                        Text(
                            text = if (showAllGuidesIndex) "Current" else "All (${allGuides.size})",
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    modifier = Modifier.testTag("guide_all_index_toggle")
                )
            }

            // Stage 15: Persisted "Show Step-by-Step Tips" Toggle + Restore Dismissed Tips
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("guide_step_tips_toggle_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when (guideLanguage) {
                                GuideLanguage.ODIA -> "ସ୍କ୍ରିନ୍ ଷ୍ଟେପ୍-ବାଏ-ଷ୍ଟେପ୍ ଟିପ୍ସ ଦେଖାନ୍ତୁ"
                                GuideLanguage.ENGLISH -> "Show Step-by-Step Tips"
                                GuideLanguage.BILINGUAL -> "Show Step-by-Step Tips (ଷ୍ଟେପ୍ ଟିପ୍ସ)"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (dismissedBannerCount > 0) {
                            TextButton(
                                onClick = onResetDismissedTips,
                                modifier = Modifier.testTag("guide_reset_dismissed_tips_btn")
                            ) {
                                Text("Restore $dismissedBannerCount dismissed tip(s)", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    Switch(
                        checked = showStepByStepTips,
                        onCheckedChange = onToggleShowStepByStepTips,
                        modifier = Modifier.testTag("guide_show_step_tips_switch")
                    )
                }
            }

            if (showAllGuidesIndex) {
                OutlinedTextField(
                    value = indexSearchQuery,
                    onValueChange = { indexSearchQuery = it },
                    placeholder = {
                        Text(
                            if (guideLanguage == GuideLanguage.ENGLISH) {
                                "Search all ${allGuides.size} guides…"
                            } else {
                                "ସବୁ ${allGuides.size}ଟି ଗାଇଡ୍ ଖୋଜନ୍ତୁ • Search guides…"
                            }
                        )
                    },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("guide_index_search_input")
                )

                filteredGuides.forEachIndexed { idx, item ->
                    val isCurrent = item.screenId == activeScreenId
                    Surface(
                        color = if (isCurrent) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                activeScreenId = item.screenId
                                showAllGuidesIndex = false
                                onSelectScreen(item.screenId)
                            }
                            .testTag("guide_index_item_${item.screenId.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = CircleShape,
                                modifier = Modifier.size(26.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = "${idx + 1}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = when (guideLanguage) {
                                        GuideLanguage.ODIA -> item.titleOdia
                                        GuideLanguage.ENGLISH -> item.titleEn
                                        GuideLanguage.BILINGUAL -> "${item.titleOdia} • ${item.titleEn}"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${item.steps.size} steps • " + when (guideLanguage) {
                                        GuideLanguage.ODIA -> item.summaryOdia
                                        GuideLanguage.ENGLISH -> item.summaryEn
                                        GuideLanguage.BILINGUAL -> item.summaryEn
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            } else {
                // Numbered Step Cards
                guide.steps.forEach { step ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = CircleShape,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = "${step.stepNumber}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (guideLanguage == GuideLanguage.ODIA || guideLanguage == GuideLanguage.BILINGUAL) {
                                    Text(
                                        text = step.titleOdia,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = step.bodyOdia,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (guideLanguage == GuideLanguage.ENGLISH || guideLanguage == GuideLanguage.BILINGUAL) {
                                    Text(
                                        text = step.titleEn,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = step.bodyEn,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
        }
    }
}

/**
 * Interactive "Start Here — 4-Step Beginner Walkthrough" card shown on Home/Empty Workspace
 * with live completion checkmarks and 1-tap launch into each step.
 */
@Composable
fun BeginnerWalkthroughCard(
    completedMilestones: Set<BeginnerMilestone>,
    guideLanguage: GuideLanguage,
    onSelectMilestone: (BeginnerMilestone) -> Unit,
    onOpenAutopilot: () -> Unit,
    onOpenGuide: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("beginner_walkthrough_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (guideLanguage == GuideLanguage.ENGLISH) {
                            "Start Here — 4-Step Walkthrough"
                        } else {
                            "ଏଠାରୁ ଆରମ୍ଭ କରନ୍ତୁ • 4-Step Walkthrough"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${completedMilestones.size}/4 completed",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                GuideHelpIconButton(onClick = onOpenGuide, testTag = "walkthrough_guide_button")
            }

            BeginnerMilestone.entries.forEach { milestone ->
                val done = completedMilestones.contains(milestone)
                Surface(
                    color = if (done) {
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.25f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectMilestone(milestone) }
                        .testTag("walkthrough_step_${milestone.stepNumber}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (done) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                            contentDescription = if (done) "Completed" else "Pending",
                            tint = if (done) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when (guideLanguage) {
                                    GuideLanguage.ODIA -> "${milestone.stepNumber}. ${milestone.titleOdia}"
                                    GuideLanguage.ENGLISH -> "${milestone.stepNumber}. ${milestone.titleEn}"
                                    GuideLanguage.BILINGUAL -> "${milestone.stepNumber}. ${milestone.titleOdia} (${milestone.titleEn})"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = when (guideLanguage) {
                                    GuideLanguage.ODIA -> milestone.hintOdia
                                    GuideLanguage.ENGLISH -> milestone.hintEn
                                    GuideLanguage.BILINGUAL -> "${milestone.hintOdia} • ${milestone.hintEn}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            FilledTonalButton(
                onClick = onOpenAutopilot,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("walkthrough_open_autopilot_button")
            ) {
                Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Open ⚡ 1-Click Autopilot Hub")
            }
        }
    }
}

/**
 * Reusable Plain-Language Odia/English Error Helper Banner with 1-Tap "Copy Error for Gemini".
 */
@Composable
fun PlainLanguageErrorHelperBanner(
    sourceType: ErrorSourceType,
    rawErrorText: String,
    guideLanguage: GuideLanguage,
    onCopyErrorForGemini: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val hint = ErrorDiagnosticsFormatter.diagnosePlainLanguage(sourceType, rawErrorText)
    Surface(
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.42f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = when (guideLanguage) {
                    GuideLanguage.ODIA -> hint.titleOdia
                    GuideLanguage.ENGLISH -> hint.titleEn
                    GuideLanguage.BILINGUAL -> "${hint.titleOdia} • ${hint.titleEn}"
                },
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = when (guideLanguage) {
                    GuideLanguage.ODIA -> "${hint.explanationOdia} ${hint.suggestedActionOdia}"
                    GuideLanguage.ENGLISH -> "${hint.explanationEn} ${hint.suggestedActionEn}"
                    GuideLanguage.BILINGUAL -> "${hint.explanationOdia}\n${hint.explanationEn}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            FilledTonalButton(
                onClick = onCopyErrorForGemini,
                modifier = Modifier.testTag(testTag)
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(6.dp))
                Text("Copy Error for Gemini", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}
