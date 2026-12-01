package com.example.liteboost.data.maintenance

import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequest
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.liteboost.core.model.MaintenanceDayOfWeek
import java.util.Calendar
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MaintenanceScheduler @Inject constructor(
    private val workManager: WorkManager
) {

    fun scheduleWeekly(
        dayOfWeek: MaintenanceDayOfWeek,
        requireCharging: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        val request = buildPeriodicRequest(
            dayOfWeek = dayOfWeek,
            requireCharging = requireCharging,
            nowMillis = nowMillis
        )
        workManager.enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun cancelWeekly() {
        workManager.cancelUniqueWork(UNIQUE_WORK_NAME)
    }

    companion object {
        const val UNIQUE_WORK_NAME = "liteboost_weekly_maintenance"

        fun buildPeriodicRequest(
            dayOfWeek: MaintenanceDayOfWeek,
            requireCharging: Boolean,
            nowMillis: Long = System.currentTimeMillis()
        ): PeriodicWorkRequest {
            val constraints = Constraints.Builder()
                .setRequiresBatteryNotLow(true)
                .setRequiresDeviceIdle(true)
                .setRequiresCharging(requireCharging)
                .build()

            val initialDelayMillis = computeInitialDelayMillis(dayOfWeek, nowMillis)

            return PeriodicWorkRequestBuilder<WeeklyMaintenanceWorker>(7, TimeUnit.DAYS)
                .setConstraints(constraints)
                .setInitialDelay(initialDelayMillis, TimeUnit.MILLISECONDS)
                .addTag(UNIQUE_WORK_NAME)
                .build()
        }

        fun computeInitialDelayMillis(
            targetDay: MaintenanceDayOfWeek,
            nowMillis: Long = System.currentTimeMillis()
        ): Long {
            val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
            val nextCal = (nowCal.clone() as Calendar).apply {
                set(Calendar.HOUR_OF_DAY, 10)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val currentDow = nowCal.get(Calendar.DAY_OF_WEEK)
            var daysUntil = (targetDay.calendarDay - currentDow + 7) % 7
            if (daysUntil == 0 && nextCal.timeInMillis <= nowMillis) {
                daysUntil = 7
            }
            nextCal.add(Calendar.DAY_OF_YEAR, daysUntil)
            return (nextCal.timeInMillis - nowMillis).coerceAtLeast(0L)
        }
    }
}
