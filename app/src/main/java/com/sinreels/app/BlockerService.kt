package com.sinreels.app

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast

/**
 * El corazón de la app: observa qué hay en pantalla y te saca de Reels,
 * Shorts y TikTok. También protege los ajustes desde los que podrías desactivarla.
 */
class BlockerService : AccessibilityService() {

    // Todo el trabajo va en un hilo aparte: consultar la pantalla de otra app puede tardar
    // (hasta segundos si esa app va lenta) y en el hilo principal congelaría SinReels.
    private val worker = HandlerThread("sinreels-scan").apply { start() }
    private val handler = Handler(worker.looper)
    private val mainHandler = Handler(android.os.Looper.getMainLooper())
    @Volatile private var clearing = false
    private lateinit var pause: PauseManager
    private var lastCheck = 0L
    private var lastBlock = 0L
    private var pendingCheck = false
    // Compartido por todo el proceso: Android a veces reinicia el servicio (p. ej. al usar
    // herramientas de accesibilidad) y no debe olvidar de dónde venías.
    private val igGate get() = IG_GATE

    override fun onServiceConnected() {
        super.onServiceConnected()
        Detector.protectSettings = BuildConfig.ANTI_TAMPER
        pause = PauseManager.get(this)
        live = this
        running = true
        Log.i(TAG, "conectado #${System.identityHashCode(this)}")
        Notifier.cancelDisabledWarning(this)
        SensitiveApps.publishShortcuts(this) // vuelve a publicar el atajo si se perdió
        DetectionRulesStore.apply(this)
        WatchdogJob.schedule(this)
        // Si Android reinicia el servicio con un vídeo corto ya en pantalla (sin eventos
        // nuevos), se revisa enseguida: así sigue bloqueando o descontando del límite.
        handler.postDelayed({ scan(deep = true) }, 1_000)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return
        val pkg = event.packageName?.toString() ?: return
        // Klarna y similares: apagarse sin leer nada de su pantalla.
        if (pkg in SensitiveRules.PACKAGES) {
            if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) SensitiveApps.onOpened(this, pkg)
            return
        }
        // Ignora todo lo que no vigilamos: ahorra batería y no carga al sistema.
        if (pkg == packageName || !Detector.isWatched(pkg)) return
        val isNewScreen = event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
        handler.post { onEvent(pkg, isNewScreen) }
    }

    /**
     * Pide a Android que avise también al abrir Klarna, solo si SinReels puede apagarse y
     * volver a encenderse solo. No va en accessibility_config.xml para que ni la versión
     * "play" ni quien no dio los permisos vigilen una app de pagos.
     */
    private fun watchSensitiveApps() {
        runCatching {
            val info = serviceInfo ?: return
            val base = info.packageNames?.toSet() ?: return
            val wanted = base - SensitiveRules.PACKAGES.keys +
                SensitiveRules.PACKAGES.keys.filter { SensitiveApps.available(this, it) }
            if (wanted == base) return
            info.packageNames = wanted.toTypedArray()
            serviceInfo = info
        }.onFailure { Log.i(TAG, "no se pudo vigilar apps sensibles: $it") }
    }

    /** Se ejecuta en el hilo de trabajo. */
    private fun onEvent(pkg: String, isNewScreen: Boolean) {
        // Pantalla de inicio: saliste de Instagram. No se lee nada aquí.
        if (pkg in Detector.LAUNCHER_PACKAGES) { igGate.onLeft(); cameFromSearch = false; return }

        // Para el aviso de "salud" de la detección (una escritura al día como mucho).
        when {
            pkg == Detector.INSTAGRAM -> Stats.recordSeen(this, Category.INSTAGRAM)
            pkg in Detector.YOUTUBE_PACKAGES -> Stats.recordSeen(this, Category.YOUTUBE)
        }

        // Vía rápida: TikTok se bloquea entero, no hace falta mirar la pantalla.
        if (pkg in Detector.TIKTOK_PACKAGES) {
            if (pause.isBlocking() && BlockSettings.shouldBlock(this, Detector.Hit.TIKTOK) &&
                !budgetAllows(Detector.Hit.TIKTOK)
            ) {
                block(Detector.Hit.TIKTOK, limitMessage())
            }
            return
        }

        val now = SystemClock.uptimeMillis()
        if (isNewScreen) {
            // La ventana nueva a veces aún no está en la lista: se re-escanea poco después.
            // Al cambiar de pantalla también se usan los IDs de respaldo ("deep").
            handler.postDelayed({ scan(deep = true) }, 500)
            handler.postDelayed({ scan(deep = true) }, 1500)
        }
        if (!isNewScreen && now - lastCheck < 300) {
            // Agrupa eventos de contenido muy seguidos en una sola comprobación.
            if (!pendingCheck) {
                pendingCheck = true
                handler.postDelayed({ pendingCheck = false; scan() }, 320)
            }
            return
        }
        scan()
    }

    private fun scan(deep: Boolean = false) {
        lastCheck = SystemClock.uptimeMillis()
        val blocking = pause.isBlocking()
        val diagOn = diagEnabled()
        if (!blocking && !diagOn) return

        // Revisa todas las ventanas (cubre pantalla dividida y ventanas flotantes).
        val roots = mutableListOf<AccessibilityNodeInfo>()
        runCatching { windows.mapNotNullTo(roots) { it.root } }
        rootInActiveWindow?.let { active ->
            if (roots.none { it.packageName == active.packageName }) roots.add(active)
        }

        val cfg = BlockSettings.config(this)
        Detector.customSites = if (cfg.customSites.isNotEmpty() && Premium.isUnlocked(this)) cfg.customSites else emptySet()
        if (roots.none { it.packageName == Detector.INSTAGRAM }) {
            if (diagOn) Log.i(TAG, "DIAG fuera de Instagram: " + roots.map { it.packageName })
            igGate.onLeft()
        }

        for (root in roots) {
            val pkg = root.packageName?.toString() ?: continue
            if (pkg == packageName || !Detector.isWatched(pkg) || pkg in Detector.LAUNCHER_PACKAGES) continue
            val node = A11yNode(root)
            val hit = Detector.check(pkg, node, deep, igExplore = cfg.igBlockExplore)
            if (diagOn && pkg == Detector.INSTAGRAM) diag(node, hit)
            if (!blocking) continue
            if (hit == null) {
                if (pkg == Detector.INSTAGRAM) trackSearch(node)
                if (pkg == Detector.INSTAGRAM && igExceptionsOn()) {
                    val place = Detector.igPlace(node)
                    igGate.onScreen(place, SystemClock.uptimeMillis())
                    if (diagOn) Log.i(TAG, "DIAG onScreen $place roots=${roots.size} -> $igGate")
                }
                continue
            }
            // Respeta los interruptores y el horario de Ajustes.
            if (!BlockSettings.shouldBlock(this, hit)) continue
            if (hit == Detector.Hit.INSTAGRAM_REELS && igAllowed(node)) {
                Log.i(TAG, "ALLOW Instagram (excepción)")
                continue
            }
            // Límite diario: mientras quede tiempo se deja ver y se va descontando.
            if (budgetAllows(hit)) continue
            // Explorar: en vez de echarte, te lleva al buscador (buscar cuentas sí, la rejilla no).
            if (hit == Detector.Hit.INSTAGRAM_EXPLORE && goToSearch(node)) return
            if (hit == Detector.Hit.INSTAGRAM_REELS) igGate.onBlocked()
            block(hit, if (isBudgeted(hit)) limitMessage() else getString(hit.messageRes))
            return
        }
    }

    private var diagCache = false
    private var diagRead = Long.MIN_VALUE / 2
    /** Se consulta como mucho cada 10 s (ahorra llamadas al sistema). */
    private fun diagEnabled(): Boolean {
        val now = SystemClock.uptimeMillis()
        if (now - diagRead > 10_000) {
            diagRead = now
            diagCache = android.provider.Settings.Global.getInt(contentResolver, "sinreels_diag", 0) == 1
        }
        return diagCache
    }

    private var lastDiag = 0L
    private fun diag(root: ScreenNode, hit: Detector.Hit?) {
        val now = SystemClock.uptimeMillis()
        if (now - lastDiag < 700) return
        lastDiag = now
        Log.i(TAG, "DIAG hit=$hit ${Detector.igDiag(root)}")
    }

    private fun igExceptionsOn(): Boolean {
        val c = BlockSettings.config(this)
        return c.igAllowDirect || c.igAllowFollowedHome
    }

    /** Excepciones de Ajustes: Reel de un mensaje directo o de una cuenta que sigues. */
    private fun igAllowed(root: ScreenNode): Boolean {
        if (Focus.active(this)) return false // sesión de enfoque: sin excepciones
        val c = BlockSettings.effective(this)
        if (!c.igAllowDirect && !c.igAllowFollowedHome) return false
        val before = igGate.toString()
        return igGate.allows(
            allowDirect = c.igAllowDirect,
            allowFollowedHome = c.igAllowFollowedHome,
            inReelsTab = Detector.igInReelsTab(root),
            author = if (c.igAllowDirect) Detector.igReelAuthor(root) else null,
            notFollowed = c.igAllowFollowedHome && Detector.igAuthorNotFollowed(root),
            now = SystemClock.uptimeMillis(),
        ).also { if (diagEnabled()) Log.i(TAG, "DIAG $before -> $it $igGate") }
    }

    private var lastSearchJump = Long.MIN_VALUE / 2
    // ¿Vienes del buscador? Si sales de él (atrás) y aparece la rejilla, no se te devuelve al
    // buscador (no podrías salir nunca): se vuelve atrás, al inicio. Se olvida al ir al
    // inicio o a los mensajes de Instagram, o al salir de la app.
    @Volatile private var cameFromSearch = false

    /** Pantalla de Instagram sin nada que bloquear: ¿es el buscador? */
    private fun trackSearch(root: ScreenNode) {
        if (!BlockSettings.config(this).igBlockExplore) return
        when {
            Detector.igInSearchUi(root) -> cameFromSearch = true
            Detector.igPlace(root) != Detector.IgPlace.OTHER -> cameFromSearch = false
        }
    }

    private fun goToSearch(root: ScreenNode): Boolean {
        val now = SystemClock.uptimeMillis()
        if (now - lastSearchJump < 1_500) return true // ya se pulsó: dale tiempo a abrirse
        if (cameFromSearch) { cameFromSearch = false; return false }
        val field = Detector.igSearchField(root) ?: return false
        if (!field.click()) return false
        lastSearchJump = now
        Stats.recordBlock(this, Detector.Hit.INSTAGRAM_EXPLORE)
        notice(getString(R.string.notice_explore))
        return true
    }

    // --- Límite diario (si está configurado) ---
    @Volatile private var watching = false
    private var lastTick = 0L
    private var lastBudgetNotice = Long.MIN_VALUE / 2
    private val budgetTick = Runnable { tickBudget() }

    /** Los vídeos cortos cuentan para el límite; Explorar y los ajustes protegidos no. */
    private fun isBudgeted(hit: Detector.Hit) =
        hit.category != null && hit != Detector.Hit.INSTAGRAM_EXPLORE &&
            BlockSettings.effective(this).dailyLimitMin > 0

    private fun limitMessage() =
        getString(R.string.limit_reached, BlockSettings.config(this).dailyLimitMin)

    /** true = queda tiempo hoy: se deja ver y empieza a contar. */
    private fun budgetAllows(hit: Detector.Hit): Boolean {
        if (!isBudgeted(hit) || Focus.active(this)) return false
        val left = DailyBudget.remainingMs(this)
        if (left <= 0) return false
        if (!watching) {
            watching = true
            val now = SystemClock.uptimeMillis()
            lastTick = now
            if (now - lastBudgetNotice > 60_000) {
                lastBudgetNotice = now
                notice(getString(R.string.notice_budget_left, Budget.label(left)))
            }
            handler.postDelayed(budgetTick, TICK_MS)
        }
        return true
    }

    /** Cada pocos segundos mientras ves vídeos cortos: descuenta y bloquea al acabarse. */
    private fun tickBudget() {
        if (!watching) return
        val now = SystemClock.uptimeMillis()
        val screenOn = getSystemService(android.os.PowerManager::class.java).isInteractive
        val hit = if (screenOn && pause.isBlocking()) currentBudgetedHit() else null
        if (hit == null) { watching = false; return } // dejaste de verlos: no cuenta
        DailyBudget.add(this, Budget.step(now - lastTick))
        lastTick = now
        if (DailyBudget.remainingMs(this) <= 0) {
            watching = false
            if (hit == Detector.Hit.INSTAGRAM_REELS) igGate.onBlocked()
            block(hit, limitMessage())
            StatusWidget.refresh(this)
            return
        }
        handler.postDelayed(budgetTick, TICK_MS)
    }

    /** ¿Hay ahora en pantalla un vídeo corto que cuente para el límite? */
    private fun currentBudgetedHit(): Detector.Hit? {
        val roots = mutableListOf<AccessibilityNodeInfo>()
        runCatching { windows.mapNotNullTo(roots) { it.root } }
        rootInActiveWindow?.let { roots.add(it) }
        for (root in roots) {
            val pkg = root.packageName?.toString() ?: continue
            if (pkg == packageName || !Detector.isWatched(pkg)) continue
            val node = A11yNode(root)
            val hit = Detector.check(pkg, node, igExplore = false) ?: continue
            if (!isBudgeted(hit) || !BlockSettings.shouldBlock(this, hit)) continue
            if (hit == Detector.Hit.INSTAGRAM_REELS && igAllowed(node)) continue
            return hit
        }
        return null
    }

    private fun block(hit: Detector.Hit, message: String = getString(hit.messageRes)) {
        val now = SystemClock.uptimeMillis()
        // Mientras volvemos atrás no se repite: un "atrás" de más te sacaría de la app.
        if (clearing || now - lastBlock < 800) return
        lastBlock = now
        Log.i(TAG, "BLOCK $hit")
        Stats.recordBlock(this, hit)
        val mode = BlockSettings.mode(this)

        // TikTok (la app entera es vídeo corto) y los ajustes protegidos: siempre al inicio.
        val leaveApp = hit == Detector.Hit.TIKTOK || hit == Detector.Hit.PROTECTION ||
            mode == BlockSettings.Mode.FULL_SCREEN
        when {
            // La pantalla completa ya tapa la app y su botón lleva al inicio; un "inicio"
            // aquí la dejaría escondida detrás.
            mode == BlockSettings.Mode.FULL_SCREEN -> {}
            leaveApp -> goHome()
            else -> backUntilClear(attempt = 1)
        }

        when {
            mode == BlockSettings.Mode.FULL_SCREEN -> showScreen(BlockActivity::class.java, message, null)
            mode == BlockSettings.Mode.BACK_CARD && !leaveApp ->
                // Tras volver atrás, para que la tarjeta quede encima de tu pestaña anterior.
                handler.postDelayed({ showScreen(BlockCardActivity::class.java, message, appName(hit)) }, 700)
            else -> notice("🛡 $message")
        }
    }

    /**
     * "Atrás" hasta que desaparezca el Reel/Short: así vuelves a la pestaña en la que
     * estabas sin salir de la app. Si a los 3 intentos sigue ahí, al inicio.
     */
    private fun backUntilClear(attempt: Int) {
        clearing = true
        performGlobalAction(GLOBAL_ACTION_BACK)
        handler.postDelayed({
            val root = rootInActiveWindow
            val pkg = root?.packageName?.toString()
            val still = root != null && pkg != null && pause.isBlocking() &&
                Detector.check(pkg, A11yNode(root), igExplore = BlockSettings.config(this).igBlockExplore)
                    ?.let { BlockSettings.shouldBlock(this, it) } == true
            when {
                !still -> clearing = false
                attempt < MAX_BACKS -> backUntilClear(attempt + 1)
                else -> { clearing = false; goHome() }
            }
        }, 900)
    }

    private fun appName(hit: Detector.Hit) = when (hit) {
        Detector.Hit.INSTAGRAM_REELS, Detector.Hit.INSTAGRAM_EXPLORE -> "Instagram"
        Detector.Hit.YOUTUBE_SHORTS -> "YouTube"
        Detector.Hit.BROWSER -> getString(R.string.app_the_browser)
        Detector.Hit.FACEBOOK_REELS -> "Facebook"
        Detector.Hit.SNAPCHAT_SPOTLIGHT -> "Snapchat"
        else -> null
    }

    private fun showScreen(cls: Class<out BlockActivity>, message: String, app: String?) {
        startActivity(
            Intent(this, cls)
                .putExtra(BlockActivity.EXTRA_MESSAGE, message)
                .putExtra(BlockActivity.EXTRA_APP, app)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
        )
    }

    /** Aviso pequeño abajo, sin tapar nada. Los Toast deben crearse en el hilo principal. */
    private fun notice(text: String) {
        mainHandler.post { Toast.makeText(applicationContext, text, Toast.LENGTH_SHORT).show() }
    }

    private fun goHome() {
        performGlobalAction(GLOBAL_ACTION_HOME)
    }

    override fun onInterrupt() {}

    override fun onUnbind(intent: Intent?): Boolean {
        Log.i(TAG, "desvinculado #${System.identityHashCode(this)}")
        if (live === this) { live = null; running = false }
        // Android a veces reconecta el servicio (p. ej. al desbloquear tras reiniciar) y avisa
        // de la desconexión vieja DESPUÉS de conectar la nueva. Solo se avisa si a los 5 s
        // no hay ningún servicio vivo y de verdad está desactivado.
        val app = applicationContext
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            if (live == null && !WatchdogJob.isAccessibilityEnabled(app) && !SensitiveApps.active(app)) {
                Notifier.showDisabledWarning(app)
            }
        }, 5_000)
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        Log.i(TAG, "destruido #${System.identityHashCode(this)}")
        if (live === this) { live = null; running = false }
        handler.removeCallbacksAndMessages(null)
        worker.quitSafely()
        super.onDestroy()
    }

    /** Resumen anónimo de la app vigilada que hay en pantalla (o null si no hay ninguna). */
    private fun capture(version: String): String? {
        val roots = mutableListOf<AccessibilityNodeInfo>()
        rootInActiveWindow?.let { roots.add(it) }
        runCatching { windows.mapNotNullTo(roots) { it.root } }
        val cfg = BlockSettings.config(this)
        for (root in roots) {
            val pkg = root.packageName?.toString() ?: continue
            if (pkg == packageName || !Detector.isWatched(pkg) || pkg in Detector.LAUNCHER_PACKAGES ||
                pkg in Detector.SETTINGS_PACKAGES) continue
            val node = A11yNode(root)
            val hit = Detector.check(pkg, node, deep = true, igExplore = cfg.igBlockExplore)
            val appVersion = runCatching { packageManager.getPackageInfo(pkg, 0).versionName }.getOrNull()
            return ScreenJson.report(pkg, appVersion, version, hit, node)
        }
        return null
    }

    companion object {
        /** Para el botón "Guardar resumen" del informe de fallos. */
        fun captureReport(version: String): String? = runCatching { live?.capture(version) }.getOrNull()

        /** Los permisos pueden haber cambiado: revisa si hay que atender a Klarna. */
        fun refreshSensitiveApps() { live?.watchSensitiveApps() }

        @Volatile var running = false
        private val IG_GATE = IgReelGate()
        @Volatile private var live: BlockerService? = null
        private const val TAG = "SinReels"
        private const val MAX_BACKS = 3
        private const val TICK_MS = 5_000L
    }
}
