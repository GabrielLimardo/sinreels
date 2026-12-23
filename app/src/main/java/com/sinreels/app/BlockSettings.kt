package com.sinreels.app

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Ajustes del usuario, en el almacenamiento disponible desde el arranque (el bloqueador
 * funciona antes de desbloquear el móvil).
 */
object BlockSettings {

    enum class Mode(val labelRes: Int, val detailRes: Int) {
        BACK_NOTICE(R.string.mode_back_notice, R.string.mode_back_notice_detail),
        BACK_CARD(R.string.mode_back_card, R.string.mode_back_card_detail),
        FULL_SCREEN(R.string.mode_full_screen, R.string.mode_full_screen_detail),
    }

    private fun prefs(ctx: Context) = ctx.createDeviceProtectedStorageContext()
        .getSharedPreferences("sinreels_settings", Context.MODE_PRIVATE)

    // --- Modo de bloqueo (no cambia lo estricto: se puede cambiar siempre) ---
    fun mode(ctx: Context): Mode =
        prefs(ctx).getString("mode", null)
            ?.let { name -> Mode.entries.firstOrNull { it.name == name } }
            ?: Mode.BACK_NOTICE

    fun setMode(ctx: Context, mode: Mode) {
        prefs(ctx).edit().putString("mode", mode.name).apply()
    }

    // --- Configuración que sí afecta a lo estricto ---
    // En memoria: se consulta en cada comprobación de pantalla y solo cambia al guardar.
    @Volatile private var cached: Config? = null

    fun config(ctx: Context): Config =
        cached ?: Config.fromMap(prefs(ctx).all).also { cached = it }

    /** Todos los ajustes guardados (para copias de seguridad). */
    fun all(ctx: Context): Map<String, *> = prefs(ctx).all

    /** Restaura ajustes de una copia (sin la referencia del reloj anti-trampas). */
    fun restore(ctx: Context, values: Map<String, Any?>) {
        prefs(ctx).edit().apply {
            values.forEach { (k, v) ->
                if (k.startsWith("clock_")) return@forEach
                if (k == "sensitive_apps") { // nunca guardar apps prohibidas
                    putStringSet(k, SensitiveRules.sanitize(v as? Collection<*>))
                    return@forEach
                }
                when (v) {
                    is Boolean -> putBoolean(k, v)
                    is Int -> putInt(k, v)
                    is Long -> putLong(k, v)
                    is String -> putString(k, v)
                    is Set<*> -> putStringSet(k, v.map { it.toString() }.toSet())
                }
            }
        }.commit()
        cached = null
        SensitiveApps.onListChanged(ctx)
    }

    /** Guarda sin comprobar: quien llama decide si el cambio está permitido ([canRelax]). */
    fun save(ctx: Context, c: Config) {
        val listChanged = config(ctx).sensitiveApps != c.sensitiveApps
        cached = c
        prefs(ctx).edit()
            .putStringSet("categories", c.categories.map { it.name }.toSet())
            .putString("schedule", c.schedule.serialize())
            .putInt("max_pause", c.maxPause)
            .putInt("cooldown_min", c.cooldownMin)
            .putBoolean("ig_allow_direct", c.igAllowDirect)
            .putBoolean("ig_allow_followed_home", c.igAllowFollowedHome)
            .putBoolean("ig_block_explore", c.igBlockExplore)
            .putInt("daily_limit_min", c.dailyLimitMin)
            .putInt("phrase_words", c.phraseWords)
            .putString("custom_phrase", c.customPhrase)
            .putStringSet("custom_sites", c.customSites)
            .putString("profiles", Profile.serializeAll(c.profiles))
            .putStringSet("sensitive_apps", c.sensitiveApps)
            .apply()
        if (listChanged) SensitiveApps.onListChanged(ctx)
    }

    /** Aflojar solo durante una pausa (o antes de activar el bloqueador, en la configuración). */
    fun canRelax(ctx: Context): Boolean =
        PauseManager.get(ctx).status().state == PauseManager.State.PAUSED ||
            !WatchdogJob.isAccessibilityEnabled(ctx)

    /** ¿Hay que bloquear esto ahora mismo? (interruptor de la categoría + horario). */
    fun shouldBlock(ctx: Context, hit: Detector.Hit): Boolean {
        val cat = hit.category ?: return true // protección de ajustes: siempre
        if (Focus.active(ctx)) return true     // sesión de enfoque: todo, sin horario
        val c = effective(ctx)
        // Un perfil en marcha bloquea aunque el horario general no lo haga.
        return cat in c.categories && (scheduleActive(ctx, c.schedule) || activeProfiles(ctx).isNotEmpty())
    }

    /** Plus: perfiles en su franja ahora (vacío sin Plus o si la hora se tocó: entonces manda "siempre"). */
    fun activeProfiles(ctx: Context): List<Profile> {
        val c = config(ctx)
        if (c.profiles.isEmpty() || !Premium.isUnlocked(ctx)) return emptyList()
        if (clockTampered(ctx)) return c.profiles
        val now = LocalDateTime.now()
        return Profile.activeAt(c.profiles, now.dayOfWeek.value - 1, now.hour * 60 + now.minute)
    }

    /** La configuración que manda ahora (la base endurecida por los perfiles activos). */
    fun effective(ctx: Context): Config = Profile.effective(config(ctx), activeProfiles(ctx))

    /** No se pueden pedir pausas: sesión de enfoque o un perfil "sin pausas" en marcha. */
    fun pausesBlocked(ctx: Context): Boolean =
        Focus.active(ctx) || Profile.pausesBlocked(activeProfiles(ctx))

    /** ¿El horario está en marcha ahora? (para la pantalla principal) */
    fun activeNow(ctx: Context): Boolean = scheduleActive(ctx, config(ctx).schedule)

    private fun scheduleActive(ctx: Context, s: Schedule): Boolean {
        if (s.alwaysOn) return true
        if (clockTampered(ctx)) return true
        val now = LocalDateTime.now()
        return s.isActive(now.dayOfWeek.value - 1, now.hour * 60 + now.minute)
    }

    /**
     * Si cambias la hora o la zona horaria para salir del horario, se bloquea como
     * "siempre" hasta 24 h después (o hasta reiniciar con la hora automática).
     */
    fun clockTampered(ctx: Context): Boolean {
        val p = prefs(ctx)
        val elapsed = SystemClock.elapsedRealtime()
        val offset = System.currentTimeMillis() - elapsed
        val zone = ZoneId.systemDefault().id
        val boot = Settings.Global.getInt(ctx.contentResolver, Settings.Global.BOOT_COUNT, -1)
        val sameBoot = p.getInt("clock_boot", -2) == boot
        val baseAge = elapsed - p.getLong("clock_base_elapsed", 0)
        if (!sameBoot || baseAge > 24 * 3600_000L || !p.contains("clock_offset")) {
            p.edit().putLong("clock_offset", offset).putString("clock_zone", zone)
                .putInt("clock_boot", boot).putLong("clock_base_elapsed", elapsed).apply()
            return false
        }
        return Rules.clockTampered(offset, p.getLong("clock_offset", offset)) ||
            p.getString("clock_zone", zone) != zone
    }
}
