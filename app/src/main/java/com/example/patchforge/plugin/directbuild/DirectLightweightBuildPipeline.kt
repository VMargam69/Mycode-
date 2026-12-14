package com.example.patchforge.plugin.directbuild

import com.example.patchforge.plugin.BuildPluginResult
import com.example.patchforge.plugin.local.BuildCommandBuilder
import com.example.patchforge.plugin.local.ElfAlignmentChecker
import com.example.patchforge.plugin.toolchain.ToolchainManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.coroutines.coroutineContext

enum class DirectBuildTarget(
    val labelEn: String,
    val labelOdia: String,
    val extension: String,
    val isBundle: Boolean
) {
    DIRECT_DEBUG_APK("Direct Offline Debug APK", "ସିଧା ଅଫଲାଇନ୍ Debug APK", "apk", false),
    DIRECT_RELEASE_APK("Direct Offline Release APK", "ସିଧା ଅଫଲାଇନ୍ Release APK", "apk", false),
    DIRECT_PLAY_AAB("Direct Play Store .aab", "ସିଧା Play Store .aab", "aab", true)
}

data class DirectBuildToolchainPaths(
    val javaBin: String,
    val javacBin: String,
    val jarsignerBin: String,
    val kotlincBin: String? = null,
    val aapt2Bin: String,
    val d8Bin: String,
    val r8Jar: String? = null,
    val zipalignBin: String,
    val apksignerBin: String,
    val androidJar: String,
    val bundletoolJar: String? = null
)

data class DirectBuildRequest(
    val projectDir: File,
    val target: DirectBuildTarget,
    val toolchain: DirectBuildToolchainPaths,
    val minSdk: Int = 26,
    val targetSdk: Int = 36,
    val keystorePath: String? = null,
    val keyAlias: String? = null,
    val storePassword: String? = null,
    val keyPassword: String? = null,
    val hasKotlinSources: Boolean = false,
    val hasJavaSources: Boolean = true,
    val localJarPaths: List<String> = emptyList()
)

data class DirectBuildStepPlan(
    val stepNumber: Int,
    val name: String,
    val command: List<String>,
    val environment: Map<String, String> = emptyMap(),
    val isInternalJvmStep: Boolean = false,
    val internalStepKind: InternalPackageStepKind = InternalPackageStepKind.NONE
)

enum class InternalPackageStepKind {
    NONE,
    ASSEMBLE_APK_ZIP,
    ASSEMBLE_AAB_BASE_ZIP
}

data class DirectBuildPlan(
    val target: DirectBuildTarget,
    val workDir: File,
    val linkedResZip: File,
    val dexDir: File,
    val intermediatePackageFile: File,
    val outputFile: File,
    val steps: List<DirectBuildStepPlan>,
    val secretsToRedact: List<String>,
    val preflightErrors: List<String>
)

data class PlayStoreComplianceReport(
    val targetSdkOk: Boolean,
    val targetSdk: Int,
    val isSigned: Boolean,
    val elf16KbAligned: Boolean,
    val checkedNativeLibs: Int,
    val isPlayStoreReady: Boolean,
    val summaryEn: String,
    val summaryOdia: String
)

/**
 * Stage 17: Ultra-Lightweight Direct Gradle-less Offline APK & Play Store `.aab` Builder.
 *
 * Strictly executes every step via explicit `ProcessBuilder(List<String>)` argument arrays
 * (zero shell concatenation, zero command injection, passwords passed strictly via environment
 * variables and never logged).
 *
 * Signing Strictness:
 * - `.apk` (`DIRECT_DEBUG_APK`, `DIRECT_RELEASE_APK`) -> `zipalign` + **`apksigner`** (`v2`/`v3`), NEVER `jarsigner`.
 * - Play Store `.aab` (`DIRECT_PLAY_AAB`) -> `aapt2 link --proto-format` + `base.zip` +
 *   `java -jar bundletool.jar build-bundle` + **`jarsigner -sigalg SHA256withRSA -digestalg SHA-256`**,
 *   NEVER `apksigner`.
 */
