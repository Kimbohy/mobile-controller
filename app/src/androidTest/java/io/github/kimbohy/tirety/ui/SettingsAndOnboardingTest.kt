package io.github.kimbohy.tirety.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performClick
import io.github.kimbohy.tirety.core.ConnectionState
import io.github.kimbohy.tirety.data.Settings
import io.github.kimbohy.tirety.midi.UsbHostState
import io.github.kimbohy.tirety.ui.theme.TiretyTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SettingsAndOnboardingTest {

    @get:Rule
    val rule = createComposeRule()

    private fun showSettings(channel: Int, onChannel: (Int) -> Unit = {}, onBack: () -> Unit = {}, onScan: () -> Unit = {}) {
        rule.setContent {
            TiretyTheme {
                SettingsScreen(
                    settings = Settings(midiChannel = channel),
                    connection = ConnectionState.Waiting,
                    usb = UsbHostState(),
                    onChannelChange = onChannel,
                    onRescan = {},
                    onBack = onBack,
                    onScanBridge = onScan,
                )
            }
        }
    }

    @Test
    fun plus_button_asks_for_the_next_channel() {
        val asked = mutableListOf<Int>()
        showSettings(channel = 4, onChannel = { asked += it })
        rule.onNodeWithTag("settings_tab_Midi").performClick()
        rule.onNodeWithTag("channel_plus").performClick()
        rule.runOnIdle { assertEquals(listOf(5), asked) }
    }

    @Test
    fun minus_button_asks_for_the_previous_channel() {
        val asked = mutableListOf<Int>()
        showSettings(channel = 4, onChannel = { asked += it })
        rule.onNodeWithTag("settings_tab_Midi").performClick()
        rule.onNodeWithTag("channel_minus").performClick()
        rule.runOnIdle { assertEquals(listOf(3), asked) }
    }

    @Test
    fun channel_buttons_are_disabled_at_the_limits() {
        showSettings(channel = 1)
        rule.onNodeWithTag("settings_tab_Midi").performClick()
        rule.onNodeWithTag("channel_minus").assertIsNotEnabled()
        rule.onNodeWithTag("channel_plus").assertIsEnabled()
    }

    @Test
    fun channel_16_cannot_go_higher() {
        showSettings(channel = 16)
        rule.onNodeWithTag("settings_tab_Midi").performClick()
        rule.onNodeWithTag("channel_plus").assertIsNotEnabled()
    }

    @Test
    fun back_is_visible_after_scrolling_to_the_author_credit() {
        var back = 0
        showSettings(channel = 1, onBack = { back++ })
        rule.onNodeWithText("Finoana Lovatiana RABARIJAONA", substring = true).performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag("settings_back").assertIsDisplayed().performClick()
        rule.runOnIdle { assertEquals(1, back) }
    }

    @Test
    fun scanner_is_available_in_settings_while_using_usb() {
        var scans = 0
        showSettings(channel = 1, onScan = { scans++ })
        rule.onNodeWithTag("scan_bridge").performScrollTo().performClick()
        rule.runOnIdle { assertEquals(1, scans) }
    }

    @Test
    fun onboarding_shows_three_steps_and_a_skip_button() {
        var skipped = 0
        var scans = 0
        rule.setContent {
            TiretyTheme {
                OnboardingScreen(
                    connection = ConnectionState.Waiting,
                    usb = UsbHostState(),
                    onSkip = { skipped++ },
                    onScanBridge = { scans++ },
                )
            }
        }
        for (n in 1..3) rule.onNodeWithTag("onboarding_step_$n").assertExists()
        rule.onNodeWithTag("scan_bridge").performScrollTo().performClick()
        rule.runOnIdle { assertEquals(1, scans) }
        rule.onNodeWithTag("onboarding_skip").performScrollTo().performClick()
        rule.runOnIdle { assertEquals(1, skipped) }
    }
}