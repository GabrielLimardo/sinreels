package com.sinreels.app

import android.view.accessibility.AccessibilityNodeInfo

/** Vista mínima de un nodo de pantalla (permite testear sin teléfono). */
interface ScreenNode {
    val id: String?
    val text: CharSequence?
    val desc: CharSequence?
    val visible: Boolean
    /** Pestaña seleccionada (barras de navegación de Facebook/Snapchat). */
    val selected: Boolean get() = false
    /** Campo de texto, con foco o mostrando su texto de ayuda (para "estás buscando"). */
    val editable: Boolean get() = false
    val focused: Boolean get() = false
    val showingHint: Boolean get() = false
    /** Pulsa/enfoca este elemento (para llevarte al buscador). false si no se pudo. */
    fun click(): Boolean = false
    val childCount: Int
    fun child(i: Int): ScreenNode?
    /** Búsqueda directa por ID completo (barata). null = no disponible: se recorre el árbol. */
    fun findById(fullId: String): List<ScreenNode>? = null
}

/** Adaptador para el árbol real de accesibilidad. */
class A11yNode(private val n: AccessibilityNodeInfo) : ScreenNode {
    override val id get() = n.viewIdResourceName
    override val text get() = n.text
    override val desc get() = n.contentDescription
    override val visible get() = n.isVisibleToUser
    override val selected get() = n.isSelected
    override val editable get() = n.isEditable
    override val focused get() = n.isFocused
    override val showingHint get() = n.isShowingHintText
    override fun click(): Boolean =
        n.performAction(AccessibilityNodeInfo.ACTION_CLICK) || n.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
    override val childCount get() = n.childCount
    override fun child(i: Int) = n.getChild(i)?.let { A11yNode(it) }
    override fun findById(fullId: String): List<ScreenNode> =
        n.findAccessibilityNodeInfosByViewId(fullId).map { A11yNode(it) }
}

/**
 * Reglas de detección. Si Instagram o YouTube cambian sus IDs internos en una
 * actualización, basta con añadir el nuevo ID a estas listas.
 */
object Detector {

    /** [category]: su interruptor en Ajustes (null = protección, siempre activa). */
    enum class Hit(val messageRes: Int, val category: Category?) {
        INSTAGRAM_REELS(R.string.hit_instagram_reels, Category.INSTAGRAM),
        INSTAGRAM_EXPLORE(R.string.hit_instagram_explore, Category.INSTAGRAM),
        YOUTUBE_SHORTS(R.string.hit_youtube_shorts, Category.YOUTUBE),
        TIKTOK(R.string.hit_tiktok, Category.TIKTOK),
        BROWSER(R.string.hit_browser, Category.BROWSER),
        /** Plus: una web de tu lista (va con el interruptor del navegador). */
        CUSTOM_SITE(R.string.hit_custom_site, Category.BROWSER),
        FACEBOOK_REELS(R.string.hit_facebook_reels, Category.FACEBOOK),
        SNAPCHAT_SPOTLIGHT(R.string.hit_snapchat_spotlight, Category.SNAPCHAT),
        PROTECTION(R.string.hit_protection, null),
    }

    /** TikTok entero es vídeo corto: se bloquea la app completa (todas sus variantes). */
    val TIKTOK_PACKAGES = setOf(
        "com.zhiliaoapp.musically",
        "com.ss.android.ugc.trill",
        "com.zhiliaoapp.musically.go",
        "com.ss.android.ugc.aweme",
        "com.ss.android.ugc.tiktok.lite",
    )

    const val INSTAGRAM = "com.instagram.android"
    val YOUTUBE_PACKAGES = setOf(
        "com.google.android.youtube",
        "app.revanced.android.youtube",   // clientes modificados de YouTube
        "app.rvx.android.youtube",
    )

    // Fragmentos de ID de vista que solo aparecen cuando el reproductor de Reels está en pantalla.
    // (Ojo: en Instagram "reel_viewer" son las Historias, por eso no se usa.)
    private val BUILTIN_IG_REEL_IDS = listOf(
        "clips_viewer_view_pager",
        "clips_viewer_container",
        "clips_video_container",
        "clips_ufi_component",
        "clips_media_component",
    )

