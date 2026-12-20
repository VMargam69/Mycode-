package com.example.patchforge.github.ci

import com.example.patchforge.guide.GuideLanguage
import com.example.patchforge.plugin.local.ElfAlignmentChecker
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.text.Normalizer
import java.util.Locale
import java.util.zip.ZipInputStream

enum class PlayComplianceStatus {
    PASS,
    WARN,
    FAIL
}

enum class PlayComplianceRuleId {
    UPLOAD_KEYSTORE_SIGNING,
    TARGET_SDK_35_PLUS,
    ARM64_AND_16KB_ALIGNMENT,
    RELEASE_MODE_AND_VERSION_CODE,
    CLEAN_PERMISSIONS_AUDIT
}

data class PlayComplianceCheckItem(
    val ruleId: PlayComplianceRuleId,
    val status: PlayComplianceStatus,
    val titleEn: String,
    val titleOdia: String,
    val detailEn: String,
    val detailOdia: String,
    val fixAdviceEn: String,
    val fixAdviceOdia: String
) {
    fun resolveTitle(language: GuideLanguage): String = when (language) {
        GuideLanguage.ODIA -> titleOdia
        GuideLanguage.ENGLISH -> titleEn
        GuideLanguage.BILINGUAL -> titleEn
    }

    fun resolveDetail(language: GuideLanguage): String = when (language) {
        GuideLanguage.ODIA -> detailOdia
        GuideLanguage.ENGLISH -> detailEn
        GuideLanguage.BILINGUAL -> "$detailEn • $detailOdia"
    }

    fun resolveFixAdvice(language: GuideLanguage): String = when (language) {
        GuideLanguage.ODIA -> fixAdviceOdia
        GuideLanguage.ENGLISH -> fixAdviceEn
        GuideLanguage.BILINGUAL -> "$fixAdviceEn • $fixAdviceOdia"
    }
}

data class PlayStoreComplianceReport(
    val targetLabel: String,
    val applicationId: String?,
    val versionCode: Int?,
    val versionName: String?,
    val targetSdk: Int?,
    val isArchiveCheck: Boolean,
    val items: List<PlayComplianceCheckItem>
) {
    val passCount: Int get() = items.count { it.status == PlayComplianceStatus.PASS }
    val warnCount: Int get() = items.count { it.status == PlayComplianceStatus.WARN }
    val failCount: Int get() = items.count { it.status == PlayComplianceStatus.FAIL }

    val isPlayStoreReady: Boolean get() = failCount == 0

    fun summaryBadge(language: GuideLanguage): String = when {
        failCount == 0 && warnCount == 0 -> when (language) {
            GuideLanguage.ODIA -> "5/5 ପାସ୍ — Play Store ପାଇଁ ପ୍ରସ୍ତୁତ"
            else -> "5/5 Pass — Play Store Ready"
        }
        failCount == 0 -> when (language) {
            GuideLanguage.ODIA -> "$passCount ପାସ୍, $warnCount ସତର୍କତା — ଯାଞ୍ଚ କରି ଅପଲୋଡ୍ କରନ୍ତୁ"
            else -> "$passCount Pass, $warnCount Warn — Review Warnings"
        }
        else -> when (language) {
            GuideLanguage.ODIA -> "$failCount ଟି ତ୍ରୁଟି — ଅପଲୋଡ୍ ପୂର୍ବରୁ ଠିକ୍ କରନ୍ତୁ"
            else -> "$failCount Failed — Fix Before Upload"
        }
    }
}

/**
 * Stage 24 pure-Kotlin evaluator for the 5 mandatory Google Play Store AAB compliance rules.
 * Never reads or logs keystore passwords or secrets. All Odia strings are UTF-8 NFC with zero emojis.
 */
object PlayStoreAabComplianceChecker {

    private val SENSITIVE_PERMISSIONS: Map<String, Pair<String, String>> = mapOf(
        "android.permission.REQUEST_INSTALL_PACKAGES" to (
            "APK install permission requires special Play justification." to
                "APK ଇନ୍‌ଷ୍ଟଲ୍ ପରମିଶନ୍ ପାଇଁ Play Store ରୁ ବିଶେଷ ଅନୁମତି ଦରକାର।"
            ),
        "android.permission.MANAGE_EXTERNAL_STORAGE" to (
            "All-files access is restricted; use Android SAF / Photo Picker." to
                "ସବୁ ଫାଇଲ୍ ଆକ୍ସେସ୍ ସୀମିତ; Android SAF କିମ୍ବା Photo Picker ବ୍ୟବହାର କରନ୍ତୁ।"
            ),
        "android.permission.READ_CALL_LOG" to (
            "Call log access is restricted to default Phone/Call apps." to
                "କଲ୍ ଲଗ୍ ପରମିଶନ୍ କେବଳ ଡିଫଲ୍ଟ ଫୋନ୍ ଆପ୍ ପାଇଁ ଅନୁମୋଦିତ।"
            ),
        "android.permission.SEND_SMS" to (
            "SMS sending is restricted to default SMS/verified apps." to
                "SMS ପଠାଇବା ପରମିଶନ୍ Play Store ରେ ସୀମିତ।"
            ),
        "android.permission.MANAGE_DOCUMENTS" to (
            "MANAGE_DOCUMENTS can trigger Play Protect warnings; use SAF." to
                "MANAGE_DOCUMENTS ଦ୍ୱାରା Play Protect ସତର୍କତା ଆସେ; SAF ବ୍ୟବହାର କରନ୍ତୁ।"
            )
    )

    private val ARCHIVE_EXTS = setOf("aab", "apk")

