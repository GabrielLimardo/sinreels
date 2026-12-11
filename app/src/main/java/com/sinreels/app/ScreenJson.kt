package com.sinreels.app

import org.json.JSONArray
import org.json.JSONObject

/**
 * Árbol de pantalla en JSON, sin datos personales. Lo usan el botón "Informar de un fallo"
 * (resumen para compartir) y los tests (fixtures en app/src/test/resources/fixtures):
 * un informe se puede añadir tal cual como fixture.
 *
 * Se guarda: IDs de vista, si es visible/seleccionado/editable, y solo estos textos:
 *  - en la barra de direcciones, el dominio y la primera parte de la ruta ("youtube.com/shorts/");
 *  - palabras conocidas y públicas (pestañas, "Seguir"...), ver [Detector.safeLabel].
 * Nunca nombres de usuario, mensajes ni el resto de textos.
 */
object ScreenJson {
    const val MAX_NODES = 2500

    private val URL_BAR = listOf("url_bar", "url_field", "location_bar", "mozac_browser_toolbar_url_view",
        "search_box", "omnibox")

    /** "https://m.youtube.com/shorts/abc?x=1" -> "m.youtube.com/shorts/". */
    fun safeUrl(text: CharSequence?): String? {
        val t = text?.toString()?.trim()?.lowercase() ?: return null
        val host = Sites.hostOf(t) ?: return null
        val path = t.substringAfter("://").substringAfter('/', "").substringBefore('?').substringBefore('#')
        val first = path.substringBefore('/')
        return if (first.isEmpty()) host else "$host/$first/"
    }

    fun dump(root: ScreenNode): JSONObject {
        var count = 0
        fun node(n: ScreenNode, depth: Int): JSONObject {
            count++
            val o = JSONObject()
            n.id?.let { o.put("id", it) }
            val isUrl = n.id?.let { id -> URL_BAR.any { id.contains(it) } } == true
            val text = if (isUrl) safeUrl(n.text) else Detector.safeLabel(n.text)
            text?.let { o.put("text", it) }
            Detector.safeLabel(n.desc)?.let { o.put("desc", it) }
            if (!n.visible) o.put("visible", false)
            if (n.selected) o.put("selected", true)
            if (n.editable) o.put("editable", true)
            if (n.focused) o.put("focused", true)
            if (n.showingHint) o.put("hint", true)
            val kids = JSONArray()
            if (depth < 60) for (i in 0 until n.childCount) {
                if (count >= MAX_NODES) break
                n.child(i)?.let { kids.put(node(it, depth + 1)) }
            }
            if (kids.length() > 0) o.put("children", kids)
            return o
        }
        return node(root, 0)
    }

    /** Nodo leído de un JSON (tests y revisión de informes). */
    class JsonNode(private val o: JSONObject) : ScreenNode {
        override val id: String? get() = o.optString("id").ifEmpty { null }
        override val text: CharSequence? get() = o.optString("text").ifEmpty { null }
        override val desc: CharSequence? get() = o.optString("desc").ifEmpty { null }
        override val visible get() = o.optBoolean("visible", true)
        override val selected get() = o.optBoolean("selected", false)
        override val editable get() = o.optBoolean("editable", false)
        override val focused get() = o.optBoolean("focused", false)
        override val showingHint get() = o.optBoolean("hint", false)
        override val childCount get() = o.optJSONArray("children")?.length() ?: 0
        override fun child(i: Int): ScreenNode? = o.optJSONArray("children")?.optJSONObject(i)?.let { JsonNode(it) }
    }

    /** Informe/fixture completo: app, versión, qué se esperaba y el árbol. */
    fun report(pkg: String, appVersion: String?, sinreelsVersion: String, hit: Detector.Hit?, root: ScreenNode): String =
        JSONObject()
            .put("sinreels_fixture", 1)
            .put("pkg", pkg)
            .put("app_version", appVersion ?: "?")
            .put("sinreels_version", sinreelsVersion)
            .put("detected", hit?.name ?: "NONE")
            .put("expect", "?")
            .put("deep", true)
            .put("tree", dump(root))
            .toString(1)
}
