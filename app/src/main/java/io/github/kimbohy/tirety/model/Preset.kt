package io.github.kimbohy.tirety.model

import kotlinx.serialization.Serializable

/** Un preset : les valeurs d'écran (0..127) des contrôles inclus dans les presets, par identifiant. */
@Serializable
data class Preset(
    val version: Int = CURRENT_VERSION,
    val name: String,
    val values: Map<String, Int>,
) {
    companion object {
        const val CURRENT_VERSION = 1
    }
}

object PresetOps {

    fun defaultName(slot: Int): String = "Preset $slot"

    /** Photographie l'état courant : une valeur pour chaque contrôle mémorisable. */
    fun capture(layout: Layout, values: Map<String, Int>, name: String): Preset =
        Preset(
            name = name,
            values = layout.presetControls.associate { spec ->
                spec.id to (values[spec.id] ?: spec.defaultValue()).coerceIn(0, 127)
            },
        )

    /** Valeurs à superposer à l’état de jeu, y compris pour les anciens presets. Absent → valeur actuelle ; inconnu → ignoré ; borné à 0..127. */
    fun recallValues(layout: Layout, current: Map<String, Int>, preset: Preset): Map<String, Int> =
        layout.presetControls.associate { spec ->
            val value = preset.values[spec.id] ?: current[spec.id] ?: spec.defaultValue()
            spec.id to value.coerceIn(0, 127)
        }
}