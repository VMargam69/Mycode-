package com.example.patchforge.editor

import com.example.patchforge.workspace.CodeLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartColorFormatterTest {

    @Test
    fun `formats smart color syntax by file extension`() {
        assertEquals(
            "Color(0xFF6366F1)",
            SmartColorFormatter.formatColorForFile("ui/theme/Color.kt", 99, 102, 241)
        )
        assertEquals(
            "#6366F1",
            SmartColorFormatter.formatColorForFile("res/values/colors.xml", 99, 102, 241)
        )
        assertEquals(
            "#10B981",
            SmartColorFormatter.formatColorForFile("web/styles.css", 16, 185, 129)
        )
        assertEquals(
            "0xFF6366F1",
            SmartColorFormatter.formatColorForFile("cpp/engine.cpp", 99, 102, 241)
        )
        // Translucent XML includes alpha hex prefix
        assertEquals(
            "#806366F1",
            SmartColorFormatter.formatColorForFile("res/layout/main.xml", 99, 102, 241, alpha = 128)
        )
    }

    @Test
    fun `parses valid 6-digit and 8-digit hex colors and rejects invalid strings`() {
        val rgb = SmartColorFormatter.parseHexColor("#6366F1")
        assertNotNull(rgb)
        assertEquals(255, rgb!![0])
        assertEquals(99, rgb[1])
        assertEquals(102, rgb[2])
        assertEquals(241, rgb[3])

        val argb = SmartColorFormatter.parseHexColor("0x8010B981")
        assertNotNull(argb)
        assertEquals(0x80, argb!![0])
        assertEquals(0x10, argb[1])

        assertNull(SmartColorFormatter.parseHexColor("#ZZZ"))
    }

    @Test
    fun `detects and converts LF and CRLF while preserving Odia ZWJ and ZWNJ`() {
        val odiaWithZwj = "val title = \"ଶ୍ରୀ\u200Dଜଗନ୍ନାଥ\u200C\"\nval ok = true"
        assertEquals(NewLineMode.LF, SmartColorFormatter.detectNewLineMode(odiaWithZwj))

        val crlf = SmartColorFormatter.convertNewLineMode(odiaWithZwj, NewLineMode.CRLF)
        assertEquals(NewLineMode.CRLF, SmartColorFormatter.detectNewLineMode(crlf))
        assertTrue(crlf.contains("\u200D"))
        assertTrue(crlf.contains("\u200C"))
        assertTrue(crlf.contains("\r\n"))

        val backToLf = SmartColorFormatter.convertNewLineMode(crlf, NewLineMode.LF)
        assertEquals(odiaWithZwj, backToLf)
    }

    @Test
    fun `formats Kotlin indentation cleanly without mutating Odia literals`() {
        val zwj = "\u200D"
        val messy = """
        fun greet() {
        val msg = "ଓଡ଼ିଆ${zwj}ଭାଷା"
        if (msg.isNotEmpty()) {
        println(msg)
        }
        }
        """.trimIndent()

        val formatted = SmartColorFormatter.formatCodeIndentation(messy, CodeLanguage.KOTLIN)
        val lines = formatted.split('\n')
        assertEquals("fun greet() {", lines[0])
        assertEquals("    val msg = \"ଓଡ଼ିଆ${zwj}ଭାଷା\"", lines[1])
        assertEquals("    if (msg.isNotEmpty()) {", lines[2])
        assertEquals("        println(msg)", lines[3])
        assertEquals("    }", lines[4])
        assertEquals("}", lines[5])
    }
}