    fun inspect(
        projectDir: File?,
        artifactFile: File? = null,
        hasKeystoreConfigured: Boolean = false,
        previousVersionCode: Int? = null
    ): PlayStoreComplianceReport {
        val gradleFile = findAppGradleFile(projectDir)
        val gradleText = gradleFile?.takeIf { it.isFile }?.runCatching { readText() }?.getOrNull().orEmpty()
        val manifestFile = projectDir?.let { File(it, "app/src/main/AndroidManifest.xml") }
        val manifestText = manifestFile?.takeIf { it.isFile }?.runCatching { readText() }?.getOrNull().orEmpty()
        val validArtifact = artifactFile?.takeIf { it.exists() && it.isFile && it.extension.lowercase(Locale.US) in ARCHIVE_EXTS }

        val targetSdk = extractTargetSdk(gradleText)
        val applicationId = extractApplicationId(gradleText)
        val versionCode = extractVersionCode(gradleText)
        val versionName = extractVersionName(gradleText)

        val signingItem = checkUploadKeystoreSigning(
            projectDir = projectDir,
            gradleText = gradleText,
            artifactFile = validArtifact,
            hasKeystoreConfigured = hasKeystoreConfigured
        )
        val targetSdkItem = checkTargetSdk(projectDir, gradleFile != null, targetSdk)
        val alignmentItem = checkArm64And16Kb(projectDir, gradleText, validArtifact)
        val releaseItem = checkReleaseModeAndVersion(
            hasGradle = gradleFile != null,
            gradleText = gradleText,
            applicationId = applicationId,
            versionCode = versionCode,
            versionName = versionName,
            previousVersionCode = previousVersionCode
        )
        val permissionsItem = checkCleanPermissions(manifestFile?.exists() == true, manifestText)

        val label = validArtifact?.name ?: projectDir?.name ?: "Project"

        return PlayStoreComplianceReport(
            targetLabel = label,
            applicationId = applicationId,
            versionCode = versionCode,
            versionName = versionName,
            targetSdk = targetSdk,
            isArchiveCheck = validArtifact != null,
            items = listOf(signingItem, targetSdkItem, alignmentItem, releaseItem, permissionsItem)
        )
    }

