package cz.parma.fit

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class WeekPlanTest {
    private val today = LocalDate.of(2026,12,30)

    @Test fun oldDinnerSurvivesAndWeekCrossesYearBoundary() {
        val raw = "BOWL|2|150,110,95"
        val plan = WeekPlan(today,mapOf(today.toString() to raw))
        plan.length = 7
        assertEquals(21,plan.savedMeals().size)
        assertEquals(raw,plan.savedMeals()[today.toString()])
        assertEquals(LocalDate.of(2027,1,5),plan.days.last())
        plan.length = 1
        assertEquals(3, plan.savedMeals().size)
        assertEquals(listOf(0,2,3),plan[today].keys.map { it.diaryIndex })
    }

    @Test fun shoppingCountsAllPortionsButOnePlatePerMeal() {
        val plan = WeekPlan(today,mapOf("days" to 1))
        val before = plan.summary(today,null)
        val old = plan[today].getValue(MealSlot.BREAKFAST)
        val previous = plan.missing()
        plan[today][MealSlot.BREAKFAST] = old.copy(portions=2)
        assertEquals(before,plan.summary(today,null))
        for ((item, grams) in old.perPlate) {
            assertEquals(grams,plan.missing().getValue(item)-previous.getValue(item))
        }
    }

    @Test fun swapChangesOnlySelectedDayAndRecomputesBalance() {
        val plan = WeekPlan(today,mapOf("days" to 3))
        val tomorrow = today.plusDays(1)
        val goal = DailyGoal(GoalKind.MAINTAIN,2200)
        val before = plan.summary(today,goal)
        val unchanged = plan.summary(tomorrow,goal)
        val shopping = plan.missing()
        val old = plan[today].getValue(MealSlot.DINNER)
        plan[today][MealSlot.DINNER] = plan.options(MealSlot.DINNER).first { it.dish != old.dish }
        assertNotEquals(before,plan.summary(today,goal))
        assertEquals(unchanged,plan.summary(tomorrow,goal))
        assertNotEquals(shopping,plan.missing())
        assertEquals(plan.savedMeals(),WeekPlan(today,plan.savedMeals()).savedMeals())
    }

    @Test fun replacementReservesOtherMealsAndKeepsBatchSize() {
        val plan = WeekPlan(today,mapOf("days" to 2))
        val slot = MealSlot.DINNER
        plan[today][slot] = DinnerBatch(Dinner.SALAD, 3)
        val others = plan.days.flatMap { date ->
            plan.pending(date).filterKeys { date != today || it != slot }.values
        }
        val candidate = DinnerBatch(Dinner.BOWL, 3)
        plan.stock.putAll(PantryItem.entries.associateWith { item ->
            (others + candidate).sumOf { (it.perPlate[item] ?: 0) * it.portions }
        })
        val before = plan.savedMeals()
        val choices = plan.replacementOptions(today, slot)
        assertEquals(candidate to 0, choices.first())
        assertTrue(choices.all { it.first.portions == 3 })
        assertEquals(before, plan.savedMeals())
        plan.stock[PantryItem.RICE] = plan.stock.getValue(PantryItem.RICE) - 100
        assertEquals(100, plan.replacementOptions(today,slot).first { it.first.dish == Dinner.BOWL }.second)
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalidSavedMealIsNotReplacedBySuggestion() {
        WeekPlan(today,mapOf(today.toString() to "corrupt"))
    }
}
