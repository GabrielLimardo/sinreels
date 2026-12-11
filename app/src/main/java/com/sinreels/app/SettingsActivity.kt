package com.sinreels.app

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.app.TimePickerDialog
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView

/**
 * Ajustes. Hacer el bloqueo más estricto se aplica al momento; aflojarlo solo se puede
 * durante una pausa (si no, cambiar un ajuste sería una pausa sin límite).
 */
class SettingsActivity : Activity() {

    private lateinit var list: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(24), dp(18), dp(32))
        }
        setContentView(ScrollView(this).apply { addView(list) })
        SystemBars.pad(this)
        title = getString(R.string.settings_title)
    }

    override fun onResume() {
        super.onResume()
        Store.onChange = { if (!isFinishing) render() }
        Store.refresh(this)
        render()
    }

    override fun onPause() {
        super.onPause()
        Store.onChange = null
    }

    // ---------------------------------------------------------------- pantalla
    private fun render() {
        list.removeAllViews()
        val c = BlockSettings.config(this)
        val relaxOk = BlockSettings.canRelax(this)

        list.addView(text(getString(R.string.settings_title), 26f, bold = true))
        list.addView(text(
            getString(if (relaxOk) R.string.set_relax_ok else R.string.set_relax_locked),
            14f, muted = true,
        ).apply { setPadding(0, dp(4), 0, dp(6)) })

        // Qué bloquear
        list.addView(card(getString(R.string.set_what)).apply {
            Category.entries.forEach { cat ->
                addView(Switch(this@SettingsActivity).apply {
                    text = cat.label(this@SettingsActivity)
                    setTextColor(getColor(R.color.text))
                    isChecked = cat in c.categories
                    setPadding(0, dp(6), 0, dp(6))
                    setOnCheckedChangeListener { _, on ->
                        apply(c.copy(categories = if (on) c.categories + cat else c.categories - cat))
                    }
                })
                if (cat == Category.INSTAGRAM && cat in c.categories) {
                    addView(subSwitch(
                        getString(R.string.set_ig_direct),
                        c.igAllowDirect,
                    ) { on -> apply(c.copy(igAllowDirect = on)) })
                    addView(subSwitch(
                        getString(R.string.set_ig_followed),
                        c.igAllowFollowedHome,
                    ) { on -> apply(c.copy(igAllowFollowedHome = on)) })
                    addView(subSwitch(
                        getString(R.string.set_ig_explore),
                        c.igBlockExplore,
                    ) { on -> apply(c.copy(igBlockExplore = on)) })
                }
            }
        })

        // Horario
        list.addView(card(getString(R.string.set_schedule)).apply {
            val group = RadioGroup(this@SettingsActivity)
            val always = radio(getString(R.string.set_always), c.schedule.alwaysOn)
            val ranges = radio(getString(R.string.set_only_ranges), !c.schedule.alwaysOn)
            group.addView(always); group.addView(ranges)
            group.setOnCheckedChangeListener { _, id ->
                apply(c.copy(schedule = c.schedule.copy(alwaysOn = id == always.id)))
            }
            addView(group)
            if (!c.schedule.alwaysOn) {
                if (c.schedule.ranges.isEmpty()) {
                    addView(text(getString(R.string.set_no_ranges), 14f, muted = true))
                }
                c.schedule.ranges.forEachIndexed { i, r ->
                    addView(LinearLayout(this@SettingsActivity).apply {
                        gravity = Gravity.CENTER_VERTICAL
                        addView(text(r.describe(this@SettingsActivity), 15f).apply {
                            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                        })
                        addView(Button(this@SettingsActivity).apply {
                            text = getString(R.string.set_remove)
                            setOnClickListener {
                                apply(c.copy(schedule = c.schedule.copy(
                                    ranges = c.schedule.ranges.filterIndexed { j, _ -> j != i })))
                            }
                        })
                    })
                }
                addView(Button(this@SettingsActivity).apply {
                    text = getString(R.string.set_add_range)
                    setOnClickListener { addRange(c) }
                })
            }
        })

        // Límite diario
        list.addView(card(getString(R.string.set_limit)).apply {
            addView(text(
                if (c.dailyLimitMin == 0) getString(R.string.set_limit_none_detail)
                else getString(R.string.set_limit_detail, c.dailyLimitMin,
                    Budget.label(DailyBudget.usedMs(this@SettingsActivity))),
                14f, muted = true))
            addView(Button(this@SettingsActivity).apply {
                text = if (c.dailyLimitMin == 0) getString(R.string.set_limit_btn_none)
                else getString(R.string.set_limit_btn, c.dailyLimitMin)
                setOnClickListener {
                    choose(getString(R.string.set_limit_choose), Config.DAILY_LIMIT_CHOICES,
                        { if (it == 0) getString(R.string.set_limit_opt_none) else getString(R.string.set_limit_opt, it) },
                        c.dailyLimitMin) { apply(c.copy(dailyLimitMin = it)) }
                }
            })
        })

        // Pausas y espera
        list.addView(card(getString(R.string.set_pauses)).apply {
            addView(text(getString(R.string.set_pause_buttons, c.pauseOptions.joinToString(" / ")), 15f))
            addView(Button(this@SettingsActivity).apply {
                text = getString(R.string.set_max_pause_btn, c.maxPause)
                setOnClickListener {
                    choose(getString(R.string.set_max_pause), Config.PAUSE_PRESETS.keys.toList(),
                        { getString(R.string.set_max_pause_opt, it, Config.PAUSE_PRESETS.getValue(it).joinToString("/")) },
                        c.maxPause) { apply(c.copy(maxPause = it)) }
                }
            })
            addView(Button(this@SettingsActivity).apply {
                text = getString(R.string.set_cooldown_btn, Config.cooldownLabel(c.cooldownMin))
                setOnClickListener {
                    choose(getString(R.string.set_cooldown), Config.COOLDOWN_CHOICES,
                        { Config.cooldownLabel(it) }, c.cooldownMin) { apply(c.copy(cooldownMin = it)) }
                }
            })
            addView(text(getString(R.string.set_phrase_intro), 14f, muted = true))
            addView(Button(this@SettingsActivity).apply {
                text = getString(R.string.set_phrase_btn, phraseShort(c.phraseWords))
                setOnClickListener {
                    choose(getString(R.string.set_phrase_choose), Phrase.CHOICES,
                        { phraseLabel(it) }, c.phraseWords) { apply(c.copy(phraseWords = it)) }
                }
            })
        })

        // SinReels Plus y donaciones
        list.addView(plusCard())

        // Copia de seguridad
        list.addView(card(getString(R.string.set_backup)).apply {
            addView(text(getString(R.string.set_backup_detail), 14f, muted = true))
            addView(Button(this@SettingsActivity).apply {
                text = getString(R.string.set_export)
                setOnClickListener {
                    startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT)
                        .addCategory(Intent.CATEGORY_OPENABLE)
                        .setType("application/json")
                        .putExtra(Intent.EXTRA_TITLE, "sinreels-backup-${java.time.LocalDate.now()}.json"), REQ_EXPORT)
                }
            })
            addView(Button(this@SettingsActivity).apply {
                text = getString(R.string.set_import)
                setOnClickListener {
                    startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT)
                        .addCategory(Intent.CATEGORY_OPENABLE)
                        .setType("*/*"), REQ_IMPORT)
                }
            })
        })

        // Cuando se bloquea algo (no cambia lo estricto: libre)
        list.addView(card(getString(R.string.set_when_blocked)).apply {
            val group = RadioGroup(this@SettingsActivity)
            val current = BlockSettings.mode(this@SettingsActivity)
            val detail = text(getString(current.detailRes), 14f, muted = true)
            BlockSettings.Mode.entries.forEach { m ->
                group.addView(radio(getString(m.labelRes), m == current).apply { tag = m })
            }
            group.setOnCheckedChangeListener { g, id ->
                val m = g.findViewById<View>(id).tag as BlockSettings.Mode
                BlockSettings.setMode(this@SettingsActivity, m)
                detail.text = getString(m.detailRes)
            }
            addView(group); addView(detail)
        })
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data ?: return
        if (resultCode != RESULT_OK) return
        val msg = runCatching {
            when (requestCode) {
                REQ_EXPORT -> {
                    contentResolver.openOutputStream(uri, "wt")!!.use {
                        it.write(Backup.export(this).toByteArray())
                    }
                    getString(R.string.backup_saved)
                }
                REQ_IMPORT -> {
                    val json = contentResolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) }
                    when (Backup.import(this, json, BlockSettings.canRelax(this))) {
                        Backup.Result.ALL -> getString(R.string.backup_imported)
                        Backup.Result.STATS_ONLY -> getString(R.string.backup_stats_only)
                        Backup.Result.INVALID -> getString(R.string.backup_invalid)
                    }
                }
                else -> return
            }
        }.getOrElse { getString(R.string.backup_failed, it.message.orEmpty()) }
        QuickTile.refresh(this)
        StatusWidget.refresh(this)
        render()
        AlertDialog.Builder(this).setMessage(msg).setPositiveButton(R.string.ok_got_it, null).show()
    }

    /** Aplica el cambio si se permite; si afloja y no estás en pausa, lo explica y no cambia nada. */
    private fun apply(candidate: Config) {
        val current = BlockSettings.config(this)
        if (Rules.isRelaxing(current, candidate) && !BlockSettings.canRelax(this)) {
            AlertDialog.Builder(this)
                .setTitle(R.string.relax_title)
                .setMessage(R.string.relax_text)
                .setPositiveButton(R.string.ok_got_it, null)
                .show()
        } else {
            BlockSettings.save(this, candidate)
            QuickTile.refresh(this)
            StatusWidget.refresh(this)
        }
        render()
    }

    private fun addRange(c: Config) {
        val presets = listOf(
            TimeRange.WEEKDAYS to getString(R.string.days_weekdays),
            TimeRange.ALL_DAYS to getString(R.string.days_all),
            TimeRange.WEEKEND to getString(R.string.days_weekend),
        )
        AlertDialog.Builder(this)
            .setTitle(R.string.set_which_days)
            .setItems(presets.map { it.second }.toTypedArray()) { _, which ->
                val days = presets[which].first
                pickTime(getString(R.string.set_start_at), 9 * 60) { start ->
                    pickTime(getString(R.string.set_end_at), 18 * 60) { end ->
                        apply(c.copy(schedule = c.schedule.copy(
                            ranges = c.schedule.ranges + TimeRange(days, start, end))))
                    }
                }
            }
            .show()
    }

    private fun pickTime(title: String, initial: Int, done: (Int) -> Unit) {
        TimePickerDialog(this, { _, h, m -> done(h * 60 + m) }, initial / 60, initial % 60, true)
            .apply { setTitle(title) }.show()
    }

    private fun <T> choose(title: String, options: List<T>, label: (T) -> String, current: T, done: (T) -> Unit) {
        AlertDialog.Builder(this)
            .setTitle(title)
            .setSingleChoiceItems(options.map(label).toTypedArray(), options.indexOf(current)) { d, i ->
                d.dismiss(); done(options[i])
            }
            .show()
    }

    /** Opción de dificultad: "Fácil: «elijo distraerme»", "Media: 5 palabras al azar"… */
    private fun phraseLabel(words: Int): String {
        val lang = resources.configuration.locales[0].language
        return when (words) {
            0 -> getString(R.string.phrase_level_easy, Phrase.fixed(lang))
            5 -> getString(R.string.phrase_level_medium, words)
            10 -> getString(R.string.phrase_level_hard, words)
            20 -> getString(R.string.phrase_level_very_hard, words)
            else -> getString(R.string.phrase_level_extreme, words)
        }
    }

    private fun phraseShort(words: Int): String =
        if (words == 0) getString(R.string.phrase_short_fixed) else getString(R.string.phrase_short_random, words)

    /** Estado de Plus (solo extras; lo básico es gratis siempre) y donaciones. */
    private fun plusCard() = card(getString(R.string.plus_title)).apply {
        val st = Premium.state(this@SettingsActivity)
        val grace = Premium.graceDaysLeft(this@SettingsActivity)
        val status = when {
            BuildConfig.PREMIUM_FREE -> getString(R.string.plus_included)
            st.owned -> getString(R.string.plus_owned)
            st.active != true -> getString(R.string.plus_free_all)
            grace > 0 -> resources.getQuantityString(R.plurals.plus_grace, grace, grace)
            else -> getString(R.string.plus_locked)
        }
        addView(text(status, 14f, muted = true))
        addView(text(getString(R.string.plus_coming_title), 15f, bold = true).apply { setPadding(0, dp(10), 0, dp(2)) })
        addView(text(getString(R.string.plus_coming_list), 14f))
        addView(text(getString(R.string.plus_coming_note), 13f, muted = true).apply { setPadding(0, dp(6), 0, 0) })
        val offer = Store.plusOffer()
        if (offer != null && !st.owned && st.active == true) {
            addView(Button(this@SettingsActivity).apply {
                text = getString(R.string.plus_buy, offer.price)
                setOnClickListener { Store.buy(this@SettingsActivity, offer.id) }
            })
        }
        val donations = Store.donations()
        if (donations.isNotEmpty()) {
            addView(text(getString(R.string.donate_note), 14f, muted = true).apply { setPadding(0, dp(10), 0, 0) })
            donations.forEach { d ->
                addView(Button(this@SettingsActivity).apply {
                    text = getString(R.string.donate_btn, d.price)
                    setOnClickListener { Store.buy(this@SettingsActivity, d.id) }
                })
            }
        }
    }

    // ---------------------------------------------------------------- piezas
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun text(s: String, size: Float, bold: Boolean = false, muted: Boolean = false) =
        TextView(this).apply {
            text = s; textSize = size
            setTextColor(getColor(if (muted) R.color.muted else R.color.text))
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
        }

    private fun radio(label: String, checked: Boolean) = RadioButton(this).apply {
        id = View.generateViewId(); text = label; isChecked = checked
        setTextColor(getColor(R.color.text))
    }

    private fun card(title: String) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setBackgroundResource(R.drawable.card_bg)
        setPadding(dp(18), dp(16), dp(18), dp(16))
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14) }
        addView(text(title, 17f, bold = true).apply { setPadding(0, 0, 0, dp(6)) })
    }

    /** Interruptor secundario (sangrado, texto más pequeño). */
    private fun subSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) =
        Switch(this).apply {
            text = label
            textSize = 14f
            setTextColor(getColor(R.color.muted))
            isChecked = checked
            setPadding(dp(24), dp(4), 0, dp(4))
            setOnCheckedChangeListener { _, on -> onChange(on) }
        }

    companion object {
        private const val REQ_EXPORT = 51
        private const val REQ_IMPORT = 52
    }
}
