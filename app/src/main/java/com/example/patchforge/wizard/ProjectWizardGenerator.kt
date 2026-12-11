package com.example.patchforge.wizard

import com.example.patchforge.workspace.ZipWorkspaceManager
import java.io.File

enum class ProjectTemplate(
    val id: String,
    val title: String,
    val subtitle: String
) {
    EMPTY_COMPOSE(
        id = "empty_compose",
        title = "Empty Compose Activity",
        subtitle = "Minimal Material 3 dark/light Kotlin + Jetpack Compose starter."
    ),
    BOTTOM_NAV_COMPOSE(
        id = "bottom_nav_compose",
        title = "Bottom Navigation Compose App",
        subtitle = "3-tab Material 3 NavigationBar scaffold with reactive state."
    ),
    DRAWER_COMPOSE(
        id = "drawer_compose",
        title = "Navigation Drawer Compose App",
        subtitle = "ModalNavigationDrawer + TopAppBar scaffold for multi-section apps."
    )
}

data class ProjectWizardSpec(
    val appName: String,
    val packageId: String,
    val template: ProjectTemplate,
    val minSdk: Int = 26,
    val targetSdk: Int = 36
)

data class GeneratedProjectResult(
    val workspaceDir: File,
    val createdFiles: List<String>,
    val mainActivityRelativePath: String
)

/**
 * 100% offline Android Kotlin + Jetpack Compose project generator supporting 3 clean templates.
 */
object ProjectWizardGenerator {

    private val PACKAGE_REGEX = Regex("""^[a-z][a-z0-9_]*(\.[a-z][a-z0-9_]*)+$""")
    private val RESERVED_KEYWORDS = setOf(
        "abstract", "as", "boolean", "break", "byte", "case", "catch", "char", "class",
        "const", "continue", "default", "do", "double", "else", "enum", "extends", "false",
        "final", "finally", "float", "for", "fun", "if", "implements", "import", "in",
        "instanceof", "int", "interface", "is", "long", "native", "new", "null", "object",
        "package", "private", "protected", "public", "return", "short", "static", "super",
        "switch", "synchronized", "this", "throw", "throws", "transient", "true", "try",
        "val", "var", "void", "volatile", "when", "while"
    )

    fun validatePackageId(packageId: String): String? {
        val clean = packageId.trim()
        if (clean.isBlank()) return "Package ID cannot be empty"
        if (!PACKAGE_REGEX.matches(clean)) {
            return "Use lowercase dot-separated segments (e.g. com.mycompany.myapp)"
        }
        val badSegment = clean.split('.').firstOrNull { it in RESERVED_KEYWORDS }
        if (badSegment != null) {
            return "Package segment '$badSegment' is a reserved keyword"
        }
        return null
    }

    fun generateProject(spec: ProjectWizardSpec, workspacesRoot: File): GeneratedProjectResult {
        val cleanAppName = spec.appName.trim().ifBlank { "MyComposeApp" }
        val cleanPkg = spec.packageId.trim()
        validatePackageId(cleanPkg)?.let { throw IllegalArgumentException(it) }

        val minSdk = spec.minSdk.coerceIn(24, 36)
        val targetSdk = spec.targetSdk.coerceIn(minSdk, 36)
        val compileSdk = maxOf(targetSdk, 36)

        val folderSlug = cleanAppName.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "NewProject" }
        var projectDir = File(workspacesRoot, folderSlug)
        if (projectDir.exists()) {
            projectDir = File(workspacesRoot, "${folderSlug}_${System.currentTimeMillis() % 10000}")
        }
        projectDir.mkdirs()

        val pkgPath = cleanPkg.replace('.', '/')
        val mainActivityRel = "app/src/main/java/$pkgPath/MainActivity.kt"
        val themeRel = "app/src/main/java/$pkgPath/ui/theme/Theme.kt"

        val files = LinkedHashMap<String, String>()
        files["settings.gradle.kts"] = buildSettingsGradle(cleanAppName)
        files["build.gradle.kts"] = buildRootGradle()
        files["gradle.properties"] = buildGradleProperties()
        files["app/build.gradle.kts"] = buildAppGradle(cleanPkg, minSdk, targetSdk, compileSdk)
        files["app/src/main/AndroidManifest.xml"] = buildManifest(cleanPkg)
        files["app/src/main/res/values/strings.xml"] = buildStringsXml(cleanAppName)
        files["app/src/main/res/values/colors.xml"] = buildColorsXml()
        files["app/src/main/res/layout/activity_main_preview.xml"] = buildSampleLayoutXml()
        files[themeRel] = buildThemeKt(cleanPkg)
        files[mainActivityRel] = buildMainActivityKt(cleanPkg, cleanAppName, spec.template)

        for ((relPath, content) in files) {
            ZipWorkspaceManager.writeFileAtomic(projectDir, relPath, content)
        }

