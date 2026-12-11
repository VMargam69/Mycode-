package com.example.patchforge.release

data class GradleReleaseInfo(
    val gradleFilePath: String,
    val applicationId: String?,
    val versionCode: Int?,
    val versionName: String?,
    val minSdk: Int?,
    val targetSdk: Int?,
    val hasReleaseSigningConfig: Boolean
)

enum class GuardrailSeverity {
    WARNING,
    ERROR,
    OK
}

data class ReleaseGuardrailCheck(
    val id: String,
    val title: String,
    val detail: String,
    val severity: GuardrailSeverity
)

data class VersionBumpPreview(
    val gradleFilePath: String,
    val oldVersionCode: Int,
    val newVersionCode: Int,
    val oldVersionName: String,
    val newVersionName: String,
    val originalContent: String,
    val updatedContent: String,
    val changedLinesPreview: List<Pair<String, String>>
)

/**
 * Parses and safely bumps version fields inside `app/build.gradle.kts` or `app/build.gradle`,
 * and runs Play Store pre-release guardrail checks.
 */
object GradleReleaseHelper {

    private val APP_ID_REGEX = Regex("""applicationId\s*=?\s*["']([^"']+)["']""")
    private val VERSION_CODE_REGEX = Regex("""(versionCode\s*=?\s*)(\d+)""")
    private val VERSION_NAME_REGEX = Regex("""(versionName\s*=?\s*["'])([^"']+)(["'])""")
    private val MIN_SDK_REGEX = Regex("""minSdk(?:Version)?\s*=?\s*(?:release\()?\s*(\d+)""")
    private val TARGET_SDK_REGEX = Regex("""targetSdk(?:Version)?\s*=?\s*(?:release\()?\s*(\d+)""")
    private val SIGNING_CONFIGS_REGEX = Regex("""signingConfigs\s*\{""")
    private val RELEASE_SIGNING_REF_REGEX = Regex("""signingConfig\s*=?\s*signingConfigs\.(?:getByName\(["']release["']\)|release)""")

    fun findAppGradlePath(relativePaths: List<String>): String? {
        return relativePaths.firstOrNull { it.equals("app/build.gradle.kts", ignoreCase = true) }
            ?: relativePaths.firstOrNull { it.equals("app/build.gradle", ignoreCase = true) }
            ?: relativePaths.firstOrNull { it.endsWith("/build.gradle.kts") && !it.startsWith("buildSrc") }
            ?: relativePaths.firstOrNull { it.endsWith("/build.gradle") }
    }

    fun parse(gradleFilePath: String, content: String): GradleReleaseInfo {
        val appId = APP_ID_REGEX.find(content)?.groupValues?.getOrNull(1)
        val versionCode = VERSION_CODE_REGEX.find(content)?.groupValues?.getOrNull(2)?.toIntOrNull()
        val versionName = VERSION_NAME_REGEX.find(content)?.groupValues?.getOrNull(2)
        val minSdk = MIN_SDK_REGEX.find(content)?.groupValues?.getOrNull(1)?.toIntOrNull()
        val targetSdk = TARGET_SDK_REGEX.find(content)?.groupValues?.getOrNull(1)?.toIntOrNull()
        val hasSigning = SIGNING_CONFIGS_REGEX.containsMatchIn(content) &&
            (RELEASE_SIGNING_REF_REGEX.containsMatchIn(content) || content.contains("storeFile"))

        return GradleReleaseInfo(
            gradleFilePath = gradleFilePath,
            applicationId = appId,
            versionCode = versionCode,
            versionName = versionName,
            minSdk = minSdk,
            targetSdk = targetSdk,
            hasReleaseSigningConfig = hasSigning
        )
    }

    fun suggestNextVersionName(current: String?): String {
        if (current.isNullOrBlank()) return "1.0.1"
        val parts = current.split(".")
        val lastNum = parts.lastOrNull()?.toIntOrNull()
        return if (lastNum != null) {
            (parts.dropLast(1) + (lastNum + 1).toString()).joinToString(".")
        } else {
            "$current.1"
        }
    }

