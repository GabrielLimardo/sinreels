package com.sinreels.app

import android.Manifest
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.widget.Toast

/**
 * Apagado al abrir Klarna y atajo "Abrir Klarna" (ver [SensitiveRules]). Solo existen si SinReels puede volver a
 * encenderse solo: necesita WRITE_SECURE_SETTINGS (se da una vez por adb, solo en la
 * versión "full") y "Acceso a uso" (para saber cuándo sales de la app). Si falta algo,
 * no hay atajo ni apagado automático, y desactivar SinReels sigue exigiendo una pausa.
 */
object SensitiveApps {
    private const val TAG = "SinReels"
    private const val PREFS = "sinreels_sensitive"
    private const val K_TARGET = "target"
    private const val K_START = "start_elapsed"
    private const val K_START_WALL = "start_wall"
    private const val K_END = "end_elapsed"
    private const val K_END_LIMIT = "end_by_limit"

    @Volatile private var lastAuto: Long? = null
    @Volatile private var cache: Set<String>? = null

    /**
     * Klarna + las apps elegidas (estas solo en la versión full). Se guarda en memoria porque
     * onAccessibilityEvent lo consulta en cada evento; se invalida al cambiar el ajuste.
     */
    fun packages(ctx: Context): Set<String> = cache ?: SensitiveRules.allPackages(
        if (BuildConfig.ANTI_TAMPER) BlockSettings.config(ctx).sensitiveApps else emptySet()
    ).also { cache = it }

    /** Solo las elegidas por el usuario (sin Klarna). */
    fun extra(ctx: Context): Set<String> = packages(ctx) - SensitiveRules.PACKAGES.keys

    /** Cambió la lista elegida: nueva caché, nueva vigilancia y nuevos atajos. */
    fun onListChanged(ctx: Context) {
        cache = null
        runCatching { publishShortcuts(ctx) }
    }

    /** Nombre visible: el fijo (Klarna) o el que da Android. */
    fun label(ctx: Context, pkg: String): String =
        SensitiveRules.PACKAGES[pkg] ?: runCatching {
            val pm = ctx.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
        }.getOrDefault(pkg)

    private fun prefs(ctx: Context) = ctx.createDeviceProtectedStorageContext()
        .getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun canWriteSecure(ctx: Context) =
        ctx.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

    fun isInstalled(ctx: Context, pkg: String) =
        ctx.packageManager.getLaunchIntentForPackage(pkg) != null

    fun available(ctx: Context, pkg: String) =
        BuildConfig.ANTI_TAMPER && pkg in packages(ctx) && canWriteSecure(ctx) &&
            UsageTime.hasPermission(ctx) && isInstalled(ctx, pkg)

    /** Hay una sesión en curso (SinReels apagado a propósito). */
    fun active(ctx: Context) = prefs(ctx).getString(K_TARGET, null) != null

    private fun me(ctx: Context) = ComponentName(ctx, BlockerService::class.java).flattenToString()

