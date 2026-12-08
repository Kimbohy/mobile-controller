package io.github.kimbohy.mobilecontroller.data

import io.github.kimbohy.mobilecontroller.core.WifiTarget
import io.github.kimbohy.mobilecontroller.model.DEFAULT_PROFILE_ID
import io.github.kimbohy.mobilecontroller.model.TransportMode
import kotlinx.serialization.Serializable

/**
 * Réglages de l'utilisateur (settings.json). Format version 2.
 * Les champs ajoutés depuis la 1.1 sont ADDITIFS (valeur par défaut) : pas de montée de version.
 */
@Serializable
data class Settings(
    val version: Int = CURRENT_VERSION,
    val midiChannel: Int = 1,
    /** Passe à true dès que la liaison a fonctionné une fois : l'assistant disparaît pour toujours. */
    val onboardingDone: Boolean = false,
    /** Profil de mapping choisi (voir mapping_profiles.json). */
    val mappingProfileId: String = DEFAULT_PROFILE_ID,
    /** CC modifiés par l'utilisateur : id du contrôle → CC (F12). Prioritaires sur le profil. */
    val ccOverrides: Map<String, Int> = emptyMap(),
    /** null = suivre le profil ; true/false = choix explicite de l'utilisateur. */
    val invertDrawbars: Boolean? = null,

    // ---------- v1.2 ----------
    /** USB par défaut ; le Wi-Fi est optionnel. */
    val transport: TransportMode = TransportMode.USB,
    val wifiHost: String = "",
    val wifiPort: Int = WifiTarget.DEFAULT_PORT,
    /** « Suivre le synthé » : les contrôles suivent les CC reçus. Désactivé par défaut. */
    val receiveMidi: Boolean = false,
    /** Transition douce entre presets. */
    val smoothTransition: Boolean = false,
    val transitionMillis: Int = DEFAULT_TRANSITION_MS,
    /** true : Leslie / Vibrato / Percussion à gauche des tirettes ; false : à droite. */
    val switchesOnLeft: Boolean = false,
) {
    companion object {
        const val CURRENT_VERSION = 2
        const val DEFAULT_TRANSITION_MS = 500

        /** Durées proposées dans les réglages. */
        val TRANSITION_CHOICES_MS = listOf(250, 500, 1000)
    }
}

/** Dernier état des contrôles (state.json) : id du contrôle → valeur d'écran 0..127. */
@Serializable
data class SavedState(
    val version: Int = 1,
    val values: Map<String, Int> = emptyMap(),
)
