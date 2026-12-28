# Callora

Callora is a native Android voice-call reminder application built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Room**, **AlarmManager**, and **Android TextToSpeech**.

At a scheduled time, Callora plays your selected ringtone, posts an incoming-call notification with a full-screen intent, and presents a simulated incoming phone-call screen with **Answer**, **Snooze**, and **Dismiss** options. When you tap **Answer**, Callora stops the ringtone and speaks your reminder aloud offline in a natural, conversational tone using Android `TextToSpeech`.

> **Note:** Callora simulates an incoming call inside the app. It does **not** place real cellular phone calls, and its basic voice announcements work completely offline without paid AI APIs.

## Current Status — Day 09 Complete

Callora's core end-to-end reminder and simulated voice-call flow is implemented:

- **Dashboard & Navigation (Days 01–02):** Material 3 dashboard with time-of-day greeting, next scheduled call card, active reminders list (`UPCOMING` / `SNOOZED`), empty states, permission warning banners, and bottom navigation (`Home`, `History`, `Settings`) using AndroidX Navigation 3.
- **Reminder Creation & Validation (Day 03):** Create/Edit Reminder form with title, spoken description, Material 3 date/time pickers, ringtone preset selector, and inline validation.
- **Room Database & CRUD (Day 04):** Persistent SQLite storage via Room (`ReminderEntity`, `ReminderDao`, `CalloraDatabase`, `RoomReminderRepository`, `ReminderViewModel`) with reactive `Flow` updates, Edit mode, and Delete confirmation dialog.
- **Android Alarm Scheduling (Day 05):**
  - `AndroidReminderAlarmScheduler` schedules, cancels, and reschedules `AlarmManager` (`RTC_WAKEUP`) alarms with unique `PendingIntent`s per reminder ID.
  - Exact alarm checks on Android 12+ (`canScheduleExactAlarms()`) with safe `setAndAllowWhileIdle` inexact fallback and user-facing Settings banners.
  - `ReminderAlarmReceiver` and `ReminderAlarmHandler` validate reminder existence, eligibility, time arrival, and duplicate-trigger prevention on `Dispatchers.IO`.
- **Alarm Reliability & Recovery (Day 06):**
  - `BootReceiver` + `AlarmRecoveryCoordinator` restore eligible future `UPCOMING` and `SNOOZED` alarms from Room after `BOOT_COMPLETED`, `TIME_SET`, `TIMEZONE_CHANGED`, and `MY_PACKAGE_REPLACED` while skipping completed, dismissed, missed, past, and already-triggered reminders.
  - UTC epoch millisecond storage prevents timezone corruption; structured logging tracks scheduling and recovery events.
- **Simulated Incoming-Call Screen & Ringtone (Day 07):**
  - Dark-themed `IncomingCallScreen` hosted by lock-screen-aware `IncomingCallActivity` (`showWhenLocked`, `turnScreenOn`, `USE_FULL_SCREEN_INTENT` on Android 14+).
  - High-importance `callora_incoming_calls` notification channel with silent channel audio, `setFullScreenIntent`, tap-to-open fallback, and swipe-dismiss stop intent.
  - `CalloraRingtoneController` manages looping `MediaPlayer` playback with `AudioFocusRequest`, URI fallback, and leak-free cleanup.
- **Answer, Snooze & Dismiss + History (Day 08):**
  - Thread-safe `IncomingCallActionProcessor` with `Mutex` + `NonCancellable` updates prevents duplicate taps and race conditions.
  - **Answer** stops ringtone, clears notification, and marks `ANSWERED` (without falsely marking `COMPLETED` before speech finishes).
  - **Snooze** offers `5 / 10 / 15 / 30 min` durations (default `10 min`), updates `snoozedUntil` in Room, and replaces the previous alarm cleanly.
  - **Dismiss** stops ringtone, cancels pending alarms, and keeps the record as `DISMISSED` in Room.
  - `HistoryScreen` displays real Room history records (`ANSWERED`, `SNOOZED`, `DISMISSED`, `COMPLETED`, `MISSED`).
