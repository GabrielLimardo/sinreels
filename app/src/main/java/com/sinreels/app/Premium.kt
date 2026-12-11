package com.sinreels.app

import android.content.Context

/**
 * SinReels Plus = solo extras (perfiles, dominios y apps propios, estadísticas largas, copia
 * programada, personalización). Todo lo de la v2.4 sigue gratis, siempre.
 *  - full (GitHub / compilada por uno mismo): todo incluido; se apoya con donaciones.
 *  - play: se activa desde la Play Console, sin actualizar la app ni servidor propio:
 *    mientras el producto "plus" no esté activo, Plus es gratis para todos. Al activarlo,
 *    quien ya lo usaba gratis tiene 30 días de gracia y después debe comprarlo.
 */
object PremiumRules {
    const val GRACE_MS = 30L * 24 * 60 * 60 * 1000

    /**
     * [active]: el producto está activo en Play (null = aún no se sabe).
     * [usedFree]: se vio alguna vez el producto inactivo, o sea, usó Plus cuando era gratis.
     * [activeSince]: cuándo se vio activo por primera vez (inicio de la gracia).
     * [maxSeen]: hora más alta vista (si alguien atrasa el reloj, no gana gracia).
     */
    data class State(
        val active: Boolean? = null,
        val owned: Boolean = false,
        val usedFree: Boolean = false,
        val activeSince: Long = 0L,
        val maxSeen: Long = 0L,
    )

    /** Nueva respuesta de Play. null en [productActive] u [ownedNow] = no se pudo saber. */
    fun update(old: State, productActive: Boolean?, ownedNow: Boolean?, now: Long): State {
        val t = maxOf(now, old.maxSeen)
        val active = productActive ?: old.active
        val since = when (active) {
            true -> if (old.activeSince == 0L) t else old.activeSince
            false -> 0L
            null -> old.activeSince
        }
        return State(active, ownedNow ?: old.owned, old.usedFree || productActive == false, since, t)
    }

    fun graceLeftMs(s: State, now: Long): Long {
        if (s.active != true || s.owned || !s.usedFree) return 0L
        return maxOf(0L, s.activeSince + GRACE_MS - maxOf(now, s.maxSeen))
    }

    /** Nunca bloquea por no saber: si Play no respondió nunca, Plus está incluido. */
    fun unlocked(premiumFree: Boolean, s: State, now: Long): Boolean =
        premiumFree || s.owned || s.active != true || graceLeftMs(s, now) > 0
}

object Premium {
    private const val PREFS = "sinreels_premium"

    private fun prefs(ctx: Context) = ctx.createDeviceProtectedStorageContext()
        .getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun state(ctx: Context): PremiumRules.State {
        val p = prefs(ctx)
        return PremiumRules.State(
            active = when (p.getInt("active", -1)) { 1 -> true; 0 -> false; else -> null },
            owned = p.getBoolean("owned", false),
            usedFree = p.getBoolean("used_free", false),
            activeSince = p.getLong("active_since", 0L),
            maxSeen = p.getLong("max_seen", 0L),
        )
    }

    fun isUnlocked(ctx: Context): Boolean =
        PremiumRules.unlocked(BuildConfig.PREMIUM_FREE, state(ctx), System.currentTimeMillis())

    /** Días de gracia que quedan (0 si no aplica). */
    fun graceDaysLeft(ctx: Context): Int {
        val ms = PremiumRules.graceLeftMs(state(ctx), System.currentTimeMillis())
        return if (ms <= 0) 0 else ((ms + 86_399_999L) / 86_400_000L).toInt()
    }

    /** Lo llama la tienda (solo en la versión play) con lo que respondió Google Play. */
    fun onStore(ctx: Context, productActive: Boolean?, owned: Boolean?) {
        val s = PremiumRules.update(state(ctx), productActive, owned, System.currentTimeMillis())
        prefs(ctx).edit()
            .putInt("active", when (s.active) { true -> 1; false -> 0; null -> -1 })
            .putBoolean("owned", s.owned)
            .putBoolean("used_free", s.usedFree)
            .putLong("active_since", s.activeSince)
            .putLong("max_seen", s.maxSeen)
            .apply()
    }
}
