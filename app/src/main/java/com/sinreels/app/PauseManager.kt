package com.sinreels.app

import android.content.Context
import android.os.SystemClock
import android.provider.Settings

/**
 * Estado de pausa y espera.
 *
 * Reglas:
 *  - BLOCKING: estado normal, todo bloqueado.
 *  - PAUSED: pausa de 5/10/15 minutos pedida por el usuario.
 *  - COOLDOWN: al acabar una pausa (o cortarla antes) empieza una espera (2 h por defecto,
 *    con el teléfono encendido). La primera pausa es inmediata; pedir otra durante la
 *    espera exige escribir la frase de confirmación.
 *
 * Anti-trampas: el tiempo se mide con SystemClock.elapsedRealtime() (monotónico, no
 * cambia aunque toques la fecha/hora en Ajustes). Se guarda el tiempo restante junto
 * al número de arranque. Tras reiniciar, el tiempo con el móvil apagado NO cuenta, así
 * que apagar/encender o adelantar el reloj no salta la espera. Reiniciar durante una
 * pausa la termina y empieza la espera completa.
 */
class PauseManager(
    private val store: Store,
    private val clock: Clock,
    /** Duraciones permitidas y espera (personalizables en Ajustes). */
    private val limits: () -> Limits = { Limits() },
) {

    data class Limits(val pauses: List<Int> = ALLOWED_PAUSES, val cooldownMs: Long = COOLDOWN_MS)

    enum class State { BLOCKING, PAUSED, COOLDOWN }

    data class Status(val state: State, val remainingMs: Long)

    /** Reloj del sistema (inyectable para los tests). */
    interface Clock {
        fun elapsed(): Long
        fun bootCount(): Int
    }

    /** Almacenamiento persistente (inyectable para los tests). */
    interface Store {
        fun state(): String?
        fun remaining(): Long
        fun anchorElapsed(): Long
        fun anchorBoot(): Int
        fun save(state: String, remaining: Long, anchorElapsed: Long, anchorBoot: Int)
    }

    @Synchronized
    fun status(): Status {
        val state = runCatching { State.valueOf(store.state() ?: "") }
            .getOrDefault(State.BLOCKING)
        if (state == State.BLOCKING) return Status(State.BLOCKING, 0)

        val storedRemaining = store.remaining()
        val anchorElapsed = store.anchorElapsed()
        val now = clock.elapsed()

        if (store.anchorBoot() != clock.bootCount() || now < anchorElapsed) {
            // Hubo un reinicio desde el último guardado.
            if (state == State.PAUSED) return startCooldown()
            if (storedRemaining <= 0) return toBlocking()
            // El tiempo apagado no cuenta: se sigue con lo que quedaba.
            save(State.COOLDOWN, storedRemaining)
            return Status(State.COOLDOWN, storedRemaining)
        }

        val remaining = storedRemaining - (now - anchorElapsed)
        if (remaining > 0) {
            // Re-ancla cada 20 s como mucho, así un apagón pierde poco progreso.
            if (now - anchorElapsed > 20_000) save(state, remaining)
            return Status(state, remaining)
        }

        if (state == State.PAUSED) {
            // La pausa terminó: la espera empieza justo cuando acabó.
            val cooldownLeft = limits().cooldownMs + remaining // remaining <= 0
            if (cooldownLeft > 0) {
                save(State.COOLDOWN, cooldownLeft)
                return Status(State.COOLDOWN, cooldownLeft)
            }
        }
        return toBlocking()
    }

    fun isBlocking(): Boolean = status().state != State.PAUSED

    /** Se puede pedir pausa siempre que no haya una en curso. */
    fun canRequestPause(): Boolean = status().state != State.PAUSED

    /** Durante la espera tras una pausa, la siguiente exige escribir la frase. */
    fun needsPhrase(): Boolean = status().state == State.COOLDOWN

    /** La pausa empieza al instante. Durante la espera solo con [phraseConfirmed]. */
    @Synchronized
    fun startPause(minutes: Int, phraseConfirmed: Boolean = false): Boolean {
        if (minutes !in limits().pauses) return false
        val state = status().state
        if (state == State.PAUSED) return false
        if (state == State.COOLDOWN && !phraseConfirmed) return false
        save(State.PAUSED, minutes * 60_000L)
        return true
    }

    /** Terminar la pausa antes de tiempo también activa la espera completa. */
    @Synchronized
    fun endPauseNow() {
        if (status().state == State.PAUSED) startCooldown()
    }

    /** Guarda el tiempo restante con precisión (al apagar y cada 15 min). */
    @Synchronized
    fun checkpoint() {
        val s = status()
        if (s.state != State.BLOCKING) save(s.state, s.remainingMs)
    }

    private fun startCooldown(): Status {
        val ms = limits().cooldownMs
        save(State.COOLDOWN, ms)
        return Status(State.COOLDOWN, ms)
    }

    private fun toBlocking(): Status {
        save(State.BLOCKING, 0)
        return Status(State.BLOCKING, 0)
    }

    private fun save(state: State, remaining: Long) =
        store.save(state.name, remaining.coerceAtLeast(0), clock.elapsed(), clock.bootCount())

    private class SystemClockImpl(private val ctx: Context) : Clock {
        override fun elapsed() = SystemClock.elapsedRealtime()
        override fun bootCount() =
            Settings.Global.getInt(ctx.contentResolver, Settings.Global.BOOT_COUNT, -1)
    }

    private class PrefsStore(ctx: Context) : Store {
        private val p = ctx.createDeviceProtectedStorageContext()
            .getSharedPreferences("sinreels_state", Context.MODE_PRIVATE)

        override fun state() = p.getString(K_STATE, null)
        override fun remaining() = p.getLong(K_REMAINING, 0)
        override fun anchorElapsed() = p.getLong(K_ANCHOR_ELAPSED, 0)
        override fun anchorBoot() = p.getInt(K_ANCHOR_BOOT, -2)
        override fun save(state: String, remaining: Long, anchorElapsed: Long, anchorBoot: Int) {
            p.edit()
                .putString(K_STATE, state)
                .putLong(K_REMAINING, remaining)
                .putLong(K_ANCHOR_ELAPSED, anchorElapsed)
                .putInt(K_ANCHOR_BOOT, anchorBoot)
                .commit()
        }
    }

    companion object {
        val ALLOWED_PAUSES = listOf(5, 10, 15)
        const val COOLDOWN_MS = 2 * 60 * 60 * 1000L
        const val CONFIRM_PHRASE = Phrase.FIXED

        private const val K_STATE = "state"
        private const val K_REMAINING = "remaining"
        private const val K_ANCHOR_ELAPSED = "anchor_elapsed"
        private const val K_ANCHOR_BOOT = "anchor_boot"

        @Volatile private var instance: PauseManager? = null
        fun get(ctx: Context): PauseManager =
            instance ?: synchronized(this) {
                instance ?: ctx.applicationContext.let { app ->
                    PauseManager(PrefsStore(app), SystemClockImpl(app)) {
                        val c = BlockSettings.config(app)
                        Limits(c.pauseOptions, c.cooldownMin * 60_000L)
                    }
                }.also { instance = it }
            }

        fun format(ms: Long): String {
            val total = (ms + 999) / 1000
            val h = total / 3600
            val m = (total % 3600) / 60
            val s = total % 60
            return if (h > 0) "%d h %02d min".format(h, m) else "%d:%02d".format(m, s)
        }
    }
}
