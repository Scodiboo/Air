package com.example.liteboost.data.background

import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import com.example.liteboost.core.di.IoDispatcher
import com.example.liteboost.core.model.BackgroundAppInfo
import com.example.liteboost.core.model.BackgroundHelperResult
import com.example.liteboost.core.util.UsageAccessHelper
import com.example.liteboost.data.telemetry.DeviceTelemetryRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BackgroundHelperRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val packageManager: PackageManager,
    private val usageStatsManager: UsageStatsManager,
    private val usageAccessHelper: UsageAccessHelper,
    private val eventAggregator: UsageEventAggregator,
    private val telemetryRepository: DeviceTelemetryRepository,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {

    suspend fun loadBackgroundSummary(): BackgroundHelperResult = withContext(ioDispatcher) {
        val nowMillis = System.currentTimeMillis()
        val usageAccessGranted = usageAccessHelper.hasUsageAccess()
        val telemetry = telemetryRepository.captureSnapshot()

        val aggregatedEvents = if (usageAccessGranted) {
            val windowStart = nowMillis - SEVEN_DAYS_MILLIS
            runCatching {
                val events = usageStatsManager.queryEvents(windowStart, nowMillis)
                if (events != null) eventAggregator.aggregate(events) else emptyMap()
            }.getOrDefault(emptyMap())
        } else {
            emptyMap()
        }

        val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolved = packageManager.queryIntentActivities(launcherIntent, PackageManager.MATCH_ALL)

        val uniqueApps = linkedMapOf<String, ApplicationInfo>()
        for (info in resolved) {
            val appInfo = info.activityInfo?.applicationInfo ?: continue
            val pkg = appInfo.packageName ?: continue
            if (pkg == context.packageName) continue
            uniqueApps.putIfAbsent(pkg, appInfo)
        }

        val items = ArrayList<BackgroundAppInfo>(uniqueApps.size)
        for ((pkg, appInfo) in uniqueApps) {
            currentCoroutineContext().ensureActive()

            val label = runCatching {
                appInfo.loadLabel(packageManager).toString()
            }.getOrDefault(pkg)

            val isSystemApp = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
                (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0

            val (serviceCount, receiverCount) = readDeclaredBackgroundComponents(pkg)
            val mayRunInBg = BackgroundHelperClassifier.mayRunInBackground(serviceCount, receiverCount)

            val freq = aggregatedEvents[pkg]
            val moveCount = freq?.foregroundMoveCount ?: 0
            val fgMillis = freq?.totalForegroundMillis ?: 0L
            val lastFg = freq?.lastForegroundMillis ?: 0L

            val frequentReview = BackgroundHelperClassifier.isFrequentBriefReview(
                usageAccessGranted = usageAccessGranted,
                foregroundMoveCount7d = moveCount,
                totalForegroundMillis7d = fgMillis,
                mayRunInBackground = mayRunInBg
            )

            items += BackgroundAppInfo(
                packageName = pkg,
                appName = label,
                isSystemApp = isSystemApp,
                foregroundMoveCount7d = moveCount,
                totalForegroundMillis7d = fgMillis,
                lastForegroundMillis = lastFg,
                declaredServiceCount = serviceCount,
                declaredReceiverCount = receiverCount,
                mayRunInBackground = mayRunInBg,
                isFrequentBriefReview = frequentReview
            )
        }

        BackgroundHelperResult(
            apps = items,
            batteryContext = telemetry.battery,
            usageAccessGranted = usageAccessGranted,
            mayRunInBackgroundCount = items.count { it.mayRunInBackground },
            frequentReviewCount = items.count { it.isFrequentBriefReview },
            scannedAtMillis = nowMillis
        )
    }

    private fun readDeclaredBackgroundComponents(packageName: String): Pair<Int, Int> {
        return runCatching {
            @Suppress("DEPRECATION")
            val flags = PackageManager.GET_SERVICES or PackageManager.GET_RECEIVERS
            val pkgInfo = packageManager.getPackageInfo(packageName, flags)
            val services = pkgInfo.services?.size ?: 0
            val receivers = pkgInfo.receivers?.size ?: 0
            services to receivers
        }.getOrDefault(0 to 0)
    }

    companion object {
        private const val SEVEN_DAYS_MILLIS = 7L * 24L * 60L * 60L * 1000L
    }
}
