package com.example.liteboost.data.background

import com.example.liteboost.core.model.BackgroundAppInfo
import com.example.liteboost.core.model.BackgroundFilterMode

object BackgroundHelperClassifier {

    const val FREQUENT_MOVES_THRESHOLD = 12
    const val BRIEF_AVERAGE_SESSION_MILLIS = 60_000L
    const val HIGH_FREQUENCY_WITH_BG_THRESHOLD = 20

    fun mayRunInBackground(declaredServiceCount: Int, declaredReceiverCount: Int): Boolean {
        return declaredServiceCount > 0 || declaredReceiverCount >= 2
    }

    fun isFrequentBriefReview(
        usageAccessGranted: Boolean,
        foregroundMoveCount7d: Int,
        totalForegroundMillis7d: Long,
        mayRunInBackground: Boolean
    ): Boolean {
        if (!usageAccessGranted || foregroundMoveCount7d < FREQUENT_MOVES_THRESHOLD) return false
        val avgSession = totalForegroundMillis7d / foregroundMoveCount7d
        val briefBursts = avgSession in 0L until BRIEF_AVERAGE_SESSION_MILLIS
        val heavyBgLaunches = mayRunInBackground && foregroundMoveCount7d >= HIGH_FREQUENCY_WITH_BG_THRESHOLD
        return briefBursts || heavyBgLaunches
    }

    fun filterAndRank(
        apps: List<BackgroundAppInfo>,
        filterMode: BackgroundFilterMode,
        usageAccessGranted: Boolean
    ): List<BackgroundAppInfo> {
        val filtered = apps.filter { app ->
            when (filterMode) {
                BackgroundFilterMode.ALL -> true
                BackgroundFilterMode.MAY_RUN_IN_BACKGROUND -> app.mayRunInBackground
                BackgroundFilterMode.FREQUENT_BRIEF_REVIEW -> app.isFrequentBriefReview
            }
        }

        return if (usageAccessGranted) {
            filtered.sortedWith(
                compareByDescending<BackgroundAppInfo> { it.isFrequentBriefReview }
                    .thenByDescending { it.foregroundMoveCount7d }
                    .thenByDescending { it.declaredServiceCount + it.declaredReceiverCount }
                    .thenBy { it.appName.lowercase() }
            )
        } else {
            filtered.sortedWith(
                compareByDescending<BackgroundAppInfo> { it.mayRunInBackground }
                    .thenByDescending { it.declaredServiceCount + it.declaredReceiverCount }
                    .thenBy { it.appName.lowercase() }
            )
        }
    }

    fun formatDurationShort(millis: Long): String {
        if (millis <= 0L) return "0m"
        val totalMinutes = millis / 60_000L
        val hours = totalMinutes / 60L
        val mins = totalMinutes % 60L
        return when {
            hours > 0L -> "${hours}h ${mins}m"
            totalMinutes > 0L -> "${totalMinutes}m"
            else -> "${(millis / 1000L).coerceAtLeast(1L)}s"
        }
    }
}
