package cz.parma.fit

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.*

/** Versioned, effective-dated records in the same encrypted archive as the diary. */
internal data class CoreProfile(
    val currentKg: Double, val targetKg: Double, val deadline: LocalDate, val age: Int,
    val height: Int, val male: Boolean, val activity: Int, val capacity: Int,
    val excluded: Set<PantryItem>, val manual: Int? = null,
    val kind: GoalKind = GoalKind.LOSE, val paused: Boolean = false, val rapidChange:Boolean = false,
    val customRestrictions:String = "", val phase:TrainingPhase? = null,
    val favorites:Set<PantryItem> = emptySet(),
    val dislikes:Set<PantryItem> = emptySet(),
    val enabledExtras:Set<PantryItem> = emptySet(),
    val foodRules:FoodRules = FoodRules(),
    val noExtras:Boolean = false
) {
    fun encode(): String {
        val fields=listOf(if(customRestrictions.isEmpty()) "1" else "2", currentKg, targetKg, deadline, age, height, male, activity,
        capacity, excluded.joinToString(","){it.name}, manual ?: "", kind.name, paused).joinToString("|")
        if (noExtras || foodRules!=FoodRules() || favorites.isNotEmpty() || dislikes.isNotEmpty() || enabledExtras.isNotEmpty()) {
            val preferences = listOf(favorites,dislikes,enabledExtras).joinToString("|") { set ->
                set.joinToString(",") { it.name }
            }
            if(noExtras) {
                require(enabledExtras.isEmpty())
                return "5"+fields.drop(1)+"|"+preferences+"|"+foodRules.encode(customRestrictions)
            }
            if(foodRules!=FoodRules()) return "4"+fields.drop(1)+"|"+preferences+"|"+foodRules.encode(customRestrictions)
            return "3" + fields.drop(1) + "|" + preferences + "|" + customRestrictions
        }
        return if(customRestrictions.isEmpty()) fields else fields+"|"+customRestrictions
    }

    fun error(date: LocalDate): String? = when {
        age !in 18..90 || height !in 130..220 -> "Výpočet je pro dospělé od 18 do 90 let s výškou 130–220 cm."
        listOf(currentKg,targetKg).any { it !in 40.0..300.0 || it / (height/100.0).pow(2) < 18.5 } ->
            "Zkontroluj hmotnosti. Při podváze řeš individuální plán s odborníkem."
        deadline <= date || deadline > date.plusYears(5) -> "Zvol budoucí datum maximálně pět let dopředu."
        activity !in 0..3 || capacity !in 0..60 -> "Zkontroluj aktivitu a délku tréninku (0–60 minut)."
        manual != null && manual !in 1..99999 -> "Oprav ruční příjem nebo zvol Automaticky podle cíle."
        kind == GoalKind.LOSE && targetKg >= currentKg || kind == GoalKind.GAIN && targetKg <= currentKg ||
            kind == GoalKind.MAINTAIN && targetKg != currentKg -> "Typ cíle a hmotnosti si odporují. Zvol automatický typ."
        else -> null
    }
}

internal fun effective(prefix:String, day:LocalDate, settings:Map<String,*>) =
    settings.keys.asSequence().filter { it.startsWith(prefix) }.mapNotNull {
        runCatching { LocalDate.parse(it.removePrefix(prefix)) }.getOrNull()
    }.filter { it<=day }.maxOrNull()

