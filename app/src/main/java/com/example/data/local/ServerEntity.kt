package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.MtaServer

@Entity(tableName = "cached_servers")
data class ServerEntity(
    @PrimaryKey val id: String,
    val name: String,
    val cleanName: String,
    val ip: String,
    val port: Int,
    val httpPort: Int,
    val players: Int,
    val maxPlayers: Int,
    val gamemode: String,
    val mapName: String,
    val version: String,
    val passworded: Boolean,
    val lastPingMs: Int?,
    val isOnline: Boolean,
    val isPersian: Boolean,
    val updatedAt: Long,
) {
    fun toDomain(isFavorite: Boolean, isCustom: Boolean): MtaServer =
        MtaServer(
            id = id,
            name = name,
            cleanName = cleanName,
            ip = ip,
            port = port,
            httpPort = httpPort,
            players = players,
            maxPlayers = maxPlayers,
            gamemode = gamemode,
            mapName = mapName,
            version = version,
            passworded = passworded,
            lastPingMs = lastPingMs,
            isOnline = isOnline,
            isPersian = isPersian,
            isFavorite = isFavorite,
            isCustom = isCustom,
            updatedAt = updatedAt,
        )

    companion object {
        fun fromDomain(server: MtaServer): ServerEntity =
            ServerEntity(
                id = server.id,
                name = server.name,
                cleanName = server.cleanName,
                ip = server.ip,
                port = server.port,
                httpPort = server.httpPort,
                players = server.players,
                maxPlayers = server.maxPlayers,
                gamemode = server.gamemode,
                mapName = server.mapName,
                version = server.version,
                passworded = server.passworded,
                lastPingMs = server.lastPingMs,
                isOnline = server.isOnline,
                isPersian = server.isPersian,
                updatedAt = server.updatedAt,
            )
    }
}
