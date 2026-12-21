package com.example.network

import com.example.model.GameProfile
import com.example.model.IndianServerNode

object IndianNodeCatalog {

    val indianNodes: List<IndianServerNode> = listOf(
        IndianServerNode(
            id = "bom_jio_ix",
            name = "Mumbai IX · West Core",
            city = "Mumbai",
            regionCode = "BOM-1",
            provider = "NIXI / Tier-1 Peering",
            probeHost = "1.1.1.1",
            probePort = 443,
            dnsPrimary = "1.1.1.1",
            dnsSecondary = "1.0.0.1",
            jioPeeringAffinity = 98,
            airtelPeeringAffinity = 94,
            viPeeringAffinity = 96,
            wifiPeeringAffinity = 97,
            hopEstimate = 4,
            recommendedForHotspot = true
        ),
        IndianServerNode(
            id = "bom_navi_edge",
            name = "Navi Mumbai · 5G Edge",
            city = "Navi Mumbai",
            regionCode = "BOM-2",
            provider = "5G Core / Cloud Edge",
            probeHost = "1.0.0.1",
            probePort = 443,
            dnsPrimary = "1.0.0.1",
            dnsSecondary = "8.8.8.8",
            jioPeeringAffinity = 96,
            airtelPeeringAffinity = 91,
            viPeeringAffinity = 93,
            wifiPeeringAffinity = 95,
            hopEstimate = 4,
            recommendedForHotspot = true
        ),
        IndianServerNode(
            id = "del_ncr_ix",
            name = "Delhi NCR · North IX",
            city = "New Delhi",
            regionCode = "DEL-1",
            provider = "DE-CIX / NIXI North",
            probeHost = "8.8.8.8",
            probePort = 443,
            dnsPrimary = "8.8.8.8",
            dnsSecondary = "1.1.1.1",
            jioPeeringAffinity = 90,
            airtelPeeringAffinity = 97,
            viPeeringAffinity = 94,
            wifiPeeringAffinity = 94,
            hopEstimate = 5,
            recommendedForHotspot = true
        ),
        IndianServerNode(
            id = "hyd_central_ix",
            name = "Hyderabad · Central Bridge",
            city = "Hyderabad",
            regionCode = "HYD-1",
            provider = "Extreme IX / Central",
            probeHost = "9.9.9.9",
            probePort = 443,
            dnsPrimary = "9.9.9.9",
            dnsSecondary = "149.112.112.112",
            jioPeeringAffinity = 88,
            airtelPeeringAffinity = 92,
            viPeeringAffinity = 90,
            wifiPeeringAffinity = 92,
            hopEstimate = 6,
            recommendedForHotspot = true
        ),
        IndianServerNode(
            id = "maa_subsea_ix",
            name = "Chennai · Subsea Gate",
            city = "Chennai",
            regionCode = "MAA-1",
            provider = "Airtel Nxtra / SEA Cable",
            probeHost = "8.8.4.4",
            probePort = 443,
            dnsPrimary = "8.8.4.4",
            dnsSecondary = "1.1.1.1",
            jioPeeringAffinity = 86,
            airtelPeeringAffinity = 98,
            viPeeringAffinity = 89,
            wifiPeeringAffinity = 95,
            hopEstimate = 5,
            recommendedForHotspot = false
        ),
        IndianServerNode(
            id = "blr_south_ix",
            name = "Bengaluru · Edge IX",
            city = "Bengaluru",
            regionCode = "BLR-1",
            provider = "Cloudflare BLR / IX",
            probeHost = "94.140.14.14",
            probePort = 443,
            dnsPrimary = "94.140.14.14",
            dnsSecondary = "94.140.15.15",
            jioPeeringAffinity = 87,
            airtelPeeringAffinity = 95,
            viPeeringAffinity = 91,
            wifiPeeringAffinity = 96,
            hopEstimate = 5,
            recommendedForHotspot = true
        ),
        IndianServerNode(
            id = "sin_sea_fallback",
            name = "Singapore · SEA Ranked",
            city = "Singapore",
            regionCode = "SIN-1",
            provider = "i2i / Bay of Bengal Cable",
            probeHost = "208.67.222.222",
            probePort = 443,
            dnsPrimary = "208.67.222.222",
            dnsSecondary = "1.1.1.1",
            jioPeeringAffinity = 74,
            airtelPeeringAffinity = 88,
            viPeeringAffinity = 78,
            wifiPeeringAffinity = 84,
            hopEstimate = 9,
            recommendedForHotspot = false
        )
    )

    val defaultGames: List<GameProfile> = listOf(
        GameProfile(
            id = "codm",
            name = "Call of Duty: Mobile",
            shortName = "CODM",
            packageName = "com.activision.callofduty.shooter",
            category = "FPS · Competitive",
            targetServerRegion = "Mumbai / Singapore",
            portsSummary = "UDP 7000-7999, 10000-10999",
            recommendedNodeId = "bom_jio_ix",
            isBoostEnabled = false
        ),
        GameProfile(
            id = "bgmi",
            name = "Battlegrounds Mobile India",
            shortName = "BGMI",
            packageName = "com.pubg.imobile",
            category = "Battle Royale",
            targetServerRegion = "Mumbai / Hyderabad",
            portsSummary = "UDP 17500, 10012-10499",
            recommendedNodeId = "bom_navi_edge",
            isBoostEnabled = false
        ),
        GameProfile(
            id = "ffmax",
            name = "Free Fire MAX",
            shortName = "FF MAX",
            packageName = "com.dts.freefiremax",
            category = "Battle Royale",
            targetServerRegion = "Mumbai / Chennai",
            portsSummary = "UDP 39698, TCP 39006",
            recommendedNodeId = "bom_jio_ix",
            isBoostEnabled = false
        ),
        GameProfile(
            id = "valorant_m",
            name = "Valorant Mobile",
            shortName = "VAL-M",
            packageName = "com.riotgames.valorant",
            category = "Tactical Shooter",
            targetServerRegion = "Mumbai (ap-south-1)",
            portsSummary = "UDP 7000-8500",
            recommendedNodeId = "bom_jio_ix",
            isBoostEnabled = false
        ),
        GameProfile(
            id = "mlbb",
            name = "Mobile Legends: Bang Bang",
            shortName = "MLBB",
            packageName = "com.mobile.legends",
            category = "MOBA",
            targetServerRegion = "Chennai / Singapore",
            portsSummary = "UDP 5000-5221, TCP 5500",
            recommendedNodeId = "maa_subsea_ix",
            isBoostEnabled = false
        ),
        GameProfile(
            id = "genshin",
            name = "Genshin Impact",
            shortName = "Genshin",
            packageName = "com.miHoYo.GenshinImpact",
            category = "Action RPG",
            targetServerRegion = "Asia / Singapore",
            portsSummary = "UDP 22101-22102",
            recommendedNodeId = "sin_sea_fallback",
            isBoostEnabled = false
        )
    )
}
