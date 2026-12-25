package cz.parma.fit

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class WeightWindowTest {
    private val today = LocalDate.of(2027,1,3)
    @Test fun emptyOrOneMeasurementKeepsAllDaysAndNeverPredicts() {
        for (history in listOf(emptyMap(),mapOf(today.minusDays(3) to 82.4))) {
            for (count in listOf(7,28)) {
                val days = weightDays(history,today,count)
                assertEquals(count, days.size)
                assertEquals(today.minusDays(count-1L),days.first().date)
                assertEquals(WeightDay(today,null),days.last())
                assertEquals(history.size,days.count { it.kg != null })
            }
            assertNull(weightTrend(history,today))
            assertEquals(WeightForecast.Sparse,weightForecast(history,today,78.0))
        }
    }

    @Test fun irregularMeasurementsAndGoalChangesPreserveDiaryAcrossYearBoundary() {
        val oldDay = today.minusDays(8)
        val weights = mapOf(oldDay to 82.0, today.minusDays(1) to 80.4, today to Double.NaN)
        val before = weights.toMap()
        val previous = DailyGoal(GoalKind.LOSE,2000)
        val current = DailyGoal(GoalKind.FITNESS,2300)
        val food = """[{"day":"$oldDay","kcal":400}]"""
        val diary = mapOf(DailyGoal.PREFIX + oldDay to previous.encode(),"foods" to food)
        val changed = diary + (DailyGoal.PREFIX + today to current.encode())
        val month = weightDays(weights,today,28)
        val week = weightDays(weights,today,7)
        assertEquals(week,month.takeLast(7))
        assertEquals(WeightDay(oldDay,82.0),month[19])
        assertEquals(WeightDay(today,null),week.last())
        assertEquals(previous,DailyGoal.on(month[19].date,changed))
        assertEquals(current,DailyGoal.on(week.last().date,changed))
        assertEquals(food,changed["foods"])
        assertEquals(before,weights)
    }

    @Test fun datesCoverBothClockChangesWithoutMissingLocalDays() {
        for (end in listOf(LocalDate.of(2026,3,31), LocalDate.of(2026,10,27))) {
            val days = weightDays(emptyMap(),end,7)
            assertTrue(days.zipWithNext().all { (left,right) -> left.date.plusDays(1) == right.date })
        }
    }
}
