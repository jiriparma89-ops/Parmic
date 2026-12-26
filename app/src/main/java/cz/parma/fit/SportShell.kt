package cz.parma.fit

import android.content.Context
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.view.*
import android.widget.*
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale

internal fun loadBand(m: Movement, sport: Long?, hard: Boolean) = when {
    hard || m.raised || (m.steps ?: 0) >= 18000 -> "Vysoká"
    (m.steps ?: 0) >= 12000 -> "Zvýšená"
    sport != null -> "$sport min sportu"
    m.steps != null -> "Podle kroků"
    else -> "Bez měření"
}

internal class SportShell(val host: MainActivity, val dark:Boolean, val themeSwitch:()->Unit) {
    val ink = if(dark) 0xffeff7ff.toInt() else 0xff102338.toInt()
    val soft = if(dark) 0xffb5c8da.toInt() else 0xff425971.toInt()
    val accent = if(dark) 0xff39deba.toInt() else 0xff006957.toInt()
    val base = if(dark) 0xff0d1925.toInt() else 0xffedf3f7.toInt()
    val card = if(dark) 0xff1b2b3b.toInt() else Color.WHITE
    val rail = if(dark) 0xff33485a.toInt() else 0xffd2e0e6.toInt()
    fun dp(n:Int)=(n*host.resources.displayMetrics.density).toInt()
    fun box(c:Int=card)=GradientDrawable().apply {
        setColor(c); cornerRadius=dp(16).toFloat(); setStroke(dp(1),rail)
    }
    fun stack(row:Boolean=false)=LinearLayout(host).apply {
        orientation=if(row) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
        gravity=Gravity.CENTER_VERTICAL
    }
    fun txt(label:String,size:Int=14,color:Int=ink,bold:Boolean=false)=TextView(host).apply {
        text=label; textSize=size.toFloat(); setTextColor(color)
        if(bold) typeface=Typeface.DEFAULT_BOLD
    }
    fun weighted()=LinearLayout.LayoutParams(0,-2,1f)
    val root=stack()
    val scroll=ScrollView(host)
    val pages=List(4){ stack().apply { setPadding(dp(14),dp(10),dp(14),dp(28)) } }
    val nav=stack(true)
    private val dial=object:View(host) {
        val pen=Paint(Paint.ANTI_ALIAS_FLAG).apply {style=Paint.Style.STROKE; strokeWidth=dp(7).toFloat();strokeCap=Paint.Cap.ROUND}
        var extent=0f
        override fun onDraw(canvas:Canvas){
            val gap=dp(6).toFloat()
            val arc=RectF(gap,gap,width-gap,height-gap)
            pen.color=rail; canvas.drawOval(arc,pen)
            pen.color=accent; if(extent>0)canvas.drawArc(arc,-90f,extent,false,pen)
        }
    }
    private val symbol=txt("",26,accent,true).apply{gravity=Gravity.CENTER}
    private val date=txt("",14,soft)
    private val level=txt("",21,accent,true)
    private val why=txt("",14)
    val load=txt("",15,accent,true)
    private val metrics=List(3){txt("—",20,ink,true)}
    val timeline=stack()
    val slot=stack()
    private val greeting=txt("",25,ink,true)
    private val titles=listOf("Dnes","Trénink","Strava","Statistiky")
    var index=0
    private var stats: View?=null
    private val frames=FrameLayout(host)
    init {
        root.setBackgroundColor(base)
        root.setOnApplyWindowInsetsListener { v,i->
            v.setPadding(i.systemWindowInsetLeft,i.systemWindowInsetTop,i.systemWindowInsetRight,i.systemWindowInsetBottom)
            i
        }
        root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        scroll.addView(frames)
        root.addView(nav)
        nav.setBackgroundColor(card)
        val paths=listOf("M2 11 L12 2 L22 11 M5 9 V21 H10 V14 H14 V21 H19 V9",
            "M2 9 V15 M5 6 V18 M5 12 H19 M19 6 V18 M22 9 V15",
            "M3 3 V9 Q7 13 11 9 V3 M7 3 V21 M20 21 V3 Q14 6 16 14 H20",
            "M3 21 H22 M5 17 V12 M12 17 V4 M19 17 V8")
        pages.forEachIndexed { i,p ->
            frames.addView(p)
            val bar=stack(true)
            bar.addView(txt(listOf("PARMIC  •","TRÉNINK","STRAVA","STATISTIKY")[i],18,ink,true),weighted())
            bar.addView(txt(if(dark)"Světlý režim" else "Tmavý režim",13,accent,true).apply {
                minHeight=dp(48);gravity=Gravity.CENTER;setOnClickListener{themeSwitch()}
            })
            p.addView(bar)
            val icon=object:View(host){
                val path=androidx.core.graphics.PathParser.createPathFromPathData(paths[i])!!
                val pen=Paint(Paint.ANTI_ALIAS_FLAG).apply{style=Paint.Style.STROKE;strokeWidth=1.8f;strokeCap=Paint.Cap.ROUND;strokeJoin=Paint.Join.ROUND}
                override fun onDraw(c:Canvas){
                    pen.color=if(index==i) accent else soft
                    c.scale(width/24f,height/24f); c.drawPath(path,pen)
                }
            }
            nav.addView(stack().apply{
                gravity=Gravity.CENTER;setPadding(0,dp(9),0,dp(7))
                addView(icon,LinearLayout.LayoutParams(dp(23),dp(23)))
                addView(txt(titles[i],12,soft,true).apply{ gravity=Gravity.CENTER })
                setOnClickListener{go(i)}
            },weighted())
        }
        pages[0].apply{
            addView(greeting);addView(date)
            addView(stack(true).apply {
                background=box();setPadding(dp(12),dp(12),dp(12),dp(12))
                addView(FrameLayout(host).apply{addView(dial); addView(symbol)},LinearLayout.LayoutParams(dp(82),dp(82)))
                addView(stack().apply {
                    setPadding(dp(12),0,0,0)
                    addView(txt("PŘIPRAVENOST PARMICU",11,soft,true));addView(level);addView(why)
                },weighted())
            },LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(12)})
            addView(stack(true).apply{
                setPadding(0,dp(10),0,dp(10))
                metrics.forEachIndexed { i,value->
                    addView(stack().apply{
                        background=box();setPadding(dp(8),dp(10),dp(6),dp(9))
                        addView(txt(listOf("KROKY","SPÁNEK","KALORIE")[i],11,soft,true))
                        addView(value)
                        addView(txt(listOf("dnes","nejvýše","kcal")[i],12,soft))
                        addView(View(host).apply{setBackgroundColor(listOf(accent,0xffa38ae6.toInt(),0xffee995b.toInt())[i])},
                            LinearLayout.LayoutParams(-1,dp(3)).apply{topMargin=dp(6)})
                        setOnClickListener{go(if(i==2)2 else 3)}
                    },weighted().apply{if(i>0)leftMargin=dp(6)})
                }
            })
            addView(slot)
            addView(stack(true).apply{
                minimumHeight=dp(48);addView(txt("Životní zátěž",16,ink,true),weighted());addView(load)
            })
        }
    }
    lateinit var trainer:TodayCard
    fun go(i:Int){
        index=i
        if(i==3 && stats==null) { stats=host.progressPanel();pages[3].addView(stats,1) }
        if(i<=1){
            (trainer.parent as? ViewGroup)?.removeView(trainer)
            trainer.compact=i==0 && !trainer.isRunning
            if(i==0) slot.addView(trainer) else pages[1].addView(trainer,1)
        }
        pages.forEachIndexed{j,p->
            p.visibility=if(i==j) View.VISIBLE else View.GONE
            (nav.getChildAt(j) as LinearLayout).apply{
                isSelected=i==j;getChildAt(0).invalidate()
                (getChildAt(1) as TextView).setTextColor(if(i==j)accent else soft)
            }
        }
        scroll.scrollTo(0,0)
    }
    fun energy(value:Int?){ metrics[2].text=value?.toString()?:"—" }
    fun show(now:LocalTime,shift:String,agenda:DailyAgenda,result:CoachResult,m:Movement,sport:Long?,hard:Boolean,sleep:Long?){
        greeting.text=when(now.hour){in 4..9->"Dobré ráno";in 10..17->"Dobrý den";else->"Dobrý večer"}
        date.text=LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE d. MMMM",Locale.forLanguageTag("cs-CZ")))+"  •  "+shift
        val status=result.readiness.substringBefore("\n").substringAfter(" • ").substringBefore(" • ")
        val grade=when{
            trainer.isRunning -> "Trénink běží"
            result.plan.steps.isEmpty() -> "Bez další zátěže"
            status=="neúplná data" || status.isBlank() -> "Neúplná data"
            result.plan.totalSeconds<=480 || hard || m.raised || (m.steps?:0)>=12000 -> "Snížená"
            else -> status.replaceFirstChar{it.uppercase()}
        }
        level.text=grade
        why.text=when(grade){
            "Neúplná data" -> "Chybí údaje o spánku, aktivitě nebo směně. Postupuj lehce."
            "Trénink běží" -> "Spuštěný plán zůstává stejný."
            else -> result.explanation?.lineSequence()?.firstOrNull() ?: agenda.headline
        }
        dial.extent=when(grade){"Dobrá"->340f;"Běžná"->230f;"Snížená"->105f;else->0f}
        dial.invalidate()
        symbol.text=when(grade){"Dobrá"->"✓";"Běžná"->"≈";"Snížená"->"↓";"Bez další zátěže"->"Ⅱ";else->"—"}
        metrics[0].text=m.steps?.let{"%,d".format(Locale.FRANCE,it)}?:"—"
        metrics[1].text=sleep?.let{"%d:%02d".format(it/60,it%60)}?:"—"
        load.text=loadBand(m,sport,hard)
        timeline.removeAllViews()
        timeline.background=box()
        agenda.events.forEach { (time,label) ->
            timeline.addView(stack(true).apply{
                setPadding(dp(12),dp(9),dp(10),dp(9))
                addView(txt(time,13,soft),LinearLayout.LayoutParams(dp(82),-2))
                addView(txt("●   ",12,accent));addView(txt(label,14,ink,true),weighted())
            })
        }
    }
}
