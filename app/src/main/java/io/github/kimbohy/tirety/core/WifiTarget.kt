package io.github.kimbohy.tirety.core

/** Destination du pont Wi-Fi, saisie ou lue dans un QR code. */
data class WifiTarget(val host: String, val port: Int) {
    companion object {
        const val DEFAULT_PORT = 9000

        private val pairingUri = Regex("""tirety://bridge/v1/([0-9]{1,3}(?:\.[0-9]{1,3}){3})/([1-9][0-9]{0,4})""")

        fun fromPairingCode(code: String): WifiTarget? {
            val (host, port) = pairingUri.matchEntire(code)?.destructured ?: return null
            val octets = host.split('.')
            if (octets.any { it.toInt() > 255 || it != it.toInt().toString() }) return null
            val first = octets.first().toInt()
            if (first !in 1..223 || first == 127) return null
            return parse(host, port)
        }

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
