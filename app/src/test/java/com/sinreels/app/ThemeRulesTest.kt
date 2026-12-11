package com.sinreels.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ThemeRulesTest {
    @Test fun sinPlusSiempreElColorDeSiempre() {
        assertNull(ThemeRules.chosen("blue", unlocked = false))
    }

    @Test fun conPlusUsaElElegido() {
        assertEquals(0xFF5AB0FF.toInt(), ThemeRules.chosen("blue", unlocked = true))
    }

    @Test fun claveDesconocidaOVaciaVuelveAlDeSiempre() {
        assertNull(ThemeRules.chosen(null, unlocked = true))
        assertNull(ThemeRules.chosen("neon", unlocked = true))
    }

    /** Todos los colores tienen contraste >= 4.5:1 sobre el fondo #101418 (WCAG AA). */
    @Test fun contrasteSuficiente() {
        fun lum(c: Int): Double {
            fun ch(v: Int): Double { val s = v / 255.0; return if (s <= 0.03928) s / 12.92 else Math.pow((s + 0.055) / 1.055, 2.4) }
            return 0.2126 * ch((c shr 16) and 0xFF) + 0.7152 * ch((c shr 8) and 0xFF) + 0.0722 * ch(c and 0xFF)
        }
        val bg = lum(0xFF101418.toInt())
        ThemeRules.OPTIONS.forEach {
            val ratio = (lum(it.color) + 0.05) / (bg + 0.05)
            assert(ratio >= 4.5) { "${it.key}: $ratio" }
        }
    }
}
