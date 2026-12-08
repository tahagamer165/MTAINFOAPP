package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "mta_radar_prefs")

data class CustomServerPin(
    val ip: String,
    val port: Int,
    val label: String,
) {
    val id: String get() = "$ip:$port"

    fun serialize(): String = "$ip|$port|${label.replace("|", " ")}"

    companion object {
        fun deserialize(raw: String): CustomServerPin? {
            val parts = raw.split("|", limit = 3)
            if (parts.size < 2) return null
            val ip = parts[0].trim()
            val port = parts[1].trim().toIntOrNull() ?: return null
            val label = parts.getOrNull(2)?.takeIf { it.isNotBlank() } ?: "$ip:$port"
            return CustomServerPin(ip = ip, port = port, label = label)
        }
    }
}

data class UserPreferences(
    val language: AppLanguage = AppLanguage.FA,
    val favoriteServerIds: Set<String> = emptySet(),
    val customServers: List<CustomServerPin> = emptyList(),
    val hideEmptyServers: Boolean = false,
    val autoPingMonitor: Boolean = true,
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val FAVORITES = stringSetPreferencesKey("favorite_server_ids")
        val CUSTOM_SERVERS = stringSetPreferencesKey("custom_server_pins")
        val HIDE_EMPTY = booleanPreferencesKey("hide_empty_servers")
        val AUTO_PING = booleanPreferencesKey("auto_ping_monitor")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val lang = AppLanguage.fromCode(prefs[Keys.LANGUAGE])
        val favorites = prefs[Keys.FAVORITES] ?: emptySet()
        val customRaw = prefs[Keys.CUSTOM_SERVERS] ?: emptySet()
        val customServers = customRaw.mapNotNull { CustomServerPin.deserialize(it) }
        UserPreferences(
            language = lang,
            favoriteServerIds = favorites,
            customServers = customServers,
            hideEmptyServers = prefs[Keys.HIDE_EMPTY] ?: false,
            autoPingMonitor = prefs[Keys.AUTO_PING] ?: true,
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LANGUAGE] = language.code
        }
    }

    suspend fun toggleFavorite(serverId: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITES] ?: emptySet()
            prefs[Keys.FAVORITES] = if (serverId in current) {
                current - serverId
            } else {
                current + serverId
            }
        }
    }

    suspend fun addCustomServer(pin: CustomServerPin) {
        context.dataStore.edit { prefs ->
            val currentCustom = (prefs[Keys.CUSTOM_SERVERS] ?: emptySet())
                .filterNot { CustomServerPin.deserialize(it)?.id == pin.id }
                .toSet()
            prefs[Keys.CUSTOM_SERVERS] = currentCustom + pin.serialize()

            val currentFavs = prefs[Keys.FAVORITES] ?: emptySet()
            prefs[Keys.FAVORITES] = currentFavs + pin.id
        }
    }

    suspend fun removeCustomServer(serverId: String) {
        context.dataStore.edit { prefs ->
            val currentCustom = (prefs[Keys.CUSTOM_SERVERS] ?: emptySet())
                .filterNot { CustomServerPin.deserialize(it)?.id == serverId }
                .toSet()
            prefs[Keys.CUSTOM_SERVERS] = currentCustom

            val currentFavs = prefs[Keys.FAVORITES] ?: emptySet()
            prefs[Keys.FAVORITES] = currentFavs - serverId
        }
    }

    suspend fun setHideEmptyServers(hide: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.HIDE_EMPTY] = hide
        }
    }

    suspend fun setAutoPingMonitor(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AUTO_PING] = enabled
        }
    }
}
