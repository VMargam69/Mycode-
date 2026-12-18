package com.example.patchforge.workspace

import com.example.patchforge.guide.GuideLanguage
import com.example.patchforge.storage.ExternalOpenIntentRouter
import com.example.patchforge.storage.ExternalOpenKind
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
class Stage214MultiProjectAndOpenWithTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun filterAndSortProjects_ordersPinnedThenActiveThenNewestAndFilters() {
        val mkMeta = { id: String, name: String, badge: String, mtime: Long, pinned: Boolean ->
            ProjectCardMeta(
                project = WorkspaceProject(id, name, "/tmp/$id", null, 12),
                fileCount = 12,
                lastModifiedMs = mtime,
                projectTypeBadge = badge,
                isPinned = pinned,
                isGitHubLinked = false,
                isSafLinked = false
            )
        }

        val items = listOf(
            mkMeta("p_old", "DraftRig", "Code", 1000L, false),
            mkMeta("p_new", "FrameCraft", "HTML", 9000L, false),
            mkMeta("p_active", "panchang-data-main", "Web/JS", 2000L, false),
            mkMeta("p_pin_old", "CodeForge", "Android", 500L, true),
            mkMeta("p_pin_new", "OdiaApp", "Android", 3000L, true)
        )

        val sorted = ProjectHubHelper.filterAndSortProjects(
            items = items,
            query = "",
            activeProjectId = "p_active"
        )
        assertEquals(
            listOf("p_pin_new", "p_pin_old", "p_active", "p_new", "p_old"),
            sorted.map { it.project.id }
        )

        // Filter by project name (case-insensitive)
        val byName = ProjectHubHelper.filterAndSortProjects(items, query = "panchang", activeProjectId = "p_active")
        assertEquals(listOf("p_active"), byName.map { it.project.id })

