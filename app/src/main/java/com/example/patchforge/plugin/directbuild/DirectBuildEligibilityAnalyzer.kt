package com.example.patchforge.plugin.directbuild

import java.io.File

enum class DirectBuildEligibilityStatus {
    ELIGIBLE_DIRECT_FAST,
    NEEDS_GRADLE_OR_CLOUD
}

enum class DirectBuildBlockerKind {
    JETPACK_COMPOSE,
    CPP_NDK_CMAKE,
    ROOM_OR_ANNOTATION_PROCESSOR,
    EXTERNAL_MAVEN_AAR,
    MISSING_MANIFEST,
    MISSING_SOURCES
}

data class DirectBuildBlocker(
    val kind: DirectBuildBlockerKind,
    val detail: String,
    val explanationEn: String,
    val explanationOdia: String
)

data class DirectBuildEligibilityResult(
    val status: DirectBuildEligibilityStatus,
    val hasJavaSources: Boolean,
    val hasKotlinSources: Boolean,
    val localJarCount: Int,
    val detectedTargetSdk: Int,
    val detectedMinSdk: Int,
    val applicationId: String,
    val blockers: List<DirectBuildBlocker>,
    val summaryEn: String,
    val summaryOdia: String,
    val recommendedFallbackEn: String,
    val recommendedFallbackOdia: String
) {
    val isEligible: Boolean
        get() = status == DirectBuildEligibilityStatus.ELIGIBLE_DIRECT_FAST
}

/**
 * Stage 17: Honest Direct Gradle-less Build Eligibility Analyzer.
 *
 * Inspects the active Android workspace (`AndroidManifest.xml`, `build.gradle(.kts)`,
 * `src/main/java`, `src/main/kotlin`, `src/main/res`, `src/main/cpp`, `app/libs/`) and
 * accurately classifies whether the project can compile directly via `aapt2` + `javac`/`kotlinc`
 * + `d8`/`r8` + `bundletool.jar` without Gradle, OR whether it genuinely requires Gradle /
 * GitHub Actions Cloud Build (Jetpack Compose compiler plugin, C++ NDK/CMake, Room/KSP/Kapt,
 * or remote Maven `.aar` dependencies).
 */
object DirectBuildEligibilityAnalyzer {

    private val TARGET_SDK_REGEX = Regex("""targetSdk(?:Version)?\s*[=\s(]\s*(\d+)""")
    private val MIN_SDK_REGEX = Regex("""minSdk(?:Version)?\s*[=\s(]\s*(\d+)""")
    private val APP_ID_REGEX = Regex("""applicationId\s*[=\s]\s*["']([^"']+)["']""")
    private val NAMESPACE_REGEX = Regex("""namespace\s*[=\s]\s*["']([^"']+)["']""")
    private val MANIFEST_PKG_REGEX = Regex("""package\s*=\s*["']([^"']+)["']""")
    private val EXTERNAL_DEP_REGEX = Regex(
        """(?m)^\s*(implementation|api|compileOnly|runtimeOnly)\s*\(?\s*(["'][A-Za-z0-9_.\-]+:[A-Za-z0-9_.\-]+:[^"']+["']|libs\.[A-Za-z0-9_.]+)"""
    )
    private val COMPOSE_GRADLE_REGEX = Regex(
        """compose\s*=\s*true|kotlin\.plugin\.compose|androidx\.compose\.|composeOptions"""
    )
    private val ROOM_KSP_KAPT_REGEX = Regex(
        """com\.google\.devtools\.ksp|kotlin\(["']kapt["']\)|id\(["']kotlin-kapt["']\)|(?m)^\s*(ksp|kapt|annotationProcessor)\s*\(|androidx\.room:"""
    )

