package com.example.liteboost.data.focus

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import com.example.liteboost.core.di.IoDispatcher
import com.example.liteboost.core.model.BackgroundAppInfo
import com.example.liteboost.core.model.FocusLaunchableApp
import com.example.liteboost.data.background.BackgroundHelperRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FocusModeRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val packageManager: PackageManager,
    private val backgroundHelperRepository: BackgroundHelperRepository,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {

    suspend fun loadRecentAppsFromModule4(): Pair<Boolean, List<BackgroundAppInfo>> {
        val summary = backgroundHelperRepository.loadBackgroundSummary()
        val sorted = if (summary.usageAccessGranted) {
            summary.apps
                .filter { it.lastForegroundMillis > 0L || it.foregroundMoveCount7d > 0 }
                .sortedByDescending { it.lastForegroundMillis }
                .take(12)
        } else {
            summary.apps
                .filter { !it.isSystemApp || it.mayRunInBackground }
                .sortedBy { it.appName.lowercase() }
                .take(10)
        }
        return summary.usageAccessGranted to sorted
    }

    suspend fun loadLaunchableApps(): List<FocusLaunchableApp> = withContext(ioDispatcher) {
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = runCatching {
            packageManager.queryIntentActivities(launcherIntent, PackageManager.MATCH_ALL)
        }.getOrDefault(emptyList())

        val seen = LinkedHashMap<String, FocusLaunchableApp>()
        for (ri in resolved) {
            val appInfo = ri.activityInfo?.applicationInfo ?: continue
            val pkg = appInfo.packageName ?: continue
            if (pkg == context.packageName || seen.containsKey(pkg)) continue
            val label = runCatching { appInfo.loadLabel(packageManager).toString() }
                .getOrDefault(pkg)
            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
                (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
            seen[pkg] = FocusLaunchableApp(
                packageName = pkg,
                appName = label,
                isSystemApp = isSystem
            )
        }
        seen.values.sortedWith(
            compareBy<FocusLaunchableApp> { it.isSystemApp }
                .thenBy { it.appName.lowercase() }
        )
    }

    fun resolveLaunchIntent(packageName: String): Intent? {
        val intent = runCatching { packageManager.getLaunchIntentForPackage(packageName) }.getOrNull()
        if (intent != null) return intent
        return runCatching {
            val queryIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(packageName)
            val resolved = packageManager.queryIntentActivities(queryIntent, 0)
            val ri = resolved.firstOrNull() ?: return null
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setClassName(ri.activityInfo.packageName, ri.activityInfo.name)
        }.getOrNull()
    }
}
