package com.example.platform

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

class InfinityNotificationManager(private val context: Context) {

    private val appContext = context.applicationContext

    fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channelId = appContext.getString(R.string.notification_channel_rig_id)
            val name = appContext.getString(R.string.notification_channel_rig_name)
            val description = appContext.getString(R.string.notification_channel_rig_desc)
            val channel =
                NotificationChannel(channelId, name, NotificationManager.IMPORTANCE_HIGH).apply {
                    this.description = description
                    enableVibration(true)
                }
            val manager = appContext.getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted =
                ContextCompat.checkSelfPermission(
                    appContext,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return NotificationManagerCompat.from(appContext).areNotificationsEnabled()
    }

    fun sendRigReadyNotification(highPriorityFocus: Boolean) {
        sendAlert(
            notificationId = ID_RIG_READY,
            title = appContext.getString(R.string.notification_rig_ready_title),
            body = appContext.getString(R.string.notification_rig_ready_body),
            highPriority = highPriorityFocus,
        )
    }

    fun sendAfkWarningNotification(highPriorityFocus: Boolean) {
        sendAlert(
            notificationId = ID_AFK_WARNING,
            title = appContext.getString(R.string.notification_afk_title),
            body = appContext.getString(R.string.notification_afk_body),
            highPriority = highPriorityFocus,
        )
    }

    fun sendTestNotification(): Boolean {
        if (!hasNotificationPermission()) return false
        sendAlert(
            notificationId = ID_TEST,
            title = appContext.getString(R.string.notification_test_title),
            body = appContext.getString(R.string.notification_test_body),
            highPriority = true,
        )
        return true
    }

    private fun sendAlert(
        notificationId: Int,
        title: String,
        body: String,
        highPriority: Boolean,
    ) {
        if (!hasNotificationPermission()) return
        ensureChannel()

        val launchIntent =
            Intent(appContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_FROM_NOTIFICATION, true)
            }
        val pendingIntent =
            PendingIntent.getActivity(
                appContext,
                notificationId,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        val channelId = appContext.getString(R.string.notification_channel_rig_id)
        val builder =
            NotificationCompat.Builder(appContext, channelId)
                .setSmallIcon(R.mipmap.ic_launcher_round)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .setPriority(
                    if (highPriority) NotificationCompat.PRIORITY_HIGH
                    else NotificationCompat.PRIORITY_DEFAULT
                )

        if (highPriority) {
            builder.setDefaults(NotificationCompat.DEFAULT_ALL)
        }

        try {
            NotificationManagerCompat.from(appContext).notify(notificationId, builder.build())
        } catch (_: SecurityException) {
            // Permission revoked concurrently
        }
    }

    companion object {
        const val EXTRA_FROM_NOTIFICATION = "extra_from_geforce_infinity_notification"
        private const val ID_RIG_READY = 1001
        private const val ID_AFK_WARNING = 1002
        private const val ID_TEST = 1003
    }
}
