package com.sinreels.fake

import android.app.Activity
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Pantallas falsas con los mismos IDs de vista que la app real. Extra "screen" para adb:
 *   am start -n <pkg>/com.sinreels.fake.FakeActivity --es screen short|story|feed|dm
 * - feed: inicio (pestaña Inicio seleccionada) con un Reel de una cuenta seguida (btn_short)
 *   y uno sugerido con botón "Seguir" (btn_suggested).
 * - dm: chat de mensajes con un Reel compartido (btn_dm_reel).
 * - En el Reel, "Siguiente" (btn_next) pasa a otro Reel de una cuenta que no sigues.
 */
class FakeActivity : Activity() {
    private var back: (() -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        when (intent.getStringExtra("screen")) {
            "short" -> showShort("ana", follow = false)
            "story" -> showStory()
            "dm" -> showDm()
            "explore" -> showExplore()
            else -> showFeed()
        }
    }

    private fun column(rootId: Int) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; id = rootId
        setPadding(0, 400, 0, 0) // por debajo de la barra de título (edge-to-edge)
    }

    private fun tabs(home: Boolean, search: Boolean = false) = LinearLayout(this).apply {
        addView(TextView(this@FakeActivity).apply {
            id = R.id.feed_tab; text = "  Inicio  "; contentDescription = "Inicio"; isSelected = home
        })
        addView(TextView(this@FakeActivity).apply {
            id = R.id.search_tab; text = "  Buscar  "; contentDescription = "Search and explore"; isSelected = search
        })
        addView(TextView(this@FakeActivity).apply {
            id = R.id.clips_tab; text = "  Reels  "; contentDescription = "Reels"
        })
    }

    private fun showFeed() {
        back = null
        val root = column(R.id.feed_recycler)
        root.addView(TextView(this).apply { text = "FEED (permitido)"; textSize = 26f })
        root.addView(TextView(this).apply { id = R.id.reel_shelf_header; text = "Estantería de Shorts (permitida)" })
        root.addView(Button(this).apply { id = R.id.btn_short; text = "Abrir vídeo corto"
            setOnClickListener { showShort("amigo", follow = false, from = ::showFeed) } })
        root.addView(Button(this).apply { id = R.id.btn_suggested; text = "Reel sugerido"
            setOnClickListener { showShort("tienda.x", follow = true, from = ::showFeed) } })
        root.addView(Button(this).apply { id = R.id.btn_story; text = "Abrir historia"; setOnClickListener { showStory() } })
        root.addView(Button(this).apply { id = R.id.btn_dm; text = "Mensajes"; setOnClickListener { showDm() } })
        root.addView(tabs(home = true))
        setContentView(root)
    }

    private fun showDm() {
        back = ::showFeed
        val root = column(View.generateViewId())
        root.addView(TextView(this).apply { text = "CHAT (permitido)"; textSize = 26f })
        root.addView(Button(this).apply { id = R.id.btn_dm_reel; text = "Reel que te mandaron"
            setOnClickListener { showShort("ana", follow = true, from = ::showDm) } })
        root.addView(EditText(this).apply { id = R.id.row_thread_composer_edittext; hint = "Mensaje…" })
        setContentView(root)
    }

    private fun showShort(author: String, follow: Boolean, from: (() -> Unit)? = null) {
        if (from != null) back = from
        val pagerId = when (BuildConfig.SHORT_ID) {
            "clips_viewer_view_pager" -> R.id.clips_viewer_view_pager
            "reel_recycler" -> R.id.reel_recycler
            else -> View.generateViewId()
        }
        val root = column(pagerId)
        root.addView(TextView(this).apply { text = "VÍDEO CORTO (debería bloquearse)"; textSize = 26f })
        root.addView(TextView(this).apply { id = R.id.clips_author_username; text = author; textSize = 20f })
        if (follow) root.addView(Button(this).apply { text = "Seguir" })
        root.addView(Button(this).apply { id = R.id.btn_next; text = "Siguiente"
            setOnClickListener { showShort("otro.reel", follow = true) } })
        setContentView(root)
    }

    /** Explorar (lupa): rejilla + buscador. Con el buscador escrito, "buscar cuentas". */
    private fun showExplore() {
        back = ::showFeed
        val root = column(R.id.explore_grid)
        root.addView(EditText(this).apply { id = R.id.action_bar_search_edit_text; hint = "Search" })
        root.addView(TextView(this).apply { text = "EXPLORAR (rejilla de vídeos)"; textSize = 26f })
        root.addView(tabs(home = false, search = true))
        setContentView(root)
        root.isFocusableInTouchMode = true
        root.requestFocus() // sin foco en el buscador
    }

    private fun showStory() {
        back = ::showFeed
        setContentView(TextView(this).apply {
            text = "HISTORIA (permitida)"; textSize = 26f; id = R.id.reel_viewer_root
        })
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        val b = back
        when {
            b != null -> b()
            findViewById<View>(R.id.feed_recycler) == null -> showFeed()
            else -> super.onBackPressed()
        }
    }
}
