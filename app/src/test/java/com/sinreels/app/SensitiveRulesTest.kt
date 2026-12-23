package com.sinreels.app

import com.sinreels.app.SensitiveRules.Action.KEEP_OFF
import com.sinreels.app.SensitiveRules.Action.REENABLE
import org.junit.Assert.assertEquals
import org.junit.Test

class SensitiveRulesTest {
    private val klarna = "com.myklarnamobile"
    private val own = "com.sinreels.app"
    private fun d(ms: Long, pkg: String?, cls: String? = null) = SensitiveRules.decide(ms, klarna, pkg, cls, own)

    @Test fun klarnaDelanteSigueApagado() {
        assertEquals(KEEP_OFF, d(5_000, klarna))
        assertEquals(KEEP_OFF, d(10 * 60_000, klarna))
    }

    @Test fun topeDeQuinceMinutos() {
        assertEquals(REENABLE, d(SensitiveRules.MAX_MS, klarna))
        assertEquals(REENABLE, d(-1, klarna)) // reloj raro: mejor encender
    }

    @Test fun graciaMientrasArranca() {
        assertEquals(KEEP_OFF, d(1_000, null))
        assertEquals(KEEP_OFF, d(1_000, own))
        assertEquals(REENABLE, d(SensitiveRules.GRACE_MS, null))
        assertEquals(REENABLE, d(SensitiveRules.GRACE_MS + 1, own))
    }

    @Test fun salirAlInicioOAVideosCortosReactiva() {
        assertEquals(REENABLE, d(20_000, "com.sec.android.app.launcher"))
        assertEquals(REENABLE, d(20_000, Detector.INSTAGRAM))
        assertEquals(REENABLE, d(3_000, Detector.INSTAGRAM)) // sin esperar a la gracia
        assertEquals(REENABLE, d(20_000, "com.zhiliaoapp.musically"))
        assertEquals(REENABLE, d(20_000, "com.google.android.youtube"))
        assertEquals(REENABLE, d(20_000, "com.android.settings"))
    }

    @Test fun navegadorSoloCuentaSiNoEsPestanaDeLaApp() {
        assertEquals(REENABLE, d(20_000, "com.android.chrome", "org.chromium.chrome.browser.ChromeTabbedActivity"))
        assertEquals(KEEP_OFF, d(20_000, "com.android.chrome", "org.chromium.chrome.browser.customtabs.CustomTabActivity"))
    }

    @Test fun otrasAppsNoCuentanComoSalir() {
        assertEquals(KEEP_OFF, d(20_000, "com.google.android.permissioncontroller"))
        assertEquals(KEEP_OFF, d(20_000, "es.bancosantander.apps"))
    }

    @Test fun abrirKlarnaApagaSolo() {
        assertEquals(true, SensitiveRules.shouldAutoStart(klarna, null, null))
        assertEquals(true, SensitiveRules.shouldAutoStart(klarna, 60_000, 60_000))
        assertEquals(true, SensitiveRules.shouldAutoStart(klarna, -5, -5)) // móvil reiniciado
        assertEquals(false, SensitiveRules.shouldAutoStart(Detector.INSTAGRAM, null, null))
    }

    @Test fun apagadoAutomaticoNoEntraEnBucle() {
        assertEquals(false, SensitiveRules.shouldAutoStart(klarna, 1_000, null)) // varios eventos seguidos
        assertEquals(false, SensitiveRules.shouldAutoStart(klarna, 60_000, 500)) // la app se está cerrando
    }

    @Test fun reiniciaKlarnaSalvoTrasElTope() {
        assertEquals(true, SensitiveRules.shouldRestartApp(false, null))
        assertEquals(true, SensitiveRules.shouldRestartApp(false, 3_000))
        assertEquals(false, SensitiveRules.shouldRestartApp(true, 3_000))
        assertEquals(true, SensitiveRules.shouldRestartApp(true, SensitiveRules.KEEP_STATE_MS))
    }

    @Test fun listaDeServicios() {
        val me = "com.sinreels.app/com.sinreels.app.BlockerService"
        val ms = "com.microsoft.appmanager/com.microsoft.mmx.A11yService"
        assertEquals(ms, SensitiveRules.withoutService("$ms:$me", me))
        assertEquals(ms, SensitiveRules.withoutService("com.sinreels.app/.BlockerService:$ms", me))
        assertEquals("$ms:$me", SensitiveRules.withService(ms, me))
        assertEquals("$ms:$me", SensitiveRules.withService("$ms:$me", me))
        assertEquals("com.sinreels.app/.BlockerService", SensitiveRules.withService("com.sinreels.app/.BlockerService", me))
        assertEquals(me, SensitiveRules.withService(null, me))
        assertEquals("", SensitiveRules.withoutService(null, me))
    }

