package com.callora.app.alarm

/**
 * Reason an alarm could not be scheduled for a reminder.
 */
enum class AlarmScheduleFailureReason {
    INVALID_REMINDER_ID,
    INVALID_TIME,
    ALARM_MANAGER_UNAVAILABLE,
    SECURITY_ERROR,
    UNEXPECTED_ERROR,
}

/**
 * Outcome of attempting to schedule a reminder alarm with Android's [android.app.AlarmManager].
 */
sealed interface AlarmScheduleResult {

    /**
     * Exact alarm scheduled via [android.app.AlarmManager.setExactAndAllowWhileIdle].
     */
    data class ExactScheduled(
        val reminderId: Long,
        val triggerAtMillis: Long,
    ) : AlarmScheduleResult

    /**
     * Exact alarm permission was unavailable on Android 12+, so an inexact alarm
     * was scheduled via [android.app.AlarmManager.setAndAllowWhileIdle] as a fallback.
     */
    data class InexactFallbackScheduled(
        val reminderId: Long,
        val triggerAtMillis: Long,
    ) : AlarmScheduleResult

    /**
     * Alarm scheduling failed.
     */
    data class Failed(
        val reason: AlarmScheduleFailureReason,
        val message: String? = null,
    ) : AlarmScheduleResult
}
