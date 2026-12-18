package com.example.patchforge.storage

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.documentfile.provider.DocumentFile
import com.example.patchforge.extplugins.ExternalPluginJsonHelpers
import com.example.patchforge.extplugins.SimpleJsonValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets

@Immutable
data class SafLinkedFolderBinding(
    val projectId: String,
    val treeUriString: String,
    val displayName: String,
    val autoMirrorOnSave: Boolean = true,
    val lastSyncedAtMs: Long = 0L,
    val lastSyncedFileCount: Int = 0
)

@Immutable
data class SafSyncSummary(
    val pushedCount: Int = 0,
    val pulledCount: Int = 0,
    val skippedCount: Int = 0,
    val totalSyncedFileCount: Int = 0,
    val syncedAtMs: Long = System.currentTimeMillis(),
    val updatedRelativePaths: Set<String> = emptySet(),
    val errorMessage: String? = null
)

@Immutable
data class SafLinkedFolderUiState(
    val binding: SafLinkedFolderBinding? = null,
    val isSyncing: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

/**
 * Pure Kotlin path guard, exclusion filter, and timestamp decision engine for SAF Linked Folders.
 * Zero Android framework dependencies so every boundary case runs in fast JVM unit tests.
 */
object SafSyncFilter {
    const val MAX_SYNC_FILE_BYTES: Long = 10L * 1024L * 1024L // 10 MB
    const val EXTERNAL_NEWER_TOLERANCE_MS: Long = 1500L

    val EXCLUDED_DIRS: Set<String> = setOf(
        ".git",
        ".gradle",
        "build",
        "node_modules",
        ".idea",
        "__pycache__",
        ".dart_tool"
    )

    fun isSafeRelativePath(relativePath: String): Boolean {
        if (relativePath.isBlank()) return false
        if (relativePath.contains('\u0000')) return false
        if (relativePath.startsWith("/") || relativePath.contains('\\')) return false
        val segments = relativePath.split('/')
        if (segments.any { it.isEmpty() || it == "." || it == ".." }) return false
        if (segments.any { it in EXCLUDED_DIRS }) return false
        val leafLower = segments.last().lowercase()
        if (leafLower.endsWith(".pf.tmp")) return false
        if (leafLower.endsWith(".jks") || leafLower.endsWith(".keystore") ||
            leafLower.endsWith(".p12") || leafLower.endsWith(".pfx")
        ) return false
        if (leafLower.startsWith("play-service-account") && leafLower.endsWith(".json")) return false
        return true
    }

    fun shouldSyncFile(relativePath: String, fileSizeBytes: Long): Boolean {
        return isSafeRelativePath(relativePath) && fileSizeBytes in 0L..MAX_SYNC_FILE_BYTES
    }

    /**
     * Pulls an external file from SAF ONLY when it is strictly newer than the local copy
     * AND the open editor tab is NOT dirty (never overwrite unsaved local edits).
     */
    fun shouldPullExternalFile(
        localLastModifiedMs: Long,
        externalLastModifiedMs: Long,
        isTabDirty: Boolean
    ): Boolean {
        if (isTabDirty) return false
        if (localLastModifiedMs <= 0L) return externalLastModifiedMs >= 0L
        return externalLastModifiedMs > localLastModifiedMs + EXTERNAL_NEWER_TOLERANCE_MS
    }

    fun shouldPushLocalFile(
        localLastModifiedMs: Long,
        externalLastModifiedMs: Long
    ): Boolean {
        if (externalLastModifiedMs <= 0L) return true
        return localLastModifiedMs > externalLastModifiedMs + EXTERNAL_NEWER_TOLERANCE_MS
    }

    fun sanitizeProjectSubfolderName(rawProjectName: String): String {
        val cleaned = rawProjectName
            .trim()
            .replace(Regex("""[\\/:*?"<>|\u0000]"""), "_")
            .trim('.', ' ')
        return if (cleaned.isBlank() || cleaned == "." || cleaned == "..") {
            "CodeForgeProject"
        } else {
            cleaned.take(80)
        }
    }

    fun sanitizeProjectIdForFileName(projectId: String): String {
        val cleaned = projectId
            .trim()
            .replace(Regex("""[^A-Za-z0-9._-]"""), "_")
            .trim('.')
        return if (cleaned.isBlank() || cleaned == "." || cleaned == "..") {
            "default_project"
        } else {
            cleaned.take(96)
        }
    }
}

/**
 * Crash-safe atomic JSON store (`filesDir/saf_links/<sanitizedProjectId>.json`)
 * storing ONLY non-sensitive folder URI & display metadata (zero tokens or secrets).
 */
class SafLinkedFolderBindingStore(private val storeDir: File) {

    fun bindingFile(projectId: String): File {
        val safeName = SafSyncFilter.sanitizeProjectIdForFileName(projectId)
        return File(storeDir, "$safeName.json")
    }

    fun saveBinding(binding: SafLinkedFolderBinding) {
        storeDir.mkdirs()
        val target = bindingFile(binding.projectId)
        writeStringAtomic(target, serializeBinding(binding))
    }

    fun loadBinding(projectId: String): SafLinkedFolderBinding? {
        val file = bindingFile(projectId)
        if (!file.exists() || !file.isFile) return null
        val raw = runCatching { file.readText(StandardCharsets.UTF_8) }.getOrNull() ?: return null
        return deserializeBinding(raw)
    }

    fun deleteBinding(projectId: String): Boolean {
        val target = bindingFile(projectId)
        runCatching { File(storeDir, "${target.name}.tmp").delete() }
        return if (target.exists()) target.delete() else true
    }

    fun listAllBindings(): List<SafLinkedFolderBinding> {
        if (!storeDir.exists() || !storeDir.isDirectory) return emptyList()
        return storeDir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".json") }
            ?.mapNotNull { file ->
                runCatching { file.readText(StandardCharsets.UTF_8) }
                    .getOrNull()
                    ?.let(::deserializeBinding)
            }
            .orEmpty()
    }

    internal fun serializeBinding(binding: SafLinkedFolderBinding): String {
        return buildString {
            append("{\n")
            append("  \"schemaVersion\": ").append(SCHEMA_VERSION).append(",\n")
            append("  \"projectId\": ").append(jsonString(binding.projectId)).append(",\n")
            append("  \"treeUriString\": ").append(jsonString(binding.treeUriString)).append(",\n")
            append("  \"displayName\": ").append(jsonString(binding.displayName)).append(",\n")
            append("  \"autoMirrorOnSave\": ").append(binding.autoMirrorOnSave).append(",\n")
            append("  \"lastSyncedAtMs\": ").append(binding.lastSyncedAtMs).append(",\n")
            append("  \"lastSyncedFileCount\": ").append(binding.lastSyncedFileCount).append("\n")
            append("}\n")
        }
    }

    internal fun deserializeBinding(rawJson: String): SafLinkedFolderBinding? {
        val obj = ExternalPluginJsonHelpers.parseObjectOrNull(rawJson) ?: return null
        val version = obj.intOrNull("schemaVersion") ?: SCHEMA_VERSION
        if (version != SCHEMA_VERSION) return null
        val projectId = obj.stringOrNull("projectId")?.takeIf { it.isNotBlank() } ?: return null
        val treeUri = obj.stringOrNull("treeUriString")?.takeIf { it.isNotBlank() } ?: return null
        val displayName = obj.stringOrNull("displayName")?.takeIf { it.isNotBlank() } ?: "Phone Folder"
        return SafLinkedFolderBinding(
            projectId = projectId,
            treeUriString = treeUri,
            displayName = displayName,
            autoMirrorOnSave = obj.boolOrNull("autoMirrorOnSave") ?: true,
            lastSyncedAtMs = obj.longOrNull("lastSyncedAtMs") ?: 0L,
            lastSyncedFileCount = obj.intOrNull("lastSyncedFileCount") ?: 0
        )
    }

    private fun writeStringAtomic(target: File, content: String) {
        target.parentFile?.mkdirs()
        val tmp = File(target.parentFile, "${target.name}.tmp")
        FileOutputStream(tmp).use { out ->
            out.write(content.toByteArray(StandardCharsets.UTF_8))
            out.flush()
            runCatching { out.fd.sync() }
        }
        if (!tmp.renameTo(target)) {
            if (target.exists()) target.delete()
            check(tmp.renameTo(target)) { "Failed to atomically write ${target.name}" }
        }
    }

    private fun SimpleJsonValue.Obj.stringOrNull(key: String): String? =
        (entries[key] as? SimpleJsonValue.Str)?.value

    private fun SimpleJsonValue.Obj.boolOrNull(key: String): Boolean? =
        (entries[key] as? SimpleJsonValue.Bool)?.value

    private fun SimpleJsonValue.Obj.intOrNull(key: String): Int? =
        (entries[key] as? SimpleJsonValue.Num)?.let { it.raw.toIntOrNull() ?: it.raw.toDoubleOrNull()?.toInt() }

    private fun SimpleJsonValue.Obj.longOrNull(key: String): Long? =
        (entries[key] as? SimpleJsonValue.Num)?.let { it.raw.toLongOrNull() ?: it.raw.toDoubleOrNull()?.toLong() }

    private fun jsonString(raw: String): String {
        val sb = StringBuilder(raw.length + 2)
        sb.append('"')
        for (ch in raw) {
            when (ch) {
                '\\' -> sb.append("\\\\")
                '"' -> sb.append("\\\"")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                else -> if (ch.code < 0x20) sb.append("\\u%04x".format(ch.code)) else sb.append(ch)
            }
        }
        sb.append('"')
        return sb.toString()
    }

    companion object {
        const val SCHEMA_VERSION = 1
    }
}

