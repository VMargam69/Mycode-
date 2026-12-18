package com.example.patchforge.github.ci

import java.io.File
import java.nio.charset.StandardCharsets

enum class CiWorkflowPreset(
    val filePath: String,
    val displayTitle: String
) {
    AUTO_APK_RELEASE(
        filePath = ".github/workflows/build-apk.yml",
        displayTitle = "Auto APK + GitHub Release"
    ),
    PLAYSTORE_SIGNED_AAB(
        filePath = ".github/workflows/build-playstore-aab.yml",
        displayTitle = "Signed Play Store .aab"
    ),
    PLAYSTORE_AUTO_UPLOAD(
        filePath = ".github/workflows/playstore-auto-upload.yml",
        displayTitle = "Play Store Auto-Upload Internal Track"
    )
}

data class WorkspaceCiMetadata(
    val projectName: String,
    val branchName: String,
    val gradleVersion: String,
    val applicationId: String,
    val hasPreviewReleaseBuildType: Boolean
)

/**
 * Pure-Kotlin smart project-aware GitHub Actions workflow generator for Stage 22.
 * Produces production-ready YAML with Java 21 checks, 16 KB (0x4000) ELF verification,
 * secret validation, and `if: always()` keystore cleanup — zero hardcoded secrets.
 */
object GitHubWorkflowPresetEngine {

    const val DEFAULT_GRADLE_VERSION = "9.3.1"
    const val DEFAULT_APPLICATION_ID = "com.example.app"
    const val DEFAULT_BRANCH = "main"

    private val GRADLE_WRAPPER_REGEX = Regex("""distributionUrl=.*gradle-([0-9]+(?:\.[0-9]+){1,2})-(?:bin|all)\.zip""")
    private val APP_ID_REGEX = Regex("""applicationId\s*(?:=|\s)\s*["']([A-Za-z0-9_.]+)["']""")
    private val PREVIEW_RELEASE_REGEX = Regex("""create\s*\(\s*["']previewRelease["']\s*\)|\bpreviewRelease\b""")

    fun inspectWorkspace(
        workspaceDir: File,
        projectDisplayName: String,
        branchName: String = DEFAULT_BRANCH
    ): WorkspaceCiMetadata {
        val safeProjectName = sanitizeName(projectDisplayName).ifBlank { "android-app" }
        val safeBranch = branchName.trim().ifBlank { DEFAULT_BRANCH }
            .replace(Regex("""[^\w./-]"""), "")
            .ifBlank { DEFAULT_BRANCH }

        val wrapperFile = File(workspaceDir, "gradle/wrapper/gradle-wrapper.properties")
        val gradleVersion = if (wrapperFile.exists() && wrapperFile.isFile) {
            val content = runCatching { wrapperFile.readText(StandardCharsets.UTF_8) }.getOrDefault("")
            GRADLE_WRAPPER_REGEX.find(content)?.groupValues?.getOrNull(1) ?: DEFAULT_GRADLE_VERSION
        } else {
            DEFAULT_GRADLE_VERSION
        }

        val appGradleFile = listOf(
            File(workspaceDir, "app/build.gradle.kts"),
            File(workspaceDir, "app/build.gradle"),
            File(workspaceDir, "build.gradle.kts"),
            File(workspaceDir, "build.gradle")
        ).firstOrNull { it.exists() && it.isFile }

        val gradleContent = appGradleFile?.let {
            runCatching { it.readText(StandardCharsets.UTF_8) }.getOrDefault("")
        }.orEmpty()

        val applicationId = APP_ID_REGEX.find(gradleContent)?.groupValues?.getOrNull(1)
            ?: DEFAULT_APPLICATION_ID
        val hasPreviewRelease = PREVIEW_RELEASE_REGEX.containsMatchIn(gradleContent)

        return WorkspaceCiMetadata(
            projectName = safeProjectName,
            branchName = safeBranch,
            gradleVersion = gradleVersion,
            applicationId = applicationId,
            hasPreviewReleaseBuildType = hasPreviewRelease
        )
    }

