package com.example.patchforge.webpreview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class MarkdownRendererAndXssTest {

    @Test
    fun markdownRenderer_rendersHeadingsTablesChecklistsCodeAndOdiaUtf8Intact() {
        val odiaZwj = "କ\u0B4D\u200Dଷ ଓ ଜ\u0B4D\u200Cଞ"
        val md = """
            # CodeForge IDE $odiaZwj
            ## Features

            **Bold** and *italic* and ~~strike~~ with `inline()` code.

            - [x] Completed task
            - [ ] Pending task

            | Tool | Status |
            | --- | --- |
            | Emmet | Ready |
            | LSP | Opt-In |

            ```kotlin
            fun greet() = println("$odiaZwj")
            ```

            > Odia quote: $odiaZwj
        """.trimIndent()

        val html = MarkdownToHtmlConverter.renderDocument(md, darkTheme = true, title = "README.md")
        assertTrue(html.contains("<h1>CodeForge IDE $odiaZwj</h1>"))
        assertTrue(html.contains("<h2>Features</h2>"))
        assertTrue(html.contains("<strong>Bold</strong>"))
        assertTrue(html.contains("<em>italic</em>"))
        assertTrue(html.contains("<del>strike</del>"))
        assertTrue(html.contains("<code>inline()</code>"))
        assertTrue(html.contains("type=\"checkbox\" disabled checked"))
        assertTrue(html.contains("<table><thead><tr><th>Tool</th><th>Status</th></tr></thead>"))
        assertTrue(html.contains("<td>Emmet</td><td>Ready</td>"))
        assertTrue(html.contains("<div class=\"code-lang\">kotlin</div>"))
        assertTrue(html.contains("<blockquote>Odia quote: $odiaZwj</blockquote>"))
        assertTrue(html.contains(odiaZwj))
    }

    @Test
    fun markdownRenderer_blocksScriptTagsEventHandlersAndJavascriptUrls() {
        val malicious = """
            <script>alert('xss')</script>
            <img src="x" onerror="alert(1)"/>
            [Click me](javascript:alert(1))
            [Obfuscated](  JaVaScRiPt:alert(2))
            [DataUri](data:text/html,<script>alert(3)</script>)
            ![Evil](javascript:evil())
            [Safe](https://example.com/docs)
        """.trimIndent()

        val body = MarkdownToHtmlConverter.convertToBodyHtml(malicious)
        assertFalse("Raw <script> tag must never appear", body.contains("<script>"))
        assertTrue(body.contains("&lt;script&gt;alert(&#39;xss&#39;)&lt;/script&gt;"))
        assertFalse("Raw <img onerror> must never appear", body.contains("<img src=\"x\""))
        assertFalse("javascript: href must be blocked", body.contains("href=\"javascript:"))
        assertFalse("data: href must be blocked", body.contains("href=\"data:"))
        assertTrue(body.contains("href=\"#blocked\""))
        assertTrue(body.contains("[blocked image]"))
        assertTrue(body.contains("href=\"https://example.com/docs\""))
    }

    @Test
    fun workspaceWebAssetResolver_enforcesProjectRootContainmentAndBlocksTraversal() {
        val tempRoot = Files.createTempDirectory("codeforge_web_test").toFile()
        val outsideFile = File(tempRoot.parentFile, "secret_outside.txt").apply {
            writeText("SECRET")
        }
        try {
            val indexHtml = File(tempRoot, "web/index.html").apply {
                parentFile?.mkdirs()
                writeText("<h1>Hello</h1>")
            }

            assertEquals("web/index.html", WorkspaceWebAssetResolver.extractSafeRelativePath("https://preview.codeforge.local/web/index.html"))
            assertNull(WorkspaceWebAssetResolver.extractSafeRelativePath("https://preview.codeforge.local/../../etc/passwd"))
            assertNull(WorkspaceWebAssetResolver.extractSafeRelativePath("https://evil.example.com/web/index.html"))
            assertNull(WorkspaceWebAssetResolver.extractSafeRelativePath("file:///etc/passwd"))

            val resolved = WorkspaceWebAssetResolver.resolveWorkspaceFile(tempRoot, "web/index.html")
            assertNotNull(resolved)
            assertEquals(indexHtml.canonicalPath, resolved?.canonicalPath)
            assertNull(WorkspaceWebAssetResolver.resolveWorkspaceFile(tempRoot, "../${outsideFile.name}"))
            assertEquals("text/html", WorkspaceWebAssetResolver.guessMimeType("index.html"))
            assertEquals("application/javascript", WorkspaceWebAssetResolver.guessMimeType("app.js"))
            assertEquals("text/css", WorkspaceWebAssetResolver.guessMimeType("styles.css"))
        } finally {
            outsideFile.delete()
            tempRoot.deleteRecursively()
        }
    }
}
