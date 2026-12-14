package com.example.patchforge.plugin.directbuild

import com.example.patchforge.plugin.toolchain.ToolchainManager
import com.example.patchforge.plugin.toolchain.ToolchainSlot
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.text.Normalizer
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

class DirectLightweightBuildTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun createPureJavaAndroidProject(): File {
        val projectDir = tempFolder.newFolder("pure_java_app")
        File(projectDir, "app/src/main/res/values").mkdirs()
        File(projectDir, "app/src/main/java/com/demo/app").mkdirs()
        File(projectDir, "app/src/main/AndroidManifest.xml").writeText(
            """
            <manifest xmlns:android="http://schemas.android.com/apk/res/android" package="com.demo.app">
                <application android:label="Demo" />
            </manifest>
            """.trimIndent()
        )
        File(projectDir, "app/src/main/res/values/strings.xml").writeText(
            """<resources><string name="app_name">Demo</string></resources>"""
        )
        File(projectDir, "app/src/main/java/com/demo/app/MainActivity.java").writeText(
            """
            package com.demo.app;
            import android.app.Activity;
            public class MainActivity extends Activity {}
            """.trimIndent()
        )
        File(projectDir, "app/build.gradle.kts").writeText(
            """
            android {
                namespace = "com.demo.app"
                compileSdk = 36
                defaultConfig {
                    applicationId = "com.demo.app"
                    minSdk = 26
                    targetSdk = 36
                }
            }
            """.trimIndent()
        )
        return projectDir
    }

    private fun createFakeToolchainPaths(): DirectBuildToolchainPaths {
        val root = tempFolder.newFolder("fake_tools")
        fun touch(rel: String): String {
            val f = File(root, rel)
            f.parentFile?.mkdirs()
            f.writeText("stub")
            return f.absolutePath
        }
        return DirectBuildToolchainPaths(
            javaBin = touch("jdk/bin/java"),
            javacBin = touch("jdk/bin/javac"),
            jarsignerBin = touch("jdk/bin/jarsigner"),
            kotlincBin = touch("kotlin/bin/kotlinc"),
            aapt2Bin = touch("sdk/build-tools/36.0.0/aapt2"),
            d8Bin = touch("sdk/build-tools/36.0.0/d8"),
            r8Jar = touch("sdk/build-tools/36.0.0/lib/d8.jar"),
            zipalignBin = touch("sdk/build-tools/36.0.0/zipalign"),
            apksignerBin = touch("sdk/build-tools/36.0.0/apksigner"),
            androidJar = touch("sdk/platforms/android-36/android.jar"),
            bundletoolJar = touch("bundletool/bundletool-all.jar")
        )
    }

    @Test
    fun eligibilityAnalyzer_pureJavaAndStandaloneKotlinProjectsAreEligible() {
        val projectDir = createPureJavaAndroidProject()
        val javaResult = DirectBuildEligibilityAnalyzer.analyze(projectDir)

        assertEquals(DirectBuildEligibilityStatus.ELIGIBLE_DIRECT_FAST, javaResult.status)
        assertTrue(javaResult.isEligible)
        assertTrue(javaResult.hasJavaSources)
        assertFalse(javaResult.hasKotlinSources)
        assertEquals(36, javaResult.detectedTargetSdk)
        assertEquals(26, javaResult.detectedMinSdk)
        assertTrue(javaResult.blockers.isEmpty())
        assertTrue(Normalizer.isNormalized(javaResult.summaryOdia, Normalizer.Form.NFC))
        assertTrue(javaResult.summaryOdia.any { it in '\u0B00'..'\u0B7F' })

        // Add a standalone Kotlin file (no Compose / no external Maven deps)
        val ktFile = File(projectDir, "app/src/main/kotlin/com/demo/app/Helper.kt")
        ktFile.parentFile?.mkdirs()
        ktFile.writeText("package com.demo.app\nfun greet(): String = \"Namaskar\"")

        val ktResult = DirectBuildEligibilityAnalyzer.analyze(projectDir)
        assertEquals(DirectBuildEligibilityStatus.ELIGIBLE_DIRECT_FAST, ktResult.status)
        assertTrue(ktResult.hasKotlinSources)
        assertTrue(ktResult.blockers.isEmpty())
    }

    @Test
    fun eligibilityAnalyzer_detectsComposeNdkRoomAndRemoteMavenDependenciesHonestly() {
        val projectDir = createPureJavaAndroidProject()
        File(projectDir, "app/src/main/cpp").mkdirs()
        File(projectDir, "app/src/main/cpp/CMakeLists.txt").writeText("cmake_minimum_required(VERSION 3.22)")
        File(projectDir, "app/build.gradle.kts").writeText(
            """
            plugins {
                id("com.google.devtools.ksp")
                id("org.jetbrains.kotlin.plugin.compose")
            }
            android {
                compileSdk = 36
                buildFeatures { compose = true }
            }
            dependencies {
                implementation("androidx.compose.material3:material3:1.3.1")
                implementation("androidx.room:room-runtime:2.6.1")
                ksp("androidx.room:room-compiler:2.6.1")
            }
            """.trimIndent()
        )

        val result = DirectBuildEligibilityAnalyzer.analyze(projectDir)
        assertEquals(DirectBuildEligibilityStatus.NEEDS_GRADLE_OR_CLOUD, result.status)
        assertFalse(result.isEligible)

        val blockerKinds = result.blockers.map { it.kind }.toSet()
        assertTrue(DirectBuildBlockerKind.JETPACK_COMPOSE in blockerKinds)
        assertTrue(DirectBuildBlockerKind.CPP_NDK_CMAKE in blockerKinds)
        assertTrue(DirectBuildBlockerKind.ROOM_OR_ANNOTATION_PROCESSOR in blockerKinds)
        assertTrue(DirectBuildBlockerKind.EXTERNAL_MAVEN_AAR in blockerKinds)

        result.blockers.forEach { blocker ->
            assertTrue(blocker.explanationEn.isNotBlank())
            assertTrue(blocker.explanationOdia.any { it in '\u0B00'..'\u0B7F' })
            assertTrue(Normalizer.isNormalized(blocker.explanationOdia, Normalizer.Form.NFC))
        }
    }

    @Test
    fun directPlayAabPlan_usesProtoFormatBundletoolAndJarsignerNeverApksigner() {
        val projectDir = createPureJavaAndroidProject()
        val keystoreFile = File(tempFolder.root, "release.jks").apply { writeText("ks") }
        val toolchain = createFakeToolchainPaths()

        val request = DirectBuildRequest(
            projectDir = projectDir,
            target = DirectBuildTarget.DIRECT_PLAY_AAB,
            toolchain = toolchain,
            minSdk = 26,
            targetSdk = 36,
            keystorePath = keystoreFile.absolutePath,
            keyAlias = "upload",
            storePassword = "TopSecretStorePassword99!",
            keyPassword = "TopSecretKeyPassword88!",
            hasKotlinSources = false,
            hasJavaSources = true
        )

        val plan = DirectLightweightBuildPipeline.buildPlan(request)
        assertTrue("Expected zero preflight errors: ${plan.preflightErrors}", plan.preflightErrors.isEmpty())
        assertTrue(plan.outputFile.name.endsWith(".aab"))

        val linkStep = plan.steps.first { it.name.contains("AAPT2 Link") }
        assertTrue("AAB aapt2 link must pass --proto-format", "--proto-format" in linkStep.command)

        val bundleStep = plan.steps.first { it.command.contains("build-bundle") }
        assertTrue(bundleStep.command.contains("-jar"))
        assertTrue(bundleStep.command.contains(toolchain.bundletoolJar))
        assertTrue(bundleStep.command.any { it.startsWith("--modules=") })
        assertTrue(bundleStep.command.any { it.startsWith("--output=") })

        val signStep = plan.steps.last()
        assertEquals(toolchain.jarsignerBin, signStep.command.first())
        assertTrue(signStep.command.contains("-sigalg"))
        assertTrue(signStep.command.contains("SHA256withRSA"))
        assertTrue(signStep.command.contains("-digestalg"))
        assertTrue(signStep.command.contains("SHA-256"))
        assertTrue(signStep.command.contains("-storepass:env"))
        assertTrue(signStep.command.contains("-keypass:env"))
        assertEquals("TopSecretStorePassword99!", signStep.environment["STORE_PASSWORD"])
        assertEquals("TopSecretKeyPassword88!", signStep.environment["KEY_PASSWORD"])

        // Strictly NEVER invoke apksigner for .aab
        assertFalse(plan.steps.any { it.command.firstOrNull() == toolchain.apksignerBin })
        // Strictly NEVER pass plaintext passwords as command-line arguments
        plan.steps.forEach { step ->
            val joined = step.command.joinToString(" ")
            assertFalse(joined.contains("TopSecretStorePassword99!"))
            assertFalse(joined.contains("TopSecretKeyPassword88!"))
        }

        // Redaction check
        val redacted = DirectLightweightBuildPipeline.formatRedactedCommand(
            listOf("jarsigner", "TopSecretStorePassword99!", "TopSecretKeyPassword88!"),
            plan.secretsToRedact
        )
        assertFalse(redacted.contains("TopSecretStorePassword99!"))
        assertFalse(redacted.contains("TopSecretKeyPassword88!"))
    }

    @Test
    fun directApkPlan_usesZipalignAndApksignerV2V3NeverJarsigner() {
        val projectDir = createPureJavaAndroidProject()
        val keystoreFile = File(tempFolder.root, "release.jks").apply { writeText("ks") }
        val toolchain = createFakeToolchainPaths()

        val request = DirectBuildRequest(
            projectDir = projectDir,
            target = DirectBuildTarget.DIRECT_RELEASE_APK,
            toolchain = toolchain,
            minSdk = 26,
            targetSdk = 36,
            keystorePath = keystoreFile.absolutePath,
            keyAlias = "upload",
            storePassword = "ApkStorePassword42",
            keyPassword = "ApkKeyPassword42",
            hasKotlinSources = false,
            hasJavaSources = true
        )

        val plan = DirectLightweightBuildPipeline.buildPlan(request)
        assertTrue("Expected zero preflight errors: ${plan.preflightErrors}", plan.preflightErrors.isEmpty())
        assertTrue(plan.outputFile.name.endsWith(".apk"))

        val linkStep = plan.steps.first { it.name.contains("AAPT2 Link") }
        assertFalse("APK aapt2 link must NOT pass --proto-format", "--proto-format" in linkStep.command)

        val zipalignStep = plan.steps.first { it.command.firstOrNull() == toolchain.zipalignBin }
        assertTrue(zipalignStep.command.contains("-p"))
        assertTrue(zipalignStep.command.contains("4"))

        val signStep = plan.steps.last()
        assertEquals(toolchain.apksignerBin, signStep.command.first())
        assertTrue(signStep.command.contains("--v2-signing-enabled"))
        assertTrue(signStep.command.contains("--v3-signing-enabled"))
        assertTrue(signStep.command.contains("env:STORE_PASSWORD"))
        assertTrue(signStep.command.contains("env:KEY_PASSWORD"))

        // Strictly NEVER invoke jarsigner or bundletool for .apk
        assertFalse(plan.steps.any { it.command.firstOrNull() == toolchain.jarsignerBin })
        assertFalse(plan.steps.any { it.command.contains("build-bundle") })
    }

    @Test
    fun assembleAabBaseModuleZip_placesManifestResourcesPbDexAndAssetsInCanonicalBaseLayout() {
        val linkedProto = File(tempFolder.root, "linked-proto.zip")
        ZipOutputStream(FileOutputStream(linkedProto)).use { zos ->
            zos.putNextEntry(ZipEntry("AndroidManifest.xml"))
            zos.write("<manifest/>".toByteArray())
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("resources.pb"))
            zos.write(byteArrayOf(0x0A, 0x0B, 0x0C))
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("res/layout/activity_main.xml"))
            zos.write("<LinearLayout/>".toByteArray())
            zos.closeEntry()
        }

        val dexDir = tempFolder.newFolder("dex_out")
        File(dexDir, "classes.dex").writeBytes(byteArrayOf(0x64, 0x65, 0x78, 0x0A))
        val assetsDir = tempFolder.newFolder("assets_in")
        File(assetsDir, "hello.txt").writeText("Namaskar")

        val baseZip = File(tempFolder.root, "base.zip")
        DirectLightweightBuildPipeline.assembleAabBaseModuleZip(
            linkedProtoApk = linkedProto,
            dexDir = dexDir,
            assetsDir = assetsDir,
            outBaseZip = baseZip
        )

        ZipFile(baseZip).use { zf ->
            val names = zf.entries().toList().map { it.name }.toSet()
            assertTrue("Expected manifest/AndroidManifest.xml in $names", "manifest/AndroidManifest.xml" in names)
            assertTrue("Expected resources.pb in $names", "resources.pb" in names)
            assertTrue("Expected res/layout/activity_main.xml in $names", "res/layout/activity_main.xml" in names)
            assertTrue("Expected dex/classes.dex in $names", "dex/classes.dex" in names)
            assertTrue("Expected assets/hello.txt in $names", "assets/hello.txt" in names)
        }
    }

    @Test
    fun bundletoolSlot_importsOfflineJarWithSha256VerificationAndEnforcesHttps() = runBlocking {
        val toolchainsDir = tempFolder.newFolder("toolchains")
        val manager = ToolchainManager(toolchainsDir)

        assertTrue(ToolchainSlot.BUNDLETOOL_JAR.defaultDownloadUrl.startsWith("https://"))

        // Reject insecure HTTP download URL
        var threwHttpError = false
        try {
            manager.downloadAndInstallOnline(
                slot = ToolchainSlot.BUNDLETOOL_JAR,
                downloadUrl = "http://insecure.example.com/bundletool-all.jar",
                onProgress = { _, _ -> }
            )
        } catch (_: IllegalArgumentException) {
            threwHttpError = true
        }
        assertTrue("Expected HTTP download URL to be rejected", threwHttpError)

        // Import valid local .jar with exact SHA-256 check
        val fakeJarBytes = "PK\u0003\u0004bundletool-fake-jar-content".toByteArray()
        val digest = MessageDigest.getInstance("SHA-256").digest(fakeJarBytes)
            .joinToString("") { "%02x".format(it) }

        val copiedCount = manager.importArchiveStream(
            slot = ToolchainSlot.BUNDLETOOL_JAR,
            fileName = "bundletool-all-1.18.1.jar",
            inputStream = ByteArrayInputStream(fakeJarBytes),
            expectedSha256 = digest
        )

        assertEquals(1, copiedCount)
        assertTrue(manager.inspectSlot(ToolchainSlot.BUNDLETOOL_JAR).isInstalled)
        val resolved = manager.resolveBundletoolJarPath()
        assertNotNull(resolved)
        assertTrue(resolved!!.endsWith("bundletool-all.jar"))
        assertTrue(File(resolved).exists())
    }

    @Test
    fun playStoreComplianceCheck_enforcesTargetSdk36AndSignedStatus() {
        val dummyAab = File(tempFolder.root, "app-release.aab")
        ZipOutputStream(FileOutputStream(dummyAab)).use { zos ->
            zos.putNextEntry(ZipEntry("base/dex/classes.dex"))
            zos.write(byteArrayOf(0x64, 0x65, 0x78))
            zos.closeEntry()
        }

        val lowSdk = DirectLightweightBuildPipeline.verifyPlayStoreCompliance(
            artifactFile = dummyAab,
            targetSdk = 35,
            isSigned = true
        )
        assertFalse(lowSdk.targetSdkOk)
        assertFalse(lowSdk.isPlayStoreReady)

        val ready = DirectLightweightBuildPipeline.verifyPlayStoreCompliance(
            artifactFile = dummyAab,
            targetSdk = 36,
            isSigned = true
        )
        assertTrue(ready.targetSdkOk)
        assertTrue(ready.isSigned)
        assertTrue(ready.elf16KbAligned)
        assertTrue(ready.isPlayStoreReady)
        assertTrue(Normalizer.isNormalized(ready.summaryOdia, Normalizer.Form.NFC))
    }
}
