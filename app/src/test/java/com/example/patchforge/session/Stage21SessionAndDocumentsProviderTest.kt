package com.example.patchforge.session

import android.content.pm.ProviderInfo
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import androidx.test.core.app.ApplicationProvider
import com.example.patchforge.guide.GuideLanguage
import com.example.patchforge.guide.GuideScreenId
import com.example.patchforge.guide.StepByStepGuideCatalog
import com.example.patchforge.provider.CodeForgeDocumentsProvider
import com.example.patchforge.provider.DocumentsProviderPathGuard
import com.example.patchforge.settings.IdeSettingsBackupManager
import com.example.patchforge.settings.IdeSettingsImportResult
import com.example.patchforge.settings.IdeSettingsSnapshot
import com.example.patchforge.ui.i18n.IdeStrKey
import com.example.patchforge.ui.i18n.IdeUiStrings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Stage21SessionAndDocumentsProviderTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun sessionStore_atomicSnapshotAndDraftBuffersRoundTripWithOdiaNfc() {
        val sessionDir = tempFolder.newFolder("session")
        val store = WorkspaceSessionStore(sessionDir)
        val projectRoot = "/data/user/0/com.example/files/workspaces/CodeForge_Starter"
        val odiaDraft = "// ନମସ୍କାର CodeForge\nval greeting = \"ଓଡ଼ିଆ\"\n"

        val draftKey = store.writeDraft(projectRoot, "app/src/MainActivity.kt", odiaDraft)
        assertEquals(64, draftKey.length)
        assertEquals(odiaDraft, store.readDraft(draftKey))

        val snapshot = WorkspaceSessionSnapshot(
            activeProjectRootPath = projectRoot,
            activeTabPath = "app/src/MainActivity.kt",
            openTabs = listOf(
                SessionTabSnapshot(
                    relativePath = "__patchforge_welcome__",
                    fileName = "Welcome",
                    isWelcomeTab = true,
                    isPinned = true
                ),
                SessionTabSnapshot(
                    relativePath = "app/src/MainActivity.kt",
                    fileName = "MainActivity.kt",
                    cursorLine = 24,
                    cursorColumn = 17,
                    isDirty = true,
                    isPinned = false,
                    isReadOnly = false,
                    manualGrammarModeId = "kotlin-custom",
                    isLanguageOverridden = true,
                    draftKey = draftKey
                )
            ),
            expandedFolderPaths = setOf("app", "app/src"),
            savedAtMs = 1_765_000_123_456L
        )
        store.saveSnapshot(snapshot)

        val loaded = store.loadSnapshot()
        assertNotNull(loaded)
        assertEquals(snapshot.activeProjectRootPath, loaded!!.activeProjectRootPath)
        assertEquals(snapshot.activeTabPath, loaded.activeTabPath)
        assertEquals(snapshot.expandedFolderPaths, loaded.expandedFolderPaths)
        assertEquals(2, loaded.openTabs.size)

        val restoredCodeTab = loaded.openTabs[1]
        assertEquals(24, restoredCodeTab.cursorLine)
        assertEquals(17, restoredCodeTab.cursorColumn)
        assertTrue(restoredCodeTab.isDirty)
        assertEquals(draftKey, restoredCodeTab.draftKey)
        assertEquals("kotlin-custom", restoredCodeTab.manualGrammarModeId)
        assertTrue(restoredCodeTab.isLanguageOverridden)

        // Delete draft & verify pruning
        val orphanKey = store.writeDraft(projectRoot, "app/src/Orphan.kt", "orphan")
        store.pruneUnusedDrafts(setOf(draftKey))
        assertNull(store.readDraft(orphanKey))
        assertEquals(odiaDraft, store.readDraft(draftKey))

        store.deleteDraftForTab(projectRoot, "app/src/MainActivity.kt")
        assertNull(store.readDraft(draftKey))
    }

    @Test
    fun sessionStore_corruptOrUnsupportedJsonReturnsNullSafely() {
        val sessionDir = tempFolder.newFolder("corrupt_session")
        val store = WorkspaceSessionStore(sessionDir)
        File(sessionDir, WorkspaceSessionStore.SESSION_FILE_NAME).writeText("{broken json", StandardCharsets.UTF_8)
        assertNull(store.loadSnapshot())

        File(sessionDir, WorkspaceSessionStore.SESSION_FILE_NAME).writeText(
            """{"schemaVersion": 999, "activeProjectRootPath": "/tmp/a"}""",
            StandardCharsets.UTF_8
        )
        assertNull(store.loadSnapshot())
    }

    @Test
    fun pathGuard_blocksTraversalNullBytesAndInternalDirs() {
        val filesRoot = tempFolder.newFolder("files_root")
        val workspaces = File(filesRoot, "workspaces").apply { mkdirs() }
        val privateSecrets = File(filesRoot, "shared_prefs").apply { mkdirs() }
        File(privateSecrets, "tokens.xml").writeText("<secret/>")
        val projectDir = File(workspaces, "DemoApp").apply { mkdirs() }
        val mainKt = File(projectDir, "MainActivity.kt").apply { writeText("fun main() {}") }

        assertEquals(workspaces.canonicalFile, DocumentsProviderPathGuard.resolveDocumentFile(workspaces, "root"))
        assertEquals(
            mainKt.canonicalFile,
            DocumentsProviderPathGuard.resolveDocumentFile(workspaces, "ws/DemoApp/MainActivity.kt")
        )

        val maliciousIds = listOf(
            "ws/../shared_prefs/tokens.xml",
            "ws/DemoApp/../../shared_prefs/tokens.xml",
            "ws/DemoApp/./MainActivity.kt",
            "ws//MainActivity.kt",
            "ws/foo\u0000bar.kt",
            "ws/..\\shared_prefs",
            "/etc/passwd",
            "session/session_v1.json",
            ""
        )
        for (badId in maliciousIds) {
            try {
                DocumentsProviderPathGuard.resolveDocumentFile(workspaces, badId)
                fail("Expected SecurityException for '$badId'")
            } catch (_: SecurityException) {
                // Expected
            }
        }

        try {
            DocumentsProviderPathGuard.resolveChildForCreation(workspaces, "root", "shared_prefs")
            fail("Expected SecurityException when creating reserved directory under root")
        } catch (_: SecurityException) {
            // Expected
        }

        assertTrue(DocumentsProviderPathGuard.isChild(workspaces, "root", "ws/DemoApp/MainActivity.kt"))
        assertFalse(DocumentsProviderPathGuard.isChild(workspaces, "ws/DemoApp/MainActivity.kt", "root"))
        assertEquals("text/x-kotlin", DocumentsProviderPathGuard.guessMimeTypeFromName("MainActivity.kt", false))
        assertEquals(
            DocumentsContract.Document.MIME_TYPE_DIR,
            DocumentsProviderPathGuard.guessMimeTypeFromName("src", true)
        )
    }

    @Test
    fun documentsProvider_queriesCreatesEditsRenamesAndDeletesInsideWorkspaces() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val workspacesRoot = File(context.filesDir, "workspaces").apply {
            deleteRecursively()
            mkdirs()
        }
        val demoDir = File(workspacesRoot, "SampleWorkspace").apply { mkdirs() }
        File(demoDir, "README.md").writeText("# Hello", StandardCharsets.UTF_8)

        val info = ProviderInfo().apply {
            authority = "${context.packageName}.documents"
            exported = true
            grantUriPermissions = true
            readPermission = android.Manifest.permission.MANAGE_DOCUMENTS
            writePermission = android.Manifest.permission.MANAGE_DOCUMENTS
        }
        val provider = Robolectric.buildContentProvider(CodeForgeDocumentsProvider::class.java)
            .create(info)
            .get()

        provider.queryRoots(null).use { roots ->
            assertTrue(roots.moveToFirst())
            assertEquals(DocumentsProviderPathGuard.ROOT_ID, roots.getString(0))
            assertEquals("CodeForge IDE", roots.getString(roots.getColumnIndexOrThrow(DocumentsContract.Root.COLUMN_TITLE)))
            assertEquals("root", roots.getString(roots.getColumnIndexOrThrow(DocumentsContract.Root.COLUMN_DOCUMENT_ID)))
        }

        provider.queryChildDocuments("root", null, null as String?).use { children ->
            assertEquals(1, children.count)
            assertTrue(children.moveToFirst())
            assertEquals("ws/SampleWorkspace", children.getString(0))
        }

        // Create -> Write -> Read -> Rename -> Delete lifecycle
        val createdDocId = provider.createDocument("ws/SampleWorkspace", "text/plain", "Notes.txt")
        assertEquals("ws/SampleWorkspace/Notes.txt", createdDocId)

        provider.openDocument(createdDocId, "wt", null).use { pfd ->
            FileOutputStream(pfd.fileDescriptor).use { out ->
                out.write("Updated by Android Files".toByteArray(StandardCharsets.UTF_8))
            }
        }
        val readBack = provider.openDocument(createdDocId, "r", null).use { pfd: ParcelFileDescriptor ->
            FileInputStream(pfd.fileDescriptor).use { input ->
                input.readBytes().toString(StandardCharsets.UTF_8)
            }
        }
        assertEquals("Updated by Android Files", readBack)

        val renamedDocId = provider.renameDocument(createdDocId, "Guide.txt")
        assertEquals("ws/SampleWorkspace/Guide.txt", renamedDocId)
        assertTrue(File(demoDir, "Guide.txt").exists())

        provider.deleteDocument(renamedDocId)
        assertFalse(File(demoDir, "Guide.txt").exists())
    }

    @Test
    fun settingsAndGuide_supportRestoreLastSessionAndStage21Guide() {
        val defaultSnap = IdeSettingsSnapshot.DEFAULT
        assertTrue(defaultSnap.restoreLastSessionOnStartup)

        val disabled = defaultSnap.copy(restoreLastSessionOnStartup = false, autosaveDelayMs = 5000L)
        val json = IdeSettingsBackupManager.exportToJson(disabled)
        val parsed = IdeSettingsBackupManager.importFromJson(json)
        assertTrue(parsed is IdeSettingsImportResult.Success)
        val restored = (parsed as IdeSettingsImportResult.Success).snapshot
        assertFalse(restored.restoreLastSessionOnStartup)
        assertEquals(5000L, restored.autosaveDelayMs)

        val guide = StepByStepGuideCatalog.getGuide(GuideScreenId.SESSION_AND_FILES_ACCESS)
        assertEquals(3, guide.steps.size)
        assertTrue(IdeUiStrings.text(IdeStrKey.AUTOSAVE_BADGE_SAVED, GuideLanguage.ODIA).isNotBlank())
    }
}