    /** Apaga SinReels y abre [pkg]. Devuelve false si no se pudo. */
    fun start(ctx: Context, pkg: String): Boolean {
        if (!available(ctx, pkg)) return false
        prefs(ctx).edit()
            .putString(K_TARGET, pkg)
            .putLong(K_START, SystemClock.elapsedRealtime())
            .putLong(K_START_WALL, System.currentTimeMillis())
            .commit()
        val cr = ctx.contentResolver
        val ok = runCatching {
            val cur = Settings.Secure.getString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            Settings.Secure.putString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                SensitiveRules.withoutService(cur, me(ctx)))
        }.isSuccess
        if (!ok) { clear(ctx); return false }
        Log.i(TAG, "apagado para $pkg")
        val svc = Intent(ctx, SensitiveWatchService::class.java)
        ctx.startForegroundService(svc)
        return true
    }

    /**
     * El servicio vio abrirse [pkg] desde su icono: se hace lo mismo que con el atajo. Solo se
     * usa el nombre del paquete; nunca se lee la pantalla de estas apps.
     */
    fun onOpened(ctx: Context, pkg: String) {
        val now = SystemClock.elapsedRealtime()
        val p = prefs(ctx)
        val sinceEnd = if (p.contains(K_END)) now - p.getLong(K_END, 0L) else null
        if (!SensitiveRules.shouldAutoStart(pkg, lastAuto?.let { now - it }, sinceEnd, extra(ctx))) return
        if (!available(ctx, pkg)) return
        lastAuto = now
        val restart = SensitiveRules.shouldRestartApp(p.getBoolean(K_END_LIMIT, false), sinceEnd)
        runCatching {
            ctx.startActivity(
                Intent(ctx, SensitiveLaunchActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    .putExtra(SensitiveLaunchActivity.EXTRA_PKG, pkg)
                    .putExtra(SensitiveLaunchActivity.EXTRA_RESTART, restart)
            )
        }.onFailure { Log.i(TAG, "no se pudo apagar para $pkg: $it") }
    }

    /** Vuelve a encender SinReels y termina la sesión. */
    fun reenable(ctx: Context, byLimit: Boolean = false) {
        val cr = ctx.contentResolver
        runCatching {
            val cur = Settings.Secure.getString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            Settings.Secure.putString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                SensitiveRules.withService(cur, me(ctx)))
            Settings.Secure.putInt(cr, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
        }.onFailure { Log.i(TAG, "no se pudo reactivar: $it") }
        prefs(ctx).edit().clear()
            .putLong(K_END, SystemClock.elapsedRealtime())
            .putBoolean(K_END_LIMIT, byLimit)
            .commit()
        Log.i(TAG, "reactivado")
    }

    private fun clear(ctx: Context) = prefs(ctx).edit().clear().commit()

    /** Se llama en cada comprobación (servicio, vigilante, arranque). true = sigue apagado. */
    fun check(ctx: Context): Boolean {
        val p = prefs(ctx)
        val target = p.getString(K_TARGET, null) ?: return false
        val elapsed = SystemClock.elapsedRealtime() - p.getLong(K_START, 0L)
        val fg = lastForeground(ctx, p.getLong(K_START_WALL, 0L))
        val action = SensitiveRules.decide(elapsed, target, fg?.first, fg?.second, ctx.packageName)
        if (action == SensitiveRules.Action.REENABLE) {
            reenable(ctx, byLimit = elapsed >= SensitiveRules.MAX_MS && fg?.first == target)
            return false
        }
        return true
    }

    /** Tras reiniciar el móvil: nunca seguir apagado. */
    fun onBoot(ctx: Context) { if (active(ctx)) reenable(ctx) }

    /** Última app (paquete, actividad) que pasó a primer plano desde [sinceWall]. */
    private fun lastForeground(ctx: Context, sinceWall: Long): Pair<String, String?>? {
        if (!UsageTime.hasPermission(ctx)) return null
        val usm = ctx.getSystemService(UsageStatsManager::class.java)
        val it = usm.queryEvents(sinceWall - 1_000, System.currentTimeMillis() + 1_000)
        val ev = UsageEvents.Event()
        var last: Pair<String, String?>? = null
        while (it.hasNextEvent()) {
            it.getNextEvent(ev)
            if (ev.eventType == UsageEvents.Event.ACTIVITY_RESUMED) last = ev.packageName to ev.className
        }
        return last
    }

    /** Atajos al mantener pulsado el icono de SinReels (y que se pueden fijar en el inicio). */
    fun publishShortcuts(ctx: Context) {
        BlockerService.refreshSensitiveApps() // los permisos pueden haber cambiado
        if (Build.VERSION.SDK_INT < 25) return
        val sm = ctx.getSystemService(ShortcutManager::class.java) ?: return
        val max = sm.maxShortcutCountPerActivity.coerceAtLeast(1)
        val list = packages(ctx).filter { available(ctx, it) }.take(max).map { pkg ->
            val name = label(ctx, pkg)
            ShortcutInfo.Builder(ctx, "sensitive_$pkg")
                .setShortLabel(ctx.getString(R.string.sensitive_open, name))
                .setLongLabel(ctx.getString(R.string.sensitive_open_long, name))
                .setIcon(Icon.createWithResource(ctx, R.drawable.ic_shield))
                .setIntent(
                    Intent(ctx, SensitiveLaunchActivity::class.java)
                        .setAction(Intent.ACTION_VIEW)
                        .putExtra(SensitiveLaunchActivity.EXTRA_PKG, pkg)
                )
                .build()
        }
        runCatching {
            if (list.isEmpty()) sm.removeAllDynamicShortcuts() else sm.dynamicShortcuts = list
        }
    }
}

