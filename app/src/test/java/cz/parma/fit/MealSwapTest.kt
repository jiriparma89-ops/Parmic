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
}
