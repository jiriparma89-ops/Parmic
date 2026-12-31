package cz.parma.fit

import android.app.AlertDialog
import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.ProgressBar
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.time.LocalDate
import java.util.Locale

internal class TodayCard(
    context: Context,
    private val refresh: () -> Unit,
    skip: () -> Unit
) : LinearLayout(context) {
    private val storage = context.diaryPrefs("guided_session_v1", Context.MODE_PRIVATE)
    private val boot = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
    private var active = storage.getString("running", null)?.let { GuidedSession.decode(it, boot) }
    private var shown: GuidedPlan? = null
    private var shownDay: LocalDate? = null

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    var onStarted: () -> Unit = {}
    val isRunning get() = active != null
    var compact = false
        set(value) {
            field = value
            extra.visibility = if (value && !isRunning) GONE else VISIBLE
            readiness.visibility = if (value || !showReadiness) GONE else VISIBLE
            compactPlan(value)
            tick()
        }
    private var showReason = false
    private fun compactPlan(value: Boolean) {
        title.maxLines = if (value) 2 else Int.MAX_VALUE
        title.ellipsize = if (value) android.text.TextUtils.TruncateAt.END else null
        historyReason.maxLines = if (value) 2 else Int.MAX_VALUE
        historyReason.visibility = if (showReason && (!value || primary.visibility != VISIBLE)) VISIBLE else GONE
    }
    private var showReadiness = false
    private val dark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    private fun tone(day: String, night: String) = Color.parseColor(if (dark) night else day)
    private val ink = tone("#102631", "#F2FAFF")
    private val muted = tone("#3E5A69", "#BDCFDC")
    private val accent = tone("#006957", "#39DEBA")
    private val panel = tone("#DEF6F1", "#1C3941")
    private val track = tone("#CEE2E5", "#30495B")
    private val zones = intArrayOf(tone("#165AB1","#80C5FF"), accent, tone("#AD2F23","#FF907D"))
    private fun shape(fill: Int, radius: Int = 14) = GradientDrawable().apply {
        setColor(fill)
        cornerRadius = dp(radius).toFloat()
    }
    private fun textLine(size: Int, color: Int = ink) = TextView(context).also {
        it.textSize = size.toFloat()
        it.setTextColor(color)
        it.setPadding(0, dp(3), 0, dp(3))
    }
    private fun line(size: Int, color: Int = ink) = textLine(size, color).also { addView(it) }
    private fun action(label: String, run: () -> Unit) = Button(context).also {
        it.text = label
        it.isAllCaps = false
        it.setTextColor(ink)
        it.background = shape(track, 12)
        it.minHeight = dp(48)
        it.setPadding(dp(6),dp(8),dp(6),dp(8))
        it.setOnClickListener { run() }
        addView(it, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { topMargin = dp(6) })
    }

    init {
        orientation = VERTICAL
        setPadding(dp(12),dp(12),dp(12),dp(12))
        background = shape(tone("#FFFFFF", "#1B2B3B"), 18)
    }
    private val heading = line(12, accent).apply {
        text = "Dnešní trénink"
        isAllCaps = true
        letterSpacing = 0.06f
        setTypeface(null, Typeface.BOLD)
    }
    private val title = line(20).apply { setTypeface(null, Typeface.BOLD) }
    private val readiness = line(14, muted)
    private val historyReason = line(14, muted).apply { ellipsize = android.text.TextUtils.TruncateAt.END }
    private val phase = textLine(16, accent).apply {
        gravity = Gravity.CENTER
        setTypeface(null, Typeface.BOLD)
    }
    private val progress = ProgressBar(context,null,android.R.attr.progressBarStyleHorizontal).apply {
        progressTintList = ColorStateList.valueOf(accent)
        progressBackgroundTintList = ColorStateList.valueOf(track)
    }
    private val countdown = textLine(76).apply {
        setTypeface(null, Typeface.BOLD)
        gravity = Gravity.CENTER
        setAutoSizeTextTypeUniformWithConfiguration(24,76,2,android.util.TypedValue.COMPLEX_UNIT_SP)
        maxLines = 1
        includeFontPadding = false
        fontFeatureSettings = "tnum"
    }
    private val remainingLine = textLine(14,muted).apply { gravity = Gravity.CENTER }
    private val timer = LinearLayout(context).apply {
        background = shape(panel)
        orientation = VERTICAL
        setPadding(dp(8),dp(6),dp(8),dp(8))
        addView(progress, LayoutParams(LayoutParams.MATCH_PARENT,dp(9)))
        addView(phase)
        addView(countdown, LayoutParams(LayoutParams.MATCH_PARENT,dp(86)))
        addView(remainingLine)
    }.also { addView(it) }
    private val primary = action("Začít trénink") { startOrToggle() }.apply {
        background = shape(accent,12)
        setTextColor(if (dark) Color.rgb(9,34,41) else Color.WHITE)
        textSize = 19f
        minHeight = dp(58)
        setTypeface(null, Typeface.BOLD)
    }
    var explain:()->Unit = {}
    private val whyButton = action("Proč tento plán?") { explain() }
    private val gymButton = action("PÁS / KOLO") { openGym() }.apply {
        visibility = GONE
        setTextColor(accent)
    }
    private var gym: GymDisplay? = null
    val gymVisible get() = gym?.isShowing == true
    fun openGym() {
        val host = context as? android.app.Activity ?: return
        val session = active ?: return
        val now = SystemClock.elapsedRealtime()
        if (gymVisible || host.isFinishing || host.isDestroyed || session.plan.current(session.elapsed(now)) == null) return
        val panel = GymDisplay(host,dark,::startOrToggle) { settings.performClick() }
        gym = panel
        panel.setOnDismissListener { if (gym === panel) gym = null }
        panel.show()
        panel.render(session, now)
    }

    fun closeGym() {
        gym?.dismiss()
        gym = null
    }

    private val bpm = textLine(52).apply {
        setTypeface(null, Typeface.BOLD)
        setAutoSizeTextTypeUniformWithConfiguration(18,52,2,android.util.TypedValue.COMPLEX_UNIT_SP)
        maxLines = 1
        gravity = Gravity.CENTER
    }
    private val live = textLine(15)
    private val bands = List(3) { index ->
        View(context).apply { background = shape(zones[index], 4) }
    }
    private val strip = LinearLayout(context).apply {
        bands.forEach { addView(it, LayoutParams(0,dp(7),1f).apply { marginEnd = dp(3) }) }
    }
    private val heart = LinearLayout(context).apply {
        orientation = VERTICAL
        setPadding(0,dp(9),0,dp(4))
        addView(textLine(12,muted).apply { text = "TEPOVÁ FREKVENCE   /   TEPŮ ZA MINUTU" })
        addView(LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(bpm, LayoutParams(0,dp(70),2f))
            addView(live, LayoutParams(0,LayoutParams.WRAP_CONTENT,3f))
        })
        addView(strip)
    }.also { addView(it) }
    private val muscleView=Athlete(context,dark).apply { visibility=GONE }
    private var shownExercise:String?=null
    private val guide = MoveGuide(context)
    private val clock = textLine(16)
    private val movement = LinearLayout(context).apply {
        gravity = Gravity.CENTER_VERTICAL
        setPadding(0,dp(6),0,dp(6))
        addView(muscleView, LayoutParams(dp(44),dp(94)))
        addView(guide, LayoutParams(dp(86),dp(94)).apply { marginEnd = dp(8) })
        addView(clock, LayoutParams(0,LayoutParams.WRAP_CONTENT,1f))
    }.also { addView(it) }
    private val upcoming = line(15, accent)
    private val connect = action("Připojit ANT+") {
        AntHeart.offer(context as android.app.Activity) {
            active?.let { !it.paused && it.elapsed(SystemClock.elapsedRealtime()) < it.plan.totalSeconds } == true
        }
    }
    private val stop = action("Ukončit") { finish() }
    private val skipMove = action("Přeskočit cvik") {
        active?.let { saveActive(it.skipMove(SystemClock.elapsedRealtime())) }
    }
    private val replace = action("Nahradit cvik") { replaceExercise() }
    private val status = line(13, muted)
    private val settings = action("Hlas, intervaly a polohy") {
        context.coachSettings(storage,active != null,refresh)
    }
    private val library = action("Knihovna cviků") { context.moveLibrary(storage,changed=refresh) }
    private val moveRating = action("Ohodnotit jednotlivé cviky") {
        context.moveLibrary(storage,trainedMoves(),refresh)
    }
    private fun trainedMoves() = decision("moves.$shownDay").orEmpty().split(",").filter { it.isNotBlank() }.toSet()
    private val discard = action("Ukončit bez potvrzení") { finish(discarded = true) }
    private val rateButton = action("Jaký byl trénink?") { shownDay?.let { rate(it) } }
    private val details = line(16)
    private val note = line(14, muted)
    private var review: CoachResult? = null
    private val pairButton = action("Ověřit aktivitu") { reviewActivity() }

    fun weekToday(): GuidedPlan? = when {
        active != null -> active?.plan
        storage.contains("running") || shownDay != LocalDate.now() -> null
        storage.getString("done", null) == shownDay.toString() ->
            GuidedPlan("Dokončeno • odpočinek", emptyList(), "")
        else -> shown
    }

    fun decision(key: String) = storage.getString(key, null)

    private fun reviewActivity() {
        val result = review ?: return
        val day = shownDay
        val options = result.options
        val labels = options.map { it.label } + "Nezapočítat žádnou"
        AlertDialog.Builder(context).setTitle("Která aktivita nahradila trénink?")
            .setItems(labels.toTypedArray()) { _, index ->
                val latest = review
                if (day != LocalDate.now() || active != null || latest?.decisionKey != result.decisionKey ||
                    latest.options != options) {
                    Toast.makeText(context, "Údaje se změnily. Zkontroluj je znovu.", Toast.LENGTH_SHORT).show()
                    return@setItems
                }
                val choice = options.getOrNull(index)?.key ?: options.declineKey()
                storage.edit().putString(result.decisionKey, choice).apply()
                refresh()
            }.setNegativeButton("Zrušit", null).show()
    }

    private val restButton = action("Dnes odpočívat") { skip() }

    private val extra = LinearLayout(context).apply { orientation = VERTICAL }
    init {
        listOf(skipMove, replace, connect, settings, status, stop, discard, pairButton, rateButton,
            moveRating, library, details, note, restButton).forEach {
            removeView(it)
            extra.addView(it)
        }
        addView(extra)
    }

    fun show(day: LocalDate, result: CoachResult, skipped: Boolean, loading: Boolean = false) {
        val seen = storage.getString("observedDay", null) == day.toString()
        if (!seen && result.importText.isNotEmpty() && active == null)
            storage.edit().putString("observedDay", day.toString()).apply()
        val plan = if (seen && result.importText.isEmpty() && result.plan.steps.isNotEmpty())
            GuidedPlan("Ověř dnešní zátěž", emptyList(),
                "Dříve načtená aktivita teď chybí. Obnov Health Connect, aby se trénink neopakoval.")
        else result.plan
        shown = plan
        shownDay = day
        val session = active
        extra.visibility = if (compact && session == null) GONE else VISIBLE
        val unreadable = session == null && storage.contains("running")
        val done = storage.getString("done", null) == day.toString()
        val idle = session == null && !unreadable && !done
        review = result.takeIf { session == null && !unreadable && it.options.isNotEmpty() }
        pairButton.visibility = if (review != null) VISIBLE else GONE
        pairButton.text = if (result.credit > 0) "Upravit započtení" else "Ověřit aktivitu"
        val visiblePlan = session?.plan ?: plan
        title.text = when {
            session != null -> "Rozjetý trénink • " + visiblePlan.title.substringAfter(" • ")
            unreadable -> "Rozjetý trénink nelze načíst. Data zůstala zachována."
            done -> "Dnešní trénink je dokončený. Odpočívej."
            else -> plan.title
        }
        readiness.text = result.readiness
        showReadiness = idle && plan === result.plan && readiness.text.isNotBlank()
        readiness.visibility = if (!compact && showReadiness) VISIBLE else GONE
        historyReason.text = result.explanation ?: result.historyReason
        if (idle && plan.steps.isEmpty()) historyReason.text = plan.note.ifBlank { historyReason.text.toString() }
        showReason = idle && historyReason.text.isNotBlank()
        details.text = if (idle || session != null) visiblePlan.instructions else ""
        details.visibility = if (details.text.isEmpty()) GONE else VISIBLE
        note.text = when {
            idle && plan.steps.isEmpty() -> ""
            idle || session != null -> visiblePlan.note
            done -> result.importText
            else -> ""
        }
        movement.visibility = if (session == null) GONE else VISIBLE
        primary.visibility = if (idle && plan.steps.isNotEmpty()) VISIBLE else GONE
        compactPlan(compact)
        primary.isEnabled = !idle || !loading
        primary.text = if (idle && loading) "Ověřuji dnešní zátěž…" else "Začít trénink"
        stop.visibility = movement.visibility
        val canRate = done && session == null && !unreadable && storage.contains("completed.$day")
        rateButton.visibility = if (canRate) VISIBLE else GONE
        moveRating.visibility = if (done && session == null && trainedMoves().isNotEmpty()) VISIBLE else GONE
        library.visibility = if (session == null) VISIBLE else GONE
        settings.text = "Hlas, intervaly a polohy"
        val savedEffort = storage.getString("effort.$day", null)
        rateButton.text = Effort.entries.find { it.name == savedEffort }?.let {
            "Hodnocení • ${it.label} (upravit)"
        } ?: "Jaký byl trénink?"
        restButton.visibility = if (idle && (skipped || plan.steps.isNotEmpty())) VISIBLE else GONE
        restButton.text = if (skipped) "Obnovit dnešní doporučení" else "Dnes odpočívat"
        tick()
    }

    private fun startOrToggle() {
        val now = SystemClock.elapsedRealtime()
        val session = active
        if (session != null) {
            if (session.elapsed(now) >= session.plan.totalSeconds) return tick()
            active = session.toggle(now)
        } else {
            val today = LocalDate.now()
            if (today != shownDay) return refresh()
            refresh() // Recompute the available window before freezing the steps.
            if (!primary.isEnabled || primary.visibility != VISIBLE) return
            val plan = shown?.takeIf { it.steps.isNotEmpty() } ?: return
            active = GuidedSession.start(plan, today, now, boot, System.currentTimeMillis())
        }
        saveActive(requireNotNull(active))
        if (session == null) onStarted()
    }

    fun resumeTimer() {
        if (active != null) TrainingService.sync(context)
        tick()
    }

    private fun replaceExercise() {
        val session = active ?: return
        val now = SystemClock.elapsedRealtime()
        val id = session.plan.current(session.elapsed(now))?.first?.moveId ?: return
        val current = moves.find { it.id == id } ?: return
        val choices = allowedMoves(::decision).filter { it.id != id && it.position == current.position }
        if (choices.isEmpty()) {
            Toast.makeText(context,"Bez další vhodné náhrady. Cvik můžeš přeskočit.",Toast.LENGTH_LONG).show()
            return
        }
        val paused = if (session.paused) session else session.toggle(now)
        saveActive(paused)
        AlertDialog.Builder(context).setTitle("Nahradit i ve zbývajících kolech")
            .setItems(choices.map { it.name + " • " + it.muscle }.toTypedArray()) { _, index ->
                if (active === paused) saveActive(paused.replaceMove(now,choices[index]))
            }.setNegativeButton("Zpět",null).show()
    }

    private fun saveActive(session: GuidedSession) {
        active = session
        if (session.paused) AntHeart.close()
        storage.edit().putString("running",session.encode()).apply()
        TrainingService.sync(context)
        refresh()
    }

    private fun rate(day: LocalDate) {
        val completed = storage.getString("completed.$day", null) ?: return
        AlertDialog.Builder(context)
            .setTitle("Jaký byl trénink? Zohledním to příště.")
            .setItems(Effort.entries.map { it.label }.toTypedArray()) { _, index ->
                if (active == null && storage.getString("completed.$day", null) == completed) {
                    storage.edit().putString("effort.$day", Effort.entries[index].name).apply()
                    refresh()
                }
            }.setNegativeButton("Zavřít", null).show()
    }

    private fun finish(discarded: Boolean = false) {
        val session = active ?: return
        val complete = session.elapsed(SystemClock.elapsedRealtime()) >= session.plan.totalSeconds
        fun close() {
            if (active !== session) return
            storage.edit().apply {
                remove("running")
                if (complete && !discarded) {
                    putString("done", session.day.toString())
                    session.startedAt?.let { id ->
                        if (!storage.contains("session.$id")) {
                            putString("session.$id",session.encode())
                            putLong("ended.$id",System.currentTimeMillis())
                        }
                    }
                    val performed = session.plan.steps.filterIndexed { i,_ -> i !in session.skippedIndices }
                        .mapNotNull { it.moveId }.distinct()
                    putString("moves.${session.day}",performed.joinToString(","))
                    if (performed.isNotEmpty()) session.plan.focus?.let { putString("focus.${session.day}",it.toString()) }
                    if (session.skippedIndices.isEmpty()) session.plan.mode?.let { mode ->
                        putString("activeRecovery.${session.day}",session.plan.activeRecovery.toString())
                        putString("mix.${session.day}", session.plan.mix?.encode())
                        putString("cardioStyle.${session.day}",session.plan.lastStyle())
                        putString("completed.${session.day}", "${mode.name}:${session.plan.totalSeconds / 60}")
                    }
                }
            }.apply()
            active = null
            AntHeart.close()
            TrainingService.sync(context)
            refresh()
            if (complete && !discarded && session.plan.mode != null && session.skippedIndices.isEmpty()) rate(session.day)
        }
        if (complete) close()
        else AlertDialog.Builder(context).setTitle("Ukončit trénink předčasně?")
            .setMessage("Časovač se ukončí bez označení tréninku za dokončený.")
            .setNegativeButton("Zpět", null).setPositiveButton("Ukončit") { _, _ -> close() }.show()
    }

    private val update = Runnable { tick() }
    private fun tick() {
        removeCallbacks(update)
        val session = active
        val now = SystemClock.elapsedRealtime()
        val elapsed = session?.elapsed(now) ?: 0
        val current = session?.plan?.current(elapsed)
        keepScreenOn = current != null && !session.paused
        discard.visibility = if (session != null && current == null) VISIBLE else GONE
        val move=current?.first?.moveId
        guide.showMove(move)
        if(move!=shownExercise){
            shownExercise=move
            val exercise=moves.firstOrNull { it.id==move }
            muscleView.active=exercise?.let { muscleMap(it.id) }.orEmpty()
            muscleView.contentDescription=exercise?.muscle
            muscleView.visibility=if(muscleView.active.isEmpty()) GONE else VISIBLE
        }
        timer.visibility = if (current != null) VISIBLE else GONE
        heart.visibility = timer.visibility
        gymButton.visibility = timer.visibility
        whyButton.visibility = if(session==null) VISIBLE else GONE
        if (current == null) closeGym() else gym?.render(session, now)
        title.visibility = if (current != null) GONE else VISIBLE
        heading.text = if (current == null) "Dnešní trénink" else
            (if (session.paused) "Pozastaveno • " else "Rozjetý trénink • ") + session.plan.title.substringAfter(" • ")
        connect.visibility = if (current != null && !session.paused) VISIBLE else GONE
        connect.text = if (AntHeart.connectedOrRetrying) "Odpojit ANT+" else "Připojit ANT+"
        if (current != null) {
            val pulse = displayPulse(AntHeart.pulse.sample(now),now,session.paused,session.cardioTarget(now),AntHeart.status,session.plan.ceilingOnly(current.first))
            bpm.text = pulse.value?.toString() ?: "—"
            val color = pulse.zone?.let { zones[it] } ?: if (pulse.value == null) muted else accent
            bpm.setTextColor(color)
            live.setTextColor(color)
            live.text = pulse.description
            strip.visibility = if (pulse.zone == null) GONE else VISIBLE
            bands.forEachIndexed { index, view -> view.alpha = if (index == pulse.zone) 1f else 0.25f }
        }
        val work = current?.first?.moveId != null
        skipMove.visibility = if (work) VISIBLE else GONE
        replace.visibility = skipMove.visibility
        upcoming.visibility = timer.visibility
        status.text = if (session != null) decision("voiceStatus") else null
        status.visibility = if (status.text.isNullOrBlank()) GONE else VISIBLE
        if (session == null) return
        val running = !session.paused
        primary.visibility = if (current == null) GONE else VISIBLE
        settings.text = if (storage.getBoolean("voice",true)) "Hlas povolen • nastavení" else "Hlas vypnut • nastavení"
        primary.text = if (running) "Pozastavit" else "Pokračovat"
        stop.text = if (current == null) "Potvrdit dokončení" else "Ukončit"
        if (current == null) {
            clock.text = if (session.skippedIndices.isNotEmpty())
                "Čas vypršel. S přeskočenými cviky se sestava nezapočte pro zvýšení zátěže."
            else "Čas vypršel. Potvrď dokončení, pokud jsi trénink odcvičil."
            return
        }
        val (step, left) = current
        val time = String.format(Locale.ROOT, "%02d:%02d", left / 60, left % 60)
        val totalLeft = session.plan.totalSeconds - elapsed
        val remaining = String.format(Locale.ROOT, "%02d:%02d",totalLeft / 60,totalLeft % 60)
        countdown.text = time
        countdown.setTextColor(if (step.title.startsWith("Pauza")) tone("#855400","#FFCD74") else ink)
        phase.text = step.title
        progress.max = session.plan.totalSeconds
        progress.progress = elapsed
        clock.text = step.description + step.cardio?.let { "\n"+it.reason }.orEmpty()
        val index = session.plan.intervalIndex(elapsed)
        remainingLine.text = "Do konce $remaining • krok ${index+1}/${session.plan.steps.size}"
        val next = session.plan.steps.getOrNull(index + 1)
        val nextWork = session.plan.steps.drop(index + 1).firstOrNull { it.moveId != null }
        upcoming.text = (next?.let { "Následuje • ${it.title}" } ?: "Poslední krok") +
            (if (nextWork != null && next != nextWork) "\nDalší cvik • ${nextWork.title}" else "")
        if (running && isAttachedToWindow) postDelayed(update, 500)
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); tick() }
    override fun onDetachedFromWindow() { removeCallbacks(update); super.onDetachedFromWindow() }
}
