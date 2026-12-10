package com.sinreels.app

/**
 * Configuración personalizable y sus reglas (lógica pura, sin Android: se prueba en JVM).
 *
 * Regla de oro: hacer el bloqueo MÁS estricto es inmediato; aflojarlo solo se puede
 * durante una pausa. Si no, cambiar un ajuste sería una "pausa infinita".
 */

/** Qué se puede bloquear (cada una con su interruptor). [short]: nombre de la app (marca). */
enum class Category(val labelRes: Int, val short: String) {
    INSTAGRAM(R.string.cat_instagram, "Instagram"),
    YOUTUBE(R.string.cat_youtube, "YouTube"),
    TIKTOK(R.string.cat_tiktok, "TikTok"),
    BROWSER(R.string.cat_browser, "browser"),
    FACEBOOK(R.string.cat_facebook, "Facebook"),
    SNAPCHAT(R.string.cat_snapchat, "Snapchat");

    fun label(ctx: android.content.Context): String = ctx.getString(labelRes)

    /** Nombre corto para listas ("Instagram, YouTube, navegador"). */
    fun shortName(ctx: android.content.Context): String =
        if (this == BROWSER) ctx.getString(R.string.cat_browser_short) else short
}

/**
 * Franja horaria de bloqueo. [days]: bits lunes=0 … domingo=6. [start]/[end] en minutos
 * desde las 00:00. Si end <= start cruza la medianoche (22:00–07:00); si son iguales, 24 h.
 */
data class TimeRange(val days: Int, val start: Int, val end: Int) {
    fun covers(day: Int, minute: Int): Boolean {
        val prev = (day + 6) % 7
        return if (start < end) {
            bit(day) && minute >= start && minute < end
        } else {
            (bit(day) && minute >= start) || (bit(prev) && minute < end)
        }
    }

    private fun bit(d: Int) = days and (1 shl d) != 0

    fun describe(ctx: android.content.Context): String = "${daysLabel(ctx, days)} · ${hhmm(start)}–${hhmm(end)}"

    companion object {
        const val WEEKDAYS = 0b0011111
        const val WEEKEND = 0b1100000
        const val ALL_DAYS = 0b1111111

        fun hhmm(m: Int) = "%02d:%02d".format(m / 60, m % 60)
        fun daysLabel(ctx: android.content.Context, d: Int): String = when (d) {
            ALL_DAYS -> ctx.getString(R.string.days_all)
            WEEKDAYS -> ctx.getString(R.string.days_weekdays)
            WEEKEND -> ctx.getString(R.string.days_weekend)
            else -> java.time.DayOfWeek.entries.filterIndexed { i, _ -> d and (1 shl i) != 0 }
                .joinToString(" ") { it.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.getDefault()) }
        }
    }
}

/** Siempre (sin horario) o solo dentro de las franjas. */
data class Schedule(val alwaysOn: Boolean = true, val ranges: List<TimeRange> = emptyList()) {
    /** [day]: 0 = lunes … 6 = domingo. */
    fun isActive(day: Int, minute: Int): Boolean =
        alwaysOn || ranges.any { it.covers(day, minute) }

    fun serialize(): String =
        (if (alwaysOn) "1" else "0") + ";" + ranges.joinToString("|") { "${it.days},${it.start},${it.end}" }

    companion object {
        fun parse(s: String?): Schedule {
            if (s.isNullOrBlank()) return Schedule()
            val parts = s.split(";", limit = 2)
            val ranges = parts.getOrNull(1).orEmpty().split("|").mapNotNull { r ->
                val n = r.split(",").mapNotNull { it.toIntOrNull() }
                if (n.size == 3) TimeRange(n[0], n[1], n[2]) else null
            }
            return Schedule(parts[0] != "0", ranges)
        }
    }
}

