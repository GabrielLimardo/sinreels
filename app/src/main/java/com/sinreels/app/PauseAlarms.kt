package com.sinreels.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.SystemClock

/**
 * Avisos de la pausa: "te queda 1 minuto" y "pausa terminada". Usa alarmas con una
 * ventana de 15 s (no necesitan el permiso de alarmas exactas y gastan muy poco).
 */
object PauseAlarms {
    private const val WARN = 1
    private const val END = 2
    private const val WARN_BEFORE_MS = 60_000L

    fun schedule(ctx: Context, remainingMs: Long) {
        cancel(ctx)
        val now = SystemClock.elapsedRealtime()
        if (remainingMs > WARN_BEFORE_MS + 15_000) set(ctx, WARN, now + remainingMs - WARN_BEFORE_MS)
        set(ctx, END, now + remainingMs)
        QuickTile.refresh(ctx)
        StatusWidget.refresh(ctx)
    }

    fun cancel(ctx: Context) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        am.cancel(pending(ctx, WARN))
        am.cancel(pending(ctx, END))
        Notifier.cancelPauseNotice(ctx)
        QuickTile.refresh(ctx)
        StatusWidget.refresh(ctx)
    }

    private fun set(ctx: Context, kind: Int, at: Long) {
        ctx.getSystemService(AlarmManager::class.java)
            .setWindow(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, 15_000, pending(ctx, kind))
    }

    private fun pending(ctx: Context, kind: Int) = PendingIntent.getBroadcast(
        ctx, kind,
        Intent(ctx, PauseAlarmReceiver::class.java).putExtra("kind", kind),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    class PauseAlarmReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val st = PauseManager.get(context).status()
            when (intent.getIntExtra("kind", 0)) {
                WARN -> if (st.state == PauseManager.State.PAUSED) Notifier.pauseEndingSoon(context)
                END -> if (st.state != PauseManager.State.PAUSED) Notifier.pauseEnded(context)
            }
            QuickTile.refresh(context)
            StatusWidget.refresh(context)
        }
    }
}
