package cz.parma.fit

import org.json.JSONObject
import java.time.LocalDate
import java.util.Locale
import kotlin.math.*

internal enum class TrainingPhase(val label:String,val aim:String) {
    BASE("Základ","Udrž pravidelný pohyb a nacvič techniku. Při hodinové sestavě lehké kardio a intervaly 20/40 s."),
    CARDIO("Vytrvalost","Při dobré regeneraci čtyři úseky po 2–5 min v hovorném tempu podle dosavadní zátěže. Síla zůstane na 20/40 s."),
    STRENGTH("Síla","Kardio zvolna. Při dobré regeneraci přejdi na 25 s cviku a 35 s pauzy, bez přidávání odporu."),
    RECOVERY("Odlehčení","Zvolni, nech delší pauzy a vynech náročné intervaly. Při bolesti či únavě odpočívej.")
}

internal data class ProgramWeek(val from:LocalDate,val phase:TrainingPhase,val correction:Int,val report:String,val maintain:Boolean=false) {
    val until:LocalDate get()=from.plusDays(6)
    fun encode()=JSONObject().put("phase",phase.name).put("delta",correction).put("report",report).put("maintain",maintain).toString()
}

internal fun programOn(day:LocalDate,start:LocalDate,settings:Map<String,*>):ProgramWeek? {
    val from=effective("program.",day,settings)?.takeIf { it>start && it>=day.minusDays(6) } ?: return null
    return runCatching {
        val raw=JSONObject(settings["program.$from"] as String)
        ProgramWeek(from,TrainingPhase.valueOf(raw.getString("phase")),
            raw.getInt("delta").also { require(it in -75..100) },raw.getString("report"),raw.optBoolean("maintain",false))
    }.getOrNull()
}

