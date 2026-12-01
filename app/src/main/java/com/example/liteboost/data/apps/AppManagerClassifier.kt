package com.example.liteboost.data.apps

import com.example.liteboost.core.model.AppFilterMode
import com.example.liteboost.core.model.AppSortOrder
import com.example.liteboost.core.model.InstalledAppInfo
import com.example.liteboost.core.model.SuggestedAppAction

object AppManagerClassifier {

    const val UNUSED_THRESHOLD_MILLIS = 30L * 24L * 60L * 60L * 1000L // 30 days

    fun evaluateSuggestion(
        isSystemApp: Boolean,
        isEnabled: Boolean,
        usageAccessGranted: Boolean,
        lastUsedMillis: Long,
        nowMillis: Long
    ): Pair<Boolean, SuggestedAppAction> {
        if (!usageAccessGranted || !isEnabled) {
            return false to SuggestedAppAction.KEEP_MONITORING
        }
        val unused = lastUsedMillis <= 0L || (nowMillis - lastUsedMillis) >= UNUSED_THRESHOLD_MILLIS
        val action = when {
            unused && !isSystemApp -> SuggestedAppAction.UNINSTALL
            unused && isSystemApp -> SuggestedAppAction.DISABLE_OR_RESTRICT
            else -> SuggestedAppAction.KEEP_MONITORING
        }
        return unused to action
    }

    fun filterAndSort(
        apps: List<InstalledAppInfo>,
        filterMode: AppFilterMode,
        sortOrder: AppSortOrder,
        query: String
    ): List<InstalledAppInfo> {
        val trimmedQuery = query.trim().lowercase()
        val filtered = apps.filter { app ->
            val matchesFilter = when (filterMode) {
                AppFilterMode.ALL -> true
                AppFilterMode.UNUSED_SUGGESTIONS -> app.isUnusedSuggestion
                AppFilterMode.USER_APPS -> !app.isSystemApp
                AppFilterMode.SYSTEM_APPS -> app.isSystemApp
            }
            val matchesQuery = trimmedQuery.isEmpty() ||
                app.appName.lowercase().contains(trimmedQuery) ||
                app.packageName.lowercase().contains(trimmedQuery)
            matchesFilter && matchesQuery
        }

        return when (sortOrder) {
            AppSortOrder.SIZE_DESC -> filtered.sortedWith(
                compareByDescending<InstalledAppInfo> { it.totalSizeBytes }
                    .thenBy { it.appName.lowercase() }
            )
            AppSortOrder.UNUSED_FIRST -> filtered.sortedWith(
                compareBy<InstalledAppInfo> { it.lastUsedMillis }
                    .thenByDescending { it.totalSizeBytes }
            )
            AppSortOrder.NAME_ASC -> filtered.sortedBy { it.appName.lowercase() }
        }
    }

    fun formatLastUsed(
        usageAccessGranted: Boolean,
        lastUsedMillis: Long,
        nowMillis: Long
    ): String {
        if (!usageAccessGranted) return "Usage Access needed"
        if (lastUsedMillis <= 0L) return "Not used in 180+ days"
        val elapsedMillis = (nowMillis - lastUsedMillis).coerceAtLeast(0L)
        val days = elapsedMillis / (24L * 60L * 60L * 1000L)
        return when {
            days == 0L -> "Used today"
            days == 1L -> "1 day ago"
            else -> "$days days ago"
        }
    }
}
