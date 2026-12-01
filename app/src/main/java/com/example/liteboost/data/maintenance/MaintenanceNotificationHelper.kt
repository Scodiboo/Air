package com.example.liteboost.data.maintenance

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.liteboost.core.model.MaintenanceCheckReport
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MaintenanceNotificationHelper @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val notificationManager: NotificationManager
) {
    private val sdkInt: Int = Build.VERSION.SDK_INT

    fun requiresRuntimePermission(): Boolean = sdkInt >= Build.VERSION_CODES.TIRAMISU

    fun hasNotificationPermission(): Boolean {
        if (!requiresRuntimePermission()) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun ensureLowImportanceChannel() {
        val existing = notificationManager.getNotificationChannel(CHANNEL_ID)
        if (existing != null) return

        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.maintenance_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.maintenance_channel_desc)
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
        }
        notificationManager.createNotificationChannel(channel)
    }

    /**
     * Posts a single notification ONLY when a real threshold was crossed AND permission is granted.
     * Never posts an "all good" notification.
     */
    fun notifyIfThresholdCrossed(report: MaintenanceCheckReport): Boolean {
        if (!report.shouldNotify) return false
        val title = report.notificationTitle ?: return false
        val body = report.notificationBody ?: return false
        if (!hasNotificationPermission()) return false

        ensureLowImportanceChannel()

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_DEEP_LINK_ROUTE, report.deepLinkTarget.routeArg)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_shield_check)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        notificationManager.notify(NOTIFICATION_ID, notification)
        return true
    }

    companion object {
        const val CHANNEL_ID = "liteboost_maintenance"
        const val NOTIFICATION_ID = 7001
        const val EXTRA_DEEP_LINK_ROUTE = "liteboost_deep_link_route"
    }
}
