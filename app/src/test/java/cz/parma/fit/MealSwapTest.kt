package cz.parma.fit

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class MealSwapTest {
    private val today = LocalDate.of(2026,12,22)
    private val dinner = MealSlot.DINNER
    private val diary = """[{"day":"$today","meal":"Snídaně","kcal":320}]"""

    @Test fun cancelKeepsStockAndRecordedBreakfastOutOfShopping() {
        val plan = WeekPlan(today, mapOf("days" to 1), MealIntake.read(today,diary))
        plan[today][MealSlot.BREAKFAST] = DinnerBatch(Dinner.OAT_BOWL)
        plan[today][MealSlot.LUNCH] = DinnerBatch(Dinner.SHIFT_BOX)
        plan[today][dinner] = DinnerBatch(Dinner.SALAD,3)
        plan.stock[PantryItem.YOGURT] = 350
        val before = plan.savedMeals()
        val shopping = plan.missing()
        val stock = plan.stock.toMap()
        val swap = plan.replacementOptions(today,dinner).single { it.first.dish == Dinner.OAT_PATTIES }.first
        assertEquals(3, swap.portions)
        // 110 g lunch + 3 x 100 g dinner - 350 g at home. No extra 180 g from breakfast.
        val next = plan.missingAfterSwap(today,dinner,swap)
        assertEquals(60, next[PantryItem.YOGURT])
        assertEquals(105, next[PantryItem.OATS])
        assertEquals(before,plan.savedMeals())
        assertEquals(shopping,plan.missing())
        assertEquals(stock,plan.stock)
        assertTrue(plan.replacementOptions(today, MealSlot.BREAKFAST).isEmpty())

        plan[today][dinner] = swap
        val storage = plan.savedMeals() + stock.mapKeys { it.key.name } + ("days" to plan.length)
        val reopened = WeekPlan(today,storage,MealIntake.read(today,diary))
        assertEquals(next,reopened.missing())
        assertEquals(stock,reopened.stock)
        assertEquals(swap,reopened[today][dinner])
        assertEquals(MealIntake(320,setOf(MealSlot.BREAKFAST)),reopened.intake(today))
    }

    @Test fun newRecipesUsePreparedIngredientWeightsPerPlate() {
        assertEquals(282,DinnerBatch(Dinner.SHIFT_BOX,3).kcal)
        assertEquals(368,DinnerBatch(Dinner.OAT_PATTIES,3).kcal)
        assertEquals(3*230,shoppingList(listOf(DinnerBatch(Dinner.SHIFT_BOX,3)),emptyMap())[PantryItem.POTATO])
        assertEquals(423, DinnerBatch.decode("BOWL|2|160,120,100")!!.kcal)
    }

    @Test fun swapFitsOnePlateUnderGoalAndReservesStockForEveryServing() {
        val plan = WeekPlan(today, mapOf("days" to 1), MealIntake.read(today,diary))
        plan[today][MealSlot.LUNCH] = DinnerBatch(Dinner.SHIFT_BOX,2)
        plan[today][dinner] = DinnerBatch(Dinner.SALAD,3)
        val before = plan.savedMeals()
        plan.stock[PantryItem.YOGURT] = 300
        val goal = DailyGoal(GoalKind.MAINTAIN,902)
        // 902 - 320 recorded - 282 for one lunch leaves 300 per dinner plate.
        assertEquals(300, plan.replacementBudget(today,dinner,goal))
        val next = plan.replacementOptions(today,dinner,goal).single { it.first.dish == Dinner.OAT_PATTIES }.first
        assertEquals(3,next.portions)
        assertTrue(next.kcal in 295..300)
        val shopping = plan.missingAfterSwap(today,dinner,next)
        assertEquals(220 + 3 * next.perPlate.getValue(PantryItem.YOGURT) - 300, shopping[PantryItem.YOGURT])
        assertEquals(before,plan.savedMeals())
        plan[today][dinner] = next
        assertEquals(shopping,plan.missing())
        assertEquals(next, DinnerBatch.decode(plan.savedMeals().getValue(today.toString())))
    }

    @Test fun swapNeverInventsBudgetOrForcesTinyPortions() {
        val goal = DailyGoal(GoalKind.MAINTAIN,1800)
        val missing = WeekPlan(today,mapOf("days" to 1),null)
        assertNull(missing.replacementBudget(today,dinner,goal))
        assertEquals(missing.replacementOptions(today,dinner),missing.replacementOptions(today,dinner,goal))
        val full = WeekPlan(today,mapOf("days" to 1),MealIntake(Int.MAX_VALUE, emptySet()))
        assertEquals(0, full.replacementBudget(today,dinner,goal))
        assertEquals(full.replacementOptions(today,dinner),full.replacementOptions(today,dinner,goal))
    }
}
