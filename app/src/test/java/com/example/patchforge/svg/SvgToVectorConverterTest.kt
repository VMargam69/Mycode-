package com.example.patchforge.svg

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SvgToVectorConverterTest {

    @Test
    fun convertsSvgWithGroupPathCircleAndRectToValidVectorDrawable() {
        val svg = """
            <svg xmlns="http://www.w3.org/2000/svg" width="96" height="96" viewBox="0 0 96 96">
              <rect x="4" y="4" width="88" height="88" rx="16" fill="#131926" stroke="#6366F1" stroke-width="2" />
              <g id="badge_group" transform="translate(2, 4)" fill="#10B981">
                <circle cx="48" cy="48" r="20" fill="#1A2233" stroke="#10B981" stroke-width="3" />
                <path d="M36 48 L45 57 L62 38" fill="none" stroke="#10B981" stroke-width="4" />
                <rect x="10" y="10" width="12" height="8" fill="#F59E0B" />
              </g>
            </svg>
        """.trimIndent()

        val result = SvgToVectorConverter.convertSvgToVectorDrawable(svg)
        assertTrue("Expected SVG conversion to succeed: ${result.exceptionOrNull()}", result.isSuccess)
        val xml = result.getOrThrow()

        assertTrue(xml.contains("""<vector xmlns:android="http://schemas.android.com/apk/res/android""""))
        assertTrue(xml.contains("""android:width="96dp""""))
        assertTrue(xml.contains("""android:height="96dp""""))
        assertTrue(xml.contains("""android:viewportWidth="96""""))
        assertTrue(xml.contains("""android:viewportHeight="96""""))
        assertTrue(xml.contains("""<group"""))
        assertTrue(xml.contains("""android:name="badge_group""""))
        assertTrue(xml.contains("""android:translateX="2""""))
        assertTrue(xml.contains("""android:translateY="4""""))
        assertTrue(xml.contains("""android:pathData="M36 48 L45 57 L62 38""""))
        assertTrue(xml.contains("""android:pathData="M28,48 a20,20 0 1,0 40,0 a20,20 0 1,0 -40,0 Z""""))
        assertTrue(xml.contains("""android:pathData="M10,10 h12 v8 h-12 Z""""))
        assertTrue(xml.contains("A16,16 0 0,1"))
        assertTrue(xml.contains("</vector>"))
    }

    @Test
    fun updatesNodeAttributeAndRoundTripsSerializedSvg() {
        val parsed = SvgToVectorConverter.parseSvg(SvgToVectorConverter.SAMPLE_PATCHFORGE_SVG).getOrThrow()
        val rectNode = parsed.flattenNodes().first { it.tagName == "rect" }

        val updated = SvgToVectorConverter.updateNodeAttribute(
            document = parsed,
            nodeId = rectNode.id,
            attrName = "fill",
            attrValue = "#FF00AA"
        )
        assertTrue(updated.rawXml.contains("""fill="#FF00AA""""))

        val reparsed = SvgToVectorConverter.parseSvg(updated.rawXml).getOrThrow()
        val reparsedRect = reparsed.flattenNodes().first { it.tagName == "rect" }
        assertEquals("#FF00AA", reparsedRect.attributes["fill"])
    }

    @Test
    fun sanitizesArbitraryFilenamesToValidAndroidDrawableNames() {
        assertEquals("ic_my_logo_2", SvgToVectorConverter.sanitizeDrawableResourceName("My Logo (2).svg"))
        assertEquals("ic_home", SvgToVectorConverter.sanitizeDrawableResourceName("ic_home.svg"))
        assertEquals("ic_vector_asset", SvgToVectorConverter.sanitizeDrawableResourceName("---.svg"))
        assertEquals("ic_app_badge", SvgToVectorConverter.sanitizeDrawableResourceName("/storage/emulated/0/Download/App-Badge!.SVG"))
    }

    @Test
    fun blocksXxeDoctypeAndEntityPayloadsWithSecurityException() {
        val maliciousSvg = """
            <?xml version="1.0" encoding="UTF-8"?>
            <!DOCTYPE foo [ <!ENTITY xxe SYSTEM "file:///etc/passwd"> ]>
            <svg xmlns="http://www.w3.org/2000/svg" width="24" height="24" viewBox="0 0 24 24">
              <path d="M0 0 L24 24" fill="&xxe;" />
            </svg>
        """.trimIndent()

        val parseResult = SvgToVectorConverter.parseSvg(maliciousSvg)
        assertFalse("XXE SVG payload must be rejected", parseResult.isSuccess)
        assertTrue(
            "Expected SecurityException for XXE payload, got ${parseResult.exceptionOrNull()}",
            parseResult.exceptionOrNull() is SecurityException
        )

        val convertResult = SvgToVectorConverter.convertSvgToVectorDrawable(maliciousSvg)
        assertFalse("XXE SVG conversion must fail", convertResult.isSuccess)
        assertTrue(convertResult.exceptionOrNull() is SecurityException)
    }
}
