package com.example.patchforge.autopilot

import androidx.compose.runtime.Immutable
import com.example.patchforge.github.DefaultBuildMode
import com.example.patchforge.plugin.local.ElfAlignmentChecker
import com.example.patchforge.plugin.local.ElfAlignmentReport
import com.example.patchforge.release.GradleReleaseHelper
import com.example.patchforge.workspace.ZipWorkspaceManager
import java.io.File

enum class AuditSeverity {
    PASS,
    WARN,
    FAIL
}

@Immutable
data class PlayStoreAuditItem(
    val id: String,
    val title: String,
    val detail: String,
    val severity: AuditSeverity
)

@Immutable
data class PlayStoreAuditReport(
    val items: List<PlayStoreAuditItem> = emptyList(),
    val gradleFilePath: String? = null,
    val currentVersionCode: Int? = null,
    val currentVersionName: String? = null,
    val targetSdk: Int? = null
) {
    val passCount: Int get() = items.count { it.severity == AuditSeverity.PASS }
    val warnCount: Int get() = items.count { it.severity == AuditSeverity.WARN }
    val failCount: Int get() = items.count { it.severity == AuditSeverity.FAIL }
    val isPlayStoreReady: Boolean get() = items.isNotEmpty() && failCount == 0
}

enum class AutopilotPipelineType(
    val title: String,
    val shortTitle: String,
    val description: String
) {
    IMPORT_AND_AUDIT(
        title = "1-Click Import & Play Store Audit",
        shortTitle = "Import & Audit",
        description = "Import from GitHub or ZIP and run a 6-Point Google Play Store compliance check."
    ),
    AI_PATCH(
        title = "1-Click AI Patch",
        shortTitle = "AI Patch",
        description = "Paste Gemini/AI output, auto-heal mismatches, and apply atomically with 1-tap Undo."
    ),
    TEST_APK(
        title = "1-Click Test APK (Build + Install)",
        shortTitle = "Test APK",
        description = "Auto-pick Local or GitHub CI builder, compile debug APK, and trigger Install & Run."
    ),
    PLAY_STORE_AAB(
        title = "1-Click Play Store Release (.aab)",
        shortTitle = "Play Store .aab",
        description = "Run 6-Point audit, bump versionCode + 1, build signed .aab, verify 16 KB ELF, and export."
    )
}

enum class AutopilotStepStatus {
    PENDING,
    RUNNING,
    DONE,
    WARNING,
    FAILED
}

@Immutable
data class AutopilotStepItem(
    val index: Int,
    val label: String,
    val detail: String = "",
    val status: AutopilotStepStatus = AutopilotStepStatus.PENDING
)

@Immutable
data class BuilderSelectionDecision(
    val selectedMode: DefaultBuildMode,
    val canProceed: Boolean,
    val reason: String
)

@Immutable
data class AutopilotRunState(
    val activePipeline: AutopilotPipelineType? = null,
    val steps: List<AutopilotStepItem> = emptyList(),
    val isRunning: Boolean = false,
    val summaryMessage: String? = null,
    val errorSummary: String? = null,
    val auditReport: PlayStoreAuditReport? = null,
    val elfReport: ElfAlignmentReport? = null,
    val readyArtifactPath: String? = null,
    val awaitingReleaseBumpConfirm: Boolean = false
)

/**
 * Pure-Kotlin 1-Click Autopilot Orchestrator & 6-Point Google Play Store Pre-Flight Auditor.
 * Designed so every critical decision (6-point audit, builder selection, 16 KB ELF verification,
 * and versionCode bump planning) is deterministic and 100% JVM unit-testable.
 */
object AutopilotOrchestrator {

    private val ABI_FILTER_REGEX = Regex("""abiFilters(?:\s*\+?=|\s*\(|\s+)(.*)""")
    private val MAX_PAGE_SIZE_16KB_REGEX = Regex("""max-page-size\s*=\s*16384""")