        // Filter by project type badge
        val byBadge = ProjectHubHelper.filterAndSortProjects(items, query = "android", activeProjectId = null)
        assertEquals(listOf("p_pin_new", "p_pin_old"), byBadge.map { it.project.id })
    }

    @Test
    fun sanitizeProjectRename_acceptsEnglishAndOdiaAndRejectsUnsafeInputs() {
        assertEquals("CodeForge Pro", ProjectHubHelper.sanitizeProjectRename("  CodeForge Pro  "))
        assertEquals("ଓଡ଼ିଆ ପ୍ରୋଜେକ୍ଟ", ProjectHubHelper.sanitizeProjectRename("  ଓଡ଼ିଆ ପ୍ରୋଜେକ୍ଟ "))
        assertEquals(64, ProjectHubHelper.sanitizeProjectRename("A".repeat(90))?.length)

        assertNull(ProjectHubHelper.sanitizeProjectRename(""))
        assertNull(ProjectHubHelper.sanitizeProjectRename("   "))
        assertNull(ProjectHubHelper.sanitizeProjectRename("."))
        assertNull(ProjectHubHelper.sanitizeProjectRename(".."))
        assertNull(ProjectHubHelper.sanitizeProjectRename("bad/name"))
        assertNull(ProjectHubHelper.sanitizeProjectRename("bad\\name"))
        assertNull(ProjectHubHelper.sanitizeProjectRename("bad\u0000name"))
    }

    @Test
    fun detectProjectTypeBadge_identifiesAllSupportedProjectTypes() {
        val androidDir = tempFolder.newFolder("proj_android").apply {
            File(this, "build.gradle.kts").writeText("// gradle")
        }
        assertEquals("Android", ProjectHubHelper.detectProjectTypeBadge(androidDir))

        val webDir = tempFolder.newFolder("proj_web").apply {
            File(this, "package.json").writeText("{}")
        }
        assertEquals("Web/JS", ProjectHubHelper.detectProjectTypeBadge(webDir))

        val cppDir = tempFolder.newFolder("proj_cpp").apply {
            File(this, "CMakeLists.txt").writeText("cmake_minimum_required(VERSION 3.22)")
        }
        assertEquals("C/C++", ProjectHubHelper.detectProjectTypeBadge(cppDir))

        val htmlDir = tempFolder.newFolder("proj_html").apply {
            File(this, "index.html").writeText("<html></html>")
        }
        assertEquals("HTML", ProjectHubHelper.detectProjectTypeBadge(htmlDir))

        val pyDir = tempFolder.newFolder("proj_py").apply {
            File(this, "requirements.txt").writeText("requests==2.32.0")
        }
        assertEquals("Python", ProjectHubHelper.detectProjectTypeBadge(pyDir))

        val genericDir = tempFolder.newFolder("proj_generic").apply {
            File(this, "notes.txt").writeText("hello")
        }
        assertEquals("Code", ProjectHubHelper.detectProjectTypeBadge(genericDir))
    }

    @Test
    fun projectHubStore_atomicallyPersistsPinnedIdsAndOdiaDisplayNames() {
        val filesDir = tempFolder.newFolder("hub_files")
        val store = ProjectHubStore(filesDir)

        store.savePinnedIds(setOf("proj_a", "proj_b"))
        assertEquals(setOf("proj_a", "proj_b"), store.loadPinnedIds())
        assertTrue(store.pinnedProjectsFile.exists())

        val toggled = store.togglePinned("proj_a")
        assertEquals(setOf("proj_b"), toggled)

        store.saveDisplayName("proj_b", "ଓଡ଼ିଆ ଆପ୍")
        assertEquals("ଓଡ଼ିଆ ଆପ୍", store.loadDisplayNames()["proj_b"])

        store.removeProjectMetadata("proj_b")
        assertTrue(store.loadPinnedIds().isEmpty())
        assertTrue(store.loadDisplayNames().isEmpty())

        // Corrupt JSON returns empty cleanly
        store.pinnedProjectsFile.writeText("{bad json", StandardCharsets.UTF_8)
        assertTrue(store.loadPinnedIds().isEmpty())
    }

    @Test
    fun externalOpenIntentRouter_classifiesZipTextAndRejectsBinaries() {
        val zipMagic = byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x14, 0x00)
        val plainKotlin = "package demo\nfun main() = println(\"hello\")\n".toByteArray(StandardCharsets.UTF_8)
        val binaryWithNul = byteArrayOf(0x7F, 0x45, 0x4C, 0x46, 0x00, 0x01)

        // ZIP detection by extension, MIME, and magic bytes
        assertEquals(
            ExternalOpenKind.ZIP_ARCHIVE,
            ExternalOpenIntentRouter.classifyIncomingFile("my_app.zip", null, plainKotlin)
        )
        assertEquals(
            ExternalOpenKind.ZIP_ARCHIVE,
            ExternalOpenIntentRouter.classifyIncomingFile("archive", "application/zip", ByteArray(0))
        )
        assertEquals(
            ExternalOpenKind.ZIP_ARCHIVE,
            ExternalOpenIntentRouter.classifyIncomingFile("payload.binx", "application/octet-stream", zipMagic)
        )

        // Text / code files
        assertEquals(
            ExternalOpenKind.TEXT_OR_CODE_FILE,
            ExternalOpenIntentRouter.classifyIncomingFile("MainActivity.kt", "application/octet-stream", plainKotlin)
        )
        assertEquals(
            ExternalOpenKind.TEXT_OR_CODE_FILE,
            ExternalOpenIntentRouter.classifyIncomingFile("index.html", "text/html", "<h1>Hi</h1>".toByteArray())
        )
        assertEquals(
            ExternalOpenKind.TEXT_OR_CODE_FILE,
            ExternalOpenIntentRouter.classifyIncomingFile("data.json", "application/json", "{}".toByteArray())
        )
        assertEquals(
            ExternalOpenKind.TEXT_OR_CODE_FILE,
            ExternalOpenIntentRouter.classifyIncomingFile("script.py", "text/x-python", "print(1)".toByteArray())
        )
        assertEquals(
            ExternalOpenKind.TEXT_OR_CODE_FILE,
            ExternalOpenIntentRouter.classifyIncomingFile("notes", "text/plain", "hello".toByteArray())
        )

        // Rejected binaries & excluded zip-based formats
        assertEquals(
            ExternalOpenKind.UNSUPPORTED_BINARY,
            ExternalOpenIntentRouter.classifyIncomingFile("app-debug.apk", "application/vnd.android.package-archive", zipMagic)
        )
        assertEquals(
            ExternalOpenKind.UNSUPPORTED_BINARY,
            ExternalOpenIntentRouter.classifyIncomingFile("photo.png", "image/png", byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47))
        )
        assertEquals(
            ExternalOpenKind.UNSUPPORTED_BINARY,
            ExternalOpenIntentRouter.classifyIncomingFile("video.mp4", "video/mp4", binaryWithNul)
        )
        assertEquals(
            ExternalOpenKind.UNSUPPORTED_BINARY,
            ExternalOpenIntentRouter.classifyIncomingFile("raw.txt", "text/plain", binaryWithNul)
        )

        // Filename sanitization
        assertEquals("Main.kt", ExternalOpenIntentRouter.sanitizeIncomingFileName("../../evil/Main.kt"))
        assertEquals("opened_file.txt", ExternalOpenIntentRouter.sanitizeIncomingFileName(".."))
    }

    @Test
    fun manifestAndStrings_haveOpenWithFiltersAndRemainPlayProtectCleanAndEmojiFree() {
        val manifestFile = listOf(
            File("src/main/AndroidManifest.xml"),
            File("app/src/main/AndroidManifest.xml")
        ).firstOrNull { it.exists() }
        assertNotNull("Expected AndroidManifest.xml to exist", manifestFile)

        val manifestXml = manifestFile!!.readText(StandardCharsets.UTF_8)
        assertTrue(
            "Expected MainActivity to declare launchMode=singleTop",
            manifestXml.contains("""android:launchMode="singleTop"""")
        )
        assertTrue(
            "Expected ACTION_VIEW intent filter for application/zip",
            manifestXml.contains("android.intent.action.VIEW") &&
                manifestXml.contains("""android:mimeType="application/zip"""")
        )
        assertTrue(
            "Expected intent filter for text/*",
            manifestXml.contains("""android:mimeType="text/*"""")
        )
        assertTrue(
            "Expected ACTION_SEND intent filter for Share -> CodeForge IDE",
            manifestXml.contains("android.intent.action.SEND")
        )

        // Strict Play Protect invariants MUST remain untouched
        assertFalse(manifestXml.contains("CodeForgeDocumentsProvider"))
        assertFalse(manifestXml.contains("MANAGE_DOCUMENTS"))
        assertFalse(
            Regex("""<provider\b[^>]*android:exported\s*=\s*"true"""", RegexOption.DOT_MATCHES_ALL)
                .containsMatchIn(manifestXml)
        )

        val stage214Keys = listOf(
            IdeStrKey.HOME_MY_PROJECTS,
            IdeStrKey.HOME_NEW_PROJECT_SHORT,
            IdeStrKey.HOME_IMPORT_ZIP_SHORT,
            IdeStrKey.HOME_OPEN_FOLDER_SHORT,
            IdeStrKey.HOME_SEARCH_PROJECTS_HINT,
            IdeStrKey.HOME_NO_PROJECTS_YET,
            IdeStrKey.HOME_NO_PROJECTS_MATCH,
            IdeStrKey.PROJECT_ACTION_OPEN,
            IdeStrKey.PROJECT_ACTION_PIN,
            IdeStrKey.PROJECT_ACTION_UNPIN,
            IdeStrKey.PROJECT_ACTION_RENAME,
            IdeStrKey.PROJECT_ACTION_EXPORT_ZIP,
            IdeStrKey.PROJECT_ACTION_DELETE,
            IdeStrKey.PROJECT_RENAME_LABEL,
            IdeStrKey.PROJECT_RENAME_INVALID,
            IdeStrKey.PROJECT_DELETE_CONFIRM_BODY,
            IdeStrKey.PROJECT_BADGE_GITHUB,
            IdeStrKey.PROJECT_BADGE_SAF,
            IdeStrKey.OPEN_WITH_UNSUPPORTED,
            IdeStrKey.OPEN_WITH_TOO_LARGE,
            IdeStrKey.OPEN_WITH_IMPORTING_ZIP
        )

        for (key in stage214Keys) {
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
