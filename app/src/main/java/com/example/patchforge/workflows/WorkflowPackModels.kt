package com.example.patchforge.workflows

import androidx.compose.runtime.Immutable

enum class WorkflowBuildFormat(val id: String, val label: String) {
    AAB("aab", ".aab (Play Store)"),
    APK("apk", ".apk (Installable)"),
    BOTH("both", ".aab + .apk");

    companion object {
        fun fromIdStrict(raw: String?): WorkflowBuildFormat? {
            return entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) }
        }
    }
}

@Immutable
data class WorkflowPackManifest(
    val id: String,
    val name: String,
    val version: String,
    val description: String,
    val author: String,
    val buildFormat: WorkflowBuildFormat,
    val workflowPath: String,
    val snippetsPath: String? = null
) {
    fun toJsonString(): String = buildString {
        appendLine("{")
        appendLine("  \"id\": \"${escapeJson(id)}\",")
        appendLine("  \"name\": \"${escapeJson(name)}\",")
        appendLine("  \"version\": \"${escapeJson(version)}\",")
        appendLine("  \"description\": \"${escapeJson(description)}\",")
        appendLine("  \"author\": \"${escapeJson(author)}\",")
        appendLine("  \"buildFormat\": \"${buildFormat.id}\",")
        appendLine("  \"workflowPath\": \"${escapeJson(workflowPath)}\"${if (snippetsPath != null) "," else ""}")
        if (snippetsPath != null) {
            appendLine("  \"snippetsPath\": \"${escapeJson(snippetsPath)}\"")
        }
        append("}")
    }

    companion object {
        private val VALID_ID_REGEX = Regex("""^[A-Za-z0-9._-]{1,64}$""")

        fun parseAndValidate(jsonText: String): Result<WorkflowPackManifest> {
            val trimmed = jsonText.trim()
            if (!trimmed.startsWith("{") || !trimmed.endsWith("}")) {
                return Result.failure(IllegalArgumentException("manifest.json must be a valid JSON object"))
            }

            val id = extractJsonString(trimmed, "id")?.trim().orEmpty()
            if (!VALID_ID_REGEX.matches(id)) {
                return Result.failure(
                    IllegalArgumentException("manifest.json 'id' is missing or invalid (allowed: A-Z, 0-9, ., _, -)")
                )
            }

            val name = extractJsonString(trimmed, "name")?.trim().orEmpty()
            if (name.isBlank()) {
                return Result.failure(IllegalArgumentException("manifest.json 'name' is required"))
            }

            val version = extractJsonString(trimmed, "version")?.trim().orEmpty()
            if (version.isBlank()) {
                return Result.failure(IllegalArgumentException("manifest.json 'version' is required"))
            }

            val description = extractJsonString(trimmed, "description")?.trim().orEmpty()
            val author = extractJsonString(trimmed, "author")?.trim().orEmpty().ifBlank { "Community" }

            val rawFormat = extractJsonString(trimmed, "buildFormat")
            val format = WorkflowBuildFormat.fromIdStrict(rawFormat)
                ?: return Result.failure(
                    IllegalArgumentException("manifest.json 'buildFormat' must be 'aab', 'apk', or 'both'")
                )

            val workflowPath = extractJsonString(trimmed, "workflowPath")?.trim()
                ?.replace('\\', '/')?.trimStart('/').orEmpty()
            if (workflowPath.isBlank() || workflowPath.contains("..") ||
                !(workflowPath.endsWith(".yml", ignoreCase = true) || workflowPath.endsWith(".yaml", ignoreCase = true))
            ) {
                return Result.failure(
                    IllegalArgumentException("manifest.json 'workflowPath' must point to a safe relative .yml/.yaml file")
                )
            }

            val snippetsPath = extractJsonString(trimmed, "snippetsPath")?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?.replace('\\', '/')?.trimStart('/')
            if (snippetsPath != null && snippetsPath.contains("..")) {
                return Result.failure(
                    IllegalArgumentException("manifest.json 'snippetsPath' contains invalid path traversal")
                )
            }

            return Result.success(
                WorkflowPackManifest(
                    id = id,
                    name = name,
                    version = version,
                    description = description,
                    author = author,
                    buildFormat = format,
                    workflowPath = workflowPath,
                    snippetsPath = snippetsPath
                )
            )
        }

        internal fun escapeJson(value: String): String = value
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")

        internal fun unescapeJson(value: String): String = value
            .replace("\\n", "\n")
            .replace("\\r", "\r")
            .replace("\\\"", "\"")
            .replace("\\\\", "\\")

        internal fun extractJsonString(json: String, key: String): String? {
            val regex = Regex(""""${Regex.escape(key)}"\s*:\s*"((?:\\.|[^"\\])*)"""")
            return regex.find(json)?.groupValues?.getOrNull(1)?.let(::unescapeJson)
        }

        internal fun extractJsonBoolean(json: String, key: String, default: Boolean): Boolean {
            val regex = Regex(""""${Regex.escape(key)}"\s*:\s*(true|false)""")
            return regex.find(json)?.groupValues?.getOrNull(1)?.toBooleanStrictOrNull() ?: default
        }

        internal fun extractJsonLong(json: String, key: String, default: Long): Long {
            val regex = Regex(""""${Regex.escape(key)}"\s*:\s*(-?\d+)""")
            return regex.find(json)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: default
        }
    }
}

@Immutable
data class InstalledWorkflowPack(
    val manifest: WorkflowPackManifest,
    val installDirPath: String,
    val enabled: Boolean,
    val sourceLabel: String,
    val sha256Hex: String,
    val installedAtEpochMs: Long,
    val relativeFiles: List<String>
)
