package com.example.network

import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.NetworkCapabilities
import android.os.Build
import android.telephony.TelephonyManager
import com.example.model.GameProfile
import com.example.model.MtuPreset
import com.example.model.NetworkEnvironment
import com.example.model.NetworkTransport
import java.net.Inet4Address
import java.net.NetworkInterface

class NetworkEnvironmentInspector(private val context: Context) {

    fun inspect(): NetworkEnvironment {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager

        val activeNetwork = cm?.activeNetwork
        val caps = activeNetwork?.let { cm.getNetworkCapabilities(it) }
        val linkProps: LinkProperties? = activeNetwork?.let { cm.getLinkProperties(it) }

        val carrierRaw = runCatching {
            val netOp = tm?.networkOperatorName.orEmpty().trim()
            val simOp = tm?.simOperatorName.orEmpty().trim()
            netOp.ifEmpty { simOp }
        }.getOrDefault("")

        val isJio = carrierRaw.contains("jio", ignoreCase = true) ||
            carrierRaw.contains("reliance", ignoreCase = true)

        val transport = when {
            caps == null -> NetworkTransport.OFFLINE
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> {
                if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)) {
                    NetworkTransport.WIFI
                } else {
                    NetworkTransport.HOTSPOT_CLIENT
                }
            }
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    NetworkTransport.CELLULAR_5G
                } else {
                    NetworkTransport.CELLULAR_4G
                }
            }
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> NetworkTransport.ETHERNET
            else -> NetworkTransport.CELLULAR_4G
        }

        val interfaces = mutableListOf<String>()
        var isClatDetected = false
        var hotspotIface: String? = null
        var hotspotIp: String? = null

        runCatching {
            val enumIfaces = NetworkInterface.getNetworkInterfaces()
            while (enumIfaces != null && enumIfaces.hasMoreElements()) {
                val nif = enumIfaces.nextElement()
                if (!nif.isUp || nif.isLoopback) continue
                val name = nif.name
                interfaces.add(name)

                if (name.startsWith("v4-rmnet") || name.contains("clat", ignoreCase = true)) {
                    isClatDetected = true
                }
                if (name.startsWith("ap") || name.startsWith("swlan") ||
                    name.startsWith("rndis") || name.startsWith("wlan1")
                ) {
                    hotspotIface = name
                    hotspotIp = nif.inetAddresses.toList()
                        .firstOrNull { it is Inet4Address && !it.isLoopbackAddress }
                        ?.hostAddress
                }
            }
        }

        val linkMtu = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            linkProps?.mtu?.takeIf { it > 0 } ?: 1500
        } else {
            1500
        }

        val dnsServers = linkProps?.dnsServers?.mapNotNull { it.hostAddress } ?: emptyList()

        val hasIpv6Route = linkProps?.linkAddresses?.any { it.address.address.size == 16 } == true
        val clatActive = isClatDetected || (isJio && hasIpv6Route && transport != NetworkTransport.WIFI)
        val hotspotActive = hotspotIface != null || transport == NetworkTransport.HOTSPOT_CLIENT

        val recommendedMtu = when {
            clatActive || isJio -> MtuPreset.JIO_CLAT_1380
            hotspotActive -> MtuPreset.HOTSPOT_SAFE_1420
            else -> MtuPreset.JIO_CLAT_1380
        }

        val signalLabel = when {
            transport == NetworkTransport.OFFLINE -> "No active uplink"
            hotspotActive && isJio -> "Jio Hotspot Bridge · 464XLAT"
            hotspotActive -> "Hotspot Tethering Active"
            isJio && clatActive -> "Jio IPv6 + 464XLAT Detected"
            isJio -> "Jio India Network"
            transport == NetworkTransport.WIFI -> "Wi-Fi Uplink (${linkMtu}B MTU)"
            else -> "Mobile Data (${carrierRaw.ifEmpty { "India" }})"
        }

        return NetworkEnvironment(
            transport = transport,
            carrierName = carrierRaw.ifEmpty {
                if (transport == NetworkTransport.WIFI) "Wi-Fi / Hotspot" else "Cellular India"
            },
            isJioDetected = isJio,
            isIpv6ClatActive = clatActive,
            isHotspotTetheringActive = hotspotActive,
            hotspotInterfaceName = hotspotIface,
            hotspotGatewayIp = hotspotIp,
            activeInterfaces = interfaces.distinct().take(8),
            detectedMtu = linkMtu,
            recommendedMtu = recommendedMtu,
            dnsServers = dnsServers,
            signalQualityLabel = signalLabel
        )
    }

    fun detectInstalledGames(baseGames: List<GameProfile>): List<GameProfile> {
        val pm = context.packageManager
        return baseGames.map { game ->
            val installed = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(game.packageName, PackageManager.PackageInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(game.packageName, 0)
                }
                true
            }.getOrDefault(false)
            game.copy(isInstalled = installed)
        }
    }
}
