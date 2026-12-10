package com.sinreels.app

import android.content.Context
import java.time.LocalDate

/**
 * Estadísticas locales (nada sale del teléfono): bloqueos por día y app, días en que se
 * abrió cada app (para el aviso de "salud" de la detección) y días con pausa (racha).
 * Claves: "b:<fecha>:<CATEGORÍA>" = bloqueos, "s:<fecha>:<CATEGORÍA>" = app usada,
 * "p:<fecha>" = hubo pausa, "t:<fecha>:<CATEGORÍA>" = ms en esa app (ver [UsageTime]),
 * "w:<lunes>" = resumen semanal enviado. Se guardan 60 días.
 */
object Stats {
    private const val KEEP_DAYS = 60L

    private fun prefs(ctx: Context) =
        ctx.createDeviceProtectedStorageContext().getSharedPreferences("sinreels_stats", Context.MODE_PRIVATE)

    private fun today() = LocalDate.now()

    fun recordBlock(ctx: Context, hit: Detector.Hit) {
        val p = prefs(ctx)
        val key = "b:${today()}:${hit.category?.name ?: "PROTECTION"}"
        p.edit().putInt(key, p.getInt(key, 0) + 1).apply()
        prune(ctx)
    }

    // Se anota una vez al día por app, en memoria primero: casi sin coste.
    private val seenToday = HashSet<String>()
    fun recordSeen(ctx: Context, cat: Category) {
        val key = "s:${today()}:${cat.name}"
        if (!seenToday.add(key)) return
        prefs(ctx).edit().putBoolean(key, true).apply()
    }

    fun recordPause(ctx: Context) {
        prefs(ctx).edit().putBoolean("p:${today()}", true).apply()
    }

    fun recordUsage(ctx: Context, day: LocalDate, perCategory: Map<Category, Long>) {
        prefs(ctx).edit().apply {
            perCategory.forEach { (cat, ms) -> putLong("t:$day:${cat.name}", ms) }
        }.apply()
        prune(ctx)
    }

    fun usageOn(ctx: Context, day: LocalDate, cat: Category): Long? {
        val p = prefs(ctx)
        val k = "t:$day:${cat.name}"
        return if (p.contains(k)) p.getLong(k, 0) else null
    }

    fun weeklySent(ctx: Context, monday: LocalDate) = prefs(ctx).getBoolean("w:$monday", false)
    fun markWeeklySent(ctx: Context, monday: LocalDate) =
        prefs(ctx).edit().putBoolean("w:$monday", true).apply()

    /** Para copias de seguridad. */
    fun all(ctx: Context): Map<String, *> = prefs(ctx).all
    fun restore(ctx: Context, values: Map<String, Any?>) {
        prefs(ctx).edit().apply {
            values.forEach { (k, v) ->
                when (v) {
                    is Boolean -> putBoolean(k, v)
                    is Int -> putInt(k, v)
                    is Long -> putLong(k, v)
                    is String -> putString(k, v)
                }
            }
        }.apply()
    }

    fun blocksOn(ctx: Context, day: LocalDate, cat: Category? = null): Int {
        val p = prefs(ctx)
        val prefix = "b:$day:"
        return p.all.entries.sumOf { (k, v) ->
            if (k.startsWith(prefix) && (cat == null || k == prefix + cat.name)) (v as? Int ?: 0) else 0
        }
    }

    fun blocksToday(ctx: Context) = blocksOn(ctx, today())

    fun installDay(ctx: Context): LocalDate {
        val p = prefs(ctx)
        val s = p.getString("since", null)
        if (s != null) return LocalDate.parse(s)
        p.edit().putString("since", today().toString()).apply()
        return today()
    }

    fun pauseDays(ctx: Context): Set<LocalDate> =
        prefs(ctx).all.keys.filter { it.startsWith("p:") }
            .mapNotNull { runCatching { LocalDate.parse(it.removePrefix("p:")) }.getOrNull() }.toSet()

    fun streak(ctx: Context) = StatsMath.streak(today(), pauseDays(ctx), installDay(ctx))

    /**
     * Aviso de salud: usas Instagram/YouTube a menudo pero hace 14 días que no se bloquea
     * nada ahí. Puede que una actualización haya cambiado la pantalla.
     */
    fun healthWarnings(ctx: Context): List<Category> {
        val p = prefs(ctx).all
        val t = today()
        // Solo las apps que el usuario eligió bloquear: si tiene YouTube apagado, no es un fallo.
        val chosen = BlockSettings.config(ctx).categories
        return listOf(Category.INSTAGRAM, Category.YOUTUBE).filter { it in chosen }.filter { cat ->
            val seen = (0L until 7L).count { p["s:${t.minusDays(it)}:${cat.name}"] == true }
            val blocked = (0L until 14L).any { (p["b:${t.minusDays(it)}:${cat.name}"] as? Int ?: 0) > 0 }
            StatsMath.suspicious(seenDaysLastWeek = seen, blockedLast2Weeks = blocked,
                daysInstalled = java.time.temporal.ChronoUnit.DAYS.between(installDay(ctx), t))
        }
    }

    private var lastPrune = ""
    private fun prune(ctx: Context) {
        val t = today().toString()
        if (lastPrune == t) return
        lastPrune = t
        val limit = today().minusDays(KEEP_DAYS)
        val p = prefs(ctx)
        val old = p.all.keys.filter { k ->
            val d = k.split(":").getOrNull(1) ?: return@filter false
            (k.startsWith("b:") || k.startsWith("s:") || k.startsWith("p:") ||
                k.startsWith("t:") || k.startsWith("w:")) &&
                runCatching { LocalDate.parse(d).isBefore(limit) }.getOrDefault(false)
        }
        if (old.isNotEmpty()) p.edit().apply { old.forEach { remove(it) } }.apply()
    }
}

/** Cálculos puros de estadísticas (tests en JVM). */
object StatsMath {
    /** Días seguidos sin pedir pausa, contando hoy, desde que se instaló. */
    fun streak(today: LocalDate, pauseDays: Set<LocalDate>, since: LocalDate): Int {
        var n = 0
        var d = today
        while (!d.isBefore(since) && d !in pauseDays) { n++; d = d.minusDays(1) }
        return n
    }

    fun suspicious(seenDaysLastWeek: Int, blockedLast2Weeks: Boolean, daysInstalled: Long) =
        daysInstalled >= 14 && seenDaysLastWeek >= 4 && !blockedLast2Weeks
}
