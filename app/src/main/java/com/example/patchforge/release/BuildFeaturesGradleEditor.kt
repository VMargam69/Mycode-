package com.example.patchforge.release

import androidx.compose.runtime.Immutable

@Immutable
data class BuildFeaturesConfig(
    val applicationId: String = "",
    val namespace: String = "",
    val javaCiVersion: Int = 17,
    val viewBinding: Boolean = false,
    val dataBinding: Boolean = false,
    val multiDexEnabled: Boolean = false,
    val releaseMinifyEnabled: Boolean = false
)

/**
 * Pure-Kotlin surgical editor for Android `app/build.gradle.kts` (and Groovy `app/build.gradle`).
 * Reads and updates `applicationId`, `namespace`, `viewBinding`, `dataBinding`, `multiDexEnabled`,
 * and `buildTypes.release.isMinifyEnabled` idempotently without disturbing surrounding Gradle code.
 */
object BuildFeaturesGradleEditor {

    private val PACKAGE_SEGMENT_REGEX = Regex("""^[a-zA-Z][a-zA-Z0-9_]*$""")
    private val JAVA_KEYWORDS = setOf(
        "abstract", "assert", "boolean", "break", "byte", "case", "catch", "char", "class",
        "const", "continue", "default", "do", "double", "else", "enum", "extends", "final",
        "finally", "float", "for", "goto", "if", "implements", "import", "instanceof", "int",
        "interface", "long", "native", "new", "package", "private", "protected", "public",
        "return", "short", "static", "strictfp", "super", "switch", "synchronized", "this",
        "throw", "throws", "transient", "try", "void", "volatile", "while", "true", "false", "null"
    )

    private val APP_ID_REGEX = Regex("""(applicationId\s*=?\s*["'])([^"']+)(["'])""")
    private val NAMESPACE_REGEX = Regex("""(namespace\s*=?\s*["'])([^"']+)(["'])""")
    private val VIEW_BINDING_REGEX = Regex("""(viewBinding\s*=?\s*)(true|false)""")
    private val DATA_BINDING_REGEX = Regex("""(dataBinding\s*=?\s*)(true|false)""")
    private val MULTIDEX_REGEX = Regex("""(multiDexEnabled\s*=?\s*)(true|false)""")
    private val MINIFY_IN_RELEASE_REGEX = Regex("""((?:isMinifyEnabled|minifyEnabled)\s*=?\s*)(true|false)""")

    val ALLOWED_JAVA_VERSIONS = listOf(11, 17, 21)

    fun isValidAndroidPackageName(pkg: String): Boolean {
        val trimmed = pkg.trim()
        if (trimmed.isEmpty() || !trimmed.contains('.')) return false
        val segments = trimmed.split('.')
        if (segments.size < 2) return false
        return segments.all { seg ->
            PACKAGE_SEGMENT_REGEX.matches(seg) && seg !in JAVA_KEYWORDS
        }
    }

    fun parse(gradleContent: String, javaCiVersion: Int = 17): BuildFeaturesConfig {
        val appId = APP_ID_REGEX.find(gradleContent)?.groupValues?.getOrNull(2).orEmpty()
        val ns = NAMESPACE_REGEX.find(gradleContent)?.groupValues?.getOrNull(2).orEmpty()
        val viewBinding = VIEW_BINDING_REGEX.find(gradleContent)?.groupValues?.getOrNull(2)?.toBooleanStrictOrNull() ?: false
        val dataBinding = DATA_BINDING_REGEX.find(gradleContent)?.groupValues?.getOrNull(2)?.toBooleanStrictOrNull() ?: false
        val multiDex = MULTIDEX_REGEX.find(gradleContent)?.groupValues?.getOrNull(2)?.toBooleanStrictOrNull() ?: false

        val releaseRange = findNamedBlockRange(gradleContent, "release")
        val releaseMinify = if (releaseRange != null) {
            val block = gradleContent.substring(releaseRange.first, releaseRange.last + 1)
            MINIFY_IN_RELEASE_REGEX.find(block)?.groupValues?.getOrNull(2)?.toBooleanStrictOrNull() ?: false
        } else {
            false
        }

        return BuildFeaturesConfig(
            applicationId = appId,
            namespace = ns,
            javaCiVersion = if (javaCiVersion in ALLOWED_JAVA_VERSIONS) javaCiVersion else 17,
            viewBinding = viewBinding,
            dataBinding = dataBinding,
            multiDexEnabled = multiDex,
            releaseMinifyEnabled = releaseMinify
        )
    }

