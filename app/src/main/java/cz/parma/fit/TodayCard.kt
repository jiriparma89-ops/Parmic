package cz.parma.fit

import android.app.AlertDialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.SystemClock
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.time.LocalDate
import java.util.Locale

internal class TodayCard(
    context: Context,
    private val refresh: () -> Unit,
    edit: () -> Unit,
    skip: () -> Unit
) : LinearLayout(context) {
    private val storage = context.getSharedPreferences("guided_session_v1", Context.MODE_PRIVATE)
    private val boot = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
    private var active = storage.getString("running", null)?.let { GuidedSession.decode(it, boot) }
    private var shown: GuidedPlan? = null
    private var shownDay: LocalDate? = null

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private val cyan = Color.rgb(99, 221, 240)
    private fun line(size: Int, color: Int = Color.WHITE) = TextView(context).also {
        it.textSize = size.toFloat()
        it.setTextColor(color)
        it.setPadding(0, dp(4), 0, dp(5))
        addView(it)
    }
    private fun action(label: String, run: () -> Unit) = Button(context).also {
        it.text = label
        it.isAllCaps = false
        it.setTextColor(Color.WHITE)
        it.backgroundTintList = ColorStateList.valueOf(Color.rgb(42, 63, 83))
        it.setOnClickListener { run() }
        addView(it, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
    }
    init {
        orientation = VERTICAL
        setPadding(dp(14),dp(12),dp(14),dp(12))
        background = GradientDrawable().apply {
            setColor(Color.rgb(24,36,51))
            cornerRadius = dp(18).toFloat()
        }
        line(15, cyan).text = "Dnešní trénink"
    }
    private val title = line(20).apply { setTypeface(null, Typeface.BOLD) }
    private val readiness = line(14, cyan)
    private val historyReason = line(16, cyan)
    private val countdown = line(52, cyan).apply {
        typeface = Typeface.MONOSPACE
        gravity = android.view.Gravity.CENTER
    }
    private val guide = MoveGuide(context)
    init {
        removeView(countdown)
        countdown.setAutoSizeTextTypeUniformWithConfiguration(22,52,2,android.util.TypedValue.COMPLEX_UNIT_SP)
        countdown.maxLines = 1
        val row = LinearLayout(context).apply {
            gravity = android.view.Gravity.CENTER_VERTICAL
            addView(countdown, LayoutParams(0,dp(82),1f))
            addView(guide, LayoutParams(dp(124),dp(116)))
        }
        addView(row,LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.WRAP_CONTENT))
    }
    private val live = line(16,cyan)
    private val clock = line(18)
    private val upcoming = line(15, cyan)
    private val primary = action("Začít trénink") { startOrToggle() }.apply {
        backgroundTintList = ColorStateList.valueOf(Color.rgb(12,110,147))
    }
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
    private val status = line(13, Color.LTGRAY)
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
    private val note = line(14, Color.rgb(199,212,222))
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

    private val editButton = action("Upravit") { edit() }
    private val restButton = action("Dnes odpočívat") { skip() }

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
        readiness.visibility = if (idle && plan === result.plan && readiness.text.isNotBlank()) VISIBLE else GONE
        historyReason.text = result.explanation ?: result.historyReason
        historyReason.visibility = if (idle && plan === result.plan && historyReason.text.isNotBlank()) VISIBLE else GONE
        details.text = if (idle || session != null) visiblePlan.instructions else ""
        details.visibility = if (details.text.isEmpty()) GONE else VISIBLE
        note.text = when {
            idle || session != null -> visiblePlan.note
            done -> result.importText
            else -> ""
        }
        clock.visibility = if (session == null) GONE else VISIBLE
        primary.visibility = if (idle && plan.steps.isNotEmpty()) VISIBLE else GONE
        primary.isEnabled = !idle || !loading
        primary.text = if (idle && loading) "Ověřuji dnešní zátěž…" else "Začít trénink"
        stop.visibility = clock.visibility
        val canRate = done && session == null && !unreadable && storage.contains("completed.$day")
        rateButton.visibility = if (canRate) VISIBLE else GONE
        moveRating.visibility = if (done && session == null && trainedMoves().isNotEmpty()) VISIBLE else GONE
        library.visibility = if (session == null) VISIBLE else GONE
        val savedEffort = storage.getString("effort.$day", null)
        rateButton.text = Effort.entries.find { it.name == savedEffort }?.let {
            "Hodnocení • ${it.label} (upravit)"
        } ?: "Jaký byl trénink?"
        editButton.visibility = if (idle) VISIBLE else GONE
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
                        putString("mix.${session.day}", session.plan.mix?.encode())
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
        guide.showMove(current?.first?.moveId)
        live.visibility = if (current != null) VISIBLE else GONE
        connect.visibility = if (current != null && !session.paused) VISIBLE else GONE
        connect.text = if (AntHeart.connectedOrRetrying) "Odpojit ANT+" else "Připojit ANT+"
        if (current != null) {
            val target = session.cardioTarget(now)
            val band = target?.let { " • cíl ${it.first}–${it.last}" }.orEmpty()
            val sample = AntHeart.pulse.sample(now)
            live.setTextColor(when {
                session.paused || sample == null || !sample.continuous(now) || target == null -> cyan
                sample.bpm > target.last -> Color.rgb(255,144,122)
                sample.bpm < target.first -> Color.rgb(130,192,255)
                else -> Color.rgb(101,235,167)
            })
            live.text = when {
                session.paused -> "Pauza • tep se nesleduje"
                sample == null -> AntHeart.status + band
                !sample.continuous(now) -> "ANT+ • ${sample.quality(now)}$band"
                else -> "ANT+ • ${sample.bpm} tep/min$band • ${pulseBand(sample.bpm,target)}\n${sample.quality(now)}"
            }
        }
        val work = current?.first?.moveId != null
        skipMove.visibility = if (work) VISIBLE else GONE
        replace.visibility = skipMove.visibility
        countdown.visibility = if (current != null) VISIBLE else GONE
        upcoming.visibility = countdown.visibility
        status.text = if (session != null) decision("voiceStatus") else null
        status.visibility = if (status.text.isNullOrBlank()) GONE else VISIBLE
        if (session == null) return
        val running = !session.paused
        primary.visibility = if (current == null) GONE else VISIBLE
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
        val state = if (running) "" else "Pozastaveno • "
        val totalLeft = session.plan.totalSeconds - elapsed
        val remaining = String.format(Locale.ROOT, "%02d:%02d",totalLeft / 60,totalLeft % 60)
        countdown.text = time
        countdown.setTextColor(if (step.title.startsWith("Pauza")) Color.rgb(255,205,116) else cyan)
        clock.text = "$state${step.title}\n${step.description}"
        val index = session.plan.intervalIndex(elapsed)
        val next = session.plan.steps.getOrNull(index + 1)
        val nextWork = session.plan.steps.drop(index + 1).firstOrNull { it.moveId != null }
        upcoming.text = "Do konce $remaining • krok ${index+1}/${session.plan.steps.size}" +
            (next?.let { "\nPotom • ${it.title}" } ?: "") +
            (if (nextWork != null && next != nextWork) "\nDalší cvik • ${nextWork.title}" else "")
        if (running && isAttachedToWindow) postDelayed(update, 500)
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); tick() }
    override fun onDetachedFromWindow() { removeCallbacks(update); super.onDetachedFromWindow() }
}