    /**
     * Runs the 6-Point Google Play Store Compliance Audit against [workspaceRoot]:
     * 1. `targetSdk >= 36`
     * 2. 64-bit `arm64-v8a` ABI support
     * 3. 16 KB ELF page alignment linker flag (`-Wl,-z,max-page-size=16384`) when native C/C++ exists
     * 4. `applicationId` present and valid (and unchanged if [initialApplicationId] provided)
     * 5. `versionCode` valid positive integer
     * 6. Release Signing config or local Keystore configured
     */
    fun runSixPointPlayStoreAudit(
        workspaceRoot: File,
        allRelativePaths: List<String>,
        hasLocalKeystoreConfigured: Boolean,
        initialApplicationId: String? = null
    ): PlayStoreAuditReport {
        val gradlePath = GradleReleaseHelper.findAppGradlePath(allRelativePaths)
        if (gradlePath == null) {
            return PlayStoreAuditReport(
                items = listOf(
                    PlayStoreAuditItem(
                        id = "gradle_missing",
                        title = "App Gradle Script Missing",
                        detail = "Could not locate app/build.gradle.kts or app/build.gradle in this workspace.",
                        severity = AuditSeverity.FAIL
                    )
                )
            )
        }

        val gradleContent = runCatching {
            ZipWorkspaceManager.readFileUtf8(workspaceRoot, gradlePath)
        }.getOrDefault("")
        val info = GradleReleaseHelper.parse(gradlePath, gradleContent)
        val checks = ArrayList<PlayStoreAuditItem>(6)

        // Point 1: targetSdk >= 36
        val target = info.targetSdk
        checks.add(
            when {
                target == null -> PlayStoreAuditItem(
                    id = "target_sdk",
                    title = "1. Target SDK (Play Requirement)",
                    detail = "targetSdk missing in $gradlePath. Google Play requires targetSdk 36+.",
                    severity = AuditSeverity.FAIL
                )
                target < 36 -> PlayStoreAuditItem(
                    id = "target_sdk",
                    title = "1. Target SDK ($target < 36)",
                    detail = "targetSdk is $target. Upgrade to targetSdk = 36 before uploading to Google Play.",
                    severity = AuditSeverity.FAIL
                )
                else -> PlayStoreAuditItem(
                    id = "target_sdk",
                    title = "1. Target SDK ($target)",
                    detail = "Meets Google Play API 36+ targetSdk policy.",
                    severity = AuditSeverity.PASS
                )
            }
        )

        // Point 2: 64-bit arm64-v8a ABI support
        val abiMatch = ABI_FILTER_REGEX.find(gradleContent)
        val hasArm64 = when {
            abiMatch == null -> true // No restrictive abiFilters => all ABIs including arm64-v8a built by default
            gradleContent.contains("arm64-v8a") -> true
            else -> false
        }
        checks.add(
            if (hasArm64) {
                PlayStoreAuditItem(
                    id = "abi_arm64",
                    title = "2. 64-bit ABI (arm64-v8a)",
                    detail = if (abiMatch != null) "arm64-v8a explicitly enabled in ndk.abiFilters."
                    else "Default full ABI set enabled (includes arm64-v8a).",
                    severity = AuditSeverity.PASS
                )
            } else {
                PlayStoreAuditItem(
                    id = "abi_arm64",
                    title = "2. 64-bit ABI Missing",
                    detail = "abiFilters detected without 'arm64-v8a'. Google Play requires 64-bit native binaries.",
                    severity = AuditSeverity.FAIL
                )
            }
        )

        // Point 3: 16 KB ELF Page Alignment check
        val cmakePaths = allRelativePaths.filter {
            it.endsWith("CMakeLists.txt", ignoreCase = true)
        }
        val hasNativeCpp = cmakePaths.isNotEmpty() || allRelativePaths.any {
            val l = it.lowercase()
            l.endsWith(".cpp") || l.endsWith(".cc") || l.endsWith(".c")
        }
        if (!hasNativeCpp) {
            checks.add(
                PlayStoreAuditItem(
                    id = "elf_16kb",
                    title = "3. 16 KB ELF Page Alignment",
                    detail = "No native C/C++ sources detected (pure Kotlin/Java app is 16 KB compliant).",
                    severity = AuditSeverity.PASS
                )
            )
        } else {
            val cmakeContents = cmakePaths.joinToString("\n") { p ->
                runCatching { ZipWorkspaceManager.readFileUtf8(workspaceRoot, p) }.getOrDefault("")
            }
            val has16KbFlag = MAX_PAGE_SIZE_16KB_REGEX.containsMatchIn(cmakeContents) ||
                MAX_PAGE_SIZE_16KB_REGEX.containsMatchIn(gradleContent)
            checks.add(
                if (has16KbFlag) {
                    PlayStoreAuditItem(
                        id = "elf_16kb",
                        title = "3. 16 KB ELF Alignment Flag",
                        detail = "Found -Wl,-z,max-page-size=16384 in native build config.",
                        severity = AuditSeverity.PASS
                    )
                } else {
                    PlayStoreAuditItem(
                        id = "elf_16kb",
                        title = "3. 16 KB ELF Alignment Missing",
                        detail = "Native C/C++ files found without '-Wl,-z,max-page-size=16384' linker flag.",
                        severity = AuditSeverity.FAIL
                    )
                }
            )
        }

        // Point 4: applicationId present & consistent
        val appId = info.applicationId
        checks.add(
            when {
                appId.isNullOrBlank() -> PlayStoreAuditItem(
                    id = "application_id",
                    title = "4. Application ID Missing",
                    detail = "No applicationId declared in $gradlePath.",
                    severity = AuditSeverity.FAIL
                )
                !initialApplicationId.isNullOrBlank() && initialApplicationId != appId -> PlayStoreAuditItem(
                    id = "application_id",
                    title = "4. Application ID Changed",
                    detail = "Changed from '$initialApplicationId' to '$appId'. Play Store rejects updates with a new ID.",
                    severity = AuditSeverity.WARN
                )
                !appId.contains('.') -> PlayStoreAuditItem(
                    id = "application_id",
                    title = "4. Application ID Format",
                    detail = "applicationId '$appId' should use reverse-domain format (e.g., com.company.app).",
                    severity = AuditSeverity.WARN
                )
                else -> PlayStoreAuditItem(
                    id = "application_id",
                    title = "4. Application ID ($appId)",
                    detail = "Valid Play Store package identifier detected.",
                    severity = AuditSeverity.PASS
                )
            }
        )

        // Point 5: versionCode valid
        val verCode = info.versionCode
        checks.add(
            if (verCode != null && verCode >= 1) {
                PlayStoreAuditItem(
                    id = "version_code",
                    title = "5. Version Code ($verCode • v${info.versionName ?: "?"})",
                    detail = "Ready to auto-bump to versionCode ${verCode + 1} for your next Play upload.",
                    severity = AuditSeverity.PASS
                )
            } else {
                PlayStoreAuditItem(
                    id = "version_code",
                    title = "5. Version Code Missing",
                    detail = "Could not detect a valid positive versionCode in $gradlePath.",
                    severity = AuditSeverity.FAIL
                )
            }
        )

        // Point 6: Release Signing config / Keystore check
        val hasSigning = info.hasReleaseSigningConfig || hasLocalKeystoreConfigured
        checks.add(
            if (hasSigning) {
                PlayStoreAuditItem(
                    id = "release_signing",
                    title = "6. Release Signing Ready",
                    detail = if (hasLocalKeystoreConfigured) "Local upload keystore configured in Release Helper."
                    else "Release signingConfig declared in $gradlePath.",
                    severity = AuditSeverity.PASS
                )
            } else {
                PlayStoreAuditItem(
                    id = "release_signing",
                    title = "6. Release Signing Not Set",
                    detail = "Configure an upload keystore in Release Helper or GitHub Secrets to sign release .aab.",
                    severity = AuditSeverity.WARN
                )
            }
        )

        return PlayStoreAuditReport(
            items = checks,
            gradleFilePath = gradlePath,
            currentVersionCode = info.versionCode,
            currentVersionName = info.versionName,
            targetSdk = info.targetSdk
        )
    }

