package cz.parma.fit

import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.lifecycle.lifecycleScope
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal fun MainActivity.progressPanel(onDay: (LocalDate) -> Unit = {}) = ProgressPanel(this, onDay)

internal class ProgressPanel(val host: MainActivity, private val onDay: (LocalDate) -> Unit) : LinearLayout(host) {
    private val night = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    private fun tone(dark: String, light: String) = Color.parseColor(if (night) dark else light)
    private val surface = tone("#1B2B3B","#FFFFFF")
    private val ink = tone("#F0F6FD","#142736")
    private val dim = tone("#BDD0DD","#466074")
    private val mint = tone("#39DEBA","#006957")
    private val date = DateTimeFormatter.ofPattern("d. M.")
    private val density = resources.displayMetrics.density
    private fun dp(i: Int) = (density*i).roundToInt()
    private var days = 28
    private var loading: Job? = null

    private var selected: LocalDate? = null
    private val highlights = mutableListOf<(LocalDate) -> Unit>()

    fun showDay(day: LocalDate) {
        selected = day
        highlights.forEach { it(day) }
    }

    init { orientation = VERTICAL }

    private fun tile(color: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(15).toFloat()
    }

    private fun LinearLayout.label(value: String, sp: Int, tint: Int = ink, bold: Boolean = false) =
        TextView(context).also {
            it.text = value
            it.textSize = sp.toFloat()
            it.setTextColor(tint)
            if (bold) it.setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            it.setPadding(0,dp(2),0,dp(2))
            addView(it)
        }

    private fun box() = LinearLayout(context).apply {
        orientation = VERTICAL
        background = tile(surface)
        setPadding(dp(15),dp(12),dp(15),dp(12))
        this@ProgressPanel.addView(this,LayoutParams(-1,-2).apply { topMargin = dp(10) })
    }

