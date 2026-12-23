package com.callora.app.ui.create

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.callora.app.R
import com.callora.app.ui.components.FormSelectionTile
import com.callora.app.ui.components.RingtoneSelectionDialog
import com.callora.app.ui.theme.CalloraTheme
import java.time.LocalDate
import java.time.LocalTime

/**
 * Callora Reminder Creation & Editing Screen.
 * Collects title, spoken reminder description, date, time, and ringtone preset with validation.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateReminderScreen(
    onBackClick: () -> Unit,
    onCancelClick: () -> Unit,
    onSaveReminder: (ReminderDraft) -> Unit,
    modifier: Modifier = Modifier,
    isEditing: Boolean = false,
    initialFormState: CreateReminderFormState? = null,
    isLoadingInitial: Boolean = false,
    isSaving: Boolean = false,
    saveErrorMessage: String? = null,
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val is24Hour = remember(context) { DateFormat.is24HourFormat(context) }

    var formState by remember { mutableStateOf(initialFormState ?: CreateReminderFormState()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showRingtoneDialog by remember { mutableStateOf(false) }

    LaunchedEffect(initialFormState) {
        if (initialFormState != null) {
            formState = initialFormState
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(
                            if (isEditing) R.string.edit_reminder_title else R.string.create_reminder_title,
                        ),
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = {
                        focusManager.clearFocus()
                        onBackClick()
                    }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
                ),
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                Text(
                    text = stringResource(
                        if (isEditing) R.string.edit_reminder_subtitle else R.string.create_reminder_subtitle,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (isLoadingInitial) {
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

                if (saveErrorMessage != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                    ) {
                        Text(
                            text = saveErrorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                        )
                    }
                }

                // Reminder Title
                OutlinedTextField(
                    value = formState.title,
                    onValueChange = { newTitle ->
                        formState = formState.copy(
                            title = newTitle,
                            titleErrorRes = null,
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(text = stringResource(R.string.field_title_label)) },
                    placeholder = { Text(text = stringResource(R.string.field_title_placeholder)) },
                    singleLine = true,
                    isError = formState.titleErrorRes != null,
                    supportingText = {
                        val errorRes = formState.titleErrorRes
                        Text(
                            text = stringResource(errorRes ?: R.string.field_title_helper),
                        )
                    },
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Next,
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = { focusManager.moveFocus(FocusDirection.Down) },
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        errorContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    ),
                )

                // Reminder Description
                OutlinedTextField(
                    value = formState.description,
                    onValueChange = { newDescription ->
                        formState = formState.copy(
                            description = newDescription,
                            descriptionErrorRes = null,
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(text = stringResource(R.string.field_description_label)) },
                    placeholder = { Text(text = stringResource(R.string.field_description_placeholder)) },
                    minLines = 3,
                    maxLines = 5,
                    isError = formState.descriptionErrorRes != null,
                    supportingText = {
                        val errorRes = formState.descriptionErrorRes
                        Text(
                            text = stringResource(errorRes ?: R.string.field_description_helper),
                        )
                    },
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Default,
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        errorContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    ),
                )

                // Date & Time Section
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.section_schedule),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )

                    FormSelectionTile(
                        label = stringResource(R.string.field_date_label),
                        value = formatSelectedDate(formState.selectedDate),
                        iconRes = R.drawable.ic_calendar,
                        iconContentDescription = stringResource(R.string.cd_select_date),
                        errorMessage = formState.dateErrorRes?.let { stringResource(it) },
                        onClick = {
                            focusManager.clearFocus()
                            showDatePicker = true
                        },
                    )

                    FormSelectionTile(
                        label = stringResource(R.string.field_time_label),
                        value = formatSelectedTime(formState.selectedTime, is24Hour = is24Hour),
                        iconRes = R.drawable.ic_schedule,
                        iconContentDescription = stringResource(R.string.cd_select_time),
                        errorMessage = formState.timeErrorRes?.let { stringResource(it) },
                        onClick = {
                            focusManager.clearFocus()
                            showTimePicker = true
                        },
                    )
                }

                // Ringtone Section
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.section_ringtone),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )

                    FormSelectionTile(
                        label = stringResource(R.string.field_ringtone_label),
                        value = stringResource(formState.selectedRingtone.labelRes),
                        iconRes = R.drawable.ic_music_note,
                        iconContentDescription = stringResource(R.string.cd_select_ringtone),
                        supportingNote = stringResource(R.string.ringtone_milestone_note),
                        onClick = {
                            focusManager.clearFocus()
                            showRingtoneDialog = true
                        },
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Action Buttons
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            focusManager.clearFocus()
                            onCancelClick()
                        },
                        enabled = !isSaving,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.action_cancel),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }

                    Button(
                        onClick = {
                            focusManager.clearFocus()
                            val result = validateCreateReminderForm(formState)
                            formState = result.updatedState
                            result.draft?.let(onSaveReminder)
                        },
                        enabled = !isSaving && !isLoadingInitial,
                        modifier = Modifier
                            .weight(1.4f)
                            .height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        } else {
                            Icon(
                                painter = painterResource(R.drawable.ic_check),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(
                                when {
                                    isSaving -> R.string.action_saving
                                    isEditing -> R.string.action_save_changes
                                    else -> R.string.action_save_reminder
                                },
                            ),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val today = remember { LocalDate.now() }
        val todayUtcMillis = remember(today) { today.toUtcMidnightMillis() }
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = formState.selectedDate.toUtcMidnightMillis(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                    utcTimeMillis >= todayUtcMillis

                override fun isSelectableYear(year: Int): Boolean =
                    year >= today.year
            },
        )

        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val selectedMillis = datePickerState.selectedDateMillis
                        if (selectedMillis != null) {
                            formState = formState.copy(
                                selectedDate = utcMillisToLocalDate(selectedMillis),
                                dateErrorRes = null,
                                timeErrorRes = null,
                            )
                        }
                        showDatePicker = false
                    },
                ) {
                    Text(text = stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(text = stringResource(R.string.action_cancel))
                }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = formState.selectedTime.hour,
            initialMinute = formState.selectedTime.minute,
            is24Hour = is24Hour,
        )

        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = {
                Text(
                    text = stringResource(R.string.dialog_select_time),
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    TimePicker(state = timePickerState)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        formState = formState.copy(
                            selectedTime = LocalTime.of(
                                timePickerState.hour,
                                timePickerState.minute,
                            ),
                            timeErrorRes = null,
                        )
                        showTimePicker = false
                    },
                ) {
                    Text(text = stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text(text = stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (showRingtoneDialog) {
        RingtoneSelectionDialog(
            selectedRingtone = formState.selectedRingtone,
            onDismiss = { showRingtoneDialog = false },
            onConfirm = { chosenRingtone ->
                formState = formState.copy(selectedRingtone = chosenRingtone)
                showRingtoneDialog = false
            },
        )
    }
}

@Preview(showBackground = true, showSystemUi = true, name = "Create Reminder - Light")
@Composable
private fun CreateReminderScreenLightPreview() {
    CalloraTheme(darkTheme = false) {
        CreateReminderScreen(
            onBackClick = {},
            onCancelClick = {},
            onSaveReminder = {},
        )
    }
}

@Preview(showBackground = true, showSystemUi = true, name = "Create Reminder - Dark")
@Composable
private fun CreateReminderScreenDarkPreview() {
    CalloraTheme(darkTheme = true) {
        CreateReminderScreen(
            onBackClick = {},
            onCancelClick = {},
            onSaveReminder = {},
        )
    }
}
