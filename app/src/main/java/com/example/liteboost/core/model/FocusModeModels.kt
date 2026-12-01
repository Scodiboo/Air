package com.example.liteboost.core.model

data class FocusLaunchableApp(
    val packageName: String,
    val appName: String,
    val isSystemApp: Boolean
)

data class FocusTelemetrySnapshotPair(
    val before: DeviceHealthSnapshot? = null,
    val after: DeviceHealthSnapshot? = null
)

data class FocusChecklistProgress(
    val dndActive: Boolean = false,
    val dndPolicyAccessGranted: Boolean = false,
    val previousDndFilter: Int? = null,
    val recentAppsReviewed: Boolean = false,
    val animationScalesRecommended: Boolean = false,
    val batteryChecked: Boolean = false,
    val selectedGamePackage: String? = null,
    val gameLaunched: Boolean = false
) {
    val completedStepsCount: Int
        get() = listOf(
            dndActive,
            recentAppsReviewed,
            animationScalesRecommended,
            batteryChecked,
            gameLaunched
        ).count { it }
}
