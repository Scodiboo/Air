package com.example.liteboost.feature.shizuku

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.liteboost.core.model.AnimationScaleSnapshot
import com.example.liteboost.core.model.ResolvedSystemIntent
import com.example.liteboost.core.model.ShizukuActionLogEntry
import com.example.liteboost.core.model.ShizukuAvailabilityState
import com.example.liteboost.core.model.ShizukuCommandResult
import com.example.liteboost.core.model.ShizukuManageableApp
import com.example.liteboost.core.model.ShizukuTelemetryPair
import com.example.liteboost.core.util.SystemBatteryIntentHelper
import com.example.liteboost.data.shizuku.ShizukuDenylist
import com.example.liteboost.data.shizuku.ShizukuRepository
import com.example.liteboost.data.wizard.PerformanceWizardRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ShizukuUiState(
    val advancedModeEnabled: Boolean = false,
    val availability: ShizukuAvailabilityState = ShizukuAvailabilityState.NOT_INSTALLED,
    val isBusy: Boolean = false,
    val searchQuery: String = "",
    val animationScales: AnimationScaleSnapshot? = null,
    val manageableApps: List<ShizukuManageableApp> = emptyList(),
    val disabledUndoPackages: Set<String> = emptySet(),
    val actionHistory: List<ShizukuActionLogEntry> = emptyList(),
    val telemetryPair: ShizukuTelemetryPair = ShizukuTelemetryPair(),
    val pendingDisableTarget: ShizukuManageableApp? = null,
    val showReenableAllConfirm: Boolean = false,
    val lastFeedback: ShizukuCommandResult? = null,
    val intentNotice: String? = null
) {
    val visibleApps: List<ShizukuManageableApp>
        get() {
            val q = searchQuery.trim().lowercase()
            if (q.isEmpty()) return manageableApps
            return manageableApps.filter {
                it.appName.lowercase().contains(q) || it.packageName.lowercase().contains(q)
            }
        }
}

@HiltViewModel
class ShizukuViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val packageManager: PackageManager,
    private val repository: ShizukuRepository,
    private val wizardRepository: PerformanceWizardRepository,
    private val intentHelper: SystemBatteryIntentHelper
) : ViewModel() {

    private val _uiState = MutableStateFlow(ShizukuUiState())
    val uiState: StateFlow<ShizukuUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                repository.availabilityFlow,
                repository.persistedStateFlow
            ) { availability, persisted ->
                availability to persisted
            }.collect { (availability, persisted) ->
                val wasReady = _uiState.value.availability == ShizukuAvailabilityState.READY
                val wasEnabled = _uiState.value.advancedModeEnabled
                _uiState.update { state ->
                    state.copy(
                        availability = availability,
                        advancedModeEnabled = persisted.advancedModeEnabled,
                        disabledUndoPackages = persisted.disabledPackagesUndo,
                        actionHistory = persisted.actionHistory
                    )
                }
                if (persisted.advancedModeEnabled && (!wasEnabled || (!wasReady && availability == ShizukuAvailabilityState.READY))) {
                    refreshWorkspace()
                }
            }
        }
    }

    fun onResumeRefresh() {
        repository.refreshAvailability()
        if (_uiState.value.advancedModeEnabled) {
            refreshWorkspace()
        }
    }

    fun setAdvancedModeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAdvancedModeEnabled(enabled)
            if (enabled) {
                repository.refreshAvailability()
                refreshWorkspace()
            }
        }
    }

    fun refreshStatusAndData() {
        repository.refreshAvailability()
        refreshWorkspace()
    }

    fun requestShizukuPermission() {
        repository.requestPermission()
    }

    fun resolveOpenOrGetShizukuIntent(): Intent? {
        val launch = packageManager.getLaunchIntentForPackage(ShizukuDenylist.SHIZUKU_PACKAGE)
        if (launch != null) {
            return launch
        }
        return when (val resolved = intentHelper.resolvePlayStoreOrWebIntent(ShizukuDenylist.SHIZUKU_PACKAGE)) {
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

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun applyAnimationScales(scale: Float) {
        executeShizukuAction {
            val result = repository.setAnimationScales(scale, scale, scale)
            val updatedScales = wizardRepository.readAnimationScales()
            _uiState.update { it.copy(animationScales = updatedScales) }
            result
        }
    }

    fun requestDisableApp(app: ShizukuManageableApp) {
        _uiState.update { it.copy(pendingDisableTarget = app) }
    }

    fun dismissDisableDialog() {
        _uiState.update { it.copy(pendingDisableTarget = null) }
    }

    fun confirmDisablePendingApp() {
        val target = _uiState.value.pendingDisableTarget ?: return
        _uiState.update { it.copy(pendingDisableTarget = null) }
        executeShizukuAction {
            val result = repository.setPackageEnabled(target.packageName, enabled = false)
            val apps = repository.loadManageableApps()
            _uiState.update { it.copy(manageableApps = apps) }
            result
        }
    }

    fun enablePackage(packageName: String) {
        executeShizukuAction {
            val result = repository.setPackageEnabled(packageName, enabled = true)
            val apps = repository.loadManageableApps()
            _uiState.update { it.copy(manageableApps = apps) }
            result
        }
    }

    fun requestReenableAllConfirmation(show: Boolean) {
        _uiState.update { it.copy(showReenableAllConfirm = show) }
    }

    fun confirmReenableAll() {
        _uiState.update { it.copy(showReenableAllConfirm = false) }
        executeShizukuAction {
            val result = repository.reenableAllFromUndoList()
            val apps = repository.loadManageableApps()
            _uiState.update { it.copy(manageableApps = apps) }
            result
        }
    }

    fun clearAppCache(packageName: String) {
        executeShizukuAction {
            repository.clearAppCache(packageName)
        }
    }

    fun clearActionLog() {
        viewModelScope.launch {
            repository.clearHistoryLog()
        }
    }

    fun dismissFeedback() {
        _uiState.update { it.copy(lastFeedback = null) }
    }

    fun dismissIntentNotice() {
        _uiState.update { it.copy(intentNotice = null) }
    }

    private fun refreshWorkspace() {
        viewModelScope.launch {
            val scales = wizardRepository.readAnimationScales()
            val apps = repository.loadManageableApps()
            val snapshot = repository.captureTelemetrySnapshot()
            _uiState.update { state ->
                val currentBefore = state.telemetryPair.before ?: snapshot
                state.copy(
                    animationScales = scales,
                    manageableApps = apps,
                    telemetryPair = ShizukuTelemetryPair(
                        before = currentBefore,
                        after = if (state.telemetryPair.before != null) snapshot else null
                    )
                )
            }
        }
    }

    private fun executeShizukuAction(block: suspend () -> ShizukuCommandResult) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            val before = _uiState.value.telemetryPair.before ?: repository.captureTelemetrySnapshot()
            val result = runCatching { block() }.getOrElse { throwable ->
                ShizukuCommandResult(
                    success = false,
                    summary = throwable.message ?: "Shizuku command failed."
                )
            }
            val after = repository.captureTelemetrySnapshot()
            _uiState.update { state ->
                state.copy(
                    isBusy = false,
                    lastFeedback = result,
                    telemetryPair = ShizukuTelemetryPair(before = before, after = after)
                )
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        repository.unbindService()
    }
}
