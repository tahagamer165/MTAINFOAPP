package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.UserPreferences
import com.example.data.model.AppLanguage
import com.example.data.model.GamemodeStat
import com.example.data.model.HttpPortCheckResult
import com.example.data.model.MtaServer
import com.example.data.model.MtaServerDetails
import com.example.data.model.NetworkAnalytics
import com.example.data.model.ServerFilter
import com.example.data.model.ServerSort
import com.example.data.model.VersionStat
import com.example.data.repository.MtaRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class BrowserUiState(
    val isRefreshing: Boolean = false,
    val isPingingBatch: Boolean = false,
    val errorMessage: String? = null,
    val searchQuery: String = "",
    val selectedFilter: ServerFilter = ServerFilter.ALL,
    val selectedSort: ServerSort = ServerSort.PLAYERS_DESC,
    val servers: List<MtaServer> = emptyList(),
    val favoriteServers: List<MtaServer> = emptyList(),
    val totalOnlinePlayers: Int = 0,
    val totalActiveServers: Int = 0,
    val persianServersCount: Int = 0,
    val analytics: NetworkAnalytics = NetworkAnalytics(),
    val preferences: UserPreferences = UserPreferences(),
)

data class ServerInspectorUiState(
    val server: MtaServer? = null,
    val details: MtaServerDetails? = null,
    val isQuerying: Boolean = false,
    val queryError: String? = null,
    val playerSearchQuery: String = "",
    val pingHistory: List<Int> = emptyList(),
)

data class PortDiagnosticUiState(
    val hostInput: String = "",
    val gamePortInput: String = "22003",
    val httpPortInput: String = "22005",
    val isTesting: Boolean = false,
    val udpPingMs: Int? = null,
    val udpServerName: String? = null,
    val udpError: String? = null,
    val httpResult: HttpPortCheckResult? = null,
    val colorPreviewInput: String = "#FF8A00[IR] #FFFFFFLosSantos #00E5FFPro",
)

