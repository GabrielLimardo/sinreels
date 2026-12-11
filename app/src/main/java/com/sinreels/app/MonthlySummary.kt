package com.sinreels.app

import android.content.Context
import java.time.LocalDateTime
import java.time.YearMonth

/**
 * Resumen mensual (Plus): el día 1 desde las 10:00 (o el primer momento después) te dice
 * cuánto tiempo pasaste en Instagram el mes anterior y cómo fue frente al otro.
 * Lo comprueba el vigilante cada 15 min.
 */
object MonthlySummary {
    /** Mes a resumir ahora (puro): el anterior, a partir del día 1 a las 10:00. */
    fun monthToSummarize(now: LocalDateTime): YearMonth? =
        if (now.dayOfMonth == 1 && now.hour < 10) null else YearMonth.from(now).minusMonths(1)

    fun maybeSend(ctx: Context) {
        if (!Premium.isUnlocked(ctx) || !UsageTime.hasPermission(ctx)) return
        val month = monthToSummarize(LocalDateTime.now()) ?: return
        if (Stats.monthlySent(ctx, month)) return
        val installed = YearMonth.from(Stats.installDay(ctx))
        // Mes sin datos completos (se instaló durante o después): no se manda.
        if (!month.isAfter(installed)) { Stats.markMonthlySent(ctx, month); return }
        val all = Stats.all(ctx)
        val cur = StatsMath.month(all, month)
        val prev = StatsMath.month(all, month.minusMonths(1))
        val igNow = cur.ms[Category.INSTAGRAM] ?: 0L
        val igPrev = if (month.minusMonths(1).isAfter(installed)) prev.ms[Category.INSTAGRAM] ?: 0L else 0L
        val title = ctx.getString(R.string.monthly_title, UsageMath.label(igNow))
        val body = comparison(ctx, igNow, igPrev) + "\n" +
            ctx.getString(R.string.monthly_blocks, cur.blocks)
        if (Notifier.weeklySummary(ctx, title, body, id = 4)) Stats.markMonthlySent(ctx, month)
    }

    private fun comparison(ctx: Context, now: Long, prev: Long): String {
        val pct = UsageMath.changePercent(now, prev) ?: 0
        return when (UsageMath.trend(now, prev)) {
            UsageMath.Trend.NO_DATA -> ctx.getString(R.string.cmpm_no_data)
            UsageMath.Trend.LESS -> ctx.getString(R.string.cmpm_less, -pct, UsageMath.label(prev))
            UsageMath.Trend.MORE -> ctx.getString(R.string.cmpm_more, pct, UsageMath.label(prev))
            UsageMath.Trend.SAME -> ctx.getString(R.string.cmpm_same, UsageMath.label(prev))
        }
    }
}
