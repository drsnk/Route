package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.CarrierProfile
import com.example.model.IndianServerNode
import com.example.model.NodeTelemetry
import com.example.model.RouteSwitchEvent
import com.example.model.RoutingAlgorithmConfig
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.BaselineAmber
import com.example.ui.theme.SignalEmerald
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun RoutesNodesScreen(
    nodes: List<IndianServerNode>,
    selectedNodeId: String,
    telemetry: Map<String, NodeTelemetry>,
    effectiveCarrier: CarrierProfile,
    config: RoutingAlgorithmConfig,
    routeSwitches: List<RouteSwitchEvent>,
    onSelectNode: (String) -> Unit,
    onAutoSelectBest: () -> Unit,
    onUpdateConfig: ((RoutingAlgorithmConfig) -> RoutingAlgorithmConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val sortedNodes = nodes.sortedBy {
        telemetry[it.id]?.compositeScore ?: (1000f + it.hopEstimate)
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Indian IX Nodes",
                            style = MaterialTheme.typography.headlineMedium,
                            color = colorScheme.onBackground
                        )
                        Text(
                            text = if (effectiveCarrier == CarrierProfile.OTHER) {
                                "Live TCP RTT & India peering composite ranking"
                            } else {
                                "Live TCP RTT & ${effectiveCarrier.shortName} peering composite ranking"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Button(
                        onClick = onAutoSelectBest,
                        modifier = Modifier.testTag("auto_select_node_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colorScheme.primaryContainer,
                            contentColor = colorScheme.primary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "Auto-select optimal Indian node",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Best IX", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            items(sortedNodes, key = { it.id }) { node ->
                val t = telemetry[node.id]
                val isSelected = node.id == selectedNodeId
                IndianNodeRowCard(
                    node = node,
                    telemetry = t,
                    effectiveCarrier = effectiveCarrier,
                    isSelected = isSelected,
                    onClick = { onSelectNode(node.id) }
                )
            }

            // Custom Routing Algorithm Tuning Card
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
                            text = "ALGORITHM PARAMETERS",
                            style = MaterialTheme.typography.labelMedium,
                            color = colorScheme.onSurfaceVariant
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Auto-Failover Routing", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Switches Indian IX automatically on jitter spike",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = config.autoSwitchBestNode,
                                onCheckedChange = { enabled ->
                                    onUpdateConfig { it.copy(autoSwitchBestNode = enabled) }
                                },
                                modifier = Modifier.testTag("switch_auto_failover")
                            )
                        }

                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Jitter Failover Threshold",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "${config.jitterFailoverThresholdMs} ms",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colorScheme.primary
                                )
                            }
                            Slider(
                                value = config.jitterFailoverThresholdMs.toFloat(),
                                onValueChange = { value ->
                                    onUpdateConfig {
                                        it.copy(jitterFailoverThresholdMs = value.roundToInt())
                                    }
                                },
                                valueRange = 6f..30f,
                                steps = 11,
                                modifier = Modifier.testTag("slider_jitter_threshold")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Parallel DNS Racing", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Races primary + secondary DNS over protected sockets",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = config.dnsRacingEnabled,
                                onCheckedChange = { enabled ->
                                    onUpdateConfig { it.copy(dnsRacingEnabled = enabled) }
                                },
                                modifier = Modifier.testTag("switch_dns_racing")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Dark Telemetry Cockpit", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Toggle high-contrast obsidian vs daylight mode",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = config.darkTheme,
                                onCheckedChange = { enabled ->
                                    onUpdateConfig { it.copy(darkTheme = enabled) }
                                },
                                modifier = Modifier.testTag("switch_dark_theme")
                            )
                        }
                    }
                }
            }

            // Route Switch Audit Log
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
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SwapHoriz,
                                contentDescription = "Route switches",
                                tint = colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "DYNAMIC ROUTE SWITCH LOG",
                                style = MaterialTheme.typography.labelMedium,
                                color = colorScheme.onSurfaceVariant
                            )
                        }

                        if (routeSwitches.isEmpty()) {
                            Text(
                                text = "Current corridor is stable. Failover transitions will appear here.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colorScheme.onSurfaceVariant
                            )
                        } else {
                            val fmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
                            routeSwitches.take(5).forEach { ev ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${ev.fromNodeCode} → ${ev.toNodeCode}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = SignalEmerald
                                        )
                                        Text(
                                            text = ev.reason,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = fmt.format(Date(ev.timestampMs)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun IndianNodeRowCard(
    node: IndianServerNode,
    telemetry: NodeTelemetry?,
    effectiveCarrier: CarrierProfile,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val pingColor = when {
        telemetry == null || !telemetry.isReachable -> AlertCoral
        telemetry.currentPingMs <= 35 -> SignalEmerald
        telemetry.currentPingMs <= 70 -> colorScheme.primary
        else -> BaselineAmber
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) colorScheme.primary else colorScheme.outline,
                shape = MaterialTheme.shapes.medium
            )
            .clickable(onClick = onClick)
            .testTag("node_card_${node.id}"),
        shape = MaterialTheme.shapes.medium,
        color = if (isSelected) colorScheme.primaryContainer.copy(alpha = 0.25f) else colorScheme.surface
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = node.regionCode.take(3),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSelected) colorScheme.primary else colorScheme.onSurface
                        )
                    }
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = node.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = colorScheme.onSurface
                            )
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Selected route",
                                    tint = colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Text(
                            text = "${node.provider} · ~${node.hopEstimate} hops",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = when {
                            telemetry == null -> "…"
                            !telemetry.isReachable -> "N/A"
                            else -> "${telemetry.currentPingMs} ms"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        color = pingColor
                    )
                    Text(
                        text = telemetry?.takeIf { it.isReachable }
                            ?.let { "±${it.jitterMs}ms · ${String.format("%.0f%%", it.packetLossPct)} loss" }
                            ?: "Probing…",
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Active Carrier Peering Affinity Meter
            val peeringAffinity = node.peeringAffinityFor(effectiveCarrier)
            val peeringLabel = if (effectiveCarrier == CarrierProfile.OTHER) {
                "INDIA PEERING $peeringAffinity%"
            } else {
                "${effectiveCarrier.shortName.uppercase()} PEERING $peeringAffinity%"
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = peeringLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(colorScheme.surfaceVariant)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(peeringAffinity / 100f)
                            .clip(CircleShape)
                            .background(
                                if (peeringAffinity >= 90) SignalEmerald else colorScheme.primary
                            )
                    )
                }
                if (node.recommendedForHotspot) {
                    Text(
                        text = "HOTSPOT OK",
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.primary
                    )
                }
            }
        }
    }
}
