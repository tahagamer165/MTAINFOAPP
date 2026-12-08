package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.NetworkPing
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.MtaServer
import com.example.ui.components.AddCustomServerDialog
import com.example.ui.components.ServerListCard
import com.example.ui.strings.LocalAppStrings
import com.example.ui.viewmodel.BrowserUiState

@Composable
fun FavoritesScreen(
    state: BrowserUiState,
    onServerClick: (MtaServer) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onRemoveCustomServer: (String) -> Unit,
    onPingAllFavorites: () -> Unit,
    onAddCustomServer: (ip: String, port: Int, alias: String, onFinished: (Boolean) -> Unit) -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    var showAddDialog by remember { mutableStateOf(false) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "favorites_header") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = strings.favoritesTitle,
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    Text(
                        text = strings.favoritesSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = { showAddDialog = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("add_custom_server_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.addCustomServerBtn)
                        }

                        FilledTonalButton(
                            onClick = onPingAllFavorites,
                            enabled = !state.isPingingBatch && state.favoriteServers.isNotEmpty(),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("ping_favorites_button"),
                        ) {
                            if (state.isPingingBatch) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.NetworkPing,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.refreshFavoritesUdp)
                        }
                    }
                }
            }

            if (state.favoriteServers.isEmpty()) {
                item(key = "empty_favorites") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_empty_radar_1796686318843),
                            contentDescription = strings.emptyFavoritesTitle,
                            modifier = Modifier
                                .fillMaxWidth(0.7f)
                                .height(165.dp)
                                .clip(MaterialTheme.shapes.large),
                            contentScale = ContentScale.Crop,
                        )
                        Text(
                            text = strings.emptyFavoritesTitle,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = strings.emptyFavoritesDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                items(
                    items = state.favoriteServers,
                    key = { it.id },
                ) { server ->
                    ServerListCard(
                        server = server,
                        onClick = { onServerClick(server) },
                        onToggleFavorite = { onToggleFavorite(server.id) },
                        onRemoveCustom = if (server.isCustom) {
                            { onRemoveCustomServer(server.id) }
                        } else null,
                    )
                }
            }
        }
    }

    if (showAddDialog) {
        AddCustomServerDialog(
            onDismiss = { showAddDialog = false },
            onConfirm = { ip, port, alias ->
                onAddCustomServer(ip, port, alias) {
                    showAddDialog = false
                }
            },
        )
    }
}
