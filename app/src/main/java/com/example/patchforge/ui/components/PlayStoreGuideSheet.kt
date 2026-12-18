package com.example.patchforge.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Troubleshoot
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.patchforge.github.ci.PlayComplianceCheckItem
import com.example.patchforge.github.ci.PlayComplianceStatus
import com.example.patchforge.github.ci.PlayStoreComplianceReport
import com.example.patchforge.guide.GuideLanguage
import com.example.patchforge.ui.i18n.IdeStrKey
import com.example.patchforge.ui.i18n.IdeUiStrings
import com.example.ui.theme.JetBrainsMonoFamily
import java.text.Normalizer

private val PlayEmerald = Color(0xFF10B981)
private val PlayAmber = Color(0xFFF59E0B)

/**
 * Stage 24 Play Store 5-Point AAB Compliance Checker & Bilingual Publishing Guide.
 * Pure Material 3 Compose sheet — zero raw emojis, vector icons only, UTF-8 NFC Odia + English,
 * full `statusBarsPadding()`, `navigationBarsPadding().imePadding()`, and `48.dp` min touch targets.
 */
@Composable
fun PlayStoreGuideSheet(
    report: PlayStoreComplianceReport?,
    targetLabel: String?,
    isChecking: Boolean,
    guideLanguage: GuideLanguage,
    onRecheck: () -> Unit,
    onDismiss: () -> Unit
) {
    var expandCompare by remember { mutableStateOf(true) }
    var expandFlow by remember { mutableStateOf(true) }
    var expandSteps by remember { mutableStateOf(true) }
    var expandChecklist by remember { mutableStateOf(false) }
    var expandRules by remember { mutableStateOf(true) }
    var expandTroubleshoot by remember { mutableStateOf(false) }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("play_store_guide_sheet"),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                tonalElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.VerifiedUser,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = IdeUiStrings.text(IdeStrKey.PLAY_GUIDE_TITLE, guideLanguage),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = IdeUiStrings.text(IdeStrKey.PLAY_GUIDE_SUBTITLE, guideLanguage),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("play_store_guide_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = IdeUiStrings.text(IdeStrKey.CLOSE, guideLanguage),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .imePadding()
                .testTag("play_store_guide_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Section 1: Live 5-Point Compliance Summary Card
            item(key = "sec_compliance") {
                ComplianceSummaryCard(
                    report = report,
                    targetLabel = targetLabel,
                    isChecking = isChecking,
                    guideLanguage = guideLanguage,
                    onRecheck = onRecheck
                )
            }

            // Section 2: APK vs AAB Simple Comparison Table
            item(key = "sec_compare") {
                CollapsibleGuideSection(
                    title = IdeUiStrings.text(IdeStrKey.PLAY_GUIDE_SEC_COMPARE, guideLanguage),
                    icon = Icons.AutoMirrored.Rounded.CompareArrows,
                    expanded = expandCompare,
                    onToggle = { expandCompare = !expandCompare },
                    testTag = "play_guide_section_compare"
                ) {
                    ApkVsAabTable(guideLanguage = guideLanguage)
                }
            }

            // Section 3: 2-Track Cloud Build Flow Diagram (pure Compose vector card)
            item(key = "sec_flow") {
                CollapsibleGuideSection(
                    title = IdeUiStrings.text(IdeStrKey.PLAY_GUIDE_SEC_FLOW, guideLanguage),
                    icon = Icons.Rounded.Cloud,
                    expanded = expandFlow,
                    onToggle = { expandFlow = !expandFlow },
                    testTag = "play_guide_section_flow"
                ) {
                    TwoTrackCloudFlowDiagram(guideLanguage = guideLanguage)
                }
            }

            // Section 4: 6-Step Beginner Guide
            item(key = "sec_steps") {
                CollapsibleGuideSection(
                    title = IdeUiStrings.text(IdeStrKey.PLAY_GUIDE_SEC_STEPS, guideLanguage),
                    icon = Icons.Rounded.RocketLaunch,
                    expanded = expandSteps,
                    onToggle = { expandSteps = !expandSteps },
                    testTag = "play_guide_section_steps"
                ) {
                    SixStepBeginnerGuide(guideLanguage = guideLanguage)
                }
            }

            // Section 5: Pre-Publish Checklist
            item(key = "sec_checklist") {
                CollapsibleGuideSection(
                    title = IdeUiStrings.text(IdeStrKey.PLAY_GUIDE_SEC_CHECKLIST, guideLanguage),
                    icon = Icons.Rounded.Checklist,
                    expanded = expandChecklist,
                    onToggle = { expandChecklist = !expandChecklist },
                    testTag = "play_guide_section_checklist"
                ) {
                    PrePublishChecklistSection(guideLanguage = guideLanguage)
                }
            }

            // Section 6: 3 Golden Rules
            item(key = "sec_rules") {
                CollapsibleGuideSection(
                    title = IdeUiStrings.text(IdeStrKey.PLAY_GUIDE_SEC_RULES, guideLanguage),
                    icon = Icons.Rounded.Shield,
                    expanded = expandRules,
                    onToggle = { expandRules = !expandRules },
                    testTag = "play_guide_section_rules"
                ) {
                    ThreeGoldenRulesSection(guideLanguage = guideLanguage)
                }
            }

            // Section 7: Troubleshooting Matrix
            item(key = "sec_troubleshoot") {
                CollapsibleGuideSection(
                    title = IdeUiStrings.text(IdeStrKey.PLAY_GUIDE_SEC_TROUBLESHOOT, guideLanguage),
                    icon = Icons.Rounded.Troubleshoot,
                    expanded = expandTroubleshoot,
                    onToggle = { expandTroubleshoot = !expandTroubleshoot },
                    testTag = "play_guide_section_troubleshoot"
                ) {
                    TroubleshootingMatrixSection(guideLanguage = guideLanguage)
                }
            }
        }
    }
}

