package com.example.liteboost.data.shizuku

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import com.example.liteboost.core.di.IoDispatcher
import com.example.liteboost.core.model.DeviceHealthSnapshot
import com.example.liteboost.core.model.ShizukuActionLogEntry
import com.example.liteboost.core.model.ShizukuAvailabilityState
import com.example.liteboost.core.model.ShizukuCommandResult
import com.example.liteboost.core.model.ShizukuManageableApp
import com.example.liteboost.core.model.ShizukuPersistedState
import com.example.liteboost.data.telemetry.DeviceTelemetryRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ShizukuRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val packageManager: PackageManager,
    private val gateway: ShizukuGateway,
    private val preferences: ShizukuPreferencesRepository,
    private val telemetryRepository: DeviceTelemetryRepository,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {
    val availabilityFlow: StateFlow<ShizukuAvailabilityState> = gateway.stateFlow
    val persistedStateFlow: Flow<ShizukuPersistedState> = preferences.stateFlow

    fun refreshAvailability(): ShizukuAvailabilityState = gateway.refreshAvailability()

    fun requestPermission() = gateway.requestPermission()

    fun unbindService() = gateway.unbind()

    suspend fun setAdvancedModeEnabled(enabled: Boolean) {
        preferences.setAdvancedModeEnabled(enabled)
        if (!enabled) {
            gateway.unbind()
        }
    }

    suspend fun captureTelemetrySnapshot(): DeviceHealthSnapshot = telemetryRepository.captureSnapshot()

    suspend fun setAnimationScales(
        windowScale: Float,
        transitionScale: Float,
        animatorScale: Float
    ): ShizukuCommandResult {
        val result = gateway.setAnimationScales(windowScale, transitionScale, animatorScale)
        preferences.appendLog(
            ShizukuActionLogEntry(
                id = UUID.randomUUID().toString(),
                timestampMillis = System.currentTimeMillis(),
                actionLabel = "Set Animation Scales (${windowScale}x)",
                targetPackage = null,
                success = result.success,
                message = result.summary
            )
        )
        return result
    }

    suspend fun setPackageEnabled(
        packageName: String,
        enabled: Boolean
    ): ShizukuCommandResult {
        if (!enabled) {
            val dynamicProtected = ShizukuDenylist.resolveDynamicProtectedPackages(context)
            val protectionReason = ShizukuDenylist.checkProtection(packageName, dynamicProtected)
            if (protectionReason != null) {
                val blocked = ShizukuCommandResult(
                    success = false,
                    summary = "Blocked by LiteBoost safety denylist: $protectionReason ($packageName)"
                )
                preferences.appendLog(
                    ShizukuActionLogEntry(
                        id = UUID.randomUUID().toString(),
                        timestampMillis = System.currentTimeMillis(),
                        actionLabel = "Disable Package (Blocked)",
                        targetPackage = packageName,
                        success = false,
                        message = blocked.summary
                    )
                )
                return blocked
            }
        }

        val result = gateway.setPackageEnabled(packageName, enabled)
        if (result.success) {
            if (enabled) {
                preferences.removeDisabledPackage(packageName)
            } else {
                preferences.addDisabledPackage(packageName)
            }
        }
        preferences.appendLog(
            ShizukuActionLogEntry(
                id = UUID.randomUUID().toString(),
                timestampMillis = System.currentTimeMillis(),
                actionLabel = if (enabled) "Enable Package" else "Disable Package",
                targetPackage = packageName,
                success = result.success,
                message = result.summary
            )
        )
        return result
    }

    suspend fun reenableAllFromUndoList(): ShizukuCommandResult {
        val undoSet = preferences.stateFlow.first().disabledPackagesUndo.toList()
        if (undoSet.isEmpty()) {
            return ShizukuCommandResult(true, "Undo list is already empty.")
        }
        var succeeded = 0
        var failed = 0
        for (pkg in undoSet) {
            val res = setPackageEnabled(pkg, enabled = true)
            if (res.success) succeeded++ else failed++
        }
        return ShizukuCommandResult(
            success = failed == 0,
            summary = "Re-enabled $succeeded of ${undoSet.size} packages" +
                if (failed > 0) " ($failed failed — check Action Log)." else "."
        )
    }

    suspend fun clearAppCache(packageName: String): ShizukuCommandResult {
        val dynamicProtected = ShizukuDenylist.resolveDynamicProtectedPackages(context)
        val protectionReason = ShizukuDenylist.checkProtection(packageName, dynamicProtected)
        if (protectionReason != null) {
            return ShizukuCommandResult(
                success = false,
                summary = "Blocked by safety denylist: $protectionReason ($packageName)"
            )
        }
        val result = gateway.clearAppCache(packageName)
        preferences.appendLog(
            ShizukuActionLogEntry(
                id = UUID.randomUUID().toString(),
                timestampMillis = System.currentTimeMillis(),
                actionLabel = "Clear Cache",
                targetPackage = packageName,
                success = result.success,
                message = result.summary
            )
        )
        return result
    }

    suspend fun loadManageableApps(): List<ShizukuManageableApp> = withContext(ioDispatcher) {
        val dynamicProtected = ShizukuDenylist.resolveDynamicProtectedPackages(context)
        val undoPackages = preferences.stateFlow.first().disabledPackagesUndo

        val visibleApps = LinkedHashMap<String, ApplicationInfo>()

        // Launcher-visible apps (compliant with Android 11+ <queries> without QUERY_ALL_PACKAGES)
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolveInfos = runCatching {
            packageManager.queryIntentActivities(
                launcherIntent,
                PackageManager.MATCH_DISABLED_COMPONENTS
            )
        }.getOrDefault(emptyList())
        for (ri in resolveInfos) {
            val appInfo = ri.activityInfo?.applicationInfo ?: continue
            visibleApps[appInfo.packageName] = appInfo
        }

        // Also include anything in our Undo List so disabled apps always stay visible to re-enable
        for (pkg in undoPackages) {
            if (!visibleApps.containsKey(pkg)) {
                runCatching {
                    packageManager.getApplicationInfo(pkg, PackageManager.MATCH_DISABLED_COMPONENTS)
                }.getOrNull()?.let { visibleApps[pkg] = it }
            }
        }

        visibleApps.values.map { info ->
            val pkg = info.packageName
            val label = runCatching { packageManager.getApplicationLabel(info).toString() }
                .getOrDefault(pkg)
            val isSystem = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            val protectionReason = ShizukuDenylist.checkProtection(pkg, dynamicProtected)
            ShizukuManageableApp(
                packageName = pkg,
                appName = label,
                isSystemApp = isSystem,
                isEnabled = info.enabled,
                isProtected = protectionReason != null,
                protectionReason = protectionReason
            )
        }.sortedWith(
            compareBy<ShizukuManageableApp> { it.isEnabled }
                .thenBy { it.isProtected }
                .thenBy { it.appName.lowercase() }
        )
    }

    suspend fun clearHistoryLog() {
        preferences.clearLog()
    }
}
