package com.callora.app.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log

/**
 * Abstraction for scheduling and cancelling reminder alarms so ViewModels and tests
 * remain decoupled from Android's [AlarmManager].
 */
interface ReminderAlarmScheduler {
    fun scheduleAlarm(reminderId: Long, triggerAtMillis: Long): AlarmScheduleResult
    fun cancelAlarm(reminderId: Long): Boolean
    fun canScheduleExactAlarms(): Boolean
}

/**
 * No-op scheduler used as a safe default in previews or unit tests that do not test alarms.
 */
object NoOpReminderAlarmScheduler : ReminderAlarmScheduler {
    override fun scheduleAlarm(reminderId: Long, triggerAtMillis: Long): AlarmScheduleResult =
        AlarmScheduleResult.ExactScheduled(reminderId = reminderId, triggerAtMillis = triggerAtMillis)

    override fun cancelAlarm(reminderId: Long): Boolean = true

    override fun canScheduleExactAlarms(): Boolean = true
}

/**
 * Production alarm scheduler backed by Android's [AlarmManager] and [PendingIntent].
 * Each reminder gets a unique [PendingIntent] identified by both its request code and
 * a reminder-specific data URI (`callora://reminder/<id>`) to prevent collisions or duplicates.
 */
class AndroidReminderAlarmScheduler(
    private val context: Context,
    private val clock: () -> Long = { System.currentTimeMillis() },
) : ReminderAlarmScheduler {

    private val appContext = context.applicationContext

    override fun scheduleAlarm(reminderId: Long, triggerAtMillis: Long): AlarmScheduleResult {
        if (reminderId <= 0L) {
            return AlarmScheduleResult.Failed(
                reason = AlarmScheduleFailureReason.INVALID_REMINDER_ID,
                message = "Reminder ID must be positive.",
            )
        }
        if (triggerAtMillis <= clock()) {
            return AlarmScheduleResult.Failed(
                reason = AlarmScheduleFailureReason.INVALID_TIME,
                message = "Scheduled time must be in the future.",
            )
        }

        val alarmManager = appContext.getSystemService(AlarmManager::class.java)
            ?: return AlarmScheduleResult.Failed(
                reason = AlarmScheduleFailureReason.ALARM_MANAGER_UNAVAILABLE,
                message = "AlarmManager service is unavailable.",
            )

        val pendingIntent = createPendingIntent(
            reminderId = reminderId,
            flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return AlarmScheduleResult.Failed(
            reason = AlarmScheduleFailureReason.UNEXPECTED_ERROR,
            message = "Could not create PendingIntent for reminder.",
        )

        return try {
            if (canScheduleExactAlarms()) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent,
                )
                Log.i(TAG, "Scheduled exact alarm for reminderId=$reminderId at $triggerAtMillis")
                AlarmScheduleResult.ExactScheduled(
                    reminderId = reminderId,
                    triggerAtMillis = triggerAtMillis,
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent,
                )
                Log.w(TAG, "Exact alarm permission unavailable; scheduled inexact fallback for reminderId=$reminderId")
                AlarmScheduleResult.InexactFallbackScheduled(
                    reminderId = reminderId,
                    triggerAtMillis = triggerAtMillis,
                )
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "SecurityException scheduling exact alarm for reminderId=$reminderId; trying fallback", e)
            // Exact alarm permission may have been revoked concurrently; fall back to inexact.
            try {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent,
                )
                AlarmScheduleResult.InexactFallbackScheduled(
                    reminderId = reminderId,
                    triggerAtMillis = triggerAtMillis,
                )
            } catch (fallbackError: Exception) {
                Log.e(TAG, "Fallback inexact alarm failed for reminderId=$reminderId", fallbackError)
                AlarmScheduleResult.Failed(
                    reason = AlarmScheduleFailureReason.SECURITY_ERROR,
                    message = fallbackError.localizedMessage ?: e.localizedMessage,
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected error scheduling alarm for reminderId=$reminderId", e)
            AlarmScheduleResult.Failed(
                reason = AlarmScheduleFailureReason.UNEXPECTED_ERROR,
                message = e.localizedMessage,
            )
        }
    }

    override fun cancelAlarm(reminderId: Long): Boolean {
        if (reminderId <= 0L) return false

        val alarmManager = appContext.getSystemService(AlarmManager::class.java) ?: return false
        val existingPendingIntent = createPendingIntent(
            reminderId = reminderId,
            flags = PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return false

        alarmManager.cancel(existingPendingIntent)
        existingPendingIntent.cancel()
        Log.i(TAG, "Cancelled alarm for reminderId=$reminderId")
        return true
    }

    override fun canScheduleExactAlarms(): Boolean =
        AlarmPermissionHelper.canScheduleExactAlarms(appContext)

    private fun createPendingIntent(reminderId: Long, flags: Int): PendingIntent? {
        val intent = buildAlarmIntent(appContext, reminderId)
        return PendingIntent.getBroadcast(
            appContext,
            requestCodeFor(reminderId),
            intent,
            flags,
        )
    }

    companion object {
        private const val TAG = "CalloraAlarmScheduler"
        const val ACTION_TRIGGER_REMINDER = "com.callora.app.action.TRIGGER_REMINDER"
        const val EXTRA_REMINDER_ID = "extra_reminder_id"
        const val INVALID_REMINDER_ID = -1L

        fun requestCodeFor(reminderId: Long): Int = reminderId.hashCode()

        fun reminderUri(reminderId: Long): Uri =
            Uri.parse("callora://reminder/$reminderId")

        fun buildAlarmIntent(context: Context, reminderId: Long): Intent =
            Intent(context, ReminderAlarmReceiver::class.java).apply {
                action = ACTION_TRIGGER_REMINDER
                data = reminderUri(reminderId)
                putExtra(EXTRA_REMINDER_ID, reminderId)
            }
    }
}
