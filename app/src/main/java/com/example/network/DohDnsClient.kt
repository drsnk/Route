package com.example.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.Inet4Address
import java.net.InetAddress
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import javax.net.ssl.HttpsURLConnection

/**
 * Lightweight RFC 8484 DNS-over-HTTPS (DoH) client with:
 * - IP-based endpoints (no bootstrap DNS loop)
 * - Parallel endpoint racing
 * - Tiny TTL-bounded in-memory cache (<1 ms repeat lookups, zero impact on gaming ping)
 */
class DohDnsClient(
    private val maxCacheEntries: Int = 512
) {
    companion object {
        val DEFAULT_ENDPOINTS = listOf(
            "https://1.1.1.1/dns-query",
            "https://8.8.8.8/dns-query",
            "https://9.9.9.9/dns-query"
        )

        private const val MIN_TTL_SECONDS = 30L
        private const val MAX_TTL_SECONDS = 300L

        fun endpointLabel(url: String): String = when {
            url.contains("1.1.1.1") -> "Cloudflare DoH"
            url.contains("8.8.8.8") -> "Google DoH"
            url.contains("9.9.9.9") -> "Quad9 DoH"
            else -> "DoH"
        }

        /** Builds a standard recursive IPv4 A/AAAA DNS wire-format query. */
        fun buildDnsQuery(domain: String, qtype: Int = 1, txId: Int = 0x4242): ByteArray {
            val out = ByteArrayOutputStream(64)
            // Header: TXID(2), Flags(2)=RD, QDCOUNT(2)=1, ANCOUNT(2)=0, NSCOUNT(2)=0, ARCOUNT(2)=0
            out.write((txId ushr 8) and 0xFF)
            out.write(txId and 0xFF)
            out.write(0x01)
            out.write(0x00)
            out.write(0x00); out.write(0x01)
            out.write(0x00); out.write(0x00)
            out.write(0x00); out.write(0x00)
            out.write(0x00); out.write(0x00)

            val labels = domain.trim().trimEnd('.').split('.')
            for (label in labels) {
                if (label.isEmpty() || label.length > 63) continue
                val bytes = label.toByteArray(Charsets.US_ASCII)
                out.write(bytes.size)
                out.write(bytes)
            }
            out.write(0x00) // terminator
            out.write((qtype ushr 8) and 0xFF)
            out.write(qtype and 0xFF)
            out.write(0x00); out.write(0x01) // QCLASS = IN
            return out.toByteArray()
        }

        /** Parses the first DNS question into a cache key like "example.com.:1:1". */
        fun parseQuestionKey(packet: ByteArray): String? {
            if (packet.size < 17) return null
            val qdCount = readU16(packet, 4)
            if (qdCount < 1) return null
            var offset = 12
            val name = StringBuilder()
            var steps = 0
            while (offset < packet.size && steps++ < 128) {
                val len = packet[offset].toInt() and 0xFF
                if (len == 0) {
                    offset++
                    break
                }
                if ((len and 0xC0) != 0) return null // no compression expected in question
                offset++
                if (offset + len > packet.size) return null
                name.append(String(packet, offset, len, Charsets.US_ASCII).lowercase()).append('.')
                offset += len
            }
            if (name.isEmpty() || offset + 4 > packet.size) return null
            val qtype = readU16(packet, offset)
            val qclass = readU16(packet, offset + 2)
            return "$name:$qtype:$qclass"
        }

        /** Replaces the 2-byte DNS transaction ID so cached responses match the requesting socket. */
        fun patchTransactionId(queryPacket: ByteArray, responsePacket: ByteArray): ByteArray {
            if (queryPacket.size < 2 || responsePacket.size < 2) return responsePacket
            val patched = responsePacket.copyOf()
            patched[0] = queryPacket[0]
            patched[1] = queryPacket[1]
            return patched
        }

        /** Extracts RCODE and resolved IPv4/IPv6 addresses from a DNS wire-format response. */
        fun parseDnsAnswer(response: ByteArray): DnsAnswer {
            if (response.size < 12) return DnsAnswer(rcode = -1, ips = emptyList(), minTtlSeconds = 0L)
            val flags = readU16(response, 2)
            val rcode = flags and 0x000F
            val qdCount = readU16(response, 4)
            val anCount = readU16(response, 6)

            var offset = 12
            repeat(qdCount) {
                offset = skipDnsName(response, offset) ?: return DnsAnswer(rcode, emptyList(), 0L)
                if (offset + 4 > response.size) return DnsAnswer(rcode, emptyList(), 0L)
                offset += 4
            }

            val ips = mutableListOf<String>()
            var minTtl = Long.MAX_VALUE

            repeat(anCount) {
                offset = skipDnsName(response, offset) ?: return@repeat
                if (offset + 10 > response.size) return DnsAnswer(rcode, ips, normalizeTtl(minTtl))
                val type = readU16(response, offset)
                val clazz = readU16(response, offset + 2)
                val ttl = readU32(response, offset + 4)
                val rdLen = readU16(response, offset + 8)
                offset += 10
                if (offset + rdLen > response.size) return DnsAnswer(rcode, ips, normalizeTtl(minTtl))

                if (clazz == 1 && ((type == 1 && rdLen == 4) || (type == 28 && rdLen == 16))) {
                    runCatching {
                        val addr = InetAddress.getByAddress(response.copyOfRange(offset, offset + rdLen))
                        addr.hostAddress?.let { ips.add(it) }
                    }
                    if (ttl in 1..minTtl) {
                        minTtl = ttl
                    }
                }
                offset += rdLen
            }

            return DnsAnswer(rcode = rcode, ips = ips, minTtlSeconds = normalizeTtl(minTtl))
        }

        private fun normalizeTtl(raw: Long): Long =
            if (raw == Long.MAX_VALUE) MIN_TTL_SECONDS else raw.coerceIn(MIN_TTL_SECONDS, MAX_TTL_SECONDS)

        private fun skipDnsName(packet: ByteArray, start: Int): Int? {
            var offset = start
            var steps = 0
            while (offset < packet.size && steps++ < 128) {
                val len = packet[offset].toInt() and 0xFF
                if (len == 0) return offset + 1
                if ((len and 0xC0) == 0xC0) {
                    return if (offset + 1 < packet.size) offset + 2 else null
                }
                offset += 1 + len
            }
            return null
        }

        private fun readU16(buf: ByteArray, offset: Int): Int =
            ((buf[offset].toInt() and 0xFF) shl 8) or (buf[offset + 1].toInt() and 0xFF)

        private fun readU32(buf: ByteArray, offset: Int): Long =
            ((buf[offset].toLong() and 0xFF) shl 24) or
                ((buf[offset + 1].toLong() and 0xFF) shl 16) or
                ((buf[offset + 2].toLong() and 0xFF) shl 8) or
                (buf[offset + 3].toLong() and 0xFF)

        fun isPrivateOrSinkholeIp(ip: String): Boolean {
            val addr = runCatching { InetAddress.getByName(ip) }.getOrNull() ?: return false
            if (addr.isAnyLocalAddress || addr.isLoopbackAddress || addr.isLinkLocalAddress) return true
            if (addr is Inet4Address) {
                val b = addr.address
                val o1 = b[0].toInt() and 0xFF
                val o2 = b[1].toInt() and 0xFF
                // RFC 1918 private ranges or CGNAT sinkhole (100.64.0.0/10)
                if (o1 == 10) return true
                if (o1 == 192 && o2 == 168) return true
                if (o1 == 172 && o2 in 16..31) return true
                if (o1 == 100 && o2 in 64..127) return true
            }
            return false
        }
    }

    data class DnsAnswer(
        val rcode: Int,
        val ips: List<String>,
        val minTtlSeconds: Long
    )

    private data class CacheEntry(
        val responseBytes: ByteArray,
        val expiresAtMs: Long
    )

    private val cache = ConcurrentHashMap<String, CacheEntry>()

    fun getCached(queryPacket: ByteArray, nowMs: Long = System.currentTimeMillis()): ByteArray? {
        val key = parseQuestionKey(queryPacket) ?: return null
        val entry = cache[key] ?: return null
        if (nowMs >= entry.expiresAtMs) {
            cache.remove(key)
            return null
        }
        return patchTransactionId(queryPacket, entry.responseBytes)
    }

    fun putCache(queryPacket: ByteArray, responsePacket: ByteArray, nowMs: Long = System.currentTimeMillis()) {
        val key = parseQuestionKey(queryPacket) ?: return
        val answer = parseDnsAnswer(responsePacket)
        if (answer.rcode != 0 && answer.rcode != 3) return
        val ttlMs = if (answer.rcode == 0) {
            answer.minTtlSeconds * 1000L
        } else {
            // Short negative cache for NXDOMAIN
            15_000L
        }
        if (cache.size >= maxCacheEntries) {
            // Evict expired first, otherwise drop oldest batch
            val iter = cache.entries.iterator()
            var removed = 0
            while (iter.hasNext() && removed < 64) {
                val e = iter.next()
                if (nowMs >= e.value.expiresAtMs || removed < 16) {
                    iter.remove()
                    removed++
                }
            }
        }
        cache[key] = CacheEntry(
            responseBytes = responsePacket.copyOf(),
            expiresAtMs = nowMs + ttlMs
        )
    }

    fun clearCache() {
        cache.clear()
    }

    suspend fun raceEndpoints(
        dnsPayload: ByteArray,
        endpoints: List<String> = DEFAULT_ENDPOINTS.take(2),
        timeoutMs: Int = 1800
    ): Pair<ByteArray?, String> = withContext(Dispatchers.IO) {
        if (endpoints.isEmpty()) return@withContext null to "DoH"
        if (endpoints.size == 1) {
            val url = endpoints.first()
            return@withContext queryOverHttps(dnsPayload, url, timeoutMs) to endpointLabel(url)
        }

        coroutineScope {
            val firstUrl = endpoints[0]
            val secondUrl = endpoints[1]
            val d1 = async { queryOverHttps(dnsPayload, firstUrl, timeoutMs) }
            val d2 = async { queryOverHttps(dnsPayload, secondUrl, timeoutMs) }

            val winner = select<Pair<ByteArray?, String>> {
                d1.onAwait { res ->
                    if (res != null) res to endpointLabel(firstUrl)
                    else d2.await() to endpointLabel(secondUrl)
                }
                d2.onAwait { res ->
                    if (res != null) res to endpointLabel(secondUrl)
                    else d1.await() to endpointLabel(firstUrl)
                }
            }
            d1.cancel()
            d2.cancel()
            winner
        }
    }

    fun queryOverHttps(
        dnsPayload: ByteArray,
        endpointUrl: String,
        timeoutMs: Int = 1800
    ): ByteArray? {
        var conn: HttpsURLConnection? = null
        return runCatching {
            conn = (URL(endpointUrl).openConnection() as HttpsURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                useCaches = false
                setRequestProperty("Content-Type", "application/dns-message")
                setRequestProperty("Accept", "application/dns-message")
            }
            conn!!.outputStream.use { os ->
                os.write(dnsPayload)
                os.flush()
            }
            val code = conn!!.responseCode
            if (code != 200) return@runCatching null
            val bytes = conn!!.inputStream.use { it.readBytes() }
            bytes.takeIf { it.size >= 12 }
        }.getOrNull().also {
            runCatching { conn?.disconnect() }
        }
    }
}
