package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.GameProfile
import com.example.model.IndianServerNode
import com.example.model.LatencyPoint
import com.example.model.LiveTunnelCounters
import com.example.model.NetworkEnvironment
import com.example.model.NodeTelemetry
import com.example.model.RoutingAlgorithmConfig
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
    config: RoutingAlgorithmConfig,
    vpnStatus: VpnTunnelStatus,
    counters: LiveTunnelCounters,
    hasNotificationPermission: Boolean,
    hasVpnPermission: Boolean,
    onRequestPermissions: () -> Unit,
    onSelectGame: (String) -> Unit,
    onWindowSelected: (GraphWindow) -> Unit,
    onToggleBoost: () -> Unit,
    onNavigateToRoutes: () -> Unit,
    onUpdateConfig: ((RoutingAlgorithmConfig) -> RoutingAlgorithmConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeGame = games.firstOrNull { it.id == selectedGameId } ?: games.first()
    val activeNode = nodes.firstOrNull { it.id == selectedNodeId } ?: nodes.first()
    val activeTelemetry = telemetry[activeNode.id]
    val standbyNode = nodes
        .filter { it.id != activeNode.id && telemetry[it.id]?.isReachable == true }
        .minByOrNull { telemetry[it.id]?.compositeScore ?: Float.MAX_VALUE }

    val colorScheme = MaterialTheme.colorScheme
    val isConnected = vpnStatus == VpnTunnelStatus.CONNECTED

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Game quick-selector strip
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(games, key = { it.id }) { game ->
                        val selected = game.id == activeGame.id
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectGame(game.id) }
                                .testTag("quick_game_${game.id}"),
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) colorScheme.primaryContainer else colorScheme.surface,
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (selected) colorScheme.primary else colorScheme.outline
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                selected -> colorScheme.primary
                                                game.isInstalled -> SignalEmerald
                                                else -> colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                            }
                                        )
                                )
                                Text(
                                    text = game.shortName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) colorScheme.primary else colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // First-install permission readiness card (hidden once granted)
            if (!hasNotificationPermission || !hasVpnPermission) {
                item {
                    PermissionReadinessCard(
                        hasNotificationPermission = hasNotificationPermission,
                        hasVpnPermission = hasVpnPermission,
                        onGrantClick = onRequestPermissions
                    )
                }
            }

            // Hero Telemetry + Boost Control Card
            item {
                HeroTelemetryCard(
                    activeGame = activeGame,
                    activeNode = activeNode,
                    telemetry = activeTelemetry,
                    networkEnv = networkEnv,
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

            // Multi-Path Topology & Live TUN Counters
            item {
                MultiPathTopologyCard(
                    activeNode = activeNode,
                    standbyNode = standbyNode,
                    networkEnv = networkEnv,
                    config = config,
                    isConnected = isConnected,
                    counters = counters
                )
            }

            // Quick Routing Algorithm Controls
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
                        Text(
                            text = "JIO & HOTSPOT ROUTING ENGINE",
                            style = MaterialTheme.typography.labelMedium,
                            color = colorScheme.onSurfaceVariant
                        )
                        QuickToggleRow(
                            icon = Icons.Rounded.Hub,
                            title = "Multi-Path Redundancy",
                            subtitle = "Races primary + backup Indian IX peering",
                            checked = config.multiPathRedundancy,
                            testTag = "toggle_multipath",
                            onCheckedChange = { enabled ->
                                onUpdateConfig { it.copy(multiPathRedundancy = enabled) }
                            }
                        )
                        QuickToggleRow(
                            icon = Icons.Rounded.CellTower,
                            title = "Jio 464XLAT MTU Clamp (1380B)",
                            subtitle = "Prevents IPv6-to-IPv4 packet fragmentation",
                            checked = config.jioClatOptimization,
                            testTag = "toggle_jio_clat",
                            onCheckedChange = { enabled ->
                                onUpdateConfig { it.copy(jioClatOptimization = enabled) }
                            }
                        )
                        QuickToggleRow(
                            icon = Icons.Rounded.WifiTethering,
                            title = "Hotspot Tethering Stabilizer",
                            subtitle = "Anti-bufferbloat pacing for mobile hotspot",
                            checked = config.hotspotStabilizerEnabled,
                            testTag = "toggle_hotspot_stabilizer",
                            onCheckedChange = { enabled ->
                                onUpdateConfig { it.copy(hotspotStabilizerEnabled = enabled) }
                            }
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun HeroTelemetryCard(
    activeGame: GameProfile,
    activeNode: IndianServerNode,
    telemetry: NodeTelemetry?,
    networkEnv: NetworkEnvironment,
    config: RoutingAlgorithmConfig,
    vpnStatus: VpnTunnelStatus,
    onToggleBoost: () -> Unit,
    onNavigateToRoutes: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val isConnected = vpnStatus == VpnTunnelStatus.CONNECTED
    val isProbing = vpnStatus == VpnTunnelStatus.PROBING

    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.75f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_alpha"
    )

    val borderColor by animateColorAsState(
        targetValue = if (isConnected) colorScheme.primary else colorScheme.outline,
        label = "hero_border"
    )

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

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.5.dp, borderColor, MaterialTheme.shapes.extraLarge),
        shape = MaterialTheme.shapes.extraLarge,
        color = colorScheme.surface
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Generated Indian Fiber Corridor Hero Art backdrop
            Image(
                painter = painterResource(id = R.drawable.img_india_corridor_hero_1797407511217),
                contentDescription = "Indian server routing corridor map",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .alpha(if (isConnected) 0.34f else 0.20f)
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                colorScheme.surface.copy(alpha = 0.65f),
                                colorScheme.surface.copy(alpha = 0.94f)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Status & Carrier Chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (isConnected) colorScheme.secondaryContainer
                                else colorScheme.surfaceVariant
                            )
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isConnected) SignalEmerald else colorScheme.onSurfaceVariant
                                )
                                .alpha(if (isConnected) glowAlpha + 0.25f else 1f)
                        )
                        Text(
                            text = if (isConnected) "TUNNEL ACTIVE" else "STANDBY",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isConnected) SignalEmerald else colorScheme.onSurfaceVariant
                        )
                    }

                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onNavigateToRoutes)
                            .testTag("hero_node_chip"),
                        shape = RoundedCornerShape(10.dp),
                        color = colorScheme.tertiaryContainer
                    ) {
                        Text(
                            text = networkEnv.signalQualityLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = colorScheme.onTertiaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                // Giant Ping Display + Selected Route
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column {
                        Text(
                            text = "${activeGame.name} · ${activeNode.regionCode}",
                            style = MaterialTheme.typography.titleMedium,
                            color = colorScheme.onSurface
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = pingText,
                                style = MaterialTheme.typography.displayLarge,
                                color = if (isConnected) colorScheme.primary else colorScheme.onSurface
                            )
                            Spacer(Modifier.width(6.dp))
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
                                        text = "-$deltaPct% ping",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = SignalEmerald,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = activeNode.city.uppercase(),
                            style = MaterialTheme.typography.labelLarge,
                            color = colorScheme.primary
                        )
                        Text(
                            text = "MTU ${config.mtuPreset.mtu}B",
                            style = MaterialTheme.typography.labelMedium,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                }

                // 3 Compact Telemetry Pills
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TelemetryMiniStat(
                        label = "ISP DIRECT",
                        value = baselineText,
                        valueColor = BaselineAmber,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryMiniStat(
                        label = "JITTER",
                        value = jitterText,
                        valueColor = SignalEmerald,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryMiniStat(
                        label = "LOSS",
                        value = lossText,
                        valueColor = if ((telemetry?.packetLossPct ?: 0f) > 2f) AlertCoral else colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Primary Optimize Button
                Button(
                    onClick = onToggleBoost,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("boost_toggle_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isConnected) colorScheme.secondaryContainer else colorScheme.primary,
                        contentColor = if (isConnected) SignalEmerald else colorScheme.onPrimary
                    )
                ) {
                    Icon(
                        imageVector = if (isConnected) Icons.Rounded.PowerSettingsNew else Icons.Rounded.Bolt,
                        contentDescription = if (isConnected) "Stop optimization" else "Start optimization",
                        modifier = Modifier.size(22.dp)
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
}

@Composable
private fun TelemetryMiniStat(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp)),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                color = valueColor
            )
        }
    }
}

@Composable
private fun MultiPathTopologyCard(
    activeNode: IndianServerNode,
    standbyNode: IndianServerNode?,
    networkEnv: NetworkEnvironment,
    config: RoutingAlgorithmConfig,
    isConnected: Boolean,
    counters: LiveTunnelCounters
) {
    val colorScheme = MaterialTheme.colorScheme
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "MULTI-PATH CORRIDOR",
                    style = MaterialTheme.typography.labelMedium,
                    color = colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (isConnected) "TUN LIVE · ${counters.dnsQueriesRaced} DNS RACED"
                    else "READY · ${activeNode.hopEstimate} HOPS",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isConnected) SignalEmerald else colorScheme.primary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TopologyNodeBox(
                    icon = if (networkEnv.isHotspotTetheringActive) Icons.Rounded.WifiTethering else Icons.Rounded.CellTower,
                    title = if (networkEnv.isJioDetected) "JIO UPLINK" else "DEVICE",
                    subtitle = "${config.mtuPreset.mtu}B MTU",
                    accent = colorScheme.tertiary,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "→",
                    style = MaterialTheme.typography.titleLarge,
                    color = colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
                TopologyNodeBox(
                    icon = Icons.Rounded.Router,
                    title = activeNode.regionCode,
                    subtitle = activeNode.city,
                    accent = colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "→",
                    style = MaterialTheme.typography.titleLarge,
                    color = SignalEmerald,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
                TopologyNodeBox(
                    icon = Icons.Rounded.Dns,
                    title = standbyNode?.regionCode ?: "FAILOVER",
                    subtitle = if (counters.lastDnsRaceMs > 0) "${counters.lastDnsRaceMs}ms DNS" else "Standby IX",
                    accent = SignalEmerald,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun TopologyNodeBox(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp)),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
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
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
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
            .border(1.dp, colorScheme.primary.copy(alpha = 0.65f), MaterialTheme.shapes.large),
        shape = MaterialTheme.shapes.large,
        color = colorScheme.primaryContainer.copy(alpha = 0.28f)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = "Required permissions",
                    tint = colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "FIRST-INSTALL PERMISSIONS REQUIRED",
                    style = MaterialTheme.typography.labelMedium,
                    color = colorScheme.primary
                )
            }
            Text(
                text = "Allow VPN tunnel routing and foreground status notifications so PulseRoute can stabilize ping and run the Hotspot SOCKS5 bridge reliably.",
                style = MaterialTheme.typography.bodyMedium,
                color = colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PermissionStatusChip(
                    label = if (hasNotificationPermission) "Notifications · OK" else "Notifications · Needed",
                    granted = hasNotificationPermission,
                    modifier = Modifier.weight(1f)
                )
                PermissionStatusChip(
                    label = if (hasVpnPermission) "VPN Tunnel · OK" else "VPN Tunnel · Needed",
                    granted = hasVpnPermission,
                    modifier = Modifier.weight(1f)
                )
            }
            Button(
                onClick = onGrantClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("grant_permissions_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colorScheme.primary,
                    contentColor = colorScheme.onPrimary
                )
            ) {
                Text(
                    text = "Grant Required Permissions",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun PermissionStatusChip(
    label: String,
    granted: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = if (granted) MaterialTheme.colorScheme.secondaryContainer
        else MaterialTheme.colorScheme.surfaceVariant
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (granted) SignalEmerald else BaselineAmber,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}