    // Respaldo: fragmentos más amplios por si una actualización renombra los IDs de arriba
    // (p. ej. "clips_viewer_view_pager_v2"). Solo se buscan al cambiar de pantalla.
    private val BUILTIN_IG_FALLBACK = listOf("clips_viewer", "clips_video", "clips_ufi", "clips_media")
    private val BUILTIN_YT_FALLBACK = listOf("reel_player", "reel_watch", "shorts_player", "shorts_video")

    // En YouTube, la estantería de Shorts del inicio ("reel_shelf") no se bloquea; solo el reproductor.
    private val BUILTIN_YT_SHORTS_IDS = listOf(
        "reel_recycler",
        "reel_player_page_container",
        "reel_watch_player",
        "reel_player_overlay",
        "shorts_player",
    )

    val BROWSER_PACKAGES = setOf(
        "com.android.chrome", "com.chrome.beta", "com.chrome.dev",
        "com.sec.android.app.sbrowser", "org.mozilla.firefox", "org.mozilla.firefox_beta",
        "com.microsoft.emmx", "com.brave.browser", "com.opera.browser", "com.opera.mini.native",
        "com.duckduckgo.mobile.android", "com.vivaldi.browser", "com.mi.globalbrowser",
        "com.kiwibrowser.browser", "org.chromium.chrome",
    )

    private val BUILTIN_URL_PATTERNS = listOf(
        Regex("""(^|[/.])tiktok\.com"""),
        Regex("""instagram\.com/(reels?|reel)/"""),
        Regex("""instagram\.com/reels"""),
        Regex("""youtube\.com/shorts"""),
        Regex("""youtu\.be/shorts"""),
        Regex("""facebook\.com/reels?/"""),
        Regex("""snapchat\.com/spotlight"""),
    )

    // Facebook y Snapchat apenas exponen IDs: se reconoce la pestaña seleccionada por su nombre.
    // (Experimental: verificar en un móvil real; si no funciona, sacar un "uiautomator dump".)
    val FACEBOOK_PACKAGES = setOf("com.facebook.katana", "com.facebook.lite")
    const val SNAPCHAT = "com.snapchat.android"
    private val FACEBOOK_TAB_WORDS = listOf("reels")
    private val SNAPCHAT_TAB_WORDS = listOf("spotlight")

    // Pantallas del sistema desde las que se podría quitar la protección.
    val SETTINGS_PACKAGES = setOf(
        "com.android.settings",
        "com.google.android.packageinstaller",
        "com.android.packageinstaller",
        "com.samsung.accessibility",
        "com.samsung.android.lool",
        "com.miui.securitycenter",
        "com.coloros.safecenter",
        "com.oplus.battery",
        "com.google.android.permissioncontroller",
    )

    private val DANGER_WORDS = listOf(
        // español
        "desinstalar", "forzar detención", "forzar cierre", "detener", "desactivar",
        "usar sinreels", "borrar almacenamiento", "borrar datos",
        // de / it / fr / pt
        "deinstallieren", "beenden erzwingen", "stopp erzwingen", "deaktivieren", "sinreels verwenden",
        "speicher löschen", "daten löschen", "speicherinhalt löschen",
        "disinstalla", "arresto forzato", "forza interruzione", "disattiva", "usa sinreels",
        "cancella dati", "cancella memoria", "svuota memoria",
        "désinstaller", "forcer l'arrêt", "forcer l’arrêt", "désactiver", "utiliser sinreels",
        "effacer les données", "vider le stockage", "effacer le stockage",
        "forçar parada", "forçar paragem", "forçar interrupção", "desativar", "limpar armazenamento",
        "limpar dados",
        // inglés
        "uninstall", "force stop", "deactivate", "turn off", "use sinreels",
        "clear storage", "clear data",
    )

    /**
     * Protección de los ajustes (te saca de "Desinstalar", "Forzar detención"…). Solo en la
     * versión "full": Google Play no permite usar accesibilidad para eso.
     */
    @Volatile var protectSettings = true

    // --- Reglas efectivas: las integradas + las importadas (que solo suman; ver DetectionRules) ---
    @Volatile private var INSTAGRAM_REEL_IDS = BUILTIN_IG_REEL_IDS
    @Volatile private var INSTAGRAM_FALLBACK = BUILTIN_IG_FALLBACK
    @Volatile private var YOUTUBE_SHORTS_IDS = BUILTIN_YT_SHORTS_IDS
    @Volatile private var YOUTUBE_FALLBACK = BUILTIN_YT_FALLBACK
    @Volatile private var BLOCKED_URL_PATTERNS = BUILTIN_URL_PATTERNS

