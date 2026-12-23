package com.sinreels.app

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.provider.Settings

/** Cada 15 min comprueba que el bloqueo sigue activo; si no, te avisa con insistencia. */
class WatchdogJob : JobService() {
    override fun onStartJob(params: JobParameters?): Boolean {
        PauseManager.get(this).checkpoint()
        // Apagado a propósito por una app sensible (Klarna): comprobar si ya saliste de ella.
        val sensitiveOff = SensitiveApps.active(this) && SensitiveApps.check(this)
        when {
            sensitiveOff -> Unit
            !isAccessibilityEnabled(this) -> Notifier.showDisabledWarning(this)
            // Activado en Ajustes pero Android no lo ha conectado (pasa tras actualizar la app):
            // no bloquea nada aunque parezca activo.
            !BlockerService.running -> Notifier.showDisabledWarning(this, disconnected = true)
        }
        // Tiempo de uso, resumen semanal y widget (rápido; todo local).
        runCatching { SensitiveApps.publishShortcuts(this) }
        runCatching { UsageTime.snapshot(this) }
        runCatching { WeeklySummary.maybeSend(this) }
        runCatching { MonthlySummary.maybeSend(this) }
        runCatching { AutoBackup.maybeRun(this) }
        StatusWidget.refresh(this)
        return false
    }

    override fun onStopJob(params: JobParameters?) = true

    companion object {
        private const val JOB_ID = 4242

        fun schedule(ctx: Context) {
            val js = ctx.getSystemService(JobScheduler::class.java)
            if (js.getPendingJob(JOB_ID) != null) return
            js.schedule(
                JobInfo.Builder(JOB_ID, ComponentName(ctx, WatchdogJob::class.java))
                    .setPeriodic(15 * 60 * 1000L)
                    .setPersisted(true)
                    .build()
            )
        }

        fun isAccessibilityEnabled(ctx: Context): Boolean {
            val enabled = Settings.Secure.getString(
                ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            val me = ComponentName(ctx, BlockerService::class.java)
            return enabled.split(':').any {
                ComponentName.unflattenFromString(it) == me
            }
        }
    }
}
