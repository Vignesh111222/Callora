# Day 08 — Answer, Snooze, and Dismiss Functionality

**Date:** December 28, 2026

## 1. Day 08 Objective

Implement the real behavior behind the **Answer**, **Snooze**, and **Dismiss** buttons on `IncomingCallScreen`—connecting them to Room, `AlarmManager`, `NotificationHelper`, and `CalloraRingtoneController`—and wire the Dashboard and `HistoryScreen` to real Room statuses.

## 2. Answer Functionality

When the user taps **Answer**:
1. `CalloraRingtoneController.stop()` stops the ringtone immediately and releases audio resources.
2. `NotificationHelper.cancelIncomingCallNotification(...)` clears the incoming-call notification.
3. `IncomingCallActionProcessor.answerReminder(...)` cancels any pending alarm, marks the trigger guard so it cannot fire again, and updates the reminder's status in Room to `ReminderStatus.ANSWERED` (without deleting it or falsely marking it `COMPLETED` before Day 09's `TextToSpeech` announcement).
4. `IncomingCallActivity` closes cleanly.

## 3. Snooze Functionality

When the user taps **Snooze**:
1. Ringtone stops and the current incoming notification is cancelled.
2. `IncomingCallActionProcessor.snoozeReminder(...)` calculates `snoozedUntil = now + durationMinutes * 60_000L`.
3. It cancels the previous alarm, clears the old trigger guard, saves `status = ReminderStatus.SNOOZED` and `snoozedUntil` in Room, and schedules a new alarm via `ReminderAlarmScheduler`.
4. The Dashboard automatically updates to show the reminder with a **Snoozed** status chip and its new snoozed time.

## 4. Dismiss Functionality

Added a **Dismiss** button to `IncomingCallScreen`. When tapped:
1. Ringtone stops and the notification is cancelled.
2. `IncomingCallActionProcessor.dismissReminder(...)` cancels any pending alarm and updates the reminder in Room to `ReminderStatus.DISMISSED` (`snoozedUntil = null`).
3. The reminder stays in Room (not deleted) so it disappears from the Dashboard's active list and appears in `HistoryScreen` as **Dismissed**.

## 5. How Snooze Duration Works

`IncomingCallScreen` displays four selectable snooze duration chips: **5 min**, **10 min** (selected by default), **15 min**, and **30 min**. Selecting a chip updates `selectedSnoozeMinutes`, and tapping **Snooze** passes that duration to `IncomingCallActionProcessor.snoozeReminder(...)`.

## 6. How Duplicate Alarms and Duplicate Taps Are Prevented

- **UI tap guard:** `isProcessingAction` disables all three buttons and duration chips as soon as one action is tapped.
- **Processor Mutex guard:** `IncomingCallActionProcessor` uses a `Mutex` + `inProgressIds` set so concurrent taps for the same `reminderId` return `AlreadyInProgress` without executing twice.
- **Status & Trigger Guard:** Already-handled statuses (`ANSWERED`, `COMPLETED`, `DISMISSED`) return `AlreadyHandled`, and `snoozeReminder` cancels the previous `PendingIntent` before scheduling the new snooze alarm.
- **NonCancellable DB+Alarm completion:** `IncomingCallActivity` runs the action inside `withContext(NonCancellable + Dispatchers.IO)` before calling `finish()` so closing the screen never interrupts the Room/AlarmManager update.

## 7. Database Changes

- Added `ReminderStatus.ANSWERED` to `ReminderStatus.kt`.
- Because `ReminderConverters` stores `ReminderStatus` as text (`status.name`), no SQLite table/column migration was needed (`version = 1` remains 100% compatible with existing databases).

## 8. Files Created and Modified

**Created:**
- `app/src/main/kotlin/com/callora/app/alarm/IncomingCallActionProcessor.kt` — Thread-safe processor for Answer, Snooze, and Dismiss.
- `app/src/main/res/drawable/ic_close.xml` — Vector icon for the Dismiss button.
- `app/src/test/kotlin/com/callora/app/alarm/IncomingCallActionProcessorTest.kt` — 5 unit tests covering Answer, Snooze, multiple snoozes, Dismiss, concurrent taps, and invalid/missing IDs.
- `development-diary/Day-08/progress.md` — This development diary.

