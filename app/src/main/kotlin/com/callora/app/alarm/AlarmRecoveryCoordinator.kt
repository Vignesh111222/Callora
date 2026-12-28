package com.callora.app.alarm

import com.callora.app.data.local.ReminderStatus
import com.callora.app.data.repository.ReminderRepository

/**
 * Summary of an alarm recovery pass triggered by device boot, time change, or timezone change.
 */
data class AlarmRecoverySummary(
    val reason: String,
    val totalChecked: Int,
    val restoredExact: Int,
    val restoredInexact: Int,
    val skippedIneligible: Int,
    val skippedPast: Int,
    val skippedAlreadyTriggered: Int,
    val failed: Int,
) {
    val totalRestored: Int
        get() = restoredExact + restoredInexact
}

/**
 * Restores eligible reminder alarms from Room after device reboots, system clock changes,
 * or timezone changes, while ensuring completed, dismissed, missed, past, and already-triggered
 * reminders are not rescheduled.
 */
class AlarmRecoveryCoordinator(
    private val repository: ReminderRepository,
    private val scheduler: ReminderAlarmScheduler,
    private val triggerGuard: AlarmTriggerGuard,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val log: (String) -> Unit = {},
) {
    suspend fun recoverAlarms(reason: String): AlarmRecoverySummary {
        val now = clock()
        val reminders = repository.getAllReminders()

        var restoredExact = 0
        var restoredInexact = 0
        var skippedIneligible = 0
        var skippedPast = 0
        var skippedAlreadyTriggered = 0
        var failed = 0

        for (reminder in reminders) {
            val effectiveTriggerAt = when (reminder.status) {
                ReminderStatus.UPCOMING -> reminder.scheduledAt
                ReminderStatus.SNOOZED -> reminder.snoozedUntil ?: reminder.scheduledAt
                ReminderStatus.ANSWERED,
                ReminderStatus.COMPLETED,
                ReminderStatus.DISMISSED,
                ReminderStatus.MISSED,
                -> {
                    scheduler.cancelAlarm(reminder.id)
                    skippedIneligible++
                    continue
                }
            }

            if (effectiveTriggerAt <= now) {
                skippedPast++
                log("Skipping past reminder id=${reminder.id} during recovery ($reason)")
                continue
            }

            if (triggerGuard.hasAlreadyTriggered(reminder.id, effectiveTriggerAt)) {
                skippedAlreadyTriggered++
                log("Skipping already-triggered reminder id=${reminder.id} during recovery ($reason)")
                continue
            }

            when (val result = scheduler.scheduleAlarm(reminder.id, effectiveTriggerAt)) {
                is AlarmScheduleResult.ExactScheduled -> restoredExact++
                is AlarmScheduleResult.InexactFallbackScheduled -> restoredInexact++
                is AlarmScheduleResult.Failed -> {
                    failed++
                    log(
                        "Failed to restore alarm for reminder id=${reminder.id} ($reason): " +
                            "${result.reason} - ${result.message}",
                    )
                }
            }
        }

        val summary = AlarmRecoverySummary(
            reason = reason,
            totalChecked = reminders.size,
            restoredExact = restoredExact,
            restoredInexact = restoredInexact,
            skippedIneligible = skippedIneligible,
            skippedPast = skippedPast,
            skippedAlreadyTriggered = skippedAlreadyTriggered,
            failed = failed,
        )
        log(
            "Recovery ($reason) complete: checked=${summary.totalChecked}, " +
                "restoredExact=${summary.restoredExact}, restoredInexact=${summary.restoredInexact}, " +
                "skippedIneligible=${summary.skippedIneligible}, skippedPast=${summary.skippedPast}, " +
                "skippedAlreadyTriggered=${summary.skippedAlreadyTriggered}, failed=${summary.failed}",
        )
        return summary
    }
}
