package cz.parma.fit

import java.time.LocalDate

private fun projections(today:LocalDate, settings:Map<String,*>, kitchen:Map<String,*>,
    count:Int, workout:WorkoutMeal?, intake:Map<LocalDate,MealIntake?>, training:Map<LocalDate,Int> = emptyMap()): Map<LocalDate,Map<MealSlot,DinnerBatch>> {
    val shifts = checkedShifts(settings["shifts"])
    val days = (0 until count).map { today.plusDays(it.toLong()) }
    val empty = days.associateWith { emptyMap<MealSlot,DinnerBatch>() }
    if (profileOn(today,settings)==null) return empty
    val schedule = days.associateWith { shifts?.optString(it.toString()).orEmpty() }
    // A corrupt saved plan must not become a fabricated recipe or an automatic overwrite.
    val draft = try {
        WeekPlan(today,kitchen,intake[today],schedule,true,workout,horizon=count,datedIntake=intake,hasProfile=true,
            excluded={ profileOn(it,settings)?.blocked })
    } catch (_: IllegalArgumentException) {
        return empty
    } catch (_: ClassCastException) {
        return empty
    }
    draft.length=count
    return draft.automaticMeals(settings,training)
}

internal fun monthMeals(today:LocalDate, settings:Map<String,*>, kitchen:Map<String,*>,
    workout:WorkoutMeal?=null, intake:Map<LocalDate,MealIntake?> =
        MealIntake.period((0L..29L).map(today::plusDays),settings["foods"]),
    training:Map<LocalDate,Int> = emptyMap(),count:Int=30) =
    projections(today,settings,kitchen,count,workout,intake,training)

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

internal fun datedShopping(days: Map<LocalDate,List<DinnerBatch>>, stock: Map<PantryItem,Int>,
    expires: Map<PantryItem,LocalDate>): Map<PantryItem,Int> {
    val available = stock.toMutableMap()
    val missing = mutableMapOf<PantryItem,Int>()
    for ((date, batches) in days.toSortedMap()) for (batch in batches) {
        for ((item,grams) in batch.perPlate) {
            val left = if (date > (expires[item] ?: LocalDate.MAX)) 0 else available[item] ?: 0
            val balance = left - grams * batch.portions
            available[item] = balance.coerceAtLeast(0)
            if (balance < 0) missing[item] = (missing[item] ?: 0) - balance
        }
    }
    return missing
}
