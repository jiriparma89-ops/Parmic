package cz.parma.fit

import android.app.AlertDialog
import android.view.View
import android.widget.*
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.*
import java.time.*

internal class SportCenter(private val ui:SportShell) {
    private val host=ui.host
    private var refresh:Job?=null
    private var key:List<Any?>?=null
    private var recent:Map<LocalDate,Long> = emptyMap()
    private var impact:String?=null
    private val summary=ui.txt("Dnešní pohyb • načítám…",15,ui.ink,true).apply {
        background=ui.box()
        setPadding(ui.dp(13),ui.dp(12),ui.dp(13),ui.dp(12))
        setOnClickListener { show(LocalDate.now(),initial=0) }
        ui.pages[0].addView(this,2,LinearLayout.LayoutParams(-1,-2).apply { topMargin=ui.dp(8) })
    }

    fun update(day:LocalDate, data:CoachActivity?, diary:Map<String,*>, guided:Map<String,*>, result:CoachResult) {
        recent=data?.history?.minutes.orEmpty()
        impact=when {
            "running" in guided -> "Rozjetý trénink zůstává beze změny."
            guided["done"]==day.toString() -> "Trénink je dokončený. Další dnes nepřidávám."
            else -> result.plan.title+"\n"+(result.explanation ?: result.plan.note.lineSequence().first())
        }
        val stamp=listOf(day,data?.readAt,data?.records,diary.extraLoad(day),diary.heavyDay(day),
            guided["completed.$day"],guided["done"],guided.keys.count { it.startsWith("session.") })
        if(stamp==key) return
        key=stamp
        refresh?.cancel()
        refresh=host.lifecycleScope.launch {
            val feed=host.sportFeed(day,day,false)
            ensureActive()
            if(day!=LocalDate.now()) return@launch
            val rows=feed.rows
            summary.text=buildString {
                append("Dnešní pohyb  ›  ")
                if(rows.isEmpty()) append(if(feed.connected)"Bez dokončeného záznamu" else "Health Connect nedostupný")
                else {
                    appendLine(rows.take(2).joinToString(" • ") { it.kind+" ("+it.source+")" } + if(rows.size>2)" +${rows.size-2}" else "")
                    append(sportTotals(rows).label())
                    if(!feed.connected) append("\nJen místní údaje")
                }
            }
        }
    }

