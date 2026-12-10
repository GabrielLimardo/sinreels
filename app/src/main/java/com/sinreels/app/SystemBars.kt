package com.sinreels.app

import android.app.Activity
import android.os.Build
import android.view.View
import android.view.WindowInsets

/**
 * Android 15+ dibuja las apps de borde a borde (obligatorio con targetSdk 35+): sin esto el
 * contenido queda debajo de la barra de estado y de la de navegación.
 */
object SystemBars {
    fun pad(a: Activity) {
        if (Build.VERSION.SDK_INT < 30) return // antes de Android 11 no se fuerza borde a borde
        val content = a.findViewById<View>(android.R.id.content) ?: return
        content.setOnApplyWindowInsetsListener { v, insets ->
            val b = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            v.setPadding(b.left, b.top, b.right, b.bottom)
            insets
        }
        content.requestApplyInsets()
    }
}