    /**
     * Produces a surgical preview diff for bumping `versionCode` and `versionName` without modifying unrelated lines.
     */
    fun buildVersionBumpPreview(
        gradleFilePath: String,
        content: String,
        newVersionCode: Int,
        newVersionName: String
    ): VersionBumpPreview? {
        val codeMatch = VERSION_CODE_REGEX.find(content) ?: return null
        val nameMatch = VERSION_NAME_REGEX.find(content) ?: return null

        val oldCode = codeMatch.groupValues[2].toIntOrNull() ?: return null
        val oldName = nameMatch.groupValues[2]

        var updated = content.replaceRange(
            codeMatch.range,
            "${codeMatch.groupValues[1]}$newVersionCode"
        )
        val refreshedNameMatch = VERSION_NAME_REGEX.find(updated) ?: return null
        updated = updated.replaceRange(
            refreshedNameMatch.range,
            "${refreshedNameMatch.groupValues[1]}$newVersionName${refreshedNameMatch.groupValues[3]}"
        )

        val oldLines = content.split('\n')
        val newLines = updated.split('\n')
        val diffPairs = ArrayList<Pair<String, String>>()
        val count = maxOf(oldLines.size, newLines.size)
        for (i in 0 until count) {
            val a = oldLines.getOrElse(i) { "" }
            val b = newLines.getOrElse(i) { "" }
            if (a != b) {
                diffPairs.add(a to b)
            }
        }

        return VersionBumpPreview(
            gradleFilePath = gradleFilePath,
            oldVersionCode = oldCode,
            newVersionCode = newVersionCode,
            oldVersionName = oldName,
            newVersionName = newVersionName,
            originalContent = content,
            updatedContent = updated,
            changedLinesPreview = diffPairs
        )
    }

    /**
     * Evaluates Play Store pre-release guardrails:
     * 1. targetSdk >= 36
     * 2. applicationId unchanged since initial workspace import
     * 3. release signingConfig present
     */
    fun evaluateGuardrails(
        info: GradleReleaseInfo,
        initialApplicationId: String?,
        hasLocalKeystoreConfigured: Boolean = false
    ): List<ReleaseGuardrailCheck> {
        val checks = ArrayList<ReleaseGuardrailCheck>()

        val target = info.targetSdk
        when {
            target == null -> checks.add(
                ReleaseGuardrailCheck(
                    id = "target_sdk",
                    title = "targetSdk Missing",
                    detail = "Could not detect targetSdk in ${info.gradleFilePath}. Play Store requires targetSdk 36.",
                    severity = GuardrailSeverity.ERROR
                )
            )
            target < 36 -> checks.add(
                ReleaseGuardrailCheck(
                    id = "target_sdk",
                    title = "targetSdk < 36 ($target)",
                    detail = "Google Play requires targetSdk 36 for new/updated releases. Update targetSdk from $target to 36.",
                    severity = GuardrailSeverity.WARNING
                )
            )
            else -> checks.add(
                ReleaseGuardrailCheck(
                    id = "target_sdk",
                    title = "targetSdk $target Compliant",
                    detail = "Meets Android 16 / Google Play target API requirement.",
                    severity = GuardrailSeverity.OK
                )
            )
        }

        val currentAppId = info.applicationId
        when {
            currentAppId.isNullOrBlank() -> checks.add(
                ReleaseGuardrailCheck(
                    id = "app_id",
                    title = "applicationId Missing",
                    detail = "No applicationId detected in ${info.gradleFilePath}.",
                    severity = GuardrailSeverity.ERROR
                )
            )
            !initialApplicationId.isNullOrBlank() && currentAppId != initialApplicationId -> checks.add(
                ReleaseGuardrailCheck(
                    id = "app_id",
                    title = "applicationId Changed!",
                    detail = "Changed from '$initialApplicationId' to '$currentAppId'. Changing applicationId breaks Play Store upgrades.",
                    severity = GuardrailSeverity.ERROR
                )
            )
            else -> checks.add(
                ReleaseGuardrailCheck(
                    id = "app_id",
                    title = "applicationId Verified",
                    detail = currentAppId,
                    severity = GuardrailSeverity.OK
                )
            )
        }

        if (info.hasReleaseSigningConfig || hasLocalKeystoreConfigured) {
            checks.add(
                ReleaseGuardrailCheck(
                    id = "signing",
                    title = "Release Signing Ready",
                    detail = if (info.hasReleaseSigningConfig) {
                        "Release signingConfig detected in Gradle build file."
                    } else {
                        "Local keystore metadata saved in app-private storage for Stage 4 signing."
                    },
                    severity = GuardrailSeverity.OK
                )
            )
        } else {
            checks.add(
                ReleaseGuardrailCheck(
                    id = "signing",
                    title = "Release Signing Config Missing",
                    detail = "No release signingConfig found in Gradle and no local .jks/.keystore imported yet.",
                    severity = GuardrailSeverity.WARNING
                )
            )
        }

        return checks
    }
}
