package com.example.vpn

import com.example.model.Socks5BridgeStats
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.DataInputStream
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicReference

/**
 * RFC 1928 SOCKS5 Relay Server (TCP CONNECT + UDP ASSOCIATE) for tethered devices
 * such as an iPad Pro connected to the phone's Mobile Hotspot.
 *
 * Outbound sockets are protected via VpnService.protect() when running inside PulseVpnService
 * so relayed packets route cleanly over the phone's Jio/cellular uplink without TUN loops.
 */
class HotspotSocks5Server(
    private val port: Int = DEFAULT_PORT,
    private val relayBufferBytes: Int = 16 * 1024,
    private val protectSocket: (Socket) -> Boolean = { true },
    private val protectDatagram: (DatagramSocket) -> Boolean = { true }
) {
    companion object {
        const val DEFAULT_PORT = 10808
        private const val SOCKS_VERSION = 0x05
        private const val CMD_CONNECT = 0x01
        private const val CMD_UDP_ASSOCIATE = 0x03
        private const val ATYP_IPV4 = 0x01
        private const val ATYP_DOMAIN = 0x03
        private const val ATYP_IPV6 = 0x04

        fun parseSocks5UdpDatagram(packet: ByteArray, length: Int): ParsedUdpPacket? {
            if (length < 10) return null
            // RSV(2), FRAG(1)
            if (packet[2] != 0.toByte()) return null // fragmented UDP not supported
            val atyp = packet[3].toInt() and 0xFF
            var offset = 4

            val destHost = when (atyp) {
                ATYP_IPV4 -> {
                    if (length < offset + 4 + 2) return null
                    val addr = InetAddress.getByAddress(packet.copyOfRange(offset, offset + 4))
                    offset += 4
                    addr
                }
                ATYP_DOMAIN -> {
                    if (length < offset + 1) return null
                    val domLen = packet[offset].toInt() and 0xFF
                    offset += 1
                    if (length < offset + domLen + 2) return null
                    val domain = String(packet, offset, domLen, Charsets.UTF_8)
                    offset += domLen
                    InetAddress.getByName(domain)
                }
                ATYP_IPV6 -> {
                    if (length < offset + 16 + 2) return null
                    val addr = InetAddress.getByAddress(packet.copyOfRange(offset, offset + 16))
                    offset += 16
                    addr
                }
                else -> return null
            }

            val destPort = ((packet[offset].toInt() and 0xFF) shl 8) or
                (packet[offset + 1].toInt() and 0xFF)
            offset += 2

            val payload = packet.copyOfRange(offset, length)
            return ParsedUdpPacket(destHost, destPort, payload)
        }

        fun buildSocks5UdpDatagram(
            sourceAddr: InetAddress,
            sourcePort: Int,
            payload: ByteArray
        ): ByteArray {
            val addrBytes = sourceAddr.address
            val atyp = if (addrBytes.size == 4) ATYP_IPV4 else ATYP_IPV6
            val out = ByteBuffer.allocate(4 + addrBytes.size + 2 + payload.size)
            out.put(0x00)
            out.put(0x00)
            out.put(0x00) // FRAG = 0
            out.put(atyp.toByte())
            out.put(addrBytes)
            out.putShort(sourcePort.toShort())
            out.put(payload)
            return out.array()
        }
    }

    data class ParsedUdpPacket(
        val destAddress: InetAddress,
        val destPort: Int,
        val payload: ByteArray
    )

    private val _stats = MutableStateFlow(Socks5BridgeStats(port = port))
    val stats: StateFlow<Socks5BridgeStats> = _stats.asStateFlow()

    private var scope: CoroutineScope? = null
    private var acceptJob: Job? = null
    private var serverSocket: ServerSocket? = null

    fun start() {
        if (_stats.value.isRunning) return
        val newScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope = newScope

        acceptJob = newScope.launch {
            runCatching {
                val ss = ServerSocket().apply {
                    reuseAddress = true
                    bind(InetSocketAddress("0.0.0.0", port))
                }
                serverSocket = ss
                _stats.update {
                    it.copy(isRunning = true, port = ss.localPort, lastError = null)
                }

                while (isActive && !ss.isClosed) {
                    val client = runCatching { ss.accept() }.getOrNull() ?: break
                    launch { handleClient(client) }
                }
            }.onFailure { err ->
                _stats.update {
                    it.copy(isRunning = false, lastError = err.message ?: "Bridge bind failed")
                }
            }
        }
    }

    fun stop() {
        runCatching { serverSocket?.close() }
        serverSocket = null
        acceptJob?.cancel()
        acceptJob = null
        scope?.cancel()
        scope = null
        _stats.value = Socks5BridgeStats(isRunning = false, port = port)
    }

    private suspend fun handleClient(client: Socket) {
        client.use { sock ->
            runCatching {
                sock.tcpNoDelay = true
                sock.soTimeout = 30_000
                val input = DataInputStream(sock.getInputStream())
                val output = sock.getOutputStream()

                // 1. Greeting
                val ver = input.readUnsignedByte()
                if (ver != SOCKS_VERSION) return
                val nMethods = input.readUnsignedByte()
                val methods = ByteArray(nMethods)
                input.readFully(methods)
                if (!methods.contains(0x00.toByte())) {
                    output.write(byteArrayOf(SOCKS_VERSION.toByte(), 0xFF.toByte()))
                    return
                }
                output.write(byteArrayOf(SOCKS_VERSION.toByte(), 0x00))
                output.flush()

                // 2. Request
                val reqVer = input.readUnsignedByte()
                val cmd = input.readUnsignedByte()
                input.readUnsignedByte() // RSV
                val atyp = input.readUnsignedByte()

                val targetHost: String = when (atyp) {
                    ATYP_IPV4 -> {
                        val addr = ByteArray(4)
                        input.readFully(addr)
                        InetAddress.getByAddress(addr).hostAddress ?: return
                    }
                    ATYP_DOMAIN -> {
                        val len = input.readUnsignedByte()
                        val dom = ByteArray(len)
                        input.readFully(dom)
                        String(dom, Charsets.UTF_8)
                    }
                    ATYP_IPV6 -> {
                        val addr = ByteArray(16)
                        input.readFully(addr)
                        InetAddress.getByAddress(addr).hostAddress ?: return
                    }
                    else -> return
                }
                val targetPort = input.readUnsignedShort()

                when (cmd) {
                    CMD_CONNECT -> handleTcpConnect(sock, input, output, targetHost, targetPort)
                    CMD_UDP_ASSOCIATE -> handleUdpAssociate(sock, input, output)
                    else -> {
                        sendReply(output, 0x07, InetAddress.getByAddress(byteArrayOf(0, 0, 0, 0)), 0)
                    }
                }
            }
        }
    }

    private suspend fun handleTcpConnect(
        clientSocket: Socket,
        clientIn: InputStream,
        clientOut: OutputStream,
        host: String,
        port: Int
    ) {
        val remote = Socket()
        protectSocket(remote)
        val connected = runCatching {
            remote.tcpNoDelay = true
            remote.receiveBufferSize = relayBufferBytes.coerceAtLeast(32 * 1024)
            remote.sendBufferSize = relayBufferBytes.coerceAtLeast(32 * 1024)
            remote.connect(InetSocketAddress(host, port), 5000)
            true
        }.getOrDefault(false)

        if (!connected) {
            runCatching { remote.close() }
            sendReply(clientOut, 0x05, InetAddress.getByAddress(byteArrayOf(0, 0, 0, 0)), 0)
            return
        }

        val boundAddr = remote.localAddress ?: InetAddress.getByAddress(byteArrayOf(0, 0, 0, 0))
        sendReply(clientOut, 0x00, boundAddr, remote.localPort)
        clientSocket.soTimeout = 0

        _stats.update { it.copy(activeTcpTunnels = it.activeTcpTunnels + 1) }
        try {
            remote.use { target ->
                val targetIn = target.getInputStream()
                val targetOut = target.getOutputStream()

                kotlinx.coroutines.coroutineScope {
                    val up = launch { pipeStream(clientIn, targetOut) }
                    val down = launch { pipeStream(targetIn, clientOut) }
                    up.join()
                    down.cancel()
                }
            }
        } finally {
            _stats.update {
                it.copy(activeTcpTunnels = (it.activeTcpTunnels - 1).coerceAtLeast(0))
            }
        }
    }

    private suspend fun handleUdpAssociate(
        controlSocket: Socket,
        controlIn: InputStream,
        controlOut: OutputStream
    ) {
        val clientRelaySocket = DatagramSocket(0)
        val remoteRelaySocket = DatagramSocket(0)
        protectDatagram(remoteRelaySocket)

        val localFacingAddr = controlSocket.localAddress
            .takeIf { it is Inet4Address }
            ?: InetAddress.getByAddress(byteArrayOf(0, 0, 0, 0))

        sendReply(controlOut, 0x00, localFacingAddr, clientRelaySocket.localPort)
        controlSocket.soTimeout = 0

        val lastClientEndpoint = AtomicReference<InetSocketAddress?>(null)
        _stats.update { it.copy(activeUdpAssociations = it.activeUdpAssociations + 1) }

        try {
            kotlinx.coroutines.coroutineScope {
                // Watch TCP control socket; closing it terminates the UDP association per RFC 1928
                val controlWatcher = launch {
                    val buf = ByteArray(16)
                    while (isActive) {
                        val n = runCatching { controlIn.read(buf) }.getOrElse { -1 }
                        if (n < 0) break
                    }
                    runCatching { clientRelaySocket.close() }
                    runCatching { remoteRelaySocket.close() }
                }

                // Client (iPad Pro) -> Remote Game Server
                val clientToRemote = launch {
                    val buf = ByteArray(4096)
                    val packet = DatagramPacket(buf, buf.size)
                    while (isActive && !clientRelaySocket.isClosed) {
                        runCatching { clientRelaySocket.receive(packet) }.getOrNull() ?: break
                        val clientEp = InetSocketAddress(packet.address, packet.port)
                        lastClientEndpoint.set(clientEp)

                        val parsed = parseSocks5UdpDatagram(packet.data, packet.length) ?: continue
                        val outPkt = DatagramPacket(
                            parsed.payload,
                            parsed.payload.size,
                            parsed.destAddress,
                            parsed.destPort
                        )
                        runCatching {
                            remoteRelaySocket.send(outPkt)
                            _stats.update { it.copy(udpPacketsRelayed = it.udpPacketsRelayed + 1) }
                        }
                    }
                }

                // Remote Game Server -> Client (iPad Pro)
                val remoteToClient = launch {
                    val buf = ByteArray(4096)
                    val packet = DatagramPacket(buf, buf.size)
                    while (isActive && !remoteRelaySocket.isClosed) {
                        runCatching { remoteRelaySocket.receive(packet) }.getOrNull() ?: break
                        val clientEp = lastClientEndpoint.get() ?: continue
                        val wrapped = buildSocks5UdpDatagram(
                            sourceAddr = packet.address,
                            sourcePort = packet.port,
                            payload = packet.data.copyOf(packet.length)
                        )
                        val outPkt = DatagramPacket(wrapped, wrapped.size, clientEp.address, clientEp.port)
                        runCatching {
                            clientRelaySocket.send(outPkt)
                            _stats.update { it.copy(udpPacketsRelayed = it.udpPacketsRelayed + 1) }
                        }
                    }
                }

                controlWatcher.join()
                clientToRemote.cancel()
                remoteToClient.cancel()
            }
        } finally {
            runCatching { clientRelaySocket.close() }
            runCatching { remoteRelaySocket.close() }
            _stats.update {
                it.copy(activeUdpAssociations = (it.activeUdpAssociations - 1).coerceAtLeast(0))
            }
        }
    }

    private fun pipeStream(input: InputStream, output: OutputStream) {
        val buf = ByteArray(relayBufferBytes.coerceIn(4096, 128 * 1024))
        while (true) {
            val read = runCatching { input.read(buf) }.getOrElse { -1 }
            if (read <= 0) break
            runCatching {
                output.write(buf, 0, read)
                output.flush()
                _stats.update { it.copy(tcpBytesRelayed = it.tcpBytesRelayed + read) }
            }.onFailure { break }
        }
    }

    private fun sendReply(
        output: OutputStream,
        replyCode: Int,
        bindAddress: InetAddress,
        bindPort: Int
    ) {
        val addrBytes = bindAddress.address
        val atyp = if (addrBytes.size == 4) ATYP_IPV4 else ATYP_IPV6
        val buf = ByteBuffer.allocate(4 + addrBytes.size + 2)
        buf.put(SOCKS_VERSION.toByte())
        buf.put(replyCode.toByte())
        buf.put(0x00)
        buf.put(atyp.toByte())
        buf.put(addrBytes)
        buf.putShort(bindPort.toShort())
        output.write(buf.array())
        output.flush()
    }
}
