package com.example.patchforge.remote

import com.example.patchforge.plugin.github.SecureTokenStore
import com.jcraft.jsch.ChannelSftp
import com.jcraft.jsch.JSch
import com.jcraft.jsch.Session
import com.jcraft.jsch.SftpATTRS
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.apache.commons.net.ftp.FTP
import org.apache.commons.net.ftp.FTPClient
import org.apache.commons.net.ftp.FTPReply
import org.apache.commons.net.ftp.FTPSClient
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.util.Vector

/**
 * In-memory ephemeral credentials loaded on demand from hardware-backed AES-256-GCM [SecureTokenStore].
 */
data class RemoteCredentials(
    val password: String? = null,
    val privateKeyPem: String? = null,
    val passphrase: String? = null
) {
    fun secretsForScrubbing(): List<String> =
        listOfNotNull(
            password?.takeIf { it.length >= 3 },
            privateKeyPem?.takeIf { it.length >= 8 },
            passphrase?.takeIf { it.length >= 3 }
        )
}

/**
 * Stores non-sensitive server profile metadata in DataStore JSON and delegates ALL passwords,
 * SSH private keys, and passphrases exclusively to AES-256-GCM [SecureTokenStore].
 */
class RemoteServerProfileStore(
    private val secureTokenStore: SecureTokenStore
) {
    suspend fun loadProfiles(): List<RemoteServerProfile> = withContext(Dispatchers.IO) {
        val parsed = RemoteServerValidation.parseProfilesMetadata(secureTokenStore.readRemoteProfilesJson())
        parsed.map { p ->
            val hasSecret = if (p.usePrivateKey) {
                secureTokenStore.hasEncryptedSecret(p.privateKeySecretId)
            } else {
                secureTokenStore.hasEncryptedSecret(p.passwordSecretId)
            }
            p.copy(hasSavedSecret = hasSecret)
        }
    }

    suspend fun saveProfile(
        profile: RemoteServerProfile,
        password: String? = null,
        privateKeyPem: String? = null,
        passphrase: String? = null
    ): List<RemoteServerProfile> = withContext(Dispatchers.IO) {
        val current = RemoteServerValidation.parseProfilesMetadata(secureTokenStore.readRemoteProfilesJson())
            .toMutableList()
        val cleanProfile = profile.copy(
            name = profile.name.trim(),
            host = profile.host.trim(),
            username = profile.username.trim(),
            remoteRootPath = RemoteServerValidation.normalizeRemotePath(profile.remoteRootPath),
            hasSavedSecret = false
        )
        val idx = current.indexOfFirst { it.id == cleanProfile.id }
        if (idx >= 0) current[idx] = cleanProfile else current.add(cleanProfile)

        if (!password.isNullOrEmpty()) {
            secureTokenStore.saveEncryptedSecret(cleanProfile.passwordSecretId, password)
        }
        if (!privateKeyPem.isNullOrBlank()) {
            secureTokenStore.saveEncryptedSecret(cleanProfile.privateKeySecretId, privateKeyPem.trim())
        }
        if (!passphrase.isNullOrEmpty()) {
            secureTokenStore.saveEncryptedSecret(cleanProfile.passphraseSecretId, passphrase)
        }

        secureTokenStore.saveRemoteProfilesJson(RemoteServerValidation.serializeProfilesMetadata(current))
        loadProfiles()
    }

    suspend fun deleteProfile(profileId: String): List<RemoteServerProfile> = withContext(Dispatchers.IO) {
        val current = RemoteServerValidation.parseProfilesMetadata(secureTokenStore.readRemoteProfilesJson())
        val target = current.firstOrNull { it.id == profileId }
        if (target != null) {
            secureTokenStore.deleteEncryptedSecret(target.passwordSecretId)
            secureTokenStore.deleteEncryptedSecret(target.privateKeySecretId)
            secureTokenStore.deleteEncryptedSecret(target.passphraseSecretId)
        }
        val remaining = current.filterNot { it.id == profileId }
        secureTokenStore.saveRemoteProfilesJson(RemoteServerValidation.serializeProfilesMetadata(remaining))
        loadProfiles()
    }

    suspend fun readCredentials(profile: RemoteServerProfile): RemoteCredentials = withContext(Dispatchers.IO) {
        RemoteCredentials(
            password = secureTokenStore.readEncryptedSecret(profile.passwordSecretId),
            privateKeyPem = secureTokenStore.readEncryptedSecret(profile.privateKeySecretId),
            passphrase = secureTokenStore.readEncryptedSecret(profile.passphraseSecretId)
        )
    }
}

