package com.sinreels.app

import com.sinreels.app.Detector.IgPlace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Excepciones de Instagram: Reels de mensajes directos y de cuentas que sigues. */
class IgExceptionsTest {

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

    private val IG = Detector.INSTAGRAM
    private fun screen(vararg kids: N) = N(id = "root", kids = kids)
    private fun id(name: String, text: String? = null, selected: Boolean = false) =
        N(id = "$IG:id/$name", text = text, selected = selected)
    private fun tabs(home: Boolean = false, reels: Boolean = false) = N(kids = arrayOf(
        id("feed_tab", selected = home), id("clips_tab", selected = reels), id("profile_tab"),
    ))
    private fun reel(author: String, follow: Boolean, home: Boolean = false, reels: Boolean = false) = screen(
        id("clips_viewer_view_pager"),
        id("clips_author_username", author),
        *(if (follow) arrayOf(N(text = "Seguir")) else emptyArray()),
        tabs(home, reels),
    )

    // --- Detector: dónde estás y quién es el autor ---
    @Test fun reconoceElChatDeMensajes() {
        assertEquals(IgPlace.DIRECT, Detector.igPlace(screen(id("row_thread_composer_edittext"), tabs())))
    }

    @Test fun bandejaDeMensajesCuentaComoMensajes() {
        assertEquals(IgPlace.DIRECT, Detector.igPlace(screen(N(kids = arrayOf(
            id("feed_tab"), N(id = "$IG:id/direct_tab", desc = "Message", selected = true))))))
    }

    @Test fun pestanaReelsOcultaNoCuenta() {
        // Visto en un S25 (Instagram 456): Reel abierto desde el inicio con clips_tab marcada pero oculta.
        val r = screen(id("clips_viewer_view_pager"),
            N(id = "$IG:id/clips_tab", selected = true, visible = false), id("feed_tab", selected = true))
        assertFalse(Detector.igInReelsTab(r))
    }

    @Test fun unNumeroNoEsUnAutor() {
        assertNull(Detector.igReelAuthor(screen(N(text = "108"), N(text = "2.345"))))
        assertEquals("lacone7a", Detector.igReelAuthor(screen(N(text = "108"), N(text = "lacone7a"))))
    }

    @Test fun feedSiguiendoSinBarraCuentaComoInicio() {
        // Visto en un S25: el feed "Following" oculta la barra de pestañas.
        assertEquals(IgPlace.HOME, Detector.igPlace(screen(
            id("row_feed_profile_header"), id("row_feed_photo_profile_name", "elfcreature_"))))
    }

    @Test fun reconoceElInicio() {
        assertEquals(IgPlace.HOME, Detector.igPlace(screen(id("feed_recycler"), tabs(home = true))))
        // Sin IDs: por la descripción de la pestaña seleccionada.
        assertEquals(IgPlace.HOME, Detector.igPlace(screen(N(desc = "Inicio", selected = true))))
        assertEquals(IgPlace.OTHER, Detector.igPlace(screen(id("explore"), tabs())))
    }

    @Test fun reconoceLaPestanaReels() {
        assertTrue(Detector.igInReelsTab(reel("ana", follow = false, reels = true)))
        assertFalse(Detector.igInReelsTab(reel("ana", follow = false, home = true)))
    }

    @Test fun botonSeguirIndicaCuentaQueNoSigues() {
        assertTrue(Detector.igAuthorNotFollowed(reel("tienda.x", follow = true)))
        assertTrue(Detector.igAuthorNotFollowed(screen(N(desc = "Follow"))))
        assertFalse(Detector.igAuthorNotFollowed(reel("amigo", follow = false)))
        assertFalse("'Siguiendo' es una cuenta que sí sigues",
            Detector.igAuthorNotFollowed(screen(N(text = "Siguiendo"))))
    }

    @Test fun autorDelReel() {
        assertEquals("ana.lopez", Detector.igReelAuthor(reel("ana.lopez", follow = true)))
        assertEquals("pepe_99", Detector.igReelAuthor(screen(N(text = "Me gusta mucho esto"), N(text = "pepe_99"))))
        assertNull(Detector.igReelAuthor(screen(N(text = "Hola que tal"))))
    }

    // --- Lógica de decisión ---
    private var now = 1_000_000L
    private fun gate(from: IgPlace) = IgReelGate().apply { onScreen(from, now) }
    private fun IgReelGate.see(
        author: String? = "ana", notFollowed: Boolean = false, reelsTab: Boolean = false,
        dm: Boolean = true, home: Boolean = true,
    ) = allows(dm, home, reelsTab, author, notFollowed, now).also { now += 500 }

