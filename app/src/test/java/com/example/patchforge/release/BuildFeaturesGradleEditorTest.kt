package com.example.patchforge.release

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BuildFeaturesGradleEditorTest {

    private val sampleGradleKts = """
        plugins {
            id("com.android.application")
        }

        android {
            namespace = "com.example.oldns"
            compileSdk = 36

            defaultConfig {
                applicationId = "com.example.oldapp"
                minSdk = 26
                targetSdk = 36
            }

            signingConfigs {
                create("release") {
                    storeFile = file("keep-me.keystore")
                }
            }

            buildTypes {
                release {
                    isMinifyEnabled = false
                    signingConfig = signingConfigs.getByName("release")
                }
            }

            buildFeatures {
                compose = true
                viewBinding = false
            }
        }

        dependencies {
            implementation("androidx.core:core-ktx:1.15.0")
        }
    """.trimIndent()

    @Test
    fun parsesAndAppliesBuildFeaturesWhilePreservingUnrelatedBlocks() {
        val parsed = BuildFeaturesGradleEditor.parse(sampleGradleKts, javaCiVersion = 17)
        assertEquals("com.example.oldapp", parsed.applicationId)
        assertEquals("com.example.oldns", parsed.namespace)
        assertFalse(parsed.viewBinding)
        assertFalse(parsed.dataBinding)
        assertFalse(parsed.multiDexEnabled)
        assertFalse(parsed.releaseMinifyEnabled)

        val desired = BuildFeaturesConfig(
            applicationId = "com.patchforge.studio",
            namespace = "com.patchforge.ns",
            javaCiVersion = 21,
            viewBinding = true,
            dataBinding = true,
            multiDexEnabled = true,
            releaseMinifyEnabled = true
        )

        val updated = BuildFeaturesGradleEditor.applyUpdates(sampleGradleKts, desired, isKotlinDsl = true)
            .getOrThrow()

        assertTrue(updated.contains("""applicationId = "com.patchforge.studio""""))
        assertTrue(updated.contains("""namespace = "com.patchforge.ns""""))
        assertTrue(updated.contains("viewBinding = true"))
        assertTrue(updated.contains("dataBinding = true"))
        assertTrue(updated.contains("multiDexEnabled = true"))
        assertTrue(updated.contains("isMinifyEnabled = true"))

        // Preserve unrelated signingConfigs, compose flag, and dependencies untouched
        assertTrue(updated.contains("""storeFile = file("keep-me.keystore")"""))
        assertTrue(updated.contains("compose = true"))
        assertTrue(updated.contains("""implementation("androidx.core:core-ktx:1.15.0")"""))

        val reparsed = BuildFeaturesGradleEditor.parse(updated, javaCiVersion = 21)
        assertEquals(desired, reparsed)
    }

    @Test
    fun validatesPackageNamesAndRejectsInvalidIdentifiers() {
        assertTrue(BuildFeaturesGradleEditor.isValidAndroidPackageName("com.example.app"))
        assertTrue(BuildFeaturesGradleEditor.isValidAndroidPackageName("org.patchforge.ide_v2"))

        assertFalse(BuildFeaturesGradleEditor.isValidAndroidPackageName("bad"))
        assertFalse(BuildFeaturesGradleEditor.isValidAndroidPackageName("com.123.app"))
        assertFalse(BuildFeaturesGradleEditor.isValidAndroidPackageName("com.class.app"))
        assertFalse(BuildFeaturesGradleEditor.isValidAndroidPackageName("com..app"))

        val badAppIdResult = BuildFeaturesGradleEditor.applyUpdates(
            sampleGradleKts,
            BuildFeaturesConfig(applicationId = "com.class.bad", namespace = "com.example.ok")
        )
        assertTrue(badAppIdResult.isFailure)

        val badNamespaceResult = BuildFeaturesGradleEditor.applyUpdates(
            sampleGradleKts,
            BuildFeaturesConfig(applicationId = "com.example.ok", namespace = "invalid_single_segment")
        )
        assertTrue(badNamespaceResult.isFailure)
    }
}
