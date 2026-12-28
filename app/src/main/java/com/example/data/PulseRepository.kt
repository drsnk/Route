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
import com.example.model.CarrierProfile
import com.example.model.MtuPreset
import com.example.model.OptimizationMode
import com.example.model.RoutingAlgorithmConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.pulseDataStore: DataStore<Preferences> by preferencesDataStore(name = "pulseroute_prefs")

class PulseRepository(
    private val context: Context,
    private val sessionDao: SessionHistoryDao
) {
    private object Keys {
        val OPTIMIZATION_MODE = stringPreferencesKey("optimization_mode")
        val CARRIER_OVERRIDE = stringPreferencesKey("carrier_override")
        val MULTI_PATH = booleanPreferencesKey("multi_path_redundancy")
        val AUTO_SWITCH = booleanPreferencesKey("auto_switch_best_node")
        val JITTER_THRESHOLD = intPreferencesKey("jitter_threshold_ms")
        val MTU_PRESET = stringPreferencesKey("mtu_preset")
        val JIO_CLAT = booleanPreferencesKey("jio_clat_optimization")
        val HOTSPOT_SHIELD = booleanPreferencesKey("hotspot_stabilizer")
        val DNS_RACING = booleanPreferencesKey("dns_racing")
        val ENCRYPTED_DOH = booleanPreferencesKey("encrypted_doh_enabled")
        val HOTSPOT_SOCKS5_BRIDGE = booleanPreferencesKey("hotspot_socks5_bridge")
        val ECO_POWER_MODE = booleanPreferencesKey("eco_power_mode")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val SELECTED_GAME_ID = stringPreferencesKey("selected_game_id")
        val SELECTED_NODE_ID = stringPreferencesKey("selected_node_id")
        // Opt-in set: all games start toggled OFF by default
        val ENABLED_GAME_IDS = stringSetPreferencesKey("enabled_game_ids")
    }

    val recentSessions: Flow<List<SessionHistoryEntity>> = sessionDao.observeRecentSessions()

    val configFlow: Flow<RoutingAlgorithmConfig> = context.pulseDataStore.data.map { prefs ->
        val mode = OptimizationMode.entries.firstOrNull { it.name == prefs[Keys.OPTIMIZATION_MODE] }
            ?: OptimizationMode.GAMING
        val carrierOverride = prefs[Keys.CARRIER_OVERRIDE]?.let { name ->
            CarrierProfile.entries.firstOrNull { it.name == name }
        }
        val mtuName = prefs[Keys.MTU_PRESET]
        val mtuPreset = MtuPreset.entries.firstOrNull { it.name == mtuName }
            ?: (carrierOverride?.recommendedMtu ?: mode.recommendedMtu)
        RoutingAlgorithmConfig(
            optimizationMode = mode,
            carrierOverride = carrierOverride,
            multiPathRedundancy = prefs[Keys.MULTI_PATH] ?: true,
            autoSwitchBestNode = prefs[Keys.AUTO_SWITCH] ?: true,
            jitterFailoverThresholdMs = prefs[Keys.JITTER_THRESHOLD] ?: mode.defaultJitterThresholdMs,
            mtuPreset = mtuPreset,
            jioClatOptimization = prefs[Keys.JIO_CLAT] ?: true,
            hotspotStabilizerEnabled = prefs[Keys.HOTSPOT_SHIELD] ?: true,
            dnsRacingEnabled = prefs[Keys.DNS_RACING] ?: true,
            encryptedDohEnabled = prefs[Keys.ENCRYPTED_DOH] ?: true,
            hotspotSocks5BridgeEnabled = prefs[Keys.HOTSPOT_SOCKS5_BRIDGE] ?: false,
            ecoPowerMode = prefs[Keys.ECO_POWER_MODE] ?: true,
            darkTheme = prefs[Keys.DARK_THEME] ?: true
        )
    }

    val selectedGameIdFlow: Flow<String> = context.pulseDataStore.data.map { prefs ->
        prefs[Keys.SELECTED_GAME_ID] ?: "codm"
    }

    val selectedNodeIdFlow: Flow<String> = context.pulseDataStore.data.map { prefs ->
        prefs[Keys.SELECTED_NODE_ID] ?: "bom_jio_ix"
    }

    val enabledGameIdsFlow: Flow<Set<String>> = context.pulseDataStore.data.map { prefs ->
        prefs[Keys.ENABLED_GAME_IDS] ?: emptySet()
    }

    suspend fun updateConfig(transform: (RoutingAlgorithmConfig) -> RoutingAlgorithmConfig) {
        context.pulseDataStore.edit { prefs ->
            val currentMode = OptimizationMode.entries.firstOrNull { it.name == prefs[Keys.OPTIMIZATION_MODE] }
                ?: OptimizationMode.GAMING
            val currentCarrierOverride = prefs[Keys.CARRIER_OVERRIDE]?.let { name ->
                CarrierProfile.entries.firstOrNull { it.name == name }
            }
            val currentMtu = MtuPreset.entries.firstOrNull { it.name == prefs[Keys.MTU_PRESET] }
                ?: (currentCarrierOverride?.recommendedMtu ?: currentMode.recommendedMtu)
            val current = RoutingAlgorithmConfig(
                optimizationMode = currentMode,
                carrierOverride = currentCarrierOverride,
                multiPathRedundancy = prefs[Keys.MULTI_PATH] ?: true,
                autoSwitchBestNode = prefs[Keys.AUTO_SWITCH] ?: true,
                jitterFailoverThresholdMs = prefs[Keys.JITTER_THRESHOLD] ?: currentMode.defaultJitterThresholdMs,
                mtuPreset = currentMtu,
                jioClatOptimization = prefs[Keys.JIO_CLAT] ?: true,
                hotspotStabilizerEnabled = prefs[Keys.HOTSPOT_SHIELD] ?: true,
                dnsRacingEnabled = prefs[Keys.DNS_RACING] ?: true,
                encryptedDohEnabled = prefs[Keys.ENCRYPTED_DOH] ?: true,
                hotspotSocks5BridgeEnabled = prefs[Keys.HOTSPOT_SOCKS5_BRIDGE] ?: false,
                ecoPowerMode = prefs[Keys.ECO_POWER_MODE] ?: true,
                darkTheme = prefs[Keys.DARK_THEME] ?: true
            )
            val updated = transform(current)
            prefs[Keys.OPTIMIZATION_MODE] = updated.optimizationMode.name
            if (updated.carrierOverride != null) {
                prefs[Keys.CARRIER_OVERRIDE] = updated.carrierOverride.name
            } else {
                prefs.remove(Keys.CARRIER_OVERRIDE)
            }
            prefs[Keys.MULTI_PATH] = updated.multiPathRedundancy
            prefs[Keys.AUTO_SWITCH] = updated.autoSwitchBestNode
            prefs[Keys.JITTER_THRESHOLD] = updated.jitterFailoverThresholdMs
            prefs[Keys.MTU_PRESET] = updated.mtuPreset.name
            prefs[Keys.JIO_CLAT] = updated.jioClatOptimization
            prefs[Keys.HOTSPOT_SHIELD] = updated.hotspotStabilizerEnabled
            prefs[Keys.DNS_RACING] = updated.dnsRacingEnabled
            prefs[Keys.ENCRYPTED_DOH] = updated.encryptedDohEnabled
            prefs[Keys.HOTSPOT_SOCKS5_BRIDGE] = updated.hotspotSocks5BridgeEnabled
            prefs[Keys.ECO_POWER_MODE] = updated.ecoPowerMode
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
            val current = prefs[Keys.ENABLED_GAME_IDS]?.toMutableSet() ?: mutableSetOf()
            if (enabled) current.add(gameId) else current.remove(gameId)
            prefs[Keys.ENABLED_GAME_IDS] = current
        }
    }

    suspend fun saveSession(session: SessionHistoryEntity) {
        sessionDao.insertSession(session)
    }

    suspend fun deleteSession(id: Long) {
        sessionDao.deleteSession(id)
    }
}
