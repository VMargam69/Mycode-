package com.example.patchforge.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.patchforge.lsp.LspClientUiState
import com.example.patchforge.lsp.LspConnectionState
import com.example.patchforge.lsp.LspServerConfig
import com.example.patchforge.lsp.LspTransportMode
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

private val LSP_LANGUAGES = listOf("kotlin", "python", "typescript", "html", "css", "cpp", "rust", "json")

/**
 * Stage 12 Opt-In LSP 3.17 JSON-RPC Client Settings & Diagnostics Sheet.
 * - OFF by default (`enabled = false`).
 * - Supports loopback TCP (`127.0.0.1:<port>`) with explicit remote host warning, plus local stdio.
 * - Shows live status badge (`Disconnected` / `Connecting…` / `Connected` / `Error`),
 *   server info, diagnostics preview, and active-cursor Hover / Completion test actions.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LspSettingsSheet(
    uiState: LspClientUiState,
    onUpdateConfig: (LspServerConfig) -> Unit,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onRequestHover: () -> Unit,
    onRequestCompletions: () -> Unit,
    onInsertCompletion: (String) -> Unit,
    onOpenGuide: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val cfg = uiState.config
    var hostInput by remember(cfg.host) { mutableStateOf(cfg.host) }
    var portInput by remember(cfg.port) { mutableStateOf(cfg.port.toString()) }
    var stdioInput by remember(cfg.stdioCommand) { mutableStateOf(cfg.stdioCommand) }

    val statusColor = when (uiState.connectionState) {
        LspConnectionState.CONNECTED -> EmeraldAccent
        LspConnectionState.CONNECTING -> AmberAccent
        LspConnectionState.ERROR -> CrimsonError
        LspConnectionState.DISCONNECTED -> TextMuted
    }
    val isNonLoopback = cfg.transport == LspTransportMode.TCP && !LspServerConfig.isLoopbackHost(hostInput)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SlateSurface,
        contentColor = TextPrimary,
        modifier = Modifier.testTag("lsp_settings_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .heightIn(max = 680.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header + Live Status Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Hub, contentDescription = null, tint = ElectricIndigo)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Language Server (LSP 3.17)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Text(
                        text = if (uiState.serverName.isNotBlank()) uiState.serverName else "JSON-RPC 2.0 • Opt-In",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = statusColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, statusColor),
                    modifier = Modifier.testTag("lsp_status_badge")
                ) {
                    Text(
                        text = uiState.connectionState.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                GuideHelpIconButton(onClick = onOpenGuide, testTag = "lsp_settings_guide_button")
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = TextSecondary)
                }
            }

            // Opt-in Master Switch
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = SlateSurfaceContainer,
                border = BorderStroke(1.dp, HairlineBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Enable Opt-In LSP Client",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary
                        )
                        Text(
                            text = "OFF by default. Connect to a local Termux/ARM64 LSP server for diagnostics, hover & completions.",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    Switch(
                        checked = cfg.enabled,
                        onCheckedChange = { enabled ->
                            onUpdateConfig(cfg.copy(enabled = enabled))
                        },
                        modifier = Modifier.testTag("lsp_enable_switch")
                    )
                }
            }

            // Language Selector
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("TARGET LANGUAGE", style = MaterialTheme.typography.labelSmall, color = TextSecondary, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LSP_LANGUAGES.forEach { lang ->
                        FilterChip(
                            selected = cfg.languageId == lang,
                            onClick = { onUpdateConfig(cfg.copy(languageId = lang)) },
                            label = { Text(lang, fontSize = 11.sp) }
                        )
                    }
                }
            }

            // Transport Selector (TCP vs Stdio)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = cfg.transport == LspTransportMode.TCP,
                    onClick = { onUpdateConfig(cfg.copy(transport = LspTransportMode.TCP)) },
                    label = { Text("TCP Socket (127.0.0.1)", fontSize = 12.sp) },
                    modifier = Modifier.testTag("lsp_transport_tcp")
                )
                FilterChip(
                    selected = cfg.transport == LspTransportMode.STDIO,
                    onClick = { onUpdateConfig(cfg.copy(transport = LspTransportMode.STDIO)) },
                    label = { Text("Stdio Subprocess", fontSize = 12.sp) },
                    modifier = Modifier.testTag("lsp_transport_stdio")
                )
            }

            // Transport Fields
            if (cfg.transport == LspTransportMode.TCP) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = hostInput,
                        onValueChange = {
                            hostInput = it
                            onUpdateConfig(cfg.copy(host = it.trim()))
                        },
                        label = { Text("Host") },
                        placeholder = { Text("127.0.0.1") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1.4f)
                            .testTag("lsp_host_input")
                    )
                    OutlinedTextField(
                        value = portInput,
                        onValueChange = { txt ->
                            portInput = txt.filter { it.isDigit() }.take(5)
                            portInput.toIntOrNull()?.let { p ->
                                onUpdateConfig(cfg.copy(port = p.coerceIn(1, 65535)))
                            }
                        },
                        label = { Text("Port") },
                        placeholder = { Text("2087") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(0.8f)
                            .testTag("lsp_port_input")
                    )
                }

                if (isNonLoopback) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = AmberAccent.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, AmberAccent),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = AmberAccent, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Non-loopback host sends source code over network. Confirm only on trusted LAN.",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Checkbox(
                                checked = cfg.allowNonLoopback,
                                onCheckedChange = { onUpdateConfig(cfg.copy(allowNonLoopback = it)) },
                                modifier = Modifier.testTag("lsp_allow_non_loopback_checkbox")
                            )
                        }
                    }
                }
            } else {
                OutlinedTextField(
                    value = stdioInput,
                    onValueChange = {
                        stdioInput = it
                        onUpdateConfig(cfg.copy(stdioCommand = it))
                    },
                    label = { Text("Stdio Server Command") },
                    placeholder = { Text("e.g. pylsp or clangd --background-index") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lsp_stdio_command_input")
                )
            }

            // Connect / Disconnect Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onConnect,
                    enabled = cfg.enabled && uiState.connectionState != LspConnectionState.CONNECTING,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("lsp_connect_button")
                ) {
                    Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Connect")
                }
                OutlinedButton(
                    onClick = onDisconnect,
                    enabled = uiState.connectionState != LspConnectionState.DISCONNECTED,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("lsp_disconnect_button")
                ) {
                    Icon(Icons.Rounded.LinkOff, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Disconnect")
                }
            }

            // Active Session Actions (Hover / Completion)
            if (uiState.connectionState == LspConnectionState.CONNECTED) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = onRequestHover,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("lsp_request_hover_button")
                    ) {
                        Text("Hover at Cursor", fontSize = 12.sp)
                    }
                    FilledTonalButton(
                        onClick = onRequestCompletions,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("lsp_request_completion_button")
                    ) {
                        Text("Completions", fontSize = 12.sp)
                    }
                }
            }

            // Error display
            uiState.lastError?.let { err ->
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = CrimsonError.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, CrimsonError),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = CrimsonError,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            // Hover preview card
            uiState.lastHoverText?.let { hover ->
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = ObsidianBg,
                    border = BorderStroke(1.dp, BadgeCpp.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("HOVER INFO", style = MaterialTheme.typography.labelSmall, color = BadgeCpp, fontWeight = FontWeight.Bold)
                        Text(hover, fontFamily = JetBrainsMonoFamily, fontSize = 12.sp, color = TextPrimary)
                    }
                }
            }

            // Completion items chips
            if (uiState.completionItems.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("COMPLETIONS (TAP TO INSERT)", style = MaterialTheme.typography.labelSmall, color = EmeraldAccent, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        uiState.completionItems.forEach { item ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    onInsertCompletion(item.insertText)
                                    onDismiss()
                                },
                                label = { Text(item.label, fontFamily = JetBrainsMonoFamily, fontSize = 11.sp) }
                            )
                        }
                    }
                }
            }

            // Telemetry & Diagnostics Summary
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = ObsidianBg,
                border = BorderStroke(1.dp, HairlineBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Diagnostics: ${uiState.diagnostics.size} • Sent: ${uiState.messagesSent} • Recv: ${uiState.messagesReceived}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    if (uiState.diagnostics.isEmpty()) {
                        Text(
                            text = "Published diagnostics automatically appear in the Alerts / Problems tab.",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    } else {
                        uiState.diagnostics.take(8).forEach { diag ->
                            val tint = if (diag.isError) CrimsonError else AmberAccent
                            Text(
                                text = "[Ln ${diag.line}:${diag.character}] ${diag.message}",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 11.sp,
                                color = tint
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
        }
    }
}
