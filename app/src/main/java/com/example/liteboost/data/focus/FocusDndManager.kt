package com.example.liteboost.data.focus

import android.app.NotificationManager
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FocusDndManager @Inject constructor(
    private val notificationManager: NotificationManager
) {
    fun isPolicyAccessGranted(): Boolean {
        return runCatching { notificationManager.isNotificationPolicyAccessGranted }
            .getOrDefault(false)
    }

    fun currentInterruptionFilter(): Int {
        return runCatching { notificationManager.currentInterruptionFilter }
            .getOrDefault(NotificationManager.INTERRUPTION_FILTER_ALL)
    }

    fun isDndActive(): Boolean {
        val filter = currentInterruptionFilter()
        return filter == NotificationManager.INTERRUPTION_FILTER_PRIORITY ||
            filter == NotificationManager.INTERRUPTION_FILTER_NONE ||
            filter == NotificationManager.INTERRUPTION_FILTER_ALARMS
    }

    /**
     * Enables priority-only DND if Policy Access is granted, returning the previous filter
     * so Focus Mode can restore it later. Returns null if access is missing or denied.
     */
    fun enablePriorityDnd(): Int? {
        if (!isPolicyAccessGranted()) return null
        val previous = currentInterruptionFilter()
        return runCatching {
            notificationManager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
            previous
        }.getOrNull()
    }

    fun restoreFilter(previousFilter: Int): Boolean {
        if (!isPolicyAccessGranted()) return false
        return runCatching {
            notificationManager.setInterruptionFilter(previousFilter)
            true
        }.getOrDefault(false)
    }
}
