package com.example.liteboost.feature.cleaner

import android.content.IntentSender
import android.net.Uri
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.liteboost.core.model.CleanupResult
import com.example.liteboost.core.model.SafFolderInfo
import com.example.liteboost.core.model.ScannedStorageItem
import com.example.liteboost.core.model.StorageCategory
import com.example.liteboost.core.model.StorageScanEvent
import com.example.liteboost.core.model.StorageScanProgress
import com.example.liteboost.core.model.StorageScanResult
import com.example.liteboost.core.model.StorageSource
import com.example.liteboost.core.util.StoragePermissionHelper
import com.example.liteboost.data.preferences.StorageScanCacheWriter
import com.example.liteboost.data.storage.LegacyDeleteOutcome
import com.example.liteboost.data.storage.StorageClassifier
import com.example.liteboost.data.storage.StorageScannerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PendingSystemDelete(
    val intentSender: IntentSender
)

private data class ActiveDeleteBatch(
    val mediaItems: List<ScannedStorageItem>,
    val safItems: List<ScannedStorageItem>,
    val statFsBeforeBytes: Long,
    val deletedCount: Int = 0,
    val failedCount: Int = 0,
    val freedBytes: Long = 0L,
    val legacyRemainingUris: List<Uri> = emptyList()
)

data class StorageCleanerUiState(
    val requiresLegacyMediaPermission: Boolean = false,
    val hasLegacyMediaPermission: Boolean = true,
    val legacyPermissionDenied: Boolean = false,
    val showPermissionExplanation: Boolean = false,
    val safFolders: List<SafFolderInfo> = emptyList(),
    val largeFileThresholdMb: Int = 50,
    val isScanning: Boolean = false,
    val scanProgress: StorageScanProgress? = null,
    val scanResult: StorageScanResult? = null,
    val selectedCategory: StorageCategory? = null, // null = All
    val selectedIds: Set<String> = emptySet(),
    val previewItem: ScannedStorageItem? = null,
    val showDeleteConfirmation: Boolean = false,
    val isDeleting: Boolean = false,
    val pendingSystemDelete: PendingSystemDelete? = null,
    val lastCleanupResult: CleanupResult? = null,
    val errorMessage: String? = null
) {
    val visibleItems: List<ScannedStorageItem>
        get() {
            val all = scanResult?.items.orEmpty()
            val cat = selectedCategory ?: return all
            return all.filter { cat in it.categories }
        }

    val selectedItems: List<ScannedStorageItem>
        get() {
            val ids = selectedIds
            if (ids.isEmpty()) return emptyList()
            return scanResult?.items.orEmpty().filter { it.id in ids }
        }

    val selectedTotalBytes: Long
        get() = selectedItems.sumOf { it.sizeBytes }

    val categoryCounts: Map<StorageCategory, Int>
        get() {
            val all = scanResult?.items.orEmpty()
            return StorageCategory.entries.associateWith { category ->
                all.count { category in it.categories }
            }
        }
}

