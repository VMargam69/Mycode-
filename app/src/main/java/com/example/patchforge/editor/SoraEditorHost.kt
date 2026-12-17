package com.example.patchforge.editor

import android.content.Context
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.patchforge.extplugins.ExternalGrammarSpec
import com.example.patchforge.extplugins.ExternalThemeTokens
import com.example.patchforge.theme.CodeForgeThemePresets
import com.example.patchforge.workspace.CodeLanguage
import io.github.rosemoe.sora.event.ContentChangeEvent
import io.github.rosemoe.sora.widget.CodeEditor
import kotlinx.coroutines.flow.SharedFlow
import kotlin.math.max
import kotlin.math.min

enum class CursorDirection {
    LEFT, RIGHT, UP, DOWN
}

sealed interface EditorCommand {
    data class InsertSymbol(val text: String) : EditorCommand
    data class JumpToLine(val line1Based: Int) : EditorCommand
    data class RestoreCursor(val line1Based: Int, val col1Based: Int) : EditorCommand
    data class MoveCursor(val direction: CursorDirection, val extendSelection: Boolean) : EditorCommand
    data object ClearSelection : EditorCommand
    data object HideKeyboard : EditorCommand
    data class SelectLineRange(val fromLine1Based: Int, val toLine1Based: Int) : EditorCommand
    data class SelectAndCopyRange(
        val fromLine1Based: Int,
        val toLine1Based: Int,
        val onExtracted: (String) -> Unit
    ) : EditorCommand
}

const val LARGE_FILE_FAST_MODE_LINE_THRESHOLD = 5_000

/**
 * Lag-free Compose host for native Sora [CodeEditor].
 * Supports Large File Fast Mode, Word Wrap, Read-Only Mode (`isEditable = !isReadOnly`),
 * cursor arrows with Shift selection extension, and clean keyboard dismissal.
 */
