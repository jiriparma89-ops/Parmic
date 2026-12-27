package cz.parma.fit

import java.time.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class ReductionMonthTest {
    private val date = LocalDate.of(2026,12,25)
    private val person = CoreProfile(95.0,85.0,date.plusDays(200),40,180,true,1,60,emptySet())
    private fun today(log:Map<String,String>, history:CoachHistory? = null, capacity:Int = 60) =
        coachForToday(date,LocalTime.NOON,ZoneId.of("Europe/Prague"),"V","V",person.kind,
            CoachActivity(LocalTime.NOON,false,CoachSleep(480,"test"),history=history),false,
            CoachRecovery(target=105..125),null,emptyList(),profile=person.copy(capacity=capacity),decision=log::get)

    @Test fun oldTimerDoesNotBecomeACeilingOrProofOfFitness() {
        val old = date.minusDays(3)
        val log = mapOf("completed.$old" to "WALK:8", "effort.$old" to "RIGHT")
        assertEquals(3600,today(log).plan.totalSeconds)
        assertTrue(today(log,capacity=0).plan.totalSeconds < 3600)
        assertTrue(today(log + ("effort.$old" to "HARD")).plan.totalSeconds < 3600)
    }

    @Test fun familiarHourLowersIntensityButStillRespectsOverload() {
        val log = listOf(2L,5L).flatMap {
            val day=date.minusDays(it)
            listOf("completed.$day" to "BIKE:60","mix.$day" to "40:20:1","effort.$day" to "RIGHT")
        }.toMap()
        val result=today(log)
        assertEquals(3600,result.plan.totalSeconds)
        assertTrue(result.plan.easy)
        assertTrue(result.explanation.orEmpty().contains("zátěži"))
        val strenuous=CoachHistory(mapOf(date.minusDays(1) to 95L),emptyMap())
        assertTrue(today(log,strenuous).plan.totalSeconds < 3600)
    }

    @Test fun alternatesDevicesAcrossRestDaysAndUsesActualCardioBoundary() {
        val prefs = mapOf("shifts" to JSONObject().apply {
            repeat(30) { put(date.plusDays(it.toLong()).toString(),listOf("V","R","N","V","SD","D","V")[it%7]) }
        }.toString(), "profile.$date" to person.encode())
        val rows=trainingWeek(date,today(emptyMap()).plan,prefs,days=30)
        val sessions=rows.map { it.plan }.filter { it.steps.isNotEmpty() }
        assertTrue(sessions.size >= 8)
        assertTrue(sessions.zipWithNext().all { (a,b) -> a.mode != b.mode })
        assertTrue(sessions.all { it.totalSeconds == 3600 && it.current(2400)!!.first.title.contains("Přechod") })
        assertTrue(rows.slice(2..3).all { it.plan.steps.isEmpty() })
    }
}
