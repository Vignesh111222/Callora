package com.callora.app.alarm

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.util.Log
import com.callora.app.ui.create.RingtoneOption

/**
 * Maps Callora's [RingtoneOption] preset IDs or custom URI strings to Android system ringtone types,
 * keeping URI resolution testable without Android's [MediaPlayer].
 */
object RingtoneUriPolicy {

    fun isCustomContentUri(ringtoneUri: String?): Boolean {
        if (ringtoneUri.isNullOrBlank()) return false
        return ringtoneUri.startsWith("content://") ||
            ringtoneUri.startsWith("file://") ||
            ringtoneUri.startsWith("android.resource://")
    }

    fun preferredSystemRingtoneTypes(ringtoneUri: String?): List<Int> {
        return when (RingtoneOption.fromId(ringtoneUri)) {
            RingtoneOption.GENTLE_CHIME -> listOf(
                RingtoneManager.TYPE_NOTIFICATION,
                RingtoneManager.TYPE_RINGTONE,
                RingtoneManager.TYPE_ALARM,
            )
            RingtoneOption.MORNING_BELL -> listOf(
                RingtoneManager.TYPE_ALARM,
                RingtoneManager.TYPE_RINGTONE,
                RingtoneManager.TYPE_NOTIFICATION,
            )
            RingtoneOption.CALLORA_DEFAULT,
            RingtoneOption.CLASSIC_RING,
            -> listOf(
                RingtoneManager.TYPE_RINGTONE,
                RingtoneManager.TYPE_ALARM,
                RingtoneManager.TYPE_NOTIFICATION,
            )
        }
    }
}

/**
 * Pure-Kotlin state tracker for active ringtone playback so duplicate-start prevention
 * and stop/switch transitions can be verified in JVM unit tests.
 */
class RingtonePlaybackTracker {
    var activeReminderId: Long? = null
        private set
    var isPlaying: Boolean = false
        private set

    /**
     * Returns true if playback should be started for [reminderId], or false if the same
     * reminder is already actively playing (preventing duplicate overlapping ringtones).
     */
    fun beginPlayback(reminderId: Long): Boolean {
        if (reminderId <= 0L) return false
        if (isPlaying && activeReminderId == reminderId) {
            return false
        }
        activeReminderId = reminderId
        isPlaying = true
        return true
    }

    fun stopPlayback() {
        activeReminderId = null
        isPlaying = false
    }
}

/**
 * Manages Callora's incoming-call ringtone playback using [MediaPlayer] and [AudioFocusRequest].
 * Guarantees at most one ringtone plays at a time and releases all audio resources on stop or error.
 */
object CalloraRingtoneController {

    private const val TAG = "CalloraRingtone"
    private val lock = Any()
    private val tracker = RingtonePlaybackTracker()

    private var mediaPlayer: MediaPlayer? = null
    private var audioManager: AudioManager? = null
    private var audioFocusRequest: AudioFocusRequest? = null

