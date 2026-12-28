package com.callora.app.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.callora.app.R
import com.callora.app.ui.components.CalloraBrandHeader
import com.callora.app.ui.components.EmptyRemindersCard
import com.callora.app.ui.components.NextReminderCard
import com.callora.app.ui.components.NextReminderEmptyCard
import com.callora.app.ui.components.UpcomingReminderRow
import com.callora.app.ui.theme.CalloraTheme

/**
 * Callora Day 02 Dashboard screen.
 * Displays brand identity, friendly greeting, today's date, next scheduled reminder
 * slot, upcoming reminders section (or an empty state), and the Create Reminder button.
 */
@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    upcomingReminders: List<ReminderUiModel> = emptyList(),
    isLoading: Boolean = false,
    errorMessage: String? = null,
    showExactAlarmBanner: Boolean = false,
    onRequestExactAlarmPermission: () -> Unit = {},
    showNotificationPermissionBanner: Boolean = false,
    onRequestNotificationPermission: () -> Unit = {},
    showFullScreenIntentBanner: Boolean = false,
    onRequestFullScreenIntentPermission: () -> Unit = {},
    onDismissError: () -> Unit = {},
    onCreateReminderClick: () -> Unit = {},
    onEditReminderClick: (Long) -> Unit = {},
    onDeleteReminderClick: (ReminderUiModel) -> Unit = {},
) {
    val greetingRes = remember { greetingForTime() }
    val todayDate = remember { formatDisplayDate() }
    val nextReminder = upcomingReminders.firstOrNull()

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item(key = "header") {
                Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    CalloraBrandHeader(dateText = todayDate)

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(greetingRes),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = stringResource(R.string.home_welcome_title),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item(key = "next_reminder") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (showNotificationPermissionBanner) {
                        PermissionWarningBanner(
                            title = stringResource(R.string.permission_notification_title),
                            body = stringResource(R.string.permission_notification_body),
                            actionLabel = stringResource(R.string.action_enable_notifications),
                            onActionClick = onRequestNotificationPermission,
                        )
                    }

                    if (showExactAlarmBanner) {
                        PermissionWarningBanner(
                            title = stringResource(R.string.permission_exact_alarm_title),
                            body = stringResource(R.string.permission_exact_alarm_body),
                            actionLabel = stringResource(R.string.action_allow_exact_alarms),
                            onActionClick = onRequestExactAlarmPermission,
                        )
                    }

                    if (showFullScreenIntentBanner) {
                        PermissionWarningBanner(
                            title = stringResource(R.string.permission_full_screen_title),
                            body = stringResource(R.string.permission_full_screen_body),
                            actionLabel = stringResource(R.string.action_allow_full_screen),
                            onActionClick = onRequestFullScreenIntentPermission,
                        )
                    }

                    if (errorMessage != null) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = errorMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = onDismissError) {
                                    Text(
                                        text = stringResource(R.string.action_cancel),
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = stringResource(R.string.section_next_reminder),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )

                    AnimatedContent(
                        targetState = nextReminder,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "next_reminder_transition",
                    ) { reminder ->
                        if (reminder != null) {
                            NextReminderCard(
                                reminder = reminder,
                                onEditClick = onEditReminderClick,
                                onDeleteClick = onDeleteReminderClick,
                            )
                        } else {
                            NextReminderEmptyCard()
                        }
                    }
                }
            }

            item(key = "create_cta") {
                Button(
                    onClick = onCreateReminderClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_add),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.action_create_reminder),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            item(key = "upcoming_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.section_upcoming_reminders),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )

                    if (upcomingReminders.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.upcoming_count_format,
                                    upcomingReminders.size,
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }

            if (isLoading && upcomingReminders.isEmpty()) {
                item(key = "loading_state") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = stringResource(R.string.loading_reminders),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else if (upcomingReminders.isEmpty()) {
                item(key = "empty_state") {
                    EmptyRemindersCard()
                }
            } else {
                items(
                    items = upcomingReminders,
                    key = { it.id },
                ) { reminder ->
                    UpcomingReminderRow(
                        reminder = reminder,
                        onEditClick = onEditReminderClick,
                        onDeleteClick = onDeleteReminderClick,
                    )
                }
            }

            item(key = "simulation_note") {
                Text(
                    text = stringResource(R.string.home_simulation_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun PermissionWarningBanner(
    title: String,
    body: String,
    actionLabel: String,
    onActionClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            TextButton(onClick = onActionClick) {
                Text(
                    text = actionLabel,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

private val previewSampleReminders = listOf(
    ReminderUiModel(
        id = 1L,
        title = "Evening medication",
        spokenMessage = "Hi, it is time to take your evening vitamins with a glass of water.",
        scheduledTime = "8:30 PM",
        scheduledDateLabel = "Today",
    ),
    ReminderUiModel(
        id = 2L,
        title = "Prepare tomorrow's bag",
        spokenMessage = "Remember to pack your charger and notebook before heading to bed.",
        scheduledTime = "10:00 PM",
        scheduledDateLabel = "Today",
    ),
)

@Preview(showBackground = true, showSystemUi = true, name = "Empty - Light")
@Composable
private fun HomeScreenLightPreview() {
    CalloraTheme(darkTheme = false) {
        HomeScreen()
    }
}

@Preview(showBackground = true, showSystemUi = true, name = "Empty - Dark")
@Composable
private fun HomeScreenDarkPreview() {
    CalloraTheme(darkTheme = true) {
        HomeScreen()
    }
}

@Preview(showBackground = true, showSystemUi = true, name = "With Reminders - Light")
@Composable
private fun HomeScreenPopulatedPreview() {
    CalloraTheme(darkTheme = false) {
        HomeScreen(upcomingReminders = previewSampleReminders)
    }
}
