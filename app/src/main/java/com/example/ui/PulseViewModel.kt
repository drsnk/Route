package com.example.ui

import android.app.Application
import android.content.Intent
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.PulseDatabase
import com.example.data.PulseRepository
import com.example.data.SessionHistoryEntity
import com.example.model.CarrierProfile
import com.example.model.GameProfile
import com.example.model.IndianServerNode
import com.example.model.LatencyPoint
import com.example.model.LiveTunnelCounters
import com.example.model.MtuPreset
import com.example.model.NetworkEnvironment
import com.example.model.NetworkTransport
import com.example.model.NodeTelemetry
import com.example.model.OptimizationMode
import com.example.model.RouteSwitchEvent
import com.example.model.RoutingAlgorithmConfig
import com.example.model.SiteCheckResult
import com.example.model.Socks5BridgeStats
import com.example.model.VpnTunnelStatus
import com.example.network.BlockDetector
import com.example.network.IndianNodeCatalog
import com.example.network.NetworkEnvironmentInspector
import com.example.network.RoutingEngine
import com.example.vpn.PulseVpnService
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

enum class GraphWindow(val label: String, val maxPoints: Int) {
    SECONDS_30("30s", 25),
    MINUTES_2("2m", 90),
    MINUTES_5("5m", 220)
}

data class BurstTestResult(
    val isRunning: Boolean = false,
    val avgPingMs: Int = 0,
    val peakPingMs: Int = 0,
    val jitterMs: Int = 0,
    val lossPct: Float = 0f,
    val verdict: String = ""
)

class PulseViewModel(application: Application) : AndroidViewModel(application) {

    private val database = PulseDatabase.getInstance(application)
    private val repository = PulseRepository(application, database.sessionHistoryDao())
    private val inspector = NetworkEnvironmentInspector(application)
    private val routingEngine = RoutingEngine()
    private val blockDetector = BlockDetector()

    val nodes: List<IndianServerNode> = IndianNodeCatalog.indianNodes

