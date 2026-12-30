package cz.parma.fit

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class PeriodMealsTest {
    private val today = LocalDate.of(2026,12,30)
    private val next = today.plusDays(1)
    private val goal = DailyGoal(GoalKind.MAINTAIN,1800)

    @Test fun previewUsesCurrentDayBudgetPortionsAndOneSharedPantry() {
        val intake = MealIntake(300,setOf(MealSlot.SNACK))
        val plan = WeekPlan(today, mapOf("days" to 7), intake,
            mapOf(today to "R",next to "N"),withSnack=true)
        plan.stock[PantryItem.YOGURT] = 330
        plan[today][MealSlot.LUNCH] = DinnerBatch(Dinner.EGG_SALAD,3)
        val before = plan.savedMeals()
        val stock = plan.stock.toMap()
        val proposal = plan.proposePeriod { if (it == next) goal.copy(kcal=2000) else goal }
        assertEquals(7,proposal.changes.size)
        val first = proposal.changes.getValue(today)
        assertTrue(MealSlot.SNACK !in first)
        assertTrue(first.values.sumOf { it.kcal } <= 1500)
        assertEquals(3,first.getValue(MealSlot.LUNCH).portions)
        assertTrue(proposal.changes.values.map { it.getValue(MealSlot.BREAKFAST).dish }.distinct().size > 1)
        assertEquals(before,plan.savedMeals())
        assertEquals(stock,plan.stock)
        proposal.changes.forEach { (date,meals) -> plan[date].putAll(meals) }
        assertEquals(proposal.missing,plan.missing())
        assertEquals(stock,plan.stock)
    }

    @Test fun unknownBudgetDaysKeepTheirRecipesAndShopping() {
        val plan = WeekPlan(today, mapOf("days" to 3), null, withSnack=true)
        val original = plan.savedMeals()
        val proposal = plan.proposePeriod { if (it == next) null else goal }
        assertEquals(setOf(today.plusDays(2)),proposal.changes.keys)
        proposal.changes.forEach { (date,meals) -> plan[date].putAll(meals) }
        assertEquals(proposal.missing,plan.missing())
        assertEquals(original[today.toString()],plan.savedMeals()[today.toString()])
        assertEquals(original[next.toString()],plan.savedMeals()[next.toString()])
    }

    @Test fun newRecipesRoundOnlyAfterScalingAllComponents() {
        // Older saved grams must still give the original energy after a recipe change.
        assertEquals(475,DinnerBatch.decode("LENTIL_SOUP|2|180,140,80,50")!!.kcal)
        for ((dish,kcal) in listOf(Dinner.LENTIL_SOUP to 368, Dinner.APPLE_RICE to 351,
            Dinner.LENTIL_SPREAD to 271)) {
            val batch = DinnerBatch(dish,2)
            assertEquals(kcal,batch.kcal)
            assertEquals(batch,DinnerBatch.decode(batch.encode()))
            assertEquals(dish.grams,shoppingList(listOf(batch),dish.grams))
        }
    }
}
