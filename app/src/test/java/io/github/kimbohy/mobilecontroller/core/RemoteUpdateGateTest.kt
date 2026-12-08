package io.github.kimbohy.mobilecontroller.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteUpdateGateTest {

    @Test
    fun a_control_never_touched_accepts_remote_values() {
        assertTrue(RemoteUpdateGate().accepts("db16", nowMs = 1000))
    }

    @Test
    fun remote_values_are_ignored_right_after_a_local_change() {
        val gate = RemoteUpdateGate(windowMs = 300)
        gate.markLocal("db16", nowMs = 1000)
        assertFalse(gate.accepts("db16", nowMs = 1100))
        assertFalse(gate.accepts("db16", nowMs = 1299))
    }

    @Test
    fun remote_values_are_accepted_again_after_the_window() {
        val gate = RemoteUpdateGate(windowMs = 300)
        gate.markLocal("db16", nowMs = 1000)
        assertTrue(gate.accepts("db16", nowMs = 1300))
    }

    @Test
    fun the_window_is_per_control() {
        val gate = RemoteUpdateGate(windowMs = 300)
        gate.markLocal("db16", nowMs = 1000)
        assertTrue(gate.accepts("db8", nowMs = 1100))
    }

    @Test
    fun a_new_local_change_restarts_the_window() {
        val gate = RemoteUpdateGate(windowMs = 300)
        gate.markLocal("db16", nowMs = 1000)
        gate.markLocal("db16", nowMs = 1250)
        assertFalse(gate.accepts("db16", nowMs = 1400))
        assertTrue(gate.accepts("db16", nowMs = 1550))
    }
}
