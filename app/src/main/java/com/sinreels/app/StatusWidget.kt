package com.sinreels.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import java.time.LocalDate

/**
 * Widget de la pantalla de inicio: estado (protegido / en pausa / fuera de horario), racha y
 * tiempo de hoy en Instagram (o el límite diario si lo usas). Se actualiza al cambiar algo
 * (pausa, ajustes, límite) y cada 15 min con el vigilante.
 */
class StatusWidget : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) = update(ctx, mgr, ids)

    companion object {
        fun refresh(ctx: Context) {
            val mgr = AppWidgetManager.getInstance(ctx) ?: return
            val ids = runCatching { mgr.getAppWidgetIds(ComponentName(ctx, StatusWidget::class.java)) }
                .getOrNull() ?: return
            if (ids.isNotEmpty()) update(ctx, mgr, ids)
            StatsWidget.refresh(ctx)
        }

        private fun update(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
            val v = RemoteViews(ctx.packageName, R.layout.widget_status)
            val st = PauseManager.get(ctx).status()
            val accOn = WatchdogJob.isAccessibilityEnabled(ctx)
            val (status, color) = when {
                !accOn -> ctx.getString(R.string.st_disabled) to R.color.accent
                st.state == PauseManager.State.PAUSED -> {
                    val end = java.time.LocalTime.now().plusSeconds(st.remainingMs / 1000)
                    ctx.getString(R.string.w_paused_until, "%02d:%02d".format(end.hour, end.minute)) to R.color.accent
                }
                !BlockSettings.activeNow(ctx) -> ctx.getString(R.string.st_off_hours) to R.color.muted
                else -> ctx.getString(R.string.st_protected) to R.color.ok
            }
            v.setTextViewText(R.id.wStatus, status)
            v.setTextColor(R.id.wStatus, if (color == R.color.ok) ThemeColor.main(ctx) else ctx.getColor(color))
            val streak = Stats.streak(ctx)
            v.setTextViewText(R.id.wLine1, ctx.resources.getQuantityString(R.plurals.streak_no_pause, streak, streak))
            val limit = BlockSettings.config(ctx).dailyLimitMin
            v.setTextViewText(R.id.wLine2, when {
                limit > 0 -> ctx.getString(R.string.w_limit, Budget.label(DailyBudget.usedMs(ctx).coerceAtMost(limit * 60_000L)), limit)
                UsageTime.hasPermission(ctx) ->
                    ctx.getString(R.string.w_instagram_today, UsageMath.label(UsageTime.dayMs(ctx, LocalDate.now(), Category.INSTAGRAM)))
                else -> ctx.getString(R.string.w_tap_to_open)
            })
            val open = PendingIntent.getActivity(
                ctx, 10, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
            )
            v.setOnClickPendingIntent(R.id.widgetRoot, open)
            mgr.updateAppWidget(ids, v)
        }
    }
}
