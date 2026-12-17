package com.example.patchforge.provider

import android.database.Cursor
import android.database.MatrixCursor
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.StatFs
import android.provider.DocumentsContract.Document
import android.provider.DocumentsContract.Root
import android.provider.DocumentsContract
import android.provider.DocumentsProvider
import com.example.R
import java.io.File
import java.io.FileNotFoundException

/**
 * Exposes CodeForge IDE's `filesDir/workspaces` safely to the Android System Files picker ("Open from"),
 * MT Manager, ZArchiver, and Termux while strictly quarantining private app directories.
 */
class CodeForgeDocumentsProvider : DocumentsProvider() {

    private lateinit var workspacesRoot: File
    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }

    override fun onCreate(): Boolean {
        val ctx = context ?: return false
        workspacesRoot = File(ctx.filesDir, "workspaces").apply { mkdirs() }
        return true
    }

    override fun queryRoots(projection: Array<out String>?): Cursor {
        workspacesRoot.mkdirs()
        val result = MatrixCursor(resolveRootProjection(projection))
        val availableBytes = runCatching { StatFs(workspacesRoot.path).availableBytes }.getOrDefault(0L)
        result.newRow().apply {
            add(Root.COLUMN_ROOT_ID, DocumentsProviderPathGuard.ROOT_ID)
            add(Root.COLUMN_DOCUMENT_ID, DocumentsProviderPathGuard.ROOT_DOCUMENT_ID)
            add(Root.COLUMN_TITLE, "CodeForge IDE")
            add(Root.COLUMN_SUMMARY, "Workspaces")
            add(Root.COLUMN_ICON, R.mipmap.ic_launcher)
            add(
                Root.COLUMN_FLAGS,
                Root.FLAG_SUPPORTS_CREATE or Root.FLAG_SUPPORTS_IS_CHILD or Root.FLAG_LOCAL_ONLY
            )
            add(Root.COLUMN_AVAILABLE_BYTES, availableBytes)
        }
        return result
    }

    override fun queryDocument(documentId: String, projection: Array<out String>?): Cursor {
        val file = resolveOrThrow(documentId)
        val result = MatrixCursor(resolveDocumentProjection(projection))
        appendDocumentRow(result, documentId, file)
        return result
    }

    override fun queryChildDocuments(
        parentDocumentId: String,
        projection: Array<out String>?,
        sortOrder: String?
    ): Cursor {
        val parentDir = resolveOrThrow(parentDocumentId)
        if (!parentDir.isDirectory) {
            throw FileNotFoundException("Parent is not a directory: $parentDocumentId")
        }
        val result = MatrixCursor(resolveDocumentProjection(projection))
        val children = parentDir.listFiles()
            ?.filter { entry ->
                // Never expose internal dot-prefixed temp directories at workspace root
                !(parentDocumentId == DocumentsProviderPathGuard.ROOT_DOCUMENT_ID && entry.name.startsWith("."))
            }
            ?.sortedWith(compareBy<File>({ !it.isDirectory }, { it.name.lowercase() }))
            .orEmpty()

        for (child in children) {
            val childDocId = runCatching {
                DocumentsProviderPathGuard.documentIdForFile(workspacesRoot, child)
            }.getOrNull() ?: continue
            appendDocumentRow(result, childDocId, child)
        }
        context?.contentResolver?.let { resolver ->
            val notifyUri = DocumentsContract.buildChildDocumentsUri(providerAuthority(), parentDocumentId)
            result.setNotificationUri(resolver, notifyUri)
        }
        return result
    }

    override fun openDocument(
        documentId: String,
        mode: String,
        signal: CancellationSignal?
    ): ParcelFileDescriptor {
        val file = resolveOrThrow(documentId)
        if (file.isDirectory) {
            throw FileNotFoundException("Cannot open directory as stream: $documentId")
        }
        val modeBits = ParcelFileDescriptor.parseMode(mode)
        val isWrite = mode.contains('w')
        return if (isWrite) {
            ParcelFileDescriptor.open(file, modeBits, mainHandler) {
                notifyDocumentTreeChanged()
            }
        } else {
            ParcelFileDescriptor.open(file, modeBits)
        }
    }

    override fun createDocument(
        parentDocumentId: String,
        mimeType: String,
        displayName: String
    ): String {
        val isDirectory = Document.MIME_TYPE_DIR == mimeType
        val candidate = DocumentsProviderPathGuard.resolveChildForCreation(
            workspacesRoot = workspacesRoot,
            parentDocumentId = parentDocumentId,
            displayName = displayName
        )
        val target = resolveNonCollidingDestination(candidate)
        val created = if (isDirectory) {
            target.mkdirs() || target.isDirectory
        } else {
            target.parentFile?.mkdirs()
            target.createNewFile()
        }
        if (!created) {
            throw FileNotFoundException("Unable to create document: ${target.name}")
        }
        notifyDocumentTreeChanged()
        return DocumentsProviderPathGuard.documentIdForFile(workspacesRoot, target)
    }

    override fun deleteDocument(documentId: String) {
        if (documentId == DocumentsProviderPathGuard.ROOT_DOCUMENT_ID) {
            throw SecurityException("Cannot delete workspaces root")
        }
        val target = resolveOrThrow(documentId)
        val deleted = if (target.isDirectory) target.deleteRecursively() else target.delete()
        if (!deleted) {
            throw FileNotFoundException("Failed to delete document: $documentId")
        }
        notifyDocumentTreeChanged()
    }

    override fun renameDocument(documentId: String, displayName: String): String {
        if (documentId == DocumentsProviderPathGuard.ROOT_DOCUMENT_ID) {
            throw SecurityException("Cannot rename workspaces root")
        }
        val target = resolveOrThrow(documentId)
        val candidateDest = DocumentsProviderPathGuard.validateRenameTarget(
            workspacesRoot = workspacesRoot,
            targetFile = target,
            newDisplayName = displayName
        )
        val dest = resolveNonCollidingDestination(candidateDest)
        if (!target.renameTo(dest)) {
            throw FileNotFoundException("Failed to rename document: $documentId")
        }
        notifyDocumentTreeChanged()
        return DocumentsProviderPathGuard.documentIdForFile(workspacesRoot, dest)
    }

    override fun isChildDocument(parentDocumentId: String, documentId: String): Boolean {
        return DocumentsProviderPathGuard.isChild(workspacesRoot, parentDocumentId, documentId)
    }

    private fun resolveOrThrow(documentId: String): File {
        val file = DocumentsProviderPathGuard.resolveDocumentFile(workspacesRoot, documentId)
        if (!file.exists()) {
            throw FileNotFoundException("Document does not exist: $documentId")
        }
        return file
    }

    private fun resolveNonCollidingDestination(desired: File): File {
        if (!desired.exists()) return desired
        val parent = desired.parentFile ?: return desired
        val name = desired.name
        val dotIdx = name.lastIndexOf('.')
        val base = if (dotIdx > 0 && !desired.isDirectory) name.substring(0, dotIdx) else name
        val ext = if (dotIdx > 0 && !desired.isDirectory) name.substring(dotIdx) else ""
        var counter = 1
        while (counter < 10_000) {
            val candidate = File(parent, "$base ($counter)$ext")
            if (!candidate.exists()) return candidate
            counter++
        }
        throw FileNotFoundException("Too many colliding filenames for $name")
    }

    private fun appendDocumentRow(cursor: MatrixCursor, documentId: String, file: File) {
        val isDir = file.isDirectory
        val isRoot = documentId == DocumentsProviderPathGuard.ROOT_DOCUMENT_ID
        val mimeType = DocumentsProviderPathGuard.guessMimeType(file)
        var flags = 0
        if (isDir) {
            if (file.canWrite()) {
                flags = flags or Document.FLAG_DIR_SUPPORTS_CREATE
            }
        } else {
            if (file.canWrite()) {
                flags = flags or Document.FLAG_SUPPORTS_WRITE
            }
        }
        if (!isRoot && file.parentFile?.canWrite() == true) {
            flags = flags or Document.FLAG_SUPPORTS_DELETE or Document.FLAG_SUPPORTS_RENAME
        }
        val displayName = if (isRoot) "CodeForge IDE" else file.name
        cursor.newRow().apply {
            add(Document.COLUMN_DOCUMENT_ID, documentId)
            add(Document.COLUMN_DISPLAY_NAME, displayName)
            add(Document.COLUMN_MIME_TYPE, mimeType)
            add(Document.COLUMN_SIZE, if (isDir) null else file.length())
            add(Document.COLUMN_LAST_MODIFIED, file.lastModified())
            add(Document.COLUMN_FLAGS, flags)
        }
    }

    private fun notifyDocumentTreeChanged() {
        val ctx = context ?: return
        val authority = providerAuthority()
        ctx.contentResolver.notifyChange(
            DocumentsContract.buildRootsUri(authority),
            null
        )
        ctx.contentResolver.notifyChange(
            DocumentsContract.buildChildDocumentsUri(authority, DocumentsProviderPathGuard.ROOT_DOCUMENT_ID),
            null
        )
    }

    private fun providerAuthority(): String {
        val pkg = context?.packageName ?: "com.aistudio.patchforge.kxrmzq"
        return "$pkg.documents"
    }

    private fun resolveRootProjection(projection: Array<out String>?): Array<out String> =
        projection?.takeIf { it.isNotEmpty() } ?: DEFAULT_ROOT_PROJECTION

    private fun resolveDocumentProjection(projection: Array<out String>?): Array<out String> =
        projection?.takeIf { it.isNotEmpty() } ?: DEFAULT_DOCUMENT_PROJECTION

    companion object {
        private val DEFAULT_ROOT_PROJECTION = arrayOf(
            Root.COLUMN_ROOT_ID,
            Root.COLUMN_MIME_TYPES,
            Root.COLUMN_FLAGS,
            Root.COLUMN_ICON,
            Root.COLUMN_TITLE,
            Root.COLUMN_SUMMARY,
            Root.COLUMN_DOCUMENT_ID,
            Root.COLUMN_AVAILABLE_BYTES
        )

        private val DEFAULT_DOCUMENT_PROJECTION = arrayOf(
            Document.COLUMN_DOCUMENT_ID,
            Document.COLUMN_MIME_TYPE,
            Document.COLUMN_DISPLAY_NAME,
            Document.COLUMN_LAST_MODIFIED,
            Document.COLUMN_FLAGS,
            Document.COLUMN_SIZE
        )
    }
}