    private fun checkUploadKeystoreSigning(
        projectDir: File?,
        gradleText: String,
        artifactFile: File?,
        hasKeystoreConfigured: Boolean
    ): PlayComplianceCheckItem {
        val titleEn = "1. Upload Keystore Signing"
        val titleOdia = nfc("୧. ଅପଲୋଡ୍ Keystore ସାଇନିଂ")

        if (artifactFile != null && artifactFile.extension.equals("aab", ignoreCase = true)) {
            val sigInfo = inspectArchiveSignature(artifactFile)
            return when {
                !sigInfo.hasSignatureFiles -> PlayComplianceCheckItem(
                    ruleId = PlayComplianceRuleId.UPLOAD_KEYSTORE_SIGNING,
                    status = PlayComplianceStatus.FAIL,
                    titleEn = titleEn,
                    titleOdia = titleOdia,
                    detailEn = "This .aab has no META-INF signature (.RSA/.DSA/.EC/.SF). Play Console rejects unsigned bundles.",
                    detailOdia = nfc("ଏହି .aab ଫାଇଲ୍ ସାଇନ୍ ହୋଇନାହିଁ। Play Console ବିନା ସାଇନ୍‌ରେ ଏହାକୁ ଗ୍ରହଣ କରିବ ନାହିଁ।"),
                    fixAdviceEn = "Use GitHub Play Store Auto-Sign workflow or sign with your upload keystore (.p12/.jks).",
                    fixAdviceOdia = nfc("GitHub Auto-Sign କିମ୍ବା ନିଜ ଅପଲୋଡ୍ Keystore (.p12/.jks) ରେ ସାଇନ୍ କରନ୍ତୁ।")
                )
                sigInfo.looksLikeDebugKey -> PlayComplianceCheckItem(
                    ruleId = PlayComplianceRuleId.UPLOAD_KEYSTORE_SIGNING,
                    status = PlayComplianceStatus.FAIL,
                    titleEn = titleEn,
                    titleOdia = titleOdia,
                    detailEn = "This .aab appears to be signed with a debug certificate (${sigInfo.certFileNames.joinToString()}).",
                    detailOdia = nfc("ଏହି .aab ଫାଇଲ୍ debug key ରେ ସାଇନ୍ ହୋଇଛି। ଏହାକୁ Play Store ରେ ଅପଲୋଡ୍ କରିହେବ ନାହିଁ।"),
                    fixAdviceEn = "Generate a private Upload Keystore once, back it up on Google Drive, and re-build signed release .aab.",
                    fixAdviceOdia = nfc("ଥରେ ନୂଆ Upload Keystore ତିଆରି କରି Google Drive ରେ ବ୍ୟାକଅପ୍ ରଖନ୍ତୁ ଏବଂ Signed .aab ବିଲ୍ଡ କରନ୍ତୁ।")
                )
                else -> PlayComplianceCheckItem(
                    ruleId = PlayComplianceRuleId.UPLOAD_KEYSTORE_SIGNING,
                    status = PlayComplianceStatus.PASS,
                    titleEn = titleEn,
                    titleOdia = titleOdia,
                    detailEn = "Bundle signature present (${sigInfo.certFileNames.joinToString()}).",
                    detailOdia = nfc("ସାଇନିଂ ସାର୍ଟିଫିକେଟ୍ ମିଳିଛି (${sigInfo.certFileNames.joinToString()})।"),
                    fixAdviceEn = "Keep your upload keystore safely backed up for future updates.",
                    fixAdviceOdia = nfc("ଭବିଷ୍ୟତ ଅପଡେଟ୍ ପାଇଁ ଏହି Keystore କୁ ସୁରକ୍ଷିତ ବ୍ୟାକଅପ୍ ରଖନ୍ତୁ।")
                )
            }
        }

        val releaseBlock = extractReleaseBuildTypeBlock(gradleText)
        val releaseUsesDebug = releaseBlock != null && Regex("""signingConfig\s*=?\s*signingConfigs\.(?:getByName\(\s*"debug"\s*\)|debug\b)""")
            .containsMatchIn(releaseBlock)
        val hasKeystoreFileInProject = hasLocalKeystoreFile(projectDir)
        val hasReleaseSigningConfig = Regex("""signingConfigs\s*\{[\s\S]*?\bcreate\("release"\)|\bregister\("release"\)|\brelease\s*\{""")
            .containsMatchIn(gradleText)
        val hasCiSigningWorkflow = hasAutoSignWorkflow(projectDir)

        return when {
            releaseUsesDebug -> PlayComplianceCheckItem(
                ruleId = PlayComplianceRuleId.UPLOAD_KEYSTORE_SIGNING,
                status = PlayComplianceStatus.FAIL,
                titleEn = titleEn,
                titleOdia = titleOdia,
                detailEn = "Release buildType is configured to sign with debug.keystore.",
                detailOdia = nfc("Release buildType ଏବେ debug.keystore ବ୍ୟବହାର କରୁଛି।"),
                fixAdviceEn = "Configure a release signingConfig using your Upload Keystore or GitHub Actions Secrets.",
                fixAdviceOdia = nfc("debug.keystore ବଦଳାଇ Upload Keystore କିମ୍ବା GitHub Auto-Sign Secrets ସେଟ୍ କରନ୍ତୁ।")
            )
            hasKeystoreConfigured || hasKeystoreFileInProject || hasCiSigningWorkflow || hasReleaseSigningConfig -> PlayComplianceCheckItem(
                ruleId = PlayComplianceRuleId.UPLOAD_KEYSTORE_SIGNING,
                status = PlayComplianceStatus.PASS,
                titleEn = titleEn,
                titleOdia = titleOdia,
                detailEn = buildString {
                    val sources = mutableListOf<String>()
                    if (hasKeystoreConfigured) sources.add("IDE Upload Keystore")
                    if (hasKeystoreFileInProject) sources.add("project keystore")
                    if (hasCiSigningWorkflow) sources.add("GitHub Auto-Sign workflow")
                    if (hasReleaseSigningConfig) sources.add("release signingConfig")
                    append("Signing ready via ${sources.joinToString(", ")}.")
                },
                detailOdia = nfc("ଅପଲୋଡ୍ Keystore / Auto-Sign ସେଟଅପ୍ ଠିକ୍ ଅଛି।"),
                fixAdviceEn = "Never commit passwords or .jks/.p12 files to a public repo; keep an encrypted backup.",
                fixAdviceOdia = nfc("ପାସୱାର୍ଡ କିମ୍ବା Keystore ଫାଇଲ୍ କେବେ ବି GitHub repo ରେ ରଖନ୍ତୁ ନାହିଁ; Google Drive ରେ ବ୍ୟାକଅପ୍ ରଖନ୍ତୁ।")
            )
            else -> PlayComplianceCheckItem(
                ruleId = PlayComplianceRuleId.UPLOAD_KEYSTORE_SIGNING,
                status = PlayComplianceStatus.WARN,
                titleEn = titleEn,
                titleOdia = titleOdia,
                detailEn = "No upload keystore (.p12/.jks) or Play Store Auto-Sign workflow detected yet.",
                detailOdia = nfc("ଏପର୍ଯ୍ୟନ୍ତ କୌଣସି Upload Keystore (.p12/.jks) କିମ୍ବା Auto-Sign ସେଟଅପ୍ ମିଳିନାହିଁ।"),
                fixAdviceEn = "Open GitHub Sync > Play Store Auto-Sign to create a keystore and store secrets safely.",
                fixAdviceOdia = nfc("GitHub Sync > Play Store Auto-Sign ଖୋଲି Keystore ତିଆରି କରନ୍ତୁ ଓ Secrets ସେଟ୍ କରନ୍ତୁ।")
            )
        }
    }

