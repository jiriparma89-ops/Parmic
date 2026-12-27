package cz.parma.fit

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

internal data class DailyAgenda(val headline: String, val detail: String, val events: List<Pair<String,String>> = emptyList())

// A read-only view of the same recommendation as TodayCard. A changed schedule
// must never create a second workout, a food record, or extra calories.
internal fun dailyAgenda(day: LocalDate, now: LocalTime, shift: String, previous: String,
    result: CoachResult, activity: CoachActivity?, prefs: Map<String,*>, guided: Map<String,*>,
    busy: Boolean, steps: Long?, available: Int?, kitchen: Map<String,*> = emptyMap<String,String>(),
    zone: ZoneId = ZoneId.systemDefault(), legacyMeals: Boolean = true): DailyAgenda {
    val clock = DateTimeFormatter.ofPattern("HH:mm")
    val moment = day.atTime(now)
    val night = shift in setOf("N","N2")
    val afterNight = previous in setOf("N","N2")
    val atWork = afterNight && now.hour < 6
    val garden = day.monthValue in 4..10
    val bedtime = (prefs["coachBedtime"] as? String)?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }
        ?.takeIf { it >= moment && it <= moment.plusDays(1) }
    val running = "running" in guided
    val done = guided["done"] == day.toString() || "completed.$day" in guided
    val lost = guided["observedDay"] == day.toString() && result.importText.isEmpty()
    val sessions = activity?.records.orEmpty().filter { it.completed }.map { it.session }
    val minutes = activityMinutes(sessions,day.atStartOfDay(zone).toInstant(),moment.atZone(zone).toInstant(),
        zone,moment.atZone(zone).toInstant())[day]
    val symptoms = listOfNotNull(
        "bolest kolene".takeIf { prefs["coachPainDay"] == day.toString() },
        "únava".takeIf { prefs["coachFatigueDay"] == day.toString() },
        "málo energie".takeIf { prefs["coachLowEnergyDay"] == day.toString() }
    )
    val training = when {
        running -> "Rozjetý trénink zůstává beze změny."
        done -> "Trénink v Parmicu je hotový. Další nepřidávám."
        atWork -> "Noční běží do 06:00. Po návratu domů dej přednost spánku."
        afterNight -> "Po noční dej přednost spánku."
        night -> "Před noční šetři síly, dnes bez dalšího tréninku."
        lost -> "Před dalším cvičením ověř dříve načtenou aktivitu."
        result.plan.steps.isEmpty() -> result.plan.title
        available != null && result.plan.totalSeconds > available * 60L -> "Do volného času se plán nevejde. Odpočívej."
        else -> result.plan.title
    }
    val evening = now.hour >= 18
    val headline = when {
        running || done || afterNight || night || lost -> training
        busy -> "Dnes máš fyzicky náročný den. Nech si rezervu na zotavení."
        symptoms.isNotEmpty() -> "Dnes zvolni • " + symptoms.joinToString()
        evening && minutes != null -> "Dnes máš za sebou $minutes min pohybu podle Health Connect."
        else -> training
    }
    val goal = DailyGoal.on(day,prefs)
    val food = MealIntake.read(day,prefs["foods"],withSnack = true)
    val logged = food?.recorded.orEmpty()
    val suggestions = if (legacyMeals && goal?.kcal != null && food != null && MealSlot.entries.none { it.key(day) in kitchen }) runCatching {
        val recent = workoutMeal(day,moment.atZone(zone).toInstant(),zone,shift,guided,activity,food,prefs["foods"])
        WeekPlan(day,kitchen,food,mapOf(day to shift),true,recent).suggest(day,goal)
    }.getOrNull() else null
    val events = mutableListOf<Pair<String,String>>()
    when {
        atWork -> events.add("00:00" to "Noční do 06:00")
        night -> events.add("18:00" to "Noční směna")
        shift in setOf("R","R2","SD") -> events.add("06:00" to "Začátek směny")
    }
    val detail = buildString {
        appendLine(when (shift) {
            "R","R2" -> "Ranní • 06:00–18:00"
            "SD" -> "Krátká směna • 06:00–14:00"
            "N","N2" -> "Noční • 18:00–06:00 další den"
            "D" -> "Dovolená"
            "V" -> "Volno"
            else -> "Směna není zadaná"
        })
        goal?.let { appendLine(it.kind.label + (it.kcal?.let { target -> " • cíl $target kcal" } ?: "")) }
        appendLine()
        appendLine("POHYB A ODPOČINEK")
        appendLine(training)
        if (!running && !done && !lost && !afterNight && !night) {
            trainingWindow(day,now,shift,result.plan,available)?.let {
                appendLine(it)
                val start=day.atTime(trainingStart(shift,now))
                events.add(start.format(clock) to "Trénink")
                val end=start.plusSeconds(result.plan.totalSeconds.toLong())
                if(end.toLocalDate()==day) events.add(end.format(clock) to "Odpočinek")
            }
            available?.let { appendLine("Čas na cvičení • $it min") }
            result.explanation?.let { appendLine(it) }
        }
        appendLine(when {
            afterNight -> "Po návratu domů spi podle potřeby. První jídlo přizpůsob probuzení."
            night -> "Před odchodem si nech kolem 15:00 prostor na odpočinek."
            busy -> "Po námaze si nech čas na oddech. Zbytek dne není potřeba dohánět."
            shift in setOf("R","R2") -> "Po 18:00 nejdřív oddech po směně."
            shift == "SD" -> "Po 14:00 nejdřív oddech po směně."
            garden -> "Pokud tě čeká zahrada, po obědě nech prostor na oddech."
            else -> "V zimním režimu využij denní světlo a po obědě si odpočiň."
        })
        bedtime?.let {
            if(it.toLocalDate()==day) events.add(it.format(clock) to "Spánek")
            appendLine("Plánovaný spánek • " + (if (it.toLocalDate() > day) "zítra " else "") + it.format(clock))
        }
        appendLine()
        appendLine("JÍDLA • orientační časy, nic nedoháněj")
        if (!legacyMeals) appendLine("Osobní návrhy a přesné časy najdeš v jídelníčku po potvrzení omezení.")
        if (legacyMeals && atWork && MealSlot.SNACK !in logged)
            appendLine("Noční stále běží do 06:00. Návrh svačiny najdeš u přidání jídla. Záznam patří ke skutečnému datu.")
        val times = when {
            atWork -> listOf("Po probuzení","Do 06:00 v práci","Podle probuzení",if (night) "17:00" else "18:30")
            afterNight && night -> listOf("Po probuzení","22:00 do práce","Odpoledne","17:00")
            afterNight -> listOf("Po probuzení","Odpoledne","Podle probuzení","18:30")
            night -> listOf("08:00","22:00 do práce","12:30","17:00")
            shift in setOf("R","R2") -> listOf("05:15","09:00 do práce","12:30 do práce","19:45")
            shift == "SD" -> listOf("05:15","09:00 do práce","12:00 do práce","18:30")
            else -> listOf("08:00","11:15","13:00","18:30")
        }
        val ordered = if (night) listOf(MealSlot.BREAKFAST,MealSlot.LUNCH,MealSlot.DINNER,MealSlot.SNACK)
            else MealSlot.entries
        if (legacyMeals) for (slot in ordered) {
            val dish = (kitchen[slot.key(day)] as? String)?.let { DinnerBatch.decode(it) }
            val proposal = suggestions?.get(slot)
            val text = when {
                slot in logged -> "zapsáno"
                food == null -> "deník nelze ověřit"
                proposal != null -> times[slot.ordinal] + " • návrh " + proposal.dish.label +
                    " • " + proposal.perPlate.values.sum() + " g ≈ " + proposal.kcal + " kcal"
                else -> times[slot.ordinal] + (dish?.let { " • ${it.dish.label}" } ?: "")
            }
            if(slot !in logged && food!=null) events.add(times[slot.ordinal] to slot.label)
            appendLine("${slot.label} • $text")
        }
        appendLine()
        appendLine(if (evening) "VEČERNÍ SOUHRN" else "DNES ZATÍM")
        appendLine("Kroky • " + (steps?.takeIf { it >= 0 }?.toString() ?: "bez měření"))
        appendLine("Aktivity v Health Connect • " + when {
            minutes != null -> "$minutes min • " + sessions.map { it.label }.distinct().joinToString()
            activity?.activityKnown == true -> "bez dokončeného záznamu"
            else -> "data nedostupná"
        })
        appendLine("Jídlo • " + when {
            food == null -> "deník nelze ověřit"
            food.kcal == 0 && logged.isEmpty() -> "bez záznamu"
            else -> "zapsáno ${food.kcal} kcal"
        })
        appendLine(sleepLine(activity?.sleep,false))
        if (symptoms.isNotEmpty()) appendLine("Hlášení • " + symptoms.joinToString())
        if (!running && !done && !lost && result.readiness.isNotBlank()) appendLine(result.readiness)
        if (evening) {
            appendLine()
            appendLine("ZÍTRA")
            append(when {
                night -> "Po noční bude mít přednost spánek."
                symptoms.isNotEmpty() || busy -> "Pokud únava či bolest přetrvá, dej přednost odpočinku."
                minutes != null || done -> "Dnešní zátěž může zkrátit další trénink. Rozhodne i spánek a ranní stav."
                else -> "Plán upřesním podle směny a spánku. Chybějící údaje neznamenají volný den."
            })
        }
    }
    return DailyAgenda(headline,detail.trimEnd(),events.sortedBy {
        runCatching { LocalTime.parse(it.first.take(5)) }.getOrNull() ?: LocalTime.MAX
    })
}
