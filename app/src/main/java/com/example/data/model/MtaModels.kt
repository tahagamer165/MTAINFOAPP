package com.example.data.model

data class MtaServer(
    val id: String,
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
    val lastPingMs: Int? = null,
    val isOnline: Boolean = true,
    val isPersian: Boolean = false,
    val isFavorite: Boolean = false,
    val isCustom: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis(),
) {
    val asePort: Int get() = port + 123
    val connectUri: String get() = "mtasa://$ip:$port"
    val fillRatio: Float
        get() = if (maxPlayers > 0) (players.toFloat() / maxPlayers.toFloat()).coerceIn(0f, 1f) else 0f
}

data class MtaPlayer(
    val name: String,
    val cleanName: String,
    val team: String = "",
    val skin: String = "",
    val score: Int = 0,
    val ping: Int = 0,
    val time: String = "",
)

data class MtaServerDetails(
    val ip: String,
    val port: Int,
    val serverName: String,
    val gamemode: String,
    val mapName: String,
    val version: String,
    val passworded: Boolean,
    val playerCount: Int,
    val maxPlayers: Int,
    val pingMs: Int,
    val players: List<MtaPlayer>,
    val rules: Map<String, String>,
    val queriedAt: Long = System.currentTimeMillis(),
)

data class GamemodeStat(
    val name: String,
    val serverCount: Int,
    val playerCount: Int,
    val share: Float,
)

data class VersionStat(
    val version: String,
    val serverCount: Int,
)

data class NetworkAnalytics(
    val totalServers: Int = 0,
    val totalPlayers: Int = 0,
    val totalSlots: Int = 0,
    val persianServers: Int = 0,
    val persianPlayers: Int = 0,
    val gamemodeBreakdown: List<GamemodeStat> = emptyList(),
    val versionBreakdown: List<VersionStat> = emptyList(),
    val topServers: List<MtaServer> = emptyList(),
)

data class HttpPortCheckResult(
    val reachable: Boolean,
    val latencyMs: Int?,
    val statusCode: Int?,
    val error: String? = null,
)

enum class ServerFilter {
    ALL,
    POPULATED,
    IRANIAN,
    ROLEPLAY,
    FREEROAM,
    RACE_DRIFT,
    DAYZ,
    UNLOCKED,
}

enum class ServerSort {
    PLAYERS_DESC,
    FILL_DESC,
    NAME_ASC,
    PING_ASC,
}

enum class AppLanguage(val code: String) {
    FA("fa"),
    EN("en");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            if (code == "en") EN else FA
    }
}

data class MtaColorSegment(
    val text: String,
    val hexColor: Int? = null,
)

object MtaTextParser {
    private val colorRegex = Regex("#([0-9a-fA-F]{6})")
    private val persianScriptRegex = Regex("[\u0600-\u06FF]")
    private val iranianKeywordRegex = Regex(
        pattern = "(?:\\bIR\\b|\\[IR\\]|\\(IR\\)|IR-|IRAN|PERSIAN|FARSI|TEHRAN|PARSI|ARYA|SHIRAZ|MASHHAD|TAJ|LION\\s*RP|DIAMOND\\s*RP)",
        option = RegexOption.IGNORE_CASE
    )

    fun stripMtaColors(raw: String): String =
        raw.replace(colorRegex, "").replace(Regex("\\s+"), " ").trim()

    fun parseColorSegments(raw: String): List<MtaColorSegment> {
        if (raw.isEmpty()) return emptyList()
        val matches = colorRegex.findAll(raw).toList()
        if (matches.isEmpty()) return listOf(MtaColorSegment(raw, null))

        val segments = mutableListOf<MtaColorSegment>()
        var cursor = 0
        var activeColor: Int? = null

        for (match in matches) {
            if (match.range.first > cursor) {
                val chunk = raw.substring(cursor, match.range.first)
                if (chunk.isNotEmpty()) {
                    segments += MtaColorSegment(chunk, activeColor)
                }
            }
            val rgbHex = match.groupValues[1]
            activeColor = rgbHex.toLongOrNull(16)?.let { (0xFF000000L or it).toInt() }
            cursor = match.range.last + 1
        }
        if (cursor < raw.length) {
            val tail = raw.substring(cursor)
            if (tail.isNotEmpty()) {
                segments += MtaColorSegment(tail, activeColor)
            }
        }
        return segments
    }

    fun isPersianServer(name: String, gamemode: String): Boolean {
        val clean = stripMtaColors(name)
        return persianScriptRegex.containsMatchIn(clean) ||
            persianScriptRegex.containsMatchIn(gamemode) ||
            iranianKeywordRegex.containsMatchIn(clean)
    }
}