    private fun checkTargetSdk(
        projectDir: File?,
        hasGradle: Boolean,
        targetSdk: Int?
    ): PlayComplianceCheckItem {
        val titleEn = "2. Target SDK Level (35+)"
        val titleOdia = nfc("୨. ଟାର୍ଗେଟ୍ SDK ଲେଭେଲ୍ (35+)")

        return when {
            !hasGradle -> PlayComplianceCheckItem(
                ruleId = PlayComplianceRuleId.TARGET_SDK_35_PLUS,
                status = PlayComplianceStatus.WARN,
                titleEn = titleEn,
                titleOdia = titleOdia,
                detailEn = "No app/build.gradle(.kts) found in workspace.",
                detailOdia = nfc("ଏହି ପ୍ରୋଜେକ୍ଟରେ app/build.gradle(.kts) ଫାଇଲ୍ ମିଳିନାହିଁ।"),
                fixAdviceEn = "Import a full Android Gradle project to verify targetSdk.",
                fixAdviceOdia = nfc("targetSdk ଯାଞ୍ଚ ପାଇଁ ସମ୍ପୂର୍ଣ୍ଣ Android Gradle ପ୍ରୋଜେକ୍ଟ ଖୋଲନ୍ତୁ।")
            )
            targetSdk == null -> PlayComplianceCheckItem(
                ruleId = PlayComplianceRuleId.TARGET_SDK_35_PLUS,
                status = PlayComplianceStatus.WARN,
                titleEn = titleEn,
                titleOdia = titleOdia,
                detailEn = "Could not detect numeric targetSdk (may be defined in libs.versions.toml or root script).",
                detailOdia = nfc("ସଠିକ୍ targetSdk ସଂଖ୍ୟା ମିଳିଲା ନାହିଁ (libs.versions.toml ରେ ଥାଇପାରେ)।"),
                fixAdviceEn = "Ensure targetSdk is set to 35 or 36 before publishing to Google Play.",
                fixAdviceOdia = nfc("Play Store ଅପଲୋଡ୍ ପୂର୍ବରୁ targetSdk କୁ 35 କିମ୍ବା 36 ରଖନ୍ତୁ।")
            )
            targetSdk < 35 -> PlayComplianceCheckItem(
                ruleId = PlayComplianceRuleId.TARGET_SDK_35_PLUS,
                status = PlayComplianceStatus.FAIL,
                titleEn = titleEn,
                titleOdia = titleOdia,
                detailEn = "targetSdk is $targetSdk, which is below Google Play's minimum requirement (35+).",
                detailOdia = nfc("targetSdk ହେଉଛି $targetSdk, ଯାହା Play Store ର ସର୍ବନିମ୍ନ ନିୟମ (35+) ଠାରୁ କମ୍।"),
                fixAdviceEn = "Upgrade compileSdk and targetSdk to 35 or 36 in app/build.gradle.kts.",
                fixAdviceOdia = nfc("app/build.gradle.kts ରେ compileSdk ଏବଂ targetSdk କୁ 35 କିମ୍ବା 36 କରନ୍ତୁ।")
            )
            else -> {
                val java17Workflows = findJava17WorkflowFiles(projectDir)
                if (java17Workflows.isNotEmpty()) {
                    PlayComplianceCheckItem(
                        ruleId = PlayComplianceRuleId.TARGET_SDK_35_PLUS,
                        status = PlayComplianceStatus.WARN,
                        titleEn = titleEn,
                        titleOdia = titleOdia,
                        detailEn = "GitHub Actions workflow uses Java 17 with targetSdk 35+. Update java-version to '21' to avoid Robolectric DefaultSdkProvider crashes.",
                        detailOdia = nfc("GitHub Actions workflow ରେ Java 17 ଅଛି, କିନ୍ତୁ targetSdk 35+ ପାଇଁ Robolectric ଟେଷ୍ଟ୍‌ରେ Java 21 ଦରକାର। workflow ରେ java-version: '21' କରନ୍ତୁ।"),
                        fixAdviceEn = "Set java-version: '21' in ${java17Workflows.joinToString(", ")}.",
                        fixAdviceOdia = nfc("${java17Workflows.joinToString(", ")} ରେ java-version: '21' ସେଟ୍ କରନ୍ତୁ।")
                    )
                } else {
                    PlayComplianceCheckItem(
                        ruleId = PlayComplianceRuleId.TARGET_SDK_35_PLUS,
                        status = PlayComplianceStatus.PASS,
                        titleEn = titleEn,
                        titleOdia = titleOdia,
                        detailEn = "targetSdk is $targetSdk (meets Google Play API 35+ policy).",
                        detailOdia = nfc("targetSdk ହେଉଛି $targetSdk (Google Play API 35+ ନିୟମ ପୂରଣ କରୁଛି)।"),
                        fixAdviceEn = "Keep targetSdk updated each year when Google Play announces new deadlines.",
                        fixAdviceOdia = nfc("ପ୍ରତି ବର୍ଷ Google Play ର ନୂଆ ନିୟମ ଅନୁସାରେ targetSdk ଅପଡେଟ୍ ରଖନ୍ତୁ।")
                    )
                }
            }
        }
    }

