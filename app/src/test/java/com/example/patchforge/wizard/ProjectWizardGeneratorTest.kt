package com.example.patchforge.wizard

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.charset.StandardCharsets

class ProjectWizardGeneratorTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun validatePackageIdAcceptsValidAndRejectsInvalidPackages() {
        assertNull(ProjectWizardGenerator.validatePackageId("com.patchforge.myapp"))
        assertNull(ProjectWizardGenerator.validatePackageId("org.odisha.weather_2026"))

        assertNotNull(ProjectWizardGenerator.validatePackageId(""))
        assertNotNull(ProjectWizardGenerator.validatePackageId("singleword"))
        assertNotNull(ProjectWizardGenerator.validatePackageId("com.UpperCase.app"))
        assertNotNull(ProjectWizardGenerator.validatePackageId("com.class.reserved"))
    }

    @Test
    fun generateAllThreeComposeTemplatesCreatesCompleteRunnableStructure() {
        val root = tempFolder.newFolder("wizard_workspaces")

        for (template in ProjectTemplate.entries) {
            val spec = ProjectWizardSpec(
                appName = "Test_${template.id}",
                packageId = "com.example.${template.id}",
                template = template,
                minSdk = 26,
                targetSdk = 36
            )

            val generated = ProjectWizardGenerator.generateProject(spec, root)
            val ws = generated.workspaceDir

            assertTrue(File(ws, "settings.gradle.kts").exists())
            assertTrue(File(ws, "build.gradle.kts").exists())
            assertTrue(File(ws, "gradle.properties").exists())
            assertTrue(File(ws, "app/build.gradle.kts").exists())
            assertTrue(File(ws, "app/src/main/AndroidManifest.xml").exists())
            assertTrue(File(ws, "app/src/main/res/values/strings.xml").exists())
            assertTrue(File(ws, "app/src/main/res/layout/activity_main_preview.xml").exists())
            assertTrue(File(ws, generated.mainActivityRelativePath).exists())

            val appGradle = File(ws, "app/build.gradle.kts").readText(StandardCharsets.UTF_8)
            assertTrue(appGradle.contains("applicationId = \"${spec.packageId}\""))
            assertTrue(appGradle.contains("minSdk = 26"))
            assertTrue(appGradle.contains("targetSdk = 36"))

            val mainKt = File(ws, generated.mainActivityRelativePath).readText(StandardCharsets.UTF_8)
            assertTrue(mainKt.contains("package ${spec.packageId}"))
            when (template) {
                ProjectTemplate.EMPTY_COMPOSE -> assertTrue(mainKt.contains("fun HomeScreen()"))
                ProjectTemplate.BOTTOM_NAV_COMPOSE -> assertTrue(mainKt.contains("NavigationBar"))
                ProjectTemplate.DRAWER_COMPOSE -> assertTrue(mainKt.contains("ModalNavigationDrawer"))
            }
        }
    }
}
