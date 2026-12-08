package com.example

import com.example.data.model.MtaTextParser
import com.example.data.network.MtaAseUdpClient
import com.example.data.network.MtaMasterApi
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets

class MtaProtocolTest {

    @Test
    fun `parseEye1Packet extracts server info rules and player roster`() {
        val out = ByteArrayOutputStream()
        out.write("EYE1".toByteArray(StandardCharsets.US_ASCII))

        fun writeAseString(value: String) {
            val bytes = value.toByteArray(StandardCharsets.UTF_8)
            out.write((bytes.size + 1) and 0xFF)
            out.write(bytes)
        }

        writeAseString("mta")
        writeAseString("22003")
        writeAseString("#FF8A00[IR] Tehran Roleplay")
        writeAseString("Roleplay")
        writeAseString("Los Santos")
        writeAseString("1.6")
        writeAseString("0")
        writeAseString("2")
        writeAseString("200")

        // Rules key/value + empty key terminator
        writeAseString("website")
        writeAseString("tehran-rp.ir")
        writeAseString("")

        // Player 1 (flags = 1 + 8 + 16 = 25 -> name, score, ping)
        out.write(25)
        writeAseString("#00E5FFAli_GTASA")
        writeAseString("42")
        writeAseString("38")

        // Player 2 (flags = 1 + 2 + 8 + 16 = 27 -> name, team, score, ping)
        out.write(27)
        writeAseString("Reza_Driver")
        writeAseString("Police")
        writeAseString("15")
        writeAseString("61")

        val client = MtaAseUdpClient()
        val details = client.parseEye1Packet(
            data = out.toByteArray(),
            host = "185.10.20.30",
            fallbackPort = 22003,
            pingMs = 45,
        )

        assertEquals(22003, details.port)
        assertEquals("Roleplay", details.gamemode)
        assertEquals("Los Santos", details.mapName)
        assertEquals(2, details.playerCount)
        assertEquals(200, details.maxPlayers)
        assertFalse(details.passworded)
        assertEquals(45, details.pingMs)
        assertEquals("tehran-rp.ir", details.rules["website"])
        assertEquals(2, details.players.size)
        assertEquals("Ali_GTASA", details.players[0].cleanName)
        assertEquals(42, details.players[0].score)
        assertEquals(38, details.players[0].ping)
        assertEquals("Police", details.players[1].team)
    }

    @Test
    fun `parseServersFromJson parses master api array and detects Persian servers`() {
        val json = """
            [
              {
                "ip": "51.222.149.10",
                "port": 22003,
                "httpPort": 22005,
                "name": "#FF8A00[IR] #FFFFFFIranian Life RP",
                "gameType": "Roleplay",
                "mapName": "San Andreas",
                "version": "1.6.0",
                "passworded": false,
                "playerCount": 145,
                "maxplayers": 250
              },
              {
                "ip": "91.121.10.5",
                "port": 22003,
                "name": "Global Drift Arena",
                "gamemode": "Race",
                "version": "1.6",
                "password": 1,
                "players": 18,
                "playerSlots": 64
              }
            ]
        """.trimIndent()

        val api = MtaMasterApi()
        val buffer = Buffer().writeUtf8(json)
        val servers = api.parseServersFromJson(buffer)

        assertEquals(2, servers.size)
        assertEquals("[IR] Iranian Life RP", servers[0].cleanName)
        assertTrue(servers[0].isPersian)
        assertEquals(145, servers[0].players)
        assertEquals(250, servers[0].maxPlayers)
        assertFalse(servers[0].passworded)

        assertFalse(servers[1].isPersian)
        assertTrue(servers[1].passworded)
        assertEquals(18, servers[1].players)
        assertEquals(64, servers[1].maxPlayers)
    }

    @Test
    fun `mta color parser extracts color segments accurately`() {
        val segments = MtaTextParser.parseColorSegments("#FF8A00Los #00E5FFSantos")
        assertEquals(2, segments.size)
        assertEquals("Los ", segments[0].text)
        assertEquals(0xFFFF8A00.toInt(), segments[0].hexColor)
        assertEquals("Santos", segments[1].text)
        assertEquals(0xFF00E5FF.toInt(), segments[1].hexColor)
    }
}
