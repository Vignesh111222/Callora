package com.callora.app.data.local

import androidx.annotation.StringRes
import com.callora.app.R

/**
 * Lifecycle status of a scheduled Callora reminder.
 */
enum class ReminderStatus(
    @param:StringRes val labelRes: Int,
) {
    UPCOMING(R.string.status_upcoming),
    ANSWERED(R.string.status_answered),
    COMPLETED(R.string.status_completed),
    SNOOZED(R.string.status_snoozed),
    DISMISSED(R.string.status_dismissed),
    MISSED(R.string.status_missed),
}
