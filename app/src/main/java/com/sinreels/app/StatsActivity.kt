package com.sinreels.app

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/**
 * Tiempo en Instagram/YouTube/TikTok esta semana frente a la anterior, distracciones
 * evitadas (7 días), desglose por app y racha sin pausas.
 */
class StatsActivity : Activity() {

    override fun onResume() {
        super.onResume()
        render() // al volver de dar el permiso de "Acceso a uso" se ve enseguida
    }

    private fun render() {
        val d = resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(24), dp(18), dp(32))
        }
        fun text(s: String, size: Float, muted: Boolean = false, bold: Boolean = false) =
            TextView(this).apply {
                text = s; textSize = size
                setTextColor(getColor(if (muted) R.color.muted else R.color.text))
                if (bold) {
                    setTypeface(typeface, android.graphics.Typeface.BOLD)
                    // Accesibilidad: los títulos en negrita son encabezados para TalkBack.
                    if (android.os.Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
                }
            }

        val today = LocalDate.now()
        val days = (6 downTo 0).map { today.minusDays(it.toLong()) }
        val counts = days.map { Stats.blocksOn(this, it) }
        val streak = Stats.streak(this)

        col.addView(text(getString(R.string.stats_title), 26f, bold = true))
        col.addView(text(getString(R.string.stats_local_only), 14f, muted = true))

        col.addView(text(resources.getQuantityString(R.plurals.stats_streak, streak, streak), 18f, bold = true)
            .apply { setPadding(0, dp(18), 0, dp(4)) })

        // --- Tiempo en las apps ---
        col.addView(text(getString(R.string.stats_time_week), 16f, bold = true)
            .apply { setPadding(0, dp(18), 0, dp(6)) })
        if (!UsageTime.hasPermission(this)) {
            col.addView(text(getString(R.string.stats_usage_explain), 14f, muted = true))
            col.addView(android.widget.Button(this).apply {
                text = getString(R.string.stats_allow_usage)
                setOnClickListener { UsageAccess.open(this@StatsActivity) }
            })
        } else {
            runCatching { UsageTime.snapshot(this) }
            val monday = UsageTime.weekStart(today)
            for (line in WeeklySummary.lines(this, monday)) {
                if (line.cat != Category.INSTAGRAM && line.thisWeek < 60_000L && line.lastWeek < 60_000L) continue
                col.addView(text("${line.cat.shortName(this)}: ${UsageMath.label(line.thisWeek)}", 17f, bold = line.cat == Category.INSTAGRAM))
                col.addView(text(UsageMath.comparison(this, line.thisWeek, line.lastWeek), 14f, muted = true)
                    .apply { setPadding(0, 0, 0, dp(6)) })
            }
            val igMin = days.map { (UsageTime.dayMs(this, it, Category.INSTAGRAM) / 60_000).toInt() }
            col.addView(text(getString(R.string.stats_ig_minutes), 15f, bold = true)
                .apply { setPadding(0, dp(10), 0, dp(8)) })
            col.addView(BarChart(this, days, igMin).apply {
                layoutParams = LinearLayout.LayoutParams(-1, dp(180))
            })
        }

        col.addView(text(getString(R.string.stats_blocked_7d, counts.sum()), 16f, bold = true)
            .apply { setPadding(0, dp(18), 0, dp(8)) })
        col.addView(BarChart(this, days, counts).apply {
            layoutParams = LinearLayout.LayoutParams(-1, dp(200))
        })

        col.addView(text(getString(R.string.stats_per_app), 16f, bold = true).apply { setPadding(0, dp(20), 0, dp(6)) })
        Category.entries.forEach { cat ->
            val n = days.sumOf { Stats.blocksOn(this, it, cat) }
            if (n > 0) col.addView(text("${cat.label(this)}: $n", 15f))
        }
        if (counts.sum() == 0) col.addView(text(getString(R.string.stats_none_yet), 15f, muted = true))

        // --- Plus: últimos meses y exportar CSV ---
        col.addView(text(getString(R.string.stats_months), 16f, bold = true).apply { setPadding(0, dp(22), 0, dp(6)) })
        if (!Premium.isUnlocked(this)) {
            col.addView(text(getString(R.string.plus_needed), 14f, muted = true))
        } else {
            val all = Stats.all(this)
            val since = java.time.YearMonth.from(Stats.installDay(this))
            val fmt = java.time.format.DateTimeFormatter.ofPattern("LLLL yyyy", Locale.getDefault())
            (0L until 6L).map { java.time.YearMonth.now().minusMonths(it) }.filter { !it.isBefore(since) }.forEach { m ->
                val s = StatsMath.month(all, m)
                val ig = s.ms[Category.INSTAGRAM] ?: 0L
                col.addView(text(m.format(fmt).replaceFirstChar { it.titlecase(Locale.getDefault()) }, 15f, bold = true))
                col.addView(text(getString(R.string.stats_month_line, UsageMath.label(ig), s.blocks, s.pauseDays), 14f, muted = true)
                    .apply { setPadding(0, 0, 0, dp(6)) })
            }
            col.addView(android.widget.Button(this).apply {
                text = getString(R.string.stats_export_csv)
                setOnClickListener {
                    @Suppress("DEPRECATION")
                    startActivityForResult(android.content.Intent(android.content.Intent.ACTION_CREATE_DOCUMENT)
                        .addCategory(android.content.Intent.CATEGORY_OPENABLE)
                        .setType("text/csv")
                        .putExtra(android.content.Intent.EXTRA_TITLE, "sinreels-stats-$today.csv"), REQ_CSV)
                }
            })
        }

        setContentView(ScrollView(this).apply { addView(col) })
        SystemBars.pad(this)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: android.content.Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data ?: return
        if (requestCode != REQ_CSV || resultCode != RESULT_OK) return
        val ok = runCatching {
            contentResolver.openOutputStream(uri, "wt")!!.use { it.write(StatsMath.csv(Stats.all(this)).toByteArray()) }
        }.isSuccess
        android.widget.Toast.makeText(this, if (ok) getString(R.string.backup_saved) else getString(R.string.backup_failed, ""),
            android.widget.Toast.LENGTH_SHORT).show()
    }

    private companion object { const val REQ_CSV = 61 }

    /** Barras simples dibujadas a mano (sin librerías). */
    private class BarChart(ctx: Context, val days: List<LocalDate>, val values: List<Int>) : View(ctx) {
        init {
            // Accesibilidad: el gráfico se lee como texto ("lunes: 3, martes: 0, ...").
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
            contentDescription = days.indices.joinToString(", ") { i ->
                days[i].dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault()) + ": " + values[i]
            }
        }

        private val bar = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ThemeColor.bars(ctx) }
        private val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ctx.getColor(R.color.muted); textSize = 12 * ctx.resources.displayMetrics.scaledDensity
            textAlign = Paint.Align.CENTER
        }
        private val value = Paint(label).apply { color = ctx.getColor(R.color.text) }

        override fun onDraw(c: Canvas) {
            val max = (values.maxOrNull() ?: 0).coerceAtLeast(1)
            val slot = width / values.size.toFloat()
            val bottom = height - label.textSize * 1.8f
            val top = value.textSize * 1.6f
            values.forEachIndexed { i, v ->
                val cx = slot * i + slot / 2
                val h = (bottom - top) * v / max
                c.drawRoundRect(RectF(cx - slot * 0.3f, bottom - h, cx + slot * 0.3f, bottom), 8f, 8f, bar)
                if (v > 0) c.drawText("$v", cx, bottom - h - value.textSize * 0.4f, value)
                val name = days[i].dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())
                c.drawText(name, cx, height - label.textSize * 0.4f, label)
            }
        }
    }
}
