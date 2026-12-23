package com.callora.app

import android.text.format.DateFormat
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.callora.app.ui.create.CreateReminderScreen
import com.callora.app.ui.create.ReminderDraft
import com.callora.app.ui.create.formatSelectedDate
import com.callora.app.ui.create.formatSelectedTime
import com.callora.app.ui.history.HistoryScreen
import com.callora.app.ui.home.HomeScreen
import com.callora.app.ui.home.ReminderUiModel
import com.callora.app.ui.settings.SettingsScreen
import kotlinx.coroutines.launch

/**
 * Root navigation host managing the bottom navigation bar and top-level screens.
 * Uses AndroidX Navigation 3 with clean tab back-stack behavior:
 * pressing Back from History, Settings, or CreateReminder returns to Home before exiting.
 */
@Composable
fun MainNavigation() {
    val context = LocalContext.current
    val is24Hour = remember(context) { DateFormat.is24HourFormat(context) }
    val backStack = rememberNavBackStack(Home)
    val currentRoute: NavKey = backStack.lastOrNull() ?: Home
    val showBottomBar = currentRoute != CreateReminder
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val sessionDrafts = remember { mutableStateListOf<ReminderDraft>() }

    val sessionReminders = sessionDrafts
        .sortedBy { it.scheduledDateTime }
        .mapIndexed { index, draft ->
            ReminderUiModel(
                id = "${index}_${draft.title}_${draft.scheduledDateTime}",
                title = draft.title,
                spokenMessage = draft.description,
                scheduledTime = formatSelectedTime(draft.scheduledTime, is24Hour = is24Hour),
                scheduledDateLabel = formatSelectedDate(draft.scheduledDate),
            )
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
                        upcomingReminders = sessionReminders,
                        onCreateReminderClick = {
                            if (currentRoute != CreateReminder) {
                                backStack.add(CreateReminder)
                            }
                        },
                    )
                }
                entry<CreateReminder> {
                    CreateReminderScreen(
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
                            sessionDrafts.add(draft)
                            if (backStack.size > 1) {
                                backStack.removeLastOrNull()
                            }
                            val feedbackMessage = context.getString(
                                R.string.create_reminder_session_feedback,
                                draft.title,
                            )
                            scope.launch {
                                snackbarHostState.currentSnackbarData?.dismiss()
                                snackbarHostState.showSnackbar(
                                    message = feedbackMessage,
                                    duration = SnackbarDuration.Long,
                                )
                            }
                        },
                    )
                }
                entry<History> {
                    HistoryScreen()
                }
                entry<Settings> {
                    SettingsScreen()
                }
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
