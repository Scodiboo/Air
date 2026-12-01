package com.example

import com.example.liteboost.core.model.BatteryChargeState
import com.example.liteboost.core.model.BatteryMetrics
import com.example.liteboost.core.model.RamMetrics
import com.example.liteboost.core.model.StorageMetrics
import com.example.liteboost.core.util.ByteFormatter
import com.example.liteboost.data.telemetry.HealthScoreCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardTelemetryTest {

    @Test
    fun `healthy device yields high score`() {
        val ram = RamMetrics(
            totalBytes = 2_000_000_000L,
            availableBytes = 900_000_000L,
            lowMemoryThresholdBytes = 200_000_000L,
            isLowMemoryState = false,
            isLowRamDevice = true
        )
        val storage = StorageMetrics(
            totalBytes = 32_000_000_000L,
            availableBytes = 10_000_000_000L,
            freeBytes = 11_000_000_000L
        )
        val battery = BatteryMetrics(
            levelPercent = 82,
            temperatureCelsius = 31.5f,
            voltageMillivolts = 4120,
            chargeState = BatteryChargeState.DISCHARGING,
            pluggedSource = "Battery",
            healthLabel = "Good"
        )

        val breakdown = HealthScoreCalculator.compute(ram, storage, battery)
        assertEquals(100, breakdown.totalScore)
        assertEquals("Healthy", breakdown.gradeLabel)
    }

    @Test
    fun `low memory and tight storage lowers score deterministically`() {
        val ram = RamMetrics(
            totalBytes = 1_500_000_000L,
            availableBytes = 120_000_000L,
            lowMemoryThresholdBytes = 150_000_000L,
            isLowMemoryState = true,
            isLowRamDevice = true
        )
        val storage = StorageMetrics(
            totalBytes = 16_000_000_000L,
            availableBytes = 600_000_000L, // ~3.7% free
            freeBytes = 700_000_000L
        )
        val battery = BatteryMetrics(
            levelPercent = 12,
            temperatureCelsius = 43.0f,
            voltageMillivolts = 3650,
            chargeState = BatteryChargeState.DISCHARGING,
            pluggedSource = "Battery",
            healthLabel = "Overheat"
        )

        val breakdown = HealthScoreCalculator.compute(ram, storage, battery)
        assertTrue(breakdown.totalScore < 20)
        assertEquals("Constrained", breakdown.gradeLabel)
    }

    @Test
    fun `byte formatter formats positive and negative deltas cleanly`() {
        assertEquals("1.00 GB", ByteFormatter.formatBytes(1_073_741_824L))
        assertEquals("+512 KB", ByteFormatter.formatSignedDeltaBytes(524_288L))
        assertEquals("-2.0 MB", ByteFormatter.formatSignedDeltaBytes(-2_097_152L))
    }
}
