package io.github.kimbohy.mobilecontroller.data

import io.github.kimbohy.mobilecontroller.model.LEGACY_PROFILE_ID
import io.github.kimbohy.mobilecontroller.model.TransportMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class SettingsV12Test {

    @get:Rule
    val tmp = TemporaryFolder()

    private val file get() = File(tmp.root, "settings.json")
    private fun store() = JsonFileStore(file, Settings.serializer(), migrate = SettingsMigration::migrate) { Settings() }

    @Test
    fun the_new_defaults_are_the_conservative_ones() {
        val s = Settings()
        assertEquals(TransportMode.USB, s.transport)
        assertFalse(s.receiveMidi)
        assertFalse(s.smoothTransition)
        assertFalse(s.switchesOnLeft)
        assertEquals("", s.wifiHost)
        assertEquals(9000, s.wifiPort)
        assertEquals(500, s.transitionMillis)
    }

    @Test
    fun a_settings_file_from_1_1_loads_without_losing_anything() {
        file.writeText(
            """{ "version": 2, "midiChannel": 3, "onboardingDone": true,
                 "mappingProfileId": "setbfree", "ccOverrides": { "db16": 90 }, "invertDrawbars": false }""",
        )
        val s = store().load()
        assertEquals(3, s.midiChannel)
        assertEquals("setbfree", s.mappingProfileId)
        assertEquals(mapOf("db16" to 90), s.ccOverrides)
        assertEquals(TransportMode.USB, s.transport)
        assertFalse(s.receiveMidi)
        assertEquals(2, s.version)
    }

    @Test
    fun a_settings_file_from_1_0_still_migrates_to_the_legacy_profile_and_gets_the_new_defaults() {
        file.writeText("""{ "version": 1, "midiChannel": 7, "onboardingDone": true }""")
        val s = store().load()
        assertEquals(LEGACY_PROFILE_ID, s.mappingProfileId)
        assertEquals(7, s.midiChannel)
        assertEquals(TransportMode.USB, s.transport)
    }

    @Test
    fun the_new_settings_round_trip() {
        val value = Settings(
            transport = TransportMode.WIFI, wifiHost = "192.168.1.20", wifiPort = 9100,
            receiveMidi = true, smoothTransition = true, transitionMillis = 1000, switchesOnLeft = true,
        )
        val s = store()
        assertTrue(s.save(value))
        assertEquals(value, s.load())
    }

    @Test
    fun the_transport_is_written_in_lowercase() {
        store().save(Settings(transport = TransportMode.WIFI))
        assertTrue(file.readText().contains("\"wifi\""))
    }

    @Test
    fun an_unknown_future_field_is_ignored() {
        file.writeText("""{ "version": 2, "midiChannel": 4, "champFutur": 42 }""")
        assertEquals(4, store().load().midiChannel)
    }

    @Test
    fun the_transition_choices_include_the_default() {
        assertTrue(Settings.DEFAULT_TRANSITION_MS in Settings.TRANSITION_CHOICES_MS)
    }
}
