package io.github.kimbohy.mobilecontroller.core

import io.github.kimbohy.mobilecontroller.model.TransportMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Un transport qui en cache deux (USB et Wi-Fi) et délègue à celui qui est actif. */
class TransportSwitch(
    private val scope: CoroutineScope,
    private val usb: MidiTransport,
    private val wifi: MidiTransport,
    initial: TransportMode,
) : MidiTransport {

    var mode: TransportMode = initial
        private set

    private var active: MidiTransport = pick(initial)
    private var started = false
    private var forwardJob: Job? = null

    private val _state = MutableStateFlow<ConnectionState>(ConnectionState.Waiting)
    override val state: StateFlow<ConnectionState> = _state.asStateFlow()

    /** Seul le transport actif est branché sur ce rappel. */
    override var onMessage: ((ByteArray) -> Unit)? = null
        set(value) {
            field = value
            if (started) active.onMessage = value
        }

    private fun pick(m: TransportMode): MidiTransport = if (m == TransportMode.WIFI) wifi else usb

    fun setMode(newMode: TransportMode) {
        if (newMode == mode) return
        val old = active
        mode = newMode
        active = pick(newMode)
        if (started) {
            forwardJob?.cancel()
            old.onMessage = null
            old.stop()
            active.onMessage = onMessage
            active.start()
            forwardState()
        }
    }

    override fun start() {
        if (started) return
        started = true
        active.onMessage = onMessage
        active.start()
        forwardState()
    }

    override fun stop() {
        if (!started) return
        started = false
        forwardJob?.cancel()
        active.onMessage = null
        active.stop()
        _state.value = ConnectionState.Waiting
    }

    override fun rescan() {
        if (started) active.rescan()
    }

    override fun send(message: ByteArray): Boolean = started && active.send(message)

    /** Recopie l'état du transport actif dans le nôtre. */
    private fun forwardState() {
        val source = active
        forwardJob = scope.launch { source.state.collect { _state.value = it } }
    }
}