private fun readProfile(date:LocalDate, settings:Map<String,*>) = runCatching {
    val p = (settings["profile.$date"] as String).let { raw ->
        raw.split("|", limit=if (raw.startsWith("3|") || raw.startsWith("4|") || raw.startsWith("5|")) 17 else 14)
    }
    fun items(index:Int) = if (p.size!=17 || p[index].isEmpty()) emptySet()
        else p[index].split(",").map { PantryItem.valueOf(it) }.toSet()
    require((p.size==13 && p[0]=="1") || (p.size==14 && p[0]=="2" && p[13].isNotBlank()) || (p.size==17 && p[0] in setOf("3","4","5")))
    if(p[0]=="5") require(items(15).isEmpty())
    val rules=if(p[0]=="4" || p[0]=="5") FoodRules.decode(p[16]) else null
    CoreProfile(p[1].toDouble(),p[2].toDouble(),LocalDate.parse(p[3]),p[4].toInt(),p[5].toInt(),
        p[6].toBooleanStrict(),p[7].toInt(),p[8].toInt(),
        if(p[9].isEmpty()) emptySet() else p[9].split(",").map { PantryItem.valueOf(it) }.toSet(),
        p[10].takeIf { it.isNotBlank() }?.toInt(),GoalKind.valueOf(p[11]),p[12].toBooleanStrict(),
        foodRules=rules?.second ?: FoodRules(),customRestrictions=rules?.first ?: if (p.size==17) p[16] else p.getOrNull(13).orEmpty(),
        favorites=items(13), dislikes=items(14), enabledExtras=items(15), noExtras=p[0]=="5"
    ).also { require(it.error(date)==null) }
}.getOrNull()

private fun trendOn(day:LocalDate,start:LocalDate,settings:Map<String,*>):Pair<LocalDate,List<Double>>? {
    val date=effective("profileTrend.",day,settings)?.takeIf { it>start } ?: return null
    val values=(settings["profileTrend.$date"] as? String)?.split("|")
        ?.mapNotNull { it.toDoubleOrNull()?.takeIf { n -> n in 40.0..300.0 } }?.takeIf { it.size==2 } ?: return null
    return date to values
}

internal fun profileOn(day:LocalDate,settings:Map<String,*>):CoreProfile? {
    val start=effective("profile.",day,settings) ?: return null
    val raw=readProfile(start,settings) ?: return null
    val p=raw.copy(phase=programOn(day,start,settings)?.phase)
    val means=trendOn(day,start,settings)?.second ?: return p
    return p.copy(rapidChange=abs(means.last()-means.first())>means.last()*0.01)
}

internal data class EnergyPlan(val kcal:Int, val expenditure:Int, val protein:Int,
    val fat:Int, val carbs:Int, val projected:LocalDate?, val reason:String)