- **Offline Natural Voice Announcements & Voice Settings (Day 09):**
  - `ReminderMessageGenerator` transforms descriptions into natural offline phrasing across three styles (**Friendly**, **Direct**, **Casual**) with pronoun conversion, prefix cleanup, length safety, and varied introductions (rule-based, not an AI model).
  - `CalloraTextToSpeechManager` shares one Android `TextToSpeech` instance with initialization checks, language/voice fallback, audio focus handling, and `SpeechDeduplicationGuard`.
  - Speaking stage on `IncomingCallScreen` shows a speaking indicator, spoken text, and **Stop Speaking** button (manual stop leaves status `ANSWERED`; natural completion marks `COMPLETED`).
  - `SettingsScreen` provides persistent voice preferences (`SharedPreferences`): announcement style with live preview, offline language & voice selection, speech speed (`0.75x–1.25x`), voice pitch (`0.80x–1.20x`), **Test Voice / Stop**, and **Reset to Defaults**.

*(Note: All 46 JVM unit tests pass and all instrumented tests compile cleanly. Live on-device testing of alarms, reboot recovery, lock-screen display, ringtone audio, and TTS speech is still recommended on a physical Android phone.)*

## Tech Stack

- **Language:** Kotlin (`2.3.20`)
- **UI Toolkit:** Jetpack Compose + Material 3
- **Navigation:** AndroidX Navigation 3
- **Local Persistence:** Room Database (`2.8.5`) with KSP (`2.3.16`) & `SharedPreferences`
- **Concurrency:** Kotlin Coroutines & Flow
- **Alarms, Audio & Speech:** Android `AlarmManager`, `BroadcastReceiver`, `PendingIntent`, `NotificationManager`, `MediaPlayer`, `AudioFocusRequest`, `TextToSpeech`
- **Build System:** Gradle (Kotlin DSL) with Version Catalog (`gradle/libs.versions.toml`)
- **Application ID:** `com.callora.app`
- **Minimum SDK:** API 26 (Android 8.0 Oreo)
- **Compile / Target SDK:** API 37

## Project Structure

```text
Callora/
├── app/
│   ├── build.gradle.kts
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── kotlin/com/callora/app/
│       │   │   ├── MainActivity.kt
│       │   │   ├── Navigation.kt
│       │   │   ├── NavigationKeys.kt
│       │   │   ├── alarm/
│       │   │   │   ├── AlarmPermissionHelper.kt
│       │   │   │   ├── AlarmRecoveryCoordinator.kt
│       │   │   │   ├── AlarmScheduleResult.kt
│       │   │   │   ├── BootReceiver.kt
│       │   │   │   ├── CalloraRingtoneController.kt
│       │   │   │   ├── IncomingCallActionProcessor.kt
│       │   │   │   ├── NotificationHelper.kt
│       │   │   │   ├── ReminderAlarmHandler.kt
│       │   │   │   ├── ReminderAlarmReceiver.kt
│       │   │   │   └── ReminderAlarmScheduler.kt
│       │   │   ├── data/
│       │   │   │   ├── local/
│       │   │   │   │   ├── CalloraDatabase.kt
│       │   │   │   │   ├── ReminderConverters.kt
│       │   │   │   │   ├── ReminderDao.kt
│       │   │   │   │   ├── ReminderEntity.kt
│       │   │   │   │   └── ReminderStatus.kt
│       │   │   │   └── repository/
│       │   │       └── ReminderRepository.kt
│       │   │   ├── ui/
│       │   │   │   ├── call/
│       │   │   │   │   ├── IncomingCallActivity.kt
│       │   │   │   │   └── IncomingCallScreen.kt
│       │   │   │   ├── components/
│       │   │   │   ├── create/
│       │   │   │   ├── history/
│       │   │   │   ├── home/
│       │   │   │   ├── reminders/
│       │   │   │   ├── settings/
│       │   │   │   └── theme/
│       │   │   └── voice/
│       │   │       ├── CalloraTextToSpeechManager.kt
│       │   │       ├── ReminderMessageGenerator.kt
│       │   │       └── VoiceSettings.kt
│       │   └── res/
│       ├── test/
│       │   └── kotlin/com/callora/app/
│       │       ├── alarm/
│       │       │   ├── AlarmRecoveryCoordinatorTest.kt
│       │       │   ├── IncomingCallActionProcessorTest.kt
│       │       │   ├── ReminderAlarmHandlerTest.kt
│       │       │   └── RingtonePlaybackTest.kt
│       │       ├── ui/
│       │       │   ├── create/CreateReminderValidationTest.kt
│       │       │   ├── home/HomeUiModelsTest.kt
│       │       │   └── reminders/ReminderViewModelTest.kt
│       │       └── voice/
│       │           ├── ReminderMessageGeneratorTest.kt
│       │           └── SpeechDeduplicationGuardTest.kt
│       └── androidTest/
│           └── kotlin/com/callora/app/
│               ├── alarm/AlarmSchedulerInstrumentedTest.kt
│               ├── data/local/ReminderDaoTest.kt
│               └── ui/
│                   ├── call/IncomingCallScreenTest.kt
│                   ├── create/CreateReminderScreenTest.kt
│                   └── home/HomeScreenTest.kt
├── development-diary/
│   ├── Day-01/progress.md
│   ├── Day-02/progress.md
│   ├── Day-03/progress.md
│   ├── Day-04/progress.md
│   ├── Day-05/progress.md
│   ├── Day-06/progress.md
│   ├── Day-07/progress.md
│   ├── Day-08/progress.md
│   └── Day-09/progress.md
├── gradle/
│   ├── libs.versions.toml
│   └── wrapper/
├── build.gradle.kts
├── gradle.properties
├── settings.gradle.kts
├── .gitignore
└── README.md
```

