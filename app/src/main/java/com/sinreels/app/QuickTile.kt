package com.sinreels.app

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/** Botón en el panel de ajustes rápidos: muestra el estado y abre SinReels. */
class QuickTile : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        val tile = qsTile ?: return
        val st = PauseManager.get(this).status()
        val on = WatchdogJob.isAccessibilityEnabled(this)
        tile.label = "SinReels"
        val sub = when {
            !on -> getString(R.string.st_disabled)
            st.state == PauseManager.State.PAUSED -> getString(R.string.tile_paused, PauseManager.format(st.remainingMs))
            st.state == PauseManager.State.COOLDOWN -> getString(R.string.tile_cooldown, PauseManager.format(st.remainingMs))
            else -> getString(R.string.st_protected)
        }
        if (Build.VERSION.SDK_INT >= 29) tile.subtitle = sub else tile.label = "SinReels: $sub"
        tile.state = if (on && st.state != PauseManager.State.PAUSED) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
    }

    override fun onClick() {
        super.onClick()
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(
                PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE)
            )
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    companion object {
        /** Pide a Android que actualice el botón (si está añadido al panel). */
        fun refresh(ctx: Context) {
            runCatching {
                requestListeningState(ctx, ComponentName(ctx, QuickTile::class.java))
            }
        }
    }
}
