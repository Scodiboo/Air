package com.example.liteboost.core.model

enum class AppSortOrder(val label: String) {
    SIZE_DESC("Largest"),
    UNUSED_FIRST("Unused Longest"),
    NAME_ASC("A–Z")
}

enum class AppFilterMode(val label: String) {
    ALL("All"),
    UNUSED_SUGGESTIONS("Unused 30d+"),
    USER_APPS("User Apps"),
    SYSTEM_APPS("System / Preinstalled")
}

enum class SuggestedAppAction {
    UNINSTALL,
    DISABLE_OR_RESTRICT,
    KEEP_MONITORING
}

data class InstalledAppInfo(
    val packageName: String,
    val appName: String,
    val versionName: String,
    val isSystemApp: Boolean,
    val isEnabled: Boolean,
    val appBytes: Long,
    val dataBytes: Long,
    val cacheBytes: Long,
    val totalSizeBytes: Long,
    val sizeIsApkOnly: Boolean,
    val lastUsedMillis: Long, // 0L if unknown / never used in window
    val totalForegroundMillis: Long,
    val isUnusedSuggestion: Boolean,
    val suggestedAction: SuggestedAppAction
)

data class AppInventoryResult(
    val apps: List<InstalledAppInfo>,
    val usageAccessGranted: Boolean,
    val totalMeasuredBytes: Long,
    val unusedSuggestionCount: Int,
    val unusedReclaimableBytes: Long,
    val scannedAtMillis: Long
)

data class AppActionOutcome(
    val appName: String,
    val packageName: String,
    val wasUninstalled: Boolean,
    val statFsBeforeBytes: Long,
    val statFsAfterBytes: Long,
    val estimatedAppBytesBefore: Long
) {
    val statFsDeltaBytes: Long get() = statFsAfterBytes - statFsBeforeBytes
}
