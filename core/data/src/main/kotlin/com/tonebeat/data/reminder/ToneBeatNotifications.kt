package com.tonebeat.data.reminder

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.tonebeat.core.data.R

object ToneBeatNotifications {
    const val CHANNEL_ID = "tonebeat_reminders"
    private const val NOTIFICATION_ID = 1001

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "每日提醒",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "提醒做一组节拍练习，可在应用内随时关闭"
        }
        manager.createNotificationChannel(channel)
    }

    /**
     * Shows a neutral reminder. Returns false for expected, recoverable
     * conditions (missing permission, revoked permission, missing launcher).
     * Never throws into WorkManager.
     */
    @SuppressLint("MissingPermission") // NotificationPermission.canPost() is checked just above.
    fun showReminder(context: Context): Boolean {
        ensureChannel(context)
        if (!NotificationPermission.canPost(context)) return false
        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?: return false
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("节拍提拉")
            .setContentText("花两分钟，跟着节拍练一组")
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        return try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }
}
