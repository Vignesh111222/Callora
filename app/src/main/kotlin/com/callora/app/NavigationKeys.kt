package com.callora.app

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/**
 * Type-safe navigation keys used by Jetpack Navigation 3.
 * Additional screens (create reminder, incoming call) can be added here in future days.
 */
@Serializable
data object Home : NavKey

@Serializable
data object History : NavKey

@Serializable
data object Settings : NavKey

@Serializable
data class CreateReminder(val reminderId: Long? = null) : NavKey

/**
 * Metadata describing the top-level bottom navigation tabs.
 */
enum class CalloraTab(
    val route: NavKey,
    @param:StringRes val labelRes: Int,
    @param:DrawableRes val iconRes: Int,
    @param:DrawableRes val selectedIconRes: Int,
) {
    HOME(
        route = Home,
        labelRes = R.string.nav_home,
        iconRes = R.drawable.ic_home,
        selectedIconRes = R.drawable.ic_home_filled,
    ),
    HISTORY(
        route = History,
        labelRes = R.string.nav_history,
        iconRes = R.drawable.ic_history,
        selectedIconRes = R.drawable.ic_history,
    ),
    SETTINGS(
        route = Settings,
        labelRes = R.string.nav_settings,
        iconRes = R.drawable.ic_settings,
        selectedIconRes = R.drawable.ic_settings_filled,
    ),
}
