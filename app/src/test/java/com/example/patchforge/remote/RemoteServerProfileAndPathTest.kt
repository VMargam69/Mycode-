package com.example.patchforge.remote

import com.example.patchforge.guide.ErrorDiagnosticsFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.StandardCharsets

class RemoteServerProfileAndPathTest {

    @Test
    fun `validateProfileInput accepts valid profiles and rejects CRLF, spaces, or invalid ports`() {
        assertNull(
            RemoteServerValidation.validateProfileInput(
                name = "Prod VPS",
                host = "vps.example.com",
                port = 22,
                username = "deploy",
                remoteRootPath = "/var/www/html"
            )
        )
        assertNotNull(RemoteServerValidation.validateProfileInput("", "vps.example.com", 22, "deploy", "/"))
        assertNotNull(RemoteServerValidation.validateProfileInput("Bad Host", "sftp://evil host\r\n", 22, "deploy", "/"))
        assertNotNull(RemoteServerValidation.validateProfileInput("Bad Port", "10.0.0.2", 0, "deploy", "/"))
        assertNotNull(RemoteServerValidation.validateProfileInput("Bad Port", "10.0.0.2", 70000, "deploy", "/"))
        assertNotNull(RemoteServerValidation.validateProfileInput("Bad User", "10.0.0.2", 21, "admin\nPASS", "/"))
    }

    @Test
    fun `normalizeRemotePath and resolveChildPath clamp POSIX traversal cleanly`() {
        assertEquals("/", RemoteServerValidation.normalizeRemotePath(""))
        assertEquals("/", RemoteServerValidation.normalizeRemotePath("/../../.."))
        assertEquals("/var/www/index.html", RemoteServerValidation.normalizeRemotePath("\\var\\www\\sub\\..\\index.html"))
        assertEquals("/var/www/app.js", RemoteServerValidation.resolveChildPath("/var/www", "app.js"))
        assertEquals("/var", RemoteServerValidation.parentRemotePath("/var/www"))
        assertEquals("/", RemoteServerValidation.parentRemotePath("/var"))
    }

    @Test
    fun `profile metadata JSON serialization preserves Odia names and never stores secrets`() {
        val odiaName = "ମୋର ସର୍ଭର୍ — କ୍ଷ୍\u200Dତ"
        val profile = RemoteServerProfile(
            id = "prod_vps",
            name = odiaName,
            protocol = RemoteProtocol.SFTP,
            host = "198.51.100.10",
            port = 2222,
            username = "root",
            remoteRootPath = "/srv/app",
            usePrivateKey = true,
            hasSavedSecret = true
        )

        val json = RemoteServerValidation.serializeProfilesMetadata(listOf(profile))
        assertFalse("JSON must never store password keys", json.contains("password", ignoreCase = true))
        assertFalse("JSON must never store privateKey PEMs", json.contains("BEGIN", ignoreCase = false))

        val parsed = RemoteServerValidation.parseProfilesMetadata(json)
        assertEquals(1, parsed.size)
        assertEquals(odiaName, parsed.first().name)
        assertEquals(RemoteProtocol.SFTP, parsed.first().protocol)
        assertEquals(2222, parsed.first().port)
        assertEquals("/srv/app", parsed.first().remoteRootPath)
        assertTrue(parsed.first().usePrivateKey)
    }

    @Test
    fun `secret scrubbing redacts FTP and SFTP URI passwords and SSH PEM private keys`() {
        val rawLog = """
            Failed connecting to sftp://deploy:MySuperSecret99@vps.example.com:22/srv
            and ftp://admin:FtpPass123!@files.example.org/pub
            -----BEGIN OPENSSH PRIVATE KEY-----
            b3BlbnNzaC1rZXktdjEAAAAABG5vbmUAAAAEbm9uZQAAAAAAAAAB
            -----END OPENSSH PRIVATE KEY-----
        """.trimIndent()

        val scrubbed = ErrorDiagnosticsFormatter.scrubAllSecrets(rawLog, listOf("MySuperSecret99", "FtpPass123!"))
        assertFalse(scrubbed.contains("MySuperSecret99"))
        assertFalse(scrubbed.contains("FtpPass123!"))
        assertFalse(scrubbed.contains("b3BlbnNzaC1rZXktdjE"))
        assertTrue(scrubbed.contains("REDACTED"))
        assertTrue(scrubbed.contains("REDACTED_SSH_PRIVATE_KEY"))
    }

    @Test
    fun `UTF-8 round trip preserves Odia NFC and ZWJ ZWNJ codepoints`() {
        val odiaCode = "// ଓଡ଼ିଆ ପରୀକ୍ଷଣ: କ୍ଷ\u200Dତ୍ରିୟ ଏବଂ \u200Cସଫଳ\nval msg = \"ନମସ୍କାର\"\n"
        val bytes = odiaCode.toByteArray(StandardCharsets.UTF_8)
        assertEquals(odiaCode, String(bytes, StandardCharsets.UTF_8))
    }
}
