package com.callora.app.alarm

import com.callora.app.data.local.ReminderStatus
import com.callora.app.data.repository.ReminderRepository
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Result of executing Answer, Snooze, or Dismiss for an incoming reminder call.
 */
sealed interface IncomingCallActionResult {
    data class Answered(val reminderId: Long) : IncomingCallActionResult

    data class Completed(val reminderId: Long) : IncomingCallActionResult

    data class Snoozed(
        val reminderId: Long,
        val snoozedUntilMillis: Long,
        val durationMinutes: Int,
        val alarmResult: AlarmScheduleResult,
    ) : IncomingCallActionResult

    data class Dismissed(val reminderId: Long) : IncomingCallActionResult

    data class AlreadyHandled(val status: ReminderStatus) : IncomingCallActionResult

    data object AlreadyInProgress : IncomingCallActionResult

    data object InvalidReminderId : IncomingCallActionResult

    data object ReminderNotFound : IncomingCallActionResult

    data class Failed(val message: String) : IncomingCallActionResult
}

/**
 * Processes Answer, Snooze, and Dismiss actions from [com.callora.app.ui.call.IncomingCallActivity],
 * coordinating audio cleanup, notification dismissal, Room updates, and [ReminderAlarmScheduler].
 */
class IncomingCallActionProcessor(
    private val repository: ReminderRepository,
    private val alarmScheduler: ReminderAlarmScheduler,
    private val triggerGuard: AlarmTriggerGuard,
    private val stopRingtone: () -> Unit,
    private val cancelNotification: (Long) -> Unit,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val log: (String) -> Unit = {},
) {
    private val actionMutex = Mutex()
    private val inProgressIds = mutableSetOf<Long>()

    suspend fun answerReminder(reminderId: Long): IncomingCallActionResult =
        executeExclusive(reminderId) {
            stopRingtone()
            cancelNotification(reminderId)

            val reminder = repository.getReminderById(reminderId)
            if (reminder == null) {
                log("Cannot answer missing reminderId=$reminderId")
                return@executeExclusive IncomingCallActionResult.ReminderNotFound
            }

            if (reminder.status !in ELIGIBLE_CALL_STATUSES) {
                alarmScheduler.cancelAlarm(reminderId)
                log("Ignoring answer for reminderId=$reminderId with status=${reminder.status}")
                return@executeExclusive IncomingCallActionResult.AlreadyHandled(reminder.status)
            }

            val now = clock()
            val effectiveTriggerAt = if (reminder.status == ReminderStatus.SNOOZED) {
                reminder.snoozedUntil ?: reminder.scheduledAt
            } else {
                reminder.scheduledAt
            }

            alarmScheduler.cancelAlarm(reminderId)
            triggerGuard.markTriggered(reminderId, effectiveTriggerAt)

            val updated = reminder.copy(
                status = ReminderStatus.ANSWERED,
                updatedAt = now,
            )
            val saved = repository.updateReminder(updated)
            if (saved) {
                log("Answered reminderId=$reminderId; marked ANSWERED (ready for Day 09 TTS)")
                IncomingCallActionResult.Answered(reminderId)
            } else {
                log("Failed to persist ANSWERED status for reminderId=$reminderId")
                IncomingCallActionResult.Failed("Could not update reminder status.")
            }
        }

    /**
     * Marks an answered reminder as [ReminderStatus.COMPLETED] after TextToSpeech finishes
     * speaking naturally. Does not mark completed if it was already dismissed or missing.
     */
    suspend fun completeReminder(reminderId: Long): IncomingCallActionResult =
        executeExclusive(reminderId) {
            val reminder = repository.getReminderById(reminderId)
            if (reminder == null) {
                log("Cannot complete missing reminderId=$reminderId")
                return@executeExclusive IncomingCallActionResult.ReminderNotFound
            }

            if (reminder.status == ReminderStatus.COMPLETED) {
                return@executeExclusive IncomingCallActionResult.AlreadyHandled(reminder.status)
            }
            if (reminder.status != ReminderStatus.ANSWERED) {
                log("Skipping completeReminder for reminderId=$reminderId with status=${reminder.status}")
                return@executeExclusive IncomingCallActionResult.AlreadyHandled(reminder.status)
            }

            val now = clock()
            alarmScheduler.cancelAlarm(reminderId)
            val updated = reminder.copy(
                status = ReminderStatus.COMPLETED,
                completedAt = now,
                updatedAt = now,
            )
            val saved = repository.updateReminder(updated)
            if (saved) {
                log("Completed reminderId=$reminderId after voice announcement finished")
                IncomingCallActionResult.Completed(reminderId)
            } else {
                log("Failed to persist COMPLETED status for reminderId=$reminderId")
                IncomingCallActionResult.Failed("Could not mark reminder completed.")
            }
        }

    suspend fun snoozeReminder(
        reminderId: Long,
        durationMinutes: Int = DEFAULT_SNOOZE_MINUTES,
    ): IncomingCallActionResult =
        executeExclusive(reminderId) {
            stopRingtone()
            cancelNotification(reminderId)

            val safeDuration = if (durationMinutes in SUPPORTED_SNOOZE_MINUTES) {
                durationMinutes
            } else {
                DEFAULT_SNOOZE_MINUTES
            }

            val reminder = repository.getReminderById(reminderId)
            if (reminder == null) {
                log("Cannot snooze missing reminderId=$reminderId")
                return@executeExclusive IncomingCallActionResult.ReminderNotFound
            }

            if (reminder.status !in ELIGIBLE_CALL_STATUSES) {
                alarmScheduler.cancelAlarm(reminderId)
                log("Ignoring snooze for reminderId=$reminderId with status=${reminder.status}")
                return@executeExclusive IncomingCallActionResult.AlreadyHandled(reminder.status)
            }

            val now = clock()
            val snoozeUntilMillis = now + safeDuration * 60_000L

            // Cancel previous alarm and clear old trigger guard so the snoozed alarm can fire cleanly.
            alarmScheduler.cancelAlarm(reminderId)
            triggerGuard.clearTriggerRecord(reminderId)

            val updated = reminder.copy(
                status = ReminderStatus.SNOOZED,
                snoozedUntil = snoozeUntilMillis,
                updatedAt = now,
            )
            val saved = repository.updateReminder(updated)
            if (!saved) {
                log("Failed to persist SNOOZED status for reminderId=$reminderId")
                return@executeExclusive IncomingCallActionResult.Failed("Could not save snooze state.")
            }

            val alarmResult = alarmScheduler.scheduleAlarm(reminderId, snoozeUntilMillis)
            log(
                "Snoozed reminderId=$reminderId for $safeDuration min until $snoozeUntilMillis; " +
                    "alarmResult=$alarmResult",
            )
            IncomingCallActionResult.Snoozed(
                reminderId = reminderId,
                snoozedUntilMillis = snoozeUntilMillis,
                durationMinutes = safeDuration,
                alarmResult = alarmResult,
            )
        }

    suspend fun dismissReminder(reminderId: Long): IncomingCallActionResult =
        executeExclusive(reminderId) {
            stopRingtone()
            cancelNotification(reminderId)

            val reminder = repository.getReminderById(reminderId)
            if (reminder == null) {
                log("Cannot dismiss missing reminderId=$reminderId")
                return@executeExclusive IncomingCallActionResult.ReminderNotFound
            }

            if (reminder.status !in ELIGIBLE_CALL_STATUSES) {
                alarmScheduler.cancelAlarm(reminderId)
                log("Ignoring dismiss for reminderId=$reminderId with status=${reminder.status}")
                return@executeExclusive IncomingCallActionResult.AlreadyHandled(reminder.status)
            }

            val now = clock()
            alarmScheduler.cancelAlarm(reminderId)
            triggerGuard.clearTriggerRecord(reminderId)

            val updated = reminder.copy(
                status = ReminderStatus.DISMISSED,
                snoozedUntil = null,
                updatedAt = now,
            )
            val saved = repository.updateReminder(updated)
            if (saved) {
                log("Dismissed reminderId=$reminderId; marked DISMISSED")
                IncomingCallActionResult.Dismissed(reminderId)
            } else {
                log("Failed to persist DISMISSED status for reminderId=$reminderId")
                IncomingCallActionResult.Failed("Could not dismiss reminder.")
            }
        }

    private suspend fun executeExclusive(
        reminderId: Long,
        block: suspend () -> IncomingCallActionResult,
    ): IncomingCallActionResult {
        if (reminderId <= 0L) {
            stopRingtone()
            return IncomingCallActionResult.InvalidReminderId
        }

        val acquired = actionMutex.withLock {
            if (reminderId in inProgressIds) {
                false
            } else {
                inProgressIds.add(reminderId)
                true
            }
        }
        if (!acquired) {
            log("Duplicate action ignored for reminderId=$reminderId")
            return IncomingCallActionResult.AlreadyInProgress
        }

        return try {
            block()
        } catch (e: Exception) {
            log("Unexpected error processing action for reminderId=$reminderId: ${e.message}")
            IncomingCallActionResult.Failed(e.localizedMessage ?: "Action failed.")
        } finally {
            actionMutex.withLock {
                inProgressIds.remove(reminderId)
            }
        }
    }

    companion object {
        const val DEFAULT_SNOOZE_MINUTES = 10
        val SUPPORTED_SNOOZE_MINUTES = listOf(5, 10, 15, 30)
        private val ELIGIBLE_CALL_STATUSES = setOf(
            ReminderStatus.UPCOMING,
            ReminderStatus.SNOOZED,
        )
    }
}
