package com.example.patchforge.storage

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.patchforge.guide.GuideLanguage
import com.example.patchforge.guide.GuideScreenId
import com.example.patchforge.guide.StepByStepGuideCatalog
import com.example.patchforge.ui.i18n.IdeStrKey
import com.example.patchforge.ui.i18n.IdeUiStrings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.charset.StandardCharsets
import java.text.Normalizer

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Stage213SafLinkedFolderTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun safSyncFilter_blocksUnsafePathsExcludedDirsAndOversizedFiles() {
        // Blocked unsafe / traversal paths
        assertFalse(SafSyncFilter.isSafeRelativePath(""))
        assertFalse(SafSyncFilter.isSafeRelativePath("   "))
        assertFalse(SafSyncFilter.isSafeRelativePath("../secret.txt"))
        assertFalse(SafSyncFilter.isSafeRelativePath("app/../../etc/passwd"))
        assertFalse(SafSyncFilter.isSafeRelativePath("./MainActivity.kt"))
        assertFalse(SafSyncFilter.isSafeRelativePath("app//MainActivity.kt"))
        assertFalse(SafSyncFilter.isSafeRelativePath("/abs/path/MainActivity.kt"))
        assertFalse(SafSyncFilter.isSafeRelativePath("app\\MainActivity.kt"))
        assertFalse(SafSyncFilter.isSafeRelativePath("app/bad\u0000.kt"))
        assertFalse(SafSyncFilter.isSafeRelativePath("app/temp.kt.pf.tmp"))

        // Blocked excluded directories
        for (excluded in SafSyncFilter.EXCLUDED_DIRS) {
            assertFalse(
                "Expected excluded dir '$excluded' to be blocked",
                SafSyncFilter.isSafeRelativePath("$excluded/cache.bin")
            )
            assertFalse(
                "Expected nested excluded dir '$excluded' to be blocked",
                SafSyncFilter.isSafeRelativePath("sub/$excluded/file.txt")
            )
        }

        // Size boundaries (10 MB cap)
        assertFalse(SafSyncFilter.shouldSyncFile("app/huge.bin", SafSyncFilter.MAX_SYNC_FILE_BYTES + 1L))
        assertFalse(SafSyncFilter.shouldSyncFile("app/neg.bin", -1L))
        assertTrue(SafSyncFilter.shouldSyncFile("app/exact_cap.bin", SafSyncFilter.MAX_SYNC_FILE_BYTES))

        // Valid paths (including Odia UTF-8 NFC filenames)
        assertTrue(SafSyncFilter.shouldSyncFile("app/src/main/java/MainActivity.kt", 2048L))
        assertTrue(SafSyncFilter.shouldSyncFile("README.md", 128L))
        assertTrue(SafSyncFilter.shouldSyncFile("res/ଓଡ଼ିଆ.xml", 512L))
    }

    @Test
    fun safSyncFilter_timestampPolicyAndDirtyTabProtection() {
        val t0 = 1_765_000_000_000L

        // Within 1500ms FAT/SAF rounding jitter -> neither pulls nor pushes
        assertFalse(SafSyncFilter.shouldPullExternalFile(t0, t0 + 1000L, isTabDirty = false))
        assertFalse(SafSyncFilter.shouldPushLocalFile(t0 + 1000L, t0))

        // Strictly newer external file (> +1500ms) -> pulls ONLY when open tab is clean
        assertTrue(SafSyncFilter.shouldPullExternalFile(t0, t0 + 2500L, isTabDirty = false))
        assertFalse(SafSyncFilter.shouldPullExternalFile(t0, t0 + 2500L, isTabDirty = true))

        // Missing local file (localLastModifiedMs == 0L) -> pulls when clean, never overwrites dirty tab
        assertTrue(SafSyncFilter.shouldPullExternalFile(0L, t0, isTabDirty = false))
        assertFalse(SafSyncFilter.shouldPullExternalFile(0L, t0, isTabDirty = true))

        // Strictly newer local file -> pushes; missing external doc (0L) -> pushes
        assertTrue(SafSyncFilter.shouldPushLocalFile(t0 + 2500L, t0))
        assertTrue(SafSyncFilter.shouldPushLocalFile(t0, 0L))
    }

    @Test
    fun safSyncFilter_sanitizesProjectNamesAndIds() {
        assertEquals("CodeForgeProject", SafSyncFilter.sanitizeProjectSubfolderName("   "))
        assertEquals("CodeForgeProject", SafSyncFilter.sanitizeProjectSubfolderName(".."))
        assertEquals("My_App_Odia", SafSyncFilter.sanitizeProjectSubfolderName("My:App/Odia"))
        assertEquals("default_project", SafSyncFilter.sanitizeProjectIdForFileName("..."))
        assertEquals("proj_alpha_1", SafSyncFilter.sanitizeProjectIdForFileName("proj/alpha:1"))
    }

    @Test
    fun bindingStore_atomicRoundTripWithOdiaNfcAndSafeCorruptHandling() {
        val storeDir = tempFolder.newFolder("saf_links")
        val store = SafLinkedFolderBindingStore(storeDir)
        val projectId = "project_codeforge_starter"
        val binding = SafLinkedFolderBinding(
            projectId = projectId,
            treeUriString = "content://com.android.externalstorage.documents/tree/primary%3ADocuments%2FCodeForge",
            displayName = "Documents/CodeForge • ଓଡ଼ିଆ",
            autoMirrorOnSave = true,
            lastSyncedAtMs = 1_765_000_555_123L,
            lastSyncedFileCount = 19
        )

        store.saveBinding(binding)
        val loaded = store.loadBinding(projectId)
        assertNotNull(loaded)
        assertEquals(binding, loaded)
        assertEquals(1, store.listAllBindings().size)

        // Delete removes binding cleanly
        assertTrue(store.deleteBinding(projectId))
        assertNull(store.loadBinding(projectId))
        assertTrue(store.listAllBindings().isEmpty())

        // Corrupt JSON & unsupported schemaVersion return null safely
        val target = store.bindingFile("broken_proj")
        target.parentFile?.mkdirs()
        target.writeText("{not valid json", StandardCharsets.UTF_8)
        assertNull(store.loadBinding("broken_proj"))

        target.writeText(
            """{"schemaVersion": 99, "projectId": "broken_proj", "treeUriString": "content://x"}""",
            StandardCharsets.UTF_8
        )
        assertNull(store.loadBinding("broken_proj"))
    }

    @Test
    fun manager_resolveDisplayNameExtractsDocumentsTreePath() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = SafLinkedFolderBindingStore(tempFolder.newFolder("mgr_store"))
        val manager = SafLinkedFolderManager(context, store)
        val uri = Uri.parse(
            "content://com.android.externalstorage.documents/tree/primary%3ADocuments%2FCodeForge"
        )
        assertEquals("Documents/CodeForge", manager.resolveDisplayName(uri))
    }

    @Test
    fun manifestAndBilingualGuides_arePlayProtectCleanAndEmojiFree() {
        val manifestFile = listOf(
            File("src/main/AndroidManifest.xml"),
            File("app/src/main/AndroidManifest.xml")
        ).firstOrNull { it.exists() }
        assertNotNull("Expected AndroidManifest.xml to exist", manifestFile)

        val manifestXml = manifestFile!!.readText(StandardCharsets.UTF_8)
        assertFalse(
            "AndroidManifest must NOT contain CodeForgeDocumentsProvider",
            manifestXml.contains("CodeForgeDocumentsProvider")
        )
        assertFalse(
            "AndroidManifest must NOT contain MANAGE_DOCUMENTS",
            manifestXml.contains("MANAGE_DOCUMENTS")
        )
        assertFalse(
            "AndroidManifest must NOT export any <provider>",
            Regex("""<provider\b[^>]*android:exported\s*=\s*"true"""", RegexOption.DOT_MATCHES_ALL)
                .containsMatchIn(manifestXml)
        )

        val stage213Keys = listOf(
            IdeStrKey.SETTINGS_SYSTEM_FILES_TITLE,
            IdeStrKey.SETTINGS_SYSTEM_FILES_SUB,
            IdeStrKey.MENU_PHONE_FOLDER_SYNC,
            IdeStrKey.SAF_SYNC_BADGE_LINKED,
            IdeStrKey.SAF_DIALOG_TITLE,
            IdeStrKey.SAF_DIALOG_EXPLANATION,
            IdeStrKey.SAF_STATUS_LINKED,
            IdeStrKey.SAF_STATUS_NOT_LINKED,
            IdeStrKey.SAF_AUTO_MIRROR_TITLE,
            IdeStrKey.SAF_AUTO_MIRROR_SUB,
            IdeStrKey.SAF_LINK_FOLDER_BTN,
            IdeStrKey.SAF_CHANGE_FOLDER_BTN,
            IdeStrKey.SAF_SYNC_NOW_BTN,
            IdeStrKey.SAF_SYNCING_LABEL,
            IdeStrKey.SAF_UNLINK_BTN,
            IdeStrKey.SAF_UNLINK_HINT
        )

        for (key in stage213Keys) {
            for (lang in GuideLanguage.entries) {
                val resolved = IdeUiStrings.text(key, lang)
                assertTrue("Expected non-blank $key ($lang)", resolved.isNotBlank())
                assertTrue(
                    "Expected UTF-8 NFC normalized text for $key ($lang)",
                    Normalizer.isNormalized(resolved, Normalizer.Form.NFC)
                )
                assertFalse(
                    "Expected 0 raw emojis in $key ($lang): $resolved",
                    containsRawEmoji(resolved)
                )
            }
        }

        val guide = StepByStepGuideCatalog.getGuide(GuideScreenId.SESSION_AND_FILES_ACCESS)
        assertEquals(3, guide.steps.size)
        val combinedGuideText = (guide.steps.flatMap {
            listOf(it.titleEn, it.titleOdia, it.bodyEn, it.bodyOdia)
        } + listOf(guide.titleEn, guide.titleOdia, guide.summaryEn, guide.summaryOdia))
            .joinToString("\n")
        assertTrue(combinedGuideText.contains("Documents/CodeForge"))
        assertFalse(combinedGuideText.contains("CodeForgeDocumentsProvider"))
        assertFalse(containsRawEmoji(combinedGuideText))
    }

    private fun containsRawEmoji(text: String): Boolean {
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            val isEmojiRange = cp in 0x1F300..0x1FAFF ||
                cp in 0x2600..0x27BF ||
                cp == 0xFE0F
            if (isEmojiRange) return true
            i += Character.charCount(cp)
        }
        return false
    }
}
