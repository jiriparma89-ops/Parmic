package cz.parma.fit

import java.time.LocalDate

private fun projections(today:LocalDate, settings:Map<String,*>, kitchen:Map<String,*>,
    count:Int, workout:WorkoutMeal?, intake:Map<LocalDate,MealIntake?>): Map<LocalDate,Map<MealSlot,DinnerBatch>> {
    val shifts = checkedShifts(settings["shifts"])
    val days = (0 until count).map { today.plusDays(it.toLong()) }
    val empty = days.associateWith { emptyMap<MealSlot,DinnerBatch>() }
    if (profileOn(today,settings)==null) return empty
    val schedule = days.associateWith { shifts?.optString(it.toString()).orEmpty() }
    // A corrupt saved plan must not become a fabricated recipe or an automatic overwrite.
    val draft = try {
        WeekPlan(today,kitchen,intake[today],schedule,true,workout,horizon=count,datedIntake=intake,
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
    workout:WorkoutMeal?=null, intake:Map<LocalDate,MealIntake?> =
        MealIntake.period((0L..29L).map(today::plusDays),settings["foods"])) =
    projections(today,settings,kitchen,30,workout,intake)

internal fun plannedMeals(day:LocalDate, settings:Map<String,*>, kitchen:Map<String,*>,
    workout:WorkoutMeal?=null) = projections(day,settings,kitchen,1,workout,MealIntake.period(listOf(day),settings["foods"])).getValue(day)
