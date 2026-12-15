package cz.parma.fit

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor

// Fixed calendar positions preserve visible gaps on days without a measurement.
internal class WeightChart(context: Context, history: Map<LocalDate, Double>, today: LocalDate) : View(context) {
    private val first = today.minusDays(27)
    private val points = (0..27).mapNotNull { i -> history[first.plusDays(i.toLong())]?.let { i to it } }
    private val density = resources.displayMetrics.density
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 12f * density }
    private val date = DateTimeFormatter.ofPattern("d. M.")
    private val end = today.format(date)

    init {
        if (points.isEmpty()) visibility = GONE
        else contentDescription = "Hmotnost za 28 dní. Počet měření: ${points.size}. Hodnoty jsou v seznamu pod grafem."
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (points.isEmpty()) return
        val low = floor(points.minOf { it.second } - 0.2).coerceAtLeast(0.0)
        val high = ceil(points.maxOf { it.second } + 0.2)
        val left = pen.measureText("1000 kg  ")
        val right = width - 6 * density
        val top = 14 * density
        val bottom = height - 24 * density
        if (right <= left || top >= bottom) return
        pen.color = Color.DKGRAY
        canvas.drawText(first.format(date), left, height - 4 * density, pen)
        canvas.drawText(end, right - pen.measureText(end), height - 4 * density, pen)
        for ((value, y) in listOf(high to top, low to bottom)) {
            canvas.drawText(String.format(Locale.ROOT, "%.0f kg", value), 0f, y + 4 * density, pen)
            canvas.drawLine(left, y, right, y, pen)
        }
        pen.color = Color.rgb(0, 100, 130)
        for ((day, kg) in points) {
            val x = left + day * (right - left) / 27f
            val y = bottom - ((kg - low) / (high - low)).toFloat() * (bottom - top)
            canvas.drawCircle(x, y, 3.5f * density, pen)
        }
    }
}
