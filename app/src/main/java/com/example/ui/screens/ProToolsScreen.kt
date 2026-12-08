package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.ui.components.MtaColoredText
import com.example.ui.strings.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalMtaExtendedColors
import com.example.ui.viewmodel.PortDiagnosticUiState

private data class MtaCommand(
    val command: String,
    val descriptionFa: String,
    val descriptionEn: String,
)

private val ConsoleCommands = listOf(
    MtaCommand("connect <ip> <port>", "اتصال مستقیم به سرور با آی‌پی و پورت", "Direct connect to server IP & port"),
    MtaCommand("reconnect", "اتصال مجدد سریع به آخرین سرور", "Quickly reconnect to current server"),
    MtaCommand("fps_limit 100", "تنظیم سقف فریم‌ریت بازی (بین 25 تا 100)", "Set game FPS cap (25 to 100)"),
    MtaCommand("showhud 0", "مخفی‌سازی HUD برای اسکرین‌شات و فیلم", "Toggle HUD visibility for screenshots"),
    MtaCommand("showchat 0", "مخفی‌سازی پنجره چت بازی", "Hide or show in-game chat box"),
    MtaCommand("debugscript 3", "نمایش خطاهای Lua برای دولوپرها", "Enable Lua debug console (level 3)"),
    MtaCommand("binds", "مشاهده تمام کلیدهای بایند شده", "List all active key bindings"),
    MtaCommand("quit", "خروج فوری از کلاینت MTA:SA", "Exit MTA:SA immediately"),
)

private val ColorSwatchPresets = listOf(
    "#FF8A00" to Color(0xFFFF8A00),
    "#00E5FF" to Color(0xFF00E5FF),
    "#22C55E" to Color(0xFF22C55E),
    "#EF4444" to Color(0xFFEF4444),
    "#FACC15" to Color(0xFFFACC15),
    "#A855F7" to Color(0xFFA855F7),
    "#FFFFFF" to Color(0xFFFFFFFF),
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProToolsScreen(
    state: PortDiagnosticUiState,
    isPersianUi: Boolean,
    onHostChange: (String) -> Unit,
    onGamePortChange: (String) -> Unit,
    onHttpPortChange: (String) -> Unit,
    onRunDiagnostics: () -> Unit,
    onColorPreviewChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    val ext = LocalMtaExtendedColors.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "tools_header") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(text = strings.toolsTitle, style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = strings.toolsSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // 1. Live UDP ASE & HTTP Port Tester
            item(key = "port_tester") {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.NetworkCheck,
                                contentDescription = null,
                                tint = ext.cyanAccent,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = strings.pingTesterTitle, style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            text = strings.pingTesterDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            OutlinedTextField(
                                value = state.hostInput,
                                onValueChange = onHostChange,
                                label = { Text(strings.serverIpLabel) },
                                placeholder = { Text("51.222.149.10") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("diag_host_input"),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                OutlinedTextField(
                                    value = state.gamePortInput,
                                    onValueChange = { onGamePortChange(it.filter(Char::isDigit)) },
                                    label = { Text("Game Port") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                                OutlinedTextField(
                                    value = state.httpPortInput,
                                    onValueChange = { onHttpPortChange(it.filter(Char::isDigit)) },
                                    label = { Text("HTTP Port") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }

                        Button(
                            onClick = onRunDiagnostics,
                            enabled = !state.isTesting && state.hostInput.isNotBlank(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("run_diagnostics_button"),
                        ) {
                            if (state.isTesting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(strings.testingProgress)
                            } else {
                                Text(strings.testConnectionBtn)
                            }
                        }

                        if (state.udpPingMs != null || state.udpError != null || state.httpResult != null) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                DiagnosticResultRow(
                                    label = strings.udpAseResultLabel,
                                    ok = state.udpPingMs != null,
                                    detail = if (state.udpPingMs != null) {
                                        "${strings.reachableLabel} (${state.udpPingMs} ms)"
                                    } else {
                                        "${strings.unreachableLabel}: ${state.udpError ?: ""}"
                                    },
                                )
                                val http = state.httpResult
                                if (http != null) {
                                    DiagnosticResultRow(
                                        label = strings.httpPortResultLabel,
                                        ok = http.reachable,
                                        detail = if (http.reachable) {
                                            "${strings.reachableLabel} (${http.latencyMs ?: 0} ms)"
                                        } else {
                                            strings.unreachableLabel
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. MTA #RRGGBB Color Tag Builder & Previewer
            item(key = "color_builder") {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Palette,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = strings.colorBuilderTitle, style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            text = strings.colorBuilderDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        Surface(
                            color = Color(0xFF0A0D14),
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Box(modifier = Modifier.padding(14.dp)) {
                                MtaColoredText(
                                    rawText = state.colorPreviewInput,
                                    style = MaterialTheme.typography.titleLarge,
                                    fallbackColor = Color.White,
                                )
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ColorSwatchPresets.forEach { (hex, color) ->
                                Surface(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            onColorPreviewChange(state.colorPreviewInput + hex)
                                        },
                                    color = color,
                                    shape = CircleShape,
                                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
                                ) {}
                            }
                        }

                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            OutlinedTextField(
                                value = state.colorPreviewInput,
                                onValueChange = onColorPreviewChange,
                                label = { Text(strings.nicknameInputLabel) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        FilledTonalButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(state.colorPreviewInput))
                                Toast.makeText(context, strings.copiedFeedback, Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.copyFormattedTag)
                        }
                    }
                }
            }

            // 3. F8 Console Commands Cheatsheet
            item(key = "commands_card") {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Terminal,
                                contentDescription = null,
                                tint = ext.signalGood,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = strings.commandsTitle, style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            text = strings.commandsDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        ConsoleCommands.forEach { item ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(MaterialTheme.shapes.small)
                                    .clickable {
                                        clipboard.setText(AnnotatedString(item.command))
                                        Toast.makeText(context, strings.copiedFeedback, Toast.LENGTH_SHORT).show()
                                    },
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                shape = MaterialTheme.shapes.small,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                            Text(
                                                text = item.command,
                                                style = MaterialTheme.typography.labelLarge.copy(
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                ),
                                                color = ext.cyanAccent,
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = if (isPersianUi) item.descriptionFa else item.descriptionEn,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Filled.ContentCopy,
                                        contentDescription = strings.copyIpPort,
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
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

@Composable
private fun DiagnosticResultRow(
    label: String,
    ok: Boolean,
    detail: String,
) {
    val ext = LocalMtaExtendedColors.current
    val color = if (ok) ext.signalGood else ext.signalBad

    Surface(
        color = color.copy(alpha = 0.12f),
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, color.copy(alpha = 0.4f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = if (ok) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(18.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(text = label, style = MaterialTheme.typography.labelMedium)
                Text(text = detail, style = MaterialTheme.typography.bodySmall, color = color)
            }
        }
    }
}
