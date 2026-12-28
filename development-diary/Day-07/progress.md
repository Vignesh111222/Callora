# Day 07 — Incoming Call Screen and Ringtone

**Date:** December 28, 2026

## 1. Today's Goal

Build Callora's signature **simulated incoming-call experience**: when a scheduled reminder alarm triggers, play the selected ringtone, show an incoming-call-style notification with a full-screen intent, and open `IncomingCallScreen` with Callora branding, reminder details, and **Answer** and **Snooze** buttons (without using real telephony APIs).

## 2. What Incoming-Call Interface Was Created

- **`IncomingCallScreen.kt`:** A dedicated dark-theme Jetpack Compose screen (`#08111E` -> `#102036` -> `#09121F` gradient) featuring:
  - **Callora branding** pill and *"Simulated Voice Reminder"* subtitle.
  - **Animated pulsing halo rings** around the Callora icon badge (`rememberInfiniteTransition`).
  - **Reminder title**, **description** inside a translucent glass card, and **scheduled time** label.
  - Large circular **Snooze** (amber/slate) and **Answer** (pulsing green) buttons at the bottom, plus a clear note that Callora does not place real cellular phone calls.
- **`IncomingCallActivity.kt`:** Hosts `IncomingCallScreen`, configures lock-screen/screen-on flags (`setShowWhenLocked(true)`, `setTurnScreenOn(true)` on API 27+ and window flags on API 26), loads the reminder from Room, verifies it is still `UPCOMING` or `SNOOZED`, and releases audio resources cleanly when dismissed or finished.

## 3. How the Notification Opens the Screen

1. When `ReminderAlarmReceiver` receives an alarm, `ReminderAlarmHandler` verifies the reminder in Room and calls `NotificationHelper.showIncomingCallNotification(...)`.
2. `NotificationHelper` uses a high-importance channel (`callora_incoming_calls`, `IMPORTANCE_HIGH`, `VISIBILITY_PUBLIC`, channel sound silenced so `CalloraRingtoneController` owns audio playback).
3. The notification attaches a `PendingIntent` targeting `IncomingCallActivity` (unique per reminder ID via `callora://incoming-call/<id>`) to both:
   - `setFullScreenIntent(fullScreenPendingIntent, true)` — so Android launches `IncomingCallActivity` directly when permitted (e.g., when the screen is off/locked and full-screen intent permission is granted).
   - `setContentIntent(fullScreenPendingIntent)` — so tapping the notification always opens `IncomingCallActivity` when Android shows a heads-up or shade notification instead.
4. `setDeleteIntent(...)` sends `ACTION_DISMISS_RINGING` to `ReminderAlarmReceiver` so swiping away the notification stops the ringtone.

## 4. How Ringtone Playback Works

- **`CalloraRingtoneController.kt`:**
  - Maps Callora's `RingtoneOption` presets (`CALLORA_DEFAULT`, `GENTLE_CHIME`, `CLASSIC_RING`, `MORNING_BELL`) or custom content URIs via `RingtoneUriPolicy` to Android system ringtone URIs (`TYPE_RINGTONE`, `TYPE_NOTIFICATION`, `TYPE_ALARM`) with safe fallback if a URI is missing or unreadable.
  - Requests `AudioManager.AUDIOFOCUS_GAIN_TRANSIENT` with `AudioAttributes.USAGE_NOTIFICATION_RINGTONE` and handles `AUDIOFOCUS_LOSS`, `AUDIOFOCUS_LOSS_TRANSIENT`, `AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK`, and `AUDIOFOCUS_GAIN`.
  - Uses `RingtonePlaybackTracker` inside a `synchronized` lock so the same reminder never plays two overlapping ringtones, and releases `MediaPlayer` + `AudioFocusRequest` cleanly on `stop()` or error.

## 5. How Answer and Snooze Buttons Are Connected

- Tapping **Answer** stops `CalloraRingtoneController`, cancels the incoming-call notification, shows an honest message (*"Answered — spoken reminder & completion arrive on Day 08."*), and closes `IncomingCallActivity`. It does **not** falsely mark the reminder as `COMPLETED` yet.
- Tapping **Snooze** stops `CalloraRingtoneController`, cancels the incoming-call notification, shows an honest message (*"Snoozed — snooze rescheduling arrives on Day 09."*), and closes `IncomingCallActivity`.

## 6. Android Permissions and Restrictions

- **`USE_FULL_SCREEN_INTENT` (Android 14+ / API 34+):** Added to `AndroidManifest.xml` and checked via `AlarmPermissionHelper.canUseFullScreenIntent(...)`. If disallowed, Callora shows a Home screen banner with an **Allow** button opening `Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT` and falls back to the incoming-call notification.
- **Lock-screen & Background Restrictions:** Android does not allow background `BroadcastReceiver`s to call `startActivity()` directly, and when the phone is unlocked Android typically displays a heads-up notification instead of taking over the screen. Using `setFullScreenIntent` + `setContentIntent` respects Android's official rules while guaranteeing a reliable notification fallback.

## 7. Files Created and Modified

