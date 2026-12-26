package cz.parma.fit

import android.content.Context
import android.graphics.Color
import android.content.res.Configuration
import android.view.Gravity
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

internal class PeriodStepChart(context: Context) : HorizontalScrollView(context) {
    private fun dp(value: Int) = (value * resources.displayMetrics.density).roundToInt()

    fun display(series: PeriodSteps, select: (LocalDate) -> Unit) =
        displayValues(series.days, "kroků", Color.rgb(64,206,228), select)

    fun displayValues(days: Map<LocalDate,Long?>, unit: String, color: Int, select: (LocalDate) -> Unit) {
        val night = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        val maximum = days.values.filterNotNull().maxOrNull() ?: 0L
        removeAllViews()
        val row = LinearLayout(context)
        val label = DateTimeFormatter.ofPattern("EE d.", Locale.forLanguageTag("cs-CZ"))
        val width = maxOf(dp(56), (resources.displayMetrics.widthPixels - dp(32)) / 7)
        for ((day, amount) in days) {
            val column = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                minimumWidth = width
                setPadding(dp(4), dp(6), dp(4), dp(8))
                contentDescription = "$day • " + (amount?.let { "$it $unit" } ?: "bez údajů")
                setOnClickListener { select(day) }
                isFocusable = true
            }
            fun caption(value: String) = TextView(context).apply {
                text = value
                textSize = 13f
                setTextColor(if (night) Color.WHITE else Color.rgb(20,39,54))
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            val height = if (amount == null || amount == 0L) 0 else
                (dp(82) * (amount.toDouble() / maximum)).roundToInt().coerceAtLeast(dp(2))
            column.addView(caption(amount?.toString() ?: "–"))
            val bar = View(context).apply { setBackgroundColor(if (night) color else Color.rgb(Color.red(color)/2,Color.green(color)/2,Color.blue(color)/2)) }
            column.addView(bar, LinearLayout.LayoutParams(dp(18), height))
            column.addView(caption(day.format(label)))
            row.addView(column, LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT))
        }
        addView(row)
        visibility = VISIBLE
        scrollTo(0, 0)
    }
}
