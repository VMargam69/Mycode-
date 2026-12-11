package com.example.patchforge.ui.state

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.patchforge.editor.EditorCommand
import com.example.patchforge.engine.PatchEngine
import com.example.patchforge.history.AtomicUndoManager
import com.example.patchforge.parser.AiResponseParser
import com.example.patchforge.parser.ChunkEvaluation
import com.example.patchforge.parser.ChunkMatchStatus
import com.example.patchforge.parser.OverlapWarning
import com.example.patchforge.parser.PatchChunk
import com.example.patchforge.release.GradleReleaseHelper
import com.example.patchforge.release.LocalPreferencesStore
import com.example.patchforge.workspace.CodeLanguage
import com.example.patchforge.workspace.OpenEditorTab
import com.example.patchforge.workspace.WorkspaceProject
import com.example.patchforge.workspace.ZipWorkspaceManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.min

class PatchForgeViewModel(application: Application) : AndroidViewModel(application) {

    private val workspacesRoot: File = File(application.filesDir, "workspaces")
    private val prefsStore = LocalPreferencesStore(application)
    private val undoManager = AtomicUndoManager(maxSnapshots = 25)
    private val initialAppIds = HashMap<String, String?>()

    private val _uiState = MutableStateFlow(
        PatchForgeUiState(isUsingNativeEngine = PatchEngine.isUsingNativeEngine)
    )
    val uiState: StateFlow<PatchForgeUiState> = _uiState.asStateFlow()

    private val _editorCommands = MutableSharedFlow<EditorCommand>(extraBufferCapacity = 16)
    val editorCommands: SharedFlow<EditorCommand> = _editorCommands.asSharedFlow()

    private var versionCounter: Long = 1L

    init {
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
        initializeWorkspaces()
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
                val t = ZipWorkspaceManager.scanFileTree(root)
                val p = ZipWorkspaceManager.listAllRelativeFilePaths(root)
                val list = scanWorkspaces()
                Triple(t, p, list)
            }
            undoManager.clear()

            val defaultExpanded = LinkedHashSet<String>()
            for (path in allPaths.take(40)) {
                var slash = path.indexOf('/')
                while (slash > 0) {
                    defaultExpanded.add(path.substring(0, slash))
                    slash = path.indexOf('/', slash + 1)
                }
            }

