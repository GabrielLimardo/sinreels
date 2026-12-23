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

        list.addView(text(getString(R.string.settings_title), 26f, bold = true).apply { heading(this) })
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
                        addView(removeButton(r.describe(this@SettingsActivity)) {
                            apply(c.copy(schedule = c.schedule.copy(
                                ranges = c.schedule.ranges.filterIndexed { j, _ -> j != i })))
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

        // Apps que apagan SinReels (solo versión full)
        if (BuildConfig.ANTI_TAMPER) list.addView(sensitiveCard(c))

        // Detección: reglas importadas e informe de fallos (gratis)
        list.addView(detectionCard())

        // SinReels Plus y donaciones
        list.addView(plusCard())
        list.addView(plusFeaturesCard(c))
        list.addView(profilesCard(c))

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
            // Plus: copia automática diaria en una carpeta
            addView(text(getString(R.string.autobackup_title), 15f, bold = true).apply { setPadding(0, dp(12), 0, 0) })
            if (!Premium.isUnlocked(this@SettingsActivity)) {
                addView(text(getString(R.string.plus_needed), 14f, muted = true))
            } else {
                val name = AutoBackup.folderName(this@SettingsActivity)
                addView(text(
                    if (name == null) getString(R.string.autobackup_off)
                    else getString(R.string.autobackup_on, name, AutoBackup.lastDay(this@SettingsActivity) ?: "—"),
                    14f, muted = true))
                addView(Button(this@SettingsActivity).apply {
                    text = getString(if (name == null) R.string.autobackup_choose else R.string.autobackup_change)
                    setOnClickListener { startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), REQ_TREE) }
                })
                if (name != null) addView(Button(this@SettingsActivity).apply {
                    text = getString(R.string.autobackup_disable)
                    setOnClickListener { AutoBackup.setFolder(this@SettingsActivity, null); render() }
                })
            }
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
                REQ_RULES -> {
                    val json = contentResolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) }
                    when (DetectionRulesStore.import(this, json)) {
                        DetectionRulesStore.Result.OK -> getString(R.string.detect_imported)
                        DetectionRulesStore.Result.INVALID -> getString(R.string.detect_invalid)
                    }
                }
                REQ_TREE -> {
                    AutoBackup.setFolder(this, uri)
                    if (AutoBackup.runNow(this)) getString(R.string.backup_saved)
                    else getString(R.string.backup_failed, "")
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

    /** Apps (además de Klarna) que piden cerrar la accesibilidad. Añadir afloja: solo en pausa. */
    private fun sensitiveCard(c: Config) = card(getString(R.string.sens_title)).apply {
        val ctx = this@SettingsActivity
        val noSecure = !SensitiveApps.canWriteSecure(ctx)
        val noUsage = !UsageTime.hasPermission(ctx)
        addView(text(getString(R.string.sens_detail), 14f, muted = true))
        val missing = when {
            noSecure && noUsage -> R.string.sens_missing_both
            noSecure -> R.string.sens_missing_secure
            noUsage -> R.string.sens_missing_usage
            else -> 0
        }
        if (missing != 0) addView(text(getString(missing), 14f).apply { setPadding(0, dp(8), 0, 0) })
        addView(text(getString(R.string.sens_klarna), 15f).apply { setPadding(0, dp(10), 0, 0) })
        c.sensitiveApps.sortedBy { SensitiveApps.label(ctx, it).lowercase() }.forEach { pkg ->
            val name = SensitiveApps.label(ctx, pkg)
            addView(LinearLayout(ctx).apply {
                gravity = Gravity.CENTER_VERTICAL
                addView(text(name, 15f).apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f) })
                addView(removeButton(name) { apply(c.copy(sensitiveApps = c.sensitiveApps - pkg)) })
            })
        }
        addView(Button(ctx).apply {
            text = getString(R.string.sens_add)
            isEnabled = missing == 0 && c.sensitiveApps.size < SensitiveRules.MAX_EXTRA
            setOnClickListener { pickSensitiveApps(c) }
        })
        if (c.sensitiveApps.size >= SensitiveRules.MAX_EXTRA) {
            addView(text(getString(R.string.sens_limit, SensitiveRules.MAX_EXTRA), 13f, muted = true))
        }
        addView(text(getString(R.string.sens_note), 13f, muted = true).apply { setPadding(0, dp(6), 0, 0) })
    }

    /** Lista (con icono, orden alfabético, varias a la vez) de las apps instaladas que se pueden añadir. */
    private fun pickSensitiveApps(c: Config) {
        val loading = AlertDialog.Builder(this).setMessage(R.string.sens_loading).setCancelable(true).show()
        Thread {
            val pm = packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val apps = runCatching {
                pm.queryIntentActivities(intent, 0)
                    .map { it.activityInfo.packageName to it }
                    .filter { (pkg, _) -> SensitiveRules.isChoosable(pkg) && pkg !in c.sensitiveApps }
                    .distinctBy { it.first }
                    .map { (pkg, ri) -> Triple(pkg, ri.loadLabel(pm).toString(), ri.loadIcon(pm)) }
                    .sortedBy { it.second.lowercase() }
            }.getOrDefault(emptyList())
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                loading.dismiss()
                if (apps.isEmpty()) {
                    AlertDialog.Builder(this).setMessage(R.string.sens_none)
                        .setPositiveButton(R.string.ok_got_it, null).show()
                    return@runOnUiThread
                }
                showSensitivePicker(c, apps)
            }
        }.start()
    }

    private fun showSensitivePicker(c: Config, apps: List<Triple<String, String, android.graphics.drawable.Drawable>>) {
        val room = SensitiveRules.MAX_EXTRA - c.sensitiveApps.size
        val chosen = linkedSetOf<String>()
        val adapter = object : android.widget.BaseAdapter() {
            override fun getCount() = apps.size
            override fun getItem(i: Int) = apps[i]
            override fun getItemId(i: Int) = i.toLong()
            override fun getView(i: Int, convert: View?, parent: android.view.ViewGroup): View {
                val (pkg, name, icon) = apps[i]
                return LinearLayout(this@SettingsActivity).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(16), dp(8), dp(16), dp(8))
                    addView(android.widget.ImageView(context).apply {
                        setImageDrawable(icon)
                        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                        layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply { rightMargin = dp(14) }
                    })
                    addView(TextView(context).apply {
                        text = name; textSize = 16f
                        layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                    })
                    addView(android.widget.CheckBox(context).apply {
                        isChecked = pkg in chosen
                        isClickable = false; isFocusable = false
                        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                    })
                }
            }
        }
        val lv = android.widget.ListView(this).apply {
            this.adapter = adapter
            setOnItemClickListener { _, _, i, _ ->
                val pkg = apps[i].first
                if (!chosen.remove(pkg)) {
                    if (chosen.size >= room) {
                        android.widget.Toast.makeText(context, getString(R.string.sens_limit, SensitiveRules.MAX_EXTRA),
                            android.widget.Toast.LENGTH_SHORT).show()
                    } else chosen.add(pkg)
                }
                adapter.notifyDataSetChanged()
            }
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.sens_pick_title)
            .setView(lv)
            .setPositiveButton(R.string.sens_pick_ok) { _, _ ->
                if (chosen.isNotEmpty()) apply(c.copy(sensitiveApps = c.sensitiveApps + chosen))
            }
            .setNegativeButton(R.string.phrase_cancel, null)
            .show()
    }

    /** Reglas de detección (solo suman) e informe de fallos. */
    private fun detectionCard() = card(getString(R.string.detect_title)).apply {
        val extra = Detector.extraRules.takeIf { !it.isEmpty } ?: DetectionRulesStore.load(this@SettingsActivity)
        addView(text(
            if (extra.isEmpty) getString(R.string.detect_builtin)
            else getString(R.string.detect_extra, extra.count, extra.version),
            14f, muted = true))
        addView(Button(this@SettingsActivity).apply {
            text = getString(R.string.detect_import)
            setOnClickListener {
                startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), REQ_RULES)
            }
        })
        if (!extra.isEmpty) addView(Button(this@SettingsActivity).apply {
            text = getString(R.string.detect_clear)
            setOnClickListener {
                if (!BlockSettings.canRelax(this@SettingsActivity)) {
                    AlertDialog.Builder(this@SettingsActivity).setTitle(R.string.relax_title)
                        .setMessage(R.string.relax_text).setPositiveButton(R.string.ok_got_it, null).show()
                } else { DetectionRulesStore.clear(this@SettingsActivity); render() }
            }
        })
        addView(text(getString(R.string.report_detail), 13f, muted = true).apply { setPadding(0, dp(10), 0, 0) })
        addView(Button(this@SettingsActivity).apply {
            text = getString(R.string.report_btn)
            setOnClickListener {
                Report.arm(this@SettingsActivity)
                AlertDialog.Builder(this@SettingsActivity).setTitle(R.string.report_btn)
                    .setMessage(R.string.report_howto).setPositiveButton(R.string.ok_got_it, null).show()
            }
        })
    }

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
        addView(Button(this@SettingsActivity).apply {
            text = getString(R.string.terms_link)
            setOnClickListener {
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://gabriellimardo.github.io/sinreels/terms.html")))
                } catch (e: Exception) { }
            }
        })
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

    /** Funciones Plus que se configuran aquí: frase propia y webs propias. */
    private fun plusFeaturesCard(c: Config) = card(getString(R.string.plus_features_title)).apply {
        if (!Premium.isUnlocked(this@SettingsActivity)) {
            addView(text(getString(R.string.plus_needed), 14f, muted = true))
            return@apply
        }
        // Frase propia para las pausas
        addView(text(getString(R.string.custom_phrase_title), 15f, bold = true))
        addView(text(
            if (c.customPhrase.isBlank()) getString(R.string.custom_phrase_none)
            else "\"" + c.customPhrase + "\"",
            14f, muted = true))
        if (c.phraseWords != 0) addView(text(getString(R.string.custom_phrase_only_fixed), 13f, muted = true))
        addView(Button(this@SettingsActivity).apply {
            text = getString(R.string.custom_phrase_edit)
            setOnClickListener { editCustomPhrase(c) }
        })
        if (c.customPhrase.isNotBlank()) addView(Button(this@SettingsActivity).apply {
            text = getString(R.string.custom_phrase_remove)
            setOnClickListener { apply(c.copy(customPhrase = "")) }
        })

        // Webs propias
        addView(text(getString(R.string.sites_title), 15f, bold = true).apply { setPadding(0, dp(12), 0, 0) })
        addView(text(getString(R.string.sites_detail), 13f, muted = true))
        c.customSites.sorted().forEach { site ->
            addView(LinearLayout(this@SettingsActivity).apply {
                gravity = Gravity.CENTER_VERTICAL
                addView(text(site, 15f).apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f) })
                addView(removeButton(site) { apply(c.copy(customSites = c.customSites - site)) })
            })
        }
        if (c.customSites.size < Sites.MAX) addView(Button(this@SettingsActivity).apply {
            text = getString(R.string.sites_add)
            setOnClickListener { addSite(c) }
        })

        // Color del tema (solo estético: no afloja nada)
        addView(text(getString(R.string.theme_title), 15f, bold = true).apply { setPadding(0, dp(12), 0, 0) })
        val names = resources.getStringArray(R.array.theme_names)
        val current = ThemeColor.key(this@SettingsActivity)
        val keys = listOf<String?>(null) + ThemeRules.OPTIONS.map { it.key }
        addView(Button(this@SettingsActivity).apply {
            text = getString(R.string.theme_btn, names[keys.indexOf(current).coerceAtLeast(0)])
            setOnClickListener {
                AlertDialog.Builder(this@SettingsActivity)
                    .setTitle(R.string.theme_title)
                    .setSingleChoiceItems(names, keys.indexOf(current).coerceAtLeast(0)) { d, which ->
                        ThemeColor.set(this@SettingsActivity, keys[which])
                        d.dismiss()
                        render()
                    }
                    .show()
            }
        })
        addView(text(getString(R.string.theme_widget_hint), 13f, muted = true))
    }

    /** Plus: perfiles con horario propio. Solo endurecen; quitarlos cuenta como aflojar. */
    private fun profilesCard(c: Config) = card(getString(R.string.profiles_title)).apply {
        if (!Premium.isUnlocked(this@SettingsActivity)) {
            addView(text(getString(R.string.plus_needed), 14f, muted = true))
            return@apply
        }
        addView(text(getString(R.string.profiles_detail), 13f, muted = true))
        val active = BlockSettings.activeProfiles(this@SettingsActivity)
        c.profiles.forEachIndexed { i, p ->
            addView(LinearLayout(this@SettingsActivity).apply {
                gravity = Gravity.CENTER_VERTICAL
                addView(LinearLayout(this@SettingsActivity).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                    addView(text(p.name + if (p in active) " · " + getString(R.string.profile_now) else "", 15f, bold = true))
                    addView(text(describeProfile(p), 13f, muted = true))
                })
                addView(removeButton(p.name) { apply(c.copy(profiles = c.profiles.filterIndexed { j, _ -> j != i })) })
            })
        }
        if (c.profiles.size < Profile.MAX) addView(Button(this@SettingsActivity).apply {
            text = getString(R.string.profile_add)
            setOnClickListener { addProfile(c) }
        })
    }

    private fun describeProfile(p: Profile): String {
        val parts = mutableListOf(p.range.describe(this))
        if (p.categories.isNotEmpty()) parts += p.categories.joinToString(", ") { it.shortName(this) }
        if (p.noLimit) parts += getString(R.string.profile_opt_total)
        if (p.noPauses) parts += getString(R.string.profile_opt_no_pauses)
        return parts.joinToString(" · ")
    }

    /** Asistente: nombre → días → inicio → fin → qué añadir → opciones. */
    private fun addProfile(c: Config) {
        val input = android.widget.EditText(this).apply { hint = getString(R.string.profile_name_hint) }
        AlertDialog.Builder(this)
            .setTitle(R.string.profile_add)
            .setView(input)
            .setPositiveButton(R.string.phrase_continue) { _, _ ->
                val name = Profile.clean(input.text.toString()).ifEmpty { getString(R.string.profile_default_name) }
                val presets = listOf(
                    TimeRange.WEEKDAYS to getString(R.string.days_weekdays),
                    TimeRange.ALL_DAYS to getString(R.string.days_all),
                    TimeRange.WEEKEND to getString(R.string.days_weekend),
                )
                AlertDialog.Builder(this)
                    .setTitle(R.string.set_which_days)
                    .setItems(presets.map { it.second }.toTypedArray()) { _, which ->
                        pickTime(getString(R.string.set_start_at), 9 * 60) { start ->
                            pickTime(getString(R.string.set_end_at), 18 * 60) { end ->
                                pickProfileOptions(c, name, TimeRange(presets[which].first, start, end))
                            }
                        }
                    }
                    .show()
            }
            .setNegativeButton(R.string.phrase_cancel, null)
            .show()
    }

    private fun pickProfileOptions(c: Config, name: String, range: TimeRange) {
        val cats = Category.entries
        val labels = cats.map { it.label(this) } + listOf(
            getString(R.string.profile_opt_total_long), getString(R.string.profile_opt_no_pauses_long))
        val checked = BooleanArray(labels.size) { i -> i < cats.size && cats[i] in c.categories }
        AlertDialog.Builder(this)
            .setTitle(R.string.profile_what)
            .setMultiChoiceItems(labels.toTypedArray(), checked) { _, i, on -> checked[i] = on }
            .setPositiveButton(R.string.ok_save) { _, _ ->
                val chosen = cats.filterIndexed { i, _ -> checked[i] }.toSet()
                val p = Profile(name, range, chosen, noLimit = checked[cats.size], noPauses = checked[cats.size + 1])
                apply(c.copy(profiles = c.profiles + p))
            }
            .setNegativeButton(R.string.phrase_cancel, null)
            .show()
    }

    private fun editCustomPhrase(c: Config) {
        val input = android.widget.EditText(this).apply {
            setText(c.customPhrase)
            hint = getString(R.string.custom_phrase_hint, Phrase.MIN_CUSTOM)
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.custom_phrase_title)
            .setMessage(getString(R.string.custom_phrase_help, Phrase.MIN_CUSTOM))
            .setView(input)
            .setPositiveButton(R.string.ok_save) { _, _ ->
                val t = input.text.toString().trim()
                if (!Phrase.validCustom(t)) {
                    android.widget.Toast.makeText(this, getString(R.string.custom_phrase_short, Phrase.MIN_CUSTOM),
                        android.widget.Toast.LENGTH_LONG).show()
                } else apply(c.copy(customPhrase = t))
            }
            .setNegativeButton(R.string.phrase_cancel, null)
            .show()
    }

    private fun addSite(c: Config) {
        val input = android.widget.EditText(this).apply { hint = "reddit.com" }
        AlertDialog.Builder(this)
            .setTitle(R.string.sites_add)
            .setView(input)
            .setPositiveButton(R.string.ok_save) { _, _ ->
                val d = Sites.normalize(input.text.toString())
                if (d == null) {
                    android.widget.Toast.makeText(this, R.string.sites_invalid, android.widget.Toast.LENGTH_SHORT).show()
                } else apply(c.copy(customSites = c.customSites + d))
            }
            .setNegativeButton(R.string.phrase_cancel, null)
            .show()
    }

    // ---------------------------------------------------------------- piezas
    private fun heading(v: View) {
        if (android.os.Build.VERSION.SDK_INT >= 28) v.isAccessibilityHeading = true
    }

    /** Botón "Quitar" con contexto para TalkBack ("Quitar reddit.com", no solo "Quitar"). */
    private fun removeButton(what: String, onClick: () -> Unit) = Button(this).apply {
        text = getString(R.string.set_remove)
        contentDescription = getString(R.string.a11y_remove, what)
        setOnClickListener { onClick() }
    }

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
        // Accesibilidad: TalkBack puede saltar de tarjeta en tarjeta por los títulos.
        addView(text(title, 17f, bold = true).apply { setPadding(0, 0, 0, dp(6)); heading(this) })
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
        private const val REQ_TREE = 53
        private const val REQ_RULES = 54
    }
}
