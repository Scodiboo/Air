package com.example.liteboost.data.apps

import android.app.usage.StorageStatsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Environment
import android.os.Process
import android.os.StatFs
import android.os.storage.StorageManager
import com.example.liteboost.core.di.IoDispatcher
import com.example.liteboost.core.model.AppInventoryResult
import com.example.liteboost.core.model.InstalledAppInfo
import com.example.liteboost.core.util.UsageAccessHelper
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppManagerRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val packageManager: PackageManager,
    private val storageStatsManager: StorageStatsManager,
    private val usageStatsManager: UsageStatsManager,
    private val usageAccessHelper: UsageAccessHelper,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {

    fun readStatFsAvailableBytes(): Long {
        val statFs = StatFs(Environment.getDataDirectory().path)
        return statFs.availableBytes.coerceAtLeast(0L)
    }

    fun isPackageInstalled(packageName: String): Boolean {
        return runCatching {
            packageManager.getPackageInfo(packageName, 0)
            true
        }.getOrDefault(false)
    }

    suspend fun loadInstalledApps(): AppInventoryResult = withContext(ioDispatcher) {
        val nowMillis = System.currentTimeMillis()
        val usageAccessGranted = usageAccessHelper.hasUsageAccess()

        val usageMap = if (usageAccessGranted) {
            val windowStart = nowMillis - USAGE_WINDOW_MILLIS
            runCatching {
                usageStatsManager.queryAndAggregateUsageStats(windowStart, nowMillis)
            }.getOrDefault(emptyMap())
        } else {
            emptyMap()
        }

        val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolved = packageManager.queryIntentActivities(
            launcherIntent,
            PackageManager.MATCH_DISABLED_COMPONENTS
        )

        val uniquePackages = linkedMapOf<String, ApplicationInfo>()
        for (resolveInfo in resolved) {
            val appInfo = resolveInfo.activityInfo?.applicationInfo ?: continue
            val pkg = appInfo.packageName ?: continue
            if (pkg == context.packageName) continue
            uniquePackages.putIfAbsent(pkg, appInfo)
        }

        val userHandle = Process.myUserHandle()
        val apps = ArrayList<InstalledAppInfo>(uniquePackages.size)

        for ((pkg, appInfo) in uniquePackages) {
            currentCoroutineContext().ensureActive()

            val label = runCatching {
                appInfo.loadLabel(packageManager).toString()
            }.getOrDefault(pkg)

            val versionName = runCatching {
                packageManager.getPackageInfo(pkg, 0).versionName ?: ""
            }.getOrDefault("")

            val isSystemApp = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
                (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0

            val (appBytes, dataBytes, cacheBytes, apkOnly) = readPackageSizes(
                pkg = pkg,
                appInfo = appInfo,
                usageAccessGranted = usageAccessGranted,
                userHandle = userHandle
            )

            val stats = usageMap[pkg]
            val lastUsedMillis = stats?.lastTimeUsed?.coerceAtLeast(0L) ?: 0L
            val foregroundMillis = stats?.totalTimeInForeground?.coerceAtLeast(0L) ?: 0L

            val (isUnused, suggestedAction) = AppManagerClassifier.evaluateSuggestion(
                isSystemApp = isSystemApp,
                isEnabled = appInfo.enabled,
                usageAccessGranted = usageAccessGranted,
                lastUsedMillis = lastUsedMillis,
                nowMillis = nowMillis
            )

            apps += InstalledAppInfo(
                packageName = pkg,
                appName = label,
                versionName = versionName,
                isSystemApp = isSystemApp,
                isEnabled = appInfo.enabled,
                appBytes = appBytes,
                dataBytes = dataBytes,
                cacheBytes = cacheBytes,
                totalSizeBytes = appBytes + dataBytes + cacheBytes,
                sizeIsApkOnly = apkOnly,
                lastUsedMillis = lastUsedMillis,
                totalForegroundMillis = foregroundMillis,
                isUnusedSuggestion = isUnused,
                suggestedAction = suggestedAction
            )
        }

        val totalMeasured = apps.sumOf { it.totalSizeBytes }
        val unusedList = apps.filter { it.isUnusedSuggestion }

        AppInventoryResult(
            apps = apps.sortedByDescending { it.totalSizeBytes },
            usageAccessGranted = usageAccessGranted,
            totalMeasuredBytes = totalMeasured,
            unusedSuggestionCount = unusedList.size,
            unusedReclaimableBytes = unusedList.sumOf { it.totalSizeBytes },
            scannedAtMillis = nowMillis
        )
    }

    private data class SizeQuad(
        val appBytes: Long,
        val dataBytes: Long,
        val cacheBytes: Long,
        val apkOnly: Boolean
    )

    private fun readPackageSizes(
        pkg: String,
        appInfo: ApplicationInfo,
        usageAccessGranted: Boolean,
        userHandle: android.os.UserHandle
    ): SizeQuad {
        if (usageAccessGranted) {
            val queried = runCatching {
                val stats = storageStatsManager.queryStatsForPackage(
                    StorageManager.UUID_DEFAULT,
                    pkg,
                    userHandle
                )
                SizeQuad(
                    appBytes = stats.appBytes.coerceAtLeast(0L),
                    dataBytes = stats.dataBytes.coerceAtLeast(0L),
                    cacheBytes = stats.cacheBytes.coerceAtLeast(0L),
                    apkOnly = false
                )
            }.getOrNull()
            if (queried != null) return queried
        }

        val apkSize = runCatching {
            val dir = appInfo.sourceDir
            if (dir.isNullOrBlank()) 0L else File(dir).length().coerceAtLeast(0L)
        }.getOrDefault(0L)

        return SizeQuad(
            appBytes = apkSize,
            dataBytes = 0L,
            cacheBytes = 0L,
            apkOnly = true
        )
    }

    companion object {
        private const val USAGE_WINDOW_MILLIS = 180L * 24L * 60L * 60L * 1000L // 180 days
    }
}
