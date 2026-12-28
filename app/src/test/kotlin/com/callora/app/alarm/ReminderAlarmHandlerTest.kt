package com.callora.app.alarm

import com.callora.app.data.local.ReminderEntity
import com.callora.app.data.local.ReminderStatus
import com.callora.app.data.repository.ReminderRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class ReminderAlarmHandlerTest {

    @Test
    fun handleAlarm_invalidId_returnsInvalidReminderIdWithoutNotification() = runTest {
        val handler = createHandler(reminders = emptyList())

        val outcome = handler.handleAlarm(0L)

        assertEquals(AlarmTriggerOutcome.INVALID_REMINDER_ID, outcome)
    }

    @Test
    fun handleAlarm_missingReminder_returnsNotFound() = runTest {
        val handler = createHandler(reminders = emptyList())

        val outcome = handler.handleAlarm(42L)

        assertEquals(AlarmTriggerOutcome.REMINDER_NOT_FOUND, outcome)
    }

    @Test
    fun handleAlarm_completedReminder_returnsNotEligible() = runTest {
        val reminder = sampleReminder(id = 1L, status = ReminderStatus.COMPLETED, scheduledAt = 100_000L)
        val handler = createHandler(reminders = listOf(reminder), nowMillis = 100_000L)

        val outcome = handler.handleAlarm(1L)

        assertEquals(AlarmTriggerOutcome.REMINDER_NOT_ELIGIBLE, outcome)
    }

    @Test
    fun handleAlarm_scheduledTimeFarInFuture_returnsTimeNotReached() = runTest {
        val reminder = sampleReminder(id = 2L, scheduledAt = 200_000L)
        val handler = createHandler(reminders = listOf(reminder), nowMillis = 100_000L)

        val outcome = handler.handleAlarm(2L)

        assertEquals(AlarmTriggerOutcome.SCHEDULED_TIME_NOT_REACHED, outcome)
    }

    @Test
    fun handleAlarm_validReminder_triggersOnceAndBlocksDuplicate() = runTest {
        val reminder = sampleReminder(id = 3L, scheduledAt = 100_000L)
        var notificationCount = 0
        val guard = FakeAlarmTriggerGuard()
        val handler = createHandler(
            reminders = listOf(reminder),
            triggerGuard = guard,
            nowMillis = 100_500L,
            showNotification = {
                notificationCount++
                true
            },
        )

        val firstOutcome = handler.handleAlarm(3L)
        val secondOutcome = handler.handleAlarm(3L)

        assertEquals(AlarmTriggerOutcome.TRIGGERED, firstOutcome)
        assertEquals(AlarmTriggerOutcome.DUPLICATE_TRIGGER_IGNORED, secondOutcome)
        assertEquals(1, notificationCount)
    }

    @Test
    fun handleAlarm_rescheduledReminder_triggersAgainForNewScheduledTime() = runTest {
        val original = sampleReminder(id = 4L, scheduledAt = 100_000L)
        val repo = FakeHandlerReminderRepository(mutableListOf(original))
        val guard = FakeAlarmTriggerGuard()
        var currentTime = 100_000L
        var notificationCount = 0
        val handler = ReminderAlarmHandler(
            repository = repo,
            triggerGuard = guard,
            showNotification = {
                notificationCount++
                true
            },
            clock = { currentTime },
        )

        assertEquals(AlarmTriggerOutcome.TRIGGERED, handler.handleAlarm(4L))

        repo.updateReminder(original.copy(scheduledAt = 200_000L))
        currentTime = 200_000L
        assertEquals(AlarmTriggerOutcome.TRIGGERED, handler.handleAlarm(4L))
        assertEquals(2, notificationCount)
    }

    @Test
    fun handleAlarm_notificationPermissionDenied_returnsPermissionDenied() = runTest {
        val reminder = sampleReminder(id = 5L, scheduledAt = 100_000L)
        val handler = createHandler(
            reminders = listOf(reminder),
            nowMillis = 100_000L,
            showNotification = { false },
        )

        val outcome = handler.handleAlarm(5L)

        assertEquals(AlarmTriggerOutcome.NOTIFICATION_PERMISSION_DENIED, outcome)
    }

    @Test
    fun handleAlarm_snoozedReminder_triggersOnceAtSnoozedUntilAndBlocksDuplicate() = runTest {
        val snoozed = sampleReminder(id = 6L, scheduledAt = 50_000L, status = ReminderStatus.SNOOZED)
            .copy(snoozedUntil = 120_000L)
        var notificationCount = 0
        val handler = createHandler(
            reminders = listOf(snoozed),
            nowMillis = 120_000L,
            showNotification = {
                notificationCount++
                true
            },
        )

        assertEquals(AlarmTriggerOutcome.TRIGGERED, handler.handleAlarm(6L))
        assertEquals(AlarmTriggerOutcome.DUPLICATE_TRIGGER_IGNORED, handler.handleAlarm(6L))
        assertEquals(1, notificationCount)
    }

    @Test
    fun handleAlarm_dismissedReminder_returnsNotEligible() = runTest {
        val dismissed = sampleReminder(id = 7L, scheduledAt = 100_000L, status = ReminderStatus.DISMISSED)
        val handler = createHandler(reminders = listOf(dismissed), nowMillis = 100_000L)

        assertEquals(AlarmTriggerOutcome.REMINDER_NOT_ELIGIBLE, handler.handleAlarm(7L))
    }

    private fun createHandler(
        reminders: List<ReminderEntity>,
        triggerGuard: AlarmTriggerGuard = FakeAlarmTriggerGuard(),
        nowMillis: Long = 100_000L,
        showNotification: (ReminderEntity) -> Boolean = { true },
    ): ReminderAlarmHandler {
        return ReminderAlarmHandler(
            repository = FakeHandlerReminderRepository(reminders.toMutableList()),
            triggerGuard = triggerGuard,
            showNotification = showNotification,
            clock = { nowMillis },
        )
    }

    private fun sampleReminder(
        id: Long,
        scheduledAt: Long,
        status: ReminderStatus = ReminderStatus.UPCOMING,
    ): ReminderEntity = ReminderEntity(
        id = id,
        title = "Drink Water",
        description = "Take a short break and drink a glass of water.",
        scheduledAt = scheduledAt,
        status = status,
        createdAt = 1_000L,
        updatedAt = 1_000L,
    )

    private class FakeAlarmTriggerGuard : AlarmTriggerGuard {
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

    private class FakeHandlerReminderRepository(
        private val items: MutableList<ReminderEntity>,
    ) : ReminderRepository {
        override fun observeAllReminders(): Flow<List<ReminderEntity>> = flowOf(items)
        override fun observeUpcomingReminders(): Flow<List<ReminderEntity>> = flowOf(items)
        override suspend fun getAllReminders(): List<ReminderEntity> = items
        override suspend fun getReminderById(id: Long): ReminderEntity? =
            items.firstOrNull { it.id == id }

        override suspend fun insertReminder(reminder: ReminderEntity): Long = reminder.id
        override suspend fun updateReminder(reminder: ReminderEntity): Boolean {
            val index = items.indexOfFirst { it.id == reminder.id }
            if (index < 0) return false
            items[index] = reminder
            return true
        }

        override suspend fun deleteReminder(reminder: ReminderEntity): Boolean = false
        override suspend fun deleteReminderById(id: Long): Boolean = false
    }
}
