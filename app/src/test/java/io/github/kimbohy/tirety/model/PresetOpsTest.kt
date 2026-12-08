package io.github.kimbohy.tirety.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.File

class PresetOpsTest {

    private val layout = LayoutCodec.decode(File("src/main/res/raw/organ_layout.json").readText())
    private val defaults = layout.controls.associate { it.id to it.defaultValue() }

    @Test
    fun capture_contains_one_value_per_control() {
        val preset = PresetOps.capture(layout, defaults, "Gospel")
        assertEquals(defaults.keys - "leslie", preset.values.keys)
        assertEquals("Gospel", preset.name)
    }

    @Test
    fun capture_keeps_the_current_values() {
        val current = defaults + mapOf("db16" to 127, "leslie" to 127)
        val preset = PresetOps.capture(layout, current, "x")
        assertEquals(127, preset.values["db16"])
        assertFalse("leslie" in preset.values)
    }

    @Test
    fun capture_fills_a_missing_control_with_its_default() {
        val preset = PresetOps.capture(layout, emptyMap(), "x")
        assertEquals(100, preset.values["volume"])
    }

    @Test
    fun capture_then_apply_gives_back_the_same_state() {
        val current = defaults + mapOf("db8" to 90, "vibrato" to 127, "volume" to 42)
        val preset = PresetOps.capture(layout, current, "x")
        assertEquals(current - "leslie", PresetOps.recallValues(layout, defaults, preset))
    }

    @Test
    fun a_control_missing_from_the_preset_keeps_its_current_value() {
        val current = defaults + mapOf("db16" to 55, "volume" to 77)
        val preset = Preset(name = "partiel", values = mapOf("db16" to 127))
        val result = PresetOps.recallValues(layout, current, preset)
        assertEquals(127, result["db16"])
        assertEquals(77, result["volume"])
    }

    @Test
    fun an_unknown_control_id_is_ignored() {
        val preset = Preset(name = "futur", values = mapOf("db16" to 10, "reverb" to 99))
        val result = PresetOps.recallValues(layout, defaults, preset)
        assertFalse(result.containsKey("reverb"))
        assertEquals(10, result["db16"])
    }

    @Test
    fun values_are_clamped_to_0_127() {
        val preset = Preset(name = "fou", values = mapOf("db16" to 500, "db8" to -20))
        val result = PresetOps.recallValues(layout, defaults, preset)
        assertEquals(127, result["db16"])
        assertEquals(0, result["db8"])
    }

    @Test
    fun an_old_preset_never_overrides_live_leslie_speed() {
        val legacy = Preset(name = "old", values = mapOf("leslie" to 0, "vibrato" to 127))
        val live = defaults + ("leslie" to 127)
        val frame = PresetOps.recallValues(layout, live, legacy)
        assertFalse("leslie" in frame)
        assertEquals(127, (live + frame)["leslie"])
        assertEquals(127, frame["vibrato"])
    }

    @Test
    fun default_names_are_numbered() {
        assertEquals("Preset 3", PresetOps.defaultName(3))
    }
}