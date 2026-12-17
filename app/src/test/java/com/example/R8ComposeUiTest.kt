package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class R8ComposeUiTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `home dashboard renders, navigates all tabs, and executes voice text command`() {
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("R8 DAILY ASSISTANT").assertIsDisplayed()
        composeTestRule.onNodeWithTag("floating_voice_assistant_button").assertIsDisplayed()

        // Open Voice Command overlay and submit a text command
        composeTestRule.onNodeWithTag("floating_voice_assistant_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("voice_text_input").performTextInput("Set an alarm for 6 AM.")
        composeTestRule.onNodeWithTag("voice_text_submit_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("confirm_voice_action_button").performClick()
        composeTestRule.waitForIdle()

        // Close dialog via close button
        composeTestRule.onNodeWithTag("voice_text_input").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Close voice command dialog").performClick()
        composeTestRule.waitForIdle()

        // Navigate to Routine
        composeTestRule.onNodeWithTag("nav_routine").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("add_routine_fab").assertIsDisplayed()

        // Navigate to Alarm and create an Ultra Pro Selfie alarm
        composeTestRule.onNodeWithTag("nav_alarm").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("add_alarm_fab").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("ultra_pro_alarm_switch").performClick()
        composeTestRule.onNodeWithTag("save_alarm_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("আল্ট্রা প্রো • সেলফি").assertIsDisplayed()

        // Navigate to AI Assistant
        composeTestRule.onNodeWithTag("nav_ai_assistant").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("ai_send_button").assertIsDisplayed()

        // Navigate to Settings
        composeTestRule.onNodeWithTag("nav_settings").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("অ্যাপের ভাষা ও প্রদর্শন").assertIsDisplayed()
    }
}
