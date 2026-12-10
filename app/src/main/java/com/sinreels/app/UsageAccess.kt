package com.sinreels.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings

/** Abre la pantalla de Android para dar "Acceso a uso" a SinReels. */
object UsageAccess {
    fun open(ctx: Context) {
        val direct = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
            .setData(Uri.parse("package:${ctx.packageName}"))
        runCatching { ctx.startActivity(direct) }
            .onFailure { ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
    }
}
