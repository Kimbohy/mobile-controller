package io.github.kimbohy.mobilecontroller.core

/**
 * Anti-écho : beaucoup de VST renvoient les CC qu'ils reçoivent. Pendant [windowMs] après une
 * manipulation à la main, on ignore les valeurs reçues pour ce contrôle (sinon la tirette « recule »
 * sous le doigt). Le temps est fourni par l'appelant : testable sans horloge.
 */
class RemoteUpdateGate(private val windowMs: Long = DEFAULT_WINDOW_MS) {
    private val lastLocal = HashMap<String, Long>()

    fun markLocal(controlId: String, nowMs: Long) {
        lastLocal[controlId] = nowMs
    }

    fun accepts(controlId: String, nowMs: Long): Boolean {
        val last = lastLocal[controlId] ?: return true
        return nowMs - last >= windowMs
    }

    companion object {
        const val DEFAULT_WINDOW_MS = 300L
    }
}
