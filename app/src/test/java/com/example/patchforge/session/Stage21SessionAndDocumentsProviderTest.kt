package com.example.patchforge.session

import com.example.patchforge.guide.GuideLanguage
import com.example.patchforge.guide.GuideScreenId
import com.example.patchforge.guide.StepByStepGuideCatalog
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
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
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
