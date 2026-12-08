package com.example.data.repository

import com.example.data.local.CustomServerPin
import com.example.data.local.ServerDao
import com.example.data.local.ServerEntity
import com.example.data.local.UserPreferences
import com.example.data.local.UserPreferencesRepository
import com.example.data.model.AppLanguage
import com.example.data.model.HttpPortCheckResult
import com.example.data.model.MtaServer
import com.example.data.model.MtaServerDetails
import com.example.data.model.MtaTextParser
import com.example.data.network.MtaAseUdpClient
import com.example.data.network.MtaMasterApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

class MtaRepository(
    private val serverDao: ServerDao,
    private val preferencesRepository: UserPreferencesRepository,
    private val masterApi: MtaMasterApi = MtaMasterApi(),
    private val aseClient: MtaAseUdpClient = MtaAseUdpClient(),
) {

    val preferencesFlow: Flow<UserPreferences> = preferencesRepository.preferencesFlow

    val serversFlow: Flow<List<MtaServer>> = combine(
        serverDao.observeAllServers(),
        preferencesRepository.preferencesFlow,
    ) { entities, prefs ->
        val customIds = prefs.customServers.map { it.id }.toSet()
        val favIds = prefs.favoriteServerIds
        val entityMap = entities.associateBy { it.id }

        val mapped = entities.map { entity ->
            entity.toDomain(
                isFavorite = entity.id in favIds,
                isCustom = entity.id in customIds,
            )
        }.toMutableList()

        // Ensure custom pinned servers not yet in master list still appear cleanly
        for (pin in prefs.customServers) {
            if (pin.id !in entityMap) {
                mapped += MtaServer(
                    id = pin.id,
                    name = pin.label,
                    cleanName = MtaTextParser.stripMtaColors(pin.label).ifBlank { pin.id },
                    ip = pin.ip,
                    port = pin.port,
                    httpPort = pin.port + 2,
                    players = 0,
                    maxPlayers = 0,
                    gamemode = "Custom UDP",
                    mapName = "San Andreas",
                    version = "1.6",
                    passworded = false,
                    lastPingMs = null,
                    isOnline = false,
                    isPersian = MtaTextParser.isPersianServer(pin.label, ""),
                    isFavorite = pin.id in favIds,
                    isCustom = true,
                )
            }
        }
        mapped
    }

    suspend fun refreshMasterList(): Result<Int> {
        val existingPings = serverDao.observeAllServers().first()
            .mapNotNull { entity -> entity.lastPingMs?.let { entity.id to it } }
            .toMap()

        val result = masterApi.fetchMasterServerList()
        result.onSuccess { servers ->
            val entities = servers.map { server ->
                ServerEntity.fromDomain(
                    server.copy(lastPingMs = existingPings[server.id])
                )
            }
            serverDao.replaceMasterSnapshot(entities)
        }
        return result.map { it.size }
    }

    suspend fun queryServerLive(ip: String, port: Int): Result<MtaServerDetails> {
        val result = aseClient.queryServer(ip, port)
        result.onSuccess { details ->
            val id = "$ip:$port"
            val existing = serverDao.getServerById(id)
            val clean = MtaTextParser.stripMtaColors(details.serverName).ifBlank { id }
            if (existing != null) {
                serverDao.updateLiveStatus(
                    id = id,
                    players = details.playerCount,
                    maxPlayers = details.maxPlayers,
                    name = details.serverName,
                    cleanName = clean,
                    gamemode = details.gamemode,
                    mapName = details.mapName,
                    version = details.version,
                    passworded = details.passworded,
                    pingMs = details.pingMs,
                    updatedAt = details.queriedAt,
                )
            } else {
                serverDao.upsert(
                    ServerEntity(
                        id = id,
                        name = details.serverName,
                        cleanName = clean,
                        ip = ip,
                        port = port,
                        httpPort = port + 2,
                        players = details.playerCount,
                        maxPlayers = details.maxPlayers,
                        gamemode = details.gamemode,
                        mapName = details.mapName,
                        version = details.version,
                        passworded = details.passworded,
                        lastPingMs = details.pingMs,
                        isOnline = true,
                        isPersian = MtaTextParser.isPersianServer(details.serverName, details.gamemode),
                        updatedAt = details.queriedAt,
                    )
                )
            }
        }
        return result
    }

    suspend fun pingServersBatch(servers: List<MtaServer>) = coroutineScope {
        val semaphore = Semaphore(8)
        servers.map { server ->
            async {
                semaphore.withPermit {
                    queryServerLive(server.ip, server.port)
                }
            }
        }.awaitAll()
    }

    suspend fun addCustomServer(ip: String, port: Int, customLabel: String?): Result<MtaServerDetails> {
        val cleanIp = ip.trim()
        val liveResult = queryServerLive(cleanIp, port)
        val label = liveResult.getOrNull()?.serverName
            ?: customLabel?.takeIf { it.isNotBlank() }
            ?: "$cleanIp:$port"
        preferencesRepository.addCustomServer(
            CustomServerPin(ip = cleanIp, port = port, label = label)
        )
        return liveResult
    }

    suspend fun removeCustomServer(serverId: String) =
        preferencesRepository.removeCustomServer(serverId)

    suspend fun toggleFavorite(serverId: String) =
        preferencesRepository.toggleFavorite(serverId)

    suspend fun setLanguage(language: AppLanguage) =
        preferencesRepository.setLanguage(language)

    suspend fun setHideEmptyServers(hide: Boolean) =
        preferencesRepository.setHideEmptyServers(hide)

    suspend fun setAutoPingMonitor(enabled: Boolean) =
        preferencesRepository.setAutoPingMonitor(enabled)

    suspend fun checkHttpDownloadPort(host: String, httpPort: Int): HttpPortCheckResult =
        aseClient.checkHttpDownloadPort(host, httpPort)

    suspend fun getCachedServer(serverId: String): MtaServer? {
        val prefs = preferencesRepository.preferencesFlow.first()
        val customIds = prefs.customServers.map { it.id }.toSet()
        val entity = serverDao.getServerById(serverId)
        if (entity != null) {
            return entity.toDomain(
                isFavorite = entity.id in prefs.favoriteServerIds,
                isCustom = entity.id in customIds,
            )
        }
        val pin = prefs.customServers.firstOrNull { it.id == serverId } ?: return null
        return MtaServer(
            id = pin.id,
            name = pin.label,
            cleanName = MtaTextParser.stripMtaColors(pin.label).ifBlank { pin.id },
            ip = pin.ip,
            port = pin.port,
            httpPort = pin.port + 2,
            players = 0,
            maxPlayers = 0,
            gamemode = "Custom UDP",
            mapName = "San Andreas",
            version = "1.6",
            passworded = false,
            lastPingMs = null,
            isOnline = false,
            isPersian = MtaTextParser.isPersianServer(pin.label, ""),
            isFavorite = pin.id in prefs.favoriteServerIds,
            isCustom = true,
        )
    }
}
