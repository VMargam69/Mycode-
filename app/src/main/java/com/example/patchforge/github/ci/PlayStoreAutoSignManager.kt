package com.example.patchforge.github.ci

import com.example.patchforge.github.live.GitHubLiveContentsClient
import com.example.patchforge.github.live.GitHubLiveJson
import com.example.patchforge.github.live.GitHubLiveJson.escape
import com.example.patchforge.github.live.GitHubLiveJson.str
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.math.BigInteger
import java.nio.charset.StandardCharsets
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.SecureRandom
import java.security.Signature
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class SecretUploadItemResult(
    val secretName: String,
    val succeeded: Boolean,
    val httpCode: Int,
    val errorMessage: String? = null
)

data class SecretsUploadSummary(
    val results: List<SecretUploadItemResult>,
    val permissionDenied: Boolean = false,
    val globalError: String? = null
) {
    val allSucceeded: Boolean
        get() = globalError == null && results.isNotEmpty() && results.all { it.succeeded }
}

/**
 * Stage 22 On-Device Play Store Upload Keystore Generator (pure-Kotlin ASN.1 DER X.509 v3 PKCS#12)
 * and GitHub Actions Encrypted Secrets API uploader (using [SodiumSealedBox]).
 *
 * Security Invariants:
 * - Zero new Gradle dependencies / Zero APK bloat.
 * - Keystores are stored ONLY under private `filesDir/signing_keys/<sanitizedProjectId>.p12`,
 *   never inside `filesDir/workspaces/` (impossible to commit to Git or mirror to SAF).
 * - All passwords, tokens, and Base64 keystores are redacted from error messages.
 */
object PlayStoreAutoSignManager {

    const val SECRET_KEYSTORE_BASE64 = "KEYSTORE_BASE64"
    const val SECRET_KEY_ALIAS = "KEY_ALIAS"
    const val SECRET_STORE_PASSWORD = "STORE_PASSWORD"
    const val SECRET_KEY_PASSWORD = "KEY_PASSWORD"
    const val SECRET_PLAY_SERVICE_ACCOUNT = "PLAY_SERVICE_ACCOUNT_JSON"

    private const val STRONG_PASSWORD_CHARS =
        "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789!@#\$%^&*_-+="

    private val secureRandom = SecureRandom()

    fun signingKeyFile(filesDir: File, projectId: String): File {
        val safeId = projectId.trim()
            .replace(Regex("""[^A-Za-z0-9._-]"""), "_")
            .trim('.')
            .ifBlank { "default_project" }
            .take(80)
        return File(File(filesDir, "signing_keys"), "$safeId.p12")
    }

    fun savePrivateKeystore(filesDir: File, projectId: String, pkcs12Bytes: ByteArray): File {
        val target = signingKeyFile(filesDir, projectId)
        target.parentFile?.mkdirs()
        val tmp = File(target.parentFile, "${target.name}.tmp")
        tmp.writeBytes(pkcs12Bytes)
        if (!tmp.renameTo(target)) {
            if (target.exists()) target.delete()
            check(tmp.renameTo(target)) { "Failed to persist private signing keystore." }
        }
        return target
    }

    fun generateStrongPassword(length: Int = 24): String {
        val clamped = length.coerceIn(16, 48)
        return buildString(clamped) {
            repeat(clamped) {
                append(STRONG_PASSWORD_CHARS[secureRandom.nextInt(STRONG_PASSWORD_CHARS.length)])
            }
        }
    }

