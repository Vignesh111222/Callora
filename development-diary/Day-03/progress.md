# Day 03 — Reminder Creation Screen

**Date:** December 23, 2026

## 1. Today's Goal

Build a complete, clean, and working **Create Reminder** screen for Callora and connect it to the existing Dashboard. Users should be able to type a reminder title and spoken description, choose a date and time using proper Android pickers, pick a ringtone preset, see clear error messages if something is invalid, and return to the Dashboard smoothly.

## 2. Features Implemented

1. **Create Reminder Screen (`CreateReminderScreen.kt`):**
   - Top app bar with the title **Create Reminder** and a Back arrow button.
   - **Reminder Title** input field with placeholder *Drink Water* and helper text.
   - **Reminder Description** multi-line input field with placeholder *Take a short break and drink a glass of water.* and a note explaining it will be spoken aloud during the simulated call.
   - **Date Selection** card that opens a Material 3 **Date Picker** dialog and prevents choosing past dates.
   - **Time Selection** card that opens a Material 3 **Time Picker** dialog, automatically matching the phone's 12-hour or 24-hour clock setting.
   - **Ringtone Selection** card showing **Callora Default** and opening a preset selection dialog (*Callora Default*, *Gentle Chime*, *Classic Ring*, *Morning Bell*) with an honest note that audio playback and custom ringtone files will be added in a future milestone.
   - **Save Reminder** button that validates all inputs before submitting.
   - **Cancel** button that returns to the Dashboard without closing the app.
   - Light and dark theme support, keyboard handling (`imePadding` and `Next` focus action), and Compose previews.
2. **Form Validation & Models (`CreateReminderUiModels.kt`):**
   - Pure Kotlin validation logic separated from the screen UI.
   - Trims extra spaces from the start and end of Title and Description.
   - Blocks empty Title, empty Description, past dates, and past date-and-time combinations.
   - Keeps all typed text when an error appears so the user does not have to retype anything.
   - Defines `ReminderDraft`, which is ready to connect to the Room database on Day 04.
3. **Reusable UI Components (`ReminderFormComponents.kt`):**
   - `FormSelectionTile` — clickable rounded card with icon, label, selected value, and animated red error message when invalid.
   - `RingtoneSelectionDialog` — Material 3 dialog with radio buttons for choosing a ringtone preset.
4. **Navigation Integration (`NavigationKeys.kt` & `Navigation.kt`):**
   - Tapping **Create Reminder** on the Dashboard now opens the **Create Reminder** screen instead of showing the Day 02 "coming soon" message.
   - Hides the bottom navigation bar while on the Create Reminder screen so the form has full space.
   - Submitting a valid reminder returns to the Dashboard, shows it temporarily in the current session's upcoming list, and displays a `Snackbar` stating clearly that permanent saving arrives on Day 04.
   - Existing **History** and **Settings** tabs continue to work as before.

## 3. How It Works

1. On the Dashboard, the user taps **Create Reminder**.
2. Callora opens **Create Reminder** with today's date and a default time 1 hour ahead already selected.
3. The user types a **Reminder Title** (for example, *Drink Water*) and a **Reminder Description** (for example, *Take a short break and drink a glass of water.*).
4. If the user wants a different date or time, they tap the **Date** or **Time** card to open the Material 3 picker and tap **Confirm**.
5. If they tap **Ringtone**, a dialog lets them choose from four ringtone presets.
6. When the user taps **Save Reminder**, Callora checks every field:
   - If any field is invalid, red error messages appear under the problem fields and nothing is submitted.
   - If everything is valid, Callora trims extra spaces, returns to the Dashboard, shows the reminder in the current session preview, and displays a confirmation `Snackbar`.
7. Tapping **Cancel** or the top-left **Back** arrow returns directly to the Dashboard.

## 4. Technologies Used

- **Kotlin:** The programming language used for all Android logic and UI.
- **Jetpack Compose:** Android's UI toolkit that builds screens using Kotlin functions (`@Composable`) instead of XML layouts.
- **Material 3:** Google's design system providing `OutlinedTextField`, `DatePickerDialog`, `TimePicker`, `AlertDialog`, `Button`, `OutlinedButton`, and `Snackbar`.
- **AndroidX Navigation 3:** Manages the screen back stack (`Home`, `CreateReminder`, `History`, `Settings`) so pressing Back returns cleanly to the Dashboard.
- **java.time (`LocalDate`, `LocalTime`, `LocalDateTime`):** Standard Java/Android date and time classes used to format dates/times and check if a chosen schedule is in the past.

## 5. Input Validation

Validation means checking user input before accepting it so bad or incomplete data cannot pass through.

In `validateCreateReminderForm`:
- **Title:** Leading and trailing spaces are removed with `.trim()`. If nothing is left, an error (*"Please enter a reminder title."*) is shown.
- **Description:** Leading and trailing spaces are removed with `.trim()`. If nothing is left, an error (*"Please enter a reminder description."*) is shown.
- **Date:** Past dates are blocked in the Material 3 `DatePicker` using `SelectableDates`, and also checked in code (`selectedDate.isBefore(today)`).
- **Date + Time:** Even if the date is today, choosing an earlier clock time is rejected with *"Selected date and time cannot be in the past."*
- **Preserving Input:** Whenever validation fails, only the error fields are updated; the user's typed text and selections stay intact.

