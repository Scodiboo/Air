package com.example.liteboost.core.model

enum class BackgroundFilterMode(val label: String) {
    ALL("All"),
    MAY_RUN_IN_BACKGROUND("May Run in Background"),
    FREQUENT_BRIEF_REVIEW("Frequent Brief Use")
}

data class BackgroundAppInfo(
    val packageName: String,
    val appName: String,
    val isSystemApp: Boolean,
    val foregroundMoveCount7d: Int,
    val totalForegroundMillis7d: Long,
    val lastForegroundMillis: Long,
    val declaredServiceCount: Int,
    val declaredReceiverCount: Int,
    val mayRunInBackground: Boolean,
    val isFrequentBriefReview: Boolean
) {
    val averageSessionMillis: Long
        get() = if (foregroundMoveCount7d > 0) totalForegroundMillis7d / foregroundMoveCount7d else 0L
}

data class BackgroundHelperResult(
    val apps: List<BackgroundAppInfo>,
    val batteryContext: BatteryMetrics,
    val usageAccessGranted: Boolean,
    val mayRunInBackgroundCount: Int,
    val frequentReviewCount: Int,
    val scannedAtMillis: Long
)

sealed interface ResolvedSystemIntent {
    data class Ready(
        val intent: android.content.Intent,
        val usedFallback: Boolean,
        val fallbackNote: String? = null
    ) : ResolvedSystemIntent

    data class Unavailable(val reason: String) : ResolvedSystemIntent
}
