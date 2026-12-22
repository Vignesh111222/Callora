# Callora — Day 01 Progress

**Date:** December 22, 2026

## Today's Goal

Initialize the native Android project for **Callora**, set up a clean starting structure with Kotlin, Jetpack Compose, Material 3, and Gradle Kotlin DSL, create a simple welcome home screen, prepare documentation and `.gitignore`, and connect the project to GitHub.

## Work Completed

1. Set up the local Android development environment:
   - Installed **Android CLI** (`1.1.17205650`).
   - Installed **Android SDK Platform 37.0**, **Build-Tools 37.0.0**, and **Platform-Tools**.
   - Downloaded and extracted **Amazon Corretto JDK 17** (`jdk17.0.21_1`).
2. Created the native Android project **Callora** using the official `empty-activity` Compose template:
   - Application ID and namespace: `com.callora.app`
   - Minimum SDK: **API 26** (Android 8.0 Oreo)
   - Build system: **Gradle Kotlin DSL** with Version Catalog (`gradle/libs.versions.toml`)
3. Cleaned up unused template boilerplate (`DataRepository.kt`, `MainScreen.kt`, `MainScreenViewModel.kt`, and matching template test stubs) so the codebase stays simple and easy to understand.
4. Built a clean Material 3 welcome home screen (`HomeScreen.kt`):
   - Top app bar displaying **Callora**.
   - Phone-and-sound-wave vector icon badge (`ic_callora_badge.xml`).
   - Welcome title (**Welcome to Callora**), subtitle, and a card explaining the simulated voice-call reminder concept.
   - Clear note that Callora simulates calls inside the app and does **not** make real cellular phone calls.
   - Day 01 status badge.
   - Accessible light and dark color schemes in `Color.kt` and `Theme.kt`.
   - All visible text stored in `app/src/main/res/values/strings.xml`.
5. Wrote a Compose instrumented UI test file (`HomeScreenTest.kt`) that checks whether **Callora** and **Welcome to Callora** are displayed.
6. Replaced `.gitignore` with a comprehensive Android `.gitignore` that excludes build outputs, `local.properties`, IDE caches, APKs, and signing secrets.
7. Created an initial `README.md` describing the project concept, tech stack, folder structure, build steps, and roadmap.
8. Initialized Git on branch `main` and connected the remote repository `https://github.com/Vignesh111222/Callora.git` (confirmed empty before committing).
9. Successfully built the debug APK (`app-debug.apk`).

## Technologies Used (Simple Explanations)

- **Kotlin:** The official modern programming language for Android apps. It is concise, readable, and helps prevent common bugs like null-pointer crashes.
- **Jetpack Compose:** Android's modern toolkit for building screens directly in Kotlin code instead of older XML layout files.
- **Material 3:** Google's current design system for Android apps. It provides ready-made components (like top bars, cards, and typography) and handles light and dark themes cleanly.
- **AndroidX Navigation 3:** The navigation library included with the official template to manage moving between screens (ready for future reminder and call screens).
- **Gradle (Kotlin DSL) & Version Catalog:** The build tool that compiles the Kotlin code, manages dependencies in `gradle/libs.versions.toml`, and packages the app into an APK file.
- **Git & GitHub:** Version control tools used to save project snapshots (commits) and back them up safely to a remote repository.
- **Amazon Corretto JDK 17:** The Java Development Kit required by Gradle and the Android Gradle Plugin to compile Android apps.

## Files Created / Updated

