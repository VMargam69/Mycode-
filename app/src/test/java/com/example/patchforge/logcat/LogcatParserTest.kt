package com.example.patchforge.logcat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LogcatParserTest {

    @Test
    fun `parses threadtime lines with severity tag and stacktrace reference`() {
        val raw = "12-11 10:15:23.456 12345 12367 E AndroidRuntime: \tat com.example.MainActivity.onCreate(MainActivity.kt:42)"
        val entry = LogcatParser.parseLine(1L, raw)

        assertEquals(1L, entry.id)
        assertEquals("12-11 10:15:23.456", entry.timestamp)
        assertEquals("12345", entry.pid)
        assertEquals("12367", entry.tid)
        assertEquals(LogcatLevel.ERROR, entry.level)
        assertEquals("AndroidRuntime", entry.tag)
        assertEquals("MainActivity.kt", entry.sourceFile)
        assertEquals(42, entry.sourceLine)
    }

    @Test
    fun `parses all severity levels V D I W E accurately`() {
        val levels = listOf(
            'V' to LogcatLevel.VERBOSE,
            'D' to LogcatLevel.DEBUG,
            'I' to LogcatLevel.INFO,
            'W' to LogcatLevel.WARN,
            'E' to LogcatLevel.ERROR
        )
        for ((ch, expected) in levels) {
            val line = "12-11 09:00:01.001 900 901 $ch PatchForge: test message"
            val entry = LogcatParser.parseLine(2L, line)
            assertEquals(expected, entry.level)
            assertEquals("PatchForge", entry.tag)
            assertEquals("test message", entry.message)
        }
    }

    @Test
    fun `extracts Kotlin Java and Cpp stacktrace file and line numbers`() {
        assertEquals(
            "NativeBridge.java" to 108,
            LogcatParser.extractStacktraceLocation("at com.example.NativeBridge.call(NativeBridge.java:108)")
        )
        assertEquals(
            "patchforge_engine.cpp" to 215,
            LogcatParser.extractStacktraceLocation("Assertion failed at patchforge_engine.cpp:215")
        )
        assertNull(LogcatParser.extractStacktraceLocation("Normal log line without source file"))
    }
}
