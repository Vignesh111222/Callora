# Day 04 — Room Database and Persistent Reminder Management

**Date:** December 23, 2026

## 1. Today's Goal

Add a real **Room database** to Callora so reminders are saved permanently on the phone instead of disappearing when the app closes. Connect the Dashboard and the **Create Reminder** screen to Room, and add full **Edit** and **Delete** (with confirmation dialog) support.

## 2. What a Database Is

A **database** is an organized storage place inside your phone that keeps app data safe even after you close the app or restart your phone. Think of it like a spreadsheet with tables, rows, and columns:
- A **table** holds one type of data (for Callora, the `reminders` table).
- Each **row** is one reminder.
- Each **column** is one piece of information (title, description, scheduled time, status, etc.).

## 3. Why Callora Needs Room

On Day 03, reminders were only kept in temporary memory (`remember { mutableStateListOf(...) }`). That meant closing Callora erased every reminder.

**Room** is Google's official Android library for working with the built-in SQLite database. It lets us write clean Kotlin code instead of error-prone raw SQL strings, checks our database queries while the app builds, and works smoothly with **Kotlin Coroutines** and **Flow**.

## 4. What an Entity Is

An **Entity** is a Kotlin data class that defines one table in the database.

In Callora, `ReminderEntity` (`reminders` table) stores:
- `id` — unique auto-generated ID (`Long`).
- `title` — reminder title.
- `description` — spoken reminder description.
- `scheduledAt` — scheduled date and time stored safely as UTC epoch milliseconds (`Long`).
- `ringtoneUri` — selected ringtone preset ID (nullable).
- `status` — `ReminderStatus` (`UPCOMING`, `COMPLETED`, `SNOOZED`, `DISMISSED`, `MISSED`).
- `createdAt` — when the reminder was created.
- `updatedAt` — when the reminder was last changed.
- `completedAt` — when it was completed (nullable, ready for future days).
- `snoozedUntil` — when a snoozed call should ring again (nullable, ready for future days).

## 5. What a DAO Does

**DAO** stands for **Data Access Object**. It is a Kotlin interface that lists all the database actions Callora can run:
- `insertReminder` — save a new reminder.
- `observeAllReminders` — watch all reminders sorted by `scheduledAt` ascending using `Flow`.
- `observeRemindersByStatus` — watch reminders filtered by status (default `UPCOMING`).
- `getReminderById` — load one reminder for editing.
- `updateReminder` — save changes to an existing reminder.
- `deleteReminder` / `deleteReminderById` — remove a reminder.

## 6. What a Repository Does

A **Repository** sits between the ViewModel and the database (`ReminderRepository` interface and `RoomReminderRepository` implementation). It hides Room details from the rest of the app so the ViewModel is easy to read and easy to test with a fake repository in unit tests.

## 7. What a ViewModel Does

A **ViewModel** (`ReminderViewModel`) holds UI state and runs database work safely in the background using **Kotlin Coroutines** (`viewModelScope`). It:
- Exposes `dashboardState` (`isLoading`, `reminders`, `errorMessage`) as a `StateFlow`.
- Handles creating, loading, updating, and deleting reminders.
- Catches database errors cleanly instead of crashing the app.
- Survives screen rotations so the UI doesn't lose its data.

## 8. How Reminders Are Saved

1. The user fills out the **Create Reminder** screen and taps **Save Reminder**.
2. Callora validates the title, description, date, and time.
3. `ReminderViewModel.saveReminder(...)` creates a `ReminderEntity` (or updates the existing one when editing) and calls `repository.insertReminder(...)` or `repository.updateReminder(...)`.
4. The app waits for Room to finish writing. Only after Room returns success does Callora navigate back to the Dashboard and show a confirmation `Snackbar` (*"Drink Water" saved.*).
5. If saving fails, Callora stays on the form screen and shows an error message instead of pretending it worked.

## 9. How Reminders Are Retrieved

