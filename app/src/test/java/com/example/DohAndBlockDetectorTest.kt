package com.example

import com.example.model.SiteBlockVerdict
import com.example.network.BlockDetector
import com.example.network.DohDnsClient
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class DohAndBlockDetectorTest {

    private fun buildSyntheticAResponse(
        domain: String,
        txId: Int,
        rcode: Int,
        ipBytes: ByteArray? = null,
        ttlSeconds: Int = 120
    ): ByteArray {
        val query = DohDnsClient.buildDnsQuery(domain, qtype = 1, txId = txId)
        val out = ByteArrayOutputStream()
        // Copy header with QR=1, RD=1, RA=1, rcode
        out.write((txId ushr 8) and 0xFF)
        out.write(txId and 0xFF)
        out.write(0x81)
        out.write(0x80 or (rcode and 0x0F))
        out.write(0x00); out.write(0x01) // QDCOUNT = 1
        val anCount = if (ipBytes != null) 1 else 0
        out.write(0x00); out.write(anCount)
        out.write(0x00); out.write(0x00)
        out.write(0x00); out.write(0x00)
        // Question section
        out.write(query, 12, query.size - 12)
        if (ipBytes != null) {
            out.write(0xC0); out.write(0x0C) // pointer to question name
            out.write(0x00); out.write(0x01) // TYPE A
            out.write(0x00); out.write(0x01) // CLASS IN
            out.write((ttlSeconds ushr 24) and 0xFF)
            out.write((ttlSeconds ushr 16) and 0xFF)
            out.write((ttlSeconds ushr 8) and 0xFF)
            out.write(ttlSeconds and 0xFF)
            out.write(0x00); out.write(0x04) // RDLENGTH = 4
            out.write(ipBytes)
        }
        return out.toByteArray()
    }

    @Test
    fun buildAndParseDnsQuery_roundTripsQuestionKeyAndAnswerIp() {
        val query = DohDnsClient.buildDnsQuery("Example.COM", qtype = 1, txId = 0x1234)
        assertEquals("example.com.:1:1", DohDnsClient.parseQuestionKey(query))

        val resp = buildSyntheticAResponse(
            domain = "example.com",
            txId = 0x1234,
            rcode = 0,
            ipBytes = byteArrayOf(93.toByte(), 184.toByte(), 216.toByte(), 34.toByte()),
            ttlSeconds = 90
        )
        val parsed = DohDnsClient.parseDnsAnswer(resp)
        assertEquals(0, parsed.rcode)
        assertEquals(listOf("93.184.216.34"), parsed.ips)
        assertEquals(90L, parsed.minTtlSeconds)
    }

    @Test
    fun dohCache_patchesTransactionIdAndRespectsExpiry() {
        val client = DohDnsClient()
        val firstQuery = DohDnsClient.buildDnsQuery("codm.test", qtype = 1, txId = 0x1111)
        val secondQuery = DohDnsClient.buildDnsQuery("codm.test", qtype = 1, txId = 0xABCD)
        val response = buildSyntheticAResponse(
            domain = "codm.test",
            txId = 0x1111,
            rcode = 0,
            ipBytes = byteArrayOf(1, 1, 1, 1),
            ttlSeconds = 60
        )

        client.putCache(firstQuery, response, nowMs = 1_000L)
        val cached = client.getCached(secondQuery, nowMs = 5_000L)
        assertNotNull(cached)
        assertArrayEquals(byteArrayOf(0xAB.toByte(), 0xCD.toByte()), cached!!.copyOfRange(0, 2))
        assertEquals(listOf("1.1.1.1"), DohDnsClient.parseDnsAnswer(cached).ips)

        // After TTL expires
        assertNull(client.getCached(secondQuery, nowMs = 65_000L))
    }

    @Test
    fun isPrivateOrSinkholeIp_detectsSinkholeAndAllowsPublicIps() {
        assertTrue(DohDnsClient.isPrivateOrSinkholeIp("0.0.0.0"))
        assertTrue(DohDnsClient.isPrivateOrSinkholeIp("127.0.0.1"))
        assertTrue(DohDnsClient.isPrivateOrSinkholeIp("10.0.0.1"))
        assertTrue(DohDnsClient.isPrivateOrSinkholeIp("192.168.1.1"))
        assertTrue(DohDnsClient.isPrivateOrSinkholeIp("100.64.0.5"))
        assertFalse(DohDnsClient.isPrivateOrSinkholeIp("1.1.1.1"))
        assertFalse(DohDnsClient.isPrivateOrSinkholeIp("93.184.216.34"))
    }

    @Test
    fun normalizeDomain_stripsSchemeAndPathsAndRejectsInvalidInput() {
        assertEquals("example.com", BlockDetector.normalizeDomain("https://Example.COM/foo/bar?x=1"))
        assertEquals("sub.domain.in", BlockDetector.normalizeDomain("http://sub.domain.in:8443/"))
        assertNull(BlockDetector.normalizeDomain("not a domain"))
        assertNull(BlockDetector.normalizeDomain("localhost"))
    }

    @Test
    fun classifyCheck_distinguishesReachableDnsTamperDpiAndIpBlock() {
        val reachable = BlockDetector.classifyCheck(
            domain = "example.com",
            ispDnsIps = listOf("93.184.216.34"),
            ispRcode = 0,
            dohIps = listOf("93.184.216.34"),
            dohRcode = 0,
            tlsSucceeded = true,
            tlsResetOrSslError = false,
            tlsTimedOut = false,
            tlsRttMs = 42
        )
        assertEquals(SiteBlockVerdict.ACCESSIBLE, reachable.verdict)

        val dnsTampered = BlockDetector.classifyCheck(
            domain = "example.com",
            ispDnsIps = listOf("0.0.0.0"),
            ispRcode = 0,
            dohIps = listOf("93.184.216.34"),
            dohRcode = 0,
            tlsSucceeded = true,
            tlsResetOrSslError = false,
            tlsTimedOut = false,
            tlsRttMs = 55
        )
        assertEquals(SiteBlockVerdict.DNS_TAMPERED, dnsTampered.verdict)

        val dpiBlocked = BlockDetector.classifyCheck(
            domain = "example.com",
            ispDnsIps = listOf("93.184.216.34"),
            ispRcode = 0,
            dohIps = listOf("93.184.216.34"),
            dohRcode = 0,
            tlsSucceeded = false,
            tlsResetOrSslError = true,
            tlsTimedOut = false,
            tlsRttMs = 28
        )
        assertEquals(SiteBlockVerdict.SNI_OR_DPI_BLOCKED, dpiBlocked.verdict)

        val ipBlocked = BlockDetector.classifyCheck(
            domain = "example.com",
            ispDnsIps = listOf("93.184.216.34"),
            ispRcode = 0,
            dohIps = listOf("93.184.216.34"),
            dohRcode = 0,
            tlsSucceeded = false,
            tlsResetOrSslError = false,
            tlsTimedOut = true,
            tlsRttMs = 2500
        )
        assertEquals(SiteBlockVerdict.IP_OR_TIMEOUT_BLOCKED, ipBlocked.verdict)
    }
}
