package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CarrierProfile
import com.example.model.GameProfile
import com.example.model.IndianServerNode
import com.example.model.LatencyPoint
import com.example.model.LiveTunnelCounters
import com.example.model.NetworkEnvironment
import com.example.model.NodeTelemetry
import com.example.model.OptimizationMode
import com.example.model.RoutingAlgorithmConfig
import com.example.model.Socks5BridgeStats
import com.example.model.VpnTunnelStatus
import com.example.ui.GraphWindow
import com.example.ui.components.RealTimeLatencyGraphCard
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.BaselineAmber
import com.example.ui.theme.SignalEmerald

@Composable
fun PulseDashboardScreen(
    games: List<GameProfile>,
    selectedGameId: String,
    nodes: List<IndianServerNode>,
    selectedNodeId: String,
    telemetry: Map<String, NodeTelemetry>,
    latencyHistory: List<LatencyPoint>,
    graphWindow: GraphWindow,
    networkEnv: NetworkEnvironment,
    effectiveCarrier: CarrierProfile,
    config: RoutingAlgorithmConfig,
    vpnStatus: VpnTunnelStatus,
    counters: LiveTunnelCounters,
    socks5Stats: Socks5BridgeStats,
    hasNotificationPermission: Boolean,
    hasVpnPermission: Boolean,
    onRequestPermissions: () -> Unit,
    onSelectMode: (OptimizationMode) -> Unit,
    onSelectGame: (String) -> Unit,
    onWindowSelected: (GraphWindow) -> Unit,
    onToggleBoost: () -> Unit,
    onNavigateToRoutes: () -> Unit,
    onNavigateToHotspot: () -> Unit,
    onUpdateConfig: ((RoutingAlgorithmConfig) -> RoutingAlgorithmConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeGame = games.firstOrNull { it.id == selectedGameId } ?: games.first()
    val activeNode = nodes.firstOrNull { it.id == selectedNodeId } ?: nodes.first()
    val activeTelemetry = telemetry[activeNode.id]
    val colorScheme = MaterialTheme.colorScheme
    val isConnected = vpnStatus == VpnTunnelStatus.CONNECTED
    var showAdvancedOptions by remember { mutableStateOf(false) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Compact Segmented Mode Switcher (Gaming / Streaming / All Traffic)
            item {
                SegmentedModeBar(
                    selectedMode = config.optimizationMode,
                    onSelectMode = onSelectMode
                )
            }

            // Contextual strip: Compact game pills for Gaming, or 1-line summary for Streaming / All Traffic
            if (config.optimizationMode == OptimizationMode.GAMING) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(games, key = { it.id }) { game ->
                            val selected = game.id == activeGame.id
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onSelectGame(game.id) }
                                    .testTag("quick_game_${game.id}"),
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) colorScheme.primaryContainer else colorScheme.surface,
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (selected) colorScheme.primary else colorScheme.outline
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(
                                                when {
                                                    selected -> colorScheme.primary
                                                    game.isInstalled -> SignalEmerald
                                                    else -> colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                                }
                                            )
                                    )
                                    Text(
                                        text = game.shortName,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) colorScheme.primary else colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // First-install permission readiness card (auto-hidden once granted)
            if (!hasNotificationPermission || !hasVpnPermission) {
                item {
                    PermissionReadinessCard(
                        hasNotificationPermission = hasNotificationPermission,
                        hasVpnPermission = hasVpnPermission,
                        onGrantClick = onRequestPermissions
                    )
                }
            }

            // Streamlined OLED Hero Telemetry Card (Zero infinite animations, zero texture overdraw)
            item {
                CleanHeroCard(
                    mode = config.optimizationMode,
                    activeGame = activeGame,
                    activeNode = activeNode,
                    telemetry = activeTelemetry,
                    networkEnv = networkEnv,
                    effectiveCarrier = effectiveCarrier,
                    config = config,
                    vpnStatus = vpnStatus,
                    onToggleBoost = onToggleBoost,
                    onNavigateToRoutes = onNavigateToRoutes
                )
            }

            // Real-Time Latency Graph
            item {
                RealTimeLatencyGraphCard(
                    points = latencyHistory,
                    selectedWindow = graphWindow,
                    onWindowSelected = onWindowSelected
                )
            }

            // Unified Power, Bridge & Route Card
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, colorScheme.outline, MaterialTheme.shapes.large),
                    shape = MaterialTheme.shapes.large,
                    color = colorScheme.surface
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Crisp single-line status summary
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${activeNode.city} (${activeNode.regionCode}) · MTU ${config.mtuPreset.mtu}B",
                                style = MaterialTheme.typography.labelMedium,
                                color = colorScheme.primary
                            )
                            Text(
                                text = when {
                                    isConnected && config.encryptedDohEnabled ->
                                        "${counters.dohQueriesEncrypted} DoH · ${counters.dnsCacheHits} cache"
                                    isConnected -> "${counters.dnsQueriesRaced} DNS raced"
                                    config.ecoPowerMode -> "Eco Polling"
                                    else -> "Live Polling"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isConnected) SignalEmerald else colorScheme.onSurfaceVariant
                            )
                        }

                        HorizontalDivider(color = colorScheme.outline.copy(alpha = 0.6f))

                        // Essential Toggle 1: Eco Power Saver
                        QuickToggleRow(
                            icon = Icons.Rounded.BatterySaver,
                            title = "Eco Power Mode",
                            subtitle = "Pauses probes in background & slows radio wakeups",
                            checked = config.ecoPowerMode,
                            testTag = "toggle_eco_power",
                            onCheckedChange = { enabled ->
                                onUpdateConfig { it.copy(ecoPowerMode = enabled) }
                            }
                        )

                        // Essential Toggle 2: iPad / Hotspot Bridge
                        QuickToggleRow(
                            icon = Icons.Rounded.WifiTethering,
                            title = "iPad & Hotspot Bridge (:10808)",
                            subtitle = if (socks5Stats.isRunning) {
                                "Active on ${networkEnv.hotspotGatewayIp ?: "Hotspot IP"} · ${socks5Stats.udpPacketsRelayed} UDP"
                            } else {
                                "Relay hotspot traffic for iPad Pro or second device"
                            },
                            checked = config.hotspotSocks5BridgeEnabled,
                            testTag = "toggle_hotspot_bridge_dash",
                            onCheckedChange = { enabled ->
                                onUpdateConfig { it.copy(hotspotSocks5BridgeEnabled = enabled) }
                            }
                        )

                        if (config.hotspotSocks5BridgeEnabled) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colorScheme.surfaceVariant)
                                    .padding(horizontal = 12.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "IP: ${networkEnv.hotspotGatewayIp ?: "Turn on Hotspot"} · Port 10808",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = onNavigateToHotspot,
                                    modifier = Modifier.testTag("dash_hotspot_setup_link")
                                ) {
                                    Text("Guide", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }

                        // Collapsible Advanced Routing Switches to keep UI uncluttered
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { showAdvancedOptions = !showAdvancedOptions }
                                .padding(vertical = 6.dp)
                                .testTag("toggle_advanced_routing"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Advanced Routing Options",
                                style = MaterialTheme.typography.labelMedium,
                                color = colorScheme.onSurfaceVariant
                            )
                            Icon(
                                imageVector = if (showAdvancedOptions) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = "Toggle advanced options",
                                tint = colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        AnimatedVisibility(visible = showAdvancedOptions) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                QuickToggleRow(
                                    icon = Icons.Rounded.AutoAwesome,
                                    title = "Auto-Pick Fastest Server",
                                    subtitle = "Switches automatically if jitter spikes",
                                    checked = config.autoSwitchBestNode,
                                    testTag = "toggle_auto_pick_dash",
                                    onCheckedChange = { enabled ->
                                        onUpdateConfig { it.copy(autoSwitchBestNode = enabled) }
                                    }
                                )
                                QuickToggleRow(
                                    icon = Icons.Rounded.Hub,
                                    title = "Multi-Path Redundancy",
                                    subtitle = "Races primary + backup Indian IX paths",
                                    checked = config.multiPathRedundancy,
                                    testTag = "toggle_multipath",
                                    onCheckedChange = { enabled ->
                                        onUpdateConfig { it.copy(multiPathRedundancy = enabled) }
                                    }
                                )
                                QuickToggleRow(
                                    icon = Icons.Rounded.Lock,
                                    title = "Encrypted DNS (DoH)",
                                    subtitle = "Stops DNS tampering · Game packets stay direct",
                                    checked = config.encryptedDohEnabled,
                                    testTag = "toggle_doh_dash",
                                    onCheckedChange = { enabled ->
                                        onUpdateConfig { it.copy(encryptedDohEnabled = enabled) }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(10.dp)) }
        }
    }
}

