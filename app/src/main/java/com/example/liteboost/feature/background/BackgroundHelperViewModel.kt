package com.example.liteboost.feature.background

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.liteboost.core.model.BackgroundAppInfo
import com.example.liteboost.core.model.BackgroundFilterMode
import com.example.liteboost.core.model.BackgroundHelperResult
import com.example.liteboost.core.model.ResolvedSystemIntent
import com.example.liteboost.core.util.SystemBatteryIntentHelper
import com.example.liteboost.core.util.UsageAccessHelper
import com.example.liteboost.data.background.BackgroundHelperClassifier
import com.example.liteboost.data.background.BackgroundHelperRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class BackgroundHelperUiState(
    val usageAccessGranted: Boolean = false,
    val usageAccessDismissed: Boolean = false,
    val showUsageExplanation: Boolean = false,
    val isLoading: Boolean = false,
    val result: BackgroundHelperResult? = null,
    val filterMode: BackgroundFilterMode = BackgroundFilterMode.ALL,
    val intentNotice: String? = null,
    val errorMessage: String? = null
) {
    val visibleApps: List<BackgroundAppInfo>
        get() = BackgroundHelperClassifier.filterAndRank(
            apps = result?.apps.orEmpty(),
            filterMode = filterMode,
            usageAccessGranted = usageAccessGranted
        )
}

@HiltViewModel
class BackgroundHelperViewModel @Inject constructor(
    private val repository: BackgroundHelperRepository,
    private val usageAccessHelper: UsageAccessHelper,
    private val batteryIntentHelper: SystemBatteryIntentHelper
) : ViewModel() {

    private val _uiState = MutableStateFlow(BackgroundHelperUiState())
    val uiState: StateFlow<BackgroundHelperUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        val granted = usageAccessHelper.hasUsageAccess()
        _uiState.update {
            it.copy(
                usageAccessGranted = granted,
                showUsageExplanation = !granted
            )
        }
        refresh()
    }

    fun onResumeRefresh() {
        val grantedNow = usageAccessHelper.hasUsageAccess()
        val previouslyGranted = _uiState.value.usageAccessGranted
        if (grantedNow != previouslyGranted) {
            _uiState.update {
                it.copy(
                    usageAccessGranted = grantedNow,
                    showUsageExplanation = if (grantedNow) false else it.showUsageExplanation
                )
            }
        }
        refresh()
    }

    fun refresh() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            runCatching {
                repository.loadBackgroundSummary()
            }.onSuccess { summary ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        usageAccessGranted = summary.usageAccessGranted,
                        result = summary
                    )
                }
            }.onFailure { throwable ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = throwable.message ?: "Unable to query usage events."
                    )
                }
            }
        }
    }

    fun setFilterMode(mode: BackgroundFilterMode) {
        _uiState.update { it.copy(filterMode = mode) }
    }

    fun setUsageExplanationVisible(visible: Boolean) {
        _uiState.update {
            it.copy(
                showUsageExplanation = visible,
                usageAccessDismissed = if (!visible && !it.usageAccessGranted) true else it.usageAccessDismissed
            )
        }
    }

    fun usageAccessSettingsIntent(): Intent = usageAccessHelper.buildUsageAccessSettingsIntent()

    fun resolveBatteryUsageIntent(): Intent? = consumeIntentResolution(
        batteryIntentHelper.resolveBatteryUsageSummaryIntent()
    )

    fun resolveBatteryOptimizationIntent(): Intent? = consumeIntentResolution(
        batteryIntentHelper.resolveBatteryOptimizationSettingsIntent()
    )

    fun resolveAppRestrictionIntent(packageName: String): Intent? = consumeIntentResolution(
        batteryIntentHelper.resolveAppDetailsIntent(packageName)
    )

    private fun consumeIntentResolution(resolved: ResolvedSystemIntent): Intent? {
        return when (resolved) {
            is ResolvedSystemIntent.Ready -> {
                _uiState.update { it.copy(intentNotice = resolved.fallbackNote) }
                resolved.intent
            }
            is ResolvedSystemIntent.Unavailable -> {
                _uiState.update { it.copy(intentNotice = resolved.reason) }
                null
            }
        }
    }

    fun dismissIntentNotice() {
        _uiState.update { it.copy(intentNotice = null) }
    }
}
