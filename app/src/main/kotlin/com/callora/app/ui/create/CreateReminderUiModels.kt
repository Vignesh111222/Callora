package com.callora.app.ui.create

import androidx.annotation.StringRes
import com.callora.app.R
import com.callora.app.data.local.ReminderEntity
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Available ringtone presets for the Create Reminder form.
 * Actual audio playback and custom device ringtone selection will be added in a later milestone.
 */
enum class RingtoneOption(
    val id: String,
    @param:StringRes val labelRes: Int,
    @param:StringRes val descriptionRes: Int,
) {
    CALLORA_DEFAULT(
        id = "callora_default",
        labelRes = R.string.ringtone_callora_default,
        descriptionRes = R.string.ringtone_callora_default_desc,
    ),
    GENTLE_CHIME(
        id = "gentle_chime",
        labelRes = R.string.ringtone_gentle_chime,
        descriptionRes = R.string.ringtone_gentle_chime_desc,
    ),
    CLASSIC_RING(
        id = "classic_ring",
        labelRes = R.string.ringtone_classic_ring,
        descriptionRes = R.string.ringtone_classic_ring_desc,
    ),
    MORNING_BELL(
        id = "morning_bell",
        labelRes = R.string.ringtone_morning_bell,
        descriptionRes = R.string.ringtone_morning_bell_desc,
    );

    companion object {
        fun fromId(id: String?): RingtoneOption =
            entries.firstOrNull { it.id == id } ?: CALLORA_DEFAULT
    }
}

/**
 * Validated reminder data ready to be saved to the Room database.
 */
data class ReminderDraft(
    val title: String,
    val description: String,
    val scheduledDate: LocalDate,
    val scheduledTime: LocalTime,
    val ringtone: RingtoneOption,
) {
    val scheduledDateTime: LocalDateTime
        get() = LocalDateTime.of(scheduledDate, scheduledTime)

    fun toEpochMillis(zoneId: ZoneId = ZoneId.systemDefault()): Long =
        scheduledDateTime.atZone(zoneId).toInstant().toEpochMilli()
}

/**
 * Populates [CreateReminderFormState] from an existing [ReminderEntity] when editing.
 */
fun ReminderEntity.toFormState(
    zoneId: ZoneId = ZoneId.systemDefault(),
): CreateReminderFormState {
    val zonedDateTime = Instant.ofEpochMilli(scheduledAt).atZone(zoneId)
    return CreateReminderFormState(
        title = title,
        description = description,
        selectedDate = zonedDateTime.toLocalDate(),
        selectedTime = zonedDateTime.toLocalTime(),
        selectedRingtone = RingtoneOption.fromId(ringtoneUri),
    )
}

/**
 * Holds the user's current form input and any inline validation error resource IDs.
 */
data class CreateReminderFormState(
    val title: String = "",
    val description: String = "",
    val selectedDate: LocalDate = defaultInitialDateTime().toLocalDate(),
    val selectedTime: LocalTime = defaultInitialDateTime().toLocalTime(),
    val selectedRingtone: RingtoneOption = RingtoneOption.CALLORA_DEFAULT,
    @param:StringRes val titleErrorRes: Int? = null,
    @param:StringRes val descriptionErrorRes: Int? = null,
    @param:StringRes val dateErrorRes: Int? = null,
    @param:StringRes val timeErrorRes: Int? = null,
) {
    val hasErrors: Boolean
        get() = titleErrorRes != null ||
            descriptionErrorRes != null ||
            dateErrorRes != null ||
            timeErrorRes != null
}

/**
 * Result of validating [CreateReminderFormState] before submission.
 */
data class CreateReminderValidationResult(
    val updatedState: CreateReminderFormState,
    val draft: ReminderDraft?,
) {
    val isValid: Boolean
        get() = draft != null && !updatedState.hasErrors
}

/**
 * Computes a sensible default reminder date and time (1 hour ahead, rounded up to the nearest
 * 5 minutes) so the initial form state is always in the future even near midnight.
 */
fun defaultInitialDateTime(now: LocalDateTime = LocalDateTime.now()): LocalDateTime {
    val plusOneHour = now.plusHours(1).withSecond(0).withNano(0)
    val remainder = plusOneHour.minute % 5
    return if (remainder == 0) {
        plusOneHour
    } else {
        plusOneHour.plusMinutes((5 - remainder).toLong())
    }
}

/**
 * Validates and trims the reminder form inputs against [now].
 * Preserves all user-entered text when errors occur so the user can fix mistakes without retyping.
 */
fun validateCreateReminderForm(
    state: CreateReminderFormState,
    now: LocalDateTime = LocalDateTime.now(),
): CreateReminderValidationResult {
    val trimmedTitle = state.title.trim()
    val trimmedDescription = state.description.trim()
    val today = now.toLocalDate()

    val titleError = if (trimmedTitle.isEmpty()) {
        R.string.error_title_empty
    } else {
        null
    }

    val descriptionError = if (trimmedDescription.isEmpty()) {
        R.string.error_description_empty
    } else {
        null
    }

    val dateError = if (state.selectedDate.isBefore(today)) {
        R.string.error_date_in_past
    } else {
        null
    }

    val scheduledDateTime = LocalDateTime.of(state.selectedDate, state.selectedTime)
    val timeError = if (dateError == null && scheduledDateTime.isBefore(now)) {
        R.string.error_time_in_past
    } else {
        null
    }

    val updatedState = state.copy(
        titleErrorRes = titleError,
        descriptionErrorRes = descriptionError,
        dateErrorRes = dateError,
        timeErrorRes = timeError,
    )

    val draft = if (!updatedState.hasErrors) {
        ReminderDraft(
            title = trimmedTitle,
            description = trimmedDescription,
            scheduledDate = state.selectedDate,
            scheduledTime = state.selectedTime,
            ringtone = state.selectedRingtone,
        )
    } else {
        null
    }

    return CreateReminderValidationResult(
        updatedState = updatedState,
        draft = draft,
    )
}

/**
 * Formats a [LocalDate] for the date selection card (for example: "Today · Dec 23, 2026" or "Thu, Dec 24, 2026").
 */
fun formatSelectedDate(
    date: LocalDate,
    today: LocalDate = LocalDate.now(),
    locale: Locale = Locale.getDefault(),
): String {
    val datePart = date.format(DateTimeFormatter.ofPattern("MMM d, yyyy", locale))
    return when (date) {
        today -> "Today · $datePart"
        today.plusDays(1) -> "Tomorrow · $datePart"
        else -> date.format(DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", locale))
    }
}

/**
 * Formats a [LocalTime] respecting 12-hour or 24-hour preference.
 */
fun formatSelectedTime(
    time: LocalTime,
    is24Hour: Boolean,
    locale: Locale = Locale.getDefault(),
): String {
    val pattern = if (is24Hour) "HH:mm" else "h:mm a"
    return time.format(DateTimeFormatter.ofPattern(pattern, locale))
}

/**
 * Converts a [LocalDate] to UTC midnight milliseconds as expected by Material 3 DatePickerState.
 */
fun LocalDate.toUtcMidnightMillis(): Long =
    atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

/**
 * Converts UTC midnight milliseconds from Material 3 DatePickerState back into a [LocalDate].
 */
fun utcMillisToLocalDate(utcMillis: Long): LocalDate =
    Instant.ofEpochMilli(utcMillis).atZone(ZoneOffset.UTC).toLocalDate()
