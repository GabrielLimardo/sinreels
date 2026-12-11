package com.sinreels.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Reglas de detección como datos. Las integradas están en [Detector]; un archivo JSON
 * importado (por ejemplo, publicado en GitHub cuando Instagram cambia un ID) SOLO AÑADE
 * IDs o direcciones: nunca quita nada de lo integrado, así que importar no puede aflojar.
 * Sin internet: el usuario descarga el archivo y lo importa en Ajustes.
 *
 * Formato (ver docs/reglas-deteccion.md):
 * {"sinreels_rules": 1, "version": 3,
 *  "instagram_reel_ids": ["clips_viewer_view_pager_v2"], "instagram_fallback": [],
 *  "youtube_shorts_ids": [], "youtube_fallback": [], "url_patterns": ["example\\.com/shorts"]}
 */
data class DetectionRules(
    val version: Int = 0,
    val igReelIds: List<String> = emptyList(),
    val igFallback: List<String> = emptyList(),
    val ytShortsIds: List<String> = emptyList(),
    val ytFallback: List<String> = emptyList(),
    val urlPatterns: List<String> = emptyList(),
) {
    val isEmpty get() = igReelIds.isEmpty() && igFallback.isEmpty() && ytShortsIds.isEmpty() &&
        ytFallback.isEmpty() && urlPatterns.isEmpty()

    val count get() = igReelIds.size + igFallback.size + ytShortsIds.size + ytFallback.size + urlPatterns.size

    fun toJson(): String = JSONObject()
        .put("sinreels_rules", 1).put("version", version)
        .put("instagram_reel_ids", JSONArray(igReelIds)).put("instagram_fallback", JSONArray(igFallback))
        .put("youtube_shorts_ids", JSONArray(ytShortsIds)).put("youtube_fallback", JSONArray(ytFallback))
        .put("url_patterns", JSONArray(urlPatterns))
        .toString(2)

    /** Suma otras reglas (sin duplicados). */
    operator fun plus(o: DetectionRules) = DetectionRules(
        maxOf(version, o.version),
        (igReelIds + o.igReelIds).distinct(), (igFallback + o.igFallback).distinct(),
        (ytShortsIds + o.ytShortsIds).distinct(), (ytFallback + o.ytFallback).distinct(),
        (urlPatterns + o.urlPatterns).distinct(),
    )

    companion object {
        val EMPTY = DetectionRules()
        const val MAX_PER_LIST = 40

        private val ID = Regex("^[a-z0-9_]{5,60}$")
        private val IG_WORDS = listOf("clips", "reel")
        private val YT_WORDS = listOf("reel", "short")
        // Una dirección nueva no puede bloquear webs normales (protege de un archivo mal hecho).
        private val MUST_NOT_MATCH = listOf("", "google.com", "https://www.google.com/search?q=hola",
            "es.wikipedia.org/wiki/Reel", "github.com", "youtube.com/watch?v=abc", "instagram.com/")

        private fun ids(o: JSONObject, key: String, words: List<String>): List<String>? {
            val a = o.optJSONArray(key) ?: return emptyList()
            if (a.length() > MAX_PER_LIST) return null
            val out = (0 until a.length()).map { a.optString(it).trim().lowercase() }
            // Solo IDs de reproductores de vídeo corto: un fragmento genérico bloquearía todo.
            if (out.any { !ID.matches(it) || words.none { w -> it.contains(w) } }) return null
            return out.distinct()
        }

        fun validUrlPattern(p: String): Boolean {
            if (p.isBlank() || p.length > 120) return false
            val r = runCatching { Regex(p) }.getOrNull() ?: return false
            return MUST_NOT_MATCH.none { r.containsMatchIn(it) }
        }

        /** null si el archivo no es válido (se rechaza entero: o todo o nada). */
        fun parse(json: String): DetectionRules? = runCatching {
            val o = JSONObject(json)
            if (o.optInt("sinreels_rules", 0) != 1) return null
            val urls = o.optJSONArray("url_patterns")?.let { a ->
                if (a.length() > MAX_PER_LIST) return null
                (0 until a.length()).map { a.optString(it).trim() }
            } ?: emptyList()
            if (urls.any { !validUrlPattern(it) }) return null
            DetectionRules(
                version = o.optInt("version", 0),
                igReelIds = ids(o, "instagram_reel_ids", IG_WORDS) ?: return null,
                igFallback = ids(o, "instagram_fallback", IG_WORDS) ?: return null,
                ytShortsIds = ids(o, "youtube_shorts_ids", YT_WORDS) ?: return null,
                ytFallback = ids(o, "youtube_fallback", YT_WORDS) ?: return null,
                urlPatterns = urls.distinct(),
            )
        }.getOrNull()
    }
}

/** Guarda las reglas importadas y se las pasa al detector. */
object DetectionRulesStore {
    private const val PREFS = "sinreels_rules"

    private fun prefs(ctx: Context) = ctx.createDeviceProtectedStorageContext()
        .getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun load(ctx: Context): DetectionRules =
        prefs(ctx).getString("json", null)?.let { DetectionRules.parse(it) } ?: DetectionRules.EMPTY

    /** Aplica al detector lo guardado (al conectar el servicio y tras importar). */
    fun apply(ctx: Context) { Detector.setExtraRules(load(ctx)) }

    enum class Result { OK, INVALID }

    /** Importar solo suma a lo que ya había importado: nunca afloja. */
    fun import(ctx: Context, json: String): Result {
        val r = DetectionRules.parse(json) ?: return Result.INVALID
        val merged = load(ctx) + r
        prefs(ctx).edit().putString("json", merged.toJson()).commit()
        apply(ctx)
        return Result.OK
    }

    /** Quitar lo importado afloja la detección: quien llama debe comprobar que se puede. */
    fun clear(ctx: Context) {
        prefs(ctx).edit().clear().commit()
        apply(ctx)
    }
}
