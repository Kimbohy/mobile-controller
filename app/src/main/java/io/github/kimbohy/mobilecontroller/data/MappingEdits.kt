package io.github.kimbohy.mobilecontroller.data

/** Toutes les modifications possibles du mapping sur les réglages. Pur : facile à tester. */
object MappingEdits {

    /** Change le CC d'un contrôle. Si c'est celui du profil, la modification est retirée. */
    fun withCc(s: Settings, controlId: String, cc: Int, profileCc: Int): Settings {
        val safe = cc.coerceIn(0, 127)
        return s.copy(
            ccOverrides = if (safe == profileCc) s.ccOverrides - controlId else s.ccOverrides + (controlId to safe),
        )
    }

    /** Force l'inversion des tirettes ; si c'est la valeur du profil, on suit à nouveau le profil. */
    fun withInvert(s: Settings, invert: Boolean, profileInvert: Boolean): Settings =
        s.copy(invertDrawbars = if (invert == profileInvert) null else invert)

    /** Choisit un profil : les modifications faites sur l'ancien n'ont plus de sens, on les efface. */
    fun withProfile(s: Settings, profileId: String): Settings =
        s.copy(mappingProfileId = profileId, ccOverrides = emptyMap(), invertDrawbars = null)

    /** Annule toutes les modifications : retour au profil tel quel. */
    fun reset(s: Settings): Settings = s.copy(ccOverrides = emptyMap(), invertDrawbars = null)

    /** Y a-t-il quelque chose à annuler ? (sert à griser le bouton) */
    fun hasChanges(s: Settings): Boolean = s.ccOverrides.isNotEmpty() || s.invertDrawbars != null
}
