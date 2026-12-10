package com.sinreels.app

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Process
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/**
 * Tiempo que pasas en Instagram, YouTube y TikTok (dato de Android, "Acceso a uso"; el mismo
 * que usa Bienestar digital). Todo se queda en el teléfono.
 *
 * Android solo guarda el detalle unos días, así que cada 15 min se anota el total de hoy y
 * de ayer ("t:<fecha>:<CATEGORÍA>" = ms, en las estadísticas).
 */
object UsageTime {
    /** Apps cuyo tiempo se mide (la app entera, no solo los vídeos cortos). */
    val TRACKED: Map<Category, Set<String>> = mapOf(
        Category.INSTAGRAM to setOf(Detector.INSTAGRAM, "com.instagram.lite"),
        Category.YOUTUBE to Detector.YOUTUBE_PACKAGES,
        Category.TIKTOK to Detector.TIKTOK_PACKAGES,
    )

    fun hasPermission(ctx: Context): Boolean {
        val ops = ctx.getSystemService(AppOpsManager::class.java)
        return ops.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName,
        ) == AppOpsManager.MODE_ALLOWED
    }

    /** Calcula el tiempo de un día con los eventos de Android (null sin permiso). */
    private fun computeDay(ctx: Context, day: LocalDate): Map<Category, Long>? {
        if (!hasPermission(ctx)) return null
        val zone = ZoneId.systemDefault()
        val start = day.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = minOf(day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(), System.currentTimeMillis())
        if (end <= start) return emptyMap()
        val usm = ctx.getSystemService(UsageStatsManager::class.java)
        val list = ArrayList<UsageMath.Ev>()
        val ev = UsageEvents.Event()
        // Se empieza un poco antes para saber si la app ya estaba abierta a medianoche.
        val it = usm.queryEvents(start - 3 * 3600_000L, end)
        val wanted = TRACKED.values.flatten().toSet()
        while (it.hasNextEvent()) {
            it.getNextEvent(ev)
            if (ev.packageName !in wanted) continue
            when (ev.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> list += UsageMath.Ev(ev.packageName, true, ev.timeStamp)
                UsageEvents.Event.ACTIVITY_PAUSED, UsageEvents.Event.ACTIVITY_STOPPED ->
                    list += UsageMath.Ev(ev.packageName, false, ev.timeStamp)
            }
        }
        val perPkg = UsageMath.foregroundMs(list, start, end)
        return TRACKED.mapValues { (_, pkgs) -> pkgs.sumOf { perPkg[it] ?: 0L } }
    }

    /** Anota el tiempo de los últimos 7 días (vigilante cada 15 min y pantalla de estadísticas). */
    fun snapshot(ctx: Context) {
        val today = LocalDate.now()
        // Hoy y ayer siempre (aún cambian); los 5 días anteriores, si faltan, antes de que
        // Android borre su detalle.
        for (back in 6L downTo 0L) {
            val d = today.minusDays(back)
            if (back >= 2 && UsageTime.TRACKED.keys.all { Stats.usageOn(ctx, d, it) != null }) continue
            val m = computeDay(ctx, d) ?: return
            Stats.recordUsage(ctx, d, m)
        }
    }

    /** Tiempo de un día: lo anotado o, si no hay, lo que aún sepa Android. */
    fun dayMs(ctx: Context, day: LocalDate, cat: Category): Long =
        Stats.usageOn(ctx, day, cat) ?: run {
            if (day.isBefore(LocalDate.now().minusDays(7))) 0L
            else computeDay(ctx, day)?.get(cat) ?: 0L
        }

    /**
     * ¿Hay datos de todos los días de esa semana? Android solo guarda el detalle ~7 días: si
     * un día es más antiguo y SinReels no lo anotó, la semana está incompleta y comparar con
     * ella daría porcentajes falsos.
     */
    fun weekComplete(ctx: Context, monday: LocalDate, cat: Category): Boolean {
        val oldestAvailable = LocalDate.now().minusDays(6)
        return (0L..6L).map { monday.plusDays(it) }.all { d ->
            !d.isBefore(oldestAvailable) || Stats.usageOn(ctx, d, cat) != null
        }
    }

    fun weekStart(day: LocalDate): LocalDate = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    /** Total de una semana (lunes a domingo, o hasta [until]) para una app. */
    fun weekMs(ctx: Context, monday: LocalDate, cat: Category, until: LocalDate = monday.plusDays(6)): Long =
        (0L..6L).map { monday.plusDays(it) }.filter { !it.isAfter(until) }.sumOf { dayMs(ctx, it, cat) }
}

/** Cálculos puros del tiempo de uso (tests en JVM). */
object UsageMath {
    data class Ev(val pkg: String, val resumed: Boolean, val time: Long)

    /**
     * Tiempo en primer plano por app dentro de [start, end). Si una app ya estaba abierta
     * al empezar el intervalo cuenta desde [start]; si sigue abierta, hasta [end].
     */
    fun foregroundMs(events: List<Ev>, start: Long, end: Long): Map<String, Long> {
        val open = HashMap<String, Long>()
        val total = HashMap<String, Long>()
        for (e in events.sortedBy { it.time }) {
            if (e.resumed) {
                if (e.pkg !in open) open[e.pkg] = e.time
            } else {
                val from = open.remove(e.pkg) ?: continue
                add(total, e.pkg, from, e.time, start, end)
            }
        }
        open.forEach { (pkg, from) -> add(total, pkg, from, end, start, end) }
        return total
    }

    private fun add(total: HashMap<String, Long>, pkg: String, from: Long, to: Long, start: Long, end: Long) {
        val a = maxOf(from, start)
        val b = minOf(to, end)
        if (b > a) total[pkg] = (total[pkg] ?: 0L) + (b - a)
    }

    /** Variación en % respecto a la semana anterior (null si no hay datos de la anterior). */
    fun changePercent(thisWeek: Long, lastWeek: Long): Int? =
        if (lastWeek <= 0) null else Math.round((thisWeek - lastWeek) * 100.0 / lastWeek).toInt()

    fun label(ms: Long): String {
        val min = ms / 60_000
        return when {
            min < 1 -> "0 min"
            min < 60 -> "$min min"
            else -> "${min / 60} h ${"%02d".format(min % 60)} min"
        }
    }

    /** "📉 25 % menos que la semana anterior (4 h 26 min)" o similar. */
    enum class Trend { NO_DATA, LESS, MORE, SAME }

    /** Tendencia frente a la semana anterior (pura): menos/más a partir de un 3 %. */
    fun trend(thisWeek: Long, lastWeek: Long): Trend {
        val pct = changePercent(thisWeek, lastWeek) ?: return Trend.NO_DATA
        return when {
            pct <= -3 -> Trend.LESS
            pct >= 3 -> Trend.MORE
            else -> Trend.SAME
        }
    }

    /** "📉 25 % menos que la semana anterior (4 h 26 min)" o similar, en el idioma del móvil. */
    fun comparison(ctx: android.content.Context, thisWeek: Long, lastWeek: Long): String {
        val pct = changePercent(thisWeek, lastWeek) ?: 0
        return when (trend(thisWeek, lastWeek)) {
            Trend.NO_DATA -> ctx.getString(R.string.cmp_no_data)
            Trend.LESS -> ctx.getString(R.string.cmp_less, -pct, label(lastWeek))
            Trend.MORE -> ctx.getString(R.string.cmp_more, pct, label(lastWeek))
            Trend.SAME -> ctx.getString(R.string.cmp_same, label(lastWeek))
        }
    }
}
