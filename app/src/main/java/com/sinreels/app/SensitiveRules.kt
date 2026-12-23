package com.sinreels.app

/**
 * Apps que se niegan a funcionar con un servicio de accesibilidad activo (p. ej. Klarna).
 * Al abrir Klarna (desde su icono o con el atajo "Abrir Klarna"), SinReels se apaga, abre la
 * app y se vuelve a encender en cuanto sales de ella. Lógica pura (testeable en la JVM); la parte de Android está en [SensitiveApps].
 */
object SensitiveRules {
    /** Paquete -> nombre visible. Solo apps verificadas que lo piden. */
    val PACKAGES: Map<String, String> = linkedMapOf(
        "com.myklarnamobile" to "Klarna",
    )

    /** Máximo de apps elegidas por el usuario (con Klarna caben en el tope de atajos de Android). */
    const val MAX_EXTRA = 14

    private val PKG_NAME = Regex("""^[A-Za-z][A-Za-z0-9_]*(\.[A-Za-z0-9_]+)+$""")

    /**
     * Apps que nunca pueden apagar SinReels: la propia, todo lo que el detector vigila (vídeos cortos,
     * navegadores, pantalla de inicio) y las pantallas del sistema donde se podría quitar la protección.
     */
    fun isForbidden(pkg: String): Boolean =
        pkg.startsWith("com.sinreels.") ||
            pkg in Detector.TIKTOK_PACKAGES || pkg == Detector.INSTAGRAM || pkg == "com.instagram.lite" ||
            pkg.startsWith("com.instagram.") ||
            pkg in Detector.YOUTUBE_PACKAGES || pkg in Detector.FACEBOOK_PACKAGES || pkg == Detector.SNAPCHAT ||
            pkg in Detector.BROWSER_PACKAGES || pkg in Detector.LAUNCHER_PACKAGES ||
            pkg in Detector.SETTINGS_PACKAGES ||
            pkg.endsWith("permissioncontroller") || pkg.contains("packageinstaller") ||
            pkg == "com.android.systemui" || pkg == "android"

    /** ¿Se puede elegir [pkg] como app extra? (nombre válido, no prohibida, y no es Klarna, que ya va fija). */
    fun isChoosable(pkg: String): Boolean = PKG_NAME.matches(pkg) && pkg !in PACKAGES && !isForbidden(pkg)

    /**
     * Limpia lo que venga de preferencias o de una copia: solo paquetes válidos y permitidos, en
     * orden estable y con tope. Se aplica siempre al leer el ajuste.
     */
    fun sanitize(raw: Collection<*>?): Set<String> =
        raw.orEmpty().mapNotNull { (it as? String)?.trim() }.filter { isChoosable(it) }
            .distinct().sorted().take(MAX_EXTRA).toCollection(LinkedHashSet())

    /** Klarna + las elegidas (Klarna primero). */
    fun allPackages(extra: Collection<String>): Set<String> =
        LinkedHashSet<String>(PACKAGES.keys).apply { addAll(extra.filter { isChoosable(it) }) }

    /** Tope duro: pase lo que pase, a los 15 min SinReels vuelve a estar encendido. */
    const val MAX_MS = 15 * 60_000L
    /** Tiempo que se le da a la app para abrirse antes de exigir que esté en primer plano. */
    const val GRACE_MS = 20_000L
    /** Máximo que se espera a que Android desconecte SinReels antes de abrir la app. */
    const val UNBIND_WAIT_MS = 3_000L
    /** Pausa extra tras la desconexión, antes de abrir la app. */
    const val SETTLE_MS = 500L
    /** Cada cuánto se mira qué app está delante. */
    const val POLL_MS = 2_000L

    /** Tiempo mínimo entre dos apagados automáticos (una apertura genera varios eventos). */
    const val AUTO_DEBOUNCE_MS = 5_000L
    /** Tras volver a encenderse, ignora los últimos eventos de la app que se está cerrando. */
    const val AUTO_COOLDOWN_MS = 2_000L
    /** Tras el tope de 15 min, durante este rato no se reinicia la app (podrías estar pagando). */
    const val KEEP_STATE_MS = 5 * 60_000L

