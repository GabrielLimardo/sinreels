package com.sinreels.app

import android.content.Context
import android.os.SystemClock
import android.provider.Settings

/**
 * Sesión de enfoque (Plus): durante X minutos se bloquea todo lo que SinReels sabe
 * bloquear, sin pausas, sin límite diario, sin excepciones y sin horario. No se puede
 * cortar antes. Como la pausa, el tiempo con el móvil apagado no cuenta (reiniciar no
 * sirve para saltársela).
 */
object FocusRules {
    val CHOICES = listOf(15, 30, 45, 60, 90, 120, 180)

    /** [remainingMs] medido desde [refElapsed] en el arranque [refBoot]. */
    data class State(val remainingMs: Long = 0L, val refElapsed: Long = 0L, val refBoot: Int = -1)

    fun remaining(s: State, nowElapsed: Long, boot: Int): Long {
        if (s.remainingMs <= 0) return 0L
        // Otro arranque (o reloj interno hacia atrás): no se descuenta el tiempo apagado.
        if (boot != s.refBoot || nowElapsed < s.refElapsed) return s.remainingMs
        return (s.remainingMs - (nowElapsed - s.refElapsed)).coerceAtLeast(0L)
    }

    /** Fija lo que queda ahora como nueva referencia (al apagar, al encender). */
    fun rebase(s: State, nowElapsed: Long, boot: Int): State =
        State(remaining(s, nowElapsed, boot), nowElapsed, boot)

    /** Empezar o alargar: nunca acorta una sesión en marcha. */
    fun start(s: State, minutes: Int, nowElapsed: Long, boot: Int): State =
        State(maxOf(remaining(s, nowElapsed, boot), minutes * 60_000L), nowElapsed, boot)
}

object Focus {
    private const val PREFS = "sinreels_focus"

    private fun prefs(ctx: Context) = ctx.createDeviceProtectedStorageContext()
        .getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun boot(ctx: Context) =
        Settings.Global.getInt(ctx.contentResolver, Settings.Global.BOOT_COUNT, -1)

    private fun load(ctx: Context): FocusRules.State {
        val p = prefs(ctx)
        return FocusRules.State(p.getLong("remaining", 0L), p.getLong("ref_elapsed", 0L), p.getInt("ref_boot", -1))
    }

    private fun save(ctx: Context, s: FocusRules.State) {
        prefs(ctx).edit().putLong("remaining", s.remainingMs).putLong("ref_elapsed", s.refElapsed)
            .putInt("ref_boot", s.refBoot).commit()
    }

    fun remainingMs(ctx: Context): Long =
        FocusRules.remaining(load(ctx), SystemClock.elapsedRealtime(), boot(ctx))

    fun active(ctx: Context): Boolean = remainingMs(ctx) > 0

    fun start(ctx: Context, minutes: Int) {
        save(ctx, FocusRules.start(load(ctx), minutes, SystemClock.elapsedRealtime(), boot(ctx)))
        QuickTile.refresh(ctx)
        StatusWidget.refresh(ctx)
    }

    /** Al apagar y al encender: guarda lo que queda para que el tiempo apagado no cuente. */
    fun checkpoint(ctx: Context) {
        val s = load(ctx)
        if (s.remainingMs > 0) save(ctx, FocusRules.rebase(s, SystemClock.elapsedRealtime(), boot(ctx)))
    }
}
