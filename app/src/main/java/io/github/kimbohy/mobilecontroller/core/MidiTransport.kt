package io.github.kimbohy.mobilecontroller.core

import kotlinx.coroutines.flow.StateFlow

/**
 * Tuyau par lequel partent (et arrivent) les messages MIDI.
 * Implémentations : USB, Wi-Fi (UDP). Les transports sont redémarrables : start → stop → start.
 */
interface MidiTransport {
    /** État courant de la liaison. */
    val state: StateFlow<ConnectionState>

    /**
     * Appelé pour chaque paquet d'octets MIDI reçu du VST/DAW.
     * Contrat : toujours appelé sur le thread PRINCIPAL.
     */
    var onMessage: ((ByteArray) -> Unit)?

    /** Commence à chercher une liaison et à se (re)connecter tout seul. Thread principal. */
    fun start()

    /** Arrête tout et libère les ressources. Thread principal. start() peut être rappelé ensuite. */
    fun stop()

    /** Redemande une recherche (ex. quand l'app revient au premier plan). */
    fun rescan()

    /**
     * Envoie un message brut. **Ne bloque jamais** (l'écriture réelle se fait ailleurs).
     * @return false si aucune liaison n'est disponible (le message est alors perdu).
     */
    fun send(message: ByteArray): Boolean
}
