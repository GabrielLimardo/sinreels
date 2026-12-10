package com.sinreels.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

/** Límite diario, Explorar, tiempo de uso, resumen semanal y copias de seguridad. */
class NewFeaturesTest {

    // ---------------------------------------------------------------- límite diario
    @Test fun limiteDiarioRestante() {
        assertEquals(0L, Budget.remainingMs(0, 0))                 // sin límite = bloqueo total
        assertEquals(10 * 60_000L, Budget.remainingMs(10, 0))
        assertEquals(4 * 60_000L, Budget.remainingMs(10, 6 * 60_000L))
        assertEquals(0L, Budget.remainingMs(10, 11 * 60_000L))
    }

    @Test fun cadaPasoSeTapaParaNoContarHuecos() {
        assertEquals(5_000L, Budget.step(5_000))
        assertEquals(Budget.MAX_STEP_MS, Budget.step(10 * 60_000))   // p. ej. tras apagar la pantalla
        assertEquals(0L, Budget.step(-5))
    }

    @Test fun etiquetaDelLimite() {
        assertEquals("1 min", Budget.label(10_000))
        assertEquals("4 min", Budget.label(3 * 60_000 + 1))
    }

    @Test fun limiteAflojaOEndurece() {
        assertTrue("de bloqueo total a límite", Rules.limitRelaxes(0, 10))
        assertTrue("subir el límite", Rules.limitRelaxes(10, 20))
        assertFalse("bajar el límite", Rules.limitRelaxes(20, 10))
        assertFalse("volver a bloqueo total", Rules.limitRelaxes(10, 0))
        val c = Config()
        assertTrue(Rules.isRelaxing(c, c.copy(dailyLimitMin = 15)))
        assertFalse(Rules.isRelaxing(c.copy(dailyLimitMin = 15), c))
    }

    @Test fun explorarSoloSeQuitaEnPausa() {
        val c = Config(igBlockExplore = true)
        assertTrue(Rules.isRelaxing(c, c.copy(igBlockExplore = false)))
        assertFalse(Rules.isRelaxing(c.copy(igBlockExplore = false), c))
    }

    @Test fun configDesdeLoGuardado() {
        val c = Config.fromMap(mapOf(
            "categories" to setOf("INSTAGRAM", "TIKTOK"), "daily_limit_min" to 15,
            "ig_block_explore" to true, "max_pause" to 10, "cooldown_min" to 60,
        ))
        assertEquals(setOf(Category.INSTAGRAM, Category.TIKTOK), c.categories)
        assertEquals(15, c.dailyLimitMin)
        assertTrue(c.igBlockExplore)
        assertEquals(10, c.maxPause)
        assertEquals("valor raro → por defecto", 0, Config.fromMap(mapOf("daily_limit_min" to 7)).dailyLimitMin)
        assertEquals(Config(), Config.fromMap(emptyMap<String, Any>()))
    }

    // ---------------------------------------------------------------- Explorar
    private class N(
        override val id: String? = null, override val text: CharSequence? = null,
        override val desc: CharSequence? = null, override val visible: Boolean = true,
        override val selected: Boolean = false, override val editable: Boolean = false,
        override val focused: Boolean = false, override val showingHint: Boolean = false,
        vararg val kids: N,
    ) : ScreenNode {
        override val childCount get() = kids.size
        override fun child(i: Int) = kids[i]
    }
    private val IG = Detector.INSTAGRAM
    private fun tab(name: String, sel: Boolean) = N(id = "$IG:id/$name", selected = sel)

    @Test fun explorarSeBloqueaSoloConLaOpcion() {
        val explore = N(id = "root", kids = arrayOf(tab("feed_tab", false), tab("search_tab", true)))
        assertNull(Detector.check(IG, explore))
        assertEquals(Detector.Hit.INSTAGRAM_EXPLORE, Detector.check(IG, explore, igExplore = true))
    }

