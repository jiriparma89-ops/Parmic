package cz.parma.fit

import java.time.LocalDate

private fun projections(today:LocalDate, settings:Map<String,*>, kitchen:Map<String,*>,
    count:Int, workout:WorkoutMeal?, intake:Map<LocalDate,MealIntake?>, training:Map<LocalDate,Int> = emptyMap(), issues:MutableMap<LocalDate,String>?=null): Map<LocalDate,Map<MealSlot,DinnerBatch>> {
    val shifts = checkedShifts(settings["shifts"])
    val days = (0 until count).map { today.plusDays(it.toLong()) }
    val empty = days.associateWith { emptyMap<MealSlot,DinnerBatch>() }
    if (profileOn(today,settings)==null) return empty
    val schedule = days.associateWith { shifts?.optString(it.toString()).orEmpty() }
    // A malformed saved portion must not suppress meals on unrelated dates.
    val stockError=PantryItem.entries.firstOrNull { item ->
        val raw=kitchen[item.name] ?: return@firstOrNull false
        raw !is Int || raw !in 0..100000
    }
    if(stockError!=null) {
        days.forEach { issues?.put(it,"Nelze ověřit zásobu • ${stockError.label}. Zkontroluj množství v zásobách.") }
        return empty
    }
    val bad=days.filter { date -> MealSlot.entries.any { slot ->
        val raw=kitchen[slot.key(date)] ?: return@any false
        raw !is String || runCatching { DinnerBatch.decode(raw) }.getOrNull()==null
    } }.toSet()
    bad.forEach { issues?.put(it,"Uložená porce je nečitelná. Ověř zálohu jídelníčku. Tento den zůstává beze změny.") }
    val inputs=if(bad.isEmpty()) kitchen else kitchen-bad.flatMap { date -> MealSlot.entries.map { it.key(date) } }.toSet()
    val verified=intake+bad.associateWith { null }
    // A corrupt saved plan must not become a fabricated recipe or an automatic overwrite.
    val draft = try {
        WeekPlan(today,inputs,verified[today],schedule,true,workout,horizon=count,datedIntake=verified,hasProfile=true,avoidDishes={profileOn(it,settings)?.avoidedDishes.orEmpty()},
            excluded={ profileOn(it,settings)?.blocked })
    } catch (_: IllegalArgumentException) {
        days.forEach { issues?.put(it,"Nelze načíst uložený jídelníček. Ověř zálohu.") }
        return empty
    }
    draft.length=count
    return draft.automaticMeals(settings,training)
}

internal fun monthMeals(today:LocalDate, settings:Map<String,*>, kitchen:Map<String,*>,
    workout:WorkoutMeal?=null, intake:Map<LocalDate,MealIntake?> =
        MealIntake.period((0L..30L).map(today::plusDays),settings["foods"]),
    training:Map<LocalDate,Int> = emptyMap(),count:Int=30,issues:MutableMap<LocalDate,String>?=null) =
    projections(today,settings,kitchen,count,workout,intake,training,issues)

internal fun plannedMeals(day:LocalDate, settings:Map<String,*>, kitchen:Map<String,*>,
    workout:WorkoutMeal?=null, minutes:Int=0) = projections(day,settings,kitchen,1,workout,MealIntake.period(listOf(day),settings["foods"]),mapOf(day to minutes)).getValue(day)

// A night-shift snack belongs to the new calendar day even while at yesterday's shift.
internal fun mealTimes(shift:String?, previous:String?): Map<MealSlot,java.time.LocalTime> {
    val hours = when (shift) {
        "R", "R2" -> listOf(5, 16, 12, 19)
        "SD" -> listOf(5, 14, 11, 18)
        "N", "N2" -> listOf(10, 17, 15, 21)
        else -> listOf(8, 15, 12, 19)
    }
    val afterNight = previous in setOf("N","N2")
    return MealSlot.entries.associateWith { slot ->
        val hour = when {
            afterNight && slot == MealSlot.SNACK -> 2
            afterNight && slot == MealSlot.BREAKFAST -> 12
            afterNight && slot == MealSlot.LUNCH -> 15
            else -> hours[slot.diaryIndex]
        }
        java.time.LocalTime.of(hour,0)
    }
}

internal fun stockExpiry(kitchen: Map<String,*>) = PantryItem.entries.mapNotNull { item ->
    val value = kitchen["expires.${item.name}"] ?: return@mapNotNull null
    // Do not count unparseable stock as usable.
    item to (runCatching { LocalDate.parse(value.toString()) }.getOrNull() ?: LocalDate.MIN)
}.toMap()

// Reserve earlier meals first. The same allocation supplies the calendar detail and the cart.
internal class PantryAllocation(stock:Map<PantryItem,Int>,private val expires:Map<PantryItem,LocalDate>) {
    private val available=stock.toMutableMap()
    fun reserve(date:LocalDate,batch:DinnerBatch):Map<PantryItem,Int> = buildMap {
        for ((item,grams) in batch.perPlate) {
            val left = if (date > (expires[item] ?: LocalDate.MAX)) 0 else available[item] ?: 0
            val balance = left - grams * batch.portions
            available[item] = balance.coerceAtLeast(0)
            if (balance < 0) put(item,-balance)
        }
    }
}

internal fun datedShopping(days: Map<LocalDate,List<DinnerBatch>>, stock: Map<PantryItem,Int>,
    expires: Map<PantryItem,LocalDate>): Map<PantryItem,Int> {
    val pantry=PantryAllocation(stock,expires)
    val missing=mutableMapOf<PantryItem,Int>()
    for ((date,batches) in days.toSortedMap()) for(batch in batches)
        pantry.reserve(date,batch).forEach { (item,g) -> missing[item]=(missing[item] ?: 0)+g }
    return missing
}

internal fun mealProblem(date:LocalDate, settings:Map<String,*>, intake:MealIntake?, issue:String?):String {
    val profile=profileOn(date,settings) ?: return "Chybí platný profil. Potvrď cíl a omezení v profilu."
    val unknown=profile.medical.unknown
    if(unknown.isNotEmpty()) return "Neověřené omezení • ${unknown.joinToString()}. Ověř název v profilu. Alergii ponech, dokud není složení ověřené."
    if(issue!=null) return issue
    if(intake==null) return "Nelze určit příjem. Ve Stravě zkontroluj data a kalorie záznamů včetně starších dní."
    val goal=energyPlan(date,settings) ?: return "Chybí energetický rozpočet. Ověř cíl a termín v profilu."
    val left=goal.kcal-intake.kcal
    return when {
        left<=0 -> "Denní rozpočet už pokrývají zapsaná jídla."
        intake.recorded.containsAll(MealSlot.entries) -> "Všechna čtyři jídla jsou už zapsána."
        profile.blocked.size==PantryItem.entries.size -> "Omezení vylučují všechny suroviny. Zkontroluj preference v profilu."
        else -> "Pro zbývajících $left kcal a zadaná omezení není vhodná porce. Zkontroluj povolené suroviny v profilu."
    }
}
