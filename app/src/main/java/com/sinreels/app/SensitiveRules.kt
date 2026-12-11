package com.sinreels.app

/**
 * Apps que se niegan a funcionar con un servicio de accesibilidad activo (p. ej. Klarna).
 * El atajo "Abrir Klarna" apaga SinReels, abre la app y lo vuelve a encender en cuanto
 * sales de ella. Lógica pura (testeable en la JVM); la parte de Android está en [SensitiveApps].
 */
object SensitiveRules {
    /** Paquete -> nombre visible. Solo apps verificadas que lo piden. */
    val PACKAGES: Map<String, String> = linkedMapOf(
        "com.myklarnamobile" to "Klarna",
    )

    /** Tope duro: pase lo que pase, a los 15 min SinReels vuelve a estar encendido. */
    const val MAX_MS = 15 * 60_000L
    /** Tiempo que se le da a la app para abrirse antes de exigir que esté en primer plano. */
    const val GRACE_MS = 8_000L
    /** Cada cuánto se mira qué app está delante. */
    const val POLL_MS = 2_000L

    enum class Action { KEEP_OFF, REENABLE }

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