- `.gitignore` — Excludes generated build files, local SDK paths, IDE files, APKs, and keystores/secrets.
- `README.md` — Initial project overview, tech stack, structure, build guide, and roadmap.
- `development-diary/Day-01/progress.md` — This development diary.
- `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties` — Root Gradle Kotlin DSL configuration.
- `gradle/libs.versions.toml` — Version Catalog defining plugins and libraries.
- `gradle/wrapper/` & `gradlew` / `gradlew.bat` — Gradle Wrapper (Gradle `9.1.0`).
- `app/build.gradle.kts` — App module settings (`com.callora.app`, `minSdk = 26`, `compileSdk` `37.0`, `targetSdk = 37`, Compose enabled).
- `app/src/main/AndroidManifest.xml` — App manifest registering `MainActivity`.
- `app/src/main/kotlin/com/callora/app/MainActivity.kt` — Entry point that enables edge-to-edge display and loads `CalloraTheme` + `MainNavigation`.
- `app/src/main/kotlin/com/callora/app/NavigationKeys.kt` — Defines the `Home` navigation key.
- `app/src/main/kotlin/com/callora/app/Navigation.kt` — Displays `HomeScreen` via Navigation 3.
- `app/src/main/kotlin/com/callora/app/ui/home/HomeScreen.kt` — Welcome home screen composable with light and dark previews.
- `app/src/main/kotlin/com/callora/app/ui/theme/Color.kt` — Material 3 light and dark color tokens.
- `app/src/main/kotlin/com/callora/app/ui/theme/Theme.kt` — `CalloraTheme` applying the color schemes and typography.
- `app/src/main/kotlin/com/callora/app/ui/theme/Type.kt` — Typography configuration.
- `app/src/main/res/drawable/ic_callora_badge.xml` — Simple vector icon for the home screen.
- `app/src/main/res/values/strings.xml` — App name and home screen text resources.
- `app/src/main/res/values/themes.xml` — Base Android window theme.
- `app/src/main/res/mipmap-*/` & `app/src/main/res/xml/` — Default launcher icons and backup/extraction rules generated by the template.
- `app/src/androidTest/kotlin/com/callora/app/ui/home/HomeScreenTest.kt` — Compose UI test for `HomeScreen`.

## Build and Testing Results

- **Gradle Debug Build (`.\gradlew.bat assembleDebug --no-daemon`):** **PASSED**
  - Result: `BUILD SUCCESSFUL in 10m 37s` (36 actionable tasks executed).
  - Output APK: `app\build\outputs\apk\debug\app-debug.apk` (**11.34 MB**).
  - Note: Gradle printed a non-blocking warning that AGP `9.0.1` was tested up to compile SDK `36.1`, while this project compiles against `37.0` (the latest template SDK). The build still completed cleanly.
- **Manual App Launch / Visual Testing:** **Not performed yet** — no physical Android device or emulator is connected on this computer.
- **Automated Tests (`HomeScreenTest.kt`):** **Written, not executed yet** — instrumented Compose tests require a connected Android device or emulator.
- **GitHub Push:** Pending at the time this diary file was written; the commit will be pushed immediately after checking and staging all files.

## Problems Encountered and Solutions

1. **No JDK 17 or Android SDK installed initially:**
   - *Solution:* Installed Android CLI, Android SDK Platform `37.0`, Build-Tools `37.0.0`, and Platform-Tools. Because only Java 8 JRE was installed, downloaded a portable JDK 17 for Gradle.
2. **Slow JDK download speeds (`winget` stalled, Adoptium ~40 KB/s):**
   - *Solution:* Tested alternative official JDK 17 mirrors and switched to **Amazon Corretto JDK 17**, which downloaded noticeably faster (~560 KB/s peak) and supported resuming.
3. **Android SDK platform naming mismatch (`android-37` vs `android-37.0`):**
   - *Problem:* The generated template used `compileSdk = 37`, which made AGP look for `platforms/android-37`, while the SDK Manager installed `platforms/android-37.0` (`AndroidVersion.ApiLevel=37.0`).
   - *Solution:* Updated `app/build.gradle.kts` to use `compileSdk { version = release(37) { minorApiLevel = 0 } }`. After that, Gradle resolved `platforms/android-37.0` and built cleanly.

## Incomplete Tasks

- Run the app manually on a physical Android phone (Android 8.0+) or an Android Studio emulator to inspect the light/dark layout.
- Execute `HomeScreenTest.kt` on an Android device or emulator.
- Reminder creation, local storage, scheduling, ringtone playback, simulated incoming call screen, and TextToSpeech are intentionally left for future days.

## Day 02 Objective

Design and implement the foundation for reminders:
- Create a clean `Reminder` data model (title, spoken message, scheduled time, enabled state, snooze duration).
- Build a simple UI on the home screen to view saved reminders and navigate to an **Add Reminder** screen.
- Add basic local persistence (or an in-memory/repository layer ready for Room) so reminders can be created and listed.
