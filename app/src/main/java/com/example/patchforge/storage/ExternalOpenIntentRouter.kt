package com.example.patchforge.storage

import android.content.Intent
import android.net.Uri
import android.os.Build
import java.io.File

enum class ExternalOpenKind {
    ZIP_ARCHIVE,
    TEXT_OR_CODE_FILE,
    UNSUPPORTED_BINARY
}

/**
 * Classifies and sanitizes incoming files opened via `Open with -> CodeForge IDE`
 * (`ACTION_VIEW` / `ACTION_EDIT`) or `Share -> CodeForge IDE` (`ACTION_SEND`).
 */
object ExternalOpenIntentRouter {

    const val MAX_OPEN_TEXT_FILE_BYTES: Long = 5L * 1024L * 1024L // 5 MB

    private val ZIP_MIME_TYPES: Set<String> = setOf(
        "application/zip",
        "application/x-zip-compressed",
        "application/x-zip",
        "multipart/x-zip"
    )

    private val TEXT_MIME_TYPES: Set<String> = setOf(
        "application/json",
        "application/xml",
        "application/javascript",
        "application/x-javascript",
        "application/ecmascript",
        "application/x-sh",
        "application/x-yaml",
        "application/yaml",
        "application/toml",
        "application/sql",
        "application/xhtml+xml"
    )

    private val EXCLUDED_ARCHIVE_EXTENSIONS: Set<String> = setOf(
        "apk", "aab", "jar", "aar", "war", "ear",
        "docx", "xlsx", "pptx", "odt", "ods", "odp", "epub", "cbz"
    )

    private val BINARY_EXTENSIONS: Set<String> = setOf(
        "png", "jpg", "jpeg", "webp", "gif", "bmp", "ico",
        "mp4", "mkv", "avi", "mov", "webm", "3gp",
        "mp3", "wav", "ogg", "flac", "m4a", "aac",
        "pdf", "so", "dex", "class", "o", "a", "exe", "dll", "bin",
        "db", "sqlite", "ttf", "otf", "woff", "woff2", "jks", "keystore", "p12"
    )

    private val TEXT_OR_CODE_EXTENSIONS: Set<String> = setOf(
        "kt", "kts", "java", "xml", "gradle", "json", "html", "htm", "css", "scss", "sass", "less",
        "js", "mjs", "cjs", "ts", "tsx", "jsx", "py", "pyi", "c", "cc", "cpp", "cxx", "h", "hh",
        "hpp", "hxx", "rs", "go", "dart", "swift", "rb", "php", "sh", "bash", "zsh", "fish",
        "bat", "cmd", "ps1", "yaml", "yml", "toml", "ini", "cfg", "conf", "properties", "pro",
        "sql", "md", "markdown", "txt", "log", "csv", "tsv", "svg", "cmake", "mk", "env",
        "gitignore", "editorconfig", "dockerfile", "makefile", "vue", "svelte", "astro",
        "lua", "r", "pl", "scala", "groovy", "clj", "ex", "exs", "erl", "hs", "elm",
        "zig", "nim", "proto", "graphql", "gql", "tf", "hcl"
    )

    private val KNOWN_EXTENSIONLESS_TEXT_FILES: Set<String> = setOf(
        "dockerfile", "makefile", "cmakelists.txt", "gradlew", "license", "readme",
        ".gitignore", ".env", ".editorconfig", ".gitattributes"
    )

