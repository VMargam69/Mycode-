package com.example.patchforge.guide

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ErrorDiagnosticsFormatterTest {

    @Test
    fun formatForGemini_buildsStructuredBundleAndScrubsAllSecrets() {
        val rawStorePass = "SuperSecretStorePass99!"
        val rawKeyPass = "MyKeyPass777#"
        val rawPat = "ghp_AbCdEfGhIjKlMnOpQrStUvWxYz1234567890"
        val rawFineGrainedPat = "github_pat_11ABCDEF1234567890_secretTokenVal"
        val rawBearer = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.payload.sig"
        val rawExtraSecret = "CustomUploadAliasSecret42"

        val bundle = ErrorDiagnosticsFormatter.formatForGemini(
            sourceType = ErrorSourceType.BUILD,
            projectName = "PatchForgeDemo",
            activeFilePath = "app/src/main/java/com/example/MainActivity.kt",
            activeLine = 84,
            buildMode = "Local Offline ARM64",
            targetSdk = 36,
            rawErrorLines = listOf(
                "e: file:///app/MainActivity.kt:84:12 Unresolved reference: FooBar",
                "Executing: ./gradlew bundleRelease -Pandroid.injected.signing.store.password=$rawStorePass",
                "signingConfig storePassword=$rawStorePass keyPassword=$rawKeyPass",
                "Authorization: Bearer $rawBearer",
                "GitHub token=$rawPat backup=$rawFineGrainedPat",
                "Extra context containing $rawExtraSecret"
            ),
            extraSecretsToScrub = listOf(rawExtraSecret)
        )

        assertTrue(bundle.contains("PatchForge IDE Diagnostic Bundle"))
        assertTrue(bundle.contains("PatchForgeDemo"))
        assertTrue(bundle.contains("MainActivity.kt:84"))
        assertTrue(bundle.contains("Target SDK:** 36"))
        assertTrue(bundle.contains("Missing Import or Renamed Symbol"))
        assertTrue(bundle.contains("Unresolved reference: FooBar"))

        // Strict zero-secret leakage assertions
        assertFalse("Store password leaked!", bundle.contains(rawStorePass))
        assertFalse("Key password leaked!", bundle.contains(rawKeyPass))
        assertFalse("Classic GitHub PAT leaked!", bundle.contains(rawPat))
        assertFalse("Fine-grained GitHub PAT leaked!", bundle.contains(rawFineGrainedPat))
        assertFalse("Bearer token leaked!", bundle.contains(rawBearer))
        assertFalse("Extra secret leaked!", bundle.contains(rawExtraSecret))
    }

    @Test
    fun diagnosePlainLanguage_returnsBilingualOdiaAndEnglishGuidance() {
        val elfHint = ErrorDiagnosticsFormatter.diagnosePlainLanguage(
            sourceType = ErrorSourceType.BUILD,
            rawErrorText = "ELF binary libfoo.so failed 16 KB alignment check (max-page-size=16384 missing)"
        )
        assertTrue(elfHint.titleEn.contains("16 KB"))
        assertTrue(elfHint.titleOdia.any { it in '\u0B00'..'\u0B7F' })

        val crashHint = ErrorDiagnosticsFormatter.diagnosePlainLanguage(
            sourceType = ErrorSourceType.LOGCAT_CRASH,
            rawErrorText = "FATAL EXCEPTION: main java.lang.NullPointerException"
        )
        assertTrue(crashHint.titleEn.contains("Crash"))
        assertTrue(crashHint.explanationOdia.any { it in '\u0B00'..'\u0B7F' })
    }
}
