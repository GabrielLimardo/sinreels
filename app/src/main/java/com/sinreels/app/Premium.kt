package com.sinreels.app

import android.content.Context

/**
 * Premium = solo extras (perfiles, dominios y apps propios, estadísticas largas, copia
 * programada, personalización). Todo lo de la v2.4 sigue gratis, siempre.
 *  - full (GitHub / compilada por uno mismo): todo desbloqueado; se apoya con donaciones.
 *  - play: compra única con Play Billing (pendiente). Sin backend ni cuentas: la compra se
 *    consulta a Play y se guarda aquí para funcionar sin conexión.
 */
object Premium {
    private const val PREFS = "sinreels_premium"
    private const val K_OWNED = "owned"

    private fun prefs(ctx: Context) = ctx.createDeviceProtectedStorageContext()
        .getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isUnlocked(ctx: Context): Boolean = BuildConfig.PREMIUM_FREE || prefs(ctx).getBoolean(K_OWNED, false)

    /** Lo llamará la integración de Play Billing tras consultar las compras. */
    fun setOwned(ctx: Context, owned: Boolean) {
        prefs(ctx).edit().putBoolean(K_OWNED, owned).apply()
    }
}
