# Day 06 — Alarm Reliability and Recovery

**Date:** December 28, 2026

## 1. Today's Objective

Make Callora's alarm scheduling system reliable across device restarts, reminder edits/deletes, and system clock or timezone changes—while keeping the temporary Day 05 notification experience unchanged until Day 07.

## 2. Features Implemented

1. **Reboot & System-Event Recovery (`BootReceiver` + `AlarmRecoveryCoordinator`):**
   - Added `RECEIVE_BOOT_COMPLETED` permission and registered `BootReceiver` in `AndroidManifest.xml` for `BOOT_COMPLETED`, `TIME_SET`, `TIMEZONE_CHANGED`, and `MY_PACKAGE_REPLACED`.
   - Added `getAllReminders()` to `ReminderDao` and `ReminderRepository` so recovery reads directly from Room (the single source of truth).
   - Restores only eligible future reminders (`UPCOMING` using `scheduledAt`, and `SNOOZED` using `snoozedUntil ?: scheduledAt`).
   - Cancels and skips `COMPLETED`, `DISMISSED`, and `MISSED` reminders, skips past reminders, and skips already-triggered reminders.
2. **Snoozed & Status Safety (`ReminderAlarmHandler`):**
   - Updated `ReminderAlarmHandler` to support `SNOOZED` reminders using `snoozedUntil ?: scheduledAt` while blocking `COMPLETED`, `DISMISSED`, and `MISSED` reminders from triggering.
   - Prevents duplicate triggers for both `UPCOMING` and `SNOOZED` reminders using `SharedPreferencesAlarmTriggerGuard`.
3. **Structured Error & Debug Logging:**
   - Added `Log` output across `AndroidReminderAlarmScheduler`, `ReminderAlarmReceiver`, `ReminderAlarmHandler`, `BootReceiver`, and `AlarmRecoveryCoordinator` so scheduling failures, skipped records, and permission fallbacks are visible in Logcat.

## 3. How BootReceiver Works

When Android finishes booting (`ACTION_BOOT_COMPLETED`), `AlarmManager` has cleared all alarms from before the power-off. Android sends the `BOOT_COMPLETED` broadcast to `BootReceiver.onReceive(...)`. `BootReceiver` calls `goAsync()` and runs `AlarmRecoveryCoordinator.recoverAlarms(...)` on `Dispatchers.IO` so database work never blocks the main thread.

## 4. How Alarms Are Restored After Restarting

`AlarmRecoveryCoordinator`:
1. Reads all reminders from Room (`repository.getAllReminders()`).
2. For `COMPLETED`, `DISMISSED`, or `MISSED` reminders, calls `scheduler.cancelAlarm(id)` and skips them.
3. For `UPCOMING` or `SNOOZED` reminders, checks whether the trigger time (`scheduledAt` or `snoozedUntil`) is still in the future (`> now`) and has not already been triggered (`!triggerGuard.hasAlreadyTriggered(...)`).
4. Calls `scheduler.scheduleAlarm(id, effectiveTriggerAt)`, which uses exact alarms if permitted or falls back safely to inexact alarms.

## 5. How Time and Timezone Changes Are Handled

- **Time-Storage Behaviour:** Callora stores `scheduledAt` (and `snoozedUntil`) in Room as **UTC epoch milliseconds (`Long`)**. Storing UTC epoch milliseconds means the exact scheduled instant in time never corrupts or shifts unexpectedly when the device timezone changes; the UI formats it for display using `ZoneId.systemDefault()`.
- **System Event Handling:** When `ACTION_TIME_CHANGED` (`TIME_SET`) or `ACTION_TIMEZONE_CHANGED` fires, `BootReceiver` runs `AlarmRecoveryCoordinator.recoverAlarms(...)` to re-check all reminders against the current clock and refresh `AlarmManager` registrations cleanly.

## 6. How Duplicate Alarms Are Prevented

1. **Consistent `PendingIntent` Identity:** `AndroidReminderAlarmScheduler` uses a deterministic request code (`reminderId.hashCode()`), a reminder-specific data URI (`callora://reminder/<id>`), and `PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE` so re-scheduling updates the existing alarm instead of stacking a second one.
2. **Edit & Delete Cancellation:** Editing or deleting a reminder cancels the previous alarm and clears its trigger record first.
3. **Trigger Guard:** `SharedPreferencesAlarmTriggerGuard` records `(reminderId, effectiveTriggerAt)` when an alarm fires so neither duplicate broadcasts nor post-trigger recovery runs can fire the same occurrence twice.

## 7. Files Created and Modified