data class Config(
    val categories: Set<Category> = Category.entries.toSet(),
    val schedule: Schedule = Schedule(),
    /** Pausa más larga permitida; los tres botones salen de [PAUSE_PRESETS]. */
    val maxPause: Int = 15,
    val cooldownMin: Int = 120,
    /** Instagram: dejar ver el Reel que te mandan por mensaje (solo ese). */
    val igAllowDirect: Boolean = false,
    /** Instagram: dejar ver Reels del inicio de cuentas que sigues. */
    val igAllowFollowedHome: Boolean = false,
    /** Instagram: bloquear también Explorar (la lupa); buscar cuentas sigue funcionando. */
    val igBlockExplore: Boolean = false,
    /**
     * Límite diario: minutos de vídeos cortos al día (entre todas las apps). 0 = sin límite:
     * bloqueo total (solo con pausas).
     */
    val dailyLimitMin: Int = 0,
    /** Para otra pausa durante la espera: 0 = frase fija; N = texto al azar de N palabras. */
    val phraseWords: Int = 0,
) {
    val pauseOptions: List<Int> get() = PAUSE_PRESETS[maxPause] ?: PAUSE_PRESETS.getValue(15)

    companion object {
        val PAUSE_PRESETS = linkedMapOf(
            5 to listOf(2, 3, 5),
            10 to listOf(3, 5, 10),
            15 to listOf(5, 10, 15),
            20 to listOf(5, 10, 20),
            30 to listOf(10, 20, 30),
        )
        val COOLDOWN_CHOICES = listOf(30, 60, 120, 180, 240, 360, 480, 720, 1440)
        val DAILY_LIMIT_CHOICES = listOf(0, 5, 10, 15, 20, 30, 45, 60)

        /** Lee la configuración de lo guardado (preferencias o copia de seguridad). */
        fun fromMap(m: Map<String, *>): Config {
            val d = Config()
            fun int(k: String, def: Int) = (m[k] as? Number)?.toInt() ?: def
            fun bool(k: String, def: Boolean) = m[k] as? Boolean ?: def
            val cats = (m["categories"] as? Collection<*>)
                ?.mapNotNull { n -> Category.entries.firstOrNull { it.name == n } }?.toSet()
            return Config(
                categories = cats ?: d.categories,
                schedule = Schedule.parse(m["schedule"] as? String),
                maxPause = int("max_pause", d.maxPause).takeIf { it in PAUSE_PRESETS } ?: d.maxPause,
                cooldownMin = int("cooldown_min", d.cooldownMin),
                igAllowDirect = bool("ig_allow_direct", d.igAllowDirect),
                igAllowFollowedHome = bool("ig_allow_followed_home", d.igAllowFollowedHome),
                igBlockExplore = bool("ig_block_explore", d.igBlockExplore),
                dailyLimitMin = int("daily_limit_min", d.dailyLimitMin)
                    .takeIf { it in DAILY_LIMIT_CHOICES } ?: d.dailyLimitMin,
                phraseWords = int("phrase_words", d.phraseWords)
                    .takeIf { it in Phrase.CHOICES } ?: d.phraseWords,
            )
        }

        fun cooldownLabel(min: Int) = when {
            min < 60 -> "$min min"
            min % 60 == 0 -> "${min / 60} h"
            else -> "${min / 60} h ${min % 60} min"
        }
    }
}

/** Cuenta del límite diario (lógica pura). */
object Budget {
    /** Lo que se suma por cada comprobación: tapa los huecos (pantalla apagada, otra app). */
    const val MAX_STEP_MS = 6_000L

    fun remainingMs(limitMin: Int, usedMs: Long): Long =
        if (limitMin <= 0) 0 else (limitMin * 60_000L - usedMs).coerceAtLeast(0)

    fun step(elapsedMs: Long): Long = elapsedMs.coerceIn(0, MAX_STEP_MS)

    fun label(ms: Long): String {
        val min = (ms + 59_999) / 60_000
        return if (min <= 1) "1 min" else "$min min"
    }
}

object Rules {
    private const val WEEK_MINUTES = 7 * 1440

    /** ¿El cambio de [old] a [new] deja algo menos bloqueado? */
    fun isRelaxing(old: Config, new: Config): Boolean =
        !new.categories.containsAll(old.categories) ||
            new.cooldownMin < old.cooldownMin ||
            new.maxPause > old.maxPause ||
            (new.igAllowDirect && !old.igAllowDirect) ||
            (new.igAllowFollowedHome && !old.igAllowFollowedHome) ||
            (old.igBlockExplore && !new.igBlockExplore) ||
            limitRelaxes(old.dailyLimitMin, new.dailyLimitMin) ||
            new.phraseWords < old.phraseWords ||
            scheduleRelaxes(old.schedule, new.schedule)

    /** 0 = sin límite (bloqueo total, lo más estricto). Pasar a límite o subirlo afloja. */
    fun limitRelaxes(old: Int, new: Int): Boolean = when {
        new == old -> false
        old == 0 -> true
        new == 0 -> false
        else -> new > old
    }

    /** Hay algún minuto de la semana bloqueado antes y no después. */
    fun scheduleRelaxes(old: Schedule, new: Schedule): Boolean {
        if (new.alwaysOn) return false
        for (m in 0 until WEEK_MINUTES) {
            val day = m / 1440
            val minute = m % 1440
            if (old.isActive(day, minute) && !new.isActive(day, minute)) return true
        }
        return false
    }

    /**
     * Anti-trampas del horario: si la hora del teléfono se ha movido respecto al reloj
     * interno más de 5 min desde la última referencia, se bloquea como "siempre".
     * [offsetNow] = horaPared - relojInterno ahora; [baseline] = el guardado (null = sin referencia).
     */
    fun clockTampered(offsetNow: Long, baseline: Long?): Boolean =
        baseline != null && kotlin.math.abs(offsetNow - baseline) > 5 * 60_000L
}
