package com.example.patchforge.store

import com.example.patchforge.history.AtomicUndoManager
import com.example.patchforge.workspace.ZipWorkspaceManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FeatureStoreInjectorTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun injectDependencyIsIdempotentAndInsertsInsideDependenciesBlock() {
        val originalGradle = """
            plugins {
                id("com.android.application")
            }

            dependencies {
                implementation("androidx.core:core-ktx:1.15.0")
            }
        """.trimIndent() + "\n"

        val roomDep = FeatureStoreCatalog.dependencies.first { it.id == "room" }
        val once = FeatureStoreCatalog.injectDependencyIntoGradle(originalGradle, roomDep, resolvedVersion = "2.7.1")
        assertTrue(once.contains("implementation(\"androidx.room:room-runtime:2.7.1\")"))
        assertTrue(once.contains("implementation(\"androidx.room:room-ktx:2.7.1\")"))
        assertTrue(once.contains("ksp(\"androidx.room:room-compiler:2.7.1\")"))

        // Second injection must be strictly idempotent (zero duplicate lines)
        val twice = FeatureStoreCatalog.injectDependencyIntoGradle(once, roomDep, resolvedVersion = "2.7.1")
        assertEquals(once, twice)
    }

    @Test
    fun injectPermissionIsIdempotentAndPlacesTagBeforeApplication() {
        val originalManifest = """
            <?xml version="1.0" encoding="utf-8"?>
            <manifest xmlns:android="http://schemas.android.com/apk/res/android">

                <application android:label="@string/app_name">
                </application>
            </manifest>
        """.trimIndent() + "\n"

        val cameraPerm = FeatureStoreCatalog.permissions.first { it.id == "camera" }
        val once = FeatureStoreCatalog.injectPermissionIntoManifest(originalManifest, cameraPerm)
        val permIdx = once.indexOf("android.permission.CAMERA")
        val appIdx = once.indexOf("<application")
        assertTrue("Permission should appear before <application>", permIdx in 0 until appIdx)

        val twice = FeatureStoreCatalog.injectPermissionIntoManifest(once, cameraPerm)
        assertEquals(once, twice)
    }

    @Test
    fun featureStoreInjectionsRollBackCleanlyViaDiskBackedAtomicUndoManager() {
        val ws = tempFolder.newFolder("ws_store_undo")
        val cacheDir = tempFolder.newFolder("undo_cache_store")
        val gradlePath = "app/build.gradle.kts"
        val originalGradle = "dependencies {\n    implementation(\"androidx.core:core-ktx:1.15.0\")\n}\n"
        ZipWorkspaceManager.writeFileAtomic(ws, gradlePath, originalGradle)

        val undo = AtomicUndoManager(maxSnapshots = 10, cacheRootDir = cacheDir)
        val coil = FeatureStoreCatalog.dependencies.first { it.id == "coil" }
        val updated = FeatureStoreCatalog.injectDependencyIntoGradle(originalGradle, coil)

        undo.applyBatch(
            label = "Inject Coil",
            mutations = mapOf(gradlePath to updated),
            readFileOrNull = { p -> runCatching { ZipWorkspaceManager.readFileUtf8(ws, p) }.getOrNull() },
            writeFileAtomic = { p, c -> ZipWorkspaceManager.writeFileAtomic(ws, p, c) }
        )

        assertTrue(ZipWorkspaceManager.readFileUtf8(ws, gradlePath).contains("coil-compose"))
        assertTrue(undo.canUndo)

        undo.undo(
            writeFileAtomic = { p, c -> ZipWorkspaceManager.writeFileAtomic(ws, p, c) },
            deleteFile = { p -> ZipWorkspaceManager.deletePath(ws, p) }
        )

        val restored = ZipWorkspaceManager.readFileUtf8(ws, gradlePath)
        assertEquals(originalGradle, restored)
        assertFalse(restored.contains("coil-compose"))
    }
}
