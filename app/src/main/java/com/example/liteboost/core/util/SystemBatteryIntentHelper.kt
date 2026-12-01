package com.example.liteboost.core.util

import android.app.WallpaperManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import com.example.liteboost.core.model.ResolvedSystemIntent
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SystemBatteryIntentHelper @Inject constructor(
    private val packageManager: PackageManager
) {

    fun resolveAppDetailsIntent(packageName: String): ResolvedSystemIntent {
        return resolveFirstAvailable(
            candidates = listOf(
                IntentCandidate(
                    intent = Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:$packageName")
                    ),
                    isFallback = false
                ),
                IntentCandidate(
                    intent = Intent(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS),
                    isFallback = true,
                    fallbackNote = "Opened All Apps settings (direct App Info screen unavailable on this ROM)."
                ),
                IntentCandidate(
                    intent = Intent(Settings.ACTION_SETTINGS),
                    isFallback = true,
                    fallbackNote = "Opened System Settings (App Info screen unavailable on this ROM)."
                )
            ),
            unavailableReason = "This device ROM does not expose an App Info or Settings screen."
        )
    }

    fun resolveBatteryOptimizationSettingsIntent(): ResolvedSystemIntent {
        return resolveFirstAvailable(
            candidates = listOf(
                IntentCandidate(
                    intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
                    isFallback = false
                ),
                IntentCandidate(
                    intent = Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS),
                    isFallback = true,
                    fallbackNote = "Opened Battery Saver settings (per-app optimization list unavailable on this ROM)."
                ),
                IntentCandidate(
                    intent = Intent(Settings.ACTION_SETTINGS),
                    isFallback = true,
                    fallbackNote = "Opened System Settings (direct Battery Optimization screen unavailable on this ROM)."
                )
            ),
            unavailableReason = "Battery optimization settings are not available on this device ROM."
        )
    }

    fun resolveBatteryUsageSummaryIntent(): ResolvedSystemIntent {
        return resolveFirstAvailable(
            candidates = listOf(
                IntentCandidate(
                    intent = Intent(Intent.ACTION_POWER_USAGE_SUMMARY),
                    isFallback = false
                ),
                IntentCandidate(
                    intent = Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS),
                    isFallback = true,
                    fallbackNote = "Opened Battery Saver settings (system Battery Usage summary unavailable on this ROM)."
                ),
                IntentCandidate(
                    intent = Intent(Settings.ACTION_SETTINGS),
                    isFallback = true,
                    fallbackNote = "Opened System Settings (system Battery Usage summary unavailable on this ROM)."
                )
            ),
            unavailableReason = "System battery usage screen is not available on this device ROM."
        )
    }

    fun resolveDeveloperOptionsIntent(devOptionsEnabled: Boolean): ResolvedSystemIntent {
        val primary = if (devOptionsEnabled) {
            IntentCandidate(
                intent = Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS),
                isFallback = false
            )
        } else {
            IntentCandidate(
                intent = Intent(Settings.ACTION_DEVICE_INFO_SETTINGS),
                isFallback = false
            )
        }
        return resolveFirstAvailable(
            candidates = listOf(
                primary,
                IntentCandidate(
                    intent = Intent(Settings.ACTION_DEVICE_INFO_SETTINGS),
                    isFallback = true,
                    fallbackNote = "Opened About Phone settings (Developer options screen unavailable)."
                ),
                IntentCandidate(
                    intent = Intent(Settings.ACTION_SETTINGS),
                    isFallback = true,
                    fallbackNote = "Opened System Settings (direct Developer options unavailable on this ROM)."
                )
            ),
            unavailableReason = "Settings screen is not available on this device."
        )
    }

    fun resolveDataSaverIntent(packageName: String): ResolvedSystemIntent {
        return resolveFirstAvailable(
            candidates = listOf(
                IntentCandidate(
                    intent = Intent("android.settings.DATA_SAVER_SETTINGS"),
                    isFallback = false
                ),
                IntentCandidate(
                    intent = Intent(
                        Settings.ACTION_IGNORE_BACKGROUND_DATA_RESTRICTIONS_SETTINGS,
                        Uri.parse("package:$packageName")
                    ),
                    isFallback = true,
                    fallbackNote = "Opened Data Restrictions screen (direct Data Saver toggle unavailable on this ROM)."
                ),
                IntentCandidate(
                    intent = Intent(Settings.ACTION_WIRELESS_SETTINGS),
                    isFallback = true,
                    fallbackNote = "Opened Network & Internet settings (direct Data Saver screen unavailable on this ROM)."
                ),
                IntentCandidate(
                    intent = Intent(Settings.ACTION_SETTINGS),
                    isFallback = true,
                    fallbackNote = "Opened System Settings (Data Saver screen unavailable on this ROM)."
                )
            ),
            unavailableReason = "Data Saver and System Settings screens are not available on this device."
        )
    }

    fun resolveWallpaperChooserIntent(): ResolvedSystemIntent {
        return resolveFirstAvailable(
            candidates = listOf(
                IntentCandidate(
                    intent = Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER),
                    isFallback = false
                ),
                IntentCandidate(
                    intent = Intent(Intent.ACTION_SET_WALLPAPER),
                    isFallback = true,
                    fallbackNote = "Opened standard Wallpaper chooser."
                ),
                IntentCandidate(
                    intent = Intent(Settings.ACTION_DISPLAY_SETTINGS),
                    isFallback = true,
                    fallbackNote = "Opened Display settings (wallpaper chooser unavailable on this ROM)."
                ),
                IntentCandidate(
                    intent = Intent(Settings.ACTION_SETTINGS),
                    isFallback = true,
                    fallbackNote = "Opened System Settings (wallpaper picker unavailable on this ROM)."
                )
            ),
            unavailableReason = "No wallpaper chooser or Settings screen is available on this device."
        )
    }

    fun resolvePlayStoreOrWebIntent(targetPackage: String): ResolvedSystemIntent {
        return resolveFirstAvailable(
            candidates = listOf(
                IntentCandidate(
                    intent = Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("market://details?id=$targetPackage")
                    ),
                    isFallback = false
                ),
                IntentCandidate(
                    intent = Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("https://play.google.com/store/apps/details?id=$targetPackage")
                    ),
                    isFallback = true,
                    fallbackNote = "Opened Play Store web page (Play Store app unavailable)."
                )
            ),
            unavailableReason = "No app store or web browser is available to open the listing."
        )
    }

    fun resolveNotificationPolicyAccessIntent(): ResolvedSystemIntent {
        return resolveFirstAvailable(
            candidates = listOf(
                IntentCandidate(
                    intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS),
                    isFallback = false
                ),
                IntentCandidate(
                    intent = Intent(Settings.ACTION_SOUND_SETTINGS),
                    isFallback = true,
                    fallbackNote = "Opened Sound settings (direct Do Not Disturb access screen unavailable on this ROM)."
                ),
                IntentCandidate(
                    intent = Intent(Settings.ACTION_SETTINGS),
                    isFallback = true,
                    fallbackNote = "Opened System Settings (Do Not Disturb access screen unavailable on this ROM)."
                )
            ),
            unavailableReason = "Do Not Disturb access and System Settings screens are not available on this device."
        )
    }

    fun resolveAppNotificationSettingsIntent(packageName: String): ResolvedSystemIntent {
        return resolveFirstAvailable(
            candidates = listOf(
                IntentCandidate(
                    intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                        putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                    },
                    isFallback = false
                ),
                IntentCandidate(
                    intent = Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:$packageName")
                    ),
                    isFallback = true,
                    fallbackNote = "Opened App Info (direct Notification settings unavailable on this ROM)."
                ),
                IntentCandidate(
                    intent = Intent(Settings.ACTION_SETTINGS),
                    isFallback = true,
                    fallbackNote = "Opened System Settings."
                )
            ),
            unavailableReason = "Notification and App Info settings are not available on this device."
        )
    }

    private data class IntentCandidate(
        val intent: Intent,
        val isFallback: Boolean,
        val fallbackNote: String? = null
    )

    private fun resolveFirstAvailable(
        candidates: List<IntentCandidate>,
        unavailableReason: String
    ): ResolvedSystemIntent {
        for (candidate in candidates) {
            if (candidate.intent.resolveActivity(packageManager) != null) {
                return ResolvedSystemIntent.Ready(
                    intent = candidate.intent,
                    usedFallback = candidate.isFallback,
                    fallbackNote = candidate.fallbackNote
                )
            }
        }
        return ResolvedSystemIntent.Unavailable(unavailableReason)
    }
}
