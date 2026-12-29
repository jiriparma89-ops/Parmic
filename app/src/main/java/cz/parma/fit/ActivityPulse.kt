package cz.parma.fit

import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View
import java.time.Duration
import java.util.Locale
import kotlin.math.roundToInt

private const val maxGapMs = 60_000L

private fun IntRange?.validBand() = this?.takeIf { validWorkoutHr(it.first.toString(), it.last.toString()) }
private fun pulseClock(ms: Long): String {
    if (ms in 1..999) return "<1 s"
    return String.format(Locale.ROOT,"%d:%02d", ms / 60_000, ms / 1000 % 60)
}

// Callers select same-source, unambiguous records first. Each endpoint represents
// only its nearer half of a short interval. Do not extrapolate at either end.
internal fun pulseDetail(session: WorkoutSession, samples: List<WorkoutPulse>, target: IntRange?): String {
    val rows = session.uniquePulse(emptyList(),samples)
    if (rows.isEmpty()) return "Tep • bez dostupného měření. Čas v zónách nelze určit."
    val band = target.validBand()
    val times = LongArray(3)
    fun zone(row: WorkoutPulse) = when {
        band == null -> 1
        row.bpm < band.first -> 0
        row.bpm > band.last -> 2
        else -> 1
    }
    for (i in 1 until rows.size) {
        val span = Duration.between(rows[i-1].time,rows[i].time).toMillis()
        if (span !in 1..maxGapMs) continue
        times[zone(rows[i-1])] += span / 2
        times[zone(rows[i])] += span - span / 2
    }
    val total = times.sum()
    val duration = Duration.between(session.start,session.end).toMillis()
    return buildString {
        appendLine("Záznam tepu • ${rows.size} vzorků")
        appendLine("Průměr vzorků ${rows.map { it.bpm }.average().roundToInt()} • maximum ${rows.maxOf { it.bpm }} tep/min")
        if (total == 0L) {
            append("Chybí dvojice měření do 60 s. Čas v zónách nelze určit.")
        } else {
            appendLine("Pokrytí • ${pulseClock(total)} z ${pulseClock(duration)} (min:s). Mezery nad 60 s vynechávám.")
            if (band == null) append("Osobní rozmezí pro tuto aktivitu není k dispozici.")
            else {
                appendLine("Odhad podle osobního rozmezí ${band.first}–${band.last} tep/min")
                append("Pod ${pulseClock(times[0])} • v pásmu ${pulseClock(times[1])} • nad ${pulseClock(times[2])}")
            }
        }
    }
}

internal class ActivityPulseChart(context: Context, private val session: WorkoutSession,
    samples: List<WorkoutPulse>, target: IntRange?) : View(context) {
    private val rows = session.uniquePulse(emptyList(),samples)
    private val band = target.validBand()
    private val dp = resources.displayMetrics.density
    private val dark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    private val ink = if (dark) Color.rgb(204,222,235) else Color.rgb(35,51,70)
    private val line = if (dark) Color.rgb(58,228,196) else Color.rgb(0,105,95)
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 12f * dp * resources.configuration.fontScale
        strokeCap = Paint.Cap.ROUND
    }
    init {
        minimumHeight = (174 * dp + pen.textSize * 2).roundToInt()
        contentDescription = pulseDetail(session, rows, band)
        if (rows.isEmpty()) visibility = GONE
    }

    override fun onDraw(canvas: Canvas) {
        if (rows.isEmpty()) return
        val duration = Duration.between(session.start,session.end).toMillis()
        val left = pen.measureText("300") + 10 * dp
        val right = width - 5 * dp
        val top = pen.textSize
        val bottom = height - 2 * pen.textSize
        if (duration <= 0 || bottom <= top || right <= left) return
        val low = minOf(rows.minOf { it.bpm }.toInt(),band?.first ?: 300) / 10 * 10
        val high = (maxOf(rows.maxOf { it.bpm }.toInt(),band?.last ?: 0) / 10 + 1) * 10
        fun y(value: Int) = bottom - (bottom-top)*(value-low)/(high-low)
        band?.let {
            pen.color = Color.argb(42,35,177,154)
            canvas.drawRect(left,y(it.last),right,y(it.first),pen)
        }
        pen.textAlign = Paint.Align.LEFT
        for (tick in listOf(low,(low+high)/2,high)) {
            pen.color = ink
            canvas.drawText(tick.toString(),0f,y(tick)+pen.textSize/3,pen)
            pen.alpha = 55
            pen.strokeWidth = dp
            canvas.drawLine(left,y(tick),right,y(tick),pen)
        }
        pen.color = ink
        canvas.drawText("0:00",left,bottom+1.4f*pen.textSize,pen)
        pen.textAlign = Paint.Align.RIGHT
        canvas.drawText(pulseClock(duration),right,bottom+1.4f*pen.textSize,pen)
        pen.color = line
        var px = left
        var py = bottom
        var previous = 0L
        rows.forEachIndexed { index,row ->
            val elapsed = Duration.between(session.start,row.time).toMillis()
            val x = left + (right-left)*elapsed/duration
            val v = y(row.bpm.toInt())
            if (index>0 && elapsed-previous <= maxGapMs) {
                pen.strokeWidth = 2*dp
                canvas.drawLine(px,py,x,v,pen)
            }
            pen.strokeWidth = 3*dp
            canvas.drawPoint(x,v,pen)
            px=x
            py=v
            previous=elapsed
        }
    }
}
