package com.example.data.network

import com.example.data.model.HttpPortCheckResult
import com.example.data.model.MtaPlayer
import com.example.data.model.MtaServerDetails
import com.example.data.model.MtaTextParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.URL
import java.nio.charset.StandardCharsets

/**
 * Direct UDP All-Seeing Eye (ASE) query client for MTA:SA servers.
 * Sends 's' (0x73) to gamePort + 123 and parses the binary EYE1 payload.
 */
class MtaAseUdpClient {

    suspend fun queryServer(
        host: String,
        gamePort: Int,
        timeoutMs: Int = 2500,
    ): Result<MtaServerDetails> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanHost = host.trim()
            require(cleanHost.isNotEmpty()) { "Host is empty" }
            require(gamePort in 1..65535) { "Invalid port: $gamePort" }

            val asePort = (gamePort + 123).coerceAtMost(65535)
            val address = InetAddress.getByName(cleanHost)
            val queryPayload = byteArrayOf('s'.code.toByte())
            val buffer = ByteArray(16384)

            DatagramSocket().use { socket ->
                socket.soTimeout = timeoutMs
                val startNano = System.nanoTime()
                val sendPacket = DatagramPacket(queryPayload, queryPayload.size, address, asePort)
                socket.send(sendPacket)

                val receivePacket = DatagramPacket(buffer, buffer.size)
                socket.receive(receivePacket)
                val pingMs = (((System.nanoTime() - startNano) / 1_000_000L).toInt()).coerceAtLeast(1)

                val data = receivePacket.data.copyOf(receivePacket.length)
                parseEye1Packet(
                    data = data,
                    host = cleanHost,
                    fallbackPort = gamePort,
                    pingMs = pingMs,
                )
            }
        }
    }

    suspend fun checkHttpDownloadPort(
        host: String,
        httpPort: Int,
        timeoutMs: Int = 2500,
    ): HttpPortCheckResult = withContext(Dispatchers.IO) {
        try {
            val cleanHost = host.trim()
            val startNano = System.nanoTime()
            val url = URL("http://$cleanHost:$httpPort/")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                requestMethod = "HEAD"
                instanceFollowRedirects = false
            }
            val code = conn.responseCode
            val latency = (((System.nanoTime() - startNano) / 1_000_000L).toInt()).coerceAtLeast(1)
            conn.disconnect()
            HttpPortCheckResult(
                reachable = true,
                latencyMs = latency,
                statusCode = code,
            )
        } catch (e: Exception) {
            // Fallback raw TCP socket check in case HTTP server rejects HEAD
            try {
                val startNano = System.nanoTime()
                java.net.Socket().use { tcpSocket ->
                    tcpSocket.connect(InetSocketAddress(host.trim(), httpPort), timeoutMs)
                }
                val latency = (((System.nanoTime() - startNano) / 1_000_000L).toInt()).coerceAtLeast(1)
                HttpPortCheckResult(
                    reachable = true,
                    latencyMs = latency,
                    statusCode = null,
                )
            } catch (tcpEx: Exception) {
                HttpPortCheckResult(
                    reachable = false,
                    latencyMs = null,
                    statusCode = null,
                    error = tcpEx.message ?: e.message,
                )
            }
        }
    }

    internal fun parseEye1Packet(
        data: ByteArray,
        host: String,
        fallbackPort: Int,
        pingMs: Int,
    ): MtaServerDetails {
        require(data.size >= 4) { "ASE response too short" }
        val header = String(data, 0, 4, StandardCharsets.US_ASCII)
        require(header == "EYE1" || header == "EYE2") { "Unexpected ASE header: $header" }

        val reader = ByteReader(data, 4)

        val game = reader.readAseString() // usually "mta"
        val portStr = reader.readAseString()
        val parsedPort = portStr.toIntOrNull() ?: fallbackPort
        val serverName = reader.readAseString().ifBlank { "$host:$parsedPort" }
        val gamemode = reader.readAseString().ifBlank { if (game.equals("mta", true)) "MTA:SA" else game }
        val mapName = reader.readAseString().ifBlank { "San Andreas" }
        val version = reader.readAseString().ifBlank { "1.6" }
        val passwordStr = reader.readAseString()
        val passworded = passwordStr == "1" || passwordStr.equals("true", ignoreCase = true)
        val playerCount = reader.readAseString().toIntOrNull() ?: 0
        val maxPlayers = reader.readAseString().toIntOrNull() ?: 0

        // Parse custom rules (key/value pairs terminated by an empty key)
        val rules = linkedMapOf<String, String>()
        while (reader.hasRemaining()) {
            val key = reader.readAseString()
            if (key.isEmpty()) break
            val value = if (reader.hasRemaining()) reader.readAseString() else ""
            rules[key] = value
        }

        // Parse player list entries using ASE bitflags
        val players = mutableListOf<MtaPlayer>()
        while (reader.hasRemaining()) {
            val flags = reader.readUnsignedByte()
            if (flags == 0) continue

            val name = if ((flags and 1) != 0) reader.readAseString() else ""
            val team = if ((flags and 2) != 0) reader.readAseString() else ""
            val skin = if ((flags and 4) != 0) reader.readAseString() else ""
            val scoreStr = if ((flags and 8) != 0) reader.readAseString() else "0"
            val pingStr = if ((flags and 16) != 0) reader.readAseString() else "0"
            val time = if ((flags and 32) != 0) reader.readAseString() else ""

            if (name.isNotEmpty() || (flags and 1) != 0) {
                players += MtaPlayer(
                    name = name.ifEmpty { "Player" },
                    cleanName = MtaTextParser.stripMtaColors(name).ifEmpty { "Player" },
                    team = team,
                    skin = skin,
                    score = scoreStr.toIntOrNull() ?: 0,
                    ping = pingStr.toIntOrNull() ?: 0,
                    time = time,
                )
            }
        }

        val finalPlayerCount = if (players.isNotEmpty() && playerCount == 0) players.size else playerCount

        return MtaServerDetails(
            ip = host,
            port = parsedPort,
            serverName = serverName,
            gamemode = gamemode,
            mapName = mapName,
            version = version,
            passworded = passworded,
            playerCount = finalPlayerCount,
            maxPlayers = maxPlayers,
            pingMs = pingMs,
            players = players,
            rules = rules,
        )
    }

    private class ByteReader(
        private val bytes: ByteArray,
        private var offset: Int = 0,
    ) {
        fun hasRemaining(): Boolean = offset < bytes.size

        fun readUnsignedByte(): Int {
            if (offset >= bytes.size) return 0
            return bytes[offset++].toInt() and 0xFF
        }

        fun readAseString(): String {
            if (offset >= bytes.size) return ""
            val rawLen = readUnsignedByte()
            if (rawLen == 0) return ""
            val strLen = (rawLen - 1).coerceAtMost(bytes.size - offset)
            if (strLen <= 0) return ""
            val result = String(bytes, offset, strLen, StandardCharsets.UTF_8)
            offset += strLen
            return result
        }
    }
}
