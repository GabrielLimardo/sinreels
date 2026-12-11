package com.sinreels.app

import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Fixtures de detección (app/src/test/resources/fixtures, archivos .json):árboles de pantalla con el
 * resultado esperado. Un informe de "Informar de un fallo" se puede copiar aquí tal cual,
 * poniendo "expect" con lo que debería pasar (p. ej. "INSTAGRAM_REELS" o "NONE").
 */
class FixturesTest {
    @After fun limpiar() { Detector.setExtraRules(DetectionRules.EMPTY) }

    private fun fixtures(): List<File> {
        val dir = File(javaClass.getResource("/fixtures")!!.toURI())
        return dir.listFiles { f -> f.name.endsWith(".json") }!!.sortedBy { it.name }
    }

    @Test fun todosLosFixtures() {
        val files = fixtures()
        assertTrue("faltan fixtures", files.size >= 10)
        for (f in files) {
            val o = JSONObject(f.readText())
            val expect = o.getString("expect")
            if (expect == "?") continue // informe aún sin revisar
            val hit = Detector.check(o.getString("pkg"), ScreenJson.JsonNode(o.getJSONObject("tree")),
                deep = o.optBoolean("deep", true), igExplore = o.optBoolean("ig_explore", false))
            assertEquals("${f.name}: ${o.optString("note")}", expect, hit?.name ?: "NONE")
        }
    }

    @Test fun reglasImportadasSoloSuman() {
        val tree = JSONObject("""{"id":"root","children":[{"id":"com.instagram.android:id/clips_newplayer"}]}""")
        val node = ScreenJson.JsonNode(tree)
        assertNull(Detector.check(Detector.INSTAGRAM, node, deep = true))
        val r = DetectionRules.parse("""{"sinreels_rules":1,"version":2,"instagram_reel_ids":["clips_newplayer"]}""")!!
        Detector.setExtraRules(r)
        assertEquals(Detector.Hit.INSTAGRAM_REELS, Detector.check(Detector.INSTAGRAM, node, deep = true))
        // Lo integrado sigue funcionando.
        val yt = ScreenJson.JsonNode(JSONObject("""{"id":"root","children":[{"id":"com.google.android.youtube:id/reel_watch_player"}]}"""))
        assertEquals(Detector.Hit.YOUTUBE_SHORTS, Detector.check("com.google.android.youtube", yt))
    }

    @Test fun reglasPeligrosasSeRechazan() {
        // IDs genéricos o direcciones que bloquearían webs normales: se rechaza el archivo entero.
        assertNull(DetectionRules.parse("""{"sinreels_rules":1,"instagram_reel_ids":["root"]}"""))
        assertNull(DetectionRules.parse("""{"sinreels_rules":1,"instagram_reel_ids":["a"]}"""))
        assertNull(DetectionRules.parse("""{"sinreels_rules":1,"url_patterns":[".*"]}"""))
        assertNull(DetectionRules.parse("""{"sinreels_rules":1,"url_patterns":["google"]}"""))
        assertNull(DetectionRules.parse("""{"sinreels_rules":1,"url_patterns":["(("]}"""))
        assertNull(DetectionRules.parse("""{"otra":1}"""))
        assertNull(DetectionRules.parse("no es json"))
        val ok = DetectionRules.parse("""{"sinreels_rules":1,"url_patterns":["kick\\.com/clips"],"youtube_fallback":["shorts_v2_player"]}""")!!
        assertEquals(2, ok.count)
        assertEquals(ok, DetectionRules.parse(ok.toJson()))
    }

    @Test fun sumarReglasSinDuplicar() {
        val a = DetectionRules(version = 1, igReelIds = listOf("clips_a_x"))
        val b = DetectionRules(version = 3, igReelIds = listOf("clips_a_x", "clips_b_y"))
        val s = a + b
        assertEquals(3, s.version)
        assertEquals(listOf("clips_a_x", "clips_b_y"), s.igReelIds)
    }

    @Test fun informeSinDatosPersonales() {
        val tree = JSONObject("""{"id":"root","children":[
            {"id":"com.instagram.android:id/clips_author_username","text":"maria.perez"},
            {"id":"com.instagram.android:id/comment","text":"hola qué tal"},
            {"id":"com.instagram.android:id/follow","text":"Seguir"},
            {"id":"com.android.chrome:id/url_bar","text":"https://www.youtube.com/shorts/abc123?si=xyz"}]}""")
        val out = ScreenJson.dump(ScreenJson.JsonNode(tree)).toString()
        assertTrue(!out.contains("maria") && !out.contains("hola") && !out.contains("abc123") && !out.contains("xyz"))
        assertTrue(out.contains("seguir"))
        assertTrue(out.contains("www.youtube.com/shorts/"))
    }
}
