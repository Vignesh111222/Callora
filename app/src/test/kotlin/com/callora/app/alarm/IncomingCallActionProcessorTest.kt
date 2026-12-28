package com.callora.app.alarm

import com.callora.app.data.local.ReminderEntity
import com.callora.app.data.local.ReminderStatus
import com.callora.app.data.repository.ReminderRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IncomingCallActionProcessorTest {

    @Test
    fun answerReminder_stopsAudioCancelsNotificationMarksAnsweredAndBlocksRetrigger() = runTest {
        val reminder = sampleReminder(id = 1L, scheduledAt = 100_000L)
        val repo = FakeProcessorRepository(listOf(reminder))
        val scheduler = FakeProcessorScheduler()
        val guard = FakeProcessorTriggerGuard()
        var ringtoneStopped = false
        val cancelledNotifications = mutableListOf<Long>()

        val processor = IncomingCallActionProcessor(
            repository = repo,
            alarmScheduler = scheduler,
            triggerGuard = guard,
            stopRingtone = { ringtoneStopped = true },
            cancelNotification = { cancelledNotifications.add(it) },
            clock = { 105_000L },
        )

        val result = processor.answerReminder(1L)

        assertTrue(result is IncomingCallActionResult.Answered)
        assertTrue(ringtoneStopped)
        assertEquals(listOf(1L), cancelledNotifications)
        assertTrue(scheduler.cancelledIds.contains(1L))

        val stored = repo.getReminderById(1L)
        assertNotNull(stored)
        assertEquals(ReminderStatus.ANSWERED, stored?.status)
        assertNull(stored?.completedAt)

        // Ensure ReminderAlarmHandler cannot re-trigger an ANSWERED reminder
        val handler = ReminderAlarmHandler(
            repository = repo,
            triggerGuard = guard,
            showNotification = { true },
            clock = { 105_000L },
        )
        assertEquals(AlarmTriggerOutcome.REMINDER_NOT_ELIGIBLE, handler.handleAlarm(1L))

        // Second Answer tap returns AlreadyHandled
        val secondResult = processor.answerReminder(1L)
        assertEquals(IncomingCallActionResult.AlreadyHandled(ReminderStatus.ANSWERED), secondResult)
    }

    @Test
    fun snoozeReminder_updatesRoomSchedulesNewAlarmAndReplacesOnMultipleSnoozes() = runTest {
        val reminder = sampleReminder(id = 2L, scheduledAt = 100_000L)
        val repo = FakeProcessorRepository(listOf(reminder))
        val scheduler = FakeProcessorScheduler()
        val guard = FakeProcessorTriggerGuard().apply { markTriggered(2L, 100_000L) }
        var currentNow = 100_000L

        val processor = IncomingCallActionProcessor(
            repository = repo,
            alarmScheduler = scheduler,
            triggerGuard = guard,
            stopRingtone = {},
            cancelNotification = {},
            clock = { currentNow },
        )

        // First snooze: 5 minutes
        val firstSnooze = processor.snoozeReminder(2L, durationMinutes = 5)
        assertTrue(firstSnooze is IncomingCallActionResult.Snoozed)
        val expectedFirstTime = 100_000L + 5 * 60_000L
        assertEquals(expectedFirstTime, scheduler.scheduled[2L])
        assertFalse(guard.hasAlreadyTriggered(2L, 100_000L))
        assertEquals(ReminderStatus.SNOOZED, repo.getReminderById(2L)?.status)
        assertEquals(expectedFirstTime, repo.getReminderById(2L)?.snoozedUntil)

        // Second snooze: 15 minutes later -> replaces previous alarm cleanly
        currentNow = expectedFirstTime
        val secondSnooze = processor.snoozeReminder(2L, durationMinutes = 15)
        assertTrue(secondSnooze is IncomingCallActionResult.Snoozed)
        val expectedSecondTime = expectedFirstTime + 15 * 60_000L
        assertEquals(expectedSecondTime, scheduler.scheduled[2L])
        assertEquals(expectedSecondTime, repo.getReminderById(2L)?.snoozedUntil)
        assertEquals(2, scheduler.cancelledIds.count { it == 2L })
    }

    @Test
    fun dismissReminder_keepsRecordInRoomUpdatesToDismissedAndCancelsAlarm() = runTest {
        val reminder = sampleReminder(id = 3L, scheduledAt = 100_000L)
        val repo = FakeProcessorRepository(listOf(reminder))
        val scheduler = FakeProcessorScheduler().apply { scheduleAlarm(3L, 100_000L) }
        val guard = FakeProcessorTriggerGuard()

        val processor = IncomingCallActionProcessor(
            repository = repo,
            alarmScheduler = scheduler,
            triggerGuard = guard,
            stopRingtone = {},
            cancelNotification = {},
            clock = { 101_000L },
        )

        val result = processor.dismissReminder(3L)

        assertTrue(result is IncomingCallActionResult.Dismissed)
        assertFalse(scheduler.scheduled.containsKey(3L))
        val stored = repo.getReminderById(3L)
        assertNotNull(stored)
        assertEquals(ReminderStatus.DISMISSED, stored?.status)
    }

    @Test
    fun concurrentActions_sameReminder_blocksDuplicateExecution() = runTest {
        val gate = CompletableDeferred<Unit>()
        val repo = FakeProcessorRepository(
            listOf(sampleReminder(id = 4L, scheduledAt = 100_000L)),
            updateGate = gate,
        )
        val processor = IncomingCallActionProcessor(
            repository = repo,
            alarmScheduler = FakeProcessorScheduler(),
            triggerGuard = FakeProcessorTriggerGuard(),
            stopRingtone = {},
            cancelNotification = {},
            clock = { 100_000L },
        )

        val first = async { processor.answerReminder(4L) }
        testScheduler.advanceUntilIdle()
        val second = processor.snoozeReminder(4L, 10)
        assertEquals(IncomingCallActionResult.AlreadyInProgress, second)

        gate.complete(Unit)
        assertTrue(first.await() is IncomingCallActionResult.Answered)
        assertEquals(ReminderStatus.ANSWERED, repo.getReminderById(4L)?.status)
    }

    @Test
    fun invalidOrMissingReminder_returnsExpectedErrorSafely() = runTest {
        val processor = IncomingCallActionProcessor(
            repository = FakeProcessorRepository(emptyList()),
            alarmScheduler = FakeProcessorScheduler(),
            triggerGuard = FakeProcessorTriggerGuard(),
            stopRingtone = {},
            cancelNotification = {},
        )

        assertEquals(IncomingCallActionResult.InvalidReminderId, processor.answerReminder(0L))
        assertEquals(IncomingCallActionResult.ReminderNotFound, processor.dismissReminder(99L))
    }

    @Test
    fun completeReminder_transitionsAnsweredToCompletedAndRejectsDismissed() = runTest {
        val answered = sampleReminder(id = 10L, scheduledAt = 100_000L)
            .copy(status = ReminderStatus.ANSWERED)
        val dismissed = sampleReminder(id = 11L, scheduledAt = 100_000L)
            .copy(status = ReminderStatus.DISMISSED)
        val repo = FakeProcessorRepository(listOf(answered, dismissed))
        val processor = IncomingCallActionProcessor(
            repository = repo,
            alarmScheduler = FakeProcessorScheduler(),
            triggerGuard = FakeProcessorTriggerGuard(),
            stopRingtone = {},
            cancelNotification = {},
            clock = { 150_000L },
        )

        val completedResult = processor.completeReminder(10L)
        assertTrue(completedResult is IncomingCallActionResult.Completed)
        assertEquals(ReminderStatus.COMPLETED, repo.getReminderById(10L)?.status)
        assertEquals(150_000L, repo.getReminderById(10L)?.completedAt)

        val rejectedResult = processor.completeReminder(11L)
        assertEquals(
            IncomingCallActionResult.AlreadyHandled(ReminderStatus.DISMISSED),
            rejectedResult,
        )
        assertNull(repo.getReminderById(11L)?.completedAt)
    }

    private fun sampleReminder(id: Long, scheduledAt: Long): ReminderEntity = ReminderEntity(
        id = id,
        title = "Drink Water",
        description = "Take a short break and drink a glass of water.",
        scheduledAt = scheduledAt,
        status = ReminderStatus.UPCOMING,
        createdAt = 1_000L,
        updatedAt = 1_000L,
    )

    private class FakeProcessorScheduler : ReminderAlarmScheduler {
        val scheduled = mutableMapOf<Long, Long>()
        val cancelledIds = mutableListOf<Long>()

        override fun scheduleAlarm(reminderId: Long, triggerAtMillis: Long): AlarmScheduleResult {
            scheduled[reminderId] = triggerAtMillis
            return AlarmScheduleResult.ExactScheduled(reminderId, triggerAtMillis)
        }

        override fun cancelAlarm(reminderId: Long): Boolean {
            cancelledIds.add(reminderId)
            return scheduled.remove(reminderId) != null
        }

        override fun canScheduleExactAlarms(): Boolean = true
    }

    private class FakeProcessorTriggerGuard : AlarmTriggerGuard {
        private val records = mutableMapOf<Long, Long>()
        override fun hasAlreadyTriggered(reminderId: Long, scheduledAt: Long): Boolean =
            records[reminderId] == scheduledAt

        override fun markTriggered(reminderId: Long, scheduledAt: Long) {
            records[reminderId] = scheduledAt
        }

        override fun clearTriggerRecord(reminderId: Long) {
            records.remove(reminderId)
        }
    }

    private class FakeProcessorRepository(
        initial: List<ReminderEntity>,
        private val updateGate: CompletableDeferred<Unit>? = null,
    ) : ReminderRepository {
        private val items = MutableStateFlow(initial)

        override fun observeAllReminders(): Flow<List<ReminderEntity>> = items
        override fun observeUpcomingReminders(): Flow<List<ReminderEntity>> = items
        override suspend fun getAllReminders(): List<ReminderEntity> = items.value
        override suspend fun getReminderById(id: Long): ReminderEntity? =
            items.value.firstOrNull { it.id == id }

        override suspend fun insertReminder(reminder: ReminderEntity): Long = reminder.id
        override suspend fun updateReminder(reminder: ReminderEntity): Boolean {
            updateGate?.await()
            val exists = items.value.any { it.id == reminder.id }
            if (!exists) return false
            items.value = items.value.map { if (it.id == reminder.id) reminder else it }
            return true
        }

        override suspend fun deleteReminder(reminder: ReminderEntity): Boolean = false
        override suspend fun deleteReminderById(id: Long): Boolean = false
    }
}
