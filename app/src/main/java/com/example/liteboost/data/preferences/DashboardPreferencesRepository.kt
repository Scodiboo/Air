package com.example.liteboost.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import com.example.liteboost.core.model.DeviceHealthSnapshot
import com.example.liteboost.core.model.ScanBaseline
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DashboardPreferencesRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {
    private object Keys {
        val BASELINE_SAVED_AT = longPreferencesKey("baseline_saved_at")
        val BASELINE_SCORE = intPreferencesKey("baseline_score")
        val BASELINE_FREE_STORAGE = longPreferencesKey("baseline_free_storage")
        val BASELINE_AVAIL_RAM = longPreferencesKey("baseline_avail_ram")
    }

    val baselineFlow: Flow<ScanBaseline?> = dataStore.data.map { prefs ->
        val savedAt = prefs[Keys.BASELINE_SAVED_AT] ?: 0L
        if (savedAt <= 0L) {
            null
        } else {
            ScanBaseline(
                savedAtMillis = savedAt,
                score = prefs[Keys.BASELINE_SCORE] ?: 0,
                availableStorageBytes = prefs[Keys.BASELINE_FREE_STORAGE] ?: 0L,
                availableRamBytes = prefs[Keys.BASELINE_AVAIL_RAM] ?: 0L
            )
        }
    }

    suspend fun saveBaseline(snapshot: DeviceHealthSnapshot) {
        dataStore.edit { prefs ->
            prefs[Keys.BASELINE_SAVED_AT] = snapshot.scannedAtMillis
            prefs[Keys.BASELINE_SCORE] = snapshot.score.totalScore
            prefs[Keys.BASELINE_FREE_STORAGE] = snapshot.storage.availableBytes
            prefs[Keys.BASELINE_AVAIL_RAM] = snapshot.ram.availableBytes
        }
    }

    suspend fun clearBaseline() {
        dataStore.edit { prefs ->
            prefs.remove(Keys.BASELINE_SAVED_AT)
            prefs.remove(Keys.BASELINE_SCORE)
            prefs.remove(Keys.BASELINE_FREE_STORAGE)
            prefs.remove(Keys.BASELINE_AVAIL_RAM)
        }
    }
}
