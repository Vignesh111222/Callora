package com.callora.app.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.callora.app.R
import com.callora.app.ui.theme.CalloraTheme
import com.callora.app.voice.AnnouncementStyle
import com.callora.app.voice.ReminderMessageGenerator
import com.callora.app.voice.TtsEngineStatus
import com.callora.app.voice.TtsLanguageOption
import com.callora.app.voice.TtsVoiceOption
import com.callora.app.voice.VoiceSettings

/**
 * Voice announcement settings screen backed by Android TextToSpeech and local SharedPreferences.
 */
@Composable
fun SettingsScreen(
    settings: VoiceSettings = VoiceSettings(),
    availableLanguages: List<TtsLanguageOption> = emptyList(),
    availableVoices: List<TtsVoiceOption> = emptyList(),
    ttsStatus: TtsEngineStatus = TtsEngineStatus.IDLE,
    ttsErrorMessage: String? = null,
    onSettingsChanged: (VoiceSettings) -> Unit = {},
    onTestVoiceClick: () -> Unit = {},
    onStopTestClick: () -> Unit = {},
    onResetDefaultsClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showVoiceDialog by remember { mutableStateOf(false) }

    val sampleTitle = stringResource(R.string.settings_sample_reminder_title)
    val sampleDesc = stringResource(R.string.settings_sample_reminder_desc)
    val previewMessage = remember(settings.style, sampleTitle, sampleDesc) {
        ReminderMessageGenerator.generate(
            title = sampleTitle,
            description = sampleDesc,
            style = settings.style,
            variationSeed = 0L,
        )
    }

    val selectedLanguageLabel = remember(settings.languageTag, availableLanguages) {
        availableLanguages.firstOrNull { it.languageTag == settings.languageTag }?.displayName
            ?: settings.languageTag.takeIf { it.isNotEmpty() }
    } ?: stringResource(R.string.settings_device_default)

    val filteredVoices = remember(settings.languageTag, availableVoices) {
        if (settings.languageTag.isEmpty()) {
            availableVoices
        } else {
            availableVoices.filter { it.languageTag == settings.languageTag }
                .ifEmpty { availableVoices }
        }
    }

    val selectedVoiceLabel = remember(settings.voiceName, availableVoices) {
        availableVoices.firstOrNull { it.name == settings.voiceName }?.displayName
            ?: settings.voiceName.takeIf { it.isNotEmpty() }
    } ?: stringResource(R.string.settings_device_default)

    val isSpeaking = ttsStatus == TtsEngineStatus.SPEAKING

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "settings_header") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.settings_voice_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = stringResource(R.string.settings_voice_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (ttsErrorMessage != null) {
                item(key = "tts_error") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                    ) {
                        Text(
                            text = ttsErrorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                        )
                    }
                }
            }

            // Announcement style selector
            item(key = "style_section") {
                SettingsCard(title = stringResource(R.string.settings_section_style)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AnnouncementStyle.entries.forEach { style ->
                            val selected = settings.style == style
                            Surface(
                                onClick = { onSettingsChanged(settings.copy(style = style)) },
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.5f)
                                },
                                border = if (selected) {
                                    BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                                } else {
                                    null
                                },
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    RadioButton(
                                        selected = selected,
                                        onClick = { onSettingsChanged(settings.copy(style = style)) },
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stringResource(style.labelRes),
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = stringResource(style.descriptionRes),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        ) {
                            Text(
                                text = "\"$previewMessage\"",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                            )
                        }
                    }
                }
            }

            // Language & voice selection
            item(key = "language_voice_section") {
                SettingsCard(title = stringResource(R.string.settings_section_language_voice)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SelectionRow(
                            label = stringResource(R.string.settings_language_label),
                            value = selectedLanguageLabel,
                            onClick = { showLanguageDialog = true },
                        )
                        SelectionRow(
                            label = stringResource(R.string.settings_voice_label),
                            value = selectedVoiceLabel,
                            onClick = { showVoiceDialog = true },
                        )
                        if (ttsStatus == TtsEngineStatus.INITIALIZING) {
                            Text(
                                text = stringResource(R.string.settings_tts_loading),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.settings_tts_fallback_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Speech speed & pitch sliders
            item(key = "tuning_section") {
                SettingsCard(title = stringResource(R.string.settings_section_tuning)) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = stringResource(R.string.settings_speech_rate_label),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = stringResource(R.string.settings_multiplier_format, settings.speechRate),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Slider(
                                value = settings.speechRate,
                                onValueChange = { onSettingsChanged(settings.copy(speechRate = it)) },
                                valueRange = VoiceSettings.MIN_SPEECH_RATE..VoiceSettings.MAX_SPEECH_RATE,
                                steps = 9,
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = stringResource(R.string.settings_speech_pitch_label),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = stringResource(R.string.settings_multiplier_format, settings.pitch),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Slider(
                                value = settings.pitch,
                                onValueChange = { onSettingsChanged(settings.copy(pitch = it)) },
                                valueRange = VoiceSettings.MIN_PITCH..VoiceSettings.MAX_PITCH,
                                steps = 7,
                            )
                        }
                    }
                }
            }

            // Test Voice & Reset controls
            item(key = "actions_section") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { if (isSpeaking) onStopTestClick() else onTestVoiceClick() },
                        colors = if (isSpeaking) {
                            ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError,
                            )
                        } else {
                            ButtonDefaults.buttonColors()
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                    ) {
                        Icon(
                            painter = painterResource(
                                if (isSpeaking) R.drawable.ic_stop else R.drawable.ic_volume_up,
                            ),
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(
                                if (isSpeaking) R.string.settings_stop_test else R.string.settings_test_voice,
                            ),
                        )
                    }

                    OutlinedButton(
                        onClick = onResetDefaultsClick,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                    ) {
                        Text(text = stringResource(R.string.settings_reset_defaults))
                    }
                }
            }

            item(key = "settings_notes") {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.settings_offline_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(R.string.settings_other_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    if (showLanguageDialog) {
        OptionSelectionDialog(
            title = stringResource(R.string.settings_language_label),
            options = buildList {
                add("" to stringResource(R.string.settings_device_default))
                availableLanguages.forEach { add(it.languageTag to it.displayName) }
            },
            selectedKey = settings.languageTag,
            onSelect = { tag ->
                showLanguageDialog = false
                onSettingsChanged(
                    settings.copy(
                        languageTag = tag,
                        // Reset specific voice if user changes language so it stays compatible.
                        voiceName = "",
                    ),
                )
            },
            onDismiss = { showLanguageDialog = false },
        )
    }

    if (showVoiceDialog) {
        OptionSelectionDialog(
            title = stringResource(R.string.settings_voice_label),
            options = buildList {
                add("" to stringResource(R.string.settings_device_default))
                filteredVoices.forEach { add(it.name to it.displayName) }
            },
            selectedKey = settings.voiceName,
            onSelect = { name ->
                showVoiceDialog = false
                onSettingsChanged(settings.copy(voiceName = name))
            },
            onDismiss = { showVoiceDialog = false },
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            content()
        }
    }
}

@Composable
private fun SelectionRow(
    label: String,
    value: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun OptionSelectionDialog(
    title: String,
    options: List<Pair<String, String>>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title) },
        text = {
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(items = options, key = { it.first }) { (key, label) ->
                    Surface(
                        onClick = { onSelect(key) },
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = key == selectedKey,
                                onClick = { onSelect(key) },
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.action_close))
            }
        },
    )
}

@Preview(showBackground = true, showSystemUi = true, name = "Settings - Light")
@Composable
private fun SettingsScreenLightPreview() {
    CalloraTheme(darkTheme = false) {
        SettingsScreen()
    }
}

@Preview(showBackground = true, showSystemUi = true, name = "Settings - Dark")
@Composable
private fun SettingsScreenDarkPreview() {
    CalloraTheme(darkTheme = true) {
        SettingsScreen()
    }
}
