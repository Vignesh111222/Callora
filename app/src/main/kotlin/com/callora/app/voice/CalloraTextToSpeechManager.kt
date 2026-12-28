package com.callora.app.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

/**
 * High-level runtime status of Callora's [TextToSpeech] engine.
 */
enum class TtsEngineStatus {
    IDLE,
    INITIALIZING,
    READY,
    SPEAKING,
    ERROR,
}

/**
 * Lightweight descriptor for an offline-ready language/voice option displayed in Settings.
 */
data class TtsLanguageOption(
    val languageTag: String,
    val displayName: String,
)

data class TtsVoiceOption(
    val name: String,
    val languageTag: String,
    val displayName: String,
)

/**
 * Pure-Kotlin guard preventing duplicate speech announcements for the same reminder
 * while also distinguishing manual stops from natural completions.
 */
class SpeechDeduplicationGuard {
    private val spokenReminderIds = mutableSetOf<Long>()
    var activeUtteranceId: String? = null
        private set
    var activeReminderId: Long? = null
        private set

    fun canStartReminder(reminderId: Long): Boolean {
        if (reminderId <= 0L) return false
        return reminderId !in spokenReminderIds && activeReminderId != reminderId
    }

    fun markStarted(reminderId: Long?, utteranceId: String) {
        activeReminderId = reminderId
        activeUtteranceId = utteranceId
    }

    fun markCompletedNaturally(utteranceId: String): Long? {
        if (activeUtteranceId != utteranceId) return null
        val finishedId = activeReminderId
        if (finishedId != null) {
            spokenReminderIds.add(finishedId)
        }
        activeReminderId = null
        activeUtteranceId = null
        return finishedId
    }

    fun markStoppedOrErrored(utteranceId: String?): Long? {
        if (utteranceId != null && activeUtteranceId != utteranceId) return null
        val stoppedId = activeReminderId
        activeReminderId = null
        activeUtteranceId = null
        return stoppedId
    }

    fun resetReminder(reminderId: Long) {
        spokenReminderIds.remove(reminderId)
    }
}

/**
 * Manages a single shared Android [TextToSpeech] instance across Callora.
 * Handles initialization checks, language/voice fallbacks, transient audio focus,
 * duplicate speech prevention, and clean error reporting without overlapping audio.
 */
object CalloraTextToSpeechManager {

    private const val TAG = "CalloraTTS"
    private val lock = Any()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val dedupGuard = SpeechDeduplicationGuard()

    private var tts: TextToSpeech? = null
    private var appContext: Context? = null
    private var isInitialized = false
    private var audioManager: AudioManager? = null
    private var audioFocusRequest: AudioFocusRequest? = null

    private var pendingSpeakAction: (() -> Unit)? = null
    private var currentOnComplete: (() -> Unit)? = null
    private var currentOnStop: (() -> Unit)? = null
    private var currentOnError: ((String) -> Unit)? = null
    private var manuallyStopped = false

    private val _statusFlow = MutableStateFlow(TtsEngineStatus.IDLE)
    val statusFlow: StateFlow<TtsEngineStatus> = _statusFlow.asStateFlow()

    private val _availableLanguages = MutableStateFlow<List<TtsLanguageOption>>(emptyList())
    val availableLanguages: StateFlow<List<TtsLanguageOption>> = _availableLanguages.asStateFlow()

