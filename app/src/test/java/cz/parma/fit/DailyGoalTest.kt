package cz.parma.fit

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class DailyGoalTest {
    private val today = LocalDate.of(2026, 12, 14)
    private val goal = DailyGoal(GoalKind.MAINTAIN, 2200)

    @Test fun changingAndPausingPreservePreviousDates() {
        val settings = mapOf(
            "foods" to "unchanged",
            "dailyGoal.2026-12-01" to goal.encode(),
            "dailyGoal.2026-12-14" to "FITNESS:2100",
            "dailyGoal.2026-12-16" to DailyGoal.PAUSED,
            "dailyGoal.2026-12-17" to "REGULARITY:"
        )
        assertNull(DailyGoal.on(today.minusMonths(1), settings))
        assertEquals(goal, DailyGoal.on(today.minusDays(1), settings))
        assertEquals(DailyGoal(GoalKind.FITNESS, 2100), DailyGoal.on(today, settings))
        assertEquals(2100, DailyGoal.on(today.plusDays(1), settings)?.kcal)
        assertNull(DailyGoal.on(today.plusDays(2), settings))
        assertEquals(DailyGoal(GoalKind.REGULARITY, null), DailyGoal.on(today.plusDays(3), settings))
    }

    @Test fun allGoalTypesRoundTripWithoutNeedingCalories() {
        for (kind in GoalKind.entries) {
            val value = DailyGoal(kind, null)
            assertEquals(value, DailyGoal.on(today, mapOf("dailyGoal.$today" to value.encode())))
            assertTrue(value.summaryForDay(listOf(123.0)).contains("bez kalorického cíle"))
        }
    }

    @Test fun mealSumIsRoundedOnlyOnceAndTargetMayChange() {
        val meals = listOf(400.4, 600.4)
        assertTrue(goal.summaryForDay(meals).contains("zbývá 1199 kcal"))
        assertTrue(goal.copy(kcal = 2000).summaryForDay(meals).contains("zbývá 999 kcal"))
        assertTrue(goal.summaryForDay(meals + 1199.2).contains("cíl naplněn"))
        assertTrue(goal.summaryForDay(meals + 1200.0).contains("nad cílem o 1 kcal"))
    }

    @Test fun missingDataIsNotZero() {
        assertTrue(goal.summaryForDay(emptyList()).contains("žádná"))
        assertTrue(goal.summaryForDay(listOf(0.0)).contains("zbývá 2200"))
        for (bad in listOf(null, Double.NaN, -1.0, Double.POSITIVE_INFINITY)) {
            assertTrue(goal.summaryForDay(listOf(50.0, bad)).contains("nelze určit"))
        }
    }

    @Test fun overflowingEnergyTotalIsNotDisplayedAsValid() {
        assertTrue(goal.summaryForDay(listOf(Int.MAX_VALUE.toDouble(), 1.0)).contains("nelze určit"))
        assertTrue(goal.summaryForDay(listOf(Double.MAX_VALUE, Double.MAX_VALUE)).contains("nelze určit"))
    }

    @Test fun czechDecimalsAndInvalidValues() {
        assertEquals(10.5, mealNumber("10,5"))
        for (bad in listOf("NaN", "Infinity", "", "-1", "1e100")) assertNull(mealNumber(bad))
        for (bad in listOf("0", "-1", "3,5", "100000", "NaN")) {
            assertNull(parseBudget(bad))
            assertNull(DailyGoal.on(today, mapOf("dailyGoal.$today" to "LOSE:$bad")))
        }
    }
}