class MainViewModel(
    private val repository: MtaRepository,
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    private val _selectedFilter = MutableStateFlow(ServerFilter.ALL)
    private val _selectedSort = MutableStateFlow(ServerSort.PLAYERS_DESC)
    private val _isRefreshing = MutableStateFlow(false)
    private val _isPingingBatch = MutableStateFlow(false)
    private val _errorMessage = MutableStateFlow<String?>(null)

    private val _inspectorState = MutableStateFlow(ServerInspectorUiState())
    val inspectorState: StateFlow<ServerInspectorUiState> = _inspectorState.asStateFlow()

    private val _diagnosticState = MutableStateFlow(PortDiagnosticUiState())
    val diagnosticState: StateFlow<PortDiagnosticUiState> = _diagnosticState.asStateFlow()

    private var inspectorAutoPingJob: Job? = null

    val browserState: StateFlow<BrowserUiState> = combine(
        repository.serversFlow,
        repository.preferencesFlow,
        _searchQuery,
        _selectedFilter,
        _selectedSort,
        _isRefreshing,
        _isPingingBatch,
        _errorMessage,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val allServers = values[0] as List<MtaServer>
        val prefs = values[1] as UserPreferences
        val query = values[2] as String
        val filter = values[3] as ServerFilter
        val sort = values[4] as ServerSort
        val refreshing = values[5] as Boolean
        val pinging = values[6] as Boolean
        val error = values[7] as String?

        val filtered = filterAndSortServers(
            allServers = allServers,
            query = query,
            filter = filter,
            sort = sort,
            hideEmpty = prefs.hideEmptyServers,
        )

        val favorites = allServers.filter { it.isFavorite || it.isCustom }
            .sortedByDescending { it.players }

        val analytics = computeAnalytics(allServers)

        BrowserUiState(
            isRefreshing = refreshing,
            isPingingBatch = pinging,
            errorMessage = error,
            searchQuery = query,
            selectedFilter = filter,
            selectedSort = sort,
            servers = filtered,
            favoriteServers = favorites,
            totalOnlinePlayers = analytics.totalPlayers,
            totalActiveServers = analytics.totalServers,
            persianServersCount = analytics.persianServers,
            analytics = analytics,
            preferences = prefs,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = BrowserUiState(isRefreshing = true),
    )

    init {
        refreshMasterList()
    }

    fun refreshMasterList() {
        if (_isRefreshing.value) return
        viewModelScope.launch {
            _isRefreshing.value = true
            _errorMessage.value = null
            val result = repository.refreshMasterList()
            result.onFailure { err ->
                _errorMessage.value = err.message ?: "Network error"
            }
            _isRefreshing.value = false
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectFilter(filter: ServerFilter) {
        _selectedFilter.value = filter
    }

    fun selectSort(sort: ServerSort) {
        _selectedSort.value = sort
    }

    fun pingTopVisibleServers() {
        if (_isPingingBatch.value) return
        val targets = browserState.value.servers.take(15)
        if (targets.isEmpty()) return
        viewModelScope.launch {
            _isPingingBatch.value = true
            repository.pingServersBatch(targets)
            _isPingingBatch.value = false
        }
    }

    fun pingAllFavorites() {
        if (_isPingingBatch.value) return
        val targets = browserState.value.favoriteServers
        if (targets.isEmpty()) return
        viewModelScope.launch {
            _isPingingBatch.value = true
            repository.pingServersBatch(targets)
            _isPingingBatch.value = false
        }
    }

    fun toggleFavorite(serverId: String) {
        viewModelScope.launch {
            repository.toggleFavorite(serverId)
            val currentInspected = _inspectorState.value.server
            if (currentInspected?.id == serverId) {
                _inspectorState.update { state ->
                    state.copy(server = state.server?.copy(isFavorite = !state.server.isFavorite))
                }
            }
        }
    }

    fun addCustomServer(ip: String, port: Int, label: String, onFinished: (Boolean) -> Unit) {
        viewModelScope.launch {
            val result = repository.addCustomServer(ip, port, label)
            onFinished(result.isSuccess)
        }
    }

    fun removeCustomServer(serverId: String) {
        viewModelScope.launch {
            repository.removeCustomServer(serverId)
        }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            repository.setLanguage(language)
        }
    }

    fun setHideEmptyServers(hide: Boolean) {
        viewModelScope.launch {
            repository.setHideEmptyServers(hide)
        }
    }

    fun setAutoPingMonitor(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAutoPingMonitor(enabled)
        }
    }

    fun openServerInspector(ip: String, port: Int) {
        inspectorAutoPingJob?.cancel()
        val id = "$ip:$port"
        viewModelScope.launch {
            val cached = repository.getCachedServer(id)
                ?: browserState.value.servers.firstOrNull { it.id == id }
                ?: MtaServer(
                    id = id,
                    name = id,
                    cleanName = id,
                    ip = ip,
                    port = port,
                    httpPort = port + 2,
                    players = 0,
                    maxPlayers = 0,
                    gamemode = "MTA:SA",
                    mapName = "San Andreas",
                    version = "1.6",
                    passworded = false,
                )

            _inspectorState.value = ServerInspectorUiState(
                server = cached,
                isQuerying = true,
                pingHistory = cached.lastPingMs?.let { listOf(it) } ?: emptyList(),
            )
            queryInspectorOnce(ip, port)

            if (browserState.value.preferences.autoPingMonitor) {
                inspectorAutoPingJob = viewModelScope.launch {
                    while (isActive) {
                        delay(4000)
                        queryInspectorOnce(ip, port, silent = true)
                    }
                }
            }
        }
    }

    fun refreshInspectorNow() {
        val server = _inspectorState.value.server ?: return
        viewModelScope.launch {
            _inspectorState.update { it.copy(isQuerying = true, queryError = null) }
            queryInspectorOnce(server.ip, server.port)
        }
    }

    fun updateInspectorPlayerSearch(query: String) {
        _inspectorState.update { it.copy(playerSearchQuery = query) }
    }

    fun stopInspectorMonitor() {
        inspectorAutoPingJob?.cancel()
        inspectorAutoPingJob = null
    }

    private suspend fun queryInspectorOnce(ip: String, port: Int, silent: Boolean = false) {
        val result = repository.queryServerLive(ip, port)
        result.onSuccess { details ->
            _inspectorState.update { current ->
                val updatedHistory = (current.pingHistory + details.pingMs).takeLast(20)
                val updatedServer = current.server?.copy(
                    name = details.serverName,
                    players = details.playerCount,
                    maxPlayers = details.maxPlayers,
                    gamemode = details.gamemode,
                    mapName = details.mapName,
                    version = details.version,
                    passworded = details.passworded,
                    lastPingMs = details.pingMs,
                    isOnline = true,
                )
                current.copy(
                    server = updatedServer,
                    details = details,
                    isQuerying = false,
                    queryError = null,
                    pingHistory = updatedHistory,
                )
            }
        }.onFailure { err ->
            _inspectorState.update { current ->
                current.copy(
                    isQuerying = false,
                    queryError = if (silent && current.details != null) null else (err.message ?: "UDP Timeout"),
                )
            }
        }
    }

    fun updateDiagnosticHost(host: String) {
        _diagnosticState.update { it.copy(hostInput = host) }
    }

    fun updateDiagnosticGamePort(port: String) {
        _diagnosticState.update { it.copy(gamePortInput = port) }
    }

    fun updateDiagnosticHttpPort(port: String) {
        _diagnosticState.update { it.copy(httpPortInput = port) }
    }

    fun updateColorPreview(text: String) {
        _diagnosticState.update { it.copy(colorPreviewInput = text) }
    }

    fun runPortDiagnostics() {
        val state = _diagnosticState.value
        val host = state.hostInput.trim()
        val gamePort = state.gamePortInput.trim().toIntOrNull() ?: 22003
        val httpPort = state.httpPortInput.trim().toIntOrNull() ?: (gamePort + 2)
        if (host.isEmpty()) return

        viewModelScope.launch {
            _diagnosticState.update {
                it.copy(
                    isTesting = true,
                    udpPingMs = null,
                    udpServerName = null,
                    udpError = null,
                    httpResult = null,
                )
            }

            val udpResult = repository.queryServerLive(host, gamePort)
            val httpResult = repository.checkHttpDownloadPort(host, httpPort)

            _diagnosticState.update { current ->
                current.copy(
                    isTesting = false,
                    udpPingMs = udpResult.getOrNull()?.pingMs,
                    udpServerName = udpResult.getOrNull()?.serverName,
                    udpError = udpResult.exceptionOrNull()?.message,
                    httpResult = httpResult,
                )
            }
        }
    }

    private fun filterAndSortServers(
        allServers: List<MtaServer>,
        query: String,
        filter: ServerFilter,
        sort: ServerSort,
        hideEmpty: Boolean,
    ): List<MtaServer> {
        val trimmedQuery = query.trim().lowercase()
        val filtered = allServers.filter { server ->
            if (hideEmpty && server.players <= 0) return@filter false

            val matchesFilter = when (filter) {
                ServerFilter.ALL -> true
                ServerFilter.POPULATED -> server.players >= 20
                ServerFilter.IRANIAN -> server.isPersian
                ServerFilter.ROLEPLAY -> {
                    server.gamemode.contains("rp", true) ||
                        server.gamemode.contains("roleplay", true) ||
                        server.cleanName.contains("roleplay", true) ||
                        server.cleanName.contains(" rp", true)
                }
                ServerFilter.FREEROAM -> {
                    server.gamemode.contains("freeroam", true) ||
                        server.gamemode.contains("play", true) ||
                        server.cleanName.contains("freeroam", true)
                }
                ServerFilter.RACE_DRIFT -> {
                    server.gamemode.contains("race", true) ||
                        server.gamemode.contains("drift", true) ||
                        server.gamemode.contains("stunt", true) ||
                        server.cleanName.contains("drift", true)
                }
                ServerFilter.DAYZ -> {
                    server.gamemode.contains("dayz", true) ||
                        server.gamemode.contains("zombie", true) ||
                        server.cleanName.contains("dayz", true)
                }
                ServerFilter.UNLOCKED -> !server.passworded
            }

            if (!matchesFilter) return@filter false
            if (trimmedQuery.isEmpty()) return@filter true

            server.cleanName.lowercase().contains(trimmedQuery) ||
                server.ip.lowercase().contains(trimmedQuery) ||
                server.gamemode.lowercase().contains(trimmedQuery) ||
                server.mapName.lowercase().contains(trimmedQuery)
        }

        return when (sort) {
            ServerSort.PLAYERS_DESC -> filtered.sortedWith(
                compareByDescending<MtaServer> { it.players }.thenByDescending { it.maxPlayers }
            )
            ServerSort.FILL_DESC -> filtered.sortedByDescending { it.fillRatio }
            ServerSort.NAME_ASC -> filtered.sortedBy { it.cleanName.lowercase() }
            ServerSort.PING_ASC -> filtered.sortedWith(
                compareBy<MtaServer> { it.lastPingMs ?: Int.MAX_VALUE }.thenByDescending { it.players }
            )
        }
    }

    private fun computeAnalytics(servers: List<MtaServer>): NetworkAnalytics {
        if (servers.isEmpty()) return NetworkAnalytics()

        val totalPlayers = servers.sumOf { it.players }
        val totalSlots = servers.sumOf { it.maxPlayers }
        val persianList = servers.filter { it.isPersian }

        val modeBuckets = linkedMapOf<String, MutableList<MtaServer>>()
        for (server in servers) {
            val normalized = normalizeGamemode(server.gamemode, server.cleanName)
            modeBuckets.getOrPut(normalized) { mutableListOf() }.add(server)
        }

        val gamemodeStats = modeBuckets.entries
            .map { (mode, list) ->
                val players = list.sumOf { it.players }
                GamemodeStat(
                    name = mode,
                    serverCount = list.size,
                    playerCount = players,
                    share = if (totalPlayers > 0) players.toFloat() / totalPlayers.toFloat() else 0f,
                )
            }
            .sortedByDescending { it.playerCount }
            .take(6)

        val versionStats = servers
            .groupBy { it.version.substringBefore("-").trim().ifBlank { "1.6" } }
            .map { (ver, list) -> VersionStat(version = ver, serverCount = list.size) }
            .sortedByDescending { it.serverCount }
            .take(5)

        val topServers = servers
            .sortedByDescending { it.players }
            .take(8)

        return NetworkAnalytics(
            totalServers = servers.size,
            totalPlayers = totalPlayers,
            totalSlots = totalSlots,
            persianServers = persianList.size,
            persianPlayers = persianList.sumOf { it.players },
            gamemodeBreakdown = gamemodeStats,
            versionBreakdown = versionStats,
            topServers = topServers,
        )
    }

    private fun normalizeGamemode(gamemode: String, cleanName: String): String {
        val combined = "$gamemode $cleanName".lowercase()
        return when {
            "roleplay" in combined || " rp" in combined || gamemode.equals("rp", true) -> "Roleplay"
            "freeroam" in combined || gamemode.equals("play", true) -> "Freeroam"
            "dayz" in combined || "zombie" in combined -> "DayZ / Survival"
            "race" in combined || "drift" in combined || "stunt" in combined -> "Race & Drift"
            "tdm" in combined || "gang" in combined || "war" in combined || "pvp" in combined -> "TDM / Gangwar"
            "tactics" in combined || "arena" in combined -> "Tactics / Arena"
            else -> gamemode.take(18).ifBlank { "Custom" }
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopInspectorMonitor()
    }

    class Factory(private val repository: MtaRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(repository) as T
        }
    }
}
