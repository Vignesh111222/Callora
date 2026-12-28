# Day 05 — Android Alarm Scheduling System

**Date:** December 28, 2026

## 1. Today's Goal

Build Callora's native Android **alarm scheduling system** so that whenever a user creates or edits a reminder, Android schedules a real system alarm for that exact date and time, triggers Callora's `BroadcastReceiver` even when the app is closed, and displays a basic notification (temporary for Day 05 until the incoming-call screen arrives in a later milestone).

## 2. What an Android Alarm Is

An **Android alarm** is a wake-up ticket managed by the Android operating system itself—not by your app's UI. Unlike a timer inside a screen (`Handler` or `delay`), which dies as soon as you close the app, an Android alarm lives inside the system's alarm service so Android can wake Callora up at the right moment even if Callora is completely closed.

## 3. What AlarmManager Does

**`AlarmManager`** is the built-in Android system service responsible for scheduling, updating, and cancelling alarms.

In Callora, `AndroidReminderAlarmScheduler` uses `AlarmManager` with `RTC_WAKEUP`:
- On **Android 12 (API 31) and newer**, it checks `alarmManager.canScheduleExactAlarms()`. If allowed, it calls `setExactAndAllowWhileIdle(...)`. If exact alarm permission is denied, it falls back safely to `setAndAllowWhileIdle(...)` (inexact alarm) and informs the user.
- On **Android 11 (API 30) and older**, no special exact-alarm permission is required, so it schedules directly with `setExactAndAllowWhileIdle(...)`.

## 4. What BroadcastReceiver Does

A **`BroadcastReceiver`** is an Android component that listens for system or app broadcast messages—even when the app's UI is not open.

In Callora, `ReminderAlarmReceiver` is registered in `AndroidManifest.xml` (`android:exported="false"`). When the scheduled time arrives, `AlarmManager` sends a broadcast `Intent` to `ReminderAlarmReceiver.onReceive(...)`. Because `onReceive` runs on the main thread, Callora uses `goAsync()` and a background coroutine (`Dispatchers.IO`) to:
1. Extract the `reminderId` from the `Intent`.
2. Load the reminder from Room (`CalloraDatabase`).
3. Verify the reminder still exists and has status `UPCOMING`.
4. Confirm the scheduled time has arrived (with a small 30-second jitter tolerance).
5. Check `SharedPreferencesAlarmTriggerGuard` so duplicate broadcasts cannot trigger twice.
6. Show a basic notification via `NotificationHelper`.

## 5. What PendingIntent Means

A **`PendingIntent`** is a wrapped `Intent` token that you hand to another system service (like `AlarmManager`) so that service can execute your `Intent` later with your app's identity.

In Callora, each reminder gets its own unique `PendingIntent` built from:
- Request code: `reminderId.hashCode()`
- Action: `com.callora.app.action.TRIGGER_REMINDER`
- Data URI: `callora://reminder/<reminderId>`
- Flags: `PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE`

Using a unique data URI and `FLAG_UPDATE_CURRENT` ensures that scheduling one reminder never overwrites another reminder, and cancelling or editing a reminder finds the exact matching `PendingIntent` using `FLAG_NO_CREATE`.

## 6. How Callora Schedules an Alarm

1. The user fills out **Create Reminder** and taps **Save Reminder**.
2. `ReminderViewModel.saveReminder(...)` saves the reminder into Room first and gets back the unique database `id`.
3. Only after Room succeeds does `ReminderViewModel` call `alarmScheduler.scheduleAlarm(id, scheduledAt)`.
4. `MainNavigation` inspects the returned `AlarmScheduleResult` (`ExactScheduled`, `InexactFallbackScheduled`, or `Failed`) and shows an accurate `Snackbar` message.

## 7. How an Alarm Triggers a Notification

