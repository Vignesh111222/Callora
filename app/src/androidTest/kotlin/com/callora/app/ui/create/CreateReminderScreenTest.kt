package com.callora.app.ui.create

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.callora.app.ui.theme.CalloraTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

/** Instrumented UI tests for [CreateReminderScreen]. */
class CreateReminderScreenTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun createReminderScreen_displaysAllRequiredSectionsAndButtons() {
        composeTestRule.setContent {
            CalloraTheme {
                CreateReminderScreen(
                    onBackClick = {},
                    onCancelClick = {},
                    onSaveReminder = {},
                )
            }
        }

        composeTestRule.onNodeWithText("Create Reminder").assertIsDisplayed()
        composeTestRule.onNodeWithText("Reminder Title").assertIsDisplayed()
        composeTestRule.onNodeWithText("Reminder Description").assertIsDisplayed()
        composeTestRule.onNodeWithText("Date").assertIsDisplayed()
        composeTestRule.onNodeWithText("Time").assertIsDisplayed()
        composeTestRule.onNodeWithText("Callora Default").assertIsDisplayed()
        composeTestRule.onNodeWithText("Save Reminder").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Cancel").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun createReminderScreen_emptySubmission_showsValidationErrors() {
        var savedDraft: ReminderDraft? = null

        composeTestRule.setContent {
            CalloraTheme {
                CreateReminderScreen(
                    onBackClick = {},
                    onCancelClick = {},
                    onSaveReminder = { savedDraft = it },
                )
            }
        }

        composeTestRule.onNodeWithText("Save Reminder").performScrollTo().performClick()

        composeTestRule.onNodeWithText("Please enter a reminder title.").assertIsDisplayed()
        composeTestRule.onNodeWithText("Please enter a reminder description.").assertIsDisplayed()
        assertNull(savedDraft)
    }

    @Test
    fun createReminderScreen_validSubmission_trimsAndInvokesCallback() {
        var savedDraft: ReminderDraft? = null

        composeTestRule.setContent {
            CalloraTheme {
                CreateReminderScreen(
                    onBackClick = {},
                    onCancelClick = {},
                    onSaveReminder = { savedDraft = it },
                )
            }
        }

        composeTestRule.onNodeWithText("Reminder Title").performTextInput("  Drink Water  ")
        composeTestRule.onNodeWithText("Reminder Description")
            .performTextInput("  Take a short break and drink a glass of water.  ")
        composeTestRule.onNodeWithText("Save Reminder").performScrollTo().performClick()

        assertEquals("Drink Water", savedDraft?.title)
        assertEquals(
            "Take a short break and drink a glass of water.",
            savedDraft?.description,
        )
    }
}
