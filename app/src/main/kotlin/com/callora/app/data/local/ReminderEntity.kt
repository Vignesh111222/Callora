package com.callora.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Room database entity representing a persisted Callora reminder.
 * Timestamps are stored as UTC epoch milliseconds for consistent sorting and future alarm scheduling.
 */
@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val description: String,
    val scheduledAt: Long,
    val ringtoneUri: String? = null,
    val status: ReminderStatus = ReminderStatus.UPCOMING,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null,
    val snoozedUntil: Long? = null,
)
