package com.example.liteboost.feature.wizard

import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.liteboost.core.model.ResolvedSystemIntent
import com.example.liteboost.core.model.StepVerificationState
import com.example.liteboost.core.model.WizardLiveReadings
import com.example.liteboost.core.model.WizardPersistedProgress
import com.example.liteboost.core.model.WizardStepId
import com.example.liteboost.core.util.SystemBatteryIntentHelper
import com.example.liteboost.data.preferences.WizardPreferencesRepository
import com.example.liteboost.data.wizard.PerformanceWizardRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PerformanceWizardUiState(
    val isLoading: Boolean = true,
    val currentStepIndex: Int = 0,
    val readings: WizardLiveReadings? = null,
    val skippedSteps: Set<WizardStepId> = emptySet(),
    val verifiedSteps: Set<WizardStepId> = emptySet(),
    val stepVerifications: Map<WizardStepId, StepVerificationState> = emptyMap(),
    val intentNotice: String? = null
) {
    val currentStep: WizardStepId
        get() = WizardStepId.entries.getOrElse(currentStepIndex) { WizardStepId.ANIMATION_SCALES }

    val totalSteps: Int
        get() = WizardStepId.entries.size

    val currentStepVerification: StepVerificationState
        get() = stepVerifications[currentStep] ?: StepVerificationState.NOT_EVALUATED
}

