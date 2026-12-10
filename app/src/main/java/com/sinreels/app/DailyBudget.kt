package com.sinreels.app

import android.content.Context
import java.time.LocalDate

/**
 * Límite diario: cuánto tiempo de vídeos cortos llevas hoy (entre todas las apps).
 * Se guarda por día ("u:<fecha>" = ms); cambiar la fecha del móvil no da más tiempo:
 * si se detecta un cambio de hora, no queda tiempo hasta que se normalice.
 */
object DailyBudget {
    private fun prefs(ctx: Context) = ctx.createDeviceProtectedStorageContext()
        .getSharedPreferences("sinreels_budget", Context.MODE_PRIVATE)

    private fun key(day: LocalDate = LocalDate.now()) = "u:$day"

    fun usedMs(ctx: Context, day: LocalDate = LocalDate.now()): Long = prefs(ctx).getLong(key(day), 0)

    fun add(ctx: Context, ms: Long) {
        if (ms <= 0) return
        val p = prefs(ctx)
        val k = key()
        p.edit().putLong(k, p.getLong(k, 0) + ms).apply()
        prune(ctx)
    }

    /** Tiempo que queda hoy; 0 si no hay límite configurado o si se ha tocado el reloj. */
    fun remainingMs(ctx: Context): Long {
        val limit = BlockSettings.config(ctx).dailyLimitMin
        if (limit <= 0 || BlockSettings.clockTampered(ctx)) return 0
        return Budget.remainingMs(limit, usedMs(ctx))
    }

    /** Para copias de seguridad. */
    fun all(ctx: Context): Map<String, *> = prefs(ctx).all
    fun restore(ctx: Context, values: Map<String, Long>) =
        prefs(ctx).edit().apply { values.forEach { (k, v) -> if (k.startsWith("u:")) putLong(k, v) } }.apply()

    private var lastPrune = ""
    private fun prune(ctx: Context) {
        val t = LocalDate.now()
        if (lastPrune == t.toString()) return
        lastPrune = t.toString()
        val limit = t.minusDays(60)
        val p = prefs(ctx)
        val old = p.all.keys.filter { k ->
            runCatching { LocalDate.parse(k.removePrefix("u:")).isBefore(limit) }.getOrDefault(false)
        }
        if (old.isNotEmpty()) p.edit().apply { old.forEach { remove(it) } }.apply()
    }
}
