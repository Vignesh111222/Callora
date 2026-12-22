package com.callora.app.ui.home

import androidx.annotation.StringRes
import com.callora.app.R
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Lightweight display model representing a scheduled reminder on the dashboard.
 * Storage and scheduling logic will be connected in upcoming milestones.
 */
data class ReminderUiModel(
    val id: String,
    val title: String,
    val spokenMessage: String,
    val scheduledTime: String,
    val scheduledDateLabel: String,
)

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