    /**
     * Generates a genuine 2048-bit RSA PKCS#12 Play Store Upload Keystore with a
     * valid self-signed X.509 v3 certificate (pure-Kotlin ASN.1 DER encoder + `SHA256withRSA`).
     */
    fun generateUploadKeystorePkcs12(
        alias: String,
        storePassword: String,
        keyPassword: String,
        commonName: String,
        orgName: String,
        validityDays: Int = 10000
    ): ByteArray {
        val cleanAlias = alias.trim().ifBlank { "upload" }
        require(storePassword.length >= 6) { "Store password must be at least 6 characters." }
        require(keyPassword.length >= 6) { "Key password must be at least 6 characters." }

        val keyPairGen = KeyPairGenerator.getInstance("RSA")
        keyPairGen.initialize(2048, secureRandom)
        val keyPair = keyPairGen.generateKeyPair()

        val cert = buildSelfSignedX509Certificate(
            keyPair = keyPair,
            commonName = commonName.trim().ifBlank { "CodeForge Developer" },
            orgName = orgName.trim().ifBlank { "CodeForge IDE" },
            validityDays = validityDays.coerceIn(365, 25000)
        )

        val keyStore = KeyStore.getInstance("PKCS12")
        keyStore.load(null, null)
        keyStore.setKeyEntry(
            cleanAlias,
            keyPair.private,
            keyPassword.toCharArray(),
            arrayOf(cert)
        )

        val out = ByteArrayOutputStream()
        keyStore.store(out, storePassword.toCharArray())
        return out.toByteArray()
    }

    /**
     * Uploads encrypted secrets to GitHub Actions via:
     * 1) `GET /repos/{owner}/{repo}/actions/secrets/public-key`
     * 2) Pure-Kotlin `SodiumSealedBox.sealBase64(value, key)`
     * 3) `PUT /repos/{owner}/{repo}/actions/secrets/{secret_name}`
     */
    fun uploadRepositorySecrets(
        owner: String,
        repo: String,
        token: String,
        secrets: Map<String, String>,
        apiExecutor: GitHubLiveContentsClient.ApiExecutor = ::defaultGitHubExecutor
    ): SecretsUploadSummary {
        val cleanOwner = owner.trim()
        val cleanRepo = repo.trim()
        val cleanToken = token.trim()
        if (cleanOwner.isBlank() || cleanRepo.isBlank() || cleanToken.isBlank()) {
            return SecretsUploadSummary(
                results = emptyList(),
                globalError = "GitHub repository or sign-in token is missing."
            )
        }
        if (secrets.isEmpty()) {
            return SecretsUploadSummary(
                results = emptyList(),
                globalError = "No secrets provided to upload."
            )
        }

        val pkUrl = "https://api.github.com/repos/$cleanOwner/$cleanRepo/actions/secrets/public-key"
        val (pkCode, pkBody) = runCatching {
            apiExecutor("GET", pkUrl, cleanToken, null)
        }.getOrElse { err ->
            return SecretsUploadSummary(
                results = emptyList(),
                globalError = "Network error fetching GitHub public key: ${redact(err.message.orEmpty(), cleanToken, secrets)}"
            )
        }

        if (pkCode == 403 || pkCode == 401) {
            return SecretsUploadSummary(
                results = emptyList(),
                permissionDenied = true,
                globalError = "Token lacks GitHub Actions Secrets write permission (HTTP $pkCode). Grant 'repo' / 'Secrets: Read and write' or copy secrets manually."
            )
        }
        if (pkCode !in 200..299) {
            return SecretsUploadSummary(
                results = emptyList(),
                globalError = "Failed to fetch repository public key (HTTP $pkCode)."
            )
        }

        val pkJson = GitHubLiveJson.parseObject(pkBody)
            ?: return SecretsUploadSummary(
                results = emptyList(),
                globalError = "Invalid public-key JSON returned by GitHub."
            )
        val keyId = pkJson.str("key_id")
        val publicKeyB64 = pkJson.str("key")
        if (keyId.isBlank() || publicKeyB64.isBlank()) {
            return SecretsUploadSummary(
                results = emptyList(),
                globalError = "Missing key_id or key in GitHub public-key response."
            )
        }

        val itemResults = mutableListOf<SecretUploadItemResult>()
        var anyPermissionDenied = false
        for ((secretName, rawValue) in secrets) {
            if (rawValue.isEmpty()) continue
            val encryptedValue = runCatching {
                SodiumSealedBox.sealBase64(rawValue, publicKeyB64)
            }.getOrElse { err ->
                itemResults.add(
                    SecretUploadItemResult(
                        secretName = secretName,
                        succeeded = false,
                        httpCode = 0,
                        errorMessage = "Encryption failed: ${redact(err.message.orEmpty(), cleanToken, secrets)}"
                    )
                )
                continue
            }

            val putUrl = "https://api.github.com/repos/$cleanOwner/$cleanRepo/actions/secrets/$secretName"
            val payload = "{\"encrypted_value\":\"${escape(encryptedValue)}\",\"key_id\":\"${escape(keyId)}\"}"
            val (code, _) = runCatching {
                apiExecutor("PUT", putUrl, cleanToken, payload)
            }.getOrElse { err ->
                itemResults.add(
                    SecretUploadItemResult(
                        secretName = secretName,
                        succeeded = false,
                        httpCode = 0,
                        errorMessage = redact(err.message.orEmpty(), cleanToken, secrets)
                    )
                )
                continue
            }

            if (code == 201 || code == 204) {
                itemResults.add(SecretUploadItemResult(secretName, succeeded = true, httpCode = code))
            } else {
                if (code == 403 || code == 401) anyPermissionDenied = true
                itemResults.add(
                    SecretUploadItemResult(
                        secretName = secretName,
                        succeeded = false,
                        httpCode = code,
                        errorMessage = if (code == 403) {
                            "Permission denied (HTTP 403) — update token with Secrets write access."
                        } else {
                            "GitHub returned HTTP $code"
                        }
                    )
                )
            }
        }

        return SecretsUploadSummary(
            results = itemResults,
            permissionDenied = anyPermissionDenied
        )
    }

