package com.example.patchforge.smarteditor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EmmetAndTagRenameTest {

    @Test
    fun emmetExpander_expandsHtml5BoilerplateClassesIdsChildrenSiblingsAttrsAndOdiaText() {
        val doc = EmmetExpander.expand("!")
        assertNotNull(doc)
        assertTrue(doc!!.contains("<!DOCTYPE html>"))
        assertTrue(doc.contains("<meta charset=\"UTF-8\">"))

        assertEquals(
            "<div id=\"app\" class=\"card dark\"></div>",
            EmmetExpander.expand("div#app.card.dark")
        )
        assertEquals(
            "<a href=\"https://example.com\" target=\"_blank\">Visit</a>",
            EmmetExpander.expand("a[href=\"https://example.com\" target=\"_blank\"]{Visit}")
        )
        assertEquals(
            "<h1>ଓଡ଼ିଆ</h1>\n<p>ସୁନ୍ଦର କୋଡ୍</p>",
            EmmetExpander.expand("h1{ଓଡ଼ିଆ}+p{ସୁନ୍ଦର କୋଡ୍}")
        )

        val list = EmmetExpander.expand("ul>li.item-$*3{Row $}")
        assertEquals(
            "<ul>\n  <li class=\"item-1\">Row 1</li>\n  <li class=\"item-2\">Row 2</li>\n  <li class=\"item-3\">Row 3</li>\n</ul>",
            list
        )
    }

    @Test
    fun emmetExpander_expandsAtCursorPreservingIndentation() {
        val src = "<body>\n  button.primary{Save}\n</body>"
        val cursor = src.indexOf("{Save}") + "{Save}".length
        val res = EmmetExpander.expandAtCursor(src, cursor, "index.html")
        assertNotNull(res)
        assertEquals("button.primary{Save}", res!!.abbreviation)
        assertEquals("<body>\n  <button class=\"primary\">Save</button>\n</body>", res.updatedContent)
    }

    @Test
    fun tagAutoRename_renamesPairedOpeningAndClosingNestedTagsAtomically() {
        val xml = "<LinearLayout>\n  <LinearLayout>\n    <TextView>Hi</TextView>\n  </LinearLayout>\n</LinearLayout>"
        val innerOpenIdx = xml.indexOf("<LinearLayout>", startIndex = 5) + 3
        val renamed = TagAutoRenameEngine.renamePairedTag(xml, innerOpenIdx, "FrameLayout")
        assertNotNull(renamed)
        assertEquals("LinearLayout", renamed!!.oldTagName)
        assertEquals("FrameLayout", renamed.newTagName)
        assertEquals(
            "<LinearLayout>\n  <FrameLayout>\n    <TextView>Hi</TextView>\n  </FrameLayout>\n</LinearLayout>",
            renamed.updatedContent
        )
    }

    @Test
    fun tagAutoRename_skipsSelfClosingAndHtmlVoidTags() {
        val selfClosing = "<ImageView android:id=\"@+id/logo\" />"
        assertNull(TagAutoRenameEngine.findPairedTagAtCursor(selfClosing, 4))

        val voidHtml = "<br><img src=\"a.png\"><input type=\"text\">"
        assertNull(TagAutoRenameEngine.findPairedTagAtCursor(voidHtml, 2))
        assertNull(TagAutoRenameEngine.findPairedTagAtCursor(voidHtml, 6))
        assertNull(TagAutoRenameEngine.findPairedTagAtCursor(voidHtml, 24))
    }
}
