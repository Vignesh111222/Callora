# Callora — Day 02 Progress

**Date:** December 22–23, 2026

## 1. Today's Objective

Upgrade Callora's Day 01 welcome screen into a polished, modern Android dashboard and add a bottom navigation structure (**Home**, **History**, and **Settings**) using Kotlin, Jetpack Compose, Material 3, and AndroidX Navigation 3 — without adding unnecessary dependencies or breaking Day 01 code.

## 2. What Was Implemented

1. **Refined Material 3 visual theme (Light & Dark):**
   - Updated `Color.kt` and `Theme.kt` with a calm slate-teal palette and full `surfaceContainer` elevation colors so cards, the bottom bar, and backgrounds separate cleanly in both light and dark themes.
   - Completed the typographic scale in `Type.kt` for clear visual hierarchy across headings, titles, body text, and labels.
2. **Added lightweight vector icons (zero new dependencies):**
   - Created crisp 24dp Material-style XML vector drawables for Home, History, Settings, Add (`+`), Calendar, Schedule clock, Bell, and Microphone in `app/src/main/res/drawable/`.
   - Kept the existing Day 01 `ic_callora_badge.xml` icon.
3. **Built reusable Jetpack Compose components (`ui/components/`):**
   - `CalloraBrandHeader.kt` — Displays the Callora logo badge, app name, tagline, and a date pill showing today's date (with responsive width and ellipsis so narrow screens never clip).
   - `ReminderCards.kt` — Contains `NextReminderCard` (for when a reminder exists), `NextReminderEmptyCard` (calm status card when no call is scheduled), `UpcomingReminderRow`, and `EmptyRemindersCard`.
   - `PlaceholderScreen.kt` — Shared milestone placeholder screen (`CalloraPlaceholderScreen`) used by both History and Settings to explain upcoming features clearly without fake buttons or switches.
4. **Upgraded the Dashboard (`HomeScreen.kt`):**
   - Callora branding header with today's date (formatted using `java.time.LocalDate`).
   - Time-of-day friendly greeting (*Good morning* / *Good afternoon* / *Good evening*) paired with **Welcome to Callora**.
   - **Next scheduled call** section with subtle fade animation (`AnimatedContent`) switching between the populated reminder card and the empty status card.
   - Prominent **Create Reminder** Material 3 button. Tapping it shows an honest Material 3 `Snackbar` explaining that reminder creation arrives in the next milestone (Day 03).
   - **Upcoming reminders** section with a count badge when items exist and a friendly **You're all caught up** empty state when no reminders exist.
   - Simulated-call note at the bottom reminding users Callora does not place real cellular calls.
   - Responsive `widthIn(max = 600.dp)` centered container so the dashboard looks clean on small phones, large phones, and landscape/tablets.
   - Light, Dark, and Populated (sample data inside `@Preview` only) Compose previews.
5. **Implemented Bottom Navigation (`NavigationKeys.kt` & `Navigation.kt`):**
   - Added `History` and `Settings` navigation keys alongside `Home`, plus a `CalloraTab` enum holding each tab's label and selected/unselected icons.
   - Built a persistent Material 3 `NavigationBar` inside `Scaffold` with **Home**, **History**, and **Settings** tabs.
   - Configured back-stack handling so tapping Back from History or Settings returns to Home before exiting the app.
6. **Created History & Settings Placeholder Screens:**
   - `HistoryScreen.kt` — Explains that answered, snoozed, and spoken reminder call logs will arrive in a future milestone.
   - `SettingsScreen.kt` — Explains that ringtone/vibration, TextToSpeech voice/speed, and snooze duration options will arrive in a future milestone.
7. **Added & Updated Tests:**
   - Added `HomeUiModelsTest.kt` (JVM unit tests for greeting selection and date formatting).
   - Updated `HomeScreenTest.kt` to preserve the Day 01 checks (`Callora`, `Welcome to Callora`) and also verify the new dashboard sections, empty state, and `Create Reminder` button.

## 3. How the Dashboard Works

