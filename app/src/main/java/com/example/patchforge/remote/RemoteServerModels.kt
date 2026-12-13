package com.example.patchforge.remote

import androidx.compose.runtime.Immutable
import com.example.patchforge.extplugins.ExternalPluginJsonHelpers
import com.example.patchforge.extplugins.SimpleJsonValue
import com.example.patchforge.guide.ErrorDiagnosticsFormatter

enum class RemoteProtocol(val wireName: String, val label: String, val defaultPort: Int) {
    SFTP("sftp", "SFTP", 22),
    FTPS("ftps", "FTPS", 21),
    FTP("ftp", "FTP", 21);

    companion object {
        fun fromWire(raw: String?): RemoteProtocol =
            entries.firstOrNull { it.wireName.equals(raw?.trim(), ignoreCase = true) } ?: SFTP
    }
}

/**
 * Non-sensitive remote server profile metadata.
 * Passwords, SSH private keys, and passphrases are NEVER held inside this persisted model;
 * they live exclusively inside hardware-backed AES-256-GCM `SecureTokenStore`.
 */
@Immutable
data class RemoteServerProfile(
    val id: String,
    val name: String,
    val protocol: RemoteProtocol,
    val host: String,
    val port: Int = protocol.defaultPort,
    val username: String,
    val remoteRootPath: String = "/",
    val usePrivateKey: Boolean = false,
    val hasSavedSecret: Boolean = false
) {
    val passwordSecretId: String get() = "remote_${id}_password"
    val privateKeySecretId: String get() = "remote_${id}_privkey"
    val passphraseSecretId: String get() = "remote_${id}_passphrase"
}

@Immutable
data class RemoteFileEntry(
    val name: String,
    val fullPath: String,
    val isDirectory: Boolean,
    val sizeBytes: Long = 0L,
    val modifiedEpochMs: Long = 0L
)

/**
 * Tracks a remote FTP/FTPS/SFTP file opened directly inside Sora Editor.
 */
@Immutable
data class RemoteServerFileOrigin(
    val profileId: String,
    val profileName: String,
    val protocol: RemoteProtocol,
    val host: String,
    val remotePath: String
) {
    val tabBadgeLabel: String
        get() = "${protocol.label} • $host:$remotePath"

    val syntheticTabKey: String
        get() = "${protocol.wireName}://$profileId$remotePath"
}

@Immutable
data class RemoteServerUiState(
    val profiles: List<RemoteServerProfile> = emptyList(),
    val activeProfileId: String? = null,
    val currentRemotePath: String = "/",
    val entries: List<RemoteFileEntry> = emptyList(),
    val isLoading: Boolean = false,
    val isSavingRemoteFile: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null
) {
    val activeProfile: RemoteServerProfile?
        get() = profiles.firstOrNull { it.id == activeProfileId }
}

/**
 * Pure-JVM validator, path normalizer, JSON serializer, and secret-scrubber for Stage 14 FTP/FTPS/SFTP.
 */
object RemoteServerValidation {

    private val HOST_REGEX = Regex("""^[A-Za-z0-9.\-:\[\]]{1,253}$""")
    private val ID_REGEX = Regex("""^[a-z0-9][a-z0-9_-]{1,47}$""")

    fun validateProfileInput(
        name: String,
        host: String,
        port: Int,
        username: String,
        remoteRootPath: String
    ): String? {
        if (name.trim().isEmpty()) return "Server display name is required."
        val cleanHost = host.trim()
        if (cleanHost.isEmpty()) return "Host address is required."
        if (cleanHost.any { it == '\r' || it == '\n' || it == '\u0000' || it.isWhitespace() } ||
            !HOST_REGEX.matches(cleanHost)
        ) {
            return "Invalid host name '$cleanHost'. Remove spaces, protocols, or control characters."
        }
        if (port !in 1..65535) return "Port must be between 1 and 65535."
        val cleanUser = username.trim()
        if (cleanUser.isEmpty() || cleanUser.any { it == '\r' || it == '\n' || it == '\u0000' }) {
            return "Valid username is required."
        }
        if (remoteRootPath.contains('\u0000') || remoteRootPath.contains('\r') || remoteRootPath.contains('\n')) {
            return "Remote root path contains invalid control characters."
        }
        return null
    }