    fun analyze(projectDir: File): DirectBuildEligibilityResult {
        val blockers = ArrayList<DirectBuildBlocker>()

        val moduleRoot = resolveAndroidModuleRoot(projectDir)
        val manifestFile = File(moduleRoot, "src/main/AndroidManifest.xml")
        val gradleFiles = listOf(
            File(projectDir, "app/build.gradle.kts"),
            File(projectDir, "app/build.gradle"),
            File(projectDir, "build.gradle.kts"),
            File(projectDir, "build.gradle")
        ).filter { it.exists() && it.isFile }

        val combinedGradle = gradleFiles.joinToString("\n") { runCatching { it.readText() }.getOrDefault("") }
        val manifestText = if (manifestFile.exists()) runCatching { manifestFile.readText() }.getOrDefault("") else ""

        val detectedTargetSdk = TARGET_SDK_REGEX.find(combinedGradle)?.groupValues?.get(1)?.toIntOrNull()
            ?: Regex("""android:targetSdkVersion\s*=\s*["'](\d+)["']""").find(manifestText)?.groupValues?.get(1)?.toIntOrNull()
            ?: 36
        val detectedMinSdk = MIN_SDK_REGEX.find(combinedGradle)?.groupValues?.get(1)?.toIntOrNull()
            ?: Regex("""android:minSdkVersion\s*=\s*["'](\d+)["']""").find(manifestText)?.groupValues?.get(1)?.toIntOrNull()
            ?: 26
        val applicationId = APP_ID_REGEX.find(combinedGradle)?.groupValues?.get(1)
            ?: NAMESPACE_REGEX.find(combinedGradle)?.groupValues?.get(1)
            ?: MANIFEST_PKG_REGEX.find(manifestText)?.groupValues?.get(1)
            ?: "com.example.app"

        if (!manifestFile.exists()) {
            blockers.add(
                DirectBuildBlocker(
                    kind = DirectBuildBlockerKind.MISSING_MANIFEST,
                    detail = "src/main/AndroidManifest.xml not found",
                    explanationEn = "AndroidManifest.xml is missing. Direct build needs a valid Android module manifest.",
                    explanationOdia = "AndroidManifest.xml ମିଳିଲା ନାହିଁ। ସିଧା ବିଲ୍ଡ ପାଇଁ ସଠିକ୍ Android Manifest ଦରକାର।"
                )
            )
        }

        val sourceRoots = listOf(
            File(moduleRoot, "src/main/java"),
            File(moduleRoot, "src/main/kotlin")
        ).filter { it.exists() && it.isDirectory }

        var hasJava = false
        var hasKotlin = false
        var hasComposeAnnotation = false

        for (srcRoot in sourceRoots) {
            srcRoot.walkTopDown().filter { it.isFile }.forEach { f ->
                when (f.extension.lowercase()) {
                    "java" -> hasJava = true
                    "kt" -> {
                        hasKotlin = true
                        if (!hasComposeAnnotation) {
                            val snippet = runCatching { f.readText() }.getOrDefault("")
                            if (snippet.contains("@Composable") || snippet.contains("import androidx.compose.")) {
                                hasComposeAnnotation = true
                            }
                        }
                    }
                }
            }
        }

        if (!hasJava && !hasKotlin) {
            blockers.add(
                DirectBuildBlocker(
                    kind = DirectBuildBlockerKind.MISSING_SOURCES,
                    detail = "No .java or .kt files found under src/main/java or src/main/kotlin",
                    explanationEn = "No Java or Kotlin Android source files were found in src/main/java or src/main/kotlin.",
                    explanationOdia = "src/main/java କିମ୍ବା src/main/kotlin ରେ କୌଣସି Java/Kotlin କୋଡ୍ ଫାଇଲ୍ ମିଳିଲା ନାହିଁ।"
                )
            )
        }

        val localJarsDir = File(moduleRoot, "libs")
        val localJarCount = if (localJarsDir.exists() && localJarsDir.isDirectory) {
            localJarsDir.listFiles()?.count { it.isFile && it.extension.equals("jar", ignoreCase = true) } ?: 0
        } else 0

        // 1. Jetpack Compose check
        if (COMPOSE_GRADLE_REGEX.containsMatchIn(combinedGradle) || hasComposeAnnotation) {
            blockers.add(
                DirectBuildBlocker(
                    kind = DirectBuildBlockerKind.JETPACK_COMPOSE,
                    detail = "Jetpack Compose compiler plugin detected",
                    explanationEn = "This project uses Jetpack Compose, which requires the Kotlin Compose compiler plugin and AndroidX Compose .aar libraries via Gradle.",
                    explanationOdia = "ଏହି ପ୍ରୋଜେକ୍ଟରେ Jetpack Compose ବ୍ୟବହାର ହୋଇଛି, ଯାହା ପାଇଁ Gradle ଓ Compose କମ୍ପାଇଲର୍ ପ୍ଲଗିନ୍ ଦରକାର।"
                )
            )
        }

        // 2. C++ NDK / CMake check
        val cppDir = File(moduleRoot, "src/main/cpp")
        val hasCmake = File(cppDir, "CMakeLists.txt").exists() ||
            File(moduleRoot, "CMakeLists.txt").exists() ||
            combinedGradle.contains("externalNativeBuild") ||
            (cppDir.exists() && cppDir.walkTopDown().any { it.isFile && it.extension.lowercase() in setOf("cpp", "cc", "cxx", "c") })
        if (hasCmake) {
            blockers.add(
                DirectBuildBlocker(
                    kind = DirectBuildBlockerKind.CPP_NDK_CMAKE,
                    detail = "C++ NDK / CMakeLists.txt native build detected",
                    explanationEn = "Native C/C++ NDK (CMakeLists.txt) sources require NDK + CMake via Gradle or GitHub Actions.",
                    explanationOdia = "ଏହି ପ୍ରୋଜେକ୍ଟରେ C++ NDK (CMakeLists.txt) କୋଡ୍ ଅଛି, ଯାହା ପାଇଁ NDK/CMake ସହିତ Gradle କିମ୍ବା କ୍ଲାଉଡ୍ ବିଲ୍ଡ ଦରକାର।"
                )
            )
        }

        // 3. Room / KSP / Kapt check
        if (ROOM_KSP_KAPT_REGEX.containsMatchIn(combinedGradle)) {
            blockers.add(
                DirectBuildBlocker(
                    kind = DirectBuildBlockerKind.ROOM_OR_ANNOTATION_PROCESSOR,
                    detail = "Room / KSP / Kapt code generation detected",
                    explanationEn = "Room, KSP, or Kapt annotation processors generate code during Gradle compilation.",
                    explanationOdia = "Room, KSP କିମ୍ବା Kapt ଆନୋଟେସନ୍ ପ୍ରୋସେସର୍ ପାଇଁ Gradle ବିଲ୍ଡ ଦରକାର।"
                )
            )
        }

        // 4. External Maven / .aar dependencies check (app-level build.gradle only)
        val appGradleText = listOf(
            File(moduleRoot, "build.gradle.kts"),
            File(moduleRoot, "build.gradle")
        ).firstOrNull { it.exists() && it.isFile }?.let { runCatching { it.readText() }.getOrDefault("") }.orEmpty()

        val externalMatches = EXTERNAL_DEP_REGEX.findAll(appGradleText)
            .map { it.groupValues[2].trim('"', '\'') }
            .filter { dep ->
                // Ignore kotlin-stdlib since kotlinc bundles stdlib
                !dep.startsWith("org.jetbrains.kotlin:kotlin-stdlib")
            }
            .distinct()
            .toList()

        if (externalMatches.isNotEmpty()) {
            val sample = externalMatches.take(3).joinToString(", ")
            val extra = if (externalMatches.size > 3) " (+${externalMatches.size - 3} more)" else ""
            blockers.add(
                DirectBuildBlocker(
                    kind = DirectBuildBlockerKind.EXTERNAL_MAVEN_AAR,
                    detail = "External Maven/.aar dependencies: $sample$extra",
                    explanationEn = "External Maven/.aar libraries ($sample$extra) must be resolved and merged by Gradle.",
                    explanationOdia = "ବାହାର Maven/.aar ଲାଇବ୍ରେରୀ ($sample$extra) ଥିବାରୁ Gradle କିମ୍ବା କ୍ଲାଉଡ୍ ବିଲ୍ଡ ବ୍ୟବହାର କରନ୍ତୁ।"
                )
            )
        }

        return if (blockers.isEmpty()) {
            val langLabel = when {
                hasJava && hasKotlin -> "Java + Kotlin/XML"
                hasKotlin -> "Kotlin/XML"
                else -> "Java/XML"
            }
            val jarNote = if (localJarCount > 0) " + $localJarCount local .jar" else ""
            DirectBuildEligibilityResult(
                status = DirectBuildEligibilityStatus.ELIGIBLE_DIRECT_FAST,
                hasJavaSources = hasJava,
                hasKotlinSources = hasKotlin,
                localJarCount = localJarCount,
                detectedTargetSdk = detectedTargetSdk,
                detectedMinSdk = detectedMinSdk,
                applicationId = applicationId,
                blockers = emptyList(),
                summaryEn = "Pure $langLabel Android app$jarNote (targetSdk $detectedTargetSdk). Ready for Direct Fast Offline APK & Play Store .aab build without Gradle!",
                summaryOdia = "ଶୁଦ୍ଧ $langLabel Android ଆପ୍$jarNote (targetSdk $detectedTargetSdk)। Gradle ବିନା ସିଧା ଅଫଲାଇନ୍ APK ଓ Play Store .aab ତିଆରି ପାଇଁ ପ୍ରସ୍ତୁତ।",
                recommendedFallbackEn = "",
                recommendedFallbackOdia = ""
            )
        } else {
            val primaryEn = blockers.joinToString(" ") { it.explanationEn }
            val primaryOdia = blockers.joinToString(" ") { it.explanationOdia }
            DirectBuildEligibilityResult(
                status = DirectBuildEligibilityStatus.NEEDS_GRADLE_OR_CLOUD,
                hasJavaSources = hasJava,
                hasKotlinSources = hasKotlin,
                localJarCount = localJarCount,
                detectedTargetSdk = detectedTargetSdk,
                detectedMinSdk = detectedMinSdk,
                applicationId = applicationId,
                blockers = blockers,
                summaryEn = primaryEn,
                summaryOdia = primaryOdia,
                recommendedFallbackEn = "Use 1-Click GitHub Actions Cloud Build (fastest, zero phone RAM) or On-Device ARM64 Gradle.",
                recommendedFallbackOdia = "ଏହି ପ୍ରୋଜେକ୍ଟ ପାଇଁ ୧-କ୍ଲିକ୍ GitHub Actions କ୍ଲାଉଡ୍ ବିଲ୍ଡ କିମ୍ବା ଫୋନ୍‌ର ARM64 Gradle ବ୍ୟବହାର କରନ୍ତୁ।"
            )
        }
    }

    fun resolveAndroidModuleRoot(projectDir: File): File {
        val appDir = File(projectDir, "app")
        return if (File(appDir, "src/main").exists() || File(appDir, "build.gradle.kts").exists() || File(appDir, "build.gradle").exists()) {
            appDir
        } else {
            projectDir
        }
    }
}
