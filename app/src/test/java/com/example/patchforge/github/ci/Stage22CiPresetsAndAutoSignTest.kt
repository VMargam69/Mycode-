package com.example.patchforge.github.ci

import com.example.patchforge.github.GitHubCiManager
import com.example.patchforge.github.sync.GitSyncIgnoreFilter
import com.example.patchforge.storage.SafSyncFilter
import com.example.patchforge.ui.i18n.IdeStrKey
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.security.cert.X509Certificate
import java.text.Normalizer
import java.util.Base64
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.Rule

class Stage22CiPresetsAndAutoSignTest {

    @get:Rule
    val tempDir = TemporaryFolder()

    @Test
    fun workflowPresetEngine_inspectsWorkspaceAndGeneratesValidYaml() {
        val ws = tempDir.newFolder("sample-ws")
        File(ws, "gradle/wrapper").mkdirs()
        File(ws, "gradle/wrapper/gradle-wrapper.properties").writeText(
            "distributionUrl=https\\://services.gradle.org/distributions/gradle-8.11.1-bin.zip\n",
            StandardCharsets.UTF_8
        )
        File(ws, "app").mkdirs()
        File(ws, "app/build.gradle.kts").writeText(
            """
            android {
                defaultConfig {
                    applicationId = "com.example.mycoolapp"
                }
                buildTypes {
                    create("previewRelease") { }
                }
            }
            """.trimIndent(),
            StandardCharsets.UTF_8
        )

        val meta = GitHubWorkflowPresetEngine.inspectWorkspace(ws, "My Cool App", "develop")
        assertEquals("8.11.1", meta.gradleVersion)
        assertEquals("com.example.mycoolapp", meta.applicationId)
        assertTrue(meta.hasPreviewReleaseBuildType)
        assertEquals("develop", meta.branchName)

        // 1. Auto APK + GitHub Release
        val apkYaml = GitHubWorkflowPresetEngine.generateYaml(CiWorkflowPreset.AUTO_APK_RELEASE, meta)
        assertTrue(apkYaml.contains("java-version: '21'"))
        assertTrue(apkYaml.contains("gradle-version: '8.11.1'"))
        assertTrue(apkYaml.contains(":app:assemblePreviewRelease"))
        assertTrue(apkYaml.contains("0x4000"))
        assertTrue(apkYaml.contains("gh release create"))

        // 2. Signed Play Store .aab (no upload)
        val aabYaml = GitHubWorkflowPresetEngine.generateYaml(CiWorkflowPreset.PLAYSTORE_SIGNED_AAB, meta)
        assertTrue(aabYaml.contains("bundleRelease"))
        assertTrue(aabYaml.contains("jarsigner -verify"))
        assertTrue(aabYaml.contains("if: always()"))
        assertTrue(aabYaml.contains("secrets.KEYSTORE_BASE64"))
        assertFalse(aabYaml.contains("r0adkll/upload-google-play"))

        // 3. Play Store Auto-Upload Internal Track
        val uploadYaml = GitHubWorkflowPresetEngine.generateYaml(CiWorkflowPreset.PLAYSTORE_AUTO_UPLOAD, meta)
        assertTrue(uploadYaml.contains("r0adkll/upload-google-play@v1"))
        assertTrue(uploadYaml.contains("packageName: com.example.mycoolapp"))
        assertTrue(uploadYaml.contains("track: internal"))
        assertTrue(uploadYaml.contains("status: draft"))
        assertTrue(uploadYaml.contains("if: always()"))

        // Write and detect
        assertTrue(GitHubWorkflowPresetEngine.detectInstalledPresets(ws).isEmpty())
        GitHubWorkflowPresetEngine.writePresetToWorkspace(ws, CiWorkflowPreset.AUTO_APK_RELEASE, meta)
        GitHubWorkflowPresetEngine.writePresetToWorkspace(ws, CiWorkflowPreset.PLAYSTORE_AUTO_UPLOAD, meta)
        val detected = GitHubWorkflowPresetEngine.detectInstalledPresets(ws)
        assertEquals(
            setOf(CiWorkflowPreset.AUTO_APK_RELEASE, CiWorkflowPreset.PLAYSTORE_AUTO_UPLOAD),
            detected
        )
    }

    @Test
    fun workflowPresetEngine_fallsBackToDefaultGradleWhenWrapperMissing() {
        val ws = tempDir.newFolder("empty-ws")
        val meta = GitHubWorkflowPresetEngine.inspectWorkspace(ws, "Starter")
        assertEquals(GitHubWorkflowPresetEngine.DEFAULT_GRADLE_VERSION, meta.gradleVersion)
        assertEquals(GitHubWorkflowPresetEngine.DEFAULT_APPLICATION_ID, meta.applicationId)
        assertFalse(meta.hasPreviewReleaseBuildType)
    }

