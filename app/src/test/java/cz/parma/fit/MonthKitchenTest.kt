package cz.parma.fit

import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.*
import org.junit.Test

class MonthKitchenTest {
    private val today = LocalDate.of(2026,12,30)
    private val tomorrow = today.plusDays(1)

    @Test fun expiryAppliesToCookedPortionsAcrossDatesWithoutChangingInventory() {
        val batch = DinnerBatch(Dinner.EGG_ROLL,2)
        val dates = mapOf(tomorrow to listOf(batch), today to listOf(batch))
        val stock = batch.perPlate.mapValues { it.value*4 }
        val missing = datedShopping(dates,stock,stockExpiry(mapOf("expires.EGG" to today.toString())))
        assertEquals(mapOf(PantryItem.EGG to 130),missing)
        assertEquals(260,stock[PantryItem.EGG])
    }

    @Test fun shiftTimesIncludeSnackAfterMidnight() {
        assertEquals(LocalTime.of(2,0),mealTimes("V","N2")[MealSlot.SNACK])
        assertEquals(LocalTime.of(5,0),mealTimes("R","V")[MealSlot.BREAKFAST])
        assertEquals(LocalTime.of(21,0),mealTimes("N","V")[MealSlot.DINNER])
    }

    @Test fun thirtyDayDraftUsesNewGoalsAndDatedExclusions() {
        val inputs=mapOf("monthDays" to "30","expires.YOGURT" to today.toString(),"YOGURT" to 900)
        val plan=WeekPlan(today,inputs,withSnack=true,horizon=30,excluded={setOf(PantryItem.YOGURT)})
        val result=plan.proposePeriod { DailyGoal(GoalKind.MAINTAIN,if(it==today) 1900 else 2100) }
        assertEquals(30,result.changes.size)
        assertFalse(PantryItem.YOGURT in result.missing)
        for ((day,food) in result.changes) {
            assertEquals(4,food.size)
            assertTrue(food.values.sumOf { it.kcal } <= if(day==today) 1900 else 2100)
        }
    }
}