            _uiState.update {
                it.copy(
                    isLoading = false,
                    activeProject = project.copy(fileCount = allPaths.size),
                    projects = projects,
                    fileTree = tree,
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
                    redoCount = 0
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
        _uiState.update { state ->
            val next = state.expandedFolders.toMutableSet()
            if (!next.add(relativePath)) next.remove(relativePath)
            state.copy(expandedFolders = next)
        }
    }

    fun openFile(relativePath: String) {
        val existing = _uiState.value.openTabs.firstOrNull { it.relativePath == relativePath }
        if (existing != null) {
            _uiState.update { it.copy(activeTabPath = relativePath) }
            return
        }
        val project = _uiState.value.activeProject ?: return
        viewModelScope.launch {
            val content = withContext(Dispatchers.IO) {
                runCatching { ZipWorkspaceManager.readFileUtf8(File(project.rootPath), relativePath) }
                    .getOrNull()
            } ?: return@launch
            val fileName = relativePath.substringAfterLast('/')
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
                    totalLines = max(1, content.count { it == '\n' } + 1)
                )
            }
        }
    }

    fun selectTab(relativePath: String) {
        val tab = _uiState.value.openTabs.firstOrNull { it.relativePath == relativePath } ?: return
        _uiState.update {
            it.copy(
                activeTabPath = relativePath,
                totalLines = max(1, tab.content.count { ch -> ch == '\n' } + 1)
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
    }

    fun onCursorChanged(line1Based: Int, col1Based: Int, totalLines: Int) {
        _uiState.update {
            it.copy(cursorLine = line1Based, cursorColumn = col1Based, totalLines = totalLines)
        }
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
        val (tree, paths) = withContext(Dispatchers.IO) {
            ZipWorkspaceManager.scanFileTree(root) to ZipWorkspaceManager.listAllRelativeFilePaths(root)
        }
        _uiState.update {
            it.copy(
                fileTree = tree,
                allRelativeFilePaths = paths,
                activeProject = it.activeProject?.copy(fileCount = paths.size)
            )
        }
    }

    // === Editor Commands (Quick Symbol Bar & Selection / Split Tools) ===

    fun insertSymbol(symbol: String) {
        _editorCommands.tryEmit(EditorCommand.InsertSymbol(symbol))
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
        if (sheet == ActiveModalSheet.RELEASE_HELPER) {
            refreshReleaseInfo()
        } else if (sheet == ActiveModalSheet.AI_PATCHER && _uiState.value.chunks.isNotEmpty()) {
            evaluateAllChunks()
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

    // === Global Atomic Multi-File Undo / Redo ===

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

    // === Stage 2: Multi-File AI Patcher ===

    fun updateRawAiInput(text: String) {
        _uiState.update { it.copy(rawAiInput = text) }
    }

    fun toggleFlexibleIndent(enabled: Boolean) {
        _uiState.update { it.copy(flexibleIndentEnabled = enabled) }
        evaluateAllChunks()
    }

    fun toggleBilingualOdia(enabled: Boolean) {
        viewModelScope.launch {
            prefsStore.setBilingualOdia(enabled)
        }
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
        evaluateAllChunks()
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

    fun evaluateAllChunks() {
        val state = _uiState.value
        val project = state.activeProject ?: return
        if (state.chunks.isEmpty()) {
            _uiState.update { it.copy(evaluations = emptyMap(), overlapWarnings = emptyList()) }
            return
        }

        viewModelScope.launch {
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
                        val status = if (occs.first().isFlexible) {
                            ChunkMatchStatus.FLEXIBLE
                        } else {
                            ChunkMatchStatus.EXACT
                        }
                        map[chunk.id] = ChunkEvaluation(chunk.id, status, occurrences = occs)
                    } else {
                        // Check if Replace code is already present in the file ("Done")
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

                val detectedOverlaps = detectOverlaps(state.chunks, map)
                map to detectedOverlaps
            }

            _uiState.update { it.copy(evaluations = evals, overlapWarnings = overlaps) }
        }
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
                    val s1 = occ1.startOffset
                    val end1 = occ1.startOffset + occ1.length
                    val s2 = occ2.startOffset
                    val end2 = occ2.startOffset + occ2.length
                    if (s1 < end2 && s2 < end1) {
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

    // Surgical Diagnostic Actions
    fun diagnosticFixLine(chunkId: String, findLineIndex: Int, replacementFileLine: String) {
        val chunk = _uiState.value.chunks.firstOrNull { it.id == chunkId } ?: return
        val lines = PatchEngine.normalize(chunk.findCode).split('\n').toMutableList()
        if (findLineIndex in lines.indices) {
            lines[findLineIndex] = replacementFileLine
            updateChunkCode(chunkId, lines.joinToString("\n"), chunk.replaceCode)
        }
    }

    fun diagnosticInsertLine(chunkId: String, insertAtIndex: Int, fileLine: String) {
        val chunk = _uiState.value.chunks.firstOrNull { it.id == chunkId } ?: return
        val lines = PatchEngine.normalize(chunk.findCode).split('\n').toMutableList()
        val idx = insertAtIndex.coerceIn(0, lines.size)
        lines.add(idx, fileLine)
        updateChunkCode(chunkId, lines.joinToString("\n"), chunk.replaceCode)
    }

    fun diagnosticDeleteLine(chunkId: String, deleteAtIndex: Int) {
        val chunk = _uiState.value.chunks.firstOrNull { it.id == chunkId } ?: return
        val lines = PatchEngine.normalize(chunk.findCode).split('\n').toMutableList()
        if (lines.size > 1 && deleteAtIndex in lines.indices) {
            lines.removeAt(deleteAtIndex)
            updateChunkCode(chunkId, lines.joinToString("\n"), chunk.replaceCode)
        }
    }

    fun diagnosticExpandContext(chunkId: String, extraLines: Int = 2) {
        val state = _uiState.value
        val project = state.activeProject ?: return
        val chunk = state.chunks.firstOrNull { it.id == chunkId } ?: return
        val target = chunk.targetFilePath ?: return
        val eval = state.evaluations[chunkId] ?: return
        val cand = eval.bestFuzzy ?: return

        viewModelScope.launch {
            val content = withContext(Dispatchers.IO) {
                state.openTabs.firstOrNull { it.relativePath == target }?.content
                    ?: runCatching { ZipWorkspaceManager.readFileUtf8(File(project.rootPath), target) }.getOrNull()
            } ?: return@launch
            val fileLines = PatchEngine.normalize(content).split('\n')
            val newStart = max(0, cand.startLine - 1 - extraLines)
            val newEnd = min(fileLines.lastIndex, cand.endLine - 1 + extraLines)
            val expandedFind = fileLines.subList(newStart, newEnd + 1).joinToString("\n")

            // Mirror added context lines into Replace block symmetrically so applying doesn't delete them!
            val topPad = if (newStart < cand.startLine - 1) {
                fileLines.subList(newStart, cand.startLine - 1).joinToString("\n") + "\n"
            } else ""
            val botPad = if (newEnd > cand.endLine - 1) {
                "\n" + fileLines.subList(cand.endLine, newEnd + 1).joinToString("\n")
            } else ""
            val expandedReplace = topPad + PatchEngine.normalize(chunk.replaceCode) + botPad
            updateChunkCode(chunkId, expandedFind, expandedReplace)
            showMessage("Expanded context by ±$extraLines lines")
        }
    }

    fun autoFixChunk(chunkId: String) {
        val state = _uiState.value
        val project = state.activeProject ?: return
        val chunk = state.chunks.firstOrNull { it.id == chunkId } ?: return
        val target = chunk.targetFilePath ?: return
        val eval = state.evaluations[chunkId] ?: return
        val cand = eval.bestFuzzy ?: return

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
            updateChunkCode(chunkId, fixRes.fixedFindBlock, alignedReplace)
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
        viewModelScope.launch {
            for (id in fuzzyIds) {
                autoFixChunk(id)
            }
        }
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
            if (_uiState.value.openTabs.none { it.relativePath == target }) {
                openFile(target)
            }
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
                    val nextText = PatchEngine.applyReplacement(currentText, occ, chunk.findCode, chunk.replaceCode)
                    workingFiles[target] = nextText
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

    private fun nextVersionToken(): Long {
        versionCounter += 1L
        return versionCounter
    }
}