    /**
     * Auto-picks the best builder for 1-Click Test APK / Release AAB:
     * - Respects explicit [manualOverride] when provided.
     * - Otherwise prefers Local Offline ARM64 if toolchains are installed, else falls back to GitHub Actions Cloud.
     */
    fun selectBestBuilder(
        isLocalArm64ToolchainReady: Boolean,
        isOnline: Boolean,
        hasGitHubConfigured: Boolean,
        manualOverride: DefaultBuildMode? = null
    ): BuilderSelectionDecision {
        if (manualOverride == DefaultBuildMode.LOCAL) {
            return BuilderSelectionDecision(
                selectedMode = DefaultBuildMode.LOCAL,
                canProceed = isLocalArm64ToolchainReady,
                reason = if (isLocalArm64ToolchainReady) {
                    "Manual Override: Local Offline ARM64 Builder ready."
                } else {
                    "Manual Override selected Local Offline, but ARM64 JDK/SDK toolchains are not installed yet."
                }
            )
        }
        if (manualOverride == DefaultBuildMode.GITHUB) {
            val ok = isOnline && hasGitHubConfigured
            return BuilderSelectionDecision(
                selectedMode = DefaultBuildMode.GITHUB,
                canProceed = ok,
                reason = when {
                    !isOnline -> "Manual Override selected GitHub Cloud, but device is currently offline."
                    !hasGitHubConfigured -> "Manual Override selected GitHub Cloud — add your GitHub PAT in Plugins & Toolchains."
                    else -> "Manual Override: GitHub Actions Cloud CI ready."
                }
            )
        }

        // Automatic smart selection
        if (isLocalArm64ToolchainReady) {
            return BuilderSelectionDecision(
                selectedMode = DefaultBuildMode.LOCAL,
                canProceed = true,
                reason = "Auto-selected Local Offline ARM64 Builder (toolchains installed on device)."
            )
        }
        if (isOnline && hasGitHubConfigured) {
            return BuilderSelectionDecision(
                selectedMode = DefaultBuildMode.GITHUB,
                canProceed = true,
                reason = "Auto-selected GitHub Actions Cloud CI (no local ARM64 toolchain needed)."
            )
        }
        return BuilderSelectionDecision(
            selectedMode = if (isOnline) DefaultBuildMode.GITHUB else DefaultBuildMode.LOCAL,
            canProceed = false,
            reason = if (isOnline) {
                "Connect a GitHub PAT (recommended) or install ARM64 toolchains in Plugins to build."
            } else {
                "Device is offline and local ARM64 toolchains are not installed yet."
            }
        )
    }

