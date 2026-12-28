package com.callora.app.data.repository

import com.callora.app.data.local.ReminderDao
import com.callora.app.data.local.ReminderEntity
import com.callora.app.data.local.ReminderStatus
import kotlinx.coroutines.flow.Flow

/**
 * Abstraction over reminder persistence so ViewModels stay decoupled from Room internals
 * and can be unit-tested cleanly.
 */
interface ReminderRepository {
    fun observeAllReminders(): Flow<List<ReminderEntity>>
    fun observeUpcomingReminders(): Flow<List<ReminderEntity>>
    suspend fun getAllReminders(): List<ReminderEntity>
    suspend fun getReminderById(id: Long): ReminderEntity?
    suspend fun insertReminder(reminder: ReminderEntity): Long
    suspend fun updateReminder(reminder: ReminderEntity): Boolean
    suspend fun deleteReminder(reminder: ReminderEntity): Boolean
    suspend fun deleteReminderById(id: Long): Boolean
}

/**
 * Production repository backed by Callora's Room [ReminderDao].
 */
class RoomReminderRepository(
    private val reminderDao: ReminderDao,
) : ReminderRepository {

    override fun observeAllReminders(): Flow<List<ReminderEntity>> =
        reminderDao.observeAllReminders()

    override fun observeUpcomingReminders(): Flow<List<ReminderEntity>> =
        reminderDao.observeRemindersByStatus(ReminderStatus.UPCOMING)

    override suspend fun getAllReminders(): List<ReminderEntity> =
        reminderDao.getAllReminders()

    override suspend fun getReminderById(id: Long): ReminderEntity? =
        reminderDao.getReminderById(id)

    override suspend fun insertReminder(reminder: ReminderEntity): Long =
        reminderDao.insertReminder(reminder)

    override suspend fun updateReminder(reminder: ReminderEntity): Boolean =
        reminderDao.updateReminder(reminder) > 0

    override suspend fun deleteReminder(reminder: ReminderEntity): Boolean =
        reminderDao.deleteReminder(reminder) > 0

    override suspend fun deleteReminderById(id: Long): Boolean =
        reminderDao.deleteReminderById(id) > 0
}
