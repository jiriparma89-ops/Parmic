package cz.parma.fit

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class MealBudgetTest {
    private val today = LocalDate.of(2026,12,16)
    private val goal = DailyGoal(GoalKind.MAINTAIN, 1800)
    private val eaten = MealIntake(1400, setOf(MealSlot.BREAKFAST, MealSlot.LUNCH))

    @Test fun snacksCountAndDateAndRoundingMatchDiary() {
        val raw = """[
            {"day":"2026-12-15","meal":"Oběd","kcal":600},
            {"day":"2026-12-16","meal":"Snídaně","kcal":300.4},
            {"day":"2026-12-16","meal":"Svačina","kcal":"99,4"}
        ]"""
        assertEquals(MealIntake(400, setOf(MealSlot.BREAKFAST)), MealIntake.read(today,raw))
    }

    @Test fun overflowingDiaryTotalIsRejected() {
        val raw = """[{"day":"$today","kcal":2147483647},{"day":"$today","kcal":1}]"""
        assertNull(MealIntake.read(today, raw))
    }

    @Test fun noGuessForMissingEnergyDateOrGoal() {
        assertNull(MealIntake.read(today,"""[{"kcal":22}]"""))
        assertNull(MealIntake.read(today,"""[{"day":"$today"}]"""))
        assertNull(MealIntake.read(today,"broken"))
        assertNull(WeekPlan(today,mapOf("days" to 1),null).suggest(today,goal))
        val plan = WeekPlan(today,mapOf("days" to 1),eaten)
        for (limit in listOf(null, 1200, 1400, 1410)) {
            assertNull(plan.suggest(today,goal.copy(kcal = limit)))
        }
    }

    @Test fun changesPortionsWithGoalAndStockWithoutOverwritingCustomMeal() {
        val raw = "SALAD|2|150,110,95,85"
        val plan = WeekPlan(today,mapOf("days" to 1, today.toString() to raw),eaten)
        val dinner = MealSlot.DINNER
        plan.stock.putAll(Dinner.BOWL.grams.mapValues { it.value * 4 })
        val first = plan.suggest(today,goal)!!
        assertEquals(setOf(dinner),first.keys)
        val plate = first.getValue(dinner)
        assertEquals(Dinner.BOWL,plate.dish)
        assertEquals(2,plate.portions)
        assertTrue(plate.kcal in 390..400)
        val larger = plan.suggest(today,goal.copy(kcal=2000))!!.getValue(dinner)
        assertEquals(Dinner.BOWL.grams,larger.perPlate)
        assertTrue(larger.kcal>plate.kcal && larger.kcal<=600)
        plan.stock.putAll(plan.stock.mapValues { 0 })
        plan.stock.putAll(Dinner.SALAD.grams.mapValues { it.value * 4 })
        val replacement = plan.suggest(today,goal)!!
        assertEquals(Dinner.SALAD,replacement.getValue(dinner).dish)
        assertEquals(raw,plan.savedMeals()[today.toString()])
        plan[today].putAll(replacement)
        assertTrue(plan.missing().isEmpty())
        assertTrue(plan.summary(today,goal).contains("Zapsáno 1400 kcal"))
    }

    @Test fun tomorrowDoesNotDeductTodayAndSharedSuppliesAreReserved() {
        val plan = WeekPlan(today,mapOf("days" to 2),eaten)
        val tomorrow = today.plusDays(1)
        val proposals = plan.suggest(tomorrow,goal)!!
        assertEquals(3,proposals.size)
        assertTrue(proposals.values.sumOf { it.kcal } in 1..1800)
        // No debit from yesterday and no inflation to force 600 kcal per plate.
        assertEquals(WeekPlan(tomorrow,emptyMap<String,String>()).suggest(tomorrow,goal),proposals)
        assertTrue(proposals.values.all { it.perPlate==it.dish.grams })
        plan.stock.putAll(Dinner.BOWL.grams)
        plan[today][MealSlot.DINNER] = DinnerBatch(Dinner.BOWL)
        assertEquals(proposals, plan.suggest(tomorrow,goal))
    }
}
