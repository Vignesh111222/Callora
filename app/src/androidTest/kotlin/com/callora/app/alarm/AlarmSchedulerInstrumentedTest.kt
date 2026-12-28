package com.callora.app.alarm

import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AlarmSchedulerInstrumentedTest {

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun scheduleAndCancelAlarm_handlesMultipleRemindersIndependently() {
        var now = 1_000_000L
        val scheduler = AndroidReminderAlarmScheduler(context, clock = { now })

        val result1 = scheduler.scheduleAlarm(reminderId = 101L, triggerAtMillis = now + 120_000L)
        val result2 = scheduler.scheduleAlarm(reminderId = 102L, triggerAtMillis = now + 240_000L)

        assertFalse(result1 is AlarmScheduleResult.Failed)
        assertFalse(result2 is AlarmScheduleResult.Failed)

        assertTrue(scheduler.cancelAlarm(101L))
        assertFalse(scheduler.cancelAlarm(101L))
        assertTrue(scheduler.cancelAlarm(102L))
    }

    @Test
    fun scheduleAlarm_rejectsInvalidIdAndPastTime() {
        val now = 1_000_000L
        val scheduler = AndroidReminderAlarmScheduler(context, clock = { now })

        val invalidIdResult = scheduler.scheduleAlarm(reminderId = 0L, triggerAtMillis = now + 60_000L)
        assertTrue(invalidIdResult is AlarmScheduleResult.Failed)
        assertEquals(
            AlarmScheduleFailureReason.INVALID_REMINDER_ID,
            (invalidIdResult as AlarmScheduleResult.Failed).reason,
        )

        val pastTimeResult = scheduler.scheduleAlarm(reminderId = 10L, triggerAtMillis = now - 1_000L)
        assertTrue(pastTimeResult is AlarmScheduleResult.Failed)
        assertEquals(
            AlarmScheduleFailureReason.INVALID_TIME,
            (pastTimeResult as AlarmScheduleResult.Failed).reason,
        )
    }

    @Test
    fun ensureReminderChannel_createsNotificationChannel() {
        NotificationHelper.ensureReminderChannel(context)
        val manager = context.getSystemService(NotificationManager::class.java)
        val channel = manager.getNotificationChannel(NotificationHelper.REMINDER_CHANNEL_ID)
        assertNotNull(channel)
        assertEquals(NotificationManager.IMPORTANCE_HIGH, channel.importance)
    }
}