    /** Reglas importadas en este momento (vacío = solo las integradas). */
    @Volatile var extraRules: DetectionRules = DetectionRules.EMPTY
        private set

    fun setExtraRules(r: DetectionRules) {
        extraRules = r
        INSTAGRAM_REEL_IDS = (BUILTIN_IG_REEL_IDS + r.igReelIds).distinct()
        INSTAGRAM_FALLBACK = (BUILTIN_IG_FALLBACK + r.igFallback).distinct()
        YOUTUBE_SHORTS_IDS = (BUILTIN_YT_SHORTS_IDS + r.ytShortsIds).distinct()
        YOUTUBE_FALLBACK = (BUILTIN_YT_FALLBACK + r.ytFallback).distinct()
        BLOCKED_URL_PATTERNS = BUILTIN_URL_PATTERNS + r.urlPatterns.mapNotNull { runCatching { Regex(it) }.getOrNull() }
    }

    /** Plus: webs propias (las fija el servicio desde Ajustes; vacío sin Plus). */
    @Volatile var customSites: Set<String> = emptySet()

    /**
     * Pantallas de inicio: no se lee nada en ellas; solo sirven para saber que saliste de
     * Instagram (y olvidar de dónde venías para las excepciones).
     */
    val LAUNCHER_PACKAGES = setOf(
        "com.sec.android.app.launcher",            // Samsung
        "com.google.android.apps.nexuslauncher",  // Pixel
        "com.android.launcher3", "com.miui.home", "com.huawei.android.launcher",
        "com.oppo.launcher", "net.oneplus.launcher", "com.motorola.launcher3",
        "com.teslacoilsw.launcher", "com.microsoft.launcher",
    )

    /** Apps que vigilamos; los eventos de cualquier otra (barra de estado, teclado…) se ignoran. */
    fun isWatched(pkg: String) =
        pkg in TIKTOK_PACKAGES || pkg == INSTAGRAM || pkg in YOUTUBE_PACKAGES ||
            pkg in BROWSER_PACKAGES || (protectSettings && pkg in SETTINGS_PACKAGES) ||
            pkg in FACEBOOK_PACKAGES || pkg == SNAPCHAT || pkg in LAUNCHER_PACKAGES

    /** [deep]: además busca con los IDs de respaldo (más caro; solo al cambiar de pantalla). */
    /** [igExplore]: bloquear también Explorar de Instagram (opción de Ajustes). */
    fun check(pkg: String, root: ScreenNode?, deep: Boolean = false, igExplore: Boolean = false): Hit? {
        if (pkg in TIKTOK_PACKAGES) return Hit.TIKTOK
        root ?: return null
        return when {
            pkg == INSTAGRAM -> when {
                hasAnyId(root, listOf(pkg), INSTAGRAM_REEL_IDS) ||
                    (deep && walkFindsId(root, INSTAGRAM_FALLBACK)) -> Hit.INSTAGRAM_REELS
                igExplore && igInExplore(root) -> Hit.INSTAGRAM_EXPLORE
                else -> null
            }
            pkg in YOUTUBE_PACKAGES ->
                // Los clientes modificados conservan a veces los IDs del YouTube original.
                if (hasAnyId(root, listOf(pkg, YOUTUBE_ORIGINAL), YOUTUBE_SHORTS_IDS) ||
                    (deep && walkFindsId(root, YOUTUBE_FALLBACK))
                ) Hit.YOUTUBE_SHORTS else null
            pkg in FACEBOOK_PACKAGES ->
                if (selectedTab(root, FACEBOOK_TAB_WORDS)) Hit.FACEBOOK_REELS else null
            pkg == SNAPCHAT ->
                if (selectedTab(root, SNAPCHAT_TAB_WORDS)) Hit.SNAPCHAT_SPOTLIGHT else null
            pkg in BROWSER_PACKAGES -> when {
                browserShowsBlockedUrl(pkg, root) -> Hit.BROWSER
                customSites.isNotEmpty() && browserShowsCustomSite(pkg, root) -> Hit.CUSTOM_SITE
                else -> null
            }
            pkg in SETTINGS_PACKAGES ->
                if (protectSettings && isTamperScreen(root)) Hit.PROTECTION else null
            else -> null
        }
    }