class DirectLightweightBuildPipeline {

    @Volatile
    private var activeProcess: Process? = null

    fun cancelActiveProcess() {
        activeProcess?.destroyForcibly()
        activeProcess = null
    }

    suspend fun execute(
        request: DirectBuildRequest,
        onStepProgress: (stepCurrent: Int, stepTotal: Int, stageLabel: String) -> Unit,
        onLog: (String) -> Unit
    ): BuildPluginResult = withContext(Dispatchers.IO) {
        val plan = buildPlan(request)
        fun emitSafe(line: String) {
            onLog(BuildCommandBuilder.redactSecrets(line, plan.secretsToRedact))
        }

        emitSafe("Starting ${request.target.labelEn} (Direct Gradle-less Engine)")

        if (plan.preflightErrors.isNotEmpty()) {
            plan.preflightErrors.forEach { emitSafe("e: $it") }
            return@withContext BuildPluginResult(
                success = false,
                summaryMessage = plan.preflightErrors.first()
            )
        }

        val workDir = plan.workDir
        if (workDir.exists()) workDir.deleteRecursively()
        workDir.mkdirs()
        File(workDir, "gen").mkdirs()
        File(workDir, "classes").mkdirs()
        plan.dexDir.mkdirs()
        plan.outputFile.parentFile?.mkdirs()

        val moduleRoot = DirectBuildEligibilityAnalyzer.resolveAndroidModuleRoot(request.projectDir)
        val assetsDir = File(moduleRoot, "src/main/assets").takeIf { it.exists() && it.isDirectory }
        val totalSteps = plan.steps.size + 1

        try {
            for (step in plan.steps) {
                if (!coroutineContext.isActive) {
                    return@withContext BuildPluginResult(success = false, summaryMessage = "Direct build cancelled")
                }
                onStepProgress(step.stepNumber, totalSteps, step.name)
                emitSafe("Step ${step.stepNumber}/$totalSteps: ${step.name}")

                if (step.isInternalJvmStep) {
                    when (step.internalStepKind) {
                        InternalPackageStepKind.ASSEMBLE_APK_ZIP -> {
                            assembleApkZip(
                                linkedResourcesApk = plan.linkedResZip,
                                dexDir = plan.dexDir,
                                assetsDir = assetsDir,
                                outApk = plan.intermediatePackageFile
                            )
                            emitSafe("Packaged unaligned APK: ${plan.intermediatePackageFile.name}")
                        }
                        InternalPackageStepKind.ASSEMBLE_AAB_BASE_ZIP -> {
                            assembleAabBaseModuleZip(
                                linkedProtoApk = plan.linkedResZip,
                                dexDir = plan.dexDir,
                                assetsDir = assetsDir,
                                outBaseZip = plan.intermediatePackageFile
                            )
                            emitSafe("Assembled Play Store module archive: ${plan.intermediatePackageFile.name}")
                        }
                        InternalPackageStepKind.NONE -> Unit
                    }
                    continue
                }

                // Expand dynamic source/class lists right before javac/kotlinc/d8 invocation
                val resolvedCommand = resolveDynamicInputs(step, moduleRoot, workDir)
                emitSafe("> ${formatRedactedCommand(resolvedCommand, plan.secretsToRedact)}")

                val pb = ProcessBuilder(resolvedCommand)
                    .directory(request.projectDir)
                    .redirectErrorStream(true)
                if (step.environment.isNotEmpty()) {
                    pb.environment().putAll(step.environment)
                }

                val proc = try {
                    pb.start()
                } catch (e: Exception) {
                    val err = "Failed to launch step '${step.name}': ${e.message}"
                    emitSafe("e: $err")
                    return@withContext BuildPluginResult(success = false, summaryMessage = err)
                }
                activeProcess = proc

                BufferedReader(InputStreamReader(proc.inputStream)).use { reader ->
                    var line = reader.readLine()
                    while (line != null && coroutineContext.isActive) {
                        emitSafe(line)
                        line = reader.readLine()
                    }
                }
                val code = proc.waitFor()
                activeProcess = null
                if (code != 0) {
                    val err = "Step '${step.name}' failed with exit code $code"
                    emitSafe("BUILD FAILED — $err")
                    return@withContext BuildPluginResult(success = false, summaryMessage = err)
                }
            }

            onStepProgress(totalSteps, totalSteps, "Verifying Output & Play Store Compliance")
            if (!plan.outputFile.exists() || plan.outputFile.length() == 0L) {
                val msg = "Direct build finished but output artifact was not created: ${plan.outputFile.name}"
                emitSafe("e: $msg")
                return@withContext BuildPluginResult(success = false, summaryMessage = msg)
            }

            val signedFlag = !request.keystorePath.isNullOrBlank()
            val compliance = verifyPlayStoreCompliance(
                artifactFile = plan.outputFile,
                targetSdk = request.targetSdk,
                isSigned = signedFlag
            )
            emitSafe("Compliance Check: ${compliance.summaryEn}")
            if (request.target == DirectBuildTarget.DIRECT_PLAY_AAB && !compliance.isPlayStoreReady) {
                emitSafe("WARNING: ${compliance.summaryEn}")
            }

            val sizeLabel = ToolchainManager.formatBytes(plan.outputFile.length())
            emitSafe("SUCCESS: Built ${plan.outputFile.name} ($sizeLabel)")
            BuildPluginResult(
                success = true,
                outputArtifactPath = plan.outputFile.absolutePath,
                outputArtifactSizeBytes = plan.outputFile.length(),
                elf16KbAligned = compliance.elf16KbAligned,
                summaryMessage = "Direct build ready: ${plan.outputFile.name} ($sizeLabel)"
            )
        } finally {
            activeProcess = null
        }
    }

