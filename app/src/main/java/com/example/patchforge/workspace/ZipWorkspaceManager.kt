package com.example.patchforge.workspace

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.example.patchforge.engine.PatchEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Manages internal app-private project workspaces (`filesDir/workspaces/<projectId>`),
 * SAF ZIP/Folder import & export, Zip-Slip protection, atomic writes, and file tree scanning.
 */
object ZipWorkspaceManager {

    val IGNORED_DIRS: Set<String> = setOf(".git", "build", ".gradle", ".idea", "__MACOSX")

    /**
     * Validates that [entryName] resolves strictly inside [targetDir] (Zip-Slip protection).
     * Throws [SecurityException] if any path traversal (`../`, absolute path, etc.) escapes [targetDir].
     */
    fun validateZipEntryDestination(targetDir: File, entryName: String): File {
        val sanitized = entryName.replace('\\', '/')
        if (sanitized.startsWith("/") || sanitized.contains("\u0000")) {
            throw SecurityException("Zip-Slip path traversal blocked: $entryName")
        }
        val canonicalTarget = targetDir.canonicalFile
        val destFile = File(canonicalTarget, sanitized).canonicalFile
        val targetPrefix = canonicalTarget.path.let { p ->
            if (p.endsWith(File.separator)) p else p + File.separator
        }
        if (destFile.path != canonicalTarget.path && !destFile.path.startsWith(targetPrefix)) {
            throw SecurityException("Zip-Slip path traversal blocked: $entryName")
        }
        return destFile
    }

