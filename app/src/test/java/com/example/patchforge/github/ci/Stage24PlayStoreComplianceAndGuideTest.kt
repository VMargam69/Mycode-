package com.example.patchforge.github.ci

import com.example.patchforge.guide.GuideLanguage
import com.example.patchforge.guide.GuideScreenId
import com.example.patchforge.guide.StepByStepGuideCatalog
import com.example.patchforge.ui.i18n.IdeStrKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileOutputStream
import java.text.Normalizer
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class Stage24PlayStoreComplianceAndGuideTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun createProject(
        gradleContent: String,
        manifestContent: String? = null,
        cmakeContent: String? = null
    ): File {
        val root = tempFolder.newFolder("proj_${System.nanoTime()}")
        val appDir = File(root, "app").apply { mkdirs() }
        File(appDir, "build.gradle.kts").writeText(gradleContent)
        if (manifestContent != null) {
            val mainDir = File(appDir, "src/main").apply { mkdirs() }
            File(mainDir, "AndroidManifest.xml").writeText(manifestContent)
        }
        if (cmakeContent != null) {
            val cppDir = File(appDir, "src/main/cpp").apply { mkdirs() }
            File(cppDir, "CMakeLists.txt").writeText(cmakeContent)
        }
        return root
    }

    @Test
    fun targetSdkParsing_handles34Fail35Pass36Pass() {
        val p34 = createProject(
            """
            android {
                defaultConfig {
                    applicationId = "com.example.test"
                    targetSdk = 34
                    versionCode = 1
                    versionName = "1.0"
                }
            }
            """.trimIndent()
        )
        val r34 = PlayStoreAabComplianceChecker.inspect(p34)
        val item34 = r34.items.first { it.ruleId == PlayComplianceRuleId.TARGET_SDK_35_PLUS }
        assertEquals(PlayComplianceStatus.FAIL, item34.status)
        assertFalse(r34.isPlayStoreReady)

        val p35 = createProject(
            """
            android {
                defaultConfig {
                    applicationId = "com.example.test"
                    targetSdkVersion 35
                    versionCode 2
                    versionName "1.1"
                }
            }
            """.trimIndent()
        )
        val r35 = PlayStoreAabComplianceChecker.inspect(p35)
        assertEquals(PlayComplianceStatus.PASS, r35.items.first { it.ruleId == PlayComplianceRuleId.TARGET_SDK_35_PLUS }.status)

        val p36 = createProject(
            """
            android {
                defaultConfig {
                    applicationId = "com.example.test"
                    targetSdk.set(36)
                    versionCode = 3
                    versionName = "1.2"
                }
            }
            """.trimIndent()
        )
        val r36 = PlayStoreAabComplianceChecker.inspect(p36)
        assertEquals(PlayComplianceStatus.PASS, r36.items.first { it.ruleId == PlayComplianceRuleId.TARGET_SDK_35_PLUS }.status)
    }

    @Test
    fun releaseModeAndVersionCode_flagsDebuggableAndNonIncrementedVersion() {
        val debugRelease = createProject(
            """
            android {
                defaultConfig {
                    applicationId = "com.example.app"
                    targetSdk = 36
                    versionCode = 5
                    versionName = "1.0.5"
                }
                buildTypes {
                    release {
                        isDebuggable = true
                    }
                }
            }
            """.trimIndent()
        )
        val rDebug = PlayStoreAabComplianceChecker.inspect(debugRelease)
        assertEquals(
            PlayComplianceStatus.FAIL,
            rDebug.items.first { it.ruleId == PlayComplianceRuleId.RELEASE_MODE_AND_VERSION_CODE }.status
        )

        val cleanRelease = createProject(
            """
            android {
                defaultConfig {
                    applicationId = "com.example.app"
                    targetSdk = 36
                    versionCode = 5
                    versionName = "1.0.5"
                }
                buildTypes {
                    release {
                        isDebuggable = false
                    }
                }
            }
            """.trimIndent()
        )
        val rSameVersion = PlayStoreAabComplianceChecker.inspect(cleanRelease, previousVersionCode = 5)
        assertEquals(
            PlayComplianceStatus.FAIL,
            rSameVersion.items.first { it.ruleId == PlayComplianceRuleId.RELEASE_MODE_AND_VERSION_CODE }.status
        )

        val rBumped = PlayStoreAabComplianceChecker.inspect(cleanRelease, previousVersionCode = 4)
        assertEquals(
            PlayComplianceStatus.PASS,
            rBumped.items.first { it.ruleId == PlayComplianceRuleId.RELEASE_MODE_AND_VERSION_CODE }.status
        )
    }

    @Test
    fun permissionsAudit_flagsSensitiveAndPassesCleanManifest() {
        val risky = createProject(
            gradleContent = """
                android { defaultConfig { applicationId = "com.a.b"; targetSdk = 36; versionCode = 1 } }
            """.trimIndent(),
            manifestContent = """
                <manifest xmlns:android="http://schemas.android.com/apk/res/android">
                    <uses-permission android:name="android.permission.REQUEST_INSTALL_PACKAGES" />
                    <uses-permission android:name="android.permission.MANAGE_EXTERNAL_STORAGE" />
                </manifest>
            """.trimIndent()
        )
        val rRisky = PlayStoreAabComplianceChecker.inspect(risky)
        val riskyItem = rRisky.items.first { it.ruleId == PlayComplianceRuleId.CLEAN_PERMISSIONS_AUDIT }
        assertEquals(PlayComplianceStatus.WARN, riskyItem.status)
        assertTrue(riskyItem.detailEn.contains("REQUEST_INSTALL_PACKAGES"))

        val clean = createProject(
            gradleContent = """
                android { defaultConfig { applicationId = "com.a.b"; targetSdk = 36; versionCode = 1 } }
            """.trimIndent(),
            manifestContent = """
                <manifest xmlns:android="http://schemas.android.com/apk/res/android">
                    <uses-permission android:name="android.permission.INTERNET" />
                </manifest>
            """.trimIndent()
        )
        val rClean = PlayStoreAabComplianceChecker.inspect(clean)
        assertEquals(
            PlayComplianceStatus.PASS,
            rClean.items.first { it.ruleId == PlayComplianceRuleId.CLEAN_PERMISSIONS_AUDIT }.status
        )
    }

    @Test
    fun ndk16KbCheck_warnsWithoutFlagAndPassesWithFlag() {
        val missingFlag = createProject(
            gradleContent = """android { defaultConfig { applicationId = "com.a.b"; targetSdk = 36; versionCode = 1 } }""",
            cmakeContent = """cmake_minimum_required(VERSION 3.22.1)"""
        )
        assertEquals(
            PlayComplianceStatus.WARN,
            PlayStoreAabComplianceChecker.inspect(missingFlag)
                .items.first { it.ruleId == PlayComplianceRuleId.ARM64_AND_16KB_ALIGNMENT }.status
        )

        val withFlag = createProject(
            gradleContent = """android { defaultConfig { applicationId = "com.a.b"; targetSdk = 36; versionCode = 1 } }""",
            cmakeContent = """target_link_options(app PRIVATE "-Wl,-z,max-page-size=16384")"""
        )
        assertEquals(
            PlayComplianceStatus.PASS,
            PlayStoreAabComplianceChecker.inspect(withFlag)
                .items.first { it.ruleId == PlayComplianceRuleId.ARM64_AND_16KB_ALIGNMENT }.status
        )
    }

    @Test
    fun signingCheck_distinguishesDebugAndUploadKeystoreAndAabSignature() {
        val debugProj = createProject(
            """
            android {
                defaultConfig { applicationId = "com.a.b"; targetSdk = 36; versionCode = 1 }
                buildTypes {
                    release { signingConfig = signingConfigs.getByName("debug") }
                }
            }
            """.trimIndent()
        )
        assertEquals(
            PlayComplianceStatus.FAIL,
            PlayStoreAabComplianceChecker.inspect(debugProj)
                .items.first { it.ruleId == PlayComplianceRuleId.UPLOAD_KEYSTORE_SIGNING }.status
        )

        val configuredProj = createProject(
            """
            android { defaultConfig { applicationId = "com.a.b"; targetSdk = 36; versionCode = 1 } }
            """.trimIndent()
        )
        assertEquals(
            PlayComplianceStatus.PASS,
            PlayStoreAabComplianceChecker.inspect(configuredProj, hasKeystoreConfigured = true)
                .items.first { it.ruleId == PlayComplianceRuleId.UPLOAD_KEYSTORE_SIGNING }.status
        )

        // Unsigned .aab fails signing check
        val unsignedAab = tempFolder.newFile("unsigned.aab")
        ZipOutputStream(FileOutputStream(unsignedAab)).use { zos ->
            zos.putNextEntry(ZipEntry("base/manifest/AndroidManifest.xml"))
            zos.write("<manifest/>".toByteArray())
            zos.closeEntry()
        }
        assertEquals(
            PlayComplianceStatus.FAIL,
            PlayStoreAabComplianceChecker.inspect(configuredProj, artifactFile = unsignedAab)
                .items.first { it.ruleId == PlayComplianceRuleId.UPLOAD_KEYSTORE_SIGNING }.status
        )

        // Signed .aab with upload RSA passes
        val signedAab = tempFolder.newFile("signed.aab")
        ZipOutputStream(FileOutputStream(signedAab)).use { zos ->
            zos.putNextEntry(ZipEntry("META-INF/UPLOAD.SF"))
            zos.write("Signature-Version: 1.0".toByteArray())
            zos.closeEntry()
            zos.putNextEntry(ZipEntry("META-INF/UPLOAD.RSA"))
            zos.write(byteArrayOf(0x30, 0x01))
            zos.closeEntry()
        }
        val reportSigned = PlayStoreAabComplianceChecker.inspect(configuredProj, artifactFile = signedAab)
        assertEquals(
            PlayComplianceStatus.PASS,
            reportSigned.items.first { it.ruleId == PlayComplianceRuleId.UPLOAD_KEYSTORE_SIGNING }.status
        )
        assertTrue(reportSigned.summaryBadge(GuideLanguage.ENGLISH).isNotBlank())
    }

    @Test
    fun stage24GuideAndStrings_areBilingualOdiaNfcWithZeroEmojis() {
        val stage24Keys = IdeStrKey.entries.filter { it.name.startsWith("PLAY_GUIDE_") }
        assertTrue("Expected Stage 24 IdeStrKey entries", stage24Keys.size >= 15)
        for (k in stage24Keys) {
            assertTrue("${k.name} en blank", k.en.isNotBlank())
            assertTrue("${k.name} odia blank", k.odia.isNotBlank())
            assertTrue("${k.name} odia missing script chars", k.odia.any { it in '\u0B00'..'\u0B7F' })
            assertEquals("${k.name} odia not NFC", Normalizer.normalize(k.odia, Normalizer.Form.NFC), k.odia)
            assertFalse("${k.name} contains surrogate emoji", k.en.any { it.isSurrogate() } || k.odia.any { it.isSurrogate() })
        }

        val guide = StepByStepGuideCatalog.getGuide(GuideScreenId.PLAY_STORE_GUIDE)
        assertEquals(3, guide.steps.size)
        assertTrue(guide.titleOdia.any { it in '\u0B00'..'\u0B7F' })
        assertEquals(Normalizer.normalize(guide.titleOdia, Normalizer.Form.NFC), guide.titleOdia)
    }
}