    private fun panel()=ui.stack().apply {
        setPadding(ui.dp(12),ui.dp(8),ui.dp(12),ui.dp(12))
        setBackgroundColor(ui.base)
    }
    private fun scroll(content:View)=ScrollView(host).apply { addView(content) }
    private fun LinearLayout.line(label:String,accent:Boolean=false) {
        addView(ui.txt(label,if(accent)16 else 14,if(accent)ui.accent else ui.ink,accent).apply {
            setPadding(0,ui.dp(4),0,ui.dp(6))
        })
    }
    private fun LinearLayout.tile(title:String,detail:String,click:()->Unit) {
        val box=ui.stack().apply {
            background=ui.box()
            setPadding(ui.dp(12),ui.dp(6),ui.dp(12),ui.dp(6))
            line(title+"  ›",true)
            line(detail)
            setOnClickListener { click() }
        }
        addView(box,LinearLayout.LayoutParams(-1,-2).apply { topMargin=ui.dp(8) })
    }
    fun show(day:LocalDate,stats:Boolean=false,initial:Int=3) {
        val root=panel()
        val content=ui.stack()
        val start=minOf(day.minusDays(29),dashboardStart(day,2))
        val end=maxOf(dashboardEnd(day,2),dashboardEnd(day,1)).minusDays(1)
        val popup=AlertDialog.Builder(host).setTitle(if(stats)"Přehled pohybu" else "Historie aktivit")
            .setView(scroll(root)).setNegativeButton("Zavřít",null).show()
        root.line("Načítám dostupné záznamy…")
        val job=host.lifecycleScope.launch {
            val feed=host.sportFeed(start,end,!stats)
            ensureActive()
            if(!popup.isShowing) return@launch
            root.removeAllViews()
            root.line("K ${day.format(sportDate)} • podle dne začátku aktivity")
            if(!feed.connected) root.line("Health Connect nedostupný • jen místní záznamy.")
            val periods=listOf("Den","Týden","Měsíc","Posledních 30 dní")
            fun period(index:Int)=feed.rows.sportPeriod(day,index)
            if(stats) {
                for(i in 0..2) {
                    val rows=period(i)
                    val from=dashboardStart(day,i)
                    val until=dashboardEnd(day,i).minusDays(1)
                    val span=if(i==0) day.format(sportDate) else "${from.format(sportDate)} – ${until.format(sportDate)}"
                    root.tile(periods[i]+" • "+span,if(rows.isEmpty()) "Bez dostupných záznamů"
                        else sportTotals(rows).label()+"\n"+rows.map { it.kind }.distinct().joinToString(" • ")) {
                        show(day,initial=i)
                    }
                }
                profileOn(day,host.diaryPrefs("parma_fit",0).all)?.let { p->
                    root.line("${p.kind.label} • cíl ${p.targetKg} kg",true)
                    val weights=weightHistory(host.diaryPrefs("parmic_manual_weight_kg",0).all,day)
                    root.line(weightTrend(weights,day)?.summary()?.replace("do dneška","k ${day.format(sportDate)}")
                        ?: "Málo vážení pro porovnání dvou týdnů.")
                }
                root.line("Výdej je odhad z aktivit. Denní výdej ani kroky k němu nepřičítám. Kalorický cíl se tím automaticky nezvyšuje.")
                return@launch
            }
            val types=feed.rows.map { it.kind }.distinct().sorted()
            var selected=initial
            var kind:String?=null
            val time=Button(host).apply { isAllCaps=false }
            val filter=Button(host).apply { isAllCaps=false }
            root.addView(time)
            root.addView(filter)
            root.addView(content)
            fun list(){
                time.text="Období • "+periods[selected]
                filter.text="Druh • "+(kind ?: "Všechny aktivity")
                content.removeAllViews()
                val rows=period(selected).filter { kind==null || it.kind==kind }
                if(rows.isEmpty()) content.line("Pro tento výběr nejsou dostupné aktivity.")
                for(row in rows) content.tile(row.icon()+"  "+row.kind,row.card(feed.zone)) { detail(row,feed.zone) }
            }
            time.setOnClickListener {
                AlertDialog.Builder(host).setTitle("Období").setItems(periods.toTypedArray()){_,i->selected=i;list()}.show()
            }
            filter.setOnClickListener {
                AlertDialog.Builder(host).setTitle("Druh aktivity").setItems((listOf("Všechny aktivity")+types).toTypedArray()){_,i->kind=types.getOrNull(i-1);list()}.show()
            }
            list()
        }
        popup.setOnDismissListener { job.cancel() }
    }

    private fun detail(row:SportEntry,zone:ZoneId) {
        val box=panel()
        box.line(row.card(zone))
        if(row.note.isNotBlank()) box.line(row.note)
        row.watch?.let {
            box.line(row.pace())
            box.line("Historický tep • Health Connect",true)
            box.addView(ActivityPulseChart(host,it,row.pulse,row.target),LinearLayout.LayoutParams(-1,-2))
            box.line(pulseDetail(it,row.pulse,row.target))
            garminEffort(it,row.metrics,row.pulse,row.target)?.let { effort -> box.line(effort.detail) }
        }
        box.line("Vyhodnocení trenéra",true)
        if(row.watch!=null) recent[row.day]?.let {
            box.line("Health Connect • v den aktivity celkem $it min pohybu po sloučení překryvů.")
        }
        box.line(row.coaching(LocalDate.now()))
        if(row.day==LocalDate.now()) impact?.let { box.line("Dnešní doporučení • $it") }
        box.line("– značí nedostupný údaj. Výdej je odhad ze zdroje, není přičtený k rozpočtu jídel.")
        AlertDialog.Builder(host).setTitle(row.kind).setView(scroll(box)).setPositiveButton("Zavřít",null).show()
    }
}
