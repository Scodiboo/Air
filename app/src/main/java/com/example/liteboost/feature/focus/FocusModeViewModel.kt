package com.example.liteboost.feature.focus

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.liteboost.core.model.AnimationScaleSnapshot
import com.example.liteboost.core.model.BackgroundAppInfo
import com.example.liteboost.core.model.BatteryChargeState
import com.example.liteboost.core.model.FocusChecklistProgress
import com.example.liteboost.core.model.FocusLaunchableApp
import com.example.liteboost.core.model.FocusTelemetrySnapshotPair
import com.example.liteboost.core.model.ResolvedSystemIntent
import com.example.liteboost.core.util.SystemBatteryIntentHelper
import com.example.liteboost.core.util.UsageAccessHelper
import com.example.liteboost.data.focus.FocusDndManager
import com.example.liteboost.data.focus.FocusModeRepository
import com.example.liteboost.data.preferences.FocusPreferencesRepository
import com.example.liteboost.data.telemetry.DeviceTelemetryRepository
import com.example.liteboost.data.wizard.PerformanceWizardRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class FocusModeUiState(
    val isLoading: Boolean = true,
    val checklist: FocusChecklistProgress = FocusChecklistProgress(),
    val animationScales: AnimationScaleSnapshot? = null,
    val usageAccessGranted: Boolean = false,
    val recentApps: List<BackgroundAppInfo> = emptyList(),
    val launchableApps: List<FocusLaunchableApp> = emptyList(),
    val telemetryPair: FocusTelemetrySnapshotPair = FocusTelemetrySnapshotPair(),
    val showDndExplanation: Boolean = false,
    val showGamePicker: Boolean = false,
    val gameSearchQuery: String = "",
    val sessionEndedNotice: String? = null,
    val intentNotice: String? = null
) {
    val selectedGame: FocusLaunchableApp?
        get() = launchableApps.firstOrNull { it.packageName == checklist.selectedGamePackage }

    val filteredGames: List<FocusLaunchableApp>
        get() {
            val q = gameSearchQuery.trim().lowercase()
            if (q.isEmpty()) return launchableApps
            return launchableApps.filter {
                it.appName.lowercase().contains(q) || it.packageName.lowercase().contains(q)
            }
        }
}