- `MainNavigation` creates the singleton `CalloraDatabase.getInstance(context)` (with **no** destructive fallback migration so user data is never silently wiped).
- `ReminderViewModel` collects `repository.observeAllReminders()` as a `Flow`.
- `MainNavigation` observes `dashboardState` using `collectAsStateWithLifecycle()`.
- Whenever a reminder is inserted, edited, or deleted in Room, the `Flow` automatically emits the updated list sorted by scheduled time, and the Dashboard redraws smoothly.
- When there are no reminders, the Dashboard shows the existing empty state.

## 10. How Edit and Delete Work

- **Edit:** Tapping **Edit** on a reminder card opens the same **Create Reminder** screen with the reminder's ID (`CreateReminder(reminderId = id)`). Callora loads the existing record from Room, fills the form, changes the title to **Edit Reminder** and button to **Save Changes**, and updates the existing row in Room while keeping `createdAt` unchanged and updating `updatedAt`.
- **Delete:** Tapping **Delete** opens a confirmation dialog (*"Delete reminder?"*). The reminder is only deleted from Room after the user confirms. Canceling leaves the reminder untouched.

## 11. Files Created and Modified

**Created:**
- `app/src/main/kotlin/com/callora/app/data/local/ReminderStatus.kt` — `ReminderStatus` enum (`UPCOMING`, `COMPLETED`, `SNOOZED`, `DISMISSED`, `MISSED`).
- `app/src/main/kotlin/com/callora/app/data/local/ReminderEntity.kt` — Room entity defining the `reminders` table.
- `app/src/main/kotlin/com/callora/app/data/local/ReminderConverters.kt` — Type converter for saving `ReminderStatus` as text.
- `app/src/main/kotlin/com/callora/app/data/local/ReminderDao.kt` — Room DAO with Flow queries and CRUD suspend functions.
- `app/src/main/kotlin/com/callora/app/data/local/CalloraDatabase.kt` — Singleton Room database (`version = 1`, no destructive fallback).
- `app/src/main/kotlin/com/callora/app/data/repository/ReminderRepository.kt` — Repository interface and Room implementation.
- `app/src/main/kotlin/com/callora/app/ui/reminders/ReminderViewModel.kt` — ViewModel managing reactive state, CRUD operations, and error handling.
- `app/src/main/res/drawable/ic_edit.xml`, `ic_delete.xml` — Vector icons for Edit and Delete actions.
- `app/src/test/kotlin/com/callora/app/ui/reminders/ReminderViewModelTest.kt` — 4 unit tests covering sorting, editing, deleting, and error handling.
- `app/src/androidTest/kotlin/com/callora/app/data/local/ReminderDaoTest.kt` — Instrumented Room DAO test for insert, sort, update, and delete.
- `development-diary/Day-04/progress.md` — This development diary.

**Modified:**
- `gradle/libs.versions.toml` — Added KSP (`2.3.16`) and Room (`2.8.5`).
- `app/build.gradle.kts` — Enabled KSP plugin and added Room runtime, ktx, compiler (`ksp`), and testing dependencies.
- `app/src/main/kotlin/com/callora/app/ui/create/CreateReminderUiModels.kt` — Added `RingtoneOption.fromId()`, `ReminderDraft.toEpochMillis()`, and `ReminderEntity.toFormState()`.
- `app/src/main/kotlin/com/callora/app/ui/create/CreateReminderScreen.kt` — Added edit mode, initial loading indicator, saving state, and error banner.
- `app/src/main/kotlin/com/callora/app/ui/home/HomeUiModels.kt` — Updated `ReminderUiModel` ID to `Long`, added `status`, and added `ReminderEntity.toUiModel()`.
- `app/src/main/kotlin/com/callora/app/ui/home/HomeScreen.kt` — Added loading, error banner, and Edit/Delete callbacks.
- `app/src/main/kotlin/com/callora/app/ui/components/ReminderCards.kt` — Added status chip, Edit/Delete actions, and `DeleteReminderConfirmationDialog`.
- `app/src/main/kotlin/com/callora/app/NavigationKeys.kt` — Updated `CreateReminder` to accept optional `reminderId: Long? = null`.
- `app/src/main/kotlin/com/callora/app/Navigation.kt` — Wired `CalloraDatabase`, `RoomReminderRepository`, `ReminderViewModel`, edit loading, real save feedback, and delete confirmation dialog.
- `app/src/main/res/values/strings.xml` — Added edit, status, loading, delete dialog, and database feedback strings.