    private const val YOUTUBE_ORIGINAL = "com.google.android.youtube"

    // --- Excepciones de Instagram (configurables): Reels de mensajes y de cuentas que sigues ---

    /** Dónde estabas en Instagram antes de abrir un Reel. */
    enum class IgPlace { HOME, DIRECT, OTHER }

    // Chat de mensajes directos: la caja para escribir y la cabecera del hilo.
    private val IG_DIRECT_IDS = listOf(
        "row_thread_composer_edittext", "thread_composer_edittext", "row_thread_composer",
        "direct_thread", "thread_title",
    )
    // Publicaciones del feed (visto en un S25 con Instagram 456).
    private val IG_FEED_POST_IDS = listOf("row_feed_profile_header", "row_feed_photo_profile_name")
    private val IG_HOME_WORDS = listOf("inicio", "home", "início", "startseite", "accueil", "pagina principale")
    private val IG_DIRECT_WORDS = listOf("message", "messages", "mensajes", "mensaje", "direct",
        "nachrichten", "nachricht", "messaggi", "messaggio", "mensagens", "mensagem")
    private val IG_REELS_TAB_WORDS = listOf("reels")
    // Botón "Seguir" junto al autor = no sigues a esa cuenta.
    private val FOLLOW_WORDS = setOf("seguir", "follow", "seguir de vuelta", "follow back",
        "folgen", "ebenfalls folgen", "segui", "segui anche tu", "suivre", "suivre en retour", "seguir de volta")
    // Nombre de usuario: al menos una letra (si no, "108" Me gusta pasaría por un autor).
    private val USERNAME = Regex("""^(?=[a-z0-9._]*[a-z])[a-z0-9._]{2,30}$""")

    /**
     * Para el informe de fallos: devuelve la etiqueta solo si es una palabra conocida y pública
     * (pestañas, "Seguir"...). Cualquier otro texto (nombres, mensajes) se descarta.
     */
    fun safeLabel(s: CharSequence?): String? {
        val t = s?.toString()?.lowercase()?.trim() ?: return null
        val known = IG_HOME_WORDS + IG_DIRECT_WORDS + IG_REELS_TAB_WORDS + IG_SEARCH_WORDS +
            FACEBOOK_TAB_WORDS + SNAPCHAT_TAB_WORDS + FOLLOW_WORDS
        return t.takeIf { known.any { w -> t == w || t.startsWith("$w ") } }
    }

    /** Pantalla de Instagram sin Reel: ¿inicio, un chat o algo más? */
    fun igPlace(root: ScreenNode): IgPlace = when {
        hasAnyId(root, listOf(INSTAGRAM), IG_DIRECT_IDS) -> IgPlace.DIRECT
        // Bandeja de mensajes (pestaña Message): de ahí se entra a los chats.
        igTabSelected(root, "direct_tab", IG_DIRECT_WORDS) -> IgPlace.DIRECT
        igTabSelected(root, "feed_tab", IG_HOME_WORDS) -> IgPlace.HOME
        // Feed "Siguiendo"/"Favoritos": la barra de abajo se oculta, pero hay publicaciones del feed.
        hasAnyId(root, listOf(INSTAGRAM), IG_FEED_POST_IDS) -> IgPlace.HOME
        else -> IgPlace.OTHER
    }

    private val IG_SEARCH_WORDS = listOf("search", "explore", "buscar", "explorar", "búsqueda",
        "suche", "suchen", "entdecken", "cerca", "esplora", "rechercher", "recherche", "explorer", "pesquisar", "pesquisa")

    /** Pestaña Explorar (lupa) y no estás escribiendo una búsqueda. */
    fun igInExplore(root: ScreenNode): Boolean =
        igTabSelected(root, "search_tab", IG_SEARCH_WORDS) && !typingSearch(root)

    // Resultados/recientes del buscador (vistos en un S25 con Instagram 456).
    private val IG_SEARCH_RESULT_IDS = listOf("row_search_user_username", "row_search_keyword_title", "row_search_hashtag")

    /** Estás en el buscador (lista de cuentas/recientes, o escribiendo). */
    fun igInSearchUi(root: ScreenNode): Boolean =
        typingSearch(root) || hasAnyId(root, listOf(INSTAGRAM), IG_SEARCH_RESULT_IDS)