    @Test
    fun sodiumSealedBox_roundTripsEmptyAsciiOdiaAndBinaryPayloads() {
        val (recipientPk, recipientSk) = SodiumSealedBox.generateKeyPair()
        val payloads = listOf(
            ByteArray(0),
            "SuperSecretKeystorePass!@#2026".toByteArray(StandardCharsets.UTF_8),
            "ନମସ୍କାର ଓଡ଼ିଶା — CodeForge IDE".toByteArray(StandardCharsets.UTF_8),
            ByteArray(4096) { (it * 31 + 7).toByte() }
        )

        for (plain in payloads) {
            val sealed = SodiumSealedBox.seal(plain, recipientPk)
            assertEquals(32 + 16 + plain.size, sealed.size)
            val opened = SodiumSealedBox.sealedOpen(sealed, recipientPk, recipientSk)
            assertArrayEquals(plain, opened)
        }

        val b64Pk = Base64.getEncoder().encodeToString(recipientPk)
        val b64Sealed = SodiumSealedBox.sealBase64("hello-github-actions", b64Pk)
        val decoded = Base64.getDecoder().decode(b64Sealed)
        assertEquals(32 + 16 + "hello-github-actions".length, decoded.size)
        assertEquals(
            "hello-github-actions",
            String(SodiumSealedBox.sealedOpen(decoded, recipientPk, recipientSk), StandardCharsets.UTF_8)
        )
    }

    @Test(expected = SecurityException::class)
    fun sodiumSealedBox_rejectsTamperedCiphertext() {
        val (pk, sk) = SodiumSealedBox.generateKeyPair()
        val sealed = SodiumSealedBox.seal("sensitive-secret".toByteArray(StandardCharsets.UTF_8), pk)
        sealed[sealed.lastIndex] = (sealed[sealed.lastIndex].toInt() xor 0x01).toByte()
        SodiumSealedBox.sealedOpen(sealed, pk, sk)
    }

    @Test(expected = SecurityException::class)
    fun sodiumSealedBox_rejectsWrongSecretKey() {
        val (pk, _) = SodiumSealedBox.generateKeyPair()
        val (otherPk, otherSk) = SodiumSealedBox.generateKeyPair()
        val sealed = SodiumSealedBox.seal("secret-data".toByteArray(StandardCharsets.UTF_8), pk)
        SodiumSealedBox.sealedOpen(sealed, otherPk, otherSk)
    }

    @Test
    fun playStoreAutoSignManager_generatesValidReloadablePkcs12Keystore() {
        val storePass = PlayStoreAutoSignManager.generateStrongPassword(24)
        val keyPass = PlayStoreAutoSignManager.generateStrongPassword(24)
        assertEquals(24, storePass.length)
        assertEquals(24, keyPass.length)
        assertNotEquals(storePass, keyPass)

        val p12Bytes = PlayStoreAutoSignManager.generateUploadKeystorePkcs12(
            alias = "upload",
            storePassword = storePass,
            keyPassword = keyPass,
            commonName = "CodeForge Tester",
            orgName = "CodeForge",
            validityDays = 10000
        )
        assertTrue(p12Bytes.isNotEmpty())

        val ks = KeyStore.getInstance("PKCS12")
        ks.load(ByteArrayInputStream(p12Bytes), storePass.toCharArray())
        assertTrue(ks.containsAlias("upload"))
        val privateKey = ks.getKey("upload", keyPass.toCharArray())
        assertNotNull(privateKey)
        val cert = ks.getCertificate("upload") as X509Certificate
        cert.checkValidity()
        cert.verify(cert.publicKey)
        assertTrue(cert.sigAlgName.contains("SHA256", ignoreCase = true))
    }

    @Test
    fun playStoreAutoSignManager_signingKeyFileConfinementAndPrivateSave() {
        val filesDir = tempDir.newFolder("filesDir")
        val saved = PlayStoreAutoSignManager.savePrivateKeystore(
            filesDir = filesDir,
            projectId = "../../evil/proj:id",
            pkcs12Bytes = byteArrayOf(0x30, 0x03, 0x02, 0x01, 0x03)
        )
        val signingRoot = File(filesDir, "signing_keys").canonicalPath
        assertTrue(saved.canonicalPath.startsWith(signingRoot))
        assertTrue(saved.exists())
        assertEquals(5L, saved.length())
    }

