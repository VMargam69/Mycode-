package com.example.patchforge.plugin.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class BuildLogParserTest {

    private val root = "/data/user/0/com.aistudio.patchforge/files/workspaces/demo"

    @Test
    fun parsesKotlin2UriErrorAndRelativizesPath() {
        val line = "e: file://$root/app/src/main/java/com/example/MainActivity.kt:42:15 Unresolved reference: unknownSymbol"
        val parsed = BuildLogParser.parseError(line, projectRootPath = root)

        assertNotNull(parsed)
        assertEquals("app/src/main/java/com/example/MainActivity.kt", parsed!!.filePath)
        assertEquals(42, parsed.line)
        assertEquals(15, parsed.column)
        assertEquals(LogSeverity.ERROR, parsed.severity)
        assertEquals("Unresolved reference: unknownSymbol", parsed.message)
    }

    @Test
    fun parsesKotlinLegacyParenWarning() {
        val line = "w: $root/app/src/main/java/Helper.kt: (19, 8): Variable 'temp' is never used"
        val parsed = BuildLogParser.parseError(line, projectRootPath = root)

        assertNotNull(parsed)
        assertEquals("app/src/main/java/Helper.kt", parsed!!.filePath)
        assertEquals(19, parsed.line)
        assertEquals(8, parsed.column)
        assertEquals(LogSeverity.WARN, parsed.severity)
        assertEquals("Variable 'temp' is never used", parsed.message)
    }

    @Test
    fun parsesClangCppErrorWithExactLineAndColumn() {
        val line = "$root/app/src/main/cpp/native_math.cpp:120:5: error: expected ';' after expression"
        val parsed = BuildLogParser.parseError(line, projectRootPath = root)

        assertNotNull(parsed)
        assertEquals("app/src/main/cpp/native_math.cpp", parsed!!.filePath)
        assertEquals(120, parsed.line)
        assertEquals(5, parsed.column)
        assertEquals(LogSeverity.ERROR, parsed.severity)
        assertEquals("expected ';' after expression", parsed.message)
    }

    @Test
    fun parsesJavaCompilerError() {
        val line = "$root/app/src/main/java/LegacyUtil.java:88: error: cannot find symbol"
        val parsed = BuildLogParser.parseError(line, projectRootPath = root)

        assertNotNull(parsed)
        assertEquals("app/src/main/java/LegacyUtil.java", parsed!!.filePath)
        assertEquals(88, parsed.line)
        assertNull(parsed.column)
        assertEquals(LogSeverity.ERROR, parsed.severity)
        assertEquals("cannot find symbol", parsed.message)
    }

    @Test
    fun parsesGradleScriptErrorAndClassifiesSeverities() {
        val gradleLine = "Build file '$root/app/build.gradle.kts' line: 54"
        val parsed = BuildLogParser.parseError(gradleLine, projectRootPath = root)

        assertNotNull(parsed)
        assertEquals("app/build.gradle.kts", parsed!!.filePath)
        assertEquals(54, parsed.line)
        assertEquals(LogSeverity.ERROR, parsed.severity)

        assertEquals(LogSeverity.TASK, BuildLogParser.classifySeverity("> Task :app:compileDebugKotlin"))
        assertEquals(LogSeverity.SUCCESS, BuildLogParser.classifySeverity("BUILD SUCCESSFUL in 4s"))
        assertEquals(LogSeverity.ERROR, BuildLogParser.classifySeverity("BUILD FAILED in 2s"))
        assertEquals(LogSeverity.WARN, BuildLogParser.classifySeverity("WARNING: First build requires online cache"))
    }
}
