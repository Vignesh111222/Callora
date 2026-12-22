# Callora

Callora is a native Android reminder application built with **Kotlin**, **Jetpack Compose**, and **Material 3**.

At a scheduled time, Callora will simulate an incoming phone call, play a ringtone, and show **Answer** and **Snooze** options. When you answer, Callora will speak your reminder aloud in natural conversational language using Android `TextToSpeech`.

> **Note:** Callora simulates an incoming call inside the app. It does **not** make real cellular phone calls.

## Current Status — Day 01

Project initialization is complete with a clean starting architecture and a Material 3 welcome screen displaying the Callora name and introduction. Reminder scheduling, ringtone playback, incoming call simulation, and TextToSpeech are planned for upcoming days.

## Tech Stack

- **Language:** Kotlin
- **UI Toolkit:** Jetpack Compose + Material 3
- **Navigation:** AndroidX Navigation 3
- **Build System:** Gradle (Kotlin DSL) with Version Catalog (`gradle/libs.versions.toml`)
- **Application ID:** `com.callora.app`
- **Minimum SDK:** API 26 (Android 8.0 Oreo)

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
│       │   │   └── ui/
│       │   │       ├── home/
│       │   │       │   └── HomeScreen.kt
│       │   │       └── theme/
│       │   │           ├── Color.kt
│       │   │           ├── Theme.kt
│       │   │           └── Type.kt
│       │   └── res/
│       └── androidTest/
│           └── kotlin/com/callora/app/ui/home/
│               └── HomeScreenTest.kt
├── development-diary/
│   └── Day-01/
│       └── progress.md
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

### Build from Command Line

On Windows (PowerShell or Command Prompt):

```powershell
.\gradlew.bat assembleDebug
```

The debug APK is generated at:

```text
app\build\outputs\apk\debug\app-debug.apk
```

On macOS/Linux:

```bash
./gradlew assembleDebug
```

### Run in Android Studio

1. Open the `Callora` folder in Android Studio.
2. Wait for Gradle Sync to finish.
3. Select an Android emulator or physical device (Android 8.0 / API 26 or newer).
4. Click **Run**.

## Roadmap (Planned)

- **Day 01:** Project initialization, Compose + Material 3 setup, welcome screen, Git & GitHub setup
- **Day 02:** Reminder data model, local storage foundation, and basic reminder creation UI
- **Upcoming:** Exact scheduling, simulated incoming call screen with Answer & Snooze, ringtone playback, and Android `TextToSpeech` integration
