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
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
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
 * Bilingual (Odia / English / Bilingual) Contextual Step-by-Step Guide Overlay Sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuideOverlaySheet(
    screenId: GuideScreenId,
    guideLanguage: GuideLanguage,
    onSelectLanguage: (GuideLanguage) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val guide = StepByStepGuideCatalog.getGuide(screenId)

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
                    imageVector = Icons.Default.School,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when (guideLanguage) {
                            GuideLanguage.ODIA -> guide.titleOdia
                            GuideLanguage.ENGLISH -> guide.titleEn
                            GuideLanguage.BILINGUAL -> "${guide.titleOdia} • ${guide.titleEn}"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = when (guideLanguage) {
                            GuideLanguage.ODIA -> guide.summaryOdia
                            GuideLanguage.ENGLISH -> guide.summaryEn
                            GuideLanguage.BILINGUAL -> "${guide.summaryOdia}\n${guide.summaryEn}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Persistent Language Switcher Chips (ଓଡ଼ିଆ / English / Bilingual)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GuideLanguage.entries.forEach { lang ->
                    FilterChip(
                        selected = guideLanguage == lang,
                        onClick = { onSelectLanguage(lang) },
                        label = { Text(lang.label, style = MaterialTheme.typography.labelMedium) },
                        modifier = Modifier.testTag("guide_lang_${lang.id}")
                    )
                }
            }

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
