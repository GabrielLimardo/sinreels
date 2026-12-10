package com.sinreels.app

import com.sinreels.app.Detector.IgPlace

/**
 * Excepciones de Instagram (apagadas por defecto, en Ajustes):
 *  - [allowDirect]: un Reel que te mandaron por mensaje se puede ver. SOLO ese: si pasas
 *    a otro Reel (cambia el autor), se bloquea y vuelves al chat.
 *  - [allowFollowedHome]: los Reels abiertos desde el inicio (la casita) se pueden ver si
 *    son de cuentas que sigues (sin botón "Seguir"). Los sugeridos se bloquean.
 * La pestaña Reels se bloquea siempre.
 *
 * Recuerda en qué pantalla estabas antes de abrir el Reel. Lógica pura: se prueba en JVM.
 *
 * Una pantalla "otra" que dura menos de [GRACE_MS] (el instante vacío al abrir o deslizar
 * un Reel) no cambia el origen ni corta el Reel en curso.
 */
class IgReelGate {
    private var place = IgPlace.OTHER
    private var prevPlace = IgPlace.OTHER
    private var placeSince = Long.MIN_VALUE / 2
    private var lastSeen = Long.MIN_VALUE / 2

    private var inReel = false
    private var lastReelSeen = Long.MIN_VALUE / 2
    private var origin = IgPlace.OTHER
    private var firstAuthor: String? = null

    /** Pantalla de Instagram sin Reel. */
    fun onScreen(p: IgPlace, now: Long) {
        lastSeen = now
        if (p != IgPlace.OTHER) {
            place = p
            placeSince = now
            endReel()
            return
        }
        if (place != IgPlace.OTHER) {
            prevPlace = place
            place = IgPlace.OTHER
            placeSince = now
        } else if (now - placeSince > GRACE_MS) {
            // De verdad estás en otra pantalla (Explorar, un perfil…): se acabó el Reel.
            prevPlace = IgPlace.OTHER
            endReel()
        }
    }

    /** Instagram ya no está en pantalla (otra app): se olvida de dónde venías. */
    fun onLeft() {
        place = IgPlace.OTHER
        prevPlace = IgPlace.OTHER
        endReel()
    }

    /** Reel en pantalla: true = se deja ver. */
    fun allows(
        allowDirect: Boolean,
        allowFollowedHome: Boolean,
        inReelsTab: Boolean,
        author: String?,
        notFollowed: Boolean,
        now: Long,
    ): Boolean {
        if (!inReel || now - lastReelSeen > ORIGIN_TTL_MS) {
            inReel = true
            firstAuthor = null
            origin = when {
                now - lastSeen > ORIGIN_TTL_MS -> IgPlace.OTHER
                place != IgPlace.OTHER -> place
                now - placeSince <= GRACE_MS -> prevPlace // el instante vacío al abrir el Reel
                else -> IgPlace.OTHER
            }
        }
        lastReelSeen = now
        if (inReelsTab) return false
        return when (origin) {
            IgPlace.DIRECT -> allowDirect && sameReel(author)
            IgPlace.HOME -> allowFollowedHome && !notFollowed
            IgPlace.OTHER -> false
        }
    }

    /** El autor del primer Reel se fija en cuanto se conoce; otro autor = otro Reel. */
    private fun sameReel(author: String?): Boolean {
        if (author == null) return true
        val first = firstAuthor ?: author.also { firstAuthor = it }
        return first == author
    }

    /** Tras bloquear se vuelve atrás: el Reel siguiente ya no es "el del mensaje". */
    fun onBlocked() {
        inReel = true
        origin = IgPlace.OTHER
    }

    private fun endReel() {
        inReel = false
        firstAuthor = null
    }

    override fun toString() =
        "gate(place=$place prev=$prevPlace inReel=$inReel origin=$origin firstAuthor=$firstAuthor)"

    companion object {
        const val ORIGIN_TTL_MS = 10 * 60_000L
        const val GRACE_MS = 1_500L
    }
}
