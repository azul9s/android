package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MainActivityLaunchTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun mainActivity_launchesAndDisplaysGaugesAndFullscreen() {
        composeRule.onNodeWithTag("enter_fullscreen_button").assertIsDisplayed()
        composeRule.onNodeWithTag("cpu_telemetry_card").assertIsDisplayed()
        composeRule.onNodeWithTag("ram_telemetry_card").performScrollTo().assertIsDisplayed()

        // Test switching into Fullscreen cockpit mode
        composeRule.onNodeWithTag("enter_fullscreen_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("fullscreen_cpu_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("fullscreen_ram_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("exit_fullscreen_button").assertIsDisplayed()
    }
}
