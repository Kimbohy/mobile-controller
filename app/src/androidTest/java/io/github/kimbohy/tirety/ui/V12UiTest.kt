package io.github.kimbohy.tirety.ui

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.platform.app.InstrumentationRegistry
import io.github.kimbohy.tirety.R
import io.github.kimbohy.tirety.core.ConnectionState
import io.github.kimbohy.tirety.data.Settings
import io.github.kimbohy.tirety.midi.UsbHostState
import io.github.kimbohy.tirety.model.BuiltInLayout
import io.github.kimbohy.tirety.model.BuiltInProfiles
import io.github.kimbohy.tirety.model.DEFAULT_PROFILE_ID
import io.github.kimbohy.tirety.model.MappingResolver
import io.github.kimbohy.tirety.model.TransportMode
import io.github.kimbohy.tirety.ui.theme.TiretyTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class V12UiTest {

    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val layout = BuiltInLayout.load(context)
    private val profiles = BuiltInProfiles.load(context)

    // ---------- helpers ----------

    private fun showPerformance(
        connection: ConnectionState,
        transport: TransportMode = TransportMode.USB,
        switchesOnLeft: Boolean = false,
    ) {
        rule.setContent {
            TiretyTheme {
                PerformanceScreen(
                    layout = layout,
                    values = layout.controls.associate { it.id to it.defaultValue() },
                    connection = connection,
                    onValueChange = { _, _ -> },
                    onToggle = {},
                    onOpenSettings = {},
                    switchesOnLeft = switchesOnLeft,
                    transportMode = transport,
                )
            }
        }
    }

    private fun showSettings(
        settings: Settings = Settings(),
        connection: ConnectionState = ConnectionState.Waiting,
        onWifiApply: (String, String) -> Boolean = { _, _ -> true },
        onReceive: (Boolean) -> Unit = {},
        onSmooth: (Boolean) -> Unit = {},
        onMillis: (Int) -> Unit = {},
        onSwitchesLeft: (Boolean) -> Unit = {},
        onTransport: (TransportMode) -> Unit = {},
        permissionDenied: Boolean = false,
    ) {
        rule.setContent {
            TiretyTheme {
                SettingsScreen(
                    settings = settings,
                    connection = connection,
                    usb = UsbHostState(),
                    onChannelChange = {},
                    onRescan = {},
                    onBack = {},
                    onTransportChange = onTransport,
                    onWifiApply = onWifiApply,
                    onReceiveChange = onReceive,
                    onSmoothChange = onSmooth,
                    onTransitionMillisChange = onMillis,
                    onSwitchesOnLeftChange = onSwitchesLeft,
                    wifiPermissionDenied = permissionDenied,
                )
            }
        }
    }

    private fun leftOf(tag: String): Float = rule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot.left

    // ---------- Écran Performance ----------

    @Test
    fun the_indicator_is_only_a_dot_without_the_connected_text() {
        showPerformance(ConnectionState.Connected("Pixel"))
        rule.onNodeWithTag("connection_indicator").assertExists()
        rule.onNodeWithText(context.getString(R.string.status_connected, "Pixel")).assertDoesNotExist()
    }

    @Test
    fun the_usb_help_sentence_is_shown_while_waiting_in_usb_mode() {
        showPerformance(ConnectionState.Waiting, TransportMode.USB)
        rule.onNodeWithText(context.getString(R.string.hint_no_port)).assertExists()
        rule.onNodeWithText(context.getString(R.string.hint_wifi_waiting)).assertDoesNotExist()
    }

    @Test
    fun the_wifi_help_sentence_is_shown_while_waiting_in_wifi_mode() {
        showPerformance(ConnectionState.Waiting, TransportMode.WIFI)
        rule.onNodeWithText(context.getString(R.string.hint_wifi_waiting)).assertExists()
        rule.onNodeWithText(context.getString(R.string.hint_no_port)).assertDoesNotExist()
    }

    @Test
    fun an_error_reason_is_shown_under_the_bar() {
        showPerformance(ConnectionState.Error(io.github.kimbohy.tirety.core.ErrorReason.OPEN_FAILED))
        rule.onNodeWithText(context.getString(R.string.status_error_open)).assertExists()
    }

    @Test
    fun the_switches_are_on_the_right_of_the_drawbars_by_default() {
        showPerformance(ConnectionState.Connected("x"), switchesOnLeft = false)
        assertTrue(leftOf("switch_leslie") > leftOf("fader_db16"))
    }

    @Test
    fun the_switches_move_to_the_left_of_the_drawbars_when_asked() {
        showPerformance(ConnectionState.Connected("x"), switchesOnLeft = true)
        assertTrue(leftOf("switch_leslie") < leftOf("fader_db16"))
        assertTrue("le volume reste à droite", leftOf("fader_volume") > leftOf("fader_db1"))
    }

    // ---------- Réglages ----------

    @Test
    fun rescan_is_muted_when_connected_and_active_otherwise() {
        showSettings(connection = ConnectionState.Connected("x"))
        rule.onNodeWithTag("settings_rescan").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun rescan_is_active_while_waiting() {
        showSettings(connection = ConnectionState.Waiting)
        rule.onNodeWithTag("settings_rescan").performScrollTo().assertIsEnabled()
    }

    @Test
    fun the_wifi_fields_only_exist_in_wifi_mode() {
        showSettings(Settings(transport = TransportMode.USB))
        rule.onNodeWithTag("wifi_host").assertDoesNotExist()
    }

    @Test
    fun the_wifi_fields_are_shown_in_wifi_mode() {
        showSettings(Settings(transport = TransportMode.WIFI))
        rule.onNodeWithTag("wifi_host").assertExists()
        rule.onNodeWithTag("wifi_port").assertExists()
    }

    @Test
    fun choosing_wifi_reports_the_mode() {
        val modes = mutableListOf<TransportMode>()
        showSettings(Settings(transport = TransportMode.USB), onTransport = { modes += it })
        rule.onNodeWithTag("transport_wifi").performScrollTo().performClick()
        rule.runOnIdle { assertEquals(listOf(TransportMode.WIFI), modes) }
    }

    @Test
    fun applying_sends_the_typed_address_and_the_default_port() {
        val calls = mutableListOf<Pair<String, String>>()
        showSettings(Settings(transport = TransportMode.WIFI), onWifiApply = { h, p -> calls += h to p; true })
        rule.onNodeWithTag("wifi_host").performScrollTo().performTextInput("192.168.1.20")
        rule.onNodeWithTag("wifi_apply").performScrollTo().performClick()
        rule.runOnIdle { assertEquals(listOf("192.168.1.20" to "9000"), calls) }
        rule.onNodeWithTag("wifi_invalid").assertDoesNotExist()
    }

    @Test
    fun an_invalid_address_shows_an_error() {
        showSettings(Settings(transport = TransportMode.WIFI), onWifiApply = { _, _ -> false })
        rule.onNodeWithTag("wifi_apply").performScrollTo().performClick()
        rule.onNodeWithTag("wifi_invalid").assertExists()
    }

    @Test
    fun a_denied_permission_shows_its_explanation() {
        showSettings(Settings(transport = TransportMode.USB), permissionDenied = true)
        rule.onNodeWithTag("wifi_permission_denied").performScrollTo().assertExists()
    }

    @Test
    fun the_toggles_report_their_new_state() {
        val receive = mutableListOf<Boolean>()
        val smooth = mutableListOf<Boolean>()
        val left = mutableListOf<Boolean>()
        showSettings(onReceive = { receive += it }, onSmooth = { smooth += it }, onSwitchesLeft = { left += it })
        rule.onNodeWithTag("settings_tab_Midi").performClick()
        rule.onNodeWithTag("toggle_receive").performScrollTo().performClick()
        rule.onNodeWithTag("settings_tab_Performance").performClick()
        rule.onNodeWithTag("toggle_smooth").performScrollTo().performClick()
        rule.onNodeWithTag("toggle_switches_left").performScrollTo().performClick()
        rule.runOnIdle {
            assertEquals(listOf(true), receive)
            assertEquals(listOf(false), smooth)
            assertEquals(listOf(true), left)
        }
    }

    @Test
    fun the_transition_durations_only_appear_when_smooth_is_on() {
        showSettings(Settings(smoothTransition = false))
        rule.onNodeWithTag("settings_tab_Performance").performClick()
        rule.onNodeWithTag("transition_500").assertDoesNotExist()
    }

    @Test
    fun choosing_a_transition_duration_reports_it() {
        val millis = mutableListOf<Int>()
        showSettings(Settings(smoothTransition = true), onMillis = { millis += it })
        rule.onNodeWithTag("settings_tab_Performance").performClick()
        rule.onNodeWithTag("transition_1000").performScrollTo().performClick()
        rule.runOnIdle { assertEquals(listOf(1000), millis) }
    }

    // ---------- Mapping ----------

    private fun showMapping(hasChanges: Boolean, onReset: () -> Unit = {}) {
        rule.setContent {
            TiretyTheme {
                MappingScreen(
                    layout = layout,
                    profiles = profiles.profiles,
                    selectedProfileId = DEFAULT_PROFILE_ID,
                    mapping = MappingResolver.resolve(layout, profiles.byId(DEFAULT_PROFILE_ID), emptyMap(), null),
                    overrides = emptyMap(),
                    onSelectProfile = {},
                    onCcChange = { _, _ -> },
                    onInvertChange = {},
                    onReset = onReset,
                    onBack = {},
                    hasChanges = hasChanges,
                )
            }
        }
    }

    @Test
    fun discard_changes_is_muted_when_there_is_nothing_to_discard() {
        showMapping(hasChanges = false)
        rule.onNodeWithTag("mapping_reset").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun discard_changes_is_active_and_works_when_there_are_changes() {
        var resets = 0
        showMapping(hasChanges = true, onReset = { resets++ })
        rule.onNodeWithTag("mapping_reset").performScrollTo().assertIsEnabled().performClick()
        rule.runOnIdle { assertEquals(1, resets) }
    }
}
