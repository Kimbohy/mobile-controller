package io.github.kimbohy.mobilecontroller.midi

import io.github.kimbohy.mobilecontroller.core.ConnectionState
import io.github.kimbohy.mobilecontroller.core.ErrorReason
import io.github.kimbohy.mobilecontroller.core.MidiTransport
import io.github.kimbohy.mobilecontroller.core.WifiProtocol
import io.github.kimbohy.mobilecontroller.core.WifiTarget
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.SocketTimeoutException
import java.util.concurrent.Executors

/** Un socket connecté filtre l'adresse ET le port du pont. Chaque changement de cible crée une nouvelle session. */
class UdpMidiTransport(
    private val post: (() -> Unit) -> Unit,
    private val pingIntervalMs: Long = 1000,
    private val timeoutMs: Long = 3000,
) : MidiTransport {
    private val connection = MutableStateFlow<ConnectionState>(ConnectionState.Waiting)
    override val state = connection.asStateFlow()
    @Volatile override var onMessage: ((ByteArray) -> Unit)? = null

    private var target: WifiTarget? = null
    private var started = false
    @Volatile private var session: Session? = null

    fun setTarget(value: WifiTarget?) {
        if (target == value) return
        target = value
        restart()
    }

    override fun start() {
        if (started) return
        started = true
        restart()
    }

    override fun stop() {
        started = false
        restart()
    }

    override fun rescan() {
        if (connection.value !is ConnectionState.Connected) restart()
    }

    private fun restart() {
        val previous = session
        session = null
        previous?.close()
        connection.value = ConnectionState.Waiting
        val peer = target ?: return
        if (started) {
            val next = Session(peer)
            session = next
            next.reader.start()
        }
    }

    override fun send(message: ByteArray): Boolean = session?.send(message) ?: false

    private inner class Session(private val peer: WifiTarget) {
        val reader = Thread(::run, "udp-io").apply { isDaemon = true }
        private val writer = Executors.newSingleThreadExecutor { task -> Thread(task, "udp-writer").apply { isDaemon = true } }
        @Volatile private var socket: DatagramSocket? = null
        @Volatile private var ready: DatagramSocket? = null

        fun close() {
            reader.interrupt()
            socket?.close()
            writer.shutdownNow()
        }

        fun send(message: ByteArray): Boolean {
            val link = ready ?: return false
            writer.execute {
                if (ready === link && session === this) {
                    try {
                        link.send(DatagramPacket(message, message.size))
                    } catch (_: IOException) {
                        link.close() // le lecteur rouvrira un socket
                    }
                }
            }
            return true
        }

        private fun publish(state: ConnectionState) = post {
            if (session === this) connection.value = state
        }

        private fun run() {
            try {
                while (session === this) {
                    try {
                        DatagramSocket().use { link ->
                            socket = link
                            if (session !== this) return
                            link.connect(InetSocketAddress(InetAddress.getByName(peer.host), peer.port))
                            link.soTimeout = pingIntervalMs.coerceIn(1, 200).toInt()
                            listen(link)
                        }
                    } catch (_: SecurityException) {
                        publish(ConnectionState.Error(ErrorReason.OPEN_FAILED))
                        return
                    } catch (_: IOException) {
                        publish(ConnectionState.Waiting)
                    } finally {
                        ready = null
                        socket = null
                    }
                    if (session === this) Thread.sleep(pingIntervalMs)
                }
            } catch (_: InterruptedException) {
                // Arrêt du transport ou changement de cible.
            }
        }

        private fun listen(link: DatagramSocket) {
            val buffer = ByteArray(65507) // taille maximale d'un datagramme UDP IPv4
            val packet = DatagramPacket(buffer, buffer.size)
            var nextPing = 0L
            var lastPong = 0L
            while (session === this) {
                val now = System.nanoTime() / 1_000_000
                if (nextPing == 0L || now >= nextPing) {
                    link.send(DatagramPacket(WifiProtocol.PING, WifiProtocol.PING.size))
                    nextPing = now + pingIntervalMs
                }
                if (ready != null && now - lastPong >= timeoutMs) {
                    ready = null
                    publish(ConnectionState.Waiting)
                }
                packet.length = buffer.size
                try {
                    link.receive(packet)
                } catch (_: SocketTimeoutException) {
                    continue
                }
                val data = buffer.copyOf(packet.length)
                if (WifiProtocol.isPong(data)) {
                    lastPong = System.nanoTime() / 1_000_000
                    if (ready == null) {
                        ready = link
                        publish(ConnectionState.Connected("${peer.host}:${peer.port}"))
                    }
                } else if (ready != null && data.isNotEmpty() && !WifiProtocol.isControl(data)) {
                    val receiver = onMessage ?: continue
                    post { if (session === this && ready === link && onMessage === receiver) receiver(data) }
                }
            }
        }
    }
}
