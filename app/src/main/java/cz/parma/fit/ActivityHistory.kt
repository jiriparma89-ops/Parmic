package cz.parma.fit

import androidx.health.connect.client.records.ExerciseSessionRecord as Sport
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToLong

internal val sportDate:DateTimeFormatter = DateTimeFormatter.ofPattern("d. M. yyyy")
private val sportTime=DateTimeFormatter.ofPattern("HH:mm")
private val csLocale=Locale.forLanguageTag("cs-CZ")
internal fun energyUnits(kcal:Double?):String = kcal?.let {
    "${(it*4.184).roundToLong()} kJ • ${it.roundToLong()} kcal"
} ?: "– kJ • – kcal"
private fun km(m:Double?)=m?.let { String.format(csLocale,"%.2f km",it/1000) } ?: "– km"
private fun durationText(seconds:Long?)=seconds?.let {
    if(it%60==0L) "${it/60} min" else "${it/60} min ${it%60} s"
} ?: "– min"

internal data class SportEntry(
    val day:LocalDate, val kind:String, val source:String, val seconds:Long?,
    val start:Instant?=null, val end:Instant?=null,
    val watch:WorkoutSession?=null, val metrics:ActivityMetrics?=null,
    val pulse:List<WorkoutPulse> = emptyList(), val target:IntRange?=null,
    val note:String="", val manual:Boolean=false
) {
    val distance get()=metrics?.meters
    val energy get()=metrics?.activeKcal
    fun card(zone:ZoneId)=buildString {
        appendLine("${day.format(sportDate)}  •  ${start?.atZone(zone)?.format(sportTime) ?: "–"}  •  $source")
        appendLine("${durationText(seconds)}   ·   ${km(distance?.total)}"+if(distance?.partial==true)" (část)" else "")
        val rates=pulse.map { it.bpm }
        val avg=if(rates.isEmpty()) "–" else rates.average().roundToLong().toString()
        appendLine("Tep Ø $avg  /  max ${rates.maxOrNull() ?: "–"} tep/min")
        append("Aktivní výdej ${if(energy!=null)"≈ " else ""}${energyUnits(energy?.total)}")
        if(energy?.partial==true) append(" (část)")
    }
    fun pace():String {
        val meters=distance?.takeUnless { it.partial }?.total ?: return "Tempo a rychlost • nelze určit bez celé vzdálenosti."
        val elapsed=watch?.let { Duration.between(it.start,it.end).seconds } ?: return ""
        if(elapsed<=0 || meters<=0) return ""
        val pace=(elapsed*1000.0/meters).roundToLong()
        return String.format(csLocale,"Průměr %.1f km/h • %d:%02d min/km\nVýpočet za celý čas záznamu včetně zastávek.",meters*3.6/elapsed,pace/60,pace%60)
    }
}

internal fun sportEntries(now:Instant,zone:ZoneId,first:LocalDate,last:LocalDate,
    sessions:List<WorkoutSession>,metrics:Map<WorkoutSession,ActivityMetrics>,
    samples:Map<String,List<WorkoutPulse>>,diary:Map<String,*>,guided:Map<String,*>):List<SportEntry> {
    require(last>=first && last.toEpochDay()-first.toEpochDay()<=93)
    fun date(t:Instant)=t.atZone(zone).toLocalDate()
    val timers=trainingWindows(guided,last,zone,last.toEpochDay()-first.toEpochDay()+2).filter { it.end<=now }
    val complete=sessions.distinct().filter { it.start<it.end && it.end<=now }
    val linked=matchedWorkouts(timers,complete)
    val rows=mutableListOf<SportEntry>()
    fun range(key:String)=coachRange(diary[key+"Low"] as? String ?: "",diary[key+"High"] as? String ?: "")
    fun active(w:TrainingWindow)=w.plan.steps.filterIndexed { i,_->i !in w.session.skippedIndices }.sumOf { it.seconds.toLong() }
        .coerceAtMost(Duration.between(w.start,w.end).seconds)
    // Keep distinct overlapping sources visible, but only one copy of the exact
    // same sport interval. Prefer Garmin for its recorded distance and pulse.
    for(s in complete.sortedByDescending { it.source==GARMIN_ORIGIN }.distinctBy { Triple(it.start,it.end,it.type) }) {
        val timer=linked.entries.firstOrNull { it.value==s }?.key
        val source=if(s.source==GARMIN_ORIGIN) "Garmin" else s.source.ifBlank { "Health Connect" }
        val target=timer?.plan?.target ?: when(s.type) {
            Sport.EXERCISE_TYPE_WALKING,Sport.EXERCISE_TYPE_RUNNING_TREADMILL -> range("coach")
            Sport.EXERCISE_TYPE_BIKING_STATIONARY -> range("coachBike")
            else -> null
        }
        val span=Duration.between(s.start,s.end).seconds
        rows+=SportEntry(date(s.start),s.sportLabel(),source+if(timer!=null)" + Parmic" else "",
            maxOf(span,timer?.let(::active) ?: 0L),s.start,maxOf(s.end,timer?.end ?: s.end),s,metrics[s],
            s.uniquePulse(sessions,samples[s.source].orEmpty()),target,
            if(timer!=null) "Spárováno s časovačem. Garmin ${durationText(span)}, Parmic ${durationText(active(timer))}. Počítám delší dobu jednou. Tep a vzdálenost patří záznamu hodinek." else "")
    }
    for(t in timers.filterNot { it in linked }) {
        rows+=SportEntry(date(t.start),t.plan.mode?.title ?: "Vedený trénink","Parmic",active(t),t.start,t.end,
            target=t.plan.target,note="Čas dokončených úseků bez přeskočených cviků. "+t.plan.title)
    }
    for(offset in 0L..last.toEpochDay()-first.toEpochDay()){
        val day=first.plusDays(offset)
        if(day>date(now)) break
        val raw=guided["completed.$day"] as? String
        if(raw!=null && timers.none { it.session.day==day }) {
            val mode=CoachMode.entries.find { it!=CoachMode.AUTO && it.name==raw.substringBefore(':') }
            val min=raw.substringAfter(':').toLongOrNull()?.takeIf { it in 1..1440 }
            if(mode!=null && min!=null) rows+=SportEntry(day,mode.title,"Parmic",min*60,
                note="Starší záznam bez času. Možný překryv, do součtu patří jen vyšší délka.")
        }
        val extra=diary.extraLoad(day)
        if(extra!=null || diary.heavyDay(day)) rows+=SportEntry(day,extra?.activity?.label ?: "Náročný den",
            "Ručně",null,note=extra?.label ?: "Označen fyzicky náročný den.",manual=true)
    }
    return rows.filter { it.day in first..last }.sortedWith(compareByDescending<SportEntry>{it.day}.thenByDescending{it.start})
}