    fun repositorySecretsUrl(owner: String, repo: String): String =
        "https://github.com/${owner.trim()}/${repo.trim()}/settings/secrets/actions"

    private fun defaultGitHubExecutor(
        method: String,
        url: String,
        token: String,
        body: String?
    ): Pair<Int, String> = GitHubLiveJson.executeHttp(
        method = method,
        urlStr = url,
        headers = mapOf(
            "Accept" to "application/vnd.github+json",
            "Authorization" to "Bearer ${token.trim()}",
            "X-GitHub-Api-Version" to "2022-11-28"
        ),
        body = body
    )

    private fun redact(message: String, token: String, secrets: Map<String, String>): String {
        var out = message
        if (token.length >= 6) out = out.replace(token, "[REDACTED]")
        for (v in secrets.values) {
            if (v.length >= 6) out = out.replace(v, "[REDACTED]")
        }
        return out
    }

    // ── Pure-Kotlin ASN.1 DER Encoder for X.509 v3 Self-Signed Certificate ──

    private fun buildSelfSignedX509Certificate(
        keyPair: java.security.KeyPair,
        commonName: String,
        orgName: String,
        validityDays: Int
    ): X509Certificate {
        val nowMs = System.currentTimeMillis() - 60_000L // slight clock-skew margin
        val notBefore = Date(nowMs)
        val notAfter = Date(nowMs + validityDays.toLong() * 86_400_000L)

        val serialBytes = ByteArray(16).also { secureRandom.nextBytes(it) }
        serialBytes[0] = (serialBytes[0].toInt() and 0x7F).toByte()
        if (serialBytes[0] == 0.toByte()) serialBytes[0] = 1
        val serial = BigInteger(1, serialBytes)

        // OID 1.2.840.113549.1.1.11 = sha256WithRSAEncryption
        val sha256WithRsaAlgId = derSequence(
            derOid(intArrayOf(1, 2, 840, 113549, 1, 1, 11)),
            byteArrayOf(0x05, 0x00) // NULL
        )

        val dn = derSequence(
            derSet(
                derSequence(
                    derOid(intArrayOf(2, 5, 4, 3)), // CN
                    derUtf8String(commonName)
                )
            ),
            derSet(
                derSequence(
                    derOid(intArrayOf(2, 5, 4, 10)), // O
                    derUtf8String(orgName)
                )
            )
        )

        val validity = derSequence(derTime(notBefore), derTime(notAfter))
        val versionExt = derTag(0xA0, derInteger(BigInteger.valueOf(2))) // v3

        val tbsCertificate = derSequence(
            versionExt,
            derInteger(serial),
            sha256WithRsaAlgId,
            dn,
            validity,
            dn,
            keyPair.public.encoded
        )

        val signer = Signature.getInstance("SHA256withRSA")
        signer.initSign(keyPair.private)
        signer.update(tbsCertificate)
        val sigBytes = signer.sign()

        val certDer = derSequence(
            tbsCertificate,
            sha256WithRsaAlgId,
            derBitString(sigBytes)
        )

        return CertificateFactory.getInstance("X.509")
            .generateCertificate(ByteArrayInputStream(certDer)) as X509Certificate
    }

