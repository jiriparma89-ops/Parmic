package cz.parma.fit

import android.app.Activity
import android.app.Dialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.LinearLayout.LayoutParams
import android.widget.TextView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.util.Locale

internal data class GymReading(
    val step: GuidedStep,
    val left: String,
    val totalLeft: String,
    val target: IntRange?,
    val pulse: PulseDisplay,
    val next: String?
)

// Render the frozen plan at the same instant as TodayCard. There is no second timer.
internal fun GuidedSession.gymReading(now: Long, sample: LiveSample?, status: String): GymReading? {
    val seconds = elapsed(now)
    val (step, remaining) = plan.current(seconds) ?: return null
    val target = cardioTarget(now)
    fun format(n: Int) = String.format(Locale.ROOT, "%02d:%02d", n / 60, n % 60)
    return GymReading(step, format(remaining), format(plan.totalSeconds - seconds),
        target, displayPulse(sample, now, paused, target, status,plan.ceilingOnly(step)),
        plan.steps.getOrNull(plan.intervalIndex(seconds) + 1)?.title)
}

/** Window owned by TodayCard. All controls delegate to the persisted guided session. */
internal class GymDisplay(
    host: Activity,
    private val dark: Boolean,
    toggle: () -> Unit,
    audio: () -> Unit
) : Dialog(host, android.R.style.Theme_Material_NoActionBar_Fullscreen) {
    private val wide = host.resources.configuration.let { it.screenWidthDp > it.screenHeightDp }
    private fun dp(value: Int) = (value * context.resources.displayMetrics.density).toInt()
    private fun tone(light: String, night: String) = Color.parseColor(if (dark) night else light)
    private val ink = tone("#102631", "#F2FAFF")
    private val muted = tone("#425971", "#BDCFDC")
    private val mint = tone("#006957", "#39DEBA")
    private val surface = tone("#FFFFFF", "#1B2B3B")
    private val base = tone("#EDF3F7", "#0D1925")
    private val warm = tone("#854900", "#FFCA74")
    private fun tile(color: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(16).toFloat()
    }
    private fun stack(horizontal: Boolean = false) = LinearLayout(context).apply {
        orientation = if (horizontal) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
        gravity = Gravity.CENTER
    }
    private fun column(weight: Float = 1f) = LayoutParams(0, -1, weight)
    private fun row(weight: Float = 1f) = LayoutParams(-1, 0, weight)
    private fun <T : TextView> T.sizeRange(min: Int, max: Int): T = apply {
        setAutoSizeTextTypeUniformWithConfiguration(min, max, 2, TypedValue.COMPLEX_UNIT_SP)
        includeFontPadding = false
        gravity = Gravity.CENTER
        maxLines = 1
        fontFeatureSettings = "tnum"
        setTypeface(null, Typeface.BOLD)
    }
    private fun label(max: Int, color: Int = ink) = TextView(context).sizeRange(10,max).apply {
        setTextColor(color)
    }
    private fun control(name: String, click: () -> Unit) = Button(context).sizeRange(10,18).apply {
        text = name
        isAllCaps = false
        background = tile(surface)
        setPadding(dp(6),0,dp(6),0)
        setTextColor(mint)
        setOnClickListener { click() }
    }

    private val title = label(34,mint).apply { maxLines = 2 }
    private val advice = label(20).apply { maxLines = 3 }
    private val time = label(180)
    private val remaining = label(42, muted)
    private val guide = MoveGuide(context)
    private val heart = label(112)
    private val zone = label(44,mint)
    private val signal = label(24,muted).apply { maxLines = 2 }
    private val next = label(22,muted).apply { maxLines = 2 }
    private val pause = control("Pozastavit",toggle).sizeRange(16,34).apply {
        background = tile(mint)
        setTextColor(if (dark) base else Color.WHITE)
    }

    init {
        val root = stack().apply {
            setBackgroundColor(base)
            setPadding(dp(12),dp(6),dp(12),dp(10))
        }
        root.addView(stack(true).apply {
            addView(control("Zpět") { dismiss() },column())
            addView(label(16,mint).apply { text = "PÁS / KOLO" },column(1.3f))
            addView(control("Hlas a vibrace",audio),column(1.5f))
        },LayoutParams(-1,dp(48)))
        val phase = stack().apply {
            background = tile(tone("#DEF6F1","#18383D"))
            setPadding(dp(6),dp(5),dp(6),dp(5))
            addView(title,row(1.2f))
            addView(time,row(3.2f))
            addView(remaining,row())
            addView(advice,row(1.3f))
        }
        val measurements = stack().apply {
            background = tile(surface)
            setPadding(dp(6),dp(5),dp(6),dp(5))
            addView(guide,row(3.5f))
            addView(heart,row(2.4f))
            addView(zone,row(1.2f))
            addView(signal,row())
        }
        root.addView(stack(wide).apply {
            addView(phase,if (wide) column(1.25f) else row())
            addView(measurements,(if (wide) column() else row()).apply {
                if (wide) marginStart = dp(8) else topMargin = dp(8)
            })
        },row().apply { topMargin = dp(8) })
        root.addView(next, LayoutParams(-1,dp(if (wide) 34 else 52)))
        root.addView(pause,LayoutParams(-1,dp(if (wide) 60 else 78)))
        setContentView(root)
        setCanceledOnTouchOutside(false)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) window?.let {
            WindowCompat.getInsetsController(it,it.decorView).apply {
                systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    fun render(session: GuidedSession, now: Long) {
        val reading = session.gymReading(now,AntHeart.pulse.sample(now),AntHeart.status) ?: return dismiss()
        val pulse = reading.pulse
        val color = when (pulse.zone) {
            0 -> tone("#165AB1","#80C5FF")
            1 -> mint
            2 -> tone("#AD2F23","#FF907D")
            else -> ink
        }
        time.keepScreenOn = !session.paused
        fun TextView.update(value: String) { if (text.toString() != value) text = value }
        title.update(reading.step.title)
        advice.update(reading.step.description.substringBefore(" Pokud"))
        val limit=session.plan.ceilingOnly(reading.step)
        time.update(reading.left)
        time.setTextColor(if (reading.step.title.startsWith("Pauza")) warm else ink)
        remaining.update("Do konce  " + reading.totalLeft)
        guide.showMove(reading.step.moveId)
        heart.update(pulse.value?.toString() ?: "—")
        heart.setTextColor(color)
        heart.visibility = if (guide.visibility == View.VISIBLE && pulse.value == null) View.GONE else View.VISIBLE
        zone.visibility = if (reading.target == null) View.GONE else View.VISIBLE
        reading.target?.let { zone.update(if(limit) "Max. ${it.last} / min" else "Cíl  ${it.first}–${it.last} / min") }
        signal.update(if (pulse.value == null) pulse.description.substringBefore("\n")
            else if(limit && pulse.zone==null) "Živý tep • zvolna" else "Živý tep / min  •  " + pulseBand(pulse.value,reading.target))
        signal.setTextColor(if (pulse.value == null) muted else color)
        next.update(reading.next?.let { "Následuje  •  $it" } ?: "Poslední krok")
        pause.update(if (session.paused) "Pokračovat" else "Pozastavit")
    }
}
