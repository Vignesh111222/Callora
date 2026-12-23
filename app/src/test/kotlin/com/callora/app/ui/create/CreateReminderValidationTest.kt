package com.callora.app.ui.create

import com.callora.app.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.Locale

class CreateReminderValidationTest {

    private val fixedNow = LocalDateTime.of(2026, 12, 23, 12, 30)
    private val today = fixedNow.toLocalDate()

    @Test
    fun validate_emptyTitle_returnsTitleErrorAndPreservesOtherFields() {
        val state = CreateReminderFormState(
            title = "   ",
            description = "Take a short break and drink a glass of water.",
            selectedDate = today,
            selectedTime = LocalTime.of(14, 0),
            selectedRingtone = RingtoneOption.GENTLE_CHIME,
        )

        val result = validateCreateReminderForm(state, now = fixedNow)

        assertFalse(result.isValid)
        assertNull(result.draft)
        assertEquals(R.string.error_title_empty, result.updatedState.titleErrorRes)
        assertNull(result.updatedState.descriptionErrorRes)
        assertNull(result.updatedState.dateErrorRes)
        assertNull(result.updatedState.timeErrorRes)
        assertEquals(
            "Take a short break and drink a glass of water.",
            result.updatedState.description,
        )
        assertEquals(RingtoneOption.GENTLE_CHIME, result.updatedState.selectedRingtone)
    }

    @Test
    fun validate_emptyDescription_returnsDescriptionErrorAndPreservesTitle() {
        val state = CreateReminderFormState(
            title = "Drink Water",
            description = "\n  \t ",
            selectedDate = today,
            selectedTime = LocalTime.of(14, 0),
        )

        val result = validateCreateReminderForm(state, now = fixedNow)

        assertFalse(result.isValid)
        assertNull(result.draft)
        assertNull(result.updatedState.titleErrorRes)
        assertEquals(R.string.error_description_empty, result.updatedState.descriptionErrorRes)
        assertEquals("Drink Water", result.updatedState.title)
    }

    @Test
    fun validate_pastDate_returnsDateError() {
        val state = CreateReminderFormState(
            title = "Drink Water",
            description = "Take a short break and drink a glass of water.",
            selectedDate = today.minusDays(1),
            selectedTime = LocalTime.of(18, 0),
        )

        val result = validateCreateReminderForm(state, now = fixedNow)

        assertFalse(result.isValid)
        assertNull(result.draft)
        assertEquals(R.string.error_date_in_past, result.updatedState.dateErrorRes)
        assertNull(result.updatedState.timeErrorRes)
    }

    @Test
    fun validate_pastTimeOnToday_returnsTimeError() {
        val state = CreateReminderFormState(
            title = "Drink Water",
            description = "Take a short break and drink a glass of water.",
            selectedDate = today,
            selectedTime = LocalTime.of(11, 45),
        )

        val result = validateCreateReminderForm(state, now = fixedNow)

        assertFalse(result.isValid)
        assertNull(result.draft)
        assertNull(result.updatedState.dateErrorRes)
        assertEquals(R.string.error_time_in_past, result.updatedState.timeErrorRes)
    }

    @Test
    fun validate_validInputWithExtraWhitespace_trimsAndReturnsDraft() {
        val state = CreateReminderFormState(
            title = "  Drink Water  ",
            description = "  Take a short break and drink a glass of water.  ",
            selectedDate = today,
            selectedTime = LocalTime.of(15, 0),
            selectedRingtone = RingtoneOption.MORNING_BELL,
        )

        val result = validateCreateReminderForm(state, now = fixedNow)

        assertTrue(result.isValid)
        val draft = result.draft
        assertNotNull(draft)
        assertEquals("Drink Water", draft?.title)
        assertEquals("Take a short break and drink a glass of water.", draft?.description)
        assertEquals(today, draft?.scheduledDate)
        assertEquals(LocalTime.of(15, 0), draft?.scheduledTime)
        assertEquals(RingtoneOption.MORNING_BELL, draft?.ringtone)
    }

    @Test
    fun validate_futureDateWithEarlierClockTime_isValid() {
        val state = CreateReminderFormState(
            title = "Morning Stretch",
            description = "Stand up and stretch for two minutes.",
            selectedDate = today.plusDays(1),
            selectedTime = LocalTime.of(7, 30),
        )

        val result = validateCreateReminderForm(state, now = fixedNow)

        assertTrue(result.isValid)
        assertNotNull(result.draft)
    }

    @Test
    fun defaultInitialDateTime_nearMidnight_rollsOverToNextDay() {
        val lateNight = LocalDateTime.of(2026, 12, 23, 23, 32)
        val initial = defaultInitialDateTime(lateNight)

        assertEquals(LocalDate.of(2026, 12, 24), initial.toLocalDate())
        assertEquals(LocalTime.of(0, 35), initial.toLocalTime())
    }

    @Test
    fun formatSelectedDate_andTime_formatExpectedStrings() {
        assertEquals(
            "Today · Dec 23, 2026",
            formatSelectedDate(today, today = today, locale = Locale.US),
        )
        assertEquals(
            "Tomorrow · Dec 24, 2026",
            formatSelectedDate(today.plusDays(1), today = today, locale = Locale.US),
        )
        assertEquals(
            "Fri, Dec 25, 2026",
            formatSelectedDate(today.plusDays(2), today = today, locale = Locale.US),
        )

        val time = LocalTime.of(14, 5)
        assertEquals("2:05 PM", formatSelectedTime(time, is24Hour = false, locale = Locale.US))
        assertEquals("14:05", formatSelectedTime(time, is24Hour = true, locale = Locale.US))
    }

    @Test
    fun utcMillisRoundTrip_preservesLocalDate() {
        val date = LocalDate.of(2026, 12, 31)
        val roundTrip = utcMillisToLocalDate(date.toUtcMidnightMillis())
        assertEquals(date, roundTrip)
    }
}
