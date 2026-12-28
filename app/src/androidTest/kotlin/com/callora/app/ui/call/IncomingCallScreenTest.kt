package com.callora.app.ui.call

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.callora.app.ui.theme.CalloraTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class IncomingCallScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun incomingCallScreen_displaysReminderAndHandlesAnswerSnoozeAndDismiss() {
        var answered = false
        var snoozedMinutes: Int? = null
        var dismissed = false

        composeRule.setContent {
            CalloraTheme(darkTheme = true) {
                IncomingCallScreen(
                    uiState = IncomingCallUiState(
                        reminderId = 1L,
                        title = "Drink Water",
                        description = "Take a short break and drink a glass of water.",
                        scheduledTimeLabel = "8:30 PM · Today",
                    ),
                    onAnswerClick = { answered = true },
                    onSnoozeClick = { minutes -> snoozedMinutes = minutes },
                    onDismissClick = { dismissed = true },
                )
            }
        }

        composeRule.onNodeWithText("CALLORA").assertIsDisplayed()
        composeRule.onNodeWithText("Drink Water").assertIsDisplayed()
        composeRule.onNodeWithText("Take a short break and drink a glass of water.").assertIsDisplayed()
        composeRule.onNodeWithText("5 min").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Snooze").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Answer").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Dismiss").assertIsDisplayed().performClick()

        assertEquals(5, snoozedMinutes)
        assertTrue(answered)
        assertTrue(dismissed)
    }

    @Test
    fun incomingCallScreen_speakingStage_showsStopSpeakingAndMessage() {
        var stopped = false

        composeRule.setContent {
            CalloraTheme(darkTheme = true) {
                IncomingCallScreen(
                    uiState = IncomingCallUiState(
                        reminderId = 2L,
                        title = "Finish Assignment",
                        description = "Complete my assignment before 6 PM.",
                        scheduledTimeLabel = "5:45 PM · Today",
                    ),
                    callStage = IncomingCallStage.Speaking(
                        spokenMessage = "Hey! Just a reminder. You need to complete your assignment before 6 PM.",
                    ),
                    onAnswerClick = {},
                    onSnoozeClick = {},
                    onDismissClick = {},
                    onStopSpeakingClick = { stopped = true },
                )
            }
        }

        composeRule.onNodeWithText("Finish Assignment").assertIsDisplayed()
        composeRule.onNodeWithText("Stop Speaking").assertIsDisplayed().performClick()
        assertTrue(stopped)
    }
}
