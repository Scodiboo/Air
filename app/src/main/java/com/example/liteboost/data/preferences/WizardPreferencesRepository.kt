package com.example.liteboost.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.example.liteboost.core.model.WizardPersistedProgress
import com.example.liteboost.core.model.WizardStepId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WizardPreferencesRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {
    private object Keys {
        val CURRENT_STEP_INDEX = intPreferencesKey("wizard_current_step")
        val SKIPPED_STEPS = stringSetPreferencesKey("wizard_skipped_steps")
        val VERIFIED_STEPS = stringSetPreferencesKey("wizard_verified_steps")
    }

    val progressFlow: Flow<WizardPersistedProgress> = dataStore.data.map { prefs ->
        val maxIdx = WizardStepId.entries.lastIndex
        val stepIndex = (prefs[Keys.CURRENT_STEP_INDEX] ?: 0).coerceIn(0, maxIdx)
        val skipped = (prefs[Keys.SKIPPED_STEPS] ?: emptySet())
            .mapNotNull { name -> runCatching { WizardStepId.valueOf(name) }.getOrNull() }
            .toSet()
        val verified = (prefs[Keys.VERIFIED_STEPS] ?: emptySet())
            .mapNotNull { name -> runCatching { WizardStepId.valueOf(name) }.getOrNull() }
            .toSet()
        WizardPersistedProgress(
            currentStepIndex = stepIndex,
            skippedSteps = skipped,
            verifiedSteps = verified
        )
    }

    suspend fun setCurrentStepIndex(index: Int) {
        val clamped = index.coerceIn(0, WizardStepId.entries.lastIndex)
        dataStore.edit { prefs ->
            prefs[Keys.CURRENT_STEP_INDEX] = clamped
        }
    }

    suspend fun markStepSkipped(step: WizardStepId) {
        dataStore.edit { prefs ->
            val current = prefs[Keys.SKIPPED_STEPS] ?: emptySet()
            prefs[Keys.SKIPPED_STEPS] = current + step.name
        }
    }

    suspend fun markStepVerified(step: WizardStepId) {
        dataStore.edit { prefs ->
            val currentVerified = prefs[Keys.VERIFIED_STEPS] ?: emptySet()
            val currentSkipped = prefs[Keys.SKIPPED_STEPS] ?: emptySet()
            prefs[Keys.VERIFIED_STEPS] = currentVerified + step.name
            prefs[Keys.SKIPPED_STEPS] = currentSkipped - step.name
        }
    }

    suspend fun resetProgress() {
        dataStore.edit { prefs ->
            prefs.remove(Keys.CURRENT_STEP_INDEX)
            prefs.remove(Keys.SKIPPED_STEPS)
            prefs.remove(Keys.VERIFIED_STEPS)
        }
    }
}