    private fun checkArm64And16Kb(
        projectDir: File?,
        gradleText: String,
        artifactFile: File?
    ): PlayComplianceCheckItem {
        val titleEn = "3. 64-bit arm64-v8a & 16 KB ELF Alignment"
        val titleOdia = nfc("୩. 64-bit arm64-v8a ଓ 16 KB ELF ଆଲାଇନ୍‌ମେଣ୍ଟ")

        if (artifactFile != null) {
            val report = ElfAlignmentChecker.inspectArchive(artifactFile)
            val hasArm64So = report.checkedLibraries.any { it.contains("arm64-v8a") }
            val hasOnly32BitSo = report.checkedLibraries.isNotEmpty() && !hasArm64So
            return when {
                report.checkedLibraries.isEmpty() -> PlayComplianceCheckItem(
                    ruleId = PlayComplianceRuleId.ARM64_AND_16KB_ALIGNMENT,
                    status = PlayComplianceStatus.PASS,
                    titleEn = titleEn,
                    titleOdia = titleOdia,
                    detailEn = "Pure Kotlin/Java archive (no native .so libraries) — automatically 16 KB safe.",
                    detailOdia = nfc("ଏଥିରେ କୌଣସି native .so ଫାଇଲ୍ ନାହିଁ — ଏହା ଆପେ 16 KB ସୁରକ୍ଷିତ।"),
                    fixAdviceEn = "No extra NDK configuration required.",
                    fixAdviceOdia = nfc("କୌଣସି ଅତିରିକ୍ତ NDK ସେଟିଂ ଦରକାର ନାହିଁ।")
                )
                !report.isCompliant16Kb -> PlayComplianceCheckItem(
                    ruleId = PlayComplianceRuleId.ARM64_AND_16KB_ALIGNMENT,
                    status = PlayComplianceStatus.FAIL,
                    titleEn = titleEn,
                    titleOdia = titleOdia,
                    detailEn = "${report.unalignedLibraries.size} native lib(s) fail 16 KB alignment: ${report.unalignedLibraries.take(3).joinToString()}.",
                    detailOdia = nfc("${report.unalignedLibraries.size} ଟି native ଲାଇବ୍ରେରୀ 16 KB ଆଲାଇନ୍‌ମେଣ୍ଟରେ ଫେଲ୍ ହୋଇଛି।"),
                    fixAdviceEn = "Rebuild with NDK r28+/r30 (Stage 23 ARM64 NDK r30 supports 16 KB natively) and linker flag -Wl,-z,max-page-size=16384.",
                    fixAdviceOdia = nfc("NDK r28+/r30 ଏବଂ -Wl,-z,max-page-size=16384 ଫ୍ଲାଗ୍ ସହ ପୁଣି ବିଲ୍ଡ କରନ୍ତୁ।")
                )
                hasOnly32BitSo -> PlayComplianceCheckItem(
                    ruleId = PlayComplianceRuleId.ARM64_AND_16KB_ALIGNMENT,
                    status = PlayComplianceStatus.FAIL,
                    titleEn = titleEn,
                    titleOdia = titleOdia,
                    detailEn = "Native .so libraries found, but arm64-v8a (64-bit) ABI is missing.",
                    detailOdia = nfc("native .so ଅଛି, କିନ୍ତୁ 64-bit arm64-v8a ଭର୍ସନ୍ ନାହିଁ।"),
                    fixAdviceEn = "Add \"arm64-v8a\" to ndk.abiFilters and rebuild.",
                    fixAdviceOdia = nfc("ndk.abiFilters ରେ arm64-v8a ଯୋଡ଼ି ପୁଣି ବିଲ୍ଡ କରନ୍ତୁ।")
                )
                else -> PlayComplianceCheckItem(
                    ruleId = PlayComplianceRuleId.ARM64_AND_16KB_ALIGNMENT,
                    status = PlayComplianceStatus.PASS,
                    titleEn = titleEn,
                    titleOdia = titleOdia,
                    detailEn = "All ${report.checkedLibraries.size} native lib(s) include arm64-v8a and pass 16 KB (0x4000) alignment.",
                    detailOdia = nfc("ସମସ୍ତ ${report.checkedLibraries.size} ଟି native .so ଫାଇଲ୍ arm64-v8a ଓ 16 KB (0x4000) ପାସ୍ କରିଛି।"),
                    fixAdviceEn = "Ready for Android 15/16 devices with 16 KB page sizes.",
                    fixAdviceOdia = nfc("Android 15/16 ର 16 KB ଡିଭାଇସ୍ ପାଇଁ ସମ୍ପୂର୍ଣ୍ଣ ପ୍ରସ୍ତୁତ।")
                )
            }
        }

        // Source-level inspection when no archive is provided
        val cmakeFiles = findCMakeFiles(projectDir)
        val hasAbiFilters = Regex("""abiFilters[\s\S]{0,120}?""").containsMatchIn(gradleText)
        val restrictsOutArm64 = hasAbiFilters && !gradleText.contains("arm64-v8a")
        if (restrictsOutArm64) {
            return PlayComplianceCheckItem(
                ruleId = PlayComplianceRuleId.ARM64_AND_16KB_ALIGNMENT,
                status = PlayComplianceStatus.FAIL,
                titleEn = titleEn,
                titleOdia = titleOdia,
                detailEn = "abiFilters is set without arm64-v8a.",
                detailOdia = nfc("abiFilters ରେ arm64-v8a ଯୋଡ଼ାଯାଇନାହିଁ।"),
                fixAdviceEn = "Add \"arm64-v8a\" to ndk.abiFilters in app/build.gradle.kts.",
                fixAdviceOdia = nfc("app/build.gradle.kts ର abiFilters ରେ \"arm64-v8a\" ଯୋଡ଼ନ୍ତୁ।")
            )
        }
        if (cmakeFiles.isNotEmpty()) {
            val cmakeCombined = cmakeFiles.joinToString("\n") { it.runCatching { readText() }.getOrDefault("") }
            val has16KbFlag = cmakeCombined.contains("max-page-size=16384") ||
                gradleText.contains("max-page-size=16384") ||
                gradleText.contains("ANDROID_SUPPORT_FLEXIBLE_PAGE_SIZES") ||
                cmakeCombined.contains("ANDROID_SUPPORT_FLEXIBLE_PAGE_SIZES")
            return if (has16KbFlag) {
                PlayComplianceCheckItem(
                    ruleId = PlayComplianceRuleId.ARM64_AND_16KB_ALIGNMENT,
                    status = PlayComplianceStatus.PASS,
                    titleEn = titleEn,
                    titleOdia = titleOdia,
                    detailEn = "C++ NDK project declares 16 KB page-size linker support (max-page-size=16384).",
                    detailOdia = nfc("C++ NDK ପ୍ରୋଜେକ୍ଟରେ 16 KB page-size (max-page-size=16384) ସପୋର୍ଟ ଅଛି।"),
                    fixAdviceEn = "Run a final archive check on the built .aab inside Builds Vault.",
                    fixAdviceOdia = nfc("ବିଲ୍ଡ ପରେ Builds Vault ରେ .aab ଫାଇଲ୍‌କୁ ଶେଷଥର ଯାଞ୍ଚ କରନ୍ତୁ।")
                )
            } else {
                PlayComplianceCheckItem(
                    ruleId = PlayComplianceRuleId.ARM64_AND_16KB_ALIGNMENT,
                    status = PlayComplianceStatus.WARN,
                    titleEn = titleEn,
                    titleOdia = titleOdia,
                    detailEn = "C++ NDK project detected without explicit 16 KB linker flag (-Wl,-z,max-page-size=16384).",
                    detailOdia = nfc("C++ NDK ପ୍ରୋଜେକ୍ଟରେ 16 KB linker flag (-Wl,-z,max-page-size=16384) ମିଳିଲା ନାହିଁ।"),
                    fixAdviceEn = "Add -Wl,-z,max-page-size=16384 in CMakeLists.txt or build with NDK r28+/r30 (Stage 23 supports 16 KB natively).",
                    fixAdviceOdia = nfc("CMakeLists.txt ରେ -Wl,-z,max-page-size=16384 ଯୋଡ଼ନ୍ତୁ କିମ୍ବା NDK r28+/r30 ରେ ବିଲ୍ଡ କରନ୍ତୁ।")
                )
            }
        }

        return PlayComplianceCheckItem(
            ruleId = PlayComplianceRuleId.ARM64_AND_16KB_ALIGNMENT,
            status = PlayComplianceStatus.PASS,
            titleEn = titleEn,
            titleOdia = titleOdia,
            detailEn = "No custom C++ NDK sources found; verify built .aab if using native dependencies.",
            detailOdia = nfc("କୌଣସି C++ NDK ଫାଇଲ୍ ନାହିଁ; native ଲାଇବ୍ରେରୀ ଥିଲେ .aab କୁ Vault ରେ ଯାଞ୍ଚ କରନ୍ତୁ।"),
            fixAdviceEn = "Always run Check AAB inside Offline Builds Vault before uploading.",
            fixAdviceOdia = nfc("ଅପଲୋଡ୍ ପୂର୍ବରୁ Offline Builds Vault ରେ Check AAB କରନ୍ତୁ।")
        )
    }