**Created:**
- `app/src/main/kotlin/com/callora/app/alarm/CalloraRingtoneController.kt` — `RingtoneUriPolicy`, `RingtonePlaybackTracker`, and `CalloraRingtoneController`.
- `app/src/main/kotlin/com/callora/app/ui/call/IncomingCallScreen.kt` — Dark incoming-call Compose UI.
- `app/src/main/kotlin/com/callora/app/ui/call/IncomingCallActivity.kt` — Lock-screen-aware Activity hosting `IncomingCallScreen`.
- `app/src/main/res/drawable/ic_call.xml` — Phone Answer vector icon.
- `app/src/test/kotlin/com/callora/app/alarm/RingtonePlaybackTest.kt` — 2 unit tests for URI policy and duplicate-playback prevention.
- `app/src/androidTest/kotlin/com/callora/app/ui/call/IncomingCallScreenTest.kt` — Instrumented Compose UI test for `IncomingCallScreen`.
- `development-diary/Day-07/progress.md` — This development diary.

**Modified:**
- `app/src/main/AndroidManifest.xml` — Added `USE_FULL_SCREEN_INTENT` and registered `IncomingCallActivity`.
- `app/src/main/kotlin/com/callora/app/alarm/AlarmPermissionHelper.kt` — Added `canUseFullScreenIntent()` and `buildFullScreenIntentSettingsIntent()`.
- `app/src/main/kotlin/com/callora/app/alarm/NotificationHelper.kt` — Added `callora_incoming_calls` channel, `showIncomingCallNotification()`, and `cancelIncomingCallNotification()`.
- `app/src/main/kotlin/com/callora/app/alarm/ReminderAlarmReceiver.kt` — Started `CalloraRingtoneController` on incoming alarm and handled `ACTION_DISMISS_RINGING`.
- `app/src/main/kotlin/com/callora/app/ui/home/HomeScreen.kt` — Added full-screen intent permission banner slot.
- `app/src/main/kotlin/com/callora/app/Navigation.kt` — Checked `canUseFullScreenIntent` on resume and wired Settings navigation.
- `app/src/main/res/values/strings.xml` — Added incoming-call UI, channel, and full-screen permission strings.

## 8. Tests Performed and Results

- **Gradle Build & Test (`.\gradlew.bat testDebugUnitTest compileDebugAndroidTestKotlin assembleDebug --no-daemon`):** **PASSED** (`BUILD SUCCESSFUL in 40s`, 0 errors, 0 Kotlin warnings).
- **Local JVM Unit Tests (`testDebugUnitTest`):** **32 tests total, 32 passed, 0 failed, 0 skipped**:
  - `RingtonePlaybackTest`: 2 passed (`0.004s`) — URI preset mapping/fallback and duplicate-playback prevention.
  - `AlarmRecoveryCoordinatorTest`: 3 passed (`0.263s`).
  - `ReminderAlarmHandlerTest`: 9 passed (`0.041s`).
  - `ReminderViewModelTest`: 7 passed (`0.189s`).
  - `CreateReminderValidationTest`: 9 passed (`0.026s`).
  - `HomeUiModelsTest`: 2 passed (`0.002s`).
- **Instrumented Tests (`compileDebugAndroidTestKotlin`):** Compiled cleanly (`IncomingCallScreenTest` + all previous instrumented tests).
- **Physical Device / Emulator Tests:** **Not executed on a live device** (`adb.exe devices` showed no connected device or emulator). Live ringtone audio output, heads-up vs full-screen intent behavior when locked/unlocked/in background, and tapping Answer/Snooze on hardware require manual testing on a phone or emulator.

## 9. Problems and Solutions

- **Avoiding double notification + ringtone audio:** If the `NotificationChannel` plays a default notification sound at the same time `MediaPlayer` starts a looping ringtone, two sounds overlap. Solved by setting `setSound(null, null)` on `callora_incoming_calls` so `CalloraRingtoneController` is the single audio owner.
- **Preventing unstoppable ringtone if notification permission is denied:** If `POST_NOTIFICATIONS` is denied, `ReminderAlarmReceiver` checks `NotificationHelper.showIncomingCallNotification(...)` return value and does not start looping audio when no notification or UI can be shown to stop it.

## 10. Incomplete Functionality

- **Text-to-Speech spoken reminder & marking reminder `COMPLETED` on Answer:** Planned for Day 08.
- **Snooze rescheduling (`SNOOZED` status + new alarm) and Call History logging:** Planned for Day 09.

## 11. What I Learned

- How `setFullScreenIntent` + `setContentIntent` work together on modern Android so incoming-call alerts respect OS lock-screen and permission rules while always providing a tap-to-open fallback.
- How `AudioFocusRequest` and `MediaPlayer` lifecycle cleanup prevent audio leaks and overlapping ringtones.
- Why keeping notification channel sound silent when using a custom `MediaPlayer` ringtone avoids double audio.

## 12. Day 08 Plan

Implement **Android `TextToSpeech` voice announcements** when the user taps **Answer**, speak the reminder's title and description naturally, handle TTS initialization/cleanup/errors, and mark answered reminders as `COMPLETED`.
