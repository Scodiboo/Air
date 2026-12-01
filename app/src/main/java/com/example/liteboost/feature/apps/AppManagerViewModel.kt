package com.example.liteboost.feature.apps

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.liteboost.core.model.AppActionOutcome
import com.example.liteboost.core.model.AppFilterMode
import com.example.liteboost.core.model.AppInventoryResult
import com.example.liteboost.core.model.AppSortOrder
import com.example.liteboost.core.model.InstalledAppInfo
import com.example.liteboost.core.util.UsageAccessHelper
import com.example.liteboost.data.apps.AppManagerClassifier
import com.example.liteboost.data.apps.AppManagerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

private data class PendingAppSystemAction(
    val app: InstalledAppInfo,
    val statFsBeforeBytes: Long
)

data class AppManagerUiState(
    val usageAccessGranted: Boolean = false,
    val usageAccessDismissed: Boolean = false,
    val showUsageExplanation: Boolean = false,
    val isLoading: Boolean = false,
    val inventory: AppInventoryResult? = null,
    val sortOrder: AppSortOrder = AppSortOrder.SIZE_DESC,
    val filterMode: AppFilterMode = AppFilterMode.ALL,
    val searchQuery: String = "",
    val selectedApp: InstalledAppInfo? = null,
    val lastActionOutcome: AppActionOutcome? = null,
    val errorMessage: String? = null
) {
    val visibleApps: List<InstalledAppInfo>
        get() = AppManagerClassifier.filterAndSort(
            apps = inventory?.apps.orEmpty(),
            filterMode = filterMode,
            sortOrder = sortOrder,
            query = searchQuery
        )
}

@HiltViewModel
class AppManagerViewModel @Inject constructor(
    private val repository: AppManagerRepository,
    private val usageAccessHelper: UsageAccessHelper
) : ViewModel() {

    private val _uiState = MutableStateFlow(AppManagerUiState())
    val uiState: StateFlow<AppManagerUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var pendingAction: PendingAppSystemAction? = null

    init {
        val granted = usageAccessHelper.hasUsageAccess()
        _uiState.update {
            it.copy(
                usageAccessGranted = granted,
                showUsageExplanation = !granted
            )
        }
        refreshApps()
    }

    fun onResumeRefresh() {
        val grantedNow = usageAccessHelper.hasUsageAccess()
        val previouslyGranted = _uiState.value.usageAccessGranted
        val action = pendingAction

        if (action != null) {
            pendingAction = null
            val stillInstalled = repository.isPackageInstalled(action.app.packageName)
            val statFsAfter = repository.readStatFsAvailableBytes()
            val wasUninstalled = !stillInstalled
            val delta = statFsAfter - action.statFsBeforeBytes

            if (wasUninstalled || delta != 0L) {
                _uiState.update {
                    it.copy(
                        lastActionOutcome = AppActionOutcome(
                            appName = action.app.appName,
                            packageName = action.app.packageName,
                            wasUninstalled = wasUninstalled,
                            statFsBeforeBytes = action.statFsBeforeBytes,
                            statFsAfterBytes = statFsAfter,
                            estimatedAppBytesBefore = action.app.totalSizeBytes
                        )
                    )
                }
            }
            _uiState.update { it.copy(usageAccessGranted = grantedNow, selectedApp = null) }
            refreshApps()
            return
        }

        if (grantedNow != previouslyGranted) {
            _uiState.update {
                it.copy(
                    usageAccessGranted = grantedNow,
                    showUsageExplanation = if (grantedNow) false else it.showUsageExplanation
                )
            }
            refreshApps()
        }
    }

    fun refreshApps() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            runCatching {
                repository.loadInstalledApps()
            }.onSuccess { result ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        usageAccessGranted = result.usageAccessGranted,
                        inventory = result
                    )
                }
            }.onFailure { throwable ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = throwable.message ?: "Unable to read installed apps."
                    )
                }
            }
        }
    }

    fun setUsageExplanationVisible(visible: Boolean) {
        _uiState.update {
            it.copy(
                showUsageExplanation = visible,
                usageAccessDismissed = if (!visible && !it.usageAccessGranted) true else it.usageAccessDismissed
            )
        }
    }

    fun setSortOrder(order: AppSortOrder) {
        _uiState.update { it.copy(sortOrder = order) }
    }

    fun setFilterMode(mode: AppFilterMode) {
        _uiState.update { it.copy(filterMode = mode) }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun selectApp(app: InstalledAppInfo?) {
        _uiState.update { it.copy(selectedApp = app) }
    }

    fun recordPendingSystemAction(app: InstalledAppInfo) {
        pendingAction = PendingAppSystemAction(
            app = app,
            statFsBeforeBytes = repository.readStatFsAvailableBytes()
        )
    }

    fun dismissActionOutcome() {
        _uiState.update { it.copy(lastActionOutcome = null) }
    }

    fun usageAccessSettingsIntent() = usageAccessHelper.buildUsageAccessSettingsIntent()
}
