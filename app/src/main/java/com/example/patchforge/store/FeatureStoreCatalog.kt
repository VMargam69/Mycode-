package com.example.patchforge.store

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

data class FeatureDependency(
    val id: String,
    val title: String,
    val description: String,
    val group: String,
    val artifact: String,
    val bundledVersion: String,
    val extraLines: List<String> = emptyList()
) {
    fun gradleLines(resolvedVersion: String? = null): List<String> {
        val ver = resolvedVersion?.takeIf { it.isNotBlank() } ?: bundledVersion
        val primary = "    implementation(\"$group:$artifact:$ver\")"
        val extras = extraLines.map { it.replace("\${VERSION}", ver) }
        return listOf(primary) + extras
    }
}

data class FeaturePermission(
    val id: String,
    val title: String,
    val androidPermission: String,
    val description: String
)

data class FeatureCodeSnippet(
    val id: String,
    val title: String,
    val languageBadge: String,
    val description: String,
    val code: String
)

/**
 * Curated offline-first Feature & Snippet Store with optional online Maven Central latest-version lookup
 * and strictly idempotent Gradle/Manifest injectors.
 */
object FeatureStoreCatalog {

    val dependencies: List<FeatureDependency> = listOf(
        FeatureDependency(
            id = "room",
            title = "Room Database + KSP",
            description = "SQLite ORM with Kotlin Coroutines Flow support.",
            group = "androidx.room",
            artifact = "room-runtime",
            bundledVersion = "2.7.0",
            extraLines = listOf(
                "    implementation(\"androidx.room:room-ktx:\${VERSION}\")",
                "    ksp(\"androidx.room:room-compiler:\${VERSION}\")"
            )
        ),
        FeatureDependency(
            id = "retrofit",
            title = "Retrofit + Kotlinx Serialization",
            description = "Type-safe REST networking with Kotlinx JSON converter.",
            group = "com.squareup.retrofit2",
            artifact = "retrofit",
            bundledVersion = "2.11.0",
            extraLines = listOf(
                "    implementation(\"org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.0\")"
            )
        ),
        FeatureDependency(
            id = "coroutines",
            title = "Kotlin Coroutines Android",
            description = "Structured concurrency with Dispatchers.Main & Flow.",
            group = "org.jetbrains.kotlinx",
            artifact = "kotlinx-coroutines-android",
            bundledVersion = "1.10.2"
        ),
        FeatureDependency(
            id = "compose_icons",
            title = "Compose Material Icons Extended",
            description = "Full Material Symbols icon pack for Jetpack Compose.",
            group = "androidx.compose.material",
            artifact = "material-icons-extended",
            bundledVersion = "1.7.8"
        ),
        FeatureDependency(
            id = "admob",
            title = "Google Mobile Ads (AdMob)",
            description = "Official Google Play Services Ads SDK for monetization.",
            group = "com.google.android.gms",
            artifact = "play-services-ads",
            bundledVersion = "24.1.0"
        ),
        FeatureDependency(
            id = "coil",
            title = "Coil Compose Image Loader",
            description = "Fast Coroutine-backed async image loader for Compose.",
            group = "io.coil-kt.coil3",
            artifact = "coil-compose",
            bundledVersion = "3.1.0"
        )
    )

    val permissions: List<FeaturePermission> = listOf(
        FeaturePermission(
            id = "internet",
            title = "Internet Access",
            androidPermission = "android.permission.INTERNET",
            description = "Allow HTTPS/REST network requests."
        ),
        FeaturePermission(
            id = "notifications",
            title = "Post Notifications (Android 13+)",
            androidPermission = "android.permission.POST_NOTIFICATIONS",
            description = "Show runtime notifications and foreground build alerts."
        ),
        FeaturePermission(
            id = "camera",
            title = "Camera",
            androidPermission = "android.permission.CAMERA",
            description = "Capture photos/video or scan QR codes via CameraX."
        ),
        FeaturePermission(
            id = "location",
            title = "Fine Location (GPS)",
            androidPermission = "android.permission.ACCESS_FINE_LOCATION",
            description = "Access precise GPS coordinates."
        ),
        FeaturePermission(
            id = "fg_datasync",
            title = "Foreground Service (Data Sync)",
            androidPermission = "android.permission.FOREGROUND_SERVICE_DATA_SYNC",
            description = "Run long-lived background sync/build tasks reliably."
        )
    )