/**
 * Native Kotlin FTP / FTPS (`commons-net`) & SFTP (`mwiede/jsch`) client.
 * - Enforces strict connect & socket timeouts so mobile networks never hang the UI.
 * - Preserves raw UTF-8 bytes cleanly (100% Odia NFC + ZWJ `\u200D` / ZWNJ `\u200C` safe).
 * - Scrubs all passwords, passphrases, and SSH private keys from every returned error message.
 */
class RemoteServerClient {

    companion object {
        private const val CONNECT_TIMEOUT_MS = 12_000
        private const val SOCKET_TIMEOUT_MS = 15_000
        private const val MAX_EDITOR_FILE_BYTES = 4 * 1024 * 1024 // 4 MB safety cap
    }

    suspend fun listDirectory(
        profile: RemoteServerProfile,
        credentials: RemoteCredentials,
        remotePath: String
    ): Result<List<RemoteFileEntry>> = withContext(Dispatchers.IO) {
        val normPath = RemoteServerValidation.normalizeRemotePath(remotePath)
        runScrubbed(credentials) {
            when (profile.protocol) {
                RemoteProtocol.SFTP -> withSftp(profile, credentials) { sftp ->
                    @Suppress("UNCHECKED_CAST")
                    val rawList = sftp.ls(normPath) as Vector<ChannelSftp.LsEntry>
                    rawList
                        .asSequence()
                        .filter { it.filename != "." && it.filename != ".." }
                        .map { entry ->
                            val attrs: SftpATTRS? = entry.attrs
                            RemoteFileEntry(
                                name = entry.filename,
                                fullPath = RemoteServerValidation.resolveChildPath(normPath, entry.filename),
                                isDirectory = attrs?.isDir == true,
                                sizeBytes = attrs?.size ?: 0L,
                                modifiedEpochMs = (attrs?.mTime?.toLong() ?: 0L) * 1000L
                            )
                        }
                        .sortedWith(compareByDescending<RemoteFileEntry> { it.isDirectory }.thenBy { it.name.lowercase() })
                        .toList()
                }

                RemoteProtocol.FTP, RemoteProtocol.FTPS -> withFtp(profile, credentials) { ftp ->
                    val files = ftp.listFiles(normPath) ?: emptyArray()
                    files
                        .asSequence()
                        .filterNotNull()
                        .filter { it.name != "." && it.name != ".." && it.name.isNotBlank() }
                        .map { f ->
                            RemoteFileEntry(
                                name = f.name,
                                fullPath = RemoteServerValidation.resolveChildPath(normPath, f.name),
                                isDirectory = f.isDirectory,
                                sizeBytes = f.size.coerceAtLeast(0L),
                                modifiedEpochMs = f.timestamp?.timeInMillis ?: 0L
                            )
                        }
                        .sortedWith(compareByDescending<RemoteFileEntry> { it.isDirectory }.thenBy { it.name.lowercase() })
                        .toList()
                }
            }
        }
    }

    suspend fun readTextFileUtf8(
        profile: RemoteServerProfile,
        credentials: RemoteCredentials,
        remotePath: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val normPath = RemoteServerValidation.normalizeRemotePath(remotePath)
        runScrubbed(credentials) {
            val bytes = when (profile.protocol) {
                RemoteProtocol.SFTP -> withSftp(profile, credentials) { sftp ->
                    val attrs = runCatching { sftp.stat(normPath) }.getOrNull()
                    if (attrs != null && attrs.size > MAX_EDITOR_FILE_BYTES) {
                        throw IOException("File exceeds 4 MB editor limit (${attrs.size / (1024 * 1024)} MB).")
                    }
                    val bos = ByteArrayOutputStream()
                    sftp.get(normPath).use { inp ->
                        val buf = ByteArray(16 * 1024)
                        var total = 0
                        while (true) {
                            val n = inp.read(buf)
                            if (n <= 0) break
                            total += n
                            if (total > MAX_EDITOR_FILE_BYTES) {
                                throw IOException("File exceeds 4 MB editor limit.")
                            }
                            bos.write(buf, 0, n)
                        }
                    }
                    bos.toByteArray()
                }

                RemoteProtocol.FTP, RemoteProtocol.FTPS -> withFtp(profile, credentials) { ftp ->
                    val bos = ByteArrayOutputStream()
                    val inp = ftp.retrieveFileStream(normPath)
                        ?: throw IOException("Unable to read '$normPath' (FTP ${ftp.replyCode}: ${ftp.replyString.trim()})")
                    inp.use { stream ->
                        val buf = ByteArray(16 * 1024)
                        var total = 0
                        while (true) {
                            val n = stream.read(buf)
                            if (n <= 0) break
                            total += n
                            if (total > MAX_EDITOR_FILE_BYTES) {
                                throw IOException("File exceeds 4 MB editor limit.")
                            }
                            bos.write(buf, 0, n)
                        }
                    }
                    if (!ftp.completePendingCommand()) {
                        throw IOException("FTP transfer incomplete (${ftp.replyString.trim()}).")
                    }
                    bos.toByteArray()
                }
            }
            // Reject obvious binary payloads so Sora Editor never corrupts compiled files
            val sampleLen = minOf(bytes.size, 4096)
            for (i in 0 until sampleLen) {
                if (bytes[i].toInt() == 0) {
                    throw IOException("'$normPath' appears to be a binary file and cannot be opened in the text editor.")
                }
            }
            String(bytes, StandardCharsets.UTF_8)
        }
    }