        return GeneratedProjectResult(
            workspaceDir = projectDir,
            createdFiles = files.keys.toList(),
            mainActivityRelativePath = mainActivityRel
        )
    }

    private fun buildSettingsGradle(appName: String): String = """
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}
rootProject.name = "${appName.replace("\"", "")}"
include(":app")
""".trimIndent() + "\n"

    private fun buildRootGradle(): String = """
plugins {
    id("com.android.application") version "8.9.1" apply false
    id("org.jetbrains.kotlin.android") version "2.1.20" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.1.20" apply false
}
""".trimIndent() + "\n"

    private fun buildGradleProperties(): String = """
org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8
android.useAndroidX=true
kotlin.code.style=official
android.nonTransitiveRClass=true
""".trimIndent() + "\n"

    private fun buildAppGradle(packageId: String, minSdk: Int, targetSdk: Int, compileSdk: Int): String = """
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "$packageId"
    compileSdk = $compileSdk

    defaultConfig {
        applicationId = "$packageId"
        minSdk = $minSdk
        targetSdk = $targetSdk
        versionCode = 1
        versionName = "1.0.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.02.00")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
}
""".trimIndent() + "\n"

    private fun buildManifest(packageId: String): String = """
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    package="$packageId">

    <application
        android:allowBackup="true"
        android:label="@string/app_name"
        android:supportsRtl="true">
        <activity
            android:name=".MainActivity"
            android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
    </application>
</manifest>
""".trimIndent() + "\n"

    private fun buildStringsXml(appName: String): String {
        val escaped = appName.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        return """
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <string name="app_name">$escaped</string>
    <string name="welcome_subtitle">Built natively with Kotlin &amp; Jetpack Compose</string>
    <string name="cta_get_started">Get Started</string>
</resources>
""".trimIndent() + "\n"
    }

    private fun buildColorsXml(): String = """
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <color name="brand_primary">#38BDF8</color>
    <color name="brand_surface">#111827</color>
    <color name="brand_text">#F8FAFC</color>
</resources>
""".trimIndent() + "\n"

    private fun buildSampleLayoutXml(): String = """
<?xml version="1.0" encoding="utf-8"?>
<LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"
    android:id="@+id/root_container"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:orientation="vertical"
    android:padding="16dp"
    android:background="@color/brand_surface">

    <TextView
        android:id="@+id/title_text"
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:text="@string/app_name"
        android:textColor="@color/brand_text"
        android:textSize="22sp" />

    <TextView
        android:id="@+id/subtitle_text"
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:text="@string/welcome_subtitle"
        android:textColor="#94A3B8"
        android:textSize="14sp" />

    <Button
        android:id="@+id/primary_button"
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:text="@string/cta_get_started" />
</LinearLayout>
""".trimIndent() + "\n"

    private fun buildThemeKt(packageId: String): String = """
package $packageId.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val AppDarkColors = darkColorScheme(
    primary = Color(0xFF38BDF8),
    secondary = Color(0xFF34D399),
    background = Color(0xFF0B1120),
    surface = Color(0xFF111827)
)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AppDarkColors,
        content = content
    )
}
""".trimIndent() + "\n"

    private fun buildMainActivityKt(
        packageId: String,
        appName: String,
        template: ProjectTemplate
    ): String {
        val safeTitle = appName.replace("\"", "")
        return when (template) {
            ProjectTemplate.EMPTY_COMPOSE -> """
package $packageId

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import $packageId.ui.theme.AppTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AppTheme {
                HomeScreen()
            }
        }
    }
}

@Composable
fun HomeScreen() {
    var count by remember { mutableIntStateOf(0) }
    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = "$safeTitle", style = MaterialTheme.typography.headlineMedium)
            Text(text = "Clicks: ${'$'}count", style = MaterialTheme.typography.bodyLarge)
            Button(onClick = { count++ }) {
                Text("Increment Counter")
            }
        }
    }
}
""".trimIndent() + "\n"

            ProjectTemplate.BOTTOM_NAV_COMPOSE -> """
package $packageId

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import $packageId.ui.theme.AppTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AppTheme {
                BottomNavApp()
            }
        }
    }
}

@Composable
fun BottomNavApp() {
    val tabs = listOf("Home", "Explore", "Settings")
    val icons = listOf(Icons.Default.Home, Icons.Default.Explore, Icons.Default.Settings)
    var selectedTab by remember { mutableIntStateOf(0) }

    Scaffold(
        bottomBar = {
            NavigationBar {
                tabs.forEachIndexed { index, title ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = { Icon(icons[index], contentDescription = title) },
                        label = { Text(title) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "$safeTitle — ${'$'}{tabs[selectedTab]}",
                style = MaterialTheme.typography.headlineSmall
            )
        }
    }
}
""".trimIndent() + "\n"

            ProjectTemplate.DRAWER_COMPOSE -> """
package $packageId

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import $packageId.ui.theme.AppTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AppTheme {
                DrawerApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DrawerApp() {
    val sections = listOf("Dashboard", "Projects", "Settings")
    var selected by remember { mutableStateOf(sections.first()) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                Text(
                    text = "$safeTitle",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(16.dp)
                )
                sections.forEach { item ->
                    NavigationDrawerItem(
                        label = { Text(item) },
                        selected = selected == item,
                        onClick = {
                            selected = item
                            scope.launch { drawerState.close() }
                        },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }
            }
        }
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(selected) },
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(Icons.Default.Menu, contentDescription = "Open Menu")
                        }
                    }
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text("$safeTitle • ${'$'}selected", style = MaterialTheme.typography.headlineSmall)
            }
        }
    }
}
""".trimIndent() + "\n"
        }
    }
}
