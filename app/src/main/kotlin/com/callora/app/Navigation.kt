package com.callora.app

import android.Manifest
import android.os.Build
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.callora.app.alarm.AlarmPermissionHelper
import com.callora.app.alarm.AlarmScheduleResult
import com.callora.app.alarm.AndroidReminderAlarmScheduler
import com.callora.app.alarm.NotificationHelper
import com.callora.app.alarm.SharedPreferencesAlarmTriggerGuard
import com.callora.app.data.local.CalloraDatabase
import com.callora.app.data.local.ReminderStatus
import com.callora.app.data.repository.RoomReminderRepository
import com.callora.app.ui.components.DeleteReminderConfirmationDialog
import com.callora.app.ui.create.CreateReminderFormState
import com.callora.app.ui.create.CreateReminderScreen
import com.callora.app.ui.create.toFormState
import com.callora.app.ui.history.HistoryScreen
import com.callora.app.ui.home.HomeScreen
import com.callora.app.ui.home.ReminderUiModel
import com.callora.app.ui.home.effectiveScheduledAt
import com.callora.app.ui.home.toUiModel
import com.callora.app.ui.reminders.ReminderViewModel
import com.callora.app.ui.settings.SettingsScreen
import com.callora.app.voice.CalloraTextToSpeechManager
import com.callora.app.voice.ReminderMessageGenerator
import com.callora.app.voice.SharedPreferencesVoiceSettingsRepository
import kotlinx.coroutines.launch

/**
 * Root navigation host managing the bottom navigation bar, Room-backed [ReminderViewModel],
 * and top-level screens.
 */