@Composable
private fun ComplianceSummaryCard(
    report: PlayStoreComplianceReport?,
    targetLabel: String?,
    isChecking: Boolean,
    guideLanguage: GuideLanguage,
    onRecheck: () -> Unit
) {
    val accent = when {
        report == null -> MaterialTheme.colorScheme.primary
        report.failCount > 0 -> MaterialTheme.colorScheme.error
        report.warnCount > 0 -> PlayAmber
        else -> PlayEmerald
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("play_guide_compliance_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                    Icon(
                        imageVector = Icons.Rounded.Security,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = IdeUiStrings.text(IdeStrKey.PLAY_GUIDE_SEC_COMPLIANCE, guideLanguage),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (!targetLabel.isNullOrBlank()) {
                            Text(
                                text = targetLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFamily,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                FilledTonalButton(
                    onClick = onRecheck,
                    enabled = !isChecking,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("play_guide_recheck_button"),
                    contentPadding = PaddingValues(horizontal = 12.dp)
                ) {
                    if (isChecking) {
                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = IdeUiStrings.text(IdeStrKey.PLAY_GUIDE_BTN_RECHECK, guideLanguage),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }

            if (report != null) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = accent.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = report.summaryBadge(guideLanguage),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }

                report.items.forEach { item ->
                    ComplianceRuleRow(item = item, guideLanguage = guideLanguage)
                }
            } else if (isChecking) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(vertical = 8.dp)
                ) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    Text(
                        text = if (guideLanguage == GuideLanguage.ODIA) {
                            nfc("୫ଟି Google Play ନିୟମ ଯାଞ୍ଚ ଚାଲିଛି...")
                        } else {
                            "Checking all 5 Google Play rules..."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun ComplianceRuleRow(
    item: PlayComplianceCheckItem,
    guideLanguage: GuideLanguage
) {
    val (tint, icon, statusKey) = when (item.status) {
        PlayComplianceStatus.PASS -> Triple(PlayEmerald, Icons.Rounded.CheckCircle, IdeStrKey.PLAY_GUIDE_STATUS_PASS)
        PlayComplianceStatus.WARN -> Triple(PlayAmber, Icons.Rounded.Warning, IdeStrKey.PLAY_GUIDE_STATUS_WARN)
        PlayComplianceStatus.FAIL -> Triple(MaterialTheme.colorScheme.error, Icons.Rounded.ErrorOutline, IdeStrKey.PLAY_GUIDE_STATUS_FAIL)
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
                    Text(
                        text = item.resolveTitle(guideLanguage),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = tint.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = IdeUiStrings.text(statusKey, guideLanguage),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = tint,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Text(
                text = item.resolveDetail(guideLanguage),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (item.status != PlayComplianceStatus.PASS) {
                Text(
                    text = item.resolveFixAdvice(guideLanguage),
                    style = MaterialTheme.typography.labelSmall,
                    color = tint,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun CollapsibleGuideSection(
    title: String,
    icon: ImageVector,
    expanded: Boolean,
    onToggle: () -> Unit,
    testTag: String,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    content()
                }
            }
        }
    }
}

@Composable
private fun ApkVsAabTable(guideLanguage: GuideLanguage) {
    val rows = remember {
        listOf(
            Triple(
                "Main Use / କାମ",
                "Testing on phone",
                "Google Play Store"
            ),
            Triple(
                "Direct Install / ସିଧା ଇନ୍‌ଷ୍ଟଲ୍",
                "Yes (Tap & install)",
                "No (Play builds APKs)"
            ),
            Triple(
                "Signing Key / ସାଇନିଂ କି",
                "Debug key (auto)",
                "Upload Keystore (.p12/.jks)"
            ),
            Triple(
                "Download Size / ସାଇଜ୍",
                "Larger (all ABIs)",
                "Smaller (device-specific)"
            ),
            Triple(
                "Play Protect",
                "May warn on sideload",
                "Clean after Play review"
            )
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Text(
                text = if (guideLanguage == GuideLanguage.ODIA) nfc("ବିଷୟ") else "Item",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1.1f)
            )
            Text(
                text = ".APK",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = ".AAB",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = PlayEmerald,
                modifier = Modifier.weight(1f)
            )
        }
        rows.forEach { (label, apk, aab) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = nfc(label),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1.1f)
                )
                Text(
                    text = apk,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = aab,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
        }
    }
}

@Composable
private fun TwoTrackCloudFlowDiagram(guideLanguage: GuideLanguage) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        FlowNodeCard(
            icon = Icons.Rounded.Build,
            title = "CodeForge IDE (My Projects)",
            subtitle = if (guideLanguage == GuideLanguage.ODIA) nfc("ଫୋନ୍‌ରେ କୋଡ୍ ଏଡିଟ୍ ଓ ପ୍ରୋଜେକ୍ଟ ସେଭ୍") else "Edit code & manage projects on phone"
        )
        Icon(Icons.Rounded.ArrowDownward, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        FlowNodeCard(
            icon = Icons.Rounded.Cloud,
            title = "GitHub Sync (Private Repo)",
            subtitle = if (guideLanguage == GuideLanguage.ODIA) nfc("୪-ଷ୍ଟେଜ୍ ସୁରକ୍ଷିତ ପୁସ୍") else "4-stage atomic push to private repo"
        )
        Icon(Icons.Rounded.ArrowDownward, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        FlowNodeCard(
            icon = Icons.Rounded.VerifiedUser,
            title = "Free GitHub Actions Cloud (3-5 min)",
            subtitle = "Java 21 + Gradle + SDK 36 + NDK r30"
        )
        Icon(Icons.Rounded.ArrowDownward, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                modifier = Modifier.weight(1f)
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.Android, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        Text("Track 1", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                    Text("build-apk.yml", style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFamily)
                    Text(
                        text = if (guideLanguage == GuideLanguage.ODIA) nfc("ଦୈନିକ ଟେଷ୍ଟ୍ APK") else "Daily test APK",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = PlayEmerald.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, PlayEmerald.copy(alpha = 0.45f)),
                modifier = Modifier.weight(1f)
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.FolderZip, contentDescription = null, tint = PlayEmerald, modifier = Modifier.size(16.dp))
                        Text("Track 2", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = PlayEmerald)
                    }
                    Text("build-playstore-aab.yml", style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFamily, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = if (guideLanguage == GuideLanguage.ODIA) nfc("ସାଇନ୍‌ଡ୍ Play Store .aab") else "Signed Play Store .aab",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun FlowNodeCard(icon: ImageVector, title: String, subtitle: String) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Column {
                Text(title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SixStepBeginnerGuide(guideLanguage: GuideLanguage) {
    val steps = remember {
        listOf(
            Triple(
                "1. Import Project & Pin",
                "ପ୍ରୋଜେକ୍ଟ .zip ଇମ୍ପୋର୍ଟ କରି My Projects ରେ ପିନ୍ କରନ୍ତୁ (Divya Drishti Panchang, DraftRig 3D, FrameCraft 2D)।",
                "Import your .zip into My Projects and pin each app cleanly."
            ),
            Triple(
                "2. GitHub Sync (Private Repo)",
                "GitHub Sync ଖୋଲି Private Repo ସହ ଯୋଡ଼ି ପ୍ରଥମ Push କରନ୍ତୁ।",
                "Connect a private GitHub repository and push your project."
            ),
            Triple(
                "3. Daily Test APK",
                "Auto APK (build-apk.yml) ଚଲାଇ Offline Builds Vault ରୁ ଫୋନ୍‌ରେ ଇନ୍‌ଷ୍ଟଲ୍ କରି ଟେଷ୍ଟ୍ କରନ୍ତୁ।",
                "Run build-apk.yml and install your test APK from Offline Builds Vault."
            ),
            Triple(
                "4. One-Time Upload Keystore & Auto-Sign",
                "Play Store Auto-Sign ରେ ଥରେ Upload Keystore (.p12) ତିଆରି କରି Google Drive ରେ ବ୍ୟାକଅପ୍ ରଖନ୍ତୁ।",
                "Generate your Upload Keystore once in Auto-Sign and back it up offline to Google Drive."
            ),
            Triple(
                "5. Build Signed Release .aab",
                "Play Store AAB (build-playstore-aab.yml) ଚଲାଇ Signed .aab ତିଆରି କରନ୍ତୁ ଓ Vault ରେ Check AAB କରନ୍ତୁ।",
                "Trigger build-playstore-aab.yml and verify 5/5 PASS in Offline Builds Vault."
            ),
            Triple(
                "6. Play Console Internal Testing -> Production",
                "ପ୍ରଥମେ Internal Testing ରେ ଅପଲୋଡ୍ କରି ଫୋନ୍‌ରେ ଯାଞ୍ଚ କରନ୍ତୁ, ତାପରେ Production ରେ ପବ୍ଲିସ୍ କରନ୍ତୁ।",
                "Upload to Internal Testing first, verify on device, then promote to Production."
            )
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        steps.forEachIndexed { idx, (title, odia, en) ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(24.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = (idx + 1).toString(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                    Text(
                        text = when (guideLanguage) {
                            GuideLanguage.ODIA -> nfc(odia)
                            GuideLanguage.ENGLISH -> en
                            GuideLanguage.BILINGUAL -> "${nfc(odia)}\n$en"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun PrePublishChecklistSection(guideLanguage: GuideLanguage) {
    val apps = remember {
        listOf(
            "Divya Drishti Panchang" to "com.yourname.divyadrishti",
            "DraftRig 3D" to "com.yourname.draftrig3d",
            "FrameCraft 2D" to "com.yourname.framecraft2d"
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        apps.forEach { (appName, sampleId) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(appName, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    Text(sampleId, style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFamily, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
            }
        }
        val items = listOf(
            "App Icon: 512 x 512 PNG (transparent safe zone)",
            "Feature Graphic: 1024 x 500 PNG/JPG",
            "Phone Screenshots: 2 to 4 clear screens",
            "Data Safety form & Privacy Policy HTTPS URL",
            "Test in Internal Testing before Production"
        )
        items.forEach { line ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = PlayEmerald, modifier = Modifier.size(14.dp))
                Text(line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ThreeGoldenRulesSection(guideLanguage: GuideLanguage) {
    val rules = remember {
        listOf(
            Triple(
                "1. Keystore Backup = App's Life",
                "Upload Keystore ହଜିଲେ ଆପ୍ ଅପଡେଟ୍ କରିହେବ ନାହିଁ। ସବୁବେଳେ Google Drive ରେ ସୁରକ୍ଷିତ ବ୍ୟାକଅପ୍ ରଖନ୍ତୁ।",
                "Without your upload keystore backup, future updates become difficult. Keep a safe backup offline."
            ),
            Triple(
                "2. Always Bump versionCode +1",
                "ପ୍ରତି Play Store ଅପଲୋଡ୍ ପୂର୍ବରୁ versionCode +1 ବଢ଼ାନ୍ତୁ।",
                "Increment versionCode by +1 before every single Play Console upload."
            ),
            Triple(
                "3. Zero Secrets in Repository",
                "ପାସୱାର୍ଡ, Keystore କିମ୍ବା ଟୋକେନ୍ କେବେ ବି GitHub repo ଭିତରେ ରଖନ୍ତୁ ନାହିଁ — କେବଳ GitHub Secrets ବ୍ୟବହାର କରନ୍ତୁ।",
                "Never commit passwords, tokens, or .jks/.p12 files to git. Use GitHub Secrets only."
            )
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rules.forEach { (title, odia, en) ->
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(Icons.Rounded.Key, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        Text(
                            text = if (guideLanguage == GuideLanguage.ODIA) nfc(odia) else en,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TroubleshootingMatrixSection(guideLanguage: GuideLanguage) {
    val entries = remember {
        listOf(
            "Version code already used" to "Increase versionCode by +1 in app/build.gradle.kts and rebuild.",
            "Package name already exists" to "Choose a unique applicationId (reverse-domain) before first publish.",
            "Signed with wrong key" to "Use your original Upload Keystore (.p12/.jks) backup or request Play key reset.",
            "16 KB alignment error" to "Rebuild with NDK r28+/r30 and -Wl,-z,max-page-size=16384.",
            "Play Protect warning on APK" to "Normal for sideloaded debug APKs; clean after Play Store review."
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        entries.forEach { (error, fix) ->
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(error, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                    Text(fix, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

private fun nfc(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFC)
