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
    private val clock = line(18, cyan)
    private val primary = action("Začít") { startOrToggle() }.apply {
        backgroundTintList = ColorStateList.valueOf(Color.rgb(12,110,147))
    }
    private val stop = action("Ukončit") { finish() }
    private val discard = action("Ukončit bez potvrzení") { finish(discarded = true) }
    private val details = line(16)
    private val note = line(14, Color.rgb(199,212,222))
    private val editButton = action("Upravit") { edit() }
    private val restButton = action("Dnes odpočívat") { skip() }

    fun show(day: LocalDate, plan: GuidedPlan, skipped: Boolean) {
        shown = plan
        shownDay = day
        val session = active
        val unreadable = session == null && storage.contains("running")
        val done = storage.getString("done", null) == day.toString()
        val idle = session == null && !unreadable && !done
        val visiblePlan = session?.plan ?: plan
        title.text = when {
            session != null -> "Rozjetý trénink • " + visiblePlan.title.substringAfter(" • ")
            unreadable -> "Rozjetý trénink nelze načíst. Data zůstala zachována."
            done -> "Dnešní trénink je dokončený. Odpočívej."
            else -> plan.title
        }
        details.text = if (idle || session != null) visiblePlan.instructions else ""
        details.visibility = if (details.text.isEmpty()) GONE else VISIBLE
        note.text = if (idle || session != null) visiblePlan.note else ""
        clock.visibility = if (session == null) GONE else VISIBLE
        primary.visibility = if (idle && plan.steps.isNotEmpty()) VISIBLE else GONE
        primary.text = "Začít"
        stop.visibility = clock.visibility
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
            val plan = shown?.takeIf { it.steps.isNotEmpty() } ?: return
            active = GuidedSession.start(plan, today, now, boot)
        }
        storage.edit().putString("running", active!!.encode()).apply()
        refresh()
    }

    private fun finish(discarded: Boolean = false) {
        val session = active ?: return
        val complete = session.elapsed(SystemClock.elapsedRealtime()) >= session.plan.totalSeconds
        fun close() {
            if (active !== session) return
            storage.edit().apply {
                remove("running")
                if (complete && !discarded) putString("done", session.day.toString())
            }.apply()
            active = null
            refresh()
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
        val elapsed = session?.elapsed(SystemClock.elapsedRealtime()) ?: 0
        val current = session?.plan?.current(elapsed)
        keepScreenOn = current != null && !session.paused
        discard.visibility = if (session != null && current == null) VISIBLE else GONE
        if (session == null) return
        val running = !session.paused
        primary.visibility = if (current == null) GONE else VISIBLE
        primary.text = if (running) "Pozastavit" else "Pokračovat"
        stop.text = if (current == null) "Potvrdit dokončení" else "Ukončit"
        if (current == null) {
            clock.text = "Čas vypršel. Potvrď dokončení, pokud jsi trénink odcvičil."
            return
        }
        val (step, left) = current
        val time = String.format(Locale.ROOT, "%02d:%02d", left / 60, left % 60)
        val state = if (running) "" else "Pozastaveno • "
        clock.text = "$state${step.title} • $time\n${step.description}"
        if (running && isAttachedToWindow) postDelayed(update, 500)
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); tick() }
    override fun onDetachedFromWindow() { removeCallbacks(update); super.onDetachedFromWindow() }
}
