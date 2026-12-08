package io.github.kimbohy.mobilecontroller.core

/**
 * Android 17 (API 37) bloque le réseau local par défaut pour les apps qui visent l'API 37 ou plus :
 * la permission doit alors être demandée à l'exécution. En dessous, INTERNET suffit.
 */
object LocalNetworkPermission {
    /** Écrit en toutes lettres : la constante n'existe pas dans les SDK plus anciens. */
    const val NAME = "android.permission.ACCESS_LOCAL_NETWORK"
    private const val FIRST_ENFORCED_API = 37

    fun mustBeRequested(sdkInt: Int, targetSdk: Int): Boolean =
        sdkInt >= FIRST_ENFORCED_API && targetSdk >= FIRST_ENFORCED_API
}