    val snippets: List<FeatureCodeSnippet> = listOf(
        FeatureCodeSnippet(
            id = "compose_screen",
            title = "Kotlin Compose Screen",
            languageBadge = "KT",
            description = "Edge-to-edge Material 3 Scaffold screen with TopAppBar.",
            code = """
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeatureScreen(
    title: String,
    onActionClick: () -> Unit
) {
    Scaffold(
        topBar = { TopAppBar(title = { Text(title) }) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(text = title, style = MaterialTheme.typography.headlineSmall)
            Button(onClick = onActionClick) {
                Text("Continue")
            }
        }
    }
}
""".trimIndent()
        ),
        FeatureCodeSnippet(
            id = "viewmodel_stateflow",
            title = "ViewModel + StateFlow",
            languageBadge = "KT",
            description = "Unidirectional MVVM ViewModel with immutable UiState.",
            code = """
data class FeatureUiState(
    val isLoading: Boolean = false,
    val items: List<String> = emptyList(),
    val error: String? = null
)

class FeatureViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(FeatureUiState())
    val uiState: StateFlow<FeatureUiState> = _uiState.asStateFlow()

    fun addItem(label: String) {
        _uiState.update { it.copy(items = it.items + label) }
    }
}
""".trimIndent()
        ),
        FeatureCodeSnippet(
            id = "cpp_jni_bridge",
            title = "C++17 JNI Bridge Boilerplate",
            languageBadge = "CPP",
            description = "16 KB safe C++17 JNI function with clean UTF-8 release.",
            code = """
#include <jni.h>
#include <string>

extern "C"
JNIEXPORT jstring JNICALL
Java_com_example_NativeBridge_nativeGreet(
    JNIEnv* env,
    jobject /* thiz */,
    jstring name) {
    const char* utf = env->GetStringUTFChars(name, nullptr);
    std::string result = std::string("Hello from C++17, ") + (utf ? utf : "");
    if (utf) env->ReleaseStringUTFChars(name, utf);
    return env->NewStringUTF(result.c_str());
}
""".trimIndent()
        )
    )

    /**
     * Idempotently injects [dep] into `app/build.gradle.kts` (or `build.gradle`).
     * Never duplicates an existing `group:artifact` coordinate.
     */
    fun injectDependencyIntoGradle(
        gradleContent: String,
        dep: FeatureDependency,
        resolvedVersion: String? = null
    ): String {
        val linesToInsert = dep.gradleLines(resolvedVersion).filter { line ->
            val coord = extractCoordinatePrefix(line)
            coord == null || !gradleContent.contains(coord)
        }
        if (linesToInsert.isEmpty()) return gradleContent

        val depsRegex = Regex("""(?m)^\s*dependencies\s*\{""")
        val match = depsRegex.find(gradleContent)
        if (match == null) {
            val suffix = if (gradleContent.endsWith("\n")) "" else "\n"
            return gradleContent + suffix + "\ndependencies {\n" + linesToInsert.joinToString("\n") + "\n}\n"
        }

        // Find matching closing brace of dependencies { ... }
        var depth = 0
        var closeIdx = -1
        for (i in match.range.last until gradleContent.length) {
            when (gradleContent[i]) {
                '{' -> depth++
                '}' -> {
                    depth--
                    if (depth == 0) {
                        closeIdx = i
                        break
                    }
                }
            }
        }
        if (closeIdx == -1) return gradleContent

        val insertion = linesToInsert.joinToString("\n") + "\n"
        val prefix = gradleContent.substring(0, closeIdx)
        val needsNewline = prefix.isNotEmpty() && !prefix.endsWith("\n")
        return prefix + (if (needsNewline) "\n" else "") + insertion + gradleContent.substring(closeIdx)
    }

    /**
     * Idempotently injects `<uses-permission android:name="..." />` into `AndroidManifest.xml`.
     */
    fun injectPermissionIntoManifest(
        manifestContent: String,
        permission: FeaturePermission
    ): String {
        if (manifestContent.contains(permission.androidPermission)) {
            return manifestContent
        }
        val tag = "    <uses-permission android:name=\"${permission.androidPermission}\" />\n"
        val appTagRegex = Regex("""(?m)^[ \t]*<application\b""")
        val appMatch = appTagRegex.find(manifestContent)
        if (appMatch != null) {
            return manifestContent.substring(0, appMatch.range.first) + tag + manifestContent.substring(appMatch.range.first)
        }
        val manifestClose = manifestContent.lastIndexOf("</manifest>")
        return if (manifestClose != -1) {
            manifestContent.substring(0, manifestClose) + tag + manifestContent.substring(manifestClose)
        } else {
            manifestContent + "\n" + tag
        }
    }

    /**
     * Optional online Maven Central Search API query to refresh latest stable versions.
     * Falls back silently to empty map when offline or rate-limited.
     */
    suspend fun fetchLatestMavenVersions(): Map<String, String> = withContext(Dispatchers.IO) {
        val resolved = LinkedHashMap<String, String>()
        for (dep in dependencies) {
            val latest = queryMavenCentralLatest(dep.group, dep.artifact)
            if (latest != null) {
                resolved[dep.id] = latest
            }
        }
        resolved
    }

    private fun queryMavenCentralLatest(group: String, artifact: String): String? {
        return runCatching {
            val q = URLEncoder.encode("g:\"$group\" AND a:\"$artifact\"", StandardCharsets.UTF_8.name())
            val url = URL("https://search.maven.org/solrsearch/select?q=$q&rows=1&wt=json")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 8_000
                setRequestProperty("User-Agent", "PatchForge-IDE/1.0")
            }
            try {
                if (conn.responseCode != 200) return null
                val body = conn.inputStream.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
                val docs = JSONObject(body).optJSONObject("response")?.optJSONArray("docs") ?: return null
                if (docs.length() == 0) return null
                docs.getJSONObject(0).optString("latestVersion", "").ifBlank { null }
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    private fun extractCoordinatePrefix(gradleLine: String): String? {
        val match = Regex("""["']([A-Za-z0-9_.\-]+:[A-Za-z0-9_.\-]+):""").find(gradleLine)
        return match?.groupValues?.getOrNull(1)
    }
}
