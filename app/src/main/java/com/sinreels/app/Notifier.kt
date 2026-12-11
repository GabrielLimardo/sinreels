package com.sinreels.app

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.app.Notification

object Notifier {
    private const val CHANNEL = "protection"
    private const val ID_DISABLED = 1

    private fun manager(ctx: Context): NotificationManager {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, ctx.getString(R.string.ch_protection), NotificationManager.IMPORTANCE_HIGH)
        )
        return nm
    }

    fun showDisabledWarning(ctx: Context, disconnected: Boolean = false) {
        if (ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return
        val open = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val n = Notification.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_shield)
            .setContentTitle(ctx.getString(if (disconnected) R.string.n_disconnected_title else R.string.n_disabled_title))
            .setContentText(
                ctx.getString(if (disconnected) R.string.n_disconnected_text else R.string.n_disabled_text)
            )
            .setContentIntent(open)
            .setOngoing(true)
            .build()
        manager(ctx).notify(ID_DISABLED, n)
    }

    fun cancelDisabledWarning(ctx: Context) = manager(ctx).cancel(ID_DISABLED)

    // --- Avisos de la pausa (canal propio, se puede silenciar aparte) ---
    private const val CHANNEL_PAUSE = "pause"
    private const val ID_PAUSE = 2

    private fun pauseManager(ctx: Context): NotificationManager {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_PAUSE, ctx.getString(R.string.ch_pause), NotificationManager.IMPORTANCE_HIGH)
        )
        return nm
    }

    private fun pauseNotice(ctx: Context, title: String, text: String) {
        if (ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return
        val open = PendingIntent.getActivity(
            ctx, 1, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val n = Notification.Builder(ctx, CHANNEL_PAUSE)
            .setSmallIcon(R.drawable.ic_shield)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        pauseManager(ctx).notify(ID_PAUSE, n)
    }

    fun pauseEndingSoon(ctx: Context) =
        pauseNotice(ctx, ctx.getString(R.string.n_pause_soon_title), ctx.getString(R.string.n_pause_soon_text))

    fun pauseEnded(ctx: Context) {
        val c = BlockSettings.config(ctx)
        pauseNotice(
            ctx, ctx.getString(R.string.n_pause_ended_title),
            ctx.getString(R.string.n_pause_ended_text, Config.cooldownLabel(c.cooldownMin)),
        )
    }

    fun cancelPauseNotice(ctx: Context) = pauseManager(ctx).cancel(ID_PAUSE)

    // --- Resumen semanal ---
    private const val CHANNEL_WEEKLY = "weekly"
    private const val ID_WEEKLY = 3

    /** false si no hay permiso de avisos (se reintentará). */
    fun weeklySummary(ctx: Context, title: String, text: String, id: Int = ID_WEEKLY): Boolean {
        if (ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return false
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_WEEKLY, ctx.getString(R.string.ch_weekly), NotificationManager.IMPORTANCE_DEFAULT)
        )
        val open = PendingIntent.getActivity(
            ctx, 3, Intent(ctx, StatsActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        nm.notify(id, Notification.Builder(ctx, CHANNEL_WEEKLY)
            .setSmallIcon(R.drawable.ic_shield)
            .setContentTitle(title)
            .setContentText(text.lineSequence().first())
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build())
        return true
    }
}
