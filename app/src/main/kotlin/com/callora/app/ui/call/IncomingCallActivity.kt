package com.callora.app.ui.call

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.text.format.DateFormat
import android.util.Log
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.callora.app.R
import com.callora.app.alarm.AlarmScheduleResult
import com.callora.app.alarm.AndroidReminderAlarmScheduler
import com.callora.app.alarm.CalloraRingtoneController
import com.callora.app.alarm.IncomingCallActionProcessor
import com.callora.app.alarm.IncomingCallActionResult
import com.callora.app.alarm.NotificationHelper
import com.callora.app.alarm.SharedPreferencesAlarmTriggerGuard
import com.callora.app.data.local.CalloraDatabase
import com.callora.app.data.local.ReminderStatus
import com.callora.app.data.repository.RoomReminderRepository
import com.callora.app.ui.home.toUiModel
import com.callora.app.ui.theme.CalloraTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Full-screen simulated incoming-call Activity launched by [NotificationHelper]'s
 * full-screen intent or notification tap when a reminder alarm triggers.
 */
class IncomingCallActivity : ComponentActivity() {

    private var activeReminderId by mutableStateOf(AndroidReminderAlarmScheduler.INVALID_REMINDER_ID)

    private val actionProcessor by lazy {
        val appContext = applicationContext
        val repository = RoomReminderRepository(
            CalloraDatabase.getInstance(appContext).reminderDao(),
        )
        IncomingCallActionProcessor(
            repository = repository,
            alarmScheduler = AndroidReminderAlarmScheduler(appContext),
            triggerGuard = SharedPreferencesAlarmTriggerGuard(appContext),
            stopRingtone = { CalloraRingtoneController.stop() },
            cancelNotification = { id -> NotificationHelper.cancelIncomingCallNotification(appContext, id) },
            log = { message -> Log.i(TAG, message) },
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureLockScreenBehavior()
        enableEdgeToEdge()

        activeReminderId = extractReminderId(intent)
        if (activeReminderId <= 0L) {
            CalloraRingtoneController.stop()
            finish()
            return
        }

        setContent {
            var uiState by remember { mutableStateOf<IncomingCallUiState?>(null) }
            var isProcessingAction by remember { mutableStateOf(false) }
            val scope = rememberCoroutineScope()
            val currentId = activeReminderId

            LaunchedEffect(currentId) {
                if (currentId <= 0L) {
                    CalloraRingtoneController.stop()
                    finish()
                    return@LaunchedEffect
                }
                val reminder = withContext(Dispatchers.IO) {
                    CalloraDatabase.getInstance(applicationContext)
                        .reminderDao()
                        .getReminderById(currentId)
                }
                if (reminder == null ||
                    (reminder.status != ReminderStatus.UPCOMING && reminder.status != ReminderStatus.SNOOZED)
                ) {
                    NotificationHelper.cancelIncomingCallNotification(applicationContext, currentId)
                    CalloraRingtoneController.stop()
                    finish()
                    return@LaunchedEffect
                }

                val is24Hour = DateFormat.is24HourFormat(applicationContext)
                val mapped = reminder.toUiModel(is24Hour = is24Hour)
                uiState = IncomingCallUiState(
                    reminderId = reminder.id,
                    title = reminder.title,
                    description = reminder.description,
                    scheduledTimeLabel = "${mapped.scheduledTime} · ${mapped.scheduledDateLabel}",
                )
                CalloraRingtoneController.start(
                    context = applicationContext,
                    reminderId = reminder.id,
                    ringtoneUri = reminder.ringtoneUri,
                )
            }

            CalloraTheme(darkTheme = true) {
                val state = uiState
                if (state == null) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                } else {
                    IncomingCallScreen(
                        uiState = state,
                        isProcessingAction = isProcessingAction,
                        onAnswerClick = {
                            if (isProcessingAction) return@IncomingCallScreen
                            isProcessingAction = true
                            scope.launch {
                                val result = withContext(NonCancellable + Dispatchers.IO) {
                                    actionProcessor.answerReminder(state.reminderId)
                                }
                                showFeedbackForResult(result)
                                finish()
                            }
                        },
                        onSnoozeClick = { durationMinutes ->
                            if (isProcessingAction) return@IncomingCallScreen
                            isProcessingAction = true
                            scope.launch {
                                val result = withContext(NonCancellable + Dispatchers.IO) {
                                    actionProcessor.snoozeReminder(state.reminderId, durationMinutes)
                                }
                                showFeedbackForResult(result)
                                finish()
                            }
                        },
                        onDismissClick = {
                            if (isProcessingAction) return@IncomingCallScreen
                            isProcessingAction = true
                            scope.launch {
                                val result = withContext(NonCancellable + Dispatchers.IO) {
                                    actionProcessor.dismissReminder(state.reminderId)
                                }
                                showFeedbackForResult(result)
                                finish()
                            }
                        },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val newId = extractReminderId(intent)
        if (newId > 0L) {
            activeReminderId = newId
        }
    }

    override fun onDestroy() {
        if (isFinishing) {
            CalloraRingtoneController.stop()
        }
        super.onDestroy()
    }

    private fun showFeedbackForResult(result: IncomingCallActionResult) {
        val message = when (result) {
            is IncomingCallActionResult.Answered ->
                getString(R.string.incoming_call_answered_note)
            is IncomingCallActionResult.Snoozed -> {
                if (result.alarmResult is AlarmScheduleResult.ExactScheduled) {
                    getString(R.string.incoming_call_snoozed_note, result.durationMinutes)
                } else {
                    getString(R.string.incoming_call_snoozed_alarm_warning, result.durationMinutes)
                }
            }
            is IncomingCallActionResult.Dismissed ->
                getString(R.string.incoming_call_dismissed_note)
            is IncomingCallActionResult.AlreadyHandled,
            is IncomingCallActionResult.AlreadyInProgress,
            -> null
            is IncomingCallActionResult.InvalidReminderId,
            is IncomingCallActionResult.ReminderNotFound,
            is IncomingCallActionResult.Failed,
            -> getString(R.string.incoming_call_action_error)
        }
        if (message != null) {
            Toast.makeText(applicationContext, message, Toast.LENGTH_SHORT).show()
        }
    }

    @Suppress("DEPRECATION")
    private fun configureLockScreenBehavior() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
            )
        }
    }

    private fun extractReminderId(intent: Intent?): Long =
        intent?.getLongExtra(
            AndroidReminderAlarmScheduler.EXTRA_REMINDER_ID,
            AndroidReminderAlarmScheduler.INVALID_REMINDER_ID,
        ) ?: AndroidReminderAlarmScheduler.INVALID_REMINDER_ID

    companion object {
        private const val TAG = "CalloraIncomingCall"
    }
}