    /**
     * Normalizes a POSIX remote server path safely:
     * - Converts backslashes to `/`
     * - Strips control chars (`\r`, `\n`, `\u0000`)
     * - Resolves `.` and `..` segments cleanly so paths never escape `/`
     */
    fun normalizeRemotePath(raw: String): String {
        val cleaned = raw.replace('\\', '/')
            .replace("\r", "")
            .replace("\n", "")
            .replace("\u0000", "")
            .trim()
        if (cleaned.isEmpty() || cleaned == "/") return "/"
        val stack = ArrayDeque<String>()
        for (part in cleaned.split('/')) {
            when (part) {
                "", "." -> Unit
                ".." -> if (stack.isNotEmpty()) stack.removeLast()
                else -> stack.addLast(part)
            }
        }
        return if (stack.isEmpty()) "/" else "/" + stack.joinToString("/")
    }

    fun resolveChildPath(parentDir: String, childName: String): String {
        val cleanChild = childName.replace('\\', '/')
            .replace("\r", "")
            .replace("\n", "")
            .replace("\u0000", "")
            .trim()
            .trimStart('/')
        if (cleanChild.isEmpty() || cleanChild == "." || cleanChild == "..") {
            return normalizeRemotePath(parentDir)
        }
        val base = normalizeRemotePath(parentDir)
        return normalizeRemotePath(if (base == "/") "/$cleanChild" else "$base/$cleanChild")
    }

    fun parentRemotePath(path: String): String {
        val norm = normalizeRemotePath(path)
        if (norm == "/") return "/"
        val idx = norm.lastIndexOf('/')
        return if (idx <= 0) "/" else norm.substring(0, idx)
    }

    fun generateSafeProfileId(name: String, existingIds: Set<String>): String {
        val slug = name.lowercase()
            .replace(Regex("""[^a-z0-9]+"""), "_")
            .trim('_')
            .take(28)
            .ifEmpty { "server" }
        var candidate = slug
        var n = 2
        while (candidate in existingIds || !ID_REGEX.matches(candidate)) {
            candidate = "${slug}_$n"
            n++
        }
        return candidate
    }

    fun scrubRemoteError(message: String?, secretsToMask: List<String> = emptyList()): String {
        val raw = message?.trim().orEmpty().ifEmpty { "Connection failed." }
        return ErrorDiagnosticsFormatter.scrubAllSecrets(raw, secretsToMask)
    }

    /**
     * Serializes ONLY non-sensitive profile metadata to JSON (never passwords or private keys).
     */
    fun serializeProfilesMetadata(profiles: List<RemoteServerProfile>): String {
        val items = profiles.joinToString(",\n") { p ->
            """
                {
                  "id": "${escapeJson(p.id)}",
                  "name": "${escapeJson(p.name)}",
                  "protocol": "${p.protocol.wireName}",
                  "host": "${escapeJson(p.host)}",
                  "port": ${p.port},
                  "username": "${escapeJson(p.username)}",
                  "remoteRootPath": "${escapeJson(normalizeRemotePath(p.remoteRootPath))}",
                  "usePrivateKey": ${p.usePrivateKey}
                }
            """.trimIndent()
        }
        return "[\n$items\n]"
    }

    fun parseProfilesMetadata(rawJson: String?): List<RemoteServerProfile> {
        if (rawJson.isNullOrBlank()) return emptyList()
        val arr = ExternalPluginJsonHelpers.parseValueOrNull(rawJson) as? SimpleJsonValue.Arr
            ?: return emptyList()
        return arr.items.mapNotNull { item ->
            val obj = item as? SimpleJsonValue.Obj ?: return@mapNotNull null
            with(ExternalPluginJsonHelpers) {
                val id = obj.str("id").trim()
                val name = obj.str("name").trim()
                val host = obj.str("host").trim()
                val username = obj.str("username").trim()
                if (id.isEmpty() || host.isEmpty() || username.isEmpty()) return@mapNotNull null
                val proto = RemoteProtocol.fromWire(obj.str("protocol"))
                val port = obj.long("port", proto.defaultPort.toLong()).toInt().coerceIn(1, 65535)
                RemoteServerProfile(
                    id = id,
                    name = name.ifBlank { host },
                    protocol = proto,
                    host = host,
                    port = port,
                    username = username,
                    remoteRootPath = normalizeRemotePath(obj.str("remoteRootPath", "/")),
                    usePrivateKey = obj.bool("usePrivateKey", false),
                    hasSavedSecret = false
                )
            }
        }
    }

    private fun escapeJson(s: String): String = buildString(s.length + 8) {
        for (c in s) {
            when (c) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(c)
            }
        }
    }
}
