package com.example.patchforge.plugins

enum class SnippetLanguage(val label: String) {
    ALL("All"),
    KOTLIN("Kotlin / Compose"),
    CPP("C++17 / JNI"),
    PYTHON("Python"),
    WEB("HTML / CSS / JS"),
    GRADLE("Gradle KTS")
}

data class ProSnippetItem(
    val id: String,
    val title: String,
    val description: String,
    val language: SnippetLanguage,
    val code: String
)

/**
 * Curated offline snippet library for Stage 25 Snippets Pro (zero network required).
 */
object BuiltInSnippetsCatalog {

    val allSnippets: List<ProSnippetItem> = listOf(
        // Kotlin / Jetpack Compose
        ProSnippetItem(
            id = "kt_composable",
            title = "@Composable Screen",
            description = "Material 3 screen scaffold with padding",
            language = SnippetLanguage.KOTLIN,
            code = """
                @Composable
                fun SampleScreen(modifier: Modifier = Modifier) {
                    Column(
                        modifier = modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Hello CodeForge",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            """.trimIndent()
        ),
        ProSnippetItem(
            id = "kt_launched_effect",
            title = "LaunchedEffect",
            description = "Run coroutine once when key changes",
            language = SnippetLanguage.KOTLIN,
            code = """
                LaunchedEffect(key1 = Unit) {
                    // Run side effect safely
                }
            """.trimIndent()
        ),
        ProSnippetItem(
            id = "kt_remember_saveable",
            title = "rememberSaveable State",
            description = "Rotation-safe Compose UI state",
            language = SnippetLanguage.KOTLIN,
            code = """var query by rememberSaveable { mutableStateOf("") }"""
        ),
        ProSnippetItem(
            id = "kt_lazy_column",
            title = "LazyColumn List",
            description = "Keyed scrollable list with spacing",
            language = SnippetLanguage.KOTLIN,
            code = """
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(itemsList, key = { it.id }) { item ->
                        Text(text = item.toString())
                    }
                }
            """.trimIndent()
        ),
        // C++17 / JNI
        ProSnippetItem(
            id = "cpp_jni_export",
            title = "JNIEXPORT Function",
            description = "Standard Android JNI C++ entry point",
            language = SnippetLanguage.CPP,
            code = """
                extern "C" JNIEXPORT jstring JNICALL
                Java_com_example_NativeBridge_hello(JNIEnv* env, jobject /* this */) {
                    return env->NewStringUTF("Hello from C++17");
                }
            """.trimIndent()
        ),
        ProSnippetItem(
            id = "cpp_cmake_16kb",
            title = "CMake 16 KB Alignment",
            description = "Android 15/16 page-size linker flag",
            language = SnippetLanguage.CPP,
            code = """
                target_link_options(native_lib PRIVATE "-Wl,-z,max-page-size=16384")
            """.trimIndent()
        ),
        // Python
        ProSnippetItem(
            id = "py_main",
            title = "Python Main Guard",
            description = "Clean entry-point function with __main__",
            language = SnippetLanguage.PYTHON,
            code = """
                def main() -> None:
                    print("Ready")


                if __name__ == "__main__":
                    main()
            """.trimIndent()
        ),
        // HTML / CSS / JS
        ProSnippetItem(
            id = "web_html5",
            title = "HTML5 Starter",
            description = "Responsive mobile-first HTML5 document",
            language = SnippetLanguage.WEB,
            code = """
                <!DOCTYPE html>
                <html lang="en">
                <head>
                  <meta charset="UTF-8">
                  <meta name="viewport" content="width=device-width, initial-scale=1.0">
                  <title>Preview</title>
                </head>
                <body>
                  <main id="app">
                    <h1>Hello Localhost</h1>
                  </main>
                </body>
                </html>
            """.trimIndent()
        ),
        ProSnippetItem(
            id = "web_fetch",
            title = "JS Async Fetch",
            description = "Clean try/catch JSON fetch helper",
            language = SnippetLanguage.WEB,
            code = """
                async function loadData(url) {
                  try {
                    const res = await fetch(url);
                    return await res.json();
                  } catch (err) {
                    console.error(err);
                    return null;
                  }
                }
            """.trimIndent()
        ),
        // Gradle KTS
        ProSnippetItem(
            id = "gradle_release",
            title = "Gradle Release Block",
            description = "R8 minify + shrinkResources for Play Store",
            language = SnippetLanguage.GRADLE,
            code = """
                release {
                    isMinifyEnabled = true
                    isShrinkResources = true
                    isDebuggable = false
                    proguardFiles(
                        getDefaultProguardFile("proguard-android-optimize.txt"),
                        "proguard-rules.pro"
                    )
                }
            """.trimIndent()
        ),
        ProSnippetItem(
            id = "gradle_ndk_16kb",
            title = "Gradle ARM64 ABI Filter",
            description = "64-bit Play Store compliant ndk block",
            language = SnippetLanguage.GRADLE,
            code = """
                ndk {
                    abiFilters += listOf("arm64-v8a", "armeabi-v7a")
                }
            """.trimIndent()
        )
    )

    fun filter(language: SnippetLanguage = SnippetLanguage.ALL, query: String = ""): List<ProSnippetItem> {
        val q = query.trim().lowercase()
        return allSnippets.filter { item ->
            val langOk = language == SnippetLanguage.ALL || item.language == language
            val qOk = q.isEmpty() ||
                item.title.lowercase().contains(q) ||
                item.description.lowercase().contains(q) ||
                item.code.lowercase().contains(q)
            langOk && qOk
        }
    }
}
