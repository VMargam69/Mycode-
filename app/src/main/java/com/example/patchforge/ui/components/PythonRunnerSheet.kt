package com.example.patchforge.ui.components

import android.annotation.SuppressLint
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.WrapText
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.patchforge.guide.GuideLanguage
import com.example.patchforge.plugins.PythonPyodideRunnerHtml
import com.example.patchforge.ui.i18n.IdeStrKey
import com.example.patchforge.ui.i18n.IdeUiStrings
import com.example.ui.theme.JetBrainsMonoFamily
import java.nio.charset.StandardCharsets
import java.util.Base64

private const val DEFAULT_PYTHON_SCRATCHPAD = """# Quick Python Scratchpad (Pyodide)
print("Hello from CodeForge IDE!")
nums = [i * i for i in range(1, 6)]
print("Squares:", nums)
"""

/**
 * Full-screen Material 3 Python Pyodide Runner Sheet.
 * Hardened WebView:
 * - `allowFileAccess = false`, `allowContentAccess = false`, `allowFileAccessFromFileURLs = false`
 * - Strictly allows HTTPS CDN traffic from Pyodide / jsDelivr (blocks HTTP and arbitrary file access).
 * - Zero arbitrary filesystem write bridges exposed to JavaScript.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PythonRunnerSheet(
    activeFileName: String?,
    activePythonCode: String?,
    guideLanguage: GuideLanguage,
    onCopyOutput: (String) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    val isFileOpen = !activePythonCode.isNullOrBlank() && activeFileName?.endsWith(".py", ignoreCase = true) == true
    var scratchpadCode by remember { mutableStateOf(DEFAULT_PYTHON_SCRATCHPAD) }
    val effectiveName = if (isFileOpen) activeFileName else "scratchpad.py"
    val effectiveCode = if (isFileOpen) activePythonCode else scratchpadCode

    var lineWrap by remember { mutableStateOf(true) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    val initialHtml = remember(effectiveName) {
        PythonPyodideRunnerHtml.buildRunnerHtml(
            pythonCode = effectiveCode,
            scriptName = effectiveName,
            autoRun = isFileOpen,
            lineWrap = lineWrap
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.apply {
                stopLoading()
                destroy()
            }
            webViewRef = null
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("python_runner_sheet"),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                tonalElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_plugin_python),
                            contentDescription = null,
                            tint = Color.Unspecified,
                            modifier = Modifier.size(32.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = IdeUiStrings.text(IdeStrKey.PRO_PYTHON_TITLE, guideLanguage),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = effectiveName,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFamily,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("python_runner_close_btn")
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = IdeUiStrings.text(IdeStrKey.CLOSE, guideLanguage))
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                val b64 = Base64.getEncoder().encodeToString(
                                    effectiveCode.toByteArray(StandardCharsets.UTF_8)
                                )
                                webViewRef?.evaluateJavascript("window.__codeforgeRun('$b64')", null)
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("python_runner_run_btn")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(IdeUiStrings.text(IdeStrKey.PRO_PYTHON_RUN_BTN, guideLanguage))
                        }
                        IconButton(
                            onClick = { webViewRef?.evaluateJavascript("window.__codeforgeStop()", null) },
                            modifier = Modifier.testTag("python_runner_stop_btn")
                        ) {
                            Icon(
                                Icons.Rounded.Stop,
                                contentDescription = IdeUiStrings.text(IdeStrKey.PRO_PYTHON_STOP_BTN, guideLanguage),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                        IconButton(
                            onClick = { webViewRef?.evaluateJavascript("window.__codeforgeClear()", null) },
                            modifier = Modifier.testTag("python_runner_clear_btn")
                        ) {
                            Icon(
                                Icons.Rounded.DeleteSweep,
                                contentDescription = IdeUiStrings.text(IdeStrKey.PRO_PYTHON_CLEAR_BTN, guideLanguage)
                            )
                        }
                        IconButton(
                            onClick = {
                                lineWrap = !lineWrap
                                webViewRef?.evaluateJavascript("window.__codeforgeSetWrap($lineWrap)", null)
                            },
                            modifier = Modifier.testTag("python_runner_wrap_btn")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.WrapText,
                                contentDescription = IdeUiStrings.text(IdeStrKey.PRO_PYTHON_WRAP_BTN, guideLanguage),
                                tint = if (lineWrap) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = {
                                webViewRef?.evaluateJavascript("window.__codeforgeGetOutput()") { raw ->
                                    val unquoted = raw
                                        ?.removePrefix("\"")
                                        ?.removeSuffix("\"")
                                        ?.replace("\\n", "\n")
                                        ?.replace("\\\"", "\"")
                                        ?.replace("\\\\", "\\")
                                        .orEmpty()
                                    onCopyOutput(unquoted)
                                }
                            },
                            modifier = Modifier.testTag("python_runner_copy_btn")
                        ) {
                            Icon(
                                Icons.Rounded.ContentCopy,
                                contentDescription = IdeUiStrings.text(IdeStrKey.PRO_PYTHON_COPY_BTN, guideLanguage)
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .imePadding()
        ) {
            if (!isFileOpen) {
                OutlinedTextField(
                    value = scratchpadCode,
                    onValueChange = { scratchpadCode = it },
                    label = { Text(IdeUiStrings.text(IdeStrKey.PRO_PYTHON_NO_FILE_HINT, guideLanguage)) },
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 100.dp, max = 160.dp)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("python_scratchpad_input")
                )
            }
            AndroidView(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        @Suppress("DEPRECATION")
                        settings.allowFileAccessFromFileURLs = false
                        @Suppress("DEPRECATION")
                        settings.allowUniversalAccessFromFileURLs = false
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val url = request?.url?.toString().orEmpty()
                                return !url.startsWith("https://cdn.jsdelivr.net/pyodide/") &&
                                    !url.startsWith("data:")
                            }
                        }
                        loadDataWithBaseURL(
                            "https://cdn.jsdelivr.net/",
                            initialHtml,
                            "text/html",
                            "UTF-8",
                            null
                        )
                        webViewRef = this
                    }
                }
            )
        }
    }
}
