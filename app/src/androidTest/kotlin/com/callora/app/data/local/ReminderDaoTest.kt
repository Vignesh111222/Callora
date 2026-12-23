package com.callora.app.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Instrumented Room persistence tests for [CalloraDatabase] and [ReminderDao]. */
@RunWith(AndroidJUnit4::class)
class ReminderDaoTest {

    private lateinit var database: CalloraDatabase
    private lateinit var reminderDao: ReminderDao

    @Before
    fun createDb() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, CalloraDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        reminderDao = database.reminderDao()
    }

    @After
    fun closeDb() {
        database.close()
    }

    @Test
    fun insertUpdateDeleteAndSort_persistsAcrossQueries() = runTest {
        val laterId = reminderDao.insertReminder(
            ReminderEntity(
                title = "Evening Walk",
                description = "Walk for 15 minutes.",
                scheduledAt = 2_000_000L,
                ringtoneUri = "gentle_chime",
                status = ReminderStatus.UPCOMING,
            ),
        )
        val earlierId = reminderDao.insertReminder(
            ReminderEntity(
                title = "Drink Water",
                description = "Drink a glass of water.",
                scheduledAt = 1_000_000L,
                ringtoneUri = "callora_default",
                status = ReminderStatus.UPCOMING,
            ),
        )

        val allSorted = reminderDao.observeAllReminders().first()
        assertEquals(2, allSorted.size)
        assertEquals(earlierId, allSorted[0].id)
        assertEquals(laterId, allSorted[1].id)

        val loaded = reminderDao.getReminderById(earlierId)
        assertNotNull(loaded)
        assertEquals("Drink Water", loaded?.title)

        val updated = loaded!!.copy(
            title = "Drink Warm Water",
            status = ReminderStatus.SNOOZED,
            snoozedUntil = 1_500_000L,
        )
        assertEquals(1, reminderDao.updateReminder(updated))
        val reloaded = reminderDao.getReminderById(earlierId)
        assertEquals("Drink Warm Water", reloaded?.title)
        assertEquals(ReminderStatus.SNOOZED, reloaded?.status)

        assertEquals(1, reminderDao.deleteReminderById(earlierId))
        assertNull(reminderDao.getReminderById(earlierId))
        assertEquals(1, reminderDao.deleteReminderById(laterId))
        assertTrue(reminderDao.observeAllReminders().first().isEmpty())
    }
}
