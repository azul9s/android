package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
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
    fun mainActivity_launchesInFramelessNeonFullscreen_andExitsOnlyOnDoubleTap() {
        composeRule.onNodeWithTag("frameless_fullscreen_root").assertIsDisplayed()
        composeRule.onNodeWithTag("fullscreen_digital_clock").assertIsDisplayed()
        composeRule.onNodeWithTag("fullscreen_seven_segment_temp").assertIsDisplayed()
        composeRule.onNodeWithTag("fullscreen_ram_text").assertIsDisplayed()
        composeRule.onNodeWithTag("fullscreen_ram_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("fullscreen_disk_text").assertIsDisplayed()
        composeRule.onNodeWithTag("fullscreen_disk_wave").assertIsDisplayed()

        // Single tap must NOT exit fullscreen
        composeRule.onNodeWithTag("frameless_fullscreen_root").performClick()
        composeRule.onNodeWithTag("frameless_fullscreen_root").assertIsDisplayed()

        // Double tap exits fullscreen to show standard dashboard & navigation
        composeRule.onNodeWithTag("frameless_fullscreen_root").performTouchInput { doubleClick() }
        composeRule.onNodeWithTag("enter_fullscreen_button").assertIsDisplayed()
        composeRule.onNodeWithTag("cpu_telemetry_card").assertIsDisplayed()
    }
}
