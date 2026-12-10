package com.sinreels.app

import com.sinreels.app.PauseManager.State
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class PauseManagerTest {

    private class FakeClock(var now: Long = 1_000_000L, var boot: Int = 1) : PauseManager.Clock {
        override fun elapsed() = now
        override fun bootCount() = boot
    }

    private class FakeStore : PauseManager.Store {
        var s: String? = null; var r = 0L; var ae = 0L; var ab = -2
        override fun state() = s
        override fun remaining() = r
        override fun anchorElapsed() = ae
        override fun anchorBoot() = ab
        override fun save(state: String, remaining: Long, anchorElapsed: Long, anchorBoot: Int) {
            s = state; r = remaining; ae = anchorElapsed; ab = anchorBoot
        }
    }

    private val MIN = 60_000L
    private val HOUR = 60 * MIN
    private lateinit var clock: FakeClock
    private lateinit var store: FakeStore
    private lateinit var pm: PauseManager

    @Before fun setUp() {
        clock = FakeClock(); store = FakeStore(); pm = PauseManager(store, clock)
    }

    /** Simula que el reloj avanza consultando el estado a menudo (como hace el servicio). */
    private fun advance(ms: Long, step: Long = 30_000L) {
        var left = ms
        while (left > 0) { val d = minOf(step, left); clock.now += d; left -= d; pm.status() }
    }

    private fun reboot() { clock.boot++; clock.now = 10_000L; pm = PauseManager(store, clock) }

    @Test fun empiezaBloqueandoYPermitePausa() {
        assertEquals(State.BLOCKING, pm.status().state)
        assertTrue(pm.isBlocking())
        assertTrue(pm.canRequestPause())
    }

    @Test fun soloPermitePausasDe5_10_15() {
        assertFalse(pm.startPause(1)); assertFalse(pm.startPause(7)); assertFalse(pm.startPause(60))
        assertEquals(State.BLOCKING, pm.status().state)
        for (m in listOf(5, 10, 15)) {
            setUp(); assertTrue(pm.startPause(m))
            assertEquals(State.PAUSED, pm.status().state)
            assertEquals(m * MIN, pm.status().remainingMs)
        }
    }

    @Test fun duranteLaPausaNoSeBloquea() {
        pm.startPause(10)
        advance(9 * MIN)
        assertFalse(pm.isBlocking())
        assertEquals(1 * MIN, pm.status().remainingMs)
    }

    @Test fun primeraPausaSinFrase() {
        assertFalse(pm.needsPhrase())
        assertTrue(pm.startPause(5))
        assertFalse("segunda pausa durante la pausa", pm.startPause(5, phraseConfirmed = true))
    }

    @Test fun duranteLaEsperaLaSiguientePausaExigeLaFrase() {
        pm.startPause(5)
        advance(5 * MIN)
        assertEquals(State.COOLDOWN, pm.status().state)
        assertTrue("tras la pausa vuelve el bloqueo", pm.isBlocking())
        assertTrue(pm.canRequestPause())
        assertTrue(pm.needsPhrase())
        assertFalse("sin frase no hay segunda pausa", pm.startPause(15))
        assertTrue("con frase empieza al instante", pm.startPause(15, phraseConfirmed = true))
        assertEquals(State.PAUSED, pm.status().state)
        assertEquals(15 * MIN, pm.status().remainingMs)
        advance(15 * MIN)
        assertEquals("y después otra espera completa", 2 * HOUR, pm.status().remainingMs)
    }

    @Test fun laEsperaDura2HorasDesdeElFinDeLaPausa() {
        pm.startPause(15)
        advance(15 * MIN + 2 * HOUR - MIN)
        assertEquals(State.COOLDOWN, pm.status().state)
        assertEquals(1 * MIN, pm.status().remainingMs)
        advance(MIN)
        assertEquals(State.BLOCKING, pm.status().state)
        assertTrue(pm.startPause(5))
    }

    @Test fun laEsperaCuentaAunqueNadieConsulteElEstado() {
        pm.startPause(5)
        clock.now += 5 * MIN + 30 * MIN // sin consultas intermedias
        val st = pm.status()
        assertEquals(State.COOLDOWN, st.state)
        assertEquals(2 * HOUR - 30 * MIN, st.remainingMs)
        clock.now += 10 * HOUR
        assertEquals(State.BLOCKING, pm.status().state)
    }

    @Test fun cortarLaPausaAntesActivaLaEsperaCompleta() {
        pm.startPause(15)
        advance(2 * MIN)
        pm.endPauseNow()
        assertEquals(State.COOLDOWN, pm.status().state)
        assertEquals(2 * HOUR, pm.status().remainingMs)
        assertTrue(pm.needsPhrase())
    }

    @Test fun endPauseNowSinPausaNoHaceNada() {
        pm.endPauseNow()
        assertEquals(State.BLOCKING, pm.status().state)
    }

    @Test fun reiniciarDuranteLaPausaLaTerminaYEmpiezaLaEspera() {
        pm.startPause(15)
        advance(1 * MIN)
        reboot()
        assertEquals(State.COOLDOWN, pm.status().state)
        assertEquals(2 * HOUR, pm.status().remainingMs)
    }

    @Test fun reiniciarDuranteLaEsperaNoLaSalta() {
        pm.startPause(5)
        advance(5 * MIN + 30 * MIN)
        pm.checkpoint()
        reboot()
        val st = pm.status()
        assertEquals(State.COOLDOWN, st.state)
        assertEquals("el tiempo apagado no cuenta", 90 * MIN, st.remainingMs)
        advance(90 * MIN)
        assertEquals(State.BLOCKING, pm.status().state)
    }

    @Test fun relojQueRetrocedeSeTrataComoReinicio() {
        pm.startPause(10)
        clock.now -= 5_000 // mismo boot, pero el reloj monotónico "retrocede"
        assertEquals(State.COOLDOWN, pm.status().state)
    }

    @Test fun estadoCorruptoVuelveABloquear() {
        store.s = "HACKED"
        assertEquals(State.BLOCKING, pm.status().state)
        assertTrue(pm.isBlocking())
    }

    @Test fun formatoDeTiempo() {
        assertEquals("5:00", PauseManager.format(5 * MIN))
        assertEquals("0:01", PauseManager.format(1))
        assertEquals("2 h 00 min", PauseManager.format(2 * HOUR))
        assertEquals("1 h 30 min", PauseManager.format(90 * MIN))
    }

    // --- Duraciones y espera personalizadas ---
    @Test fun pausasYEsperaPersonalizadas() {
        var limits = PauseManager.Limits(pauses = listOf(2, 3, 5), cooldownMs = 30 * MIN)
        pm = PauseManager(store, clock) { limits }
        assertFalse("15 ya no está permitido", pm.startPause(15))
        assertTrue(pm.startPause(5))
        advance(5 * MIN)
        assertEquals(State.COOLDOWN, pm.status().state)
        advance(30 * MIN)
        assertEquals("espera de 30 min en vez de 2 h", State.BLOCKING, pm.status().state)
    }

    @Test fun esperaMasLargaSeAplicaAlTerminarLaPausa() {
        var limits = PauseManager.Limits()
        pm = PauseManager(store, clock) { limits }
        assertTrue(pm.startPause(10))
        limits = PauseManager.Limits(cooldownMs = 4 * HOUR) // la alargas durante la pausa
        advance(10 * MIN)
        advance(3 * HOUR)
        assertEquals(State.COOLDOWN, pm.status().state)
        advance(HOUR)
        assertEquals(State.BLOCKING, pm.status().state)
    }
}

