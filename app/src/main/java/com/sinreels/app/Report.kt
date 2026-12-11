package com.sinreels.app

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast

/**
 * "Informar de un fallo de detección": aviso fijo con el botón "Guardar resumen". Abres la
 * pantalla que no se bloqueó (o que se bloqueó sin motivo), bajas las notificaciones y lo
 * pulsas: se guarda un resumen SIN datos personales (ver [ScreenJson]) y se abre "Compartir"
 * para que lo envíes tú (correo, GitHub…). SinReels no envía nada por su cuenta.
 */
object Report {
    private const val CHANNEL = "report"
    private const val ID = 9
    const val EXTRA_DONE = "done"

    fun arm(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, ctx.getString(R.string.report_channel), NotificationManager.IMPORTANCE_LOW)
        )
        val capture = PendingIntent.getActivity(
            ctx, 20, Intent(ctx, ReportActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val done = PendingIntent.getActivity(
            ctx, 21, Intent(ctx, ReportActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra(EXTRA_DONE, true),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        nm.notify(ID, Notification.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_shield)
            .setContentTitle(ctx.getString(R.string.report_armed_title))
            .setContentText(ctx.getString(R.string.report_armed_text))
            .setStyle(Notification.BigTextStyle().bigText(ctx.getString(R.string.report_armed_text)))
            .setOngoing(true)
            .setTimeoutAfter(30 * 60 * 1000L)
            .addAction(Notification.Action.Builder(null, ctx.getString(R.string.report_capture), capture).build())
            .addAction(Notification.Action.Builder(null, ctx.getString(R.string.report_done), done).build())
            .build())
    }

    fun disarm(ctx: Context) = ctx.getSystemService(NotificationManager::class.java).cancel(ID)
}

/** Sin interfaz propia (transparente, así la app de debajo sigue en pantalla): captura y comparte. */
class ReportActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent.getBooleanExtra(Report.EXTRA_DONE, false)) {
            Report.disarm(this)
            finish()
            return
        }
        val version = runCatching { packageManager.getPackageInfo(packageName, 0).versionName }.getOrNull() ?: "?"
        val json = BlockerService.captureReport(version)
        if (json == null) {
            Toast.makeText(this, R.string.report_nothing, Toast.LENGTH_LONG).show()
            finish()
            return
        }
        Report.disarm(this)
        val send = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT, getString(R.string.report_subject))
            .putExtra(Intent.EXTRA_TEXT, getString(R.string.report_intro) + "\n\n" + json)
        startActivity(Intent.createChooser(send, getString(R.string.report_share)))
        finish()
    }
}
