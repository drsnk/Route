package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.LatencyPoint
import com.example.ui.GraphWindow
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.BaselineAmber
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.SignalEmerald
import kotlin.math.roundToInt

@Composable
fun RealTimeLatencyGraphCard(
    points: List<LatencyPoint>,
    selectedWindow: GraphWindow,
    onWindowSelected: (GraphWindow) -> Unit,
    modifier: Modifier = Modifier
) {
    val visiblePoints = remember(points, selectedWindow) {
        points.takeLast(selectedWindow.maxPoints)
    }
    var inspectedIndex by remember(visiblePoints.size) { mutableStateOf<Int?>(null) }

    val colorScheme = MaterialTheme.colorScheme
    val optimizedColor = colorScheme.primary
    val baselineColor = BaselineAmber
    val emeraldColor = colorScheme.secondary
    val gridColor = colorScheme.outline.copy(alpha = 0.5f)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, colorScheme.outline, MaterialTheme.shapes.large),
        shape = MaterialTheme.shapes.large,
        color = colorScheme.surface,
        tonalElevation = 2.dp
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "REAL-TIME LATENCY TELEMETRY",
                        style = MaterialTheme.typography.labelMedium,
                        color = colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LegendDot(color = optimizedColor, label = "PulseRoute")
                        LegendDot(color = baselineColor, label = "ISP Direct")
                        LegendDot(color = emeraldColor.copy(alpha = 0.6f), label = "Jitter Band")
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GraphWindow.entries.forEach { window ->
                        val active = window == selectedWindow
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (active) colorScheme.primaryContainer else colorScheme.surfaceVariant
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (active) colorScheme.primary else colorScheme.outline,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable { onWindowSelected(window) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("graph_window_${window.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = window.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) colorScheme.primary else colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            val inspectedPoint = inspectedIndex?.let { idx -> visiblePoints.getOrNull(idx) }
            if (inspectedPoint != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colorScheme.surfaceVariant)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${inspectedPoint.activeNodeCode} · Pulse ${inspectedPoint.optimizedPingMs}ms",
                        style = MaterialTheme.typography.labelLarge,
                        color = optimizedColor
                    )
                    Text(
                        text = "ISP ${inspectedPoint.baselinePingMs}ms · ±${inspectedPoint.jitterMs}ms",
                        style = MaterialTheme.typography.labelMedium,
                        color = baselineColor
                    )
                }
                Spacer(Modifier.height(8.dp))
            }

            if (visiblePoints.size < 2) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(172.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Calibrating live Indian IX socket probes…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant
                    )
                }
            } else {
                val maxPing = remember(visiblePoints) {
                    val rawMax = visiblePoints.maxOf { maxOf(it.baselinePingMs, it.optimizedPingMs) }
                    ((rawMax / 20) + 1) * 20
                }.coerceAtLeast(60)

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(visiblePoints) {
                                detectTapGestures { offset ->
                                    if (visiblePoints.size > 1 && size.width > 0) {
                                        val ratio = (offset.x / size.width).coerceIn(0f, 1f)
                                        val idx = (ratio * (visiblePoints.size - 1)).roundToInt()
                                        inspectedIndex = if (inspectedIndex == idx) null else idx
                                    }
                                }
                            }
                    ) {
                        val w = size.width
                        val h = size.height
                        val topPad = 14.dp.toPx()
                        val bottomPad = 18.dp.toPx()
                        val plotH = (h - topPad - bottomPad).coerceAtLeast(10f)

                        // Horizontal guide grid lines
                        val steps = 3
                        for (i in 0..steps) {
                            val y = topPad + plotH * (i / steps.toFloat())
                            drawLine(
                                color = gridColor,
                                start = Offset(0f, y),
                                end = Offset(w, y),
                                strokeWidth = 1.dp.toPx()
                            )
                        }

                        val count = visiblePoints.size
                        val dx = w / (count - 1).coerceAtLeast(1)

                        fun yForPing(ping: Int): Float {
                            val clamped = ping.coerceIn(0, maxPing)
                            val frac = clamped / maxPing.toFloat()
                            return topPad + plotH * (1f - frac)
                        }

                        val optimizedPath = Path()
                        val areaPath = Path()
                        val baselinePath = Path()

                        visiblePoints.forEachIndexed { index, pt ->
                            val x = index * dx
                            val yOpt = yForPing(if (pt.packetLossEvent) maxPing else pt.optimizedPingMs)
                            val yBase = yForPing(if (pt.packetLossEvent) maxPing else pt.baselinePingMs)

                            if (index == 0) {
                                optimizedPath.moveTo(x, yOpt)
                                areaPath.moveTo(x, topPad + plotH)
                                areaPath.lineTo(x, yOpt)
                                baselinePath.moveTo(x, yBase)
                            } else {
                                optimizedPath.lineTo(x, yOpt)
                                areaPath.lineTo(x, yOpt)
                                baselinePath.lineTo(x, yBase)
                            }

                            if (index == count - 1) {
                                areaPath.lineTo(x, topPad + plotH)
                                areaPath.close()
                            }
                        }

                        // Jitter Variance Ribbon behind optimized curve
                        visiblePoints.forEachIndexed { index, pt ->
                            if (index < count - 1 && !pt.packetLossEvent) {
                                val x1 = index * dx
                                val x2 = (index + 1) * dx
                                val next = visiblePoints[index + 1]
                                val yTop1 = yForPing(pt.optimizedPingMs + pt.jitterMs)
                                val yBot1 = yForPing((pt.optimizedPingMs - pt.jitterMs).coerceAtLeast(0))
                                val yTop2 = yForPing(next.optimizedPingMs + next.jitterMs)
                                val yBot2 = yForPing((next.optimizedPingMs - next.jitterMs).coerceAtLeast(0))

                                val ribbon = Path().apply {
                                    moveTo(x1, yTop1)
                                    lineTo(x2, yTop2)
                                    lineTo(x2, yBot2)
                                    lineTo(x1, yBot1)
                                    close()
                                }
                                drawPath(
                                    path = ribbon,
                                    color = emeraldColor.copy(alpha = 0.14f)
                                )
                            }
                        }

                        // Gradient area under optimized curve
                        drawPath(
                            path = areaPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    optimizedColor.copy(alpha = 0.28f),
                                    Color.Transparent
                                ),
                                startY = topPad,
                                endY = topPad + plotH
                            )
                        )

                        // Baseline dashed line
                        drawPath(
                            path = baselinePath,
                            color = baselineColor.copy(alpha = 0.85f),
                            style = Stroke(
                                width = 2.dp.toPx(),
                                cap = StrokeCap.Round,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                            )
                        )

                        // Optimized line
                        drawPath(
                            path = optimizedPath,
                            color = optimizedColor,
                            style = Stroke(
                                width = 2.8.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )

                        // Packet loss markers
                        visiblePoints.forEachIndexed { index, pt ->
                            if (pt.packetLossEvent) {
                                val x = index * dx
                                drawCircle(
                                    color = AlertCoral,
                                    radius = 4.dp.toPx(),
                                    center = Offset(x, topPad + 6.dp.toPx())
                                )
                            }
                        }

                        // Latest live pulse dot
                        val lastPt = visiblePoints.last()
                        val lastX = (count - 1) * dx
                        val lastY = yForPing(lastPt.optimizedPingMs)
                        drawCircle(
                            color = optimizedColor.copy(alpha = 0.28f),
                            radius = 9.dp.toPx(),
                            center = Offset(lastX, lastY)
                        )
                        drawCircle(
                            color = optimizedColor,
                            radius = 4.dp.toPx(),
                            center = Offset(lastX, lastY)
                        )

                        // Tap inspection crosshair
                        inspectedIndex?.let { idx ->
                            val pt = visiblePoints.getOrNull(idx) ?: return@let
                            val x = idx * dx
                            val y = yForPing(pt.optimizedPingMs)
                            drawLine(
                                color = Color.White.copy(alpha = 0.45f),
                                start = Offset(x, topPad),
                                end = Offset(x, topPad + plotH),
                                strokeWidth = 1.dp.toPx()
                            )
                            drawCircle(
                                color = ElectricCyan,
                                radius = 5.dp.toPx(),
                                center = Offset(x, y)
                            )
                        }
                    }

                    // Y-axis scale labels
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(vertical = 8.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${maxPing}ms",
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${maxPing / 2}ms",
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "0ms",
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Medium
        )
    }
}