**Modified:**
- `app/src/main/kotlin/com/callora/app/data/local/ReminderStatus.kt` — Added `ANSWERED`.
- `app/src/main/kotlin/com/callora/app/alarm/AlarmRecoveryCoordinator.kt` — Added `ANSWERED` to ineligible recovery statuses.
- `app/src/main/kotlin/com/callora/app/alarm/ReminderAlarmHandler.kt` — Added `ANSWERED` to ineligible trigger statuses.
- `app/src/main/kotlin/com/callora/app/ui/call/IncomingCallScreen.kt` — Added Snooze duration chips (`5/10/15/30 min`), **Dismiss** button, and `isProcessingAction` lock.
- `app/src/main/kotlin/com/callora/app/ui/call/IncomingCallActivity.kt` — Wired `IncomingCallActionProcessor` for Answer, Snooze, and Dismiss.
- `app/src/main/kotlin/com/callora/app/ui/components/ReminderCards.kt` — Added `ANSWERED` color styling in `ReminderStatusChip`.
- `app/src/main/kotlin/com/callora/app/ui/home/HomeUiModels.kt` — Added `effectiveScheduledAt()` so snoozed reminders display their `snoozedUntil` time.
- `app/src/main/kotlin/com/callora/app/ui/history/HistoryScreen.kt` — Replaced Day 02 placeholder with real Room-backed history cards and empty state.
- `app/src/main/kotlin/com/callora/app/Navigation.kt` — Partitioned Dashboard (`UPCOMING`/`SNOOZED`) and History (`!= UPCOMING`) from Room.
- `app/src/main/res/values/strings.xml` — Added `status_answered`, snooze duration, dismiss, and history strings.
- `app/src/androidTest/kotlin/com/callora/app/ui/call/IncomingCallScreenTest.kt` — Updated UI test for snooze chips, Answer, Snooze, and Dismiss.

## 9. Tests Performed and Results

- **Gradle Build & Test (`.\gradlew.bat testDebugUnitTest compileDebugAndroidTestKotlin assembleDebug --no-daemon`):** **PASSED** (`BUILD SUCCESSFUL in 48s`, 0 errors, 0 Kotlin warnings).
- **Local JVM Unit Tests (`testDebugUnitTest`):** **37 tests total, 37 passed, 0 failed, 0 skipped**:
  - `IncomingCallActionProcessorTest`: 5 passed (`0.069s`).
  - `AlarmRecoveryCoordinatorTest`: 3 passed (`0.244s`).
  - `ReminderAlarmHandlerTest`: 9 passed (`0.037s`).
  - `RingtonePlaybackTest`: 2 passed (`0.004s`).
  - `ReminderViewModelTest`: 7 passed (`0.152s`).
  - `CreateReminderValidationTest`: 9 passed (`0.049s`).
  - `HomeUiModelsTest`: 2 passed (`0.003s`).
- **Instrumented Tests (`compileDebugAndroidTestKotlin`):** Compiled cleanly (`IncomingCallScreenTest`, `AlarmSchedulerInstrumentedTest`, `ReminderDaoTest`, `CreateReminderScreenTest`, `HomeScreenTest`).
- **Not Executed on Live Device:** No Android device or emulator was connected via `adb`, so live alarm firing, audible ringtone stopping on tap, multi-minute snooze firing, and visual inspection of Dashboard/History on hardware require manual testing.

## 10. Problems Encountered and Solutions

- **Exhaustive `when` compilation errors after adding `ReminderStatus.ANSWERED`:** Kotlin required explicit `ANSWERED` branches in `AlarmRecoveryCoordinator`, `ReminderAlarmHandler`, and `ReminderCards`. Added `ANSWERED` cleanly to each `when` expression and rebuilt with 0 errors.

## 11. Incomplete Functionality

- **`TextToSpeech` voice announcement & marking `ANSWERED` -> `COMPLETED`:** Planned for Day 09.

## 12. What I Learned Today

- Why separating `ANSWERED` from `COMPLETED` keeps the lifecycle honest before `TextToSpeech` finishes speaking.
- How `Mutex` + `NonCancellable` protects database updates and alarm rescheduling against rapid double-taps and Activity closure.
- How partitioning a single Room `Flow` drives both the active Dashboard and the History tab without duplicating tables.

## 13. Day 09 Plan

Implement **Android `TextToSpeech` voice announcements** when a reminder is answered, speak the reminder naturally, handle TTS initialization/cleanup/errors, and transition answered reminders to `COMPLETED`.
