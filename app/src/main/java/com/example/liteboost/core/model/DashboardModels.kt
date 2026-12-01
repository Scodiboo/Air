package com.example.liteboost.core.model

data class RamMetrics(
    val totalBytes: Long,
    val availableBytes: Long,
    val lowMemoryThresholdBytes: Long,
    val isLowMemoryState: Boolean,
    val isLowRamDevice: Boolean
) {
    val usedBytes: Long get() = (totalBytes - availableBytes).coerceAtLeast(0L)
    val usedFraction: Float
        get() = if (totalBytes > 0L) (usedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
    val availableFraction: Float
        get() = (1f - usedFraction).coerceIn(0f, 1f)
}

data class StorageMetrics(
    val totalBytes: Long,
    val availableBytes: Long,
    val freeBytes: Long
) {
    val usedBytes: Long get() = (totalBytes - availableBytes).coerceAtLeast(0L)
    val usedFraction: Float
        get() = if (totalBytes > 0L) (usedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
    val freePercent: Int
        get() = if (totalBytes > 0L) ((availableBytes * 100L) / totalBytes).toInt().coerceIn(0, 100) else 0
}

enum class BatteryChargeState {
    CHARGING,
    DISCHARGING,
    FULL,
    NOT_CHARGING,
    UNKNOWN
}

enum class BatteryThermalStatus {
    COOL,
    NORMAL,
    WARM,
    HOT
}

data class BatteryMetrics(
    val levelPercent: Int,
    val temperatureCelsius: Float,
    val voltageMillivolts: Int,
    val chargeState: BatteryChargeState,
    val pluggedSource: String,
    val healthLabel: String
) {
    val thermalStatus: BatteryThermalStatus
        get() = when {
            temperatureCelsius >= 42.0f -> BatteryThermalStatus.HOT
            temperatureCelsius >= 37.0f -> BatteryThermalStatus.WARM
            temperatureCelsius <= 18.0f -> BatteryThermalStatus.COOL
            else -> BatteryThermalStatus.NORMAL
        }
}

data class HealthScoreBreakdown(
    val storageScore: Int,
    val storageMax: Int = 45,
    val ramScore: Int,
    val ramMax: Int = 35,
    val batteryScore: Int,
    val batteryMax: Int = 20
) {
    val totalScore: Int
        get() = (storageScore + ramScore + batteryScore).coerceIn(0, 100)

    val gradeLabel: String
        get() = when {
            totalScore >= 85 -> "Healthy"
            totalScore >= 65 -> "Fair"
            totalScore >= 45 -> "Needs Attention"
            else -> "Constrained"
        }
}

data class AppFootprintMetrics(
    val dalvikUsedBytes: Long,
    val nativeHeapAllocatedBytes: Long
) {
    val totalMeasuredBytes: Long get() = dalvikUsedBytes + nativeHeapAllocatedBytes
}

data class DeviceHealthSnapshot(
    val scannedAtMillis: Long,
    val ram: RamMetrics,
    val storage: StorageMetrics,
    val battery: BatteryMetrics,
    val score: HealthScoreBreakdown,
    val appFootprint: AppFootprintMetrics
)

data class ScanBaseline(
    val savedAtMillis: Long,
    val score: Int,
    val availableStorageBytes: Long,
    val availableRamBytes: Long
)

data class TelemetryDelta(
    val scoreDelta: Int,
    val storageFreeDeltaBytes: Long,
    val ramAvailableDeltaBytes: Long
)
