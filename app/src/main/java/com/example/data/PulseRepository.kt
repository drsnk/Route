package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.MtuPreset
import com.example.model.RoutingAlgorithmConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.pulseDataStore: DataStore<Preferences> by preferencesDataStore(name = "pulseroute_prefs")

class PulseRepository(
    private val context: Context,
    private val sessionDao: SessionHistoryDao
) {
    private object Keys {
        val MULTI_PATH = booleanPreferencesKey("multi_path_redundancy")
        val AUTO_SWITCH = booleanPreferencesKey("auto_switch_best_node")
        val JITTER_THRESHOLD = intPreferencesKey("jitter_threshold_ms")
        val MTU_PRESET = stringPreferencesKey("mtu_preset")
        val JIO_CLAT = booleanPreferencesKey("jio_clat_optimization")
        val HOTSPOT_SHIELD = booleanPreferencesKey("hotspot_stabilizer")
        val DNS_RACING = booleanPreferencesKey("dns_racing")
        val HOTSPOT_SOCKS5_BRIDGE = booleanPreferencesKey("hotspot_socks5_bridge")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val SELECTED_GAME_ID = stringPreferencesKey("selected_game_id")
        val SELECTED_NODE_ID = stringPreferencesKey("selected_node_id")
        val DISABLED_GAME_IDS = stringSetPreferencesKey("disabled_game_ids")
    }

    val recentSessions: Flow<List<SessionHistoryEntity>> = sessionDao.observeRecentSessions()

    val configFlow: Flow<RoutingAlgorithmConfig> = context.pulseDataStore.data.map { prefs ->
        val mtuName = prefs[Keys.MTU_PRESET]
        val mtuPreset = MtuPreset.entries.firstOrNull { it.name == mtuName } ?: MtuPreset.JIO_CLAT_1380
        RoutingAlgorithmConfig(
            multiPathRedundancy = prefs[Keys.MULTI_PATH] ?: true,
            autoSwitchBestNode = prefs[Keys.AUTO_SWITCH] ?: true,
            jitterFailoverThresholdMs = prefs[Keys.JITTER_THRESHOLD] ?: 14,
            mtuPreset = mtuPreset,
            jioClatOptimization = prefs[Keys.JIO_CLAT] ?: true,
            hotspotStabilizerEnabled = prefs[Keys.HOTSPOT_SHIELD] ?: true,
            dnsRacingEnabled = prefs[Keys.DNS_RACING] ?: true,
            hotspotSocks5BridgeEnabled = prefs[Keys.HOTSPOT_SOCKS5_BRIDGE] ?: true,
            darkTheme = prefs[Keys.DARK_THEME] ?: true
        )
    }

    val selectedGameIdFlow: Flow<String> = context.pulseDataStore.data.map { prefs ->
        prefs[Keys.SELECTED_GAME_ID] ?: "codm"
    }

    val selectedNodeIdFlow: Flow<String> = context.pulseDataStore.data.map { prefs ->
        prefs[Keys.SELECTED_NODE_ID] ?: "bom_jio_ix"
    }

    val disabledGameIdsFlow: Flow<Set<String>> = context.pulseDataStore.data.map { prefs ->
        prefs[Keys.DISABLED_GAME_IDS] ?: emptySet()
    }

    suspend fun updateConfig(transform: (RoutingAlgorithmConfig) -> RoutingAlgorithmConfig) {
        context.pulseDataStore.edit { prefs ->
            val currentMtu = MtuPreset.entries.firstOrNull { it.name == prefs[Keys.MTU_PRESET] }
                ?: MtuPreset.JIO_CLAT_1380
            val current = RoutingAlgorithmConfig(
                multiPathRedundancy = prefs[Keys.MULTI_PATH] ?: true,
                autoSwitchBestNode = prefs[Keys.AUTO_SWITCH] ?: true,
                jitterFailoverThresholdMs = prefs[Keys.JITTER_THRESHOLD] ?: 14,
                mtuPreset = currentMtu,
                jioClatOptimization = prefs[Keys.JIO_CLAT] ?: true,
                hotspotStabilizerEnabled = prefs[Keys.HOTSPOT_SHIELD] ?: true,
                dnsRacingEnabled = prefs[Keys.DNS_RACING] ?: true,
                hotspotSocks5BridgeEnabled = prefs[Keys.HOTSPOT_SOCKS5_BRIDGE] ?: true,
                darkTheme = prefs[Keys.DARK_THEME] ?: true
            )
            val updated = transform(current)
            prefs[Keys.MULTI_PATH] = updated.multiPathRedundancy
            prefs[Keys.AUTO_SWITCH] = updated.autoSwitchBestNode
            prefs[Keys.JITTER_THRESHOLD] = updated.jitterFailoverThresholdMs
            prefs[Keys.MTU_PRESET] = updated.mtuPreset.name
            prefs[Keys.JIO_CLAT] = updated.jioClatOptimization
            prefs[Keys.HOTSPOT_SHIELD] = updated.hotspotStabilizerEnabled
            prefs[Keys.DNS_RACING] = updated.dnsRacingEnabled
            prefs[Keys.HOTSPOT_SOCKS5_BRIDGE] = updated.hotspotSocks5BridgeEnabled
            prefs[Keys.DARK_THEME] = updated.darkTheme
        }
    }

    suspend fun setSelectedGameId(gameId: String) {
        context.pulseDataStore.edit { it[Keys.SELECTED_GAME_ID] = gameId }
    }

    suspend fun setSelectedNodeId(nodeId: String) {
        context.pulseDataStore.edit { it[Keys.SELECTED_NODE_ID] = nodeId }
    }

    suspend fun toggleGameBoost(gameId: String, enabled: Boolean) {
        context.pulseDataStore.edit { prefs ->
            val current = prefs[Keys.DISABLED_GAME_IDS]?.toMutableSet() ?: mutableSetOf()
            if (enabled) current.remove(gameId) else current.add(gameId)
            prefs[Keys.DISABLED_GAME_IDS] = current
        }
    }

    suspend fun saveSession(session: SessionHistoryEntity) {
        sessionDao.insertSession(session)
    }

    suspend fun deleteSession(id: Long) {
        sessionDao.deleteSession(id)
    }
}
