package com.sinreels.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Dificultad de lo que hay que escribir para otra pausa durante la espera. */
class PhraseTest {

    @Test fun ceroPalabrasEsLaFraseFija() {
        assertEquals("elijo distraerme", Phrase.target(0))
        assertEquals(PauseManager.CONFIRM_PHRASE, Phrase.FIXED)
    }

    @Test fun textoAlAzarTieneLasPalabrasPedidas() {
        for (n in Phrase.CHOICES.filter { it > 0 }) {
            val t = Phrase.target(n, Random(n))
            val words = t.split(" ")
            assertEquals(n, words.size)
            assertTrue(words.all { it in Phrase.WORDS })
            assertTrue("sin la misma palabra dos veces seguidas",
                words.zipWithNext().none { (a, b) -> a == b })
        }
    }

    @Test fun cadaVezEsDistinto() {
        assertNotEquals(Phrase.random(10, Random(1)), Phrase.random(10, Random(2)))
    }

    @Test fun palabrasSinTildesNiEnes() {
        assertTrue(Phrase.WORDS.all { w -> w.all { it in 'a'..'z' } })
        assertEquals("sin repetidas", Phrase.WORDS.size, Phrase.WORDS.toSet().size)
    }

    @Test fun comparacionTolerante() {
        assertTrue(Phrase.matches("casa perro gato", "  Casa   perro\ngato. "))
        assertFalse(Phrase.matches("casa perro gato", "casa perro"))
        assertFalse(Phrase.matches("casa perro gato", "casa gato perro"))
        assertTrue(Phrase.matches("elijo distraerme", "Elijo distraerme"))
    }

    @Test fun bajarLaDificultadAfloja() {
        val c = Config(phraseWords = 20)
        assertTrue(Rules.isRelaxing(c, c.copy(phraseWords = 5)))
        assertTrue(Rules.isRelaxing(c, c.copy(phraseWords = 0)))
        assertFalse(Rules.isRelaxing(c, c.copy(phraseWords = 40)))
        assertFalse(Rules.isRelaxing(Config(), Config(phraseWords = 10)))
    }

    @Test fun seGuardaYSeLee() {
        assertEquals(10, Config.fromMap(mapOf("phrase_words" to 10)).phraseWords)
        assertEquals("valor raro → frase fija", 0, Config.fromMap(mapOf("phrase_words" to 7)).phraseWords)
        assertEquals(0, Config.fromMap(emptyMap<String, Any>()).phraseWords)
    }

    @Test fun cadaIdiomaTieneSuFraseYSusPalabras() {
        for (l in Phrase.LANGS) {
            val w = Phrase.wordsFor(l)
            assertTrue("$l: al menos 100 palabras", w.size >= 100)
            assertTrue("$l: solo a-z", w.all { x -> x.isNotEmpty() && x.all { it in 'a'..'z' } })
            assertEquals("$l: sin repetidas", w.size, w.toSet().size)
            assertTrue("$l: frase fija", Phrase.fixed(l).isNotBlank())
            val t = Phrase.target(10, Random(3), l)
            assertTrue(t.split(" ").all { it in w })
        }
        assertEquals("i choose to get distracted", Phrase.fixed("en"))
        assertEquals("ich will mich ablenken", Phrase.target(0, lang = "de"))
        assertEquals("elijo distraerme", Phrase.fixed("es"))
    }

    @Test fun idiomaRaroCaeEnEspanol() {
        assertEquals("es", Phrase.lang("ja"))
        assertEquals("pt", Phrase.lang("pt-BR"))
        assertEquals("fr", Phrase.lang("FR"))
        assertEquals(Phrase.fixed("es"), Phrase.fixed("zz"))
    }

}