/** Sin interfaz: apaga SinReels, abre la app y se cierra. */
class SensitiveLaunchActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pkg = intent.getStringExtra(EXTRA_PKG).orEmpty()
        val name = if (pkg in SensitiveApps.packages(this)) SensitiveApps.label(this, pkg) else null
        if (name == null || !SensitiveApps.start(this, pkg)) {
            Toast.makeText(this, R.string.sensitive_unavailable, Toast.LENGTH_LONG).show()
            finish()
            return
        }
        Toast.makeText(this, getString(R.string.sensitive_started, name), Toast.LENGTH_SHORT).show()
        // Se abre la app solo cuando Android ya desconectó el servicio (Klarna lo comprueba al
        // arrancar). Un retardo fijo fallaba a veces si el sistema tardaba en desconectarlo.
        val restart = intent.getBooleanExtra(EXTRA_RESTART, false)
        val handler = Handler(Looper.getMainLooper())
        val t0 = SystemClock.elapsedRealtime()
        val launch = object : Runnable {
            override fun run() {
                val waited = SystemClock.elapsedRealtime() - t0
                if (BlockerService.running && waited < SensitiveRules.UNBIND_WAIT_MS) {
                    handler.postDelayed(this, 100)
                    return
                }
                // Margen extra para que el gestor de accesibilidad actualice su estado.
                handler.postDelayed({
                    val flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                        (if (restart) Intent.FLAG_ACTIVITY_CLEAR_TASK else 0)
                    packageManager.getLaunchIntentForPackage(pkg)?.let { startActivity(it.addFlags(flags)) }
                    finish()
                }, SensitiveRules.SETTLE_MS)
            }
        }
        handler.postDelayed(launch, 300)
    }

    companion object {
        const val EXTRA_PKG = "pkg"
        /** Abrir la app desde cero (ya estaba abierta y vio SinReels activo). */
        const val EXTRA_RESTART = "restart"
    }
}

/**
 * Mientras SinReels está apagado por una app sensible: aviso fijo (para que se vea que está
 * apagado) y comprobación cada 2 s de si saliste de la app. Al salir, lo reactiva y se cierra.
 */
class SensitiveWatchService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            if (SensitiveApps.check(this@SensitiveWatchService)) {
                handler.postDelayed(this, SensitiveRules.POLL_MS)
            } else {
                stopSelf()
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startInForeground()
        handler.removeCallbacks(tick)
        handler.postDelayed(tick, SensitiveRules.POLL_MS)
        return START_STICKY
    }

    private fun startInForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.sensitive_channel), NotificationManager.IMPORTANCE_LOW)
        )
        val n = Notification.Builder(this, CHANNEL).setSmallIcon(R.drawable.ic_shield)
            .setContentTitle(getString(R.string.sensitive_notice_title))
            .setContentText(getString(R.string.sensitive_notice_text))
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, n)
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        // Nunca dejarlo apagado si Android cierra este servicio.
        if (SensitiveApps.active(this)) SensitiveApps.reenable(this)
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "sensitive"
        private const val NOTIF_ID = 77
    }
}
