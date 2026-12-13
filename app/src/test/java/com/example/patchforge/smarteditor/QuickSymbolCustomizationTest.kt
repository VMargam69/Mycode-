package com.example.patchforge.smarteditor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickSymbolCustomizationTest {

    @Test
    fun quickSymbolConfig_addRemoveReorderPresetsAndJsonRoundTrip() {
        var cfg = QuickSymbolBarConfig()
        val initialP2Size = cfg.page2Keys.size

        // Add custom key
        cfg = QuickSymbolBarConfigStore.addCustomKey(cfg, pageIndex = 1, label = "=>", insertText = " => ")
        assertEquals(initialP2Size + 1, cfg.page2Keys.size)
        val addedKey = cfg.page2Keys.last()
        assertEquals("=>", addedKey.label)
        assertEquals(" => ", addedKey.insertText)

        // Move up by 1
        cfg = QuickSymbolBarConfigStore.moveKey(cfg, pageIndex = 1, fromIndex = cfg.page2Keys.lastIndex, delta = -1)
        assertEquals(addedKey.id, cfg.page2Keys[cfg.page2Keys.lastIndex - 1].id)

        // JSON persistence round-trip
        val encoded = QuickSymbolBarConfigStore.toJson(cfg)
        val restored = QuickSymbolBarConfigStore.fromJson(encoded)
        assertEquals(cfg.presetId, restored.presetId)
        assertEquals(cfg.page1Keys.size, restored.page1Keys.size)
        assertEquals(cfg.page2Keys.size, restored.page2Keys.size)
        assertEquals(" => ", restored.page2Keys[restored.page2Keys.lastIndex - 1].insertText)

        // Remove key
        cfg = QuickSymbolBarConfigStore.removeKey(cfg, pageIndex = 1, keyId = addedKey.id)
        assertEquals(initialP2Size, cfg.page2Keys.size)

        // Apply presets & Reset
        val webPreset = QuickSymbolBarConfigStore.applyPreset(QuickSymbolPreset.WEB_HTML_CSS_JS)
        assertEquals(QuickSymbolPreset.WEB_HTML_CSS_JS.id, webPreset.presetId)
        assertTrue(webPreset.page2Keys.any { it.label == "=>" })

        val cppPreset = QuickSymbolBarConfigStore.applyPreset(QuickSymbolPreset.CPP_NDK)
        assertTrue(cppPreset.page2Keys.any { it.label == "::" })

        val reset = QuickSymbolBarConfigStore.resetToDefaults()
        assertEquals(QuickSymbolPreset.KOTLIN_ANDROID.id, reset.presetId)

        // Resilient fallback on invalid JSON
        val fallback = QuickSymbolBarConfigStore.fromJson("{corrupt json")
        assertEquals(QuickSymbolPreset.KOTLIN_ANDROID.id, fallback.presetId)
    }
}
