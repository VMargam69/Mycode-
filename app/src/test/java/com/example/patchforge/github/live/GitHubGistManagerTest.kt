package com.example.patchforge.github.live

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubGistManagerTest {

    @Test
    fun `listGists, createGist, and updateOrAddGistFile round-trip cleanly`() {
        val listRes = GitHubGistManager.listGists(
            token = "tok",
            apiExecutor = { method, url, _, _ ->
                assertEquals("GET", method)
                assertTrue(url.contains("/gists"))
                200 to """
                    [
                      {
                        "id": "gist_001",
                        "description": "Odia Helper",
                        "public": false,
                        "html_url": "https://gist.github.com/gist_001",
                        "files": {
                          "Helper.kt": {"filename": "Helper.kt", "language": "Kotlin", "size": 42}
                        }
                      }
                    ]
                """.trimIndent()
            }
        )
        assertTrue(listRes.isSuccess)
        assertEquals(1, listRes.getOrThrow().size)
        assertEquals("Helper.kt", listRes.getOrThrow().first().files.first().fileName)

        val createRes = GitHubGistManager.createGist(
            description = "My Snippet",
            isPublic = true,
            fileName = "Note.kt",
            content = "val ok = true",
            token = "tok",
            apiExecutor = { method, _, _, body ->
                assertEquals("POST", method)
                assertTrue(body.orEmpty().contains("\"public\":true"))
                assertTrue(body.orEmpty().contains("\"Note.kt\""))
                201 to """{"id":"gist_new","description":"My Snippet","public":true,"files":{"Note.kt":{"filename":"Note.kt","content":"val ok = true"}}}"""
            }
        )
        assertTrue(createRes.isSuccess)
        assertEquals("gist_new", createRes.getOrThrow().id)

        val updateRes = GitHubGistManager.updateOrAddGistFile(
            gistId = "gist_new",
            fileName = "Extra.kt",
            content = "val extra = 1",
            token = "tok",
            apiExecutor = { method, url, _, body ->
                assertEquals("PATCH", method)
                assertTrue(url.endsWith("/gists/gist_new"))
                assertTrue(body.orEmpty().contains("\"Extra.kt\""))
                200 to """{"id":"gist_new","description":"My Snippet","public":true,"files":{"Extra.kt":{"filename":"Extra.kt","content":"val extra = 1"}}}"""
            }
        )
        assertTrue(updateRes.isSuccess)
        assertEquals("Extra.kt", updateRes.getOrThrow().files.first().fileName)
    }

    @Test
    fun `deleteGist and deleteGistFile enforce explicit confirmation before firing HTTP requests`() {
        var httpFired = false
        val blockedGist = GitHubGistManager.deleteGist(
            gistId = "gist_99",
            confirmedGistId = "wrong_id",
            token = "tok",
            apiExecutor = { _, _, _, _ ->
                httpFired = true
                204 to ""
            }
        )
        assertTrue(blockedGist.isFailure)
        assertTrue(!httpFired)

        val allowedGist = GitHubGistManager.deleteGist(
            gistId = "gist_99",
            confirmedGistId = "gist_99",
            token = "tok",
            apiExecutor = { method, url, _, _ ->
                httpFired = true
                assertEquals("DELETE", method)
                assertTrue(url.endsWith("/gists/gist_99"))
                204 to ""
            }
        )
        assertTrue(allowedGist.isSuccess)
        assertTrue(httpFired)

        var fileDeleteBody = ""
        val blockedFile = GitHubGistManager.deleteGistFile(
            gistId = "gist_99",
            fileName = "Temp.kt",
            confirmedFileName = "Other.kt",
            token = "tok",
            apiExecutor = { _, _, _, _ -> 200 to "{}" }
        )
        assertTrue(blockedFile.isFailure)

        val allowedFile = GitHubGistManager.deleteGistFile(
            gistId = "gist_99",
            fileName = "Temp.kt",
            confirmedFileName = "Temp.kt",
            token = "tok",
            apiExecutor = { method, url, _, body ->
                assertEquals("PATCH", method)
                assertTrue(url.endsWith("/gists/gist_99"))
                fileDeleteBody = body.orEmpty()
                200 to """{"id":"gist_99","description":"Updated","public":false,"files":{}}"""
            }
        )
        assertTrue(allowedFile.isSuccess)
        assertEquals("""{"files":{"Temp.kt":null}}""", fileDeleteBody)
    }
}
