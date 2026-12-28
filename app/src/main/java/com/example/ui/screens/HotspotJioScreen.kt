package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CarrierProfile
import com.example.model.LiveTunnelCounters
import com.example.model.MtuPreset
import com.example.model.NetworkEnvironment
import com.example.model.RoutingAlgorithmConfig
import com.example.model.SiteCheckResult
import com.example.model.Socks5BridgeStats
import com.example.model.VpnTunnelStatus
import com.example.ui.BurstTestResult
import com.example.ui.components.DnsSecurityCard
import com.example.ui.theme.BaselineAmber
import com.example.ui.theme.SignalEmerald

@Composable
fun HotspotJioScreen(
    networkEnv: NetworkEnvironment,
    effectiveCarrier: CarrierProfile,
    config: RoutingAlgorithmConfig,
    burstTest: BurstTestResult,
    vpnStatus: VpnTunnelStatus,
    counters: LiveTunnelCounters,
    siteCheckResult: SiteCheckResult?,
    isCheckingSite: Boolean,
    socks5Stats: Socks5BridgeStats,
    onRefreshEnvironment: () -> Unit,
    onSelectCarrierOverride: (CarrierProfile?) -> Unit,
    onSelectMtuPreset: (MtuPreset) -> Unit,
    onRunBurstTest: () -> Unit,
    onToggleEncryptedDoh: (Boolean) -> Unit,
    onCheckSite: (String) -> Unit,
    onClearSiteCheck: () -> Unit,
    onToggleSocks5Bridge: (Boolean) -> Unit,
    onToggleBoost: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, colorScheme.outline, MaterialTheme.shapes.extraLarge),
                    shape = MaterialTheme.shapes.extraLarge,
                    color = colorScheme.surface
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(165.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_hotspot_bridge_1797407510674),
                                contentDescription = "Carrier and hotspot bridge stabilizer illustration",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(14.dp),
                                shape = RoundedCornerShape(10.dp),
                                color = colorScheme.surface.copy(alpha = 0.88f)
                            ) {
                                Text(
                                    text = effectiveCarrier.badgeTitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Carrier & Hotspot Shield",
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = colorScheme.onSurface
                                    )
                                    Text(
                                        text = networkEnv.signalQualityLabel,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = SignalEmerald
                                    )
                                }
                                IconButton(
                                    onClick = onRefreshEnvironment,
                                    modifier = Modifier.testTag("refresh_network_env_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "Refresh network interfaces",
                                        tint = colorScheme.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }

                            DiagnosticLine("Carrier / Link", networkEnv.carrierName)
                            if (networkEnv.detectedMccMnc.isNotEmpty()) {
                                DiagnosticLine("MCC / MNC", networkEnv.detectedMccMnc)
                            }
                            DiagnosticLine(
                                "IPv6 / 464XLAT CLAT",
                                if (networkEnv.isIpv6ClatActive) "Active (v4-rmnet translation)" else "Standard Dual-Stack / IPv4"
                            )
                            DiagnosticLine(
                                "Hotspot Tethering",
                                if (networkEnv.isHotspotTetheringActive) {
                                    "Active (${networkEnv.hotspotInterfaceName ?: "Wi-Fi AP"} · ${networkEnv.hotspotGatewayIp ?: "NAT"})"
                                } else {
                                    "Standby · Enable phone hotspot to bridge devices"
                                }
                            )
                            DiagnosticLine(
                                "OS Interfaces",
                                networkEnv.activeInterfaces.joinToString(", ").ifEmpty { "None detected" }
                            )
                            DiagnosticLine(
                                "Link DNS",
                                networkEnv.dnsServers.joinToString(", ").ifEmpty { "System Auto" }
                            )
                        }
                    }
                }
            }

            // Carrier Profile Auto-Detect / Manual Override Selector
            item {
                val carrierOptions = listOf(
                    null,
                    CarrierProfile.JIO,
                    CarrierProfile.AIRTEL,
                    CarrierProfile.VI,
                    CarrierProfile.WIFI
                )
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
                        Text(
                            text = "CARRIER PROFILE (AUTO-DETECT + OVERRIDE)",
                            style = MaterialTheme.typography.labelMedium,
                            color = colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(carrierOptions, key = { it?.name ?: "AUTO" }) { option ->
                                val selected = config.carrierOverride == option
                                val label = if (option == null) {
                                    if (networkEnv.detectedCarrier != CarrierProfile.OTHER) {
                                        "Auto (${networkEnv.detectedCarrier.shortName})"
                                    } else {
                                        "Auto"
                                    }
                                } else {
                                    option.shortName
                                }
                                val tag = "carrier_chip_${option?.name?.lowercase() ?: "auto"}"
                                Surface(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(12.dp))
                                        .border(
                                            1.dp,
                                            if (selected) colorScheme.primary else colorScheme.outline,
                                            RoundedCornerShape(12.dp)
                                        )
                                        .clickable { onSelectCarrierOverride(option) }
                                        .testTag(tag),
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) colorScheme.primaryContainer
                                    else colorScheme.surfaceVariant
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (selected) colorScheme.primary else colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                        Text(
                            text = effectiveCarrier.optimizationNote,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // MTU Clamping Selector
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
                        Text(
                            text = "MTU CLAMPING (CARRIER + HOTSPOT)",
                            style = MaterialTheme.typography.labelMedium,
                            color = colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Jio & Vi often encapsulate IPv4 inside IPv6/464XLAT headers (1380B safe). Airtel & hotspots perform best at 1420B, while Wi-Fi broadband supports 1500B.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onSurfaceVariant
                        )

                        MtuPreset.entries.forEach { preset ->
                            val selected = preset == config.mtuPreset
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(
                                        1.dp,
                                        if (selected) colorScheme.primary else colorScheme.outline,
                                        RoundedCornerShape(12.dp)
                                    )
                                    .clickable { onSelectMtuPreset(preset) }
                                    .testTag("mtu_preset_${preset.mtu}"),
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) colorScheme.primaryContainer.copy(alpha = 0.28f)
                                else colorScheme.surfaceVariant
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = preset.label,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = if (selected) colorScheme.primary else colorScheme.onSurface
                                        )
                                        Text(
                                            text = preset.description,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "Selected MTU preset",
                                            tint = colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5s Burst Bufferbloat / Jitter Probe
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Speed,
                                contentDescription = "Burst jitter probe",
                                tint = colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "${if (effectiveCarrier == CarrierProfile.OTHER) "INDIA" else effectiveCarrier.shortName.uppercase()} BUFFERBLOAT & BURST PROBE",
                                style = MaterialTheme.typography.labelMedium,
                                color = colorScheme.onSurfaceVariant
                            )
                        }

                        Button(
                            onClick = onRunBurstTest,
                            enabled = !burstTest.isRunning,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("run_burst_probe_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colorScheme.primary,
                                contentColor = colorScheme.onPrimary
                            )
                        ) {
                            if (burstTest.isRunning) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = colorScheme.onPrimary
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Probing 8-Packet Burst…", style = MaterialTheme.typography.labelLarge)
                            } else {
                                Text("Run Burst Stability Probe", style = MaterialTheme.typography.labelLarge)
                            }
                        }

                        if (burstTest.verdict.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                    color = colorScheme.surfaceVariant
                                ) {
                                    Column(Modifier.padding(10.dp)) {
                                        Text("AVG / PEAK", style = MaterialTheme.typography.labelSmall, color = colorScheme.onSurfaceVariant)
                                        Text("${burstTest.avgPingMs} / ${burstTest.peakPingMs} ms", style = MaterialTheme.typography.labelLarge, color = colorScheme.primary)
                                    }
                                }
                                Surface(
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                    color = colorScheme.surfaceVariant
                                ) {
                                    Column(Modifier.padding(10.dp)) {
                                        Text("BURST JITTER", style = MaterialTheme.typography.labelSmall, color = colorScheme.onSurfaceVariant)
                                        Text(
                                            "±${burstTest.jitterMs} ms",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (burstTest.jitterMs <= 10) SignalEmerald else BaselineAmber
                                        )
                                    }
                                }
                            }
                            Text(
                                text = burstTest.verdict,
                                style = MaterialTheme.typography.bodyMedium,
                                color = SignalEmerald
                            )
                        }
                    }
                }
            }

            // Encrypted DNS (DoH) + On-Demand ISP Block Detector
            item {
                DnsSecurityCard(
                    encryptedDohEnabled = config.encryptedDohEnabled,
                    vpnStatus = vpnStatus,
                    counters = counters,
                    siteCheckResult = siteCheckResult,
                    isCheckingSite = isCheckingSite,
                    onToggleEncryptedDoh = onToggleEncryptedDoh,
                    onCheckSite = onCheckSite,
                    onClearSiteCheck = onClearSiteCheck
                )
            }

            // iPad Pro / Tethered Device SOCKS5 (TCP + UDP) Bridge Card
            item {
                val isTunnelActive = vpnStatus == VpnTunnelStatus.CONNECTED
                val hostIp = networkEnv.hotspotGatewayIp ?: "Enable Hotspot to detect IP"
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            if (socks5Stats.isRunning) SignalEmerald else colorScheme.outline,
                            MaterialTheme.shapes.large
                        ),
                    shape = MaterialTheme.shapes.large,
                    color = colorScheme.surface
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "IPAD PRO / SOCKS5 HOTSPOT BRIDGE",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (socks5Stats.isRunning) SignalEmerald else colorScheme.primary
                                )
                                Text(
                                    text = "Relays TCP & UDP game packets over protected sockets",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = config.hotspotSocks5BridgeEnabled,
                                onCheckedChange = onToggleSocks5Bridge,
                                modifier = Modifier.testTag("switch_socks5_bridge")
                            )
                        }

                        DiagnosticLine(
                            "Bridge Status",
                            when {
                                socks5Stats.isRunning -> "LISTENING ON :${socks5Stats.port}"
                                !config.hotspotSocks5BridgeEnabled -> "Disabled"
                                else -> "Standby · Activate Optimize Route"
                            }
                        )
                        DiagnosticLine("iPad Server IP", hostIp)
                        DiagnosticLine("Port / Protocol", "${socks5Stats.port} · SOCKS5 (TCP + UDP)")
                        DiagnosticLine("Authentication", "None (No user/pass)")
                        DiagnosticLine(
                            "Relayed Traffic",
                            "${socks5Stats.udpPacketsRelayed} UDP pkts · ${socks5Stats.activeTcpTunnels + socks5Stats.activeUdpAssociations} active"
                        )

                        if (!isTunnelActive && config.hotspotSocks5BridgeEnabled) {
                            Button(
                                onClick = onToggleBoost,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("start_bridge_tunnel_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colorScheme.primaryContainer,
                                    contentColor = colorScheme.primary
                                )
                            ) {
                                Text(
                                    text = "Start Tunnel & SOCKS5 Bridge",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }

                        Text(
                            text = "iPadOS Setup: Connect your iPad Pro to this phone's 5 GHz hotspot. In your iPadOS SOCKS5 tunnel app (Shadowrocket / Potatso / Surge), add a SOCKS5 node with Server = $hostIp, Port = ${socks5Stats.port}, Auth = None, and enable UDP Relay. Also set iPad Wi-Fi DNS to 1.1.1.1 & 1.0.0.1.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun DiagnosticLine(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
