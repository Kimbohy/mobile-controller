package io.github.kimbohy.mobilecontroller.core

import io.github.kimbohy.mobilecontroller.model.TransportMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TransportSwitchTest {

    private val usb = FakeTransport()
    private val wifi = FakeTransport()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private val msg = byteArrayOf(0xB0.toByte(), 12, 64)

    @After
    fun tearDown() {
        scope.cancel()
    }

    private fun switch(mode: TransportMode = TransportMode.USB) = TransportSwitch(scope, usb, wifi, mode)

    @Test
    fun start_starts_only_the_active_transport() {
        switch(TransportMode.USB).start()
        assertEquals(1, usb.startCount)
        assertEquals(0, wifi.startCount)
    }

    @Test
    fun the_state_follows_the_active_transport_only() {
        val sw = switch(TransportMode.USB)
        sw.start()
        usb.setState(ConnectionState.Connected("usb"))
        assertEquals(ConnectionState.Connected("usb"), sw.state.value)
        wifi.setState(ConnectionState.Connected("wifi"))
        assertEquals(ConnectionState.Connected("usb"), sw.state.value)
    }

    @Test
    fun switching_mode_stops_the_old_transport_and_starts_the_new_one() {
        val sw = switch(TransportMode.USB)
        sw.start()
        wifi.setState(ConnectionState.Connected("wifi"))
        sw.setMode(TransportMode.WIFI)
        assertEquals(1, usb.stopCount)
        assertEquals(1, wifi.startCount)
        assertEquals(ConnectionState.Connected("wifi"), sw.state.value)
    }

    @Test
    fun after_switching_the_old_transport_no_longer_drives_the_state() {
        val sw = switch(TransportMode.USB)
        sw.start()
        sw.setMode(TransportMode.WIFI)
        usb.setState(ConnectionState.Connected("usb"))
        assertEquals(ConnectionState.Waiting, sw.state.value)
    }

    @Test
    fun setting_the_same_mode_does_nothing() {
        val sw = switch(TransportMode.USB)
        sw.start()
        sw.setMode(TransportMode.USB)
        assertEquals(1, usb.startCount)
        assertEquals(0, usb.stopCount)
    }

    @Test
    fun changing_mode_before_start_starts_nothing_until_start() {
        val sw = switch(TransportMode.USB)
        sw.setMode(TransportMode.WIFI)
        assertEquals(0, usb.startCount)
        assertEquals(0, wifi.startCount)
        sw.start()
        assertEquals(0, usb.startCount)
        assertEquals(1, wifi.startCount)
    }

    @Test
    fun send_goes_to_the_active_transport_only() {
        val sw = switch(TransportMode.USB)
        sw.start()
        sw.send(msg)
        assertEquals(1, usb.sent.size)
        assertTrue(wifi.sent.isEmpty())
        sw.setMode(TransportMode.WIFI)
        sw.send(msg)
        assertEquals(1, usb.sent.size)
        assertEquals(1, wifi.sent.size)
    }

    @Test
    fun send_reports_the_active_transport_answer() {
        val sw = switch(TransportMode.USB)
        sw.start()
        usb.accepting = false
        assertEquals(false, sw.send(msg))
    }

    @Test
    fun received_messages_come_only_from_the_active_transport() {
        val sw = switch(TransportMode.USB)
        val got = mutableListOf<List<Int>>()
        sw.onMessage = { b -> got += b.map { it.toInt() and 0xFF } }
        sw.start()
        usb.receive(0xB0, 12, 1)
        wifi.receive(0xB0, 12, 2) // le transport inactif n'est pas branché
        sw.setMode(TransportMode.WIFI)
        usb.receive(0xB0, 12, 3)  // l'ancien n'est plus branché
        wifi.receive(0xB0, 12, 4)
        assertEquals(listOf(listOf(0xB0, 12, 1), listOf(0xB0, 12, 4)), got)
    }

    @Test
    fun stop_stops_the_active_transport_and_reports_waiting() {
        val sw = switch(TransportMode.USB)
        sw.start()
        usb.setState(ConnectionState.Connected("usb"))
        sw.stop()
        assertEquals(1, usb.stopCount)
        assertEquals(ConnectionState.Waiting, sw.state.value)
    }

    @Test
    fun rescan_is_delegated_to_the_active_transport() {
        val sw = switch(TransportMode.WIFI)
        sw.start()
        sw.rescan()
        assertEquals(1, wifi.rescanCount)
        assertEquals(0, usb.rescanCount)
    }
}