    fun classifyIncomingFile(
        displayName: String?,
        mimeType: String?,
        headerBytes: ByteArray
    ): ExternalOpenKind {
        val cleanName = displayName?.trim()?.lowercase().orEmpty()
        val ext = cleanName.substringAfterLast('.', "").takeIf { cleanName.contains('.') }.orEmpty()
        val normMime = mimeType?.substringBefore(';')?.trim()?.lowercase().orEmpty()

        if (ext in EXCLUDED_ARCHIVE_EXTENSIONS || ext in BINARY_EXTENSIONS) {
            return ExternalOpenKind.UNSUPPORTED_BINARY
        }

        val hasZipMagic = hasZipMagicHeader(headerBytes)
        if (hasZipMagic || ext == "zip" || normMime in ZIP_MIME_TYPES) {
            return ExternalOpenKind.ZIP_ARCHIVE
        }

        if (headerBytes.any { it == 0.toByte() }) {
            return ExternalOpenKind.UNSUPPORTED_BINARY
        }

        if (ext in TEXT_OR_CODE_EXTENSIONS ||
            cleanName in KNOWN_EXTENSIONLESS_TEXT_FILES ||
            normMime.startsWith("text/") ||
            normMime in TEXT_MIME_TYPES
        ) {
            return ExternalOpenKind.TEXT_OR_CODE_FILE
        }

        // Fallback for `application/octet-stream` code files with clean printable header bytes
        if ((normMime.isBlank() || normMime == "application/octet-stream") &&
            headerBytes.isNotEmpty() &&
            looksLikeUtf8Text(headerBytes)
        ) {
            return ExternalOpenKind.TEXT_OR_CODE_FILE
        }

        return ExternalOpenKind.UNSUPPORTED_BINARY
    }

    fun hasZipMagicHeader(bytes: ByteArray): Boolean {
        if (bytes.size < 4) return false
        val b0 = bytes[0].toInt() and 0xFF
        val b1 = bytes[1].toInt() and 0xFF
        val b2 = bytes[2].toInt() and 0xFF
        val b3 = bytes[3].toInt() and 0xFF
        if (b0 != 0x50 || b1 != 0x4B) return false // "PK"
        return (b2 == 0x03 && b3 == 0x04) || // Local file header
            (b2 == 0x05 && b3 == 0x06) ||    // Empty archive EOCD
            (b2 == 0x07 && b3 == 0x08)       // Spanned archive
    }

    private fun looksLikeUtf8Text(bytes: ByteArray): Boolean {
        val sampleSize = bytes.size.coerceAtMost(512)
        var controlCount = 0
        for (i in 0 until sampleSize) {
            val v = bytes[i].toInt() and 0xFF
            if (v == 0) return false
            if (v < 0x20 && v != 0x09 && v != 0x0A && v != 0x0D) {
                controlCount++
            }
        }
        return controlCount == 0
    }

    fun sanitizeIncomingFileName(
        rawName: String?,
        fallbackName: String = "opened_file.txt"
    ): String {
        val stripped = rawName.orEmpty()
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .replace(Regex("""[:*?"<>|\u0000-\u001F]"""), "_")
            .trim('.', ' ')
        val candidate = if (stripped.isBlank() || stripped == "." || stripped == "..") {
            fallbackName
        } else {
            stripped
        }
        if (candidate.length <= 120) return candidate
        val dot = candidate.lastIndexOf('.')
        return if (dot > 0 && candidate.length - dot <= 16) {
            val ext = candidate.substring(dot)
            candidate.substring(0, (120 - ext.length).coerceAtLeast(1)) + ext
        } else {
            candidate.take(120)
        }
    }

    fun resolveNonCollidingFileName(targetDir: File, desiredName: String): String {
        val safe = sanitizeIncomingFileName(desiredName)
        if (!File(targetDir, safe).exists()) return safe
        val dot = safe.lastIndexOf('.')
        val base = if (dot > 0) safe.substring(0, dot) else safe
        val ext = if (dot > 0) safe.substring(dot) else ""
        var counter = 1
        while (counter < 1000) {
            val attempt = "${base}_$counter$ext"
            if (!File(targetDir, attempt).exists()) return attempt
            counter++
        }
        return "${base}_${System.currentTimeMillis()}$ext"
    }

    fun extractIncomingUri(intent: Intent?): Uri? {
        if (intent == null) return null
        return when (intent.action) {
            Intent.ACTION_VIEW, Intent.ACTION_EDIT -> intent.data
            Intent.ACTION_SEND -> {
                val streamUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                streamUri ?: intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
            }
            else -> null
        }
    }
}
