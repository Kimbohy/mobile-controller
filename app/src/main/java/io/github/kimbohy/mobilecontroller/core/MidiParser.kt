package io.github.kimbohy.mobilecontroller.core

/** Le numéro de canal va de 1 à 16. */
data class ControlChangeEvent(val channel: Int, val cc: Int, val value: Int)

/** Décode les CC d'un flux MIDI 1.0. Une instance par port conserve le running status entre lectures. */
class MidiParser {
    private var status = 0
    private var controller: Int? = null

    fun feed(bytes: ByteArray): List<ControlChangeEvent> = buildList {
        for (byte in bytes) {
            val value = byte.toInt() and 0xff
            when {
                value >= 0xf8 -> continue // Les messages temps réel peuvent couper un CC en deux.
                value >= 0x80 -> {
                    status = value
                    controller = null
                }
                (status and 0xf0) == 0xb0 -> {
                    val cc = controller
                    if (cc == null) {
                        controller = value
                    } else {
                        add(ControlChangeEvent((status and 0x0f) + 1, cc, value))
                        controller = null
                    }
                }
            }
        }
    }

    companion object {
        /** Un datagramme UDP contient des messages complets et se décode indépendamment du précédent. */
        fun controlChanges(bytes: ByteArray): List<ControlChangeEvent> = MidiParser().feed(bytes)
    }
}