    private fun resolveDynamicInputs(
        step: DirectBuildStepPlan,
        moduleRoot: File,
        workDir: File
    ): List<String> {
        val out = ArrayList<String>(step.command.size + 16)
        for (arg in step.command) {
            when (arg) {
                TOKEN_JAVA_SOURCES -> {
                    val javaFiles = collectFilesByExt(
                        listOf(File(moduleRoot, "src/main/java"), File(workDir, "gen")),
                        "java"
                    )
                    out.addAll(javaFiles)
                }
                TOKEN_KOTLIN_SOURCES -> {
                    val ktFiles = collectFilesByExt(
                        listOf(File(moduleRoot, "src/main/kotlin"), File(moduleRoot, "src/main/java")),
                        "kt"
                    )
                    out.addAll(ktFiles)
                }
                TOKEN_COMPILED_CLASSES -> {
                    val classFiles = collectFilesByExt(listOf(File(workDir, "classes")), "class")
                    out.addAll(classFiles)
                }
                else -> out.add(arg)
            }
        }
        return out
    }

    private fun collectFilesByExt(dirs: List<File>, ext: String): List<String> {
        val result = ArrayList<String>()
        for (d in dirs) {
            if (d.exists() && d.isDirectory) {
                d.walkTopDown()
                    .filter { it.isFile && it.extension.equals(ext, ignoreCase = true) }
                    .forEach { result.add(it.absolutePath) }
            }
        }
        return result
    }

