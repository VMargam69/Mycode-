package com.example.patchforge.github.live

import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Pure-Kotlin JSON & HTTP utility for GitHub Live Workspace (OAuth Device Flow, Contents, Gists).
 * Zero Android framework dependency so every parser and API client runs cleanly in pure JVM JUnit tests.
 */
internal object GitHubLiveJson {

    fun escape(value: String): String = buildString(value.length + 8) {
        for (ch in value) {
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                '\b' -> append("\\b")
                '\u000C' -> append("\\f")
                else -> {
                    if (ch.code < 0x20) {
                        append(String.format("\\u%04x", ch.code))
                    } else {
                        append(ch)
                    }
                }
            }
        }
    }

    fun parseValue(json: String): Any? {
        val parser = Parser(json)
        parser.skipWhitespace()
        return if (parser.hasNext()) parser.readValue() else null
    }

    @Suppress("UNCHECKED_CAST")
    fun parseObject(json: String): Map<String, Any?>? = parseValue(json) as? Map<String, Any?>

    @Suppress("UNCHECKED_CAST")
    fun parseArray(json: String): List<Any?>? = parseValue(json) as? List<Any?>

    fun Map<String, Any?>.str(key: String, default: String = ""): String =
        (this[key] as? String) ?: default

    fun Map<String, Any?>.bool(key: String, default: Boolean = false): Boolean =
        (this[key] as? Boolean) ?: default

    fun Map<String, Any?>.int(key: String, default: Int = 0): Int =
        (this[key] as? Number)?.toInt() ?: default

    fun Map<String, Any?>.long(key: String, default: Long = 0L): Long =
        (this[key] as? Number)?.toLong() ?: default

    @Suppress("UNCHECKED_CAST")
    fun Map<String, Any?>.obj(key: String): Map<String, Any?>? =
        this[key] as? Map<String, Any?>

    fun urlEncode(raw: String): String = URLEncoder.encode(raw, "UTF-8").replace("+", "%20")

    fun encodeRepoPathSegments(path: String): String {
        val clean = path.trim().trim('/')
        if (clean.isEmpty()) return ""
        return clean.split('/').joinToString("/") { seg -> urlEncode(seg) }
    }

    fun httpErrorMessage(statusCode: Int, responseBody: String, fallbackContext: String): String {
        val apiMsg = parseObject(responseBody)?.str("message").orEmpty()
        return when (statusCode) {
            0 -> "Offline or network unreachable while $fallbackContext. Your saved GitHub session is kept intact."
            401 -> "GitHub token expired or revoked (HTTP 401). Please Reconnect or replace your PAT."
            403 -> if (apiMsg.contains("rate limit", ignoreCase = true)) {
                "GitHub API rate limit reached (HTTP 403). Please wait a few minutes and try again."
            } else if (apiMsg.contains("SAML", ignoreCase = true) || apiMsg.contains("SSO", ignoreCase = true)) {
                "Organization SSO/SAML authorization required for this token (HTTP 403)."
            } else {
                "Permission denied by GitHub (HTTP 403)${if (apiMsg.isNotBlank()) ": $apiMsg" else ""}."
            }
            404 -> "GitHub resource not found (HTTP 404) while $fallbackContext."
            409 -> "Conflict (HTTP 409): File changed on GitHub since you opened it. Reload or retry with latest SHA."
            422 -> "GitHub rejected the request (HTTP 422 — protected branch or invalid path)${if (apiMsg.isNotBlank()) ": $apiMsg" else ""}."
            else -> "GitHub error (HTTP $statusCode) while $fallbackContext${if (apiMsg.isNotBlank()) ": $apiMsg" else ""}."
        }
    }

    data class HttpResponseWithHeaders(
        val statusCode: Int,
        val body: String,
        val headers: Map<String, String>
    )

    fun executeHttp(
        method: String,
        urlStr: String,
        headers: Map<String, String>,
        body: String? = null,
        contentType: String = "application/json; charset=utf-8"
    ): Pair<Int, String> {
        val res = executeHttpDetailed(method, urlStr, headers, body, contentType)
        return res.statusCode to res.body
    }

    fun executeHttpDetailed(
        method: String,
        urlStr: String,
        headers: Map<String, String>,
        body: String? = null,
        contentType: String = "application/json; charset=utf-8"
    ): HttpResponseWithHeaders {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = if (method == "PATCH") "POST" else method
            if (method == "PATCH") {
                setRequestProperty("X-HTTP-Method-Override", "PATCH")
            }
            connectTimeout = 15_000
            readTimeout = 25_000
            setRequestProperty("User-Agent", "PatchForge-IDE/12.0")
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", contentType)
            }
        }
        return try {
            if (body != null) {
                conn.outputStream.use { it.write(body.toByteArray(StandardCharsets.UTF_8)) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }.orEmpty()
            val normalizedHeaders = LinkedHashMap<String, String>()
            conn.headerFields?.forEach { (k, vals) ->
                if (!k.isNullOrBlank() && !vals.isNullOrEmpty()) {
                    normalizedHeaders[k.lowercase()] = vals.joinToString(", ")
                }
            }
            HttpResponseWithHeaders(code, text, normalizedHeaders)
        } catch (e: Exception) {
            HttpResponseWithHeaders(0, e.message ?: "Network error", emptyMap())
        } finally {
            conn.disconnect()
        }
    }

    private class Parser(private val s: String) {
        private var pos = 0

        fun hasNext(): Boolean = pos < s.length

        fun skipWhitespace() {
            while (pos < s.length && s[pos].isWhitespace()) pos++
        }

        fun readValue(): Any? {
            skipWhitespace()
            if (pos >= s.length) return null
            return when (s[pos]) {
                '{' -> readObject()
                '[' -> readArray()
                '"' -> readString()
                't', 'f' -> readBoolean()
                'n' -> readNull()
                else -> readNumber()
            }
        }

        private fun readObject(): Map<String, Any?> {
            val map = LinkedHashMap<String, Any?>()
            pos++ // '{'
            skipWhitespace()
            if (pos < s.length && s[pos] == '}') {
                pos++
                return map
            }
            while (pos < s.length) {
                skipWhitespace()
                if (pos >= s.length || s[pos] != '"') break
                val key = readString()
                skipWhitespace()
                if (pos < s.length && s[pos] == ':') pos++
                val value = readValue()
                map[key] = value
                skipWhitespace()
                if (pos < s.length && s[pos] == ',') {
                    pos++
                } else if (pos < s.length && s[pos] == '}') {
                    pos++
                    break
                } else {
                    break
                }
            }
            return map
        }

        private fun readArray(): List<Any?> {
            val list = ArrayList<Any?>()
            pos++ // '['
            skipWhitespace()
            if (pos < s.length && s[pos] == ']') {
                pos++
                return list
            }
            while (pos < s.length) {
                list.add(readValue())
                skipWhitespace()
                if (pos < s.length && s[pos] == ',') {
                    pos++
                } else if (pos < s.length && s[pos] == ']') {
                    pos++
                    break
                } else {
                    break
                }
            }
            return list
        }

        private fun readString(): String {
            pos++ // '"'
            val sb = StringBuilder()
            while (pos < s.length) {
                val c = s[pos++]
                if (c == '"') return sb.toString()
                if (c == '\\' && pos < s.length) {
                    when (val esc = s[pos++]) {
                        '"' -> sb.append('"')
                        '\\' -> sb.append('\\')
                        '/' -> sb.append('/')
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            if (pos + 4 <= s.length) {
                                val hex = s.substring(pos, pos + 4)
                                hex.toIntOrNull(16)?.let { sb.append(it.toChar()) }
                                pos += 4
                            }
                        }
                        else -> sb.append(esc)
                    }
                } else {
                    sb.append(c)
                }
            }
            return sb.toString()
        }

        private fun readBoolean(): Boolean {
            return if (s.startsWith("true", pos)) {
                pos += 4
                true
            } else {
                pos += 5
                false
            }
        }

        private fun readNull(): Any? {
            if (s.startsWith("null", pos)) pos += 4
            return null
        }

        private fun readNumber(): Number {
            val start = pos
            while (pos < s.length && (s[pos].isDigit() || s[pos] in "-+.eE")) pos++
            val raw = s.substring(start, pos)
            return raw.toLongOrNull() ?: raw.toDoubleOrNull() ?: 0L
        }
    }
}
