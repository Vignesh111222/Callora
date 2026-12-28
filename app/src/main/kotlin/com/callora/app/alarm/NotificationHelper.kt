package com.callora.app.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.callora.app.R
import com.callora.app.data.local.ReminderEntity
import com.callora.app.ui.call.IncomingCallActivity

/**
 * Manages Callora's reminder and incoming-call notifications, including high-importance
 * full-screen intents for [IncomingCallActivity] and reliable notification fallbacks.
 */
object NotificationHelper {

    const val REMINDER_CHANNEL_ID = "callora_reminder_alarms"
    const val INCOMING_CALL_CHANNEL_ID = "callora_incoming_calls"
    const val ACTION_DISMISS_RINGING = "com.callora.app.action.DISMISS_RINGING"

    /**
     * Ensures Callora's notification channels exist on Android 8.0+ (API 26+).
     */
    fun ensureReminderChannel(context: Context) {
        val notificationManager = context.getSystemService(NotificationManager::class.java) ?: return

        if (notificationManager.getNotificationChannel(REMINDER_CHANNEL_ID) == null) {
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

        if (notificationManager.getNotificationChannel(INCOMING_CALL_CHANNEL_ID) == null) {
            val incomingChannel = NotificationChannel(
                INCOMING_CALL_CHANNEL_ID,
                context.getString(R.string.notification_channel_incoming_calls_name),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = context.getString(R.string.notification_channel_incoming_calls_description)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                enableVibration(true)
                // CalloraRingtoneController manages looping ringtone audio & focus directly.
                setSound(null, null)
            }
            notificationManager.createNotificationChannel(incomingChannel)
        }
    }

    /**
     * Displays an incoming-call notification configured with a full-screen intent for
     * [IncomingCallActivity] and a content intent fallback when the user taps the notification.
     * Returns true if posted, or false if notification permission is denied.
     */
    fun showIncomingCallNotification(
        context: Context,
        reminder: ReminderEntity,
    ): Boolean {
        val appContext = context.applicationContext
        if (!AlarmPermissionHelper.hasNotificationPermission(appContext)) {
            return false
        }

        ensureReminderChannel(appContext)

        val incomingCallIntent = Intent(appContext, IncomingCallActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_NO_USER_ACTION or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            data = Uri.parse("callora://incoming-call/${reminder.id}")
            putExtra(AndroidReminderAlarmScheduler.EXTRA_REMINDER_ID, reminder.id)
        }
        val fullScreenPendingIntent = PendingIntent.getActivity(
            appContext,
            AndroidReminderAlarmScheduler.requestCodeFor(reminder.id),
            incomingCallIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val dismissIntent = Intent(appContext, ReminderAlarmReceiver::class.java).apply {
            action = ACTION_DISMISS_RINGING
            data = Uri.parse("callora://dismiss-ringing/${reminder.id}")
            putExtra(AndroidReminderAlarmScheduler.EXTRA_REMINDER_ID, reminder.id)
        }
        val dismissPendingIntent = PendingIntent.getBroadcast(
            appContext,
            AndroidReminderAlarmScheduler.requestCodeFor(reminder.id),
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(appContext, INCOMING_CALL_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_bell)
            .setSubText(appContext.getString(R.string.app_name))
            .setContentTitle(reminder.title)
            .setContentText(reminder.description)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(reminder.description),
            )
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(true)
            .setContentIntent(fullScreenPendingIntent)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .setDeleteIntent(dismissPendingIntent)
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

    /**
     * Cancels the active notification for [reminderId] when answered, snoozed, or dismissed.
     */
    fun cancelIncomingCallNotification(context: Context, reminderId: Long) {
        if (reminderId <= 0L) return
        NotificationManagerCompat.from(context.applicationContext)
            .cancel(reminderId.hashCode())
    }
}
