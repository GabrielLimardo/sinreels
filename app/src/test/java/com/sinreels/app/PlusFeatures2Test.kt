package com.sinreels.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.YearMonth

/** Perfiles, estadísticas de meses, CSV y resumen mensual (lógica pura). */
class PlusFeatures2Test {
    private val trabajo = Profile("Trabajo", TimeRange(TimeRange.WEEKDAYS, 9 * 60, 18 * 60),
        setOf(Category.YOUTUBE), noLimit = true, noPauses = true)
    private val noche = Profile("Noche", TimeRange(TimeRange.ALL_DAYS, 23 * 60, 7 * 60))

    @Test fun perfilesSeGuardanYLeen() {
        val s = Profile.serializeAll(listOf(trabajo, noche))
        assertEquals(listOf(trabajo, noche), Profile.parseAll(s))
        assertEquals(emptyList<Profile>(), Profile.parseAll(null))
        assertEquals(listOf(noche), Profile.parseAll("basura\n" + noche.serialize()))
        assertEquals("Mi perfil raro", Profile.clean("Mi|perfil\nraro"))
    }

    @Test fun perfilSoloEndurece() {
        val base = Config(categories = setOf(Category.INSTAGRAM), dailyLimitMin = 15, igAllowDirect = true)
        val e = Profile.effective(base, listOf(trabajo))
        assertEquals(setOf(Category.INSTAGRAM, Category.YOUTUBE), e.categories)
        assertEquals(0, e.dailyLimitMin)
        assertFalse(e.igAllowDirect)
        assertFalse(Rules.isRelaxing(base, e))
        assertEquals(base, Profile.effective(base, emptyList()))
    }

    @Test fun franjaDelPerfil() {
        assertEquals(listOf(trabajo), Profile.activeAt(listOf(trabajo, noche), 0, 10 * 60))
        assertEquals(listOf(noche), Profile.activeAt(listOf(trabajo, noche), 5, 2 * 60))
        assertTrue(Profile.pausesBlocked(listOf(trabajo)))
        assertFalse(Profile.pausesBlocked(listOf(noche)))
    }

    @Test fun anadirPerfilEsInmediatoQuitarloAfloja() {
        val a = Config(profiles = listOf(noche))
        assertFalse(Rules.isRelaxing(a, a.copy(profiles = listOf(noche, trabajo))))
        assertTrue(Rules.isRelaxing(a.copy(profiles = listOf(noche, trabajo)), a))
        assertTrue(Rules.isRelaxing(a, a.copy(profiles = listOf(noche.copy(noPauses = true).copy(name = "Otra")))))
    }

    @Test fun leerPerfilesDeAjustes() {
        val c = Config.fromMap(mapOf("profiles" to Profile.serializeAll(listOf(trabajo))))
        assertEquals(listOf(trabajo), c.profiles)
    }

    private val datos = mapOf(
        "b:2026-11-03:INSTAGRAM" to 4, "b:2026-11-20:YOUTUBE" to 2, "b:2026-12-01:INSTAGRAM" to 7,
        "t:2026-11-03:INSTAGRAM" to 600_000L, "t:2026-11-04:INSTAGRAM" to 300_000L, "t:2026-12-01:INSTAGRAM" to 60_000L,
        "p:2026-11-05" to true, "s:2026-11-03:INSTAGRAM" to true, "w:2026-11-02" to true, "since" to "2026-10-01",
    )

    @Test fun totalesDelMes() {
        val m = StatsMath.month(datos, YearMonth.of(2026, 11))
        assertEquals(6, m.blocks)
        assertEquals(900_000L, m.ms[Category.INSTAGRAM])
        assertEquals(1, m.pauseDays)
        assertEquals(7, StatsMath.month(datos, YearMonth.of(2026, 12)).blocks)
    }

    @Test fun csvUnaFilaPorDia() {
        val lines = StatsMath.csv(datos).trim().lines()
        assertTrue(lines[0].startsWith("date,blocks_instagram"))
        assertEquals(6, lines.size) // cabecera + 03, 04, 05, 20 de noviembre y 1 de diciembre
        val nov3 = lines.first { it.startsWith("2026-11-03") }.split(",")
        assertEquals("4", nov3[1])          // bloqueos de Instagram
        assertTrue(nov3.contains("10"))      // 10 min en Instagram
    }

    @Test fun cuandoTocaElResumenMensual() {
        assertNull(MonthlySummary.monthToSummarize(LocalDateTime.of(2026, 12, 1, 9, 0)))
        assertEquals(YearMonth.of(2026, 11), MonthlySummary.monthToSummarize(LocalDateTime.of(2026, 12, 1, 10, 0)))
        assertEquals(YearMonth.of(2026, 11), MonthlySummary.monthToSummarize(LocalDateTime.of(2026, 12, 15, 8, 0)))
    }
}