    private fun derLength(len: Int): ByteArray {
        return if (len < 128) {
            byteArrayOf(len.toByte())
        } else {
            val tmp = mutableListOf<Byte>()
            var rem = len
            while (rem > 0) {
                tmp.add(0, (rem and 0xFF).toByte())
                rem = rem ushr 8
            }
            byteArrayOf((0x80 or tmp.size).toByte()) + tmp.toByteArray()
        }
    }

    private fun derTag(tag: Int, vararg parts: ByteArray): ByteArray {
        val body = concat(*parts)
        return byteArrayOf(tag.toByte()) + derLength(body.size) + body
    }

    private fun derSequence(vararg parts: ByteArray): ByteArray = derTag(0x30, *parts)
    private fun derSet(vararg parts: ByteArray): ByteArray = derTag(0x31, *parts)
    private fun derInteger(value: BigInteger): ByteArray = derTag(0x02, value.toByteArray())
    private fun derUtf8String(value: String): ByteArray = derTag(0x0C, value.toByteArray(StandardCharsets.UTF_8))
    private fun derBitString(bytes: ByteArray): ByteArray = derTag(0x03, byteArrayOf(0x00), bytes)

    private fun derTime(date: Date): ByteArray {
        val utc = TimeZone.getTimeZone("UTC")
        val yearFmt = SimpleDateFormat("yyyy", Locale.US).apply { timeZone = utc }
        val year = yearFmt.format(date).toInt()
        return if (year < 2050) {
            val fmt = SimpleDateFormat("yyMMddHHmmss'Z'", Locale.US).apply { timeZone = utc }
            derTag(0x17, fmt.format(date).toByteArray(StandardCharsets.US_ASCII)) // UTCTime
        } else {
            val fmt = SimpleDateFormat("yyyyMMddHHmmss'Z'", Locale.US).apply { timeZone = utc }
            derTag(0x18, fmt.format(date).toByteArray(StandardCharsets.US_ASCII)) // GeneralizedTime
        }
    }

    private fun derOid(arcs: IntArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(arcs[0] * 40 + arcs[1])
        for (i in 2 until arcs.size) {
            var v = arcs[i]
            val enc = mutableListOf<Byte>()
            enc.add((v and 0x7F).toByte())
            v = v ushr 7
            while (v > 0) {
                enc.add(0, ((v and 0x7F) or 0x80).toByte())
                v = v ushr 7
            }
            out.write(enc.toByteArray())
        }
        return derTag(0x06, out.toByteArray())
    }

    private fun concat(vararg parts: ByteArray): ByteArray {
        val total = parts.sumOf { it.size }
        val out = ByteArray(total)
        var pos = 0
        for (p in parts) {
            System.arraycopy(p, 0, out, pos, p.size)
            pos += p.size
        }
        return out
    }
}