    @Test fun buscarCuentasSigueFuncionando() {
        val typing = N(id = "root", kids = arrayOf(tab("search_tab", true),
            N(id = "$IG:id/action_bar_search_edit_text", text = "ana", editable = true)))
        assertNull(Detector.check(IG, typing, igExplore = true))
        val focused = N(id = "root", kids = arrayOf(tab("search_tab", true),
            N(text = "Search", editable = true, focused = true, showingHint = true)))
        assertNull(Detector.check(IG, focused, igExplore = true))
        val hintOnly = N(id = "root", kids = arrayOf(tab("search_tab", true),
            N(text = "Search", editable = true, showingHint = true)))
        assertEquals("solo el texto de ayuda = no estás buscando",
            Detector.Hit.INSTAGRAM_EXPLORE, Detector.check(IG, hintOnly, igExplore = true))
    }

    @Test fun seEncuentraElBuscadorDeExplorar() {
        val field = N(id = "$IG:id/action_bar_search_edit_text", text = "Search", editable = true, showingHint = true)
        val explore = N(id = "root", kids = arrayOf(tab("search_tab", true), field))
        assertTrue(Detector.igSearchField(explore) === field)
        assertNull(Detector.igSearchField(N(id = "root", kids = arrayOf(tab("search_tab", true)))))
    }

    @Test fun reconoceElBuscador() {
        val recents = N(id = "root", kids = arrayOf(N(id = "$IG:id/row_search_user_username", text = "ana")))
        assertTrue(Detector.igInSearchUi(recents))
        val typing = N(id = "root", kids = arrayOf(N(text = "an", editable = true, focused = true)))
        assertTrue(Detector.igInSearchUi(typing))
        val grid = N(id = "root", kids = arrayOf(tab("search_tab", true),
            N(id = "$IG:id/action_bar_search_edit_text", text = "Search", editable = true, showingHint = true)))
        assertFalse("la rejilla con su barra de búsqueda no es el buscador", Detector.igInSearchUi(grid))
    }

    @Test fun inicioNoEsExplorar() {
        val home = N(id = "root", kids = arrayOf(tab("feed_tab", true), tab("search_tab", false)))
        assertNull(Detector.check(IG, home, igExplore = true))
    }

    @Test fun unReelEnExplorarSigueSiendoReel() {
        val reel = N(id = "root", kids = arrayOf(tab("search_tab", true), N(id = "$IG:id/clips_viewer_view_pager")))
        assertEquals(Detector.Hit.INSTAGRAM_REELS, Detector.check(IG, reel, igExplore = true))
    }

    // ---------------------------------------------------------------- tiempo de uso
    private fun ev(p: String, r: Boolean, t: Long) = UsageMath.Ev(p, r, t)

    @Test fun tiempoEnPrimerPlano() {
        val m = UsageMath.foregroundMs(listOf(
            ev("ig", true, 100), ev("ig", false, 400),
            ev("yt", true, 500), ev("yt", false, 600),
            ev("ig", true, 700), ev("ig", false, 1000),
        ), 0, 2000)
        assertEquals(600L, m["ig"]); assertEquals(100L, m["yt"])
    }

    @Test fun seRecortaAlIntervalo() {
        // Abierta desde antes de medianoche y todavía abierta al final.
        val m = UsageMath.foregroundMs(listOf(ev("ig", true, -500), ev("ig", false, 300), ev("ig", true, 900)), 0, 1000)
        assertEquals(300L + 100L, m["ig"])
    }

    @Test fun variosEventosDeLaMismaAppNoDuplican() {
        val m = UsageMath.foregroundMs(listOf(ev("ig", true, 0), ev("ig", true, 100), ev("ig", false, 200)), 0, 1000)
        assertEquals(200L, m["ig"])
    }

    @Test fun comparacionSemanal() {
        assertNull(UsageMath.changePercent(100, 0))
        assertEquals(-25, UsageMath.changePercent(75, 100))
        assertEquals(UsageMath.Trend.LESS, UsageMath.trend(75 * 60_000, 100 * 60_000))
        assertEquals(UsageMath.Trend.MORE, UsageMath.trend(130 * 60_000, 100 * 60_000))
        assertEquals(UsageMath.Trend.SAME, UsageMath.trend(101 * 60_000, 100 * 60_000))
        assertEquals(UsageMath.Trend.NO_DATA, UsageMath.trend(101 * 60_000, 0))
        assertEquals("3 h 20 min", UsageMath.label(200 * 60_000L))
        assertEquals("45 min", UsageMath.label(45 * 60_000L))
    }

