package io.github.kimbohy.mobilecontroller.core

/** Adresse du pont Wi-Fi saisie par l'utilisateur. */
data class WifiTarget(val host: String, val port: Int) {
    companion object {
        const val DEFAULT_PORT = 9000

        /** @return la cible si l'adresse et le port sont valides, sinon null. */
        fun parse(host: String, port: String): WifiTarget? {
            val h = host.trim()
            val p = port.trim().toIntOrNull() ?: return null
            if (h.isEmpty() || h.length > 253 || h.any { it.isWhitespace() }) return null
            if (p !in 1..65535) return null
            return WifiTarget(h, p)
        }
    }
}
