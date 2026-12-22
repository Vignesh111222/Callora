package com.callora.app.ui.home

import com.callora.app.R
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale

class HomeUiModelsTest {

    @Test
    fun greetingForTime_returnsExpectedGreetingForEachPeriod() {
        assertEquals(R.string.greeting_morning, greetingForTime(LocalTime.of(8, 0)))
        assertEquals(R.string.greeting_afternoon, greetingForTime(LocalTime.of(14, 30)))
        assertEquals(R.string.greeting_evening, greetingForTime(LocalTime.of(20, 15)))
        assertEquals(R.string.greeting_evening, greetingForTime(LocalTime.of(2, 0)))
    }

    @Test
    fun formatDisplayDate_formatsReadableDayMonthAndDate() {
        val date = LocalDate.of(2026, 12, 22)
        assertEquals("Tuesday, Dec 22", formatDisplayDate(date, Locale.US))
    }
}
