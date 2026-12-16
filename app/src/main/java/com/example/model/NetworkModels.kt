package com.example.model

enum class NetworkTransport {
    CELLULAR_5G,
    CELLULAR_4G,
    WIFI,
    HOTSPOT_CLIENT,
    ETHERNET,
    OFFLINE
}

enum class MtuPreset(val mtu: Int, val label: String, val description: String) {
    JIO_CLAT_1380(1380, "1380 B · Jio 464XLAT", "Eliminates IPv6-to-IPv4 CLAT fragmentation on Jio 4G/5G"),
    HOTSPOT_SAFE_1420(1420, "1420 B · Hotspot Safe", "Prevents Wi-Fi AP & RNDIS tethering packet splits"),
    STANDARD_1500(1500, "1500 B · Standard", "Default Ethernet/Fiber MTU without clamping")
}

enum class VpnTunnelStatus {
    DISCONNECTED,
    PROBING,
    CONNECTED,
    ERROR
}

data class IndianServerNode(
    val id: String,
    val name: String,
    val city: String,
    val regionCode: String,
    val provider: String,
    val probeHost: String,
    val probePort: Int,
    val dnsPrimary: String,
    val dnsSecondary: String,
    val jioPeeringAffinity: Int, // 1..100 score for Jio IX direct peering
    val hopEstimate: Int,
    val recommendedForHotspot: Boolean
)

data class NodeTelemetry(
    val nodeId: String,
    val currentPingMs: Int,
    val baselinePingMs: Int,
    val jitterMs: Int,
    val packetLossPct: Float,
    val compositeScore: Float,
    val isReachable: Boolean,
    val lastUpdatedMs: Long
)

data class LatencyPoint(
    val timestampMs: Long,
    val optimizedPingMs: Int,
    val baselinePingMs: Int,
    val jitterMs: Int,
    val packetLossEvent: Boolean,
    val activeNodeCode: String
)

data class NetworkEnvironment(
    val transport: NetworkTransport = NetworkTransport.OFFLINE,
    val carrierName: String = "Scanning…",
    val isJioDetected: Boolean = false,
    val isIpv6ClatActive: Boolean = false,
    val isHotspotTetheringActive: Boolean = false,
    val hotspotInterfaceName: String? = null,
    val hotspotGatewayIp: String? = null,
    val activeInterfaces: List<String> = emptyList(),
    val detectedMtu: Int = 1500,
    val recommendedMtu: MtuPreset = MtuPreset.JIO_CLAT_1380,
    val dnsServers: List<String> = emptyList(),
    val signalQualityLabel: String = "Checking link"
)

data class GameProfile(
    val id: String,
    val name: String,
    val shortName: String,
    val packageName: String,
    val category: String,
    val targetServerRegion: String,
    val portsSummary: String,
    val recommendedNodeId: String,
    val isInstalled: Boolean = false,
    val isBoostEnabled: Boolean = true
)

data class RoutingAlgorithmConfig(
    val multiPathRedundancy: Boolean = true,
    val autoSwitchBestNode: Boolean = true,
    val jitterFailoverThresholdMs: Int = 14,
    val mtuPreset: MtuPreset = MtuPreset.JIO_CLAT_1380,
    val jioClatOptimization: Boolean = true,
    val hotspotStabilizerEnabled: Boolean = true,
    val dnsRacingEnabled: Boolean = true,
    val hotspotSocks5BridgeEnabled: Boolean = true,
    val darkTheme: Boolean = true
)

data class RouteSwitchEvent(
    val timestampMs: Long,
    val fromNodeCode: String,
    val toNodeCode: String,
    val reason: String
)

data class LiveTunnelCounters(
    val packetsInspected: Long = 0L,
    val dnsQueriesRaced: Long = 0L,
    val lastDnsRaceWinner: String = "—",
    val lastDnsRaceMs: Int = 0
)

data class Socks5BridgeStats(
    val isRunning: Boolean = false,
    val port: Int = 10808,
    val activeTcpTunnels: Int = 0,
    val activeUdpAssociations: Int = 0,
    val udpPacketsRelayed: Long = 0L,
    val tcpBytesRelayed: Long = 0L,
    val lastError: String? = null
)
