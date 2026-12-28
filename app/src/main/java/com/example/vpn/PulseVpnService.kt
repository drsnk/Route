package com.example.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.model.LiveTunnelCounters
import com.example.model.OptimizationMode
import com.example.model.Socks5BridgeStats
import com.example.model.VpnTunnelStatus
import com.example.network.DohDnsClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.nio.ByteBuffer

class PulseVpnService : VpnService() {

    companion object {
        const val ACTION_START = "com.example.vpn.START"
        const val ACTION_STOP = "com.example.vpn.STOP"
        const val EXTRA_MTU = "extra_mtu"
        const val EXTRA_PRIMARY_DNS = "extra_primary_dns"
        const val EXTRA_SECONDARY_DNS = "extra_secondary_dns"
        const val EXTRA_NODE_LABEL = "extra_node_label"
        const val EXTRA_GAME_PACKAGES = "extra_game_packages"
        const val EXTRA_DNS_RACING = "extra_dns_racing"
        const val EXTRA_ENCRYPTED_DOH = "extra_encrypted_doh"
        const val EXTRA_SOCKS5_BRIDGE = "extra_socks5_bridge"
        const val EXTRA_OPTIMIZATION_MODE = "extra_optimization_mode"

        private const val CHANNEL_ID = "pulseroute_tunnel"
        private const val NOTIFICATION_ID = 4401
        private const val TUN_ADDRESS = "10.88.0.1"
        private const val VIRTUAL_DNS_IP = "10.88.0.2"

        private val _status = MutableStateFlow(VpnTunnelStatus.DISCONNECTED)
        val status: StateFlow<VpnTunnelStatus> = _status.asStateFlow()

        private val _counters = MutableStateFlow(LiveTunnelCounters())
        val counters: StateFlow<LiveTunnelCounters> = _counters.asStateFlow()

        private val _socks5Stats = MutableStateFlow(Socks5BridgeStats())
        val socks5Stats: StateFlow<Socks5BridgeStats> = _socks5Stats.asStateFlow()

        private val _activeConfigLabel = MutableStateFlow("Idle")
        val activeConfigLabel: StateFlow<String> = _activeConfigLabel.asStateFlow()
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var tunInterface: ParcelFileDescriptor? = null
    private var packetLoopJob: Job? = null
    private var socks5Server: HotspotSocks5Server? = null
    private var socks5StatsJob: Job? = null
    private val dohClient = DohDnsClient()

    private var primaryDns: String = "1.1.1.1"
    private var secondaryDns: String = "8.8.8.8"
    private var dnsRacingEnabled: Boolean = true
    private var encryptedDohEnabled: Boolean = true

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopTunnel()
                return START_NOT_STICKY
            }
            ACTION_START, null -> {
                val mtu = intent?.getIntExtra(EXTRA_MTU, 1380) ?: 1380
                primaryDns = intent?.getStringExtra(EXTRA_PRIMARY_DNS) ?: "1.1.1.1"
                secondaryDns = intent?.getStringExtra(EXTRA_SECONDARY_DNS) ?: "8.8.8.8"
                val nodeLabel = intent?.getStringExtra(EXTRA_NODE_LABEL) ?: "Mumbai IX"
                val gamePackages = intent?.getStringArrayListExtra(EXTRA_GAME_PACKAGES) ?: arrayListOf()
                dnsRacingEnabled = intent?.getBooleanExtra(EXTRA_DNS_RACING, true) ?: true
                encryptedDohEnabled = intent?.getBooleanExtra(EXTRA_ENCRYPTED_DOH, true) ?: true
                val socks5BridgeEnabled = intent?.getBooleanExtra(EXTRA_SOCKS5_BRIDGE, false) ?: false
                val modeName = intent?.getStringExtra(EXTRA_OPTIMIZATION_MODE)
                val mode = OptimizationMode.entries.firstOrNull { it.name == modeName }
                    ?: OptimizationMode.GAMING

                startForegroundWithNotification(nodeLabel, mtu, socks5BridgeEnabled, mode)
                startTunnel(mtu, nodeLabel, gamePackages, socks5BridgeEnabled, mode)
            }
        }
        return START_STICKY
    }

    private fun startForegroundWithNotification(
        nodeLabel: String,
        mtu: Int,
        socks5BridgeEnabled: Boolean,
        mode: OptimizationMode
    ) {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.vpn_notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.vpn_notification_channel_desc)
            }
            nm.createNotificationChannel(channel)
        }

        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, PulseVpnService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val bridgeSuffix = if (socks5BridgeEnabled) " · SOCKS5 :10808" else ""
        val dnsModeLabel = if (encryptedDohEnabled) "DoH + DNS Cache" else "DNS Racing"
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("${mode.title} · $nodeLabel")
            .setContentText("MTU ${mtu}B · $dnsModeLabel$bridgeSuffix")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setOngoing(true)
            .setContentIntent(openAppIntent)
            .addAction(0, "Stop", stopIntent)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun startTunnel(
        mtu: Int,
        nodeLabel: String,
        gamePackages: List<String>,
        socks5BridgeEnabled: Boolean,
        mode: OptimizationMode
    ) {
        packetLoopJob?.cancel()
        stopSocks5Bridge()
        runCatching { tunInterface?.close() }
        tunInterface = null

        _status.value = VpnTunnelStatus.PROBING
        _activeConfigLabel.value = "${mode.shortTitle} · $nodeLabel · ${mtu}B"

        runCatching {
            val builder = Builder()
                .setSession("PulseRoute ${mode.shortTitle} · $nodeLabel")
                .setMtu(mtu)
                .addAddress(TUN_ADDRESS, 32)
                .addDnsServer(VIRTUAL_DNS_IP)
                .addRoute(VIRTUAL_DNS_IP, 32)
                .allowBypass()

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                builder.setMetered(false)
            }

            // In Gaming Mode, split-tunnel installed games if present; in Streaming & All-Traffic modes,
            // optimize DNS routing for every app on the device.
            val installedApplied = if (mode == OptimizationMode.GAMING) {
                gamePackages.count { pkg ->
                    runCatching {
                        builder.addAllowedApplication(pkg)
                        true
                    }.getOrDefault(false)
                }
            } else {
                0
            }
            if (installedApplied == 0) {
                runCatching { builder.addDisallowedApplication(packageName) }
            }

            tunInterface = builder.establish()
                ?: throw IllegalStateException("VpnService.Builder.establish() returned null")

            _status.value = VpnTunnelStatus.CONNECTED
            startPacketLoop(tunInterface!!)
            if (socks5BridgeEnabled) {
                startSocks5Bridge(mode.socketBufferBytes)
            }
        }.onFailure {
            _status.value = VpnTunnelStatus.ERROR
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun startSocks5Bridge(relayBufferBytes: Int) {
        val server = HotspotSocks5Server(
            port = HotspotSocks5Server.DEFAULT_PORT,
            relayBufferBytes = relayBufferBytes,
            protectSocket = { protect(it) },
            protectDatagram = { protect(it) }
        )
        socks5Server = server
        server.start()
        socks5StatsJob = serviceScope.launch {
            server.stats.collect { stats ->
                _socks5Stats.value = stats
            }
        }
    }

    private fun stopSocks5Bridge() {
        socks5StatsJob?.cancel()
        socks5StatsJob = null
        socks5Server?.stop()
        socks5Server = null
        _socks5Stats.value = Socks5BridgeStats()
    }

    private fun startPacketLoop(pfd: ParcelFileDescriptor) {
        packetLoopJob = serviceScope.launch {
            val input = FileInputStream(pfd.fileDescriptor)
            val output = FileOutputStream(pfd.fileDescriptor)
            val buffer = ByteArray(4096)

            while (tunInterface != null) {
                val length = runCatching { input.read(buffer) }.getOrElse { -1 }
                if (length <= 0) {
                    if (length < 0) break
                    continue
                }

                val packet = buffer.copyOf(length)
                val currentCount = _counters.value.packetsInspected + 1
                _counters.value = _counters.value.copy(packetsInspected = currentCount)

                // Handle IPv4 UDP DNS queries sent to our virtual DNS 10.88.0.2:53
                if (isIpv4UdpDnsPacket(packet)) {
                    launch {
                        handleDnsPacket(packet, output)
                    }
                }
            }
        }
    }

    private suspend fun handleDnsPacket(requestPacket: ByteArray, output: FileOutputStream) {
        val ipHeaderLen = (requestPacket[0].toInt() and 0x0F) * 4
        if (requestPacket.size < ipHeaderLen + 8) return

        val payloadOffset = ipHeaderLen + 8
        val dnsPayload = requestPacket.copyOfRange(payloadOffset, requestPacket.size)
        if (dnsPayload.isEmpty()) return

        val startNs = System.nanoTime()

        // 1. Sub-millisecond local TTL cache hit
        val cached = dohClient.getCached(dnsPayload)
        if (cached != null) {
            val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).toInt().coerceAtLeast(1)
            _counters.value = _counters.value.copy(
                dnsQueriesRaced = _counters.value.dnsQueriesRaced + 1,
                dnsCacheHits = _counters.value.dnsCacheHits + 1,
                lastDnsRaceWinner = "Cache",
                lastDnsRaceMs = elapsedMs
            )
            val responsePacket = buildIpv4UdpResponse(requestPacket, ipHeaderLen, cached)
            synchronized(output) {
                runCatching { output.write(responsePacket) }
            }
            return
        }

        // 2. Try encrypted RFC 8484 DoH first if enabled (never touches game UDP/TCP packets)
        var usedDoh = false
        var dnsResponse: ByteArray? = null
        var winnerLabel = primaryDns

        if (encryptedDohEnabled) {
            val endpoints = if (dnsRacingEnabled) {
                DohDnsClient.DEFAULT_ENDPOINTS.take(2)
            } else {
                listOf(DohDnsClient.DEFAULT_ENDPOINTS.first())
            }
            val (dohResp, dohWinner) = dohClient.raceEndpoints(dnsPayload, endpoints, timeoutMs = 1500)
            if (dohResp != null) {
                dnsResponse = dohResp
                winnerLabel = dohWinner
                usedDoh = true
            }
        }

        // 3. Fallback to ultra-fast plain UDP DNS racing if DoH is disabled or timed out
        if (dnsResponse == null) {
            val (udpResp, udpWinner) = if (dnsRacingEnabled && secondaryDns != primaryDns) {
                raceDnsServers(dnsPayload, primaryDns, secondaryDns)
            } else {
                querySingleDns(dnsPayload, primaryDns)?.let { it to primaryDns } ?: (null to primaryDns)
            }
            dnsResponse = udpResp
            winnerLabel = udpWinner
        }

        if (dnsResponse == null) return

        dohClient.putCache(dnsPayload, dnsResponse)

        val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).toInt().coerceAtLeast(1)
        _counters.value = _counters.value.copy(
            dnsQueriesRaced = _counters.value.dnsQueriesRaced + 1,
            dohQueriesEncrypted = _counters.value.dohQueriesEncrypted + (if (usedDoh) 1 else 0),
            lastDnsRaceWinner = winnerLabel,
            lastDnsRaceMs = elapsedMs
        )

        val responsePacket = buildIpv4UdpResponse(requestPacket, ipHeaderLen, dnsResponse)
        synchronized(output) {
            runCatching { output.write(responsePacket) }
        }
    }

    private suspend fun raceDnsServers(
        dnsPayload: ByteArray,
        firstIp: String,
        secondIp: String
    ): Pair<ByteArray?, String> {
        return kotlinx.coroutines.coroutineScope {
            val d1 = async { querySingleDns(dnsPayload, firstIp) }
            val d2 = async { querySingleDns(dnsPayload, secondIp) }

            val winner = select<Pair<ByteArray?, String>> {
                d1.onAwait { res ->
                    if (res != null) res to firstIp else (d2.await() to secondIp)
                }
                d2.onAwait { res ->
                    if (res != null) res to secondIp else (d1.await() to firstIp)
                }
            }
            d1.cancel()
            d2.cancel()
            winner
        }
    }

    private fun querySingleDns(dnsPayload: ByteArray, serverIp: String): ByteArray? {
        return runCatching {
            DatagramSocket().use { socket ->
                protect(socket)
                socket.soTimeout = 1200
                val address = InetAddress.getByName(serverIp)
                val outPacket = DatagramPacket(dnsPayload, dnsPayload.size, address, 53)
                socket.send(outPacket)

                val recvBuf = ByteArray(2048)
                val inPacket = DatagramPacket(recvBuf, recvBuf.size)
                socket.receive(inPacket)
                recvBuf.copyOf(inPacket.length)
            }
        }.getOrNull()
    }

    private fun isIpv4UdpDnsPacket(packet: ByteArray): Boolean {
        if (packet.size < 28) return false
        val version = (packet[0].toInt() ushr 4) and 0x0F
        if (version != 4) return false
        val protocol = packet[9].toInt() and 0xFF
        if (protocol != 17) return false // UDP
        val ihl = (packet[0].toInt() and 0x0F) * 4
        if (packet.size < ihl + 8) return false
        val destPort = ((packet[ihl + 2].toInt() and 0xFF) shl 8) or (packet[ihl + 3].toInt() and 0xFF)
        return destPort == 53
    }

    private fun buildIpv4UdpResponse(
        req: ByteArray,
        reqIhl: Int,
        udpPayload: ByteArray
    ): ByteArray {
        val totalLength = 20 + 8 + udpPayload.size
        val resp = ByteArray(totalLength)

        // IPv4 Header (20 bytes)
        resp[0] = 0x45.toByte()
        resp[1] = 0x00
        resp[2] = ((totalLength ushr 8) and 0xFF).toByte()
        resp[3] = (totalLength and 0xFF).toByte()
        resp[4] = req[4]
        resp[5] = req[5]
        resp[6] = 0x40.toByte() // Don't fragment
        resp[7] = 0x00
        resp[8] = 64.toByte() // TTL
        resp[9] = 17.toByte() // UDP
        // Swap src/dst IP
        System.arraycopy(req, 16, resp, 12, 4)
        System.arraycopy(req, 12, resp, 16, 4)

        val ipChecksum = computeIpChecksum(resp, 20)
        resp[10] = ((ipChecksum ushr 8) and 0xFF).toByte()
        resp[11] = (ipChecksum and 0xFF).toByte()

        // UDP Header (8 bytes) - swap src/dst ports
        resp[20] = req[reqIhl + 2]
        resp[21] = req[reqIhl + 3]
        resp[22] = req[reqIhl]
        resp[23] = req[reqIhl + 1]

        val udpLength = 8 + udpPayload.size
        resp[24] = ((udpLength ushr 8) and 0xFF).toByte()
        resp[25] = (udpLength and 0xFF).toByte()
        resp[26] = 0x00
        resp[27] = 0x00

        System.arraycopy(udpPayload, 0, resp, 28, udpPayload.size)

        val udpChecksum = computeUdpChecksum(resp, udpLength)
        resp[26] = ((udpChecksum ushr 8) and 0xFF).toByte()
        resp[27] = (udpChecksum and 0xFF).toByte()

        return resp
    }

    private fun computeIpChecksum(header: ByteArray, length: Int): Int {
        var sum = 0
        var i = 0
        while (i < length) {
            if (i == 10) {
                i += 2
                continue
            }
            val word = ((header[i].toInt() and 0xFF) shl 8) or (header[i + 1].toInt() and 0xFF)
            sum += word
            i += 2
        }
        while ((sum ushr 16) != 0) {
            sum = (sum and 0xFFFF) + (sum ushr 16)
        }
        return sum.inv() and 0xFFFF
    }

    private fun computeUdpChecksum(packet: ByteArray, udpLength: Int): Int {
        var sum = 0
        // Pseudo-header: src IP (12..15), dst IP (16..19), zero + proto (17), udpLength
        for (i in 12 until 20 step 2) {
            sum += ((packet[i].toInt() and 0xFF) shl 8) or (packet[i + 1].toInt() and 0xFF)
        }
        sum += 17
        sum += udpLength

        var i = 20
        val end = 20 + udpLength
        while (i + 1 < end) {
            if (i == 26) {
                i += 2
                continue
            }
            sum += ((packet[i].toInt() and 0xFF) shl 8) or (packet[i + 1].toInt() and 0xFF)
            i += 2
        }
        if (i < end) {
            sum += (packet[i].toInt() and 0xFF) shl 8
        }
        while ((sum ushr 16) != 0) {
            sum = (sum and 0xFFFF) + (sum ushr 16)
        }
        val checksum = sum.inv() and 0xFFFF
        return if (checksum == 0) 0xFFFF else checksum
    }

    private fun stopTunnel() {
        packetLoopJob?.cancel()
        packetLoopJob = null
        stopSocks5Bridge()
        dohClient.clearCache()
        runCatching { tunInterface?.close() }
        tunInterface = null
        _status.value = VpnTunnelStatus.DISCONNECTED
        _activeConfigLabel.value = "Idle"
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onRevoke() {
        stopTunnel()
        super.onRevoke()
    }

    override fun onDestroy() {
        stopTunnel()
        serviceScope.cancel()
        super.onDestroy()
    }
}
