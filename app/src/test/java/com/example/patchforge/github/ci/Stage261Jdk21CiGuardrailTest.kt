package com.example.patchforge.github.ci

import com.example.patchforge.github.GitHubCiManager
import com.example.patchforge.github.ProjectGitHubConfig
import com.example.patchforge.guide.GuideLanguage
import com.example.patchforge.perfaudit.ComposeMetricsAndBenchmarkParser
import java.io.File
import java.text.Normalizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class Stage261Jdk21CiGuardrailTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun gitHubCiManagerDefaultsToJdk21AndPreservesExplicitSelection() {
        val defaultCfg = ProjectGitHubConfig()
        assertEquals(21, defaultCfg.javaVersion)
        assertTrue(defaultCfg.toJsonString().contains("\"javaVersion\": 21"))

        val parsedMissing = ProjectGitHubConfig.fromJsonString("""{"repoFullName":"acme/demo"}""")
        assertEquals(21, parsedMissing.javaVersion)

        val parsedInvalid = ProjectGitHubConfig.fromJsonString("""{"javaVersion":8}""")
        assertEquals(21, parsedInvalid.javaVersion)

        val parsedExplicit17 = ProjectGitHubConfig.fromJsonString("""{"javaVersion":17}""")
        assertEquals(17, parsedExplicit17.javaVersion)

        val defaultYaml = GitHubCiManager.generateWorkflowYaml(defaultCfg)
        assertTrue(defaultYaml.contains("Set up JDK 21"))
        assertTrue(defaultYaml.contains("java-version: '21'"))

        val explicit11Yaml = GitHubCiManager.generateWorkflowYaml(defaultCfg.copy(javaVersion = 11))
        assertTrue(explicit11Yaml.contains("java-version: '11'"))

        val explicit17Yaml = GitHubCiManager.generateWorkflowYaml(defaultCfg.copy(javaVersion = 17))
        assertTrue(explicit17Yaml.contains("java-version: '17'"))

        val invalidFallbackYaml = GitHubCiManager.generateWorkflowYaml(defaultCfg.copy(javaVersion = 99))
        assertTrue(invalidFallbackYaml.contains("java-version: '21'"))
    }

    @Test
    fun composeMetricsWorkflowDefaultsToJdk21() {
        val defaultYaml = ComposeMetricsAndBenchmarkParser.generateCloudPerfWorkflowYaml()
        assertTrue(defaultYaml.contains("Set up JDK 21"))
        assertTrue(defaultYaml.contains("java-version: '21'"))

        val fallbackYaml = ComposeMetricsAndBenchmarkParser.generateCloudPerfWorkflowYaml(99)
        assertTrue(fallbackYaml.contains("java-version: '21'"))

        val explicit17Yaml = ComposeMetricsAndBenchmarkParser.generateCloudPerfWorkflowYaml(17)
        assertTrue(explicit17Yaml.contains("java-version: '17'"))
    }

    @Test
    fun complianceCheckerWarnsOnJava17WorkflowWithTargetSdk35PlusAndPassesOnJava21() {
        val project = tempFolder.newFolder("sdk36-ci-app")
        val appDir = File(project, "app").apply { mkdirs() }
        File(appDir, "build.gradle.kts").writeText(
            """
            android {
                defaultConfig {
                    applicationId = "com.example.ci"
                    targetSdk = 36
                    versionCode = 2
                    versionName = "1.1.0"
                }
            }
            """.trimIndent()
        )
        val workflowsDir = File(project, ".github/workflows").apply { mkdirs() }
        val wfFile = File(workflowsDir, "build-apk.yml")

        // Quoted single-quote '17'
        wfFile.writeText(
            """
            jobs:
              build:
                steps:
                  - uses: actions/setup-java@v4
                    with:
                      distribution: 'temurin'
                      java-version: '17'
            """.trimIndent()
        )
        val reportQuoted = PlayStoreAabComplianceChecker.inspect(project)
        val itemQuoted = reportQuoted.items.first { it.ruleId == PlayComplianceRuleId.TARGET_SDK_35_PLUS }
        assertEquals(5, reportQuoted.items.size)
        assertEquals(PlayComplianceStatus.WARN, itemQuoted.status)
        assertTrue(itemQuoted.detailEn.contains("Java 17"))
        assertTrue(itemQuoted.detailEn.contains("DefaultSdkProvider"))
        assertTrue(itemQuoted.detailOdia.contains("Java 21"))
        assertEquals(itemQuoted.detailOdia, Normalizer.normalize(itemQuoted.detailOdia, Normalizer.Form.NFC))
        assertTrue(itemQuoted.resolveDetail(GuideLanguage.ODIA).contains("java-version: '21'"))
        assertFalse(containsRawEmoji(itemQuoted.detailEn))
        assertFalse(containsRawEmoji(itemQuoted.detailOdia))

        // Bare 17 in .yaml file
        val wfYamlFile = File(workflowsDir, "ci-extra.yaml")
        wfFile.delete()
        wfYamlFile.writeText("      java-version: 17\n")
        val reportBare = PlayStoreAabComplianceChecker.inspect(project)
        assertEquals(
            PlayComplianceStatus.WARN,
            reportBare.items.first { it.ruleId == PlayComplianceRuleId.TARGET_SDK_35_PLUS }.status
        )

        // Double-quoted "17"
        wfYamlFile.writeText("      java-version: \"17\"\n")
        val reportDoubleQuoted = PlayStoreAabComplianceChecker.inspect(project)
        assertEquals(
            PlayComplianceStatus.WARN,
            reportDoubleQuoted.items.first { it.ruleId == PlayComplianceRuleId.TARGET_SDK_35_PLUS }.status
        )

        // Commented-out java-version: '17' alongside active '21' must PASS
        wfYamlFile.writeText(
            """
            # java-version: '17'
            java-version: '21'
            """.trimIndent()
        )
        val report21 = PlayStoreAabComplianceChecker.inspect(project)
        assertEquals(
            PlayComplianceStatus.PASS,
            report21.items.first { it.ruleId == PlayComplianceRuleId.TARGET_SDK_35_PLUS }.status
        )
    }

    private fun containsRawEmoji(text: String): Boolean {
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            if (cp in 0x1F300..0x1FAFF || cp in 0x2600..0x27BF || cp in 0x1F000..0x1F2FF) {
                return true
            }
            i += Character.charCount(cp)
        }
        return false
    }
}
