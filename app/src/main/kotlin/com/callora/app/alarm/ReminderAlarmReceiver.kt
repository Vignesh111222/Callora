package com.callora.app.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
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
        val action = intent?.action ?: return
        val reminderId = intent.getLongExtra(
            AndroidReminderAlarmScheduler.EXTRA_REMINDER_ID,
            AndroidReminderAlarmScheduler.INVALID_REMINDER_ID,
        )

        if (action == NotificationHelper.ACTION_DISMISS_RINGING) {
            if (reminderId <= 0L || CalloraRingtoneController.isPlayingFor(reminderId)) {
                CalloraRingtoneController.stop()
            }
            return
        }

        if (action != AndroidReminderAlarmScheduler.ACTION_TRIGGER_REMINDER) {
            return
        }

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
                        val posted = NotificationHelper.showIncomingCallNotification(appContext, reminder)
                        if (posted) {
                            CalloraRingtoneController.start(
                                context = appContext,
                                reminderId = reminder.id,
                                ringtoneUri = reminder.ringtoneUri,
                            )
                        }
                        posted
                    },
                    log = { message -> Log.i(TAG, message) },
                )
                handler.handleAlarm(reminderId)
            } catch (e: Exception) {
                Log.e(TAG, "Error handling alarm for reminderId=$reminderId", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "CalloraAlarmReceiver"
    }
}
