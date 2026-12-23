package com.callora.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

/**
 * Singleton Room database for Callora.
 * Uses explicit versioning without destructive fallback so user reminders are never silently wiped.
 */
@Database(
    entities = [ReminderEntity::class],
    version = 1,
    exportSchema = false,
)
@TypeConverters(ReminderConverters::class)
abstract class CalloraDatabase : RoomDatabase() {

    abstract fun reminderDao(): ReminderDao

    companion object {
        private const val DATABASE_NAME = "callora_database"

        @Volatile
        private var instance: CalloraDatabase? = null

        fun getInstance(context: Context): CalloraDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    CalloraDatabase::class.java,
                    DATABASE_NAME,
                ).build().also { db ->
                    instance = db
                }
            }
    }
}