    // ---- apps elegidas por el usuario
    private val bank = "es.bancosantander.apps"

    @Test fun appsProhibidasNoSePuedenElegir() {
        listOf(
            "com.sinreels.app", Detector.INSTAGRAM, "com.instagram.lite", "com.zhiliaoapp.musically",
            "com.google.android.youtube", "com.facebook.katana", "com.facebook.lite", Detector.SNAPCHAT,
            "com.android.chrome", "org.mozilla.firefox", "com.sec.android.app.launcher",
            "com.android.settings", "com.google.android.permissioncontroller", "com.google.android.packageinstaller",
        ).forEach { assertEquals(it, false, SensitiveRules.isChoosable(it)) }
        assertEquals(true, SensitiveRules.isChoosable(bank))
        assertEquals(false, SensitiveRules.isChoosable(klarna)) // ya va fija
        assertEquals(false, SensitiveRules.isChoosable("no es un paquete"))
    }

    @Test fun leerElAjusteQuitaLoProhibido() {
        val c = Config.fromMap(mapOf("sensitive_apps" to setOf(bank, Detector.INSTAGRAM, "com.sinreels.app", "x y", klarna)))
        assertEquals(setOf(bank), c.sensitiveApps)
        assertEquals(emptySet<String>(), Config.fromMap(emptyMap<String, Any>()).sensitiveApps)
    }

    @Test fun topeDeAppsElegidas() {
        val many = (1..40).map { "com.banco.app$it" }
        assertEquals(SensitiveRules.MAX_EXTRA, SensitiveRules.sanitize(many).size)
    }

    @Test fun klarnaSiempreVaPrimeroEnLaLista() {
        assertEquals(listOf(klarna, bank), SensitiveRules.allPackages(setOf(bank, Detector.INSTAGRAM)).toList())
    }

    @Test fun anadirAppAflojaYQuitarlaEndurece() {
        val base = Config()
        val con = base.copy(sensitiveApps = setOf(bank))
        assertEquals(true, Rules.isRelaxing(base, con))
        assertEquals(false, Rules.isRelaxing(con, base))
        assertEquals(false, Rules.isRelaxing(con, con))
        assertEquals(true, Rules.isRelaxing(con, con.copy(sensitiveApps = setOf("com.otro.banco"))))
        assertEquals(false, Rules.isRelaxing(con, con.copy(sensitiveApps = emptySet())))
    }

    @Test fun importarCopiaConAppNuevaCuentaComoAflojar() {
        val data = Backup.decode(Backup.encode(
            mapOf("sensitive_apps" to setOf(bank, Detector.INSTAGRAM)), emptyMap<String, Any>(), emptyMap<String, Any>()))!!
        val incoming = Config.fromMap(data.settings)
        assertEquals(setOf(bank), incoming.sensitiveApps)
        assertEquals(true, Rules.isRelaxing(Config(), incoming))
        assertEquals(false, Rules.isRelaxing(incoming, Config.fromMap(emptyMap<String, Any>())))
    }

    @Test fun arrancaSoloConAppElegida() {
        val extra = setOf(bank)
        assertEquals(true, SensitiveRules.shouldAutoStart(bank, null, null, extra))
        assertEquals(false, SensitiveRules.shouldAutoStart(bank, null, null)) // no elegida
        assertEquals(false, SensitiveRules.shouldAutoStart(bank, 1_000, null, extra)) // antirrebote
        assertEquals(false, SensitiveRules.shouldAutoStart(bank, 60_000, 500, extra))
        assertEquals(true, SensitiveRules.shouldAutoStart(klarna, null, null, extra))
        // aunque alguien la meta en el conjunto, una prohibida nunca arranca
        assertEquals(false, SensitiveRules.shouldAutoStart(Detector.INSTAGRAM, null, null, setOf(Detector.INSTAGRAM)))
    }

    @Test fun reactivaAlSalirDeLaAppElegida() {
        assertEquals(KEEP_OFF, SensitiveRules.decide(20_000, bank, bank, null, own))
        assertEquals(REENABLE, SensitiveRules.decide(20_000, bank, Detector.INSTAGRAM, null, own))
        assertEquals(REENABLE, SensitiveRules.decide(20_000, bank, "com.sec.android.app.launcher", null, own))
        assertEquals(REENABLE, SensitiveRules.decide(SensitiveRules.MAX_MS, bank, bank, null, own))
    }
}
