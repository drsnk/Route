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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.SessionHistoryEntity
import com.example.model.GameProfile
import com.example.ui.theme.BaselineAmber
import com.example.ui.theme.SignalEmerald
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun GamesHistoryScreen(
    games: List<GameProfile>,
    selectedGameId: String,
    sessions: List<SessionHistoryEntity>,
    onSelectGame: (String) -> Unit,
    onToggleGameBoost: (String, Boolean) -> Unit,
    onDeleteSession: (Long) -> Unit,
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column {
                    Text(
                        text = "Games & Split-Tunnel",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colorScheme.onBackground
                    )
                    Text(
                        text = "All games start OFF by default — toggle ON to split-tunnel",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant
                    )
                }
            }

            items(games, key = { it.id }) { game ->
                val selected = game.id == selectedGameId
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .border(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) colorScheme.primary else colorScheme.outline,
                            shape = MaterialTheme.shapes.medium
                        )
                        .clickable { onSelectGame(game.id) }
                        .testTag("game_profile_card_${game.id}"),
                    shape = MaterialTheme.shapes.medium,
                    color = if (selected) colorScheme.primaryContainer.copy(alpha = 0.22f) else colorScheme.surface
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SportsEsports,
                                    contentDescription = game.name,
                                    tint = if (selected) colorScheme.primary else colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = game.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colorScheme.onSurface
                                    )
                                }
                                Text(
                                    text = "${game.targetServerRegion} · ${game.portsSummary}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(4.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (game.isInstalled) colorScheme.secondaryContainer else colorScheme.surfaceVariant
                                    ) {
                                        Text(
                                            text = if (game.isInstalled) "INSTALLED" else "PROFILE READY",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (game.isInstalled) SignalEmerald else colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    if (selected) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = colorScheme.primaryContainer
                                        ) {
                                            Text(
                                                text = "ACTIVE TARGET",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Switch(
                            checked = game.isBoostEnabled,
                            onCheckedChange = { enabled -> onToggleGameBoost(game.id, enabled) },
                            modifier = Modifier.testTag("game_boost_switch_${game.id}")
                        )
                    }
                }
            }

            item {
                Spacer(Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = "Session history",
                        tint = colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "RECENT BOOST SESSIONS",
                        style = MaterialTheme.typography.labelMedium,
                        color = colorScheme.onSurfaceVariant
                    )
                }
            }

            if (sessions.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, colorScheme.outline, MaterialTheme.shapes.large),
                        shape = MaterialTheme.shapes.large,
                        color = colorScheme.surface
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "No completed boost sessions yet",
                                style = MaterialTheme.typography.titleMedium,
                                color = colorScheme.onSurface
                            )
                            Text(
                                text = "Start an optimization session from Pulse to record your Jio, Airtel, Vi, Wi-Fi & Hotspot ping improvements.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                val dateFmt = SimpleDateFormat("dd MMM · HH:mm", Locale.getDefault())
                items(sessions, key = { it.id }) { session ->
                    val savedMs = (session.avgBaselinePingMs - session.avgOptimizedPingMs).coerceAtLeast(0)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, colorScheme.outline, MaterialTheme.shapes.medium),
                        shape = MaterialTheme.shapes.medium,
                        color = colorScheme.surface
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${session.gameName} · ${session.nodeName}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colorScheme.onSurface
                                )
                                Text(
                                    text = "${session.avgOptimizedPingMs}ms avg (vs ${session.avgBaselinePingMs}ms) · ±${session.avgJitterMs}ms jitter",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SignalEmerald
                                )
                                Text(
                                    text = "${dateFmt.format(Date(session.timestampMs))} · ${session.durationSeconds}s · MTU ${session.mtuUsed}B",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colorScheme.onSurfaceVariant
                                )
                            }
                            if (savedMs > 0) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = colorScheme.secondaryContainer
                                ) {
                                    Text(
                                        text = "-${savedMs}ms",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = BaselineAmber,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onDeleteSession(session.id) },
                                modifier = Modifier.testTag("delete_session_${session.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete session",
                                    tint = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}