@Composable
fun MainNavigation(
    initialReminderId: Long? = null,
    onConsumeInitialReminderId: () -> Unit = {},
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val is24Hour = remember(context) { DateFormat.is24HourFormat(context) }
    val repository = remember(context) {
        val db = CalloraDatabase.getInstance(context)
        RoomReminderRepository(db.reminderDao())
    }
    val alarmScheduler = remember(context) {
        AndroidReminderAlarmScheduler(context)
    }
    val triggerGuard = remember(context) {
        SharedPreferencesAlarmTriggerGuard(context)
    }
    val voiceSettingsRepository = remember(context) {
        SharedPreferencesVoiceSettingsRepository(context)
    }
    val voiceSettings by voiceSettingsRepository.settingsFlow.collectAsStateWithLifecycle()
    val ttsStatus by CalloraTextToSpeechManager.statusFlow.collectAsStateWithLifecycle()
    val ttsLanguages by CalloraTextToSpeechManager.availableLanguages.collectAsStateWithLifecycle()
    val ttsVoices by CalloraTextToSpeechManager.availableVoices.collectAsStateWithLifecycle()
    val ttsLastError by CalloraTextToSpeechManager.lastError.collectAsStateWithLifecycle()
    val reminderViewModel: ReminderViewModel = viewModel(
        factory = ReminderViewModel.factory(
            repository = repository,
            alarmScheduler = alarmScheduler,
            triggerGuard = triggerGuard,
        ),
    )
    val dashboardState by reminderViewModel.dashboardState.collectAsStateWithLifecycle()

    var canScheduleExactAlarms by remember {
        mutableStateOf(AlarmPermissionHelper.canScheduleExactAlarms(context))
    }
    var hasNotificationPermission by remember {
        mutableStateOf(AlarmPermissionHelper.hasNotificationPermission(context))
    }
    var canUseFullScreenIntent by remember {
        mutableStateOf(AlarmPermissionHelper.canUseFullScreenIntent(context))
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                canScheduleExactAlarms = AlarmPermissionHelper.canScheduleExactAlarms(context)
                hasNotificationPermission = AlarmPermissionHelper.hasNotificationPermission(context)
                canUseFullScreenIntent = AlarmPermissionHelper.canUseFullScreenIntent(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(context) {
        NotificationHelper.ensureReminderChannel(context)
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasNotificationPermission = granted || AlarmPermissionHelper.hasNotificationPermission(context)
    }

    val backStack = rememberNavBackStack(Home)
    val currentRoute: NavKey = backStack.lastOrNull() ?: Home
    val showBottomBar = currentRoute !is CreateReminder
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(initialReminderId) {
        if (initialReminderId != null && initialReminderId > 0L) {
            backStack.clear()
            backStack.add(Home)
            backStack.add(CreateReminder(reminderId = initialReminderId))
            onConsumeInitialReminderId()
        }
    }

    var pendingDeleteReminder by remember { mutableStateOf<ReminderUiModel?>(null) }

    val uiReminders = remember(dashboardState.reminders, is24Hour) {
        dashboardState.reminders
            .filter { it.status == ReminderStatus.UPCOMING || it.status == ReminderStatus.SNOOZED }
            .sortedBy { it.effectiveScheduledAt() }
            .map { it.toUiModel(is24Hour = is24Hour) }
    }

    val historyReminders = remember(dashboardState.reminders, is24Hour) {
        dashboardState.reminders
            .filter { it.status != ReminderStatus.UPCOMING }
            .sortedByDescending { it.updatedAt }
            .map { it.toUiModel(is24Hour = is24Hour) }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                CalloraBottomBar(
                    currentRoute = currentRoute,
                    onTabSelected = { tab ->
                        if (currentRoute == tab.route) return@CalloraBottomBar
                        when (tab.route) {
                            Home -> {
                                backStack.clear()
                                backStack.add(Home)
                            }
                            else -> {
                                backStack.clear()
                                backStack.add(Home)
                                backStack.add(tab.route)
                            }
                        }
                    },
                )
            }
        },
    ) { innerPadding ->
        NavDisplay(
            backStack = backStack,
            onBack = {
                if (backStack.size > 1) {
                    backStack.removeLastOrNull()
                }
            },
            modifier = Modifier.padding(innerPadding),
            entryProvider = entryProvider {
                entry<Home> {
                    HomeScreen(
                        upcomingReminders = uiReminders,
                        isLoading = dashboardState.isLoading,
                        errorMessage = dashboardState.errorMessage,
                        showExactAlarmBanner = !canScheduleExactAlarms,
                        onRequestExactAlarmPermission = {
                            context.startActivity(
                                AlarmPermissionHelper.buildExactAlarmSettingsIntent(context),
                            )
                        },
                        showNotificationPermissionBanner = !hasNotificationPermission,
                        onRequestNotificationPermission = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationPermissionLauncher.launch(
                                    Manifest.permission.POST_NOTIFICATIONS,
                                )
                            } else {
                                context.startActivity(
                                    AlarmPermissionHelper.buildNotificationSettingsIntent(context),
                                )
                            }
                        },
                        showFullScreenIntentBanner = !canUseFullScreenIntent,
                        onRequestFullScreenIntentPermission = {
                            context.startActivity(
                                AlarmPermissionHelper.buildFullScreenIntentSettingsIntent(context),
                            )
                        },
                        onDismissError = reminderViewModel::clearError,
                        onCreateReminderClick = {
                            if (currentRoute !is CreateReminder) {
                                backStack.add(CreateReminder())
                            }
                        },
                        onEditReminderClick = { reminderId ->
                            if (currentRoute !is CreateReminder) {
                                backStack.add(CreateReminder(reminderId = reminderId))
                            }
                        },
                        onDeleteReminderClick = { reminder ->
                            pendingDeleteReminder = reminder
                        },
                    )
                }
                entry<CreateReminder> { key ->
                    val editingId = key.reminderId
                    val isEditing = editingId != null
                    var initialFormState by remember(editingId) {
                        mutableStateOf<CreateReminderFormState?>(null)
                    }
                    var isLoadingInitial by remember(editingId) {
                        mutableStateOf(isEditing)
                    }
                    var isSaving by remember(editingId) { mutableStateOf(false) }
                    var saveErrorMessage by remember(editingId) { mutableStateOf<String?>(null) }

                    LaunchedEffect(editingId) {
                        if (editingId != null) {
                            isLoadingInitial = true
                            val loadResult = reminderViewModel.getReminderById(editingId)
                            loadResult.onSuccess { entity ->
                                initialFormState = entity.toFormState()
                            }.onFailure {
                                saveErrorMessage = context.getString(R.string.error_load_reminder_failed)
                            }
                            isLoadingInitial = false
                        }
                    }

                    CreateReminderScreen(
                        isEditing = isEditing,
                        initialFormState = initialFormState,
                        isLoadingInitial = isLoadingInitial,
                        isSaving = isSaving,
                        saveErrorMessage = saveErrorMessage,
                        onBackClick = {
                            if (backStack.size > 1) {
                                backStack.removeLastOrNull()
                            }
                        },
                        onCancelClick = {
                            if (backStack.size > 1) {
                                backStack.removeLastOrNull()
                            }
                        },
                        onSaveReminder = { draft ->
                            scope.launch {
                                isSaving = true
                                saveErrorMessage = null
                                val result = reminderViewModel.saveReminder(
                                    draft = draft,
                                    editingReminderId = editingId,
                                )
                                isSaving = false
                                result.onSuccess { outcome ->
                                    if (isEditing) {
                                        CalloraTextToSpeechManager.resetReminderSpeechRecord(
                                            outcome.reminderId,
                                        )
                                    }
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        !AlarmPermissionHelper.hasNotificationPermission(context)
                                    ) {
                                        notificationPermissionLauncher.launch(
                                            Manifest.permission.POST_NOTIFICATIONS,
                                        )
                                    }
                                    if (backStack.size > 1) {
                                        backStack.removeLastOrNull()
                                    }
                                    val feedbackMessage = when (val alarmResult = outcome.alarmResult) {
                                        is AlarmScheduleResult.ExactScheduled -> context.getString(
                                            if (isEditing) {
                                                R.string.reminder_updated_feedback
                                            } else {
                                                R.string.reminder_saved_feedback
                                            },
                                            draft.title,
                                        )
                                        is AlarmScheduleResult.InexactFallbackScheduled -> context.getString(
                                            if (isEditing) {
                                                R.string.reminder_updated_inexact_feedback
                                            } else {
                                                R.string.reminder_saved_inexact_feedback
                                            },
                                            draft.title,
                                        )
                                        is AlarmScheduleResult.Failed -> context.getString(
                                            if (isEditing) {
                                                R.string.reminder_updated_alarm_failed_feedback
                                            } else {
                                                R.string.reminder_saved_alarm_failed_feedback
                                            },
                                            draft.title,
                                            alarmResult.message ?: alarmResult.reason.name,
                                        )
                                    }
                                    snackbarHostState.currentSnackbarData?.dismiss()
                                    snackbarHostState.showSnackbar(
                                        message = feedbackMessage,
                                        duration = SnackbarDuration.Short,
                                    )
                                }.onFailure { error ->
                                    saveErrorMessage = error.localizedMessage
                                        ?: context.getString(R.string.error_save_reminder_failed)
                                }
                            }
                        },
                    )
                }
                entry<History> {
                    HistoryScreen(historyReminders = historyReminders)
                }
                entry<Settings> {
                    LaunchedEffect(context) {
                        CalloraTextToSpeechManager.initialize(context)
                    }
                    SettingsScreen(
                        settings = voiceSettings,
                        availableLanguages = ttsLanguages,
                        availableVoices = ttsVoices,
                        ttsStatus = ttsStatus,
                        ttsErrorMessage = ttsLastError,
                        onSettingsChanged = { updated ->
                            voiceSettingsRepository.saveSettings(updated)
                        },
                        onTestVoiceClick = {
                            val sample = ReminderMessageGenerator.generate(
                                title = context.getString(R.string.settings_sample_reminder_title),
                                description = context.getString(R.string.settings_sample_reminder_desc),
                                style = voiceSettings.style,
                                variationSeed = 0L,
                            )
                            CalloraTextToSpeechManager.speakSample(
                                context = context,
                                message = sample,
                                settings = voiceSettings,
                                onError = { msg ->
                                    scope.launch {
                                        snackbarHostState.currentSnackbarData?.dismiss()
                                        snackbarHostState.showSnackbar(
                                            message = msg,
                                            duration = SnackbarDuration.Short,
                                        )
                                    }
                                },
                            )
                        },
                        onStopTestClick = {
                            CalloraTextToSpeechManager.stop()
                        },
                        onResetDefaultsClick = {
                            CalloraTextToSpeechManager.stop()
                            voiceSettingsRepository.resetToDefaults()
                        },
                    )
                }
            },
        )
    }

    val reminderToDelete = pendingDeleteReminder
    if (reminderToDelete != null) {
        DeleteReminderConfirmationDialog(
            reminderTitle = reminderToDelete.title,
            onDismiss = { pendingDeleteReminder = null },
            onConfirm = {
                pendingDeleteReminder = null
                reminderViewModel.deleteReminder(
                    id = reminderToDelete.id,
                    onSuccess = {
                        val message = context.getString(
                            R.string.reminder_deleted_feedback,
                            reminderToDelete.title,
                        )
                        scope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            snackbarHostState.showSnackbar(
                                message = message,
                                duration = SnackbarDuration.Short,
                            )
                        }
                    },
                    onError = {
                        val message = context.getString(R.string.error_delete_reminder_failed)
                        scope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            snackbarHostState.showSnackbar(
                                message = message,
                                duration = SnackbarDuration.Short,
                            )
                        }
                    },
                )
            },
        )
    }
}

@Composable
private fun CalloraBottomBar(
    currentRoute: NavKey,
    onTabSelected: (CalloraTab) -> Unit,
) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        CalloraTab.entries.forEach { tab ->
            val selected = currentRoute == tab.route
            val label = stringResource(tab.labelRes)
            NavigationBarItem(
                selected = selected,
                onClick = { onTabSelected(tab) },
                icon = {
                    Icon(
                        painter = painterResource(
                            if (selected) tab.selectedIconRes else tab.iconRes,
                        ),
                        contentDescription = label,
                    )
                },
                label = { Text(text = label) },
                alwaysShowLabel = true,
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            )
        }
    }
}
