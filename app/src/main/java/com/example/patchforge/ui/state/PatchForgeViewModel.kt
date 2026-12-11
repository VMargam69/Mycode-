package com.example.patchforge.ui.state

import android.app.Application
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Process
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.patchforge.editor.CursorDirection
import com.example.patchforge.editor.EditorCommand
import com.example.patchforge.editor.LARGE_FILE_FAST_MODE_LINE_THRESHOLD
import com.example.patchforge.editor.NewLineMode
import com.example.patchforge.editor.SmartColorFormatter
import com.example.patchforge.editor.TabManagerLogic
import com.example.patchforge.engine.PatchEngine
import com.example.patchforge.github.GitHubCiManager
import com.example.patchforge.github.GitHubRepoImporter
import com.example.patchforge.github.ProjectGitHubConfig
import com.example.patchforge.history.AtomicUndoManager
import com.example.patchforge.icons.AppIconGenerator
import com.example.patchforge.install.ApkInstallLaunchResult
import com.example.patchforge.install.ApkInstallerHelper
import com.example.patchforge.logcat.LogcatEntry
import com.example.patchforge.logcat.LogcatParser
import com.example.patchforge.network.NetworkStatusMonitor
import com.example.patchforge.search.IdeCommandId
import com.example.patchforge.search.ProjectSearchEngine
import com.example.patchforge.search.ProjectSearchOptions
import com.example.patchforge.search.ProjectSearchResult
import com.example.patchforge.ui.components.DrawerRailTab
import com.example.patchforge.ui.components.IdeAlertItem
import com.example.patchforge.parser.AiResponseParser
import com.example.patchforge.parser.ChunkEvaluation
import com.example.patchforge.parser.ChunkMatchStatus
import com.example.patchforge.parser.OverlapWarning
import com.example.patchforge.parser.PatchChunk
import com.example.patchforge.plugin.BuildPluginResult
import com.example.patchforge.plugin.BuildType
import com.example.patchforge.plugin.github.GitHubActionsBuildPlugin
import com.example.patchforge.plugin.github.GitHubActionsConfig
import com.example.patchforge.plugin.github.SecureTokenStore
import com.example.patchforge.plugin.local.BuildForegroundService
import com.example.patchforge.plugin.local.BuildHistoryEntry
import com.example.patchforge.plugin.local.BuildHistoryStore
import com.example.patchforge.plugin.local.BuildSessionBus
import com.example.patchforge.plugin.local.LocalSigningCredentials
import com.example.patchforge.plugin.toolchain.ToolchainManager
import com.example.patchforge.plugin.toolchain.ToolchainSlot
import com.example.patchforge.preview.XmlLayoutPreviewParser
import com.example.patchforge.release.GradleReleaseHelper
import com.example.patchforge.release.LocalPreferencesStore
import com.example.patchforge.store.FeatureCodeSnippet
import com.example.patchforge.store.FeatureDependency
import com.example.patchforge.store.FeaturePermission
import com.example.patchforge.store.FeatureStoreCatalog
import com.example.patchforge.wizard.ProjectWizardGenerator
import com.example.patchforge.wizard.ProjectWizardSpec
import com.example.patchforge.workspace.CodeLanguage
import com.example.patchforge.workspace.FileTreeFlattener
import com.example.patchforge.workspace.OpenEditorTab
import com.example.patchforge.workspace.WorkspaceProject
import com.example.patchforge.workspace.ZipWorkspaceManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

@OptIn(FlowPreview::class)
class PatchForgeViewModel(application: Application) : AndroidViewModel(application) {

    private val workspacesRoot: File = File(application.filesDir, "workspaces")
    private val undoCacheRoot: File = File(application.filesDir, "undo_cache")
    private val toolchainManager = ToolchainManager(File(application.filesDir, "toolchains"))
    private val artifactsRoot: File = File(application.filesDir, "artifacts")
    private val buildHistoryStore = BuildHistoryStore(File(application.filesDir, "build_history"))
    private val networkMonitor = NetworkStatusMonitor(application)
    private val prefsStore = LocalPreferencesStore(application)
    private val githubTokenStore = SecureTokenStore(application)
    private val undoManager = AtomicUndoManager(maxSnapshots = 25, cacheRootDir = null)
    private val initialAppIds = HashMap<String, String?>()

    private val _uiState = MutableStateFlow(
        PatchForgeUiState(
            isUsingNativeEngine = PatchEngine.isNativeCppEngineActive,
            isOnline = networkMonitor.isOnline.value
        )
    )
    val uiState: StateFlow<PatchForgeUiState> = _uiState.asStateFlow()

    private val _editorCommands = MutableSharedFlow<EditorCommand>(extraBufferCapacity = 16)
    val editorCommands: SharedFlow<EditorCommand> = _editorCommands.asSharedFlow()

    // 200ms debounced evaluation trigger so fast typing never blocks Main thread
    private val chunkEvalRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    private val toolchainProgressMap = LinkedHashMap<ToolchainSlot, Int>()
    private var cloudBuildJob: Job? = null
    private var projectSearchJob: Job? = null
    private var logcatJob: Job? = null
    @Volatile
    private var logcatProcess: java.lang.Process? = null
    private var logcatLineCounter: Long = 0L
    private var alertIdCounter: Long = 0L
    private var versionCounter: Long = 1L
    private var lastRecordedResultRef: BuildPluginResult? = null

    init {
        viewModelScope.launch {
            networkMonitor.isOnline.collect { online ->
                _uiState.update { it.copy(isOnline = online) }
            }
        }
        viewModelScope.launch {
            prefsStore.keystoreMetadataFlow.collect { meta ->
                _uiState.update { it.copy(keystoreMetadata = meta) }
                refreshReleaseInfo()
            }
        }
        viewModelScope.launch {
            prefsStore.bilingualOdiaFlow.collect { enabled ->
                _uiState.update { it.copy(bilingualOdiaEnabled = enabled) }
            }
        }
        viewModelScope.launch {
            githubTokenStore.configFlow.collect { cfg ->
                _uiState.update { it.copy(githubConfig = cfg) }
            }
        }
        viewModelScope.launch {
            BuildSessionBus.state.collect { consoleState ->
                _uiState.update { it.copy(buildConsole = consoleState) }
                val res = consoleState.lastResult
                if (!consoleState.isRunning && res != null && res !== lastRecordedResultRef) {
                    lastRecordedResultRef = res
                    recordBuildResultIntoHistory(consoleState.activePluginName, res)
                    recordAlert(
                        title = if (res.success) "Build Succeeded" else "Build Failed",
                        detail = res.summaryMessage,
                        targetSheet = ActiveModalSheet.PRO_BUILD_DASHBOARD
                    )
                }
            }
        }
        viewModelScope.launch {
            chunkEvalRequests
                .debounce(200L)
                .collectLatest {
                    evaluateAllChunksSuspend()
                }
        }

        refreshToolchains()
        initializeWorkspaces()
    }

    override fun onCleared() {
        super.onCleared()
        stopLogcatStream()
        networkMonitor.stop()
    }

    private fun initializeWorkspaces() {
        viewModelScope.launch {
            val starterDir = withContext(Dispatchers.IO) {
                ZipWorkspaceManager.ensureStarterWorkspace(workspacesRoot)
            }
            val allProjects = scanWorkspaces()
            val target = allProjects.firstOrNull { it.rootPath == starterDir.absolutePath }
                ?: allProjects.firstOrNull()
            if (target != null) {
                loadProject(target, openDefaultFile = true)
            } else {
                _uiState.update { it.copy(isLoading = false) }
            }
        }
    }

    private suspend fun scanWorkspaces(): List<WorkspaceProject> = withContext(Dispatchers.IO) {
        workspacesRoot.mkdirs()
        val dirs = workspacesRoot.listFiles()
            ?.filter { it.isDirectory && !it.name.startsWith(".") }
            ?.sortedBy { it.name.lowercase() }
            ?: emptyList()

        dirs.map { dir ->
            val paths = ZipWorkspaceManager.listAllRelativeFilePaths(dir)
            val gradlePath = GradleReleaseHelper.findAppGradlePath(paths)
            val appId = gradlePath?.let { gp ->
                runCatching {
                    val content = ZipWorkspaceManager.readFileUtf8(dir, gp)
                    GradleReleaseHelper.parse(gp, content).applicationId
                }.getOrNull()
            }
            if (!initialAppIds.containsKey(dir.name)) {
                initialAppIds[dir.name] = appId
            }
            WorkspaceProject(
                id = dir.name,
                name = dir.name.replace('_', ' '),
                rootPath = dir.absolutePath,
                initialApplicationId = initialAppIds[dir.name],
                fileCount = paths.size
            )
        }
    }

    fun loadProject(project: WorkspaceProject, openDefaultFile: Boolean = false) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val root = File(project.rootPath)
            val (tree, allPaths, projects) = withContext(Dispatchers.IO) {
                undoManager.bindWorkspaceCacheDir(File(undoCacheRoot, project.id))
                val t = ZipWorkspaceManager.scanFileTree(root)
                val p = ZipWorkspaceManager.listAllRelativeFilePaths(root)
                val list = scanWorkspaces()
                Triple(t, p, list)
            }

            val defaultExpanded = LinkedHashSet<String>()
            for (path in allPaths.take(40)) {
                var slash = path.indexOf('/')
                while (slash > 0) {
                    defaultExpanded.add(path.substring(0, slash))
                    slash = path.indexOf('/', slash + 1)
                }
            }
            val flat = withContext(Dispatchers.Default) {
                FileTreeFlattener.flatten(tree, defaultExpanded)
            }

            val (projGhCfg, history) = withContext(Dispatchers.IO) {
                GitHubCiManager.loadProjectConfig(root) to buildHistoryStore.loadHistory(project.id)
            }

            _uiState.update {
                it.copy(
                    isLoading = false,
                    activeProject = project.copy(fileCount = allPaths.size),
                    projects = projects,
                    fileTree = tree,
                    flatFileNodes = flat,
                    allRelativeFilePaths = allPaths,
                    expandedFolders = defaultExpanded,
                    openTabs = emptyList(),
                    activeTabPath = null,
                    chunks = emptyList(),
                    evaluations = emptyMap(),
                    overlapWarnings = emptyList(),
                    canUndo = false,
                    canRedo = false,
                    undoCount = 0,
                    redoCount = 0,
                    projectGitHubConfig = projGhCfg,
                    buildHistory = history,
                    recentFilePaths = emptyList(),
                    projectSearchQuery = "",
                    projectReplaceQuery = "",
                    projectSearchResult = ProjectSearchResult()
                )
            }

            refreshReleaseInfo()

