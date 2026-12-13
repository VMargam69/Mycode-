package com.example.patchforge.ui.components

import android.annotation.SuppressLint
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.patchforge.extplugins.ExternalPluginType
import com.example.patchforge.extplugins.InstalledExternalPlugin
import com.example.patchforge.extplugins.PatchForgeJsBridge
import com.example.patchforge.extplugins.PluginAssetPathResolver
import com.example.patchforge.extplugins.acode.AcodeCompatAdapter
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.BadgeCpp
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream
import java.nio.charset.StandardCharsets

/**
 * Sandboxed `web_tool` Plugin Runner hosted in a hardened Android WebView.
 * - Serves ONLY files strictly confined inside `filesDir/plugins/<plugin_id>/` via virtual origin
 *   `https://plugin.patchforge.local/<plugin_id>/...` (`shouldInterceptRequest`).
 * - Disables `allowFileAccess`, `allowContentAccess`, and `file://` URL access completely.
 * - Exposes permission-checked `window.PatchForge` JS bridge (zero token/secret access).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PluginWebToolSheet(
    plugin: InstalledExternalPlugin,
    autoRunFormatter: Boolean = false,
    readActiveFileName: () -> String,
    readActiveFileContent: () -> String,
    writeActiveFileContent: (String) -> Boolean,
    onShowToast: (String) -> Unit,
    onCopyToClipboard: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val pluginRoot = remember(plugin.installDirPath) { File(plugin.installDirPath) }
    val isAcodeCompat = plugin.pluginType == ExternalPluginType.ACODE_COMPAT
    val entryUrl = remember(plugin.id, plugin.manifest.entry, isAcodeCompat) {
        if (isAcodeCompat) {
            PluginAssetPathResolver.buildEntryUrl(plugin.id, AcodeCompatAdapter.VIRTUAL_HOST_HTML)
        } else {
            PluginAssetPathResolver.buildEntryUrl(plugin.id, plugin.manifest.entry)
        }
    }

    val jsBridge = remember(plugin.id, plugin.manifest.permissions) {
        PatchForgeJsBridge(
            grantedPermissions = plugin.manifest.parsedPermissions,
            readActiveFileName = readActiveFileName,
            readActiveFileContent = readActiveFileContent,
            writeActiveFileContent = writeActiveFileContent,
            onShowToast = onShowToast,
            onCopyToClipboard = onCopyToClipboard
        )
    }

    val webView = remember(plugin.id, autoRunFormatter) {
        createHardenedPluginWebView(
            context = context,
            plugin = plugin,
            pluginRoot = pluginRoot,
            bridge = jsBridge,
            entryUrl = entryUrl,
            autoRunFormatter = autoRunFormatter
        )
    }

    DisposableEffect(webView) {
        onDispose {
            runCatching {
                webView.removeJavascriptInterface("PatchForge")
                webView.stopLoading()
                webView.loadUrl("about:blank")
                webView.destroy()
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SlateSurface,
        contentColor = TextPrimary,
        modifier = Modifier.testTag("plugin_web_tool_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 440.dp, max = 640.dp)
                .padding(horizontal = 12.dp)
                .padding(bottom = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Extension,
                    contentDescription = null,
                    tint = EmeraldAccent,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = plugin.manifest.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isAcodeCompat) {
                            "v${plugin.manifest.version} • Acode Compat (Beta) • Sandboxed"
                        } else {
                            "v${plugin.manifest.version} • Sandboxed Web Tool"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isAcodeCompat) AmberAccent else TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (isAcodeCompat) {
                    androidx.compose.material3.TextButton(
                        onClick = {
                            webView.evaluateJavascript(
                                "window.__codeforgeRunAcodeFormatter && window.__codeforgeRunAcodeFormatter();",
                                null
                            )
                        },
                        modifier = Modifier.testTag("plugin_acode_run_formatter_btn")
                    ) {
                        Text("Format", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = EmeraldAccent)
                    }
                }
                IconButton(
                    onClick = { webView.loadUrl(entryUrl) },
                    modifier = Modifier.testTag("plugin_web_tool_reload")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Reload plugin",
                        tint = BadgeCpp,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("plugin_web_tool_close")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close plugin tool",
                        tint = TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (plugin.manifest.parsedPermissions.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    plugin.manifest.parsedPermissions.forEach { perm ->
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = EmeraldAccent.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, EmeraldAccent.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Shield,
                                    contentDescription = null,
                                    tint = EmeraldAccent,
                                    modifier = Modifier.size(11.dp)
                                )
                                Text(
                                    text = perm.id,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 10.sp,
                                    color = EmeraldAccent
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                shape = RoundedCornerShape(10.dp),
                color = ObsidianBg,
                border = BorderStroke(1.dp, HairlineBorder)
            ) {
                AndroidView(
                    factory = { webView },
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ObsidianBg)
                        .testTag("plugin_sandbox_webview")
                )
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Suppress("DEPRECATION")
private fun createHardenedPluginWebView(
    context: android.content.Context,
    plugin: InstalledExternalPlugin,
    pluginRoot: File,
    bridge: PatchForgeJsBridge,
    entryUrl: String,
    autoRunFormatter: Boolean
): WebView {
    val pluginId = plugin.id
    val isAcodeCompat = plugin.pluginType == ExternalPluginType.ACODE_COMPAT
    val expectedPrefix = "/$pluginId/"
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
            setSupportMultipleWindows(false)
            javaScriptCanOpenWindowsAutomatically = false
            builtInZoomControls = false
            displayZoomControls = false
        }
        webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val uri = request?.url ?: return true
                val isSamePluginOrigin = uri.scheme.equals("https", ignoreCase = true) &&
                    uri.host.equals(PluginAssetPathResolver.VIRTUAL_HOST, ignoreCase = true) &&
                    (uri.path?.startsWith(expectedPrefix) == true)
                return !isSamePluginOrigin
            }

            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?
            ): WebResourceResponse {
                val uri = request?.url
                    ?: return blockedResponse(403, "Forbidden")
                val isPluginRequest = uri.scheme.equals("https", ignoreCase = true) &&
                    uri.host.equals(PluginAssetPathResolver.VIRTUAL_HOST, ignoreCase = true) &&
                    (uri.path?.startsWith(expectedPrefix) == true)
                if (!isPluginRequest) {
                    return blockedResponse(403, "Blocked external origin")
                }
                val relPath = uri.path?.removePrefix(expectedPrefix).orEmpty()
                if (isAcodeCompat && relPath == AcodeCompatAdapter.VIRTUAL_HOST_HTML) {
                    val hostHtml = AcodeCompatAdapter.buildAcodeHostHtml(
                        pluginId = pluginId,
                        pluginName = plugin.manifest.name,
                        mainEntryRelPath = plugin.manifest.entry,
                        autoRunFormatter = autoRunFormatter
                    )
                    return WebResourceResponse(
                        "text/html",
                        "UTF-8",
                        200,
                        "OK",
                        mapOf("X-Content-Type-Options" to "nosniff"),
                        ByteArrayInputStream(hostHtml.toByteArray(StandardCharsets.UTF_8))
                    )
                }
                if (isAcodeCompat && relPath == AcodeCompatAdapter.VIRTUAL_SHIM_JS) {
                    val shimJs = AcodeCompatAdapter.buildAcodeCompatShimJs(pluginId)
                    return WebResourceResponse(
                        "application/javascript",
                        "UTF-8",
                        200,
                        "OK",
                        mapOf("X-Content-Type-Options" to "nosniff"),
                        ByteArrayInputStream(shimJs.toByteArray(StandardCharsets.UTF_8))
                    )
                }
                val file = PluginAssetPathResolver.resolveConfinedFile(pluginRoot, relPath)
                    ?: return blockedResponse(404, "Plugin asset not found")
                val mime = PluginAssetPathResolver.mimeTypeFor(file.name)
                return try {
                    WebResourceResponse(
                        mime,
                        "UTF-8",
                        200,
                        "OK",
                        mapOf("X-Content-Type-Options" to "nosniff"),
                        FileInputStream(file)
                    )
                } catch (_: Throwable) {
                    blockedResponse(500, "Read failed")
                }
            }
        }
        addJavascriptInterface(bridge, "PatchForge")
        loadUrl(entryUrl)
    }
}

private fun blockedResponse(code: Int, reason: String): WebResourceResponse =
    WebResourceResponse(
        "text/plain",
        "UTF-8",
        code,
        reason,
        mapOf("X-Content-Type-Options" to "nosniff"),
        ByteArrayInputStream(ByteArray(0))
    )
