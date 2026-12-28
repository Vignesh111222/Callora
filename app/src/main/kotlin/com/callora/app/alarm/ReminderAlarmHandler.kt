package com.callora.app.alarm

import android.content.Context
import com.callora.app.data.local.ReminderEntity
import com.callora.app.data.local.ReminderStatus
import com.callora.app.data.repository.ReminderRepository

/**
 * Tracks whether an alarm for a specific `(reminderId, scheduledAt)` pair has already been processed
 * so duplicate broadcasts do not fire multiple notifications for the same scheduled occurrence.
 */
interface AlarmTriggerGuard {
    fun hasAlreadyTriggered(reminderId: Long, scheduledAt: Long): Boolean
    fun markTriggered(reminderId: Long, scheduledAt: Long)
    fun clearTriggerRecord(reminderId: Long)
}

/**
 * [android.content.SharedPreferences]-backed [AlarmTriggerGuard] that persists across process restarts.
 */
class SharedPreferencesAlarmTriggerGuard(
    context: Context,
) : AlarmTriggerGuard {

    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE,
    )

    override fun hasAlreadyTriggered(reminderId: Long, scheduledAt: Long): Boolean {
        val lastScheduledAt = prefs.getLong(keyFor(reminderId), NO_TRIGGER_RECORD)
        return lastScheduledAt == scheduledAt
    }

    override fun markTriggered(reminderId: Long, scheduledAt: Long) {
        prefs.edit().putLong(keyFor(reminderId), scheduledAt).apply()
    }

    override fun clearTriggerRecord(reminderId: Long) {
        prefs.edit().remove(keyFor(reminderId)).apply()
    }

    private fun keyFor(reminderId: Long): String = "triggered_$reminderId"

    companion object {
        private const val PREFS_NAME = "callora_alarm_trigger_guard"
        private const val NO_TRIGGER_RECORD = -1L
    }
}

/**
 * Outcome of processing an incoming alarm broadcast.
 */
enum class AlarmTriggerOutcome {
    INVALID_REMINDER_ID,
    REMINDER_NOT_FOUND,
    REMINDER_NOT_ELIGIBLE,
    SCHEDULED_TIME_NOT_REACHED,
    DUPLICATE_TRIGGER_IGNORED,
    NOTIFICATION_PERMISSION_DENIED,
    TRIGGERED,
}

/**
 * Encapsulates the verification and notification-triggering logic for [ReminderAlarmReceiver]
 * so it can be thoroughly unit-tested without Android framework dependencies.
 */
class ReminderAlarmHandler(
    private val repository: ReminderRepository,
    private val triggerGuard: AlarmTriggerGuard,
    private val showNotification: (ReminderEntity) -> Boolean,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val log: (String) -> Unit = {},
) {
    suspend fun handleAlarm(reminderId: Long): AlarmTriggerOutcome {
        if (reminderId <= 0L) {
            log("Ignoring alarm broadcast with invalid reminderId=$reminderId")
            return AlarmTriggerOutcome.INVALID_REMINDER_ID
        }

        val reminder = repository.getReminderById(reminderId)
        if (reminder == null) {
            log("Ignoring alarm for missing/deleted reminderId=$reminderId")
            return AlarmTriggerOutcome.REMINDER_NOT_FOUND
        }

        val effectiveTriggerAt = when (reminder.status) {
            ReminderStatus.UPCOMING -> reminder.scheduledAt
            ReminderStatus.SNOOZED -> reminder.snoozedUntil ?: reminder.scheduledAt
            ReminderStatus.ANSWERED,
            ReminderStatus.COMPLETED,
            ReminderStatus.DISMISSED,
            ReminderStatus.MISSED,
            -> {
                log("Ignoring alarm for reminderId=$reminderId with status=${reminder.status}")
                return AlarmTriggerOutcome.REMINDER_NOT_ELIGIBLE
            }
        }

        val now = clock()
        if (now + EARLY_TRIGGER_TOLERANCE_MILLIS < effectiveTriggerAt) {
            log("Ignoring early alarm for reminderId=$reminderId (now=$now, triggerAt=$effectiveTriggerAt)")
            return AlarmTriggerOutcome.SCHEDULED_TIME_NOT_REACHED
        }

        if (triggerGuard.hasAlreadyTriggered(reminder.id, effectiveTriggerAt)) {
            log("Ignoring duplicate alarm trigger for reminderId=$reminderId at $effectiveTriggerAt")
            return AlarmTriggerOutcome.DUPLICATE_TRIGGER_IGNORED
        }

        triggerGuard.markTriggered(reminder.id, effectiveTriggerAt)
        val shown = showNotification(reminder)
        return if (shown) {
            log("Triggered notification for reminderId=$reminderId")
            AlarmTriggerOutcome.TRIGGERED
        } else {
            log("Notification permission denied when triggering reminderId=$reminderId")
            AlarmTriggerOutcome.NOTIFICATION_PERMISSION_DENIED
        }
    }

    companion object {
        /**
         * Small tolerance (30 seconds) so slight OS wakeup jitter does not discard a valid alarm,
         * while stale alarms for reminders rescheduled far into the future are still rejected.
         */
        const val EARLY_TRIGGER_TOLERANCE_MILLIS = 30_000L
    }
}
