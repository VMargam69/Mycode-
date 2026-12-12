package com.example.patchforge.extplugins

import com.example.patchforge.history.AtomicUndoManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.charset.StandardCharsets
import java.text.Normalizer

class PluginBridgePermissionTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `bridge strictly enforces permissions and blocks unauthorized reads, writes, toast, and clipboard`() {
        var editorText = "val original = 1"
        var lastToast: String? = null
        var lastCopied: String? = null

        val restrictedBridge = PatchForgeJsBridge(
            grantedPermissions = emptySet(),
            readActiveFileName = { "MainActivity.kt" },
            readActiveFileContent = { editorText },
            writeActiveFileContent = { newText ->
                editorText = newText
                true
            },
            onShowToast = { lastToast = it },
            onCopyToClipboard = { lastCopied = it }
        )

        assertEquals("", restrictedBridge.getActiveFileName())
        assertEquals("", restrictedBridge.getActiveFileContent())
        assertFalse(restrictedBridge.replaceActiveFileContent("HACKED"))
        assertEquals("val original = 1", editorText)
        assertFalse(restrictedBridge.showToast("hi"))
        assertNull(lastToast)
        assertFalse(restrictedBridge.copyText("secret"))
        assertNull(lastCopied)
        assertFalse(restrictedBridge.hasPermission("editor.write"))
    }

    @Test
    fun `authorized write preserves Odia UTF-8 NFC + ZWJ + ZWNJ and supports Atomic Undo`() {
        val undoDir = tempFolder.newFolder("undo_bridge")
        val workspaceDir = tempFolder.newFolder("ws_bridge")
        val targetFile = File(workspaceDir, "Strings.kt")
        val initialText = "val title = \"Initial\""
        targetFile.writeText(initialText, StandardCharsets.UTF_8)

        val undoManager = AtomicUndoManager(maxSnapshots = 10, cacheRootDir = undoDir)
        // Contains Odia NFC + ZWJ (\u200D) + ZWNJ (\u200C)
        val odiaPayload = Normalizer.normalize(
            "val greeting = \"ଓଡ଼ିଆ କୋଡିଂ — କ\u200Dଷ ଏବଂ ତ\u200Cଥ୍ୟ\"",
            Normalizer.Form.NFC
        )

        val authorizedBridge = PatchForgeJsBridge(
            grantedPermissions = setOf(
                ExternalPluginPermission.EDITOR_READ,
                ExternalPluginPermission.EDITOR_WRITE,
                ExternalPluginPermission.TOAST,
                ExternalPluginPermission.CLIPBOARD
            ),
            readActiveFileName = { "Strings.kt" },
            readActiveFileContent = { targetFile.readText(StandardCharsets.UTF_8) },
            writeActiveFileContent = { newText ->
                undoManager.applyBatch(
                    label = "Plugin Edit Strings.kt",
                    mutations = mapOf("Strings.kt" to newText),
                    readFileOrNull = { p -> File(workspaceDir, p).takeIf { it.exists() }?.readText(StandardCharsets.UTF_8) },
                    writeFileAtomic = { p, c -> File(workspaceDir, p).writeText(c, StandardCharsets.UTF_8) }
                )
                true
            },
            onShowToast = {},
            onCopyToClipboard = {}
        )

        assertEquals("Strings.kt", authorizedBridge.getActiveFileName())
        assertEquals(initialText, authorizedBridge.getActiveFileContent())
        assertTrue(authorizedBridge.replaceActiveFileContent(odiaPayload))

        val written = targetFile.readText(StandardCharsets.UTF_8)
        assertEquals(odiaPayload, written)
        assertTrue("ZWJ must be preserved", written.contains("\u200D"))
        assertTrue("ZWNJ must be preserved", written.contains("\u200C"))
        assertTrue("Atomic undo snapshot must be recorded", undoManager.canUndo)

        // 1-tap Atomic Undo restores initial content cleanly
        undoManager.undo(
            writeFileAtomic = { p, c -> File(workspaceDir, p).writeText(c, StandardCharsets.UTF_8) },
            deleteFile = { p -> File(workspaceDir, p).delete() }
        )
        assertEquals(initialText, targetFile.readText(StandardCharsets.UTF_8))
    }

    @Test
    fun `asset path resolver serves confined files and blocks directory escape`() {
        val root = tempFolder.newFolder("plugin_root")
        val outside = File(root.parentFile, "secret_token.txt").apply { writeText("ghp_SECRET") }
        val inside = File(root, "assets/app.js").apply {
            parentFile?.mkdirs()
            writeText("console.log('ok');")
        }

        assertNotNull(PluginAssetPathResolver.resolveConfinedFile(root, "assets/app.js"))
        assertEquals(inside.canonicalPath, PluginAssetPathResolver.resolveConfinedFile(root, "assets/app.js")?.canonicalPath)
        assertNull(PluginAssetPathResolver.resolveConfinedFile(root, "../secret_token.txt"))
        assertNull(PluginAssetPathResolver.resolveConfinedFile(root, "assets/../../secret_token.txt"))
        assertNull(PluginAssetPathResolver.resolveConfinedFile(root, "%2e%2e/secret_token.txt"))
        assertTrue(outside.exists())
        assertEquals("application/javascript", PluginAssetPathResolver.mimeTypeFor("assets/app.js"))
    }
}
