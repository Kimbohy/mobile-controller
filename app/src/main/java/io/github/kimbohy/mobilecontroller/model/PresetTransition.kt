package io.github.kimbohy.mobilecontroller.model

import kotlin.math.roundToInt

/** Calcul de la transition douce entre deux états de contrôles. Pur : le temps est un paramètre. */
object PresetTransition {

    /** Courbe adoucie (smoothstep) : départ et arrivée en douceur. */
    fun ease(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return x * x * (3f - 2f * x)
    }

    /**
     * Valeurs à l'instant [t] (0.0 = départ, 1.0 = arrivée).
     * Tirettes et fader : interpolés. Switches : basculent à mi-parcours.
     */
    fun valuesAt(layout: Layout, from: Map<String, Int>, to: Map<String, Int>, t: Float): Map<String, Int> {
        val e = ease(t)
        return layout.controls.associate { spec ->
            val a = from[spec.id] ?: spec.defaultValue()
            val b = to[spec.id] ?: a
            val value = when (spec.type) {
                ControlType.SWITCH -> if (t < 0.5f) a else b
                else -> (a + (b - a) * e).roundToInt()
            }
            spec.id to value.coerceIn(0, 127)
        }
    }
}
