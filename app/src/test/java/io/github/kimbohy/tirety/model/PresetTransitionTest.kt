package io.github.kimbohy.tirety.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PresetTransitionTest {

    private val layout = LayoutCodec.decode(File("src/main/res/raw/organ_layout.json").readText())
    private val zeros = layout.presetControls.associate { it.id to 0 }
    private val full = layout.presetControls.associate { it.id to 127 }

    @Test
    fun at_t0_the_values_are_the_starting_ones() {
        assertEquals(zeros, PresetTransition.valuesAt(layout, zeros, full, 0f))
    }

    @Test
    fun at_t1_the_values_are_exactly_the_target() {
        assertEquals(full, PresetTransition.valuesAt(layout, zeros, full, 1f))
    }

    @Test
    fun a_drawbar_rises_monotonically() {
        val series = (0..100).map { PresetTransition.valuesAt(layout, zeros, full, it / 100f).getValue("db16") }
        assertEquals(series.sorted(), series)
        assertEquals(0, series.first())
        assertEquals(127, series.last())
    }

    @Test
    fun a_drawbar_falls_monotonically() {
        val series = (0..100).map { PresetTransition.valuesAt(layout, full, zeros, it / 100f).getValue("db16") }
        assertEquals(series.sortedDescending(), series)
    }

    @Test
    fun the_curve_is_gentle_at_both_ends() {
        val early = PresetTransition.valuesAt(layout, zeros, full, 0.1f).getValue("db16")
        val mid = PresetTransition.valuesAt(layout, zeros, full, 0.5f).getValue("db16")
        val late = PresetTransition.valuesAt(layout, zeros, full, 0.9f).getValue("db16")
        assertTrue("début doux : $early", early < 127 * 0.1)
        assertEquals(64, mid)
        assertTrue("fin douce : $late", late > 127 * 0.9)
    }

    @Test
    fun a_switch_flips_at_mid_course() {
        assertEquals(0, PresetTransition.valuesAt(layout, zeros, full, 0.49f).getValue("percussion"))
        assertEquals(127, PresetTransition.valuesAt(layout, zeros, full, 0.5f).getValue("percussion"))
    }

    @Test
    fun the_time_is_clamped() {
        assertEquals(zeros, PresetTransition.valuesAt(layout, zeros, full, -3f))
        assertEquals(full, PresetTransition.valuesAt(layout, zeros, full, 7f))
    }

    @Test
    fun a_control_missing_from_the_target_does_not_move() {
        val partialTarget = mapOf("db16" to 127)
        val start = zeros + mapOf("volume" to 42)
        val result = PresetTransition.valuesAt(layout, start, partialTarget, 1f)
        assertEquals(127, result["db16"])
        assertEquals(42, result["volume"])
    }

    @Test
    fun a_transition_never_writes_leslie_even_if_given_an_old_target() {
        for (t in listOf(0f, .3f, .5f, 1f)) {
            val frame = PresetTransition.valuesAt(layout, zeros, full + ("leslie" to 127), t)
            assertEquals(zeros.keys, frame.keys)
            assertTrue("leslie" !in frame)
        }
    }

    @Test
    fun an_identical_start_and_target_gives_a_constant() {
        val steady = layout.presetControls.associate { it.id to 55 }
        (0..10).forEach { assertEquals(steady, PresetTransition.valuesAt(layout, steady, steady, it / 10f)) }
    }
}
