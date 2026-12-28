package com.callora.app.ui.call

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.callora.app.R
import com.callora.app.alarm.IncomingCallActionProcessor
import com.callora.app.ui.theme.CalloraTheme

/**
 * UI display state for Callora's simulated incoming-call screen.
 */
data class IncomingCallUiState(
    val reminderId: Long,
    val title: String,
    val description: String,
    val scheduledTimeLabel: String,
)

/**
 * Current stage of the incoming reminder call experience.
 */
sealed interface IncomingCallStage {
    data object Ringing : IncomingCallStage

    data class Speaking(
        val spokenMessage: String,
        val isPreparing: Boolean = false,
    ) : IncomingCallStage

    data class Finished(
        val spokenMessage: String,
        val headline: String,
        val body: String,
        val isCompleted: Boolean,
        val isError: Boolean = false,
    ) : IncomingCallStage
}

private val CallDarkTop = Color(0xFF08111E)
private val CallDarkMid = Color(0xFF102036)
private val CallDarkBottom = Color(0xFF09121F)
private val CallAccentTeal = Color(0xFF38BDF8)
private val CallAnswerGreen = Color(0xFF16A34A)
private val CallDismissRed = Color(0xFFDC2626)
private val CallSnoozeSurface = Color(0xFF1E293B)
private val CallSnoozeAmber = Color(0xFFFBBF24)
private val CallGlassSurface = Color(0x1FFFFFFF)
private val CallGlassBorder = Color(0x33FFFFFF)

/**
 * Full-screen simulated incoming-call interface for Callora.
 * Supports Ringing (Snooze/Dismiss/Answer), Speaking (Stop Speaking), and Finished (Close) stages.
 */
