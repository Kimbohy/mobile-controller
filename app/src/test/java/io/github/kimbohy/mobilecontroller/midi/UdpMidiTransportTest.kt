package io.github.kimbohy.mobilecontroller.midi

import io.github.kimbohy.mobilecontroller.core.ConnectionState
import io.github.kimbohy.mobilecontroller.core.WifiProtocol
import io.github.kimbohy.mobilecontroller.core.WifiTarget
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketAddress
import java.net.SocketTimeoutException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/** Faux pont : un vrai socket UDP sur la boucle locale qui répond aux pings et enregistre le MIDI reçu. */
private class FakeBridge {
    private val socket = DatagramSocket(0, InetAddress.getByName("127.0.0.1")).apply { soTimeout = 50 }
    val port: Int get() = socket.localPort

    @Volatile var replying = true
    val received = CopyOnWriteArrayList<List<Int>>()

    @Volatile private var phone: SocketAddress? = null
    @Volatile private var running = true

    init {
        Thread {
            val buffer = ByteArray(2048)
            while (running) {
                try {
                    val packet = DatagramPacket(buffer, buffer.size)
                    socket.receive(packet)
                    val data = buffer.copyOf(packet.length)
                    phone = packet.socketAddress
                    if (WifiProtocol.isPing(data)) {
                        if (replying) {
                            socket.send(DatagramPacket(WifiProtocol.PONG, WifiProtocol.PONG.size, packet.socketAddress))
                        }
                    } else {
                        received += data.map { it.toInt() and 0xFF }
                    }
                } catch (e: SocketTimeoutException) {
                    // on boucle
                } catch (e: IOException) {
                    break
                }
            }
        }.apply { isDaemon = true }.start()
    }

    fun sendFromDifferentPort(data: ByteArray) {
        DatagramSocket(0, InetAddress.getByName("127.0.0.1")).use { other ->
            other.send(DatagramPacket(data, data.size, phone ?: error("aucun ping reçu")))
        }
    }

    fun sendToPhone(vararg bytes: Int) {
        val data = ByteArray(bytes.size) { bytes[it].toByte() }
        socket.send(DatagramPacket(data, data.size, phone ?: error("le téléphone ne s'est pas encore manifesté")))
    }

    fun close() {
        running = false
        socket.close()
    }
}

class UdpMidiTransportTest {

    private val bridge = FakeBridge()
    private val transports = mutableListOf<UdpMidiTransport>()

    @After
    fun tearDown() {
        transports.forEach { it.stop() }
        bridge.close()
    }

