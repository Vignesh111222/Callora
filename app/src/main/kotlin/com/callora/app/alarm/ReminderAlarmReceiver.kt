package com.callora.app.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.callora.app.data.local.CalloraDatabase
import com.callora.app.data.repository.RoomReminderRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Receives scheduled reminder alarm broadcasts from Android's [android.app.AlarmManager],
 * verifies the reminder in Room on a background coroutine, and triggers a notification.
 */
class ReminderAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != AndroidReminderAlarmScheduler.ACTION_TRIGGER_REMINDER) {
            return
        }

        val reminderId = intent.getLongExtra(
            AndroidReminderAlarmScheduler.EXTRA_REMINDER_ID,
            AndroidReminderAlarmScheduler.INVALID_REMINDER_ID,
        )
        if (reminderId <= 0L) {
            return
        }

        val appContext = context.applicationContext
        val pendingResult = goAsync()

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val database = CalloraDatabase.getInstance(appContext)
                val repository = RoomReminderRepository(database.reminderDao())
                val triggerGuard = SharedPreferencesAlarmTriggerGuard(appContext)
                val handler = ReminderAlarmHandler(
                    repository = repository,
                    triggerGuard = triggerGuard,
                    showNotification = { reminder ->
                        NotificationHelper.showReminderNotification(appContext, reminder)
                    },
                )
                handler.handleAlarm(reminderId)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
