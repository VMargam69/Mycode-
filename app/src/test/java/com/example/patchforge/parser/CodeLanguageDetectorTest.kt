package com.example.patchforge.parser

import com.example.patchforge.workspace.CodeLanguage
import org.junit.Assert.assertEquals
import org.junit.Test

class CodeLanguageDetectorTest {

    @Test
    fun detectsUntaggedKotlinAndCompose() {
        val code = """
            @Composable
            fun GreetingCard(name: String) {
                val label = remember { mutableStateOf(name) }
                Text(text = label.value, modifier = Modifier.padding(8.dp))
            }
        """.trimIndent()
        assertEquals(CodeLanguage.KOTLIN, CodeLanguageDetector.detect(code))
    }

    @Test
    fun detectsUntaggedGradleKts() {
        val code = """
            plugins {
                id("com.android.application")
            }
            android {
                namespace = "com.example"
                compileSdk = 36
                defaultConfig {
                    applicationId = "com.example.app"
                }
            }
            dependencies {
                implementation(libs.androidx.core.ktx)
            }
        """.trimIndent()
        assertEquals(CodeLanguage.GRADLE, CodeLanguageDetector.detect(code))
    }

    @Test
    fun detectsUntaggedCppAndJni() {
        val code = """
            #include <jni.h>
            #include <string>

            extern "C" JNIEXPORT jint JNICALL
            Java_com_example_NativeEngine_count(JNIEnv* env, jobject thiz) {
                std::string text = "patch";
                return static_cast<jint>(text.size());
            }
        """.trimIndent()
        assertEquals(CodeLanguage.CPP, CodeLanguageDetector.detect(code))
    }

    @Test
    fun detectsUntaggedCmake() {
        val code = """
            cmake_minimum_required(VERSION 3.22.1)
            project("patchforge_engine")
            add_library(patchforge_engine SHARED engine.cpp)
            target_link_libraries(patchforge_engine log)
        """.trimIndent()
        assertEquals(CodeLanguage.CMAKE, CodeLanguageDetector.detect(code))
    }

    @Test
    fun detectsUntaggedAndroidXml() {
        val code = """
            <?xml version="1.0" encoding="utf-8"?>
            <LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"
                android:layout_width="match_parent"
                android:layout_height="wrap_content" />
        """.trimIndent()
        assertEquals(CodeLanguage.XML, CodeLanguageDetector.detect(code))
    }

    @Test
    fun detectsUntaggedHtmlCssJsJsonAndToml() {
        assertEquals(
            CodeLanguage.HTML,
            CodeLanguageDetector.detect("<!DOCTYPE html><html><body><div class=\"card\">Hi</div></body></html>")
        )
        assertEquals(
            CodeLanguage.CSS,
            CodeLanguageDetector.detect(":root { --bg: #0B0F17; } .panel { display: flex; border-radius: 12px; }")
        )
        assertEquals(
            CodeLanguage.JS,
            CodeLanguageDetector.detect("export async function loadItems() { const el = document.querySelector('#app'); console.log(el); }")
        )
        assertEquals(
            CodeLanguage.JSON,
            CodeLanguageDetector.detect("""{"name": "CodeForge IDE", "version": 13, "enabled": true}""")
        )
        assertEquals(
            CodeLanguage.TOML,
            CodeLanguageDetector.detect("[versions]\nkotlin = \"2.4.21\"\n[libraries]\ncore = { group = \"androidx.core\", version.ref = \"core\" }")
        )
    }

    @Test
    fun prioritizesFilePathAndHintOverContentHeuristics() {
        val ambiguous = "hello world"
        assertEquals(CodeLanguage.KOTLIN, CodeLanguageDetector.detect(ambiguous, filePath = "src/Test.kt"))
        assertEquals(CodeLanguage.CPP, CodeLanguageDetector.detect(ambiguous, hintLang = "cpp"))
        assertEquals(CodeLanguage.PLAIN, CodeLanguageDetector.detect(ambiguous))
    }
}
