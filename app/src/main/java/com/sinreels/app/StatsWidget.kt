package com.sinreels.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import java.time.LocalDate

/**
 * Plus: widget de estadísticas (racha, bloqueos de hoy y de los últimos 7 días).
 * Sin Plus muestra solo un aviso. Se actualiza junto con el widget de estado.
 */
class StatsWidget : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) = update(ctx, mgr, ids)

    companion object {
        fun refresh(ctx: Context) {
            val mgr = AppWidgetManager.getInstance(ctx) ?: return
            val ids = runCatching { mgr.getAppWidgetIds(ComponentName(ctx, StatsWidget::class.java)) }
                .getOrNull() ?: return
            if (ids.isNotEmpty()) update(ctx, mgr, ids)
        }

        private fun update(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
            val v = RemoteViews(ctx.packageName, R.layout.widget_stats)
            val plus = Premium.isUnlocked(ctx)
            v.setViewVisibility(R.id.wsNumbers, if (plus) View.VISIBLE else View.GONE)
            v.setViewVisibility(R.id.wsPlus, if (plus) View.GONE else View.VISIBLE)
            if (plus) {
                val color = ThemeColor.main(ctx)
                val today = LocalDate.now()
                val week = (0L..6L).sumOf { Stats.blocksOn(ctx, today.minusDays(it)) }
                v.setTextViewText(R.id.wsStreak, Stats.streak(ctx).toString())
                v.setTextViewText(R.id.wsToday, Stats.blocksToday(ctx).toString())
                v.setTextViewText(R.id.wsWeek, week.toString())
                listOf(R.id.wsStreak, R.id.wsToday, R.id.wsWeek).forEach { v.setTextColor(it, color) }
            }
            val open = PendingIntent.getActivity(
                ctx, 11, Intent(ctx, StatsActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
            )
            v.setOnClickPendingIntent(R.id.wsRoot, open)
            mgr.updateAppWidget(ids, v)
        }
    }
}
