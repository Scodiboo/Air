package com.example.liteboost.data.wizard

import android.app.WallpaperManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.provider.Settings
import com.example.liteboost.core.di.IoDispatcher
import com.example.liteboost.core.model.AnimationScaleSnapshot
import com.example.liteboost.core.model.DataSaverState
import com.example.liteboost.core.model.LiteAppRecommendation
import com.example.liteboost.core.model.LiveWallpaperState
import com.example.liteboost.core.model.StepVerificationState
import com.example.liteboost.core.model.WizardLiveReadings
import com.example.liteboost.core.model.WizardStepId
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PerformanceWizardRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val connectivityManager: ConnectivityManager,
    private val wallpaperManager: WallpaperManager,
    private val packageManager: PackageManager,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {

    suspend fun readLiveState(): WizardLiveReadings = withContext(ioDispatcher) {
        readLiveStateSync()
    }

    fun readLiveStateSync(): WizardLiveReadings {
        return WizardLiveReadings(
            animations = readAnimationScales(),
            dataSaver = readDataSaverState(),
            liveWallpaper = readLiveWallpaperState(),
            liteRecommendations = readLiteRecommendations()
        )
    }

    fun readAnimationScales(): AnimationScaleSnapshot {
        val resolver = context.contentResolver
        val devEnabled = Settings.Global.getInt(
            resolver,
            Settings.Global.DEVELOPMENT_SETTINGS_ENABLED,
            0
        ) == 1
        val window = Settings.Global.getFloat(resolver, Settings.Global.WINDOW_ANIMATION_SCALE, 1.0f)
        val transition = Settings.Global.getFloat(resolver, Settings.Global.TRANSITION_ANIMATION_SCALE, 1.0f)
        val animator = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1.0f)
        return AnimationScaleSnapshot(
            devOptionsEnabled = devEnabled,
            windowScale = window,
            transitionScale = transition,
            animatorScale = animator
        )
    }

    fun readDataSaverState(): DataSaverState {
        return when (connectivityManager.restrictBackgroundStatus) {
            ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED -> DataSaverState.ENABLED
            ConnectivityManager.RESTRICT_BACKGROUND_STATUS_WHITELISTED -> DataSaverState.WHITELISTED
            ConnectivityManager.RESTRICT_BACKGROUND_STATUS_DISABLED -> DataSaverState.DISABLED
            else -> DataSaverState.UNAVAILABLE
        }
    }

    fun readLiveWallpaperState(): LiveWallpaperState {
        val info = runCatching { wallpaperManager.wallpaperInfo }.getOrNull()
        return if (info != null) {
            val label = runCatching { info.loadLabel(packageManager).toString() }
                .getOrDefault(info.serviceName ?: "Live Wallpaper")
            LiveWallpaperState(isLiveWallpaperActive = true, serviceName = label)
        } else {
            LiveWallpaperState(isLiveWallpaperActive = false, serviceName = null)
        }
    }

    fun readLiteRecommendations(): List<LiteAppRecommendation> {
        val matches = ArrayList<LiteAppRecommendation>()
        for (pair in CURATED_LITE_PAIRS) {
            val heavyInstalled = isPackageInstalled(pair.heavyPackage)
            if (!heavyInstalled) continue
            val liteInstalled = isPackageInstalled(pair.litePackage)
            matches += LiteAppRecommendation(
                heavyPackage = pair.heavyPackage,
                heavyAppName = pair.heavyAppName,
                litePackage = pair.litePackage,
                liteAppName = pair.liteAppName,
                liteInstalled = liteInstalled
            )
        }
        return matches
    }

    private fun isPackageInstalled(packageName: String): Boolean {
        return runCatching {
            packageManager.getPackageInfo(packageName, 0)
            true
        }.getOrDefault(false)
    }

    data class CuratedLitePair(
        val heavyPackage: String,
        val heavyAppName: String,
        val litePackage: String,
        val liteAppName: String
    )

    companion object {
        val CURATED_LITE_PAIRS = listOf(
            CuratedLitePair("com.facebook.katana", "Facebook", "com.facebook.lite", "Facebook Lite"),
            CuratedLitePair("com.facebook.orca", "Messenger", "com.facebook.mlite", "Messenger Lite"),
            CuratedLitePair("com.instagram.android", "Instagram", "com.instagram.lite", "Instagram Lite"),
            CuratedLitePair("com.zhiliaoapp.musically", "TikTok", "com.zhiliaoapp.musically.go", "TikTok Lite"),
            CuratedLitePair("com.spotify.music", "Spotify", "com.spotify.lite", "Spotify Lite"),
            CuratedLitePair("com.opera.browser", "Opera Browser", "com.opera.mini.native", "Opera Mini"),
            CuratedLitePair("com.google.android.googlequicksearchbox", "Google", "com.google.android.apps.searchlite", "Google Go")
        )

        fun evaluateStepChange(
            step: WizardStepId,
            before: WizardLiveReadings?,
            after: WizardLiveReadings
        ): StepVerificationState {
            return when (step) {
                WizardStepId.ANIMATION_SCALES -> {
                    if (before != null) {
                        val b = before.animations
                        val a = after.animations
                        val changed = a.windowScale < b.windowScale ||
                            a.transitionScale < b.transitionScale ||
                            a.animatorScale < b.animatorScale ||
                            (!b.devOptionsEnabled && a.devOptionsEnabled && a.allRecommended)
                        if (changed) StepVerificationState.CHANGED_VERIFIED
                        else StepVerificationState.NOT_CHANGED_YET
                    } else {
                        if (after.animations.allRecommended) StepVerificationState.ALREADY_RECOMMENDED
                        else StepVerificationState.NOT_EVALUATED
                    }
                }
                WizardStepId.DATA_SAVER -> {
                    val activeNow = after.dataSaver == DataSaverState.ENABLED ||
                        after.dataSaver == DataSaverState.WHITELISTED
                    if (before != null) {
                        val wasActive = before.dataSaver == DataSaverState.ENABLED ||
                            before.dataSaver == DataSaverState.WHITELISTED
                        if (!wasActive && activeNow) StepVerificationState.CHANGED_VERIFIED
                        else if (activeNow) StepVerificationState.ALREADY_RECOMMENDED
                        else StepVerificationState.NOT_CHANGED_YET
                    } else {
                        if (activeNow) StepVerificationState.ALREADY_RECOMMENDED
                        else StepVerificationState.NOT_EVALUATED
                    }
                }
                WizardStepId.LIVE_WALLPAPER -> {
                    val activeNow = after.liveWallpaper.isLiveWallpaperActive
                    if (before != null) {
                        if (before.liveWallpaper.isLiveWallpaperActive && !activeNow) {
                            StepVerificationState.CHANGED_VERIFIED
                        } else if (!activeNow) {
                            StepVerificationState.ALREADY_RECOMMENDED
                        } else {
                            StepVerificationState.NOT_CHANGED_YET
                        }
                    } else {
                        if (!activeNow) StepVerificationState.ALREADY_RECOMMENDED
                        else StepVerificationState.NOT_EVALUATED
                    }
                }
                WizardStepId.LITE_APPS -> {
                    if (before != null) {
                        val beforeInstalled = before.liteRecommendations.count { it.liteInstalled }
                        val afterInstalled = after.liteRecommendations.count { it.liteInstalled }
                        if (afterInstalled > beforeInstalled) StepVerificationState.CHANGED_VERIFIED
                        else StepVerificationState.NOT_CHANGED_YET
                    } else {
                        val recs = after.liteRecommendations
                        if (recs.isEmpty() || recs.all { it.liteInstalled }) {
                            StepVerificationState.ALREADY_RECOMMENDED
                        } else {
                            StepVerificationState.NOT_EVALUATED
                        }
                    }
                }
            }
        }
    }
}
