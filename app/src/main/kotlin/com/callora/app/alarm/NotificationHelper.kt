package com.callora.app.alarm

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.callora.app.MainActivity
import com.callora.app.R
import com.callora.app.data.local.ReminderEntity

/**
 * Manages Callora's temporary Day 05 reminder notifications.
 * Full incoming-call UI, ringtone playback, and Answer/Snooze actions will be added in later milestones.
 */
object NotificationHelper {

    const val REMINDER_CHANNEL_ID = "callora_reminder_alarms"

    /**
     * Ensures the reminder notification channel exists on Android 8.0+ (API 26+).
     */
    fun ensureReminderChannel(context: Context) {
        val notificationManager = context.getSystemService(NotificationManager::class.java) ?: return
        if (notificationManager.getNotificationChannel(REMINDER_CHANNEL_ID) != null) return

        val channel = NotificationChannel(
            REMINDER_CHANNEL_ID,
            context.getString(R.string.notification_channel_reminders_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.notification_channel_reminders_description)
            enableVibration(true)
        }
        notificationManager.createNotificationChannel(channel)
    }

    /**
     * Displays a basic reminder notification if notification permission is granted.
     * Returns true if the notification was posted, or false if permission is denied or posting failed.
     */
    fun showReminderNotification(
        context: Context,
        reminder: ReminderEntity,
    ): Boolean {
        val appContext = context.applicationContext
        if (!AlarmPermissionHelper.hasNotificationPermission(appContext)) {
            return false
        }

        ensureReminderChannel(appContext)

        val tapIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(AndroidReminderAlarmScheduler.EXTRA_REMINDER_ID, reminder.id)
        }
        val tapPendingIntent = PendingIntent.getActivity(
            appContext,
            AndroidReminderAlarmScheduler.requestCodeFor(reminder.id),
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(appContext, REMINDER_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_bell)
            .setSubText(appContext.getString(R.string.app_name))
            .setContentTitle(reminder.title)
            .setContentText(reminder.description)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(reminder.description),
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(tapPendingIntent)
            .build()

        return try {
            NotificationManagerCompat.from(appContext).notify(
                reminder.id.hashCode(),
                notification,
            )
            true
        } catch (_: SecurityException) {
            false
        }
    }
}
