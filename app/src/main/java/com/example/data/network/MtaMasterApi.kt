package com.example.data.network

import com.example.data.model.MtaServer
import com.example.data.model.MtaTextParser
import com.squareup.moshi.JsonReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okio.BufferedSource
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Fetches the live MTA:SA Master Server List from https://mtasa.com/api/
 * with resilient streaming JSON parsing and fallback handling.
 */
class MtaMasterApi(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(25, TimeUnit.SECONDS)
        .build(),
) {

    suspend fun fetchMasterServerList(): Result<List<MtaServer>> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url("https://mtasa.com/api/")
                .header("Accept", "application/json")
                .header("User-Agent", "MTARadar-Android/1.0")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("Master API HTTP ${response.code}")
                }
                val body = response.body ?: throw IOException("Empty master API response")
                parseServersFromJson(body.source())
            }
        }
    }

    internal fun parseServersFromJson(source: BufferedSource): List<MtaServer> {
        val result = mutableListOf<MtaServer>()
        val reader = JsonReader.of(source)
        reader.isLenient = true

        when (reader.peek()) {
            JsonReader.Token.BEGIN_ARRAY -> {
                readServerArray(reader, result)
            }
            JsonReader.Token.BEGIN_OBJECT -> {
                reader.beginObject()
                while (reader.hasNext()) {
                    when (reader.nextName()) {
                        "servers", "data", "list" -> {
                            if (reader.peek() == JsonReader.Token.BEGIN_ARRAY) {
                                readServerArray(reader, result)
                            } else {
                                reader.skipValue()
                            }
                        }
                        else -> reader.skipValue()
                    }
                }
                reader.endObject()
            }
            else -> throw IOException("Unexpected JSON format from master API")
        }
        return result
    }

    private fun readServerArray(reader: JsonReader, out: MutableList<MtaServer>) {
        val now = System.currentTimeMillis()
        reader.beginArray()
        while (reader.hasNext()) {
            if (reader.peek() != JsonReader.Token.BEGIN_OBJECT) {
                reader.skipValue()
                continue
            }
            val server = readSingleServer(reader, now)
            if (server != null) {
                out += server
            }
        }
        reader.endArray()
    }

    private fun readSingleServer(reader: JsonReader, now: Long): MtaServer? {
        var ip = ""
        var port = 22003
        var httpPort: Int? = null
        var name = ""
        var gamemode = ""
        var mapName = "San Andreas"
        var version = "1.6"
        var passworded = false
        var players = 0
        var maxPlayers = 0

        reader.beginObject()
        while (reader.hasNext()) {
            val key = reader.nextName()
            if (reader.peek() == JsonReader.Token.NULL) {
                reader.nextNull<Any>()
                continue
            }
            when (key.lowercase()) {
                "ip", "host", "address" -> ip = readFlexibleString(reader)
                "port", "gameport" -> port = readFlexibleInt(reader, 22003)
                "httpport", "http_port" -> httpPort = readFlexibleInt(reader, port + 2)
                "name", "hostname", "servername" -> name = readFlexibleString(reader)
                "gamemode", "gametype", "game_type", "mode" -> gamemode = readFlexibleString(reader)
                "map", "mapname", "map_name" -> mapName = readFlexibleString(reader)
                "version", "ver" -> version = readFlexibleString(reader)
                "password", "passworded", "pass", "locked" -> passworded = readFlexibleBool(reader)
                "players", "playercount", "player_count" -> players = readFlexibleInt(reader, 0)
                "maxplayers", "playerslots", "max_players", "slots" -> maxPlayers = readFlexibleInt(reader, 0)
                else -> reader.skipValue()
            }
        }
        reader.endObject()

        if (ip.isBlank()) return null
        val displayName = name.ifBlank { "$ip:$port" }
        val cleanName = MtaTextParser.stripMtaColors(displayName).ifBlank { "$ip:$port" }
        val mode = gamemode.ifBlank { "MTA:SA" }

        return MtaServer(
            id = "$ip:$port",
            name = displayName,
            cleanName = cleanName,
            ip = ip.trim(),
            port = port,
            httpPort = httpPort ?: (port + 2),
            players = players.coerceAtLeast(0),
            maxPlayers = maxPlayers.coerceAtLeast(0),
            gamemode = mode,
            mapName = mapName.ifBlank { "San Andreas" },
            version = version.ifBlank { "1.6" },
            passworded = passworded,
            lastPingMs = null,
            isOnline = true,
            isPersian = MtaTextParser.isPersianServer(displayName, mode),
            isFavorite = false,
            isCustom = false,
            updatedAt = now,
        )
    }

    private fun readFlexibleString(reader: JsonReader): String =
        when (reader.peek()) {
            JsonReader.Token.STRING -> reader.nextString()
            JsonReader.Token.NUMBER -> reader.nextString()
            JsonReader.Token.BOOLEAN -> reader.nextBoolean().toString()
            else -> {
                reader.skipValue()
                ""
            }
        }

    private fun readFlexibleInt(reader: JsonReader, fallback: Int): Int =
        when (reader.peek()) {
            JsonReader.Token.NUMBER -> runCatching { reader.nextInt() }.getOrDefault(fallback)
            JsonReader.Token.STRING -> reader.nextString().toIntOrNull() ?: fallback
            JsonReader.Token.BOOLEAN -> if (reader.nextBoolean()) 1 else 0
            else -> {
                reader.skipValue()
                fallback
            }
        }

    private fun readFlexibleBool(reader: JsonReader): Boolean =
        when (reader.peek()) {
            JsonReader.Token.BOOLEAN -> reader.nextBoolean()
            JsonReader.Token.NUMBER -> runCatching { reader.nextInt() != 0 }.getOrDefault(false)
            JsonReader.Token.STRING -> {
                val str = reader.nextString().trim()
                str == "1" || str.equals("true", ignoreCase = true) || str.equals("yes", ignoreCase = true)
            }
            else -> {
                reader.skipValue()
                false
            }
        }
}
