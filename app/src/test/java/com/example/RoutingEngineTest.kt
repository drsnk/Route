package com.example

import com.example.model.NodeTelemetry
import com.example.model.RoutingAlgorithmConfig
import com.example.network.IndianNodeCatalog
import com.example.network.RoutingEngine
import org.junit.Assert.assertEquals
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
            isHotspot = true
        )
        val sgScore = engine.computeCompositeScore(
            rttMs = 58.0,
            jitterMs = 6.0,
            packetLossPct = 0f,
            node = sgNode,
            isHotspot = true
        )

        assertTrue(mumbaiScore < sgScore)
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
            config = RoutingAlgorithmConfig(autoSwitchBestNode = true, jitterFailoverThresholdMs = 14)
        )

        assertEquals(bom2.id, selectedId)
        assertNotNull(switchEvent)
        assertEquals(bom2.regionCode, switchEvent?.toNodeCode)
    }

    @Test
    fun evaluateRouteDecision_staysOnCurrentWhenStable() {
        val nodes = IndianNodeCatalog.indianNodes.take(2)
        val bom1 = nodes[0]
        val bom2 = nodes[1]
        val now = System.currentTimeMillis()

        val telemetry = mapOf(
            bom1.id to NodeTelemetry(
                nodeId = bom1.id,
                currentPingMs = 24,
                baselinePingMs = 33,
                jitterMs = 3,
                packetLossPct = 0f,
                compositeScore = 26f,
                isReachable = true,
                lastUpdatedMs = now
            ),
            bom2.id to NodeTelemetry(
                nodeId = bom2.id,
                currentPingMs = 27,
                baselinePingMs = 35,
                jitterMs = 4,
                packetLossPct = 0f,
                compositeScore = 29f,
                isReachable = true,
                lastUpdatedMs = now
            )
        )

        val (selectedId, switchEvent) = engine.evaluateRouteDecision(
            nodes = nodes,
            telemetry = telemetry,
            currentNodeId = bom1.id,
            config = RoutingAlgorithmConfig(autoSwitchBestNode = true, jitterFailoverThresholdMs = 14)
        )

        assertEquals(bom1.id, selectedId)
        assertNull(switchEvent)
    }
}
