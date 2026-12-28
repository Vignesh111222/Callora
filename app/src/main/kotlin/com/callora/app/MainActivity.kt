package com.callora.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.callora.app.alarm.AndroidReminderAlarmScheduler
import com.callora.app.ui.theme.CalloraTheme

class MainActivity : ComponentActivity() {

  private var pendingReminderId by mutableStateOf<Long?>(null)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    pendingReminderId = extractReminderId(intent)

    enableEdgeToEdge()
    setContent {
      CalloraTheme {
        Surface(
          modifier = Modifier.fillMaxSize(),
          color = MaterialTheme.colorScheme.background,
        ) {
          MainNavigation(
            initialReminderId = pendingReminderId,
            onConsumeInitialReminderId = { pendingReminderId = null },
          )
        }
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    val tappedId = extractReminderId(intent)
    if (tappedId != null) {
      pendingReminderId = tappedId
    }
  }

  private fun extractReminderId(intent: Intent?): Long? {
    val id = intent?.getLongExtra(
      AndroidReminderAlarmScheduler.EXTRA_REMINDER_ID,
      AndroidReminderAlarmScheduler.INVALID_REMINDER_ID,
    ) ?: AndroidReminderAlarmScheduler.INVALID_REMINDER_ID
    return id.takeIf { it > 0L }
  }
}