When `ReminderAlarmHandler` confirms the reminder is valid and due, `NotificationHelper.showReminderNotification(...)`:
- Creates the `callora_reminder_alarms` `NotificationChannel` (`IMPORTANCE_HIGH`) on Android 8.0+.
- Checks `POST_NOTIFICATIONS` permission on Android 13+.
- Displays a notification with the **Callora** app name, reminder title, short description, `ic_bell` icon, and a tap `PendingIntent` that opens `MainActivity` directly to that reminder's details/edit screen.

*(Note: This notification is temporary for Day 05. The simulated incoming-call screen, ringtone playback, and Answer/Snooze buttons will be built in future milestones.)*

## 8. How Editing and Deleting Reminders Affect Alarms

- **Editing:** `ReminderViewModel.saveReminder(..., editingReminderId)` cancels the previous alarm (`cancelAlarm(id)`), clears any old trigger guard record, saves the updated reminder in Room, and schedules a new alarm for the updated date and time.
- **Deleting:** `ReminderViewModel.deleteReminder(id)` cancels the reminder's alarm (`cancelAlarm(id)`), clears its trigger record, and deletes its row from Room—leaving all other reminders untouched.

## 9. Android Permissions and Limitations

- **`SCHEDULE_EXACT_ALARM` (Android 12+ / API 31+):** Users can revoke exact alarm permission in system Settings. Callora checks `canScheduleExactAlarms()`, shows a banner on the Home screen with an **Allow** button that opens `Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM`, and falls back to `setAndAllowWhileIdle(...)` when exact alarms are disallowed.
- **`POST_NOTIFICATIONS` (Android 13+ / API 33+):** Callora requests notification permission when saving a reminder and shows a Home screen banner if denied, explaining that reminder alerts cannot appear without it.
- **Device & background limits:** Android battery optimization / Doze mode and OEM task killers can delay inexact alarms, and Android restricts launching full-screen activities directly from the background. Also, alarms do not yet survive a full device reboot (planned for Day 06).

## 10. Files Created and Modified

**Created:**
- `app/src/main/kotlin/com/callora/app/alarm/AlarmScheduleResult.kt` — Result types for exact, inexact fallback, and failed scheduling.
- `app/src/main/kotlin/com/callora/app/alarm/AlarmPermissionHelper.kt` — Version-aware checks and Settings intents for exact alarms and notifications.
- `app/src/main/kotlin/com/callora/app/alarm/ReminderAlarmScheduler.kt` — `ReminderAlarmScheduler` interface and `AndroidReminderAlarmScheduler`.
- `app/src/main/kotlin/com/callora/app/alarm/NotificationHelper.kt` — Notification channel creation and Day 05 reminder notification builder.
- `app/src/main/kotlin/com/callora/app/alarm/ReminderAlarmHandler.kt` — Testable receiver verification logic and `SharedPreferencesAlarmTriggerGuard`.
- `app/src/main/kotlin/com/callora/app/alarm/ReminderAlarmReceiver.kt` — `BroadcastReceiver` using `goAsync()` and `Dispatchers.IO`.
- `app/src/test/kotlin/com/callora/app/alarm/ReminderAlarmHandlerTest.kt` — 7 unit tests for receiver validation, duplicate prevention, and permission checks.
- `app/src/androidTest/kotlin/com/callora/app/alarm/AlarmSchedulerInstrumentedTest.kt` — Instrumented tests for `AlarmManager` scheduling/cancellation and notification channel creation.
- `development-diary/Day-05/progress.md` — This development diary.

