package com.callora.app.alarm

import android.media.RingtoneManager
import com.callora.app.ui.create.RingtoneOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RingtonePlaybackTest {

    @Test
    fun ringtoneUriPolicy_mapsPresetsAndCustomUrisSafely() {
        assertEquals(
            RingtoneManager.TYPE_NOTIFICATION,
            RingtoneUriPolicy.preferredSystemRingtoneTypes(RingtoneOption.GENTLE_CHIME.id).first(),
        )
        assertEquals(
            RingtoneManager.TYPE_ALARM,
            RingtoneUriPolicy.preferredSystemRingtoneTypes(RingtoneOption.MORNING_BELL.id).first(),
        )
        assertEquals(
            RingtoneManager.TYPE_RINGTONE,
            RingtoneUriPolicy.preferredSystemRingtoneTypes(null).first(),
        )
        assertEquals(
            RingtoneManager.TYPE_RINGTONE,
            RingtoneUriPolicy.preferredSystemRingtoneTypes("unknown_id").first(),
        )

        assertTrue(RingtoneUriPolicy.isCustomContentUri("content://media/internal/audio/media/1"))
        assertFalse(RingtoneUriPolicy.isCustomContentUri(RingtoneOption.CALLORA_DEFAULT.id))
        assertFalse(RingtoneUriPolicy.isCustomContentUri(null))
    }

    @Test
    fun playbackTracker_preventsDuplicatePlaybackAndResetsOnStop() {
        val tracker = RingtonePlaybackTracker()

        assertFalse(tracker.beginPlayback(0L))
        assertTrue(tracker.beginPlayback(10L))
        assertTrue(tracker.isPlaying)
        assertEquals(10L, tracker.activeReminderId)

        // Same reminder should not start a duplicate ringtone
        assertFalse(tracker.beginPlayback(10L))

        // Different reminder switches active ID cleanly
        assertTrue(tracker.beginPlayback(11L))
        assertEquals(11L, tracker.activeReminderId)

        tracker.stopPlayback()
        assertFalse(tracker.isPlaying)
        assertNull(tracker.activeReminderId)

        // Can play again after stop
        assertTrue(tracker.beginPlayback(10L))
    }
}
