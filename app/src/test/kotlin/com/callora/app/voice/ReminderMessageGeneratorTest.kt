package com.callora.app.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderMessageGeneratorTest {

    @Test
    fun generate_friendlyStyle_convertsPronounsAndVariesIntro() {
        val first = ReminderMessageGenerator.generate(
            title = "Assignment",
            description = "Complete my assignment before 6 PM.",
            style = AnnouncementStyle.FRIENDLY,
            variationSeed = 0L,
        )
        val second = ReminderMessageGenerator.generate(
            title = "Assignment",
            description = "Complete my assignment before 6 PM.",
            style = AnnouncementStyle.FRIENDLY,
            variationSeed = 2L,
        )

        assertTrue(first.contains("complete your assignment before 6 PM."))
        assertTrue(first.startsWith("Hey! Just a reminder."))
        assertNotEquals(first, second)
    }

    @Test
    fun generate_directAndCasualStyles_preserveMeaning() {
        val direct = ReminderMessageGenerator.generate(
            title = "Project",
            description = "Finish my project report.",
            style = AnnouncementStyle.DIRECT,
            variationSeed = 0L,
        )
        val casual = ReminderMessageGenerator.generate(
            title = "Mom",
            description = "Call my mother at 7 PM.",
            style = AnnouncementStyle.CASUAL,
            variationSeed = 1L,
        )

        assertEquals("Reminder. Finish your project report.", direct)
        assertEquals("Hey! Remember to call your mother at 7 PM.", casual)
    }

    @Test
    fun generate_stripsRedundantPrefixWithoutDoubling() {
        val output = ReminderMessageGenerator.generate(
            title = "Groceries",
            description = "Remember to buy groceries!!",
            style = AnnouncementStyle.CASUAL,
            variationSeed = 0L,
        )

        assertEquals("Hey! Don't forget to buy groceries!", output)
    }

    @Test
    fun generate_handlesEmptyAndTitleOnlyInputs() {
        val titleOnly = ReminderMessageGenerator.generate(
            title = "Drink Water",
            description = "   ",
            style = AnnouncementStyle.DIRECT,
        )
        val bothEmpty = ReminderMessageGenerator.generate(
            title = "",
            description = "",
            style = AnnouncementStyle.FRIENDLY,
        )

        assertEquals("Reminder. Drink Water.", titleOnly)
        assertTrue(bothEmpty.isNotBlank())
    }

    @Test
    fun generate_handlesVeryLongDescriptionAndPreservesAcronyms() {
        val longDesc = ("Review the API documentation and submit report section 12. ").repeat(12)
        val output = ReminderMessageGenerator.generate(
            title = "API",
            description = longDesc,
            style = AnnouncementStyle.DIRECT,
        )

        assertTrue(output.length <= ReminderMessageGenerator.MAX_SPOKEN_CHARS + 30)
        assertTrue(output.contains("API"))
        assertFalse(output.endsWith(".."))
    }

    @Test
    fun voiceSettings_normalizesRateAndPitchWithinSupportedRanges() {
        val clampedLow = VoiceSettings(speechRate = 0.2f, pitch = 0.1f).normalized()
        val clampedHigh = VoiceSettings(speechRate = 2.5f, pitch = 2.5f).normalized()

        assertEquals(VoiceSettings.MIN_SPEECH_RATE, clampedLow.speechRate, 0.001f)
        assertEquals(VoiceSettings.MIN_PITCH, clampedLow.pitch, 0.001f)
        assertEquals(VoiceSettings.MAX_SPEECH_RATE, clampedHigh.speechRate, 0.001f)
        assertEquals(VoiceSettings.MAX_PITCH, clampedHigh.pitch, 0.001f)
    }
}
