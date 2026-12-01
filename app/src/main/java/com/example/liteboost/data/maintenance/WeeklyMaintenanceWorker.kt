package com.example.liteboost.data.maintenance

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class WeeklyMaintenanceWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val evaluator: MaintenanceCheckEvaluator,
    private val notificationHelper: MaintenanceNotificationHelper
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            val report = evaluator.runLightweightCheck()
            notificationHelper.notifyIfThresholdCrossed(report)
            Result.success()
        } catch (_: Throwable) {
            Result.retry()
        }
    }
}
