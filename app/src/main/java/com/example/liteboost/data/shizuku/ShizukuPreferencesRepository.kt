package com.example.liteboost.data.shizuku

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.example.liteboost.core.model.ShizukuActionLogEntry
import com.example.liteboost.core.model.ShizukuPersistedState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ShizukuPreferencesRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {
    private object Keys {
        val ADVANCED_ENABLED = booleanPreferencesKey("shizuku_advanced_enabled")
        val DISABLED_UNDO_PACKAGES = stringSetPreferencesKey("shizuku_disabled_undo_packages")
        val ACTION_HISTORY_JSON = stringPreferencesKey("shizuku_action_history_json")
    }

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    val stateFlow: Flow<ShizukuPersistedState> = dataStore.data.map { prefs ->
        val enabled = prefs[Keys.ADVANCED_ENABLED] ?: false
        val undoSet = prefs[Keys.DISABLED_UNDO_PACKAGES] ?: emptySet()
        val history = prefs[Keys.ACTION_HISTORY_JSON]?.let { raw ->
            runCatching { json.decodeFromString<List<ShizukuActionLogEntry>>(raw) }.getOrNull()
        } ?: emptyList()

        ShizukuPersistedState(
            advancedModeEnabled = enabled,
            disabledPackagesUndo = undoSet,
            actionHistory = history
        )
    }

    suspend fun setAdvancedModeEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.ADVANCED_ENABLED] = enabled
        }
    }

    suspend fun addDisabledPackage(packageName: String) {
        dataStore.edit { prefs ->
            val current = prefs[Keys.DISABLED_UNDO_PACKAGES] ?: emptySet()
            prefs[Keys.DISABLED_UNDO_PACKAGES] = current + packageName
        }
    }

    suspend fun removeDisabledPackage(packageName: String) {
        dataStore.edit { prefs ->
            val current = prefs[Keys.DISABLED_UNDO_PACKAGES] ?: emptySet()
            prefs[Keys.DISABLED_UNDO_PACKAGES] = current - packageName
        }
    }

    suspend fun appendLog(entry: ShizukuActionLogEntry) {
        dataStore.edit { prefs ->
            val existing = prefs[Keys.ACTION_HISTORY_JSON]?.let { raw ->
                runCatching { json.decodeFromString<List<ShizukuActionLogEntry>>(raw) }.getOrNull()
            } ?: emptyList()
            val updated = (listOf(entry) + existing).take(MAX_LOG_ENTRIES)
            prefs[Keys.ACTION_HISTORY_JSON] = json.encodeToString(updated)
        }
    }

    suspend fun clearLog() {
        dataStore.edit { prefs ->
            prefs.remove(Keys.ACTION_HISTORY_JSON)
        }
    }

    companion object {
        private const val MAX_LOG_ENTRIES = 25
    }
}
