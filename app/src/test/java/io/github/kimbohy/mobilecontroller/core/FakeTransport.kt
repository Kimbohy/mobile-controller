package io.github.kimbohy.mobilecontroller.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Faux transport : enregistre ce qu'on lui envoie et permet de simuler réception et états. */
class FakeTransport(var accepting: Boolean = true) : MidiTransport {
    /** Chaque message envoyé, en liste d'entiers 0..255 (ex. [0xB0, 20, 64]). */
    val sent = mutableListOf<List<Int>>()
    var startCount = 0
    var stopCount = 0
    var rescanCount = 0

    private val _state = MutableStateFlow<ConnectionState>(ConnectionState.Waiting)
    override val state: StateFlow<ConnectionState> = _state

    override var onMessage: ((ByteArray) -> Unit)? = null

    /** Simule un changement d'état de la liaison. */
    fun setState(newState: ConnectionState) {
        _state.value = newState
    }

    /** Simule un message reçu du VST. */
    fun receive(vararg bytes: Int) {
        onMessage?.invoke(ByteArray(bytes.size) { bytes[it].toByte() })
    }

    override fun start() { startCount++ }
    override fun stop() { stopCount++ }
    override fun rescan() { rescanCount++ }

    override fun send(message: ByteArray): Boolean {
        if (!accepting) return false
        sent += message.map { it.toInt() and 0xFF }
        return true
    }
}
