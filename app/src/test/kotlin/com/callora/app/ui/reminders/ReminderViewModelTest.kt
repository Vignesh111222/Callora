package com.callora.app.ui.reminders

import com.callora.app.alarm.AlarmScheduleFailureReason
import com.callora.app.alarm.AlarmScheduleResult
import com.callora.app.alarm.AlarmTriggerGuard
import com.callora.app.alarm.ReminderAlarmScheduler
import com.callora.app.data.local.ReminderEntity
import com.callora.app.data.local.ReminderStatus
import com.callora.app.data.repository.ReminderRepository
import com.callora.app.ui.create.ReminderDraft
import com.callora.app.ui.create.RingtoneOption
import com.callora.app.ui.create.toFormState
import com.callora.app.ui.home.toUiModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class ReminderViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun saveAndObserveReminders_sortsByScheduledTimeAndMapsToUi() = runTest {
        val repository = TestReminderRepository()
        val viewModel = ReminderViewModel(repository)

        val collectorJob = backgroundScope.launch {
            viewModel.dashboardState.collect {}
        }
        advanceUntilIdle()
        assertFalse(viewModel.dashboardState.value.isLoading)
        assertTrue(viewModel.dashboardState.value.reminders.isEmpty())

        val laterDraft = ReminderDraft(
            title = "Evening Walk",
            description = "Walk outside for 15 minutes.",
            scheduledDate = LocalDate.of(2026, 12, 24),
            scheduledTime = LocalTime.of(18, 0),
            ringtone = RingtoneOption.GENTLE_CHIME,
        )
        val earlierDraft = ReminderDraft(
            title = "Drink Water",
            description = "Take a short break and drink a glass of water.",
            scheduledDate = LocalDate.of(2026, 12, 24),
            scheduledTime = LocalTime.of(9, 0),
            ringtone = RingtoneOption.CALLORA_DEFAULT,
        )

        assertTrue(viewModel.saveReminder(laterDraft, nowMillis = 100L).isSuccess)
        assertTrue(viewModel.saveReminder(earlierDraft, nowMillis = 200L).isSuccess)
        advanceUntilIdle()

        val reminders = viewModel.dashboardState.value.reminders
        assertEquals(2, reminders.size)
        assertEquals("Drink Water", reminders[0].title)
        assertEquals("Evening Walk", reminders[1].title)

        val uiModel = reminders[0].toUiModel(
            is24Hour = true,
            zoneId = ZoneId.systemDefault(),
            today = LocalDate.of(2026, 12, 24),
        )
        assertEquals("Drink Water", uiModel.title)
        assertEquals(ReminderStatus.UPCOMING, uiModel.status)
        collectorJob.cancel()
    }

    @Test
    fun editReminder_updatesExistingRecordAndFormStateRoundTrips() = runTest {
        val repository = TestReminderRepository()
        val viewModel = ReminderViewModel(repository)

        val initialDraft = ReminderDraft(
            title = "Drink Water",
            description = "Drink a glass of water.",
            scheduledDate = LocalDate.of(2026, 12, 24),
            scheduledTime = LocalTime.of(10, 0),
            ringtone = RingtoneOption.CALLORA_DEFAULT,
        )
        val insertedId = viewModel.saveReminder(initialDraft, nowMillis = 1_000L)
            .getOrThrow()
            .reminderId

        val loaded = viewModel.getReminderById(insertedId).getOrThrow()
        val formState = loaded.toFormState()
        assertEquals("Drink Water", formState.title)
        assertEquals(RingtoneOption.CALLORA_DEFAULT, formState.selectedRingtone)

        val updatedDraft = ReminderDraft(
            title = "Drink Herbal Tea",
            description = "Take a break and drink warm tea.",
            scheduledDate = LocalDate.of(2026, 12, 25),
            scheduledTime = LocalTime.of(11, 30),
            ringtone = RingtoneOption.MORNING_BELL,
        )
        val updateResult = viewModel.saveReminder(
            draft = updatedDraft,
            editingReminderId = insertedId,
            nowMillis = 2_000L,
        )
        assertTrue(updateResult.isSuccess)

        val updatedEntity = viewModel.getReminderById(insertedId).getOrThrow()
        assertEquals("Drink Herbal Tea", updatedEntity.title)
        assertEquals("Take a break and drink warm tea.", updatedEntity.description)
        assertEquals(RingtoneOption.MORNING_BELL.id, updatedEntity.ringtoneUri)
        assertEquals(1_000L, updatedEntity.createdAt)
        assertEquals(2_000L, updatedEntity.updatedAt)
    }

    @Test
    fun deleteReminder_removesRecordFromState() = runTest {
        val repository = TestReminderRepository()
        val viewModel = ReminderViewModel(repository)

        val collectorJob = backgroundScope.launch {
            viewModel.dashboardState.collect {}
        }

        val id = viewModel.saveReminder(
            ReminderDraft(
                title = "Read Book",
                description = "Read 10 pages.",
                scheduledDate = LocalDate.of(2026, 12, 24),
                scheduledTime = LocalTime.of(20, 0),
                ringtone = RingtoneOption.CLASSIC_RING,
            ),
        ).getOrThrow().reminderId
        advanceUntilIdle()
        assertEquals(1, viewModel.dashboardState.value.reminders.size)

        var deletedCallback = false
        viewModel.deleteReminder(id, onSuccess = { deletedCallback = true })
        advanceUntilIdle()

        assertTrue(deletedCallback)
        assertTrue(viewModel.dashboardState.value.reminders.isEmpty())
        collectorJob.cancel()
    }

    @Test
    fun databaseErrors_areCapturedCleanlyWithoutCrashing() = runTest {
        val repository = TestReminderRepository(shouldThrowOnWrite = true, shouldFailFlow = true)
        val viewModel = ReminderViewModel(repository)

        val collectorJob = backgroundScope.launch {
            viewModel.dashboardState.collect {}
        }
        advanceUntilIdle()

        assertFalse(viewModel.dashboardState.value.isLoading)
        assertEquals("Simulated read failure", viewModel.dashboardState.value.errorMessage)

        val saveResult = viewModel.saveReminder(
            ReminderDraft(
                title = "Test",
                description = "Test desc",
                scheduledDate = LocalDate.of(2026, 12, 24),
                scheduledTime = LocalTime.of(12, 0),
                ringtone = RingtoneOption.CALLORA_DEFAULT,
            ),
        )
        assertTrue(saveResult.isFailure)
        assertNotNull(saveResult.exceptionOrNull())

        var deleteError: String? = null
        viewModel.deleteReminder(99L, onError = { deleteError = it })
        advanceUntilIdle()
        assertNotNull(deleteError)

        viewModel.clearError()
        advanceUntilIdle()
        assertNull(viewModel.dashboardState.value.errorMessage)
        collectorJob.cancel()
    }

    @Test
    fun saveEditDelete_schedulesCancelsAndReschedulesIndependently() = runTest {
        val repository = TestReminderRepository()
        val scheduler = RecordingAlarmScheduler()
        val triggerGuard = InMemoryAlarmTriggerGuard()
        val viewModel = ReminderViewModel(
            repository = repository,
            alarmScheduler = scheduler,
            triggerGuard = triggerGuard,
        )

        val firstDraft = ReminderDraft(
            title = "Morning Vitamins",
            description = "Take vitamin D.",
            scheduledDate = LocalDate.of(2026, 12, 29),
            scheduledTime = LocalTime.of(8, 0),
            ringtone = RingtoneOption.CALLORA_DEFAULT,
        )
        val secondDraft = ReminderDraft(
            title = "Afternoon Stretch",
            description = "Stretch for 5 minutes.",
            scheduledDate = LocalDate.of(2026, 12, 29),
            scheduledTime = LocalTime.of(15, 0),
            ringtone = RingtoneOption.GENTLE_CHIME,
        )

        val firstOutcome = viewModel.saveReminder(firstDraft, nowMillis = 1_000L).getOrThrow()
        val secondOutcome = viewModel.saveReminder(secondDraft, nowMillis = 2_000L).getOrThrow()

        assertTrue(firstOutcome.alarmResult is AlarmScheduleResult.ExactScheduled)
        assertTrue(secondOutcome.alarmResult is AlarmScheduleResult.ExactScheduled)
        assertEquals(2, scheduler.activeAlarms.size)
        assertEquals(firstDraft.toEpochMillis(), scheduler.activeAlarms[firstOutcome.reminderId])
        assertEquals(secondDraft.toEpochMillis(), scheduler.activeAlarms[secondOutcome.reminderId])

        // Edit first reminder -> cancels old alarm, clears trigger record, schedules new alarm
        triggerGuard.markTriggered(firstOutcome.reminderId, firstDraft.toEpochMillis())
        val updatedFirstDraft = firstDraft.copy(scheduledTime = LocalTime.of(9, 30))
        val editOutcome = viewModel.saveReminder(
            draft = updatedFirstDraft,
            editingReminderId = firstOutcome.reminderId,
            nowMillis = 3_000L,
        ).getOrThrow()

        assertEquals(firstOutcome.reminderId, editOutcome.reminderId)
        assertTrue(scheduler.cancelledIds.contains(firstOutcome.reminderId))
        assertFalse(triggerGuard.hasAlreadyTriggered(firstOutcome.reminderId, firstDraft.toEpochMillis()))
        assertEquals(updatedFirstDraft.toEpochMillis(), scheduler.activeAlarms[firstOutcome.reminderId])
        assertEquals(secondDraft.toEpochMillis(), scheduler.activeAlarms[secondOutcome.reminderId])

        // Delete first reminder -> cancels only its alarm, leaves second untouched
        viewModel.deleteReminder(firstOutcome.reminderId)
        advanceUntilIdle()
        assertFalse(scheduler.activeAlarms.containsKey(firstOutcome.reminderId))
        assertEquals(secondDraft.toEpochMillis(), scheduler.activeAlarms[secondOutcome.reminderId])
    }

    @Test
    fun saveReminder_whenDatabaseFails_doesNotScheduleAlarm() = runTest {
        val repository = TestReminderRepository(shouldThrowOnWrite = true)
        val scheduler = RecordingAlarmScheduler()
        val viewModel = ReminderViewModel(repository, scheduler)

        val result = viewModel.saveReminder(
            ReminderDraft(
                title = "Test",
                description = "Desc",
                scheduledDate = LocalDate.of(2026, 12, 29),
                scheduledTime = LocalTime.of(12, 0),
                ringtone = RingtoneOption.CALLORA_DEFAULT,
            ),
        )

        assertTrue(result.isFailure)
        assertTrue(scheduler.activeAlarms.isEmpty())
    }

    @Test
    fun saveReminder_reportsInexactFallbackAndSchedulingFailure() = runTest {
        val repository = TestReminderRepository()
        val inexactScheduler = RecordingAlarmScheduler(exactAllowed = false)
        val viewModelInexact = ReminderViewModel(repository, inexactScheduler)

        val draft = ReminderDraft(
            title = "Inexact Test",
            description = "Desc",
            scheduledDate = LocalDate.of(2026, 12, 29),
            scheduledTime = LocalTime.of(14, 0),
            ringtone = RingtoneOption.CALLORA_DEFAULT,
        )
        val inexactOutcome = viewModelInexact.saveReminder(draft).getOrThrow()
        assertTrue(inexactOutcome.alarmResult is AlarmScheduleResult.InexactFallbackScheduled)

        val failingScheduler = RecordingAlarmScheduler(
            forcedFailure = AlarmScheduleResult.Failed(
                reason = AlarmScheduleFailureReason.INVALID_TIME,
                message = "Time in past",
            ),
        )
        val viewModelFailing = ReminderViewModel(repository, failingScheduler)
        val failedOutcome = viewModelFailing.saveReminder(draft).getOrThrow()
        assertTrue(failedOutcome.alarmResult is AlarmScheduleResult.Failed)
    }

    private class RecordingAlarmScheduler(
        private val exactAllowed: Boolean = true,
        private val forcedFailure: AlarmScheduleResult.Failed? = null,
    ) : ReminderAlarmScheduler {
        val activeAlarms = mutableMapOf<Long, Long>()
        val cancelledIds = mutableListOf<Long>()

        override fun scheduleAlarm(reminderId: Long, triggerAtMillis: Long): AlarmScheduleResult {
            forcedFailure?.let { return it }
            activeAlarms[reminderId] = triggerAtMillis
            return if (exactAllowed) {
                AlarmScheduleResult.ExactScheduled(reminderId, triggerAtMillis)
            } else {
                AlarmScheduleResult.InexactFallbackScheduled(reminderId, triggerAtMillis)
            }
        }

        override fun cancelAlarm(reminderId: Long): Boolean {
            cancelledIds.add(reminderId)
            return activeAlarms.remove(reminderId) != null
        }

        override fun canScheduleExactAlarms(): Boolean = exactAllowed
    }

    private class InMemoryAlarmTriggerGuard : AlarmTriggerGuard {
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

    private class TestReminderRepository(
        private val shouldThrowOnWrite: Boolean = false,
        private val shouldFailFlow: Boolean = false,
    ) : ReminderRepository {

        private val items = MutableStateFlow<List<ReminderEntity>>(emptyList())
        private var nextId = 1L

        override fun observeAllReminders(): Flow<List<ReminderEntity>> =
            if (shouldFailFlow) {
                flow { throw IllegalStateException("Simulated read failure") }
            } else {
                items.map { list -> list.sortedBy { it.scheduledAt } }
            }

        override fun observeUpcomingReminders(): Flow<List<ReminderEntity>> =
            observeAllReminders().map { list ->
                list.filter { it.status == ReminderStatus.UPCOMING }
            }

        override suspend fun getAllReminders(): List<ReminderEntity> =
            items.value.sortedBy { it.scheduledAt }

        override suspend fun getReminderById(id: Long): ReminderEntity? =
            items.value.firstOrNull { it.id == id }

        override suspend fun insertReminder(reminder: ReminderEntity): Long {
            if (shouldThrowOnWrite) throw IllegalStateException("Simulated write failure")
            val id = nextId++
            items.value = items.value + reminder.copy(id = id)
            return id
        }

        override suspend fun updateReminder(reminder: ReminderEntity): Boolean {
            if (shouldThrowOnWrite) throw IllegalStateException("Simulated update failure")
            val exists = items.value.any { it.id == reminder.id }
            if (!exists) return false
            items.value = items.value.map { if (it.id == reminder.id) reminder else it }
            return true
        }

        override suspend fun deleteReminder(reminder: ReminderEntity): Boolean =
            deleteReminderById(reminder.id)

        override suspend fun deleteReminderById(id: Long): Boolean {
            if (shouldThrowOnWrite) throw IllegalStateException("Simulated delete failure")
            val before = items.value.size
            items.value = items.value.filterNot { it.id == id }
            return items.value.size < before
        }
    }
}
