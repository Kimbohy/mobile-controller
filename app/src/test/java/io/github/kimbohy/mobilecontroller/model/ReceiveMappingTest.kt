package io.github.kimbohy.mobilecontroller.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ReceiveMappingTest {

    private val layout = LayoutCodec.decode(File("src/main/res/raw/organ_layout.json").readText())
    private val profiles = MappingProfilesCodec.decode(File("src/main/res/raw/mapping_profiles.json").readText())
    private fun spec(id: String) = layout.controls.first { it.id == id }
    private val plain = ControlMapping(cc = 1)

    @Test
    fun a_drawbar_is_inverted_back_when_the_profile_inverts() {
        assertEquals(100, ControlMapper.toUiValue(ControlType.DRAWBAR, 27, plain, invertDrawbars = true))
        assertEquals(100, ControlMapper.toUiValue(ControlType.DRAWBAR, 100, plain, invertDrawbars = false))
    }

    @Test
    fun a_fader_is_never_inverted() {
        assertEquals(27, ControlMapper.toUiValue(ControlType.FADER, 27, plain, invertDrawbars = true))
    }

    @Test
    fun a_switch_takes_the_nearest_state() {
        val perc = ControlMapping(cc = 80, offValue = 0, onValue = 32)
        assertEquals(127, ControlMapper.toUiValue(ControlType.SWITCH, 32, perc, false))
        assertEquals(0, ControlMapper.toUiValue(ControlType.SWITCH, 0, perc, false))
        assertEquals(127, ControlMapper.toUiValue(ControlType.SWITCH, 100, perc, false))
        assertEquals(0, ControlMapper.toUiValue(ControlType.SWITCH, 10, perc, false))
    }

    @Test
    fun a_switch_tie_goes_to_off() {
        val m = ControlMapping(cc = 1, offValue = 0, onValue = 100)
        assertEquals(0, ControlMapper.toUiValue(ControlType.SWITCH, 50, m, false))
    }

    @Test
    fun every_control_of_every_profile_survives_a_send_then_receive_round_trip() {
        profiles.profiles.forEach { profile ->
            val r = MappingResolver.resolve(layout, profile, emptyMap(), null)
            layout.controls.forEach { spec ->
                val samples = if (spec.type == ControlType.SWITCH) listOf(0, 127) else (0..127).toList()
                samples.forEach { ui ->
                    val onTheWire = r.ccValue(spec, ui)
                    assertEquals("${profile.id}/${spec.id}/$ui", ui, r.uiValue(spec, onTheWire))
                }
            }
        }
    }

    @Test
    fun controlIdsForCc_finds_the_matching_control() {
        val r = MappingResolver.resolve(layout, profiles.byId("hammond-b3x"), emptyMap(), null)
        assertEquals(listOf("db16"), r.controlIdsForCc(12))
        assertEquals(listOf("leslie"), r.controlIdsForCc(1))
        assertTrue(r.controlIdsForCc(99).isEmpty())
    }

    @Test
    fun a_cc_override_changes_which_control_answers() {
        val r = MappingResolver.resolve(layout, profiles.byId("hammond-b3x"), mapOf("db16" to 90), null)
        assertEquals(listOf("db16"), r.controlIdsForCc(90))
        assertTrue(r.controlIdsForCc(12).isEmpty())
    }

    @Test
    fun setbfree_reception_end_to_end() {
        val r = MappingResolver.resolve(layout, profiles.byId("setbfree"), emptyMap(), null)
        assertEquals(127, r.uiValue(spec("db16"), 0))   // 0 = le plus fort chez setBfree = tirette en haut
        assertEquals(0, r.uiValue(spec("db16"), 127))
    }
}
