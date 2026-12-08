package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.model.MtaPlayer
import com.example.ui.components.BadgePill
import com.example.ui.components.MtaColoredText
import com.example.ui.components.PingBadge
import com.example.ui.components.PingSparklineCanvas
import com.example.ui.strings.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalMtaExtendedColors
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.viewmodel.ServerInspectorUiState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ServerInspectorScreen(
    state: ServerInspectorUiState,
    onBack: () -> Unit,
    onRefreshNow: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onPlayerSearchChange: (String) -> Unit,
    onDisposeCleanup: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val ext = LocalMtaExtendedColors.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    BackHandler(onBack = onBack)

    DisposableEffect(Unit) {
        onDispose { onDisposeCleanup() }
    }

    val server = state.server
    val details = state.details
    val filteredPlayers = remember(details?.players, state.playerSearchQuery) {
        val list = details?.players.orEmpty()
        val q = state.playerSearchQuery.trim().lowercase()
        if (q.isEmpty()) list else list.filter { it.cleanName.lowercase().contains(q) }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = strings.serverInspectorTitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("inspector_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = strings.backLabel,
                        )
                    }
                },
                actions = {
                    if (server != null) {
                        IconButton(
                            onClick = { onToggleFavorite(server.id) },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Icon(
                                imageVector = if (server.isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                contentDescription = "Favorite",
                                tint = if (server.isFavorite) ext.gold else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    IconButton(
                        onClick = onRefreshNow,
                        enabled = !state.isQuerying,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("inspector_refresh_button"),
                    ) {
                        if (state.isQuerying) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = strings.liveUdpQueryBtn,
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { innerPadding ->
        if (server == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        val playerCount = details?.playerCount ?: server.players
        val maxPlayers = details?.maxPlayers ?: server.maxPlayers
        val fillRatio = if (maxPlayers > 0) (playerCount.toFloat() / maxPlayers.toFloat()).coerceIn(0f, 1f) else 0f

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Server Hero Header Card
                item(key = "header_card") {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            MtaColoredText(
                                rawText = details?.serverName ?: server.name,
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 3,
                            )

                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    text = "${server.ip}:${server.port}  •  ASE:${server.asePort}  •  HTTP:${server.httpPort}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                    ),
                                    color = ext.cyanAccent,
                                )
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                BadgePill(
                                    text = details?.gamemode ?: server.gamemode,
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                                BadgePill(
                                    text = details?.mapName ?: server.mapName,
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                BadgePill(
                                    text = "MTA ${details?.version ?: server.version}",
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                val locked = details?.passworded ?: server.passworded
                                Surface(
                                    color = if (locked) ext.signalWarn.copy(alpha = 0.16f) else ext.signalGood.copy(alpha = 0.16f),
                                    shape = MaterialTheme.shapes.small,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = if (locked) Icons.Filled.Lock else Icons.Filled.LockOpen,
                                            contentDescription = null,
                                            modifier = Modifier.size(13.dp),
                                            tint = if (locked) ext.signalWarn else ext.signalGood,
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = if (locked) strings.passwordProtected else strings.openServer,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (locked) ext.signalWarn else ext.signalGood,
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Filled.Group,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                        Text(
                                            text = "$playerCount / $maxPlayers",
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontFamily = SpaceGroteskFontFamily,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                        )
                                    }
                                }
                                val latestPing = state.pingHistory.lastOrNull() ?: server.lastPingMs
                                if (latestPing != null) {
                                    PingBadge(pingMs = latestPing)
                                }
                            }

                            LinearProgressIndicator(
                                progress = { fillRatio },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(MaterialTheme.shapes.small),
                            )

                            // Quick actions grid
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Button(
                                    onClick = {
                                        val uri = server.connectUri
                                        try {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri)))
                                        } catch (_: Exception) {
                                            clipboard.setText(AnnotatedString(uri))
                                            Toast.makeText(context, strings.launchFailedFeedback, Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("launch_mtasa_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(strings.launchMtaUri)
                                }

                                FilledTonalButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString("${server.ip}:${server.port}"))
                                        Toast.makeText(context, strings.copiedFeedback, Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ContentCopy,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(strings.copyIpPort)
                                }

                                OutlinedButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(server.connectUri))
                                        Toast.makeText(context, strings.copiedFeedback, Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Link,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(strings.copyConnectUri)
                                }

                                OutlinedButton(
                                    onClick = {
                                        val shareText = "${server.cleanName}\nIP: ${server.ip}:${server.port}\nPlayers: $playerCount/$maxPlayers\nJoin: ${server.connectUri}"
                                        val intent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, shareText)
                                        }
                                        context.startActivity(Intent.createChooser(intent, strings.shareServer))
                                    },
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Share,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(strings.shareServer)
                                }
                            }
                        }
                    }
                }

                // UDP Timeout Warning if unreachable
                if (state.queryError != null) {
                    item(key = "udp_warning") {
                        Surface(
                            color = ext.signalWarn.copy(alpha = 0.14f),
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(1.dp, ext.signalWarn.copy(alpha = 0.45f)),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.WarningAmber,
                                    contentDescription = null,
                                    tint = ext.signalWarn,
                                )
                                Text(
                                    text = strings.udpOfflineWarning,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                // Live Latency Sparkline Monitor
                item(key = "latency_monitor") {
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = strings.liveLatencyMonitor,
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                if (state.pingHistory.isNotEmpty()) {
                                    val min = state.pingHistory.minOrNull() ?: 0
                                    val avg = state.pingHistory.average().toInt()
                                    val max = state.pingHistory.maxOrNull() ?: 0
                                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                        Text(
                                            text = "min ${min}ms • avg ${avg}ms • max ${max}ms",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                            PingSparklineCanvas(samples = state.pingHistory)
                        }
                    }
                }

                // Online Players Section Header + Search
                item(key = "players_header") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${strings.onlinePlayersListTitle} (${details?.players?.size ?: 0})",
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                        if ((details?.players?.size ?: 0) > 0) {
                            OutlinedTextField(
                                value = state.playerSearchQuery,
                                onValueChange = onPlayerSearchChange,
                                placeholder = { Text(strings.searchPlayersHint) },
                                leadingIcon = {
                                    Icon(Icons.Filled.Search, contentDescription = strings.searchPlayersHint)
                                },
                                singleLine = true,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("player_search_input"),
                            )
                        }
                    }
                }

                if (filteredPlayers.isEmpty()) {
                    item(key = "no_players") {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = if (state.isQuerying) strings.queryingUdp else strings.noPlayersVisible,
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text = strings.noPlayersVisibleDesc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                } else {
                    items(
                        items = filteredPlayers,
                        key = { idx -> "${idx.cleanName}_${idx.ping}_${idx.score}_${idx.time}" },
                    ) { player ->
                        PlayerRosterRow(player = player)
                    }
                }

                // Server Rules / ASE Variables
                item(key = "rules_section") {
                    val rulesMap = details?.rules.orEmpty()
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = strings.serverRulesTitle,
                                style = MaterialTheme.typography.titleSmall,
                            )
                            if (rulesMap.isEmpty()) {
                                Text(
                                    text = strings.noRulesExposed,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                rulesMap.entries.forEachIndexed { idx, (key, value) ->
                                    if (idx > 0) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = key,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ext.cyanAccent,
                                            modifier = Modifier.weight(0.42f),
                                        )
                                        Text(
                                            text = value.ifBlank { "-" },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(0.58f),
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

@Composable
private fun PlayerRosterRow(player: MtaPlayer) {
    val strings = LocalAppStrings.current
    val ext = LocalMtaExtendedColors.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                MtaColoredText(
                    rawText = player.name,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                )
                if (player.team.isNotBlank()) {
                    Text(
                        text = "${strings.playerTeamPrefix} ${player.team}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${player.score}",
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = SpaceGroteskFontFamily),
                    )
                    Text(
                        text = strings.playerScoreCol,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val pingColor = when {
                    player.ping <= 0 -> MaterialTheme.colorScheme.onSurfaceVariant
                    player.ping < 80 -> ext.signalGood
                    player.ping < 160 -> ext.signalWarn
                    else -> ext.signalBad
                }
                Surface(
                    color = pingColor.copy(alpha = 0.14f),
                    shape = MaterialTheme.shapes.small,
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            text = "${player.ping} ms",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = pingColor,
                        )
                    }
                }
            }
        }
    }
}
