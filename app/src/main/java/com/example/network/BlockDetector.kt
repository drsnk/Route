package com.example.network

import com.example.model.SiteBlockVerdict
import com.example.model.SiteCheckResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import javax.net.ssl.SNIHostName
import javax.net.ssl.SSLException
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

/**
 * On-demand ISP block & DNS tampering diagnostic.
 * Runs only when the user clicks "Check" — zero background polling or gaming ping impact.
 */
class BlockDetector(
    private val dohClient: DohDnsClient = DohDnsClient()
) {
    companion object {
        private val HOSTNAME_REGEX = Regex("^[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?(\\.[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?)+$")

        fun normalizeDomain(raw: String): String? {
            val cleaned = raw.trim()
                .lowercase()
                .removePrefix("https://")
                .removePrefix("http://")
                .substringBefore('/')
                .substringBefore('?')
                .substringBefore('#')
                .substringBefore(':')
                .trimEnd('.')
            if (cleaned.isEmpty() || cleaned.length > 253) return null
            return cleaned.takeIf { HOSTNAME_REGEX.matches(it) }
        }

        fun classifyCheck(
            domain: String,
            ispDnsIps: List<String>,
            ispRcode: Int,
            dohIps: List<String>,
            dohRcode: Int,
            tlsSucceeded: Boolean,
            tlsResetOrSslError: Boolean,
            tlsTimedOut: Boolean,
            tlsRttMs: Int
        ): SiteCheckResult {
            val publicDohIps = dohIps.filterNot { DohDnsClient.isPrivateOrSinkholeIp(it) }
            if (publicDohIps.isEmpty() && dohRcode != 0) {
                return SiteCheckResult(
                    domain = domain,
                    verdict = SiteBlockVerdict.ERROR,
                    summary = "Could not verify via encrypted DoH (check internet connection or domain spelling).",
                    ispDnsIps = ispDnsIps,
                    dohDnsIps = dohIps,
                    tlsRttMs = 0
                )
            }
            if (publicDohIps.isEmpty()) {
                return SiteCheckResult(
                    domain = domain,
                    verdict = SiteBlockVerdict.ERROR,
                    summary = "Domain did not resolve to any public IPv4 address.",
                    ispDnsIps = ispDnsIps,
                    dohDnsIps = dohIps,
                    tlsRttMs = 0
                )
            }

            val ispReturnedSinkhole = ispDnsIps.any { DohDnsClient.isPrivateOrSinkholeIp(it) }
            val ispFailedLookup = ispDnsIps.isEmpty() && ispRcode != 0
            val dnsTampered = ispReturnedSinkhole || ispFailedLookup

            return when {
                dnsTampered && tlsSucceeded -> SiteCheckResult(
                    domain = domain,
                    verdict = SiteBlockVerdict.DNS_TAMPERED,
                    summary = "DNS tampering detected! Your ISP returned a blocked/sinkhole answer, but HTTPS works via clean DoH IP. Keep Encrypted DNS (DoH) ON.",
                    ispDnsIps = ispDnsIps,
                    dohDnsIps = publicDohIps,
                    tlsRttMs = tlsRttMs
                )
                tlsResetOrSslError -> SiteCheckResult(
                    domain = domain,
                    verdict = SiteBlockVerdict.SNI_OR_DPI_BLOCKED,
                    summary = "DPI / SNI block detected: your ISP reset the HTTPS handshake even with clean DoH DNS. Reaching this site requires an encrypted remote VPN/proxy.",
                    ispDnsIps = ispDnsIps,
                    dohDnsIps = publicDohIps,
                    tlsRttMs = tlsRttMs
                )
                tlsTimedOut -> SiteCheckResult(
                    domain = domain,
                    verdict = SiteBlockVerdict.IP_OR_TIMEOUT_BLOCKED,
                    summary = "Connection timed out to the real IP. This indicates IP-level filtering or an unreachable host; bypassing an IP block requires a remote VPN/proxy.",
                    ispDnsIps = ispDnsIps,
                    dohDnsIps = publicDohIps,
                    tlsRttMs = tlsRttMs
                )
                dnsTampered -> SiteCheckResult(
                    domain = domain,
                    verdict = SiteBlockVerdict.DNS_TAMPERED,
                    summary = "DNS tampering detected on your ISP DNS. Clean IP resolved via DoH.",
                    ispDnsIps = ispDnsIps,
                    dohDnsIps = publicDohIps,
                    tlsRttMs = tlsRttMs
                )
                else -> SiteCheckResult(
                    domain = domain,
                    verdict = SiteBlockVerdict.ACCESSIBLE,
                    summary = "Reachable directly with no ISP DNS or HTTPS block detected.",
                    ispDnsIps = ispDnsIps,
                    dohDnsIps = publicDohIps,
                    tlsRttMs = tlsRttMs
                )
            }
        }
    }

    suspend fun checkDomain(
        rawDomain: String,
        ispDnsServers: List<String>
    ): SiteCheckResult = withContext(Dispatchers.IO) {
        val domain = normalizeDomain(rawDomain) ?: return@withContext SiteCheckResult(
            domain = rawDomain.trim(),
            verdict = SiteBlockVerdict.ERROR,
            summary = "Enter a valid domain name (for example: example.com)."
        )

        val query = DohDnsClient.buildDnsQuery(domain, qtype = 1)

        // 1. Resolve via encrypted DoH (1.1.1.1 / 8.8.8.8)
        val (dohResp, _) = dohClient.raceEndpoints(query, DohDnsClient.DEFAULT_ENDPOINTS.take(2), timeoutMs = 2200)
        val dohAnswer = dohResp?.let { DohDnsClient.parseDnsAnswer(it) }
            ?: DohDnsClient.DnsAnswer(rcode = -1, ips = emptyList(), minTtlSeconds = 0L)

        // 2. Resolve via link's ISP plain UDP DNS (port 53) or system resolver fallback
        val ipv4DnsServer = ispDnsServers.firstOrNull { ip ->
            runCatching { InetAddress.getByName(ip) is Inet4Address }.getOrDefault(false)
        }
        val (ispIps, ispRcode) = if (ipv4DnsServer != null) {
            val resp = queryPlainUdp(query, ipv4DnsServer, timeoutMs = 1500)
            if (resp != null) {
                val parsed = DohDnsClient.parseDnsAnswer(resp)
                parsed.ips to parsed.rcode
            } else {
                emptyList<String>() to -1
            }
        } else {
            runCatching {
                val resolved = InetAddress.getAllByName(domain)
                    .filterIsInstance<Inet4Address>()
                    .mapNotNull { it.hostAddress }
                resolved to (if (resolved.isNotEmpty()) 0 else 3)
            }.getOrDefault(emptyList<String>() to -1)
        }

        // 3. Probe TCP/443 + TLS handshake with SNI to the first clean IP returned by DoH
        val targetIp = dohAnswer.ips.firstOrNull { !DohDnsClient.isPrivateOrSinkholeIp(it) }
        var tlsSucceeded = false
        var tlsResetOrSslError = false
        var tlsTimedOut = false
        var tlsRttMs = 0

        if (targetIp != null) {
            val startNs = System.nanoTime()
            runCatching {
                Socket().use { rawSocket ->
                    rawSocket.tcpNoDelay = true
                    rawSocket.connect(InetSocketAddress(targetIp, 443), 2500)
                    val factory = SSLSocketFactory.getDefault() as SSLSocketFactory
                    val sslSocket = factory.createSocket(rawSocket, domain, 443, true) as SSLSocket
                    sslSocket.soTimeout = 2500
                    val params = sslSocket.sslParameters
                    params.serverNames = listOf(SNIHostName(domain))
                    sslSocket.sslParameters = params
                    sslSocket.startHandshake()
                    tlsSucceeded = true
                }
            }.onFailure { err ->
                when (err) {
                    is SocketTimeoutException -> tlsTimedOut = true
                    is SSLException -> tlsResetOrSslError = true
                    else -> tlsResetOrSslError = true
                }
            }
            tlsRttMs = ((System.nanoTime() - startNs) / 1_000_000L).toInt().coerceAtLeast(1)
        }

        classifyCheck(
            domain = domain,
            ispDnsIps = ispIps,
            ispRcode = ispRcode,
            dohIps = dohAnswer.ips,
            dohRcode = dohAnswer.rcode,
            tlsSucceeded = tlsSucceeded,
            tlsResetOrSslError = tlsResetOrSslError,
            tlsTimedOut = tlsTimedOut,
            tlsRttMs = tlsRttMs
        )
    }

    private fun queryPlainUdp(payload: ByteArray, serverIp: String, timeoutMs: Int): ByteArray? {
        return runCatching {
            DatagramSocket().use { socket ->
                socket.soTimeout = timeoutMs
                val addr = InetAddress.getByName(serverIp)
                socket.send(DatagramPacket(payload, payload.size, addr, 53))
                val buf = ByteArray(2048)
                val inPkt = DatagramPacket(buf, buf.size)
                socket.receive(inPkt)
                buf.copyOf(inPkt.length)
            }
        }.getOrNull()
    }
}
