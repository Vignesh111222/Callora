package com.callora.app.data.local

import androidx.room.TypeConverter

/**
 * Room type converters for storing [ReminderStatus] safely as text.
 */
class ReminderConverters {

    @TypeConverter
    fun fromReminderStatus(status: ReminderStatus): String = status.name

    @TypeConverter
    fun toReminderStatus(value: String): ReminderStatus =
        ReminderStatus.entries.firstOrNull { it.name == value } ?: ReminderStatus.UPCOMING
}