    suspend fun writeTextFileUtf8(
        profile: RemoteServerProfile,
        credentials: RemoteCredentials,
        remotePath: String,
        content: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val normPath = RemoteServerValidation.normalizeRemotePath(remotePath)
        val payload = content.toByteArray(StandardCharsets.UTF_8)
        runScrubbed(credentials) {
            when (profile.protocol) {
                RemoteProtocol.SFTP -> withSftp(profile, credentials) { sftp ->
                    ByteArrayInputStream(payload).use { inp ->
                        sftp.put(inp, normPath, ChannelSftp.OVERWRITE)
                    }
                }

                RemoteProtocol.FTP, RemoteProtocol.FTPS -> withFtp(profile, credentials) { ftp ->
                    val ok = ByteArrayInputStream(payload).use { inp ->
                        ftp.storeFile(normPath, inp)
                    }
                    if (!ok) {
                        throw IOException("Failed to write '$normPath' (FTP ${ftp.replyCode}: ${ftp.replyString.trim()})")
                    }
                }
            }
        }
    }

    suspend fun uploadLocalFile(
        profile: RemoteServerProfile,
        credentials: RemoteCredentials,
        remoteDir: String,
        localFile: File
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!localFile.exists() || !localFile.isFile) {
            return@withContext Result.failure(IOException("Local file '${localFile.name}' does not exist."))
        }
        val targetPath = RemoteServerValidation.resolveChildPath(remoteDir, localFile.name)
        runScrubbed(credentials) {
            when (profile.protocol) {
                RemoteProtocol.SFTP -> withSftp(profile, credentials) { sftp ->
                    FileInputStream(localFile).use { fis ->
                        sftp.put(fis, targetPath, ChannelSftp.OVERWRITE)
                    }
                }

                RemoteProtocol.FTP, RemoteProtocol.FTPS -> withFtp(profile, credentials) { ftp ->
                    val ok = FileInputStream(localFile).use { fis ->
                        ftp.storeFile(targetPath, fis)
                    }
                    if (!ok) {
                        throw IOException("Upload failed for '${localFile.name}' (FTP ${ftp.replyCode}: ${ftp.replyString.trim()})")
                    }
                }
            }
            targetPath
        }
    }

    suspend fun createDirectory(
        profile: RemoteServerProfile,
        credentials: RemoteCredentials,
        parentDir: String,
        folderName: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanName = folderName.trim().replace('/', '_').replace('\\', '_')
        if (cleanName.isEmpty() || cleanName == "." || cleanName == "..") {
            return@withContext Result.failure(IllegalArgumentException("Invalid folder name."))
        }
        val targetPath = RemoteServerValidation.resolveChildPath(parentDir, cleanName)
        runScrubbed(credentials) {
            when (profile.protocol) {
                RemoteProtocol.SFTP -> withSftp(profile, credentials) { sftp ->
                    sftp.mkdir(targetPath)
                }

                RemoteProtocol.FTP, RemoteProtocol.FTPS -> withFtp(profile, credentials) { ftp ->
                    if (!ftp.makeDirectory(targetPath)) {
                        throw IOException("Could not create folder '$cleanName' (FTP ${ftp.replyCode}: ${ftp.replyString.trim()})")
                    }
                }
            }
            targetPath
        }
    }

    suspend fun deleteEntry(
        profile: RemoteServerProfile,
        credentials: RemoteCredentials,
        entry: RemoteFileEntry
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val normPath = RemoteServerValidation.normalizeRemotePath(entry.fullPath)
        if (normPath == "/") {
            return@withContext Result.failure(SecurityException("Refusing to delete server root '/'."))
        }
        runScrubbed(credentials) {
            when (profile.protocol) {
                RemoteProtocol.SFTP -> withSftp(profile, credentials) { sftp ->
                    if (entry.isDirectory) sftp.rmdir(normPath) else sftp.rm(normPath)
                }

                RemoteProtocol.FTP, RemoteProtocol.FTPS -> withFtp(profile, credentials) { ftp ->
                    val ok = if (entry.isDirectory) ftp.removeDirectory(normPath) else ftp.deleteFile(normPath)
                    if (!ok) {
                        throw IOException(
                            "Delete failed for '${entry.name}' (folder must be empty; FTP ${ftp.replyCode}: ${ftp.replyString.trim()})"
                        )
                    }
                }
            }
        }
    }

    private fun <T> withSftp(
        profile: RemoteServerProfile,
        credentials: RemoteCredentials,
        block: (ChannelSftp) -> T
    ): T {
        val jsch = JSch()
        if (profile.usePrivateKey) {
            val pem = credentials.privateKeyPem?.trim().orEmpty()
            if (pem.isEmpty()) {
                throw IOException("No SSH private key saved for '${profile.name}'. Edit server profile to add one.")
            }
            val keyBytes = pem.toByteArray(StandardCharsets.UTF_8)
            val passBytes = credentials.passphrase?.takeIf { it.isNotEmpty() }?.toByteArray(StandardCharsets.UTF_8)
            jsch.addIdentity("codeforge_${profile.id}", keyBytes, null, passBytes)
        }

        var session: Session? = null
        var channel: ChannelSftp? = null
        try {
            session = jsch.getSession(profile.username, profile.host, profile.port).apply {
                if (!profile.usePrivateKey) {
                    setPassword(credentials.password.orEmpty())
                }
                // Mobile IDE pragmatic host-key acceptance (avoids interactive tty prompt hang)
                setConfig("StrictHostKeyChecking", "no")
                setConfig("PreferredAuthentications", if (profile.usePrivateKey) "publickey,keyboard-interactive,password" else "password,keyboard-interactive,publickey")
                timeout = SOCKET_TIMEOUT_MS
            }
            session.connect(CONNECT_TIMEOUT_MS)
            val rawChannel = session.openChannel("sftp")
            rawChannel.connect(CONNECT_TIMEOUT_MS)
            channel = rawChannel as ChannelSftp
            runCatching { channel.setFilenameEncoding(StandardCharsets.UTF_8) }
            return block(channel)
        } finally {
            runCatching { channel?.disconnect() }
            runCatching { session?.disconnect() }
        }
    }

    private fun <T> withFtp(
        profile: RemoteServerProfile,
        credentials: RemoteCredentials,
        block: (FTPClient) -> T
    ): T {
        val client: FTPClient = if (profile.protocol == RemoteProtocol.FTPS) {
            FTPSClient("TLS", false)
        } else {
            FTPClient()
        }
        client.connectTimeout = CONNECT_TIMEOUT_MS
        client.defaultTimeout = SOCKET_TIMEOUT_MS
        client.controlEncoding = "UTF-8"

        try {
            client.connect(profile.host, profile.port)
            client.soTimeout = SOCKET_TIMEOUT_MS
            if (!FTPReply.isPositiveCompletion(client.replyCode)) {
                throw IOException("Server refused connection (FTP ${client.replyCode}).")
            }
            if (client is FTPSClient) {
                client.execPBSZ(0)
                client.execPROT("P")
            }
            val loggedIn = client.login(profile.username, credentials.password.orEmpty())
            if (!loggedIn) {
                throw IOException("Authentication failed for user '${profile.username}' (FTP ${client.replyCode}).")
            }
            client.enterLocalPassiveMode()
            client.setFileType(FTP.BINARY_FILE_TYPE)
            return block(client)
        } finally {
            runCatching {
                if (client.isConnected) {
                    client.logout()
                    client.disconnect()
                }
            }
        }
    }

    private inline fun <T> runScrubbed(
        credentials: RemoteCredentials,
        block: () -> T
    ): Result<T> = try {
        Result.success(block())
    } catch (t: Throwable) {
        val cleanMsg = RemoteServerValidation.scrubRemoteError(
            message = t.message ?: t.javaClass.simpleName,
            secretsToMask = credentials.secretsForScrubbing()
        )
        Result.failure(IOException(cleanMsg))
    }
}
