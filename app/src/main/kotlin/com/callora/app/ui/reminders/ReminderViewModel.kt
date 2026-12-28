package com.callora.app.ui.reminders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.callora.app.alarm.AlarmScheduleResult
import com.callora.app.alarm.AlarmTriggerGuard
import com.callora.app.alarm.NoOpReminderAlarmScheduler
import com.callora.app.alarm.ReminderAlarmScheduler
import com.callora.app.data.local.ReminderEntity
import com.callora.app.data.local.ReminderStatus
import com.callora.app.data.repository.ReminderRepository
import com.callora.app.ui.create.ReminderDraft
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Reactive UI state for the Callora reminder dashboard backed by Room.
 */
data class ReminderDashboardUiState(
    val isLoading: Boolean = true,
    val reminders: List<ReminderEntity> = emptyList(),
    val errorMessage: String? = null,
)

/**
 * Result of saving or updating a reminder in Room and scheduling its alarm.
 */
data class SaveReminderOutcome(
    val reminderId: Long,
    val alarmResult: AlarmScheduleResult,
)

/**
 * Coordinates reminder persistence, alarm scheduling, loading, editing, and deletion
 * between UI, [ReminderRepository], and [ReminderAlarmScheduler].
 */
class ReminderViewModel(
    private val repository: ReminderRepository,
    private val alarmScheduler: ReminderAlarmScheduler = NoOpReminderAlarmScheduler,
    private val triggerGuard: AlarmTriggerGuard? = null,
) : ViewModel() {

    private val operationError = MutableStateFlow<String?>(null)

    val dashboardState: StateFlow<ReminderDashboardUiState> = combine(
        repository.observeAllReminders()
            .catch { throwable ->
                if (throwable is CancellationException) throw throwable
                operationError.value = throwable.localizedMessage ?: "Failed to load reminders."
                emit(emptyList())
            },
        operationError,
    ) { entities, error ->
        ReminderDashboardUiState(
            isLoading = false,
            reminders = entities,
            errorMessage = error,
        )
    }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ReminderDashboardUiState(isLoading = true),
        )

    /**
     * Inserts a new reminder or updates an existing one in Room, then schedules its alarm.
     * Returns [Result.success] only after the database operation completes.
     */
    suspend fun saveReminder(
        draft: ReminderDraft,
        editingReminderId: Long? = null,
        nowMillis: Long = System.currentTimeMillis(),
    ): Result<SaveReminderOutcome> {
        return try {
            if (editingReminderId == null) {
                val entity = ReminderEntity(
                    title = draft.title,
                    description = draft.description,
                    scheduledAt = draft.toEpochMillis(),
                    ringtoneUri = draft.ringtone.id,
                    status = ReminderStatus.UPCOMING,
                    createdAt = nowMillis,
                    updatedAt = nowMillis,
                )
                val insertedId = repository.insertReminder(entity)
                val alarmResult = alarmScheduler.scheduleAlarm(insertedId, entity.scheduledAt)
                operationError.value = null
                Result.success(SaveReminderOutcome(reminderId = insertedId, alarmResult = alarmResult))
            } else {
                val existing = repository.getReminderById(editingReminderId)
                    ?: return Result.failure(IllegalStateException("Reminder not found."))
                alarmScheduler.cancelAlarm(editingReminderId)
                triggerGuard?.clearTriggerRecord(editingReminderId)
                val updated = existing.copy(
                    title = draft.title,
                    description = draft.description,
                    scheduledAt = draft.toEpochMillis(),
                    ringtoneUri = draft.ringtone.id,
                    status = ReminderStatus.UPCOMING,
                    completedAt = null,
                    snoozedUntil = null,
                    updatedAt = nowMillis,
                )
                val wasUpdated = repository.updateReminder(updated)
                if (wasUpdated) {
                    val alarmResult = alarmScheduler.scheduleAlarm(editingReminderId, updated.scheduledAt)
                    operationError.value = null
                    Result.success(
                        SaveReminderOutcome(reminderId = editingReminderId, alarmResult = alarmResult),
                    )
                } else {
                    Result.failure(IllegalStateException("Failed to update reminder."))
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val message = e.localizedMessage ?: "Unable to save reminder."
            operationError.value = message
            Result.failure(e)
        }
    }

    /**
     * Loads a single reminder by ID for editing.
     */
    suspend fun getReminderById(id: Long): Result<ReminderEntity> {
        return try {
            val entity = repository.getReminderById(id)
            if (entity != null) {
                Result.success(entity)
            } else {
                Result.failure(IllegalStateException("Reminder not found."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Cancels any scheduled alarm and deletes a reminder by ID after user confirmation.
     */
    fun deleteReminder(
        id: Long,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {},
    ) {
        viewModelScope.launch {
            try {
                alarmScheduler.cancelAlarm(id)
                triggerGuard?.clearTriggerRecord(id)
                val deleted = repository.deleteReminderById(id)
                if (deleted) {
                    operationError.value = null
                    onSuccess()
                } else {
                    val message = "Reminder could not be found."
                    operationError.value = message
                    onError(message)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val message = e.localizedMessage ?: "Unable to delete reminder."
                operationError.value = message
                onError(message)
            }
        }
    }

    fun clearError() {
        operationError.value = null
    }

    companion object {
        fun factory(
            repository: ReminderRepository,
            alarmScheduler: ReminderAlarmScheduler = NoOpReminderAlarmScheduler,
            triggerGuard: AlarmTriggerGuard? = null,
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    if (modelClass.isAssignableFrom(ReminderViewModel::class.java)) {
                        return ReminderViewModel(
                            repository = repository,
                            alarmScheduler = alarmScheduler,
                            triggerGuard = triggerGuard,
                        ) as T
                    }
                    throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
                }
            }
    }
}