    private fun awaitTrue(timeoutMs: Long = 3000, condition: () -> Boolean): Boolean {
        val end = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < end) {
            if (condition()) return true
            Thread.sleep(10)
        }
        return condition()
    }

    /** Transport rapide pour les tests : ping toutes les 50 ms, expiration à 400 ms. */
    private fun transport(target: WifiTarget? = WifiTarget("127.0.0.1", bridge.port)) =
        UdpMidiTransport(post = { it() }, pingIntervalMs = 50, timeoutMs = 400)
            .also { it.setTarget(target); transports += it }

    private fun connected(t: UdpMidiTransport) = t.state.value is ConnectionState.Connected

    @Test
    fun it_connects_once_the_bridge_answers() {
        val t = transport()
        t.start()
        assertTrue(awaitTrue { connected(t) })
        val state = t.state.value as ConnectionState.Connected
        assertEquals("127.0.0.1:${bridge.port}", state.deviceName)
    }

    @Test
    fun it_stays_waiting_when_nobody_answers() {
        bridge.replying = false
        val t = transport()
        t.start()
        Thread.sleep(500)
        assertEquals(ConnectionState.Waiting, t.state.value)
    }

    @Test
    fun sending_is_refused_until_the_link_is_up() {
        val t = transport()
        assertFalse(t.send(byteArrayOf(0xB0.toByte(), 12, 64)))
        t.start()
        assertTrue(awaitTrue { connected(t) })
        assertTrue(t.send(byteArrayOf(0xB0.toByte(), 12, 64)))
    }

    @Test
    fun a_sent_message_reaches_the_bridge_byte_for_byte() {
        val t = transport()
        t.start()
        assertTrue(awaitTrue { connected(t) })
        t.send(byteArrayOf(0xB0.toByte(), 12, 64))
        assertTrue(awaitTrue { bridge.received.contains(listOf(0xB0, 12, 64)) })
    }

    @Test
    fun incoming_midi_is_delivered_to_onMessage() {
        val t = transport()
        val got = CopyOnWriteArrayList<List<Int>>()
        t.onMessage = { bytes -> got += bytes.map { it.toInt() and 0xFF } }
        t.start()
        assertTrue(awaitTrue { connected(t) })
        bridge.sendToPhone(0xB0, 12, 99)
        assertTrue(awaitTrue { got.contains(listOf(0xB0, 12, 99)) })
    }

    @Test
    fun the_heartbeat_pong_is_never_delivered_as_midi() {
        val t = transport()
        val got = CopyOnWriteArrayList<List<Int>>()
        t.onMessage = { bytes -> got += bytes.map { it.toInt() and 0xFF } }
        t.start()
        assertTrue(awaitTrue { connected(t) })
        Thread.sleep(300) // plusieurs pongs
        assertTrue("reçu : $got", got.isEmpty())
    }

    @Test
    fun only_midi_from_the_configured_endpoint_is_delivered() {
        val t = transport()
        val got = CopyOnWriteArrayList<Int>()
        t.onMessage = { got.add(it.last().toInt()) }
        t.start()
        assertTrue(awaitTrue { connected(t) })
        bridge.sendFromDifferentPort(byteArrayOf(0xb0.toByte(), 12, 70))
        bridge.sendToPhone(0xf0, 0x7d, 0x4d, 0x43, 3, 0xf7)
        bridge.sendToPhone(0xb0, 12, 72)
        assertTrue(awaitTrue { 72 in got })
        assertEquals(listOf(72), got.toList())
    }

    @Test
    fun callbacks_queued_before_a_restart_cannot_update_the_new_session() {
        val callbacks = LinkedBlockingQueue<() -> Unit>()
        val t = UdpMidiTransport(post = { callbacks.add(it) }, pingIntervalMs = 50)
        transports += t
        t.setTarget(WifiTarget("127.0.0.1", bridge.port))
        val got = mutableListOf<ByteArray>()
        t.onMessage = { got += it }
        t.start()
        callbacks.poll(3, TimeUnit.SECONDS)!!.invoke()
        assertTrue(connected(t))
        bridge.sendToPhone(0xb0, 12, 64)
        val pendingMidi = callbacks.poll(3, TimeUnit.SECONDS)!!
        t.stop()
        t.start()
        pendingMidi()
        assertTrue(got.isEmpty())
    }

    @Test
    fun it_goes_back_to_waiting_when_the_bridge_stops_answering() {
        val t = transport()
        t.start()
        assertTrue(awaitTrue { connected(t) })
        bridge.replying = false
        assertTrue(awaitTrue(timeoutMs = 3000) { t.state.value == ConnectionState.Waiting })
        assertFalse(t.send(byteArrayOf(0xB0.toByte(), 12, 64)))
    }

    @Test
    fun it_reconnects_when_the_bridge_answers_again() {
        val t = transport()
        t.start()
        assertTrue(awaitTrue { connected(t) })
        bridge.replying = false
        assertTrue(awaitTrue { t.state.value == ConnectionState.Waiting })
        bridge.replying = true
        assertTrue(awaitTrue { connected(t) })
    }

    @Test
    fun without_a_configured_target_it_stays_waiting_and_refuses_to_send() {
        val t = transport(target = null)
        t.start()
        Thread.sleep(300)
        assertEquals(ConnectionState.Waiting, t.state.value)
        assertFalse(t.send(byteArrayOf(0xB0.toByte(), 12, 64)))
    }

    @Test
    fun stop_returns_to_waiting_and_refuses_to_send() {
        val t = transport()
        t.start()
        assertTrue(awaitTrue { connected(t) })
        t.stop()
        assertEquals(ConnectionState.Waiting, t.state.value)
        assertFalse(t.send(byteArrayOf(0xB0.toByte(), 12, 64)))
    }

    @Test
    fun the_transport_can_be_restarted_after_a_stop() {
        val t = transport()
        t.start()
        assertTrue(awaitTrue { connected(t) })
        t.stop()
        t.start()
        assertTrue(awaitTrue { connected(t) })
    }

    @Test
    fun a_changed_target_is_picked_up_without_restarting() {
        val t = transport(target = null)
        t.start()
        Thread.sleep(300)
        assertEquals(ConnectionState.Waiting, t.state.value)
        t.setTarget(WifiTarget("127.0.0.1", bridge.port))
        assertTrue(awaitTrue { connected(t) })
    }
}
