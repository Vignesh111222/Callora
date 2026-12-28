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
 * Restores eligible reminder alarms from Room after device reboots, system clock changes,
 * timezone changes, or app updates.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action !in SUPPORTED_ACTIONS) {
            return
        }

        val appContext = context.applicationContext
        val pendingResult = goAsync()

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val database = CalloraDatabase.getInstance(appContext)
                val repository = RoomReminderRepository(database.reminderDao())
                val scheduler = AndroidReminderAlarmScheduler(appContext)
                val triggerGuard = SharedPreferencesAlarmTriggerGuard(appContext)
                val coordinator = AlarmRecoveryCoordinator(
                    repository = repository,
                    scheduler = scheduler,
                    triggerGuard = triggerGuard,
                    log = { message -> Log.i(TAG, message) },
                )
                coordinator.recoverAlarms(reason = action)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to recover alarms for action=$action", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "CalloraBootReceiver"

        private val SUPPORTED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
        )
    }
}
