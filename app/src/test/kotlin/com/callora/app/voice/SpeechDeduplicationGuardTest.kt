package com.callora.app.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeechDeduplicationGuardTest {

    @Test
    fun naturalCompletion_blocksDuplicateSpeechUntilReset() {
        val guard = SpeechDeduplicationGuard()

        assertFalse(guard.canStartReminder(0L))
        assertTrue(guard.canStartReminder(7L))

        guard.markStarted(7L, "utt-1")
        // Active reminder cannot start again
        assertFalse(guard.canStartReminder(7L))

        // Mismatched utterance ID is ignored
        assertNull(guard.markCompletedNaturally("utt-other"))

        assertEquals(7L, guard.markCompletedNaturally("utt-1"))
        // Still blocked after natural completion
        assertFalse(guard.canStartReminder(7L))

        // Resetting (when reminder is edited) allows announcing again
        guard.resetReminder(7L)
        assertTrue(guard.canStartReminder(7L))
    }

    @Test
    fun manualStop_doesNotMarkReminderAsCompleted() {
        val guard = SpeechDeduplicationGuard()
        guard.markStarted(9L, "utt-9")

        assertEquals(9L, guard.markStoppedOrErrored("utt-9"))
        assertNull(guard.activeReminderId)
        assertNull(guard.activeUtteranceId)
        assertTrue(guard.canStartReminder(9L))
    }
}
