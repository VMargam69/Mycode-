package com.example.patchforge.preview

import com.example.patchforge.workspace.ZipWorkspaceManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class XmlLayoutPreviewParserTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun parsesNestedWidgetsResolvesResourcesAndFlagsCustomUnsupportedViews() {
        val ws = tempFolder.newFolder("ws_xml_preview")
        ZipWorkspaceManager.writeFileAtomic(
            ws,
            "app/src/main/res/values/strings.xml",
            """
            <resources>
                <string name="hero_title">ନମସ୍କାର PatchForge</string>
                <string name="btn_go">Launch Preview</string>
            </resources>
            """.trimIndent()
        )
        ZipWorkspaceManager.writeFileAtomic(
            ws,
            "app/src/main/res/values/colors.xml",
            """
            <resources>
                <color name="bg_dark">#0F172A</color>
                <color name="txt_light">#F8FAFC</color>
            </resources>
            """.trimIndent()
        )

        val resources = XmlLayoutPreviewParser.loadProjectResources(ws)
        assertEquals("ନମସ୍କାର PatchForge", resources.strings["hero_title"])
        assertEquals("#0F172A", resources.colors["bg_dark"])

        val xml = """
            <?xml version="1.0" encoding="utf-8"?>
            <LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"
                android:id="@+id/root_layout"
                android:layout_width="match_parent"
                android:layout_height="match_parent"
                android:orientation="vertical"
                android:background="@color/bg_dark"
                android:padding="16dp">

                <TextView
                    android:id="@+id/title_tv"
                    android:layout_width="match_parent"
                    android:layout_height="wrap_content"
                    android:text="@string/hero_title"
                    android:textColor="@color/txt_light"
                    android:textSize="20sp" />

                <Button
                    android:id="@+id/go_btn"
                    android:layout_width="wrap_content"
                    android:layout_height="wrap_content"
                    android:text="@string/btn_go" />

                <com.custom.ChartView
                    android:id="@+id/custom_chart"
                    android:layout_width="match_parent"
                    android:layout_height="120dp" />
            </LinearLayout>
        """.trimIndent()

        val result = XmlLayoutPreviewParser.parse(xml, resources)
        assertNull(result.errorMessage)
        val root = result.root
        assertNotNull(root)
        assertEquals("LinearLayout", root?.simpleTag)
        assertEquals("#0F172A", root?.backgroundColorHex)
        assertEquals(3, root?.children?.size)

        val textView = root?.children?.get(0)
        assertEquals("ନମସ୍କାର PatchForge", textView?.text)
        assertEquals("#F8FAFC", textView?.textColorHex)
        assertEquals(20f, textView?.textSizeSp)

        val customView = root?.children?.get(2)
        assertFalse(customView?.isSupported ?: true)
        assertTrue(result.unsupportedTags.contains("com.custom.ChartView"))
    }

    @Test
    fun malformedXmlAndXxeDoctypeAreHandledSafelyWithoutCrash() {
        val malformed = XmlLayoutPreviewParser.parse("<LinearLayout><TextView></LinearLayout>")
        assertNotNull(malformed.errorMessage)
        assertNull(malformed.root)

        val xxeAttempt = """
            <?xml version="1.0"?>
            <!DOCTYPE foo [ <!ENTITY xxe SYSTEM "file:///etc/passwd"> ]>
            <LinearLayout><TextView android:text="&xxe;"/></LinearLayout>
        """.trimIndent()
        val blocked = XmlLayoutPreviewParser.parse(xxeAttempt)
        assertNotNull(blocked.errorMessage)
        assertNull(blocked.root)
    }

    @Test
    fun layoutXmlPathDetectionMatchesOnlyResLayoutXmlFiles() {
        assertTrue(XmlLayoutPreviewParser.isLayoutXmlPath("app/src/main/res/layout/activity_main.xml"))
        assertTrue(XmlLayoutPreviewParser.isLayoutXmlPath("app/src/main/res/layout-land/fragment_home.xml"))
        assertFalse(XmlLayoutPreviewParser.isLayoutXmlPath("app/src/main/res/values/strings.xml"))
        assertFalse(XmlLayoutPreviewParser.isLayoutXmlPath("app/src/main/java/MainActivity.kt"))
    }
}