- On launch, `MainActivity` loads `CalloraTheme` and `MainNavigation`.
- `MainNavigation` displays the bottom navigation bar and shows `HomeScreen` first.
- `HomeScreen` accepts `upcomingReminders: List<ReminderUiModel> = emptyList()`.
  - Because reminder storage is not built yet, the real app passes an empty list and displays the honest empty states (**No call scheduled yet** and **You're all caught up**) — no fake reminders are shown.
  - Once real reminder data is connected in later days, the earliest reminder automatically appears inside `NextReminderCard` and the list renders via `UpcomingReminderRow`.
- Pressing **Create Reminder** triggers a short Material 3 `Snackbar` explaining that reminder creation is coming on Day 03.

## 4. Jetpack Compose Components Used

- **Layout:** `Scaffold`, `Box`, `Column`, `Row`, `Spacer`, `LazyColumn`
- **Containers & Surfaces:** `Surface`, `Card`, `HorizontalDivider`
- **Navigation & Feedback:** `NavigationBar`, `NavigationBarItem`, `SnackbarHost`, `SnackbarHostState`
- **Controls & Visuals:** `Button`, `Icon`, `Text`
- **Motion:** `AnimatedContent` with `fadeIn()` / `fadeOut()` transitions
- **Responsive Modifiers:** `widthIn(max = 600.dp)`, `weight(1f)`, `fillMaxWidth()`, `padding(innerPadding)`

## 5. What Navigation Means and How It Was Implemented

**Navigation** is how an app moves the user from one screen to another (and remembers where to go back when the user presses Android's Back button).

In Callora:
- Screen routes are defined as type-safe Kotlin objects (`Home`, `History`, `Settings`) in `NavigationKeys.kt` using **AndroidX Navigation 3**.
- Tab titles and icons live in `CalloraTab`, keeping navigation metadata separate from screen UI code.
- `Navigation.kt` holds the `NavDisplay` inside a shared `Scaffold` with a persistent bottom `NavigationBar`.
- When you tap **History** or **Settings**, the back stack becomes `[Home, selectedTab]` instead of stacking unlimited duplicates. When you press **Back**, you smoothly return to **Home** first before closing the app.

## 6. Files Created or Modified

**Created:**
- `app/src/main/kotlin/com/callora/app/ui/home/HomeUiModels.kt` — `ReminderUiModel`, `greetingForTime()`, and `formatDisplayDate()`.
- `app/src/main/kotlin/com/callora/app/ui/components/CalloraBrandHeader.kt` — Reusable brand identity header and date chip.
- `app/src/main/kotlin/com/callora/app/ui/components/ReminderCards.kt` — Reusable next-reminder, empty-state, and reminder row cards.
- `app/src/main/kotlin/com/callora/app/ui/components/PlaceholderScreen.kt` — Reusable milestone placeholder screen layout.
- `app/src/main/kotlin/com/callora/app/ui/history/HistoryScreen.kt` — History placeholder tab.
- `app/src/main/kotlin/com/callora/app/ui/settings/SettingsScreen.kt` — Settings placeholder tab.
- `app/src/main/res/drawable/ic_home.xml`, `ic_home_filled.xml`, `ic_history.xml`, `ic_settings.xml`, `ic_settings_filled.xml`, `ic_add.xml`, `ic_calendar.xml`, `ic_schedule.xml`, `ic_bell.xml`, `ic_mic.xml` — Vector icons.
- `app/src/test/kotlin/com/callora/app/ui/home/HomeUiModelsTest.kt` — Local JVM unit tests.
- `development-diary/Day-02/progress.md` — This development diary.

**Modified:**
- `app/src/main/kotlin/com/callora/app/ui/theme/Color.kt` — Refined light/dark color tokens and `surfaceContainer` hierarchy.
- `app/src/main/kotlin/com/callora/app/ui/theme/Theme.kt` — Wired full Material 3 color schemes into `CalloraTheme`.
- `app/src/main/kotlin/com/callora/app/ui/theme/Type.kt` — Defined full typographic hierarchy.
- `app/src/main/res/values/strings.xml` — Added dashboard, tab, placeholder, and accessibility strings.
- `app/src/main/kotlin/com/callora/app/NavigationKeys.kt` — Added `History`, `Settings`, and `CalloraTab`.
- `app/src/main/kotlin/com/callora/app/Navigation.kt` — Added bottom `NavigationBar`, `SnackbarHost`, and multi-tab `NavDisplay`.
- `app/src/main/kotlin/com/callora/app/ui/home/HomeScreen.kt` — Replaced Day 01 intro card with the full Day 02 dashboard while preserving Day 01 identity and welcome text.
- `app/src/androidTest/kotlin/com/callora/app/ui/home/HomeScreenTest.kt` — Kept Day 01 assertions and added Day 02 dashboard checks.

## 7. Testing Results

- **Gradle Debug Build (`assembleDebug`):** **PASSED** — generated `app\build\outputs\apk\debug\app-debug.apk` (**11.82 MB**).
- **Kotlin Compilation (`compileDebugKotlin`):** **PASSED with 0 Kotlin warnings and 0 errors.**
  - Note: The pre-existing non-blocking AGP `9.0.1` vs `compileSdk 37.0` warning still appears as on Day 01.
- **Local JVM Unit Tests (`testDebugUnitTest`):** **PASSED** — `HomeUiModelsTest` ran **2 tests: 2 passed, 0 failed, 0 skipped** (`0.029s`).
- **Instrumented UI Test Compilation (`compileDebugAndroidTestKotlin`):** **PASSED** (`HomeScreenTest.kt` compiles cleanly).
- **On-Device / Emulator Testing:** **Not performed yet** — no Android device or emulator was connected via `adb devices`. Manual visual verification on a phone is listed in the final report.

## 8. Problems Encountered and Solutions

1. **Kotlin 2.3 annotation target warnings (`KT-73255`):**
   - *Problem:* The compiler warned that `@StringRes` and `@DrawableRes` on constructor properties in `CalloraTab` and `PlannedFeatureItem` will change target behavior in future Kotlin versions.
   - *Solution:* Changed them to explicit `@param:StringRes` and `@param:DrawableRes`. Rebuilding produced zero Kotlin warnings.
2. **Offline Gradle build missed test libraries:**
   - *Problem:* Running `testDebugUnitTest` with `--offline` failed because `junit:junit:4.13.2` and `kotlinx-coroutines-test` had not been downloaded on Day 01.
   - *Solution:* Re-ran the Gradle command online once so those test dependencies cached, and the build and unit tests passed cleanly.

## 9. Remaining Tasks

- Manually install and visually inspect the updated `app-debug.apk` on an Android phone (Android 8.0+) in both Light and Dark mode.
- Run `HomeScreenTest.kt` on a real device or Android Studio emulator.
- Implement actual reminder creation, local storage, scheduling, ringtone playback, simulated incoming call UI, and TextToSpeech in upcoming days.

## 10. Day 03 Objective

Build the **Create Reminder** feature and local data foundation:
- Create a clean `Reminder` model and repository/storage layer.
- Build the **Create Reminder** screen (title, spoken message, date & time picker, and basic validation).
- Save reminders and display them live in the Dashboard's **Next scheduled call** and **Upcoming reminders** sections.
