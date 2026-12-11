package com.sinreels.app

import com.sinreels.app.Detector.Hit
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Funciones Plus: webs propias, frase propia y sesión de enfoque (lógica pura). */
class PlusFeaturesTest {
    private val chrome = "com.android.chrome"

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

    @Suppress("TestFunctionName")
    private fun FakeUrl(pkg: String, u: String): ScreenNode = N(id = "root", kids = arrayOf(N(id = "$pkg:id/url_bar", text = u)))

    @After fun limpiar() { Detector.customSites = emptySet() }

    // --- Webs propias ---
    @Test fun normalizarDominios() {
        assertEquals("reddit.com", Sites.normalize("https://www.Reddit.com/r/android"))
        assertEquals("reddit.com", Sites.normalize(" reddit.com "))
        assertEquals("x.com", Sites.normalize("m.x.com"))
        assertEquals("news.ycombinator.com", Sites.normalize("news.ycombinator.com/item?id=1"))
        assertNull(Sites.normalize("reddit"))
        assertNull(Sites.normalize("hola mundo"))
        assertNull(Sites.normalize(""))
    }

    @Test fun coincidenSubdominiosPeroNoParecidos() {
        val s = setOf("reddit.com")
        assertTrue(Sites.matches("reddit.com/r/x", s))
        assertTrue(Sites.matches("https://old.reddit.com", s))
        assertFalse(Sites.matches("notreddit.com", s))
        assertFalse(Sites.matches("buscar reddit en google", s))
        assertFalse(Sites.matches("google.com/search?q=reddit.com", s))
    }

    @Test fun detectorBloqueaWebsPropiasSoloSiHayLista() {
        val node = FakeUrl(chrome, "old.reddit.com/r/all")
        assertNull(Detector.check(chrome, node))
        Detector.customSites = setOf("reddit.com")
        assertEquals(Hit.CUSTOM_SITE, Detector.check(chrome, node))
        // Las de siempre siguen siendo BROWSER.
        assertEquals(Hit.BROWSER, Detector.check(chrome, FakeUrl(chrome, "tiktok.com/@a")))
    }

    // --- Frase propia ---
    @Test fun frasePropia() {
        assertFalse(Phrase.validCustom("corta"))
        assertTrue(Phrase.validCustom("quiero leer un libro"))
        assertEquals("quiero leer un libro", Phrase.targetFor(0, " quiero leer un libro "))
        assertEquals(Phrase.FIXED, Phrase.targetFor(0, "corta"))
        assertEquals(Phrase.FIXED, Phrase.targetFor(0, null))
        assertEquals(5, Phrase.targetFor(5, "quiero leer un libro").split(" ").size)
    }

    // --- Regla de oro con los ajustes nuevos ---
    @Test fun aflojarYEndurecerConAjustesPlus() {
        val base = Config(customSites = setOf("reddit.com"), customPhrase = "quiero leer un libro hoy")
        assertFalse(Rules.isRelaxing(base, base.copy(customSites = base.customSites + "x.com")))
        assertTrue(Rules.isRelaxing(base, base.copy(customSites = emptySet())))
        assertTrue(Rules.isRelaxing(base, base.copy(customPhrase = "")))
        assertTrue(Rules.isRelaxing(base, base.copy(customPhrase = "quiero leer libro")))
        assertFalse(Rules.isRelaxing(base, base.copy(customPhrase = "quiero leer un libro hoy y mañana")))
        assertFalse(Rules.isRelaxing(Config(), Config(customPhrase = "quiero leer un libro")))
    }

    @Test fun leerAjustesPlus() {
        val c = Config.fromMap(mapOf(
            "custom_phrase" to "corta",
            "custom_sites" to setOf("https://www.reddit.com/", "nada"),
        ))
        assertEquals("", c.customPhrase)
        assertEquals(setOf("reddit.com"), c.customSites)
    }

    // --- Sesión de enfoque ---
    @Test fun enfoqueCuentaSoloConElMovilEncendido() {
        val s = FocusRules.start(FocusRules.State(), 30, nowElapsed = 1_000, boot = 7)
        assertEquals(30 * 60_000L, FocusRules.remaining(s, 1_000, 7))
        assertEquals(20 * 60_000L, FocusRules.remaining(s, 1_000 + 10 * 60_000, 7))
        assertEquals(0L, FocusRules.remaining(s, 1_000 + 31 * 60_000, 7))
        // Reinicio: lo apagado no cuenta.
        val apagado = FocusRules.rebase(s, 1_000 + 10 * 60_000, 7)
        assertEquals(20 * 60_000L, FocusRules.remaining(apagado, 500, 8))
    }

    @Test fun enfoqueNoSeAcorta() {
        val s = FocusRules.start(FocusRules.State(), 60, 0, 1)
        val otra = FocusRules.start(s, 15, 5 * 60_000, 1)
        assertEquals(55 * 60_000L, FocusRules.remaining(otra, 5 * 60_000, 1))
    }
}
