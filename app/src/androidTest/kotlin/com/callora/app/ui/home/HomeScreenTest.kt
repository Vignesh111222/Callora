package com.callora.app.ui.home

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.callora.app.ui.theme.CalloraTheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** Instrumented UI tests for [HomeScreen]. */
class HomeScreenTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun setup() {
        composeTestRule.setContent {
            CalloraTheme {
                HomeScreen()
            }
        }
    }

    @Test
    fun homeScreen_displaysAppNameAndWelcomeMessage() {
        composeTestRule.onNodeWithText("Callora").assertIsDisplayed()
        composeTestRule.onNodeWithText("Welcome to Callora").assertIsDisplayed()
    }

    @Test
    fun homeScreen_displaysDashboardSectionsAndEmptyState() {
        composeTestRule.onNodeWithText("Next scheduled call").assertIsDisplayed()
        composeTestRule.onNodeWithText("Upcoming reminders").assertIsDisplayed()
        composeTestRule.onNodeWithText("You're all caught up").assertIsDisplayed()
        composeTestRule.onNodeWithText("Create Reminder").assertIsDisplayed()
    }
}
