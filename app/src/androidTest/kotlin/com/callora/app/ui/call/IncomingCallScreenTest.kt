package com.callora.app.ui.call

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.callora.app.ui.theme.CalloraTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class IncomingCallScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun incomingCallScreen_displaysReminderAndHandlesAnswerAndSnooze() {
        var answered = false
        var snoozed = false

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
                    onSnoozeClick = { snoozed = true },
                )
            }
        }

        composeRule.onNodeWithText("CALLORA").assertIsDisplayed()
        composeRule.onNodeWithText("Drink Water").assertIsDisplayed()
        composeRule.onNodeWithText("Take a short break and drink a glass of water.").assertIsDisplayed()
        composeRule.onNodeWithText("Answer").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Snooze").assertIsDisplayed().performClick()

        assertTrue(answered)
        assertTrue(snoozed)
    }
}