## 6. Files Created

**Created:**
- `app/src/main/kotlin/com/callora/app/ui/create/CreateReminderUiModels.kt` — Form state, `RingtoneOption`, `ReminderDraft`, validation function, and date/time formatting helpers.
- `app/src/main/kotlin/com/callora/app/ui/create/CreateReminderScreen.kt` — Full Create Reminder screen with Material 3 DatePicker, TimePicker, Ringtone dialog, validation, and Light/Dark previews.
- `app/src/main/kotlin/com/callora/app/ui/components/ReminderFormComponents.kt` — Reusable `FormSelectionTile` and `RingtoneSelectionDialog` composables.
- `app/src/main/res/drawable/ic_arrow_back.xml`, `ic_music_note.xml`, `ic_check.xml` — Vector icons for the top bar, ringtone card, and save button.
- `app/src/test/kotlin/com/callora/app/ui/create/CreateReminderValidationTest.kt` — 9 JVM unit tests for form validation, trimming, midnight rollover, and formatting.
- `app/src/androidTest/kotlin/com/callora/app/ui/create/CreateReminderScreenTest.kt` — Instrumented Compose UI tests for form rendering, error messages, and valid submission.
- `development-diary/Day-03/progress.md` — This development diary.

**Modified:**
- `app/src/main/res/values/strings.xml` — Added labels, placeholders, helper texts, ringtone options, error messages, and accessibility descriptions.
- `app/src/main/kotlin/com/callora/app/NavigationKeys.kt` — Added the `CreateReminder` route key.
- `app/src/main/kotlin/com/callora/app/Navigation.kt` — Wired `CreateReminderScreen` into `NavDisplay`, hid the bottom bar on the form screen, and added session-only feedback on save.

## 7. Testing Results

- **Gradle Debug Build (`.\gradlew.bat assembleDebug --no-daemon`):** **PASSED** — generated `app\build\outputs\apk\debug\app-debug.apk` (`12,408,389` bytes / ~11.83 MB).
- **Kotlin Compilation (`compileDebugKotlin` & `compileDebugAndroidTestKotlin`):** **PASSED** with 0 errors and 0 Kotlin warnings (only the pre-existing AGP 9.0.1 vs `compileSdk 37.0` notice).
- **Local JVM Unit Tests (`testDebugUnitTest`):** **PASSED** — **11 tests total, 11 passed, 0 failed, 0 skipped**:
  - `CreateReminderValidationTest`: 9 passed (`0.057s`)
  - `HomeUiModelsTest`: 2 passed (`0.001s`)
- **On-Device / Emulator Launch & Instrumented UI Tests:** **Not executed on a live device yet** — `adb devices` showed no connected Android phone or emulator on this computer. `CreateReminderScreenTest` and `HomeScreenTest` compiled cleanly and are ready to run on a physical device or emulator.

## 8. Problems Encountered

1. **Midnight rollover edge case in default time:**
   - Choosing a default time by adding 1 hour to `LocalTime` alone would wrap `23:30` to `00:30` while keeping today's date, which would make the default time appear in the past.
2. **Sandbox access restrictions on Gradle wrapper lock & GitHub Desktop `git.exe`:**
   - Running Gradle inside the restricted sandbox hit an access-denied error on `C:\Users\VIGNESH\.gradle\wrapper\dists\...` and `git.exe` inside `AppData\Local\GitHubDesktop`.

## 9. Solutions

1. **Fixed midnight rollover:** Replaced `defaultInitialTime()` with `defaultInitialDateTime(now: LocalDateTime)` so adding 1 hour rolls both the date and time forward together when crossing midnight. Verified with a unit test (`defaultInitialDateTime_nearMidnight_rollsOverToNextDay`).
2. **Ran Gradle and Git outside the restricted sandbox:** Used `BypassSandbox` for Gradle builds and Git commands while keeping all code edits inside the Callora workspace.

## 10. Incomplete Work

- **Permanent Storage (Database):** Reminders submitted today are only held in memory for the current app session and disappear if the app is closed. Room database persistence is planned for Day 04.
- **Ringtone Audio Playback & Custom Picker:** Only the UI and preset structure are built; playing audio previews or picking a custom audio file from the phone is not implemented yet.
- **Live Device / Emulator Testing:** Manual visual inspection and instrumented UI tests (`CreateReminderScreenTest`, `HomeScreenTest`) have not been run on a physical Android phone or emulator yet.

## 11. What I Learned

- How **state hoisting** and **unidirectional data flow** work in Jetpack Compose: keeping form state in one `CreateReminderFormState` object makes validation predictable and keeps user input safe when errors occur.
- How Material 3 `DatePickerDialog` (`SelectableDates`) and `TimePicker` (`is24Hour`) work in Compose.
- Why separating pure Kotlin validation logic from Compose UI makes it fast and easy to test edge cases (like midnight rollover and whitespace trimming) with JVM unit tests.

## 12. Tomorrow's Objective

On **Day 04**, integrate the **Room database** so reminders created in the **Create Reminder** screen are saved permanently on the device, loaded automatically on the Dashboard, and preserved across app restarts.
