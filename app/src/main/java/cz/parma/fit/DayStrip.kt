package cz.parma.fit

import android.app.DatePickerDialog
import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/** A browser for the diary. Never changes the clock used for recording a new meal. */
internal class DayStrip(context: Context, private val select: (LocalDate) -> Unit) : LinearLayout(context) {
    private val night = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    private val accent = Color.parseColor(if (night) "#39DEBA" else "#006957")
    private val ink = Color.parseColor(if (night) "#F0F6FD" else "#142736")
    private val date = DateTimeFormatter.ofPattern("EE d. M. yyyy", Locale.forLanguageTag("cs-CZ"))
    private var selected = LocalDate.now()
    private fun dp(value: Int) = (value * resources.displayMetrics.density).roundToInt()

    private fun action(label:String, description:String, weight:Float = 0f, onClick:()->Unit) =
        Button(context).apply {
            isAllCaps = false
            text = label
            textSize = if (weight == 0f) 24f else 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(accent)
            contentDescription = description
            setSingleLine(false)
            setPadding(0,0,0,0)
            background = null
            minimumHeight = dp(48)
            minimumWidth = dp(48)
            setOnClickListener { onClick() }
            this@DayStrip.addView(this, LayoutParams(if(weight==0f) dp(48) else 0, LayoutParams.WRAP_CONTENT,weight))
        }

    private val dateButton: Button
    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        background = GradientDrawable().apply {
            setColor(if (night) Color.parseColor("#1B2B3B") else Color.WHITE)
            cornerRadius = dp(14).toFloat()
        }
        action("‹","Předchozí den") { select(selected.minusDays(1)) }
        dateButton = action("","",2.5f) {
            DatePickerDialog(context,{ _,year,month,day -> select(LocalDate.of(year,month+1,day)) },
                selected.year,selected.monthValue-1,selected.dayOfMonth).show()
        }.apply { setTextColor(ink) }
        action("›","Následující den") { select(selected.plusDays(1)) }
        action("Dnes","Zobrazit dnešek",1.2f) { select(LocalDate.now()) }
        showDay(selected)
    }

    fun showDay(day:LocalDate) {
        selected = day
        val label = date.format(day)
        dateButton.text = label
        dateButton.contentDescription = "Vybrat datum • $label"
    }
}

internal fun progressIndex(start:LocalDate, count:Int, day:LocalDate?): Int? {
    if (day == null) return null
    val offset = day.toEpochDay() - start.toEpochDay()
    return offset.takeIf { it >= 0 && it < count }?.toInt()
}

internal fun tappedDay(start:LocalDate,count:Int,width:Int,x:Float):LocalDate? {
    if (width <= 0 || count <= 0 || !x.isFinite()) return null
    val slot = (x / width * count).toInt().coerceIn(0,count-1)
    return start.plusDays(slot.toLong())
}
