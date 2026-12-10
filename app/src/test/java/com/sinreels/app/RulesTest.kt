package com.sinreels.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class RulesTest {
    private val LUN = 0; private val VIE = 4; private val SAB = 5; private val DOM = 6
    private fun h(hour: Int, min: Int = 0) = hour * 60 + min
    private val trabajo = TimeRange(TimeRange.WEEKDAYS, h(9), h(18))
    private val noche = TimeRange(TimeRange.ALL_DAYS, h(23), h(7))

    // --- Horarios ---
    @Test fun franjaNormal() {
        assertTrue(trabajo.covers(LUN, h(9)))
        assertTrue(trabajo.covers(VIE, h(17, 59)))
        assertFalse(trabajo.covers(LUN, h(18)))
        assertFalse(trabajo.covers(LUN, h(8, 59)))
        assertFalse(trabajo.covers(SAB, h(12)))
    }

    @Test fun franjaQueCruzaMedianoche() {
        assertTrue(noche.covers(LUN, h(23, 30)))
        assertTrue(noche.covers(LUN, h(3)))   // madrugada, viene del domingo
        assertFalse(noche.covers(LUN, h(7)))
        assertFalse(noche.covers(LUN, h(12)))
        // Solo viernes por la noche: el sábado de madrugada también cuenta, el domingo no.
        val vieNoche = TimeRange(1 shl VIE, h(23), h(2))
        assertTrue(vieNoche.covers(SAB, h(1)))
        assertFalse(vieNoche.covers(DOM, h(1)))
    }

    @Test fun inicioIgualAFinSon24h() {
        val dia = TimeRange(1 shl LUN, h(0), h(0))
        assertTrue(dia.covers(LUN, h(0))); assertTrue(dia.covers(LUN, h(23, 59)))
        assertFalse(dia.covers(SAB, h(12)))
    }

    @Test fun siempreIgnoraLasFranjas() {
        assertTrue(Schedule(alwaysOn = true).isActive(SAB, h(12)))
        assertFalse(Schedule(alwaysOn = false, ranges = listOf(trabajo)).isActive(SAB, h(12)))
        assertFalse("sin franjas no bloquea nunca", Schedule(alwaysOn = false).isActive(LUN, h(12)))
    }

    @Test fun guardarYLeerHorario() {
        val s = Schedule(false, listOf(trabajo, noche))
        assertEquals(s, Schedule.parse(s.serialize()))
        assertEquals(Schedule(), Schedule.parse(null))
        assertEquals(Schedule(), Schedule.parse(""))
        assertEquals(Schedule(true, emptyList()), Schedule.parse("1;"))
    }

    // --- ¿El cambio afloja el bloqueo? ---
    private val base = Config()

    @Test fun apagarUnaAppAfloja_encenderlaNo() {
        val sinIg = base.copy(categories = base.categories - Category.INSTAGRAM)
        assertTrue(Rules.isRelaxing(base, sinIg))
        assertFalse(Rules.isRelaxing(sinIg, base))
    }

    @Test fun esperaMasCortaAfloja_masLargaNo() {
        assertTrue(Rules.isRelaxing(base, base.copy(cooldownMin = 60)))
        assertFalse(Rules.isRelaxing(base, base.copy(cooldownMin = 240)))
    }

    @Test fun pausaMasLargaAfloja_masCortaNo() {
        assertTrue(Rules.isRelaxing(base, base.copy(maxPause = 30)))
        assertFalse(Rules.isRelaxing(base, base.copy(maxPause = 5)))
    }

    @Test fun pasarDeSiempreAHorarioAfloja() {
        val horario = base.copy(schedule = Schedule(false, listOf(trabajo)))
        assertTrue(Rules.isRelaxing(base, horario))
        assertFalse("volver a siempre es más estricto", Rules.isRelaxing(horario, base))
    }

    @Test fun anadirFranjaNoAfloja_quitarlaSi() {
        val una = base.copy(schedule = Schedule(false, listOf(trabajo)))
        val dos = base.copy(schedule = Schedule(false, listOf(trabajo, noche)))
        assertFalse(Rules.isRelaxing(una, dos))
        assertTrue(Rules.isRelaxing(dos, una))
    }

    @Test fun acortarUnaFranjaAfloja() {
        val corta = base.copy(schedule = Schedule(false, listOf(TimeRange(TimeRange.WEEKDAYS, h(10), h(18)))))
        assertTrue(Rules.isRelaxing(base.copy(schedule = Schedule(false, listOf(trabajo))), corta))
    }

    @Test fun cambiarSoloElModoDeAvisoNoAfloja() {
        assertFalse(Rules.isRelaxing(base, base.copy()))
    }

    // --- Pausas configurables ---
    @Test fun botonesDePausaSegunLaMaxima() {
        assertEquals(listOf(5, 10, 15), Config().pauseOptions)
        assertEquals(listOf(2, 3, 5), Config(maxPause = 5).pauseOptions)
        assertEquals(listOf(5, 10, 15), Config(maxPause = 7).pauseOptions) // valor raro: por defecto
    }

    @Test fun etiquetasDeEspera() {
        assertEquals("30 min", Config.cooldownLabel(30))
        assertEquals("2 h", Config.cooldownLabel(120))
        assertEquals("1 h 30 min", Config.cooldownLabel(90))
    }

    // --- Anti-trampas del reloj ---
    @Test fun cambiarLaHoraSeDetecta() {
        assertFalse(Rules.clockTampered(1_000_000, null))
        assertFalse("ajuste pequeño de red", Rules.clockTampered(1_000_000 + 30_000, 1_000_000))
        assertTrue(Rules.clockTampered(1_000_000 + 3_600_000, 1_000_000))
        assertTrue(Rules.clockTampered(1_000_000 - 600_000, 1_000_000))
    }

    // --- Estadísticas ---
    private val hoy = LocalDate.of(2026, 11, 16)

    @Test fun rachaSinPausas() {
        val desde = hoy.minusDays(30)
        assertEquals(31, StatsMath.streak(hoy, emptySet(), desde))
        assertEquals(0, StatsMath.streak(hoy, setOf(hoy), desde))
        assertEquals(3, StatsMath.streak(hoy, setOf(hoy.minusDays(3)), desde))
        assertEquals("recién instalada", 1, StatsMath.streak(hoy, emptySet(), hoy))
    }

    @Test fun avisoDeSaludSoloSiEsSospechoso() {
        assertTrue(StatsMath.suspicious(seenDaysLastWeek = 5, blockedLast2Weeks = false, daysInstalled = 20))
        assertFalse("hubo bloqueos", StatsMath.suspicious(5, true, 20))
        assertFalse("apenas la usas", StatsMath.suspicious(2, false, 20))
        assertFalse("recién instalada", StatsMath.suspicious(7, false, 5))
    }
}
