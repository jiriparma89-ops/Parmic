package cz.parma.fit

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class EnergyPlanTest {
    private val today = LocalDate.of(2027,1,1)
    private val profile = GoalProfile(GoalKind.LOSE,95.0,85.0,today.plusDays(200),
        180,40,true,1,30,"","","","","")
    private fun calculate(p: GoalProfile = profile) =
        p.calculate(today,emptyMap(),PersonalHistory(),emptyList())

    @Test fun firstDay() {
        // (950 + 1125 - 200 + 5) * 1.45 - 77000/200
        assertEquals(2341,calculate().goal.kcal)
        assertTrue(calculate().explanation.contains("85.0"))
    }

    @Test fun unrealistic() {
        val fast = calculate(profile.copy(due=today.plusDays(2)))
        assertTrue(fast.goal.kcal!! >= 2317)
        assertTrue(fast.explanation.contains("mírnější"))
        assertTrue(runCatching { calculate(profile.copy(target=45.0)) }.isFailure)
    }

    @Test fun sharedMonth() {
        val settings = mapOf("dailyGoal.$today" to calculate().goal.encode(),
            "shifts" to """{"$today":"R","${today.plusDays(1)}":"N","${today.plusDays(3)}":"SD","${today.plusDays(4)}":"D"}""")
        val rows = monthPlan(today,settings,emptyMap<String,String>(),null,false)
        assertEquals(30,rows.size)
        assertEquals(today.plusDays(29),rows.last().date)
        assertTrue(rows.all { it.goal == DailyGoal.on(it.date,settings) && it.meals.size == 4 })
        assertTrue(rows[0].shift.contains("06–18"))
        assertTrue(rows[1].shift.contains("18–06"))
        assertTrue(rows[2].training.steps.isEmpty())
        assertTrue(rows[3].shift.contains("14"))
        assertEquals("Dovolená",rows[4].shift)
        assertEquals("Volno",rows[5].shift)
    }

    @Test fun response() {
        val stable = (0L..13L).associate { today.minusDays(it) to 95.0 }
        val adjusted = profile.calculate(today,stable,PersonalHistory(),List(7){2300})
        assertTrue(adjusted.goal.kcal!! < calculate().goal.kcal!!)
        assertEquals(14,stable.size)
        assertTrue(calculate(profile.copy(target=90.0)).goal.kcal!! > calculate().goal.kcal!!)
    }

    @Test fun previousPreview() {
        val yesterday = today.minusDays(1)
        val old = mapOf("dailyGoal.$yesterday" to "LOSE:2080","foods" to "[]")
        assertEquals(2080,DailyGoal.on(today,old)?.kcal)
        val changed = old + ("dailyGoal.$today" to calculate().goal.encode())
        assertEquals(2080,DailyGoal.on(yesterday,changed)?.kcal)
        assertEquals(2341,DailyGoal.on(today,changed)?.kcal)
        assertEquals(old["foods"],changed["foods"])
    }

    @Test fun missingOrMeasured() {
        assertTrue(calculate().explanation.contains("z profilu"))
        val data = PersonalHistory(today,ZoneId.systemDefault(),(1L..7L).associate { today.minusDays(it) to 12000L })
        val result = profile.calculate(today,emptyMap(),data,emptyList())
        assertTrue(result.explanation.contains("Health Connect"))
        assertEquals(result,profile.calculate(today,emptyMap(),data.copy(minutes=mapOf(today to 60L)),emptyList()))
    }
}