## Getting Started

### Prerequisites

- **JDK 17** (Eclipse Temurin or Android Studio's embedded JBR)
- **Android SDK** (API 37 or matching `compileSdk` in `app/build.gradle.kts`)
- **Android Studio** (recommended for running on an emulator or physical device)

### Build & Test from Command Line

On Windows (PowerShell or Command Prompt):

```powershell
.\gradlew.bat testDebugUnitTest compileDebugAndroidTestKotlin assembleDebug
```

The debug APK is generated at:

```text
app\build\outputs\apk\debug\app-debug.apk
```

On macOS/Linux:

```bash
./gradlew testDebugUnitTest compileDebugAndroidTestKotlin assembleDebug
```

### Run in Android Studio

1. Open the `Callora` folder in Android Studio.
2. Wait for Gradle Sync to finish.
3. Select an Android emulator or physical device (Android 8.0 / API 26 or newer).
4. Click **Run**.

## Development Journey

- **Day 01:** Project initialization, Compose + Material 3 setup, welcome screen, Git & GitHub setup
- **Day 02:** Callora dashboard UI and bottom navigation (`Home`, `History`, `Settings`)
- **Day 03:** Create Reminder screen with date/time pickers, ringtone selector, and form validation
- **Day 04:** Room database integration, Repository/ViewModel architecture, Edit & Delete flows
- **Day 05:** Android `AlarmManager` scheduling, exact alarm & notification permissions, `ReminderAlarmReceiver`, and basic notifications
- **Day 06:** Alarm reliability & reboot recovery (`BootReceiver`, `AlarmRecoveryCoordinator`, clock/timezone change handling)
- **Day 07:** Simulated incoming-call screen (`IncomingCallScreen` / `IncomingCallActivity`), full-screen notifications, and ringtone playback (`CalloraRingtoneController`)
- **Day 08:** Answer, Snooze (`5/10/15/30 min`), and Dismiss actions (`IncomingCallActionProcessor`), Dashboard status updates, and real `HistoryScreen`
- **Day 09:** Offline natural voice announcements (`CalloraTextToSpeechManager`, `ReminderMessageGenerator`) and persistent Voice Settings (`SettingsScreen`)
- **Day 10 (Next):** End-to-end polish, accessibility/edge-case QA, and real-device reliability verification
