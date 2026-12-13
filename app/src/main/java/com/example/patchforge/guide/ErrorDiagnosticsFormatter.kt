package com.example.patchforge.guide

import androidx.compose.runtime.Immutable
import com.example.patchforge.plugin.local.BuildCommandBuilder

enum class ErrorSourceType(val label: String) {
    BUILD("Gradle / Build Error"),
    AI_PATCH("AI Patch Mismatch"),
    LOGCAT_CRASH("Runtime / Logcat Crash")
}

@Immutable
data class PlainErrorHint(
    val titleOdia: String,
    val titleEn: String,
    val explanationOdia: String,
    val explanationEn: String,
    val suggestedActionOdia: String,
    val suggestedActionEn: String
)

/**
 * Plain-Language Odia/English Error Helper + 1-Tap "Copy Error for Gemini" formatter.
 * Strictly scrubs keystore passwords, GitHub PAT tokens, Bearer/Basic auth headers,
 * and API keys so secrets NEVER leak into copied diagnostic bundles.
 */
object ErrorDiagnosticsFormatter {

    private val EXTRA_SECRET_PROP_REGEX = Regex(
        """(?i)((?:storePassword|keyPassword|keystorePassword|signingPassword|passphrase|privateKey|password|access_token|device_code|token|secret|api[_-]?key)"?\s*[=:]\s*"?)([^\s"'&;,}]+)"""
    )
    private val GRADLE_SIGNING_FLAG_REGEX = Regex(
        """(?i)(-Pandroid\.injected\.signing\.(?:store|key)\.password=)([^\s"']+)"""
    )
    private val EXTRA_API_KEY_REGEX = Regex("""\b(?:AIza[0-9A-Za-z_-]{20,}|sk-[0-9A-Za-z_-]{16,}|gh[pousr]_[0-9A-Za-z_]{12,}|github_pat_[0-9A-Za-z_]{16,})\b""")
    private val BASIC_AUTH_REGEX = Regex("""(?i)((?:Basic|Bearer|token)\s+)([A-Za-z0-9._+/=-]{8,})""")
    private val URI_CRED_REGEX = Regex("""(?i)\b((?:s?ftps?|https?|ssh)://[^:\s/@]+:)([^@\s/]+)(@)""")
    private val SSH_PEM_BLOCK_REGEX = Regex("""-----BEGIN [A-Z0-9 ]*PRIVATE KEY-----[\s\S]*?-----END [A-Z0-9 ]*PRIVATE KEY-----""")

    fun scrubAllSecrets(text: String, extraSecrets: List<String> = emptyList()): String {
        var cleaned = BuildCommandBuilder.redactSecrets(text, extraSecrets)
        cleaned = SSH_PEM_BLOCK_REGEX.replace(cleaned, "***REDACTED_SSH_PRIVATE_KEY***")
        cleaned = URI_CRED_REGEX.replace(cleaned) { m ->
            "${m.groupValues[1]}***REDACTED***${m.groupValues[3]}"
        }
        cleaned = GRADLE_SIGNING_FLAG_REGEX.replace(cleaned) { m ->
            "${m.groupValues[1]}***REDACTED***"
        }
        cleaned = EXTRA_SECRET_PROP_REGEX.replace(cleaned) { m ->
            "${m.groupValues[1]}***REDACTED***"
        }
        cleaned = EXTRA_API_KEY_REGEX.replace(cleaned, "***REDACTED_TOKEN***")
        cleaned = BASIC_AUTH_REGEX.replace(cleaned) { m ->
            "${m.groupValues[1]}***REDACTED***"
        }
        return cleaned
    }

