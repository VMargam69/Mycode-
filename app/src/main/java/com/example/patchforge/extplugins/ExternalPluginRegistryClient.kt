package com.example.patchforge.extplugins

import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.nio.charset.StandardCharsets

/**
 * Hardened External Plugin Registry Client (Zero APK Bloat).
 * - Fetches lightweight `registry.json` catalogs ONLY from allowlisted HTTPS GitHub / jsDelivr hosts.
 * - Blocks HTTP, localhost/private/link-local IPs, embedded credentials, and unsafe redirect hops.
 * - Caches the last valid catalog to `cacheFile` so users can browse offline gracefully.
 */
object ExternalPluginRegistryClient {

    const val DEFAULT_REGISTRY_URL =
        "https://cdn.jsdelivr.net/gh/VMargam69/patchforge-plugins@main/registry.json"

    private const val MAX_REGISTRY_BYTES = 2 * 1024 * 1024 // 2 MB cap for registry.json

    val ALLOWED_PLUGIN_HOSTS: Set<String> = setOf(
        "cdn.jsdelivr.net",
        "raw.githubusercontent.com",
        "github.com",
        "codeload.github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com"
    )

    typealias HttpFetcher = (url: String) -> Pair<Int, String>

    /**
     * Validates an external plugin Registry or `.zip` download URL.
     * Returns `null` when safe, or a plain-language rejection message.
     */
    fun validateTrustedHttpsUrl(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return "Please enter an HTTPS GitHub or jsDelivr URL."
        val uri = runCatching { URI(trimmed) }.getOrNull()
            ?: return "Invalid URL format."

        val scheme = uri.scheme?.lowercase()
        if (scheme != "https") {
            return "Only HTTPS URLs are allowed for External Plugins (blocked '${scheme ?: "none"}://')."
        }
        if (!uri.userInfo.isNullOrEmpty()) {
            return "URLs with embedded credentials are blocked for security."
        }
        val host = uri.host?.lowercase()?.trimEnd('.')
            ?: return "URL is missing a valid hostname."

        if (isBlockedLocalOrPrivateHost(host)) {
            return "Private, loopback, or local network hosts are blocked for security."
        }
        if (host !in ALLOWED_PLUGIN_HOSTS) {
            return "Host '$host' is not in the trusted GitHub/jsDelivr allowlist."
        }
        return null
    }

    private fun isBlockedLocalOrPrivateHost(host: String): Boolean {
        val clean = host.removePrefix("[").removeSuffix("]").lowercase()
        if (clean == "localhost" || clean == "127.0.0.1" || clean == "::1" || clean == "0.0.0.0") return true
        if (clean.endsWith(".local") || clean.endsWith(".internal")) return true
        if (clean.startsWith("10.") || clean.startsWith("192.168.") || clean.startsWith("169.254.") || clean.startsWith("127.")) return true
        if (clean.startsWith("fc") || clean.startsWith("fd") || clean.startsWith("fe80:")) return true
        if (Regex("""^172\.(1[6-9]|2\d|3[0-1])\.""").containsMatchIn(clean)) return true
        return false
    }

