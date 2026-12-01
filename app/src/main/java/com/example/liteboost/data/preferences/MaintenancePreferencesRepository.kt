package com.example.liteboost.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.liteboost.core.model.CachedStorageScanCounts
import com.example.liteboost.core.model.MaintenanceDayOfWeek
import com.example.liteboost.core.model.MaintenanceScheduleSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

fun interface StorageScanCacheWriter {
    suspend fun saveScanCounts(oldApksCount: Int, largeFilesCount: Int, scannedAtMillis: Long)
}

@Singleton
class MaintenancePreferencesRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>
) : StorageScanCacheWriter {

    private object Keys {
        val ENABLED = booleanPreferencesKey("maintenance_enabled")
        val DAY_OF_WEEK = stringPreferencesKey("maintenance_day_of_week")
        val REQUIRE_CHARGING = booleanPreferencesKey("maintenance_require_charging")
        val LAST_RUN_AT = longPreferencesKey("maintenance_last_run_at")
        val LAST_RUN_SUMMARY = stringPreferencesKey("maintenance_last_run_summary")
        val LAST_RUN_ALERT = booleanPreferencesKey("maintenance_last_run_alert")

        val CACHED_SCAN_AT = longPreferencesKey("maintenance_cached_scan_at")
        val CACHED_OLD_APKS = intPreferencesKey("maintenance_cached_old_apks")
        val CACHED_LARGE_FILES = intPreferencesKey("maintenance_cached_large_files")
    }

    val settingsFlow: Flow<MaintenanceScheduleSettings> = dataStore.data.map { prefs ->
        val day = prefs[Keys.DAY_OF_WEEK]?.let { raw ->
            runCatching { MaintenanceDayOfWeek.valueOf(raw) }.getOrNull()
        } ?: MaintenanceDayOfWeek.SUNDAY

        MaintenanceScheduleSettings(
            enabled = prefs[Keys.ENABLED] ?: false,
            dayOfWeek = day,
            requireCharging = prefs[Keys.REQUIRE_CHARGING] ?: false,
            lastRunTimestampMillis = prefs[Keys.LAST_RUN_AT] ?: 0L,
            lastRunResultSummary = prefs[Keys.LAST_RUN_SUMMARY] ?: "",
            lastRunTriggeredAlert = prefs[Keys.LAST_RUN_ALERT] ?: false
        )
    }

    val cachedScanCountsFlow: Flow<CachedStorageScanCounts> = dataStore.data.map { prefs ->
        CachedStorageScanCounts(
            scannedAtMillis = prefs[Keys.CACHED_SCAN_AT] ?: 0L,
            oldApksCount = prefs[Keys.CACHED_OLD_APKS] ?: 0,
            largeFilesCount = prefs[Keys.CACHED_LARGE_FILES] ?: 0
        )
    }

    suspend fun setEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.ENABLED] = enabled
        }
    }

    suspend fun setDayOfWeek(day: MaintenanceDayOfWeek) {
        dataStore.edit { prefs ->
            prefs[Keys.DAY_OF_WEEK] = day.name
        }
    }

    suspend fun setRequireCharging(requireCharging: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.REQUIRE_CHARGING] = requireCharging
        }
    }

    suspend fun recordLastRun(
        timestampMillis: Long,
        summary: String,
        triggeredAlert: Boolean
    ) {
        dataStore.edit { prefs ->
            prefs[Keys.LAST_RUN_AT] = timestampMillis
            prefs[Keys.LAST_RUN_SUMMARY] = summary
            prefs[Keys.LAST_RUN_ALERT] = triggeredAlert
        }
    }

    override suspend fun saveScanCounts(
        oldApksCount: Int,
        largeFilesCount: Int,
        scannedAtMillis: Long
    ) {
        dataStore.edit { prefs ->
            prefs[Keys.CACHED_OLD_APKS] = oldApksCount.coerceAtLeast(0)
            prefs[Keys.CACHED_LARGE_FILES] = largeFilesCount.coerceAtLeast(0)
            prefs[Keys.CACHED_SCAN_AT] = scannedAtMillis
        }
    }
}
