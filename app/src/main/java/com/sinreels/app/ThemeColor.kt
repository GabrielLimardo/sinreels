package com.sinreels.app

import android.content.Context

/**
 * Plus: color del tema. Cambia el color de "Protegido" (pantalla principal y widgets) y las
 * barras de estadísticas. Los avisos (sin protección, en pausa) siguen en rojo a propósito.
 * Todos los colores tienen contraste de al menos 4.5:1 sobre el fondo oscuro (#101418).
 */
object ThemeRules {
    data class Option(val key: String, val color: Int)

    val OPTIONS = listOf(
        Option("green", 0xFF3DDC97.toInt()),
        Option("blue", 0xFF5AB0FF.toInt()),
        Option("violet", 0xFFB99CFF.toInt()),
        Option("amber", 0xFFFFC857.toInt()),
        Option("pink", 0xFFFF8FC7.toInt()),
    )

    /** Color elegido, o null para el aspecto de siempre (sin Plus o sin elegir). */
    fun chosen(key: String?, unlocked: Boolean): Int? =
        if (!unlocked || key == null) null else OPTIONS.firstOrNull { it.key == key }?.color
}

object ThemeColor {
    private const val PREFS = "sinreels_theme"
    private fun prefs(ctx: Context) = ctx.createDeviceProtectedStorageContext()
        .getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun key(ctx: Context): String? = prefs(ctx).getString("color", null)

    fun set(ctx: Context, key: String?) {
        prefs(ctx).edit().apply { if (key == null) remove("color") else putString("color", key) }.apply()
        StatusWidget.refresh(ctx)
    }

    private fun chosen(ctx: Context) = ThemeRules.chosen(key(ctx), Premium.isUnlocked(ctx))

    /** Color de "Protegido". */
    fun main(ctx: Context): Int = chosen(ctx) ?: ctx.getColor(R.color.ok)

    /** Color de las barras de estadísticas. */
    fun bars(ctx: Context): Int = chosen(ctx) ?: ctx.getColor(R.color.accent)
}
