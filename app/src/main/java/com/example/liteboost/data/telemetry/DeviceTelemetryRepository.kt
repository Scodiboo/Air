package com.example.liteboost.data.telemetry

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Debug
import android.os.Environment
import android.os.StatFs
import com.example.liteboost.core.di.IoDispatcher
import com.example.liteboost.core.model.AppFootprintMetrics
import com.example.liteboost.core.model.BatteryChargeState
import com.example.liteboost.core.model.BatteryMetrics
import com.example.liteboost.core.model.DeviceHealthSnapshot
import com.example.liteboost.core.model.HealthScoreBreakdown
import com.example.liteboost.core.model.RamMetrics
import com.example.liteboost.core.model.StorageMetrics
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

interface DeviceTelemetryRepository {
    suspend fun captureSnapshot(): DeviceHealthSnapshot
}

@Singleton
class AndroidDeviceTelemetryRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val activityManager: ActivityManager,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher
) : DeviceTelemetryRepository {

    override suspend fun captureSnapshot(): DeviceHealthSnapshot = withContext(ioDispatcher) {
        val ram = readRamMetrics()
        val storage = readStorageMetrics()
        val battery = readBatteryMetrics()
        val score = HealthScoreCalculator.compute(ram = ram, storage = storage, battery = battery)
        val footprint = readOwnFootprint()

        DeviceHealthSnapshot(
            scannedAtMillis = System.currentTimeMillis(),
            ram = ram,
            storage = storage,
            battery = battery,
            score = score,
            appFootprint = footprint
        )
    }

    private fun readRamMetrics(): RamMetrics {
        val info = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(info)
        return RamMetrics(
            totalBytes = info.totalMem.coerceAtLeast(0L),
            availableBytes = info.availMem.coerceAtLeast(0L),
            lowMemoryThresholdBytes = info.threshold.coerceAtLeast(0L),
            isLowMemoryState = info.lowMemory,
            isLowRamDevice = activityManager.isLowRamDevice || info.totalMem <= 3_400_000_000L
        )
    }

    private fun readStorageMetrics(): StorageMetrics {
        val dataDir = Environment.getDataDirectory()
        val statFs = StatFs(dataDir.path)
        return StorageMetrics(
            totalBytes = statFs.totalBytes.coerceAtLeast(0L),
            availableBytes = statFs.availableBytes.coerceAtLeast(0L),
            freeBytes = statFs.freeBytes.coerceAtLeast(0L)
        )
    }

    private fun readBatteryMetrics(): BatteryMetrics {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100)?.takeIf { it > 0 } ?: 100
        val percent = if (level >= 0) ((level * 100f) / scale).roundToInt().coerceIn(0, 100) else 0

        val tempTenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val tempCelsius = tempTenths / 10f
        val voltageMv = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0

        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
            ?: BatteryManager.BATTERY_STATUS_UNKNOWN
        val chargeState = when (status) {
            BatteryManager.BATTERY_STATUS_CHARGING -> BatteryChargeState.CHARGING
            BatteryManager.BATTERY_STATUS_DISCHARGING -> BatteryChargeState.DISCHARGING
            BatteryManager.BATTERY_STATUS_FULL -> BatteryChargeState.FULL
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> BatteryChargeState.NOT_CHARGING
            else -> BatteryChargeState.UNKNOWN
        }

        val plugged = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val pluggedSource = when (plugged) {
            BatteryManager.BATTERY_PLUGGED_AC -> "AC Adapter"
            BatteryManager.BATTERY_PLUGGED_USB -> "USB"
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
            else -> "Battery"
        }

        val health = intent?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)
            ?: BatteryManager.BATTERY_HEALTH_UNKNOWN
        val healthLabel = when (health) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Dead"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over Voltage"
            BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
            else -> "Unknown"
        }

        return BatteryMetrics(
            levelPercent = percent,
            temperatureCelsius = tempCelsius,
            voltageMillivolts = voltageMv,
            chargeState = chargeState,
            pluggedSource = pluggedSource,
            healthLabel = healthLabel
        )
    }

    private fun readOwnFootprint(): AppFootprintMetrics {
        val runtime = Runtime.getRuntime()
        val dalvikUsed = (runtime.totalMemory() - runtime.freeMemory()).coerceAtLeast(0L)
        val nativeAllocated = Debug.getNativeHeapAllocatedSize().coerceAtLeast(0L)
        return AppFootprintMetrics(
            dalvikUsedBytes = dalvikUsed,
            nativeHeapAllocatedBytes = nativeAllocated
        )
    }
}

object HealthScoreCalculator {

    fun compute(
        ram: RamMetrics,
        storage: StorageMetrics,
        battery: BatteryMetrics
    ): HealthScoreBreakdown {
        // Storage headroom (max 45 pts): eMMC flash degrades sharply below 15% free
        val freeStoragePct = storage.freePercent
        val storageScore = when {
            freeStoragePct >= 25 -> 45
            freeStoragePct >= 15 -> 36
            freeStoragePct >= 10 -> 24
            freeStoragePct >= 5 -> 12
            else -> 4
        }

        // RAM headroom (max 35 pts): based on actual availMem relative to threshold & totalMem
        val availPct = (ram.availableFraction * 100f).roundToInt()
        val ramScore = when {
            ram.isLowMemoryState -> 6
            availPct >= 35 -> 35
            availPct >= 22 -> 28
            availPct >= 14 -> 20
            else -> 12
        }

        // Battery thermal & charge state (max 20 pts)
        val thermalPoints = when {
            battery.temperatureCelsius <= 0f -> 12 // Emulator/missing thermistor fallback
            battery.temperatureCelsius < 37.0f -> 14
            battery.temperatureCelsius < 41.5f -> 9
            else -> 3
        }
        val levelPoints = when {
            battery.levelPercent >= 30 || battery.chargeState == BatteryChargeState.CHARGING -> 6
            battery.levelPercent >= 15 -> 4
            else -> 1
        }
        val batteryScore = (thermalPoints + levelPoints).coerceIn(0, 20)

        return HealthScoreBreakdown(
            storageScore = storageScore,
            ramScore = ramScore,
            batteryScore = batteryScore
        )
    }
}