    enum class Action { KEEP_OFF, REENABLE }

    /**
     * ¿Apagar SinReels porque se acaba de ver [pkg]? Tiempos en ms desde el último apagado
     * automático y desde la última vez que se volvió a encender (null si no consta).
     */
    fun shouldAutoStart(
        pkg: String, sinceAutoMs: Long?, sinceEndMs: Long?, extra: Set<String> = emptySet(),
    ): Boolean =
        (pkg in PACKAGES || (pkg in extra && isChoosable(pkg))) &&
            (sinceAutoMs == null || sinceAutoMs !in 0 until AUTO_DEBOUNCE_MS) &&
            (sinceEndMs == null || sinceEndMs !in 0 until AUTO_COOLDOWN_MS)

    /**
     * ¿Abrir la app desde cero? Sí, para que repita su comprobación de accesibilidad; no si
     * SinReels se encendió hace poco por el tope de tiempo y seguías dentro de ella.
     */
    fun shouldRestartApp(endedByLimit: Boolean, sinceEndMs: Long?): Boolean =
        !(endedByLimit && sinceEndMs != null && sinceEndMs in 0 until KEEP_STATE_MS)

    /**
     * ¿Seguir apagado? [fgPkg]/[fgClass]: última app que pasó a primer plano desde que empezó
     * (null si ninguna). Se vuelve a encender al ir al inicio, a SinReels, a una app de vídeos
     * cortos, a Ajustes o a un navegador. Otras apps (la del banco, la pantalla de permisos,
     * una pestaña personalizada del navegador abierta por la propia app) no cuentan como salir.
     */
    fun decide(elapsedMs: Long, target: String, fgPkg: String?, fgClass: String?, ownPkg: String): Action {
        if (elapsedMs < 0 || elapsedMs >= MAX_MS) return Action.REENABLE
        if (fgPkg == null) return if (elapsedMs < GRACE_MS) Action.KEEP_OFF else Action.REENABLE
        if (fgPkg == target) return Action.KEEP_OFF
        if (fgPkg == ownPkg) return if (elapsedMs < GRACE_MS) Action.KEEP_OFF else Action.REENABLE
        if (fgPkg.endsWith("permissioncontroller")) return Action.KEEP_OFF
        if (fgPkg in Detector.BROWSER_PACKAGES) {
            return if (fgClass?.contains("customtab", ignoreCase = true) == true) Action.KEEP_OFF
            else Action.REENABLE
        }
        val leaves = fgPkg in Detector.LAUNCHER_PACKAGES || fgPkg in Detector.TIKTOK_PACKAGES ||
            fgPkg == Detector.INSTAGRAM || fgPkg == "com.instagram.lite" ||
            fgPkg in Detector.YOUTUBE_PACKAGES || fgPkg in Detector.FACEBOOK_PACKAGES ||
            fgPkg == Detector.SNAPCHAT || fgPkg in Detector.SETTINGS_PACKAGES
        return if (leaves) Action.REENABLE else Action.KEEP_OFF
    }

    /** "pkg/.Clase" -> "pkg/pkg.Clase", para comparar entradas de la lista de servicios. */
    fun normalize(entry: String): String {
        val slash = entry.indexOf('/')
        if (slash <= 0) return entry
        val pkg = entry.substring(0, slash)
        val cls = entry.substring(slash + 1)
        return if (cls.startsWith(".")) "$pkg/$pkg$cls" else entry
    }

    private fun parts(current: String?) = current.orEmpty().split(':').filter { it.isNotBlank() }

    /** La lista de servicios activos con [me] añadido (sin duplicar y conservando los demás). */
    fun withService(current: String?, me: String): String {
        val list = parts(current)
        return if (list.any { normalize(it) == normalize(me) }) list.joinToString(":")
        else (list + me).joinToString(":")
    }

    /** La lista de servicios activos sin [me] (los demás, como el de Microsoft, se quedan). */
    fun withoutService(current: String?, me: String): String =
        parts(current).filter { normalize(it) != normalize(me) }.joinToString(":")
}
