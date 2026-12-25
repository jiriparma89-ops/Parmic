package cz.parma.fit

import androidx.health.connect.client.records.ExerciseSessionRecord as Session
import java.time.*
import org.junit.Assert.*
import org.junit.Test

class WeeklyRecoveryTest {
    private val zone = ZoneId.of("Europe/Prague")
    private val day = LocalDate.of(2026,12,16)
    private val now = day.atTime(12,0).atZone(zone).toInstant()
    private val yesterday = day.minusDays(1)
    private val ride = WorkoutSession(now.minusSeconds(86400 + 5400),now.minusSeconds(86400),
        Session.EXERCISE_TYPE_BIKING,"watch")
    private fun night(age: Long, minutes: Long): SleepEntry {
        val wake = day.minusDays(age).atTime(7,0).atZone(zone).toInstant()
        return SleepEntry(wake.minusSeconds(minutes*60),wake,"watch",wake)
    }
    private fun recommendation(
        sessions: List<WorkoutSession>? = emptyList(),
        nights: List<SleepEntry>? = listOf(night(0,480)),
        shifts: Map<LocalDate,String> = mapOf(yesterday to "V"),
        recovery: CoachRecovery = CoachRecovery()
    ): CoachResult {
        val data = coachWeekSnapshot(now,zone,nights,sessions,emptyList())
        return coachForToday(day,LocalTime.NOON,zone,"V",shifts[yesterday].orEmpty(),
            GoalKind.FITNESS,data,false,recovery,null,emptyList(),shifts) { null }
    }

    @Test fun sameFreeDayWithAndWithoutYesterdaysRide() {
        val normal = recommendation()
        val lighter = recommendation(listOf(ride))
        assertEquals(960,normal.plan.totalSeconds)
        assertEquals(480,lighter.plan.totalSeconds)
        assertEquals(3,lighter.plan.steps.size)
        assertTrue("velmi lehce" in lighter.plan.steps[1].description)
        assertTrue("kole (90 min)" in lighter.historyReason.orEmpty())
        assertEquals(normal,recommendation(listOf(ride.copy(start=ride.start.minusSeconds(5*86400),
            end=ride.end.minusSeconds(5*86400)))))
        println("Bez jízdy: ${normal.plan.title}\nS jízdou: ${lighter.plan.title}\n${lighter.historyReason}\n${lighter.plan.instructions}")
    }

    @Test fun moderateRecentLoadShortensTheLongPlanOneStepOnly() {
        val moderate = ride.copy(start = ride.end.minusSeconds(50 * 60))
        val graded = recommendation(listOf(moderate))
        assertEquals(840, graded.plan.totalSeconds)
        assertTrue("dvě minuty" in graded.historyReason.orEmpty())
        assertEquals(480, recommendation(listOf(ride)).plan.totalSeconds)
        val short = recommendation(listOf(moderate), recovery = CoachRecovery(shorter = true))
        assertEquals(480, short.plan.totalSeconds)
        assertNull(short.historyReason)
        assertTrue(recommendation(listOf(moderate), recovery = CoachRecovery(pain = true)).plan.steps.isEmpty())
    }

    @Test fun repeatedElevationsDuringOneVerifiedWalkReduceOnlyWithOwnLimit() {
        val walk = ride.copy(start = ride.end.minusSeconds(600),type = Session.EXERCISE_TYPE_WALKING)
        val first = "watch" to WorkoutPulse(walk.start,125)
        val second = "watch" to WorkoutPulse(walk.start.plusSeconds(60),126)
        val recovery = CoachRecovery(target = 80..120)
        fun plan(vararg samples: Pair<String,WorkoutPulse>, state: CoachRecovery = recovery,
                 other: WorkoutSession = walk): CoachResult {
            val data = coachWeekSnapshot(now,zone,listOf(night(0,480)),listOf(walk,other),samples.toList())
            return coachForToday(day,LocalTime.NOON,zone,"V","V",GoalKind.FITNESS,data,false,state,null,emptyList()) { null }
        }
        val lighter = plan(first,second)
        assertEquals(480,lighter.plan.totalSeconds)
        assertTrue("120 tep/min" in lighter.historyReason.orEmpty())
        assertEquals(lighter,plan(second,first,first))
        assertEquals(960,plan(first,first).plan.totalSeconds)
        assertEquals(960,plan(first,"phone" to second.second).plan.totalSeconds)
        assertEquals(960,plan(first,second,"watch" to second.second.copy(bpm=95)).plan.totalSeconds)
        assertEquals(960,plan(first,second,state=CoachRecovery()).plan.totalSeconds)
        assertEquals(960,plan(first,second,other=walk.copy(source="phone")).plan.totalSeconds)
        assertTrue(plan(first,second,state=recovery.copy(pain=true)).plan.steps.isEmpty())
    }

