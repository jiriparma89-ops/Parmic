package cz.parma.fit

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class PantryTargetsTest {
    private val today = LocalDate.of(2026, 12, 25)

    @Test fun liveBalanceDistinguishesMissingGramsFromUnfinishedOrInvalidInput() {
        assertEquals("Chybí 10 g", pantryBalance(200, "190"))
        assertEquals("Chybí 200 g", pantryBalance(200, "0"))
        assertEquals("Zásoba stačí", pantryBalance(200, "200"))
        assertEquals("Zásoba stačí", pantryBalance(200, "100000"))
        assertEquals("Mimo plán", pantryBalance(0, "50"))
        for (input in listOf("", "-5", "1.5", "100001", "999999999999")) {
            assertTrue(pantryBalance(200, input).startsWith("Zadej"))
        }
    }

    @Test fun missingFirstThenCoveredThenUnusedWithoutMutatingStock() {
        val plan = WeekPlan(today, mapOf("days" to 1),
            MealIntake(300, setOf(MealSlot.BREAKFAST, MealSlot.LUNCH)))
        plan[today][MealSlot.DINNER] = DinnerBatch(Dinner.BOWL).copy(portions = 2)
        plan.stock[PantryItem.RICE] = 330
        plan.stock[PantryItem.TOMATO] = 190
        val before = plan.stock.toMap()
        val targets = plan.pantryTargets()
        assertEquals(listOf(PantryItem.CHICKPEAS, PantryItem.TOMATO, PantryItem.RICE), targets.keys.take(3))
        assertEquals(listOf(240, 200, 320), targets.values.take(3))
        assertEquals(PantryItem.entries.toSet(), targets.keys)
        assertTrue(targets.values.drop(3).all { it == 0 })
        assertEquals(before, plan.stock)
        assertEquals(10, plan.missing()[PantryItem.TOMATO])
    }

    @Test fun extraDayAndPortionsOnlyCountWhenInSelectedRange() {
        val plan = WeekPlan(today, mapOf("days" to 1), MealIntake(900, MealSlot.entries.toSet()))
        assertTrue(plan.pantryTargets().values.all { it == 0 })
        plan.length = 2
        assertEquals(plan.missing(), plan.pantryTargets().filterValues { it > 0 })
        assertTrue(plan.missing().isNotEmpty())
    }
}
