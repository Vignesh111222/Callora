package com.callora.app.alarm

import com.callora.app.data.local.ReminderEntity
import com.callora.app.data.local.ReminderStatus
import com.callora.app.data.repository.ReminderRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AlarmRecoveryCoordinatorTest {

    @Test
    fun recoverAlarms_restoresOnlyEligibleFutureRemindersAndSkipsCompletedDismissedMissedPast() = runTest {
        val now = 100_000L
        val reminders = listOf(
            reminder(id = 1L, status = ReminderStatus.UPCOMING, scheduledAt = 200_000L),
            reminder(id = 2L, status = ReminderStatus.SNOOZED, scheduledAt = 90_000L, snoozedUntil = 250_000L),
            reminder(id = 3L, status = ReminderStatus.COMPLETED, scheduledAt = 300_000L),
            reminder(id = 4L, status = ReminderStatus.DISMISSED, scheduledAt = 350_000L),
            reminder(id = 5L, status = ReminderStatus.MISSED, scheduledAt = 400_000L),
            reminder(id = 6L, status = ReminderStatus.UPCOMING, scheduledAt = 80_000L),
        )
        val scheduler = FakeScheduler(exactAllowed = true)
        val guard = FakeTriggerGuard()
        val coordinator = AlarmRecoveryCoordinator(
            repository = FakeRecoveryRepository(reminders),
            scheduler = scheduler,
            triggerGuard = guard,
            clock = { now },
        )

        val summary = coordinator.recoverAlarms("android.intent.action.BOOT_COMPLETED")

        assertEquals(6, summary.totalChecked)
        assertEquals(2, summary.restoredExact)
        assertEquals(0, summary.restoredInexact)
        assertEquals(3, summary.skippedIneligible)
        assertEquals(1, summary.skippedPast)
        assertEquals(0, summary.skippedAlreadyTriggered)
        assertEquals(0, summary.failed)

        assertEquals(200_000L, scheduler.scheduled[1L])
        assertEquals(250_000L, scheduler.scheduled[2L])
        assertFalse(scheduler.scheduled.containsKey(3L))
        assertFalse(scheduler.scheduled.containsKey(4L))
        assertFalse(scheduler.scheduled.containsKey(5L))
        assertFalse(scheduler.scheduled.containsKey(6L))
        assertTrue(scheduler.cancelledIds.containsAll(listOf(3L, 4L, 5L)))
    }

    @Test
    fun recoverAlarms_skipsAlreadyTriggeredReminderToPreventDuplicate() = runTest {
        val now = 100_000L
        val reminders = listOf(
            reminder(id = 10L, status = ReminderStatus.UPCOMING, scheduledAt = 200_000L),
        )
        val scheduler = FakeScheduler(exactAllowed = true)
        val guard = FakeTriggerGuard().apply {
            markTriggered(reminderId = 10L, scheduledAt = 200_000L)
        }
        val coordinator = AlarmRecoveryCoordinator(
            repository = FakeRecoveryRepository(reminders),
            scheduler = scheduler,
            triggerGuard = guard,
            clock = { now },
        )

        val summary = coordinator.recoverAlarms("android.intent.action.TIME_SET")

        assertEquals(0, summary.totalRestored)
        assertEquals(1, summary.skippedAlreadyTriggered)
        assertTrue(scheduler.scheduled.isEmpty())
    }

    @Test
    fun recoverAlarms_withoutExactPermission_usesInexactFallback() = runTest {
        val now = 100_000L
        val reminders = listOf(
            reminder(id = 11L, status = ReminderStatus.UPCOMING, scheduledAt = 200_000L),
            reminder(id = 12L, status = ReminderStatus.UPCOMING, scheduledAt = 300_000L),
        )
        val scheduler = FakeScheduler(exactAllowed = false)
        val coordinator = AlarmRecoveryCoordinator(
            repository = FakeRecoveryRepository(reminders),
            scheduler = scheduler,
            triggerGuard = FakeTriggerGuard(),
            clock = { now },
        )

        val summary = coordinator.recoverAlarms("android.intent.action.TIMEZONE_CHANGED")

        assertEquals(0, summary.restoredExact)
        assertEquals(2, summary.restoredInexact)
        assertEquals(200_000L, scheduler.scheduled[11L])
        assertEquals(300_000L, scheduler.scheduled[12L])
    }

    private fun reminder(
        id: Long,
        status: ReminderStatus,
        scheduledAt: Long,
        snoozedUntil: Long? = null,
    ): ReminderEntity = ReminderEntity(
        id = id,
        title = "Reminder $id",
        description = "Description $id",
        scheduledAt = scheduledAt,
        status = status,
        snoozedUntil = snoozedUntil,
        createdAt = 1_000L,
        updatedAt = 1_000L,
    )

    private class FakeScheduler(
        private val exactAllowed: Boolean,
    ) : ReminderAlarmScheduler {
        val scheduled = mutableMapOf<Long, Long>()
        val cancelledIds = mutableListOf<Long>()

        override fun scheduleAlarm(reminderId: Long, triggerAtMillis: Long): AlarmScheduleResult {
            scheduled[reminderId] = triggerAtMillis
            return if (exactAllowed) {
                AlarmScheduleResult.ExactScheduled(reminderId, triggerAtMillis)
            } else {
                AlarmScheduleResult.InexactFallbackScheduled(reminderId, triggerAtMillis)
            }
        }

        override fun cancelAlarm(reminderId: Long): Boolean {
            cancelledIds.add(reminderId)
            return scheduled.remove(reminderId) != null
        }

        override fun canScheduleExactAlarms(): Boolean = exactAllowed
    }

    private class FakeTriggerGuard : AlarmTriggerGuard {
        private val triggered = mutableMapOf<Long, Long>()
        override fun hasAlreadyTriggered(reminderId: Long, scheduledAt: Long): Boolean =
            triggered[reminderId] == scheduledAt

        override fun markTriggered(reminderId: Long, scheduledAt: Long) {
            triggered[reminderId] = scheduledAt
        }

        override fun clearTriggerRecord(reminderId: Long) {
            triggered.remove(reminderId)
        }
    }

    private class FakeRecoveryRepository(
        private val items: List<ReminderEntity>,
    ) : ReminderRepository {
        override fun observeAllReminders(): Flow<List<ReminderEntity>> = flowOf(items)
        override fun observeUpcomingReminders(): Flow<List<ReminderEntity>> = flowOf(items)
        override suspend fun getAllReminders(): List<ReminderEntity> = items
        override suspend fun getReminderById(id: Long): ReminderEntity? =
            items.firstOrNull { it.id == id }

        override suspend fun insertReminder(reminder: ReminderEntity): Long = reminder.id
        override suspend fun updateReminder(reminder: ReminderEntity): Boolean = false
        override suspend fun deleteReminder(reminder: ReminderEntity): Boolean = false
        override suspend fun deleteReminderById(id: Long): Boolean = false
    }
}