    @Test fun apagadoPorDefectoTodoSeBloquea() {
        assertFalse(gate(IgPlace.DIRECT).see(dm = false, home = false))
        assertFalse(gate(IgPlace.HOME).see(dm = false, home = false))
    }

    @Test fun reelDeUnMensajeSeVeSoloEse() {
        val g = gate(IgPlace.DIRECT)
        assertTrue(g.see(author = null))          // aún cargando
        assertTrue(g.see(author = "ana"))
        assertTrue(g.see(author = "ana"))         // el mismo Reel sigue en pantalla
        assertFalse("pasar a otro Reel", g.see(author = "otro"))
    }

    @Test fun trasBloquearElSiguienteNoEsDelMensaje() {
        val g = gate(IgPlace.DIRECT)
        assertTrue(g.see(author = "ana"))
        assertFalse(g.see(author = "otro")); g.onBlocked()
        assertFalse(g.see(author = "ana"))
        g.onScreen(IgPlace.DIRECT, now)           // vuelves al chat y lo abres otra vez
        assertTrue(g.see(author = "ana"))
    }

    @Test fun reelDeMensajeConLaOpcionApagada() {
        assertFalse(gate(IgPlace.DIRECT).see(dm = false))
    }

    @Test fun inicioSoloCuentasQueSigues() {
        assertTrue(gate(IgPlace.HOME).see(notFollowed = false))
        assertFalse("sugerido", gate(IgPlace.HOME).see(notFollowed = true))
        assertFalse("opción apagada", gate(IgPlace.HOME).see(home = false))
        val g = gate(IgPlace.HOME)
        assertTrue(g.see(author = "amigo"))
        assertFalse("deslizas a uno sugerido", g.see(author = "tienda", notFollowed = true))
    }

    @Test fun pestanaReelsSiempreBloqueada() {
        assertFalse(gate(IgPlace.HOME).see(reelsTab = true))
        assertFalse(gate(IgPlace.DIRECT).see(reelsTab = true))
    }

    @Test fun leerElChatUnRatoNoPierdeElOrigen() {
        val g = gate(IgPlace.DIRECT)
        now += 60_000                               // un minuto leyendo antes de abrir el Reel
        assertTrue(g.see(author = "ana"))
    }

    @Test fun salirDeInstagramOlvidaElOrigen() {
        val g = gate(IgPlace.HOME)
        g.onLeft()
        assertFalse(g.see())
    }

    @Test fun origenViejoNoCuenta() {
        val g = gate(IgPlace.HOME)
        now += IgReelGate.ORIGIN_TTL_MS + 1        // sales de Instagram y vuelves más tarde
        assertFalse("caes directo en un Reel", g.see(notFollowed = false))
        val h = gate(IgPlace.HOME)
        assertTrue(h.see())
        now += IgReelGate.ORIGIN_TTL_MS + 1        // sales viendo un Reel permitido y vuelves
        assertFalse(h.see())
    }

    @Test fun instanteVacioAlAbrirElReelNoCambiaElOrigen() {
        // Visto en el emulador: entre el chat y el Reel hay un instante sin nada reconocible.
        val g = gate(IgPlace.DIRECT)
        now += 3_000
        g.onScreen(IgPlace.OTHER, now); now += 300
        assertTrue(g.see(author = "ana"))
    }

    @Test fun instanteVacioAlDeslizarNoReiniciaElReel() {
        val g = gate(IgPlace.DIRECT)
        assertTrue(g.see(author = "ana"))
        g.onScreen(IgPlace.OTHER, now); now += 300   // transición entre Reels
        assertFalse("el siguiente sigue siendo otro Reel", g.see(author = "otro"))
    }

    @Test fun irDelChatAExplorarYAbrirUnReelSeBloquea() {
        val g = gate(IgPlace.DIRECT)
        g.onScreen(IgPlace.OTHER, now); now += 2_000  // Explorar, un rato
        g.onScreen(IgPlace.OTHER, now); now += 500
        assertFalse(g.see(author = "ana"))
    }

    @Test fun desdeExplorarOPerfilSeBloquea() {
        assertFalse(gate(IgPlace.OTHER).see())
    }

    @Test fun activarLasExcepcionesEsAflojar() {
        val base = Config()
        assertTrue(Rules.isRelaxing(base, base.copy(igAllowDirect = true)))
        assertTrue(Rules.isRelaxing(base, base.copy(igAllowFollowedHome = true)))
        assertFalse(Rules.isRelaxing(base.copy(igAllowDirect = true), base))
    }
}