**Created:**
- `app/src/main/kotlin/com/callora/app/alarm/AlarmRecoveryCoordinator.kt` — Pure Kotlin recovery logic and `AlarmRecoverySummary`.
- `app/src/main/kotlin/com/callora/app/alarm/BootReceiver.kt` — `BroadcastReceiver` for `BOOT_COMPLETED`, `TIME_SET`, `TIMEZONE_CHANGED`, and `MY_PACKAGE_REPLACED`.
- `app/src/test/kotlin/com/callora/app/alarm/AlarmRecoveryCoordinatorTest.kt` — 3 unit tests covering reboot restoration, status filtering, duplicate prevention, and inexact fallback.
- `development-diary/Day-06/progress.md` — This development diary.

**Modified:**
- `app/src/main/AndroidManifest.xml` — Added `RECEIVE_BOOT_COMPLETED` and registered `BootReceiver`.
- `app/src/main/kotlin/com/callora/app/data/local/ReminderDao.kt` — Added `getAllReminders()` suspend query.
- `app/src/main/kotlin/com/callora/app/data/repository/ReminderRepository.kt` — Exposed `getAllReminders()`.
- `app/src/main/kotlin/com/callora/app/alarm/ReminderAlarmHandler.kt` — Added `SNOOZED` support, `DISMISSED` rejection, and logger callback.
- `app/src/main/kotlin/com/callora/app/alarm/ReminderAlarmReceiver.kt` — Added structured `Log` error/info logging.
- `app/src/main/kotlin/com/callora/app/alarm/ReminderAlarmScheduler.kt` — Added structured `Log` info/warning/error logging.
- `app/src/test/kotlin/com/callora/app/alarm/ReminderAlarmHandlerTest.kt` — Added tests for `SNOOZED` and `DISMISSED` reminders.
- `app/src/test/kotlin/com/callora/app/ui/reminders/ReminderViewModelTest.kt` — Added `getAllReminders()` to `TestReminderRepository`.

## 8. Tests Performed and Actual Results

- **Gradle Build & Test (`.\gradlew.bat testDebugUnitTest compileDebugAndroidTestKotlin assembleDebug --no-daemon`):** **PASSED** (`BUILD SUCCESSFUL in 40s`, 0 errors, 0 Kotlin warnings).
- **Local JVM Unit Tests (`testDebugUnitTest`):** **30 tests total, 30 passed, 0 failed, 0 skipped**:
  - `AlarmRecoveryCoordinatorTest`: 3 passed (`0.215s`) — reboot restoration of `UPCOMING`/`SNOOZED` while skipping `COMPLETED`/`DISMISSED`/`MISSED`/past, duplicate trigger skip on `TIME_SET`, and inexact fallback on `TIMEZONE_CHANGED`.
  - `ReminderAlarmHandlerTest`: 9 passed (`0.038s`) — invalid ID, missing reminder, `COMPLETED`/`DISMISSED` rejection, `SNOOZED` trigger + duplicate block, future time rejection, valid trigger + duplicate block, reschedule, and permission denial.
  - `ReminderViewModelTest`: 7 passed (`0.111s`).
  - `CreateReminderValidationTest`: 9 passed (`0.024s`).
  - `HomeUiModelsTest`: 2 passed (`0.001s`).
- **Instrumented Tests (`compileDebugAndroidTestKotlin`):** Compiled cleanly.
- **Not Executed on Live Device:** No Android phone or emulator was connected via `adb`, so real device reboot (`BOOT_COMPLETED`), manual clock/timezone changes in Android Settings, and live notification firing after closing the app still require manual testing on a phone.

## 9. Problems and Solutions

- **Avoiding Android `Log` crashes in JVM unit tests:** Calling `android.util.Log` directly inside pure Kotlin classes throws `RuntimeException: Method i in android.util.Log not mocked` during `testDebugUnitTest`. Solved by injecting a `log: (String) -> Unit = {}` callback into `AlarmRecoveryCoordinator` and `ReminderAlarmHandler`, wired to `android.util.Log` inside `BootReceiver` and `ReminderAlarmReceiver`.

## 10. Incomplete Features

- Simulated incoming-call screen, Answer/Snooze UI actions, ringtone playback, and `TextToSpeech` (planned for Days 07–09).
- Live on-device verification of device reboot and system clock/timezone changes.

## 11. What I Learned

- Why `AlarmManager` loses all alarms on reboot and how `BOOT_COMPLETED` + Room restores only active future reminders.
- How `ACTION_TIME_SET` and `ACTION_TIMEZONE_CHANGED` interact with UTC epoch millisecond timestamps.
- How to keep Android framework `Log` calls out of JVM-tested coordinator/handler classes using clean callbacks.

## 12. Plan for Day 07

Build the **simulated incoming-call screen** (caller-style full-screen UI, reminder title & description display, and Answer / Snooze / Dismiss interface) without placing real cellular calls.