    private fun checkReleaseModeAndVersion(
        hasGradle: Boolean,
        gradleText: String,
        applicationId: String?,
        versionCode: Int?,
        versionName: String?,
        previousVersionCode: Int?
    ): PlayComplianceCheckItem {
        val titleEn = "4. Release Mode & versionCode (+1)"
        val titleOdia = nfc("୪. Release Mode ଓ versionCode (+1)")

        if (!hasGradle) {
            return PlayComplianceCheckItem(
                ruleId = PlayComplianceRuleId.RELEASE_MODE_AND_VERSION_CODE,
                status = PlayComplianceStatus.WARN,
                titleEn = titleEn,
                titleOdia = titleOdia,
                detailEn = "No app/build.gradle(.kts) found to inspect debuggable or versionCode.",
                detailOdia = nfc("debuggable ଓ versionCode ଦେଖିବା ପାଇଁ app/build.gradle(.kts) ମିଳିନାହିଁ।"),
                fixAdviceEn = "Open an Android project and bump versionCode +1 for every upload.",
                fixAdviceOdia = nfc("ପ୍ରତି Play Store ଅପଡେଟ୍ ପୂର୍ବରୁ versionCode +1 ବଢ଼ାନ୍ତୁ।")
            )
        }

        val releaseBlock = extractReleaseBuildTypeBlock(gradleText)
        val releaseDebuggable = releaseBlock != null && Regex(
            """\b(?:isDebuggable|debuggable)\s*(?:=|\s)\s*true\b"""
        ).containsMatchIn(releaseBlock)

        val metaSummary = buildString {
            if (!applicationId.isNullOrBlank()) append("ID: $applicationId")
            if (versionCode != null) {
                if (isNotEmpty()) append(" • ")
                append("code: $versionCode")
            }
            if (!versionName.isNullOrBlank()) {
                if (isNotEmpty()) append(" • ")
                append("name: $versionName")
            }
        }.ifBlank { "No metadata extracted" }

        return when {
            releaseDebuggable -> PlayComplianceCheckItem(
                ruleId = PlayComplianceRuleId.RELEASE_MODE_AND_VERSION_CODE,
                status = PlayComplianceStatus.FAIL,
                titleEn = titleEn,
                titleOdia = titleOdia,
                detailEn = "Release buildType has debuggable = true ($metaSummary).",
                detailOdia = nfc("Release buildType ରେ debuggable = true ଅଛି ($metaSummary)।"),
                fixAdviceEn = "Set isDebuggable = false (or remove it) in buildTypes.release.",
                fixAdviceOdia = nfc("buildTypes.release ରେ isDebuggable = false କରନ୍ତୁ।")
            )
            previousVersionCode != null && versionCode != null && versionCode <= previousVersionCode -> PlayComplianceCheckItem(
                ruleId = PlayComplianceRuleId.RELEASE_MODE_AND_VERSION_CODE,
                status = PlayComplianceStatus.FAIL,
                titleEn = titleEn,
                titleOdia = titleOdia,
                detailEn = "versionCode ($versionCode) must be greater than previous upload ($previousVersionCode).",
                detailOdia = nfc("versionCode ($versionCode) ପୂର୍ବ ଭର୍ସନ୍ ($previousVersionCode) ଠାରୁ ବଡ଼ ହେବା ଦରକାର।"),
                fixAdviceEn = "Bump versionCode to ${previousVersionCode + 1} in app/build.gradle.kts.",
                fixAdviceOdia = nfc("app/build.gradle.kts ରେ versionCode କୁ ${previousVersionCode + 1} କରନ୍ତୁ।")
            )
            versionCode == null || applicationId.isNullOrBlank() -> PlayComplianceCheckItem(
                ruleId = PlayComplianceRuleId.RELEASE_MODE_AND_VERSION_CODE,
                status = PlayComplianceStatus.WARN,
                titleEn = titleEn,
                titleOdia = titleOdia,
                detailEn = "Partial release metadata ($metaSummary).",
                detailOdia = nfc("ଆଂଶିକ ରିଲିଜ୍ ତଥ୍ୟ ମିଳିଛି ($metaSummary)।"),
                fixAdviceEn = "Verify unique applicationId and ensure versionCode increments by +1 on every update.",
                fixAdviceOdia = nfc("applicationId ଅନନ୍ୟ ରଖନ୍ତୁ ଓ ପ୍ରତି ଅପଡେଟ୍‌ରେ versionCode +1 ବଢ଼ାନ୍ତୁ।")
            )
            else -> PlayComplianceCheckItem(
                ruleId = PlayComplianceRuleId.RELEASE_MODE_AND_VERSION_CODE,
                status = PlayComplianceStatus.PASS,
                titleEn = titleEn,
                titleOdia = titleOdia,
                detailEn = "Release mode clean ($metaSummary).",
                detailOdia = nfc("Release mode ସଠିକ୍ ଅଛି ($metaSummary)।"),
                fixAdviceEn = "Remember to bump versionCode to ${versionCode + 1} for your next Play Store update.",
                fixAdviceOdia = nfc("ପରବର୍ତ୍ତୀ Play Store ଅପଡେଟ୍ ପାଇଁ versionCode କୁ ${versionCode + 1} କରନ୍ତୁ।")
            )
        }
    }