    private val _availableVoices = MutableStateFlow<List<TtsVoiceOption>>(emptyList())
    val availableVoices: StateFlow<List<TtsVoiceOption>> = _availableVoices.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private val speechAudioAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            -> {
                Log.i(TAG, "Audio focus lost ($focusChange); stopping speech")
                stop()
            }
        }
    }

    /**
     * Ensures the shared [TextToSpeech] instance is initialized. Safe to call repeatedly.
     */
    fun initialize(context: Context) {
        val ctx = context.applicationContext
        synchronized(lock) {
            appContext = ctx
            audioManager = ctx.getSystemService(AudioManager::class.java)
            if (tts != null) {
                if (isInitialized) {
                    refreshVoicesLocked()
                }
                return
            }
            _statusFlow.value = TtsEngineStatus.INITIALIZING
            _lastError.value = null
            tts = try {
                TextToSpeech(ctx) { status ->
                    handleInitComplete(status)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to construct TextToSpeech", e)
                _statusFlow.value = TtsEngineStatus.ERROR
                _lastError.value = e.localizedMessage ?: "Text-to-speech engine unavailable."
                null
            }
        }
    }

    /**
     * Speaks a reminder announcement using the user's [settings].
     * Prevents duplicate speech for the same [reminderId].
     */
    fun speakReminder(
        context: Context,
        reminderId: Long,
        message: String,
        settings: VoiceSettings,
        onComplete: () -> Unit,
        onStopped: () -> Unit,
        onError: (String) -> Unit,
    ) {
        if (message.isBlank()) {
            onError("Nothing to speak for this reminder.")
            return
        }

        synchronized(lock) {
            if (!dedupGuard.canStartReminder(reminderId)) {
                Log.i(TAG, "Duplicate speech ignored for reminderId=$reminderId")
                return
            }
        }

        speakInternal(
            context = context,
            reminderId = reminderId,
            message = message,
            settings = settings,
            onComplete = onComplete,
            onStopped = onStopped,
            onError = onError,
        )
    }

    /**
     * Speaks a short sample phrase from the Settings screen without marking any reminder spoken.
     */
    fun speakSample(
        context: Context,
        message: String,
        settings: VoiceSettings,
        onComplete: () -> Unit = {},
        onStopped: () -> Unit = {},
        onError: (String) -> Unit = {},
    ) {
        speakInternal(
            context = context,
            reminderId = null,
            message = message,
            settings = settings,
            onComplete = onComplete,
            onStopped = onStopped,
            onError = onError,
        )
    }

    /**
     * Immediately stops active speech and fires the manual stop callback (never completion).
     */
    fun stop() {
        val stopCallback: (() -> Unit)?
        synchronized(lock) {
            pendingSpeakAction = null
            manuallyStopped = true
            runCatching { tts?.stop() }
            abandonAudioFocusLocked()
            val stoppedUtterance = dedupGuard.activeUtteranceId
            dedupGuard.markStoppedOrErrored(stoppedUtterance)
            stopCallback = currentOnStop
            clearCallbacksLocked()
            if (isInitialized) {
                _statusFlow.value = TtsEngineStatus.READY
            }
        }
        stopCallback?.let { cb -> mainHandler.post(cb) }
    }

    /**
     * Releases the underlying [TextToSpeech] engine cleanly.
     */
    fun shutdown() {
        synchronized(lock) {
            pendingSpeakAction = null
            clearCallbacksLocked()
            abandonAudioFocusLocked()
            dedupGuard.markStoppedOrErrored(null)
            runCatching { tts?.stop() }
            runCatching { tts?.shutdown() }
            tts = null
            isInitialized = false
            _statusFlow.value = TtsEngineStatus.IDLE
        }
    }

    /**
     * Allows a previously announced reminder (e.g., if edited and re-scheduled) to speak again.
     */
    fun resetReminderSpeechRecord(reminderId: Long) {
        synchronized(lock) {
            dedupGuard.resetReminder(reminderId)
        }
    }

    private fun speakInternal(
        context: Context,
        reminderId: Long?,
        message: String,
        settings: VoiceSettings,
        onComplete: () -> Unit,
        onStopped: () -> Unit,
        onError: (String) -> Unit,
    ) {
        initialize(context)

        val executeSpeak: () -> Unit = {
            synchronized(lock) {
                val engine = tts
                if (engine == null || !isInitialized) {
                    val errorMsg = _lastError.value ?: "Text-to-speech is not available on this device."
                    _statusFlow.value = TtsEngineStatus.ERROR
                    mainHandler.post { onError(errorMsg) }
                    return@synchronized
                }

                // Stop any ongoing speech before starting a new utterance so voices never overlap.
                runCatching { engine.stop() }
                dedupGuard.markStoppedOrErrored(null)

                val appliedOk = applySettingsLocked(engine, settings)
                if (!appliedOk) {
                    val errorMsg = _lastError.value ?: "Selected speech language is not supported."
                    _statusFlow.value = TtsEngineStatus.ERROR
                    mainHandler.post { onError(errorMsg) }
                    return@synchronized
                }

                if (!requestAudioFocusLocked()) {
                    Log.w(TAG, "Audio focus not granted for speech")
                    val errorMsg = "Audio is currently unavailable for speech playback."
                    mainHandler.post { onError(errorMsg) }
                    return@synchronized
                }

                val utteranceId = UUID.randomUUID().toString()
                manuallyStopped = false
                currentOnComplete = onComplete
                currentOnStop = onStopped
                currentOnError = onError
                dedupGuard.markStarted(reminderId, utteranceId)
                _statusFlow.value = TtsEngineStatus.SPEAKING
                _lastError.value = null

                val result = engine.speak(
                    message,
                    TextToSpeech.QUEUE_FLUSH,
                    null,
                    utteranceId,
                )
                if (result != TextToSpeech.SUCCESS) {
                    Log.e(TAG, "tts.speak returned error code=$result")
                    dedupGuard.markStoppedOrErrored(utteranceId)
                    abandonAudioFocusLocked()
                    clearCallbacksLocked()
                    _statusFlow.value = TtsEngineStatus.ERROR
                    val errorMsg = "Unable to start speech playback."
                    _lastError.value = errorMsg
                    mainHandler.post { onError(errorMsg) }
                }
            }
        }

        synchronized(lock) {
            if (isInitialized) {
                executeSpeak()
            } else if (_statusFlow.value == TtsEngineStatus.ERROR) {
                val errorMsg = _lastError.value ?: "Text-to-speech initialization failed."
                mainHandler.post { onError(errorMsg) }
            } else {
                // Queue until onInit fires.
                pendingSpeakAction = executeSpeak
            }
        }
    }

    private fun handleInitComplete(status: Int) {
        val pendingAction: (() -> Unit)?
        synchronized(lock) {
            val engine = tts
            if (status != TextToSpeech.SUCCESS || engine == null) {
                Log.e(TAG, "TextToSpeech init failed with status=$status")
                isInitialized = false
                _statusFlow.value = TtsEngineStatus.ERROR
                _lastError.value = "Text-to-speech initialization failed."
                pendingAction = pendingSpeakAction
                pendingSpeakAction = null
            } else {
                isInitialized = true
                engine.setAudioAttributes(speechAudioAttributes)
                engine.setOnUtteranceProgressListener(createProgressListener())
                refreshVoicesLocked()
                _statusFlow.value = TtsEngineStatus.READY
                _lastError.value = null
                pendingAction = pendingSpeakAction
                pendingSpeakAction = null
                Log.i(TAG, "TextToSpeech initialized successfully")
            }
        }
        pendingAction?.invoke()
    }

    private fun createProgressListener(): UtteranceProgressListener =
        object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                Log.d(TAG, "Speech started utteranceId=$utteranceId")
                _statusFlow.value = TtsEngineStatus.SPEAKING
            }

            override fun onDone(utteranceId: String?) {
                val callback: (() -> Unit)?
                synchronized(lock) {
                    if (utteranceId == null || dedupGuard.activeUtteranceId != utteranceId) return
                    abandonAudioFocusLocked()
                    if (manuallyStopped) {
                        dedupGuard.markStoppedOrErrored(utteranceId)
                        callback = currentOnStop
                    } else {
                        dedupGuard.markCompletedNaturally(utteranceId)
                        callback = currentOnComplete
                    }
                    clearCallbacksLocked()
                    _statusFlow.value = TtsEngineStatus.READY
                }
                callback?.let { cb -> mainHandler.post(cb) }
            }

            override fun onStop(utteranceId: String?, interrupted: Boolean) {
                val callback: (() -> Unit)?
                synchronized(lock) {
                    if (utteranceId != null && dedupGuard.activeUtteranceId != utteranceId) return
                    abandonAudioFocusLocked()
                    dedupGuard.markStoppedOrErrored(utteranceId)
                    callback = currentOnStop
                    clearCallbacksLocked()
                    _statusFlow.value = TtsEngineStatus.READY
                }
                callback?.let { cb -> mainHandler.post(cb) }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                handleSpeechError(utteranceId, "Speech playback failed.")
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                handleSpeechError(utteranceId, "Speech playback error (code $errorCode).")
            }
        }

    private fun handleSpeechError(utteranceId: String?, message: String) {
        val callback: ((String) -> Unit)?
        synchronized(lock) {
            if (utteranceId != null && dedupGuard.activeUtteranceId != utteranceId) return
            Log.e(TAG, "$message utteranceId=$utteranceId")
            abandonAudioFocusLocked()
            dedupGuard.markStoppedOrErrored(utteranceId)
            callback = currentOnError
            clearCallbacksLocked()
            _lastError.value = message
            _statusFlow.value = TtsEngineStatus.READY
        }
        callback?.let { cb -> mainHandler.post { cb(message) } }
    }

    private fun applySettingsLocked(engine: TextToSpeech, settings: VoiceSettings): Boolean {
        val safe = settings.normalized()
        engine.setSpeechRate(safe.speechRate)
        engine.setPitch(safe.pitch)

        // Try preferred voice first if selected and available.
        val preferredVoice = safe.voiceName.takeIf { it.isNotEmpty() }?.let { name ->
            runCatching {
                engine.voices?.firstOrNull { it.name == name && !it.isNetworkConnectionRequired }
            }.getOrNull()
        }
        if (preferredVoice != null) {
            val res = engine.setVoice(preferredVoice)
            if (res == TextToSpeech.SUCCESS) {
                return true
            }
            Log.w(TAG, "Preferred voice '$preferredVoice' could not be applied; falling back")
        }

        // Fall back to selected language, then device default, then US English.
        val candidateLocales = buildList {
            if (safe.languageTag.isNotEmpty()) {
                add(Locale.forLanguageTag(safe.languageTag))
            }
            add(Locale.getDefault())
            add(Locale.US)
        }.distinctBy { it.toLanguageTag() }

        for (locale in candidateLocales) {
            val availability = engine.setLanguage(locale)
            if (availability != TextToSpeech.LANG_MISSING_DATA &&
                availability != TextToSpeech.LANG_NOT_SUPPORTED
            ) {
                return true
            }
            Log.w(TAG, "Locale ${locale.toLanguageTag()} unavailable (code=$availability)")
        }

        _lastError.value = "No supported offline voice data found on this device."
        return false
    }

    private fun refreshVoicesLocked() {
        val engine = tts ?: return
        runCatching {
            val offlineVoices = engine.voices
                ?.filter { !it.isNetworkConnectionRequired && it.locale != null }
                .orEmpty()

            val languages = offlineVoices
                .map { it.locale }
                .distinctBy { it.toLanguageTag() }
                .sortedBy { it.getDisplayName(Locale.getDefault()) }
                .map { locale ->
                    TtsLanguageOption(
                        languageTag = locale.toLanguageTag(),
                        displayName = locale.getDisplayName(Locale.getDefault()),
                    )
                }
            _availableLanguages.value = languages

            val voices = offlineVoices
                .sortedWith(compareBy<Voice> { it.locale.toLanguageTag() }.thenBy { it.name })
                .map { voice ->
                    TtsVoiceOption(
                        name = voice.name,
                        languageTag = voice.locale.toLanguageTag(),
                        displayName = "${voice.locale.getDisplayName(Locale.getDefault())} (${voice.name.substringAfterLast('-')})",
                    )
                }
            _availableVoices.value = voices
        }.onFailure { e ->
            Log.w(TAG, "Unable to query TTS voices: ${e.message}")
        }
    }

    private fun requestAudioFocusLocked(): Boolean {
        val manager = audioManager ?: return false
        abandonAudioFocusLocked()
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(speechAudioAttributes)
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

    private fun clearCallbacksLocked() {
        currentOnComplete = null
        currentOnStop = null
        currentOnError = null
    }
}
