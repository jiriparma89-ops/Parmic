package cz.parma.fit

import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import android.widget.LinearLayout
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

internal class FitnessPanel(private val theme:SportShell): LinearLayout(theme.host) {
    private var query:Job?=null
    private var selected=7
    init {
        orientation=VERTICAL
        background=theme.box()
        val pad=theme.dp(14)
        setPadding(pad,pad,pad,pad)
    }
    override fun onVisibilityAggregated(visible:Boolean) {
        super.onVisibilityAggregated(visible)
        query?.cancel()
        if(visible) refresh()
    }
    fun refresh() {
        if(!isShown) return
        query?.cancel()
        query=theme.host.lifecycleScope.launch {
            val rows=withContext(Dispatchers.IO) {
                val data=context.diaryPrefs("guided_session_v1",android.content.Context.MODE_PRIVATE).all
                fitnessTimeline(LocalDate.now(),data)
            }
            if(isShown) render(rows)
        }
    }
    private fun render(rows:List<TrainingBlock>)=with(theme) {
        removeAllViews()
        val blue=if(dark) 0xff9cbaff.toInt() else 0xff3458ae.toInt()
        val gold=if(dark) 0xffffb765.toInt() else 0xff974d00.toInt()
        val recent=rows.takeLast(4)
        val minutes=recent.sumOf { it.minutes }
        addView(txt("TRÉNINKOVÝ OBJEM   /   28 DNÍ",13,accent,true))
        val headline=stack(true)
        headline.addView(txt(if(minutes==0) "—" else "$minutes min",28,ink,true),weighted())
        headline.addView(txt(if(minutes==0) "Bez záznamů" else "${recent.sumOf { it.days }} dní se záznamem",13,soft))
        addView(headline)
        addView(txt(rows.volumeChange(),14,soft))
        val chart=stack(true)
        val maximum=rows.maxOf { it.minutes }.coerceAtLeast(1)
        val caption=txt("",16,ink,true)
        val detail=txt("",14,soft)
        val totals=txt("",14,accent,true)
        val bars=mutableListOf<View>()
        fun choose(i:Int) {
            selected=i
            bars.forEachIndexed { index,bar->bar.isSelected=index==i;bar.invalidate() }
            val row=rows[i]
            caption.text=row.dates+if(row.minutes>0) "   •   ${row.minutes} min" else ""
            totals.text=if(row.minutes==0) "" else listOfNotNull(
                row.cardio.takeIf { it>0 }?.let { "Kardio $it min" },
                row.strength.takeIf { it>0 }?.let { "Síla $it min" },
                row.recovery.takeIf { it>0 }?.let { "Regenerace $it min" }
            ).joinToString("   ·   ")
            totals.visibility=if(row.minutes==0) View.GONE else View.VISIBLE
            detail.text=row.details()
        }
        rows.forEachIndexed { index,week->
            val bar=object:View(host) {
                val brush=Paint(Paint.ANTI_ALIAS_FLAG)
                override fun onDraw(canvas:Canvas) {
                    val w=width.toFloat()
                    val h=height.toFloat()
                    val label=dp(21).toFloat()
                    val center=w/2
                    val radius=w*0.23f
                    val bottom=h-label
                    if(isSelected) {
                        brush.color=base
                        canvas.drawRoundRect(1f,0f,w-1,h,dp(9).toFloat(),dp(9).toFloat(),brush)
                    }
                    brush.color=rail
                    canvas.drawRoundRect(center-radius,dp(8).toFloat(),center+radius,bottom,radius,radius,brush)
                    var y=bottom
                    fun segment(count:Int,color:Int) {
                        if(count==0) return
                        val top=y-(bottom-dp(8))*count/maximum
                        brush.color=color
                        canvas.drawRoundRect(center-radius,top,center+radius,y,dp(3).toFloat(),dp(3).toFloat(),brush)
                        y=top
                    }
                    segment(week.cardio,accent)
                    segment(week.strength,blue)
                    segment(week.recovery,gold)
                    brush.textAlign=Paint.Align.CENTER
                    brush.textSize=minOf(dp(12).toFloat(),w/2)
                    brush.color=if(isSelected) accent else soft
                    brush.isFakeBoldText=isSelected
                    canvas.drawText(if(week.minutes==0) "–" else (index+1).toString(),center,h-dp(6),brush)
                }
            }
            bar.contentDescription="Týden ${index+1} • ${week.dates} • "+if(week.minutes==0) "bez záznamu" else "${week.minutes} minut"
            bar.setOnClickListener { choose(index) }
            bars.add(bar)
            chart.addView(bar,LinearLayout.LayoutParams(0,dp(112),1f))
        }
        addView(chart,LinearLayout.LayoutParams(-1,-2).apply { topMargin=dp(8) })
        val legend=stack(true)
        for((name,color) in listOf("Kardio" to accent,"Síla" to blue,"Regen." to gold))
            legend.addView(txt("● $name",13,color,true),weighted())
        addView(legend)
        addView(txt("Klepni na týden • posledních 8 týdnů",13,soft))
        caption.setPadding(0,dp(9),0,dp(3))
        addView(caption)
        addView(totals)
        addView(detail)
        addView(txt("Jen dokončené sestavy Parmicu včetně pauz. Delší čas sám o sobě nedokládá lepší kondici.",12,soft).apply { setPadding(0,dp(8),0,0) })
        choose(selected)
    }
}