/**
 * Play-Protect-Clean SAF Linked Folder Sync Engine (`ACTION_OPEN_DOCUMENT_TREE`).
 * Mirrors each active project into `<PickedFolder>/<ProjectName>/` without any exported
 * `DocumentsProvider`, `MANAGE_DOCUMENTS`, or broad storage permissions.
 */
class SafLinkedFolderManager(
    private val context: Context,
    val bindingStore: SafLinkedFolderBindingStore
) {
    fun takePersistablePermission(treeUri: Uri) {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching {
            context.contentResolver.takePersistableUriPermission(treeUri, flags)
        }
    }

    fun releasePersistablePermissionIfUnused(treeUriString: String, excludingProjectId: String) {
        val stillUsed = bindingStore.listAllBindings().any {
            it.projectId != excludingProjectId && it.treeUriString == treeUriString
        }
        if (stillUsed) return
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching {
            context.contentResolver.releasePersistableUriPermission(Uri.parse(treeUriString), flags)
        }
    }

    fun resolveDisplayName(treeUri: Uri): String {
        val docName = runCatching { DocumentFile.fromTreeUri(context, treeUri)?.name }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
        val lastSeg = treeUri.lastPathSegment.orEmpty()
        val pathPart = lastSeg.substringAfter(':', "").trim('/')
        return when {
            pathPart.isNotBlank() -> pathPart
            docName != null -> docName
            else -> "Documents/CodeForge"
        }
    }

    suspend fun mirrorSingleFileToSaf(
        projectDir: File,
        projectDisplayName: String,
        binding: SafLinkedFolderBinding,
        relativePath: String
    ): Boolean = withContext(Dispatchers.IO) {
        if (!SafSyncFilter.isSafeRelativePath(relativePath)) return@withContext false
        val localFile = resolveConfinedLocalFile(projectDir, relativePath) ?: return@withContext false
        if (!localFile.exists() || !localFile.isFile) return@withContext false
        if (!SafSyncFilter.shouldSyncFile(relativePath, localFile.length())) return@withContext false

        val projectDoc = resolveOrCreateProjectRootDoc(binding.treeUriString, projectDisplayName)
            ?: return@withContext false

        val segments = relativePath.split('/')
        var currentDir = projectDoc
        for (i in 0 until segments.size - 1) {
            currentDir = findOrCreateDirectory(currentDir, segments[i]) ?: return@withContext false
        }
        val fileName = segments.last()
        val targetDoc = currentDir.findFile(fileName)?.takeIf { it.isFile }
            ?: currentDir.createFile("application/octet-stream", fileName)
            ?: return@withContext false

        writeLocalFileToDocument(localFile, targetDoc)
    }

    suspend fun deleteSingleEntryFromSaf(
        projectDisplayName: String,
        binding: SafLinkedFolderBinding,
        relativePath: String
    ): Boolean = withContext(Dispatchers.IO) {
        if (!SafSyncFilter.isSafeRelativePath(relativePath)) return@withContext false
        val projectDoc = resolveExistingProjectRootDoc(binding.treeUriString, projectDisplayName)
            ?: return@withContext false
        val segments = relativePath.split('/')
        var current: DocumentFile = projectDoc
        for (segment in segments) {
            current = current.findFile(segment) ?: return@withContext true
        }
        runCatching { current.delete() }.getOrDefault(false)
    }

    suspend fun syncProjectBidirectional(
        projectDir: File,
        projectDisplayName: String,
        binding: SafLinkedFolderBinding,
        dirtyTabPaths: Set<String>,
        pullOnlyFromSaf: Boolean = false
    ): SafSyncSummary = withContext(Dispatchers.IO) {
        val projectDoc = resolveOrCreateProjectRootDoc(binding.treeUriString, projectDisplayName)
            ?: return@withContext SafSyncSummary(
                errorMessage = "Linked phone folder is inaccessible. Tap Link Phone Folder to re-grant access."
            )

        val canonicalProject = runCatching { projectDir.canonicalFile }.getOrElse {
            return@withContext SafSyncSummary(errorMessage = "Workspace directory unavailable.")
        }
        val localFilesByRelPath = collectEligibleLocalFiles(canonicalProject)
        val visitedSafPaths = HashSet<String>()
        val updatedRelPaths = LinkedHashSet<String>()

        var pushed = 0
        var pulled = 0
        var skipped = 0

        fun walkSaf(dirDoc: DocumentFile, prefix: String) {
            val children = runCatching { dirDoc.listFiles() }.getOrDefault(emptyArray())
            for (child in children) {
                val name = child.name ?: continue
                if (child.isDirectory && name in SafSyncFilter.EXCLUDED_DIRS) {
                    skipped++
                    continue
                }
                val rel = if (prefix.isEmpty()) name else "$prefix/$name"
                if (!SafSyncFilter.isSafeRelativePath(rel)) {
                    skipped++
                    continue
                }
                if (child.isDirectory) {
                    walkSaf(child, rel)
                } else if (child.isFile) {
                    visitedSafPaths.add(rel)
                    val safLen = child.length()
                    if (safLen > SafSyncFilter.MAX_SYNC_FILE_BYTES) {
                        skipped++
                        continue
                    }
                    val localFile = resolveConfinedLocalFile(canonicalProject, rel)
                    if (localFile == null) {
                        skipped++
                        continue
                    }
                    val safLastMod = child.lastModified()
                    val localLastMod = if (localFile.exists() && localFile.isFile) localFile.lastModified() else 0L
                    val isDirty = rel in dirtyTabPaths

                    if (SafSyncFilter.shouldPullExternalFile(localLastMod, safLastMod, isDirty)) {
                        if (writeDocumentToLocalFileAtomic(child, localFile)) {
                            if (safLastMod > 0L) {
                                runCatching { localFile.setLastModified(safLastMod) }
                            }
                            pulled++
                            updatedRelPaths.add(rel)
                        } else {
                            skipped++
                        }
                    } else if (!pullOnlyFromSaf && localFile.exists() && localFile.isFile &&
                        SafSyncFilter.shouldPushLocalFile(localLastMod, safLastMod)
                    ) {
                        if (writeLocalFileToDocument(localFile, child)) {
                            val updatedSafMod = child.lastModified()
                            if (updatedSafMod > 0L) {
                                runCatching { localFile.setLastModified(updatedSafMod) }
                            }
                            pushed++
                        } else {
                            skipped++
                        }
                    }
                }
            }
        }

        walkSaf(projectDoc, "")

        if (!pullOnlyFromSaf) {
            for ((rel, localFile) in localFilesByRelPath) {
                if (rel in visitedSafPaths) continue
                if (!SafSyncFilter.shouldSyncFile(rel, localFile.length())) {
                    skipped++
                    continue
                }
                val doc = ensureDocumentForRelativePath(projectDoc, rel)
                if (doc != null && writeLocalFileToDocument(localFile, doc)) {
                    val updatedSafMod = doc.lastModified()
                    if (updatedSafMod > 0L) {
                        runCatching { localFile.setLastModified(updatedSafMod) }
                    }
                    pushed++
                } else {
                    skipped++
                }
            }
        }

        val totalFiles = maxOf(localFilesByRelPath.size + pulled, visitedSafPaths.size + pushed)
        SafSyncSummary(
            pushedCount = pushed,
            pulledCount = pulled,
            skippedCount = skipped,
            totalSyncedFileCount = totalFiles,
            syncedAtMs = System.currentTimeMillis(),
            updatedRelativePaths = updatedRelPaths
        )
    }

    private fun resolveExistingProjectRootDoc(treeUriString: String, projectDisplayName: String): DocumentFile? {
        val treeUri = runCatching { Uri.parse(treeUriString) }.getOrNull() ?: return null
        val pickedRoot = runCatching { DocumentFile.fromTreeUri(context, treeUri) }.getOrNull()
            ?: return null
        if (!pickedRoot.exists() || !pickedRoot.canRead()) return null
        val subName = SafSyncFilter.sanitizeProjectSubfolderName(projectDisplayName)
        return pickedRoot.findFile(subName)?.takeIf { it.isDirectory }
    }

    private fun resolveOrCreateProjectRootDoc(treeUriString: String, projectDisplayName: String): DocumentFile? {
        val treeUri = runCatching { Uri.parse(treeUriString) }.getOrNull() ?: return null
        val pickedRoot = runCatching { DocumentFile.fromTreeUri(context, treeUri) }.getOrNull()
            ?: return null
        if (!pickedRoot.exists() || !pickedRoot.canWrite()) return null
        val subName = SafSyncFilter.sanitizeProjectSubfolderName(projectDisplayName)
        return pickedRoot.findFile(subName)?.takeIf { it.isDirectory }
            ?: pickedRoot.createDirectory(subName)
    }

    private fun ensureDocumentForRelativePath(projectDoc: DocumentFile, relativePath: String): DocumentFile? {
        val segments = relativePath.split('/')
        var currentDir = projectDoc
        for (i in 0 until segments.size - 1) {
            currentDir = findOrCreateDirectory(currentDir, segments[i]) ?: return null
        }
        val name = segments.last()
        return currentDir.findFile(name)?.takeIf { it.isFile }
            ?: currentDir.createFile("application/octet-stream", name)
    }

    private fun findOrCreateDirectory(parent: DocumentFile, name: String): DocumentFile? {
        val existing = parent.findFile(name)
        if (existing != null) {
            return if (existing.isDirectory) existing else null
        }
        return parent.createDirectory(name)
    }

    private fun collectEligibleLocalFiles(canonicalProjectRoot: File): Map<String, File> {
        val result = LinkedHashMap<String, File>()
        if (!canonicalProjectRoot.exists() || !canonicalProjectRoot.isDirectory) return result

        fun walk(dir: File, prefix: String) {
            val children = dir.listFiles()?.sortedBy { it.name.lowercase() } ?: return
            for (child in children) {
                val rel = if (prefix.isEmpty()) child.name else "$prefix/${child.name}"
                if (child.isDirectory) {
                    if (child.name !in SafSyncFilter.EXCLUDED_DIRS && SafSyncFilter.isSafeRelativePath(rel)) {
                        walk(child, rel)
                    }
                } else if (child.isFile) {
                    if (SafSyncFilter.shouldSyncFile(rel, child.length())) {
                        result[rel] = child
                    }
                }
            }
        }
        walk(canonicalProjectRoot, "")
        return result
    }

    private fun resolveConfinedLocalFile(canonicalProjectRoot: File, relativePath: String): File? {
        if (!SafSyncFilter.isSafeRelativePath(relativePath)) return null
        val target = File(canonicalProjectRoot, relativePath)
        val canonicalRootPath = canonicalProjectRoot.canonicalPath
        val canonicalTargetPath = runCatching { target.canonicalPath }.getOrNull() ?: return null
        if (!canonicalTargetPath.startsWith(canonicalRootPath + File.separator)) return null
        return target
    }

    private fun writeLocalFileToDocument(localFile: File, targetDoc: DocumentFile): Boolean {
        val outStream = runCatching { context.contentResolver.openOutputStream(targetDoc.uri, "wt") }.getOrNull()
            ?: runCatching { context.contentResolver.openOutputStream(targetDoc.uri, "w") }.getOrNull()
            ?: return false
        return runCatching {
            outStream.use { out ->
                FileInputStream(localFile).use { input ->
                    val buf = ByteArray(16_384)
                    var read = input.read(buf)
                    while (read != -1) {
                        out.write(buf, 0, read)
                        read = input.read(buf)
                    }
                }
                out.flush()
            }
            true
        }.getOrDefault(false)
    }

    private fun writeDocumentToLocalFileAtomic(sourceDoc: DocumentFile, localFile: File): Boolean {
        val input = runCatching { context.contentResolver.openInputStream(sourceDoc.uri) }.getOrNull()
            ?: return false
        val parent = localFile.parentFile ?: return false
        parent.mkdirs()
        val tmp = File(parent, "${localFile.name}.pf.tmp")
        return runCatching {
            input.use { src ->
                FileOutputStream(tmp).use { out ->
                    val buf = ByteArray(16_384)
                    var total = 0L
                    var read = src.read(buf)
                    while (read != -1) {
                        total += read
                        if (total > SafSyncFilter.MAX_SYNC_FILE_BYTES) {
                            throw IllegalStateException("External file exceeds 10 MB SAF sync limit")
                        }
                        out.write(buf, 0, read)
                        read = src.read(buf)
                    }
                    out.flush()
                    runCatching { out.fd.sync() }
                }
            }
            if (!tmp.renameTo(localFile)) {
                if (localFile.exists()) localFile.delete()
                check(tmp.renameTo(localFile)) { "Failed to replace ${localFile.name}" }
            }
            true
        }.getOrElse {
            runCatching { tmp.delete() }
            false
        }
    }
}