internal fun programReview(today:LocalDate,settings:Map<String,*>,guided:Map<String,*>,
    weights:Map<LocalDate,Double>,history:PersonalHistory):ProgramWeek? {
    val start=effective("profile.",today,settings) ?: return null
    val p=profileOn(today,settings)?.takeIf { !it.paused && it.kind==GoalKind.LOSE } ?: return null
    if(today<start.plusDays(7) || programOn(today,start,settings)!=null) return null
    val days=(1L..21L).map(today::minusDays)
    val week=days.take(7)
    val prior=days.drop(7).take(7)
    val diary=MealIntake.period(days,settings["foods"])
    val plans=days.associateWith { energyPlan(it,settings) }
    fun mean(dates:List<LocalDate>)=dates.mapNotNull { weights[it]?.takeIf { v->v in 40.0..300.0 } }
        .takeIf { it.size>=3 }?.average()
    fun steps(dates:List<LocalDate>)=dates.mapNotNull { history.steps[it]?.takeIf { n->n>0 } }
        .takeIf { it.size>=5 }?.average()
    fun difference(dates:List<LocalDate>):Double? {
        val deltas=dates.mapNotNull { date ->
            val total=diary[date]?.takeIf { it.recorded.size>=3 }?.kcal ?: return@mapNotNull null
            val goal=plans[date]?.kcal ?: return@mapNotNull null
            if (total.toDouble() !in goal*0.65..goal*1.6) null else total-goal
        }
        return deltas.takeIf { it.size==7 }?.average()
    }
    val now=mean(week)
    val before=mean(prior)
    val older=mean(days.drop(14))
    val lost=if(now!=null && before!=null) before-now else null
    val expected=week.mapNotNull { plans[it]?.let { e -> e.expenditure-e.kcal } }
        .takeIf { it.size==7 }?.sum()?.div(7700.0)
    val slow=lost!=null && expected!=null && expected>=0.1 && lost<expected*0.5
    val repeated=slow && older!=null && before!=null && start<=days.last() &&
        older-before < 0.05 && lost!! < 0.05
    val rapid=lost!=null && abs(lost)>now!!*0.01
    val food=difference(week)
    val movement=steps(week)
    val oldMovement=steps(prior)
    val less=movement!=null && oldMovement!=null && movement<oldMovement*0.8
    val nights=week.mapNotNull { history.sleep[it]?.takeIf { n->n in 1..1440 } }
    val debt=nights.count { it<360 }>=2 || nights.size>=4 && nights.average()<420
    val completions=recentCompletions(today) { guided[it] as? String }
    val sessions=completions.filter { it.day in week }
    // A watch and the timer may describe the same workout. A daily maximum
    // is a lower bound, never a sum or an estimate for missing days.
    fun observed(dates:List<LocalDate>)=dates.mapNotNull { date ->
        listOfNotNull(history.minutes[date]?.takeIf { it in 1..1440 },
            completions.firstOrNull { it.day==date }?.minutes?.toLong()).maxOrNull()
    }
    val currentLoad=observed(week)
    val previousLoad=observed(prior)
    val surge=currentLoad.size>=3 && previousLoad.size>=3 &&
        currentLoad.sum()>=previousLoad.sum()+60 && currentLoad.sum()>previousLoad.sum()*1.35
    val reduced=currentLoad.size>=2 && previousLoad.size>=3 &&
        currentLoad.sum()+60<=previousLoad.sum() && currentLoad.sum()<previousLoad.sum()*0.7
    // A recorded walk can be the only workout. Never infer one from steps or
    // credit calories for it. Ignore incidental short entries on their own.
    val recorded=week.mapNotNull { history.minutes[it]?.takeIf { minutes -> minutes in 1..1440 } }
    val fuelLow=food!=null && food < -150 &&
        (sessions.any { !it.recovery } || recorded.any { it>=30 })
    val outlook=if(older!=null && before!=null && now!=null && start<=days.last() &&
        !rapid && !p.rapidChange && now>p.targetKg && today<p.deadline &&
        older-before in 0.05..(before*0.01) && before-now in 0.05..(now*0.01)) {
        // Two consecutive changes in rolling weekly averages, capped by the
        // same energy deficit ceiling as the budget. Do not edit the deadline.
        val rate=minOf((older-now)/2,500.0*7/7700)
        today.plusDays(ceil((now-p.targetKg)*7/rate).toLong()).takeIf { it<=today.plusYears(5) }
    } else null
    val hard=sessions.any { it.rating==Effort.HARD }
    val symptoms=week.any { settings["response.$it"] in setOf("TIRED","LOW") ||
        settings["response.$it.energy"]=="LOW" || settings["response.$it.knee"]=="PAIN" }
    val previous=programOn(today.minusDays(1),start,settings)?.phase
    val warning=history.weekWarning(today,settings)
    val tired=surge || fuelLow || warning!=null || debt || hard || symptoms || rapid || p.rapidChange
    val ready=sessions.count { !it.recovery && it.mix!=null && it.rating in setOf(Effort.RIGHT,Effort.EASY) }>=2 &&
        nights.size>=4 && !tired && !reduced && !less
    val phase=when {
        tired || previous==TrainingPhase.STRENGTH -> TrainingPhase.RECOVERY
        !ready || previous==TrainingPhase.RECOVERY -> TrainingPhase.BASE
        previous==TrainingPhase.CARDIO -> TrainingPhase.STRENGTH
        else -> TrainingPhase.CARDIO
    }
    val atGoal=now!=null && now<=p.targetKg || today>=p.deadline
    val observation=when {
        atGoal -> "Ověř aktuální váhu a termín cíle."
        rapid || p.rapidChange -> "Rychlá změna váhy. Ověř měření, deficit nezvyšuj."
        fuelLow -> "Při zaznamenaném pohybu je týdenní příjem podle zápisů pod plánem. Ověř úplnost zápisů a doplň plánované porce. Zatím zvolni."
        lost==null -> "Pro srovnání potřebuju aspoň tři vážení v každém ze dvou týdnů."
        food!=null && food>100 && slow -> "Zapsaný příjem je nad cílem. Zkus nejdřív porce z jídelníčku."
        surge -> "Zaznamenaný objem pohybu výrazně vzrostl. Zvolni a nepřidávej další intervaly."
        reduced -> "V záznamech je méně minut pohybu. Ověř synchronizaci, zatím nezvyšuji zátěž ani deficit."
        less -> "Pohybu ubylo. Pokud se cítíš dobře, vrať se k obvyklé chůzi."
        tired -> "Dej přednost regeneraci před snížením příjmu."
        food==null -> "Příjem za celý týden nelze ověřit. Zkontroluj zápisy včetně svačin."
        slow -> "Pokles je pomalejší než odhad. Ověř gramáže a podmínky vážení."
        else -> "Pokračuj podle plánu a sleduj další týden."
    }
    // Never stack corrections, trade a workout for food, or react to a single weigh-in.
    val delta=when {
        p.manual!=null || atGoal || rapid || p.rapidChange || food==null || abs(food)>75 -> 0
        lost!=null && expected!=null && lost>expected+0.2 && expected>0 -> 100
        repeated && !tired && !less && !reduced && phase==TrainingPhase.BASE && movement!=null &&
            oldMovement!=null && nights.size>=5 && abs(difference(prior) ?: 999.0)<=75 -> -75
        else -> 0
    }
    fun kg(n:Double)=String.format(Locale.forLanguageTag("cs-CZ"),"%.2f",n)
    val report=buildString {
        appendLine("Posledních 7 uzavřených dní do ${week.first().format(weightCalendarDate)}")
        if(lost!=null) appendLine("Týdenní průměry ${kg(before!!)} → ${kg(now!!)} kg • změna ${kg(-lost)} kg")
        if(expected!=null) appendLine("Orientační změna podle rozpočtu ${kg(-expected)} kg")
        if(outlook!=null) {
            appendLine("Při tempu posledních tří týdenních průměrů vychází cíl přibližně na ${outlook.format(weightCalendarDate)}.")
            if(outlook>p.deadline.plusWeeks(1)) appendLine("Zvaž posunutí termínu. Rozdíl nedoháněj dalším omezením jídla.")
        } else if(!atGoal) appendLine("Pro výhled podle váhy potřebuji tři týdenní průměry se souvislým mírným poklesem.")
        fun volume(values:List<Long>)=if(values.isEmpty()) "bez údajů" else "alespoň ${values.sum()} min (${values.size} dní)"
        appendLine("Pohyb z obou zdrojů • ${volume(previousLoad)} → ${volume(currentLoad)}. Za den beru vyšší záznam.")
        if(food!=null) {
            val budget=week.mapNotNull { plans[it]?.kcal }.average()
            appendLine("Průměr za den • zapsáno ${(budget+food).roundToInt()} kcal • plán ${budget.roundToInt()} kcal")
        }
        else appendLine("Příjem • neúplné nebo neověřené zápisy")
        if(movement!=null && oldMovement!=null) appendLine("Kroky/den • ${oldMovement.roundToInt()} → ${movement.roundToInt()}")
        else appendLine("Kroky • málo dní ke srovnání")
        val workouts=sessions.filterNot { it.recovery }
        appendLine("Tréninky v Parmicu • ${workouts.size}×, ${workouts.sumOf { it.minutes }} min")
        val recovery=sessions.filter { it.recovery }
        if(recovery.isNotEmpty()) appendLine("Aktivní regenerace • ${recovery.size}×, ${recovery.sumOf { it.minutes }} min")
        if(recorded.isNotEmpty()) appendLine("Health Connect • ${recorded.sum()} min v ${recorded.size} dnech se záznamy. K Parmicu je nepřičítám.")
        appendLine("Spánek • "+if(nights.isEmpty()) "bez měření" else "${nights.size} nocí, průměr ${nights.average().roundToInt()} min")
        if(warning!=null) appendLine(warning)
        else if(debt) appendLine("Opakovaný krátký spánek.")
        if(hard || symptoms) appendLine("Hlášená únava, bolest nebo příliš těžký trénink.")
        appendLine("\n$observation Příčinu nelze z údajů určit s jistotou.")
        appendLine(when {
            p.manual!=null -> "Ruční příjem ponechávám."
            delta!=0 -> "Navržená korekce $delta kcal/den v mezích rozpočtu."
            else -> "Bez další týdenní korekce příjmu."
        })
        if(!ready && !tired && !reduced && !less) append("Pro zvýšení zátěže potřebuji dvě zvládnuté a ohodnocené kombinace a aspoň čtyři noci.")
        if(!tired && previous==TrainingPhase.STRENGTH) append("Po silovém týdnu zařazuji plánované odlehčení.")
    }
    return ProgramWeek(today,phase,delta,report.trim(),rapid || p.rapidChange || atGoal)
}

// A projection describes priorities, never credits an uncompleted week.
internal fun phaseOutlook(phase:TrainingPhase):List<TrainingPhase> {
    val phases=TrainingPhase.entries
    return (0..3).map { phases[(phase.ordinal+it)%phases.size] }
}
