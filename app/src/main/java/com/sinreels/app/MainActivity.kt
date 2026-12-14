package com.sinreels.app

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputType
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var pause: PauseManager

    private val tick = object : Runnable {
        override fun run() {
            refresh()
            handler.postDelayed(this, 1000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        SystemBars.pad(this)
        pause = PauseManager.get(this)

        findViewById<Button>(R.id.btnAcc).setOnClickListener {
            if (WatchdogJob.isAccessibilityEnabled(this) && !BlockerService.running) showReconnectHelp()
            else showAccessibilityDisclosure()
        }
        findViewById<Button>(R.id.btnNotif).setOnClickListener {
            if (Build.VERSION.SDK_INT >= 33) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
            }
        }

        // Los tres botones de pausa salen de Ajustes (p. ej. 5/10/15 min).
        PAUSE_BUTTONS.forEachIndexed { i, id ->
            findViewById<Button>(id).setOnClickListener {
                requestPause(BlockSettings.config(this).pauseOptions[i])
            }
        }
        findViewById<Button>(R.id.btnFocus).setOnClickListener { askFocus() }
        findViewById<Button>(R.id.btnSettings).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        findViewById<Button>(R.id.btnStatsScreen).setOnClickListener {
            startActivity(Intent(this, StatsActivity::class.java))
        }
        findViewById<Button>(R.id.btnEndPause).setOnClickListener {
            pause.endPauseNow()
            PauseAlarms.cancel(this)
            refresh()
        }
        WatchdogJob.schedule(this)
    }

    /**
     * Aviso destacado antes de pedir el permiso de accesibilidad (obligatorio en Google Play):
     * qué lee la app, para qué, que no sale del móvil, y consentimiento explícito.
     */
    private fun showAccessibilityDisclosure() {
        val msg = getString(R.string.acc_disclosure_1) + "\n\n" + getString(R.string.acc_disclosure_2) + "\n\n" +
            getString(R.string.acc_disclosure_3) +
            (if (BuildConfig.ANTI_TAMPER) " " + getString(R.string.acc_disclosure_3_full) else "") + "\n\n" +
            getString(R.string.acc_disclosure_4) + "\n\n" + getString(R.string.acc_disclosure_5)
        AlertDialog.Builder(this)
            .setTitle(R.string.acc_disclosure_title)
            .setMessage(msg)
            .setCancelable(false)
            .setPositiveButton(R.string.acc_disclosure_accept) { _, _ ->
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
            .setNegativeButton(R.string.acc_disclosure_decline, null)
            .show()
    }

    /**
     * Una sola vez (versión play): avisa de que llega SinReels Plus, qué incluirá y que todo
     * lo que ya existe sigue gratis. En la versión full Plus va incluido, así que no se muestra.
     */
    private fun maybeShowPlusIntro() {
        if (BuildConfig.PREMIUM_FREE) return
        val prefs = createDeviceProtectedStorageContext().getSharedPreferences("sinreels_premium", MODE_PRIVATE)
        if (prefs.getBoolean("intro_seen", false)) return
        prefs.edit().putBoolean("intro_seen", true).apply()
        AlertDialog.Builder(this)
            .setTitle(R.string.plus_intro_title)
            .setMessage(getString(R.string.plus_intro_text) + "\n\n" + getString(R.string.plus_coming_list) +
                "\n\n" + getString(R.string.plus_coming_note))
            .setPositiveButton(R.string.ok_got_it, null)
            .show()
    }

    /** Activado pero desconectado: Android no reconecta el servicio tras algunas actualizaciones. */
    private fun showReconnectHelp() {
        AlertDialog.Builder(this)
            .setTitle(R.string.reconnect_title)
            .setMessage(R.string.reconnect_text)
            .setPositiveButton(R.string.go_to_accessibility) { _, _ ->
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
            .setNegativeButton(R.string.not_now, null)
            .show()
    }

    override fun onResume() {
        super.onResume()
        handler.removeCallbacks(tick)
        handler.post(tick)
        SensitiveApps.publishShortcuts(this)
        Store.refresh(this)
        maybeShowPlusIntro()
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(tick)
    }

    /** La primera pausa es inmediata; durante la espera hay que escribir la frase. */
    private fun requestPause(minutes: Int) {
        when {
            Focus.active(this) -> Toast.makeText(this, R.string.focus_no_pause, Toast.LENGTH_SHORT).show()
            BlockSettings.pausesBlocked(this) ->
                Toast.makeText(this, R.string.profile_no_pause, Toast.LENGTH_SHORT).show()
            !pause.canRequestPause() -> refresh()
            pause.needsPhrase() -> askPhrase(minutes)
            else -> beginPause(minutes, phraseConfirmed = false)
        }
    }

    private fun askPhrase(minutes: Int) {
        val cfgP = BlockSettings.config(this)
        val words = cfgP.phraseWords
        val custom = if (Premium.isUnlocked(this)) cfgP.customPhrase else null
        val target = Phrase.targetFor(words, custom, lang = resources.configuration.locales[0].language)
        val input = EditText(this).apply {
            hint = if (words == 0) target else getString(R.string.phrase_hint)
            gravity = android.view.Gravity.CENTER_HORIZONTAL
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS or
                InputType.TYPE_TEXT_FLAG_MULTI_LINE
            // Sin copiar y pegar: hay que escribirlo.
            isLongClickable = false
            setTextIsSelectable(false)
            customSelectionActionModeCallback = NoActions
            customInsertionActionModeCallback = NoActions
        }
        val ask = if (words == 0) getString(R.string.phrase_ask_fixed, minutes)
            else getString(R.string.phrase_ask_random, minutes, words)
        val d = resources.displayMetrics.density
        fun px(v: Int) = (v * d).toInt()
        fun label(text: String, sp: Float, bold: Boolean = false, alpha: Float = 1f) = TextView(this).apply {
            this.text = text
            textSize = sp
            gravity = android.view.Gravity.CENTER
            textAlignment = View.TEXT_ALIGNMENT_CENTER
            this.alpha = alpha
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
        }
        val card = label(target, 20f, bold = true).apply {
            setPadding(px(16), px(14), px(16), px(14))
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = px(14).toFloat()
                setColor(0x22808080)
            }
        }
        input.setPadding(px(12), px(12), px(12), px(12))
        val content = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(px(24), px(24), px(24), px(8))
            fun gap(h: Int) = addView(View(this@MainActivity), android.widget.LinearLayout.LayoutParams(1, px(h)))
            addView(label(getString(R.string.phrase_title), 20f, bold = true))
            gap(10)
            addView(label(ask, 15f, alpha = 0.8f))
            gap(16)
            addView(card, android.widget.LinearLayout.LayoutParams(
                android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                android.widget.LinearLayout.LayoutParams.WRAP_CONTENT))
            gap(12)
            addView(input, android.widget.LinearLayout.LayoutParams(
                android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                android.widget.LinearLayout.LayoutParams.WRAP_CONTENT))
            gap(8)
            addView(label(getString(R.string.phrase_starts), 13f, alpha = 0.6f))
        }
        AlertDialog.Builder(this)
            .setView(content)
            .setPositiveButton(R.string.phrase_continue) { _, _ ->
                if (Phrase.matches(target, input.text.toString())) {
                    beginPause(minutes, phraseConfirmed = true)
                } else {
                    Toast.makeText(this, R.string.phrase_mismatch, Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton(R.string.phrase_cancel, null)
            .show()
    }

    /** Plus: sesión de enfoque. Endurece, así que se puede empezar siempre (salvo en pausa). */
    private fun askFocus() {
        if (!Premium.isUnlocked(this)) {
            Toast.makeText(this, R.string.plus_needed, Toast.LENGTH_SHORT).show(); return
        }
        if (pause.status().state == PauseManager.State.PAUSED) {
            Toast.makeText(this, R.string.focus_not_in_pause, Toast.LENGTH_SHORT).show(); return
        }
        val opts = FocusRules.CHOICES
        AlertDialog.Builder(this)
            .setTitle(R.string.focus_title)
            .setItems(opts.map { Config.cooldownLabel(it) }.toTypedArray()) { _, i ->
                AlertDialog.Builder(this)
                    .setTitle(R.string.focus_title)
                    .setMessage(getString(R.string.focus_confirm, Config.cooldownLabel(opts[i])))
                    .setPositiveButton(R.string.focus_start) { _, _ -> Focus.start(this, opts[i]); refresh() }
                    .setNegativeButton(R.string.phrase_cancel, null)
                    .show()
            }
            .show()
    }

    /** Menú de texto vacío: sin "Pegar" ni "Copiar". */
    private object NoActions : android.view.ActionMode.Callback {
        override fun onCreateActionMode(mode: android.view.ActionMode?, menu: android.view.Menu?) = false
        override fun onPrepareActionMode(mode: android.view.ActionMode?, menu: android.view.Menu?) = false
        override fun onActionItemClicked(mode: android.view.ActionMode?, item: android.view.MenuItem?) = false
        override fun onDestroyActionMode(mode: android.view.ActionMode?) {}
    }

    /** Empieza al instante: puedes ir directo a Instagram. */
    private fun beginPause(min: Int, phraseConfirmed: Boolean) {
        if (pause.startPause(min, phraseConfirmed)) {
            PauseAlarms.schedule(this, min * 60_000L)
            Stats.recordPause(this)
            QuickTile.refresh(this)
            StatusWidget.refresh(this)
            Toast.makeText(this, getString(R.string.pause_started, min), Toast.LENGTH_LONG).show()
        }
        refresh()
    }

    private fun refresh() {
        val accEnabled = WatchdogJob.isAccessibilityEnabled(this)
        val disconnected = accEnabled && !BlockerService.running
        val accOn = accEnabled && !disconnected
        val notifOn = Build.VERSION.SDK_INT < 33 ||
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

        text(R.id.tvAcc, getString(when {
            accOn -> R.string.acc_on
            disconnected -> R.string.acc_disconnected
            else -> R.string.acc_off
        }))
        show(R.id.btnAcc, !accOn)
        text(R.id.btnAcc, getString(if (disconnected) R.string.btn_reconnect else R.string.btn_enable))
        text(R.id.tvNotif, getString(if (notifOn) R.string.notif_on else R.string.notif_off))
        show(R.id.btnNotif, !notifOn)

        val st = pause.status()
        val status = findViewById<TextView>(R.id.tvStatus)
        when {
            !accOn -> {
                status.text = getString(R.string.status_unprotected)
                status.setTextColor(getColor(R.color.accent))
                text(R.id.tvStatusDetail, getString(if (disconnected)
                    R.string.status_detail_disconnected else R.string.status_detail_enable))
            }
            Focus.active(this) -> {
                status.text = getString(R.string.focus_status, PauseManager.format(Focus.remainingMs(this)))
                status.setTextColor(ThemeColor.main(this))
                text(R.id.tvStatusDetail, getString(R.string.focus_status_detail))
            }
            st.state == PauseManager.State.PAUSED -> {
                status.text = getString(R.string.status_paused, PauseManager.format(st.remainingMs))
                status.setTextColor(getColor(R.color.accent))
                text(R.id.tvStatusDetail, getString(R.string.status_detail_paused))
            }
            else -> {
                val inHours = BlockSettings.activeNow(this)
                status.text = getString(if (inHours) R.string.st_protected else R.string.st_off_hours)
                status.setTextColor(if (inHours) ThemeColor.main(this) else getColor(R.color.muted))
                val cfg0 = BlockSettings.config(this)
                val limitLine = if (cfg0.dailyLimitMin > 0) {
                    val used = DailyBudget.usedMs(this)
                    "\n" + getString(R.string.status_limit_line,
                        Budget.label(used.coerceAtMost(cfg0.dailyLimitMin * 60_000L)), cfg0.dailyLimitMin) +
                        (if (DailyBudget.remainingMs(this) <= 0) getString(R.string.status_limit_done) else "")
                } else ""
                text(R.id.tvStatusDetail,
                    (if (inHours) getString(R.string.status_blocking,
                        cfg0.categories.joinToString(", ") { it.shortName(this) })
                    else getString(R.string.status_off_hours_detail)) + limitLine)
            }
        }

        val focusOn = Focus.active(this)
        show(R.id.pauseButtons, st.state != PauseManager.State.PAUSED && !focusOn)
        show(R.id.btnFocus, accOn && st.state != PauseManager.State.PAUSED && !focusOn)
        val cfg = BlockSettings.config(this)
        val cooldown = Config.cooldownLabel(cfg.cooldownMin)
        PAUSE_BUTTONS.forEachIndexed { i, id -> text(id, "${cfg.pauseOptions[i]} min") }
        show(R.id.btnEndPause, st.state == PauseManager.State.PAUSED)
        text(
            R.id.tvPauseInfo, when {
                st.state == PauseManager.State.PAUSED ->
                    getString(R.string.pause_info_paused, cooldown)
                st.state == PauseManager.State.COOLDOWN ->
                    getString(R.string.pause_info_cooldown, PauseManager.format(st.remainingMs))
                else -> if (cfg.phraseWords == 0) getString(R.string.pause_info_idle_fixed, cooldown)
                    else getString(R.string.pause_info_idle_random, cooldown, cfg.phraseWords)
            }
        )
        val streak = Stats.streak(this)
        text(R.id.tvStats, getString(R.string.stats_line, Stats.blocksToday(this)) + " · " +
            resources.getQuantityString(R.plurals.streak_no_pause, streak, streak))
        val health = Stats.healthWarnings(this)
        show(R.id.tvHealth, health.isNotEmpty())
        if (health.isNotEmpty()) text(R.id.tvHealth,
            getString(R.string.health_warning, health.joinToString(", ") { it.shortName(this) }))
    }

    companion object {
        private val PAUSE_BUTTONS = listOf(R.id.btn5, R.id.btn10, R.id.btn15)
    }

    private fun text(id: Int, s: String) { findViewById<TextView>(id).text = s }
    private fun show(id: Int, visible: Boolean) {
        findViewById<View>(id).visibility = if (visible) View.VISIBLE else View.GONE
    }
}
