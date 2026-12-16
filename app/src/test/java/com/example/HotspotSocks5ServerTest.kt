package com.example

import com.example.vpn.HotspotSocks5Server
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.net.InetAddress

class HotspotSocks5ServerTest {

    @Test
    fun socks5UdpDatagram_roundTripsIpv4PayloadCleanly() {
        val targetIp = InetAddress.getByName("13.232.10.20")
        val targetPort = 7500
        val gamePayload = byteArrayOf(0x01, 0x02, 0x03, 0x44, 0x55)

        val encoded = HotspotSocks5Server.buildSocks5UdpDatagram(
            sourceAddr = targetIp,
            sourcePort = targetPort,
            payload = gamePayload
        )

        val decoded = HotspotSocks5Server.parseSocks5UdpDatagram(encoded, encoded.size)
        assertNotNull(decoded)
        assertEquals(targetIp, decoded!!.destAddress)
        assertEquals(targetPort, decoded.destPort)
        assertArrayEquals(gamePayload, decoded.payload)
    }
}
