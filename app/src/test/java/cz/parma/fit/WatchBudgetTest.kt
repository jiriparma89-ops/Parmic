package cz.parma.fit

import androidx.health.connect.client.records.ExerciseSessionRecord as Session
import java.time.LocalDate
import java.time.ZoneOffset
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class WatchBudgetTest {
    private val today=LocalDate.of(2028,7,14)
    private val days=(1L..21L).map(today::minusDays)
    private val start=days.last()
    private val profile=CoreProfile(95.0,85.0,start.plusDays(200),40,180,true,1,60,emptySet())
    private val weights=days.associateWith { 95.0 }
    private val guided=emptyMap<String,String>()
    private val zone=ZoneOffset.UTC
    private val at=today.minusDays(2).atTime(10,0).toInstant(zone)
    private val walk=WorkoutSession(at,at.plusSeconds(2400),Session.EXERCISE_TYPE_WALKING,GARMIN_ORIGIN)
    private fun history(vararg imported:WorkoutSession)=personalHistory(
        today.atStartOfDay().toInstant(zone),zone,imported.toList(),null,
        PersonalHistory(steps=days.associateWith { 8000L })
    ).copy(sleep=days.associateWith { 460L })

    private fun settings(perMeal:Int)=mapOf("profile.$start" to profile.encode(),
        "foods" to JSONArray().apply {
            for(day in days) for(slot in MealSlot.entries)
                put(JSONObject().put("day",day.toString()).put("meal",slot.label).put("kcal",perMeal))
        }.toString())

    @Test fun walkAndLowLoggedIntakeSoftenNextWeekWithoutRewritingHistory() {
        val prefs=settings(500)
        val repeated=history(walk,walk)
        val decision=programReview(today,prefs,guided,weights,repeated)!!
        assertEquals(programReview(today,prefs,guided,weights,history(walk)),decision)
        assertEquals(TrainingPhase.RECOVERY,decision.phase)
        assertTrue(decision.report.contains("alespoň 40 min"))
        assertTrue(decision.report.contains("zapsáno 2000 kcal • plán 2200 kcal"))
        assertTrue(decision.report.contains("Ověř úplnost zápisů"))
        assertEquals(0,decision.correction)
        val saved=prefs+("program.$today" to decision.encode())
        assertNull(programReview(today,saved,guided,weights,repeated))
        assertEquals(TrainingPhase.RECOVERY,profileOn(today,saved)?.phase)
        assertNull(profileOn(days.first(),saved)?.phase)
        assertEquals(2200,energyPlan(days.first(),saved)?.kcal)
        assertEquals(2200,energyPlan(today,saved)?.kcal)
    }

    @Test fun stepsAloneAndWalkWithBalancedDiaryDoNotTriggerLowFuelWarning() {
        assertEquals(TrainingPhase.BASE,programReview(today,settings(500),guided,weights,history())?.phase)
        assertEquals(TrainingPhase.BASE,programReview(today,settings(550),guided,weights,history(walk))?.phase)
    }
}
