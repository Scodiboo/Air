package com.example.liteboost.feature.maintenance

import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.liteboost.core.model.CachedStorageScanCounts
import com.example.liteboost.core.model.MaintenanceCheckReport
import com.example.liteboost.core.model.MaintenanceDayOfWeek
import com.example.liteboost.core.model.MaintenanceScheduleSettings
import com.example.liteboost.core.model.ResolvedSystemIntent
import com.example.liteboost.core.util.SystemBatteryIntentHelper
import com.example.liteboost.data.maintenance.MaintenanceCheckEvaluator
import com.example.liteboost.data.maintenance.MaintenanceNotificationHelper
import com.example.liteboost.data.maintenance.MaintenanceScheduler
import com.example.liteboost.data.preferences.MaintenancePreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MaintenanceUiState(
    val settings: MaintenanceScheduleSettings = MaintenanceScheduleSettings(),
    val cachedCounts: CachedStorageScanCounts = CachedStorageScanCounts(),
    val requiresNotificationPermission: Boolean = false,
    val hasNotificationPermission: Boolean = true,
    val showPermissionExplanation: Boolean = false,
    val permissionDeniedNotice: Boolean = false,
    val isRunningCheckNow: Boolean = false,
    val lastImmediateReport: MaintenanceCheckReport? = null,
    val intentNotice: String? = null
)

@HiltViewModel
class MaintenanceViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val preferencesRepository: MaintenancePreferencesRepository,
    private val scheduler: MaintenanceScheduler,
    private val evaluator: MaintenanceCheckEvaluator,
    private val notificationHelper: MaintenanceNotificationHelper,
    private val intentHelper: SystemBatteryIntentHelper
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        MaintenanceUiState(
            requiresNotificationPermission = notificationHelper.requiresRuntimePermission(),
            hasNotificationPermission = notificationHelper.hasNotificationPermission()
        )
    )
    val uiState: StateFlow<MaintenanceUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                preferencesRepository.settingsFlow,
                preferencesRepository.cachedScanCountsFlow
            ) { settings, cached ->
                settings to cached
            }.collect { (settings, cached) ->
                _uiState.update {
                    it.copy(
                        settings = settings,
                        cachedCounts = cached
                    )
                }
            }
        }
    }

    fun refreshPermissionState() {
        val granted = notificationHelper.hasNotificationPermission()
        _uiState.update { state ->
            state.copy(
                requiresNotificationPermission = notificationHelper.requiresRuntimePermission(),
                hasNotificationPermission = granted,
                permissionDeniedNotice = if (granted) false else state.permissionDeniedNotice
            )
        }
    }

    fun onToggleEnabled(requestedEnable: Boolean) {
        if (!requestedEnable) {
            viewModelScope.launch {
                preferencesRepository.setEnabled(false)
                scheduler.cancelWeekly()
                _uiState.update { it.copy(permissionDeniedNotice = false) }
            }
            return
        }

        if (notificationHelper.hasNotificationPermission()) {
            enableAndSchedule()
        } else {
            _uiState.update { it.copy(showPermissionExplanation = true) }
        }
    }

    fun dismissPermissionExplanation() {
        _uiState.update { it.copy(showPermissionExplanation = false) }
    }

    fun onNotificationPermissionResult(granted: Boolean) {
        _uiState.update {
            it.copy(
                showPermissionExplanation = false,
                hasNotificationPermission = granted,
                permissionDeniedNotice = !granted
            )
        }
        if (granted) {
            enableAndSchedule()
        } else {
            viewModelScope.launch {
                preferencesRepository.setEnabled(false)
                scheduler.cancelWeekly()
            }
        }
    }

    fun onSelectDayOfWeek(day: MaintenanceDayOfWeek) {
        viewModelScope.launch {
            preferencesRepository.setDayOfWeek(day)
            val current = _uiState.value.settings
            if (current.enabled) {
                scheduler.scheduleWeekly(day, current.requireCharging)
            }
        }
    }

    fun onToggleRequireCharging(requireCharging: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setRequireCharging(requireCharging)
            val current = _uiState.value.settings
            if (current.enabled) {
                scheduler.scheduleWeekly(current.dayOfWeek, requireCharging)
            }
        }
    }

    fun runCheckNow() {
        if (_uiState.value.isRunningCheckNow) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRunningCheckNow = true) }
            val report = runCatching { evaluator.runLightweightCheck() }.getOrNull()
            if (report != null) {
                notificationHelper.notifyIfThresholdCrossed(report)
            }
            _uiState.update {
                it.copy(
                    isRunningCheckNow = false,
                    lastImmediateReport = report
                )
            }
        }
    }

    fun resolveNotificationSettingsIntent(): Intent? {
        return when (val resolved = intentHelper.resolveAppNotificationSettingsIntent(context.packageName)) {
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

    private fun enableAndSchedule() {
        viewModelScope.launch {
            val current = _uiState.value.settings
            notificationHelper.ensureLowImportanceChannel()
            preferencesRepository.setEnabled(true)
            scheduler.scheduleWeekly(current.dayOfWeek, current.requireCharging)
            _uiState.update { it.copy(permissionDeniedNotice = false) }
        }
    }
}
