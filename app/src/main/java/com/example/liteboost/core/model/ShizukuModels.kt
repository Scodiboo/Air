package com.example.liteboost.core.model

import kotlinx.serialization.Serializable

enum class ShizukuAvailabilityState {
    NOT_INSTALLED,
    INSTALLED_NOT_RUNNING,
    RUNNING_NO_PERMISSION,
    READY
}

data class ShizukuCommandResult(
    val success: Boolean,
    val summary: String,
    val output: String = ""
)

@Serializable
data class ShizukuActionLogEntry(
    val id: String,
    val timestampMillis: Long,
    val actionLabel: String,
    val targetPackage: String? = null,
    val success: Boolean,
    val message: String
)

data class ShizukuManageableApp(
    val packageName: String,
    val appName: String,
    val isSystemApp: Boolean,
    val isEnabled: Boolean,
    val isProtected: Boolean,
    val protectionReason: String? = null
)

data class ShizukuTelemetryPair(
    val before: DeviceHealthSnapshot? = null,
    val after: DeviceHealthSnapshot? = null
)

data class ShizukuPersistedState(
    val advancedModeEnabled: Boolean = false,
    val disabledPackagesUndo: Set<String> = emptySet(),
    val actionHistory: List<ShizukuActionLogEntry> = emptyList()
)
