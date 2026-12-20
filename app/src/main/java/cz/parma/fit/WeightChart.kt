package cz.parma.fit

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

// Each date gets a full-size, focusable column, including dates without data.
internal class WeightChart(context: Context) : HorizontalScrollView(context) {
    private fun dp(value: Int) = (value * resources.displayMetrics.density).roundToInt()

    fun display(days: List<WeightDay>, openDay: (LocalDate) -> Unit) {
        removeAllViews()
        val row = LinearLayout(context)
        val shortDate = DateTimeFormatter.ofPattern("d. M.")
        val values = days.mapNotNull { it.kg }
        val low = values.minOrNull() ?: 0.0
        val range = (values.maxOrNull() ?: low) - low
        for ((date, kg) in days) {
            val value = kg?.let { it.toString().removeSuffix(".0").replace('.', ',') }
            val column = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                minimumWidth = dp(58)
                setPadding(dp(6),dp(6),dp(6),dp(6))
                contentDescription = "Otevřít den ${date.format(weightCalendarDate)} • " +
                    (value?.let { "$it kg" } ?: "bez vážení")
                setOnClickListener { openDay(date) }
                isFocusable = true
            }
            fun caption(label: String) = TextView(context).apply {
                text = label
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            column.addView(caption(value ?: "–"))
            val dot = View(context).apply {
                if (kg != null) background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.rgb(0, 149, 171))
                }
            }
            val offset = if (kg == null || range == 0.0) dp(30)
                else (dp(60) * (1 - (kg - low) / range)).roundToInt()
            column.addView(dot, LinearLayout.LayoutParams(dp(10), dp(10)).apply {
                topMargin = dp(4) + offset
                bottomMargin = dp(4) + dp(60) - offset
            })
            column.addView(caption(date.format(shortDate)))
            row.addView(column)
        }
        addView(row)
        post { scrollTo(row.width, 0) }
    }
}
