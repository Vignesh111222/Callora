# Callora

Callora is a native Android voice-call reminder application built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Room**, and **AlarmManager**.

At a scheduled time, Callora is designed to simulate an incoming phone call, play a ringtone, and show **Answer** and **Snooze** options. When you answer, Callora will speak your reminder aloud in natural conversational language using Android `TextToSpeech`.

> **Note:** Callora simulates an incoming call inside the app. It does **not** make real cellular phone calls.

## Current Status — Day 05 Complete

Callora now supports persistent reminder management and native Android alarm scheduling:

- **Dashboard & Navigation (Days 01–02):** Material 3 dashboard with greeting, next scheduled call card, upcoming reminders list, empty states, and bottom navigation (`Home`, `History`, `Settings`) using AndroidX Navigation 3.
- **Reminder Creation & Validation (Day 03):** Create Reminder form with title, spoken description, Material 3 date/time pickers, ringtone preset selector, and inline validation.
- **Room Database & CRUD (Day 04):** Persistent SQLite storage via Room (`ReminderEntity`, `ReminderDao`, `CalloraDatabase`, `RoomReminderRepository`, `ReminderViewModel`) with reactive `Flow` updates, Edit mode, and Delete confirmation dialog.
- **Android Alarm Scheduling System (Day 05):**
  - `AndroidReminderAlarmScheduler` schedules, cancels, and reschedules `AlarmManager` (`RTC_WAKEUP`) alarms with unique `PendingIntent`s per reminder ID.
  - Exact alarm support on Android 12+ (`canScheduleExactAlarms()` + Settings flow) with safe `setAndAllowWhileIdle` inexact fallback and user banners when permission is denied.
  - `ReminderAlarmReceiver` + `ReminderAlarmHandler` verify reminder existence, `UPCOMING` status, scheduled time arrival, and duplicate-trigger prevention on a background coroutine (`goAsync()` + `Dispatchers.IO`).
  - Temporary Day 05 reminder notifications via `NotificationHelper` (`NotificationChannel` on Android 8.0+, `POST_NOTIFICATIONS` handling on Android 13+, tap to open reminder details).

*(Simulated incoming-call UI, ringtone playback, Answer/Snooze actions, `TextToSpeech`, and reboot recovery are planned for upcoming milestones.)*

## Tech Stack

- **Language:** Kotlin (`2.3.20`)
- **UI Toolkit:** Jetpack Compose + Material 3
- **Navigation:** AndroidX Navigation 3
- **Local Persistence:** Room Database (`2.8.5`) with KSP (`2.3.16`)
- **Concurrency:** Kotlin Coroutines & Flow
- **Alarms & Notifications:** Android `AlarmManager`, `BroadcastReceiver`, `PendingIntent`, `NotificationManager`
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
│       │   │   │   ├── AlarmScheduleResult.kt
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
│       │   │   └── ui/
│       │   │       ├── components/
│       │   │       ├── create/
│       │   │       ├── history/
│       │   │       ├── home/
│       │   │       ├── reminders/
│       │   │       ├── settings/
│       │   │       └── theme/
│       │   └── res/
│       ├── test/
│       │   └── kotlin/com/callora/app/
│       │       ├── alarm/ReminderAlarmHandlerTest.kt
│       │       └── ui/
│       │           ├── create/CreateReminderValidationTest.kt
│       │           ├── home/HomeUiModelsTest.kt
│       │           └── reminders/ReminderViewModelTest.kt
│       └── androidTest/
│           └── kotlin/com/callora/app/
│               ├── alarm/AlarmSchedulerInstrumentedTest.kt
│               ├── data/local/ReminderDaoTest.kt
│               └── ui/
│                   ├── create/CreateReminderScreenTest.kt
│                   └── home/HomeScreenTest.kt
├── development-diary/
│   ├── Day-01/progress.md
│   ├── Day-02/progress.md
│   ├── Day-03/progress.md
│   ├── Day-04/progress.md
│   └── Day-05/progress.md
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
.\gradlew.bat testDebugUnitTest assembleDebug
```

The debug APK is generated at:

```text
app\build\outputs\apk\debug\app-debug.apk
```

On macOS/Linux:

```bash
./gradlew testDebugUnitTest assembleDebug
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
- **Day 05:** Android `AlarmManager` scheduling, exact alarm & notification permissions, `ReminderAlarmReceiver`, and temporary notifications
- **Day 06 (Next):** Alarm recovery and reliability (`BOOT_COMPLETED`, time/timezone change handling)
- **Upcoming:** Simulated incoming-call screen with Answer & Snooze, ringtone playback, and Android `TextToSpeech` integration
