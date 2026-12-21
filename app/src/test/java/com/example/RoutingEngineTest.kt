package com.example

import com.example.model.CarrierProfile
import com.example.model.NodeTelemetry
import com.example.model.OptimizationMode
import com.example.model.RoutingAlgorithmConfig
import com.example.network.IndianNodeCatalog
import com.example.network.NetworkEnvironmentInspector
import com.example.network.RoutingEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoutingEngineTest {

    private val engine = RoutingEngine()

    @Test
    fun compositeScore_favorsLowRttAndLowJitterWithJioPeering() {
        val mumbaiNode = IndianNodeCatalog.indianNodes.first { it.id == "bom_jio_ix" }
        val sgNode = IndianNodeCatalog.indianNodes.first { it.id == "sin_sea_fallback" }

        val mumbaiScore = engine.computeCompositeScore(
            rttMs = 24.0,
            jitterMs = 2.0,
            packetLossPct = 0f,
            node = mumbaiNode,
            isHotspot = true,
            mode = OptimizationMode.GAMING
        )
        val sgScore = engine.computeCompositeScore(
            rttMs = 58.0,
            jitterMs = 6.0,
            packetLossPct = 0f,
            node = sgNode,
            isHotspot = true,
            mode = OptimizationMode.GAMING
        )

        assertTrue(mumbaiScore < sgScore)
    }

    @Test
    fun streamingMode_penalizesPacketLossMoreHeavilyThanGamingMode() {
        val node = IndianNodeCatalog.indianNodes.first { it.id == "bom_jio_ix" }
        val gamingWithLoss = engine.computeCompositeScore(
            rttMs = 30.0,
            jitterMs = 4.0,
            packetLossPct = 3.0f,
            node = node,
            isHotspot = false,
            mode = OptimizationMode.GAMING
        )
        val streamingWithLoss = engine.computeCompositeScore(
            rttMs = 30.0,
            jitterMs = 4.0,
            packetLossPct = 3.0f,
            node = node,
            isHotspot = false,
            mode = OptimizationMode.STREAMING
        )

        assertTrue(streamingWithLoss > gamingWithLoss)
    }

    @Test
    fun evaluateRouteDecision_switchesWhenJitterExceedsThreshold() {
        val nodes = IndianNodeCatalog.indianNodes.take(2)
        val bom1 = nodes[0]
        val bom2 = nodes[1]
        val now = System.currentTimeMillis()

        val telemetry = mapOf(
            bom1.id to NodeTelemetry(
                nodeId = bom1.id,
                currentPingMs = 38,
                baselinePingMs = 46,
                jitterMs = 19,
                packetLossPct = 0f,
                compositeScore = 62f,
                isReachable = true,
                lastUpdatedMs = now
            ),
            bom2.id to NodeTelemetry(
                nodeId = bom2.id,
                currentPingMs = 22,
                baselinePingMs = 31,
                jitterMs = 2,
                packetLossPct = 0f,
                compositeScore = 24f,
                isReachable = true,
                lastUpdatedMs = now
            )
        )

        val (selectedId, switchEvent) = engine.evaluateRouteDecision(
            nodes = nodes,
            telemetry = telemetry,
            currentNodeId = bom1.id,
            config = RoutingAlgorithmConfig(
                optimizationMode = OptimizationMode.GAMING,
                autoSwitchBestNode = true,
                jitterFailoverThresholdMs = 14
            )
        )

        assertEquals(bom2.id, selectedId)
        assertNotNull(switchEvent)
        assertEquals(bom2.regionCode, switchEvent?.toNodeCode)
    }

    @Test
    fun evaluateRouteDecision_staysOnCurrentWhenStreamingModeIsSticky() {
        val nodes = IndianNodeCatalog.indianNodes.take(2)
        val bom1 = nodes[0]
        val bom2 = nodes[1]
        val now = System.currentTimeMillis()

        val telemetry = mapOf(
            bom1.id to NodeTelemetry(
                nodeId = bom1.id,
                currentPingMs = 30,
                baselinePingMs = 39,
                jitterMs = 10,
                packetLossPct = 0f,
                compositeScore = 30f,
                isReachable = true,
                lastUpdatedMs = now
            ),
            bom2.id to NodeTelemetry(
                nodeId = bom2.id,
                currentPingMs = 24,
                baselinePingMs = 33,
                jitterMs = 4,
                packetLossPct = 0f,
                compositeScore = 25f, // 25 is > 30 * 0.68 (20.4), so sticky streaming avoids flapping
                isReachable = true,
                lastUpdatedMs = now
            )
        )

        val (selectedId, switchEvent) = engine.evaluateRouteDecision(
            nodes = nodes,
            telemetry = telemetry,
            currentNodeId = bom1.id,
            config = RoutingAlgorithmConfig(
                optimizationMode = OptimizationMode.STREAMING,
                autoSwitchBestNode = true,
                jitterFailoverThresholdMs = 28
            )
        )

        assertEquals(bom1.id, selectedId)
        assertNull(switchEvent)
    }

    @Test
    fun downloadsMode_penalizesPacketLossStronglyToProtectTcpThroughput() {
        val node = IndianNodeCatalog.indianNodes.first { it.id == "bom_jio_ix" }
        val cleanLossScore = engine.computeCompositeScore(
            rttMs = 36.0,
            jitterMs = 12.0,
            packetLossPct = 0f,
            node = node,
            isHotspot = false,
            mode = OptimizationMode.DOWNLOADS
        )
        val lossyScore = engine.computeCompositeScore(
            rttMs = 20.0,
            jitterMs = 2.0,
            packetLossPct = 2.0f,
            node = node,
            isHotspot = false,
            mode = OptimizationMode.DOWNLOADS
        )

        assertTrue(cleanLossScore < lossyScore)
    }

    @Test
    fun classifyCarrier_detectsJioAirtelViAndWifiAccurately() {
        assertEquals(
            CarrierProfile.JIO,
            NetworkEnvironmentInspector.classifyCarrier("Jio True5G", "", isWifiTransport = false)
        )
        assertEquals(
            CarrierProfile.JIO,
            NetworkEnvironmentInspector.classifyCarrier("", "405840", isWifiTransport = false)
        )
        assertEquals(
            CarrierProfile.AIRTEL,
            NetworkEnvironmentInspector.classifyCarrier("airtel", "", isWifiTransport = false)
        )
        assertEquals(
            CarrierProfile.AIRTEL,
            NetworkEnvironmentInspector.classifyCarrier("", "40410", isWifiTransport = false)
        )
        assertEquals(
            CarrierProfile.VI,
            NetworkEnvironmentInspector.classifyCarrier("Vi", "", isWifiTransport = false)
        )
        assertEquals(
            CarrierProfile.VI,
            NetworkEnvironmentInspector.classifyCarrier("Vodafone Idea", "", isWifiTransport = false)
        )
        assertEquals(
            CarrierProfile.VI,
            NetworkEnvironmentInspector.classifyCarrier("", "40420", isWifiTransport = false)
        )
        assertEquals(
            CarrierProfile.WIFI,
            NetworkEnvironmentInspector.classifyCarrier("Airtel", "40410", isWifiTransport = true)
        )
        assertEquals(
            CarrierProfile.OTHER,
            NetworkEnvironmentInspector.classifyCarrier("", "", isWifiTransport = false)
        )
    }

    @Test
    fun compositeScore_usesCarrierSpecificPeeringAffinity() {
        val chennaiNode = IndianNodeCatalog.indianNodes.first { it.id == "maa_subsea_ix" }
        val airtelScore = engine.computeCompositeScore(
            rttMs = 30.0,
            jitterMs = 3.0,
            packetLossPct = 0f,
            node = chennaiNode,
            isHotspot = false,
            mode = OptimizationMode.GAMING,
            carrierProfile = CarrierProfile.AIRTEL
        )
        val jioScore = engine.computeCompositeScore(
            rttMs = 30.0,
            jitterMs = 3.0,
            packetLossPct = 0f,
            node = chennaiNode,
            isHotspot = false,
            mode = OptimizationMode.GAMING,
            carrierProfile = CarrierProfile.JIO
        )

        assertTrue(airtelScore < jioScore)
    }

    @Test
    fun defaultGames_startToggledOffByDefault() {
        assertTrue(IndianNodeCatalog.defaultGames.isNotEmpty())
        assertTrue(IndianNodeCatalog.defaultGames.all { !it.isBoostEnabled })
        assertFalse(RoutingAlgorithmConfig().hotspotSocks5BridgeEnabled)
    }
}