            if (openDefaultFile) {
                val preferred = allPaths.firstOrNull { it.endsWith("MainActivity.kt") }
                    ?: allPaths.firstOrNull { it.endsWith(".kt") || it.endsWith(".cpp") || it.endsWith(".java") }
                    ?: allPaths.firstOrNull()
                if (preferred != null) {
                    openFile(preferred)
                }
            }
        }
    }

    fun importProjectFromZip(uri: Uri, displayName: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, statusBannerMessage = "Importing ZIP workspace…") }
            val baseName = displayName.substringBeforeLast('.').replace(Regex("[^A-Za-z0-9_-]"), "_")
                .ifBlank { "project_${System.currentTimeMillis() % 10000}" }
            val destDir = File(workspacesRoot, "${baseName}_${System.currentTimeMillis() % 10000}")
            val result = runCatching {
                ZipWorkspaceManager.importZipFromUri(getApplication(), uri, destDir)
            }
            result.onSuccess { count ->
                val allProjects = scanWorkspaces()
                val imported = allProjects.firstOrNull { it.rootPath == destDir.absolutePath }
                if (imported != null) {
                    loadProject(imported, openDefaultFile = true)
                    showMessage("Imported $count files into ${imported.name}")
                }
            }.onFailure { err ->
                destDir.deleteRecursively()
                _uiState.update { it.copy(isLoading = false) }
                showMessage("ZIP Import blocked: ${err.message ?: "Unknown error"}")
            }
        }
    }

    fun importProjectFromFolder(treeUri: Uri, displayName: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, statusBannerMessage = "Importing folder workspace…") }
            val baseName = displayName.replace(Regex("[^A-Za-z0-9_-]"), "_")
                .ifBlank { "folder_${System.currentTimeMillis() % 10000}" }
            val destDir = File(workspacesRoot, "${baseName}_${System.currentTimeMillis() % 10000}")
            val result = runCatching {
                ZipWorkspaceManager.importFolderFromTreeUri(getApplication(), treeUri, destDir)
            }
            result.onSuccess { count ->
                val allProjects = scanWorkspaces()
                val imported = allProjects.firstOrNull { it.rootPath == destDir.absolutePath }
                if (imported != null) {
                    loadProject(imported, openDefaultFile = true)
                    showMessage("Imported $count files from folder")
                }
            }.onFailure { err ->
                destDir.deleteRecursively()
                _uiState.update { it.copy(isLoading = false) }
                showMessage("Folder import failed: ${err.message ?: "Unknown error"}")
            }
        }
    }

    fun exportActiveProjectToZip(destUri: Uri) {
        val project = _uiState.value.activeProject ?: return
        viewModelScope.launch {
            saveAllDirtyTabsInternal()
            val result = runCatching {
                ZipWorkspaceManager.exportZipToUri(getApplication(), File(project.rootPath), destUri)
            }
            result.onSuccess { count ->
                showMessage("Exported $count files to ZIP cleanly")
            }.onFailure { err ->
                showMessage("Export failed: ${err.message ?: "Unknown error"}")
            }
        }
    }

    fun toggleFolderExpanded(relativePath: String) {
        viewModelScope.launch {
            val current = _uiState.value
            val next = current.expandedFolders.toMutableSet()
            if (!next.add(relativePath)) next.remove(relativePath)
            val flat = withContext(Dispatchers.Default) {
                FileTreeFlattener.flatten(current.fileTree, next)
            }
            _uiState.update { it.copy(expandedFolders = next, flatFileNodes = flat) }
        }
    }

    fun openFile(relativePath: String, jumpToLineAfterOpen: Int? = null) {
        val existing = _uiState.value.openTabs.firstOrNull { it.relativePath == relativePath }
        if (existing != null) {
            val lineCount = max(1, existing.content.count { it == '\n' } + 1)
            _uiState.update {
                it.copy(
                    activeTabPath = relativePath,
                    totalLines = lineCount,
                    largeFileFastMode = lineCount > LARGE_FILE_FAST_MODE_LINE_THRESHOLD,
                    recentFilePaths = pushRecentFile(it.recentFilePaths, relativePath)
                )
            }
            if (jumpToLineAfterOpen != null) {
                viewModelScope.launch {
                    delay(60L)
                    jumpToLine(jumpToLineAfterOpen)
                }
            }
            return
        }
        val project = _uiState.value.activeProject ?: return
        viewModelScope.launch {
            val content = withContext(Dispatchers.IO) {
                runCatching { ZipWorkspaceManager.readFileUtf8(File(project.rootPath), relativePath) }
                    .getOrNull()
            } ?: return@launch
            val fileName = relativePath.substringAfterLast('/')
            val lineCount = max(1, content.count { it == '\n' } + 1)
            val tab = OpenEditorTab(
                relativePath = relativePath,
                fileName = fileName,
                language = CodeLanguage.fromFileName(fileName),
                content = content,
                savedContent = content,
                versionToken = nextVersionToken()
            )
            _uiState.update { state ->
                state.copy(
                    openTabs = state.openTabs + tab,
                    activeTabPath = relativePath,
                    totalLines = lineCount,
                    largeFileFastMode = lineCount > LARGE_FILE_FAST_MODE_LINE_THRESHOLD,
                    recentFilePaths = pushRecentFile(state.recentFilePaths, relativePath)
                )
            }
            if (jumpToLineAfterOpen != null) {
                delay(120L)
                jumpToLine(jumpToLineAfterOpen)
            }
        }
    }

    fun openErrorLocation(rawFilePath: String, line1Based: Int) {
        val allPaths = _uiState.value.allRelativeFilePaths
        val clean = rawFilePath.replace('\\', '/').trimStart('/')
        val resolved = allPaths.firstOrNull { it.equals(clean, ignoreCase = true) }
            ?: allPaths.firstOrNull { it.endsWith("/$clean", ignoreCase = true) }
            ?: allPaths.firstOrNull { it.substringAfterLast('/').equals(clean.substringAfterLast('/'), ignoreCase = true) }

        if (resolved == null) {
            showMessage("File not found in workspace: $clean")
            return
        }
        dismissSheet()
        openFile(resolved, jumpToLineAfterOpen = line1Based)
        showMessage("Jumped to ${resolved.substringAfterLast('/')}:$line1Based")
    }

    fun selectTab(relativePath: String) {
        val tab = _uiState.value.openTabs.firstOrNull { it.relativePath == relativePath } ?: return
        val lines = max(1, tab.content.count { ch -> ch == '\n' } + 1)
        _uiState.update {
            it.copy(
                activeTabPath = relativePath,
                totalLines = lines,
                largeFileFastMode = lines > LARGE_FILE_FAST_MODE_LINE_THRESHOLD,
                recentFilePaths = pushRecentFile(it.recentFilePaths, relativePath)
            )
        }
    }

    fun closeTab(relativePath: String) {
        _uiState.update { state ->
            val remaining = state.openTabs.filterNot { it.relativePath == relativePath }
            val nextActive = if (state.activeTabPath == relativePath) {
                remaining.lastOrNull()?.relativePath
            } else {
                state.activeTabPath
            }
            state.copy(openTabs = remaining, activeTabPath = nextActive)
        }
    }

    fun onEditorContentEdited(newContent: String) {
        val activePath = _uiState.value.activeTabPath ?: return
        _uiState.update { state ->
            val updatedTabs = state.openTabs.map { tab ->
                if (tab.relativePath == activePath) tab.copy(content = newContent) else tab
            }
            state.copy(openTabs = updatedTabs)
        }
        if (_uiState.value.chunks.isNotEmpty()) {
            scheduleDebouncedChunkEvaluation()
        }
    }

    fun onCursorChanged(line1Based: Int, col1Based: Int, totalLines: Int) {
        _uiState.update { state ->
            val autoFast = if (totalLines > LARGE_FILE_FAST_MODE_LINE_THRESHOLD) true else state.largeFileFastMode
            state.copy(
                cursorLine = line1Based,
                cursorColumn = col1Based,
                totalLines = totalLines,
                largeFileFastMode = autoFast
            )
        }
    }

    fun toggleLargeFileFastMode() {
        _uiState.update { it.copy(largeFileFastMode = !it.largeFileFastMode) }
    }

    fun toggleWordWrap() {
        _uiState.update { it.copy(wordWrapEnabled = !it.wordWrapEnabled) }
    }

    fun saveActiveFile() {
        val tab = _uiState.value.activeTab ?: return
        val project = _uiState.value.activeProject ?: return
        if (!tab.isDirty) return
        viewModelScope.launch {
            val root = File(project.rootPath)
            withContext(Dispatchers.IO) {
                undoManager.applyBatch(
                    label = "Edit ${tab.fileName}",
                    mutations = mapOf(tab.relativePath to tab.content),
                    readFileOrNull = { p ->
                        runCatching { ZipWorkspaceManager.readFileUtf8(root, p) }.getOrNull()
                    },
                    writeFileAtomic = { p, c ->
                        ZipWorkspaceManager.writeFileAtomic(root, p, c)
                    }
                )
            }
            _uiState.update { state ->
                state.copy(
                    openTabs = state.openTabs.map { t ->
                        if (t.relativePath == tab.relativePath) t.copy(savedContent = t.content) else t
                    },
                    canUndo = undoManager.canUndo,
                    canRedo = undoManager.canRedo,
                    undoCount = undoManager.undoCount,
                    redoCount = undoManager.redoCount
                )
            }
            refreshReleaseInfo()
            if (_uiState.value.chunks.isNotEmpty()) {
                evaluateAllChunks()
            }
            showMessage("Saved ${tab.fileName}")
        }
    }

    private suspend fun saveAllDirtyTabsInternal() {
        val state = _uiState.value
        val project = state.activeProject ?: return
        val dirty = state.openTabs.filter { it.isDirty }
        if (dirty.isEmpty()) return
        val root = File(project.rootPath)
        withContext(Dispatchers.IO) {
            for (tab in dirty) {
                ZipWorkspaceManager.writeFileAtomic(root, tab.relativePath, tab.content)
            }
        }
        _uiState.update { s ->
            s.copy(openTabs = s.openTabs.map { it.copy(savedContent = it.content) })
        }
    }

    fun createNewFile(relativePath: String) {
        val project = _uiState.value.activeProject ?: return
        val clean = relativePath.trim().trimStart('/')
        if (clean.isBlank()) return
        viewModelScope.launch {
            val root = File(project.rootPath)
            val ok = withContext(Dispatchers.IO) {
                runCatching { ZipWorkspaceManager.createFile(root, clean, "") }.getOrDefault(false)
            }
            if (ok) {
                refreshFileTree()
                openFile(clean)
                showMessage("Created $clean")
            } else {
                showMessage("Could not create file: $clean")
            }
        }
    }

    fun createNewFolder(relativePath: String) {
        val project = _uiState.value.activeProject ?: return
        val clean = relativePath.trim().trimStart('/')
        if (clean.isBlank()) return
        viewModelScope.launch {
            val root = File(project.rootPath)
            val ok = withContext(Dispatchers.IO) {
                runCatching { ZipWorkspaceManager.createFolder(root, clean) }.getOrDefault(false)
            }
            if (ok) {
                refreshFileTree()
                showMessage("Created folder $clean")
            } else {
                showMessage("Could not create folder: $clean")
            }
        }
    }

    fun renameWorkspaceEntry(oldRelativePath: String, newName: String) {
        val project = _uiState.value.activeProject ?: return
        val cleanNewName = newName.trim().replace('/', '_')
        if (cleanNewName.isBlank()) return
        val parent = oldRelativePath.substringBeforeLast('/', "")
        val newRel = if (parent.isEmpty()) cleanNewName else "$parent/$cleanNewName"
        viewModelScope.launch {
            val root = File(project.rootPath)
            val ok = withContext(Dispatchers.IO) {
                runCatching { ZipWorkspaceManager.renamePath(root, oldRelativePath, newRel) }.getOrDefault(false)
            }
            if (ok) {
                _uiState.update { state ->
                    val updatedTabs = state.openTabs.map { t ->
                        if (t.relativePath == oldRelativePath) {
                            t.copy(
                                relativePath = newRel,
                                fileName = cleanNewName,
                                language = CodeLanguage.fromFileName(cleanNewName)
                            )
                        } else t
                    }
                    state.copy(
                        openTabs = updatedTabs,
                        activeTabPath = if (state.activeTabPath == oldRelativePath) newRel else state.activeTabPath
                    )
                }
                refreshFileTree()
                showMessage("Renamed to $cleanNewName")
            } else {
                showMessage("Rename failed")
            }
        }
    }

    fun deleteWorkspaceEntry(relativePath: String) {
        val project = _uiState.value.activeProject ?: return
        viewModelScope.launch {
            val root = File(project.rootPath)
            val ok = withContext(Dispatchers.IO) {
                runCatching { ZipWorkspaceManager.deletePath(root, relativePath) }.getOrDefault(false)
            }
            if (ok) {
                _uiState.update { state ->
                    val remaining = state.openTabs.filterNot {
                        it.relativePath == relativePath || it.relativePath.startsWith("$relativePath/")
                    }
                    val nextActive = if (state.activeTabPath != null &&
                        remaining.none { it.relativePath == state.activeTabPath }
                    ) {
                        remaining.lastOrNull()?.relativePath
                    } else {
                        state.activeTabPath
                    }
                    state.copy(openTabs = remaining, activeTabPath = nextActive)
                }
                refreshFileTree()
                showMessage("Deleted $relativePath")
            }
        }
    }

    private suspend fun refreshFileTree() {
        val project = _uiState.value.activeProject ?: return
        val root = File(project.rootPath)
        val expanded = _uiState.value.expandedFolders
        val (tree, paths, flat) = withContext(Dispatchers.IO) {
            val t = ZipWorkspaceManager.scanFileTree(root)
            val p = ZipWorkspaceManager.listAllRelativeFilePaths(root)
            val f = FileTreeFlattener.flatten(t, expanded)
            Triple(t, p, f)
        }
        _uiState.update {
            it.copy(
                fileTree = tree,
                flatFileNodes = flat,
                allRelativeFilePaths = paths,
                activeProject = it.activeProject?.copy(fileCount = paths.size)
            )
        }
    }

    // === Editor Commands ===

    fun insertSymbol(symbol: String) {
        if (_uiState.value.activeTab?.isReadOnly == true) {
            showMessage("File is Read-Only — disable Read-Only in File Actions to edit.")
            return
        }
        _editorCommands.tryEmit(EditorCommand.InsertSymbol(symbol))
    }

    fun moveCursor(direction: CursorDirection, extendSelection: Boolean) {
        _editorCommands.tryEmit(EditorCommand.MoveCursor(direction, extendSelection))
    }

    fun clearEditorSelection() {
        _editorCommands.tryEmit(EditorCommand.ClearSelection)
    }

    fun hideSoftKeyboard() {
        _editorCommands.tryEmit(EditorCommand.HideKeyboard)
    }

    fun jumpToLine(line1Based: Int) {
        _editorCommands.tryEmit(EditorCommand.JumpToLine(line1Based))
    }

    fun selectLineRange(fromLine1Based: Int, toLine1Based: Int) {
        _editorCommands.tryEmit(EditorCommand.SelectLineRange(fromLine1Based, toLine1Based))
    }

    fun selectAndCopyRange(fromLine1Based: Int, toLine1Based: Int, onExtracted: (String) -> Unit) {
        _editorCommands.tryEmit(EditorCommand.SelectAndCopyRange(fromLine1Based, toLine1Based, onExtracted))
    }

    // === Modal Sheets ===

    fun openSheet(sheet: ActiveModalSheet) {
        _uiState.update { it.copy(activeSheet = sheet) }
        when (sheet) {
            ActiveModalSheet.RELEASE_HELPER -> refreshReleaseInfo()
            ActiveModalSheet.AI_PATCHER -> if (_uiState.value.chunks.isNotEmpty()) evaluateAllChunks()
            ActiveModalSheet.PLUGIN_MANAGER -> refreshToolchains()
            ActiveModalSheet.LOGCAT_VIEWER -> startLogcatStream()
            else -> Unit
        }
    }

    fun openCommandPalette(commandMode: Boolean = false) {
        _uiState.update {
            it.copy(
                commandPaletteInitialCommandMode = commandMode,
                activeSheet = ActiveModalSheet.COMMAND_PALETTE
            )
        }
    }

    fun dismissSheet() {
        _uiState.update { it.copy(activeSheet = ActiveModalSheet.NONE, versionBumpPreview = null) }
    }

    fun dismissStatusBanner() {
        _uiState.update { it.copy(statusBannerMessage = null) }
    }

    fun showMessage(msg: String) {
        _uiState.update { it.copy(statusBannerMessage = msg) }
    }

    // === Global Atomic Multi-File Undo / Redo (Disk-Backed) ===

    fun performAtomicUndo() {
        val project = _uiState.value.activeProject ?: return
        if (!undoManager.canUndo) return
        viewModelScope.launch {
            val root = File(project.rootPath)
            val touchedPaths = withContext(Dispatchers.IO) {
                undoManager.undo(
                    writeFileAtomic = { p, c -> ZipWorkspaceManager.writeFileAtomic(root, p, c) },
                    deleteFile = { p -> ZipWorkspaceManager.deletePath(root, p) }
                )
            }
            reloadOpenTabs(touchedPaths)
            refreshFileTree()
            refreshReleaseInfo()
            if (_uiState.value.chunks.isNotEmpty()) evaluateAllChunks()
            _uiState.update {
                it.copy(
                    canUndo = undoManager.canUndo,
                    canRedo = undoManager.canRedo,
                    undoCount = undoManager.undoCount,
                    redoCount = undoManager.redoCount
                )
            }
            showMessage("Atomic Undo restored ${touchedPaths.size} file(s)")
        }
    }

    fun performAtomicRedo() {
        val project = _uiState.value.activeProject ?: return
        if (!undoManager.canRedo) return
        viewModelScope.launch {
            val root = File(project.rootPath)
            val touchedPaths = withContext(Dispatchers.IO) {
                undoManager.redo(
                    writeFileAtomic = { p, c -> ZipWorkspaceManager.writeFileAtomic(root, p, c) },
                    deleteFile = { p -> ZipWorkspaceManager.deletePath(root, p) }
                )
            }
            reloadOpenTabs(touchedPaths)
            refreshFileTree()
            refreshReleaseInfo()
            if (_uiState.value.chunks.isNotEmpty()) evaluateAllChunks()
            _uiState.update {
                it.copy(
                    canUndo = undoManager.canUndo,
                    canRedo = undoManager.canRedo,
                    undoCount = undoManager.undoCount,
                    redoCount = undoManager.redoCount
                )
            }
            showMessage("Atomic Redo re-applied ${touchedPaths.size} file(s)")
        }
    }

    private suspend fun reloadOpenTabs(paths: Set<String>) {
        if (paths.isEmpty()) return
        val project = _uiState.value.activeProject ?: return
        val root = File(project.rootPath)
        val reloadedContents = withContext(Dispatchers.IO) {
            paths.mapNotNull { p ->
                runCatching { p to ZipWorkspaceManager.readFileUtf8(root, p) }.getOrNull()
            }.toMap()
        }
        _uiState.update { state ->
            val updatedTabs = state.openTabs.map { tab ->
                val fresh = reloadedContents[tab.relativePath]
                if (fresh != null) {
                    tab.copy(
                        content = fresh,
                        savedContent = fresh,
                        versionToken = nextVersionToken()
                    )
                } else tab
            }
            state.copy(openTabs = updatedTabs)
        }
    }

    // === Stage 2: Multi-File AI Patcher (with 200ms Debounced Diagnostics) ===

    fun updateRawAiInput(text: String) {
        _uiState.update { it.copy(rawAiInput = text) }
    }

    fun toggleFlexibleIndent(enabled: Boolean) {
        _uiState.update { it.copy(flexibleIndentEnabled = enabled) }
        evaluateAllChunks()
    }

    fun toggleBilingualOdia(enabled: Boolean) {
        viewModelScope.launch { prefsStore.setBilingualOdia(enabled) }
    }

    fun parseAiResponse(rawText: String = _uiState.value.rawAiInput) {
        viewModelScope.launch {
            saveAllDirtyTabsInternal()
            val state = _uiState.value
            val parsed = withContext(Dispatchers.Default) {
                AiResponseParser.parse(
                    rawResponse = rawText,
                    workspaceFilePaths = state.allRelativeFilePaths,
                    activeFilePath = state.activeTabPath
                )
            }
            _uiState.update {
                it.copy(
                    rawAiInput = rawText,
                    chunks = parsed,
                    selectedChunkId = parsed.firstOrNull()?.id,
                    selectedCandidateIndexByChunk = emptyMap()
                )
            }
            if (parsed.isEmpty()) {
                showMessage("No patch chunks detected. Paste Markdown code pairs or unified diff.")
            } else {
                evaluateAllChunks()
                showMessage("Extracted ${parsed.size} patch chunk(s)")
            }
        }
    }

    fun selectChunk(chunkId: String) {
        _uiState.update { it.copy(selectedChunkId = chunkId) }
    }

    fun assignChunkTargetFile(chunkId: String, targetPath: String) {
        _uiState.update { state ->
            state.copy(
                chunks = state.chunks.map { c ->
                    if (c.id == chunkId) {
                        c.copy(
                            targetFilePath = targetPath,
                            ambiguousCandidates = emptyList(),
                            language = CodeLanguage.fromFileName(targetPath)
                        )
                    } else c
                }
            )
        }
        evaluateAllChunks()
    }

    fun updateChunkCode(chunkId: String, newFind: String, newReplace: String) {
        _uiState.update { state ->
            state.copy(
                chunks = state.chunks.map { c ->
                    if (c.id == chunkId) c.copy(findCode = newFind, replaceCode = newReplace) else c
                }
            )
        }
        // 200ms debounced background re-evaluation for smooth typing
        scheduleDebouncedChunkEvaluation()
    }

    fun deleteChunk(chunkId: String) {
        _uiState.update { state ->
            val remaining = state.chunks.filterNot { it.id == chunkId }
                .mapIndexed { idx, c -> c.copy(index = idx + 1) }
            val nextSel = if (state.selectedChunkId == chunkId) {
                remaining.firstOrNull()?.id
            } else {
                state.selectedChunkId
            }
            state.copy(chunks = remaining, selectedChunkId = nextSel)
        }
        evaluateAllChunks()
    }

    fun stepChunkOccurrence(chunkId: String, delta: Int) {
        val eval = _uiState.value.evaluations[chunkId] ?: return
        if (eval.occurrences.isEmpty()) return
        _uiState.update { state ->
            state.copy(
                chunks = state.chunks.map { c ->
                    if (c.id == chunkId) {
                        val size = eval.occurrences.size
                        val nextIdx = ((c.activeOccurrenceIndex + delta) % size + size) % size
                        c.copy(activeOccurrenceIndex = nextIdx)
                    } else c
                }
            )
        }
    }

    fun selectFuzzyCandidate(chunkId: String, candidateIndex: Int) {
        _uiState.update { state ->
            val map = state.selectedCandidateIndexByChunk.toMutableMap()
            map[chunkId] = candidateIndex
            state.copy(selectedCandidateIndexByChunk = map)
        }
        evaluateAllChunks()
    }

    private fun scheduleDebouncedChunkEvaluation() {
        chunkEvalRequests.tryEmit(Unit)
    }

    fun evaluateAllChunks() {
        viewModelScope.launch { evaluateAllChunksSuspend() }
    }

    private suspend fun evaluateAllChunksSuspend() {
        val state = _uiState.value
        val project = state.activeProject ?: return
        if (state.chunks.isEmpty()) {
            _uiState.update { it.copy(evaluations = emptyMap(), overlapWarnings = emptyList()) }
            return
        }

        val root = File(project.rootPath)
        val (evals, overlaps) = withContext(Dispatchers.Default) {
            val fileCache = HashMap<String, String>()
            fun loadContent(relPath: String): String? {
                fileCache[relPath]?.let { return it }
                val open = state.openTabs.firstOrNull { it.relativePath == relPath }
                val txt = open?.content ?: runCatching {
                    ZipWorkspaceManager.readFileUtf8(root, relPath)
                }.getOrNull()
                if (txt != null) fileCache[relPath] = txt
                return txt
            }

            val map = LinkedHashMap<String, ChunkEvaluation>(state.chunks.size)
            for (chunk in state.chunks) {
                if (chunk.targetFilePath == null && chunk.ambiguousCandidates.isNotEmpty()) {
                    map[chunk.id] = ChunkEvaluation(chunk.id, ChunkMatchStatus.AMBIGUOUS_FILE)
                    continue
                }
                val target = chunk.targetFilePath ?: run {
                    map[chunk.id] = ChunkEvaluation(chunk.id, ChunkMatchStatus.NOT_FOUND)
                    continue
                }
                val content = loadContent(target) ?: run {
                    map[chunk.id] = ChunkEvaluation(chunk.id, ChunkMatchStatus.NOT_FOUND)
                    continue
                }

                val occs = PatchEngine.findOccurrences(content, chunk.findCode, state.flexibleIndentEnabled)
                if (occs.isNotEmpty()) {
                    val status = if (occs.first().isFlexible) ChunkMatchStatus.FLEXIBLE else ChunkMatchStatus.EXACT
                    map[chunk.id] = ChunkEvaluation(chunk.id, status, occurrences = occs)
                } else {
                    val alreadyDone = chunk.replaceCode.isNotBlank() &&
                        PatchEngine.findOccurrences(content, chunk.replaceCode, state.flexibleIndentEnabled).isNotEmpty()
                    if (alreadyDone) {
                        map[chunk.id] = ChunkEvaluation(chunk.id, ChunkMatchStatus.DONE)
                    } else {
                        val candIdx = state.selectedCandidateIndexByChunk[chunk.id] ?: 0
                        val diag = PatchEngine.buildMismatchDiagnostic(content, chunk.findCode, candIdx)
                        val best = diag.candidates.getOrNull(diag.selectedCandidateIndex)
                        val status = if (best != null) ChunkMatchStatus.FUZZY else ChunkMatchStatus.NOT_FOUND
                        map[chunk.id] = ChunkEvaluation(
                            chunkId = chunk.id,
                            status = status,
                            bestFuzzy = best,
                            diagnostic = diag
                        )
                    }
                }
            }

            map to detectOverlaps(state.chunks, map)
        }

        _uiState.update { it.copy(evaluations = evals, overlapWarnings = overlaps) }
    }

    private fun detectOverlaps(
        chunks: List<PatchChunk>,
        evals: Map<String, ChunkEvaluation>
    ): List<OverlapWarning> {
        val warnings = ArrayList<OverlapWarning>()
        val byFile = chunks.groupBy { it.targetFilePath }
        for ((filePath, fileChunks) in byFile) {
            if (filePath == null || fileChunks.size < 2) continue
            for (i in fileChunks.indices) {
                val c1 = fileChunks[i]
                val e1 = evals[c1.id] ?: continue
                val occ1 = e1.occurrences.getOrNull(c1.activeOccurrenceIndex) ?: e1.occurrences.firstOrNull() ?: continue
                for (j in i + 1 until fileChunks.size) {
                    val c2 = fileChunks[j]
                    val e2 = evals[c2.id] ?: continue
                    val occ2 = e2.occurrences.getOrNull(c2.activeOccurrenceIndex) ?: e2.occurrences.firstOrNull() ?: continue
                    if (occ1.startOffset < occ2.startOffset + occ2.length &&
                        occ2.startOffset < occ1.startOffset + occ1.length
                    ) {
                        warnings.add(
                            OverlapWarning(
                                filePath = filePath,
                                firstChunkIndex = c1.index,
                                secondChunkIndex = c2.index,
                                lineStart = min(occ1.startLine, occ2.startLine),
                                lineEnd = max(occ1.endLine, occ2.endLine)
                            )
                        )
                    }
                }
            }
        }
        return warnings
    }

    fun autoSortChunks() {
        val state = _uiState.value
        val sorted = state.chunks.sortedWith(
            compareBy<PatchChunk> { it.targetFilePath ?: "zzz" }
                .thenBy { state.evaluations[it.id]?.primaryLine ?: Int.MAX_VALUE }
        ).mapIndexed { idx, chunk -> chunk.copy(index = idx + 1) }

        _uiState.update { it.copy(chunks = sorted) }
        showMessage("Auto-sorted ${sorted.size} chunk(s) by file & line order")
    }

    fun diagnosticFixLine(chunkId: String, findLineIndex: Int, replacementFileLine: String) {
        val chunk = _uiState.value.chunks.firstOrNull { it.id == chunkId } ?: return
        val lines = PatchEngine.normalize(chunk.findCode).split('\n').toMutableList()
        if (findLineIndex in lines.indices) {
            lines[findLineIndex] = replacementFileLine
            updateChunkCodeImmediate(chunkId, lines.joinToString("\n"), chunk.replaceCode)
        }
    }

    fun diagnosticInsertLine(chunkId: String, insertAtIndex: Int, fileLine: String) {
        val chunk = _uiState.value.chunks.firstOrNull { it.id == chunkId } ?: return
        val lines = PatchEngine.normalize(chunk.findCode).split('\n').toMutableList()
        lines.add(insertAtIndex.coerceIn(0, lines.size), fileLine)
        updateChunkCodeImmediate(chunkId, lines.joinToString("\n"), chunk.replaceCode)
    }

    fun diagnosticDeleteLine(chunkId: String, deleteAtIndex: Int) {
        val chunk = _uiState.value.chunks.firstOrNull { it.id == chunkId } ?: return
        val lines = PatchEngine.normalize(chunk.findCode).split('\n').toMutableList()
        if (lines.size > 1 && deleteAtIndex in lines.indices) {
            lines.removeAt(deleteAtIndex)
            updateChunkCodeImmediate(chunkId, lines.joinToString("\n"), chunk.replaceCode)
        }
    }

    private fun updateChunkCodeImmediate(chunkId: String, newFind: String, newReplace: String) {
        _uiState.update { state ->
            state.copy(
                chunks = state.chunks.map { c ->
                    if (c.id == chunkId) c.copy(findCode = newFind, replaceCode = newReplace) else c
                }
            )
        }
        evaluateAllChunks()
    }

    fun diagnosticExpandContext(chunkId: String, extraLines: Int = 2) {
        val state = _uiState.value
        val project = state.activeProject ?: return
        val chunk = state.chunks.firstOrNull { it.id == chunkId } ?: return
        val target = chunk.targetFilePath ?: return
        val cand = state.evaluations[chunkId]?.bestFuzzy ?: return

        viewModelScope.launch {
            val content = withContext(Dispatchers.IO) {
                state.openTabs.firstOrNull { it.relativePath == target }?.content
                    ?: runCatching { ZipWorkspaceManager.readFileUtf8(File(project.rootPath), target) }.getOrNull()
            } ?: return@launch
            val fileLines = PatchEngine.normalize(content).split('\n')
            val newStart = max(0, cand.startLine - 1 - extraLines)
            val newEnd = min(fileLines.lastIndex, cand.endLine - 1 + extraLines)
            val expandedFind = fileLines.subList(newStart, newEnd + 1).joinToString("\n")
            val topPad = if (newStart < cand.startLine - 1) {
                fileLines.subList(newStart, cand.startLine - 1).joinToString("\n") + "\n"
            } else ""
            val botPad = if (newEnd > cand.endLine - 1) {
                "\n" + fileLines.subList(cand.endLine, newEnd + 1).joinToString("\n")
            } else ""
            updateChunkCodeImmediate(chunkId, expandedFind, topPad + PatchEngine.normalize(chunk.replaceCode) + botPad)
            showMessage("Expanded context by ±$extraLines lines")
        }
    }

    fun autoFixChunk(chunkId: String) {
        val state = _uiState.value
        val project = state.activeProject ?: return
        val chunk = state.chunks.firstOrNull { it.id == chunkId } ?: return
        val target = chunk.targetFilePath ?: return
        val cand = state.evaluations[chunkId]?.bestFuzzy ?: return

        viewModelScope.launch {
            val content = withContext(Dispatchers.IO) {
                state.openTabs.firstOrNull { it.relativePath == target }?.content
                    ?: runCatching { ZipWorkspaceManager.readFileUtf8(File(project.rootPath), target) }.getOrNull()
            } ?: return@launch

            val fixRes = withContext(Dispatchers.Default) {
                PatchEngine.autoFixFindBlock(content, cand.startLine, cand.endLine)
            }
            val fileLines = PatchEngine.normalize(content).split('\n')
            val addedTop = max(0, cand.startLine - fixRes.healedStartLine)
            val addedBot = max(0, fixRes.healedEndLine - cand.endLine)
            val topPrefix = if (addedTop > 0) {
                fileLines.subList(fixRes.healedStartLine - 1, cand.startLine - 1).joinToString("\n") + "\n"
            } else ""
            val botSuffix = if (addedBot > 0) {
                "\n" + fileLines.subList(cand.endLine, fixRes.healedEndLine).joinToString("\n")
            } else ""
            val alignedReplace = PatchEngine.applyProportionalIndent(
                matchedFileBlock = fixRes.fixedFindBlock,
                originalFindBlock = chunk.findCode,
                replaceBlock = topPrefix + chunk.replaceCode + botSuffix
            )
            updateChunkCodeImmediate(chunkId, fixRes.fixedFindBlock, alignedReplace)
            showMessage("Auto-fixed chunk #${chunk.index} (L:${fixRes.healedStartLine}-${fixRes.healedEndLine})")
        }
    }

    fun autoFixAllChunks() {
        val state = _uiState.value
        val fuzzyIds = state.chunks.mapNotNull { c ->
            val e = state.evaluations[c.id]
            if (e?.status == ChunkMatchStatus.FUZZY && e.bestFuzzy != null) c.id else null
        }
        if (fuzzyIds.isEmpty()) {
            showMessage("No fuzzy chunks need auto-fix")
            return
        }
        viewModelScope.launch { fuzzyIds.forEach { autoFixChunk(it) } }
    }

    fun applySingleChunk(chunkId: String) {
        val state = _uiState.value
        val project = state.activeProject ?: return
        val chunk = state.chunks.firstOrNull { it.id == chunkId } ?: return
        val target = chunk.targetFilePath ?: return
        val eval = state.evaluations[chunkId] ?: return
        val occ = eval.occurrences.getOrNull(chunk.activeOccurrenceIndex) ?: eval.occurrences.firstOrNull()
        if (occ == null) {
            showMessage("Chunk #${chunk.index} has no exact/flexible match yet")
            return
        }

        viewModelScope.launch {
            saveAllDirtyTabsInternal()
            val root = File(project.rootPath)
            val updated = withContext(Dispatchers.IO) {
                val content = ZipWorkspaceManager.readFileUtf8(root, target)
                val patched = PatchEngine.applyReplacement(content, occ, chunk.findCode, chunk.replaceCode)
                undoManager.applyBatch(
                    label = "Patch #${chunk.index} (${target.substringAfterLast('/')})",
                    mutations = mapOf(target to patched),
                    readFileOrNull = { p -> runCatching { ZipWorkspaceManager.readFileUtf8(root, p) }.getOrNull() },
                    writeFileAtomic = { p, c -> ZipWorkspaceManager.writeFileAtomic(root, p, c) }
                )
                patched
            }
            reloadOpenTabs(setOf(target))
            if (_uiState.value.openTabs.none { it.relativePath == target }) openFile(target)
            _uiState.update {
                it.copy(
                    canUndo = undoManager.canUndo,
                    canRedo = undoManager.canRedo,
                    undoCount = undoManager.undoCount,
                    redoCount = undoManager.redoCount
                )
            }
            refreshReleaseInfo()
            evaluateAllChunks()
            showMessage("Applied Chunk #${chunk.index} to ${target.substringAfterLast('/')} (${updated.length} chars)")
        }
    }

    fun applyAllChunksAtomically() {
        val state = _uiState.value
        val project = state.activeProject ?: return
        if (state.overlapWarnings.isNotEmpty()) {
            showMessage("Resolve overlapping chunks before Apply All (${state.overlapWarnings.size} conflict)")
            return
        }

        viewModelScope.launch {
            saveAllDirtyTabsInternal()
            val root = File(project.rootPath)
            val (appliedCount, touchedFiles) = withContext(Dispatchers.IO) {
                val workingFiles = LinkedHashMap<String, String>()
                var applied = 0
                for (chunk in state.chunks) {
                    val target = chunk.targetFilePath ?: continue
                    val currentText = workingFiles[target]
                        ?: runCatching { ZipWorkspaceManager.readFileUtf8(root, target) }.getOrNull()
                        ?: continue
                    val occs = PatchEngine.findOccurrences(currentText, chunk.findCode, state.flexibleIndentEnabled)
                    val occ = occs.getOrNull(chunk.activeOccurrenceIndex) ?: occs.firstOrNull() ?: continue
                    workingFiles[target] = PatchEngine.applyReplacement(currentText, occ, chunk.findCode, chunk.replaceCode)
                    applied++
                }
                if (workingFiles.isNotEmpty()) {
                    undoManager.applyBatch(
                        label = "Apply $applied AI Patch Chunk(s)",
                        mutations = workingFiles,
                        readFileOrNull = { p -> runCatching { ZipWorkspaceManager.readFileUtf8(root, p) }.getOrNull() },
                        writeFileAtomic = { p, c -> ZipWorkspaceManager.writeFileAtomic(root, p, c) }
                    )
                }
                applied to workingFiles.keys.toSet()
            }

            if (appliedCount == 0) {
                showMessage("No ready chunks to apply")
            } else {
                reloadOpenTabs(touchedFiles)
                refreshReleaseInfo()
                evaluateAllChunks()
                _uiState.update {
                    it.copy(
                        canUndo = undoManager.canUndo,
                        canRedo = undoManager.canRedo,
                        undoCount = undoManager.undoCount,
                        redoCount = undoManager.redoCount
                    )
                }
                showMessage("Atomically applied $appliedCount chunk(s) across ${touchedFiles.size} file(s)")
            }
        }
    }

    // === Stage 3: Play Store Release Helper ===

    fun refreshReleaseInfo() {
        val state = _uiState.value
        val project = state.activeProject ?: return
        viewModelScope.launch {
            val root = File(project.rootPath)
            val gradlePath = GradleReleaseHelper.findAppGradlePath(state.allRelativeFilePaths)
            if (gradlePath == null) {
                _uiState.update { it.copy(releaseInfo = null, releaseGuardrails = emptyList()) }
                return@launch
            }
            val content = withContext(Dispatchers.IO) {
                state.openTabs.firstOrNull { it.relativePath == gradlePath }?.content
                    ?: runCatching { ZipWorkspaceManager.readFileUtf8(root, gradlePath) }.getOrNull()
            } ?: return@launch

            val info = GradleReleaseHelper.parse(gradlePath, content)
            val checks = GradleReleaseHelper.evaluateGuardrails(
                info = info,
                initialApplicationId = project.initialApplicationId,
                hasLocalKeystoreConfigured = state.keystoreMetadata != null
            )
            _uiState.update { it.copy(releaseInfo = info, releaseGuardrails = checks) }
        }
    }

    fun previewVersionBump(newVersionCode: Int, newVersionName: String) {
        val state = _uiState.value
        val project = state.activeProject ?: return
        val info = state.releaseInfo ?: return
        viewModelScope.launch {
            val root = File(project.rootPath)
            val content = withContext(Dispatchers.IO) {
                state.openTabs.firstOrNull { it.relativePath == info.gradleFilePath }?.content
                    ?: runCatching { ZipWorkspaceManager.readFileUtf8(root, info.gradleFilePath) }.getOrNull()
            } ?: return@launch
            val preview = GradleReleaseHelper.buildVersionBumpPreview(
                gradleFilePath = info.gradleFilePath,
                content = content,
                newVersionCode = newVersionCode,
                newVersionName = newVersionName.trim()
            )
            if (preview == null) {
                showMessage("Could not locate versionCode/versionName in ${info.gradleFilePath}")
            } else {
                _uiState.update { it.copy(versionBumpPreview = preview) }
            }
        }
    }

    fun confirmVersionBump() {
        val state = _uiState.value
        val project = state.activeProject ?: return
        val preview = state.versionBumpPreview ?: return
        viewModelScope.launch {
            val root = File(project.rootPath)
            withContext(Dispatchers.IO) {
                undoManager.applyBatch(
                    label = "Bump version to ${preview.newVersionName} (${preview.newVersionCode})",
                    mutations = mapOf(preview.gradleFilePath to preview.updatedContent),
                    readFileOrNull = { p -> runCatching { ZipWorkspaceManager.readFileUtf8(root, p) }.getOrNull() },
                    writeFileAtomic = { p, c -> ZipWorkspaceManager.writeFileAtomic(root, p, c) }
                )
            }
            reloadOpenTabs(setOf(preview.gradleFilePath))
            _uiState.update {
                it.copy(
                    versionBumpPreview = null,
                    canUndo = undoManager.canUndo,
                    canRedo = undoManager.canRedo,
                    undoCount = undoManager.undoCount,
                    redoCount = undoManager.redoCount
                )
            }
            refreshReleaseInfo()
            showMessage("Bumped versionCode -> ${preview.newVersionCode}, versionName -> ${preview.newVersionName}")
        }
    }

    fun cancelVersionBumpPreview() {
        _uiState.update { it.copy(versionBumpPreview = null) }
    }

    fun importLocalKeystore(uri: Uri, displayName: String, alias: String) {
        viewModelScope.launch {
            val res = runCatching { prefsStore.importKeystore(uri, displayName, alias) }
            res.onSuccess { meta ->
                showMessage("Stored keystore '${meta.fileName}' securely in app-private storage")
            }.onFailure { err ->
                showMessage("Keystore import failed: ${err.message ?: "Unknown error"}")
            }
        }
    }

    fun updateKeystoreAlias(alias: String) {
        viewModelScope.launch {
            prefsStore.updateKeystoreAlias(alias)
            showMessage("Updated keystore alias")
        }
    }

    fun removeLocalKeystore() {
        viewModelScope.launch {
            prefsStore.clearKeystore()
            showMessage("Removed local keystore metadata")
        }
    }

    // === Stage 4: ARM64 Toolchain Manager, Local Offline Build & GitHub Actions Fallback ===

    fun refreshToolchains() {
        viewModelScope.launch {
            val list = withContext(Dispatchers.IO) {
                toolchainManager.inspectAll(toolchainProgressMap.toMap())
            }
            _uiState.update { it.copy(toolchainStatuses = list) }
        }
    }

    fun downloadToolchainOnline(slot: ToolchainSlot, url: String = slot.defaultDownloadUrl, expectedSha256: String? = null) {
        viewModelScope.launch {
            toolchainProgressMap[slot] = 1
            refreshToolchains()
            val result = runCatching {
                toolchainManager.downloadAndInstallOnline(
                    slot = slot,
                    downloadUrl = url.ifBlank { slot.defaultDownloadUrl },
                    expectedSha256 = expectedSha256?.ifBlank { null }
                ) { pct, _ ->
                    toolchainProgressMap[slot] = pct
                    refreshToolchains()
                }
            }
            toolchainProgressMap.remove(slot)
            refreshToolchains()
            result.onSuccess {
                showMessage("Installed ${slot.title}")
            }.onFailure { err ->
                showMessage("Install failed (${slot.id}): ${err.message ?: "Network error"}")
            }
        }
    }

    fun importToolchainFromArchive(slot: ToolchainSlot, uri: Uri, displayName: String) {
        viewModelScope.launch {
            toolchainProgressMap[slot] = 50
            refreshToolchains()
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val stream = getApplication<Application>().contentResolver.openInputStream(uri)
                        ?: throw IllegalStateException("Could not open archive stream")
                    stream.use { s ->
                        toolchainManager.importArchiveStream(slot, displayName, s)
                    }
                }
            }
            toolchainProgressMap.remove(slot)
            refreshToolchains()
            result.onSuccess { count ->
                showMessage("Imported $count item(s) into ${slot.id}")
            }.onFailure { err ->
                showMessage("Import failed: ${err.message ?: "Unsupported archive"}")
            }
        }
    }

    fun verifyToolchain(slot: ToolchainSlot) {
        viewModelScope.launch {
            val report = withContext(Dispatchers.IO) { toolchainManager.verifySlot(slot) }
            refreshToolchains()
            showMessage(report.summary)
        }
    }

    fun deleteToolchain(slot: ToolchainSlot) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { toolchainManager.deleteSlot(slot) }
            refreshToolchains()
            showMessage("Deleted toolchain ${slot.id}")
        }
    }

    fun setSelectedBuildType(buildType: BuildType) {
        _uiState.update { it.copy(selectedBuildType = buildType) }
    }

    fun setLocalOfflineMode(enabled: Boolean) {
        _uiState.update { it.copy(localBuildOfflineMode = enabled) }
    }

    fun startLocalOfflineBuild(storePassword: String?, keyPassword: String?) {
        val state = _uiState.value
        val project = state.activeProject ?: run {
            showMessage("No active project to build")
            return
        }
        viewModelScope.launch {
            saveAllDirtyTabsInternal()
            val creds = LocalSigningCredentials(
                keystorePath = state.keystoreMetadata?.internalPath,
                keyAlias = state.keystoreMetadata?.keyAlias,
                storePassword = storePassword?.takeIf { it.isNotBlank() },
                keyPassword = keyPassword?.takeIf { it.isNotBlank() }
            )
            BuildForegroundService.startLocalBuild(
                context = getApplication(),
                projectDir = File(project.rootPath),
                buildType = state.selectedBuildType,
                offlineMode = state.localBuildOfflineMode,
                signingCredentials = creds
            )
            openSheet(ActiveModalSheet.BUILD_CONSOLE)
        }
    }

    fun saveGitHubConfig(repo: String, branch: String, workflowFile: String, pat: String?) {
        viewModelScope.launch {
            githubTokenStore.saveConfig(repo, branch, workflowFile, pat)
            showMessage("Saved GitHub Actions configuration (PAT encrypted)")
        }
    }

    fun clearGitHubToken() {
        viewModelScope.launch {
            githubTokenStore.clearToken()
            showMessage("Cleared stored GitHub PAT")
        }
    }

    fun startGitHubCloudBuild() {
        val state = _uiState.value
        val project = state.activeProject ?: return
        cloudBuildJob?.cancel()

        val plugin = GitHubActionsBuildPlugin(
            configProvider = { _uiState.value.githubConfig },
            tokenProvider = { githubTokenStore.readDecryptedToken() },
            artifactsOutputDir = artifactsRoot
        )
        BuildSessionBus.startSession(
            pluginName = plugin.name,
            initialStage = "Dispatching GitHub Actions workflow…"
        ) {
            cloudBuildJob?.cancel()
            BuildSessionBus.appendLog("WARNING: GitHub cloud build cancelled by user.")
            BuildSessionBus.finishSession(
                BuildPluginResult(success = false, summaryMessage = "Cloud build cancelled")
            )
        }
        openSheet(ActiveModalSheet.BUILD_CONSOLE)

        cloudBuildJob = viewModelScope.launch {
            val result = plugin.executeBuild(
                projectDir = File(project.rootPath),
                buildType = state.selectedBuildType,
                onLog = { line ->
                    BuildSessionBus.appendLog(line, project.rootPath)
                    if (line.startsWith("> Task ")) {
                        BuildSessionBus.updateStage(line.removePrefix("> Task ").trim())
                    }
                }
            )
            BuildSessionBus.finishSession(result)
        }
    }

    fun cancelActiveBuild() {
        BuildSessionBus.requestCancel()
    }

    fun clearBuildLogs() {
        BuildSessionBus.clearLogs()
    }

    fun exportBuildArtifactToUri(artifactPath: String, destUri: Uri) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val src = File(artifactPath)
                    require(src.exists() && src.isFile) { "Build artifact no longer exists" }
                    val out = getApplication<Application>().contentResolver.openOutputStream(destUri, "wt")
                        ?: throw IllegalStateException("Could not open export destination")
                    out.use { dst ->
                        FileInputStream(src).use { input -> input.copyTo(dst) }
                    }
                    src.name
                }
            }
            res.onSuccess { name -> showMessage("Exported $name successfully") }
                .onFailure { err -> showMessage("Artifact export failed: ${err.message ?: "Error"}") }
        }
    }

    // === Stage 5: Hybrid Online + Offline Pro Studio Actions ===

    private fun recordBuildResultIntoHistory(pluginName: String, result: BuildPluginResult) {
        val state = _uiState.value
        val project = state.activeProject ?: return
        val mode = if (pluginName.contains("GitHub", ignoreCase = true)) "GitHub" else "Local Offline"
        val bt = state.selectedBuildType
        val entry = BuildHistoryEntry(
            id = System.currentTimeMillis(),
            workspaceId = project.id,
            timestampMs = System.currentTimeMillis(),
            mode = mode,
            variant = if (bt == BuildType.DEBUG_APK) "debug" else "release",
            format = if (bt == BuildType.RELEASE_AAB) "aab" else "apk",
            success = result.success,
            summary = result.summaryMessage,
            artifactPath = result.outputArtifactPath,
            artifactSizeBytes = result.outputArtifactSizeBytes,
            elf16KbAligned = result.elf16KbAligned
        )
        viewModelScope.launch {
            val updated = withContext(Dispatchers.IO) {
                buildHistoryStore.recordBuild(entry)
            }
            _uiState.update { it.copy(buildHistory = updated) }
        }
    }

    fun importProjectFromGitHub(rawUrlOrSlug: String, branch: String?) {
        if (!_uiState.value.isOnline) {
            showMessage("Offline mode: connect to the internet to import from GitHub.")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, statusBannerMessage = "Downloading GitHub repository…") }
            val pat = withContext(Dispatchers.IO) { githubTokenStore.readDecryptedToken() }
            val result = runCatching {
                GitHubRepoImporter.importRepository(
                    rawRepoInput = rawUrlOrSlug,
                    branchOverride = branch,
                    token = pat,
                    workspacesRoot = workspacesRoot
                )
            }
            result.onSuccess { imported ->
                // Save default per-project GitHub binding so 1-Tap CI works right away
                withContext(Dispatchers.IO) {
                    val cfg = ProjectGitHubConfig(
                        repoFullName = imported.repoFullName,
                        branch = imported.branch ?: "main"
                    )
                    GitHubCiManager.saveProjectConfig(imported.workspaceDir, cfg)
                }
                val allProjects = scanWorkspaces()
                val target = allProjects.firstOrNull { it.rootPath == imported.workspaceDir.absolutePath }
                if (target != null) {
                    loadProject(target, openDefaultFile = true)
                    showMessage("Imported ${imported.extractedFileCount} files from ${imported.repoFullName}")
                } else {
                    _uiState.update { it.copy(isLoading = false) }
                }
            }.onFailure { err ->
                _uiState.update { it.copy(isLoading = false) }
                showMessage("GitHub import failed: ${err.message ?: "Network error"}")
            }
        }
    }

    fun updateProjectGitHubConfig(config: ProjectGitHubConfig) {
        val project = _uiState.value.activeProject ?: return
        _uiState.update { it.copy(projectGitHubConfig = config) }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                GitHubCiManager.saveProjectConfig(File(project.rootPath), config)
            }
        }
    }

    fun startAutoGitHubCiBuild() {
        val state = _uiState.value
        val project = state.activeProject ?: return
        if (!state.isOnline) {
            showMessage("Offline mode: switch to Local Offline ARM64 build or connect to the internet.")
            return
        }

        val effectiveRepo = state.projectGitHubConfig.repoFullName
            .ifBlank { state.githubConfig.repoFullName }
        val effectiveBranch = state.projectGitHubConfig.branch
            .ifBlank { state.githubConfig.branch }
            .ifBlank { "main" }

        if (!effectiveRepo.contains("/")) {
            showMessage("Set your GitHub repository (owner/repo) and PAT in Toolchains & PAT Setup first.")
            openSheet(ActiveModalSheet.PLUGIN_MANAGER)
            return
        }

        val projCfg = state.projectGitHubConfig.copy(
            repoFullName = effectiveRepo,
            branch = effectiveBranch
        )
        updateProjectGitHubConfig(projCfg)
        cloudBuildJob?.cancel()

        val plugin = GitHubActionsBuildPlugin(
            configProvider = {
                GitHubActionsConfig(
                    repoFullName = projCfg.repoFullName,
                    branch = projCfg.branch,
                    workflowFile = projCfg.workflowFileName,
                    hasTokenSaved = _uiState.value.githubConfig.hasTokenSaved
                )
            },
            tokenProvider = { githubTokenStore.readDecryptedToken() },
            artifactsOutputDir = artifactsRoot
        )

        BuildSessionBus.startSession(
            pluginName = "GitHub Auto-CI",
            initialStage = "Syncing workflow & files to GitHub…"
        ) {
            cloudBuildJob?.cancel()
            BuildSessionBus.appendLog("WARNING: GitHub Auto-CI cancelled by user.")
            BuildSessionBus.finishSession(
                BuildPluginResult(success = false, summaryMessage = "GitHub Auto-CI cancelled")
            )
        }
        openSheet(ActiveModalSheet.PRO_BUILD_DASHBOARD)

        cloudBuildJob = viewModelScope.launch {
            saveAllDirtyTabsInternal()
            val token = withContext(Dispatchers.IO) { githubTokenStore.readDecryptedToken() }
            if (token.isNullOrBlank()) {
                BuildSessionBus.appendLog("e: GitHub PAT is not configured. Save your encrypted PAT in Toolchains & PAT Setup.")
                BuildSessionBus.finishSession(
                    BuildPluginResult(success = false, summaryMessage = "Missing GitHub PAT")
                )
                return@launch
            }

            BuildSessionBus.updateStepProgress(1, 8, "Syncing workspace & workflow YAML")
            val synced = GitHubCiManager.syncWorkspaceAndWorkflowToGitHub(
                workspaceDir = File(project.rootPath),
                config = projCfg,
                token = token,
                onLog = { line -> BuildSessionBus.appendLog(line, project.rootPath, listOf(token)) }
            )
            if (!synced) {
                BuildSessionBus.finishSession(
                    BuildPluginResult(success = false, summaryMessage = "GitHub repository sync failed")
                )
                return@launch
            }

            BuildSessionBus.updateStepProgress(2, 8, "Dispatching patchforge-android-build.yml")
            val result = plugin.executeBuild(
                projectDir = File(project.rootPath),
                buildType = state.selectedBuildType,
                onLog = { line -> BuildSessionBus.appendLog(line, project.rootPath, listOf(token)) }
            )
            BuildSessionBus.finishSession(result)
        }
    }

    fun checkLatestOpenSourceToolchainReleases() {
        if (!_uiState.value.isOnline) {
            showMessage("Offline mode: connect to check latest GitHub ARM64 toolchain releases.")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingToolchainReleases = true) }
            val pat = withContext(Dispatchers.IO) { githubTokenStore.readDecryptedToken() }
            val releases = toolchainManager.fetchLatestOpenSourceReleases(pat)
            _uiState.update {
                it.copy(
                    isCheckingToolchainReleases = false,
                    resolvedToolchainReleases = releases
                )
            }
            if (releases.isEmpty()) {
                showMessage("Could not fetch latest releases (GitHub rate-limit or network error)")
            } else {
                showMessage("Resolved ${releases.size} latest ARM64 toolchain release(s) from GitHub")
            }
        }
    }

    fun createProjectFromWizard(spec: ProjectWizardSpec) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    ProjectWizardGenerator.generateProject(spec, workspacesRoot)
                }
            }
            result.onSuccess { generated ->
                dismissSheet()
                val allProjects = scanWorkspaces()
                val created = allProjects.firstOrNull { it.rootPath == generated.workspaceDir.absolutePath }
                if (created != null) {
                    loadProject(created, openDefaultFile = false)
                    openFile(generated.mainActivityRelativePath)
                    showMessage("Created '${spec.appName}' (${generated.createdFiles.size} files)")
                } else {
                    _uiState.update { it.copy(isLoading = false) }
                }
            }.onFailure { err ->
                _uiState.update { it.copy(isLoading = false) }
                showMessage("Wizard error: ${err.message ?: "Invalid configuration"}")
            }
        }
    }

    fun loadIconSourceBitmap(uri: Uri, displayName: String) {
        viewModelScope.launch {
            val bmp = withContext(Dispatchers.IO) {
                runCatching {
                    getApplication<Application>().contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream)
                    }
                }.getOrNull()
            }
            if (bmp != null) {
                _uiState.update {
                    it.copy(
                        selectedIconBitmap = bmp,
                        selectedIconFileName = displayName
                    )
                }
            } else {
                showMessage("Could not decode selected image")
            }
        }
    }

    fun generateProjectAdaptiveIcons(backgroundHex: String, foregroundScale: Float) {
        val state = _uiState.value
        val project = state.activeProject ?: return
        val bmp = state.selectedIconBitmap ?: run {
            showMessage("Pick a source image first")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isGeneratingIcons = true) }
            val res = runCatching {
                AppIconGenerator.generateAdaptiveIcons(
                    sourceBitmap = bmp,
                    workspaceDir = File(project.rootPath),
                    backgroundHex = backgroundHex,
                    foregroundScale = foregroundScale
                )
            }
            _uiState.update { it.copy(isGeneratingIcons = false) }
            res.onSuccess { report ->
                refreshFileTree()
                dismissSheet()
                showMessage("Generated ${report.generatedRelativePaths.size} icon assets (${report.densityCount} densities)")
            }.onFailure { err ->
                showMessage("Icon generation failed: ${err.message ?: "Error"}")
            }
        }
    }

    fun refreshMavenLatestVersions() {
        if (!_uiState.value.isOnline) {
            showMessage("Offline mode: using bundled Feature Store dependency versions.")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshingMavenVersions = true) }
            val versions = FeatureStoreCatalog.fetchLatestMavenVersions()
            _uiState.update {
                it.copy(
                    isRefreshingMavenVersions = false,
                    resolvedMavenVersions = versions
                )
            }
            if (versions.isEmpty()) {
                showMessage("Maven Central unavailable — keeping offline bundled versions")
            } else {
                showMessage("Updated ${versions.size} dependency version(s) from Maven Central")
            }
        }
    }

    fun injectStoreDependency(dep: FeatureDependency) {
        val state = _uiState.value
        val project = state.activeProject ?: return
        val gradlePath = GradleReleaseHelper.findAppGradlePath(state.allRelativeFilePaths)
        if (gradlePath == null) {
            showMessage("No app/build.gradle.kts found in workspace")
            return
        }
        viewModelScope.launch {
            saveAllDirtyTabsInternal()
            val root = File(project.rootPath)
            val resolvedVer = state.resolvedMavenVersions[dep.id]
            val changed = withContext(Dispatchers.IO) {
                val original = ZipWorkspaceManager.readFileUtf8(root, gradlePath)
                val updated = FeatureStoreCatalog.injectDependencyIntoGradle(original, dep, resolvedVer)
                if (updated == original) {
                    false
                } else {
                    undoManager.applyBatch(
                        label = "Inject ${dep.title}",
                        mutations = mapOf(gradlePath to updated),
                        readFileOrNull = { p -> runCatching { ZipWorkspaceManager.readFileUtf8(root, p) }.getOrNull() },
                        writeFileAtomic = { p, c -> ZipWorkspaceManager.writeFileAtomic(root, p, c) }
                    )
                    true
                }
            }
            if (!changed) {
                showMessage("${dep.title} is already present in $gradlePath")
            } else {
                reloadOpenTabs(setOf(gradlePath))
                _uiState.update {
                    it.copy(
                        canUndo = undoManager.canUndo,
                        canRedo = undoManager.canRedo,
                        undoCount = undoManager.undoCount,
                        redoCount = undoManager.redoCount
                    )
                }
                showMessage("Injected ${dep.title} into $gradlePath (1-tap Undo ready)")
            }
        }
    }

    fun injectStorePermission(permission: FeaturePermission) {
        val state = _uiState.value
        val project = state.activeProject ?: return
        val manifestPath = state.allRelativeFilePaths.firstOrNull {
            it.endsWith("app/src/main/AndroidManifest.xml", ignoreCase = true)
        } ?: state.allRelativeFilePaths.firstOrNull {
            it.endsWith("AndroidManifest.xml", ignoreCase = true)
        }
        if (manifestPath == null) {
            showMessage("No AndroidManifest.xml found in workspace")
            return
        }
        viewModelScope.launch {
            saveAllDirtyTabsInternal()
            val root = File(project.rootPath)
            val changed = withContext(Dispatchers.IO) {
                val original = ZipWorkspaceManager.readFileUtf8(root, manifestPath)
                val updated = FeatureStoreCatalog.injectPermissionIntoManifest(original, permission)
                if (updated == original) {
                    false
                } else {
                    undoManager.applyBatch(
                        label = "Add permission ${permission.title}",
                        mutations = mapOf(manifestPath to updated),
                        readFileOrNull = { p -> runCatching { ZipWorkspaceManager.readFileUtf8(root, p) }.getOrNull() },
                        writeFileAtomic = { p, c -> ZipWorkspaceManager.writeFileAtomic(root, p, c) }
                    )
                    true
                }
            }
            if (!changed) {
                showMessage("${permission.androidPermission} is already declared")
            } else {
                reloadOpenTabs(setOf(manifestPath))
                _uiState.update {
                    it.copy(
                        canUndo = undoManager.canUndo,
                        canRedo = undoManager.canRedo,
                        undoCount = undoManager.undoCount,
                        redoCount = undoManager.redoCount
                    )
                }
                showMessage("Added ${permission.title} to AndroidManifest.xml (1-tap Undo ready)")
            }
        }
    }

    fun insertStoreSnippet(snippet: FeatureCodeSnippet) {
        dismissSheet()
        insertSymbol("\n" + snippet.code + "\n")
        showMessage("Inserted snippet: ${snippet.title}")
    }

    fun openXmlLayoutPreview() {
        val state = _uiState.value
        val project = state.activeProject ?: return
        val activeTab = state.activeTab ?: return
        viewModelScope.launch {
            val parsed = withContext(Dispatchers.Default) {
                val resources = XmlLayoutPreviewParser.loadProjectResources(File(project.rootPath))
                XmlLayoutPreviewParser.parse(activeTab.content, resources)
            }
            _uiState.update {
                it.copy(
                    xmlPreviewResult = parsed,
                    activeSheet = ActiveModalSheet.XML_LAYOUT_PREVIEW
                )
            }
        }
    }

    // === Stage 6: 5-Tab Rail, Project Search, File Actions, Command Palette, APK Install & Logcat ===

    fun selectDrawerRailTab(tab: DrawerRailTab) {
        _uiState.update { it.copy(selectedDrawerRailTab = tab) }
    }

    fun recordAlert(title: String, detail: String, targetSheet: ActiveModalSheet? = null) {
        val stamp = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        alertIdCounter += 1L
        val item = IdeAlertItem(
            id = alertIdCounter,
            title = title,
            detail = detail,
            timestampLabel = stamp,
            targetSheet = targetSheet
        )
        _uiState.update { state ->
            state.copy(alerts = (listOf(item) + state.alerts).take(40))
        }
    }

    fun clearAlerts() {
        _uiState.update { it.copy(alerts = emptyList()) }
    }

    fun updateProjectSearchQuery(query: String) {
        _uiState.update { it.copy(projectSearchQuery = query) }
    }

    fun updateProjectReplaceQuery(replace: String) {
        _uiState.update { it.copy(projectReplaceQuery = replace) }
    }

    fun updateProjectSearchOptions(options: ProjectSearchOptions) {
        _uiState.update { it.copy(projectSearchOptions = options) }
    }

    fun runProjectSearch() {
        val state = _uiState.value
        val project = state.activeProject ?: return
        val query = state.projectSearchQuery
        if (query.isEmpty()) {
            _uiState.update { it.copy(projectSearchResult = ProjectSearchResult(), isProjectSearching = false) }
            return
        }
        val options = state.projectSearchOptions
        val overrides = state.openTabs.associate { it.relativePath to it.content }
        projectSearchJob?.cancel()
        projectSearchJob = viewModelScope.launch {
            _uiState.update { it.copy(isProjectSearching = true) }
            val result = withContext(Dispatchers.Default) {
                ProjectSearchEngine.searchWorkspace(
                    workspaceRoot = File(project.rootPath),
                    query = query,
                    options = options,
                    openTabContentOverrides = overrides
                )
            }
            _uiState.update {
                it.copy(
                    projectSearchResult = result,
                    isProjectSearching = false
                )
            }
        }
    }

    fun replaceAllAcrossProject() {
        val state = _uiState.value
        val project = state.activeProject ?: return
        val query = state.projectSearchQuery
        if (query.isEmpty()) return
        val replacement = state.projectReplaceQuery
        val options = state.projectSearchOptions
        val overrides = state.openTabs.associate { it.relativePath to it.content }

        viewModelScope.launch {
            _uiState.update { it.copy(isProjectSearching = true) }
            saveAllDirtyTabsInternal()
            val root = File(project.rootPath)
            val mutations = withContext(Dispatchers.Default) {
                ProjectSearchEngine.buildReplaceAllMutations(
                    workspaceRoot = root,
                    query = query,
                    replacement = replacement,
                    options = options,
                    openTabContentOverrides = overrides
                )
            }
            if (mutations.isEmpty()) {
                _uiState.update { it.copy(isProjectSearching = false) }
                showMessage("No matching occurrences to replace.")
                return@launch
            }
            withContext(Dispatchers.IO) {
                undoManager.applyBatch(
                    label = "Replace All '$query' -> '$replacement' (${mutations.size} files)",
                    mutations = mutations,
                    readFileOrNull = { p -> runCatching { ZipWorkspaceManager.readFileUtf8(root, p) }.getOrNull() },
                    writeFileAtomic = { p, c -> ZipWorkspaceManager.writeFileAtomic(root, p, c) }
                )
            }
            reloadOpenTabs(mutations.keys)
            refreshReleaseInfo()
            _uiState.update {
                it.copy(
                    canUndo = undoManager.canUndo,
                    canRedo = undoManager.canRedo,
                    undoCount = undoManager.undoCount,
                    redoCount = undoManager.redoCount,
                    isProjectSearching = false
                )
            }
            val msg = "Replaced across ${mutations.size} file(s) — 1-tap Atomic Undo ready"
            showMessage(msg)
            recordAlert("Project Replace All", msg)
            runProjectSearch()
        }
    }

    fun toggleActiveTabReadOnly() {
        val activePath = _uiState.value.activeTabPath ?: return
        _uiState.update { state ->
            state.copy(openTabs = TabManagerLogic.toggleReadOnly(state.openTabs, activePath))
        }
        val nowReadOnly = _uiState.value.activeTab?.isReadOnly == true
        showMessage(if (nowReadOnly) "Read-Only mode enabled" else "Editing unlocked")
    }

    fun toggleActiveTabPin() {
        val activePath = _uiState.value.activeTabPath ?: return
        _uiState.update { state ->
            state.copy(openTabs = TabManagerLogic.togglePin(state.openTabs, activePath))
        }
        val nowPinned = _uiState.value.activeTab?.isPinned == true
        showMessage(if (nowPinned) "Tab pinned (protected from bulk close)" else "Tab unpinned")
    }

    fun closeOtherTabs() {
        val activePath = _uiState.value.activeTabPath ?: return
        _uiState.update { state ->
            val remaining = TabManagerLogic.closeOthers(state.openTabs, activePath)
            state.copy(openTabs = remaining)
        }
        showMessage("Closed other unpinned tabs")
    }

    fun closeLeftTabs() {
        val activePath = _uiState.value.activeTabPath ?: return
        _uiState.update { state ->
            val remaining = TabManagerLogic.closeLeft(state.openTabs, activePath)
            state.copy(openTabs = remaining)
        }
        showMessage("Closed unpinned tabs to the left")
    }

    fun closeRightTabs() {
        val activePath = _uiState.value.activeTabPath ?: return
        _uiState.update { state ->
            val remaining = TabManagerLogic.closeRight(state.openTabs, activePath)
            state.copy(openTabs = remaining)
        }
        showMessage("Closed unpinned tabs to the right")
    }

    fun overrideActiveTabLanguage(language: CodeLanguage) {
        val activePath = _uiState.value.activeTabPath ?: return
        _uiState.update { state ->
            state.copy(
                openTabs = state.openTabs.map { tab ->
                    if (tab.relativePath == activePath) tab.copy(language = language) else tab
                }
            )
        }
        showMessage("Syntax switched to ${language.displayName}")
    }

    fun convertActiveFileNewLineMode(targetMode: NewLineMode) {
        val tab = _uiState.value.activeTab ?: return
        if (tab.isReadOnly) {
            showMessage("Disable Read-Only mode before converting line endings.")
            return
        }
        val converted = SmartColorFormatter.convertNewLineMode(tab.content, targetMode)
        if (converted == tab.content) {
            showMessage("File already uses ${targetMode.label}")
            return
        }
        applyActiveTabTransform(tab, converted, "Converted line endings to ${targetMode.label}")
    }

    fun formatActiveFileCode() {
        val tab = _uiState.value.activeTab ?: return
        if (tab.isReadOnly) {
            showMessage("Disable Read-Only mode before formatting.")
            return
        }
        val formatted = SmartColorFormatter.formatCodeIndentation(tab.content, tab.language)
        if (formatted == tab.content) {
            showMessage("${tab.fileName} is already cleanly formatted")
            return
        }
        applyActiveTabTransform(tab, formatted, "Formatted ${tab.fileName} (1-tap Undo ready)")
    }

    private fun applyActiveTabTransform(tab: OpenEditorTab, updatedContent: String, toastMessage: String) {
        val project = _uiState.value.activeProject ?: return
        viewModelScope.launch {
            val root = File(project.rootPath)
            withContext(Dispatchers.IO) {
                undoManager.applyBatch(
                    label = toastMessage,
                    mutations = mapOf(tab.relativePath to updatedContent),
                    readFileOrNull = { p -> runCatching { ZipWorkspaceManager.readFileUtf8(root, p) }.getOrNull() },
                    writeFileAtomic = { p, c -> ZipWorkspaceManager.writeFileAtomic(root, p, c) }
                )
            }
            val newLines = max(1, updatedContent.count { it == '\n' } + 1)
            _uiState.update { state ->
                state.copy(
                    openTabs = state.openTabs.map { t ->
                        if (t.relativePath == tab.relativePath) {
                            t.copy(
                                content = updatedContent,
                                savedContent = updatedContent,
                                versionToken = nextVersionToken()
                            )
                        } else t
                    },
                    totalLines = newLines,
                    canUndo = undoManager.canUndo,
                    canRedo = undoManager.canRedo,
                    undoCount = undoManager.undoCount,
                    redoCount = undoManager.redoCount
                )
            }
            showMessage(toastMessage)
        }
    }

    fun renameActiveTab(newFileName: String) {
        val activePath = _uiState.value.activeTabPath ?: return
        renameWorkspaceEntry(activePath, newFileName)
    }

    fun executePaletteCommand(commandId: IdeCommandId) {
        when (commandId) {
            IdeCommandId.BUILD_RELEASE_AAB -> {
                setSelectedBuildType(BuildType.RELEASE_AAB)
                openSheet(ActiveModalSheet.PRO_BUILD_DASHBOARD)
            }
            IdeCommandId.BUILD_DEBUG_APK -> {
                setSelectedBuildType(BuildType.DEBUG_APK)
                openSheet(ActiveModalSheet.PRO_BUILD_DASHBOARD)
            }
            IdeCommandId.OPEN_AI_PATCHER -> openSheet(ActiveModalSheet.AI_PATCHER)
            IdeCommandId.OPEN_XML_PREVIEW -> openXmlLayoutPreview()
            IdeCommandId.OPEN_RELEASE_HELPER -> openSheet(ActiveModalSheet.RELEASE_HELPER)
            IdeCommandId.OPEN_ICON_GENERATOR -> openSheet(ActiveModalSheet.APP_ICON_GENERATOR)
            IdeCommandId.OPEN_FEATURE_STORE -> openSheet(ActiveModalSheet.FEATURE_STORE)
            IdeCommandId.OPEN_PROJECT_WIZARD -> openSheet(ActiveModalSheet.PROJECT_WIZARD)
            IdeCommandId.OPEN_PRO_BUILD_DASHBOARD -> openSheet(ActiveModalSheet.PRO_BUILD_DASHBOARD)
            IdeCommandId.OPEN_PLUGIN_MANAGER -> openSheet(ActiveModalSheet.PLUGIN_MANAGER)
            IdeCommandId.OPEN_RUNNING_PROCESSES -> openSheet(ActiveModalSheet.RUNNING_PROCESSES)
            IdeCommandId.OPEN_LOGCAT -> openSheet(ActiveModalSheet.LOGCAT_VIEWER)
            IdeCommandId.OPEN_FILE_ACTIONS -> openSheet(ActiveModalSheet.FILE_ACTIONS)
            IdeCommandId.OPEN_SELECTION_TOOLS -> openSheet(ActiveModalSheet.SELECTION_TOOLS)
            IdeCommandId.SAVE_ACTIVE_FILE -> {
                dismissSheet()
                saveActiveFile()
            }
            IdeCommandId.OPEN_PROJECT_SEARCH,
            IdeCommandId.EXPORT_PROJECT_ZIP -> dismissSheet()
        }
    }

    fun installBuiltApk(artifactPath: String) {
        val result = ApkInstallerHelper.installApk(getApplication(), File(artifactPath))
        when (result) {
            ApkInstallLaunchResult.InstallerOpened -> {
                showMessage("Opened Android Package Installer for ${File(artifactPath).name}")
                recordAlert("APK Installer Launched", File(artifactPath).name, ActiveModalSheet.PRO_BUILD_DASHBOARD)
            }
            ApkInstallLaunchResult.NeedsUnknownSourcesPermission -> {
                showMessage("Grant 'Install unknown apps' for PatchForge IDE, then tap Install & Run again.")
            }
            is ApkInstallLaunchResult.Error -> {
                showMessage(result.message)
                recordAlert("APK Install Notice", result.message, ActiveModalSheet.PRO_BUILD_DASHBOARD)
            }
        }
    }

    fun startLogcatStream() {
        if (logcatJob?.isActive == true) return
        logcatJob = viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isLogcatStreaming = true) }
            try {
                val pid = Process.myPid()
                val proc = ProcessBuilder("logcat", "-v", "threadtime", "--pid=$pid")
                    .redirectErrorStream(true)
                    .start()
                logcatProcess = proc
                val ring = ArrayDeque<LogcatEntry>(3000)
                BufferedReader(InputStreamReader(proc.inputStream)).use { reader ->
                    var pendingBatch = ArrayList<LogcatEntry>(32)
                    var lastFlushMs = System.currentTimeMillis()
                    while (true) {
                        val line = reader.readLine() ?: break
                        if (_uiState.value.isLogcatPaused) continue
                        logcatLineCounter += 1L
                        val entry = LogcatParser.parseLine(logcatLineCounter, line)
                        pendingBatch.add(entry)
                        val now = System.currentTimeMillis()
                        if (pendingBatch.size >= 20 || now - lastFlushMs >= 200L) {
                            for (e in pendingBatch) {
                                if (ring.size >= 3000) ring.removeFirst()
                                ring.addLast(e)
                            }
                            pendingBatch = ArrayList(32)
                            lastFlushMs = now
                            val snapshot = ring.toList()
                            _uiState.update { it.copy(logcatEntries = snapshot) }
                        }
                    }
                    if (pendingBatch.isNotEmpty()) {
                        for (e in pendingBatch) {
                            if (ring.size >= 3000) ring.removeFirst()
                            ring.addLast(e)
                        }
                        val snapshot = ring.toList()
                        _uiState.update { it.copy(logcatEntries = snapshot) }
                    }
                }
            } catch (_: Throwable) {
                // Process destroyed or logcat unavailable in unit-test sandbox
            } finally {
                logcatProcess?.destroy()
                logcatProcess = null
                _uiState.update { it.copy(isLogcatStreaming = false) }
            }
        }
    }

    fun stopLogcatStream() {
        logcatProcess?.destroy()
        logcatProcess = null
        logcatJob?.cancel()
        logcatJob = null
        _uiState.update { it.copy(isLogcatStreaming = false) }
    }

    fun toggleLogcatPaused() {
        _uiState.update { it.copy(isLogcatPaused = !it.isLogcatPaused) }
    }

    fun clearLogcatEntries() {
        _uiState.update { it.copy(logcatEntries = emptyList()) }
    }

    private fun pushRecentFile(current: List<String>, path: String): List<String> {
        return (listOf(path) + current.filterNot { it == path }).take(20)
    }

    private fun nextVersionToken(): Long {
        versionCounter += 1L
        return versionCounter
    }
}
