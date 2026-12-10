package com.sinreels.app

import com.sinreels.app.Detector.Hit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DetectorTest {

    private class N(
        override val id: String? = null,
        override val text: CharSequence? = null,
        override val desc: CharSequence? = null,
        override val visible: Boolean = true,
        override val selected: Boolean = false,
        vararg val kids: N,
    ) : ScreenNode {
        override val childCount get() = kids.size
        override fun child(i: Int) = kids[i]
    }

    private fun screen(vararg kids: N) = N(id = "root", kids = kids)
    private fun id(pkg: String, name: String, visible: Boolean = true) =
        N(id = "$pkg:id/$name", visible = visible)
    private fun url(pkg: String, u: String, idName: String = "url_bar") =
        screen(N(id = "$pkg:id/$idName", text = u))

    private val IG = Detector.INSTAGRAM
    private val YT = "com.google.android.youtube"
    private val CHROME = "com.android.chrome"
    private val SETTINGS = "com.android.settings"

    // --- TikTok ---
    @Test fun tiktokSeBloqueaEntero() {
        for (p in Detector.TIKTOK_PACKAGES) assertEquals(p, Hit.TIKTOK, Detector.check(p, null))
    }

    // --- Instagram ---
    @Test fun instagramReelsSeBloquean() {
        assertEquals(Hit.INSTAGRAM_REELS,
            Detector.check(IG, screen(id(IG, "feed"), N(kids = arrayOf(id(IG, "clips_viewer_view_pager"))))))
        assertEquals(Hit.INSTAGRAM_REELS, Detector.check(IG, screen(id(IG, "clips_video_container"))))
    }

    @Test fun instagramFeedHistoriasYMensajesNoSeBloquean() {
        assertNull(Detector.check(IG, screen(id(IG, "feed_recycler"), id(IG, "clips_tab"))))
        assertNull("historias", Detector.check(IG, screen(id(IG, "reel_viewer_root"))))
        assertNull("mensajes", Detector.check(IG, screen(id(IG, "direct_thread"))))
    }

    @Test fun instagramReelInvisibleNoSeBloquea() {
        assertNull(Detector.check(IG, screen(id(IG, "clips_viewer_view_pager", visible = false))))
    }

    // --- YouTube ---
    @Test fun youtubeShortsSeBloquean() {
        assertEquals(Hit.YOUTUBE_SHORTS, Detector.check(YT, screen(id(YT, "reel_recycler"))))
        assertEquals(Hit.YOUTUBE_SHORTS, Detector.check(YT, screen(id(YT, "reel_player_page_container"))))
        val revanced = "app.revanced.android.youtube"
        assertEquals(Hit.YOUTUBE_SHORTS, Detector.check(revanced, screen(id(revanced, "reel_watch_player"))))
    }

    @Test fun youtubeNormalYEstanteriaNoSeBloquean() {
        assertNull(Detector.check(YT, screen(id(YT, "watch_player"), id(YT, "reel_shelf_header"))))
    }

    // --- Navegador ---
    @Test fun urlsBloqueadasEnNavegador() {
        for (u in listOf(
            "youtube.com/shorts/abc123", "https://m.youtube.com/shorts/x", "www.tiktok.com/@user",
            "tiktok.com", "vm.tiktok.com/ZM123", "instagram.com/reel/Cxyz/", "instagram.com/reels/",
            "https://www.instagram.com/reels/abc/",
        )) assertEquals(u, Hit.BROWSER, Detector.check(CHROME, url(CHROME, u)))
    }

    @Test fun urlsPermitidasEnNavegador() {
        for (u in listOf(
            "youtube.com/watch?v=abc", "instagram.com/p/abc", "google.com/search?q=hola",
            "notiktok.com", "instagram.com/",
        )) assertNull(u, Detector.check(CHROME, url(CHROME, u)))
    }

    @Test fun otrosNavegadores() {
        val ff = "org.mozilla.firefox"
        assertEquals(Hit.BROWSER, Detector.check(ff, url(ff, "tiktok.com", "mozac_browser_toolbar_url_view")))
        val sb = "com.sec.android.app.sbrowser"
        assertEquals(Hit.BROWSER, Detector.check(sb, url(sb, "youtube.com/shorts/z", "location_bar_edit_text")))
    }

    @Test fun textoDeLaPaginaNoEsLaUrl() {
        // Un artículo que menciona tiktok.com no se bloquea: solo cuenta la barra de direcciones.
        assertNull(Detector.check(CHROME, screen(N(id = "$CHROME:id/url_bar", text = "elpais.com"),
            N(text = "Visita tiktok.com para más"))))
    }

    // --- Ajustes (anti-desactivación) ---
    @Test fun infoDeLaAppProtegida() {
        val s = screen(N(text = "SinReels"), N(text = "Desinstalar"), N(text = "Forzar detención"))
        assertEquals(Hit.PROTECTION, Detector.check(SETTINGS, s))
        val en = screen(N(text = "SinReels"), N(text = "Uninstall"), N(text = "Force stop"))
        assertEquals(Hit.PROTECTION, Detector.check(SETTINGS, en))
    }

    @Test fun accesibilidadDeSinReelsProtegida() {
        val s = screen(N(text = "SinReels"), N(text = "Usar SinReels"), N(id = "switch", desc = "Usar SinReels"))
        assertEquals(Hit.PROTECTION, Detector.check(SETTINGS, s))
        assertEquals(Hit.PROTECTION,
            Detector.check("com.google.android.packageinstaller",
                screen(N(text = "SinReels"), N(text = "¿Quieres desinstalar esta app?"))))
    }

    @Test fun otrasAppsEnAjustesNoSeTocan() {
        assertNull(Detector.check(SETTINGS, screen(N(text = "WhatsApp"), N(text = "Desinstalar"))))
        assertNull("lista de accesibilidad",
            Detector.check(SETTINGS, screen(N(text = "Accesibilidad"), N(text = "SinReels"), N(text = "Activado"))))
    }

    // --- Varios ---
    @Test fun appsNormalesNoSeTocan() {
        assertNull(Detector.check("com.whatsapp", screen(id("com.whatsapp", "clips_viewer_view_pager"))))
        assertNull(Detector.check(IG, null))
    }

    @Test fun arbolEnormeNoCuelga() {
        var n = N(id = "$IG:id/clips_viewer_view_pager")
        repeat(10_000) { n = N(kids = arrayOf(n)) }
        // Límite de 4000 nodos: no lo encuentra, pero termina rápido y sin desbordar la pila.
        assertNull(Detector.check(IG, n))
    }

    @Test fun soloSeVigilanLasAppsRelevantes() {
        listOf(IG, "com.zhiliaoapp.musically", "com.google.android.youtube", "com.android.chrome",
            "com.android.settings", "com.google.android.packageinstaller")
            .forEach { assertEquals(it, true, Detector.isWatched(it)) }
        listOf("com.android.systemui", "com.whatsapp", "com.google.android.inputmethod.latin",
            "com.spotify.music", "com.klarna.android")
            .forEach { assertEquals(it, false, Detector.isWatched(it)) }
        // La pantalla de inicio se "vigila" solo para saber que saliste de Instagram.
        assertEquals(true, Detector.isWatched("com.sec.android.app.launcher"))
    }

    // --- Optimizaciones ---
    /** Nodo que, como el real, sabe buscar por ID directamente; cuenta las visitas al árbol. */
    private class Fast(val ids: Map<String, List<ScreenNode>>) : ScreenNode {
        var childVisits = 0
        override val id: String? = "root"
        override val text: CharSequence? = null
        override val desc: CharSequence? = null
        override val visible = true
        override val childCount get() = 1
        override fun child(i: Int): ScreenNode? { childVisits++; return null }
        override fun findById(fullId: String) = ids[fullId].orEmpty()
    }

    @Test fun reelsSeDetectanSinRecorrerLaPantalla() {
        val root = Fast(mapOf("$IG:id/clips_viewer_view_pager" to listOf(N(id = "x"))))
        assertEquals(Hit.INSTAGRAM_REELS, Detector.check(IG, root))
        assertEquals(0, root.childVisits)
    }

    @Test fun feedSinReelsNoRecorreLaPantalla() {
        val root = Fast(emptyMap())
        assertNull(Detector.check(IG, root))
        assertNull(Detector.check(YT, root))
        assertEquals(0, root.childVisits)
    }

    @Test fun reelOcultoNoCuentaEnLaViaRapida() {
        val root = Fast(mapOf("$IG:id/clips_viewer_view_pager" to listOf(N(id = "x", visible = false))))
        assertNull(Detector.check(IG, root))
    }

    @Test fun youtubeModificadoConIdsDelOriginal() {
        val root = Fast(mapOf("$YT:id/reel_watch_player" to listOf(N(id = "x"))))
        assertEquals(Hit.YOUTUBE_SHORTS, Detector.check("app.revanced.android.youtube", root))
    }

    @Test fun barraDeChromePorViaRapida() {
        val bloq = Fast(mapOf("$CHROME:id/url_bar" to listOf(N(text = "youtube.com/shorts/abc"))))
        assertEquals(Hit.BROWSER, Detector.check(CHROME, bloq))
        val ok = Fast(mapOf("$CHROME:id/url_bar" to listOf(N(text = "es.wikipedia.org"))))
        assertNull(Detector.check(CHROME, ok))
    }

    @Test fun filtroDelSistemaCoincideConLasAppsVigiladas() {
        val xml = java.io.File("src/main/res/xml/accessibility_config.xml").readText()
        val listed = Regex("""packageNames="([^"]+)"""").find(xml)!!.groupValues[1].split(",").toSet()
        val watched = Detector.TIKTOK_PACKAGES + Detector.YOUTUBE_PACKAGES + Detector.BROWSER_PACKAGES +
            Detector.SETTINGS_PACKAGES + Detector.INSTAGRAM + Detector.FACEBOOK_PACKAGES + Detector.SNAPCHAT +
            Detector.LAUNCHER_PACKAGES
        assertEquals(watched, listed)
        listed.forEach { assertEquals(it, true, Detector.isWatched(it)) }
    }

    @Test fun versionPlaySinProteccionDeAjustes() {
        val xml = java.io.File("src/play/res/xml/accessibility_config.xml").readText()
        val listed = Regex("""packageNames="([^"]+)"""").find(xml)!!.groupValues[1].split(",").toSet()
        val watched = Detector.TIKTOK_PACKAGES + Detector.YOUTUBE_PACKAGES + Detector.BROWSER_PACKAGES +
            Detector.INSTAGRAM + Detector.FACEBOOK_PACKAGES + Detector.SNAPCHAT + Detector.LAUNCHER_PACKAGES
        assertEquals(watched, listed)
        try {
            Detector.protectSettings = false
            Detector.SETTINGS_PACKAGES.forEach { assertEquals(it, false, Detector.isWatched(it)) }
            val info = screen(N(text = "SinReels"), N(text = "Desinstalar"), N(text = "Forzar detención"))
            assertNull(Detector.check(SETTINGS, info))
        } finally {
            Detector.protectSettings = true
        }
    }

    @Test fun enLaPantallaDeInicioNoSeBloqueaNada() {
        Detector.LAUNCHER_PACKAGES.forEach { assertNull(Detector.check(it, screen(N(text = "Instagram")))) }
    }

    @Test fun paginaDeConsentimientoQueLlevaAUnShort() {
        val u = "consent.youtube.com/m?continue=https%3A%2F%2Fm.youtube.com%2Fshorts%2Faqz-KE-bpKQ%3Fcbrd%3D1&gl=ES"
        assertEquals(Hit.BROWSER, Detector.check(CHROME, url(CHROME, u)))
        val normal = "consent.youtube.com/m?continue=https%3A%2F%2Fm.youtube.com%2Fwatch%3Fv%3Dabc"
        assertNull(Detector.check(CHROME, url(CHROME, normal)))
    }

    // --- Respaldo, Facebook y Snapchat ---
    @Test fun idRenombradoSoloSeDetectaEnBusquedaProfunda() {
        val s = screen(id(IG, "clips_viewer_view_pager_v2_root"))
        // Las listas exactas no lo tienen, pero el respaldo ("clips_viewer") sí.
        assertEquals(Hit.INSTAGRAM_REELS, Detector.check(IG, s, deep = true))
    }

    @Test fun respaldoNoConfundeHistoriasNiEstanteria() {
        assertNull(Detector.check(IG, screen(id(IG, "reel_viewer_root")), deep = true))
        assertNull(Detector.check(YT, screen(id(YT, "reel_shelf_header")), deep = true))
    }

    @Test fun facebookPestanaReelsSeleccionada() {
        val fb = "com.facebook.katana"
        assertEquals(Hit.FACEBOOK_REELS,
            Detector.check(fb, screen(N(desc = "Inicio"), N(desc = "Reels, pestaña 2 de 6", selected = true))))
        assertNull(Detector.check(fb, screen(N(desc = "Inicio", selected = true), N(desc = "Reels"))))
    }

    @Test fun snapchatSpotlightSeleccionado() {
        val sc = Detector.SNAPCHAT
        assertEquals(Hit.SNAPCHAT_SPOTLIGHT, Detector.check(sc, screen(N(desc = "Spotlight", selected = true))))
        assertNull(Detector.check(sc, screen(N(desc = "Chat", selected = true), N(desc = "Spotlight"))))
    }

    @Test fun cadaBloqueoTieneSuInterruptor() {
        Hit.entries.filter { it != Hit.PROTECTION }.forEach { assertEquals(it.name, true, it.category != null) }
        assertNull(Hit.PROTECTION.category)
    }

    @Test fun reelsDeFacebookEnElNavegador() {
        assertEquals(Hit.BROWSER, Detector.check(CHROME, url(CHROME, "m.facebook.com/reel/12345")))
    }
}
