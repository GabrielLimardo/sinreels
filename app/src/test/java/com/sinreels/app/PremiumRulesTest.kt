package com.sinreels.app

import com.sinreels.app.PremiumRules.GRACE_MS
import com.sinreels.app.PremiumRules.State
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PremiumRulesTest {
    private val day = 24 * 3600_000L
    private val t0 = 1_800_000_000_000L
    private fun up(s: State, active: Boolean?, owned: Boolean?, now: Long) = PremiumRules.update(s, active, owned, now)
    private fun open(s: State, now: Long) = PremiumRules.unlocked(false, s, now)

    @Test fun sinRespuestaDePlayNuncaBloquea() {
        assertTrue(open(State(), t0))
        val s = up(State(), null, null, t0)
        assertTrue(open(s, t0))
    }

    @Test fun productoInactivoEsGratisParaTodos() {
        val s = up(State(), false, false, t0)
        assertTrue(open(s, t0))
        assertTrue(s.usedFree)
    }

    @Test fun usuarioNuevoConPlusActivoDebeComprar() {
        val s = up(State(), true, false, t0)
        assertFalse(open(s, t0))
        assertEquals(0L, PremiumRules.graceLeftMs(s, t0))
    }

    @Test fun quienLoUsabaGratisTiene30DiasDeGracia() {
        var s = up(State(), false, false, t0)
        s = up(s, true, false, t0 + day)
        assertTrue(open(s, t0 + day + 29 * day))
        assertFalse(open(s, t0 + day + GRACE_MS))
        // Volver a abrir la app no reinicia la gracia.
        s = up(s, true, false, t0 + 10 * day)
        assertEquals(t0 + day, s.activeSince)
    }

    @Test fun atrasarElRelojNoDaMasGracia() {
        var s = up(State(), false, false, t0)
        s = up(s, true, false, t0)
        s = up(s, true, false, t0 + 40 * day)        // se vio una hora posterior
        assertFalse(open(s, t0 + 5 * day))           // reloj atrasado: sigue vencida
    }

    @Test fun comprarDesbloqueaYPersiste() {
        var s = up(State(), true, true, t0)
        assertTrue(open(s, t0))
        s = up(s, true, null, t0 + day)              // Play no respondió las compras
        assertTrue(open(s, t0 + day))
    }

    @Test fun desactivarEnLaConsoleVuelveGratis() {
        var s = up(State(), true, false, t0)
        assertFalse(open(s, t0))
        s = up(s, false, false, t0 + day)
        assertTrue(open(s, t0 + day))
        assertEquals(0L, s.activeSince)
    }

    @Test fun versionFullSiempreIncluida() {
        val s = up(State(), true, false, t0)
        assertTrue(PremiumRules.unlocked(true, s, t0))
    }
}