    fun applyUpdates(
        gradleContent: String,
        config: BuildFeaturesConfig,
        isKotlinDsl: Boolean = true
    ): Result<String> {
        val cleanAppId = config.applicationId.trim()
        val cleanNs = config.namespace.trim()

        if (cleanAppId.isNotEmpty() && !isValidAndroidPackageName(cleanAppId)) {
            return Result.failure(
                IllegalArgumentException("Invalid applicationId '$cleanAppId'. Use reverse-domain format like com.company.app.")
            )
        }
        if (cleanNs.isNotEmpty() && !isValidAndroidPackageName(cleanNs)) {
            return Result.failure(
                IllegalArgumentException("Invalid namespace '$cleanNs'. Use reverse-domain format like com.company.app.")
            )
        }

        var updated = gradleContent

        // 1. applicationId
        if (cleanAppId.isNotEmpty()) {
            val match = APP_ID_REGEX.find(updated)
            updated = if (match != null) {
                updated.replaceRange(match.range, "${match.groupValues[1]}$cleanAppId${match.groupValues[3]}")
            } else {
                val assign = if (isKotlinDsl) """        applicationId = "$cleanAppId"""" else """        applicationId '$cleanAppId'"""
                insertIntoNamedBlock(updated, "defaultConfig", assign)
            }
        }

        // 2. namespace
        if (cleanNs.isNotEmpty()) {
            val match = NAMESPACE_REGEX.find(updated)
            updated = if (match != null) {
                updated.replaceRange(match.range, "${match.groupValues[1]}$cleanNs${match.groupValues[3]}")
            } else {
                val assign = if (isKotlinDsl) """    namespace = "$cleanNs"""" else """    namespace '$cleanNs'"""
                insertIntoNamedBlock(updated, "android", assign)
            }
        }

        // 3. multiDexEnabled inside defaultConfig
        val multiDexLine = if (isKotlinDsl) {
            "        multiDexEnabled = ${config.multiDexEnabled}"
        } else {
            "        multiDexEnabled ${config.multiDexEnabled}"
        }
        val existingMultiDex = MULTIDEX_REGEX.find(updated)
        updated = if (existingMultiDex != null) {
            updated.replaceRange(existingMultiDex.range, "${existingMultiDex.groupValues[1]}${config.multiDexEnabled}")
        } else if (config.multiDexEnabled) {
            insertIntoNamedBlock(updated, "defaultConfig", multiDexLine)
        } else {
            updated
        }

        // 4. viewBinding & dataBinding inside buildFeatures { ... }
        updated = upsertBuildFeatureFlag(updated, "viewBinding", config.viewBinding, isKotlinDsl)
        updated = upsertBuildFeatureFlag(updated, "dataBinding", config.dataBinding, isKotlinDsl)

        // 5. buildTypes { release { isMinifyEnabled / minifyEnabled } }
        updated = upsertReleaseMinify(updated, config.releaseMinifyEnabled, isKotlinDsl)

        return Result.success(updated)
    }

    private fun upsertBuildFeatureFlag(
        content: String,
        flagName: String,
        enabled: Boolean,
        isKotlinDsl: Boolean
    ): String {
        val flagRegex = Regex("""($flagName\s*=?\s*)(true|false)""")
        val existing = flagRegex.find(content)
        if (existing != null) {
            return content.replaceRange(existing.range, "${existing.groupValues[1]}$enabled")
        }
        if (!enabled) return content

        val line = if (isKotlinDsl) "        $flagName = true" else "        $flagName true"
        val bfRange = findNamedBlockRange(content, "buildFeatures")
        return if (bfRange != null) {
            insertIntoNamedBlock(content, "buildFeatures", line)
        } else {
            val block = "\n    buildFeatures {\n$line\n    }"
            insertIntoNamedBlock(content, "android", block)
        }
    }

    private fun upsertReleaseMinify(
        content: String,
        minifyEnabled: Boolean,
        isKotlinDsl: Boolean
    ): String {
        val releaseRange = findNamedBlockRange(content, "release")
        val propName = if (isKotlinDsl) "isMinifyEnabled" else "minifyEnabled"
        val line = if (isKotlinDsl) "            isMinifyEnabled = $minifyEnabled" else "            minifyEnabled $minifyEnabled"

        if (releaseRange != null) {
            val blockText = content.substring(releaseRange.first, releaseRange.last + 1)
            val existing = MINIFY_IN_RELEASE_REGEX.find(blockText)
            val newBlock = if (existing != null) {
                blockText.replaceRange(existing.range, "${existing.groupValues[1]}$minifyEnabled")
            } else {
                val braceIdx = blockText.indexOf('{')
                if (braceIdx >= 0) {
                    blockText.substring(0, braceIdx + 1) + "\n$line" + blockText.substring(braceIdx + 1)
                } else blockText
            }
            return content.replaceRange(releaseRange, newBlock)
        }

        if (!minifyEnabled) return content
        val btRange = findNamedBlockRange(content, "buildTypes")
        val releaseSnippet = if (isKotlinDsl) {
            "        release {\n            $propName = true\n        }"
        } else {
            "        release {\n            $propName true\n        }"
        }
        return if (btRange != null) {
            insertIntoNamedBlock(content, "buildTypes", releaseSnippet)
        } else {
            insertIntoNamedBlock(content, "android", "    buildTypes {\n$releaseSnippet\n    }")
        }
    }

    private fun insertIntoNamedBlock(content: String, blockName: String, lineToInsert: String): String {
        val range = findNamedBlockRange(content, blockName) ?: return content
        val openBrace = content.indexOf('{', range.first)
        if (openBrace < 0 || openBrace > range.last) return content
        return content.substring(0, openBrace + 1) + "\n$lineToInsert" + content.substring(openBrace + 1)
    }

    /**
     * Finds the balanced `{ ... }` range for a Gradle DSL block such as `android {`,
     * `defaultConfig {`, `buildFeatures {`, `buildTypes {`, or `release {` / `getByName("release") {`.
     */
    private fun findNamedBlockRange(content: String, blockName: String): IntRange? {
        val pattern = if (blockName == "release") {
            Regex("""(?m)^\s*(?:release|getByName\(\s*["']release["']\s*\)|named\(\s*["']release["']\s*\))\s*\{""")
        } else {
            Regex("""(?m)^\s*${Regex.escape(blockName)}\s*\{""")
        }
        val match = pattern.find(content) ?: return null
        val startIdx = match.range.first
        val braceStart = content.indexOf('{', startIdx)
        if (braceStart < 0) return null

        var depth = 0
        var i = braceStart
        while (i < content.length) {
            when (content[i]) {
                '{' -> depth++
                '}' -> {
                    depth--
                    if (depth == 0) return startIdx..i
                }
            }
            i++
        }
        return null
    }
}