    @Test
    fun playStoreAutoSignManager_uploadsEncryptedSecretsNeverPlaintextAndHandles403() {
        val (pk, sk) = SodiumSealedBox.generateKeyPair()
        val pkB64 = Base64.getEncoder().encodeToString(pk)
        val capturedPutBodies = LinkedHashMap<String, String>()

        val secrets = linkedMapOf(
            PlayStoreAutoSignManager.SECRET_KEYSTORE_BASE64 to "QUFBQkJCQ0ND",
            PlayStoreAutoSignManager.SECRET_KEY_ALIAS to "upload",
            PlayStoreAutoSignManager.SECRET_STORE_PASSWORD to "Str0ng!Pass#987654321",
            PlayStoreAutoSignManager.SECRET_KEY_PASSWORD to "Str0ng!Key#123456789"
        )

        val summary = PlayStoreAutoSignManager.uploadRepositorySecrets(
            owner = "octocat",
            repo = "codeforge-app",
            token = "ghp_testtoken123456",
            secrets = secrets
        ) { method, url, _, body ->
            if (method == "GET" && url.endsWith("/actions/secrets/public-key")) {
                200 to "{\"key_id\":\"424242\",\"key\":\"$pkB64\"}"
            } else if (method == "PUT") {
                capturedPutBodies[url.substringAfterLast('/')] = body.orEmpty()
                201 to ""
            } else {
                404 to "{}"
            }
        }

        assertTrue(summary.allSucceeded)
        assertFalse(summary.permissionDenied)
        assertEquals(4, capturedPutBodies.size)
        secrets.forEach { (name, plain) ->
            val body = capturedPutBodies[name]!!
            assertFalse("Plaintext secret leaked for $name", body.contains(plain))
            assertTrue(body.contains("\"key_id\":\"424242\""))
            val encB64 = Regex("\"encrypted_value\":\"([^\"]+)\"").find(body)!!.groupValues[1]
            val decrypted = String(
                SodiumSealedBox.sealedOpen(Base64.getDecoder().decode(encB64), pk, sk),
                StandardCharsets.UTF_8
            )
            assertEquals(plain, decrypted)
        }

        // Verify HTTP 403 handling
        val denied = PlayStoreAutoSignManager.uploadRepositorySecrets(
            owner = "octocat",
            repo = "codeforge-app",
            token = "ghp_readonly",
            secrets = mapOf("KEY_ALIAS" to "upload")
        ) { _, _, _, _ -> 403 to "{\"message\":\"Resource not accessible by integration\"}" }
        assertFalse(denied.allSucceeded)
        assertTrue(denied.permissionDenied)
    }

    @Test
    fun securityFiltersBlockSigningKeysAndServiceAccountJson() {
        val blockedPaths = listOf(
            "app/upload-keystore.jks",
            "signing/release.keystore",
            "keys/upload.p12",
            "keys/cert.pfx",
            "play-service-account.json",
            "ci/play-service-account-prod.json"
        )
        for (p in blockedPaths) {
            assertTrue("GitSyncIgnoreFilter must block $p", GitSyncIgnoreFilter.isAlwaysIgnored(p))
            assertTrue("GitHubCiManager must block $p", GitHubCiManager.isExcludedFromGitHubSync(p))
            assertFalse("SafSyncFilter must block $p", SafSyncFilter.isSafeRelativePath(p))
        }
    }

    @Test
    fun stage22StringsAreNfcOdiaWithZeroRawEmojis() {
        val stage22Keys = IdeStrKey.entries.filter {
            it.name.startsWith("CI_") || it.name.startsWith("AUTOSIGN_")
        }
        assertTrue(stage22Keys.size >= 25)
        for (key in stage22Keys) {
            assertTrue("${key.name} en blank", key.en.isNotBlank())
            assertTrue("${key.name} odia blank", key.odia.isNotBlank())
            assertEquals("${key.name} odia not NFC", Normalizer.normalize(key.odia, Normalizer.Form.NFC), key.odia)
            assertTrue(
                "${key.name} odia missing Odia script chars: ${key.odia}",
                key.odia.any { it.code in 0x0B00..0x0B7F }
            )
            assertFalse("${key.name} en has surrogate emoji", key.en.any { Character.isHighSurrogate(it) })
            assertFalse("${key.name} odia has surrogate emoji", key.odia.any { Character.isHighSurrogate(it) })
        }
    }

    @Test
    fun manifestRemainsPlayProtectClean() {
        val manifest = File("src/main/AndroidManifest.xml")
            .takeIf { it.exists() }
            ?: File("app/src/main/AndroidManifest.xml")
        assertTrue("AndroidManifest.xml not found", manifest.exists())
        val content = manifest.readText(StandardCharsets.UTF_8)
        assertFalse(content.contains("CodeForgeDocumentsProvider"))
        assertFalse(content.contains("MANAGE_DOCUMENTS"))
        assertFalse(Regex("""<provider[^>]*android:exported="true"""").containsMatchIn(content))
        assertTrue(content.contains("android:launchMode=\"singleTop\""))
    }
}
