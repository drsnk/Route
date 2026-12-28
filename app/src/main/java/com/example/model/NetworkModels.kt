package com.example.model

enum class NetworkTransport {
    CELLULAR_5G,
    CELLULAR_4G,
    WIFI,
    HOTSPOT_CLIENT,
    ETHERNET,
    OFFLINE
}

enum class CarrierProfile(
    val shortName: String,
    val displayName: String,
    val badgeTitle: String,
    val recommendedMtu: MtuPreset,
    val optimizationNote: String
) {
    JIO(
        shortName = "Jio",
        displayName = "Reliance Jio 4G/5G",
        badgeTitle = "JIO 464XLAT PROFILE",
        recommendedMtu = MtuPreset.JIO_CLAT_1380,
        optimizationNote = "IPv6-to-IPv4 464XLAT MTU clamp & direct Jio IX peering"
    ),
    AIRTEL(
        shortName = "Airtel",
        displayName = "Bharti Airtel 4G/5G",
        badgeTitle = "AIRTEL 4G/5G PROFILE",
        recommendedMtu = MtuPreset.HOTSPOT_SAFE_1420,
        optimizationNote = "Balanced 1420B MTU & Bharti/NIXI low-hop IX routing"
    ),
    VI(
        shortName = "Vi",
        displayName = "Vi (Vodafone Idea) 4G/5G",
        badgeTitle = "VI 4G/5G PROFILE",
        recommendedMtu = MtuPreset.JIO_CLAT_1380,
        optimizationNote = "Anti-fragmentation 1380B MTU & CGNAT jitter pacing"
    ),
    WIFI(
        shortName = "Wi-Fi",
        displayName = "Wi-Fi / Broadband",
        badgeTitle = "WIFI BROADBAND PROFILE",
        recommendedMtu = MtuPreset.STANDARD_1500,
        optimizationNote = "Full 1500B payload MTU & lowest-latency fiber IX selection"
    ),
    OTHER(
        shortName = "Auto",
        displayName = "Indian Network",
        badgeTitle = "INDIA AUTO PROFILE",
        recommendedMtu = MtuPreset.HOTSPOT_SAFE_1420,
        optimizationNote = "Adaptive multi-path routing for Indian mobile & broadband"
    )
}

enum class OptimizationMode(
    val title: String,
    val shortTitle: String,
    val tagline: String,
    val recommendedMtu: MtuPreset,
    val defaultJitterThresholdMs: Int,
    val socketBufferBytes: Int
) {
    GAMING(
        title = "Gaming Mode",
        shortTitle = "Gaming",
        tagline = "Lowest ping & anti-jitter for CODM, BGMI",
        recommendedMtu = MtuPreset.JIO_CLAT_1380,
        defaultJitterThresholdMs = 14,
        socketBufferBytes = 16 * 1024
    ),
    STREAMING(
        title = "Streaming Mode",
        shortTitle = "Stream",
        tagline = "Zero-buffer 4K & lag-free live streams",
        recommendedMtu = MtuPreset.HOTSPOT_SAFE_1420,
        defaultJitterThresholdMs = 28,
        socketBufferBytes = 64 * 1024
    ),
    DOWNLOADS(
        title = "Downloads Mode",
        shortTitle = "Download",
        tagline = "Max throughput & zero TCP stalls",
        recommendedMtu = MtuPreset.STANDARD_1500,
        defaultJitterThresholdMs = 35,
        socketBufferBytes = 128 * 1024
    ),
    GENERAL_TURBO(
        title = "Fastest All Mode",
        shortTitle = "All",
        tagline = "Accelerates browsing, calls & all apps",
        recommendedMtu = MtuPreset.HOTSPOT_SAFE_1420,
        defaultJitterThresholdMs = 18,
        socketBufferBytes = 32 * 1024
    )
}

enum class MtuPreset(val mtu: Int, val label: String, val description: String) {
    JIO_CLAT_1380(1380, "1380 B · Jio & Vi Safe", "Eliminates IPv6/464XLAT & CGNAT fragmentation on Jio & Vi"),
    HOTSPOT_SAFE_1420(1420, "1420 B · Airtel & Hotspot", "Balanced throughput for Airtel 4G/5G, streaming & hotspots"),
    STANDARD_1500(1500, "1500 B · Wi-Fi / Max", "Full payload size for Wi-Fi broadband & fast downloads")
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
    val airtelPeeringAffinity: Int = jioPeeringAffinity,
    val viPeeringAffinity: Int = jioPeeringAffinity,
    val wifiPeeringAffinity: Int = jioPeeringAffinity,
    val hopEstimate: Int,
    val recommendedForHotspot: Boolean
) {
    fun peeringAffinityFor(profile: CarrierProfile): Int = when (profile) {
        CarrierProfile.JIO -> jioPeeringAffinity
        CarrierProfile.AIRTEL -> airtelPeeringAffinity
        CarrierProfile.VI -> viPeeringAffinity
        CarrierProfile.WIFI -> wifiPeeringAffinity
        CarrierProfile.OTHER -> (jioPeeringAffinity + airtelPeeringAffinity + viPeeringAffinity) / 3
    }
}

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
    val detectedCarrier: CarrierProfile = CarrierProfile.OTHER,
    val detectedMccMnc: String = "",
    val isJioDetected: Boolean = false,
    val isAirtelDetected: Boolean = false,
    val isViDetected: Boolean = false,
    val isWifiDetected: Boolean = false,
    val isIpv6ClatActive: Boolean = false,
    val isHotspotTetheringActive: Boolean = false,
    val hotspotInterfaceName: String? = null,
    val hotspotGatewayIp: String? = null,
    val activeInterfaces: List<String> = emptyList(),
    val detectedMtu: Int = 1500,
    val recommendedMtu: MtuPreset = MtuPreset.HOTSPOT_SAFE_1420,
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
    val isBoostEnabled: Boolean = false
)

data class RoutingAlgorithmConfig(
    val optimizationMode: OptimizationMode = OptimizationMode.GAMING,
    val carrierOverride: CarrierProfile? = null, // null = Auto-detect active SIM / Wi-Fi
    val multiPathRedundancy: Boolean = true,
    val autoSwitchBestNode: Boolean = true,
    val jitterFailoverThresholdMs: Int = 14,
    val mtuPreset: MtuPreset = MtuPreset.JIO_CLAT_1380,
    val jioClatOptimization: Boolean = true,
    val hotspotStabilizerEnabled: Boolean = true,
    val dnsRacingEnabled: Boolean = true,
    val encryptedDohEnabled: Boolean = true,
    val hotspotSocks5BridgeEnabled: Boolean = false,
    val ecoPowerMode: Boolean = true,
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
    val dohQueriesEncrypted: Long = 0L,
    val dnsCacheHits: Long = 0L,
    val lastDnsRaceWinner: String = "—",
    val lastDnsRaceMs: Int = 0
)

enum class SiteBlockVerdict(val label: String) {
    ACCESSIBLE("REACHABLE"),
    DNS_TAMPERED("DNS TAMPERED"),
    SNI_OR_DPI_BLOCKED("DPI / SNI BLOCK"),
    IP_OR_TIMEOUT_BLOCKED("IP BLOCK / TIMEOUT"),
    ERROR("CHECK ERROR")
}

data class SiteCheckResult(
    val domain: String,
    val verdict: SiteBlockVerdict,
    val summary: String,
    val ispDnsIps: List<String> = emptyList(),
    val dohDnsIps: List<String> = emptyList(),
    val tlsRttMs: Int = 0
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
