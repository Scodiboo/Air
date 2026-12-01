package com.example.liteboost.core.model

import java.util.Calendar

enum class MaintenanceDayOfWeek(
    val calendarDay: Int,
    val shortLabel: String,
    val fullLabel: String
) {
    MONDAY(Calendar.MONDAY, "Mon", "Monday"),
    TUESDAY(Calendar.TUESDAY, "Tue", "Tuesday"),
    WEDNESDAY(Calendar.WEDNESDAY, "Wed", "Wednesday"),
    THURSDAY(Calendar.THURSDAY, "Thu", "Thursday"),
    FRIDAY(Calendar.FRIDAY, "Fri", "Friday"),
    SATURDAY(Calendar.SATURDAY, "Sat", "Saturday"),
    SUNDAY(Calendar.SUNDAY, "Sun", "Sunday")
}

enum class MaintenanceDeepLinkTarget(val routeArg: String) {
    CLEANER("cleaner"),
    APPS("apps"),
    DASHBOARD("dashboard")
}

data class CachedStorageScanCounts(
    val scannedAtMillis: Long = 0L,
    val oldApksCount: Int = 0,
    val largeFilesCount: Int = 0
)

data class MaintenanceScheduleSettings(
    val enabled: Boolean = false,
    val dayOfWeek: MaintenanceDayOfWeek = MaintenanceDayOfWeek.SUNDAY,
    val requireCharging: Boolean = false,
    val lastRunTimestampMillis: Long = 0L,
    val lastRunResultSummary: String = "",
    val lastRunTriggeredAlert: Boolean = false
)

data class MaintenanceCheckReport(
    val checkedAtMillis: Long,
    val freeStoragePercent: Int,
    val cachedOldApksCount: Int,
    val cachedLargeFilesCount: Int,
    val unused30dAppsCount: Int?, // null if Usage Access not granted
    val shouldNotify: Boolean,
    val notificationTitle: String?,
    val notificationBody: String?,
    val deepLinkTarget: MaintenanceDeepLinkTarget,
    val summaryText: String
)