internal data class SportTotals(val seconds:Long?,val meters:Double?,val kcal:Double?,val partial:Boolean) {
    fun label()="${durationText(seconds)}  •  ${km(meters)}\nAktivní výdej ${if(kcal!=null)"≈ " else ""}${energyUnits(kcal)}"+
        if(partial)"\nJen dostupné údaje • možné překryvy nesčítám." else ""
}

// Attribute a whole workout to its start date. Overlapping records are not
// evidence of additional expenditure. Never add steps or all-day energy here.
internal fun sportTotals(rows:List<SportEntry>):SportTotals {
    var partial=rows.any { it.distance?.partial!=false || it.energy?.partial!=false }
    var meters:Double?=null
    var kcal:Double?=null
    var seconds:Long?=null
    fun include(group:List<SportEntry>):Long {
        if(group.size>1) partial=true
        val chosen=group.maxBy { if(it.watch?.source==GARMIN_ORIGIN) 1 else 0 }
        chosen.distance?.let { meters=(meters ?: 0.0)+it.total }
        chosen.energy?.let { kcal=(kcal ?: 0.0)+it.total }
        return group.maxOf { it.seconds ?: 0L }
    }
    for(day in rows.groupBy { it.day }.values) {
        var sum=0L
        var end=Instant.MIN
        val group=mutableListOf<SportEntry>()
        for(row in day.filter { it.start!=null && it.end!=null }.sortedBy { it.start }) {
            if(group.isNotEmpty() && row.start!!>=end) { sum+=include(group);group.clear() }
            group+=row
            end=maxOf(end,row.end!!)
        }
        if(group.isNotEmpty()) sum+=include(group)
        val duration=maxOf(sum,day.filter { it.start==null }.mapNotNull { it.seconds }.maxOrNull() ?: 0)
        if(duration>0) seconds=(seconds ?: 0L)+duration
    }
    return SportTotals(seconds,meters,kcal,partial)
}

internal fun SportEntry.icon()=when {
    kind.contains("Chůze") || kind.contains("chůze") -> "🚶"
    kind.contains("cyklistika") || kind.contains("spinning") || kind.contains("Kolo") -> "🚲"
    kind.contains("Běh") || kind.contains("pás") -> "🏃"
    kind=="Plavání" -> "🏊"
    manual -> "✎"
    else -> "◆"
}

internal fun SportEntry.coaching(today:LocalDate):String = when {
    manual -> "Ruční záznam upřesňuje náročnost dne. Nepřidává minuty ani kalorie. Po náročném dni má přednost zotavení."
    day<today.minusDays(28) -> "Mimo 28denní tréninkový výhled. Záznam zůstává v historii."
    day<today.minusDays(7) -> "Patří do dlouhodobého přehledu. Nedávná zátěž a spánek mají větší váhu."
    seconds!=null && seconds>=3600 -> "Alespoň hodina pohybu. Po vyšší zátěži sleduj spánek, únavu a koleno před dalším náročným tréninkem."
    else -> "Pohyb patří do zátěže tohoto dne. Další plán zohledňuje i předchozí dny a regeneraci. Samotné kroky se nepřevádějí na další trénink."
}

internal fun List<SportEntry>.sportPeriod(date:LocalDate,period:Int):List<SportEntry> {
    val first=if(period==3) date.minusDays(29) else dashboardStart(date,period)
    val until=dashboardEnd(date,period)
    return filter { it.day>=first && it.day<until }
}