    fun verifyArtifact16KbAlignment(artifactFile: File): ElfAlignmentReport {
        return ElfAlignmentChecker.inspectArchive(artifactFile)
    }

    fun buildInitialSteps(pipeline: AutopilotPipelineType): List<AutopilotStepItem> {
        val labels = when (pipeline) {
            AutopilotPipelineType.IMPORT_AND_AUDIT -> listOf(
                "Load / Verify Project Workspace",
                "Scan Gradle, NDK & Manifest Structure",
                "Run 6-Point Play Store Compliance Audit",
                "Generate Actionable Readiness Report"
            )
            AutopilotPipelineType.AI_PATCH -> listOf(
                "Parse Multi-File AI Response (6-Layer Parser)",
                "Run C++17 Diff & Auto-Heal Mismatches",
                "Verify Overlap Safety & Target Files",
                "Apply Atomically with 1-Tap Undo Backup"
            )
            AutopilotPipelineType.TEST_APK -> listOf(
                "Select Best Builder (Local ARM64 / GitHub CI)",
                "Compile app-debug.apk",
                "Verify & Extract Real .apk Artifact",
                "Launch 1-Tap Android Package Installer"
            )
            AutopilotPipelineType.PLAY_STORE_AAB -> listOf(
                "Run 6-Point Play Store Pre-Flight Audit",
                "Auto-Bump versionCode + 1 (Undoable)",
                "Build Signed app-release.aab (bundleRelease)",
                "Verify 16 KB ELF Alignment & Ready to Export"
            )
        }
        return labels.mapIndexed { idx, label ->
            AutopilotStepItem(index = idx + 1, label = label, status = AutopilotStepStatus.PENDING)
        }
    }
}
