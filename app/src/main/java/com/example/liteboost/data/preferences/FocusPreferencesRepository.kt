package com.example.liteboost.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

data class FocusPersistedPrefs(
    val selectedGamePackage: String? = null,
    val savedPreviousDndFilter: Int? = null
)

@Singleton
class FocusPreferencesRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {
    private object Keys {
        val SELECTED_GAME_PACKAGE = stringPreferencesKey("focus_selected_game_pkg")
        val PREVIOUS_DND_FILTER = intPreferencesKey("focus_previous_dnd_filter")
    }

    val prefsFlow: Flow<FocusPersistedPrefs> = dataStore.data.map { prefs ->
        val rawFilter = prefs[Keys.PREVIOUS_DND_FILTER]
        FocusPersistedPrefs(
            selectedGamePackage = prefs[Keys.SELECTED_GAME_PACKAGE],
            savedPreviousDndFilter = if (rawFilter != null && rawFilter >= 0) rawFilter else null
        )
    }

    suspend fun setSelectedGamePackage(packageName: String?) {
        dataStore.edit { prefs ->
            if (packageName.isNullOrBlank()) {
                prefs.remove(Keys.SELECTED_GAME_PACKAGE)
            } else {
                prefs[Keys.SELECTED_GAME_PACKAGE] = packageName
            }
        }
    }

    suspend fun savePreviousDndFilter(filter: Int?) {
        dataStore.edit { prefs ->
            if (filter == null) {
                prefs.remove(Keys.PREVIOUS_DND_FILTER)
            } else {
                prefs[Keys.PREVIOUS_DND_FILTER] = filter
            }
        }
    }
}
