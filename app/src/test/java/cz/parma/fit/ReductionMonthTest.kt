package cz.parma.fit

import java.time.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class ReductionMonthTest {
    private val day = LocalDate.of(2026,12,25)
    private fun today(sleep: Long=480, pain: Boolean=false, log: Map<String,String> = emptyMap()) =
        coachForToday(day,LocalTime.NOON,ZoneId.of("Europe/Prague"),"V","V",GoalKind.LOSE,
            CoachActivity(LocalTime.NOON,false,CoachSleep(sleep,"test")),false,
            CoachRecovery(pain=pain,target=105..125),null,emptyList(),emptyMap(),log::get)

    @Test fun hourAndLoad() {
        val result = today()
        val plan = result.plan
        assertEquals(3600,plan.totalSeconds)
        assertEquals(105..125,plan.target)
        assertEquals(plan,GuidedSession.decode(GuidedSession.start(plan,day,0).encode())!!.plan)
        assertTrue(today(300).plan.steps.isEmpty())
        assertTrue(today(pain=true).plan.steps.isEmpty())
        assertTrue(lifePlan(result,Movement(13500),null,false,false,null).plan.easy)
        assertTrue(lifePlan(result,Movement(13500),45L,true,false,null).plan.steps.isEmpty())
    }

    @Test fun oldTimerDoesNotBecomeACeiling() {
        val old = day.minusDays(3)
        val log = mapOf("completed.$old" to "WALK:8", "effort.$old" to "RIGHT")
        assertEquals(3600,today(log=log).plan.totalSeconds)
        assertTrue(today(log=log + ("effort.$old" to "HARD")).plan.totalSeconds < 3600)
    }

    @Test fun intervalsKeepTransitionAndDuration() {
        val plan = adaptRoutine(mixedPlan("10",CoachMode.BIKE,Mix(40,20,1),false,""),day) { null }
        assertEquals(4,plan.steps.count { it.title.startsWith("Tempo") })
        assertEquals(3600,plan.easyHour()!!.totalSeconds)
        assertEquals(58*60,compactSession(plan,58)!!.totalSeconds)
        assertEquals(60,plan.current(2400)!!.first.seconds)
    }

    @Test fun monthRespectsNightsAndDatedGoal() {
        val prefs = mutableMapOf("shifts" to JSONObject().apply {
            repeat(30) { put(day.plusDays(it.toLong()).toString(),listOf("V","R","N","V","SD","D","V")[it%7]) }
        }.toString(), DailyGoal.PREFIX+day to "LOSE:")
        val current = today().plan
        val rows = trainingWeek(day,current,prefs)
        assertEquals(30,rows.size)
        assertEquals(CoachMode.BIKE,rows[1].plan.mode)
        assertTrue(rows.slice(2..3).all { it.plan.steps.isEmpty() })
        assertEquals(CoachMode.WALK,rows[4].plan.mode)
        prefs[DailyGoal.PREFIX+day.plusDays(4)] = "GAIN:"
        val revised = trainingWeek(day,current,prefs)
        assertEquals(rows.take(4),revised.take(4))
        assertTrue(revised[4].plan.totalSeconds < 3600)
    }
}