@Composable
fun IncomingCallScreen(
    uiState: IncomingCallUiState,
    onAnswerClick: () -> Unit,
    onSnoozeClick: (durationMinutes: Int) -> Unit,
    onDismissClick: () -> Unit,
    callStage: IncomingCallStage = IncomingCallStage.Ringing,
    onStopSpeakingClick: () -> Unit = {},
    onCloseClick: () -> Unit = {},
    isProcessingAction: Boolean = false,
    modifier: Modifier = Modifier,
) {
    var selectedSnoozeMinutes by remember(uiState.reminderId) {
        mutableIntStateOf(IncomingCallActionProcessor.DEFAULT_SNOOZE_MINUTES)
    }

    val infiniteTransition = rememberInfiniteTransition(label = "incoming_call_pulse")
    val outerPulseScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.42f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "outer_pulse_scale",
    )
    val outerPulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "outer_pulse_alpha",
    )
    val answerPulseScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "answer_pulse_scale",
    )

    val badgeAccent = when (callStage) {
        is IncomingCallStage.Ringing -> CallAccentTeal
        is IncomingCallStage.Speaking -> CallAnswerGreen
        is IncomingCallStage.Finished -> when {
            callStage.isCompleted -> CallAnswerGreen
            callStage.isError -> CallDismissRed
            else -> CallSnoozeAmber
        }
    }

    val statusText = when (callStage) {
        is IncomingCallStage.Ringing -> stringResource(R.string.incoming_call_ringing_status)
        is IncomingCallStage.Speaking -> if (callStage.isPreparing) {
            stringResource(R.string.incoming_call_preparing_speech)
        } else {
            stringResource(R.string.incoming_call_speaking_status)
        }
        is IncomingCallStage.Finished -> callStage.headline
    }

    val cardBodyText = when (callStage) {
        is IncomingCallStage.Ringing -> uiState.description
        is IncomingCallStage.Speaking -> callStage.spokenMessage
        is IncomingCallStage.Finished -> callStage.body
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(CallDarkTop, CallDarkMid, CallDarkBottom),
                ),
            )
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top Callora branding & stage label
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = CallGlassSurface,
                    modifier = Modifier.border(1.dp, CallGlassBorder, RoundedCornerShape(50)),
                ) {
                    Text(
                        text = stringResource(R.string.app_name).uppercase(),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = MaterialTheme.typography.labelLarge.letterSpacing * 1.4f,
                        ),
                        color = CallAccentTeal,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    )
                }

                Text(
                    text = stringResource(R.string.incoming_call_label),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.72f),
                )
            }

            // Center pulsing avatar + reminder title + stage body card
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(128.dp),
                ) {
                    if (callStage !is IncomingCallStage.Finished) {
                        Box(
                            modifier = Modifier
                                .size(92.dp)
                                .scale(outerPulseScale)
                                .alpha(outerPulseAlpha)
                                .background(badgeAccent, CircleShape),
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF16324F),
                        modifier = Modifier
                            .size(88.dp)
                            .border(2.dp, badgeAccent.copy(alpha = 0.75f), CircleShape),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(
                                    when (callStage) {
                                        is IncomingCallStage.Ringing -> R.drawable.ic_callora_badge
                                        is IncomingCallStage.Speaking -> R.drawable.ic_volume_up
                                        is IncomingCallStage.Finished -> if (callStage.isCompleted) {
                                            R.drawable.ic_check
                                        } else {
                                            R.drawable.ic_mic
                                        }
                                    },
                                ),
                                contentDescription = stringResource(R.string.home_icon_content_description),
                                tint = badgeAccent,
                                modifier = Modifier.size(42.dp),
                            )
                        }
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelLarge,
                        color = badgeAccent,
                    )
                    Text(
                        text = uiState.title,
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = CallGlassSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, CallGlassBorder, RoundedCornerShape(20.dp)),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = cardBodyText,
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White.copy(alpha = 0.92f),
                            textAlign = TextAlign.Center,
                            maxLines = 6,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (callStage is IncomingCallStage.Ringing) {
                            Text(
                                text = stringResource(
                                    R.string.incoming_call_scheduled_for,
                                    uiState.scheduledTimeLabel,
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.65f),
                            )
                        } else if (callStage is IncomingCallStage.Speaking) {
                            Text(
                                text = stringResource(R.string.incoming_call_ringtone_stopped_note),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.6f),
                                textAlign = TextAlign.Center,
                            )
                        } else if (callStage is IncomingCallStage.Finished && callStage.spokenMessage.isNotBlank()) {
                            Text(
                                text = "\"${callStage.spokenMessage}\"",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.65f),
                                textAlign = TextAlign.Center,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // Bottom action controls depending on call stage
            when (callStage) {
                is IncomingCallStage.Ringing -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.incoming_call_snooze_duration_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.72f),
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                IncomingCallActionProcessor.SUPPORTED_SNOOZE_MINUTES.forEach { minutes ->
                                    val isSelected = selectedSnoozeMinutes == minutes
                                    Surface(
                                        onClick = {
                                            if (!isProcessingAction) {
                                                selectedSnoozeMinutes = minutes
                                            }
                                        },
                                        enabled = !isProcessingAction,
                                        shape = RoundedCornerShape(50),
                                        color = if (isSelected) {
                                            CallSnoozeAmber.copy(alpha = 0.22f)
                                        } else {
                                            CallGlassSurface
                                        },
                                        modifier = Modifier.border(
                                            width = 1.dp,
                                            color = if (isSelected) CallSnoozeAmber else CallGlassBorder,
                                            shape = RoundedCornerShape(50),
                                        ),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.snooze_minutes_format, minutes),
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            ),
                                            color = if (isSelected) CallSnoozeAmber else Color.White.copy(alpha = 0.85f),
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CallActionButton(
                                label = stringResource(R.string.action_dismiss),
                                iconRes = R.drawable.ic_close,
                                containerColor = CallDismissRed,
                                iconTint = Color.White,
                                enabled = !isProcessingAction,
                                onClick = onDismissClick,
                            )
                            CallActionButton(
                                label = stringResource(R.string.action_snooze),
                                iconRes = R.drawable.ic_schedule,
                                containerColor = CallSnoozeSurface,
                                iconTint = CallSnoozeAmber,
                                enabled = !isProcessingAction,
                                onClick = { onSnoozeClick(selectedSnoozeMinutes) },
                            )
                            CallActionButton(
                                label = stringResource(R.string.action_answer),
                                iconRes = R.drawable.ic_call,
                                containerColor = CallAnswerGreen,
                                iconTint = Color.White,
                                enabled = !isProcessingAction,
                                modifier = Modifier.scale(if (isProcessingAction) 1f else answerPulseScale),
                                onClick = onAnswerClick,
                            )
                        }

                        Text(
                            text = stringResource(R.string.home_simulation_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.55f),
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                is IncomingCallStage.Speaking -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        CallActionButton(
                            label = stringResource(R.string.action_stop_speaking),
                            iconRes = R.drawable.ic_stop,
                            containerColor = CallDismissRed,
                            iconTint = Color.White,
                            onClick = onStopSpeakingClick,
                        )
                        Text(
                            text = stringResource(R.string.home_simulation_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.55f),
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                is IncomingCallStage.Finished -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Button(
                            onClick = onCloseClick,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CallAccentTeal,
                                contentColor = CallDarkTop,
                            ),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .fillMaxWidth(0.75f)
                                .height(52.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.action_close),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            )
                        }
                        Text(
                            text = stringResource(R.string.home_simulation_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.55f),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CallActionButton(
    label: String,
    iconRes: Int,
    containerColor: Color,
    iconTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Surface(
            onClick = onClick,
            enabled = enabled,
            shape = CircleShape,
            color = containerColor,
            shadowElevation = 6.dp,
            modifier = modifier.size(72.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = label,
                    tint = iconTint,
                    modifier = Modifier.size(32.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(0.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White,
        )
    }
}

@Preview(showBackground = true, showSystemUi = true, name = "Ringing")
@Composable
private fun IncomingCallScreenPreview() {
    CalloraTheme(darkTheme = true) {
        IncomingCallScreen(
            uiState = IncomingCallUiState(
                reminderId = 1L,
                title = "Evening Vitamins",
                description = "Take your vitamin D capsule with a full glass of water.",
                scheduledTimeLabel = "8:30 PM · Today",
            ),
            onAnswerClick = {},
            onSnoozeClick = {},
            onDismissClick = {},
        )
    }
}

@Preview(showBackground = true, showSystemUi = true, name = "Speaking")
@Composable
private fun IncomingCallSpeakingPreview() {
    CalloraTheme(darkTheme = true) {
        IncomingCallScreen(
            uiState = IncomingCallUiState(
                reminderId = 1L,
                title = "Finish Assignment",
                description = "Complete my assignment before 6 PM.",
                scheduledTimeLabel = "5:45 PM · Today",
            ),
            callStage = IncomingCallStage.Speaking(
                spokenMessage = "Hey! Just a reminder. You need to complete your assignment before 6 PM. Make sure you get it done!",
            ),
            onAnswerClick = {},
            onSnoozeClick = {},
            onDismissClick = {},
        )
    }
}
