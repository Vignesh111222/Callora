package com.callora.app.voice

import android.content.Context
import androidx.annotation.StringRes
import com.callora.app.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Announcement phrasing styles for Callora's offline voice message generator.
 */
enum class AnnouncementStyle(
    val id: String,
    @param:StringRes val labelRes: Int,
    @param:StringRes val descriptionRes: Int,
) {
    FRIENDLY(
        id = "friendly",
        labelRes = R.string.voice_style_friendly,
        descriptionRes = R.string.voice_style_friendly_desc,
    ),
    DIRECT(
        id = "direct",
        labelRes = R.string.voice_style_direct,
        descriptionRes = R.string.voice_style_direct_desc,
    ),
    CASUAL(
        id = "casual",
        labelRes = R.string.voice_style_casual,
        descriptionRes = R.string.voice_style_casual_desc,
    );

    companion object {
        fun fromId(id: String?): AnnouncementStyle =
            entries.firstOrNull { it.id == id } ?: FRIENDLY
    }
}

/**
 * User-configurable Android TextToSpeech preferences persisted locally.
 */
data class VoiceSettings(
    val style: AnnouncementStyle = AnnouncementStyle.FRIENDLY,
    val speechRate: Float = DEFAULT_SPEECH_RATE,
    val pitch: Float = DEFAULT_PITCH,
    val languageTag: String = "",
    val voiceName: String = "",
) {
    fun normalized(): VoiceSettings = copy(
        speechRate = speechRate.coerceIn(MIN_SPEECH_RATE, MAX_SPEECH_RATE),
        pitch = pitch.coerceIn(MIN_PITCH, MAX_PITCH),
        languageTag = languageTag.trim(),
        voiceName = voiceName.trim(),
    )

    companion object {
        const val MIN_SPEECH_RATE = 0.75f
        const val MAX_SPEECH_RATE = 1.25f
        const val DEFAULT_SPEECH_RATE = 1.0f

        const val MIN_PITCH = 0.8f
        const val MAX_PITCH = 1.2f
        const val DEFAULT_PITCH = 1.0f
    }
}

/**
 * Abstraction for loading and saving Callora's voice announcement preferences.
 */
interface VoiceSettingsRepository {
    val settingsFlow: StateFlow<VoiceSettings>
    fun getSettings(): VoiceSettings
    fun saveSettings(settings: VoiceSettings)
    fun resetToDefaults()
}

/**
 * [android.content.SharedPreferences]-backed implementation of [VoiceSettingsRepository].
 */
class SharedPreferencesVoiceSettingsRepository(
    context: Context,
) : VoiceSettingsRepository {

    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE,
    )

    private val _settingsFlow = MutableStateFlow(readFromPrefs())
    override val settingsFlow: StateFlow<VoiceSettings> = _settingsFlow.asStateFlow()

    override fun getSettings(): VoiceSettings = readFromPrefs().also {
        _settingsFlow.value = it
    }

    override fun saveSettings(settings: VoiceSettings) {
        val safe = settings.normalized()
        prefs.edit()
            .putString(KEY_STYLE, safe.style.id)
            .putFloat(KEY_SPEECH_RATE, safe.speechRate)
            .putFloat(KEY_PITCH, safe.pitch)
            .putString(KEY_LANGUAGE_TAG, safe.languageTag)
            .putString(KEY_VOICE_NAME, safe.voiceName)
            .apply()
        _settingsFlow.value = safe
    }

    override fun resetToDefaults() {
        saveSettings(VoiceSettings())
    }

    private fun readFromPrefs(): VoiceSettings {
        val styleId = prefs.getString(KEY_STYLE, AnnouncementStyle.FRIENDLY.id)
        val speechRate = prefs.getFloat(KEY_SPEECH_RATE, VoiceSettings.DEFAULT_SPEECH_RATE)
        val pitch = prefs.getFloat(KEY_PITCH, VoiceSettings.DEFAULT_PITCH)
        val languageTag = prefs.getString(KEY_LANGUAGE_TAG, "") ?: ""
        val voiceName = prefs.getString(KEY_VOICE_NAME, "") ?: ""
        return VoiceSettings(
            style = AnnouncementStyle.fromId(styleId),
            speechRate = speechRate,
            pitch = pitch,
            languageTag = languageTag,
            voiceName = voiceName,
        ).normalized()
    }

    companion object {
        private const val PREFS_NAME = "callora_voice_settings"
        private const val KEY_STYLE = "announcement_style"
        private const val KEY_SPEECH_RATE = "speech_rate"
        private const val KEY_PITCH = "voice_pitch"
        private const val KEY_LANGUAGE_TAG = "language_tag"
        private const val KEY_VOICE_NAME = "voice_name"
    }
}