## 12. Tests Performed and Actual Results

- **Gradle Debug Build (`.\gradlew.bat testDebugUnitTest compileDebugAndroidTestKotlin assembleDebug --no-daemon`):** **PASSED** (`BUILD SUCCESSFUL in 37s`, 0 errors, 0 Kotlin warnings; only the pre-existing AGP 9.0.1 vs `compileSdk 37.0` notice).
- **APK Generated:** `app\build\outputs\apk\debug\app-debug.apk` (`12,462,809` bytes / ~11.89 MB).
- **Local JVM Unit Tests (`testDebugUnitTest`):** **15 tests total, 15 passed, 0 failed, 0 skipped**:
  - `ReminderViewModelTest`: 4 passed (`0.37s`) — save & sort, edit round-trip (`createdAt` preserved, `updatedAt` updated), delete, and error capture/clearing.
  - `CreateReminderValidationTest`: 9 passed (`0.014s`).
  - `HomeUiModelsTest`: 2 passed (`0.0s`).
- **Instrumented Tests (`compileDebugAndroidTestKotlin`):** Compiled cleanly (`ReminderDaoTest`, `CreateReminderScreenTest`, `HomeScreenTest`).
- **On-Device / Emulator Persistence Testing:** **Not executed on a live device yet** — no Android device or emulator is connected to this computer.

## 13. Problems Encountered

1. **KSP plugin version `2.3.20` not found:**
   - The first build failed because `com.google.devtools.ksp` `2.3.20` does not exist in Maven Central (starting with KSP 2.3.x, KSP versions are standalone and no longer tied to exact Kotlin patch numbers).
2. **`clearError()` could not clear Flow read errors:**
   - `ReminderViewModelTest` failed on `assertNull(viewModel.dashboardState.value.errorMessage)` because `.catch` was placed *after* `combine(...)`, bypassing `operationError`.

## 14. How Problems Were Fixed

1. **Switched to KSP `2.3.16`** in `gradle/libs.versions.toml` (which also includes compatibility fixes for AGP built-in Kotlin). Gradle resolved KSP and Room cleanly.
2. **Moved `.catch` onto `repository.observeAllReminders()`** inside `combine(...)`, storing the error in `operationError` and emitting `emptyList()`. Now `clearError()` clears both read and write errors. Re-ran tests and all 15 passed.

## 15. Remaining Issues

- **Live device testing:** Reopening the app after closing, editing/deleting on a real screen, and running `ReminderDaoTest` on an Android phone or emulator still need to be performed manually.
- **No alarm scheduling yet:** Reminders are stored with statuses and timestamps, but they do not ring automatically yet.
- **Room schema export:** `exportSchema = false` is currently set for simplicity; before shipping schema migrations in production, enabling schema export to JSON is recommended.

## 16. What I Learned

- How **Room** connects `Entity`, `DAO`, `Database`, `Repository`, and `ViewModel` into a clean, testable data layer.
- Why **Flow** makes the UI stay automatically in sync with the database without manual refresh calls.
- Why **unit tests** are valuable: `ReminderViewModelTest` caught a real bug in error-clearing logic immediately.
- How **KSP 2.3.x** uses standalone version numbers independent of the Kotlin patch version.

## 17. Day-05 Objective: Alarm Scheduling

On **Day 05**, implement Android **alarm scheduling** (`AlarmManager` / `BroadcastReceiver`) so saved reminders actually trigger at their scheduled time, handle permissions cleanly, and cancel/reschedule alarms when reminders are edited or deleted.
