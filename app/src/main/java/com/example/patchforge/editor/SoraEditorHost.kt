package com.example.patchforge.editor

import android.view.ViewGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.patchforge.workspace.CodeLanguage
import io.github.rosemoe.sora.event.ContentChangeEvent
import io.github.rosemoe.sora.widget.CodeEditor
import kotlinx.coroutines.flow.SharedFlow
import kotlin.math.max
import kotlin.math.min

sealed interface EditorCommand {
    data class InsertSymbol(val text: String) : EditorCommand
    data class JumpToLine(val line1Based: Int) : EditorCommand
    data class SelectLineRange(val fromLine1Based: Int, val toLine1Based: Int) : EditorCommand
    data class SelectAndCopyRange(
        val fromLine1Based: Int,
        val toLine1Based: Int,
        val onExtracted: (String) -> Unit
    ) : EditorCommand
}

/**
 * Clean Compose host for native Sora [CodeEditor].
 * - Calls `editor.release()` inside [DisposableEffect] to guarantee zero memory leaks.
 * - Uses JetBrains Mono typeface, line numbers, pinch-to-zoom, and PatchForge dark color scheme.
 */
@Composable
fun SoraEditorHost(
    filePath: String,
    language: CodeLanguage,
    content: String,
    contentVersionToken: Long,
    commands: SharedFlow<EditorCommand>,
    onContentChanged: (String) -> Unit,
    onCursorChanged: (line1Based: Int, col1Based: Int, totalLines: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val jetBrainsMono = remember(context) {
        ResourcesCompat.getFont(context, R.font.jetbrains_mono)
    }

    val editorRef = remember { arrayOfNulls<CodeEditor>(1) }
    val isProgrammaticSync = remember { booleanArrayOf(false) }
    val lastSyncedState = remember { arrayOf<Any?>(null, -1L) }

    val codeEditor = remember(context) {
        CodeEditor(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            colorScheme = PatchForgeEditorColorScheme()
            jetBrainsMono?.let {
                typefaceText = it
                typefaceLineNumber = it
            }
            setTextSize(13.5f)
            isLineNumberEnabled = true
            isScalable = true // Pinch-to-zoom enabled
            isWordwrap = false
            tabWidth = 4
            props.useICULibToSelectWords = false
            subscribeAlways(ContentChangeEvent::class.java) {
                if (!isProgrammaticSync[0]) {
                    val updated = text.toString()
                    onContentChanged(updated)
                    val cursor = cursor
                    onCursorChanged(cursor.leftLine + 1, cursor.leftColumn + 1, lineCount)
                }
            }
        }
    }

    DisposableEffect(codeEditor) {
        editorRef[0] = codeEditor
        onDispose {
            editorRef[0] = null
            codeEditor.release()
        }
    }

    // Switch language highlighter cleanly when active file language changes
    LaunchedEffect(language) {
        codeEditor.setEditorLanguage(PatchForgeLanguage(language))
    }

    // Sync content into Sora Editor only when switching files or external atomic patch/undo occurs
    LaunchedEffect(filePath, contentVersionToken) {
        val prevPath = lastSyncedState[0] as? String
        val prevVersion = lastSyncedState[1] as? Long ?: -1L
        if (prevPath != filePath || prevVersion != contentVersionToken) {
            isProgrammaticSync[0] = true
            try {
                if (codeEditor.text.toString() != content) {
                    codeEditor.setText(content)
                }
                lastSyncedState[0] = filePath
                lastSyncedState[1] = contentVersionToken
                onCursorChanged(
                    codeEditor.cursor.leftLine + 1,
                    codeEditor.cursor.leftColumn + 1,
                    max(1, codeEditor.lineCount)
                )
            } finally {
                isProgrammaticSync[0] = false
            }
        }
    }

    // Handle imperative commands (Quick Symbol insert, Jump to Line, Select Range, Split-Part Copy)
    LaunchedEffect(commands) {
        commands.collect { cmd ->
            val editor = editorRef[0] ?: return@collect
            when (cmd) {
                is EditorCommand.InsertSymbol -> {
                    editor.insertText(cmd.text, cmd.text.length)
                    editor.requestFocus()
                }
                is EditorCommand.JumpToLine -> {
                    val total = max(1, editor.lineCount)
                    val targetIdx = (cmd.line1Based - 1).coerceIn(0, total - 1)
                    editor.setSelection(targetIdx, 0)
                    editor.ensurePositionVisible(targetIdx, 0)
                    onCursorChanged(targetIdx + 1, 1, total)
                }
                is EditorCommand.SelectLineRange -> {
                    selectLinesInEditor(editor, cmd.fromLine1Based, cmd.toLine1Based)
                }
                is EditorCommand.SelectAndCopyRange -> {
                    val extracted = selectLinesInEditor(editor, cmd.fromLine1Based, cmd.toLine1Based)
                    cmd.onExtracted(extracted)
                }
            }
        }
    }

    AndroidView(
        factory = { codeEditor },
        modifier = modifier.testTag("sora_code_editor")
    )
}

private fun selectLinesInEditor(
    editor: CodeEditor,
    fromLine1Based: Int,
    toLine1Based: Int
): String {
    val total = max(1, editor.lineCount)
    val startIdx = (min(fromLine1Based, toLine1Based) - 1).coerceIn(0, total - 1)
    val endIdx = (max(fromLine1Based, toLine1Based) - 1).coerceIn(startIdx, total - 1)
    val endCol = editor.text.getColumnCount(endIdx)
    editor.setSelectionRegion(startIdx, 0, endIdx, endCol)
    editor.ensurePositionVisible(startIdx, 0)
    return editor.text.subContent(startIdx, 0, endIdx, endCol).toString()
}