@HiltViewModel
class PerformanceWizardViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val wizardRepository: PerformanceWizardRepository,
    private val preferencesRepository: WizardPreferencesRepository,
    private val intentHelper: SystemBatteryIntentHelper
) : ViewModel() {

    private val _uiState = MutableStateFlow(PerformanceWizardUiState())
    val uiState: StateFlow<PerformanceWizardUiState> = _uiState.asStateFlow()

    private var pendingBaselineStep: WizardStepId? = null
    private var pendingBaselineReadings: WizardLiveReadings? = null
    private var persistedProgress: WizardPersistedProgress = WizardPersistedProgress()

    init {
        viewModelScope.launch {
            preferencesRepository.progressFlow.collect { progress ->
                persistedProgress = progress
                _uiState.update { state ->
                    state.copy(
                        currentStepIndex = progress.currentStepIndex,
                        skippedSteps = progress.skippedSteps,
                        verifiedSteps = progress.verifiedSteps,
                        stepVerifications = buildVerificationMap(
                            readings = state.readings,
                            progress = progress,
                            previousMap = state.stepVerifications
                        )
                    )
                }
            }
        }
        refreshReadings()
    }

    fun refreshReadings() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val live = wizardRepository.readLiveState()
            val progress = persistedProgress
            _uiState.update { state ->
                state.copy(
                    isLoading = false,
                    currentStepIndex = progress.currentStepIndex,
                    readings = live,
                    skippedSteps = progress.skippedSteps,
                    verifiedSteps = progress.verifiedSteps,
                    stepVerifications = buildVerificationMap(
                        readings = live,
                        progress = progress,
                        previousMap = state.stepVerifications
                    )
                )
            }
        }
    }

    fun onResumeReEvaluate() {
        viewModelScope.launch {
            val fresh = wizardRepository.readLiveState()
            val pendingStep = pendingBaselineStep
            val baseline = pendingBaselineReadings
            pendingBaselineStep = null
            pendingBaselineReadings = null

            var evaluatedPair: Pair<WizardStepId, StepVerificationState>? = null
            if (pendingStep != null && baseline != null) {
                val evaluated = PerformanceWizardRepository.evaluateStepChange(
                    step = pendingStep,
                    before = baseline,
                    after = fresh
                )
                evaluatedPair = pendingStep to evaluated
            }

            val latestProgress = persistedProgress
            val updatedVerified = if (evaluatedPair?.second == StepVerificationState.CHANGED_VERIFIED) {
                latestProgress.verifiedSteps + evaluatedPair.first
            } else {
                latestProgress.verifiedSteps
            }
            val updatedSkipped = if (evaluatedPair?.second == StepVerificationState.CHANGED_VERIFIED) {
                latestProgress.skippedSteps - evaluatedPair.first
            } else {
                latestProgress.skippedSteps
            }
            val effectiveProgress = latestProgress.copy(
                verifiedSteps = updatedVerified,
                skippedSteps = updatedSkipped
            )
            persistedProgress = effectiveProgress

            _uiState.update { state ->
                val updatedMap = buildVerificationMap(
                    readings = fresh,
                    progress = effectiveProgress,
                    previousMap = state.stepVerifications
                ).toMutableMap()
                if (evaluatedPair != null) {
                    updatedMap[evaluatedPair.first] = evaluatedPair.second
                }
                state.copy(
                    isLoading = false,
                    currentStepIndex = effectiveProgress.currentStepIndex,
                    readings = fresh,
                    skippedSteps = effectiveProgress.skippedSteps,
                    verifiedSteps = effectiveProgress.verifiedSteps,
                    stepVerifications = updatedMap
                )
            }

            if (evaluatedPair?.second == StepVerificationState.CHANGED_VERIFIED) {
                preferencesRepository.markStepVerified(evaluatedPair.first)
            }
        }
    }

    fun openDeveloperOrAboutSettings(): Intent? {
        val currentReadings = _uiState.value.readings ?: wizardRepository.readLiveStateSync()
        pendingBaselineStep = WizardStepId.ANIMATION_SCALES
        pendingBaselineReadings = currentReadings
        val devEnabled = currentReadings.animations.devOptionsEnabled
        return consumeResolution(intentHelper.resolveDeveloperOptionsIntent(devEnabled))
    }

    fun openDataSaverSettings(): Intent? {
        pendingBaselineStep = WizardStepId.DATA_SAVER
        pendingBaselineReadings = _uiState.value.readings ?: wizardRepository.readLiveStateSync()
        return consumeResolution(intentHelper.resolveDataSaverIntent(context.packageName))
    }

    fun openWallpaperPicker(): Intent? {
        pendingBaselineStep = WizardStepId.LIVE_WALLPAPER
        pendingBaselineReadings = _uiState.value.readings ?: wizardRepository.readLiveStateSync()
        return consumeResolution(intentHelper.resolveWallpaperChooserIntent())
    }

    fun openLiteAppStore(litePackage: String): Intent? {
        pendingBaselineStep = WizardStepId.LITE_APPS
        pendingBaselineReadings = _uiState.value.readings ?: wizardRepository.readLiveStateSync()
        return consumeResolution(intentHelper.resolvePlayStoreOrWebIntent(litePackage))
    }

    fun nextStep() {
        val nextIndex = (_uiState.value.currentStepIndex + 1).coerceAtMost(WizardStepId.entries.lastIndex)
        goToStep(nextIndex)
    }

    fun previousStep() {
        val prevIndex = (_uiState.value.currentStepIndex - 1).coerceAtLeast(0)
        goToStep(prevIndex)
    }

    fun goToStep(index: Int) {
        val clamped = index.coerceIn(0, WizardStepId.entries.lastIndex)
        _uiState.update { it.copy(currentStepIndex = clamped) }
        viewModelScope.launch {
            preferencesRepository.setCurrentStepIndex(clamped)
        }
    }

    fun skipCurrentStep() {
        val step = _uiState.value.currentStep
        viewModelScope.launch {
            preferencesRepository.markStepSkipped(step)
            val nextIndex = (_uiState.value.currentStepIndex + 1).coerceAtMost(WizardStepId.entries.lastIndex)
            preferencesRepository.setCurrentStepIndex(nextIndex)
        }
    }

    fun resetProgress() {
        pendingBaselineStep = null
        pendingBaselineReadings = null
        viewModelScope.launch {
            preferencesRepository.resetProgress()
            val live = wizardRepository.readLiveState()
            _uiState.update {
                it.copy(
                    currentStepIndex = 0,
                    readings = live,
                    skippedSteps = emptySet(),
                    verifiedSteps = emptySet(),
                    stepVerifications = buildVerificationMap(
                        readings = live,
                        progress = WizardPersistedProgress(),
                        previousMap = emptyMap()
                    ),
                    intentNotice = null
                )
            }
        }
    }

    fun dismissIntentNotice() {
        _uiState.update { it.copy(intentNotice = null) }
    }

    private fun consumeResolution(resolved: ResolvedSystemIntent): Intent? {
        return when (resolved) {
            is ResolvedSystemIntent.Ready -> {
                _uiState.update { it.copy(intentNotice = resolved.fallbackNote) }
                resolved.intent
            }
            is ResolvedSystemIntent.Unavailable -> {
                pendingBaselineStep = null
                pendingBaselineReadings = null
                _uiState.update { it.copy(intentNotice = resolved.reason) }
                null
            }
        }
    }

    private fun buildVerificationMap(
        readings: WizardLiveReadings?,
        progress: WizardPersistedProgress,
        previousMap: Map<WizardStepId, StepVerificationState>
    ): Map<WizardStepId, StepVerificationState> {
        return WizardStepId.entries.associateWith { step ->
            when {
                step in progress.verifiedSteps -> StepVerificationState.CHANGED_VERIFIED
                previousMap[step] == StepVerificationState.NOT_CHANGED_YET -> StepVerificationState.NOT_CHANGED_YET
                step in progress.skippedSteps -> StepVerificationState.SKIPPED
                readings != null -> PerformanceWizardRepository.evaluateStepChange(
                    step = step,
                    before = null,
                    after = readings
                )
                else -> StepVerificationState.NOT_EVALUATED
            }
        }
    }
}
