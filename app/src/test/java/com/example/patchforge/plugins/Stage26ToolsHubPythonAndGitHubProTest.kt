package com.example.patchforge.plugins

import com.example.R
import com.example.patchforge.github.live.GitHubCommitResult
import com.example.patchforge.github.live.GitHubLiveContentsClient
import com.example.patchforge.github.sync.GitHubConflictResolution
import com.example.patchforge.github.sync.GitHubSyncChangeType
import com.example.patchforge.github.sync.GitHubSyncFileChange
import com.example.patchforge.github.sync.GitHubSyncUiState
import com.example.patchforge.guide.GuideLanguage
import com.example.patchforge.guide.StepByStepGuideCatalog
import com.example.patchforge.ui.components.ToolsHubActionId
import com.example.patchforge.ui.components.ToolsHubCatalog
import com.example.patchforge.ui.i18n.IdeStrKey
import java.nio.charset.StandardCharsets
import java.text.Normalizer
import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Stage26ToolsHubPythonAndGitHubProTest {

    @Test
    fun allNineBuiltInPluginsRegisteredWithValidIconsAndToggleRoundTrip() {
        assertEquals(9, BuiltInProPlugins.all.size)
        assertEquals(9, BuiltInProPlugins.defaultEnabledIds.size)
        assertEquals(BuiltInProPluginId.entries.toSet(), BuiltInProPlugins.defaultEnabledIds)

        val python = BuiltInProPlugins.findById(BuiltInProPluginId.PYTHON_PRO_RUNNER)
        assertEquals(R.drawable.ic_plugin_python, python.iconResId)
        assertEquals("Run", python.resolveActionLabel(GuideLanguage.ENGLISH))
        assertTrue(python.resolveTitle(GuideLanguage.ODIA).any { it in '\u0B00'..'\u0B7F' })

        val ghMgr = BuiltInProPlugins.findById(BuiltInProPluginId.GITHUB_MANAGER_PRO)
        assertEquals(R.drawable.ic_plugin_github_manager, ghMgr.iconResId)
        assertEquals("Open", ghMgr.resolveActionLabel(GuideLanguage.ENGLISH))
        assertTrue(ghMgr.resolveTitle(GuideLanguage.ODIA).any { it in '\u0B00'..'\u0B7F' })

        // CSV toggle round-trip for new Stage 26 plugins
        val withoutNew = BuiltInProPlugins.defaultEnabledIds - setOf(
            BuiltInProPluginId.PYTHON_PRO_RUNNER,
            BuiltInProPluginId.GITHUB_MANAGER_PRO
        )
        val csv = BuiltInProPlugins.encodeDisabledCsv(withoutNew)
        assertTrue(csv.contains("python_pro_runner"))
        assertTrue(csv.contains("github_manager_pro"))
        assertEquals(withoutNew, BuiltInProPlugins.decodeEnabledFromDisabledCsv(csv))
    }

    @Test
    fun toolsHubCatalogHasCategoriesIconsBilingualSearchAndDynamicGuideCount() {
        val guideCount = StepByStepGuideCatalog.allGuides().size
        assertTrue("Expected at least 42 guides, got $guideCount", guideCount >= 42)

        val categories = ToolsHubCatalog.buildCategories(guideCount)
        assertEquals(5, categories.size)

        val allItems = categories.flatMap { it.items }
        assertTrue(allItems.any { it.id == ToolsHubActionId.PYTHON_PRO_RUNNER })
        assertTrue(allItems.any { it.id == ToolsHubActionId.GITHUB_MANAGER_PRO })
        categories.forEach { cat ->
            assertTrue("Missing header badge for ${cat.key}", cat.headerBadgeResId != 0)
            cat.items.forEach { item ->
                assertTrue("Missing badge for ${item.id}", item.badgeResId != 0)
                assertEquals(item.titleOdia, Normalizer.normalize(item.titleOdia, Normalizer.Form.NFC))
            }
        }

        // Dynamic guide count reflects catalog size
        val guideItem = allItems.first { it.id == ToolsHubActionId.STEP_BY_STEP_GUIDES }
        assertTrue("Guide subtitle missing count $guideCount: ${guideItem.subtitleEn}", guideItem.subtitleEn.contains(guideCount.toString()))
        assertTrue("Guide Odia subtitle missing count $guideCount: ${guideItem.subtitleOdia}", guideItem.subtitleOdia.contains(guideCount.toString()))

        // Category filter returns only the chosen category
        val onlyAi = ToolsHubCatalog.filterCategories(categories, IdeStrKey.TOOLS_CAT_AI, "")
        assertEquals(1, onlyAi.size)
        assertEquals(IdeStrKey.TOOLS_CAT_AI, onlyAi.first().key)

        // English search finds Python Runner
        val pyMatches = ToolsHubCatalog.filterCategories(categories, null, "pyodide")
            .flatMap { it.items }
        assertTrue(pyMatches.any { it.id == ToolsHubActionId.PYTHON_PRO_RUNNER })

        // Odia search finds GitHub Manager Pro
        val ghMatches = ToolsHubCatalog.filterCategories(categories, null, "ମ୍ୟାନେଜର୍")
            .flatMap { it.items }
        assertTrue(ghMatches.any { it.id == ToolsHubActionId.GITHUB_MANAGER_PRO })
    }

    @Test
    fun pythonPyodideRunnerHtmlIsHttpsOnlyBase64SafeAndFeatureComplete() {
        val evilCode = "print('</script><script>alert(1)</script> — ନମସ୍କାର')"
        val evilName = "bad</script>name.py"
        val html = PythonPyodideRunnerHtml.buildRunnerHtml(
            pythonCode = evilCode,
            scriptName = evilName,
            autoRun = true,
            lineWrap = true
        )

        // Strictly HTTPS jsDelivr CDN, never plain HTTP
        assertTrue(html.contains("https://cdn.jsdelivr.net/pyodide/v0.27.4/full/pyodide.js"))
        assertFalse(html.contains("http://cdn.jsdelivr.net"))

        // Malicious </script> in user source and script name must be neutralized
        assertFalse(html.contains("</script><script>alert(1)</script>"))
        assertFalse(html.contains("bad</script>name.py"))
        assertTrue(html.contains("bad&lt;/script&gt;name.py"))

        // Exact UTF-8 Base64 round-trip for user Python code including Odia text
        val expectedB64 = Base64.getEncoder().encodeToString(evilCode.toByteArray(StandardCharsets.UTF_8))
        assertTrue(html.contains("const CODE_B64 = \"$expectedB64\";"))

        // Essential runner hooks present
        assertTrue(html.contains("stdout:"))
        assertTrue(html.contains("stderr:"))
        assertTrue(html.contains("matplotlib"))
        assertTrue(html.contains("builtins.show_image"))
        assertTrue(html.contains("micropip"))
        assertTrue(html.contains("__codeforgeRun"))
        assertTrue(html.contains("__codeforgeStop"))
        assertTrue(html.contains("__codeforgeClear"))
        assertTrue(html.contains("__codeforgeGetOutput"))
        assertFalse("Python runner HTML must not contain raw emojis", containsRawEmoji(html))
    }

    @Test
    fun githubBranchValidationDeleteProtectionQuickCommitAndConflictResolutionWork() {
        // Branch validation
        assertTrue(GitHubLiveContentsClient.isValidBranchName("feature/stage-26"))
        assertTrue(GitHubLiveContentsClient.isValidBranchName("fix_ui-1.0"))
        assertFalse(GitHubLiveContentsClient.isValidBranchName(""))
        assertFalse(GitHubLiveContentsClient.isValidBranchName("has space"))
        assertFalse(GitHubLiveContentsClient.isValidBranchName("bad..name"))
        assertFalse(GitHubLiveContentsClient.isValidBranchName("bad~name"))
        assertFalse(GitHubLiveContentsClient.isValidBranchName("bad^name"))
        assertFalse(GitHubLiveContentsClient.isValidBranchName("bad:name"))
        assertFalse(GitHubLiveContentsClient.isValidBranchName("bad?name"))
        assertFalse(GitHubLiveContentsClient.isValidBranchName("bad*name"))
        assertFalse(GitHubLiveContentsClient.isValidBranchName("bad[name"))
        assertFalse(GitHubLiveContentsClient.isValidBranchName("/leading"))
        assertFalse(GitHubLiveContentsClient.isValidBranchName("trailing/"))
        assertFalse(GitHubLiveContentsClient.isValidBranchName("branch.lock"))
        assertFalse(GitHubLiveContentsClient.isValidBranchName("a@{b}"))

        // deleteBranch refuses default branch
        var called = false
        val protectedRes = GitHubLiveContentsClient.deleteBranch(
            owner = "acme",
            repo = "demo",
            branchName = "main",
            defaultBranch = "main",
            confirmedBranchName = "main",
            token = "ghp_test",
            apiExecutor = { _, _, _, _ ->
                called = true
                204 to ""
            }
        )
        assertTrue(protectedRes.isFailure)
        assertFalse("API must not be called for default branch deletion", called)

        // deleteBranch refuses mismatched confirmation
        val mismatchRes = GitHubLiveContentsClient.deleteBranch(
            owner = "acme",
            repo = "demo",
            branchName = "feature/old",
            defaultBranch = "main",
            confirmedBranchName = "feature/other",
            token = "ghp_test",
            apiExecutor = { _, _, _, _ ->
                called = true
                204 to ""
            }
        )
        assertTrue(mismatchRes.isFailure)
        assertFalse("API must not be called on mismatched confirmation", called)

        // deleteBranch succeeds with valid non-default branch + exact confirmation
        var deletedUrl = ""
        val okDelete = GitHubLiveContentsClient.deleteBranch(
            owner = "acme",
            repo = "demo",
            branchName = "feature/old",
            defaultBranch = "main",
            confirmedBranchName = "feature/old",
            token = "ghp_test",
            apiExecutor = { method, url, _, _ ->
                assertEquals("DELETE", method)
                deletedUrl = url
                204 to ""
            }
        )
        assertTrue(okDelete.isSuccess)
        assertTrue(deletedUrl.endsWith("/repos/acme/demo/git/refs/heads/feature/old"))

        // quickCommitActiveFile fetches SHA then PUTs with sha
        val requests = mutableListOf<Pair<String, String?>>()
        val existingCommit = GitHubLiveContentsClient.quickCommitActiveFile(
            owner = "acme",
            repo = "demo",
            branch = "main",
            path = "src/app.py",
            contentText = "print('ନମସ୍କାର')\n",
            commitMessage = "Update app.py",
            token = "ghp_test",
            apiExecutor = { method, _, _, body ->
                requests.add(method to body)
                if (method == "GET") {
                    200 to """{"sha":"abc123remote"}"""
                } else {
                    200 to """{"content":{"sha":"newsha456"},"commit":{"sha":"commit789"}}"""
                }
            }
        )
        assertTrue(existingCommit is GitHubCommitResult.Success)
        assertEquals("GET", requests[0].first)
        assertEquals("PUT", requests[1].first)
        assertTrue(requests[1].second.orEmpty().contains("\"sha\":\"abc123remote\""))

        // quickCommitActiveFile allows 404 (new file) without sha
        val newRequests = mutableListOf<Pair<String, String?>>()
        val newCommit = GitHubLiveContentsClient.quickCommitActiveFile(
            owner = "acme",
            repo = "demo",
            branch = "main",
            path = "src/new_file.py",
            contentText = "x = 1\n",
            commitMessage = "Add new_file.py",
            token = "ghp_test",
            apiExecutor = { method, _, _, body ->
                newRequests.add(method to body)
                if (method == "GET") {
                    404 to """{"message":"Not Found"}"""
                } else {
                    201 to """{"content":{"sha":"created111"},"commit":{"sha":"commit222"}}"""
                }
            }
        )
        assertTrue(newCommit is GitHubCommitResult.Success)
        assertFalse(newRequests[1].second.orEmpty().contains("\"sha\":"))

        // GitHubSyncUiState conflict resolution defaults to KEEP_LOCAL and honors USE_REMOTE
        val change = GitHubSyncFileChange(
            relativePath = "app/Main.kt",
            changeType = GitHubSyncChangeType.MODIFIED
        )
        val defaultState = GitHubSyncUiState(changes = listOf(change))
        assertEquals(GitHubConflictResolution.KEEP_LOCAL, defaultState.resolutionFor("app/Main.kt"))

        val updatedState = defaultState.copy(
            conflictResolutions = mapOf("app/Main.kt" to GitHubConflictResolution.USE_REMOTE)
        )
        assertEquals(GitHubConflictResolution.USE_REMOTE, updatedState.resolutionFor("app/Main.kt"))
        assertEquals(GitHubConflictResolution.KEEP_LOCAL, updatedState.resolutionFor("other/File.kt"))
    }

    @Test
    fun stage26StringsAreStrictUtf8NfcWithOdiaScriptAndZeroEmojis() {
        val stage26Keys = listOf(
            IdeStrKey.PRO_PLUGINS_SECTION_TITLE,
            IdeStrKey.TOOLS_FILTER_ALL,
            IdeStrKey.TOOLS_PINNED_RECENT_TITLE,
            IdeStrKey.TOOLS_PIN_ACTION,
            IdeStrKey.TOOLS_UNPIN_ACTION,
            IdeStrKey.PRO_PYTHON_TITLE,
            IdeStrKey.PRO_PYTHON_SUB,
            IdeStrKey.PRO_PYTHON_RUN_BTN,
            IdeStrKey.PRO_PYTHON_STOP_BTN,
            IdeStrKey.PRO_PYTHON_CLEAR_BTN,
            IdeStrKey.PRO_PYTHON_WRAP_BTN,
            IdeStrKey.PRO_PYTHON_COPY_BTN,
            IdeStrKey.PRO_PYTHON_PILL_LABEL,
            IdeStrKey.PRO_PYTHON_NO_FILE_HINT,
            IdeStrKey.PRO_GHMGR_TITLE,
            IdeStrKey.PRO_GHMGR_SUB,
            IdeStrKey.PRO_GHMGR_QUICK_COMMIT,
            IdeStrKey.PRO_GHMGR_DELETE_BRANCH,
            IdeStrKey.PRO_GHMGR_DELETE_BRANCH_CONFIRM,
            IdeStrKey.PRO_GHMGR_DEFAULT_BRANCH_PROTECTED,
            IdeStrKey.PRO_GHMGR_PINNED_REPOS,
            IdeStrKey.PRO_GHMGR_CONFLICT_TITLE,
            IdeStrKey.PRO_GHMGR_KEEP_LOCAL,
            IdeStrKey.PRO_GHMGR_USE_REMOTE
        )
        assertNotNull(stage26Keys)
        stage26Keys.forEach { key ->
            assertTrue("Blank EN for $key", key.en.isNotBlank())
            assertTrue("Blank Odia for $key", key.odia.isNotBlank())
            assertTrue("Missing Odia script for $key: ${key.odia}", key.odia.any { it in '\u0B00'..'\u0B7F' })
            assertEquals("Odia not NFC for $key", key.odia, Normalizer.normalize(key.odia, Normalizer.Form.NFC))
            assertFalse("Raw emoji in EN for $key", containsRawEmoji(key.en))
            assertFalse("Raw emoji in Odia for $key", containsRawEmoji(key.odia))
        }
        assertTrue(IdeStrKey.PRO_PLUGINS_SECTION_TITLE.en.contains("9"))
        assertTrue(IdeStrKey.PRO_PLUGINS_SECTION_TITLE.odia.contains("୯"))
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