    fun diagnosePlainLanguage(
        sourceType: ErrorSourceType,
        rawErrorText: String
    ): PlainErrorHint {
        val lower = rawErrorText.lowercase()
        return when {
            lower.contains("unresolved reference") || lower.contains("cannot find symbol") -> PlainErrorHint(
                titleOdia = "ଇମ୍ପୋର୍ଟ କିମ୍ବା ନାମ ମିଳୁନି",
                titleEn = "Missing Import or Renamed Symbol",
                explanationOdia = "କୋଡ୍‌ରେ ଥିବା କୌଣସି ଫଙ୍କସନ୍, କ୍ଲାସ୍ କିମ୍ବା ଭେରିଏବଲ୍‌ର ଇମ୍ପୋର୍ଟ ନାହିଁ କିମ୍ବା ବନାନ ଭୁଲ୍ ଅଛି।",
                explanationEn = "A referenced class, function, or variable is missing an import or was renamed.",
                suggestedActionOdia = "'Copy Error for Gemini' ଦବାଇ ପେଷ୍ଟ କରନ୍ତୁ — Gemini ସଠିକ୍ import ଓ ଫିକ୍ସ ଦେବ।",
                suggestedActionEn = "Tap 'Copy Error for Gemini' so Gemini can supply the exact import/fix patch."
            )
            lower.contains("keystore") || lower.contains("signing") || lower.contains("password") -> PlainErrorHint(
                titleOdia = "ସାଇନିଂ Keystore ସମସ୍ୟା",
                titleEn = "Release Signing / Keystore Issue",
                explanationOdia = "ରିଲିଜ୍ Keystore ଫାଇଲ୍, key alias, କିମ୍ବା ପାସୱାର୍ଡ ମେଳ ଖାଉନି।",
                explanationEn = "The release keystore path, alias, or signing password could not be verified.",
                suggestedActionOdia = "Release Helper ରେ Keystore alias ଯାଞ୍ଚ କରନ୍ତୁ (ପାସୱାର୍ଡ କେବେ ବି କପି ହୁଏନି)।",
                suggestedActionEn = "Verify keystore alias in Release Helper (passwords are always scrubbed before copy)."
            )
            lower.contains("16384") || lower.contains("16 kb") || lower.contains("elf") -> PlainErrorHint(
                titleOdia = "16 KB ପେଜ୍ Alignment ତ୍ରୁଟି",
                titleEn = "16 KB ELF Alignment Required",
                explanationOdia = "C++ ନେଟିଭ୍ ଲାଇବ୍ରେରୀରେ Android 15+/16 ପାଇଁ 16 KB alignment ଫ୍ଲାଗ୍ ନାହିଁ।",
                explanationEn = "Native .so library is missing the -Wl,-z,max-page-size=16384 linker flag.",
                suggestedActionOdia = "CMakeLists.txt ରେ -Wl,-z,max-page-size=16384 ଯୋଡ଼ି ପୁଣି ବିଲ୍ଡ କରନ୍ତୁ।",
                suggestedActionEn = "Add -Wl,-z,max-page-size=16384 to target_link_options in CMakeLists.txt."
            )
            lower.contains("nullpointerexception") || lower.contains("fatal exception") || sourceType == ErrorSourceType.LOGCAT_CRASH -> PlainErrorHint(
                titleOdia = "ଆପ୍ ଚାଲିବା ବେଳେ କ୍ରାସ୍ ହେଲା",
                titleEn = "App Runtime Crash Detected",
                explanationOdia = "ଆପ୍ ଚାଲିବା ସମୟରେ କୌଣସି ଖାଲି (null) ଡାଟା କିମ୍ବା ଭୁଲ୍ ଅବସ୍ଥା ଯୋଗୁଁ ବନ୍ଦ ହୋଇଗଲା।",
                explanationEn = "The app threw an unhandled exception at runtime.",
                suggestedActionOdia = "ଲାଲ୍ ଫାଇଲ୍:ଲାଇନ୍ ଉପରେ ଟ୍ୟାପ୍ କରି କୋଡ୍ ଦେଖନ୍ତୁ କିମ୍ବା Gemini ପାଇଁ କପି କରନ୍ତୁ।",
                suggestedActionEn = "Tap the highlighted file:line stacktrace or copy this scrubbed crash report for Gemini."
            )
            sourceType == ErrorSourceType.AI_PATCH || lower.contains("not found") || lower.contains("mismatch") -> PlainErrorHint(
                titleOdia = "AI ପ୍ୟାଚ୍ ଲାଇନ୍ ମେଳ ଖାଉନି",
                titleEn = "AI Patch Block Did Not Match",
                explanationOdia = "ଆପଣଙ୍କ ଫାଇଲ୍‌ର କୋଡ୍ ବଦଳି ଯାଇଛି କିମ୍ବା ସ୍ପେସ୍/ଇଣ୍ଡେଣ୍ଟ୍ ଅଲଗା ଅଛି।",
                explanationEn = "The current file differs slightly from the Find block generated by AI.",
                suggestedActionOdia = "ପ୍ରଥମେ Auto-Heal / Fix All ଚେଷ୍ଟା କରନ୍ତୁ, ନହେଲେ Gemini ପାଇଁ କପି କରନ୍ତୁ।",
                suggestedActionEn = "Try Auto-Heal / Fix All first, or copy the mismatch snippet for Gemini."
            )
            lower.contains("offline") || lower.contains("unable to resolve host") || lower.contains("network") -> PlainErrorHint(
                titleOdia = "ଇଣ୍ଟରନେଟ୍ ସଂଯୋଗ ନାହିଁ",
                titleEn = "Network / Offline Error",
                explanationOdia = "ଅନଲାଇନ୍ ଡାଉନଲୋଡ୍ କିମ୍ବା GitHub CI ପାଇଁ ଇଣ୍ଟରନେଟ୍ ଦରକାର।",
                explanationEn = "The device could not reach the remote server or GitHub.",
                suggestedActionOdia = "ଇଣ୍ଟରନେଟ୍ ଅନ କରନ୍ତୁ କିମ୍ବା ଅଫଲାଇନ୍ Local ARM64 Builder ବ୍ୟବହାର କରନ୍ତୁ।",
                suggestedActionEn = "Reconnect to the internet or switch to Local Offline ARM64 Builder."
            )
            else -> PlainErrorHint(
                titleOdia = "ବିଲ୍ଡ ବା କୋଡ୍‌ରେ ତ୍ରୁଟି ମିଳିଲା",
                titleEn = "Error Detected",
                explanationOdia = "ନିମ୍ନରେ ଥିବା ତ୍ରୁଟିକୁ କପି କରି Gemini ରେ ପେଷ୍ଟ କଲେ ତୁରନ୍ତ ସମାଧାନ ମିଳିଯିବ।",
                explanationEn = "Copy the structured, secret-scrubbed error report below and paste it into Gemini for a fix.",
                suggestedActionOdia = "'Copy Error for Gemini' ବଟନ୍ ଦବାନ୍ତୁ।",
                suggestedActionEn = "Tap 'Copy Error for Gemini' to copy a clean diagnostic snippet."
            )
        }
    }