    fun detectInstalledPresets(workspaceDir: File): Set<CiWorkflowPreset> {
        if (!workspaceDir.exists() || !workspaceDir.isDirectory) return emptySet()
        return CiWorkflowPreset.entries.filterTo(LinkedHashSet()) { preset ->
            val f = File(workspaceDir, preset.filePath)
            f.exists() && f.isFile && f.length() > 0L
        }
    }

    fun generateYaml(
        preset: CiWorkflowPreset,
        metadata: WorkspaceCiMetadata
    ): String = when (preset) {
        CiWorkflowPreset.AUTO_APK_RELEASE -> buildAutoApkReleaseYaml(metadata)
        CiWorkflowPreset.PLAYSTORE_SIGNED_AAB -> buildPlayStoreSignedAabYaml(metadata, includePlayUpload = false)
        CiWorkflowPreset.PLAYSTORE_AUTO_UPLOAD -> buildPlayStoreSignedAabYaml(metadata, includePlayUpload = true)
    }

    fun writePresetToWorkspace(
        workspaceDir: File,
        preset: CiWorkflowPreset,
        metadata: WorkspaceCiMetadata
    ): File {
        val target = File(workspaceDir, preset.filePath)
        val canonicalRoot = workspaceDir.canonicalFile
        val canonicalTarget = target.canonicalFile
        val prefix = if (canonicalRoot.path.endsWith(File.separator)) {
            canonicalRoot.path
        } else {
            canonicalRoot.path + File.separator
        }
        require(canonicalTarget.path.startsWith(prefix)) {
            "Refusing to write workflow outside workspace root."
        }
        target.parentFile?.mkdirs()
        target.writeText(generateYaml(preset, metadata), StandardCharsets.UTF_8)
        return target
    }

