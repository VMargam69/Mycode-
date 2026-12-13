package com.example.patchforge.ui.components

import android.annotation.SuppressLint
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.patchforge.webpreview.WorkspaceWebAssetResolver
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.BadgeCpp
import com.example.ui.theme.ElectricIndigo
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceContainer
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream
import java.nio.charset.StandardCharsets

private enum class WebDeviceFrame(val label: String, val widthDp: Dp?) {
    PHONE_360("360dp", 360.dp),
    PHONE_411("411dp", 411.dp),
    TABLET_800("800dp", 800.dp),
    FULL("Full", null)
}

data class WebPreviewConsoleLine(
    val level: String,
    val message: String,
    val lineNumber: Int,
    val sourceName: String
)

/**
 * Stage 12 Built-In HTML/CSS/JS Live Preview Sheet.
 * - Serves files strictly scoped to the active project root via virtual origin
 *   `https://preview.codeforge.local/` with path-traversal protection.
 * - Hardened WebView: `allowFileAccess = false`, `allowContentAccess = false`,
 *   `allowFileAccessFromFileURLs = false`, `allowUniversalAccessFromFileURLs = false`.
 * - Device Frame Switcher (`360dp`, `411dp`, `800dp`, `Full`) + Reload + collapsible JS Console.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WebLivePreviewSheet(
    projectRootDir: File,
    activeRelativePath: String,
    activeFileContent: String,
    onCopyConsoleLogs: (String) -> Unit,
    onOpenGuide: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    var selectedFrame by remember { mutableStateOf(WebDeviceFrame.FULL) }
    var consoleExpanded by remember { mutableStateOf(false) }
    val consoleLogs = remember { mutableStateListOf<WebPreviewConsoleLine>() }

    val normalizedActivePath = remember(activeRelativePath) {
        WorkspaceWebAssetResolver.normalizeRelativePath(activeRelativePath)
    }
    val entryUrl = remember(normalizedActivePath) {
        WorkspaceWebAssetResolver.buildEntryUrl(normalizedActivePath)
    }
    val latestContent by rememberUpdatedState(activeFileContent)
    val latestActivePath by rememberUpdatedState(normalizedActivePath)

    val webView = remember(projectRootDir.absolutePath) {
        createHardenedLivePreviewWebView(
            context = context,
            projectRootDir = projectRootDir,
            readActivePath = { latestActivePath },
            readActiveContent = { latestContent },
            onConsoleLine = { entry ->
                if (consoleLogs.size >= 200) {
                    consoleLogs.removeAt(0)
                }
                consoleLogs.add(entry)
            }
        )
    }

    LaunchedEffect(entryUrl, activeFileContent) {
        webView.loadUrl(entryUrl)
    }

    DisposableEffect(webView) {
        onDispose {
            runCatching {
                webView.stopLoading()
                webView.loadUrl("about:blank")
                webView.destroy()
            }
        }
    }

    val errorCount = consoleLogs.count { it.level == "ERROR" }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SlateSurface,
        contentColor = TextPrimary,
        modifier = Modifier.testTag("web_live_preview_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .heightIn(min = 480.dp, max = 700.dp)
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Language,
                    contentDescription = null,
                    tint = EmeraldAccent,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "HTML / CSS / JS Live Preview",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Text(
                        text = normalizedActivePath,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = { webView.loadUrl(entryUrl) },
                    modifier = Modifier.testTag("web_preview_reload_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Reload preview", tint = BadgeCpp)
                }
                GuideHelpIconButton(onClick = onOpenGuide, testTag = "web_preview_guide_button")
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("web_preview_close_button")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close preview", tint = TextSecondary)
                }
            }

            // Device Frame Switcher + Console Toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                WebDeviceFrame.entries.forEach { frame ->
                    FilterChip(
                        selected = selectedFrame == frame,
                        onClick = { selectedFrame = frame },
                        label = { Text(frame.label, fontSize = 11.sp) },
                        modifier = Modifier.testTag("web_preview_frame_${frame.name.lowercase()}")
                    )
                }
                FilterChip(
                    selected = consoleExpanded,
                    onClick = { consoleExpanded = !consoleExpanded },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Terminal,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                    },
                    label = {
                        Text(
                            text = if (errorCount > 0) "Console ($errorCount err)" else "Console (${consoleLogs.size})",
                            fontSize = 11.sp
                        )
                    },
                    modifier = Modifier.testTag("web_preview_console_toggle")
                )
            }

            // Sandboxed Preview Viewport (Centered Device Frame or Full Width)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(ObsidianBg, RoundedCornerShape(10.dp))
                    .padding(if (selectedFrame.widthDp != null) 6.dp else 0.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                val frameModifier = selectedFrame.widthDp?.let { targetWidth ->
                    Modifier
                        .widthIn(max = targetWidth)
                        .fillMaxSize()
                } ?: Modifier.fillMaxSize()

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, HairlineBorder),
                    color = ObsidianBg,
                    modifier = frameModifier
                ) {
                    AndroidView(
                        factory = { webView },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Collapsible JS Console Drawer
            if (consoleExpanded) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = SlateSurfaceContainer,
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(155.dp)
                        .testTag("web_preview_console_panel")
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(ObsidianBg)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "JS Console (${consoleLogs.size})",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = ElectricIndigo
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        val dump = consoleLogs.joinToString("\n") {
                                            "[${it.level}] ${it.sourceName}:${it.lineNumber} — ${it.message}"
                                        }
                                        onCopyConsoleLogs(dump)
                                    },
                                    modifier = Modifier
                                        .size(32.dp)
                                        .testTag("web_preview_console_copy")
                                ) {
                                    Icon(
                                        Icons.Rounded.ContentCopy,
                                        contentDescription = "Copy console logs",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { consoleLogs.clear() },
                                    modifier = Modifier
                                        .size(32.dp)
                                        .testTag("web_preview_console_clear")
                                ) {
                                    Icon(
                                        Icons.Rounded.DeleteSweep,
                                        contentDescription = "Clear console",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { consoleExpanded = false },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.ExpandMore,
                                        contentDescription = "Collapse console",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }

                        if (consoleLogs.isEmpty()) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "No console.log / errors captured yet.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                items(consoleLogs) { entry ->
                                    val tint = when (entry.level) {
                                        "ERROR" -> CrimsonError
                                        "WARN" -> AmberAccent
                                        else -> TextPrimary
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = entry.level,
                                            fontFamily = JetBrainsMonoFamily,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = tint,
                                            modifier = Modifier.width(42.dp)
                                        )
                                        Text(
                                            text = "${entry.message} (${entry.sourceName}:${entry.lineNumber})",
                                            fontFamily = JetBrainsMonoFamily,
                                            fontSize = 11.sp,
                                            color = tint,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Suppress("DEPRECATION")
@SuppressLint("SetJavaScriptEnabled")
private fun createHardenedLivePreviewWebView(
    context: android.content.Context,
    projectRootDir: File,
    readActivePath: () -> String,
    readActiveContent: () -> String,
    onConsoleLine: (WebPreviewConsoleLine) -> Unit
): WebView {
    return WebView(context).apply {
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        setBackgroundColor(android.graphics.Color.parseColor("#0B0F17"))
        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            allowFileAccessFromFileURLs = false
            allowUniversalAccessFromFileURLs = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            builtInZoomControls = false
            displayZoomControls = false
            useWideViewPort = true
            loadWithOverviewMode = true
        }
        webChromeClient = object : WebChromeClient() {
            override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                if (consoleMessage != null) {
                    val lvl = when (consoleMessage.messageLevel()) {
                        ConsoleMessage.MessageLevel.ERROR -> "ERROR"
                        ConsoleMessage.MessageLevel.WARNING -> "WARN"
                        ConsoleMessage.MessageLevel.DEBUG -> "DEBUG"
                        else -> "LOG"
                    }
                    val src = consoleMessage.sourceId()
                        ?.substringAfterLast('/')
                        ?.ifBlank { "page" } ?: "page"
                    onConsoleLine(
                        WebPreviewConsoleLine(
                            level = lvl,
                            message = consoleMessage.message().orEmpty(),
                            lineNumber = consoleMessage.lineNumber(),
                            sourceName = src
                        )
                    )
                }
                return true
            }
        }
        webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val url = request?.url?.toString().orEmpty()
                // Strictly allow navigation ONLY inside our sandboxed virtual project origin
                return WorkspaceWebAssetResolver.extractSafeRelativePath(url) == null
            }

            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?
            ): WebResourceResponse? {
                val url = request?.url?.toString().orEmpty()
                val safeRel = WorkspaceWebAssetResolver.extractSafeRelativePath(url)
                    ?: return forbiddenResponse()

                // Serve live in-memory buffer for the active edited file
                if (safeRel.equals(readActivePath(), ignoreCase = false)) {
                    val bytes = readActiveContent().toByteArray(StandardCharsets.UTF_8)
                    val mime = WorkspaceWebAssetResolver.guessMimeType(safeRel)
                    return WebResourceResponse(mime, "UTF-8", ByteArrayInputStream(bytes))
                }

                val targetFile = WorkspaceWebAssetResolver.resolveWorkspaceFile(projectRootDir, safeRel)
                    ?: return notFoundResponse()
                val mime = WorkspaceWebAssetResolver.guessMimeType(targetFile.name)
                return runCatching {
                    WebResourceResponse(mime, "UTF-8", FileInputStream(targetFile))
                }.getOrElse { notFoundResponse() }
            }
        }
    }
}

private fun forbiddenResponse(): WebResourceResponse = WebResourceResponse(
    "text/plain",
    "UTF-8",
    403,
    "Forbidden",
    mapOf("X-Content-Type-Options" to "nosniff"),
    ByteArrayInputStream("Blocked by CodeForge Web Preview sandbox".toByteArray(StandardCharsets.UTF_8))
)

private fun notFoundResponse(): WebResourceResponse = WebResourceResponse(
    "text/plain",
    "UTF-8",
    404,
    "Not Found",
    mapOf("X-Content-Type-Options" to "nosniff"),
    ByteArrayInputStream("Asset not found in active workspace".toByteArray(StandardCharsets.UTF_8))
)
