package com.example.network

import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.NetworkCapabilities
import android.os.Build
import android.telephony.TelephonyManager
import com.example.model.CarrierProfile
import com.example.model.GameProfile
import com.example.model.MtuPreset
import com.example.model.NetworkEnvironment
import com.example.model.NetworkTransport
import java.net.Inet4Address
import java.net.NetworkInterface

class NetworkEnvironmentInspector(private val context: Context) {

    companion object {
        private val JIO_MCC_MNC_PREFIXES = listOf("405840", "405854", "405855", "405856", "405857", "405858", "405859", "405860", "405861", "405862", "405863", "405864", "405865", "405866", "405867", "405868", "405869", "405870", "405871", "405872", "405873", "405874")
        private val AIRTEL_MCC_MNC = setOf("40410", "40431", "40440", "40445", "40449", "40470", "40490", "40492", "40493", "40494", "40495", "40496", "40497", "40498", "40551", "40552", "40553", "40554", "40555", "40556")
        private val VI_MCC_MNC = setOf("40404", "40407", "40411", "40412", "40413", "40414", "40415", "40419", "40420", "40422", "40424", "40427", "40430", "40443", "40444", "40446", "40456", "40460", "40478", "40482", "40484", "40486", "40487", "40488", "40489", "40566", "40567", "40570", "405750", "405751", "405752", "405753", "405754", "405755", "405756", "405799", "405845", "405846", "405847", "405848", "405849", "405850", "405851", "405852", "405853")

        fun classifyCarrier(
            carrierName: String,
            mccMnc: String,
            isWifiTransport: Boolean
        ): CarrierProfile {
            if (isWifiTransport) return CarrierProfile.WIFI

            val lower = carrierName.trim().lowercase()
            val code = mccMnc.trim()

            return when {
                lower.contains("jio") || lower.contains("reliance") ||
                    JIO_MCC_MNC_PREFIXES.any { code.startsWith(it) } -> CarrierProfile.JIO

                lower.contains("airtel") || lower.contains("bharti") ||
                    code in AIRTEL_MCC_MNC -> CarrierProfile.AIRTEL

                lower == "vi" || lower.startsWith("vi ") || lower.contains(" vi") ||
                    lower.contains("vodafone") || lower.contains("idea") ||
                    lower.contains("vil") || code in VI_MCC_MNC -> CarrierProfile.VI

                else -> CarrierProfile.OTHER
            }
        }
    }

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

        val mccMncRaw = runCatching {
            val netCode = tm?.networkOperator.orEmpty().trim()
            val simCode = tm?.simOperator.orEmpty().trim()
            netCode.ifEmpty { simCode }
        }.getOrDefault("")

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

        val isWifiTransport = transport == NetworkTransport.WIFI || transport == NetworkTransport.ETHERNET
        val detectedCarrier = classifyCarrier(carrierRaw, mccMncRaw, isWifiTransport)
        val simCarrier = classifyCarrier(carrierRaw, mccMncRaw, isWifiTransport = false)

        val isJio = detectedCarrier == CarrierProfile.JIO
        val isAirtel = detectedCarrier == CarrierProfile.AIRTEL
        val isVi = detectedCarrier == CarrierProfile.VI
        val isWifi = detectedCarrier == CarrierProfile.WIFI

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
        val clatActive = isClatDetected || ((isJio || isVi) && hasIpv6Route && !isWifi)
        val hotspotActive = hotspotIface != null || transport == NetworkTransport.HOTSPOT_CLIENT

        val recommendedMtu = when {
            isJio || (clatActive && !isWifi) -> MtuPreset.JIO_CLAT_1380
            isVi -> MtuPreset.JIO_CLAT_1380
            isAirtel -> MtuPreset.HOTSPOT_SAFE_1420
            hotspotActive -> MtuPreset.HOTSPOT_SAFE_1420
            isWifi -> MtuPreset.STANDARD_1500
            else -> MtuPreset.HOTSPOT_SAFE_1420
        }

        val carrierDisplay = when {
            isWifi -> if (simCarrier != CarrierProfile.OTHER) {
                "Wi-Fi (SIM: ${simCarrier.shortName})"
            } else {
                "Wi-Fi / Broadband"
            }
            carrierRaw.isNotEmpty() -> carrierRaw
            detectedCarrier != CarrierProfile.OTHER -> detectedCarrier.displayName
            else -> "Cellular India"
        }

        val signalLabel = when {
            transport == NetworkTransport.OFFLINE -> "No active uplink"
            hotspotActive && isJio -> "Jio Hotspot · 464XLAT"
            hotspotActive && isAirtel -> "Airtel Hotspot Bridge"
            hotspotActive && isVi -> "Vi Hotspot Bridge"
            hotspotActive -> "Hotspot Tethering Active"
            isJio && clatActive -> "Jio IPv6 + 464XLAT Detected"
            isJio -> "Jio India Network"
            isAirtel -> "Airtel 4G/5G Auto-Detected"
            isVi && clatActive -> "Vi IPv6 + CLAT Detected"
            isVi -> "Vi 4G/5G Auto-Detected"
            transport == NetworkTransport.ETHERNET -> "Ethernet (${linkMtu}B MTU)"
            isWifi -> "Wi-Fi Auto-Detected (${linkMtu}B MTU)"
            else -> "Mobile Data (${carrierRaw.ifEmpty { "India" }})"
        }

        return NetworkEnvironment(
            transport = transport,
            carrierName = carrierDisplay,
            detectedCarrier = detectedCarrier,
            detectedMccMnc = mccMncRaw,
            isJioDetected = isJio,
            isAirtelDetected = isAirtel,
            isViDetected = isVi,
            isWifiDetected = isWifi,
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