@Composable
private fun SegmentedModeBar(
    selectedMode: OptimizationMode,
    onSelectMode: (OptimizationMode) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, colorScheme.outline, RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        color = colorScheme.surface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            OptimizationMode.entries.forEach { mode ->
                val selected = mode == selectedMode
                val icon = when (mode) {
                    OptimizationMode.GAMING -> Icons.Rounded.SportsEsports
                    OptimizationMode.STREAMING -> Icons.Rounded.LiveTv
                    OptimizationMode.DOWNLOADS -> Icons.Rounded.Download
                    OptimizationMode.GENERAL_TURBO -> Icons.Rounded.RocketLaunch
                }
                val accent = when {
                    selected && (mode == OptimizationMode.STREAMING || mode == OptimizationMode.DOWNLOADS) -> SignalEmerald
                    selected -> colorScheme.primary
                    else -> colorScheme.onSurfaceVariant
                }
                val pillBg = when {
                    selected && (mode == OptimizationMode.STREAMING || mode == OptimizationMode.DOWNLOADS) -> colorScheme.secondaryContainer
                    selected -> colorScheme.primaryContainer
                    else -> Color.Transparent
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(pillBg)
                        .clickable { onSelectMode(mode) }
                        .testTag("mode_card_${mode.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = mode.title,
                            tint = accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = mode.shortTitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) accent else colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CleanHeroCard(
    mode: OptimizationMode,
    activeGame: GameProfile,
    activeNode: IndianServerNode,
    telemetry: NodeTelemetry?,
    networkEnv: NetworkEnvironment,
    effectiveCarrier: CarrierProfile,
    config: RoutingAlgorithmConfig,
    vpnStatus: VpnTunnelStatus,
    onToggleBoost: () -> Unit,
    onNavigateToRoutes: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val isConnected = vpnStatus == VpnTunnelStatus.CONNECTED
    val isProbing = vpnStatus == VpnTunnelStatus.PROBING

    val pingText = when {
        telemetry == null -> "—"
        !telemetry.isReachable -> "OFF"
        else -> "${telemetry.currentPingMs}"
    }
    val baselineText = telemetry?.takeIf { it.isReachable }?.baselinePingMs?.let { "${it}ms" } ?: "—"
    val jitterText = telemetry?.takeIf { it.isReachable }?.jitterMs?.let { "±${it}ms" } ?: "—"
    val lossText = telemetry?.let { String.format("%.1f%%", it.packetLossPct) } ?: "0.0%"
    val deltaPct = if (telemetry != null && telemetry.isReachable && telemetry.baselinePingMs > 0) {
        (((telemetry.baselinePingMs - telemetry.currentPingMs) * 100f) / telemetry.baselinePingMs)
            .toInt()
            .coerceAtLeast(0)
    } else 0

    val headlineLabel = when (mode) {
        OptimizationMode.GAMING -> "${activeGame.shortName} · ${activeNode.city}"
        OptimizationMode.STREAMING -> "4K / Live Stream · ${activeNode.city}"
        OptimizationMode.DOWNLOADS -> "Max Throughput · ${activeNode.city}"
        OptimizationMode.GENERAL_TURBO -> "All Traffic · ${activeNode.city}"
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (isConnected) 1.5.dp else 1.dp,
                color = if (isConnected) colorScheme.primary else colorScheme.outline,
                shape = MaterialTheme.shapes.extraLarge
            ),
        shape = MaterialTheme.shapes.extraLarge,
        color = colorScheme.surface
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (isConnected) SignalEmerald else colorScheme.onSurfaceVariant)
                    )
                    Text(
                        text = if (isConnected) "${mode.shortTitle.uppercase()} ACTIVE" else mode.tagline.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isConnected) SignalEmerald else colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onNavigateToRoutes)
                        .testTag("hero_node_chip"),
                    shape = RoundedCornerShape(8.dp),
                    color = colorScheme.surfaceVariant
                ) {
                    Text(
                        text = if (effectiveCarrier != CarrierProfile.OTHER) {
                            "${effectiveCarrier.shortName} · ${activeNode.regionCode}"
                        } else {
                            activeNode.regionCode
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    )
                }
            }

            // Ping Readout + Target Label
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text(
                        text = headlineLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = colorScheme.onSurface
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = pingText,
                            style = MaterialTheme.typography.displayLarge,
                            color = if (isConnected) colorScheme.primary else colorScheme.onSurface
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "ms",
                            style = MaterialTheme.typography.titleLarge,
                            color = colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                        if (deltaPct > 0) {
                            Spacer(Modifier.width(10.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = colorScheme.secondaryContainer,
                                modifier = Modifier.padding(bottom = 10.dp)
                            ) {
                                Text(
                                    text = "-$deltaPct%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SignalEmerald,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }

                // Minimalist inline stats column
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "Direct $baselineText",
                        style = MaterialTheme.typography.labelMedium,
                        color = BaselineAmber
                    )
                    Text(
                        text = "Jitter $jitterText",
                        style = MaterialTheme.typography.labelMedium,
                        color = SignalEmerald
                    )
                    Text(
                        text = "Loss $lossText",
                        style = MaterialTheme.typography.labelSmall,
                        color = if ((telemetry?.packetLossPct ?: 0f) > 2f) AlertCoral else colorScheme.onSurfaceVariant
                    )
                }
            }

            Button(
                onClick = onToggleBoost,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("boost_toggle_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isConnected) colorScheme.secondaryContainer else colorScheme.primary,
                    contentColor = if (isConnected) SignalEmerald else colorScheme.onPrimary
                )
            ) {
                Icon(
                    imageVector = if (isConnected) Icons.Rounded.PowerSettingsNew else Icons.Rounded.Bolt,
                    contentDescription = if (isConnected) "Stop boost" else "Start boost",
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = when {
                        isProbing -> stringResource(R.string.boost_connecting)
                        isConnected -> stringResource(R.string.boost_disconnect)
                        else -> stringResource(R.string.boost_connect)
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun QuickToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun PermissionReadinessCard(
    hasNotificationPermission: Boolean,
    hasVpnPermission: Boolean,
    onGrantClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, colorScheme.primary.copy(alpha = 0.6f), MaterialTheme.shapes.large),
        shape = MaterialTheme.shapes.large,
        color = colorScheme.primaryContainer.copy(alpha = 0.25f)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = "Required permissions",
                    tint = colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text(
                        text = "Permissions Needed",
                        style = MaterialTheme.typography.titleMedium,
                        color = colorScheme.onSurface
                    )
                    Text(
                        text = listOfNotNull(
                            if (!hasVpnPermission) "VPN Tunnel" else null,
                            if (!hasNotificationPermission) "Notifications" else null
                        ).joinToString(" + "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = onGrantClick,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("grant_permissions_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Allow", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