    private fun buildAutoApkReleaseYaml(meta: WorkspaceCiMetadata): String {
        val releaseTask = if (meta.hasPreviewReleaseBuildType) {
            ":app:assemblePreviewRelease"
        } else {
            ":app:assembleRelease"
        }
        val releaseApkGlob = if (meta.hasPreviewReleaseBuildType) {
            "app/build/outputs/apk/previewRelease/*.apk"
        } else {
            "app/build/outputs/apk/release/*.apk"
        }
        return buildString {
            appendLine("name: Build APK & GitHub Release (${meta.projectName})")
            appendLine()
            appendLine("on:")
            appendLine("  push:")
            appendLine("    branches: ['${meta.branchName}']")
            appendLine("  workflow_dispatch:")
            appendLine()
            appendLine("permissions:")
            appendLine("  contents: write")
            appendLine()
            appendLine("jobs:")
            appendLine("  build-apk:")
            appendLine("    runs-on: ubuntu-latest")
            appendLine("    timeout-minutes: 30")
            appendLine("    steps:")
            appendLine("      - name: Checkout repository")
            appendLine("        uses: actions/checkout@v4")
            appendLine()
            appendLine("      - name: Set up Temurin JDK 21")
            appendLine("        uses: actions/setup-java@v4")
            appendLine("        with:")
            appendLine("          distribution: temurin")
            appendLine("          java-version: '21'")
            appendLine()
            appendLine("      - name: Verify JDK major version >= 21")
            appendLine("        run: |")
            appendLine("          JAVA_VER=\$(java -version 2>&1 | head -n 1 | sed -E 's/.*\"([0-9]+).*/\\1/')")
            appendLine("          echo \"Detected Java major version: \$JAVA_VER\"")
            appendLine("          test \"\$JAVA_VER\" -ge 21")
            appendLine()
            appendLine("      - name: Set up Gradle ${meta.gradleVersion}")
            appendLine("        uses: gradle/actions/setup-gradle@v4")
            appendLine("        with:")
            appendLine("          gradle-version: '${meta.gradleVersion}'")
            appendLine()
            appendLine("      - name: Ensure temporary debug.keystore exists")
            appendLine("        run: |")
            appendLine("          if [ ! -f ./debug.keystore ]; then")
            appendLine("            keytool -genkeypair -v -keystore ./debug.keystore -storepass android -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname \"CN=Android Debug,O=Android,C=US\"")
            appendLine("          fi")
            appendLine()
            appendLine("      - name: Run unit tests")
            appendLine("        run: gradle :app:testDebugUnitTest --stacktrace --no-daemon")
            appendLine()
            appendLine("      - name: Build Debug & Release APKs")
            appendLine("        run: gradle :app:assembleDebug $releaseTask --stacktrace --no-daemon")
            appendLine()
            appendLine("      - name: Verify APKs and 16 KB (0x4000) ELF alignment")
            appendLine("        run: |")
            appendLine("          test -n \"\$(find app/build/outputs/apk -name '*.apk' -size +0c)\"")
            appendLine("          python3 - <<'PY'")
            appendLine("          import glob, struct, sys")
            appendLine("          sos = glob.glob('app/build/intermediates/**/arm64-v8a/*.so', recursive=True)")
            appendLine("          bad = []")
            appendLine("          for p in sos:")
            appendLine("              data = open(p, 'rb').read()")
            appendLine("              if data[:4] != b'\\x7fELF' or data[4] != 2:")
            appendLine("                  continue")
            appendLine("              e_phoff = struct.unpack('<Q', data[32:40])[0]")
            appendLine("              e_phentsize = struct.unpack('<H', data[54:56])[0]")
            appendLine("              e_phnum = struct.unpack('<H', data[56:58])[0]")
            appendLine("              for i in range(e_phnum):")
            appendLine("                  off = e_phoff + i * e_phentsize")
            appendLine("                  if struct.unpack('<I', data[off:off+4])[0] == 1:")
            appendLine("                      align = struct.unpack('<Q', data[off+48:off+56])[0]")
            appendLine("                      if align < 0x4000:")
            appendLine("                          bad.append((p, hex(align)))")
            appendLine("          if bad:")
            appendLine("              print('16 KB ELF alignment check FAILED:', bad)")
            appendLine("              sys.exit(1)")
            appendLine("          print(f'16 KB (0x4000) ELF check passed ({len(sos)} arm64-v8a .so checked)')")
            appendLine("          PY")
            appendLine()
            appendLine("      - name: Upload APK artifacts")
            appendLine("        uses: actions/upload-artifact@v4")
            appendLine("        with:")
            appendLine("          name: ${meta.projectName}-apks")
            appendLine("          path: |")
            appendLine("            app/build/outputs/apk/debug/*.apk")
            appendLine("            $releaseApkGlob")
            appendLine()
            appendLine("      - name: Publish GitHub Release with direct APK links")
            appendLine("        env:")
            appendLine("          GH_TOKEN: \${{ github.token }}")
            appendLine("        run: |")
            appendLine("          TAG=\"build-\${{ github.run_number }}\"")
            appendLine("          FILES=\$(find app/build/outputs/apk/debug -name '*.apk' -print; find app/build/outputs/apk -path '*release*' -name '*.apk' -print | sort -u)")
            appendLine("          gh release create \"\$TAG\" \$FILES --title \"${meta.projectName} \$TAG\" --notes \"Automated build from CodeForge IDE\" --latest")
            appendLine("          RELEASE_URL=\$(gh release view \"\$TAG\" --json url -q .url)")
            appendLine("          {")
            appendLine("            echo \"### APK Build Published\"")
            appendLine("            echo \"Release Page: \$RELEASE_URL\"")
            appendLine("            gh release view \"\$TAG\" --json assets -q '.assets[] | \"- [\" + .name + \"](\" + .url + \")\"'")
            appendLine("          } >> \"\$GITHUB_STEP_SUMMARY\"")
        }
    }

