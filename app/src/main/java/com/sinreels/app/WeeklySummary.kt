package com.sinreels.app

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Resumen semanal: el domingo a partir de las 19:00 (o el lunes, si el móvil estaba apagado)
 * te dice cuánto tiempo pasaste en Instagram (y YouTube/TikTok si los usas) y si mejoraste
 * respecto a la semana anterior. Lo comprueba el vigilante cada 15 min.
 */
object WeeklySummary {

    /** Semana a resumir ahora, o null si todavía no toca (lógica pura). */
    fun weekToSummarize(now: LocalDateTime): LocalDate {
        val monday = UsageTime.weekStart(now.toLocalDate())
        val sundayEvening = now.dayOfWeek == DayOfWeek.SUNDAY && now.hour >= 19
        return if (sundayEvening) monday else monday.minusWeeks(1)
    }

    data class Line(val cat: Category, val thisWeek: Long, val lastWeek: Long)

    fun lines(ctx: android.content.Context, monday: LocalDate): List<Line> =
        UsageTime.TRACKED.keys.map { cat ->
            val prev = monday.minusWeeks(1)
            // Semana anterior incompleta = 0: "sin datos para comparar" en vez de un % falso.
            val last = if (UsageTime.weekComplete(ctx, prev, cat)) UsageTime.weekMs(ctx, prev, cat) else 0L
            Line(cat, UsageTime.weekMs(ctx, monday, cat), last)
        }

    /** Líneas de las demás apps (puro): solo las que usaste, p. ej. "YouTube: 1 h 00 min (+20 %)". */
    fun otherLines(lines: List<Line>): List<String> =
        lines.filter { it.cat != Category.INSTAGRAM && (it.thisWeek >= 60_000L || it.lastWeek >= 60_000L) }.map {
            val pct = UsageMath.changePercent(it.thisWeek, it.lastWeek)
            "${it.cat.short}: ${UsageMath.label(it.thisWeek)}" +
                (pct?.let { p -> if (p >= 0) " (+$p %)" else " ($p %)" } ?: "")
        }

    /** Título y texto del aviso. Instagram siempre; las demás solo si las usaste. */
    fun text(ctx: android.content.Context, lines: List<Line>): Pair<String, String> {
        val ig = lines.first { it.cat == Category.INSTAGRAM }
        val title = ctx.getString(R.string.weekly_title, UsageMath.label(ig.thisWeek))
        val body = (listOf(UsageMath.comparison(ctx, ig.thisWeek, ig.lastWeek)) + otherLines(lines)).joinToString("\n")
        return title to body
    }

    fun maybeSend(ctx: android.content.Context) {
        if (!UsageTime.hasPermission(ctx)) return
        val monday = weekToSummarize(LocalDateTime.now())
        if (Stats.weeklySent(ctx, monday)) return
        if (monday.isBefore(Stats.installDay(ctx).minusDays(6))) { Stats.markWeeklySent(ctx, monday); return }
        val (title, body) = text(ctx, lines(ctx, monday))
        if (Notifier.weeklySummary(ctx, title, body)) Stats.markWeeklySent(ctx, monday)
    }
}
