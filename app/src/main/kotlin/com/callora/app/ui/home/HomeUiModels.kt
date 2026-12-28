package com.callora.app.ui.home

import androidx.annotation.StringRes
import com.callora.app.R
import com.callora.app.data.local.ReminderEntity
import com.callora.app.data.local.ReminderStatus
import com.callora.app.ui.create.formatSelectedDate
import com.callora.app.ui.create.formatSelectedTime
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Display model representing a scheduled reminder on the dashboard.
 */
data class ReminderUiModel(
    val id: Long,
    val title: String,
    val spokenMessage: String,
    val scheduledTime: String,
    val scheduledDateLabel: String,
    val status: ReminderStatus = ReminderStatus.UPCOMING,
)

/**
 * Returns the effective trigger timestamp: `snoozedUntil` for snoozed reminders, or `scheduledAt`.
 */
fun ReminderEntity.effectiveScheduledAt(): Long =
    if (status == ReminderStatus.SNOOZED) snoozedUntil ?: scheduledAt else scheduledAt

/**
 * Converts a persisted [ReminderEntity] into a [ReminderUiModel] formatted for the dashboard.
 */
fun ReminderEntity.toUiModel(
    is24Hour: Boolean,
    zoneId: ZoneId = ZoneId.systemDefault(),
    today: LocalDate = LocalDate.now(zoneId),
): ReminderUiModel {
    val zonedDateTime = Instant.ofEpochMilli(effectiveScheduledAt()).atZone(zoneId)
    return ReminderUiModel(
        id = id,
        title = title,
        spokenMessage = description,
        scheduledTime = formatSelectedTime(zonedDateTime.toLocalTime(), is24Hour = is24Hour),
        scheduledDateLabel = formatSelectedDate(zonedDateTime.toLocalDate(), today = today),
        status = status,
    )
}

/**
 * Returns a friendly greeting string resource based on the current hour of day.
 */
@StringRes
fun greetingForTime(time: LocalTime = LocalTime.now()): Int = when (time.hour) {
    in 5..11 -> R.string.greeting_morning
    in 12..16 -> R.string.greeting_afternoon
    else -> R.string.greeting_evening
}

/**
 * Formats a date in a clean, readable style (for example: "Tuesday, Dec 22").
 */
fun formatDisplayDate(
    date: LocalDate = LocalDate.now(),
    locale: Locale = Locale.getDefault(),
): String {
    val formatter = DateTimeFormatter.ofPattern("EEEE, MMM d", locale)
    return date.format(formatter)
}
