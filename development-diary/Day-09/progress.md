# Day 09 — Natural Voice Announcement System

**Date:** December 28, 2026

## 1. Today's Goal

Add an offline voice announcement system to Callora using Android `TextToSpeech` so that when the user presses **Answer** on the incoming-call screen, Callora stops the ringtone and speaks the reminder aloud in a natural, friendly, conversational way—with zero paid APIs or internet access required.

## 2. How Android TextToSpeech Works

**Android `TextToSpeech` (TTS)** is the built-in system engine on Android phones that converts written text into spoken audio offline. It is **not** an AI rewriting model—it reads whatever text we pass to it using voices installed on the phone.

In Callora, `CalloraTextToSpeechManager` manages a **single shared `TextToSpeech` instance** so we never waste memory creating duplicate engines:
- Declares `<intent><action android:name="android.intent.action.TTS_SERVICE" /></intent>` inside `<queries>` in `AndroidManifest.xml` so Android 11+ allows finding TTS engines.
- Checks initialization status (`TextToSpeech.SUCCESS`).
- Checks language support (`LANG_MISSING_DATA` / `LANG_NOT_SUPPORTED`) and falls back safely from the user's selected voice/language to the device default or `Locale.US`.
- Requests transient audio focus (`AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`) and stops speech safely if another app takes audio focus.
- Uses `QUEUE_FLUSH` so two announcements never overlap.

## 3. How Reminder Descriptions Become Spoken Announcements

Because Android `TextToSpeech` only reads text verbatim, Callora uses a lightweight offline rule-based formatter called `ReminderMessageGenerator`:
1. Cleans extra whitespace, line breaks, and duplicate punctuation.
2. Uses the reminder title if the description is empty (or a safe generic message if both are empty).
3. Truncates very long descriptions cleanly at a sentence or word boundary (`MAX_SPOKEN_CHARS = 350`).
4. Strips redundant prefixes such as `"Remember to "` or `"Don't forget to "` so it never produces awkward doubled phrases like `"Remember to remember to..."`.
5. Gently converts first-person words (`my` -> `your`, `me` -> `you`, `I` -> `you`) using whole-word boundaries while preserving acronyms such as `API` and `PM`.
6. Wraps the cleaned text in natural phrasing without inventing dates, times, or extra commitments.

## 4. How Announcement Styles Work

Callora supports three offline announcement styles selectable in **Settings**:
1. **Friendly** (default) — rotates warm introductions and occasional short closings using `reminderId` as a seed so consecutive reminders do not always sound identical. Example: *"Hey! Just a reminder. You need to complete your assignment before 6 PM. Make sure you get it done!"*
2. **Direct** — short and clear. Example: *"Reminder. Finish your project report."*
3. **Casual** — relaxed everyday phrasing. Example: *"Hey! Remember to call your mother at 7 PM."*

## 5. How Voice Settings Are Saved

`VoiceSettings.kt` defines `VoiceSettings` (`style`, `speechRate` clamped `0.75x..1.25x`, `pitch` clamped `0.80x..1.20x`, `languageTag`, `voiceName`) and persists them locally via `SharedPreferencesVoiceSettingsRepository` (`callora_voice_settings`).

The **Settings** screen (`SettingsScreen.kt`) now replaces the Day 02 placeholder with:
- Announcement style radio cards and a live preview sentence.
- Offline language and voice pickers populated from Android `TextToSpeech`.
- Speech speed (`0.75x–1.25x`) and voice pitch (`0.80x–1.20x`) sliders.
- **Test Voice** / **Stop** button and **Reset to Defaults**.
- Automatic persistence so settings remain after restarting the app.

## 6. How Answer Connects to Speech

1. When the user taps **Answer**, `IncomingCallActivity` calls `actionProcessor.answerReminder(reminderId)`.
2. Ringtone playback stops immediately, the incoming notification is cancelled, and Room updates the reminder to `ANSWERED` (`completedAt = null`).
3. Callora loads saved `VoiceSettings`, generates the natural message with `ReminderMessageGenerator`, and switches `IncomingCallScreen` to `IncomingCallStage.Speaking` (showing a speaking icon, pulse animation, the spoken text, and a **Stop Speaking** button).
4. `CalloraTextToSpeechManager.speakReminder(...)` prevents duplicate speech using `SpeechDeduplicationGuard`.
5. When speech finishes naturally (`onDone`), `actionProcessor.completeReminder(reminderId)` updates Room to `COMPLETED` with `completedAt = now`, and the UI shows `IncomingCallStage.Finished` with a **Close** button.
6. If the user taps **Stop Speaking**, moves the app to the background (`onStop`), or TTS encounters an error, speech stops cleanly and the reminder stays `ANSWERED` (it is **not** marked `COMPLETED`).

## 7. Files Created and Modified