    @Test fun cuandoTocaElResumen() {
        val sun19 = LocalDateTime.of(2026, 11, 29, 19, 30) // domingo
        assertEquals(LocalDate.of(2026, 11, 23), WeeklySummary.weekToSummarize(sun19))
        val sun10 = LocalDateTime.of(2026, 11, 29, 10, 0)
        assertEquals("aún no: la de la semana pasada", LocalDate.of(2026, 11, 16), WeeklySummary.weekToSummarize(sun10))
        val mon = LocalDateTime.of(2026, 11, 30, 9, 0)
        assertEquals("el lunes, la semana que acaba de terminar", LocalDate.of(2026, 11, 23), WeeklySummary.weekToSummarize(mon))
    }

    @Test fun textoDelResumenSemanal() {
        val lines = listOf(
            WeeklySummary.Line(Category.INSTAGRAM, 200 * 60_000L, 266 * 60_000L),
            WeeklySummary.Line(Category.YOUTUBE, 60 * 60_000L, 50 * 60_000L),
            WeeklySummary.Line(Category.TIKTOK, 0, 0),
        )
        assertEquals(-25, UsageMath.changePercent(200 * 60_000L, 266 * 60_000L))
        assertEquals("3 h 20 min", UsageMath.label(200 * 60_000L))
        val other = WeeklySummary.otherLines(lines)
        assertEquals(listOf("YouTube: 1 h 00 min (+20 %)"), other)
        assertFalse("sin uso de TikTok no se menciona", other.any { it.contains("TikTok") })
    }

    // ---------------------------------------------------------------- copias de seguridad
    @Test fun copiaIdaYVuelta() {
        val json = Backup.encode(
            mapOf("categories" to setOf("INSTAGRAM"), "daily_limit_min" to 10, "mode" to "BACK_CARD",
                "clock_offset" to 123L, "ig_block_explore" to true),
            mapOf("b:2026-11-20:INSTAGRAM" to 5, "t:2026-11-20:INSTAGRAM" to 3_600_000L, "p:2026-11-19" to true),
            mapOf("u:2026-11-20" to 120_000L),
        )
        val d = Backup.decode(json)!!
        assertEquals(setOf("INSTAGRAM"), d.settings["categories"])
        assertEquals(10, d.settings["daily_limit_min"])
        assertFalse("la referencia del reloj no se copia", d.settings.containsKey("clock_offset"))
        assertEquals(5, d.stats["b:2026-11-20:INSTAGRAM"])
        assertEquals("Long sigue siendo Long", 3_600_000L, d.stats["t:2026-11-20:INSTAGRAM"])
        assertEquals(120_000L, d.budget["u:2026-11-20"])
    }

    @Test fun archivoQueNoEsCopia() {
        assertNull(Backup.decode("{\"hola\":1}"))
        assertNull(Backup.decode("esto no es json"))
    }

    @Test fun importarNoBorraPausasNiMinutos() {
        val current = mapOf("p:2026-11-25" to true, "u:2026-11-27" to 300_000L, "b:x" to 9, "since" to "2026-11-01")
        val incoming = mapOf("p:2026-11-25" to false, "u:2026-11-27" to 10_000L, "b:x" to 4,
            "p:2026-11-01" to true, "since" to "2026-10-01")
        val m = Backup.merge(current, incoming)
        assertEquals("la pausa no desaparece", true, m["p:2026-11-25"])
        assertEquals("los minutos usados no bajan", 300_000L, m["u:2026-11-27"])
        assertEquals(9, m["b:x"])
        assertEquals("se añaden días que faltaban", true, m["p:2026-11-01"])
        assertEquals("instalación: la más antigua", "2026-10-01", m["since"])
    }
}