// Mifflin–St Jeor and a habitual activity factor. Garmin expenditure is not added a second time.
// 7700 kcal/kg is only a planning approximation. Never chase a missed deadline.
internal fun energyPlan(day:LocalDate,settings:Map<String,*>): EnergyPlan? {
    val start=effective("profile.",day,settings) ?: return null
    val p=readProfile(start,settings)?.takeUnless { it.paused } ?: return null
    val update=trendOn(day,start,settings)
    val trend=update?.second
    val reference=update?.first ?: start
    val kg=trend?.last() ?: p.currentKg
    val resting=p.restingKcal(kg)
    val program=programOn(day,start,settings)
    val adjusted=if(day>start && program==null) BudgetAdjustment.read(settings["budgetAdjustment.$day"]) else null
    val expenditure=(resting*p.activityFactor).roundToInt() + (adjusted?.kcal ?: 0)
    val days=ChronoUnit.DAYS.between(reference,p.deadline).coerceAtLeast(1)
    val gap=p.targetKg-kg
    val reached=gap*(p.targetKg-p.currentKg)<=0 || abs(gap)<0.2
    val rapid=trend!=null && abs(kg-trend.first())>kg*0.01
    val offset=when {
        reached || rapid || day>=p.deadline || program?.maintain==true -> 0
        else -> (gap*7700/days).roundToInt().coerceIn(-minOf(500,expenditure/5),300)
    }
    val requested=if(!rapid && !reached && day<p.deadline && p.manual==null && offset<0)
        program?.correction ?: 0 else 0
    val floor=maxOf(ceil(resting).toInt(),if(p.male) 1500 else 1200,expenditure-minOf(500,expenditure/5))
    val baseline=maxOf(expenditure+offset,floor)
    val auto=if(requested==0) baseline else maxOf(floor,minOf(expenditure,expenditure+offset+requested))
    val actual=auto-baseline
    val kcal=p.manual ?: auto
    val delta=kcal-expenditure
    val projected=if(!reached && delta*gap>0 && delta in -500..300 && day<p.deadline)
        reference.plusDays(ceil(abs(gap)*7700/abs(delta)).toLong()).takeIf { it>=day } else null
    val reason=when {
        p.manual!=null -> "Ruční příjem má přednost. Automatický odhad $auto kcal."
        rapid -> "Rychlá změna týdenního průměru. Ověř vážení, zatím bez deficitu."
        reached -> "Hmotnost je u cíle nebo za ním. Plán udržování."
        day>=p.deadline -> "Termín uplynul. Ověř váhu a nastav další cíl."
        program?.maintain==true -> "Týdenní kontrola pozastavila deficit. Ověř váhu a cíl."
        p.kind==GoalKind.LOSE && delta>=0 -> "Při minimálním příjmu nevychází deficit. Termín nelze odhadnout. Zvaž udržování a konzultaci s odborníkem."
        projected!=null && projected>p.deadline.plusDays(1) -> "Příliš krátký termín. Tempo je omezené."
        trend!=null -> "Přepočet podle týdenních průměrů vážení od ${reference.format(weightCalendarDate)}."
        else -> "Odhad podle profilu a obvyklé aktivity."
    }
    val detail=if(actual!=0) "$reason Týdenní korekce $actual kcal/den."
    else if(adjusted==null || p.manual!=null) reason else buildString {
        append(reason)
        append(" Výdej upraven o ${adjusted.kcal} kcal")
        if(adjusted.stepDays>=4) append(" podle kroků z Health Connect za ${adjusted.stepDays} dní")
        if(adjusted.intakeUsed) append(" se zohledněním 7 dní příjmu a trendu váhy")
        append(".")
    }
    val protein=minOf((1.4*p.targetKg).roundToInt(),(kcal*0.3/4).roundToInt())
    val fat=(kcal*0.3/9).roundToInt()
    val carbs=((kcal-4*protein-9*fat)/4.0).roundToInt().coerceAtLeast(0)
    return EnergyPlan(kcal,expenditure,protein,fat,carbs,projected,detail)
}

internal fun profileSummary(day:LocalDate,settings:Map<String,*>):String {
    val p=profileOn(day,settings) ?: return "Doplň profil a potvrď omezení potravin."
    val plan=energyPlan(day,settings) ?: return "Cíl pozastaven"
    return buildString {
        appendLine("${p.kind.label} • ${p.targetKg} kg do ${p.deadline.format(weightCalendarDate)}")
        appendLine((if(p.manual==null) "Automaticky podle cíle" else "Ručně")+" • ${plan.kcal} kcal • B ${plan.protein} g • S ${plan.carbs} g • T ${plan.fat} g")
        appendLine(plan.reason)
        appendLine(when(p.capacity) {
            0 -> "Výdrž není potvrzená. Cílová hodina je podmíněná."
            60 -> "Potvrzená výdrž 60 min • cíl 40 min kardia a 20 min síly."
            else -> "Výdrž v profilu • ${p.capacity} min. Pokud už bezpečně zvládáš více, uprav profil."
        })
        append("Výdej ≈ ${plan.expenditure} kcal/den")
        plan.projected?.let { append(" • orientační výhled ${it.format(weightCalendarDate)}") }
    }
}

// Use the same dated, smoothed weight as the energy budget. Do not edit saved goals.
internal fun trainingProfile(day:LocalDate, settings:Map<String,*>) : CoreProfile? {
    val profile = profileOn(day,settings) ?: return null
    val start = effective("profile.",day,settings) ?: return profile
    val average = trendOn(day,start,settings)?.second?.last() ?: return profile
    return profile.copy(currentKg=average)
}

// Reuse the same capped calculation as the diary, including the resting-energy floor.
internal fun CoreProfile.alternativeDeadline(day:LocalDate):LocalDate? {
    if(manual!=null || paused || kind!=GoalKind.LOSE || error(day)!=null) return null
    val plan=energyPlan(day,mapOf("profile.$day" to encode())) ?: return null
    return plan.projected?.takeIf { it>deadline.plusDays(1) && it<=day.plusYears(5) }
}