    /**
     * Extracts a ZIP stream into [targetDir] with strict Zip-Slip validation.
     * Automatically strips a single shared top-level wrapper folder (e.g., `MyRepo-main/`) if all entries share it.
     */
    fun extractZipToDirectory(inputStream: InputStream, targetDir: File): Int {
        if (!targetDir.exists()) {
            targetDir.mkdirs()
        }
        val stagingDir = File(targetDir.parentFile, ".staging_${System.nanoTime()}")
        stagingDir.mkdirs()
        var extractedFiles = 0
        try {
            val buffer = ByteArray(8192)
            ZipInputStream(BufferedInputStream(inputStream)).use { zis ->
                var entry: ZipEntry? = zis.nextEntry
                while (entry != null) {
                    val name = entry.name
                    if (name.isNotBlank()) {
                        val dest = validateZipEntryDestination(stagingDir, name)
                        if (entry.isDirectory) {
                            dest.mkdirs()
                        } else {
                            dest.parentFile?.mkdirs()
                            FileOutputStream(dest).use { fos ->
                                var read = zis.read(buffer)
                                while (read != -1) {
                                    fos.write(buffer, 0, read)
                                    read = zis.read(buffer)
                                }
                            }
                            extractedFiles++
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }

            // Unwrap a single top-level repo wrapper directory (e.g., MyRepo-main/) only when it is
            // not itself a standard Android module/source directory and wraps a project root
            val topChildren = stagingDir.listFiles()?.filter { it.name != "__MACOSX" } ?: emptyList()
            val nonWrapperNames = setOf("app", "src", "res", "gradle", "cpp", "lib", "buildsrc")
            val singleDir = topChildren.singleOrNull()?.takeIf { it.isDirectory }
            val looksLikeRepoWrapper = singleDir != null &&
                singleDir.name.lowercase() !in nonWrapperNames &&
                (File(singleDir, "settings.gradle.kts").exists() ||
                    File(singleDir, "settings.gradle").exists() ||
                    File(singleDir, "build.gradle.kts").exists() ||
                    File(singleDir, "build.gradle").exists() ||
                    File(singleDir, "app").isDirectory)
            val effectiveSource = if (looksLikeRepoWrapper) singleDir else stagingDir

            copyDirectoryRecursive(effectiveSource, targetDir)
            return extractedFiles
        } finally {
            stagingDir.deleteRecursively()
        }
    }

    /**
     * Exports [sourceDir] into a clean ZIP written to [outputStream], preserving relative folder hierarchy.
     */
    fun exportDirectoryToZip(
        sourceDir: File,
        outputStream: OutputStream,
        includeIgnoredDirs: Boolean = false
    ): Int {
        var count = 0
        val buffer = ByteArray(8192)
        ZipOutputStream(BufferedOutputStream(outputStream)).use { zos ->
            fun walk(dir: File, prefix: String) {
                val children = dir.listFiles()?.sortedWith(
                    compareBy<File> { !it.isDirectory }.thenBy { it.name.lowercase() }
                ) ?: return
                for (child in children) {
                    if (!includeIgnoredDirs && child.isDirectory && child.name in IGNORED_DIRS) {
                        continue
                    }
                    if (child.name.endsWith(".pf.tmp")) continue
                    val relPath = if (prefix.isEmpty()) child.name else "$prefix/${child.name}"
                    if (child.isDirectory) {
                        val sub = child.listFiles()
                        if (sub == null || sub.isEmpty()) {
                            zos.putNextEntry(ZipEntry("$relPath/"))
                            zos.closeEntry()
                        } else {
                            walk(child, relPath)
                        }
                    } else {
                        zos.putNextEntry(ZipEntry(relPath))
                        FileInputStream(child).use { fis ->
                            var read = fis.read(buffer)
                            while (read != -1) {
                                zos.write(buffer, 0, read)
                                read = fis.read(buffer)
                            }
                        }
                        zos.closeEntry()
                        count++
                    }
                }
            }
            walk(sourceDir, "")
        }
        return count
    }

    suspend fun importZipFromUri(
        context: Context,
        uri: Uri,
        targetDir: File
    ): Int = withContext(Dispatchers.IO) {
        if (targetDir.exists()) targetDir.deleteRecursively()
        targetDir.mkdirs()
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("Unable to open ZIP document stream")
        input.use { stream ->
            extractZipToDirectory(stream, targetDir)
        }
    }

    suspend fun importFolderFromTreeUri(
        context: Context,
        treeUri: Uri,
        targetDir: File
    ): Int = withContext(Dispatchers.IO) {
        if (targetDir.exists()) targetDir.deleteRecursively()
        targetDir.mkdirs()
        val rootDoc = DocumentFile.fromTreeUri(context, treeUri)
            ?: throw IllegalStateException("Unable to access selected folder")
        var copiedCount = 0
        val buffer = ByteArray(8192)

        fun copyDoc(doc: DocumentFile, destDir: File) {
            for (child in doc.listFiles()) {
                val name = child.name ?: continue
                if (child.isDirectory && name in IGNORED_DIRS) continue
                val dest = validateZipEntryDestination(targetDir, computeRelativeToTarget(targetDir, destDir, name))
                if (child.isDirectory) {
                    dest.mkdirs()
                    copyDoc(child, dest)
                } else {
                    dest.parentFile?.mkdirs()
                    context.contentResolver.openInputStream(child.uri)?.use { input ->
                        FileOutputStream(dest).use { output ->
                            var read = input.read(buffer)
                            while (read != -1) {
                                output.write(buffer, 0, read)
                                read = input.read(buffer)
                            }
                        }
                    }
                    copiedCount++
                }
            }
        }

        copyDoc(rootDoc, targetDir)
        copiedCount
    }

    suspend fun exportZipToUri(
        context: Context,
        sourceDir: File,
        destUri: Uri
    ): Int = withContext(Dispatchers.IO) {
        val output = context.contentResolver.openOutputStream(destUri, "wt")
            ?: throw IllegalStateException("Unable to open output ZIP stream")
        output.use { stream ->
            exportDirectoryToZip(sourceDir, stream)
        }
    }

    /**
     * Builds a sorted [FileTreeNode] hierarchy, ignoring `.git/`, `build/`, and `.gradle/`.
     */
    fun scanFileTree(rootDir: File): List<FileTreeNode> {
        if (!rootDir.exists() || !rootDir.isDirectory) return emptyList()

        fun buildLevel(dir: File, prefix: String, depth: Int): List<FileTreeNode> {
            val entries = dir.listFiles()
                ?.filter { !it.name.endsWith(".pf.tmp") }
                ?.filter { !(it.isDirectory && it.name in IGNORED_DIRS) }
                ?.sortedWith(compareBy<File> { !it.isDirectory }.thenBy { it.name.lowercase() })
                ?: return emptyList()

            return entries.map { file ->
                val rel = if (prefix.isEmpty()) file.name else "$prefix/${file.name}"
                if (file.isDirectory) {
                    FileTreeNode(
                        relativePath = rel,
                        name = file.name,
                        isDirectory = true,
                        depth = depth,
                        language = CodeLanguage.PLAIN,
                        children = buildLevel(file, rel, depth + 1)
                    )
                } else {
                    FileTreeNode(
                        relativePath = rel,
                        name = file.name,
                        isDirectory = false,
                        depth = depth,
                        language = CodeLanguage.fromFileName(file.name)
                    )
                }
            }
        }
        return buildLevel(rootDir, "", 0)
    }

    /**
     * Returns all non-ignored file relative paths inside [rootDir] for fast multi-file path resolution.
     */
    fun listAllRelativeFilePaths(rootDir: File): List<String> {
        val out = ArrayList<String>()
        fun collect(nodes: List<FileTreeNode>) {
            for (n in nodes) {
                if (n.isDirectory) collect(n.children) else out.add(n.relativePath)
            }
        }
        collect(scanFileTree(rootDir))
        return out
    }

    /**
     * Reads a workspace file as UTF-8 and normalizes with NFC while preserving ZWJ/ZWNJ.
     */
    fun readFileUtf8(rootDir: File, relativePath: String): String {
        val target = validateZipEntryDestination(rootDir, relativePath)
        val raw = target.readText(StandardCharsets.UTF_8)
        return PatchEngine.normalize(raw)
    }

    /**
     * Atomically writes UTF-8 content to a workspace file using a `.pf.tmp` sibling file + rename.
     */
    fun writeFileAtomic(rootDir: File, relativePath: String, content: String) {
        val target = validateZipEntryDestination(rootDir, relativePath)
        target.parentFile?.mkdirs()
        val normalized = PatchEngine.normalize(content)
        val tmpFile = File(target.parentFile, "${target.name}.pf.tmp")
        FileOutputStream(tmpFile).use { fos ->
            fos.write(normalized.toByteArray(StandardCharsets.UTF_8))
            fos.fd.sync()
        }
        if (!tmpFile.renameTo(target)) {
            // Fallback for cross-FS edge cases
            tmpFile.copyTo(target, overwrite = true)
            tmpFile.delete()
        }
    }

    fun createFile(rootDir: File, relativePath: String, initialContent: String = ""): Boolean {
        val target = validateZipEntryDestination(rootDir, relativePath)
        if (target.exists()) return false
        writeFileAtomic(rootDir, relativePath, initialContent)
        return true
    }

    fun createFolder(rootDir: File, relativePath: String): Boolean {
        val target = validateZipEntryDestination(rootDir, relativePath)
        return if (target.exists()) false else target.mkdirs()
    }

    fun renamePath(rootDir: File, oldRelativePath: String, newRelativePath: String): Boolean {
        val src = validateZipEntryDestination(rootDir, oldRelativePath)
        val dst = validateZipEntryDestination(rootDir, newRelativePath)
        if (!src.exists() || dst.exists()) return false
        dst.parentFile?.mkdirs()
        return src.renameTo(dst)
    }

    fun deletePath(rootDir: File, relativePath: String): Boolean {
        val target = validateZipEntryDestination(rootDir, relativePath)
        if (!target.exists()) return false
        return if (target.isDirectory) target.deleteRecursively() else target.delete()
    }

    /**
     * Seeds a starter Android Gradle + Kotlin + C++ NDK workspace on first launch so the IDE
     * and AI Patcher / Release Helper are immediately interactive offline.
     */
    fun ensureStarterWorkspace(workspacesRoot: File): File {
        workspacesRoot.mkdirs()
        val starter = File(workspacesRoot, "starter_android_ndk")
        if (starter.exists() && (starter.listFiles()?.isNotEmpty() == true)) {
            return starter
        }
        starter.mkdirs()

        writeFileAtomic(
            starter,
            "app/build.gradle.kts",
            """
            plugins {
                id("com.android.application")
                id("org.jetbrains.kotlin.android")
            }

            android {
                namespace = "com.demo.starter"
                compileSdk = 36

                defaultConfig {
                    applicationId = "com.demo.starter"
                    minSdk = 26
                    targetSdk = 36
                    versionCode = 1
                    versionName = "1.0.0"
                }

                buildTypes {
                    release {
                        isMinifyEnabled = true
                    }
                }
            }
            """.trimIndent() + "\n"
        )

        writeFileAtomic(
            starter,
            "app/src/main/java/com/demo/starter/MainActivity.kt",
            """
            package com.demo.starter

            import android.os.Bundle
            import androidx.activity.ComponentActivity
            import androidx.activity.compose.setContent
            import androidx.compose.material3.Text
            import androidx.compose.runtime.Composable

            class MainActivity : ComponentActivity() {
                override fun onCreate(savedInstanceState: Bundle?) {
                    super.onCreate(savedInstanceState)
                    setContent {
                        WelcomeBanner(title = "ନମସ୍କାର PatchForge — ଜ୍ଞାନ\u200Dବିଜ୍ଞାନ")
                    }
                }
            }

            @Composable
            fun WelcomeBanner(title: String) {
                Text(text = title)
            }
            """.trimIndent() + "\n"
        )

        writeFileAtomic(
            starter,
            "app/src/main/cpp/native_math.cpp",
            """
            #include <cstdint>

            namespace demo {

            int64_t computeChecksum(const int32_t* data, int32_t count) {
                int64_t sum = 0;
                for (int32_t i = 0; i < count; ++i) {
                    sum += static_cast<int64_t>(data[i]) * (i + 1);
                }
                return sum;
            }

            } // namespace demo
            """.trimIndent() + "\n"
        )

        writeFileAtomic(
            starter,
            "app/src/main/res/values/strings.xml",
            """
            <resources>
                <string name="app_name">Starter NDK App</string>
                <string name="odia_greeting">ଓଡ଼ିଆ ୟୁନିକୋଡ୍ ସୁରକ୍ଷିତ ଅଛି</string>
            </resources>
            """.trimIndent() + "\n"
        )

        return starter
    }

    private fun computeRelativeToTarget(rootDir: File, currentDir: File, childName: String): String {
        val rootPath = rootDir.canonicalPath
        val curPath = currentDir.canonicalPath
        val relParent = if (curPath == rootPath) {
            ""
        } else {
            curPath.removePrefix(rootPath).trimStart(File.separatorChar).replace(File.separatorChar, '/')
        }
        return if (relParent.isEmpty()) childName else "$relParent/$childName"
    }

    private fun copyDirectoryRecursive(src: File, dst: File) {
        if (!dst.exists()) dst.mkdirs()
        val files = src.listFiles() ?: return
        for (f in files) {
            val outFile = File(dst, f.name)
            if (f.isDirectory) {
                copyDirectoryRecursive(f, outFile)
            } else {
                f.copyTo(outFile, overwrite = true)
            }
        }
    }
}
