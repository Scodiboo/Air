package com.example.liteboost.core.model

enum class StorageCategory(val label: String) {
    LARGE_FILE("Large Files"),
    DUPLICATE("Duplicates"),
    OLD_APK("Old APKs"),
    EMPTY_FOLDER("Empty Folders"),
    DOWNLOAD_CLUTTER("Downloads")
}

enum class StorageSource {
    MEDIA_STORE,
    SAF_TREE
}

data class ScannedStorageItem(
    val id: String,
    val uriString: String,
    val displayName: String,
    val relativePath: String,
    val sizeBytes: Long,
    val lastModifiedMillis: Long,
    val mimeType: String,
    val categories: Set<StorageCategory>,
    val source: StorageSource,
    val duplicateGroupId: String? = null,
    val duplicateHashPrefix: String? = null,
    val isDirectory: Boolean = false
)

data class DuplicateGroup(
    val groupId: String,
    val sha256: String,
    val fileSizeBytes: Long,
    val itemIds: List<String>
)

enum class ScanPhase {
    MEDIA_STORE,
    SAF_TREE,
    HASHING_DUPLICATES,
    COMPLETE
}

data class StorageScanProgress(
    val phase: ScanPhase,
    val filesVisited: Int,
    val candidateGroups: Int,
    val hashedFiles: Int,
    val currentLabel: String
)

data class StorageScanResult(
    val items: List<ScannedStorageItem>,
    val duplicateGroups: List<DuplicateGroup>,
    val mediaStoreCount: Int,
    val safTreeCount: Int,
    val largeFileThresholdBytes: Long,
    val scannedAtMillis: Long,
    val durationMillis: Long
)

sealed interface StorageScanEvent {
    data class Progress(val progress: StorageScanProgress) : StorageScanEvent
    data class Completed(val result: StorageScanResult) : StorageScanEvent
}

data class SafFolderInfo(
    val uriString: String,
    val displayName: String
)

data class CleanupResult(
    val deletedCount: Int,
    val failedCount: Int,
    val freedBytesVerified: Long,
    val statFsAvailableBefore: Long,
    val statFsAvailableAfter: Long,
    val completedAtMillis: Long
) {
    val statFsDeltaBytes: Long
        get() = statFsAvailableAfter - statFsAvailableBefore
}