    companion object {
        const val MIN_PLAY_STORE_TARGET_SDK = 36
        const val TOKEN_JAVA_SOURCES = "@@JAVA_SOURCES@@"
        const val TOKEN_KOTLIN_SOURCES = "@@KOTLIN_SOURCES@@"
        const val TOKEN_COMPILED_CLASSES = "@@COMPILED_CLASSES@@"

        /**
         * Pure deterministic command planner for Direct Gradle-less APK and Play Store `.aab` builds.
         * Every external command is represented as a strict `List<String>` argument array.
         */
        fun buildPlan(request: DirectBuildRequest): DirectBuildPlan {
            val preflightErrors = ArrayList<String>()
            val secrets = ArrayList<String>()
            request.storePassword?.takeIf { it.isNotBlank() }?.let { secrets.add(it) }
            request.keyPassword?.takeIf { it.isNotBlank() }?.let { secrets.add(it) }

            val moduleRoot = DirectBuildEligibilityAnalyzer.resolveAndroidModuleRoot(request.projectDir)
            val resDir = File(moduleRoot, "src/main/res")
            val manifestFile = File(moduleRoot, "src/main/AndroidManifest.xml")
            val workDir = File(moduleRoot, "build/direct_build/${request.target.name.lowercase()}")
            val compiledResZip = File(workDir, "compiled_res.zip")
            val linkedResZip = File(
                workDir,
                if (request.target.isBundle) "linked_proto.ap_" else "linked_binary.ap_"
            )
            val genDir = File(workDir, "gen")
            val classesDir = File(workDir, "classes")
            val dexDir = File(workDir, "dex")

            val outputFile = when (request.target) {
                DirectBuildTarget.DIRECT_DEBUG_APK ->
                    File(moduleRoot, "build/outputs/direct/app-direct-debug.apk")
                DirectBuildTarget.DIRECT_RELEASE_APK ->
                    File(moduleRoot, "build/outputs/direct/app-direct-release.apk")
                DirectBuildTarget.DIRECT_PLAY_AAB ->
                    File(moduleRoot, "build/outputs/direct/app-direct-release.aab")
            }

            val intermediatePackageFile = when (request.target) {
                DirectBuildTarget.DIRECT_PLAY_AAB -> File(workDir, "base.zip")
                else -> File(workDir, "unaligned.apk")
            }

            // Preflight validations
            if (request.toolchain.aapt2Bin.isBlank()) {
                preflightErrors.add("ARM64 aapt2 binary is not installed. Install Android SDK ARM64 in Toolchains.")
            }
            if (request.toolchain.androidJar.isBlank()) {
                preflightErrors.add("platforms/android-36/android.jar is missing. Install Android SDK ARM64.")
            }
            if (request.toolchain.javacBin.isBlank() || request.toolchain.javaBin.isBlank()) {
                preflightErrors.add("OpenJDK 17 ARM64 is not installed. Install JDK 17 in Toolchains.")
            }
            if (request.hasKotlinSources && request.toolchain.kotlincBin.isNullOrBlank()) {
                preflightErrors.add("Kotlin compiler (kotlinc) is not installed for Kotlin direct builds.")
            }
            if (request.target.isBundle) {
                if (request.toolchain.bundletoolJar.isNullOrBlank()) {
                    preflightErrors.add("bundletool-all.jar is required for Play Store .aab packaging. Download or import it via Toolchains.")
                }
                if (request.toolchain.jarsignerBin.isBlank()) {
                    preflightErrors.add("JDK jarsigner is required to sign Play Store .aab bundles.")
                }
                if (request.keystorePath.isNullOrBlank() || request.keyAlias.isNullOrBlank()) {
                    preflightErrors.add("A release Keystore & key alias are required to sign a Play Store .aab bundle.")
                }
                if (request.storePassword.isNullOrBlank()) {
                    preflightErrors.add("Keystore password is required to sign Play Store .aab with jarsigner.")
                }
            } else if (request.target == DirectBuildTarget.DIRECT_RELEASE_APK) {
                if (request.keystorePath.isNullOrBlank() || request.keyAlias.isNullOrBlank()) {
                    preflightErrors.add("A release Keystore & key alias are required for Direct Release APK.")
                }
            }

            val steps = ArrayList<DirectBuildStepPlan>()
            var stepNo = 1

            // Step 1: aapt2 compile
            steps.add(
                DirectBuildStepPlan(
                    stepNumber = stepNo++,
                    name = "AAPT2 Compile Resources",
                    command = listOf(
                        request.toolchain.aapt2Bin,
                        "compile",
                        "--dir", resDir.absolutePath,
                        "-o", compiledResZip.absolutePath
                    )
                )
            )

            // Step 2: aapt2 link (binary resources.arsc for APK; --proto-format resources.pb for AAB)
            val linkCmd = ArrayList<String>().apply {
                add(request.toolchain.aapt2Bin)
                add("link")
                if (request.target.isBundle) {
                    add("--proto-format")
                }
                add("-I")
                add(request.toolchain.androidJar)
                add("--manifest")
                add(manifestFile.absolutePath)
                add("--java")
                add(genDir.absolutePath)
                add("--min-sdk-version")
                add(request.minSdk.toString())
                add("--target-sdk-version")
                add(request.targetSdk.toString())
                add("--auto-add-overlay")
                add("-o")
                add(linkedResZip.absolutePath)
                add(compiledResZip.absolutePath)
            }
            steps.add(
                DirectBuildStepPlan(
                    stepNumber = stepNo++,
                    name = if (request.target.isBundle) "AAPT2 Link (Proto Format for .aab)" else "AAPT2 Link Resources",
                    command = linkCmd
                )
            )

            // Step 3a: Optional kotlinc
            val classpathEntries = ArrayList<String>().apply {
                add(request.toolchain.androidJar)
                addAll(request.localJarPaths)
                add(classesDir.absolutePath)
            }
            val classpath = classpathEntries.joinToString(File.pathSeparator)

            if (request.hasKotlinSources && !request.toolchain.kotlincBin.isNullOrBlank()) {
                steps.add(
                    DirectBuildStepPlan(
                        stepNumber = stepNo++,
                        name = "Compile Kotlin Sources (kotlinc)",
                        command = listOf(
                            request.toolchain.kotlincBin,
                            "-jvm-target", "17",
                            "-classpath", classpath,
                            "-d", classesDir.absolutePath,
                            TOKEN_KOTLIN_SOURCES
                        )
                    )
                )
            }

            // Step 3b: javac (always compiles generated R.java + project Java sources)
            steps.add(
                DirectBuildStepPlan(
                    stepNumber = stepNo++,
                    name = "Compile Java & R.java (javac)",
                    command = listOf(
                        request.toolchain.javacBin,
                        "-source", "17",
                        "-target", "17",
                        "-encoding", "UTF-8",
                        "-classpath", classpath,
                        "-d", classesDir.absolutePath,
                        TOKEN_JAVA_SOURCES
                    )
                )
            )

            // Step 4: D8 (Debug) or R8/D8 --release (Release APK & Play Store .aab)
            val isRelease = request.target != DirectBuildTarget.DIRECT_DEBUG_APK
            val dexCmd = if (isRelease && !request.toolchain.r8Jar.isNullOrBlank()) {
                ArrayList<String>().apply {
                    add(request.toolchain.javaBin)
                    add("-cp")
                    add(request.toolchain.r8Jar)
                    add("com.android.tools.r8.R8")
                    add("--release")
                    add("--min-api")
                    add(request.minSdk.toString())
                    add("--lib")
                    add(request.toolchain.androidJar)
                    add("--output")
                    add(dexDir.absolutePath)
                    add(TOKEN_COMPILED_CLASSES)
                    addAll(request.localJarPaths)
                }
            } else {
                ArrayList<String>().apply {
                    add(request.toolchain.d8Bin)
                    if (isRelease) add("--release")
                    add("--min-api")
                    add(request.minSdk.toString())
                    add("--lib")
                    add(request.toolchain.androidJar)
                    add("--output")
                    add(dexDir.absolutePath)
                    add(TOKEN_COMPILED_CLASSES)
                    addAll(request.localJarPaths)
                }
            }
            steps.add(
                DirectBuildStepPlan(
                    stepNumber = stepNo++,
                    name = if (isRelease) "Compile DEX Bytecode (R8 / D8 Release)" else "Compile DEX Bytecode (D8 Debug)",
                    command = dexCmd
                )
            )

            // Step 5+: Packaging & Signing (Strict APK vs Play Store .aab split!)
            val signingEnv = LinkedHashMap<String, String>()
            request.storePassword?.takeIf { it.isNotBlank() }?.let { signingEnv["STORE_PASSWORD"] = it }
            val effectiveKeyPw = request.keyPassword?.takeIf { it.isNotBlank() } ?: request.storePassword
            effectiveKeyPw?.takeIf { it.isNotBlank() }?.let { signingEnv["KEY_PASSWORD"] = it }

            if (request.target.isBundle) {
                // Play Store .aab pipeline: base.zip -> bundletool build-bundle -> jarsigner (NEVER apksigner!)
                val unsignedAab = File(workDir, "app-direct-unsigned.aab")
                steps.add(
                    DirectBuildStepPlan(
                        stepNumber = stepNo++,
                        name = "Assemble Play Store Module (base.zip)",
                        command = emptyList(),
                        isInternalJvmStep = true,
                        internalStepKind = InternalPackageStepKind.ASSEMBLE_AAB_BASE_ZIP
                    )
                )
                steps.add(
                    DirectBuildStepPlan(
                        stepNumber = stepNo++,
                        name = "Build Android App Bundle (bundletool.jar)",
                        command = listOf(
                            request.toolchain.javaBin,
                            "-jar",
                            request.toolchain.bundletoolJar.orEmpty(),
                            "build-bundle",
                            "--modules=${intermediatePackageFile.absolutePath}",
                            "--output=${unsignedAab.absolutePath}"
                        )
                    )
                )
                steps.add(
                    DirectBuildStepPlan(
                        stepNumber = stepNo++,
                        name = "Sign Play Store .aab (jarsigner SHA256withRSA)",
                        command = listOf(
                            request.toolchain.jarsignerBin,
                            "-verbose",
                            "-sigalg", "SHA256withRSA",
                            "-digestalg", "SHA-256",
                            "-keystore", request.keystorePath.orEmpty(),
                            "-storepass:env", "STORE_PASSWORD",
                            "-keypass:env", "KEY_PASSWORD",
                            "-signedjar", outputFile.absolutePath,
                            unsignedAab.absolutePath,
                            request.keyAlias.orEmpty()
                        ),
                        environment = signingEnv
                    )
                )
            } else {
                // APK pipeline: assemble unaligned APK -> zipalign -> apksigner (NEVER jarsigner!)
                val alignedApk = File(workDir, "aligned.apk")
                steps.add(
                    DirectBuildStepPlan(
                        stepNumber = stepNo++,
                        name = "Package APK Archive (DEX + Resources)",
                        command = emptyList(),
                        isInternalJvmStep = true,
                        internalStepKind = InternalPackageStepKind.ASSEMBLE_APK_ZIP
                    )
                )
                steps.add(
                    DirectBuildStepPlan(
                        stepNumber = stepNo++,
                        name = "Align APK Pages (zipalign -p 4)",
                        command = listOf(
                            request.toolchain.zipalignBin,
                            "-f",
                            "-p",
                            "4",
                            intermediatePackageFile.absolutePath,
                            alignedApk.absolutePath
                        )
                    )
                )
                val signCmd = ArrayList<String>().apply {
                    add(request.toolchain.apksignerBin)
                    add("sign")
                    add("--v2-signing-enabled")
                    add("true")
                    add("--v3-signing-enabled")
                    add("true")
                    if (!request.keystorePath.isNullOrBlank()) {
                        add("--ks")
                        add(request.keystorePath)
                        if (!request.keyAlias.isNullOrBlank()) {
                            add("--ks-key-alias")
                            add(request.keyAlias)
                        }
                        if (signingEnv.containsKey("STORE_PASSWORD")) {
                            add("--ks-pass")
                            add("env:STORE_PASSWORD")
                        }
                        if (signingEnv.containsKey("KEY_PASSWORD")) {
                            add("--key-pass")
                            add("env:KEY_PASSWORD")
                        }
                    }
                    add("--out")
                    add(outputFile.absolutePath)
                    add(alignedApk.absolutePath)
                }
                steps.add(
                    DirectBuildStepPlan(
                        stepNumber = stepNo++,
                        name = "Sign APK (apksigner v2/v3)",
                        command = signCmd,
                        environment = signingEnv
                    )
                )
            }

            return DirectBuildPlan(
                target = request.target,
                workDir = workDir,
                linkedResZip = linkedResZip,
                dexDir = dexDir,
                intermediatePackageFile = intermediatePackageFile,
                outputFile = outputFile,
                steps = steps,
                secretsToRedact = secrets,
                preflightErrors = preflightErrors
            )
        }

        fun formatRedactedCommand(command: List<String>, secrets: List<String>): String {
            return BuildCommandBuilder.redactSecrets(command.joinToString(" "), secrets)
        }

        /**
         * Verifies Google Play Store compliance for built artifacts:
         * - targetSdk >= 36
         * - Signed artifact
         * - 16 KB ELF page alignment on any bundled `.so` native libraries
         */
        fun verifyPlayStoreCompliance(
            artifactFile: File,
            targetSdk: Int,
            isSigned: Boolean
        ): PlayStoreComplianceReport {
            val targetSdkOk = targetSdk >= MIN_PLAY_STORE_TARGET_SDK
            val elfReport = ElfAlignmentChecker.inspectArchive(artifactFile)
            val elfOk = elfReport.isCompliant16Kb
            val ready = targetSdkOk && isSigned && elfOk

            val issuesEn = ArrayList<String>()
            val issuesOdia = ArrayList<String>()
            if (!targetSdkOk) {
                issuesEn.add("targetSdk is $targetSdk (Google Play requires >= $MIN_PLAY_STORE_TARGET_SDK)")
                issuesOdia.add("targetSdk $targetSdk ଅଛି (Play Store ପାଇଁ >= $MIN_PLAY_STORE_TARGET_SDK ଦରକାର)")
            }
            if (!isSigned) {
                issuesEn.add("artifact is not signed with a release keystore")
                issuesOdia.add("ଫାଇଲ୍ ରିଲିଜ୍ Keystore ରେ ସାଇନ୍ ହୋଇନାହିଁ")
            }
            if (!elfOk) {
                issuesEn.add("unaligned 16 KB native libs: ${elfReport.unalignedLibraries.joinToString()}")
                issuesOdia.add("16 KB ଆଲାଇନ୍ ନ ଥିବା .so ଫାଇଲ୍ ମିଳିଲା")
            }

            val summaryEn = if (ready) {
                "Play Store Compliant: targetSdk $targetSdk, signed, 16 KB ELF PASS (${elfReport.checkedLibraries.size} native libs)."
            } else {
                "Play Store Check Warning: ${issuesEn.joinToString("; ")}."
            }
            val summaryOdia = if (ready) {
                "Play Store ପାଇଁ ସମ୍ପୂର୍ଣ୍ଣ ପ୍ରସ୍ତୁତ: targetSdk $targetSdk, ସାଇନ୍ OK, 16 KB ELF PASS।"
            } else {
                "Play Store ଚେତାବନୀ: ${issuesOdia.joinToString("; ")}।"
            }

            return PlayStoreComplianceReport(
                targetSdkOk = targetSdkOk,
                targetSdk = targetSdk,
                isSigned = isSigned,
                elf16KbAligned = elfOk,
                checkedNativeLibs = elfReport.checkedLibraries.size,
                isPlayStoreReady = ready,
                summaryEn = summaryEn,
                summaryOdia = summaryOdia
            )
        }

        /**
         * Merges `aapt2 link` binary resources archive with compiled `classes*.dex` and optional `assets/`
         * into an unaligned `.apk` ready for `zipalign` + `apksigner`.
         */
        fun assembleApkZip(
            linkedResourcesApk: File,
            dexDir: File,
            assetsDir: File?,
            outApk: File
        ) {
            outApk.parentFile?.mkdirs()
            val addedNames = HashSet<String>()
            ZipOutputStream(BufferedOutputStream(FileOutputStream(outApk))).use { zos ->
                if (linkedResourcesApk.exists()) {
                    copyZipEntries(linkedResourcesApk, zos, addedNames) { it }
                }
                dexDir.listFiles()
                    ?.filter { it.isFile && it.extension.equals("dex", ignoreCase = true) }
                    ?.sortedBy { it.name }
                    ?.forEach { dexFile ->
                        writeFileEntry(zos, dexFile.name, dexFile, addedNames)
                    }
                if (assetsDir != null && assetsDir.exists() && assetsDir.isDirectory) {
                    assetsDir.walkTopDown().filter { it.isFile }.forEach { asset ->
                        val rel = asset.relativeTo(assetsDir).path.replace('\\', '/')
                        writeFileEntry(zos, "assets/$rel", asset, addedNames)
                    }
                }
            }
        }

        /**
         * Assembles a valid `bundletool build-bundle` module archive (`base.zip`):
         * - `manifest/AndroidManifest.xml` (moved from proto root `AndroidManifest.xml`)
         * - `resources.pb`
         * - `res/...`
         * - `dex/classes*.dex`
         * - optional `assets/...`
         */
        fun assembleAabBaseModuleZip(
            linkedProtoApk: File,
            dexDir: File,
            assetsDir: File?,
            outBaseZip: File
        ) {
            outBaseZip.parentFile?.mkdirs()
            val addedNames = HashSet<String>()
            ZipOutputStream(BufferedOutputStream(FileOutputStream(outBaseZip))).use { zos ->
                if (linkedProtoApk.exists()) {
                    copyZipEntries(linkedProtoApk, zos, addedNames) { entryName ->
                        when {
                            entryName == "AndroidManifest.xml" -> "manifest/AndroidManifest.xml"
                            entryName.startsWith("META-INF/") -> null
                            else -> entryName
                        }
                    }
                }
                dexDir.listFiles()
                    ?.filter { it.isFile && it.extension.equals("dex", ignoreCase = true) }
                    ?.sortedBy { it.name }
                    ?.forEach { dexFile ->
                        writeFileEntry(zos, "dex/${dexFile.name}", dexFile, addedNames)
                    }
                if (assetsDir != null && assetsDir.exists() && assetsDir.isDirectory) {
                    assetsDir.walkTopDown().filter { it.isFile }.forEach { asset ->
                        val rel = asset.relativeTo(assetsDir).path.replace('\\', '/')
                        writeFileEntry(zos, "assets/$rel", asset, addedNames)
                    }
                }
            }
        }

        private fun copyZipEntries(
            sourceZip: File,
            zos: ZipOutputStream,
            addedNames: MutableSet<String>,
            remapName: (String) -> String?
        ) {
            val buf = ByteArray(16_384)
            ZipInputStream(BufferedInputStream(FileInputStream(sourceZip))).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        val mapped = remapName(entry.name)
                        if (mapped != null && addedNames.add(mapped)) {
                            zos.putNextEntry(ZipEntry(mapped))
                            var read = zis.read(buf)
                            while (read != -1) {
                                zos.write(buf, 0, read)
                                read = zis.read(buf)
                            }
                            zos.closeEntry()
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        }

        private fun writeFileEntry(
            zos: ZipOutputStream,
            entryName: String,
            file: File,
            addedNames: MutableSet<String>
        ) {
            if (!addedNames.add(entryName)) return
            val buf = ByteArray(16_384)
            zos.putNextEntry(ZipEntry(entryName))
            BufferedInputStream(FileInputStream(file)).use { bis ->
                var read = bis.read(buf)
                while (read != -1) {
                    zos.write(buf, 0, read)
                    read = bis.read(buf)
                }
            }
            zos.closeEntry()
        }
    }
}
