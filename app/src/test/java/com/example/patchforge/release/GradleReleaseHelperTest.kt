package com.example.patchforge.release

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GradleReleaseHelperTest {

    private val sampleGradleKts = """
        android {
            namespace = "com.demo.app"
            compileSdk = 36

            defaultConfig {
                applicationId = "com.demo.releaseapp"
                minSdk = 26
                targetSdk = 34
                versionCode = 7
                versionName = "1.2.3"
            }
        }
    """.trimIndent()

    @Test
    fun `parses gradle fields and detects targetSdk below 36 and missing signing`() {
        val info = GradleReleaseHelper.parse("app/build.gradle.kts", sampleGradleKts)
        assertEquals("com.demo.releaseapp", info.applicationId)
        assertEquals(7, info.versionCode)
        assertEquals("1.2.3", info.versionName)
        assertEquals(26, info.minSdk)
        assertEquals(34, info.targetSdk)

        val checks = GradleReleaseHelper.evaluateGuardrails(
            info = info,
            initialApplicationId = "com.demo.original",
            hasLocalKeystoreConfigured = false
        )

        val sdkCheck = checks.first { it.id == "target_sdk" }
        assertEquals(GuardrailSeverity.WARNING, sdkCheck.severity)
        assertTrue(sdkCheck.title.contains("targetSdk < 36"))

        val appIdCheck = checks.first { it.id == "app_id" }
        assertEquals(GuardrailSeverity.ERROR, appIdCheck.severity)

        val signingCheck = checks.first { it.id == "signing" }
        assertEquals(GuardrailSeverity.WARNING, signingCheck.severity)
    }

    @Test
    fun `bumps versionCode and versionName surgically with diff preview`() {
        val preview = GradleReleaseHelper.buildVersionBumpPreview(
            gradleFilePath = "app/build.gradle.kts",
            content = sampleGradleKts,
            newVersionCode = 8,
            newVersionName = "1.2.4"
        )
        assertNotNull(preview)
        val nonNullPreview = preview!!
        assertEquals(7, nonNullPreview.oldVersionCode)
        assertEquals(8, nonNullPreview.newVersionCode)
        assertEquals("1.2.3", nonNullPreview.oldVersionName)
        assertEquals("1.2.4", nonNullPreview.newVersionName)
        assertEquals(2, nonNullPreview.changedLinesPreview.size)
        assertTrue(nonNullPreview.updatedContent.contains("versionCode = 8"))
        assertTrue(nonNullPreview.updatedContent.contains("versionName = \"1.2.4\""))
        assertTrue(nonNullPreview.updatedContent.contains("applicationId = \"com.demo.releaseapp\""))
    }
}