**Modified:**
- `app/src/main/AndroidManifest.xml` — Added `SCHEDULE_EXACT_ALARM`, `POST_NOTIFICATIONS`, and `ReminderAlarmReceiver`.
- `app/src/main/kotlin/com/callora/app/ui/reminders/ReminderViewModel.kt` — Integrated `ReminderAlarmScheduler` and `AlarmTriggerGuard` into save, edit, and delete flows (`SaveReminderOutcome`).
- `app/src/main/kotlin/com/callora/app/ui/home/HomeScreen.kt` — Added `PermissionWarningBanner` for exact alarm and notification permissions.
- `app/src/main/kotlin/com/callora/app/MainActivity.kt` — Extracted `reminderId` from notification tap intents (`onCreate` and `onNewIntent`).
- `app/src/main/kotlin/com/callora/app/Navigation.kt` — Wired `AndroidReminderAlarmScheduler`, lifecycle permission refresh, runtime notification permission request, notification tap navigation, and scheduling feedback snackbars.
- `app/src/main/res/values/strings.xml` — Added notification channel, permission banner, and scheduling feedback strings.
- `app/src/test/kotlin/com/callora/app/ui/reminders/ReminderViewModelTest.kt` — Updated existing tests for `SaveReminderOutcome` and added 3 alarm integration tests.

## 11. Tests Performed and Actual Results

- **Gradle Build & Test (`.\gradlew.bat testDebugUnitTest compileDebugAndroidTestKotlin assembleDebug --no-daemon`):** **PASSED** (`BUILD SUCCESSFUL in 45s`, 0 errors, 0 Kotlin warnings).
- **Local JVM Unit Tests (`testDebugUnitTest`):** **25 tests total, 25 passed, 0 failed, 0 skipped**:
  - `ReminderAlarmHandlerTest`: 7 passed (`0.217s`) — invalid ID, missing reminder, completed reminder, future scheduled time, valid trigger + duplicate block, rescheduled reminder, notification permission denied.
  - `ReminderViewModelTest`: 7 passed (`0.143s`) — sorting, edit round-trip, delete, DB error handling, independent multi-reminder scheduling/edit/delete, DB failure prevents scheduling, inexact fallback & failure reporting.
  - `CreateReminderValidationTest`: 9 passed (`0.03s`).
  - `HomeUiModelsTest`: 2 passed (`0.001s`).
- **Instrumented Tests (`compileDebugAndroidTestKotlin`):** Compiled cleanly (`AlarmSchedulerInstrumentedTest`, `ReminderDaoTest`, `CreateReminderScreenTest`, `HomeScreenTest`).
- **Physical Device / Emulator Tests:** **Not executed on a live device** (`adb.exe devices` showed no attached device or emulator). Waiting until a future minute after closing the app, tapping the notification, and toggling Android 12+/13+ system permissions require manual verification on a phone or emulator.

## 12. Problems Encountered

- No Android phone or emulator was connected via `adb`, so live `AlarmManager` wakeup timing and OS permission dialogs could not be executed in this environment.

## 13. Solutions Implemented

- Separated receiver verification (`ReminderAlarmHandler`) and scheduler abstraction (`ReminderAlarmScheduler`) from Android framework singletons so all business rules, duplicate-trigger guards, edit/delete cancellation, and error paths could be thoroughly tested in JVM unit tests, while `AlarmSchedulerInstrumentedTest` covers `PendingIntent` and `NotificationChannel` behavior on Android.

## 14. Incomplete Features

- **Boot & time-change alarm recovery:** If the phone reboots, `AlarmManager` clears scheduled alarms (planned for Day 06).
- **Simulated incoming-call screen, ringtone playback, and Answer/Snooze actions:** Planned for future milestones.

## 15. What I Learned Today

- Why `AlarmManager` + `PendingIntent` + `BroadcastReceiver` are needed instead of in-memory timers when an app is closed.
- How `PendingIntent` identity (request code + data URI + flags) prevents duplicate alarms and lets Callora cancel or update a specific reminder cleanly.
- Why Android 12+ restricts exact alarms and Android 13+ requires runtime notification permission, and how to handle denials gracefully without crashing.
- Why `BroadcastReceiver` must use `goAsync()` and coroutines for Room database queries instead of blocking the main thread.

## 16. Day-06 Objective: Alarm Recovery and Reliability

On **Day 06**, implement **alarm recovery and reliability** (`BOOT_COMPLETED`, time/timezone changes, and rescheduling missed or upcoming alarms from Room) so scheduled reminders survive device restarts and system clock changes.
