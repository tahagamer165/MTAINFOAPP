package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface ServerDao {
    @Query("SELECT * FROM cached_servers ORDER BY players DESC")
    fun observeAllServers(): Flow<List<ServerEntity>>

    @Query("SELECT * FROM cached_servers WHERE id = :id LIMIT 1")
    suspend fun getServerById(id: String): ServerEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(servers: List<ServerEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(server: ServerEntity)

    @Query("DELETE FROM cached_servers WHERE id NOT IN (:keepIds)")
    suspend fun deleteStaleServers(keepIds: List<String>)

    @Query("DELETE FROM cached_servers")
    suspend fun clearAll()

    @Query(
        "UPDATE cached_servers SET players = :players, maxPlayers = :maxPlayers, " +
            "name = :name, cleanName = :cleanName, gamemode = :gamemode, mapName = :mapName, " +
            "version = :version, passworded = :passworded, lastPingMs = :pingMs, " +
            "isOnline = 1, updatedAt = :updatedAt WHERE id = :id"
    )
    suspend fun updateLiveStatus(
        id: String,
        players: Int,
        maxPlayers: Int,
        name: String,
        cleanName: String,
        gamemode: String,
        mapName: String,
        version: String,
        passworded: Boolean,
        pingMs: Int,
        updatedAt: Long,
    )

    @Transaction
    suspend fun replaceMasterSnapshot(servers: List<ServerEntity>) {
        // Preserve known ping latencies across refreshes
        clearAll()
        upsertAll(servers)
    }
}
