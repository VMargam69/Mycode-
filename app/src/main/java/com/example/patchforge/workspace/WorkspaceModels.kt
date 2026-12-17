package com.example.patchforge.workspace

enum class CodeLanguage(
    val badge: String,
    val displayName: String
) {
    KOTLIN("KT", "Kotlin"),
    JAVA("JAVA", "Java"),
    CPP("CPP", "C/C++"),
    XML("XML", "XML"),
    GRADLE("GRADLE", "Gradle"),
    TOML("TOML", "TOML"),
    JSON("JSON", "JSON"),
    HTML("HTML", "HTML"),
    CSS("CSS", "CSS"),
    JS("JS", "JavaScript"),
    CMAKE("CMAKE", "CMake"),
    PLAIN("TXT", "Text");

    companion object {
        fun fromFileName(fileName: String): CodeLanguage {
            val lower = fileName.lowercase()
            return when {
                lower == "cmakelists.txt" || lower.endsWith(".cmake") -> CMAKE
                lower.endsWith(".gradle.kts") || lower.endsWith(".gradle") -> GRADLE
                lower.endsWith(".kt") || lower.endsWith(".kts") -> KOTLIN
                lower.endsWith(".java") -> JAVA
                lower.endsWith(".cpp") || lower.endsWith(".cc") || lower.endsWith(".cxx") ||
                    lower.endsWith(".hpp") || lower.endsWith(".h") || lower.endsWith(".c") -> CPP
                lower.endsWith(".xml") -> XML
                lower.endsWith(".toml") -> TOML
                lower.endsWith(".json") -> JSON
                lower.endsWith(".html") || lower.endsWith(".htm") -> HTML
                lower.endsWith(".css") -> CSS
                lower.endsWith(".js") || lower.endsWith(".mjs") || lower.endsWith(".ts") -> JS
                else -> PLAIN
            }
        }
    }
}

data class WorkspaceProject(
    val id: String,
    val name: String,
    val rootPath: String,
    val initialApplicationId: String?,
    val fileCount: Int
)

data class FileTreeNode(
    val relativePath: String,
    val name: String,
    val isDirectory: Boolean,
    val depth: Int,
    val language: CodeLanguage,
    val children: List<FileTreeNode> = emptyList()
)

enum class EditorTabKind {
    CODE,
    TERMINAL,
    WELCOME
}

data class OpenEditorTab(
    val relativePath: String,
    val fileName: String,
    val language: CodeLanguage,
    val content: String,
    val savedContent: String,
    val versionToken: Long = 0L,
    val isPinned: Boolean = false,
    val isReadOnly: Boolean = false,
    val remoteOrigin: com.example.patchforge.github.live.RemoteTabOrigin? = null,
    val remoteServerOrigin: com.example.patchforge.remote.RemoteServerFileOrigin? = null,
    val tabKind: EditorTabKind = EditorTabKind.CODE,
    val terminalSessionId: String? = null,
    val manualGrammarModeId: String? = null,
    val isLanguageOverridden: Boolean = false,
    val cursorLine: Int = 1,
    val cursorColumn: Int = 1
) {
    val isDirty: Boolean
        get() = tabKind == EditorTabKind.CODE && content != savedContent

    val isRemoteGitHubTab: Boolean
        get() = remoteOrigin != null

    val isRemoteServerTab: Boolean
        get() = remoteServerOrigin != null

    val isTerminalTab: Boolean
        get() = tabKind == EditorTabKind.TERMINAL

    val isWelcomeTab: Boolean
        get() = tabKind == EditorTabKind.WELCOME
}
