package cz.parma.fit

import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.*
import org.junit.Test

class MonthMealsTest {
    private val today=LocalDate.of(2026,12,26)
    private val next=today.plusDays(1)
    private val excluded=setOf(PantryItem.YOGURT,PantryItem.EGG,PantryItem.RYE,PantryItem.OATS)
    private val profile=CoreProfile(95.0,85.0,today.plusDays(200),40,180,true,1,60,excluded)
    private val settings=mapOf("profile.$today" to profile.encode(),
        "shifts" to """{"$today":"R2","$next":"R"}""")
    private val saved=mapOf(MealSlot.LUNCH.key(today) to DinnerBatch(Dinner.EGG_SALAD).encode())

    @Test fun noUncheckedMealsBeforeConfirmationOrWithCorruptOrImpossibleExclusions() {
        for (invalid in listOf(emptyMap(),settings+("profile.$today" to "bad"),
                settings+("profile.$today" to profile.copy(excluded=PantryItem.entries.toSet()).encode()))) {
            assertTrue(monthMeals(today,invalid,saved).values.all { it.isEmpty() })
        }
        assertFalse(DinnerBatch(Dinner.SALAD).allowedFor(null))
    }

    @Test fun sharedGoalThroughNewYearIncludesOnlyRemainingMealsAndNoForbiddenIngredients() {
        val diary=settings+("foods" to """[{"day":"$today","meal":"Snídaně","kcal":500}]""")
        val workout=WorkoutMeal(MealSlot.LUNCH,LocalTime.NOON,true)
        val calendar=monthMeals(today,diary,saved,workout)
        assertEquals(30,calendar.size)
        assertEquals(today.plusDays(29),calendar.keys.last())
        assertEquals(plannedMeals(today,diary,saved,workout),calendar.getValue(today))
        for ((date,meals) in calendar) {
            assertEquals(if(date==today) 3 else 4,meals.size)
            assertTrue(meals.values.all { it.allowedFor(excluded) })
            val eaten=if(date==today) 500 else 0
            assertTrue(meals.values.sumOf { it.kcal }+eaten <= DailyGoal.on(date,diary)!!.kcal!!)
        }
        assertFalse(MealSlot.BREAKFAST in calendar.getValue(today))
        assertEquals(Dinner.EGG_SALAD,DinnerBatch.decode(saved.values.single())!!.dish)
    }

    @Test fun restrictionsApplyToSavedBatchesSwapsSharedBoxesAndShopping() {
        val shifts=mapOf(today to "R2",next to "R")
        val plan=WeekPlan(today,saved,shifts=shifts,withSnack=true,excluded={excluded})
        val goal=DailyGoal(GoalKind.LOSE,2300)
        val slot=MealSlot.LUNCH
        assertTrue(slot.key(today) in plan.blocked)
        assertTrue(plan.replacementOptions(today,slot,goal).all { it.first.allowedFor(excluded) })
        assertTrue(plan.missing().keys.none { it in excluded })
        val prep=plan.shiftPrep(shifts){goal}!!
        assertTrue(prep.boxes.values.all { it.allowedFor(excluded) })
        assertTrue(prep.missing.keys.none { it in excluded })
        val bad=DinnerBatch(Dinner.EGG_SALAD)
        assertThrows(IllegalArgumentException::class.java){ plan.missingAfterSwap(today,slot,bad) }
        plan[today][slot]=bad
        assertNull(plan.nextDayBatch(today,slot))
        assertTrue(plan.missing().keys.none { it in excluded })
        assertThrows(IllegalArgumentException::class.java){ plan.savedMeals() }
    }

    @Test fun nextDayRestrictionBlocksCopyAndCannotChangeToday() {
        val tomorrow=settings+("profile.$next" to profile.copy(excluded=PantryItem.entries.toSet()).encode())
        val calendar=monthMeals(today,tomorrow,saved)
        assertEquals(plannedMeals(today,settings,saved),calendar.getValue(today))
        assertTrue(calendar.getValue(next).isEmpty())
        val plan=WeekPlan(today,saved,excluded={ if(it==today) emptySet() else excluded })
        assertNull(plan.nextDayBatch(today,MealSlot.LUNCH))
    }
}