    private fun buildPlayStoreSignedAabYaml(
        meta: WorkspaceCiMetadata,
        includePlayUpload: Boolean
    ): String {
        val workflowName = if (includePlayUpload) {
            "Play Store Auto-Upload Internal (${meta.projectName})"
        } else {
            "Signed Play Store AAB (${meta.projectName})"
        }
        val artifactName = if (includePlayUpload) {
            "${meta.projectName}-playstore-internal-aab"
        } else {
            "${meta.projectName}-signed-release-aab"
        }

        return buildString {
            appendLine("name: $workflowName")
            appendLine()
            appendLine("on:")
            appendLine("  workflow_dispatch:")
            appendLine("  push:")
            appendLine("    tags: ['v*']")
            appendLine()
            appendLine("permissions:")
            appendLine("  contents: write")
            appendLine()
            appendLine("jobs:")
            appendLine("  build-signed-aab:")
            appendLine("    runs-on: ubuntu-latest")
            appendLine("    timeout-minutes: 35")
            appendLine("    steps:")
            appendLine("      - name: Checkout repository")
            appendLine("        uses: actions/checkout@v4")
            appendLine()
            appendLine("      - name: Set up Temurin JDK 21")
            appendLine("        uses: actions/setup-java@v4")
            appendLine("        with:")
            appendLine("          distribution: temurin")
            appendLine("          java-version: '21'")
            appendLine()
            appendLine("      - name: Set up Gradle ${meta.gradleVersion}")
            appendLine("        uses: gradle/actions/setup-gradle@v4")
            appendLine("        with:")
            appendLine("          gradle-version: '${meta.gradleVersion}'")
            appendLine()
            appendLine("      - name: Verify required Play Store signing secrets")
            appendLine("        env:")
            appendLine("          KEYSTORE_BASE64: \${{ secrets.KEYSTORE_BASE64 }}")
            appendLine("          KEY_ALIAS: \${{ secrets.KEY_ALIAS }}")
            appendLine("          STORE_PASSWORD: \${{ secrets.STORE_PASSWORD }}")
            appendLine("          KEY_PASSWORD: \${{ secrets.KEY_PASSWORD }}")
            if (includePlayUpload) {
                appendLine("          PLAY_SERVICE_ACCOUNT_JSON: \${{ secrets.PLAY_SERVICE_ACCOUNT_JSON }}")
            }
            appendLine("        run: |")
            appendLine("          for VAR in KEYSTORE_BASE64 KEY_ALIAS STORE_PASSWORD KEY_PASSWORD; do")
            appendLine("            if [ -z \"\${!VAR}\" ]; then")
            appendLine("              echo \"Missing required GitHub secret: \$VAR\"")
            appendLine("              exit 1")
            appendLine("            fi")
            appendLine("          done")
            if (includePlayUpload) {
                appendLine("          if [ -z \"\$PLAY_SERVICE_ACCOUNT_JSON\" ]; then")
                appendLine("            echo \"Missing required GitHub secret: PLAY_SERVICE_ACCOUNT_JSON\"")
                appendLine("            exit 1")
                appendLine("          fi")
            }
            appendLine()
            appendLine("      - name: Decode upload keystore")
            appendLine("        env:")
            appendLine("          KEYSTORE_BASE64: \${{ secrets.KEYSTORE_BASE64 }}")
            appendLine("        run: |")
            appendLine("          printf '%s' \"\$KEYSTORE_BASE64\" | tr -d '\\r\\n ' | base64 --decode > ./release-upload.keystore")
            appendLine("          test -s ./release-upload.keystore")
            appendLine()
            appendLine("      - name: Run unit tests & build signed release .aab")
            appendLine("        env:")
            appendLine("          KEY_ALIAS: \${{ secrets.KEY_ALIAS }}")
            appendLine("          STORE_PASSWORD: \${{ secrets.STORE_PASSWORD }}")
            appendLine("          KEY_PASSWORD: \${{ secrets.KEY_PASSWORD }}")
            appendLine("        run: |")
            appendLine("          gradle :app:testDebugUnitTest --stacktrace --no-daemon")
            appendLine("          gradle :app:bundleRelease \\")
            appendLine("            -Pandroid.injected.signing.store.file=\"\$PWD/release-upload.keystore\" \\")
            appendLine("            -Pandroid.injected.signing.store.password=\"\$STORE_PASSWORD\" \\")
            appendLine("            -Pandroid.injected.signing.key.alias=\"\$KEY_ALIAS\" \\")
            appendLine("            -Pandroid.injected.signing.key.password=\"\$KEY_PASSWORD\" \\")
            appendLine("            --stacktrace --no-daemon")
            appendLine()
            appendLine("      - name: Verify AAB signature and 16 KB (0x4000) ELF alignment")
            appendLine("        run: |")
            appendLine("          AAB_FILE=\$(find app/build/outputs/bundle/release -name '*.aab' | head -n 1)")
            appendLine("          test -s \"\$AAB_FILE\"")
            appendLine("          jarsigner -verify \"\$AAB_FILE\"")
            appendLine("          python3 - <<'PY'")
            appendLine("          import glob, struct, sys")
            appendLine("          sos = glob.glob('app/build/intermediates/**/arm64-v8a/*.so', recursive=True)")
            appendLine("          bad = []")
            appendLine("          for p in sos:")
            appendLine("              data = open(p, 'rb').read()")
            appendLine("              if data[:4] != b'\\x7fELF' or data[4] != 2:")
            appendLine("                  continue")
            appendLine("              e_phoff = struct.unpack('<Q', data[32:40])[0]")
            appendLine("              e_phentsize = struct.unpack('<H', data[54:56])[0]")
            appendLine("              e_phnum = struct.unpack('<H', data[56:58])[0]")
            appendLine("              for i in range(e_phnum):")
            appendLine("                  off = e_phoff + i * e_phentsize")
            appendLine("                  if struct.unpack('<I', data[off:off+4])[0] == 1:")
            appendLine("                      align = struct.unpack('<Q', data[off+48:off+56])[0]")
            appendLine("                      if align < 0x4000:")
            appendLine("                          bad.append((p, hex(align)))")
            appendLine("          if bad:")
            appendLine("              print('16 KB ELF alignment check FAILED:', bad)")
            appendLine("              sys.exit(1)")
            appendLine("          print(f'16 KB (0x4000) ELF check passed ({len(sos)} .so checked)')")
            appendLine("          PY")
            appendLine()
            appendLine("      - name: Upload signed .aab artifact")
            appendLine("        uses: actions/upload-artifact@v4")
            appendLine("        with:")
            appendLine("          name: $artifactName")
            appendLine("          path: app/build/outputs/bundle/release/*.aab")
            if (includePlayUpload) {
                appendLine()
                appendLine("      - name: Upload to Google Play Console (Internal Testing)")
                appendLine("        uses: r0adkll/upload-google-play@v1")
                appendLine("        with:")
                appendLine("          serviceAccountJsonPlainText: \${{ secrets.PLAY_SERVICE_ACCOUNT_JSON }}")
                appendLine("          packageName: ${meta.applicationId}")
                appendLine("          releaseFiles: app/build/outputs/bundle/release/*.aab")
                appendLine("          track: internal")
                appendLine("          status: draft")
            }
            appendLine()
            appendLine("      - name: Securely delete temporary keystore")
            appendLine("        if: always()")
            appendLine("        run: rm -f ./release-upload.keystore")
        }
    }

    private fun sanitizeName(raw: String): String {
        return raw.trim()
            .replace(Regex("""[^A-Za-z0-9._-]+"""), "-")
            .trim('-', '.')
            .take(48)
    }
}
