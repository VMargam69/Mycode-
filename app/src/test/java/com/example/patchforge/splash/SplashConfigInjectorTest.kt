package com.example.patchforge.splash

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SplashConfigInjectorTest {

    @Test
    fun injectsSplashDependencyIdempotentlyWithoutDuplication() {
        val initialGradle = """
            plugins {
                id("com.android.application")
            }

            dependencies {
                implementation("androidx.core:core-ktx:1.15.0")
            }
        """.trimIndent()

        val once = SplashConfigInjector.injectSplashDependencyIntoGradle(initialGradle, isKotlinDsl = true)
        assertTrue(once.contains("""implementation("${SplashConfigInjector.SPLASH_DEPENDENCY_COORDINATE}")"""))

        val twice = SplashConfigInjector.injectSplashDependencyIntoGradle(once, isKotlinDsl = true)
        assertEquals("Second Gradle injection must be strictly idempotent", once, twice)
        assertEquals(
            1,
            Regex("core-splashscreen").findAll(twice).count()
        )
    }

    @Test
    fun injectsInstallSplashScreenBeforeSuperOnCreateIdempotently() {
        val initialActivity = """
            package com.example.demo

            import android.os.Bundle
            import androidx.activity.ComponentActivity

            class MainActivity : ComponentActivity() {
                override fun onCreate(savedInstanceState: Bundle?) {
                    super.onCreate(savedInstanceState)
                }
            }
        """.trimIndent()

        val config = SplashConfig(
            durationSeconds = 0.8f,
            exitAnimation = SplashExitAnimation.FADE_OUT
        )

        val once = SplashConfigInjector.injectInstallSplashScreenIntoMainActivity(initialActivity, config)
        val installIdx = once.indexOf("installSplashScreen()")
        val superIdx = once.indexOf("super.onCreate(savedInstanceState)")

        assertTrue(once.contains("import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen"))
        assertTrue("installSplashScreen() must be injected", installIdx >= 0)
        assertTrue("super.onCreate must remain intact", superIdx > installIdx)
        assertTrue(once.contains("setKeepOnScreenCondition"))
        assertTrue(once.contains("setOnExitAnimationListener"))

        val twice = SplashConfigInjector.injectInstallSplashScreenIntoMainActivity(once, config)
        assertEquals("Second MainActivity injection must be strictly idempotent", once, twice)
    }

    @Test
    fun buildsLightDarkThemesGradientDrawableAndUpdatesManifestLauncherTheme() {
        val existingThemes = """
            <?xml version="1.0" encoding="utf-8"?>
            <resources>
                <style name="Theme.MyDemo" parent="android:Theme.Material.Light.NoActionBar" />
            </resources>
        """.trimIndent()

        val config = SplashConfig(
            lightBgHex = "#F8FAFC",
            darkBgHex = "#0B0F17",
            useLightGradient = true,
            iconBgHex = "#6366F1",
            iconBgTransparent = false
        )

        val lightXml = SplashConfigInjector.buildLightThemesXml(existingThemes, config)
        assertTrue(lightXml.contains("""<style name="Theme.MyDemo""""))
        assertTrue(lightXml.contains("""<style name="Theme.App.Starting" parent="Theme.SplashScreen">"""))
        assertTrue(lightXml.contains("""<item name="windowSplashScreenBackground">#F8FAFC</item>"""))
        assertTrue(lightXml.contains("""<item name="windowSplashScreenIconBackgroundColor">#6366F1</item>"""))
        assertTrue(lightXml.contains("""<item name="postSplashScreenTheme">@style/Theme.MyDemo</item>"""))
        assertTrue(lightXml.contains("""@drawable/bg_splash_light_gradient"""))

        // Re-running must replace existing Theme.App.Starting cleanly rather than duplicating it
        val lightXmlAgain = SplashConfigInjector.buildLightThemesXml(lightXml, config)
        assertEquals(1, Regex("""name="Theme\.App\.Starting"""").findAll(lightXmlAgain).count())

        val darkXml = SplashConfigInjector.buildDarkThemesXml(null, config, postSplashThemeName = "Theme.MyDemo")
        assertTrue(darkXml.contains("""<item name="windowSplashScreenBackground">#0B0F17</item>"""))
        assertTrue(darkXml.contains("""<item name="postSplashScreenTheme">@style/Theme.MyDemo</item>"""))

        val gradientXml = SplashConfigInjector.buildLightGradientDrawableXml(config)
        assertTrue(gradientXml.contains("""android:startColor="#F8FAFC""""))
        assertTrue(gradientXml.contains("""android:endColor="#6366F1""""))

        val manifest = """
            <manifest xmlns:android="http://schemas.android.com/apk/res/android">
                <application android:label="Demo">
                    <activity
                        android:name=".MainActivity"
                        android:exported="true"
                        android:theme="@style/Theme.MyDemo">
                        <intent-filter>
                            <action android:name="android.intent.action.MAIN" />
                            <category android:name="android.intent.category.LAUNCHER" />
                        </intent-filter>
                    </activity>
                </application>
            </manifest>
        """.trimIndent()

        val updatedManifest = SplashConfigInjector.updateManifestLauncherTheme(manifest)
        assertTrue(updatedManifest.contains("""android:theme="@style/Theme.App.Starting""""))
        assertTrue(updatedManifest.contains("""android:name=".MainActivity""""))
    }
}