@HiltViewModel
class FocusModeViewModel @Inject constructor(
    private val dndManager: FocusDndManager,
    private val focusRepository: FocusModeRepository,
    private val focusPreferences: FocusPreferencesRepository,
    private val telemetryRepository: DeviceTelemetryRepository,
    private val wizardRepository: PerformanceWizardRepository,
    private val usageAccessHelper: UsageAccessHelper,
    private val intentHelper: SystemBatteryIntentHelper
) : ViewModel() {

    private val _uiState = MutableStateFlow(FocusModeUiState())
    val uiState: StateFlow<FocusModeUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            focusPreferences.prefsFlow.collect { prefs ->
                _uiState.update { state ->
                    state.copy(
                        checklist = state.checklist.copy(
                            selectedGamePackage = prefs.selectedGamePackage,
                            previousDndFilter = prefs.savedPreviousDndFilter
                        )
                    )
                }
            }
        }
        refreshSession(isInitial = true)
    }

    fun onResumeRefresh() {
        refreshSession(isInitial = false)
    }

    fun refreshSession(isInitial: Boolean = false) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = isInitial && it.telemetryPair.before == null) }

            val snapshot = telemetryRepository.captureSnapshot()
            val scales = wizardRepository.readAnimationScales()
            val (usageGranted, recentApps) = focusRepository.loadRecentAppsFromModule4()
            val launchables = focusRepository.loadLaunchableApps()
            val prefs = focusPreferences.prefsFlow.first()

            val policyGranted = dndManager.isPolicyAccessGranted()
            val dndActive = dndManager.isDndActive()
            val pluggedIn = snapshot.battery.chargeState == BatteryChargeState.CHARGING ||
                snapshot.battery.chargeState == BatteryChargeState.FULL

            _uiState.update { state ->
                val beforeSnapshot = state.telemetryPair.before ?: snapshot
                val afterSnapshot = if (state.telemetryPair.before != null) snapshot else null
                state.copy(
                    isLoading = false,
                    animationScales = scales,
                    usageAccessGranted = usageGranted,
                    recentApps = recentApps,
                    launchableApps = launchables,
                    telemetryPair = FocusTelemetrySnapshotPair(
                        before = beforeSnapshot,
                        after = afterSnapshot
                    ),
                    checklist = state.checklist.copy(
                        dndActive = dndActive,
                        dndPolicyAccessGranted = policyGranted,
                        previousDndFilter = prefs.savedPreviousDndFilter,
                        animationScalesRecommended = scales.allRecommended,
                        batteryChecked = state.checklist.batteryChecked || pluggedIn,
                        selectedGamePackage = prefs.selectedGamePackage
                    )
                )
            }
        }
    }

    fun setDndExplanationVisible(visible: Boolean) {
        _uiState.update { it.copy(showDndExplanation = visible) }
    }

    fun resolveDndAccessIntent(): Intent? {
        _uiState.update { it.copy(showDndExplanation = false) }
        return consumeResolution(intentHelper.resolveNotificationPolicyAccessIntent())
    }

    fun toggleDnd() {
        if (!dndManager.isPolicyAccessGranted()) {
            _uiState.update { it.copy(showDndExplanation = true) }
            return
        }
        viewModelScope.launch {
            val currentlyActive = dndManager.isDndActive()
            if (!currentlyActive) {
                val previous = dndManager.enablePriorityDnd()
                if (previous != null) {
                    focusPreferences.savePreviousDndFilter(previous)
                    _uiState.update { state ->
                        state.copy(
                            checklist = state.checklist.copy(
                                dndActive = true,
                                previousDndFilter = previous
                            )
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(intentNotice = "Could not toggle Do Not Disturb. Verify Policy Access is granted.")
                    }
                }
            } else {
                val savedPrev = _uiState.value.checklist.previousDndFilter
                    ?: android.app.NotificationManager.INTERRUPTION_FILTER_ALL
                val restored = dndManager.restoreFilter(savedPrev)
                if (restored) {
                    focusPreferences.savePreviousDndFilter(null)
                    _uiState.update { state ->
                        state.copy(
                            checklist = state.checklist.copy(
                                dndActive = dndManager.isDndActive(),
                                previousDndFilter = null
                            )
                        )
                    }
                }
            }
        }
    }

    fun resolveAppInfoIntent(packageName: String): Intent? {
        return consumeResolution(intentHelper.resolveAppDetailsIntent(packageName))
    }

    fun resolveUsageAccessIntent(): Intent = usageAccessHelper.buildUsageAccessSettingsIntent()

    fun toggleRecentAppsReviewed() {
        _uiState.update { state ->
            state.copy(
                checklist = state.checklist.copy(
                    recentAppsReviewed = !state.checklist.recentAppsReviewed
                )
            )
        }
    }

    fun toggleBatteryChecked() {
        _uiState.update { state ->
            state.copy(
                checklist = state.checklist.copy(
                    batteryChecked = !state.checklist.batteryChecked
                )
            )
        }
    }

    fun setGamePickerVisible(visible: Boolean) {
        _uiState.update {
            it.copy(
                showGamePicker = visible,
                gameSearchQuery = if (!visible) "" else it.gameSearchQuery
            )
        }
    }

    fun setGameSearchQuery(query: String) {
        _uiState.update { it.copy(gameSearchQuery = query) }
    }

    fun selectGame(packageName: String) {
        viewModelScope.launch {
            focusPreferences.setSelectedGamePackage(packageName)
            _uiState.update { state ->
                state.copy(
                    showGamePicker = false,
                    gameSearchQuery = "",
                    checklist = state.checklist.copy(selectedGamePackage = packageName)
                )
            }
        }
    }

    fun resolveSelectedGameLaunchIntent(): Intent? {
        val pkg = _uiState.value.checklist.selectedGamePackage ?: return null
        val launchIntent = focusRepository.resolveLaunchIntent(pkg)
        if (launchIntent != null) {
            _uiState.update { state ->
                state.copy(checklist = state.checklist.copy(gameLaunched = true))
            }
        } else {
            _uiState.update {
                it.copy(intentNotice = "Selected app ($pkg) does not expose a launchable activity.")
            }
        }
        return launchIntent
    }

    fun endFocusMode() {
        viewModelScope.launch {
            val savedPrev = _uiState.value.checklist.previousDndFilter
            var restoredDnd = false
            if (savedPrev != null && dndManager.isPolicyAccessGranted()) {
                restoredDnd = dndManager.restoreFilter(savedPrev)
                if (restoredDnd) {
                    focusPreferences.savePreviousDndFilter(null)
                }
            }
            val afterSnapshot = telemetryRepository.captureSnapshot()
            _uiState.update { state ->
                state.copy(
                    telemetryPair = state.telemetryPair.copy(after = afterSnapshot),
                    checklist = state.checklist.copy(
                        dndActive = dndManager.isDndActive(),
                        previousDndFilter = if (restoredDnd) null else state.checklist.previousDndFilter,
                        recentAppsReviewed = false,
                        gameLaunched = false
                    ),
                    sessionEndedNotice = if (restoredDnd) {
                        "Focus Mode ended and your previous Do Not Disturb filter was restored."
                    } else {
                        "Focus Mode checklist ended. Real RAM and battery readings refreshed."
                    }
                )
            }
        }
    }

    fun dismissIntentNotice() {
        _uiState.update { it.copy(intentNotice = null) }
    }

    fun dismissSessionEndedNotice() {
        _uiState.update { it.copy(sessionEndedNotice = null) }
    }

    private fun consumeResolution(resolved: ResolvedSystemIntent): Intent? {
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
}
