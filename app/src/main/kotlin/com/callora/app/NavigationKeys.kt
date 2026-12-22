package com.callora.app

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/**
 * Type-safe navigation keys used by Jetpack Navigation 3.
 * Additional screens (create reminder, incoming call, settings) can be added here in future days.
 */
@Serializable
data object Home : NavKey
