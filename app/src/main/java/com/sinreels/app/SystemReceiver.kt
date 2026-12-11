package com.sinreels.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Guarda el tiempo restante al apagar y reprograma la vigilancia al encender. */
class SystemReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_SHUTDOWN, "android.intent.action.QUICKBOOT_POWEROFF" ->
                PauseManager.get(context).checkpoint()
            Intent.ACTION_LOCKED_BOOT_COMPLETED, Intent.ACTION_BOOT_COMPLETED -> {
                PauseManager.get(context).status() // aplica las reglas de reinicio
                SensitiveApps.onBoot(context)      // nunca seguir apagado tras reiniciar
                WatchdogJob.schedule(context)
            }
        }
    }
}