    @Test fun recentSleepWeighsMoreAndMultipleLoadsCanMeanRest() {
        val combined = recommendation(listOf(ride),listOf(night(0,390)))
        assertTrue("kole a krátkém spánku" in combined.historyReason.orEmpty())
        assertTrue(recommendation(listOf(ride),listOf(night(0,365))).plan.steps.isEmpty())
        val recent = recommendation(nights=listOf(night(0,480),night(1,330),night(2,340)))
        val old = recommendation(nights=listOf(night(0,480),night(5,330),night(6,340)))
        assertEquals(480,recent.plan.totalSeconds)
        assertEquals(960,old.plan.totalSeconds)
    }

    @Test fun consecutiveNightShiftsApplyEvenWithoutGarmin() {
        val nights = mapOf(yesterday to "N2",day.minusDays(2) to "N")
        val rest = recommendation(null,null,nights)
        assertTrue(rest.plan.steps.isEmpty())
        assertTrue("sérii nočních" in rest.historyReason.orEmpty())
        val later = recommendation(shifts=mapOf(yesterday to "V", day.minusDays(2) to "N", day.minusDays(3) to "N2"))
        assertEquals(480,later.plan.totalSeconds)
        assertTrue("sérii nočních" in later.historyReason.orEmpty())
    }

    @Test fun duplicateImportsAndOtherSourcesDoNotChangeTheDecision() {
        val single = recommendation(listOf(ride))
        val repeated = recommendation(listOf(ride,ride,ride.copy(source="phone")),List(3) { night(0,480) })
        assertEquals(single,repeated)
        val short = ride.copy(start=ride.end.minusSeconds(1800))
        assertEquals(960,recommendation(List(5) { short }).plan.totalSeconds)
    }

    @Test fun olderSleepCannotReplaceMissingLastNightOrInventPulse() {
        val partial = recommendation(null,listOf(night(2,380)),emptyMap())
        assertEquals(480,partial.plan.totalSeconds)
        assertTrue("Spánek pro dnešek není ověřený" in partial.plan.note)
        assertFalse("tep/min" in partial.plan.note)
        assertFalse("0 h 0 min" in partial.plan.note)
        assertNull(partial.historyReason)
        assertEquals(480,recommendation(null,null,emptyMap()).plan.totalSeconds)
    }

    @Test fun runningSnapshotAndKneeGuardAreUnchanged() {
        val running = GuidedSession.start(recommendation().plan,day,1000L)
        val edited = recommendation(listOf(ride), recovery=CoachRecovery(mode=CoachMode.BIKE))
        assertTrue("Kolo" in edited.plan.title)
        assertEquals(480,edited.plan.totalSeconds)
        assertTrue(recommendation(listOf(ride), recovery=CoachRecovery(pain=true)).plan.steps.isEmpty())
        assertEquals(960,GuidedSession.decode(running.encode())!!.plan.totalSeconds)
    }

    @Test fun currentRideOnlyCountsForTodayAndNeverForPriorWeek() {
        val current = ride.copy(start=now.minusSeconds(720),end=now,type=Session.EXERCISE_TYPE_RUNNING_TREADMILL)
        val result = recommendation(listOf(current,current))
        assertEquals(12L,result.credit)
        assertNull(result.historyReason)
        assertEquals(0,result.plan.totalSeconds)
    }
}