    private fun checkCleanPermissions(
        hasManifest: Boolean,
        manifestText: String
    ): PlayComplianceCheckItem {
        val titleEn = "5. Clean Permissions Audit"
        val titleOdia = nfc("୫. ସୁରକ୍ଷିତ ପରମିଶନ୍ ଯାଞ୍ଚ")

        if (!hasManifest) {
            return PlayComplianceCheckItem(
                ruleId = PlayComplianceRuleId.CLEAN_PERMISSIONS_AUDIT,
                status = PlayComplianceStatus.WARN,
                titleEn = titleEn,
                titleOdia = titleOdia,
                detailEn = "app/src/main/AndroidManifest.xml not found in workspace.",
                detailOdia = nfc("app/src/main/AndroidManifest.xml ଫାଇଲ୍ ମିଳିନାହିଁ।"),
                fixAdviceEn = "Keep only strictly required permissions in AndroidManifest.xml.",
                fixAdviceOdia = nfc("AndroidManifest.xml ରେ କେବଳ ଜରୁରୀ ପରମିଶନ୍ ରଖନ୍ତୁ।")
            )
        }

        val declared = Regex("""android:name\s*=\s*"(android\.permission\.[A-Z0-9_]+)"""")
            .findAll(manifestText)
            .map { it.groupValues[1] }
            .distinct()
            .toList()

        val flagged = declared.filter { it in SENSITIVE_PERMISSIONS }
        if (flagged.isEmpty()) {
            return PlayComplianceCheckItem(
                ruleId = PlayComplianceRuleId.CLEAN_PERMISSIONS_AUDIT,
                status = PlayComplianceStatus.PASS,
                titleEn = titleEn,
                titleOdia = titleOdia,
                detailEn = "${declared.size} permission(s) declared — zero Play-restricted permissions found.",
                detailOdia = nfc("ମୋଟ୍ ${declared.size} ଟି ପରମିଶନ୍ ମିଳିଛି — କୌଣସି ବିପଦଜ୍ଜନକ ପରମିଶନ୍ ନାହିଁ।"),
                fixAdviceEn = "Always prefer Photo Picker and Android SAF over broad storage permissions.",
                fixAdviceOdia = nfc("ଫଟୋ ବା ଫାଇଲ୍ ପାଇଁ ସବୁବେଳେ Photo Picker ଓ SAF ବ୍ୟବହାର କରନ୍ତୁ।")
            )
        }

        val shortNames = flagged.map { it.substringAfterLast('.') }
        val firstHint = SENSITIVE_PERMISSIONS[flagged.first()]!!
        return PlayComplianceCheckItem(
            ruleId = PlayComplianceRuleId.CLEAN_PERMISSIONS_AUDIT,
            status = PlayComplianceStatus.WARN,
            titleEn = titleEn,
            titleOdia = titleOdia,
            detailEn = "Sensitive permission(s) found: ${shortNames.joinToString(", ")}.",
            detailOdia = nfc("ସମ୍ବେଦନଶୀଳ ପରମିଶନ୍ ମିଳିଛି: ${shortNames.joinToString(", ")}।"),
            fixAdviceEn = firstHint.first,
            fixAdviceOdia = nfc(firstHint.second)
        )
    }

    private data class ArchiveSigInfo(
        val hasSignatureFiles: Boolean,
        val certFileNames: List<String>,
        val looksLikeDebugKey: Boolean
    )

    private fun inspectArchiveSignature(archiveFile: File): ArchiveSigInfo {
        val certNames = mutableListOf<String>()
        var hasSf = false
        runCatching {
            ZipInputStream(BufferedInputStream(FileInputStream(archiveFile))).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val upper = entry.name.uppercase(Locale.US)
                    if (upper.startsWith("META-INF/") && !entry.isDirectory) {
                        if (upper.endsWith(".SF")) hasSf = true
                        if (upper.endsWith(".RSA") || upper.endsWith(".DSA") || upper.endsWith(".EC")) {
                            certNames.add(entry.name.substringAfterLast('/'))
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        }
        val debugLike = certNames.any { name ->
            val lower = name.lowercase(Locale.US)
            lower.contains("debug") || lower == "androiddebugkey.rsa"
        }
        return ArchiveSigInfo(
            hasSignatureFiles = hasSf && certNames.isNotEmpty(),
            certFileNames = certNames,
            looksLikeDebugKey = debugLike
        )
    }

    private fun findAppGradleFile(projectDir: File?): File? {
        if (projectDir == null || !projectDir.isDirectory) return null
        return listOf(
            File(projectDir, "app/build.gradle.kts"),
            File(projectDir, "app/build.gradle"),
            File(projectDir, "build.gradle.kts"),
            File(projectDir, "build.gradle")
        ).firstOrNull { it.isFile }
    }

    private fun findCMakeFiles(projectDir: File?): List<File> {
        if (projectDir == null || !projectDir.isDirectory) return emptyList()
        val found = mutableListOf<File>()
        listOf(
            File(projectDir, "CMakeLists.txt"),
            File(projectDir, "app/CMakeLists.txt"),
            File(projectDir, "app/src/main/cpp/CMakeLists.txt")
        ).forEach { if (it.isFile) found.add(it) }
        return found
    }

    private fun hasLocalKeystoreFile(projectDir: File?): Boolean {
        if (projectDir == null || !projectDir.isDirectory) return false
        return runCatching {
            projectDir.walkTopDown()
                .maxDepth(3)
                .any { file ->
                    file.isFile &&
                        (file.extension.equals("jks", true) ||
                            file.extension.equals("p12", true) ||
                            file.extension.equals("keystore", true)) &&
                        !file.name.contains("debug", ignoreCase = true)
                }
        }.getOrDefault(false)
    }

    private fun hasAutoSignWorkflow(projectDir: File?): Boolean {
        if (projectDir == null || !projectDir.isDirectory) return false
        val wfDir = File(projectDir, ".github/workflows")
        if (!wfDir.isDirectory) return false
        return wfDir.listFiles().orEmpty().any { f ->
            f.isFile && (f.extension.equals("yml", true) || f.extension.equals("yaml", true)) &&
                runCatching { f.readText() }.getOrDefault("").contains(PlayStoreAutoSignManager.SECRET_KEYSTORE_BASE64)
        }
    }

    private val JAVA_17_WORKFLOW_REGEX =
        Regex("""(?m)^[ \t]*(?!#)[^#\r\n]*\bjava-version\s*:\s*['"]?17['"]?(?=\s*(?:#.*)?$)""")

    private fun findJava17WorkflowFiles(projectDir: File?): List<String> {
        if (projectDir == null || !projectDir.isDirectory) return emptyList()
        val wfDir = File(projectDir, ".github/workflows")
        if (!wfDir.isDirectory) return emptyList()
        return wfDir.listFiles().orEmpty()
            .filter { f -> f.isFile && (f.extension.equals("yml", true) || f.extension.equals("yaml", true)) }
            .sortedBy { it.name }
            .filter { f ->
                val text = runCatching { f.readText() }.getOrDefault("")
                JAVA_17_WORKFLOW_REGEX.containsMatchIn(text)
            }
            .map { ".github/workflows/${it.name}" }
    }

    internal fun extractTargetSdk(gradleText: String): Int? {
        val patterns = listOf(
            Regex("""\btargetSdk\s*=\s*(\d+)"""),
            Regex("""\btargetSdk\.set\(\s*(\d+)\s*\)"""),
            Regex("""\btargetSdkVersion\s*\(?\s*(\d+)\s*\)?"""),
            Regex("""\btargetSdk\s+(\d+)""")
        )
        for (p in patterns) {
            val match = p.find(gradleText)
            if (match != null) return match.groupValues[1].toIntOrNull()
        }
        return null
    }

    internal fun extractApplicationId(gradleText: String): String? {
        val patterns = listOf(
            Regex("""\bapplicationId\s*=\s*"([^"]+)""""),
            Regex("""\bapplicationId\s+"([^"]+)""""),
            Regex("""\bapplicationId\s+'([^']+)'""")
        )
        for (p in patterns) {
            val match = p.find(gradleText)
            if (match != null) return match.groupValues[1].trim()
        }
        return null
    }

    internal fun extractVersionCode(gradleText: String): Int? {
        val patterns = listOf(
            Regex("""\bversionCode\s*=\s*(\d+)"""),
            Regex("""\bversionCode\s+(\d+)""")
        )
        for (p in patterns) {
            val match = p.find(gradleText)
            if (match != null) return match.groupValues[1].toIntOrNull()
        }
        return null
    }

    internal fun extractVersionName(gradleText: String): String? {
        val patterns = listOf(
            Regex("""\bversionName\s*=\s*"([^"]+)""""),
            Regex("""\bversionName\s+"([^"]+)""""),
            Regex("""\bversionName\s+'([^']+)'""")
        )
        for (p in patterns) {
            val match = p.find(gradleText)
            if (match != null) return match.groupValues[1].trim()
        }
        return null
    }

    private fun extractReleaseBuildTypeBlock(gradleText: String): String? {
        val match = Regex("""(?:getByName|create|maybeCreate|named)\(\s*"release"\s*\)\s*\{|\brelease\s*\{""")
            .find(gradleText) ?: return null
        val startBrace = gradleText.indexOf('{', match.range.first)
        if (startBrace < 0) return null
        var depth = 0
        for (i in startBrace until gradleText.length) {
            val c = gradleText[i]
            if (c == '{') depth++
            else if (c == '}') {
                depth--
                if (depth == 0) return gradleText.substring(startBrace, i + 1)
            }
        }
        return gradleText.substring(startBrace)
    }

    private fun nfc(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFC)
}
