package cz.parma.fit

import java.time.LocalDate

private fun projections(today:LocalDate, settings:Map<String,*>, kitchen:Map<String,*>,
    count:Int, workout:WorkoutMeal?): Map<LocalDate,Map<MealSlot,DinnerBatch>> {
    val shifts = checkedShifts(settings["shifts"])
    val days = (0 until count).map { today.plusDays(it.toLong()) }
    val empty = days.associateWith { emptyMap<MealSlot,DinnerBatch>() }
    if (profileOn(today,settings)==null) return empty
    val intake = MealIntake.read(today,settings["foods"],withSnack=true)
    val schedule = days.associateWith { shifts?.optString(it.toString()).orEmpty() }
    // A corrupt saved plan must not become a fabricated recipe or an automatic overwrite.
    val draft = try {
        WeekPlan(today,kitchen,intake,schedule,true,workout,horizon=count,
            excluded={ profileOn(it,settings)?.excluded })
    } catch (_: IllegalArgumentException) {
        return empty
    } catch (_: ClassCastException) {
        return empty
    }
    draft.length=count
    return draft.automaticMeals(settings)
}

internal fun monthMeals(today:LocalDate, settings:Map<String,*>, kitchen:Map<String,*>,
    workout:WorkoutMeal?=null) = projections(today,settings,kitchen,30,workout)

internal fun plannedMeals(day:LocalDate, settings:Map<String,*>, kitchen:Map<String,*>,
    workout:WorkoutMeal?=null) = projections(day,settings,kitchen,1,workout).getValue(day)