    override fun onVisibilityAggregated(visible: Boolean) {
        super.onVisibilityAggregated(visible)
        loading?.cancel()
        highlights.clear()
        if (!visible) return
        removeAllViews()
        label("Načítám deník a Health Connect…",15,dim)
        loading = host.lifecycleScope.launch {
            val model = try {
                withContext(Dispatchers.IO) { ChartData(host.progressData(true)) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                removeAllViews()
                box().label("Přehled nelze načíst. Klepni pro další pokus.",16,mint).setOnClickListener {
                    onVisibilityAggregated(true)
                }
                return@launch
            }
            showPeriod(model)
        }
    }

    private fun showPeriod(model: ChartData) {
        removeAllViews()
        highlights.clear()
        val end = model.data.today.minusDays(1)
        label("Můj pokrok",26,ink,true)
        val tabs = LinearLayout(context).apply {
            background = tile(surface)
            setPadding(dp(3),dp(3),dp(3),dp(3))
        }
        addView(tabs,LayoutParams(-1,-2).apply { topMargin=dp(8); bottomMargin=dp(8) })
        for (n in listOf(7,28,90)) {
            val selected = n == days
            tabs.label("$n dní",15,if (selected) mint else dim,selected).apply {
                layoutParams = LayoutParams(0,-2,1f)
                minimumHeight = dp(48)
                gravity = Gravity.CENTER
                isSelected = selected
                isFocusable = true
                if (selected) background = tile(tone("#184648","#D9F6EE"))
                setOnClickListener { days=n; showPeriod(model) }
            }
        }
        label("${date.format(end.minusDays(days-1L))} – ${date.format(end)}   •   Průměry za dny se záznamy",13,dim)
        label("Klepnutím do grafu vybereš společný den v deníku.",13,mint)
        fun series(source: Map<java.time.LocalDate,Number>) = ProgressSeries(model.data.today,days,source)
        metric("Hmotnost","kg",series(model.data.weight),mint,true)
        metric("Kroky • Health Connect","kroků",series(model.data.history.steps),tone("#79C3FF","#005690"))
        val active = series(model.activity)
        metric("Aktivita","min",active,mint)
        val performed=series(model.exercises.mapValues { it.value.size })
        if(performed.measured.isNotEmpty()){
            metric("Různé cviky za den • Parmic","cv.",performed,tone("#FFB44C","#A83B05"),
                note="Potvrzené intervaly. Každý cvik počítám jednou za den, bez přeskočených úseků.",
                evidence={ day -> model.exercises[day].orEmpty().joinToString("\n") { "${it.name} • ${it.muscle}" } })
        }
        val pulse=series(model.data.history.pulse)
        if(pulse.measured.isNotEmpty()){
            metric("Průměrný tep • Garmin","tep/min",pulse,tone("#FF9896","#A52535"),line=true,
                note="Denní průměr dostupných vzorků. Ovlivňuje ho doba nošení i aktivita. Klidový a živý tep tento graf neukazuje.")
        }
        val sleep = series(model.sleep)
        metric("Hlavní spánek • horní mez","min",sleep,tone("#BCA6FF","#6240AE"))
        metric("Zapsaná strava","kcal",series(model.intake),tone("#FFB371","#984200"))
        box().apply {
            label("Kondice a regenerace",17,ink,true)
            label(if (active.measured.isEmpty()) "Bez záznamů aktivity" else
                "Pohyb • ${active.measured.size}/$days dní se záznamem, celkem ${active.measured.sum().toLong()} min",15)
            label(if (sleep.measured.isEmpty()) "Bez údajů o spánku" else
                "Pod 7 hodin • ${sleep.measured.count { it < 420 }}/${sleep.measured.size} měření",15)
            label("Minuty ukazují pravidelnost pohybu. Krátký spánek může omezit zotavení. Samotné trvání aktivity neprokazuje změnu kondice.",13,dim)
        }
        box().apply {
            label("PŘÍŠTÍCH 7 DNÍ",13,mint,true)
            label(model.data.personal.substringAfter('\n').substringBefore("\n\n"),15)
        }
        label("Zdroje • deník a dostupná historie Health Connect. Pro rozdíl průměrů potřebuješ aspoň 3 měření v každém období. Mezery označují chybějící údaje.",13,dim)
    }

    private fun metric(title:String, unit:String, series:ProgressSeries, tint:Int, line:Boolean=false,
                       note:String?=null, evidence:((LocalDate)->String)?=null) {
        val card = box()
        card.label(title,17,ink,true)
        val mean = series.mean ?: run {
            card.label("Bez údajů v tomto období",14,dim)
            return
        }
        note?.let { card.label(it,13,dim) }
        fun format(n: Double) = if (line || evidence!=null) String.format(Locale.forLanguageTag("cs-CZ"),"%.1f",n) else n.roundToInt().toString()
        card.label("${format(mean)} $unit",24,tint,true)
        val comparison = series.change?.let { delta ->
            val sign = if (delta>0 && format(delta) != format(0.0)) "+" else ""
            "$sign${format(delta)} $unit proti předchozím $days dnům"
        } ?: "Málo dat pro srovnání"
        card.label("${series.measured.size}/$days dní   •   $comparison",13,dim)
        val detail = TextView(context).apply {
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(ink)
            accessibilityLiveRegion = ACCESSIBILITY_LIVE_REGION_POLITE
        }
        val points = series.values
        val graph = object: View(context) {
            private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            private val high = series.measured.max()
            private val low = if (line) series.measured.min() else 0.0
            private var index = progressIndex(series.start,points.size,selected)
            private var touch: Float? = null
            init {
                isFocusable = true
                isClickable = true
                contentDescription = "$title • klepnutím vyber den"
                highlights.add { day ->
                    index = progressIndex(series.start, points.size, day)
                    update()
                }
                update()
            }
            fun update() {
                invalidate()
                val index = index ?: run {
                    detail.text = "Poslední záznam • " + describe(points.indexOfLast { it != null })
                    return
                }
                detail.text = describe(index)
            }
            private fun describe(index:Int): String {
                val value = points[index]?.let { "${if(evidence==null) format(it) else it.roundToInt().toString()} $unit" } ?: "bez údajů"
                val day=series.start.plusDays(index.toLong())
                val names=evidence?.invoke(day).orEmpty()
                return "${date.format(day)}   •   $value" + if(names.isEmpty()) "" else "\n$names"
            }
            override fun onTouchEvent(event: MotionEvent): Boolean {
                touch = if (event.actionMasked == MotionEvent.ACTION_UP) event.x else null
                return super.onTouchEvent(event)
            }
            override fun performClick(): Boolean {
                val day = touch?.let { tappedDay(series.start, points.size, width, it) }
                    ?: series.start.plusDays(((index ?: -1) + 1L) % points.size)
                touch = null
                showDay(day)
                onDay(day)
                super.performClick()
                return true
            }
            override fun onDraw(canvas: Canvas) {
                val w = width.toFloat()/points.size
                val h = height - dp(22).toFloat()
                fun x(i:Int) = (i+0.5f)*w
                fun y(n:Double) = dp(11) + h * if (high == low) 0.5f else ((high-n)/(high-low)).toFloat()
                paint.color=dim
                paint.alpha=65
                paint.strokeWidth=density
                for (i in 0..3) {
                    val y = dp(11)+i*h/3
                    canvas.drawLine(0f,y,width.toFloat(),y,paint)
                }
                index?.let { canvas.drawLine(x(it),0f,x(it),height.toFloat(),paint) }
                paint.color=tint
                paint.strokeWidth=2*density
                for ((i,n) in points.withIndex()) {
                    if (n==null) continue
                    if (line) {
                        points.getOrNull(i-1)?.let { canvas.drawLine(x(i-1),y(it),x(i),y(n),paint) }
                        canvas.drawCircle(x(i),y(n),density*1.7f,paint)
                    } else {
                        val r = minOf(w*0.33f,dp(12).toFloat())
                        canvas.drawRoundRect(x(i)-r,y(n),x(i)+r,dp(11)+h,density*3,density*3,paint)
                    }
                }
                index?.let { i ->
                    points[i]?.let { paint.color=ink; canvas.drawCircle(x(i),y(it),density*4,paint) }
                }
            }
        }
        card.addView(graph,LayoutParams(-1,dp(92)))
        card.addView(LinearLayout(context).apply {
            addView(labelView(date.format(series.start),Gravity.START),LayoutParams(0,-2,1f))
            addView(labelView(date.format(series.start.plusDays(points.size-1L)),Gravity.END),LayoutParams(0,-2,1f))
        }, LayoutParams(-1,-2))
        card.addView(detail,LayoutParams(-1,-2))
    }

    private fun labelView(value:String,align:Int)=TextView(context).apply {
        text=value
        gravity=align
        textSize=12f
        setTextColor(dim)
    }
}
