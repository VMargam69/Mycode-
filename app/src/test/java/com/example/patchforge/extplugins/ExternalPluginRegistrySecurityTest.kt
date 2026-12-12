package com.example.patchforge.extplugins

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ExternalPluginRegistrySecurityTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `trusted github and jsdelivr https urls pass while http, private ips, credentials, and untrusted hosts are blocked`() {
        assertNull(
            ExternalPluginRegistryClient.validateTrustedHttpsUrl(
                "https://cdn.jsdelivr.net/gh/VMargam69/patchforge-plugins@main/registry.json"
            )
        )
        assertNull(
            ExternalPluginRegistryClient.validateTrustedHttpsUrl(
                "https://raw.githubusercontent.com/VMargam69/patchforge-plugins/main/registry.json"
            )
        )
        assertNull(
            ExternalPluginRegistryClient.validateTrustedHttpsUrl(
                "https://github.com/VMargam69/patchforge-plugins/releases/download/v1.0.0/plugin.zip"
            )
        )

        // Blocked cases
        assertNotNull(ExternalPluginRegistryClient.validateTrustedHttpsUrl("http://cdn.jsdelivr.net/gh/a/b/r.json"))
        assertNotNull(ExternalPluginRegistryClient.validateTrustedHttpsUrl("https://localhost/registry.json"))
        assertNotNull(ExternalPluginRegistryClient.validateTrustedHttpsUrl("https://127.0.0.1/registry.json"))
        assertNotNull(ExternalPluginRegistryClient.validateTrustedHttpsUrl("https://10.0.0.5/registry.json"))
        assertNotNull(ExternalPluginRegistryClient.validateTrustedHttpsUrl("https://192.168.1.20/registry.json"))
        assertNotNull(ExternalPluginRegistryClient.validateTrustedHttpsUrl("https://169.254.169.254/latest/meta-data"))
        assertNotNull(ExternalPluginRegistryClient.validateTrustedHttpsUrl("https://user:pass@github.com/a/b.zip"))
        assertNotNull(ExternalPluginRegistryClient.validateTrustedHttpsUrl("https://evil.example.com/registry.json"))
    }

    @Test
    fun `registry client parses catalog and falls back to offline cache when network fails`() = runBlocking {
        val cacheFile = File(tempFolder.newFolder("reg_cache"), "registry_cache.json")
        val sampleRegistryJson = """
            {
              "registryName": "PatchForge Community",
              "updatedAt": "2026-12-12",
              "plugins": [
                {
                  "id": "community.dracula",
                  "name": "Dracula Theme",
                  "version": "1.0.0",
                  "author": "PatchForge",
                  "description": "Dark syntax palette",
                  "type": "theme",
                  "downloadUrl": "https://cdn.jsdelivr.net/gh/VMargam69/patchforge-plugins@main/dracula.zip",
                  "sizeBytes": 4200,
                  "icon": "🎨",
                  "permissions": []
                },
                {
                  "id": "evil.http-plugin",
                  "name": "Blocked HTTP Plugin",
                  "version": "1.0.0",
                  "author": "Bad",
                  "type": "web_tool",
                  "downloadUrl": "http://evil.com/bad.zip"
                }
              ]
            }
        """.trimIndent()

        // First fetch online succeeds, filters out untrusted downloadUrl, and populates cache
        val liveRes = ExternalPluginRegistryClient.fetchCatalog(
            registryUrl = ExternalPluginRegistryClient.DEFAULT_REGISTRY_URL,
            cacheFile = cacheFile,
            httpFetcher = { 200 to sampleRegistryJson }
        )
        assertTrue(liveRes.isSuccess)
        val live = liveRes.getOrThrow()
        assertEquals(false, live.fromCache)
        assertEquals(1, live.catalog.plugins.size)
        assertEquals("community.dracula", live.catalog.plugins.first().id)
        assertTrue(cacheFile.exists())

        // Second fetch when offline throws -> seamlessly falls back to cached catalog
        val offlineRes = ExternalPluginRegistryClient.fetchCatalog(
            registryUrl = ExternalPluginRegistryClient.DEFAULT_REGISTRY_URL,
            cacheFile = cacheFile,
            httpFetcher = { throw java.io.IOException("Offline") }
        )
        assertTrue(offlineRes.isSuccess)
        val cached = offlineRes.getOrThrow()
        assertTrue(cached.fromCache)
        assertEquals(1, cached.catalog.plugins.size)
        assertNotNull(cached.noticeMessage)
    }
}