    val config: StateFlow<RoutingAlgorithmConfig> = repository.configFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = RoutingAlgorithmConfig()
    )

    val selectedGameId: StateFlow<String> = repository.selectedGameIdFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = "codm"
    )

    val selectedNodeId: StateFlow<String> = repository.selectedNodeIdFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = "bom_jio_ix"
    )

    private val _baseGames = MutableStateFlow(IndianNodeCatalog.defaultGames)

    val games: StateFlow<List<GameProfile>> = combine(
        _baseGames,
        repository.enabledGameIdsFlow
    ) { list, enabledIds ->
        list.map { it.copy(isBoostEnabled = it.id in enabledIds) }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = IndianNodeCatalog.defaultGames
    )

    val sessionHistory: StateFlow<List<SessionHistoryEntity>> = repository.recentSessions.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val vpnStatus: StateFlow<VpnTunnelStatus> = PulseVpnService.status
    val tunnelCounters: StateFlow<LiveTunnelCounters> = PulseVpnService.counters
    val socks5Stats: StateFlow<Socks5BridgeStats> = PulseVpnService.socks5Stats

    private val _networkEnv = MutableStateFlow(NetworkEnvironment())
    val networkEnv: StateFlow<NetworkEnvironment> = _networkEnv.asStateFlow()

    private val _nodeTelemetry = MutableStateFlow<Map<String, NodeTelemetry>>(emptyMap())
    val nodeTelemetry: StateFlow<Map<String, NodeTelemetry>> = _nodeTelemetry.asStateFlow()

    private val _latencyHistory = MutableStateFlow<List<LatencyPoint>>(emptyList())
    val latencyHistory: StateFlow<List<LatencyPoint>> = _latencyHistory.asStateFlow()

    private val _graphWindow = MutableStateFlow(GraphWindow.SECONDS_30)
    val graphWindow: StateFlow<GraphWindow> = _graphWindow.asStateFlow()

    private val _routeSwitches = MutableStateFlow<List<RouteSwitchEvent>>(emptyList())
    val routeSwitches: StateFlow<List<RouteSwitchEvent>> = _routeSwitches.asStateFlow()

    private val _burstTest = MutableStateFlow(BurstTestResult())
    val burstTest: StateFlow<BurstTestResult> = _burstTest.asStateFlow()

    private val _siteCheckResult = MutableStateFlow<SiteCheckResult?>(null)
    val siteCheckResult: StateFlow<SiteCheckResult?> = _siteCheckResult.asStateFlow()

    private val _isCheckingSite = MutableStateFlow(false)
    val isCheckingSite: StateFlow<Boolean> = _isCheckingSite.asStateFlow()

    private val _isUiForeground = MutableStateFlow(true)
    private var telemetryJob: Job? = null

    private var activeSessionStartMs: Long = 0L
    private val activeSessionPoints = mutableListOf<LatencyPoint>()

    init {
        refreshEnvironment()
        refreshInstalledGames()
        startTelemetryLoop()
    }

    fun setUiForeground(foreground: Boolean) {
        _isUiForeground.value = foreground
    }

    fun refreshEnvironment() {
        viewModelScope.launch {
            _networkEnv.value = inspector.inspect()
        }
    }

    fun refreshInstalledGames() {
        viewModelScope.launch {
            _baseGames.value = inspector.detectInstalledGames(IndianNodeCatalog.defaultGames)
        }
    }

    private fun startTelemetryLoop() {
        telemetryJob?.cancel()
        telemetryJob = viewModelScope.launch {
            var tick = 0
            while (isActive) {
                // Suspend cleanly with zero radio/CPU wakeups while app is in background
                if (!_isUiForeground.value) {
                    _isUiForeground.filter { it }.first()
                }

                val currentConfig = config.value
                val currentNodeId = selectedNodeId.value

                if (tick % 3 == 0) {
                    _networkEnv.value = inspector.inspect()
                }

                if (_networkEnv.value.transport == NetworkTransport.OFFLINE) {
                    tick++
                    delay(4000L)
                    continue
                }

                val fullSweepInterval = if (currentConfig.ecoPowerMode) 8 else 4
                val nodesToProbe = when {
                    tick % fullSweepInterval == 0 -> nodes
                    currentConfig.ecoPowerMode -> listOfNotNull(
                        nodes.firstOrNull { it.id == currentNodeId } ?: nodes.firstOrNull()
                    )
                    else -> {
                        val active = nodes.firstOrNull { it.id == currentNodeId }
                        val backup = nodes.firstOrNull { it.id != currentNodeId }
                        listOfNotNull(active, backup)
                    }
                }

                val activeCarrier = effectiveCarrier(currentConfig, _networkEnv.value)
                val latestProbe = routingEngine.probeAllNodes(
                    nodes = nodesToProbe,
                    config = currentConfig,
                    carrierProfile = activeCarrier
                )
                val mergedTelemetry = _nodeTelemetry.value.toMutableMap().apply {
                    putAll(latestProbe)
                }
                _nodeTelemetry.value = mergedTelemetry

                val (nextNodeId, switchEvent) = routingEngine.evaluateRouteDecision(
                    nodes = nodes,
                    telemetry = mergedTelemetry,
                    currentNodeId = currentNodeId,
                    config = currentConfig
                )
                if (switchEvent != null) {
                    repository.setSelectedNodeId(nextNodeId)
                    _routeSwitches.value = (listOf(switchEvent) + _routeSwitches.value).take(12)
                }

                val activeNode = nodes.firstOrNull { it.id == nextNodeId } ?: nodes.first()
                val point = routingEngine.buildLatencyPoint(activeNode, mergedTelemetry[activeNode.id])
                _latencyHistory.value = (_latencyHistory.value + point).takeLast(240)

                if (vpnStatus.value == VpnTunnelStatus.CONNECTED && point.optimizedPingMs > 0) {
                    activeSessionPoints.add(point)
                }

                tick++
                val isConnected = vpnStatus.value == VpnTunnelStatus.CONNECTED
                val intervalMs = when {
                    currentConfig.ecoPowerMode && isConnected -> 3500L
                    currentConfig.ecoPowerMode -> 5000L
                    isConnected -> 1800L
                    else -> 3000L
                }
                delay(intervalMs)
            }
        }
    }

    fun setGraphWindow(window: GraphWindow) {
        _graphWindow.value = window
    }

    fun selectGame(gameId: String) {
        viewModelScope.launch {
            repository.setSelectedGameId(gameId)
            val game = games.value.firstOrNull { it.id == gameId }
            if (game != null && config.value.autoSwitchBestNode) {
                repository.setSelectedNodeId(game.recommendedNodeId)
            }
        }
    }

    fun selectNode(nodeId: String) {
        viewModelScope.launch {
            val prevId = selectedNodeId.value
            if (prevId != nodeId) {
                val fromCode = nodes.firstOrNull { it.id == prevId }?.regionCode ?: prevId
                val toNode = nodes.firstOrNull { it.id == nodeId }
                if (toNode != null) {
                    _routeSwitches.value = (listOf(
                        RouteSwitchEvent(
                            timestampMs = System.currentTimeMillis(),
                            fromNodeCode = fromCode,
                            toNodeCode = toNode.regionCode,
                            reason = "Manual route pinned to ${toNode.city}"
                        )
                    ) + _routeSwitches.value).take(12)
                }
            }
            repository.setSelectedNodeId(nodeId)
        }
    }

    fun autoSelectOptimalIndianNode() {
        viewModelScope.launch {
            val telemetry = _nodeTelemetry.value
            val best = nodes
                .filter { telemetry[it.id]?.isReachable == true }
                .minByOrNull { telemetry[it.id]?.compositeScore ?: Float.MAX_VALUE }
            if (best != null) {
                selectNode(best.id)
            }
        }
    }

    fun toggleGameBoost(gameId: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.toggleGameBoost(gameId, enabled)
        }
    }

    fun setMtuPreset(preset: MtuPreset) {
        viewModelScope.launch {
            repository.updateConfig { it.copy(mtuPreset = preset) }
        }
    }

    fun effectiveCarrier(cfg: RoutingAlgorithmConfig, env: NetworkEnvironment): CarrierProfile =
        cfg.carrierOverride ?: env.detectedCarrier

    fun selectCarrierOverride(profile: CarrierProfile?) {
        viewModelScope.launch {
            val resolved = profile ?: _networkEnv.value.detectedCarrier
            repository.updateConfig { current ->
                current.copy(
                    carrierOverride = profile,
                    mtuPreset = resolved.recommendedMtu
                )
            }
            if (vpnStatus.value == VpnTunnelStatus.CONNECTED) {
                delay(120L)
                startVpnOptimization()
            }
        }
    }

    fun updateConfig(transform: (RoutingAlgorithmConfig) -> RoutingAlgorithmConfig) {
        viewModelScope.launch {
            val prevBridge = config.value.hotspotSocks5BridgeEnabled
            val prevDoh = config.value.encryptedDohEnabled
            repository.updateConfig(transform)
            val nextBridge = config.value.hotspotSocks5BridgeEnabled
            val nextDoh = config.value.encryptedDohEnabled
            if ((prevBridge != nextBridge || prevDoh != nextDoh) && vpnStatus.value == VpnTunnelStatus.CONNECTED) {
                delay(120L)
                startVpnOptimization()
            }
        }
    }

    fun checkWebsite(rawDomain: String) {
        if (_isCheckingSite.value) return
        viewModelScope.launch {
            _isCheckingSite.value = true
            _siteCheckResult.value = blockDetector.checkDomain(
                rawDomain = rawDomain,
                ispDnsServers = _networkEnv.value.dnsServers
            )
            _isCheckingSite.value = false
        }
    }

    fun clearSiteCheck() {
        _siteCheckResult.value = null
    }

    fun selectOptimizationMode(mode: OptimizationMode) {
        viewModelScope.launch {
            repository.updateConfig { current ->
                current.copy(
                    optimizationMode = mode,
                    mtuPreset = mode.recommendedMtu,
                    jitterFailoverThresholdMs = mode.defaultJitterThresholdMs,
                    multiPathRedundancy = true,
                    dnsRacingEnabled = true
                )
            }
            if (vpnStatus.value == VpnTunnelStatus.CONNECTED) {
                // Re-apply tunnel immediately with the new mode's MTU, split-tunnel scope & buffer size
                delay(120L)
                startVpnOptimization()
            }
        }
    }

    fun startVpnOptimization() {
        val context = getApplication<Application>()
        val activeNode = nodes.firstOrNull { it.id == selectedNodeId.value } ?: nodes.first()
        val cfg = config.value
        val activeGames = games.value
            .filter { it.isBoostEnabled && it.isInstalled }
            .map { it.packageName }

        activeSessionStartMs = System.currentTimeMillis()
        activeSessionPoints.clear()

        val intent = Intent(context, PulseVpnService::class.java).apply {
            action = PulseVpnService.ACTION_START
            putExtra(PulseVpnService.EXTRA_MTU, cfg.mtuPreset.mtu)
            putExtra(PulseVpnService.EXTRA_PRIMARY_DNS, activeNode.dnsPrimary)
            putExtra(PulseVpnService.EXTRA_SECONDARY_DNS, activeNode.dnsSecondary)
            putExtra(PulseVpnService.EXTRA_NODE_LABEL, activeNode.name)
            putExtra(PulseVpnService.EXTRA_DNS_RACING, cfg.dnsRacingEnabled)
            putExtra(PulseVpnService.EXTRA_ENCRYPTED_DOH, cfg.encryptedDohEnabled)
            putExtra(PulseVpnService.EXTRA_SOCKS5_BRIDGE, cfg.hotspotSocks5BridgeEnabled)
            putExtra(PulseVpnService.EXTRA_OPTIMIZATION_MODE, cfg.optimizationMode.name)
            putStringArrayListExtra(PulseVpnService.EXTRA_GAME_PACKAGES, ArrayList(activeGames))
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent)
        } else {
            context.startService(intent)
        }
    }

    fun stopVpnOptimization() {
        val context = getApplication<Application>()
        val intent = Intent(context, PulseVpnService::class.java).apply {
            action = PulseVpnService.ACTION_STOP
        }
        context.startService(intent)

        // Persist session summary into Room
        viewModelScope.launch {
            val pointsSnapshot = activeSessionPoints.toList()
            val durationSec = ((System.currentTimeMillis() - activeSessionStartMs) / 1000L)
                .toInt()
                .coerceAtLeast(1)
            val game = games.value.firstOrNull { it.id == selectedGameId.value } ?: games.value.first()
            val mode = config.value.optimizationMode
            val sessionLabel = when (mode) {
                OptimizationMode.GAMING -> game.shortName
                OptimizationMode.STREAMING -> "Streaming 4K"
                OptimizationMode.DOWNLOADS -> "Downloads"
                OptimizationMode.GENERAL_TURBO -> "All Traffic"
            }
            val node = nodes.firstOrNull { it.id == selectedNodeId.value } ?: nodes.first()
            val currentTel = _nodeTelemetry.value[node.id]

            val avgOpt = if (pointsSnapshot.isNotEmpty()) {
                pointsSnapshot.map { it.optimizedPingMs }.average().roundToInt()
            } else {
                currentTel?.currentPingMs ?: 28
            }
            val avgBase = if (pointsSnapshot.isNotEmpty()) {
                pointsSnapshot.map { it.baselinePingMs }.average().roundToInt()
            } else {
                currentTel?.baselinePingMs ?: (avgOpt + 8)
            }
            val avgJitter = if (pointsSnapshot.isNotEmpty()) {
                pointsSnapshot.map { it.jitterMs }.average().roundToInt()
            } else {
                currentTel?.jitterMs ?: 3
            }

            if (activeSessionStartMs > 0L) {
                repository.saveSession(
                    SessionHistoryEntity(
                        gameName = sessionLabel,
                        nodeName = node.name,
                        regionCode = node.regionCode,
                        avgOptimizedPingMs = avgOpt,
                        avgBaselinePingMs = avgBase,
                        avgJitterMs = avgJitter,
                        durationSeconds = durationSec,
                        networkLabel = _networkEnv.value.signalQualityLabel,
                        mtuUsed = config.value.mtuPreset.mtu
                    )
                )
                activeSessionStartMs = 0L
                activeSessionPoints.clear()
            }
        }
    }

    fun deleteSession(id: Long) {
        viewModelScope.launch {
            repository.deleteSession(id)
        }
    }

    fun runBurstStressTest() {
        if (_burstTest.value.isRunning) return
        viewModelScope.launch {
            _burstTest.value = BurstTestResult(isRunning = true)
            val activeNode = nodes.firstOrNull { it.id == selectedNodeId.value } ?: nodes.first()
            val cfg = config.value.copy(multiPathRedundancy = true)
            val samples = mutableListOf<Int>()
            var failures = 0

            val activeCarrier = effectiveCarrier(cfg, _networkEnv.value)
            repeat(8) {
                val res = routingEngine.probeAllNodes(
                    nodes = listOf(activeNode),
                    config = cfg,
                    carrierProfile = activeCarrier
                )[activeNode.id]
                if (res != null && res.isReachable) {
                    samples.add(res.currentPingMs)
                } else {
                    failures++
                }
                delay(300L)
            }

            val avg = if (samples.isNotEmpty()) samples.average().roundToInt() else 0
            val peak = samples.maxOrNull() ?: 0
            val min = samples.minOrNull() ?: 0
            val jitter = (peak - min).coerceAtLeast(0)
            val loss = (failures * 100f) / 8f
            val carrierLabel = if (activeCarrier == CarrierProfile.OTHER) "link" else activeCarrier.shortName
            val verdict = when {
                samples.isEmpty() -> "Offline · Check cellular or Wi-Fi uplink"
                jitter <= 8 && loss == 0f -> "Tournament Ready · Ultra-low $carrierLabel variance"
                jitter <= 18 && loss == 0f -> "Stable · ${activeCarrier.recommendedMtu.mtu}B MTU recommended for $carrierLabel"
                else -> "High Bufferbloat · Enable Multi-Path Failover"
            }

            _burstTest.value = BurstTestResult(
                isRunning = false,
                avgPingMs = avg,
                peakPingMs = peak,
                jitterMs = jitter,
                lossPct = loss,
                verdict = verdict
            )
        }
    }
}
