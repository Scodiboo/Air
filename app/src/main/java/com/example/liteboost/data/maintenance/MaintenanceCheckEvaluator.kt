package com.example.liteboost.data.maintenance

import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Environment
import android.os.StatFs
import com.example.liteboost.core.di.IoDispatcher
import com.example.liteboost.core.model.MaintenanceCheckReport
import com.example.liteboost.core.model.MaintenanceDeepLinkTarget
import com.example.liteboost.core.util.UsageAccessHelper
import com.example.liteboost.data.apps.AppManagerClassifier
import com.example.liteboost.data.preferences.MaintenancePreferencesRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MaintenanceCheckEvaluator @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val packageManager: PackageManager,
    private val usageStatsManager: UsageStatsManager,
    private val usageAccessHelper: UsageAccessHelper,
    private val preferencesRepository: MaintenancePreferencesRepository,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {

    suspend fun runLightweightCheck(): MaintenanceCheckReport = withContext(ioDispatcher) {
        val now = System.currentTimeMillis()
        val freePercent = readFreeStoragePercent()
        val cached = preferencesRepository.cachedScanCountsFlow.first()
        val unused30d = if (usageAccessHelper.hasUsageAccess()) {
            countUnused30dLaunchableApps(now)
        } else {
            null
        }

        val report = evaluateThresholds(
            checkedAtMillis = now,
            freeStoragePercent = freePercent,
            cachedOldApksCount = cached.oldApksCount,
            cachedLargeFilesCount = cached.largeFilesCount,
            unused30dAppsCount = unused30d
        )

        preferencesRepository.recordLastRun(
            timestampMillis = report.checkedAtMillis,
            summary = report.summaryText,
            triggeredAlert = report.shouldNotify
        )

        report
    }

    private fun readFreeStoragePercent(): Int {
        return runCatching {
            val statFs = StatFs(Environment.getDataDirectory().path)
            val total = statFs.totalBytes
            val avail = statFs.availableBytes
            if (total > 0L) ((avail * 100L) / total).toInt().coerceIn(0, 100) else 0
        }.getOrDefault(0)
    }

    private fun countUnused30dLaunchableApps(nowMillis: Long): Int {
        val windowStart = nowMillis - THIRTY_DAYS_MILLIS
        val usageMap = runCatching {
            usageStatsManager.queryAndAggregateUsageStats(windowStart, nowMillis)
        }.getOrDefault(emptyMap())

        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = runCatching {
            packageManager.queryIntentActivities(launcherIntent, PackageManager.MATCH_DISABLED_COMPONENTS)
        }.getOrDefault(emptyList())

        val seenPackages = HashSet<String>()
        var unusedCount = 0
        for (ri in resolved) {
            val appInfo = ri.activityInfo?.applicationInfo ?: continue
            val pkg = appInfo.packageName ?: continue
            if (pkg == context.packageName || !seenPackages.add(pkg)) continue
            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
                (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
            val lastUsed = usageMap[pkg]?.lastTimeUsed ?: 0L
            val (isUnused, _) = AppManagerClassifier.evaluateSuggestion(
                isSystemApp = isSystem,
                isEnabled = appInfo.enabled,
                usageAccessGranted = true,
                lastUsedMillis = lastUsed,
                nowMillis = nowMillis
            )
            if (isUnused) unusedCount++
        }
        return unusedCount
    }

    companion object {
        const val LOW_STORAGE_PERCENT_THRESHOLD = 15
        const val OLD_APK_ALERT_THRESHOLD = 3
        const val LARGE_FILE_ALERT_THRESHOLD = 5
        const val UNUSED_APPS_ALERT_THRESHOLD = 5
        private const val THIRTY_DAYS_MILLIS = 30L * 24L * 60L * 60L * 1000L

        fun evaluateThresholds(
            checkedAtMillis: Long,
            freeStoragePercent: Int,
            cachedOldApksCount: Int,
            cachedLargeFilesCount: Int,
            unused30dAppsCount: Int?
        ): MaintenanceCheckReport {
            val lowStorage = freeStoragePercent < LOW_STORAGE_PERCENT_THRESHOLD
            val clutterAlert = cachedOldApksCount >= OLD_APK_ALERT_THRESHOLD ||
                cachedLargeFilesCount >= LARGE_FILE_ALERT_THRESHOLD
            val unusedAlert = (unused30dAppsCount ?: 0) >= UNUSED_APPS_ALERT_THRESHOLD

            val reasons = ArrayList<String>(3)
            if (lowStorage) {
                reasons += "Internal storage free space is $freeStoragePercent% (under $LOW_STORAGE_PERCENT_THRESHOLD%)"
            }
            if (clutterAlert) {
                reasons += "Last scan cached $cachedOldApksCount old APK(s) and $cachedLargeFilesCount large file(s)"
            }
            if (unusedAlert) {
                reasons += "$unused30dAppsCount apps unused for 30+ days"
            }

            val shouldNotify = reasons.isNotEmpty()
            val target = when {
                lowStorage || clutterAlert -> MaintenanceDeepLinkTarget.CLEANER
                unusedAlert -> MaintenanceDeepLinkTarget.APPS
                else -> MaintenanceDeepLinkTarget.DASHBOARD
            }

            val notificationTitle = when {
                lowStorage -> "Low storage space ($freeStoragePercent% free)"
                clutterAlert -> "Storage items ready to review"
                unusedAlert -> "$unused30dAppsCount apps unused for 30+ days"
                else -> null
            }

            val notificationBody = if (shouldNotify) {
                reasons.joinToString(". ") + ". Tap to review in LiteBoost."
            } else {
                null
            }

            val unusedSummary = unused30dAppsCount?.toString() ?: "n/a (Usage Access off)"
            val summaryText = buildString {
                append("Free storage: $freeStoragePercent%")
                append(" • Cached old APKs: $cachedOldApksCount")
                append(" • Cached large files: $cachedLargeFilesCount")
                append(" • Unused 30d+ apps: $unusedSummary")
                if (shouldNotify) {
                    append(" • Threshold crossed")
                } else {
                    append(" • No thresholds crossed")
                }
            }

            return MaintenanceCheckReport(
                checkedAtMillis = checkedAtMillis,
                freeStoragePercent = freeStoragePercent,
                cachedOldApksCount = cachedOldApksCount,
                cachedLargeFilesCount = cachedLargeFilesCount,
                unused30dAppsCount = unused30dAppsCount,
                shouldNotify = shouldNotify,
                notificationTitle = notificationTitle,
                notificationBody = notificationBody,
                deepLinkTarget = target,
                summaryText = summaryText
            )
        }
    }
}
