package cz.parma.fit

import java.time.LocalDate
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class TrainingWeekTest {
    private val today = LocalDate.of(2026,12,30)
    private val active = GuidedPlan("Rozjetý pás",guidedSteps(CoachMode.WALK,4,"lehce"),"",CoachMode.WALK)
    private fun settings(vararg codes: String) = mutableMapOf("shifts" to JSONObject().apply {
        codes.forEachIndexed { index, code -> put(today.plusDays(index.toLong()).toString(), code) }
    }.toString())

    @Test fun rollingDatesUseTodaySnapshotAndProtectNightsAcrossNewYear() {
        val prefs = settings("V","N","R2","SD","R","V","D")
        val before = prefs.toMap()
        val rows = trainingWeek(today,active,prefs)
        assertSame(active,rows.first().plan)
        assertEquals((0L..6L).map(today::plusDays),rows.map { it.day })
        assertTrue(rows[1].plan.steps.isEmpty())
        assertTrue(rows[2].plan.title.contains("Po noční"))
        assertEquals(CoachMode.BIKE,rows[3].plan.mode)
        assertEquals(Mix(10,4,1),rows[4].plan.mix)
        assertTrue(rows[5].plan.steps.isNotEmpty() && rows[5].plan.easy)
        assertEquals(CoachMode.WALK,rows[6].plan.mode)
        assertEquals(before,prefs)
    }

    @Test fun dailyRecalculationRespectsTargetsMissingShiftsAndManualReservations() {
        val prefs = settings("V","D","R","V")
        prefs[DailyGoal.PREFIX + today.plusDays(1)] = "GAIN:2100"
        prefs["workouts"] = """[{"day":"${today.plusDays(2)}","minutes":10}]"""
        val rows = trainingWeek(today,null,prefs)
        assertEquals(Mix(10,4,0),rows[1].plan.mix)
        assertTrue(rows[2].plan.title.contains("Vlastní plán"))
        assertTrue(rows.drop(4).all { it.plan.steps.isEmpty() })
        val tomorrow = trainingWeek(today.plusDays(1),active,prefs)
        assertSame(active,tomorrow.first().plan)
        assertEquals(today.plusDays(7),tomorrow.last().day)
    }

    @Test fun easyOutlookCannotFakeMeasurementsOrOverrideACompletedDay() {
        val prefs = settings("V","V","V","V","V","V","V")
        prefs[DailyGoal.PREFIX + today] = "FITNESS:1800"
        val rows = trainingWeek(today,active,prefs)
        assertEquals(CoachMode.BIKE,rows[1].plan.mode)
        assertTrue(rows.drop(1).all { it.plan.totalSeconds <= 840 && !it.plan.note.contains("tep/min") })
        val done = GuidedPlan("Dokončeno",emptyList(),"")
        val after = trainingWeek(today,done,prefs,true)
        assertSame(done,after.first().plan)
        assertTrue(after[2].plan.steps.isNotEmpty() && after[2].plan.easy)
    }
}