    /** El buscador de Explorar (campo de texto visible), para llevarte a él. */
    fun igSearchField(root: ScreenNode): ScreenNode? {
        root.findById("$INSTAGRAM:id/action_bar_search_edit_text")?.firstOrNull { it.visible }?.let { return it }
        var field: ScreenNode? = null
        walk(root) { node ->
            if (node.visible && node.editable) field = node
            field == null
        }
        return field
    }

    private fun typingSearch(root: ScreenNode): Boolean {
        var typing = false
        walk(root) { node ->
            if (node.visible && node.editable &&
                (node.focused || (!node.showingHint && !node.text.isNullOrBlank()))
            ) typing = true
            !typing
        }
        return typing
    }

    /** El Reel está en la pestaña Reels (esa siempre se bloquea). */
    fun igInReelsTab(root: ScreenNode) = igTabSelected(root, "clips_tab", IG_REELS_TAB_WORDS)

    private fun igTabSelected(root: ScreenNode, tabId: String, words: List<String>): Boolean {
        root.findById("$INSTAGRAM:id/$tabId")?.let { tabs ->
            // Visible: al abrir un Reel desde el inicio, Instagram marca la pestaña Reels
            // aunque la barra esté oculta.
            if (tabs.isNotEmpty()) return tabs.any { it.selected && it.visible }
        }
        var found = false
        walk(root) { node ->
            if (node.selected && node.visible) {
                val id = node.id.orEmpty()
                val label = (node.desc ?: node.text)?.toString()?.lowercase()?.trim().orEmpty()
                if (id.endsWith(tabId) || words.any { label == it || label.startsWith("$it ") }) found = true
            }
            !found
        }
        return found
    }

    /** En el Reel hay un botón "Seguir": su autor es una cuenta que no sigues. */
    fun igAuthorNotFollowed(root: ScreenNode): Boolean {
        var found = false
        walk(root) { node ->
            if (node.visible) {
                val t = (node.text ?: node.desc)?.toString()?.lowercase()?.trim()
                if (t != null && t in FOLLOW_WORDS) found = true
            }
            !found
        }
        return found
    }

    /**
     * Diagnóstico (solo con `adb shell settings put global sinreels_diag 1`): resume la pantalla
     * de Instagram con IDs relevantes, pestañas seleccionadas y botones "Seguir". Sin textos
     * de mensajes: solo el nombre de autor que detectaría la app.
     */
    fun igDiag(root: ScreenNode): String {
        val ids = sortedSetOf<String>(); val sel = sortedSetOf<String>(); val fol = sortedSetOf<String>()
        walk(root) { node ->
            if (node.visible) {
                val id = node.id?.substringAfter(":id/")
                if (id != null && DIAG_ID.containsMatchIn(id)) ids += id
                if (node.selected) sel += (id ?: "?") + "=" + (node.desc ?: "").toString().take(20)
                val t = (node.text ?: node.desc)?.toString()?.lowercase()?.trim()
                if (t != null && t in FOLLOW_WORDS) fol += "${id ?: "?"}:$t"
            }
            true
        }
        return "place=${igPlace(root)} reelsTab=${igInReelsTab(root)} author=${igReelAuthor(root)} " +
            "notFollowed=${igAuthorNotFollowed(root)} sel=$sel follow=$fol ids=$ids"
    }
    private val DIAG_ID = Regex("clips|thread|composer|direct|follow|author|username|reel|tab|feed|viewer|message")

    /** Nombre del autor del Reel en pantalla (para notar si pasas a otro Reel). */
    fun igReelAuthor(root: ScreenNode): String? {
        var byId: String? = null
        var firstName: String? = null
        walk(root) { node ->
            val t = node.text?.toString()?.trim()
            if (node.visible && !t.isNullOrEmpty()) {
                val id = node.id.orEmpty()
                if (byId == null && (id.contains("username") || id.contains("author")) && USERNAME.matches(t.lowercase()))
                    byId = t
                if (firstName == null && USERNAME.matches(t) && t.lowercase() !in FOLLOW_WORDS) firstName = t
            }
            byId == null
        }
        return byId ?: firstName
    }