    private val audioAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        synchronized(lock) {
            when (focusChange) {
                AudioManager.AUDIOFOCUS_LOSS -> {
                    Log.i(TAG, "Audio focus lost permanently; stopping ringtone")
                    releaseLocked()
                }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                    Log.i(TAG, "Audio focus lost transiently; pausing ringtone")
                    runCatching {
                        if (mediaPlayer?.isPlaying == true) {
                            mediaPlayer?.pause()
                        }
                    }
                }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                    runCatching { mediaPlayer?.setVolume(0.25f, 0.25f) }
                }
                AudioManager.AUDIOFOCUS_GAIN -> {
                    runCatching {
                        mediaPlayer?.setVolume(1.0f, 1.0f)
                        if (tracker.isPlaying && mediaPlayer?.isPlaying == false) {
                            mediaPlayer?.start()
                        }
                    }
                }
            }
        }
    }

    /**
     * Starts looping ringtone playback for [reminderId].
     * If the same [reminderId] is already playing, this is a safe no-op to avoid duplicates.
     */
    fun start(
        context: Context,
        reminderId: Long,
        ringtoneUri: String?,
    ): Boolean {
        val appContext = context.applicationContext
        synchronized(lock) {
            if (!tracker.beginPlayback(reminderId)) {
                Log.d(TAG, "Ringtone already playing for reminderId=$reminderId; skipping duplicate")
                return tracker.isPlaying
            }

            // Release any previous player from a different reminder before creating a new one.
            releasePlayerOnlyLocked()

            val manager = appContext.getSystemService(AudioManager::class.java)
            audioManager = manager

            val candidateUris = resolveCandidateUris(ringtoneUri)
            if (candidateUris.isEmpty()) {
                Log.w(TAG, "No ringtone URIs available on device")
                tracker.stopPlayback()
                return false
            }

            val focusGranted = requestAudioFocusLocked(manager)
            if (!focusGranted) {
                Log.w(TAG, "Audio focus denied for reminderId=$reminderId; continuing safely or aborting")
                // Proceed only if focus is granted or on devices that allow ringtone fallback?
                // Respect OS audio focus: if explicitly denied, do not force audio over an active call.
                tracker.stopPlayback()
                return false
            }

            for (uri in candidateUris) {
                val player = tryPreparePlayer(appContext, uri)
                if (player != null) {
                    mediaPlayer = player
                    player.start()
                    Log.i(TAG, "Started ringtone playback for reminderId=$reminderId using $uri")
                    return true
                }
            }

            Log.e(TAG, "All ringtone URI candidates failed for reminderId=$reminderId")
            releaseLocked()
            return false
        }
    }

    /**
     * Stops any active ringtone playback and releases [MediaPlayer] and audio focus resources.
     */
    fun stop() {
        synchronized(lock) {
            if (mediaPlayer != null || tracker.isPlaying) {
                Log.i(TAG, "Stopping ringtone playback for reminderId=${tracker.activeReminderId}")
            }
            releaseLocked()
        }
    }

    fun isPlayingFor(reminderId: Long): Boolean = synchronized(lock) {
        tracker.isPlaying && tracker.activeReminderId == reminderId
    }

    private fun tryPreparePlayer(context: Context, uri: Uri): MediaPlayer? {
        val player = MediaPlayer()
        return try {
            player.setAudioAttributes(audioAttributes)
            player.setDataSource(context, uri)
            player.isLooping = true
            player.setOnErrorListener { _, what, extra ->
                Log.e(TAG, "MediaPlayer error what=$what extra=$extra; releasing")
                synchronized(lock) {
                    releaseLocked()
                }
                true
            }
            player.prepare()
            player
        } catch (e: Exception) {
            Log.w(TAG, "Could not prepare ringtone URI=$uri: ${e.message}")
            runCatching { player.release() }
            null
        }
    }

    private fun resolveCandidateUris(ringtoneUri: String?): List<Uri> {
        val uris = mutableListOf<Uri>()
        if (RingtoneUriPolicy.isCustomContentUri(ringtoneUri)) {
            runCatching { Uri.parse(ringtoneUri) }.getOrNull()?.let { uris.add(it) }
        }
        for (type in RingtoneUriPolicy.preferredSystemRingtoneTypes(ringtoneUri)) {
            val defaultUri = RingtoneManager.getDefaultUri(type)
            if (defaultUri != null && defaultUri !in uris) {
                uris.add(defaultUri)
            }
        }
        return uris
    }

    private fun requestAudioFocusLocked(manager: AudioManager?): Boolean {
        if (manager == null) return false
        abandonAudioFocusLocked()
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(audioAttributes)
            .setOnAudioFocusChangeListener(focusChangeListener)
            .build()
        audioFocusRequest = request
        return manager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    private fun abandonAudioFocusLocked() {
        val request = audioFocusRequest ?: return
        runCatching { audioManager?.abandonAudioFocusRequest(request) }
        audioFocusRequest = null
    }

    private fun releasePlayerOnlyLocked() {
        val player = mediaPlayer ?: return
        mediaPlayer = null
        runCatching {
            if (player.isPlaying) {
                player.stop()
            }
        }
        runCatching { player.reset() }
        runCatching { player.release() }
    }

    private fun releaseLocked() {
        releasePlayerOnlyLocked()
        abandonAudioFocusLocked()
        tracker.stopPlayback()
    }
}
