package com.sinreels.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Copia de seguridad de ajustes y estadísticas en un archivo JSON que eliges tú (Drive,
 * Descargas…). No incluye el estado de pausa/espera (anti-trampas).
 *
 * Al importar:
 *  - Las estadísticas se FUSIONAN: se toma el valor mayor y nunca se borra nada, así que
 *    importar no quita pausas de la racha ni minutos ya usados del límite diario.
 *  - Los ajustes solo se aplican si no aflojan el bloqueo, o si estás en pausa (misma regla
 *    que en Ajustes).
 */
object Backup {
    const val VERSION = 1

    // ---------------------------------------------------------------- JSON (puro)
    fun encode(settings: Map<String, *>, stats: Map<String, *>, budget: Map<String, *>): String =
        JSONObject()
            .put("app", "SinReels")
            .put("version", VERSION)
            .put("settings", section(settings.filterKeys { !it.startsWith("clock_") }))
            .put("stats", section(stats))
            .put("budget", section(budget))
            .toString(2)

    data class Data(
        val settings: Map<String, Any?>,
        val stats: Map<String, Any?>,
        val budget: Map<String, Any?>,
    )

    /** null si el archivo no es una copia de SinReels. */
    fun decode(json: String): Data? = runCatching {
        val o = JSONObject(json)
        if (o.optString("app") != "SinReels") return null
        Data(read(o.optJSONObject("settings")), read(o.optJSONObject("stats")), read(o.optJSONObject("budget")))
    }.getOrNull()

    // Cada valor guarda su tipo, para restaurarlo igual (Int ≠ Long en las preferencias).
    private fun section(m: Map<String, *>): JSONObject {
        val o = JSONObject()
        m.forEach { (k, v) ->
            val e = when (v) {
                is Boolean -> JSONObject().put("t", "b").put("v", v)
                is Int -> JSONObject().put("t", "i").put("v", v)
                is Long -> JSONObject().put("t", "l").put("v", v)
                is String -> JSONObject().put("t", "s").put("v", v)
                is Set<*> -> JSONObject().put("t", "set").put("v", JSONArray(v.map { it.toString() }))
                else -> null
            }
            if (e != null) o.put(k, e)
        }
        return o
    }

    private fun read(o: JSONObject?): Map<String, Any?> {
        o ?: return emptyMap()
        val out = HashMap<String, Any?>()
        for (k in o.keys()) {
            val e = o.optJSONObject(k) ?: continue
            out[k] = when (e.optString("t")) {
                "b" -> e.getBoolean("v")
                "i" -> e.getInt("v")
                "l" -> e.getLong("v")
                "s" -> e.getString("v")
                "set" -> e.getJSONArray("v").let { a -> (0 until a.length()).map { a.getString(it) }.toSet() }
                else -> continue
            }
        }
        return out
    }

    /** Fusiona sin perder nada: números → el mayor; true gana a false; el resto, lo actual. */
    fun merge(current: Map<String, *>, incoming: Map<String, Any?>): Map<String, Any?> {
        val out = HashMap<String, Any?>(current)
        incoming.forEach { (k, v) ->
            val cur = current[k]
            out[k] = when {
                cur == null -> v
                cur is Int && v is Int -> maxOf(cur, v)
                cur is Long && v is Long -> maxOf(cur, v)
                cur is Boolean && v is Boolean -> cur || v
                // "since" (día de instalación): el más antiguo.
                k == "since" && cur is String && v is String -> minOf(cur, v)
                else -> cur
            }
        }
        return out
    }

    // ---------------------------------------------------------------- en el móvil
    fun export(ctx: Context): String =
        encode(BlockSettings.all(ctx), Stats.all(ctx), DailyBudget.all(ctx))

    enum class Result { ALL, STATS_ONLY, INVALID }

    /** Importa; [canRelax]: si se pueden aplicar ajustes que aflojan el bloqueo. */
    fun import(ctx: Context, json: String, canRelax: Boolean): Result {
        val data = decode(json) ?: return Result.INVALID
        Stats.restore(ctx, merge(Stats.all(ctx), data.stats))
        @Suppress("UNCHECKED_CAST")
        DailyBudget.restore(ctx, merge(DailyBudget.all(ctx), data.budget)
            .filterValues { it is Long } as Map<String, Long>)
        val incoming = Config.fromMap(data.settings)
        if (Rules.isRelaxing(BlockSettings.config(ctx), incoming) && !canRelax) return Result.STATS_ONLY
        BlockSettings.restore(ctx, data.settings)
        return Result.ALL
    }
}