**Created:**
- `app/src/main/kotlin/com/callora/app/voice/VoiceSettings.kt` — `AnnouncementStyle`, `VoiceSettings`, `VoiceSettingsRepository`, and `SharedPreferencesVoiceSettingsRepository`.
- `app/src/main/kotlin/com/callora/app/voice/ReminderMessageGenerator.kt` — Offline rule-based conversational message generator.
- `app/src/main/kotlin/com/callora/app/voice/CalloraTextToSpeechManager.kt` — Shared `TextToSpeech` manager and `SpeechDeduplicationGuard`.
- `app/src/main/res/drawable/ic_volume_up.xml` & `ic_stop.xml` — Vector icons for speaking and stop actions.
- `app/src/test/kotlin/com/callora/app/voice/ReminderMessageGeneratorTest.kt` — 6 unit tests for styles, pronoun conversion, deduplication, empty/long text, and settings clamping.
- `app/src/test/kotlin/com/callora/app/voice/SpeechDeduplicationGuardTest.kt` — 2 unit tests for duplicate speech blocking and manual stop handling.
- `development-diary/Day-09/progress.md` — This development diary.

**Modified:**
- `app/src/main/AndroidManifest.xml` — Added `<queries>` for `android.intent.action.TTS_SERVICE`.
- `app/src/main/kotlin/com/callora/app/alarm/IncomingCallActionProcessor.kt` — Added `completeReminder(reminderId)` and `IncomingCallActionResult.Completed`.
- `app/src/main/kotlin/com/callora/app/ui/call/IncomingCallScreen.kt` — Added `IncomingCallStage` (`Ringing`, `Speaking`, `Finished`), **Stop Speaking**, and **Close** controls.
- `app/src/main/kotlin/com/callora/app/ui/call/IncomingCallActivity.kt` — Wired **Answer** -> TTS announcement -> completion/stop/error lifecycle and background stop handling.
- `app/src/main/kotlin/com/callora/app/ui/settings/SettingsScreen.kt` — Replaced placeholder with real Voice Settings UI.
- `app/src/main/kotlin/com/callora/app/Navigation.kt` — Connected `SharedPreferencesVoiceSettingsRepository`, `CalloraTextToSpeechManager`, and speech-record reset when editing reminders.
- `app/src/main/res/values/strings.xml` — Added speaking/completion states and Voice Settings strings.
- `app/src/test/kotlin/com/callora/app/alarm/IncomingCallActionProcessorTest.kt` — Added `completeReminder` test.
- `app/src/androidTest/kotlin/com/callora/app/ui/call/IncomingCallScreenTest.kt` — Added `Speaking` stage UI test.

## 8. Tests Performed and Results

- **Gradle Build & Test (`.\gradlew.bat testDebugUnitTest compileDebugAndroidTestKotlin assembleDebug --no-daemon`):** **PASSED** (`BUILD SUCCESSFUL in 45s`, 0 errors, 0 Kotlin warnings).
- **Local JVM Unit Tests (`testDebugUnitTest`):** **46 tests total, 46 passed, 0 failed, 0 skipped**:
  - `ReminderMessageGeneratorTest`: 6 passed (`0.023s`).
  - `SpeechDeduplicationGuardTest`: 2 passed (`0.001s`).
  - `IncomingCallActionProcessorTest`: 6 passed (`0.092s`).
  - `AlarmRecoveryCoordinatorTest`: 3 passed (`0.285s`).
  - `ReminderAlarmHandlerTest`: 9 passed (`0.046s`).
  - `RingtonePlaybackTest`: 2 passed (`0.003s`).
  - `ReminderViewModelTest`: 7 passed (`0.139s`).
  - `CreateReminderValidationTest`: 9 passed (`0.037s`).
  - `HomeUiModelsTest`: 2 passed (`0.002s`).
- **Instrumented Tests (`compileDebugAndroidTestKotlin`):** Compiled cleanly (`IncomingCallScreenTest` and all prior instrumented tests).
- **Physical Device / Emulator Testing:** **Not executed on a live device** (`adb.exe devices` showed no connected device or emulator). Hearing actual TTS audio quality, testing offline language/voice packs, adjusting speed/pitch sliders live, tapping **Stop Speaking**, and confirming settings survive an app restart require manual testing on an Android phone.

## 9. Problems and Solutions

- **Separating manual stop from completion:** `UtteranceProgressListener.onDone` and `onStop` can race if the user taps **Stop Speaking** near the end of a sentence. Solved by tracking a `manuallyStopped` flag inside `CalloraTextToSpeechManager` synchronized lock and distinguishing `markCompletedNaturally` from `markStoppedOrErrored` in `SpeechDeduplicationGuard` so manual stops never mark a reminder `COMPLETED`.
- **Re-announcing edited reminders:** Once a reminder speaks naturally, `SpeechDeduplicationGuard` blocks it from repeating. Calling `resetReminderSpeechRecord(id)` inside `Navigation.kt` when an existing reminder is edited ensures the updated reminder can speak again when its new alarm fires.

## 10. Incomplete Functionality

- Live on-device verification of TTS audio playback, voice/language selection, and background interruption.
- Optional future enhancements (Day 10+): end-to-end polish, accessibility audit, release readiness, and README update.

## 11. What I Learned

- Why Android 11+ needs `<queries>` for `TTS_SERVICE` to discover installed speech engines.
- How to keep `TextToSpeech` as a single shared instance with graceful fallback when voices or language data are missing.
- How offline rule-based phrasing improves robotic reminder announcements without needing internet access or paid AI APIs.

## 12. Day 10 Plan

End-to-end testing, UI/UX polish, documentation updates (including `README.md`), and preparing Callora for reliable daily use on a real Android phone.
