package cz.parma.fit

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class PersonalHistoryTest {
    private val today = LocalDate.of(2026,12,27)
    private val original = CoachResult(mixedPlan("Dnes",CoachMode.WALK,Mix(40,12,1),true,""))
    private val shifts = JSONObject().apply {
        put(today.toString(),"D")
        for (i in 1L..90) put(today.minusDays(i).toString(), when {
            i%4L == 0L -> "N"
            i%4L == 1L -> "V"
            i%4L == 2L -> "SD"
            else -> "R"
        })
    }
    private val diary = mapOf("shifts" to shifts.toString())
    private fun series(value: Long,vararg dates: Int) = dates.associate { today.minusDays(it.toLong()) to value }
    private fun plan(history: PersonalHistory, settings: Map<String,*> = diary) =
        personalPlan(original,today,history,Movement(9000),null,null,settings)

    @Test fun comparisonExpandsByShiftAndNeverTreatsGardenAsOrdinaryLeave() {
        val history = PersonalHistory(today, steps=series(5000,1,5,45,2,3,4,8))
        val light = plan(history)
        assertEquals(480,light.plan.totalSeconds)
        assertTrue("90 dní" in light.explanation.orEmpty())
        assertEquals(original,plan(history,diary + ("heavy.${today.minusDays(1)}" to true)))
        assertTrue("28 dní" in plan(history.copy(steps=history.steps+series(5200,9))).explanation.orEmpty())
        assertEquals(original,plan(history.copy(day=today.minusDays(1))))
    }

    @Test fun chronicDeficitAndOverloadNeverNormalizeOrUndoRest() {
        val short = PersonalHistory(today,sleep=series(360,1,2,3,4,5))
        assertEquals(480,plan(short).plan.totalSeconds)
        assertEquals(480,plan(PersonalHistory(today,steps=series(19000,2,3,4))).plan.totalSeconds)
        val rest = CoachResult(GuidedPlan("Odpočívej",emptyList(),""))
        assertEquals(rest,personalPlan(rest,today,short,Movement(),null,null,diary))
        assertEquals(original,plan(PersonalHistory(today)))
    }

    @Test fun higherMeanPulseNeedsIndependentEvidenceAndComparableDays() {
        val p = PersonalHistory(today,pulse=series(70,5,9,13) + series(88,1))
        assertEquals(original,plan(p))
        val symptoms = diary + ("response.${today.minusDays(1)}" to "TIRED")
        assertTrue("Garmin 88" in plan(p,symptoms).explanation.orEmpty())
        assertEquals(original,plan(p.copy(pulse=series(70,2,3,4) + series(88,1)),symptoms))
    }

    @Test fun repeatedImportsAndWatchPlusLocalCompletionYieldOneActiveDay() {
        val zone = ZoneOffset.UTC
        val now = today.atTime(8,0).toInstant(zone)
        val ride = WorkoutSession(now.minusSeconds(90000),now.minusSeconds(86400),1,GARMIN_ORIGIN)
        val data = personalHistory(now,zone,listOf(ride,ride,ride.copy(source="phone")),null,PersonalHistory())
        assertEquals(series(60,1),data.minutes)
        val report = personalReport(today,data,diary,emptyMap(),mapOf("completed.${today.minusDays(1)}" to "BIKE:10"))
        assertTrue("1/7 dní" in report && "1/90 dní" in report)
        assertTrue("málo dat pro trend" in report)
        assertTrue("PŘÍŠTÍCH 7 DNÍ" in report)
    }
}