    /**
     * Generates a clean, structured, strictly secret-scrubbed diagnostic report ready to paste
     * straight into Gemini for an instant multi-file patch.
     */
    fun formatForGemini(
        sourceType: ErrorSourceType,
        projectName: String,
        activeFilePath: String?,
        activeLine: Int?,
        buildMode: String,
        targetSdk: Int?,
        rawErrorLines: List<String>,
        extraSecretsToScrub: List<String> = emptyList()
    ): String {
        val trimmedLines = rawErrorLines
            .filter { it.isNotBlank() }
            .takeLast(45)
            .map { scrubAllSecrets(it, extraSecretsToScrub) }

        val joined = if (trimmedLines.isEmpty()) "(No error lines captured)" else trimmedLines.joinToString("\n")
        val hint = diagnosePlainLanguage(sourceType, joined)

        val safeProject = scrubAllSecrets(projectName, extraSecretsToScrub)
        val safeFile = activeFilePath?.let { scrubAllSecrets(it, extraSecretsToScrub) } ?: "N/A"
        val safeBuildMode = scrubAllSecrets(buildMode, extraSecretsToScrub)

        return buildString {
            appendLine("### PatchForge IDE Diagnostic Bundle (${sourceType.label})")
            appendLine("- **Project:** $safeProject")
            appendLine("- **Active File:** $safeFile${if (activeLine != null && activeLine > 0) ":$activeLine" else ""}")
            appendLine("- **Build Mode:** $safeBuildMode")
            appendLine("- **Target SDK:** ${targetSdk ?: "Unknown"}")
            appendLine("- **Likely Cause:** ${hint.titleEn} — ${hint.explanationEn}")
            appendLine()
            appendLine("#### Scrubbed Error Output")
            appendLine("```text")
            appendLine(joined)
            appendLine("```")
            appendLine()
            append("Please provide a clean PatchForge Find/Replace fix for the file(s) above.")
        }
    }
}
