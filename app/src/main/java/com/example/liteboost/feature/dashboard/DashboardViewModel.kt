package com.example.liteboost.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.liteboost.core.model.DeviceHealthSnapshot
import com.example.liteboost.core.model.ScanBaseline
import com.example.liteboost.core.model.TelemetryDelta
import com.example.liteboost.data.preferences.DashboardPreferencesRepository
import com.example.liteboost.data.telemetry.DeviceTelemetryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface DashboardContentState {
    data object Loading : DashboardContentState
    data class Ready(val snapshot: DeviceHealthSnapshot) : DashboardContentState
    data class Error(val message: String) : DashboardContentState
}

data class DashboardUiState(
    val contentState: DashboardContentState = DashboardContentState.Loading,
    val isScanning: Boolean = false,
    val baseline: ScanBaseline? = null,
    val delta: TelemetryDelta? = null,
    val showScoreBreakdown: Boolean = false,
    val showHonestySheet: Boolean = false
)

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val telemetryRepository: DeviceTelemetryRepository,
    private val preferencesRepository: DashboardPreferencesRepository
) : ViewModel() {

    private val latestSnapshot = MutableStateFlow<DeviceHealthSnapshot?>(null)
    private val isScanning = MutableStateFlow(false)
    private val errorMessage = MutableStateFlow<String?>(null)
    private val showScoreBreakdown = MutableStateFlow(false)
    private val showHonestySheet = MutableStateFlow(false)

    private val _uiState = MutableStateFlow(DashboardUiState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                latestSnapshot,
                preferencesRepository.baselineFlow,
                isScanning,
                errorMessage,
                showScoreBreakdown,
                showHonestySheet
            ) { values ->
                val snapshot = values[0] as DeviceHealthSnapshot?
                val baseline = values[1] as ScanBaseline?
                val scanning = values[2] as Boolean
                val error = values[3] as String?
                val breakdownOpen = values[4] as Boolean
                val honestyOpen = values[5] as Boolean

                val contentState = when {
                    error != null && snapshot == null -> DashboardContentState.Error(error)
                    snapshot != null -> DashboardContentState.Ready(snapshot)
                    else -> DashboardContentState.Loading
                }

                val delta = if (snapshot != null && baseline != null) {
                    TelemetryDelta(
                        scoreDelta = snapshot.score.totalScore - baseline.score,
                        storageFreeDeltaBytes = snapshot.storage.availableBytes - baseline.availableStorageBytes,
                        ramAvailableDeltaBytes = snapshot.ram.availableBytes - baseline.availableRamBytes
                    )
                } else {
                    null
                }

                DashboardUiState(
                    contentState = contentState,
                    isScanning = scanning,
                    baseline = baseline,
                    delta = delta,
                    showScoreBreakdown = breakdownOpen,
                    showHonestySheet = honestyOpen
                )
            }.collect { state ->
                _uiState.value = state
            }
        }
        scanDevice()
    }

    fun scanDevice() {
        if (isScanning.value) return
        viewModelScope.launch {
            isScanning.value = true
            errorMessage.value = null
            runCatching {
                telemetryRepository.captureSnapshot()
            }.onSuccess { snapshot ->
                latestSnapshot.value = snapshot
            }.onFailure { throwable ->
                errorMessage.value = throwable.message ?: "Unable to read system telemetry."
            }
            isScanning.value = false
        }
    }

    fun saveCurrentAsBaseline() {
        val snapshot = latestSnapshot.value ?: return
        viewModelScope.launch {
            preferencesRepository.saveBaseline(snapshot)
        }
    }

    fun clearBaseline() {
        viewModelScope.launch {
            preferencesRepository.clearBaseline()
        }
    }

    fun setScoreBreakdownVisible(visible: Boolean) {
        showScoreBreakdown.value = visible
    }

    fun setHonestySheetVisible(visible: Boolean) {
        showHonestySheet.value = visible
    }
}
