package com.sinreels.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.TextView

/**
 * Pantalla de bloqueo completa (modo "Pantalla de bloqueo y salir"): el botón y "atrás"
 * llevan al inicio. [BlockCardActivity] es la versión tarjeta: el botón solo la cierra.
 */
open class BlockActivity : Activity() {

    protected open val isCard = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_block)
        if (!isCard) SystemBars.pad(this)
        if (isCard) {
            // Tarjeta compacta: sin fondo propio (lo pone el tema) y con la altura justa.
            findViewById<android.view.ViewGroup>(android.R.id.content).getChildAt(0).apply {
                background = null
                layoutParams = layoutParams.apply { height = android.view.ViewGroup.LayoutParams.WRAP_CONTENT }
                setPadding(48, 48, 48, 40)
            }
        }
        bind(intent)
        findViewById<Button>(R.id.btnHome).setOnClickListener { leave() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        bind(intent)
    }

    private fun bind(intent: Intent) {
        findViewById<TextView>(R.id.blockTitle).text =
            intent.getStringExtra(EXTRA_MESSAGE) ?: getString(R.string.block_default_title)
        val st = PauseManager.get(this).status()
        findViewById<TextView>(R.id.blockSub).text = when (st.state) {
            PauseManager.State.COOLDOWN ->
                getString(R.string.block_sub_cooldown, PauseManager.format(st.remainingMs))
            else -> getString(R.string.block_sub_breathe, Stats.blocksToday(this))
        }
        val app = intent.getStringExtra(EXTRA_APP)
        findViewById<Button>(R.id.btnHome).text = when {
            !isCard -> getString(R.string.block_btn_home)
            app != null -> getString(R.string.block_btn_back_to, app)
            else -> getString(R.string.block_btn_continue)
        }
    }

    private fun leave() {
        if (!isCard) {
            startActivity(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
        finish()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() = leave()

    companion object {
        const val EXTRA_MESSAGE = "msg"
        const val EXTRA_APP = "app"
    }
}

/** Tarjeta pequeña sobre la app (modo "Volver atrás + tarjeta"). */
class BlockCardActivity : BlockActivity() {
    override val isCard = true
}