    private fun defaultHttpFetch(rawUrl: String): Pair<Int, String> {
        var currentUrl = rawUrl.trim()
        var redirects = 0
        while (redirects < 4) {
            val hopErr = validateTrustedHttpsUrl(currentUrl)
            if (hopErr != null) {
                throw SecurityException("Redirect blocked: $hopErr")
            }
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = false
                connectTimeout = 12_000
                readTimeout = 20_000
                setRequestProperty("User-Agent", "PatchForge-IDE/10.0")
                setRequestProperty("Accept", "application/json, text/plain, */*")
            }
            try {
                val code = conn.responseCode
                if (code in 301..308) {
                    val loc = conn.getHeaderField("Location")
                    if (loc.isNullOrBlank()) return code to ""
                    currentUrl = URI(currentUrl).resolve(loc).toString()
                    redirects++
                    continue
                }
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val bytes = stream?.use { inp ->
                    val out = java.io.ByteArrayOutputStream()
                    val buf = ByteArray(8 * 1024)
                    var total = 0
                    while (true) {
                        val n = inp.read(buf)
                        if (n <= 0) break
                        total += n
                        if (total > MAX_REGISTRY_BYTES) {
                            throw IllegalArgumentException("Registry JSON exceeds 2 MB limit.")
                        }
                        out.write(buf, 0, n)
                    }
                    out.toByteArray()
                } ?: ByteArray(0)
                return code to String(bytes, StandardCharsets.UTF_8)
            } finally {
                conn.disconnect()
            }
        }
        return 0 to "Too many redirects"
    }

    data class RegistryFetchOutcome(
        val catalog: ExternalPluginRegistryCatalog,
        val fromCache: Boolean,
        val noticeMessage: String? = null
    )

    /**
     * Fetches and validates `registry.json`. Falls back cleanly to `cacheFile` when offline or unreachable.
     */
    fun fetchCatalog(
        registryUrl: String,
        cacheFile: File? = null,
        httpFetcher: HttpFetcher = ::defaultHttpFetch
    ): Result<RegistryFetchOutcome> {
        val urlErr = validateTrustedHttpsUrl(registryUrl)
        if (urlErr != null) {
            return Result.failure(SecurityException(urlErr))
        }

        val fetchRes = runCatching { httpFetcher(registryUrl.trim()) }
        if (fetchRes.isSuccess) {
            val (status, body) = fetchRes.getOrThrow()
            if (status in 200..299 && body.isNotBlank()) {
                val parsed = parseCatalogJson(body)
                if (parsed.isSuccess) {
                    val catalog = parsed.getOrThrow()
                    if (cacheFile != null) {
                        runCatching {
                            cacheFile.parentFile?.mkdirs()
                            cacheFile.writeText(body, StandardCharsets.UTF_8)
                        }
                    }
                    return Result.success(RegistryFetchOutcome(catalog = catalog, fromCache = false))
                }
            }
        }

        // Offline or unreachable fallback -> read cached registry if available
        if (cacheFile != null && cacheFile.isFile) {
            val cachedText = runCatching { cacheFile.readText(StandardCharsets.UTF_8) }.getOrNull()
            if (!cachedText.isNullOrBlank()) {
                val parsed = parseCatalogJson(cachedText)
                if (parsed.isSuccess) {
                    return Result.success(
                        RegistryFetchOutcome(
                            catalog = parsed.getOrThrow(),
                            fromCache = true,
                            noticeMessage = "Offline mode — showing cached plugin catalog."
                        )
                    )
                }
            }
        }

        val errMsg = fetchRes.exceptionOrNull()?.message
            ?: "Could not fetch registry.json. Check your internet connection, configure a custom GitHub/jsDelivr Registry URL, or import a local .zip plugin."
        return Result.failure(IllegalStateException(errMsg))
    }

    fun parseCatalogJson(rawJson: String): Result<ExternalPluginRegistryCatalog> {
        return runCatching {
            val root = ExternalPluginJsonHelpers.parseObjectOrNull(rawJson.trim())
                ?: throw IllegalArgumentException("registry.json must be a valid JSON object.")
            val registryName = with(ExternalPluginJsonHelpers) {
                root.str("registryName", "PatchForge External Plugin Registry")
            }
            val updatedAt = with(ExternalPluginJsonHelpers) { root.str("updatedAt", "") }
            val pluginsArr = with(ExternalPluginJsonHelpers) { root.arr("plugins") }
                ?: throw IllegalArgumentException("registry.json is missing 'plugins' array.")

            val validEntries = pluginsArr.items.mapNotNull { item ->
                val obj = item as? SimpleJsonValue.Obj ?: return@mapNotNull null
                val entry = with(ExternalPluginJsonHelpers) {
                    RegistryPluginEntry(
                        id = obj.str("id").trim(),
                        name = obj.str("name").trim(),
                        version = obj.str("version").trim(),
                        author = obj.str("author").trim(),
                        description = obj.str("description").trim(),
                        type = obj.str("type").trim(),
                        downloadUrl = obj.str("downloadUrl").trim(),
                        sizeBytes = obj.long("sizeBytes", 0L),
                        icon = obj.str("icon").trim(),
                        permissions = obj.strList("permissions"),
                        sha256 = obj.str("sha256").trim().takeIf { it.isNotEmpty() }
                    )
                }
                val valid = ExternalPluginManifest.ID_REGEX.matches(entry.id) &&
                    entry.name.isNotEmpty() &&
                    entry.pluginType != null &&
                    validateTrustedHttpsUrl(entry.downloadUrl) == null
                if (valid) entry else null
            }

            ExternalPluginRegistryCatalog(
                registryName = registryName,
                updatedAt = updatedAt,
                plugins = validEntries
            )
        }
    }
}