@HiltViewModel
class StorageCleanerViewModel @Inject constructor(
    private val scannerRepository: StorageScannerRepository,
    private val permissionHelper: StoragePermissionHelper,
    private val scanCacheWriter: StorageScanCacheWriter
) : ViewModel() {

    constructor(
        scannerRepository: StorageScannerRepository,
        permissionHelper: StoragePermissionHelper
    ) : this(scannerRepository, permissionHelper, StorageScanCacheWriter { _, _, _ -> })

    private val _uiState = MutableStateFlow(StorageCleanerUiState())
    val uiState: StateFlow<StorageCleanerUiState> = _uiState.asStateFlow()

    private var scanJob: Job? = null
    private var activeDeleteBatch: ActiveDeleteBatch? = null

    init {
        refreshPermissions()
    }

    fun refreshPermissions() {
        val requiresLegacy = permissionHelper.requiresLegacyReadPermission()
        val hasLegacy = permissionHelper.hasLegacyMediaReadPermission()
        val safFolders = permissionHelper.getPersistedSafFolders()
        _uiState.update { state ->
            state.copy(
                requiresLegacyMediaPermission = requiresLegacy,
                hasLegacyMediaPermission = hasLegacy,
                legacyPermissionDenied = if (hasLegacy) false else state.legacyPermissionDenied,
                safFolders = safFolders
            )
        }
    }

    fun onLegacyPermissionResult(granted: Boolean) {
        _uiState.update { state ->
            state.copy(
                hasLegacyMediaPermission = granted,
                legacyPermissionDenied = !granted,
                showPermissionExplanation = false
            )
        }
        if (granted) {
            startScan()
        }
    }

    fun setPermissionExplanationVisible(visible: Boolean) {
        _uiState.update { it.copy(showPermissionExplanation = visible) }
    }

    fun onSafFolderPicked(treeUri: Uri?) {
        if (treeUri == null) return
        permissionHelper.persistSafFolderPermission(treeUri)
        refreshPermissions()
    }

    fun removeSafFolder(uriString: String) {
        permissionHelper.releaseSafFolderPermission(uriString)
        refreshPermissions()
    }

    fun setLargeFileThresholdMb(thresholdMb: Int) {
        _uiState.update { it.copy(largeFileThresholdMb = thresholdMb) }
    }

    fun selectCategory(category: StorageCategory?) {
        _uiState.update { it.copy(selectedCategory = category) }
    }

    fun startScan() {
        val state = _uiState.value
        if (state.requiresLegacyMediaPermission && !state.hasLegacyMediaPermission && state.safFolders.isEmpty()) {
            _uiState.update { it.copy(showPermissionExplanation = true) }
            return
        }

        scanJob?.cancel()
        val thresholdBytes = state.largeFileThresholdMb.toLong() * 1024L * 1024L

        scanJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isScanning = true,
                    scanProgress = null,
                    errorMessage = null,
                    selectedIds = emptySet(),
                    lastCleanupResult = null
                )
            }

            scannerRepository.scanStorage(thresholdBytes)
                .catch { throwable ->
                    _uiState.update {
                        it.copy(
                            isScanning = false,
                            errorMessage = throwable.message ?: "Storage scan failed."
                        )
                    }
                }
                .collect { event ->
                    when (event) {
                        is StorageScanEvent.Progress -> {
                            _uiState.update { it.copy(scanProgress = event.progress) }
                        }
                        is StorageScanEvent.Completed -> {
                            val items = event.result.items
                            val oldApks = items.count { StorageCategory.OLD_APK in it.categories }
                            val largeFiles = items.count { StorageCategory.LARGE_FILE in it.categories }
                            scanCacheWriter.saveScanCounts(
                                oldApksCount = oldApks,
                                largeFilesCount = largeFiles,
                                scannedAtMillis = event.result.scannedAtMillis
                            )
                            _uiState.update {
                                it.copy(
                                    isScanning = false,
                                    scanProgress = null,
                                    scanResult = event.result
                                )
                            }
                        }
                    }
                }
        }
    }

    fun cancelScan() {
        scanJob?.cancel()
        scanJob = null
        _uiState.update { it.copy(isScanning = false, scanProgress = null) }
    }

    fun toggleItemSelection(itemId: String) {
        _uiState.update { state ->
            val updated = state.selectedIds.toMutableSet()
            if (!updated.add(itemId)) {
                updated.remove(itemId)
            }
            state.copy(selectedIds = updated)
        }
    }

    fun selectAllVisible() {
        _uiState.update { state ->
            val visibleIds = state.visibleItems.map { it.id }
            state.copy(selectedIds = state.selectedIds + visibleIds)
        }
    }

    fun clearSelection() {
        _uiState.update { it.copy(selectedIds = emptySet()) }
    }

    fun openPreview(item: ScannedStorageItem?) {
        _uiState.update { it.copy(previewItem = item) }
    }

    fun requestDeleteConfirmation() {
        if (_uiState.value.selectedIds.isEmpty()) return
        _uiState.update { it.copy(showDeleteConfirmation = true) }
    }

    fun dismissDeleteConfirmation() {
        _uiState.update { it.copy(showDeleteConfirmation = false) }
    }

    fun confirmDeleteSelected() {
        val selected = _uiState.value.selectedItems
        if (selected.isEmpty()) {
            dismissDeleteConfirmation()
            return
        }

        val mediaItems = selected.filter { it.source == StorageSource.MEDIA_STORE }
        val safItems = selected.filter { it.source == StorageSource.SAF_TREE }
        val statFsBefore = scannerRepository.readStatFsAvailableBytes()

        activeDeleteBatch = ActiveDeleteBatch(
            mediaItems = mediaItems,
            safItems = safItems,
            statFsBeforeBytes = statFsBefore
        )

        _uiState.update {
            it.copy(
                showDeleteConfirmation = false,
                isDeleting = true,
                errorMessage = null
            )
        }

        if (mediaItems.isNotEmpty()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val uris = mediaItems.map { Uri.parse(it.uriString) }
                val sender = scannerRepository.createMediaStoreDeleteIntentSender(uris)
                if (sender != null) {
                    _uiState.update { it.copy(pendingSystemDelete = PendingSystemDelete(sender)) }
                    return
                }
            }
            // API 26-29 path
            viewModelScope.launch {
                runLegacyMediaDelete(mediaItems)
            }
        } else {
            viewModelScope.launch {
                finalizeSafAndFinish()
            }
        }
    }

    fun onSystemDeleteConsentResult(approved: Boolean) {
        _uiState.update { it.copy(pendingSystemDelete = null) }
        val batch = activeDeleteBatch ?: return

        viewModelScope.launch {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val updated = if (approved) {
                    batch.copy(
                        deletedCount = batch.deletedCount + batch.mediaItems.size,
                        freedBytes = batch.freedBytes + batch.mediaItems.sumOf { it.sizeBytes }
                    )
                } else {
                    batch.copy(
                        failedCount = batch.failedCount + batch.mediaItems.size
                    )
                }
                activeDeleteBatch = updated
                finalizeSafAndFinish(removeMediaItems = approved)
            } else {
                if (approved && batch.legacyRemainingUris.isNotEmpty()) {
                    val remainingItems = batch.mediaItems.filter {
                        Uri.parse(it.uriString) in batch.legacyRemainingUris
                    }
                    runLegacyMediaDelete(remainingItems)
                } else {
                    activeDeleteBatch = batch.copy(
                        failedCount = batch.failedCount + batch.legacyRemainingUris.size
                    )
                    finalizeSafAndFinish(removeMediaItems = batch.deletedCount > 0)
                }
            }
        }
    }

    private suspend fun runLegacyMediaDelete(items: List<ScannedStorageItem>) {
        val batch = activeDeleteBatch ?: return
        when (val outcome = scannerRepository.deleteLegacyMediaStoreUris(items)) {
            is LegacyDeleteOutcome.Finished -> {
                activeDeleteBatch = batch.copy(
                    deletedCount = batch.deletedCount + outcome.deletedCount,
                    failedCount = batch.failedCount + outcome.failedCount,
                    freedBytes = batch.freedBytes + outcome.freedBytes
                )
                finalizeSafAndFinish(removeMediaItems = outcome.deletedCount > 0)
            }
            is LegacyDeleteOutcome.NeedsUserConsent -> {
                activeDeleteBatch = batch.copy(legacyRemainingUris = outcome.remainingUris)
                _uiState.update {
                    it.copy(pendingSystemDelete = PendingSystemDelete(outcome.intentSender))
                }
            }
        }
    }

    private suspend fun finalizeSafAndFinish(removeMediaItems: Boolean = true) {
        val batch = activeDeleteBatch ?: return
        val (safDeleted, safFreed) = if (batch.safItems.isNotEmpty()) {
            scannerRepository.deleteSafUris(batch.safItems)
        } else {
            0 to 0L
        }

        val totalDeleted = batch.deletedCount + safDeleted
        val totalFailed = batch.failedCount + (batch.safItems.size - safDeleted)
        val totalFreed = batch.freedBytes + safFreed
        val statFsAfter = scannerRepository.readStatFsAvailableBytes()

        val deletedIds = buildSet {
            if (removeMediaItems) addAll(batch.mediaItems.map { it.id })
            if (safDeleted > 0) addAll(batch.safItems.take(safDeleted).map { it.id })
        }

        activeDeleteBatch = null

        _uiState.update { state ->
            val updatedResult = state.scanResult?.let { result ->
                val remainingItems = result.items.filterNot { it.id in deletedIds }
                result.copy(items = remainingItems)
            }
            state.copy(
                isDeleting = false,
                scanResult = updatedResult,
                selectedIds = emptySet(),
                lastCleanupResult = CleanupResult(
                    deletedCount = totalDeleted,
                    failedCount = totalFailed,
                    freedBytesVerified = totalFreed,
                    statFsAvailableBefore = batch.statFsBeforeBytes,
                    statFsAvailableAfter = statFsAfter,
                    completedAtMillis = System.currentTimeMillis()
                )
            )
        }
    }

    fun dismissCleanupResult() {
        _uiState.update { it.copy(lastCleanupResult = null) }
    }
}