@Composable
fun SoraEditorHost(
    filePath: String,
    language: CodeLanguage,
    content: String,
    contentVersionToken: Long,
    largeFileFastMode: Boolean,
    wordWrapEnabled: Boolean,
    isReadOnly: Boolean,
    commands: SharedFlow<EditorCommand>,
    onContentChanged: (String) -> Unit,
    onCursorChanged: (line1Based: Int, col1Based: Int, totalLines: Int) -> Unit,
    modifier: Modifier = Modifier,
    externalTheme: ExternalThemeTokens? = null,
    externalGrammar: ExternalGrammarSpec? = null,
    editorThemeId: String = CodeForgeThemePresets.DEFAULT_THEME_ID,
    editorFontSizeSp: Int = 14,
    tabSize: Int = 4,
    showSpaces: Boolean = false,
    showIndentGuides: Boolean = true,
    initialCursorLine: Int = 1,
    initialCursorColumn: Int = 1
) {
    val context = LocalContext.current
    val jetBrainsMono = remember(context) {
        ResourcesCompat.getFont(context, R.font.jetbrains_mono)
    }

    val latestOnContentChanged by rememberUpdatedState(onContentChanged)
    val latestOnCursorChanged by rememberUpdatedState(onCursorChanged)

    val editorRef = remember { arrayOfNulls<CodeEditor>(1) }
    val isProgrammaticSync = remember { booleanArrayOf(false) }
    val lastSyncedState = remember { arrayOf<Any?>(null, -1L, null) }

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
            isScalable = true
            isWordwrap = false
            tabWidth = 4
            props.useICULibToSelectWords = false
            subscribeAlways(ContentChangeEvent::class.java) {
                if (!isProgrammaticSync[0]) {
                    val updated = text.toString()
                    lastSyncedState[2] = updated
                    latestOnContentChanged(updated)
                    val cursor = cursor
                    latestOnCursorChanged(cursor.leftLine + 1, cursor.leftColumn + 1, lineCount)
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

    // Apply Large File Fast Mode / Word Wrap without recreating the view
    LaunchedEffect(largeFileFastMode, wordWrapEnabled) {
        val effectiveWrap = wordWrapEnabled && !largeFileFastMode
        if (codeEditor.isWordwrap != effectiveWrap) {
            codeEditor.isWordwrap = effectiveWrap
        }
    }

    // Apply Read-Only Mode lock cleanly
    LaunchedEffect(isReadOnly) {
        val editable = !isReadOnly
        if (codeEditor.isEditable != editable) {
            codeEditor.isEditable = editable
        }
    }

    // Apply Editor Theme Studio palette or external theme plugin live without losing cursor/undo
    LaunchedEffect(externalTheme, editorThemeId) {
        codeEditor.colorScheme = PatchForgeEditorColorScheme(
            externalTheme = externalTheme,
            editorThemeId = editorThemeId
        )
        codeEditor.invalidate()
    }

    // Apply live Editor preferences (font size, tab size, show spaces, indent guides)
    LaunchedEffect(editorFontSizeSp, tabSize, showSpaces, showIndentGuides) {
        codeEditor.setTextSize(editorFontSizeSp.coerceIn(10, 28).toFloat())
        codeEditor.tabWidth = tabSize.coerceIn(2, 8)
        codeEditor.nonPrintablePaintingFlags = if (showSpaces) {
            CodeEditor.FLAG_DRAW_WHITESPACE_LEADING or
                CodeEditor.FLAG_DRAW_WHITESPACE_INNER or
                CodeEditor.FLAG_DRAW_WHITESPACE_TRAILING
        } else {
            0
        }
        codeEditor.isBlockLineEnabled = showIndentGuides
        codeEditor.invalidate()
    }

    // Switch language highlighter cleanly when active file language or external grammar changes
    LaunchedEffect(language, externalGrammar) {
        codeEditor.setEditorLanguage(PatchForgeLanguage(language, externalGrammar))
    }

    // Sync content into Sora Editor strictly when file switches or external atomic patch/undo occurs
    LaunchedEffect(filePath, contentVersionToken) {
        val prevPath = lastSyncedState[0] as? String
        val prevVersion = lastSyncedState[1] as? Long ?: -1L
        val prevTextRef = lastSyncedState[2] as? String
        if (prevPath != filePath || prevVersion != contentVersionToken) {
            isProgrammaticSync[0] = true
            try {
                if (prevTextRef !== content && codeEditor.text.toString() != content) {
                    codeEditor.setText(content)
                }
                val total = max(1, codeEditor.lineCount)
                val targetLine = (initialCursorLine - 1).coerceIn(0, total - 1)
                val maxCol = max(0, codeEditor.text.getColumnCount(targetLine))
                val targetCol = (initialCursorColumn - 1).coerceIn(0, maxCol)
                if (targetLine > 0 || targetCol > 0) {
                    codeEditor.setSelection(targetLine, targetCol)
                    codeEditor.ensurePositionVisible(targetLine, targetCol)
                }
                lastSyncedState[0] = filePath
                lastSyncedState[1] = contentVersionToken
                lastSyncedState[2] = content
                latestOnCursorChanged(
                    codeEditor.cursor.leftLine + 1,
                    codeEditor.cursor.leftColumn + 1,
                    total
                )
            } finally {
                isProgrammaticSync[0] = false
            }
        }
    }

    // Handle imperative commands (Quick Symbol, Cursor Arrows, Jump to Line, Select Range, Hide KB)
    LaunchedEffect(commands) {
        commands.collect { cmd ->
            val editor = editorRef[0] ?: return@collect
            when (cmd) {
                is EditorCommand.InsertSymbol -> {
                    if (editor.isEditable) {
                        editor.insertText(cmd.text, cmd.text.length)
                        editor.requestFocus()
                    }
                }
                is EditorCommand.JumpToLine -> {
                    val total = max(1, editor.lineCount)
                    val targetIdx = (cmd.line1Based - 1).coerceIn(0, total - 1)
                    editor.setSelection(targetIdx, 0)
                    editor.ensurePositionVisible(targetIdx, 0)
                    latestOnCursorChanged(targetIdx + 1, 1, total)
                }
                is EditorCommand.RestoreCursor -> {
                    val total = max(1, editor.lineCount)
                    val targetLine = (cmd.line1Based - 1).coerceIn(0, total - 1)
                    val maxCol = max(0, editor.text.getColumnCount(targetLine))
                    val targetCol = (cmd.col1Based - 1).coerceIn(0, maxCol)
                    editor.setSelection(targetLine, targetCol)
                    editor.ensurePositionVisible(targetLine, targetCol)
                    latestOnCursorChanged(targetLine + 1, targetCol + 1, total)
                }
                is EditorCommand.MoveCursor -> {
                    moveEditorCursor(editor, cmd.direction, cmd.extendSelection)
                    val c = editor.cursor
                    latestOnCursorChanged(c.rightLine + 1, c.rightColumn + 1, max(1, editor.lineCount))
                }
                is EditorCommand.ClearSelection -> {
                    val c = editor.cursor
                    editor.setSelection(c.rightLine, c.rightColumn)
                }
                is EditorCommand.HideKeyboard -> {
                    val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                    imm?.hideSoftInputFromWindow(editor.windowToken, 0)
                    editor.clearFocus()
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

private fun moveEditorCursor(
    editor: CodeEditor,
    direction: CursorDirection,
    extendSelection: Boolean
) {
    val content = editor.text
    val cursor = editor.cursor
    val maxLine = max(0, content.lineCount - 1)
    val anchorLine = cursor.leftLine
    val anchorCol = cursor.leftColumn
    var targetLine = cursor.rightLine
    var targetCol = cursor.rightColumn

    when (direction) {
        CursorDirection.LEFT -> {
            if (targetCol > 0) {
                targetCol -= 1
            } else if (targetLine > 0) {
                targetLine -= 1
                targetCol = content.getColumnCount(targetLine)
            }
        }
        CursorDirection.RIGHT -> {
            val lineLen = content.getColumnCount(targetLine)
            if (targetCol < lineLen) {
                targetCol += 1
            } else if (targetLine < maxLine) {
                targetLine += 1
                targetCol = 0
            }
        }
        CursorDirection.UP -> {
            if (targetLine > 0) {
                targetLine -= 1
                targetCol = min(targetCol, content.getColumnCount(targetLine))
            } else {
                targetCol = 0
            }
        }
        CursorDirection.DOWN -> {
            if (targetLine < maxLine) {
                targetLine += 1
                targetCol = min(targetCol, content.getColumnCount(targetLine))
            } else {
                targetCol = content.getColumnCount(maxLine)
            }
        }
    }

    if (extendSelection) {
        val anchorBefore = anchorLine < targetLine || (anchorLine == targetLine && anchorCol <= targetCol)
        if (anchorBefore) {
            editor.setSelectionRegion(anchorLine, anchorCol, targetLine, targetCol)
        } else {
            editor.setSelectionRegion(targetLine, targetCol, anchorLine, anchorCol)
        }
    } else {
        editor.setSelection(targetLine, targetCol)
    }
    editor.ensurePositionVisible(targetLine, targetCol)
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
