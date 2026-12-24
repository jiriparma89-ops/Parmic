package cz.parma.fit

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class CoachProgressionTest {
    private val day = LocalDate.of(2026,12,24)
    private val zone = ZoneId.of("Europe/Prague")
    private val now = day.atTime(12,0).atZone(zone).toInstant()
    private val rested = CoachActivity(LocalTime.NOON, false, CoachSleep(480,"watch"))
    private fun entry(age: Long, minutes: Int, effort: Effort) =
        mapOf("completed.${day.minusDays(age)}" to "WALK:$minutes",
            "effort.${day.minusDays(age)}" to effort.name)
    private fun plan(log: Map<String,String>, data: CoachActivity? = rested,
                     state: CoachRecovery = CoachRecovery(), shift: String = "V",
                     previous: String = "V", goal: GoalKind? = GoalKind.FITNESS) =
        coachForToday(day, LocalTime.NOON,zone,shift,previous,goal,data,false,state,null,emptyList(),
            mapOf(day.minusDays(1) to previous),log::get)

    @Test fun onlyConfirmedPlansChangeNextSessionAndDoNotStackWithWatch() {
        val log = entry(1,10,Effort.RIGHT)
        assertEquals(600, plan(log).plan.totalSeconds)
        assertEquals(720, plan(entry(1,10,Effort.EASY)).plan.totalSeconds)
        assertEquals(480, plan(entry(1,10,Effort.HARD)).plan.totalSeconds)
        assertEquals(720, plan(mapOf("effort.${day.minusDays(1)}" to "HARD")).plan.totalSeconds)
        assertEquals(720, plan(entry(0,8,Effort.HARD)).plan.totalSeconds)
        val history = CoachHistory(mapOf(day.minusDays(1) to 10L),emptyMap())
        assertEquals(history, withConfirmedMinutes(history, recentCompletions(day,log::get)))
        assertEquals(600, plan(entry(1,8,Effort.EASY)).plan.totalSeconds)
    }

    @Test fun gradualProgressRespectsShiftsGoalOutageKneeAndFatigue() {
        val easy = entry(1,12,Effort.EASY) + entry(4,12,Effort.EASY)
        val extended = plan(easy)
        assertEquals(840, extended.plan.totalSeconds)
        assertEquals(listOf(180,480,180), extended.plan.steps.map { it.seconds })
        assertTrue("dvě minuty" in extended.historyReason.orEmpty())
        assertEquals(720, plan(entry(1,12,Effort.EASY)).plan.totalSeconds)
        assertEquals(600, plan(easy,goal=null).plan.totalSeconds)
        assertEquals(480, plan(easy, data=null).plan.totalSeconds)
        assertEquals(480, plan(easy, shift="R").plan.totalSeconds)
        assertEquals(0, plan(easy, previous="N").plan.totalSeconds)
        assertEquals(0, plan(easy, shift="N").plan.totalSeconds)
        assertEquals(0, plan(easy, state=CoachRecovery(pain=true)).plan.totalSeconds)
        assertEquals(0, plan(easy, state=CoachRecovery(tired=true)).plan.totalSeconds)
        assertEquals(0, plan(entry(1,8,Effort.HARD)).plan.totalSeconds)
        assertEquals(480, plan(entry(2,8,Effort.HARD)).plan.totalSeconds)
    }

    @Test fun fourWeekWindowUsesOlderEvidenceWithoutCountingDuplicatesOrMissingDays() {
        fun ride(age: Long, minutes: Long): WorkoutSession {
            val end = day.minusDays(age).atTime(12,0).atZone(zone).toInstant()
            return WorkoutSession(end.minusSeconds(minutes*60),end,1,"watch")
        }
        val recent = ride(1,32)
        val older = ride(8,90)
        val records = listOf(recent,older,older,ride(28,10),ride(29,60))
        val data = coachWeekSnapshot(now,zone,null,records,emptyList())!!
        assertEquals(mapOf(day.minusDays(1) to 32L, day.minusDays(8) to 90L, day.minusDays(28) to 10L),
            data.history!!.minutes)
        assertEquals(720, plan(emptyMap(),rested.copy(history=coachHistory(now,zone,records,null))).plan.totalSeconds)
        val reduced = plan(emptyMap(),rested.copy(history=data.history))
        assertEquals(600,reduced.plan.totalSeconds)
        assertTrue("28 dní" in reduced.historyReason.orEmpty())
        assertEquals(0, recentCompletions(day,entry(29,12,Effort.HARD)::get).size)
    }

    @Test fun updatedFeedbackCannotRewriteActiveSessionAndOlderSnapshotsStillLoad() {
        val original = plan(entry(1,10,Effort.RIGHT)).plan
        val snapshot = GuidedSession.start(original,day,1000L).encode()
        assertEquals(480,plan(entry(1,10,Effort.HARD)).plan.totalSeconds)
        assertEquals(original, GuidedSession.decode(snapshot)!!.plan)
        val legacy = JSONObject(snapshot).apply { remove("mode") }
        assertEquals(original.copy(mode=null), GuidedSession.decode(legacy.toString())!!.plan)
    }
}