    /**
     * ¿Hay en pantalla alguna vista con estos IDs? Primero pregunta directamente a Android
     * (unas pocas consultas en vez de recorrer miles de nodos: ahorra CPU y batería).
     */
    private fun hasAnyId(root: ScreenNode, prefixes: List<String>, fragments: List<String>): Boolean {
        var supported = true
        for (prefix in prefixes.distinct()) for (frag in fragments) {
            val hits = root.findById("$prefix:id/$frag")
            if (hits == null) { supported = false; break }
            if (hits.any { it.visible }) return true
        }
        if (supported) return false
        // Sin búsqueda directa (tests): recorrido completo.
        return walkFindsId(root, fragments)
    }

    private fun walkFindsId(root: ScreenNode, fragments: List<String>): Boolean {
        var found = false
        walk(root) { node ->
            val id = node.id
            if (id != null && fragments.any { id.contains(it) } && node.visible) {
                found = true
            }
            !found
        }
        return found
    }

    /** Una pestaña seleccionada cuyo texto o descripción empieza por una de [words]. */
    private fun selectedTab(root: ScreenNode, words: List<String>): Boolean {
        var found = false
        walk(root) { node ->
            if (node.selected && node.visible) {
                val label = (node.desc ?: node.text)?.toString()?.lowercase()?.trim().orEmpty()
                if (words.any { label.startsWith(it) }) found = true
            }
            !found
        }
        return found
    }

    private fun browserShowsBlockedUrl(pkg: String, root: ScreenNode): Boolean {
        // Vía rápida: la barra de direcciones de Chrome y derivados.
        root.findById("$pkg:id/url_bar")?.firstOrNull()?.let { bar ->
            return isBlockedUrl(bar.text)
        }
        var found = false
        walk(root) { node ->
            val id = node.id.orEmpty()
            val isUrlBar = id.contains("url_bar") || id.contains("url_field") ||
                id.contains("location_bar") || id.contains("mozac_browser_toolbar_url_view") ||
                id.contains("search_box") || id.contains("omnibox")
            if (isUrlBar) {
                if (isBlockedUrl(node.text)) found = true
            }
            !found
        }
        return found
    }

    private fun browserShowsCustomSite(pkg: String, root: ScreenNode): Boolean {
        val sites = customSites
        root.findById("$pkg:id/url_bar")?.firstOrNull()?.let { bar ->
            return Sites.matches(bar.text?.toString(), sites)
        }
        var found = false
        walk(root) { node ->
            val id = node.id.orEmpty()
            val isUrlBar = id.contains("url_bar") || id.contains("url_field") ||
                id.contains("location_bar") || id.contains("mozac_browser_toolbar_url_view") ||
                id.contains("search_box") || id.contains("omnibox")
            if (isUrlBar && Sites.matches(node.text?.toString(), sites)) found = true
            !found
        }
        return found
    }

    /** También mira la dirección decodificada (p. ej. consent.youtube.com/...?continue=...%2Fshorts). */
    private fun isBlockedUrl(raw: CharSequence?): Boolean {
        val text = raw?.toString()?.lowercase() ?: return false
        if (BLOCKED_URL_PATTERNS.any { it.containsMatchIn(text) }) return true
        if ('%' !in text) return false
        val decoded = runCatching { java.net.URLDecoder.decode(text, "UTF-8") }.getOrNull() ?: return false
        return BLOCKED_URL_PATTERNS.any { it.containsMatchIn(decoded) }
    }

    /** Pantalla de ajustes que menciona SinReels junto a una acción peligrosa. */
    private fun isTamperScreen(root: ScreenNode): Boolean {
        val sb = StringBuilder()
        walk(root) { node ->
            node.text?.let { sb.append(it).append('\n') }
            node.desc?.let { sb.append(it).append('\n') }
            sb.length < 20_000
        }
        val text = sb.toString().lowercase()
        if (!text.contains("sinreels")) return false
        return DANGER_WORDS.any { text.contains(it) }
    }

    /** Recorrido iterativo del árbol; [visit] devuelve false para detenerse. */
    private inline fun walk(root: ScreenNode, visit: (ScreenNode) -> Boolean) {
        val stack = ArrayDeque<ScreenNode>()
        stack.addLast(root)
        var visited = 0
        while (stack.isNotEmpty() && visited < 4000) {
            val node = stack.removeLast()
            visited++
            if (!visit(node)) return
            for (i in node.childCount - 1 downTo 0) {
                node.child(i)?.let { stack.addLast(it) }
            }
        }
    }
}
